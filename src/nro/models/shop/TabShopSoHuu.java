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

public class TabShopSoHuu extends TabShop {

    public TabShopSoHuu(TabShop tabShop, Player player) {
        this.itemShops = new ArrayList<>();
        this.shop = tabShop.shop;
        this.id = tabShop.id;
        this.name = tabShop.name + BagesTemplate.listEffect(player).size();

        for (ItemShop itemShop : tabShop.itemShops) {
            if (itemShop.temp.gender == player.gender || itemShop.temp.gender > 2) {
                boolean shouldAdd = false;
                for (Integer i : BagesTemplate.listEffect(player)) {
                    if (itemShop.temp.id == i) {
                        shouldAdd = true;
                        break;
                    }
                }
                if (shouldAdd) {
                    ItemShop displayItem = new ItemShop(itemShop);
                    displayItem.options.clear();

                    List<Item.ItemOption> badgeOptions = BagesTemplate.cloneOptionsByIdItem(itemShop.temp.id);
                    boolean hasExpireOption = false;
                    int dayLeft = BadgesTaskService.sendDay(player, BagesTemplate.fineIdEffectbyIdItem(itemShop.temp.id));
                    for (Item.ItemOption option : badgeOptions) {
                        if (option.optionTemplate.id == 93) {
                            displayItem.options.add(new Item.ItemOption(93, dayLeft));
                            hasExpireOption = true;
                        } else if (option.optionTemplate.id != 220) {
                            displayItem.options.add(option);
                        }
                    }
                    if (!hasExpireOption) {
                        displayItem.options.add(new Item.ItemOption(93, dayLeft));
                    }

                    this.itemShops.add(displayItem);
                }
            }
        }
    }
}
