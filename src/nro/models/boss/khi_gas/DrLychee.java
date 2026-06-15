package nro.models.boss.khi_gas;
import nro.models.boss.Boss;
import nro.models.boss.BossData;
import nro.models.boss.BossID;
import nro.models.consts.BossStatus;
import nro.models.consts.ConstPlayer;
import nro.models.boss.Boss_Manager.GasDestroyManager;
import static nro.models.consts.BossType.PHOBANKGHD;
import nro.models.clan.Clan;
import nro.models.item.Item;
import nro.models.map.ItemMap;
import nro.models.map.Zone;
import nro.models.player.Player;
import nro.models.services.EffectSkillService;
import nro.models.skill.Skill;
import nro.models.services.Service;
import nro.models.map.service.ChangeMapService;
import nro.models.utils.Util;

public class DrLychee extends Boss {

    private final int level;
    private Clan clan;

    // FIX NPE spam: leaveMap() có thể bị gọi nhiều lần khi phó bản dispose.
    private volatile boolean leaveMapHandled;

    private static final int[][] FULL_DEMON = new int[][]{{Skill.DEMON, 1}, {Skill.DEMON, 2}, {Skill.DEMON, 3}, {Skill.DEMON, 4}, {Skill.DEMON, 5}, {Skill.DEMON, 6}, {Skill.DEMON, 7}};

    public DrLychee(Zone zone, Clan clan, int level, int dame, int hp) throws Exception {
        super(PHOBANKGHD, BossID.DR_LYCHEE, new BossData(
                "Dr Lychee",
                ConstPlayer.TRAI_DAT,
                new short[]{742, 743, 744, -1, -1, -1},
                ((10000 + dame)),
                new int[]{((1000000 + hp))},
                new int[]{148},
                (int[][]) Util.addArray(FULL_DEMON),
                new String[]{"|-1|Ta đợi các ngươi mãi",
                    "|-1|Bọn xayda các ngươi mau đền tội đi"},
                new String[]{"|-1|Đại bác báo thù...",
                    "|-1|Heyyyyyyyy Yaaaaa"},
                new String[]{"|-1|Các ngươi khá lắm",
                    "|-1|Hatchiyack sẽ báo thù cho ta"},
                60
        ));
        this.zone = zone;
        this.level = level;
        this.clan = clan;
    }

    @Override
    public synchronized int injured(Player plAtt, long damage, boolean piercing, boolean isMobAttack) {
        if (!this.isDie()) {
            if (!piercing && Util.isTrue(this.level, 1000)) {
                this.chat("Xí hụt");
                return 0;
            }

            if (plAtt != null && plAtt.idNRNM != -1) {
                return 1;
            }

            damage = this.nPoint.subDameInjureWithDeff(damage + Util.nextInt(-100 * this.level, 0));

            damage -= damage / 100 * (this.level / 10);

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
    public void reward(Player plKill) {
        dropCt(0);
        for (int i = 0; i < this.zone.getNumOfPlayers(); i++) {
            int x = (i + 1) * 50;
            dropCt(x);
            dropCt(-x);
        }
    }

        private void dropCt(int x) {
        ItemMap it = new ItemMap(zone, 738, 1, this.location.x + x, this.zone.map.yPhysicInTop(this.location.x,
                this.location.y - 24), -1);
        it.options.clear();
        int ParamMax;
        if (level >= 0 && level <= 9) {
            ParamMax = 14;
        } else if (level <= 110) {
            ParamMax = 14 + (level / 10);  // Cứ tăng 1 mỗi 10 cấp độ
        } else {
            ParamMax = 26;  // Với level 110 trở lên
        }

        if (ParamMax < 3) {
            ParamMax = 3;
        }

        int hsd = Util.nextInt(3, ParamMax);
        it.options.add(new Item.ItemOption(50, ParamMax + Util.nextInt(8, 11)));
        it.options.add(new Item.ItemOption(77, ParamMax + Util.nextInt(8, 11)));
        it.options.add(new Item.ItemOption(103, ParamMax + Util.nextInt(8, 11)));
        it.options.add(new Item.ItemOption(94, ParamMax + Util.nextInt(0, 3)));
        it.options.add(new Item.ItemOption(93, hsd > 21 ? 21 : hsd));
        it.options.add(new Item.ItemOption(30, 0));
        Service.gI().dropItemMap(this.zone, it);
    }

    @Override
    public void joinMap() {
        ChangeMapService.gI().changeMap(this, this.zone, 480, 295);
        this.moveTo(480, 480);
        this.changeStatus(BossStatus.CHAT_S);
    }

    @Override
    public void die(Player plKill) {
        if (plKill != null) {
            reward(plKill);
        }
        this.changeStatus(BossStatus.DIE);
    }

        @Override
    public synchronized void leaveMap() {
        // ===================== FIX NPE SPAM (DestronGas/DrLychee) =====================
        // Lỗi cũ: this.nPoint có thể null khi phó bản dispose / boss chưa init đủ -> NPE spam liên tục.
        // Mục tiêu: leaveMap() phải luôn "an toàn" và idempotent (gọi nhiều lần cũng không crash).
        if (leaveMapHandled) {
            // cố gắng thoát map lần nữa để chắc chắn không còn nằm trong zone
            try {
                ChangeMapService.gI().exitMap(this);
            } catch (Exception ignored) {
            }
            try {
                GasDestroyManager.gI().removeBoss(this);
            } catch (Exception ignored) {
            }
            try {
                this.dispose();
            } catch (Exception ignored) {
            }
            return;
        }
        leaveMapHandled = true;

        // Chỉ spawn Hatchiyack khi DrLychee đã chết thật sự.
        // (Nếu phó bản hết giờ / bị dispose khi boss còn sống thì KHÔNG spawn boss tiếp theo)
        boolean shouldSpawnNextBoss = this.isDie();

        int baseDame;
        int baseHpMax;
        try {
            if (this.nPoint != null) {
                baseDame = this.nPoint.dame;
                baseHpMax = this.nPoint.hpMax;
            } else if (this.data != null && this.data.length > 0) {
                baseDame = this.data[0].getDame();
                int[] hpArr = this.data[0].getHp();
                baseHpMax = (hpArr != null && hpArr.length > 0) ? hpArr[0] : 1_000_000;
            } else {
                baseDame = 10_000;
                baseHpMax = 1_000_000;
            }
        } catch (Exception e) {
            baseDame = 10_000;
            baseHpMax = 1_000_000;
        }

        long bossDamage = Math.min((long) (baseDame * 1.5), 200_000_000L);
        long bossMaxHealth = Math.min((long) (baseHpMax * 1.5), 2_000_000_000L);

        if (shouldSpawnNextBoss) {
            try {
                if (clan != null && clan.KhiGasHuyDiet != null && clan.KhiGasHuyDiet.bosses != null) {
                    clan.KhiGasHuyDiet.bosses.add(new Hatchiyack(
                            zone,
                            clan,
                            level,
                            (int) bossDamage,
                            (int) bossMaxHealth
                    ));
                }
            } catch (Exception ignored) {
            }
        }

        try {
            ChangeMapService.gI().exitMap(this);
        } catch (Exception ignored) {
        }
        this.lastZone = null;
        this.lastTimeRest = System.currentTimeMillis();
        this.changeStatus(BossStatus.REST);
        try {
            GasDestroyManager.gI().removeBoss(this);
        } catch (Exception ignored) {
        }
        try {
            this.dispose();
        } catch (Exception ignored) {
        }
        // ===================== END FIX =====================
    }
}
