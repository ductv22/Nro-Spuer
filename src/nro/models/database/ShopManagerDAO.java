package nro.models.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import nro.models.data.LocalManager;
import nro.models.player_system.Template;
import nro.models.services.ItemService;

public final class ShopManagerDAO {

    public static final class ShopInfo {
        public int shopId;
        public int npcId;
        public String tagName;
        public int typeShop;
        public String displayName;

        @Override
        public String toString() {
            return displayName;
        }
    }

    public static final class ItemTemplateInfo {
        public int id;
        public String name;
        public int type;
        public int gender;
    }

    public static final class OptionTemplateInfo {
        public int id;
        public String name;
    }

    public static final class TabInfo {
        public int tabId;
        public int shopId;
        public String name;
        public int storageTabId;

        @Override
        public String toString() {
            return "id=" + tabId + " - " + name;
        }
    }

    public static final class ItemOptionRow {
        public int optionId;
        public String optionName;
        public int param;
    }

    public static final class ShopItemRow {
        public int itemShopId;
        public int tabId;
        public int storageTabId;
        public int tempId;
        public String itemName;
        public int iconId;
        public boolean isNew;
        public boolean isSell;
        public int typeSell;
        public int cost;
        public int iconSpec;
        public final List<ItemOptionRow> options = new ArrayList<>();
    }

    private ShopManagerDAO() {
    }

    public static List<ShopInfo> listShops() throws Exception {
        List<ShopInfo> rows = new ArrayList<>();
        try (Connection connection = LocalManager.getConnection();
             PreparedStatement ps = connection.prepareStatement("select * from shop order by npc_id asc, id asc");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ShopInfo row = new ShopInfo();
                row.shopId = rs.getInt("id");
                row.npcId = rs.getInt("npc_id");
                row.tagName = rs.getString("tag_name");
                row.typeShop = rs.getInt("type_shop");
                row.displayName = "[" + row.shopId + "] " + row.tagName + " | npc=" + row.npcId;
                rows.add(row);
            }
        }
        return rows;
    }

    public static List<TabInfo> listTabs(int shopId) throws Exception {
        List<TabInfo> rows = new ArrayList<>();
        try (Connection connection = LocalManager.getConnection();
             PreparedStatement ps = connection.prepareStatement("select * from tab_shop where shop_id = ? order by id asc")) {
            ps.setInt(1, shopId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TabInfo row = new TabInfo();
                    row.tabId = rs.getInt("id");
                    row.shopId = rs.getInt("shop_id");
                    row.name = normalizeTabName(rs.getString("name"));
                    row.storageTabId = resolveStorageTabId(row.tabId);
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    public static List<ShopItemRow> listItemsByTab(int tabId) throws Exception {
        int storageTabId = resolveStorageTabId(tabId);
        List<ShopItemRow> rows = new ArrayList<>();
        try (Connection connection = LocalManager.getConnection();
             PreparedStatement ps = connection.prepareStatement("select * from item_shop where tab_id = ? order by create_time desc, id desc")) {
            ps.setInt(1, storageTabId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ShopItemRow row = new ShopItemRow();
                    row.itemShopId = rs.getInt("id");
                    row.tabId = tabId;
                    row.storageTabId = rs.getInt("tab_id");
                    row.tempId = rs.getInt("temp_id");
                    Template.ItemTemplate template = ItemService.gI().getTemplate((short) row.tempId);
                    row.itemName = template != null ? template.name : "(unknown)";
                    row.iconId = template != null ? template.iconID : 0;
                    row.isNew = rs.getBoolean("is_new");
                    row.isSell = rs.getBoolean("is_sell");
                    row.typeSell = rs.getInt("type_sell");
                    row.cost = rs.getInt("cost");
                    row.iconSpec = rs.getInt("icon_spec");
                    row.options.addAll(listOptions(connection, row.itemShopId));
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    private static List<ItemOptionRow> listOptions(Connection connection, int itemShopId) throws Exception {
        List<ItemOptionRow> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement("select * from item_shop_option where item_shop_id = ? order by id asc")) {
            ps.setInt(1, itemShopId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ItemOptionRow row = new ItemOptionRow();
                    row.optionId = rs.getInt("option_id");
                    row.optionName = getOptionTemplateName(connection, row.optionId);
                    row.param = rs.getInt("param");
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    private static String getOptionTemplateName(Connection connection, int optionId) throws Exception {
        try (PreparedStatement ps = connection.prepareStatement("select name from item_option_template where id = ? limit 1")) {
            ps.setInt(1, optionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String name = rs.getString("name");
                    return name != null ? name : "";
                }
            }
        }
        Template.ItemOptionTemplate optionTemplate = ItemService.gI().getItemOptionTemplate(optionId);
        return optionTemplate != null ? optionTemplate.name : "(unknown)";
    }

    public static int saveShopItem(ShopItemRow row) throws Exception {
        if (row == null) {
            throw new IllegalArgumentException("Shop item row is null");
        }
        int storageTabId = resolveStorageTabId(row.tabId);
        try (Connection connection = LocalManager.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int itemShopId = row.itemShopId;
                if (itemShopId > 0) {
                    try (PreparedStatement ps = connection.prepareStatement(
                            "update item_shop set tab_id=?, temp_id=?, is_new=?, is_sell=?, type_sell=?, cost=?, icon_spec=? where id=?")) {
                        ps.setInt(1, storageTabId);
                        ps.setInt(2, row.tempId);
                        ps.setBoolean(3, row.isNew);
                        ps.setBoolean(4, row.isSell);
                        ps.setInt(5, row.typeSell);
                        ps.setInt(6, row.cost);
                        ps.setInt(7, row.iconSpec);
                        ps.setInt(8, itemShopId);
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = connection.prepareStatement("delete from item_shop_option where item_shop_id = ?")) {
                        ps.setInt(1, itemShopId);
                        ps.executeUpdate();
                    }
                } else {
                    try (PreparedStatement ps = connection.prepareStatement(
                            "insert into item_shop(tab_id, temp_id, is_new, is_sell, type_sell, cost, icon_spec) values(?,?,?,?,?,?,?)",
                            PreparedStatement.RETURN_GENERATED_KEYS)) {
                        ps.setInt(1, storageTabId);
                        ps.setInt(2, row.tempId);
                        ps.setBoolean(3, row.isNew);
                        ps.setBoolean(4, row.isSell);
                        ps.setInt(5, row.typeSell);
                        ps.setInt(6, row.cost);
                        ps.setInt(7, row.iconSpec);
                        ps.executeUpdate();
                        try (ResultSet rs = ps.getGeneratedKeys()) {
                            if (rs.next()) {
                                itemShopId = rs.getInt(1);
                            }
                        }
                    }
                }

                if (row.options != null && !row.options.isEmpty()) {
                    try (PreparedStatement ps = connection.prepareStatement(
                            "insert into item_shop_option(item_shop_id, option_id, param) values(?,?,?)")) {
                        for (ItemOptionRow option : row.options) {
                            ps.setInt(1, itemShopId);
                            ps.setInt(2, option.optionId);
                            ps.setInt(3, option.param);
                            ps.addBatch();
                        }
                        ps.executeBatch();
                    }
                }
                connection.commit();
                return itemShopId;
            } catch (Exception e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }


    public static List<ItemTemplateInfo> listItemTemplates() throws Exception {
        List<ItemTemplateInfo> rows = new ArrayList<>();
        String sql = "select id, name, type, gender from item_template order by id asc";
        try (Connection connection = LocalManager.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ItemTemplateInfo row = new ItemTemplateInfo();
                row.id = rs.getInt("id");
                row.name = rs.getString("name");
                row.type = rs.getInt("type");
                row.gender = rs.getInt("gender");
                rows.add(row);
            }
        }
        return rows;
    }

    public static List<OptionTemplateInfo> listOptionTemplates() throws Exception {
        List<OptionTemplateInfo> rows = new ArrayList<>();
        String sql = "select id, name from item_option_template order by id asc";
        try (Connection connection = LocalManager.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                OptionTemplateInfo row = new OptionTemplateInfo();
                row.id = rs.getInt("id");
                row.name = rs.getString("name");
                rows.add(row);
            }
        }
        return rows;
    }

    public static boolean deleteShopItem(int itemShopId) throws Exception {
        if (itemShopId <= 0) {
            return false;
        }
        try (Connection connection = LocalManager.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement ps = connection.prepareStatement("delete from item_shop_option where item_shop_id = ?")) {
                    ps.setInt(1, itemShopId);
                    ps.executeUpdate();
                }
                int affected;
                try (PreparedStatement ps = connection.prepareStatement("delete from item_shop where id = ?")) {
                    ps.setInt(1, itemShopId);
                    affected = ps.executeUpdate();
                }
                connection.commit();
                return affected > 0;
            } catch (Exception e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

     // FIX(QUY_LAO_PANEL_STORAGE): Không ép tab 41-43 của Quy Lão về 10-12 nữa.
        private static int resolveStorageTabId(int selectedTabId) {
            return selectedTabId;
        }

    private static String normalizeTabName(String name) {
        if (name == null) {
            return "";
        }
        return name.replaceAll("<>", " ");
    }
}
