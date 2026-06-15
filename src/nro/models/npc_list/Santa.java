package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.shop.ShopService;
import nro.models.services_func.Input;
import nro.models.services.InventoryService;

public class Santa extends Npc {

    private static final String ACTION_SHOP = "SHOP";
    private static final String ACTION_DISCOUNT = "DISCOUNT";
    private static final String ACTION_EXPAND_BAG = "EXPAND_BAG";
    private static final String ACTION_GIFTCODE = "GIFTCODE";
    private static final String ACTION_GOLD_LOCK_SHOP = "GOLD_LOCK_SHOP";
    private static final String ACTION_DA_NGU_SAC_SHOP = "DA_NGU_SAC_SHOP";
    private static final String ACTION_HEAD = "HEAD";
    private static final String ACTION_TITLE = "TITLE";

    public Santa(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }
        List<String> menuTexts = buildMenuTexts(player);
        createOtherMenu(player, ConstNpc.BASE_MENU,
                "Xin chào, ta có một số vật phẩm đặc biệt cậu có muốn xem không?", menuTexts.toArray(new String[0]));
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (!canOpenNpc(player)) {
            return;
        }
        if (this.mapId != 5 && this.mapId != 13 && this.mapId != 20) {
            return;
        }
        if (!player.idMark.isBaseMenu()) {
            return;
        }

        List<String> actions = buildMenuActions(player);
        if (select < 0 || select >= actions.size()) {
            return;
        }

        switch (actions.get(select)) {
            case ACTION_SHOP -> ShopService.gI().opendShop(player, "SANTA", false);
            case ACTION_DISCOUNT -> ShopService.gI().opendShop(player, "SANTA_GIAM_GIA_1", false);
            case ACTION_EXPAND_BAG -> ShopService.gI().opendShop(player, "SANTA_MO_RONG_HANH_TRANG", false);
            case ACTION_GIFTCODE -> Input.gI().createFormGiftCode(player);
            case ACTION_GOLD_LOCK_SHOP -> ShopService.gI().opendShop(player, "SANTA_HAN_SU_DUNG", false);
            case ACTION_DA_NGU_SAC_SHOP -> ShopService.gI().opendShop(player, "SANTA_DNS", false);
            case ACTION_HEAD -> ShopService.gI().opendShop(player, "SANTA_HEAD", false);
            case ACTION_TITLE -> ShopService.gI().opendShop(player, "SANTA_DANH_HIEU", false);
        }
    }

    private List<String> buildMenuTexts(Player player) {
        List<String> menuTexts = new ArrayList<>(Arrays.asList(
                "Cửa hàng",
                "Mở rộng\nHành trang\nRương đồ",
                "Nhập mã\nquà tặng",
                "Cửa hàng\nThỏi Vàng Khoá",
                "Cửa hàng\nĐá Ngũ Sắc",
                "Tiệm\nHớt tóc",
                "Danh\nhiệu"
        ));
        if (hasDiscountCoupon(player)) {
            menuTexts.add(1, "Giảm giá\n80%");
        }
        return menuTexts;
    }

    private List<String> buildMenuActions(Player player) {
        List<String> actions = new ArrayList<>(Arrays.asList(
                ACTION_SHOP,
                ACTION_EXPAND_BAG,
                ACTION_GIFTCODE,
                ACTION_GOLD_LOCK_SHOP,
                ACTION_DA_NGU_SAC_SHOP,
                ACTION_HEAD,
                ACTION_TITLE
        ));
        if (hasDiscountCoupon(player)) {
            actions.add(1, ACTION_DISCOUNT);
        }
        return actions;
    }

    private boolean hasDiscountCoupon(Player player) {
        Item pGG = InventoryService.gI().findItem(player.inventory.itemsBag, 459);
        return pGG != null && pGG.quantity >= 1;
    }
}
