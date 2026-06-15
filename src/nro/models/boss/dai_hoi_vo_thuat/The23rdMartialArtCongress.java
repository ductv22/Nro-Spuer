package nro.models.boss.dai_hoi_vo_thuat;


import java.util.ArrayList;
import java.util.List;
import nro.models.consts.ConstRatio;
import nro.models.consts.ConstPlayer;
import nro.models.boss.Boss;
import nro.models.boss.BossData;
import nro.models.boss.Boss_Manager.OtherBossManager;
import nro.models.consts.BossStatus;
import nro.models.consts.BossType;
import nro.models.player.Player;
import nro.models.services.PlayerService;
import nro.models.services.SkillService;
import nro.models.map.service.ChangeMapService;
import nro.models.matches.DHVT;
import nro.models.skill.Skill;
import nro.models.utils.SkillUtil;
import nro.models.utils.Util;

public abstract class The23rdMartialArtCongress extends Boss {

    protected Player playerAtt;
    protected long timeJoinMap;

    public The23rdMartialArtCongress(BossType DHVT, int id, BossData data) throws Exception {
        super(DHVT, id, data);
        this.bossStatus = BossStatus.RESPAWN;
    }

    @Override
    public void checkPlayerDie(Player pl) {

    }

    @Override
    public void afk() {
        if (!(playerAtt != null && playerAtt.location != null && playerAtt.zone != null && this.zone != null && this.zone.equals(playerAtt.zone))) {
            this.leaveMap();
        }
    }

    protected void goToXY(int x, int y, boolean isTeleport) {
        if (!isTeleport) {
            byte dir = (byte) (this.location.x - x < 0 ? 1 : -1);
            byte move = (byte) Util.nextInt(50, 100);
            PlayerService.gI().playerMove(this, this.location.x + (dir == 1 ? move : -move), y);
        } else {
            ChangeMapService.gI().changeMapYardrat(this, this.zone, x, y);
        }
    }

    @Override
    public void attack() {
        try {
            if (playerAtt != null && playerAtt.location != null && playerAtt.zone != null && this.zone != null && this.zone.equals(playerAtt.zone)) {
                if (this.isDie() || playerAtt.lostByDeath) {
                    return;
                }
                if (!ensureBattleSkills()) {
                    goToPlayer(playerAtt, false);
                    return;
                }
                ensureArenaPvp();
                Skill selectedSkill = selectSkillForArenaAI();
                if (selectedSkill == null || selectedSkill.template == null) {
                    goToPlayer(playerAtt, false);
                    return;
                }
                this.playerSkill.skillSelect = selectedSkill;
                if (Util.getDistance(this, playerAtt) <= this.getRangeCanAttackWithSkillSelect()) {
                    if (Util.isTrue(15, ConstRatio.PER100) && SkillUtil.isUseSkillChuong(this)) {
                        goToXY(playerAtt.location.x + (Util.getOne(-1, 1) * Util.nextInt(20, 80)), Util.nextInt(10) % 2 == 0 ? playerAtt.location.y : playerAtt.location.y - Util.nextInt(0, 50), false);
                    }
                    if (!SkillService.gI().useSkill(this, playerAtt, null, -1, null)) {
                        useFallbackAttack();
                    }
                    checkPlayerDie(playerAtt);
                } else {
                    if (SkillUtil.isUseSkillChuong(this) && Util.getDistance(this, playerAtt) <= Skill.RANGE_ATTACK_CHIEU_CHUONG) {
                        if (!SkillService.gI().useSkill(this, playerAtt, null, -1, null)) {
                            useFallbackAttack();
                        }
                    }
                    goToPlayer(playerAtt, false);
                }
            } else {
                this.leaveMap();
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }


    protected boolean ensureBattleSkills() {
        if (this.playerSkill == null || this.playerSkill.skills == null) {
            return false;
        }
        if (!hasUsableSkill(this.playerSkill.skills)) {
            Skill defaultSkill = SkillUtil.createSkill(getDefaultAttackSkillId(), 7);
            if (defaultSkill == null) {
                defaultSkill = SkillUtil.createSkill(Skill.DRAGON, 7);
            }
            if (defaultSkill == null) {
                defaultSkill = SkillUtil.createSkill(Skill.GALICK, 7);
            }
            if (defaultSkill != null) {
                defaultSkill.lastTimeUseThisSkill = System.currentTimeMillis() - Math.max(0, defaultSkill.coolDown);
                this.playerSkill.skills.add(defaultSkill);
            }
        }
        if (this.playerSkill.skillSelect == null || !isValidArenaSkill(this.playerSkill.skillSelect)) {
            this.playerSkill.skillSelect = selectSkillForArenaAI();
            if (this.playerSkill.skillSelect == null && !this.playerSkill.skills.isEmpty()) {
                this.playerSkill.skillSelect = this.playerSkill.skills.get(0);
            }
        }
        return this.playerSkill.skillSelect != null || hasUsableSkill(this.playerSkill.skills);
    }

    protected Skill selectSkillForArenaAI() {
        if (this.playerSkill == null || this.playerSkill.skills == null || this.playerSkill.skills.isEmpty()) {
            return null;
        }
        List<Skill> readySkills = new ArrayList<>();
        Skill firstAttackSkill = null;
        for (Skill skill : this.playerSkill.skills) {
            if (!isValidArenaSkill(skill) || !canUseSkillNow(skill)) {
                continue;
            }
            if (firstAttackSkill == null && isMainAttackSkill(skill.template.id)) {
                firstAttackSkill = skill;
            }
            readySkills.add(skill);
        }
        if (readySkills.isEmpty()) {
            return firstAttackSkill;
        }
        if (firstAttackSkill != null && Util.isTrue(70, 100)) {
            return firstAttackSkill;
        }
        return readySkills.size() == 1 ? readySkills.get(0) : readySkills.get(Util.nextInt(0, readySkills.size() - 1));
    }

    protected boolean hasUsableSkill(List<Skill> skills) {
        if (skills == null || skills.isEmpty()) {
            return false;
        }
        for (Skill skill : skills) {
            if (isValidArenaSkill(skill)) {
                return true;
            }
        }
        return false;
    }

    protected boolean isValidArenaSkill(Skill skill) {
        if (skill == null || skill.template == null || skill.point <= 0 || skill.skillId == -1) {
            return false;
        }
        switch (skill.template.id) {
            case Skill.TU_SAT:
            case Skill.TRI_THUONG:
            case Skill.QUA_CAU_KENH_KHI:
            case Skill.MAKANKOSAPPO:
            case Skill.TAI_TAO_NANG_LUONG:
            case Skill.DE_TRUNG:
            case Skill.BIEN_KHI:
            case Skill.HUYT_SAO:
                return false;
            default:
                return true;
        }
    }

    protected boolean canUseSkillNow(Skill skill) {
        if (skill == null || skill.template == null || this.nPoint == null) {
            return false;
        }
        if (!Util.canDoWithTime(skill.lastTimeUseThisSkill, Math.max(0, skill.coolDown - 50))) {
            return false;
        }
        return hasEnoughMp(skill);
    }

    protected boolean hasEnoughMp(Skill skill) {
        if (skill == null || skill.template == null || this.nPoint == null) {
            return false;
        }
        switch (skill.template.manaUseType) {
            case 0:
                return this.nPoint.mp >= skill.manaUse;
            case 1:
                return this.nPoint.mp >= this.nPoint.mpMax * skill.manaUse / 100;
            case 2:
                return this.nPoint.mp > 0;
            default:
                return true;
        }
    }

    protected boolean isMainAttackSkill(int skillId) {
        switch (skillId) {
            case Skill.DRAGON:
            case Skill.DEMON:
            case Skill.GALICK:
            case Skill.KAIOKEN:
            case Skill.LIEN_HOAN:
            case Skill.KAMEJOKO:
            case Skill.MASENKO:
            case Skill.ANTOMIC:
            case Skill.DICH_CHUYEN_TUC_THOI:
                return true;
            default:
                return false;
        }
    }

    protected int getDefaultAttackSkillId() {
        if (this.gender == ConstPlayer.NAMEC) {
            return Skill.DEMON;
        }
        if (this.gender == ConstPlayer.XAYDA) {
            return Skill.GALICK;
        }
        return Skill.DRAGON;
    }

    protected void ensureArenaPvp() {
        if (playerAtt == null || playerAtt.zone == null || this.zone == null || !this.zone.equals(playerAtt.zone)) {
            return;
        }
        if (this.typePk == ConstPlayer.PK_PVP && playerAtt.typePk == ConstPlayer.PK_PVP
                && (this.pvp == null || playerAtt.pvp == null)) {
            new DHVT(playerAtt, this);
        }
    }

    protected void useFallbackAttack() {
        if (!ensureBattleSkills()) {
            return;
        }
        Skill fallback = null;
        for (Skill skill : this.playerSkill.skills) {
            if (isValidArenaSkill(skill) && isMainAttackSkill(skill.template.id) && hasEnoughMp(skill)) {
                fallback = skill;
                break;
            }
        }
        if (fallback != null && fallback != this.playerSkill.skillSelect) {
            this.playerSkill.skillSelect = fallback;
            SkillService.gI().useSkill(this, playerAtt, null, -1, null);
        }
    }

    protected void goToPlayer(Player pl, boolean isTeleport) {
        goToXY(pl.location.x, pl.location.y, isTeleport);
    }

    @Override
    public void joinMap() {
        if (playerAtt.zone != null) {
            this.zone = playerAtt.zone;
            ensureBattleSkills();
            ChangeMapService.gI().changeMap(this, this.zone, 435, 264);
        }
    }

    protected void immortalMp() {
        this.nPoint.mp = this.nPoint.mpg;
    }

    @Override
    public void update() {
        try {
            super.updateInfo();
            if ((this.effectSkill != null && this.effectSkill.isHaveEffectSkill()) || (this.newSkill != null && this.newSkill.isStartSkillSpecial)) {
                return;
            }
            switch (this.bossStatus) {
                case RESPAWN:
                    this.respawn();
                    this.changeStatus(BossStatus.JOIN_MAP);
                case JOIN_MAP:
                    joinMap();
                    if (this.zone != null) {
                        changeStatus(BossStatus.AFK);
                        timeJoinMap = System.currentTimeMillis();
                        this.immortalMp();
                        this.typePk = 3;
                    }
                    break;
                case AFK:
                    afk();
                    break;
                case ACTIVE:
                    if (this.playerSkill.prepareTuSat || this.playerSkill.prepareLaze || this.playerSkill.prepareQCKK) {
                        break;
                    } else {
                        this.attack();
                    }
                    break;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    protected void notifyPlayeKill(Player player) {

    }

    @Override
    public void die(Player plKill) {
        this.changeStatus(BossStatus.DIE);
    }

    @Override
    public void leaveMap() {
        ChangeMapService.gI().exitMap(this);
        this.lastZone = null;
        this.lastTimeRest = System.currentTimeMillis();
        this.changeStatus(BossStatus.REST);
        OtherBossManager.gI().removeBoss(this);
        this.dispose();
    }
}
