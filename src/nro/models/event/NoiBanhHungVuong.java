package nro.models.event;

import nro.models.consts.ConstFont;
import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.item.Item.ItemOption;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;

/**
 * Nồi Bánh riêng cho sự kiện Hùng Vương.
 *
 * Tận dụng đúng bộ nguyên liệu/bánh đã có sẵn trong source:
 * - Bánh Dày: 1546 + 1547 + 1545 + 1544 -> 1542
 * - Bánh Chưng: 1546 + 1548 + 1549 -> 1556
 *
 * Các item thành phẩm 1542 / 1556 đang được Vua Hùng dùng trực tiếp
 * cho các menu dâng bánh, nên giữ nguyên id để không phải sửa lan.
 */
public class NoiBanhHungVuong extends Npc {

    // FIX(HUNG_VUONG_NOI_BANH_NPC): Dùng lại nguyên liệu đã tồn tại trong src cũ.
    private static final int CHA_LUA = 1544;
    private static final int MUOI_TIEU = 1545;
    private static final int COM_NEP = 1546;
    private static final int BOT_GAO = 1547;
    private static final int DAU_XANH = 1548;
    private static final int THIT_TUOI = 1549;

    private static final short BANH_DAY = 1542;
    private static final short BANH_CHUNG = 1556;

    private static final int MENU_MAIN = 9300;
    private static final int MENU_CONFIRM_DAY = 9301;
    private static final int MENU_CONFIRM_CHUNG = 9302;
    private static final int MENU_LOCK = 9303;

    public NoiBanhHungVuong(int mapId, int status, int cx, int cy, int tempId, int avatar) {
        super(mapId, status, cx, cy, tempId, avatar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }
        createOtherMenu(player, MENU_MAIN,
                "Ta là Nồi Bánh của lễ hội Hùng Vương.\nNgươi muốn nấu loại bánh nào?",
                "Nấu\nBánh Dày",
                "Nấu\nBánh Chưng",
                "Đóng");
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (!canOpenNpc(player)) {
            return;
        }
        switch (player.idMark.getIndexMenu()) {
            case MENU_MAIN -> {
                switch (select) {
                    case 0 -> openConfirmBanhDay(player);
                    case 1 -> openConfirmBanhChung(player);
                    default -> { }
                }
            }
            case MENU_CONFIRM_DAY -> {
                if (select == 0) {
                    cookBanhDay(player);
                }
            }
            case MENU_CONFIRM_CHUNG -> {
                if (select == 0) {
                    cookBanhChung(player);
                }
            }
            default -> { }
        }
    }

    private void openConfirmBanhDay(Player pl) {
        int qComNep = getItemQuantity(pl, COM_NEP);
        int qBotGao = getItemQuantity(pl, BOT_GAO);
        int qMuoiTieu = getItemQuantity(pl, MUOI_TIEU);
        int qChaLua = getItemQuantity(pl, CHA_LUA);

        boolean enough = qComNep >= 99 && qBotGao >= 10 && qMuoiTieu >= 10 && qChaLua >= 1;

        StringBuilder sb = new StringBuilder()
                .append(ConstFont.BOLD_GREEN).append("Nấu Bánh Dày cần:\n")
                .append(formatRequirement(getItemName(COM_NEP), qComNep, 99))
                .append(formatRequirement(getItemName(BOT_GAO), qBotGao, 10))
                .append(formatRequirement(getItemName(MUOI_TIEU), qMuoiTieu, 10))
                .append(formatRequirement(getItemName(CHA_LUA), qChaLua, 1));

        if (enough) {
            createOtherMenu(pl, MENU_CONFIRM_DAY, sb.toString(), "Nấu\nBánh", "Đóng");
        } else {
            createOtherMenu(pl, MENU_LOCK, sb.toString(), "Đóng");
        }
    }

    private void openConfirmBanhChung(Player pl) {
        int qComNep = getItemQuantity(pl, COM_NEP);
        int qDauXanh = getItemQuantity(pl, DAU_XANH);
        int qThitTuoi = getItemQuantity(pl, THIT_TUOI);

        boolean enough = qComNep >= 99 && qDauXanh >= 99 && qThitTuoi >= 99;

        StringBuilder sb = new StringBuilder()
                .append(ConstFont.BOLD_GREEN).append("Nấu Bánh Chưng cần:\n")
                .append(formatRequirement(getItemName(COM_NEP), qComNep, 99))
                .append(formatRequirement(getItemName(DAU_XANH), qDauXanh, 99))
                .append(formatRequirement(getItemName(THIT_TUOI), qThitTuoi, 99));

        if (enough) {
            createOtherMenu(pl, MENU_CONFIRM_CHUNG, sb.toString(), "Nấu\nBánh", "Đóng");
        } else {
            createOtherMenu(pl, MENU_LOCK, sb.toString(), "Đóng");
        }
    }

    private void cookBanhDay(Player pl) {
        if (InventoryService.gI().getCountEmptyBag(pl) < 1) {
            Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ trống!");
            return;
        }

        Item comNep = InventoryService.gI().findItemBag(pl, COM_NEP);
        Item botGao = InventoryService.gI().findItemBag(pl, BOT_GAO);
        Item muoiTieu = InventoryService.gI().findItemBag(pl, MUOI_TIEU);
        Item chaLua = InventoryService.gI().findItemBag(pl, CHA_LUA);

        if (comNep == null || comNep.quantity < 99
                || botGao == null || botGao.quantity < 10
                || muoiTieu == null || muoiTieu.quantity < 10
                || chaLua == null || chaLua.quantity < 1) {
            Service.gI().sendThongBao(pl, "Không đủ nguyên liệu để nấu Bánh Dày!");
            return;
        }

        InventoryService.gI().subQuantityItemsBag(pl, comNep, 99);
        InventoryService.gI().subQuantityItemsBag(pl, botGao, 10);
        InventoryService.gI().subQuantityItemsBag(pl, muoiTieu, 10);
        InventoryService.gI().subQuantityItemsBag(pl, chaLua, 1);

        Item banhDay = ItemService.gI().createNewItem(BANH_DAY);
        banhDay.itemOptions.add(new ItemOption(93, 30));
        InventoryService.gI().addItemBag(pl, banhDay);
        InventoryService.gI().sendItemBags(pl);
        Service.gI().sendThongBao(pl, "Bạn đã nấu thành công Bánh Dày!");
    }

    private void cookBanhChung(Player pl) {
        if (InventoryService.gI().getCountEmptyBag(pl) < 1) {
            Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ trống!");
            return;
        }

        Item comNep = InventoryService.gI().findItemBag(pl, COM_NEP);
        Item dauXanh = InventoryService.gI().findItemBag(pl, DAU_XANH);
        Item thitTuoi = InventoryService.gI().findItemBag(pl, THIT_TUOI);

        if (comNep == null || comNep.quantity < 99
                || dauXanh == null || dauXanh.quantity < 99
                || thitTuoi == null || thitTuoi.quantity < 99) {
            Service.gI().sendThongBao(pl, "Không đủ nguyên liệu để nấu Bánh Chưng!");
            return;
        }

        InventoryService.gI().subQuantityItemsBag(pl, comNep, 99);
        InventoryService.gI().subQuantityItemsBag(pl, dauXanh, 99);
        InventoryService.gI().subQuantityItemsBag(pl, thitTuoi, 99);

        Item banhChung = ItemService.gI().createNewItem(BANH_CHUNG);
        banhChung.itemOptions.add(new ItemOption(93, 30));
        InventoryService.gI().addItemBag(pl, banhChung);
        InventoryService.gI().sendItemBags(pl);
        Service.gI().sendThongBao(pl, "Bạn đã nấu thành công Bánh Chưng!");
    }

    private static int getItemQuantity(Player player, int itemId) {
        Item item = InventoryService.gI().findItemBag(player, itemId);
        return item != null ? item.quantity : 0;
    }

    private static String formatRequirement(String itemName, int currentQuantity, int requiredQuantity) {
        String color = currentQuantity >= requiredQuantity ? ConstFont.BOLD_BLUE : ConstFont.BOLD_RED;
        return String.format("%s%s %d/%d\n", color, itemName, currentQuantity, requiredQuantity);
    }

    private static String getItemName(int itemId) {
        try {
            return ItemService.gI().getTemplate(itemId).name;
        } catch (Exception e) {
            return "Vật phẩm " + itemId;
        }
    }
}
