package nro.models.npc_list;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import nro.models.event.EventManager;
import nro.models.item.Item;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.utils.Util;

/**
 * NPC Cây Treo Đèn Trung Thu (id 80).
 * - Cần 1 vật phẩm đèn id 1311 để treo.
 * - Mỗi lần treo trừ đúng 1 đèn, nhận 1 phần thưởng ngẫu nhiên.
 */
public class CayTreoDenTrungThu extends Npc {

    private static final int MENU_TREO_DEN = 8001;
    private static final int ITEM_DEN = 1311;
    private static final int NEED_DEN = 1;
    private static final long COOLDOWN_MS = 800L;

    private static final int[] ITEM_SO_LUONG_5_20 = {1150, 1151};
    private static final int[] CAI_TRANG_15_35 = {1779, 1780, 1781, 1782, 1783, 1784, 1785, 1786};
    private static final int[] VAT_PHAM_5_15 = {1789, 1765, 1766, 1767, 1768, 1769, 1770, 1771};
    private static final int[] ITEM_SO_LUONG_10_20 = {457, 1819};

    private static final ConcurrentMap<Long, Long> LAST_TREO_DEN = new ConcurrentHashMap<>();

    public CayTreoDenTrungThu(int mapId, int status, int cx, int cy, int tempId, int avatar) {
        super(mapId, status, cx, cy, tempId, avatar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }
        if (!EventManager.TRUNG_THU) {
            createOtherMenu(player, MENU_TREO_DEN,
                    "Sự kiện Trung Thu chưa mở, hãy quay lại sau nhé.",
                    "Đóng");
            return;
        }

        Item den = InventoryService.gI().findItemBag(player, ITEM_DEN);
        if (den == null || den.quantity < NEED_DEN) {
            createOtherMenu(player, MENU_TREO_DEN,
                    "Ngươi cần có ít nhất 1 đèn Trung Thu để treo đèn.",
                    "Từ chối");
            return;
        }

        createOtherMenu(player, MENU_TREO_DEN,
                "Ngươi có muốn treo 1 đèn Trung Thu để nhận quà không?",
                "Treo\nđèn",
                "Từ chối");
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (player == null || player.idMark.getIndexMenu() != MENU_TREO_DEN || select != 0) {
            return;
        }
        if (!canOpenNpc(player)) {
            return;
        }
        if (!EventManager.TRUNG_THU) {
            Service.gI().sendThongBao(player, "Sự kiện Trung Thu đã kết thúc.");
            return;
        }
        treoDen(player);
    }

    private void treoDen(Player player) {
        long now = System.currentTimeMillis();
        Long last = LAST_TREO_DEN.get(player.id);
        if (last != null && now - last < COOLDOWN_MS) {
            Service.gI().sendThongBao(player, "Thao tác quá nhanh, vui lòng thử lại sau.");
            return;
        }
        LAST_TREO_DEN.put(player.id, now);

        Item den = InventoryService.gI().findItemBag(player, ITEM_DEN);
        if (den == null || den.quantity < NEED_DEN) {
            Service.gI().sendThongBao(player, "Bạn không có đèn Trung Thu để treo.");
            return;
        }

        if (InventoryService.gI().getCountEmptyBag(player) < 1) {
            Service.gI().sendThongBao(player, "Hành trang không đủ chỗ trống.");
            return;
        }

        Item reward = createReward();
        if (reward == null || reward.template == null) {
            Service.gI().sendThongBao(player, "Không thể tạo phần thưởng lúc này.");
            return;
        }

        // Trừ đèn trước, nếu add item thất bại sẽ hoàn lại 1 đèn để tránh mất vật phẩm.
        InventoryService.gI().subQuantityItemsBag(player, den, NEED_DEN);

        if (!InventoryService.gI().addItemBag(player, reward)) {
            InventoryService.gI().addItemBag(player, ItemService.gI().createNewItem((short) ITEM_DEN, NEED_DEN));
            InventoryService.gI().sendItemBags(player);
            Service.gI().sendThongBao(player, "Không thể nhận quà lúc này, đèn đã được hoàn lại.");
            return;
        }

        InventoryService.gI().sendItemBags(player);
        Service.gI().sendThongBao(player,
                "Treo đèn thành công, bạn nhận được " + reward.template.name + " x" + reward.quantity + "!");
    }

    private Item createReward() {
        // 20 vật phẩm trong pool: 1150-1151, 1779-1786, 1789/1765-1771, 457/1819.
        int roll = Util.nextInt(1, ITEM_SO_LUONG_5_20.length + CAI_TRANG_15_35.length
                + VAT_PHAM_5_15.length + ITEM_SO_LUONG_10_20.length);

        if (roll <= ITEM_SO_LUONG_5_20.length) {
            int itemId = ITEM_SO_LUONG_5_20[roll - 1];
            Item item = ItemService.gI().createNewItem((short) itemId, Util.nextInt(5, 20));
            item.itemOptions.add(new Item.ItemOption(30, 0));
            return item;
        }
        roll -= ITEM_SO_LUONG_5_20.length;

        if (roll <= CAI_TRANG_15_35.length) {
            int itemId = CAI_TRANG_15_35[roll - 1];
            Item item = ItemService.gI().createNewItem((short) itemId, 1);
            addStatOptions(item, 15, 35);
            return item;
        }
        roll -= CAI_TRANG_15_35.length;

        if (roll <= VAT_PHAM_5_15.length) {
            int itemId = VAT_PHAM_5_15[roll - 1];
            Item item = ItemService.gI().createNewItem((short) itemId, 1);
            addStatOptions(item, 5, 15);
            return item;
        }
        roll -= VAT_PHAM_5_15.length;

        int itemId = ITEM_SO_LUONG_10_20[roll - 1];
        Item item = ItemService.gI().createNewItem((short) itemId, Util.nextInt(10, 20));
        item.itemOptions.add(new Item.ItemOption(30, 0));
        return item;
    }

    private void addStatOptions(Item item, int min, int max) {
        item.itemOptions.add(new Item.ItemOption(50, Util.nextInt(min, max)));
        item.itemOptions.add(new Item.ItemOption(77, Util.nextInt(min, max)));
        item.itemOptions.add(new Item.ItemOption(103, Util.nextInt(min, max)));
        item.itemOptions.add(new Item.ItemOption(231, Util.nextInt(min, max)));
        item.itemOptions.add(new Item.ItemOption(210, 2));
        item.itemOptions.add(new Item.ItemOption(30, 0));
    }
}
