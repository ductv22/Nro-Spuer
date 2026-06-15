package nro.models.npc_list;

import nro.models.consts.ConstFont;
import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.utils.Util;

public class NoiBanhTrungThu extends Npc {

    private static final int BOT_MI = 888;
    private static final int DAU_XANH = 889;
    private static final int TRUNG_VIT_MUOI = 886;
    private static final int GA_QUAY = 887;
    private static final int HAT_SEN = 1312;

    private static final short BANH_GA_QUAY = 890;
    private static final short BANH_HAT_SEN = 1313;
    private static final short BANH_THAP_CAM = 891;

    private static final int MENU_MAIN = 9600;
    private static final int MENU_CONFIRM_GA_QUAY = 9601;
    private static final int MENU_CONFIRM_HAT_SEN = 9602;
    private static final int MENU_LOCK = 9603;

    public NoiBanhTrungThu(int mapId, int status, int cx, int cy, int tempId, int avatar) {
        super(mapId, status, cx, cy, tempId, avatar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }
        createOtherMenu(player, MENU_MAIN,
                "Ta là nồi bánh Trung Thu. Ngươi muốn nấu loại bánh nào?",
                "Nấu bánh\nGà quay",
                "Nấu bánh\nHạt sen",
                "Đóng");
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (!canOpenNpc(player)) {
            return;
        }
        switch (player.idMark.getIndexMenu()) {
            case MENU_MAIN:
                if (select == 0) {
                    openConfirmGaQuay(player);
                } else if (select == 1) {
                    openConfirmHatSen(player);
                }
                break;
            case MENU_CONFIRM_GA_QUAY:
                if (select == 0) {
                    cookGaQuay(player);
                }
                break;
            case MENU_CONFIRM_HAT_SEN:
                if (select == 0) {
                    cookHatSen(player);
                }
                break;
            default:
                break;
        }
    }

    private void openConfirmGaQuay(Player pl) {
        boolean enough = hasItem(pl, BOT_MI, 99) && hasItem(pl, DAU_XANH, 99)
                && hasItem(pl, TRUNG_VIT_MUOI, 10) && hasItem(pl, GA_QUAY, 10);
        String text = ConstFont.BOLD_GREEN + "Nấu Bánh trung thu Gà quay cần:\n"
                + formatRequirement(BOT_MI, getItemQuantity(pl, BOT_MI), 99)
                + formatRequirement(DAU_XANH, getItemQuantity(pl, DAU_XANH), 99)
                + formatRequirement(TRUNG_VIT_MUOI, getItemQuantity(pl, TRUNG_VIT_MUOI), 10)
                + formatRequirement(GA_QUAY, getItemQuantity(pl, GA_QUAY), 10);
        if (enough) {
            createOtherMenu(pl, MENU_CONFIRM_GA_QUAY, text, "Nấu\nbánh", "Đóng");
        } else {
            createOtherMenu(pl, MENU_LOCK, text, "Đóng");
        }
    }

    private void openConfirmHatSen(Player pl) {
        boolean enough = hasItem(pl, BOT_MI, 99) && hasItem(pl, DAU_XANH, 99)
                && hasItem(pl, TRUNG_VIT_MUOI, 10) && hasItem(pl, HAT_SEN, 5);
        String text = ConstFont.BOLD_GREEN + "Nấu Bánh trung thu Hạt sen cần:\n"
                + formatRequirement(BOT_MI, getItemQuantity(pl, BOT_MI), 99)
                + formatRequirement(DAU_XANH, getItemQuantity(pl, DAU_XANH), 99)
                + formatRequirement(TRUNG_VIT_MUOI, getItemQuantity(pl, TRUNG_VIT_MUOI), 10)
                + formatRequirement(HAT_SEN, getItemQuantity(pl, HAT_SEN), 5)
                + ConstFont.BOLD_BLUE + "Có 30% tỉ lệ nhận thêm Bánh trung thu thập cẩm.";
        if (enough) {
            createOtherMenu(pl, MENU_CONFIRM_HAT_SEN, text, "Nấu\nbánh", "Đóng");
        } else {
            createOtherMenu(pl, MENU_LOCK, text, "Đóng");
        }
    }

    private void cookGaQuay(Player pl) {
        if (!hasItem(pl, BOT_MI, 99) || !hasItem(pl, DAU_XANH, 99)
                || !hasItem(pl, TRUNG_VIT_MUOI, 10) || !hasItem(pl, GA_QUAY, 10)) {
            Service.gI().sendThongBao(pl, "Không đủ nguyên liệu để nấu bánh!");
            return;
        }
        if (InventoryService.gI().getCountEmptyBag(pl) < 1) {
            Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ trống!");
            return;
        }
        subItem(pl, BOT_MI, 99);
        subItem(pl, DAU_XANH, 99);
        subItem(pl, TRUNG_VIT_MUOI, 10);
        subItem(pl, GA_QUAY, 10);
        addItem(pl, BANH_GA_QUAY);
        addTrungThuPoint(pl, 10);
        InventoryService.gI().sendItemBags(pl);
        Service.gI().sendThongBao(pl, "Nấu thành công Bánh trung thu Gà quay và nhận 10 điểm Trung Thu! Hiện có: " + pl.eventPointType6);
    }

    private void cookHatSen(Player pl) {
        if (!hasItem(pl, BOT_MI, 99) || !hasItem(pl, DAU_XANH, 99)
                || !hasItem(pl, TRUNG_VIT_MUOI, 10) || !hasItem(pl, HAT_SEN, 5)) {
            Service.gI().sendThongBao(pl, "Không đủ nguyên liệu để nấu bánh!");
            return;
        }
        boolean bonus = Util.isTrue(30, 100);
        if (InventoryService.gI().getCountEmptyBag(pl) < (bonus ? 2 : 1)) {
            Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ trống!");
            return;
        }
        subItem(pl, BOT_MI, 99);
        subItem(pl, DAU_XANH, 99);
        subItem(pl, TRUNG_VIT_MUOI, 10);
        subItem(pl, HAT_SEN, 5);
        addItem(pl, BANH_HAT_SEN);
        if (bonus) {
            addItem(pl, BANH_THAP_CAM);
        }
        addTrungThuPoint(pl, 10);
        InventoryService.gI().sendItemBags(pl);
        Service.gI().sendThongBao(pl, bonus
                ? "Nấu thành công Bánh trung thu Hạt sen, nhận thêm Bánh thập cẩm và 10 điểm Trung Thu! Hiện có: " + pl.eventPointType6
                : "Nấu thành công Bánh trung thu Hạt sen và nhận 10 điểm Trung Thu! Hiện có: " + pl.eventPointType6);
    }

    private static void addTrungThuPoint(Player player, int point) {
        if (player == null || point <= 0) {
            return;
        }
        long newPoint = (long) player.eventPointType6 + point;
        player.eventPointType6 = newPoint > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) newPoint;
    }

    private static boolean hasItem(Player player, int itemId, int quantity) {
        Item item = InventoryService.gI().findItemBag(player, itemId);
        return item != null && item.quantity >= quantity;
    }

    private static void subItem(Player player, int itemId, int quantity) {
        Item item = InventoryService.gI().findItemBag(player, itemId);
        if (item != null) {
            InventoryService.gI().subQuantityItemsBag(player, item, quantity);
        }
    }

    private static void addItem(Player player, short itemId) {
        Item item = ItemService.gI().createNewItem(itemId);
        InventoryService.gI().addItemBag(player, item);
    }

    private static int getItemQuantity(Player player, int itemId) {
        Item item = InventoryService.gI().findItemBag(player, itemId);
        return item != null ? item.quantity : 0;
    }

    private static String formatRequirement(int itemId, int current, int required) {
        String color = current >= required ? ConstFont.BOLD_BLUE : ConstFont.BOLD_RED;
        return color + getItemName(itemId) + " " + current + "/" + required + "\n";
    }

    private static String getItemName(int itemId) {
        try {
            return ItemService.gI().getTemplate(itemId).name;
        } catch (Exception e) {
            return "Vật phẩm " + itemId;
        }
    }
}
