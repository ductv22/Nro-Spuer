package nro.models.npc_list;

import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.item.Item;

/**
 * NPC sự kiện 8/3
 * - Đổi 99 vật phẩm 723 -> nhận vật phẩm 954 (kèm option cố định)
 */
public class InternationalWomensDayNpc extends Npc {

    private static final int MENU_TANG_HOA = 8303;

    private static final int ITEM_HOA_83 = 723;
    private static final int ITEM_QUA_83 = 954;
    private static final int NEED_HOA = 99;

    public InternationalWomensDayNpc(int mapId, int status, int cx, int cy, int tempId, int avatar) {
        super(mapId, status, cx, cy, tempId, avatar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (canOpenNpc(player)) {
            String text = "|7|SỰ KIỆN 8/3\n"
                    + "|7|Gom đủ " + NEED_HOA + " vật phẩm (#" + ITEM_HOA_83 + ") để đổi quà\n"
                    + "|2|Chọn: Tặng hoa";
            this.createOtherMenu(player, MENU_TANG_HOA, text, "Tặng hoa", "Đóng");
        }
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (player == null) {
            return;
        }
        if (player.idMark.getIndexMenu() == MENU_TANG_HOA) {
            if (select != 0) {
                return;
            }

            if (InventoryService.gI().getCountEmptyBag(player) < 1) {
                Service.gI().sendThongBao(player, "Hành trang không đủ chỗ trống");
                return;
            }

            Item hoa = InventoryService.gI().findItemBagById(player, ITEM_HOA_83);
            if (hoa == null || hoa.quantity < NEED_HOA) {
                Service.gI().sendThongBao(player, "Bạn cần đủ " + NEED_HOA + " hoa (" + ITEM_HOA_83 + ") để tặng");
                return;
            }

            // Trừ 99 hoa
            InventoryService.gI().subQuantityItemsBag(player, hoa, NEED_HOA);

            // Tạo quà 954 + option cố định
            Item gift = ItemService.gI().createNewItem((short) ITEM_QUA_83, 1);
            gift.itemOptions.add(new Item.ItemOption(50, 15));
            gift.itemOptions.add(new Item.ItemOption(77, 15));
            gift.itemOptions.add(new Item.ItemOption(103, 15));
            gift.itemOptions.add(new Item.ItemOption(101, 15));
            gift.itemOptions.add(new Item.ItemOption(236, 15));
            gift.itemOptions.add(new Item.ItemOption(93, 7));

            // Thêm vào hành trang
            if (!InventoryService.gI().addItemBag(player, gift)) {
                // Nếu add fail (hiếm) -> hoàn lại hoa
                Item back = ItemService.gI().createNewItem((short) ITEM_HOA_83, NEED_HOA);
                InventoryService.gI().addItemBag(player, back);
                Service.gI().sendThongBao(player, "Không thể nhận quà lúc này, vui lòng thử lại");
                InventoryService.gI().sendItemBags(player);
                return;
            }

            InventoryService.gI().sendItemBags(player);
            Service.gI().sendThongBao(player, "Bạn đã tặng hoa thành công và nhận được quà 8/3!");
        }
    }
}
