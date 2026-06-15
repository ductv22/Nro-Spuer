package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.event.EventManager;
import nro.models.item.Item;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.shop.ShopService;

/**
 * Sự kiện 8/3 - Bunnma Rực Rỡ
 * - Rơi hoa hồng (723) 2% từ quái (xử lý ở Mob.java)
 * - 99 hoa (723) có thể:
 *   + Đổi lấy vật phẩm 954 (gán option cố định)
 *   + Tặng để tăng "thiện cảm" (+10 mỗi lần) -> dùng mua trong shop SHOP_BUNNMA_RUC_RO
 *
 * Thiện cảm: dùng biến player.eventPointType1 (đã có sẵn và được lưu DB theo dataArray).
 */
public class BunnmaRucRo extends Npc {

    // Menu id riêng cho NPC này (tránh trùng các menu khác)
    private static final int MENU_MAIN = 83088;

    private static final int ROSE_ID = 723;
    private static final int ROSE_NEED = 99;
    private static final int REWARD_ID = 954;

    // Dùng thiện cảm để mua đồ
    private static final String SHOP_TAG = "SHOP_BUNNMA_RUC_RO";

    public BunnmaRucRo(int mapId, int status, int cx, int cy, int tempId, int avatar) {
        super(mapId, status, cx, cy, tempId, avatar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }

        if (!EventManager.INTERNATIONAL_WOMANS_DAY) {
            createOtherMenu(player, ConstNpc.BASE_MENU,
                    "Sự kiện 8/3 hiện đang tắt!",
                    "Đóng");
            return;
        }

        int thienCam = player.eventPointType1;
        String text = "SỰ KIỆN 8/3\n"
                + "- Hoa hồng rơi từ quái ở tất cả các map\n"
                + "- Đổi 99 hoa hồng lấy quà hoặc tặng để tăng thiện cảm\n\n"
                + "Thiện cảm hiện tại: " + thienCam + "\n"
                + "Tặng 99 hoa hồng: +10 thiện cảm\n"
                + "Thiện cảm dùng để mua trong shop.";

        createOtherMenu(player, MENU_MAIN, text,
                "Đổi quà\n(99 hoa)",
                "Tặng hoa\n(+10 thiện cảm)",
                "Shop\nThiện cảm",
                "Đóng");
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (!canOpenNpc(player)) {
            return;
        }

        // Nếu event đã tắt mà player vẫn đang mở menu -> chặn luôn
        if (!EventManager.INTERNATIONAL_WOMANS_DAY) {
            Service.gI().sendThongBao(player, "Sự kiện 8/3 hiện đang tắt!");
            return;
        }

        if (player.idMark.getIndexMenu() == MENU_MAIN) {
            switch (select) {
                case 0 -> doiQua(player);
                case 1 -> tangHoa(player);
                case 2 -> ShopService.gI().opendShop(player, SHOP_TAG, false);
                default -> {
                }
            }
        }
    }

    private void doiQua(Player player) {
        // Check hành trang trống trước
        if (InventoryService.gI().getCountEmptyBag(player) == 0) {
            Service.gI().sendThongBao(player, "Hành trang đã đầy");
            return;
        }

        Item rose = InventoryService.gI().findItemBag(player, ROSE_ID);
        if (rose == null || rose.quantity < ROSE_NEED) {
            Service.gI().sendThongBao(player, "Bạn cần đủ " + ROSE_NEED + " bông hồng để đổi!");
            return;
        }

        // Trừ 99 hoa
        InventoryService.gI().subQuantityItemsBag(player, rose, ROSE_NEED);

        // Tạo quà 954 + option cố định
        Item reward = ItemService.gI().createNewItem((short) REWARD_ID);
        reward.itemOptions.add(new Item.ItemOption(50, 15));
        reward.itemOptions.add(new Item.ItemOption(77, 15));
        reward.itemOptions.add(new Item.ItemOption(103, 15));
        reward.itemOptions.add(new Item.ItemOption(101, 15));
        reward.itemOptions.add(new Item.ItemOption(236, 15));
        reward.itemOptions.add(new Item.ItemOption(93, 7));

        InventoryService.gI().addItemBag(player, reward);
        InventoryService.gI().sendItemBags(player);

        Service.gI().sendThongBao(player, "Bạn nhận được " + reward.template.name + "!");
    }

    private void tangHoa(Player player) {
        Item rose = InventoryService.gI().findItemBag(player, ROSE_ID);
        if (rose == null || rose.quantity < ROSE_NEED) {
            Service.gI().sendThongBao(player, "Bạn cần đủ " + ROSE_NEED + " bông hồng để tặng!");
            return;
        }

        // Trừ 99 hoa
        InventoryService.gI().subQuantityItemsBag(player, rose, ROSE_NEED);
        InventoryService.gI().sendItemBags(player);

        // +10 thiện cảm (dùng eventPointType1)
        player.eventPointType1 += 10;

        Service.gI().sendThongBao(player,
                "Cảm ơn bạn đã tặng hoa! +10 thiện cảm. Hiện tại: " + player.eventPointType1);
    }
}
