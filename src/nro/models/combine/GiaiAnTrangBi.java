package nro.models.combine;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.utils.Util;

/**
 * Giải Ấn trang bị tại Bà Hạt Mít map 5.
 * Nguyên liệu:
 * - 1 trang bị loại áo/quần/găng/giày/rada (type 0-4) đã có Ấn (option 34-36)
 * - 1 Bùa Giải Ấn Hóa (id 1834)
 * - 500.000.000 vàng
 * Kết quả:
 * - Xóa các option Ấn 34, 35, 36 khỏi trang bị.
 */
public class GiaiAnTrangBi {

    private static final int ITEM_BUA_GIAI = 1834;
    private static final long GOLD_GIAI_AN = 500_000_000L;

    private static final int OPTION_TINH_AN = 34;
    private static final int OPTION_NGUYET_AN = 35;
    private static final int OPTION_NHAT_AN = 36;

    public static void showInfoCombine(Player player) {
        if (player.combineNew.itemsCombine.size() != 2) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    getHuongDan(), "Đóng");
            return;
        }

        Item itemTrangBi = null;
        Item itemBuaGiai = null;

        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem()) {
                continue;
            }
            if (isTrangBiHopLe(item)) {
                if (itemTrangBi != null) {
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                            "Chỉ được chọn 1 trang bị để giải Ấn", "Đóng");
                    return;
                }
                itemTrangBi = item;
            } else if (item.template.id == ITEM_BUA_GIAI) {
                if (itemBuaGiai != null) {
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                            "Chỉ cần 1 lá bùa giải là đủ", "Đóng");
                    return;
                }
                itemBuaGiai = item;
            } else {
                CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                        "Nguyên liệu không hợp lệ\nChỉ nhận trang bị và Bùa Giải Ấn Hóa", "Đóng");
                return;
            }
        }

        if (itemTrangBi == null || itemBuaGiai == null) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    getHuongDan(), "Đóng");
            return;
        }

        if (!hasSupportedSpecialOption(itemTrangBi)) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    "Trang bị này không có hiệu ứng để giải", "Đóng");
            return;
        }

        if (!hasAnOption(itemTrangBi)) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    "Trang bị chưa ấn hóa", "Đóng");
            return;
        }

        player.combineNew.goldCombine = (int) GOLD_GIAI_AN;
        player.combineNew.ratioCombine = 100f;

        String tenBua = itemBuaGiai.template != null ? itemBuaGiai.template.name : "Bùa Giải Ấn Hóa";
        String npcSay = new StringBuilder()
                .append("|2|").append(itemTrangBi.template.name).append("\n|0|")
                .append(getItemOptions(itemTrangBi))
                .append("|2|Sau khi Giải\n")
                .append("|7|Các option Ấn trên trang bị sẽ bị xóa\n")
                .append((itemBuaGiai.quantity < 1 ? "|7|" : "|1|"))
                .append("Cần 1 ").append(tenBua).append("\n")
                .append((player.inventory.gold < GOLD_GIAI_AN ? "|7|" : "|1|"))
                .append("Phí ").append(Util.numberToMoney(GOLD_GIAI_AN)).append(" vàng")
                .toString();

        if (itemBuaGiai.quantity < 1) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    npcSay, "Còn thiếu\n1 bùa giải");
        } else if (player.inventory.gold < GOLD_GIAI_AN) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    npcSay, "Còn thiếu\n" + Util.numberToMoney(GOLD_GIAI_AN - player.inventory.gold) + " vàng");
        } else {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.MENU_START_COMBINE,
                    npcSay, "Giải\n" + Util.numberToMoney(GOLD_GIAI_AN) + " vàng", "Từ chối");
        }
    }

    public static void giaiAnTrangBi(Player player) {
        if (player.idMark != null && !Util.canDoWithTime(player.idMark.getLastTimeCombine(), 500)) {
            return;
        }
        player.idMark.setLastTimeCombine(System.currentTimeMillis());

        if (player.combineNew.itemsCombine.size() != 2) {
            return;
        }

        Item itemTrangBi = null;
        Item itemBuaGiai = null;

        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem()) {
                continue;
            }
            if (isTrangBiHopLe(item)) {
                if (itemTrangBi != null) {
                    return;
                }
                itemTrangBi = item;
            } else if (item.template.id == ITEM_BUA_GIAI) {
                if (itemBuaGiai != null) {
                    return;
                }
                itemBuaGiai = item;
            } else {
                return;
            }
        }

        if (itemTrangBi == null || itemBuaGiai == null) {
            return;
        }
        if (!hasSupportedSpecialOption(itemTrangBi)) {
            Service.gI().sendThongBao(player, "Trang bị này không có hiệu ứng để giải");
            return;
        }
        if (!hasAnOption(itemTrangBi)) {
            Service.gI().sendThongBao(player, "Trang bị chưa ấn hóa");
            return;
        }
        if (player.inventory.gold < GOLD_GIAI_AN) {
            Service.gI().sendThongBao(player, "Không đủ vàng để thực hiện");
            return;
        }
        if (itemBuaGiai.quantity < 1) {
            Service.gI().sendThongBao(player, "Không đủ Bùa Giải Ấn Hóa");
            return;
        }

        player.inventory.gold -= GOLD_GIAI_AN;
        InventoryService.gI().subQuantityItemsBag(player, itemBuaGiai, 1);
        removeAnOptions(itemTrangBi);

        CombineService.gI().sendEffectSuccessCombine(player);
        CombineService.gI().baHatMit.npcChat(player, "Thành công! Trang bị của ngươi đã được giải Ấn");
        InventoryService.gI().sendItemBags(player);
        Service.gI().sendMoney(player);
        CombineService.gI().reOpenItemCombine(player);
    }

    private static boolean isTrangBiHopLe(Item item) {
        return item != null && item.isNotNullItem() && item.template != null && item.template.type >= 0 && item.template.type <= 4;
    }

    private static boolean hasSupportedSpecialOption(Item item) {
        return hasOption(item, OPTION_TINH_AN)
                || hasOption(item, OPTION_NGUYET_AN)
                || hasOption(item, OPTION_NHAT_AN);
    }

    private static boolean hasAnOption(Item item) {
        return hasOption(item, OPTION_TINH_AN)
                || hasOption(item, OPTION_NGUYET_AN)
                || hasOption(item, OPTION_NHAT_AN);
    }

    private static boolean hasOption(Item item, int optionId) {
        if (item == null || item.itemOptions == null) {
            return false;
        }
        for (Item.ItemOption io : item.itemOptions) {
            if (io != null && io.optionTemplate != null && io.optionTemplate.id == optionId) {
                return true;
            }
        }
        return false;
    }

    private static void removeAnOptions(Item item) {
        if (item == null || item.itemOptions == null) {
            return;
        }
        item.itemOptions.removeIf(io -> io != null
                && io.optionTemplate != null
                && (io.optionTemplate.id == OPTION_TINH_AN
                || io.optionTemplate.id == OPTION_NGUYET_AN
                || io.optionTemplate.id == OPTION_NHAT_AN));
    }

    private static String getItemOptions(Item item) {
        StringBuilder sb = new StringBuilder();
        if (item.itemOptions != null) {
            for (Item.ItemOption io : item.itemOptions) {
                if (io == null || io.optionTemplate == null) {
                    continue;
                }
                sb.append(io.getOptionString()).append("\n");
            }
        }
        return sb.toString();
    }

    private static String getHuongDan() {
        String tenBua = ItemService.gI().getTemplate(ITEM_BUA_GIAI).name;
        return "Mở hành trang chọn :\n"
                + "X1 " + tenBua.toUpperCase() + "\n"
                + "X1 TRANG BỊ CẦN GIẢI\n"
                + "(TA CÓ THỂ GIẢI PHÁP SƯ HOẶC GIẢI ẤN)\n"
                + "(Phí : 500tr vàng)\n"
                + "Sau đó nhấn 'Giải'";
    }
}
