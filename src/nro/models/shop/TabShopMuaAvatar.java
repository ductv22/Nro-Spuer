package nro.models.shop;

import nro.models.player.Player;
import java.util.ArrayList;
import java.util.List;
import nro.models.services.InventoryService;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class TabShopMuaAvatar extends TabShop {

    private final int[] listDauThan = {293, 294, 295, 296, 297, 298, 299, 596, 597, 598};

    public TabShopMuaAvatar(TabShop tabShop, Player player) {
        this.itemShops = new ArrayList<>();
        this.shop = tabShop.shop;
        this.id = tabShop.id;
        this.name = tabShop.name;

        int dauCanBuyId = idDauCanBuy(player);

        boolean hasBongTai = InventoryService.gI().findItemBongTai(player);

        for (ItemShop itemShop : tabShop.itemShops) {
            if (itemShop.temp.gender == player.gender || itemShop.temp.gender == 3) {
                boolean isInListDauThan = false;
                for (int id : listDauThan) {
                    if (itemShop.temp.id == id) {
                        isInListDauThan = true;
                        break;
                    }
                }
                if (!isInListDauThan || itemShop.temp.id == dauCanBuyId) {
                    this.itemShops.add(new ItemShop(itemShop));
                }
            }
        }
    }

    public int idDauCanBuy(Player player) {
        // FIX(URON_SHOP): tab shop id 19 của URON cũng đi qua TabShopMuaAvatar.
        // Trước đây level cây đậu = 0 hoặc player.magicTree null sẽ ném exception,
        // làm toàn bộ shop NPC 16 không mở được. Chỉ cần trả về hạt mặc định để
        // giữ nguyên các chức năng khác và không làm crash packet mở shop.
        if (player == null || player.magicTree == null) {
            return listDauThan[0];
        }
        int level = player.magicTree.level;
        if (level >= 10) {
            return listDauThan[9];
        }
        if (level <= 0) {
            return listDauThan[0];
        }
        return listDauThan[level];
    }
}
