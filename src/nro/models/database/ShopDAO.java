package nro.models.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import nro.models.item.Item;
import nro.models.services.ItemService;
import nro.models.shop.ItemShop;
import nro.models.shop.Shop;
import nro.models.shop.TabShop;
import nro.models.utils.Logger;

public class ShopDAO {

    public static List<Shop> getShops(Connection con) {
        List<Shop> shops = new ArrayList<>();
        Map<Integer, Shop> shopById = new LinkedHashMap<>();
        Map<Integer, TabShop> tabById = new LinkedHashMap<>();
        try {
            // FIX(RELOAD): load theo từng bước, đóng ResultSet/Statement ngay sau mỗi truy vấn
            // để tránh lỗi "No operations allowed after statement closed" ở lần reload đầu.
            try (PreparedStatement ps = con.prepareStatement("select * from shop order by npc_id asc, id asc");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Shop shop = new Shop();
                    shop.id = rs.getInt("id");
                    shop.npcId = rs.getByte("npc_id");
                    shop.tagName = rs.getString("tag_name");
                    shop.typeShop = rs.getByte("type_shop");
                    if (rs.wasNull()) {
                        // FIX(HUNG_VUONG_SHOP_TYPE): 2 shop event mới có thể đang để NULL type_shop trong SQL.
                        // Suy ra type theo tag để không cần sửa tay dữ liệu mới vẫn mở đúng giao diện.
                        if ("BULMA_BUNNY_DOI_DIEM".equals(shop.tagName)) {
                            shop.typeShop = 3;
                        } else if ("CHI_CHI_HUNG_VUONG".equals(shop.tagName)) {
                            shop.typeShop = 0;
                        }
                    }
                    shops.add(shop);
                    shopById.put(shop.id, shop);
                }
            }

            try (PreparedStatement ps = con.prepareStatement("select * from tab_shop order by shop_id asc, id asc");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Shop shop = shopById.get(rs.getInt("shop_id"));
                    if (shop == null) {
                        continue;
                    }
                    TabShop tab = new TabShop();
                    tab.shop = shop;
                    tab.id = rs.getInt("id");
                    tab.name = rs.getString("name").replaceAll("<>", "\n");
                    shop.tabShops.add(tab);
                    tabById.put(tab.id, tab);
                }
            }

            Map<Integer, ItemShop> itemById = new LinkedHashMap<>();
            try (PreparedStatement ps = con.prepareStatement("select * from item_shop where is_sell = 1 order by tab_id asc, create_time desc, id asc");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int rawTabId = rs.getInt("tab_id");
                    int tabId = resolveTabId(rawTabId);
                    TabShop tab = tabById.get(tabId);
                    if (tab == null) {
                        continue;
                    }
                    ItemShop itemShop = new ItemShop();
                    itemShop.tabShop = tab;
                    itemShop.id = rs.getInt("id");
                    short tempId = rs.getShort("temp_id");
                    itemShop.temp = ItemService.gI().getTemplate(tempId);
                    if (itemShop.temp == null) {
                        Logger.error("[ShopDAO] Bỏ qua item_shop id=" + itemShop.id + " vì temp_id=" + tempId + " không tồn tại trong item_template\n");
                        continue;
                    }
                    itemShop.isNew = rs.getBoolean("is_new");
                    itemShop.cost = rs.getInt("cost");
                    itemShop.iconSpec = rs.getInt("icon_spec");
                    itemShop.typeSell = rs.getByte("type_sell");
                    tab.itemShops.add(itemShop);
                    itemById.put(itemShop.id, itemShop);
                }
            }

            try (PreparedStatement ps = con.prepareStatement("select * from item_shop_option order by item_shop_id asc, id asc");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ItemShop itemShop = itemById.get(rs.getInt("item_shop_id"));
                    if (itemShop == null) {
                        continue;
                    }
                    itemShop.options.add(new Item.ItemOption(rs.getInt("option_id"), rs.getInt("param")));
                }
            }

            bridgeUronSkillTabs(shopById);
        } catch (Exception e) {
            Logger.logException(ShopDAO.class, e);
        }
        return shops;
    }

    /**
     * FIX(URON_SKILL_BRIDGE): dữ liệu hiện tại đang lưu sách kỹ năng của Uron ở
     * tab 41/42/43 (shop QUY_LAO), trong khi shop URON thật lại dùng tab 10/11/12.
     *
     * Khi đó UI của Uron vẫn hiện 3 tab "Sách Võ/Chưởng/Đặc biệt" nhưng mỗi tab trắng
     * vì tab 10/11/12 không có item_shop nào. Ta chỉ clone runtime từ 41/42/43 sang
     * 10/11/12 nếu các tab của Uron đang rỗng, để:
     * - Uron bán trực tiếp bằng ngọc như shop thường
     * - Quy Lão vẫn giữ nguyên shop học kỹ năng bằng tiềm năng
     * - không cần sửa SQL tay và không làm lây logic giữa 2 NPC
     */
    private static void bridgeUronSkillTabs(Map<Integer, Shop> shopById) {
        if (shopById == null || shopById.isEmpty()) {
            return;
        }

        Shop uronShop = null;
        Shop quyLaoShop = null;
        for (Shop shop : shopById.values()) {
            if (shop == null || shop.tagName == null) {
                continue;
            }
            if ("URON".equals(shop.tagName)) {
                uronShop = shop;
            } else if ("QUY_LAO".equals(shop.tagName)) {
                quyLaoShop = shop;
            }
        }
        if (uronShop == null || quyLaoShop == null) {
            return;
        }

        copyTabItemsIfNeeded(uronShop, 10, quyLaoShop, 41);
        copyTabItemsIfNeeded(uronShop, 11, quyLaoShop, 42);
        copyTabItemsIfNeeded(uronShop, 12, quyLaoShop, 43);
    }

    private static void copyTabItemsIfNeeded(Shop targetShop, int targetTabId, Shop sourceShop, int sourceTabId) {
        TabShop targetTab = findTab(targetShop, targetTabId);
        TabShop sourceTab = findTab(sourceShop, sourceTabId);
        if (targetTab == null || sourceTab == null) {
            return;
        }
        if (targetTab.itemShops != null && !targetTab.itemShops.isEmpty()) {
            return;
        }
        if (sourceTab.itemShops == null || sourceTab.itemShops.isEmpty()) {
            return;
        }

        for (ItemShop sourceItem : sourceTab.itemShops) {
            ItemShop clone = new ItemShop(sourceItem);
            clone.tabShop = targetTab;
            targetTab.itemShops.add(clone);
        }
    }

    private static TabShop findTab(Shop shop, int tabId) {
        if (shop == null || shop.tabShops == null) {
            return null;
        }
        for (TabShop tab : shop.tabShops) {
            if (tab != null && tab.id == tabId) {
                return tab;
            }
        }
        return null;
    }

    public static int resolveTabId(int rawTabId) {
        // FIX(QUY_LAO_RUNTIME_TAB): 41/42/43 đang là tab thật của shop học kỹ năng Quy Lão.
        // Nếu ép toàn cục về 10/11/12 thì item của QUY_LAO sẽ không gắn được vào tab_shop tương ứng,
        // dẫn tới shop trắng hoàn toàn. Uron đã được phân nhánh riêng theo tagName trong Shop.java,
        // nên ở tầng DAO phải giữ nguyên tab_id như dữ liệu đang lưu.
        return rawTabId;
    }

    public static int resolveStorageTabId(int selectedTabId) {
        // FIX(QUY_LAO_STORAGE_TAB): giữ nguyên tab_id khi làm việc với panel/DB để không làm lệch
        // giữa tab_shop và item_shop của shop Quy Lão.
        return selectedTabId;
    }
}
