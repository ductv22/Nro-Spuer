package nro.models.combine;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.Service;
import nro.models.utils.Util;

/**
 * Ấn hóa trang bị tại Bà Hạt Mít map 5.
 * Nguyên liệu:
 * - 1 trang bị loại áo/quần/găng/giày/rada (type 0-4)
 * - 99 thỏi vàng (id 457)
 * - 99 đá ngũ sắc (id 674)
 * - 500.000.000 vàng
 * Kết quả:
 * - Random 1 trong 3 ấn: 34=Tinh Ấn, 35=Nguyệt Ấn, 36=Nhật Ấn
 * - Tỉ lệ thành công 100%
 * - Trọng số random: Tinh 40%, Nguyệt 20%, Nhật 40%
 */
public class AnHoaTrangBi {

    private static final int ITEM_THOI_VANG = 457;
    private static final int ITEM_DA_NGU_SAC = 674;
    private static final int SO_LUONG_THOI_VANG = 99;
    private static final int SO_LUONG_DA_NGU_SAC = 99;
    private static final long GOLD_AN_HOA = 500_000_000L;

    private static final int OPTION_TINH_AN = 34;
    private static final int OPTION_NGUYET_AN = 35;
    private static final int OPTION_NHAT_AN = 36;

    public static void showInfoCombine(Player player) {
        if (player.combineNew.itemsCombine.size() != 3) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    getHuongDan(), "Đóng");
            return;
        }

        Item itemTrangBi = null;
        Item itemThoiVang = null;
        Item itemDaNguSac = null;

        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem()) {
                continue;
            }
            if (isTrangBiHopLe(item)) {
                if (itemTrangBi != null) {
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                            "Chỉ được chọn 1 trang bị để ấn hóa", "Đóng");
                    return;
                }
                itemTrangBi = item;
            } else if (item.template.id == ITEM_THOI_VANG) {
                if (itemThoiVang != null) {
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                            "Chỉ cần 1 ô thỏi vàng là đủ", "Đóng");
                    return;
                }
                itemThoiVang = item;
            } else if (item.template.id == ITEM_DA_NGU_SAC) {
                if (itemDaNguSac != null) {
                    CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                            "Chỉ cần 1 ô đá ngũ sắc là đủ", "Đóng");
                    return;
                }
                itemDaNguSac = item;
            } else {
                CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                        "Nguyên liệu không hợp lệ\nChỉ nhận trang bị, thỏi vàng và đá ngũ sắc", "Đóng");
                return;
            }
        }

        if (itemTrangBi == null || itemThoiVang == null || itemDaNguSac == null) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    getHuongDan(), "Đóng");
            return;
        }

        if (hasAnOption(itemTrangBi)) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    "Trang bị này đã có Ấn rồi\nKhông thể ấn hóa thêm", "Đóng");
            return;
        }

        player.combineNew.goldCombine = (int) GOLD_AN_HOA;
        player.combineNew.ratioCombine = 100f;

        String npcSay = new StringBuilder()
                .append("|2|").append(itemTrangBi.template.name).append("\n|0|")
                .append(getItemOptions(itemTrangBi))
                .append("|2|Sau khi Ấn hóa\n")
                .append("|7|Tỉ lệ thành công: 100%\n")
                .append("|7|Ngẫu nhiên 1 trong 3 Ấn:\n")
                .append("|7|- Tinh Ấn: 40% (đủ 5 món +30% HP)\n")
                .append("|7|- Nhật Ấn: 40% (đủ 5 món +30% KI)\n")
                .append("|7|- Nguyệt Ấn: 20% (đủ 5 món +30% sức đánh)\n")
                .append((itemThoiVang.quantity < SO_LUONG_THOI_VANG ? "|7|" : "|1|"))
                .append("Cần ").append(SO_LUONG_THOI_VANG).append(" ").append(itemThoiVang.template.name).append("\n")
                .append((itemDaNguSac.quantity < SO_LUONG_DA_NGU_SAC ? "|7|" : "|1|"))
                .append("Cần ").append(SO_LUONG_DA_NGU_SAC).append(" ").append(itemDaNguSac.template.name).append("\n")
                .append((player.inventory.gold < GOLD_AN_HOA ? "|7|" : "|1|"))
                .append("Phí ").append(Util.numberToMoney(GOLD_AN_HOA)).append(" vàng")
                .toString();

        if (itemThoiVang.quantity < SO_LUONG_THOI_VANG) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    npcSay, "Còn thiếu\n" + (SO_LUONG_THOI_VANG - itemThoiVang.quantity) + " thỏi vàng");
        } else if (itemDaNguSac.quantity < SO_LUONG_DA_NGU_SAC) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    npcSay, "Còn thiếu\n" + (SO_LUONG_DA_NGU_SAC - itemDaNguSac.quantity) + " đá ngũ sắc");
        } else if (player.inventory.gold < GOLD_AN_HOA) {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.IGNORE_MENU,
                    npcSay, "Còn thiếu\n" + Util.numberToMoney(GOLD_AN_HOA - player.inventory.gold) + " vàng");
        } else {
            CombineService.gI().baHatMit.createOtherMenu(player, ConstNpc.MENU_START_COMBINE,
                    npcSay, "Ấn hóa\n" + Util.numberToMoney(GOLD_AN_HOA) + " vàng", "Từ chối");
        }
    }

    public static void anHoaTrangBi(Player player) {
        if (player.idMark != null && !Util.canDoWithTime(player.idMark.getLastTimeCombine(), 500)) {
            return;
        }
        player.idMark.setLastTimeCombine(System.currentTimeMillis());

        if (player.combineNew.itemsCombine.size() != 3) {
            return;
        }

        Item itemTrangBi = null;
        Item itemThoiVang = null;
        Item itemDaNguSac = null;

        for (Item item : player.combineNew.itemsCombine) {
            if (item == null || !item.isNotNullItem()) {
                continue;
            }
            if (isTrangBiHopLe(item)) {
                if (itemTrangBi != null) {
                    return;
                }
                itemTrangBi = item;
            } else if (item.template.id == ITEM_THOI_VANG) {
                if (itemThoiVang != null) {
                    return;
                }
                itemThoiVang = item;
            } else if (item.template.id == ITEM_DA_NGU_SAC) {
                if (itemDaNguSac != null) {
                    return;
                }
                itemDaNguSac = item;
            } else {
                return;
            }
        }

        if (itemTrangBi == null || itemThoiVang == null || itemDaNguSac == null) {
            return;
        }
        if (hasAnOption(itemTrangBi)) {
            Service.gI().sendThongBao(player, "Trang bị này đã có Ấn rồi");
            return;
        }
        if (player.inventory.gold < GOLD_AN_HOA) {
            Service.gI().sendThongBao(player, "Không đủ vàng để thực hiện");
            return;
        }
        if (itemThoiVang.quantity < SO_LUONG_THOI_VANG) {
            Service.gI().sendThongBao(player, "Không đủ thỏi vàng");
            return;
        }
        if (itemDaNguSac.quantity < SO_LUONG_DA_NGU_SAC) {
            Service.gI().sendThongBao(player, "Không đủ đá ngũ sắc");
            return;
        }

        player.inventory.gold -= GOLD_AN_HOA;
        InventoryService.gI().subQuantityItemsBag(player, itemThoiVang, SO_LUONG_THOI_VANG);
        InventoryService.gI().subQuantityItemsBag(player, itemDaNguSac, SO_LUONG_DA_NGU_SAC);

        int optionAn = randomAnOption();
        itemTrangBi.itemOptions.add(new Item.ItemOption(optionAn, 0));

        CombineService.gI().sendEffectSuccessCombine(player);
        CombineService.gI().baHatMit.npcChat(player, "Thành công! Trang bị của ngươi đã được khắc Ấn");
        InventoryService.gI().sendItemBags(player);
        Service.gI().sendMoney(player);
        CombineService.gI().reOpenItemCombine(player);
    }

    private static boolean isTrangBiHopLe(Item item) {
        return item != null && item.isNotNullItem() && item.template != null && item.template.type >= 0 && item.template.type <= 4;
    }

    private static boolean hasAnOption(Item item) {
        if (item == null || item.itemOptions == null) {
            return false;
        }
        for (Item.ItemOption io : item.itemOptions) {
            if (io == null || io.optionTemplate == null) {
                continue;
            }
            int id = io.optionTemplate.id;
            if (id == OPTION_TINH_AN || id == OPTION_NGUYET_AN || id == OPTION_NHAT_AN) {
                return true;
            }
        }
        return false;
    }

    private static int randomAnOption() {
        int rate = Util.nextInt(100);
        if (rate < 40) {
            return OPTION_TINH_AN;
        }
        if (rate < 60) {
            return OPTION_NGUYET_AN;
        }
        return OPTION_NHAT_AN;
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
        return "Vào hành trang chọn\n"
                + "1 trang bị (áo, quần, găng, giày hoặc rada)\n"
                + "99 thỏi vàng\n"
                + "99 đá ngũ sắc\n"
                + "Phí: 500 triệu vàng\n"
                + "Sau đó chọn 'Ấn hóa'\n"
                + "----------\n"
                + "Ấn sẽ ra ngẫu nhiên 1 trong 3 loại:\n"
                + "Tinh Ấn: đủ 5 món +30% HP\n"
                + "Nhật Ấn: đủ 5 món +30% KI\n"
                + "Nguyệt Ấn: đủ 5 món +30% sức đánh";
    }
}
