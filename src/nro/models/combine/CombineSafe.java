package nro.models.combine;

import java.util.List;
import nro.models.item.Item;
import nro.models.player.Inventory;
import nro.models.player.Player;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;

public final class CombineSafe {

    private CombineSafe() {
    }

    public static boolean canAddAfterConsumes(Player player, Item reward, Object... consumes) {
        if (player == null || player.inventory == null || reward == null || reward.template == null || reward.quantity <= 0) {
            return false;
        }
        if (reward.template.type == 9) {
            return player.inventory.gold + (long) reward.quantity <= Inventory.LIMIT_GOLD;
        }
        List<Item> previewBag = InventoryService.gI().copyItemsBag(player);
        if (consumes != null) {
            for (int i = 0; i + 1 < consumes.length; i += 2) {
                if (!(consumes[i] instanceof Item) || !(consumes[i + 1] instanceof Integer)) {
                    return false;
                }
                Item consumeItem = (Item) consumes[i];
                int consumeQuantity = (Integer) consumes[i + 1];
                if (!consumePreview(player, previewBag, consumeItem, consumeQuantity)) {
                    return false;
                }
            }
        }
        return InventoryService.gI().addItemList(previewBag, ItemService.gI().copyItem(reward));
    }

    public static boolean canAddAfterConsumeIds(Player player, Item reward, int... itemIdQuantityPairs) {
        if (player == null || player.inventory == null || reward == null || reward.template == null || reward.quantity <= 0) {
            return false;
        }
        if (reward.template.type == 9) {
            return player.inventory.gold + (long) reward.quantity <= Inventory.LIMIT_GOLD;
        }
        if (itemIdQuantityPairs == null || itemIdQuantityPairs.length % 2 != 0) {
            return false;
        }
        List<Item> previewBag = InventoryService.gI().copyItemsBag(player);
        for (int i = 0; i < itemIdQuantityPairs.length; i += 2) {
            if (!consumePreviewByItemId(previewBag, itemIdQuantityPairs[i], itemIdQuantityPairs[i + 1])) {
                return false;
            }
        }
        return InventoryService.gI().addItemList(previewBag, ItemService.gI().copyItem(reward));
    }

    private static boolean consumePreview(Player player, List<Item> previewBag, Item consumeItem, int consumeQuantity) {
        if (consumeItem == null || consumeQuantity <= 0 || player.inventory.itemsBag == null) {
            return false;
        }
        for (int i = 0; i < player.inventory.itemsBag.size(); i++) {
            if (player.inventory.itemsBag.get(i) == consumeItem) {
                Item previewItem = previewBag.get(i);
                if (previewItem == null || !previewItem.isNotNullItem() || previewItem.quantity < consumeQuantity) {
                    return false;
                }
                previewItem.quantity -= consumeQuantity;
                if (previewItem.quantity <= 0) {
                    previewBag.set(i, ItemService.gI().createItemNull());
                }
                return true;
            }
        }
        return false;
    }

    private static boolean consumePreviewByItemId(List<Item> previewBag, int itemId, int quantityToRemove) {
        if (quantityToRemove <= 0) {
            return false;
        }
        for (int i = 0; i < previewBag.size() && quantityToRemove > 0; i++) {
            Item previewItem = previewBag.get(i);
            if (previewItem != null && previewItem.isNotNullItem() && previewItem.template != null && previewItem.template.id == itemId) {
                int remove = Math.min(previewItem.quantity, quantityToRemove);
                previewItem.quantity -= remove;
                quantityToRemove -= remove;
                if (previewItem.quantity <= 0) {
                    previewBag.set(i, ItemService.gI().createItemNull());
                }
            }
        }
        return quantityToRemove <= 0;
    }
}
