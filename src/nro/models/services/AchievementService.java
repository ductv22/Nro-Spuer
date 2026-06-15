package nro.models.services;

import nro.models.consts.ConstAchievement;
import nro.models.mob.Mob;
import nro.models.player_system.Template.AchievementTemplate;
import nro.models.item.Item;
import nro.models.network.Message;
import nro.models.player.Player;
import nro.models.server.Manager;
import nro.models.skill.Skill;
import nro.models.utils.Util;

/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class AchievementService {

    private static AchievementService instance;

    public static AchievementService gI() {
        if (instance == null) {
            instance = new AchievementService();
        }
        return instance;
    }

    private static final short ACHIEVEMENT_REWARD_ITEM_ID = 1819;
    private static final int[] ACHIEVEMENT_REWARD_QUANTITY = {
        10, 10, 20, 30, 50,
        20, 20, 100, 20, 50,
        20, 100, 10, 10, 50,
        100, 10, 60, 100, 300
    };

    public static int getAchievementRewardQuantity(int index) {
        if (index >= 0 && index < ACHIEVEMENT_REWARD_QUANTITY.length) {
            return ACHIEVEMENT_REWARD_QUANTITY[index];
        }
        return 0;
    }

    public static long getAchievementMaxCount(int index) {
        if (index == ConstAchievement.NHAT_DO_THAN_TU_BOSS) {
            return 30;
        }
        if (index >= 0 && index < Manager.ACHIEVEMENT_TEMPLATE.size()) {
            return Manager.ACHIEVEMENT_TEMPLATE.get(index).maxCount;
        }
        return Long.MAX_VALUE;
    }

    private String getAchievementInfo1(int index, AchievementTemplate at) {
        if (index == ConstAchievement.NHAT_DO_THAN_TU_BOSS) {
            return "Thợ săn đồ thần";
        }
        return at.info1;
    }

    private String getAchievementInfo2(Player player, int index, AchievementTemplate at) {
        if (index == ConstAchievement.NHAT_DO_THAN_TU_BOSS) {
            return "Nhặt 30 đồ thần từ Boss";
        }
        return regex(player, at.info2);
    }

    public void openAchievementUI(Player player) {
        Message msg = null;
        try {
            msg = new Message(-76);
            msg.writer().writeByte(0);
            msg.writer().writeByte(Manager.ACHIEVEMENT_TEMPLATE.size());
            for (int i = 0; i < Manager.ACHIEVEMENT_TEMPLATE.size(); i++) {
                AchievementTemplate at = Manager.ACHIEVEMENT_TEMPLATE.get(i);
                long maxCount = getAchievementMaxCount(i);
                msg.writer().writeUTF(getAchievementInfo1(i, at)); // info 1
                msg.writer().writeUTF(getAchievementInfo2(player, i, at) + " (" + numberToString(player.achievement.getCompleted(i)) + "/" + numberToString(maxCount) + ")"); // info 2
                msg.writer().writeShort(getAchievementRewardQuantity(i)); // số thỏi vàng khóa 1819
                msg.writer().writeBoolean(player.achievement.isFinish(i, maxCount));// isFinish
                msg.writer().writeBoolean(player.achievement.isRecieve(i)); // isRecieve
            }
            player.sendMessage(msg);
        } catch (Exception e) {
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    public void confirmAchievement(Player player, byte select) {
        if (player.achievement == null || select < 0 || select >= Manager.ACHIEVEMENT_TEMPLATE.size()) {
            return;
        }
        if (!player.achievement.canReward(select)) {
            Service.gI().sendThongBao(player, "Nhiệm vụ thành tích chưa hoàn thành hoặc đã nhận thưởng.");
            return;
        }
        if (InventoryService.gI().getCountEmptyBag(player) <= 0) {
            Service.gI().sendThongBao(player, "Cần tối thiểu 1 ô trống hành trang để nhận thưởng");
            return;
        }

        int quantity = getAchievementRewardQuantity(select);
        if (quantity <= 0) {
            Service.gI().sendThongBao(player, "Phần thưởng thành tích chưa được cấu hình.");
            return;
        }

        Item reward = ItemService.gI().createNewItem(ACHIEVEMENT_REWARD_ITEM_ID, quantity);
        reward.itemOptions.add(new Item.ItemOption(30, 0));
        if (!InventoryService.gI().addItemBag(player, reward)) {
            Service.gI().sendThongBao(player, "Hành trang không đủ chỗ trống.");
            return;
        }

        player.achievement.reward(select);
        InventoryService.gI().sendItemBags(player);
        Service.gI().sendThongBao(player, "Bạn vừa nhận được " + quantity + " thỏi vàng khóa.");

        Message msg = null;
        try {
            msg = new Message(-76);
            msg.writer().writeByte(1);
            msg.writer().writeByte(select);
            player.sendMessage(msg);
        } catch (Exception e) {
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
    }

    public String numberToString(long num) {
        return num <= 10000 ? num + "" : Util.numberToMoney(num);
    }

    public String regex(Player player, String text) {
        int gen = player.gender;
        return text.replaceAll("%1", gen == 0 ? "Siêu nhân" : gen == 1 ? "Siêu Namếc" : "Siêu Xayda").replaceAll("%2", gen == 0 ? "Bunma" : gen == 1 ? "Dende" : "Appule");
    }

    public void checkDoneTask(Player player, int aId) {
        if (player.isPl() && player.achievement != null) {
            switch (aId) {
                case ConstAchievement.LAN_DAU_NAP_NGOC ->
                    player.achievement.doneNotAdd(aId, player.getSession().tongnap);
                default ->
                    player.achievement.done(aId, 1);
            }
        }
    }

    public void checkDoneTaskKillMob(Player player, Mob mob) {
        try {
            if (mob.lvMob > 0) {
                checkDoneTask(player, ConstAchievement.DANH_BAI_SIEU_QUAI);
            }
            if (mob.type == 4) {
                checkDoneTask(player, ConstAchievement.THO_SAN_THIEN_XA);
            }
            if (mob.tempId == 0) {
                checkDoneTask(player, ConstAchievement.TAP_LUYEN_BAI_BAN);
            }
        } catch (Exception e) {
        }
    }

    public void checkDoneTaskUseSkill(Player player) {
        if (player.isPl()) {
            switch (player.playerSkill.skillSelect.template.id) {
                case Skill.KAMEJOKO, Skill.MASENKO, Skill.ANTOMIC -> {
                    checkDoneTask(player, ConstAchievement.NOI_CONG_CAO_CUONG);
                }
                case Skill.DRAGON, Skill.DEMON, Skill.GALICK, Skill.LIEN_HOAN, Skill.KAIOKEN, Skill.DICH_CHUYEN_TUC_THOI -> {
                }
                default ->
                    checkDoneTask(player, ConstAchievement.KY_NANG_THANH_THAO);
            }
        }
    }

    public void checkDoneTaskFly(Player player, int length) {
        if (player.isPl() && player.achievement != null) {
            length = Math.abs(length / 10);
            if (length < 10) {
                player.achievement.done(ConstAchievement.KHINH_CONG_THANH_THAO, length);
            }
        }
    }

}
