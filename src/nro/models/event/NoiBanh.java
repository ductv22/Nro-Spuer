package nro.models.event;

import nro.models.consts.ConstFont;
import nro.models.item.Item;
import nro.models.item.Item.ItemOption;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.utils.Util;

public class NoiBanh extends Npc {

    // Chỉ bật menu làm bánh mới ở 3 map này (đúng yêu cầu của bạn)
    private static boolean isLamBanhMap(int mapId) {
        return mapId == 0 || mapId == 7 || mapId == 14;
    }

    // Nguyên liệu
    private static final int NL_748 = 748;
    private static final int NL_749 = 749;
    private static final int NL_750 = 750;
    private static final int NL_751 = 751;

    // Thành phẩm
    private static final short ITEM_BANH_TET = 752;
    private static final short ITEM_BANH_CHUNG = 753;

    // Yêu cầu
    private static final int REQUIRE_99 = 99;
    private static final long GOLD_BANH_TET = 50_000_000L;
    private static final long GOLD_BANH_CHUNG = 50_000_000L;

    // Menu index (đặt riêng để không đụng flow cũ)
    private static final int MENU_MAIN_NEW = 100;
    private static final int MENU_CONFIRM_TET = 101;
    private static final int MENU_CONFIRM_CHUNG = 102;
    private static final int MENU_LOCK = 199; // menu chỉ có "Đóng"

    public NoiBanh(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (player != null && player.zone != null && isLamBanhMap(player.zone.map.mapId)) {
            createOtherMenu(player, MENU_MAIN_NEW,
                    "Xin chào " + player.name + "\nBạn muốn nấu loại bánh nào?",
                    "Nấu\nBánh tét",
                    "Nấu\nBánh chưng",
                    "Đóng");
            return;
        }

        // ===== GIỮ NGUYÊN TÍNH NĂNG CŨ (nếu NPC 66 có ở map khác) =====
        createOtherMenu(player, 0, "Xin chào " + player.name + "\nTôi là nồi nấu bánh.\nBạn cần gì?",
                "Tự nấu\nbánh",
                "Từ chối");
    }

    @Override
    public void confirmMenu(Player pl, int select) {
        if (!canOpenNpc(pl)) {
            return;
        }

        // ===== FLOW MỚI: chỉ ở map 0, 7, 14 =====
        if (pl != null && pl.zone != null && isLamBanhMap(pl.zone.map.mapId)) {
            switch (pl.idMark.getIndexMenu()) {
                case MENU_MAIN_NEW -> {
                    switch (select) {
                        case 0 -> openConfirmBanhTet(pl);
                        case 1 -> openConfirmBanhChung(pl);
                        default -> { }
                    }
                }
                case MENU_CONFIRM_TET -> {
                    if (select == 0) {
                        cookBanhTet(pl);
                    }
                }
                case MENU_CONFIRM_CHUNG -> {
                    if (select == 0) {
                        cookBanhChung(pl);
                    }
                }
                default -> { }
            }
            return;
        }

        // ===== GIỮ NGUYÊN FLOW CŨ =====
        switch (pl.idMark.getIndexMenu()) {
            case 0 -> {
                switch (select) {
                    case 0 ->
                        createOtherMenu(pl, 1, "Chọn loại bánh muốn nấu:",
                                "Nấu\nBánh Dầy",
                                "Nấu\nBánh Chưng",
                                "Từ chối");
                    default -> { }
                }
            }
            case 1 -> {
                switch (select) {
                    case 0: // banh day (cũ)
                        Item comnep = InventoryService.gI().findItemBag(pl, 1546);
                        Item botgao = InventoryService.gI().findItemBag(pl, 1547);
                        Item muoitieu = InventoryService.gI().findItemBag(pl, 1545);
                        Item chalua = InventoryService.gI().findItemBag(pl, 1544);
                        if (comnep != null && botgao != null && muoitieu != null && chalua != null) {
                            InventoryService.gI().subQuantityItemsBag(pl, comnep, 99);
                            InventoryService.gI().subQuantityItemsBag(pl, botgao, 10);
                            InventoryService.gI().subQuantityItemsBag(pl, muoitieu, 10);
                            InventoryService.gI().subQuantityItemsBag(pl, chalua, 1);
                            Item banh_day = ItemService.gI().createNewItem((short) 1542);
                            banh_day.itemOptions.add(new ItemOption(93, 30));
                            InventoryService.gI().addItemBag(pl, banh_day);
                            InventoryService.gI().sendItemBags(pl);
                            Service.gI().sendThongBao(pl, "Bạn nhận được Bánh dày");
                        } else {
                            Service.gI().sendThongBao(pl, "Không đủ nguyên liệu");
                        }
                        break;

                    case 1: // banh chung (cũ)
                        Item comnep1 = InventoryService.gI().findItemBag(pl, 1546);
                        Item dauxanh = InventoryService.gI().findItemBag(pl, 1548);
                        Item thittuoi = InventoryService.gI().findItemBag(pl, 1549);
                        if (comnep1 != null && dauxanh != null && thittuoi != null) {
                            InventoryService.gI().subQuantityItemsBag(pl, comnep1, 99);
                            InventoryService.gI().subQuantityItemsBag(pl, dauxanh, 99);
                            InventoryService.gI().subQuantityItemsBag(pl, thittuoi, 99);
                            Item banh_chung = ItemService.gI().createNewItem((short) 1556);
                            banh_chung.itemOptions.add(new ItemOption(93, 30));
                            InventoryService.gI().addItemBag(pl, banh_chung);
                            InventoryService.gI().sendItemBags(pl);
                            Service.gI().sendThongBao(pl, "Bạn nhận được Bánh chưng");
                        } else {
                            Service.gI().sendThongBao(pl, "Không đủ nguyên liệu");
                        }
                        break;
                }
            }
        }
    }

    // =========================
    // FLOW MỚI: Bánh tét / bánh chưng
    // =========================

    private void openConfirmBanhTet(Player pl) {
        int q748 = getItemQuantity(pl, NL_748);
        int q749 = getItemQuantity(pl, NL_749);
        int q750 = getItemQuantity(pl, NL_750);

        boolean enoughItem = q748 >= REQUIRE_99 && q749 >= REQUIRE_99 && q750 >= REQUIRE_99;
        boolean enoughGold = pl.inventory.gold >= GOLD_BANH_TET;

        StringBuilder sb = new StringBuilder()
                .append(ConstFont.BOLD_GREEN).append("Bạn muốn nấu bánh tét?\n")
                .append(formatRequirement(getItemName(NL_748), q748, REQUIRE_99))
                .append(formatRequirement(getItemName(NL_749), q749, REQUIRE_99))
                .append(formatRequirement(getItemName(NL_750), q750, REQUIRE_99))
                .append(ConstFont.BOLD_RED).append("Giá vàng: ").append(Util.formatNumber(GOLD_BANH_TET)).append("\n");

        if (enoughItem && enoughGold) {
            createOtherMenu(pl, MENU_CONFIRM_TET, sb.toString(), "Nấu\nBánh", "Đóng");
        } else {
            createOtherMenu(pl, MENU_LOCK, sb.toString(), "Đóng");
        }
    }

    private void openConfirmBanhChung(Player pl) {
        int q748 = getItemQuantity(pl, NL_748);
        int q749 = getItemQuantity(pl, NL_749);
        int q750 = getItemQuantity(pl, NL_750);
        int q751 = getItemQuantity(pl, NL_751);

        boolean enoughItem = q748 >= REQUIRE_99 && q749 >= REQUIRE_99 && q750 >= REQUIRE_99 && q751 >= REQUIRE_99;
        boolean enoughGold = pl.inventory.gold >= GOLD_BANH_CHUNG;

        StringBuilder sb = new StringBuilder()
                .append(ConstFont.BOLD_GREEN).append("Bạn muốn nấu bánh chưng?\n")
                .append(formatRequirement(getItemName(NL_748), q748, REQUIRE_99))
                .append(formatRequirement(getItemName(NL_749), q749, REQUIRE_99))
                .append(formatRequirement(getItemName(NL_750), q750, REQUIRE_99))
                .append(formatRequirement(getItemName(NL_751), q751, REQUIRE_99))
                .append(ConstFont.BOLD_RED).append("Giá vàng: ").append(Util.formatNumber(GOLD_BANH_CHUNG)).append("\n");

        if (enoughItem && enoughGold) {
            createOtherMenu(pl, MENU_CONFIRM_CHUNG, sb.toString(), "Nấu\nBánh", "Đóng");
        } else {
            createOtherMenu(pl, MENU_LOCK, sb.toString(), "Đóng");
        }
    }

    private void cookBanhTet(Player pl) {
        if (InventoryService.gI().getCountEmptyBag(pl) < 1) {
            Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ trống!");
            return;
        }

        Item i748 = InventoryService.gI().findItemBag(pl, NL_748);
        Item i749 = InventoryService.gI().findItemBag(pl, NL_749);
        Item i750 = InventoryService.gI().findItemBag(pl, NL_750);

        if (i748 == null || i748.quantity < REQUIRE_99
                || i749 == null || i749.quantity < REQUIRE_99
                || i750 == null || i750.quantity < REQUIRE_99
                || pl.inventory.gold < GOLD_BANH_TET) {
            Service.gI().sendThongBao(pl, "Bạn không đủ nguyên liệu hoặc vàng!");
            return;
        }

        InventoryService.gI().subQuantityItemsBag(pl, i748, REQUIRE_99);
        InventoryService.gI().subQuantityItemsBag(pl, i749, REQUIRE_99);
        InventoryService.gI().subQuantityItemsBag(pl, i750, REQUIRE_99);
        pl.inventory.gold -= GOLD_BANH_TET;

        Item banh = ItemService.gI().createNewItem(ITEM_BANH_TET);
        InventoryService.gI().addItemBag(pl, banh);

        InventoryService.gI().sendItemBags(pl);
        Service.gI().sendMoney(pl);
        Service.gI().sendThongBao(pl, "Bạn đã nhận được " + banh.template.name + "!");
    }

    private void cookBanhChung(Player pl) {
        if (InventoryService.gI().getCountEmptyBag(pl) < 1) {
            Service.gI().sendThongBao(pl, "Hành trang không đủ chỗ trống!");
            return;
        }

        Item i748 = InventoryService.gI().findItemBag(pl, NL_748);
        Item i749 = InventoryService.gI().findItemBag(pl, NL_749);
        Item i750 = InventoryService.gI().findItemBag(pl, NL_750);
        Item i751 = InventoryService.gI().findItemBag(pl, NL_751);

        if (i748 == null || i748.quantity < REQUIRE_99
                || i749 == null || i749.quantity < REQUIRE_99
                || i750 == null || i750.quantity < REQUIRE_99
                || i751 == null || i751.quantity < REQUIRE_99
                || pl.inventory.gold < GOLD_BANH_CHUNG) {
            Service.gI().sendThongBao(pl, "Bạn không đủ nguyên liệu hoặc vàng!");
            return;
        }

        InventoryService.gI().subQuantityItemsBag(pl, i748, REQUIRE_99);
        InventoryService.gI().subQuantityItemsBag(pl, i749, REQUIRE_99);
        InventoryService.gI().subQuantityItemsBag(pl, i750, REQUIRE_99);
        InventoryService.gI().subQuantityItemsBag(pl, i751, REQUIRE_99);
        pl.inventory.gold -= GOLD_BANH_CHUNG;

        Item banh = ItemService.gI().createNewItem(ITEM_BANH_CHUNG);
        InventoryService.gI().addItemBag(pl, banh);

        InventoryService.gI().sendItemBags(pl);
        Service.gI().sendMoney(pl);
        Service.gI().sendThongBao(pl, "Bạn đã nhận được " + banh.template.name + "!");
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
