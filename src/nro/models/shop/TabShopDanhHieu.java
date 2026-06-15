package nro.models.shop;

import nro.models.item.Item;
import nro.models.player.Player;
import nro.models.player_badges.BagesTemplate;
import nro.models.task.BadgesTaskService;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class TabShopDanhHieu extends TabShop {

    public TabShopDanhHieu(TabShop tabShop, Player player) {
        this.itemShops = new ArrayList<>();
        this.shop = tabShop.shop;
        this.id = tabShop.id;
        this.name = tabShop.name;

        for (ItemShop itemShop : tabShop.itemShops) {
            if (itemShop.temp.gender == player.gender || itemShop.temp.gender > 2) {
                boolean shouldAdd = true;
                for (Integer i : BagesTemplate.listEffect(player)) {
                    if (itemShop.temp.id == i) {
                        shouldAdd = false;
                        break;
                    }
                }

                if (shouldAdd) {
                    ItemShop displayItem = new ItemShop(itemShop);
                    displayItem.options.clear();

                    List<Item.ItemOption> badgeOptions = BagesTemplate.cloneOptionsByIdItem(itemShop.temp.id);
                    for (Item.ItemOption option : badgeOptions) {
                        if (option.optionTemplate.id != 220) {
                            displayItem.options.add(option);
                        }
                    }

                    int percent = BadgesTaskService.sendPercenBadgesTask(player, BagesTemplate.fineIdEffectbyIdItem(itemShop.temp.id));
                    displayItem.options.add(new Item.ItemOption(220, percent));

                    this.itemShops.add(displayItem);
                }
            }
        }
    }
}
