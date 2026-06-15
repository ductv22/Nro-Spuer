package nro.models.combine;

import nro.models.consts.ConstItem;
import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.utils.Util;

public class NangCapCaiTrang {

    private static final int REQUIRED_OPTION_ID = 253;
    private static final int FINAL_OPTION_ID = 254;
    private static final int LEVEL_OPTION_ID = 72;
    private static final int MATERIAL_ITEM_ID = ConstItem.DA_NGU_SAC;
    private static final int MAX_LEVEL = 5;
    private static final int STAT_INCREASE_PERCENT = 5;
    private static final int[] SUCCESS_RATES = {50, 30, 10, 5, 1};
//    private static final int[] SUCCESS_RATES = {100, 100, 100, 100, 100};

    public static void showInfoCombine(Player player) {
        if (player.combineNew.itemsCombine.size() != 2) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    "Hãy chọn 1 cải trang có thể nâng cấp\nvà " + getMaterialName() + " để nâng cấp", "Đóng");
            return;
        }

        Item costume = getSelectedCostume(player);
        Item material = getSelectedMaterial(player);
        if (costume == null || material == null) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    "Cần đúng 1 cải trang và 1 " + getMaterialName(), "Đóng");
            return;
        }

        if (!hasOption(costume, REQUIRED_OPTION_ID)) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    "Không thể nâng cấp cải trang này ", "Đóng");
            return;
        }

        int currentLevel = Math.max(0, getOptionParam(costume, LEVEL_OPTION_ID));
        if (hasOption(costume, FINAL_OPTION_ID) || currentLevel >= MAX_LEVEL) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    "Cải trang này đã đạt cấp tối đa", "Đóng");
            return;
        }

        int nextLevel = currentLevel + 1;
        int requiredMaterial = getRequiredMaterial(nextLevel);
        int successRate = SUCCESS_RATES[currentLevel];

        player.combineNew.goldCombine = 0;
        player.combineNew.countDaNangCap = requiredMaterial;
        player.combineNew.ratioCombine = successRate;

        StringBuilder npcSay = new StringBuilder();
        npcSay.append("|2|").append(costume.template.name)
                .append(" [Cấp ").append(currentLevel).append("]\n|0|");
        appendOptionLines(npcSay, costume, false);
        npcSay.append("\n|2|Sau khi nâng cấp thành công [Cấp ").append(nextLevel).append("]\n|7|");
        appendOptionLines(npcSay, costume, true);
        npcSay.append("\n|7|Tỉ lệ thành công: ").append(successRate).append("%")
                .append("\n")
                .append(requiredMaterial > material.quantity ? "|7|" : "|1|")
                .append("Cần ").append(requiredMaterial).append(" ").append(material.template.name);

        if (requiredMaterial > material.quantity) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    npcSay.toString(), "Còn thiếu\n" + (requiredMaterial - material.quantity) + " " + material.template.name);
        } else {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.MENU_START_COMBINE,
                    npcSay.toString(), "Nâng cấp", "Từ chối");
        }
    }

    public static void nangCapCaiTrang(Player player) {
        if (player.combineNew.itemsCombine.size() != 2) {
            return;
        }
        Item costume = getSelectedCostume(player);
        Item material = getSelectedMaterial(player);
        if (costume == null || material == null || !hasOption(costume, REQUIRED_OPTION_ID)) {
            return;
        }

        int currentLevel = Math.max(0, getOptionParam(costume, LEVEL_OPTION_ID));
        if (hasOption(costume, FINAL_OPTION_ID) || currentLevel >= MAX_LEVEL) {
            Service.gI().sendThongBao(player, "Cải trang đã đạt cấp tối đa");
            return;
        }

        int requiredMaterial = getRequiredMaterial(currentLevel + 1);
        if (material.quantity < requiredMaterial) {
            Service.gI().sendThongBao(player, "Không đủ " + getMaterialName() + " để nâng cấp");
            return;
        }

        InventoryService.gI().subQuantityItemsBag(player, material, requiredMaterial);

        if (Util.isTrue(SUCCESS_RATES[currentLevel], 100)) {
            increaseStatOptions(costume);
            Item.ItemOption levelOption = getOption(costume, LEVEL_OPTION_ID);
            if (levelOption == null) {
                costume.itemOptions.add(new Item.ItemOption(LEVEL_OPTION_ID, 1));
                levelOption = getOption(costume, LEVEL_OPTION_ID);
            } else {
                levelOption.param++;
            }
            if (levelOption != null && levelOption.param >= MAX_LEVEL) {
                removeOption(costume, REQUIRED_OPTION_ID);
                if (!hasOption(costume, FINAL_OPTION_ID)) {
                    costume.itemOptions.add(new Item.ItemOption(FINAL_OPTION_ID, 0));
                }
            }
            CombineService.gI().sendEffectSuccessCombine(player);
            CombineService.gI().baHatMit.npcChat(player, "Chúc mừng con đã nâng cấp cải trang thành công!");
        } else {
            CombineService.gI().sendEffectFailCombine(player);
            CombineService.gI().baHatMit.npcChat(player, "Lần này chưa thành công, hãy thử lại nhé!");
        }

        InventoryService.gI().sendItemBags(player);
        CombineService.gI().reOpenItemCombine(player);
        player.combineNew.itemsCombine.clear();
    }

    private static Item getSelectedCostume(Player player) {
        Item result = null;
        for (Item item : player.combineNew.itemsCombine) {
            if (item != null && item.isNotNullItem() && item.template.type == 5) {
                if (result != null) {
                    return null;
                }
                result = item;
            }
        }
        return result;
    }

    private static Item getSelectedMaterial(Player player) {
        Item result = null;
        for (Item item : player.combineNew.itemsCombine) {
            if (item != null && item.isNotNullItem() && item.template.id == MATERIAL_ITEM_ID) {
                if (result != null) {
                    return null;
                }
                result = item;
            }
        }
        return result;
    }

    private static void appendOptionLines(StringBuilder sb, Item item, boolean upgraded) {
        boolean found = false;
        for (Item.ItemOption io : item.itemOptions) {
            if (!isDisplayOption(io)) {
                continue;
            }
            int value = io.param;
            if (upgraded) {
                int delta = getIncreaseValue(value);
                value += delta;
            }
            sb.append(io.getOptionString(value)).append("\n|7|");
            found = true;
        }
        if (!found) {
            sb.append("Không có chỉ số để nâng cấp\n|7|");
        }
    }

    private static void increaseStatOptions(Item item) {
        for (Item.ItemOption io : item.itemOptions) {
            if (!isUpgradableStatOption(io)) {
                continue;
            }
            int delta = getIncreaseValue(io.param);
            io.param += delta;
        }
    }

    private static int getRequiredMaterial(int nextLevel) {
        return 1 << nextLevel;
    }

    private static int getIncreaseValue(int value) {
        return Math.max(1, (int) Math.ceil(value * STAT_INCREASE_PERCENT / 100.0));
    }

    private static boolean isDisplayOption(Item.ItemOption io) {
        if (io == null || io.optionTemplate == null) {
            return false;
        }
        int id = io.optionTemplate.id;
        return id != LEVEL_OPTION_ID && id != REQUIRED_OPTION_ID && id != FINAL_OPTION_ID;
    }

    private static boolean isUpgradableStatOption(Item.ItemOption io) {
        if (!isDisplayOption(io)) {
            return false;
        }
        int id = io.optionTemplate.id;
        return id != 30 && id != 73 && id != 93 && id != 102;
    }

    private static boolean hasOption(Item item, int optionId) {
        return getOption(item, optionId) != null;
    }

    private static int getOptionParam(Item item, int optionId) {
        Item.ItemOption option = getOption(item, optionId);
        return option != null ? option.param : 0;
    }

    private static Item.ItemOption getOption(Item item, int optionId) {
        if (item == null || item.itemOptions == null) {
            return null;
        }
        for (Item.ItemOption io : item.itemOptions) {
            if (io != null && io.optionTemplate != null && io.optionTemplate.id == optionId) {
                return io;
            }
        }
        return null;
    }

    private static void removeOption(Item item, int optionId) {
        if (item == null || item.itemOptions == null) {
            return;
        }
        item.itemOptions.removeIf(io -> io != null && io.optionTemplate != null && io.optionTemplate.id == optionId);
    }

    private static String getMaterialName() {
        return ItemService.gI().getTemplate(MATERIAL_ITEM_ID).name;
    }
}
