package nro.models.task;

import nro.models.consts.ConstTaskBadges;
import nro.models.player.Player;
import nro.models.player_badges.BadgesData;
import nro.models.player_badges.BagesTemplate;
import nro.models.server.Manager;
import nro.models.utils.Util;

/**
 *
 * @author By Đức Đẹp Trai
 *
 */

public class BadgesTaskService {

    public static final int FAN_CUNG_ITEM_ID = 1299;
    public static final int FAN_CUNG_EFFECT_ID = 228;

    public static void createAndResetTask(Player player) {
        player.dataTaskBadges.clear();
        for (BadgesTaskTemplate BTT : Manager.TASKS_BADGES_TEMPLATE) {
            BadgesTask data = new BadgesTask();
            data.id = BTT.id;
            data.count = 0;
            data.countMax = BTT.count;
            data.idBadgesReward = BTT.idbadgesReward;
            data.lastTimeUpdate = 0L;
            player.dataTaskBadges.add(data);
        }
    }

    public static void syncTaskTemplates(Player player) {
        if (player == null || player.dataTaskBadges == null) {
            return;
        }
        for (BadgesTaskTemplate BTT : Manager.TASKS_BADGES_TEMPLATE) {
            BadgesTask data = null;
            for (BadgesTask task : player.dataTaskBadges) {
                if (task.id == BTT.id) {
                    data = task;
                    break;
                }
            }
            if (data == null) {
                data = new BadgesTask();
                data.id = BTT.id;
                data.count = 0;
                data.lastTimeUpdate = 0L;
                player.dataTaskBadges.add(data);
            }
            data.countMax = BTT.count;
            data.idBadgesReward = BTT.idbadgesReward;
            if (data.count > data.countMax) {
                data.count = data.countMax;
            }
        }
    }

    public static void updateDoneTask(Player player) {
        if (player == null || player.dataTaskBadges == null || player.dataBadges == null) {
            return;
        }
        for (BadgesTask data : player.dataTaskBadges) {
            if (!data.isDone()) {
                continue;
            }
            int idEffect = getRewardEffectId(data.idBadgesReward);
            if (idEffect <= 0 || hasBadge(player, idEffect)) {
                continue;
            }
            new BadgesData(player, idEffect, 30);
            data.count = 0;
            data.lastTimeUpdate = System.currentTimeMillis();
        }
    }

    public static void updateCountBagesTask(Player player, int id, int amount) {
        if (player == null || player.dataTaskBadges == null || amount <= 0) {
            return;
        }
        for (BadgesTask data : player.dataTaskBadges) {
            if (data.id == id) {
                data.count += amount;
                if (data.count > data.countMax) {
                    data.count = data.countMax;
                }
                break;
            }
        }
    }

    /**
     * Fan cứng: online đủ 7 ngày.
     * Mỗi ngày chỉ cộng 1 lần cho task có reward là item/effect Fan cứng.
     * SQL nên cấu hình task_badges_template: maxCount = 7, idBadgesReward = 1299 hoặc 228.
     */
    public static void updateFanCungOnlineDayTask(Player player) {
        if (player == null || player.dataTaskBadges == null || player.dataBadges == null) {
            return;
        }
        for (BadgesTask data : player.dataTaskBadges) {
            if (!isFanCungTask(data) || data.isDone()) {
                continue;
            }
            int idEffect = getRewardEffectId(data.idBadgesReward);
            if (hasBadge(player, idEffect)) {
                continue;
            }
            if (data.lastTimeUpdate <= 0 || Util.isAfterMidnight(data.lastTimeUpdate)) {
                data.count++;
                if (data.count > data.countMax) {
                    data.count = data.countMax;
                }
                data.lastTimeUpdate = System.currentTimeMillis();
            }
            break;
        }
    }

    public static int sendPercenBadgesTask(Player player, int idBadgesReward) {
        if (player == null || player.dataTaskBadges == null) {
            return 0;
        }
        int targetEffect = getRewardEffectId(idBadgesReward);
        for (BadgesTask data : player.dataTaskBadges) {
            if (getRewardEffectId(data.idBadgesReward) == targetEffect) {
                return Math.max(data.getPercentProcess(), 0);
            }
        }
        return 0;
    }

    public static int sendDay(Player player, int id) {
        for (BadgesData data : player.dataBadges) {
            if (data.idBadGes == id) {
                long timeDifference = data.timeofUseBadges - System.currentTimeMillis();
                return (int) (timeDifference / (24 * 60 * 60 * 1000L));
            }
        }
        return 0;
    }

    /**
     * task_badges_template.idBadgesReward có thể lưu idEffect hoặc idItem.
     * Hàm này quy đổi về idEffect thật để cấp/hiển thị danh hiệu chính xác.
     */
    public static int getRewardEffectId(int idBadgesReward) {
        if (idBadgesReward <= 0) {
            return -1;
        }
        for (BagesTemplate data : Manager.BAGES_TEMPLATES) {
            if (data.idEffect == idBadgesReward) {
                return data.idEffect;
            }
        }
        int effectId = BagesTemplate.fineIdEffectbyIdItem(idBadgesReward);
        if (effectId > 0) {
            return effectId;
        }
        return switch (idBadgesReward) {
            case 1286 -> 215; // Kẻ thao túng sói
            case 1287 -> 216; // Nước anh bao
            case 1297 -> 226; // KOL
            case 1299 -> 228; // Fan cứng
            case 1300 -> 229; // Thánh ở dơ
            default -> idBadgesReward;
        };
    }

    private static boolean hasBadge(Player player, int idEffect) {
        if (player == null || player.dataBadges == null) {
            return false;
        }
        for (BadgesData bg : player.dataBadges) {
            if (bg.idBadGes == idEffect) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFanCungTask(BadgesTask data) {
        if (data == null) {
            return false;
        }
        if (data.id == ConstTaskBadges.FAN_CUNG) {
            return true;
        }
        int effectId = getRewardEffectId(data.idBadgesReward);
        return data.idBadgesReward == FAN_CUNG_ITEM_ID || effectId == FAN_CUNG_EFFECT_ID;
    }
}
