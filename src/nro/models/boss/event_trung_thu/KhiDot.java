package nro.models.boss.event_trung_thu;

import nro.models.boss.Boss;
import nro.models.boss.BossID;
import nro.models.boss.BossesData;
import nro.models.boss.Boss_Manager.TrungThuEventManager;
import static nro.models.consts.BossType.TRUNGTHU_EVENT;
import nro.models.consts.ConstPlayer;
import nro.models.event.EventManager;
import nro.models.map.ItemMap;
import nro.models.map.service.ChangeMapService;
import nro.models.player.Pet;
import nro.models.player.Player;
import nro.models.server.Client;
import nro.models.services.EffectSkillService;
import nro.models.services.ItemTimeService;
import nro.models.services.Service;
import nro.models.skill.Skill;
import nro.models.utils.Util;

public class KhiDot extends Boss {

    private static final int FIXED_DAMAGE = 3799;

    public KhiDot() throws Exception {
        super(TRUNGTHU_EVENT, BossID.KHIDOT, true, true, BossesData.KHIDOT);
    }

    @Override
    public void reward(Player plKill) {
        if (!EventManager.TRUNG_THU) {
            return;
        }
        Player killer = getRealPlayer(plKill);
        int playerId = killer != null ? (int) killer.id : (plKill != null ? (int) plKill.id : -1);
        int quantity = Util.nextInt(1, 3);
        for (int i = 0; i < quantity; i++) {
            int xDrop = this.location.x + Util.nextInt(-15, 15);
            ItemMap it = new ItemMap(this.zone, 1045, 1, xDrop, this.zone.map.yPhysicInTop(xDrop,
                    this.location.y - 24), playerId);
            Service.gI().dropItemMap(this.zone, it);
        }
        giveExpBuff(killer);
    }

    @Override
    public synchronized int injured(Player plAtt, long damage, boolean piercing, boolean isMobAttack) {
        if (this.isDie() || !EventManager.TRUNG_THU) {
            return 0;
        }
        if (plAtt == null || isMobAttack || !canDamageKhiDot(plAtt)) {
            return 0;
        }
        if (!piercing && Util.isTrue(this.nPoint.tlNeDon, 1000)) {
            this.chat("Xí hụt");
            return 0;
        }

        damage = FIXED_DAMAGE;
        if (!piercing && effectSkill.isShielding) {
            if (damage > nPoint.hpMax) {
                EffectSkillService.gI().breakShield(this);
            }
        }
        this.nPoint.subHP(damage);
        if (isDie()) {
            this.setDie(plAtt);
            die(plAtt);
        }
        return (int) damage;
    }

    private boolean canDamageKhiDot(Player plAtt) {
        if (plAtt == null || plAtt.playerSkill == null || plAtt.playerSkill.skillSelect == null) {
            return false;
        }
        int skillId = plAtt.playerSkill.skillSelect.template.id;
        return skillId == Skill.DRAGON
                || skillId == Skill.GALICK
                || skillId == Skill.DEMON
                || skillId == Skill.KAIOKEN
                || skillId == Skill.LIEN_HOAN;
    }

    private Player getRealPlayer(Player player) {
        if (player instanceof Pet) {
            return ((Pet) player).master;
        }
        return player;
    }

    private void giveExpBuff(Player killer) {
        if (killer == null || killer.itemTime == null) {
            return;
        }
        long killerTime = getKillerBuffTime(killer.gender);
        setKhiDotExpBuff(killer, killerTime);
        Service.gI().sendThongBao(killer, "Bạn đã kết liễu Khỉ đột và nhận x3 kinh nghiệm trong " + (killerTime / 60000) + " phút");

        if (killer.clan == null) {
            return;
        }
        for (Player member : Client.gI().getPlayers()) {
            if (member == null || member.id == killer.id || member.itemTime == null || member.clan == null) {
                continue;
            }
            if (member.clan.id == killer.clan.id) {
                setKhiDotExpBuff(member, 20 * 60 * 1000L);
                Service.gI().sendThongBao(member, "Bang hội đã diệt Khỉ đột, bạn nhận x3 kinh nghiệm trong 20 phút");
            }
        }
    }

    private long getKillerBuffTime(byte gender) {
        if (gender == ConstPlayer.NAMEC) {
            return 50 * 60 * 1000L;
        }
        if (gender == ConstPlayer.TRAI_DAT) {
            return 40 * 60 * 1000L;
        }
        return 30 * 60 * 1000L;
    }

    private void setKhiDotExpBuff(Player player, long duration) {
        if (player == null || player.itemTime == null) {
            return;
        }
        player.itemTime.isUseKhiDotExp = true;
        player.itemTime.timeLengthKhiDotExp = duration;
        player.itemTime.lastTimeUseKhiDotExp = System.currentTimeMillis();
        ItemTimeService.gI().sendAllItemTime(player);
    }

    @Override
    public void rest() {
        // Không cho Khỉ đột tự hồi sinh theo thời gian nghỉ.
        // Muốn xuất hiện lại phải dùng tiếp vật phẩm 1305 đúng map yêu cầu.
    }

    @Override
    public void leaveMap() {
        try {
            if (this.zone != null) {
                ChangeMapService.gI().exitMap(this);
            }
        } catch (Exception ignored) {
        }
        this.zone = null;
        this.lastZone = null;
        this.zoneFinal = null;
        TrungThuEventManager.gI().removeBoss(this);
    }

    @Override
    public void joinMap() {
        super.joinMap();
        st = System.currentTimeMillis();
    }

    private long st;

    @Override
    public void autoLeaveMap() {
        if (Util.canDoWithTime(st, 900000)) {
            this.leaveMapNew();
        }
        if (this.zone != null && this.zone.getNumOfPlayers() > 0) {
            st = System.currentTimeMillis();
        }
    }
}
