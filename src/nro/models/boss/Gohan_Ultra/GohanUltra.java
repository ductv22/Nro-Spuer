package nro.models.boss.GOHAN_ULTRA;


import nro.models.boss.Boss;
import nro.models.boss.BossID;
import nro.models.boss.BossesData;
import nro.models.item.Item;
import java.util.List;
import nro.models.map.ItemMap;
import nro.models.player.Player;
import nro.models.services.EffectSkillService;
import nro.models.services.Service;
import nro.models.utils.Util;

import java.util.Random;
import nro.models.consts.ConstTaskBadges;
import nro.models.consts.ConstTask;
import nro.models.services.ItemService;
import nro.models.services.TaskService;
import nro.models.task.BadgesTaskService;

public class GohanUltra extends Boss {

    private long st;

    public GohanUltra() throws Exception {
        super(BossID.GOHAN_ULTRA, BossesData.GOHAN_ULTRA);
    }

     @Override
    public void reward(Player plKill) {
        BadgesTaskService.updateCountBagesTask(plKill, ConstTaskBadges.TRUM_SAN_BOSS, 1);
        int x = this.location.x; // đâyyyy
        int y = this.zone.map.yPhysicInTop(x, this.location.y - 24);
        int drop = 190; // 100% rơi item ID 190
        int quantity = Util.nextInt(20000, 30000);
        // TASK 32_2: người chơi đang làm nhiệm vụ Myuu phải nhặt được Đuôi khỉ Bardock (1045) từ Gohan Ultra
        if (plKill != null && TaskService.gI().isCurrentTask(plKill, ConstTask.TASK_32_2)) {
            ItemMap taskItem = new ItemMap(this.zone, 1045, 1, x, y, plKill.id);
            Service.gI().dropItemMap(zone, taskItem);
        }
        // Item ID 190 (vàng) rơi 100%
        Service.gI().dropItemMap(this.zone, new ItemMap(this.zone, drop, quantity, x, y, plKill.id));

        // Đồ Thần Linh boss: giảm về 1% để hiếm hơn
        if (Util.isTrue(1, 100)) {
            ItemMap it = ItemService.gI().randDoTLBoss(this.zone, 1, x, y, plKill.id);
            if (it != null) {
                Service.gI().dropItemMap(zone, it);
            }
        }
        // 80% xác suất rơi ngọc rồng
        if (Util.isTrue(80, 100)) {
            int[] dropItems = {15,16,17,18,19,20};
            int dropOptional = dropItems[Util.nextInt(0, dropItems.length - 1)];
            // Tạo và rơi vật phẩm ngọc rồng hoặc item cấp 2
            ItemMap optionalItemMap = new ItemMap(this.zone, dropOptional, Util.nextInt(1, 3), x, y, plKill.id);
            Item optionalItem = ItemService.gI().createNewItem((short) dropOptional);
            Service.gI().dropItemMap(zone, optionalItemMap);
        }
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
    public void joinMap() {
        super.joinMap();
        st = System.currentTimeMillis();
//        System.out.println("Cooler join map" + this.zone.map.mapId + " Zone: " + this.zone.zoneId);
    }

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
