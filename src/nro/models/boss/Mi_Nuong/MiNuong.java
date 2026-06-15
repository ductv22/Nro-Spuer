package nro.models.boss.Mi_Nuong;

import nro.models.boss.Boss;
import nro.models.boss.BossesData;
import nro.models.boss.BossID;
import nro.models.consts.ConstPlayer;
import nro.models.item.Item;
import java.util.List;
import nro.models.consts.ConstTaskBadges;
import nro.models.map.ItemMap;
import nro.models.player.Player;
import nro.models.services.EffectSkillService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.utils.Util;
import nro.models.services.SkillService;
import nro.models.services.TaskService;
import nro.models.task.BadgesTaskService;

public class MiNuong extends Boss {

    private long st;
    private int timeLeaveMap;

    public MiNuong() throws Exception {
        super(BossID.MI_NUONG, false, true, BossesData.MI_NUONG, BossesData.HAC_MI_NUONG);
    }

     @Override
    public void reward(Player plKill) {
        BadgesTaskService.updateCountBagesTask(plKill, ConstTaskBadges.TRUM_SAN_BOSS, 1);
        int x = this.location.x; // đâyyyy
        int y = this.zone.map.yPhysicInTop(x, this.location.y - 24);
        int drop = 190; // 100% rơi item ID 190
        int quantity = Util.nextInt(20000, 30000);
        // Item ID 190 (vàng) rơi 100%
        Service.gI().dropItemMap(this.zone, new ItemMap(this.zone, drop, quantity, x, y, plKill.id));

        // Đồ Thần Linh boss: giảm về 1% để hiếm hơn
        if (Util.isTrue(1, 100)) {
            ItemMap it = ItemService.gI().randDoTLBoss(this.zone, 1, x, y, plKill.id);
            if (it != null) {
                Service.gI().dropItemMap(zone, it);
            }
        }
                    // ===================== DROP ITEM 860 (1%) =====================
                    // 1% rơi vật phẩm 860, kèm option cố định + option 93 (hạn dùng) random 0-15 ngày
                    // Option 93 có 99% xuất hiện (1% KHÔNG ra option 93)
                    if (Util.isTrue(1, 100)) { // 1%
                        ItemMap it860 = new ItemMap(this.zone, 860, 1, x, y, plKill.id);

                        // Option cố định
                        it860.options.add(new Item.ItemOption(50, 30));
                        it860.options.add(new Item.ItemOption(77, 30));
                        it860.options.add(new Item.ItemOption(103, 30));
                        it860.options.add(new Item.ItemOption(5, 25));
                        it860.options.add(new Item.ItemOption(117, 25));
                        it860.options.add(new Item.ItemOption(30, 0));

                        // Option 93: random 0-15 ngày, nhưng 1% KHÔNG có option 93
                        if (!Util.isTrue(1, 100)) { // 99% có
                            int days = Util.nextInt(0, 15);
                            it860.options.add(new Item.ItemOption(93, days));
                        }

                        // Drop sau khi đã add option
                        Service.gI().dropItemMap(this.zone, it860);
                    }
                    // =================== END DROP ITEM 860 (1%) ===================
        // 80% xác suất rơi ngọc rồng
        if (Util.isTrue(10, 100)) {
            int[] dropItems = {15, 16, 17, 18, 19, 20, 992};
            int dropOptional = dropItems[Util.nextInt(0, dropItems.length - 1)];
            // Tạo và rơi vật phẩm ngọc rồng hoặc item cấp 2
            ItemMap optionalItemMap = new ItemMap(this.zone, dropOptional, Util.nextInt(1, 3), x, y, plKill.id);
            Item optionalItem = ItemService.gI().createNewItem((short) dropOptional);
            Service.gI().dropItemMap(zone, optionalItemMap);
        }
        TaskService.gI().checkDoneTaskKillBoss(plKill, this);
        int diem = 5;
        plKill.event.setEventPoint(diem);
        Service.gI().sendThongBao(plKill, "+5 Point");
    }

    @Override
    public synchronized int injured(Player plAtt, long damage, boolean piercing, boolean isMobAttack) {
        if (!this.isDie()) {
            if (!piercing && Util.isTrue(this.nPoint.tlNeDon, 1000)) {
                this.chat("Xí hụt");
                return 0;
            }
            if (this.currentLevel != 0) {
                damage /= 2;
            }
            damage = this.nPoint.subDameInjureWithDeff(damage - Util.nextInt(100000));
            if (!piercing && effectSkill.isShielding) {
                if (damage > nPoint.hpMax) {
                    EffectSkillService.gI().breakShield(this);
                }
                damage = 1;
            }
            this.nPoint.subHP(damage);
            if (isDie()) {
                this.setDie(plAtt);
                die(plAtt);
            }
            return (int) damage;
        } else {
            return 0;
        }
    }

    @Override
    public void autoLeaveMap() {
        if (Util.canDoWithTime(st, timeLeaveMap)) {
            if (Util.isTrue(1, 2)) {
                this.leaveMap();
            } else {
                this.leaveMapNew();
            }
        }
        if (this.zone != null && this.zone.getNumOfPlayers() > 0) {
            st = System.currentTimeMillis();
            timeLeaveMap = Util.nextInt(300000, 900000);
        }
    }

    @Override
    public void joinMap() {
        this.name = this.data[this.currentLevel].getName() + " " + Util.nextInt(1, 100);
        super.joinMap();
        st = System.currentTimeMillis();
        timeLeaveMap = Util.nextInt(600000, 900000);
    }

    @Override
    public void attack() {
        if (Util.canDoWithTime(this.lastTimeAttack, 100) && this.typePk == ConstPlayer.PK_ALL) {
            this.lastTimeAttack = System.currentTimeMillis();
            try {
                Player pl = getPlayerAttack();
                if (pl == null || pl.isDie()) {
                    return;
                }
                this.playerSkill.skillSelect = this.playerSkill.skills.get(Util.nextInt(0, this.playerSkill.skills.size() - 1));
                int dis = Util.getDistance(this, pl);
                if (dis > 450) {
                    move(pl.location.x - 24, pl.location.y);
                } else if (dis > 100) {
                    int dir = (this.location.x - pl.location.x < 0 ? 1 : -1);
                    int move = Util.nextInt(50, 100);
                    move(this.location.x + (dir == 1 ? move : -move), pl.location.y);
                } else {
                    if (Util.isTrue(30, 100)) {
                        int move = Util.nextInt(50);
                        move(pl.location.x + (Util.nextInt(0, 1) == 1 ? move : -move), this.location.y);
                    }
                    SkillService.gI().useSkill(this, pl, null, -1, null);
                    checkPlayerDie(pl);
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
    }
}
