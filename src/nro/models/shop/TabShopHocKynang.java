package nro.models.shop;

import java.util.ArrayList;
import java.util.List;
import nro.models.item.Item;
import nro.models.player.Player;
import nro.models.shop.ItemShop;
import nro.models.shop.TabShop;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class TabShopHocKynang extends TabShop {

    public TabShopHocKynang(TabShop tabShop, Player player) {
        this.itemShops = new ArrayList<>();
        this.shop = tabShop.shop;
        this.id = tabShop.id;
        this.name = tabShop.name;

        for (ItemShop itemShop : tabShop.itemShops) {
            if (itemShop.temp.gender == player.gender || itemShop.temp.gender > 2) {
                boolean shouldAdd = true;
                for (Integer i : player.BoughtSkill) { // check xem co ki nang chua
                    if (itemShop.temp.id == i) {
                        shouldAdd = false;
                        break;
                    }
                }
                if (shouldAdd) {
                    this.itemShops.add(new ItemShop(itemShop));
                }
            }
        }

        // FIX(LEARN_SKILL_SHOP_FALLBACK): dữ liệu BoughtSkill cũ từ shop skill trước đây
        // có thể làm ẩn sạch toàn bộ sách của Quy Lão. Nếu lọc xong mà tab bị trắng,
        // fallback về danh sách theo giới tính để người chơi vẫn nhìn thấy sách và phần
        // kiểm tra hợp lệ sẽ để learnKyNang(...) xử lý ở bước mua.
        if (this.itemShops.isEmpty()) {
            for (ItemShop itemShop : tabShop.itemShops) {
                if (itemShop.temp.gender == player.gender || itemShop.temp.gender > 2) {
                    this.itemShops.add(new ItemShop(itemShop));
                }
            }
        }
    }
}
