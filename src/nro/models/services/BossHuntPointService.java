package nro.models.services;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import nro.models.boss.Boss;
import nro.models.data.LocalManager;
import nro.models.item.Item;
import nro.models.player.Pet;
import nro.models.player.Player;
import nro.models.utils.Logger;

/**
 * Điểm săn boss: chỉ cộng cho boss có luồng randDoTLBoss (boss có tỉ lệ rơi đồ Thần Linh).
 * Điểm được lưu riêng trong bảng boss_hunt_points để không đụng schema player/account cũ.
 */
public class BossHuntPointService {

    private static final int OPTION_NO_TRADE = 30;
    private static final int OPTION_EXPIRE_DAYS = 93;
    private static final int OPTION_DAME_PERCENT = 50;
    private static final int OPTION_HP_PERCENT = 77;
    private static final int OPTION_KI_PERCENT = 103;
    private static final int OPTION_CRITICAL_DAMAGE_PERCENT = 5;
    private static final int OPTION_CRITICAL_PERCENT = 14;
    private static final int OPTION_TNSM_PERCENT = 101;

    private static final Set<String> ELIGIBLE_BOSS_CLASSES = new HashSet<>(Arrays.asList(
            "nro.models.boss.BaConSoi.BaConSoi",
            "nro.models.boss.Baby.Baby",
            "nro.models.boss.Black_Goku.BlackGoku",
            "nro.models.boss.Cell.SieuBoHung",
            "nro.models.boss.Chiller.Chiller",
            "nro.models.boss.Chiller.ChillerDaiDe",
            "nro.models.boss.Cold.BongBang",
            "nro.models.boss.Cold.Cooler",
            "nro.models.boss.Gohan_Ultra.GohanUltra",
            "nro.models.boss.MajinBuu_12h.BuiBui",
            "nro.models.boss.MajinBuu_12h.BuiBui2",
            "nro.models.boss.MajinBuu_12h.Cadic",
            "nro.models.boss.MajinBuu_12h.Drabura",
            "nro.models.boss.MajinBuu_12h.Drabura2",
            "nro.models.boss.MajinBuu_12h.Drabura3",
            "nro.models.boss.MajinBuu_12h.Goku",
            "nro.models.boss.MajinBuu_12h.Mabu",
            "nro.models.boss.MajinBuu_12h.Yacon",
            "nro.models.boss.MajinBuu_14h.Mabu2H",
            "nro.models.boss.Mi_Nuong.MiNuong",
            "nro.models.boss.Zamasu.Zamasu",
            "nro.models.boss.cumber.Cumber"
    ));

    private static final BossShopItem[] SHOP_ITEMS = new BossShopItem[]{
            new BossShopItem(457, 999, 99, new int[][]{}),
            new BossShopItem(1856, 1, 50, new int[][]{
                {OPTION_DAME_PERCENT, 35}, {OPTION_HP_PERCENT, 35}, {OPTION_KI_PERCENT, 35},
                {OPTION_TNSM_PERCENT, 35}, {OPTION_EXPIRE_DAYS, 7}
            }),
            new BossShopItem(1857, 1, 50, new int[][]{
                {OPTION_DAME_PERCENT, 35}, {OPTION_HP_PERCENT, 35}, {OPTION_KI_PERCENT, 35},
                {OPTION_CRITICAL_DAMAGE_PERCENT, 20}, {OPTION_EXPIRE_DAYS, 7}
            }),
            new BossShopItem(1863, 1, 50, new int[][]{
                {OPTION_DAME_PERCENT, 35}, {OPTION_HP_PERCENT, 35}, {OPTION_KI_PERCENT, 35},
                {OPTION_CRITICAL_PERCENT, 15}, {OPTION_EXPIRE_DAYS, 7}
            }),
            new BossShopItem(1864, 1, 50, new int[][]{
                {OPTION_DAME_PERCENT, 15}, {OPTION_HP_PERCENT, 15}, {OPTION_KI_PERCENT, 15},
                {OPTION_EXPIRE_DAYS, 7}
            }),
            new BossShopItem(1865, 1, 50, new int[][]{
                {OPTION_DAME_PERCENT, 15}, {OPTION_HP_PERCENT, 15}, {OPTION_KI_PERCENT, 15},
                {OPTION_EXPIRE_DAYS, 7}
            }),
            new BossShopItem(1866, 1, 50, new int[][]{
                {OPTION_DAME_PERCENT, 15}, {OPTION_HP_PERCENT, 15}, {OPTION_KI_PERCENT, 15},
                {OPTION_EXPIRE_DAYS, 7}
            })
    };

    private static BossHuntPointService instance;
    private volatile boolean tableChecked;

    public static BossHuntPointService gI() {
        if (instance == null) {
            instance = new BossHuntPointService();
        }
        return instance;
    }

    private BossHuntPointService() {
    }

    public void addPointByBoss(Player killer, Boss boss) {
        Player player = normalizePlayer(killer);
        if (player == null || boss == null || player.isBot) {
            return;
        }
        if (!isEligibleBoss(boss)) {
            return;
        }
        if (addPoint(player.id, 1)) {
            Service.gI().sendThongBao(player, "+1 điểm săn boss");
        }
    }

    public int getPoint(Player player) {
        Player p = normalizePlayer(player);
        if (p == null) {
            return 0;
        }
        ensureTableSafe();
        String sql = "SELECT points FROM boss_hunt_points WHERE player_id = ? LIMIT 1";
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, p.id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Math.max(0, rs.getInt("points"));
                }
            }
        } catch (Exception e) {
            Logger.logException(BossHuntPointService.class, e);
        }
        return 0;
    }

    public boolean spendPoint(Player player, int point) {
        Player p = normalizePlayer(player);
        return p != null && subPoint(p.id, point);
    }

    public void refundPoint(Player player, int point) {
        Player p = normalizePlayer(player);
        if (p != null && point > 0) {
            addPoint(p.id, point);
        }
    }

    public String getShopDescription(Player player) {
        int point = getPoint(player);
        return "Điểm săn boss hiện có: " + point
                + "\nMỗi boss có tỉ lệ rơi đồ Thần Linh bị kết liễu sẽ cộng 1 điểm."
                + "\nChọn vật phẩm muốn đổi:";
    }

    public String[] getShopMenus() {
        String[] menus = new String[SHOP_ITEMS.length + 1];
        for (int i = 0; i < SHOP_ITEMS.length; i++) {
            BossShopItem shopItem = SHOP_ITEMS[i];
            menus[i] = formatMenu(shopItem);
        }
        menus[menus.length - 1] = "Đóng";
        return menus;
    }

    public void buy(Player player, int select) {
        if (player == null) {
            return;
        }
        if (select < 0 || select >= SHOP_ITEMS.length) {
            return;
        }
        BossShopItem shopItem = SHOP_ITEMS[select];
        if (InventoryService.gI().getCountEmptyBag(player) < 1) {
            Service.gI().sendThongBao(player, "Hành trang không đủ chỗ trống");
            return;
        }
        if (!subPoint(player.id, shopItem.price)) {
            Service.gI().sendThongBao(player, "Bạn không đủ điểm săn boss");
            return;
        }
        Item reward = createReward(shopItem);
        if (reward == null || reward.template == null || !InventoryService.gI().addItemBag(player, reward)) {
            addPoint(player.id, shopItem.price);
            Service.gI().sendThongBao(player, "Không thể nhận vật phẩm, điểm đã được hoàn lại");
            return;
        }
        InventoryService.gI().sendItemBags(player);
        Service.gI().sendThongBao(player, "Đổi thành công " + shopItem.quantity + " " + itemName(shopItem.itemId)
                + ", còn " + getPoint(player) + " điểm săn boss");
    }

    private boolean isEligibleBoss(Boss boss) {
        return ELIGIBLE_BOSS_CLASSES.contains(boss.getClass().getName());
    }

    private Player normalizePlayer(Player player) {
        if (player == null) {
            return null;
        }
        if (player.isPet && player instanceof Pet) {
            return ((Pet) player).master;
        }
        return player;
    }

    private Item createReward(BossShopItem shopItem) {
        try {
            Item item = ItemService.gI().createNewItem((short) shopItem.itemId, shopItem.quantity);
            for (int[] option : shopItem.options) {
                item.itemOptions.add(new Item.ItemOption(option[0], option[1]));
            }
            return item;
        } catch (Exception e) {
            Logger.logException(BossHuntPointService.class, e);
        }
        return null;
    }

    private String formatMenu(BossShopItem shopItem) {
        return itemName(shopItem.itemId) + " x" + shopItem.quantity + "\n" + shopItem.price + " điểm boss";
    }

    private String itemName(int itemId) {
        try {
            if (ItemService.gI().getTemplate(itemId) != null) {
                return ItemService.gI().getTemplate(itemId).name;
            }
        } catch (Exception ignored) {
        }
        return "Item " + itemId;
    }

    private boolean addPoint(long playerId, int point) {
        if (playerId <= 0 || point <= 0) {
            return false;
        }
        ensureTableSafe();
        String sql = "INSERT INTO boss_hunt_points(player_id, points, total_points) VALUES (?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE points = points + VALUES(points), total_points = total_points + VALUES(total_points), updated_at = CURRENT_TIMESTAMP";
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, playerId);
            ps.setInt(2, point);
            ps.setInt(3, point);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            Logger.logException(BossHuntPointService.class, e);
        }
        return false;
    }

    private boolean subPoint(long playerId, int point) {
        if (playerId <= 0 || point <= 0) {
            return false;
        }
        ensureTableSafe();
        String sql = "UPDATE boss_hunt_points SET points = points - ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE player_id = ? AND points >= ?";
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, point);
            ps.setLong(2, playerId);
            ps.setInt(3, point);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            Logger.logException(BossHuntPointService.class, e);
        }
        return false;
    }

    private void ensureTableSafe() {
        if (tableChecked) {
            return;
        }
        synchronized (this) {
            if (tableChecked) {
                return;
            }
            try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(
                    "CREATE TABLE IF NOT EXISTS boss_hunt_points ("
                    + "player_id BIGINT NOT NULL PRIMARY KEY,"
                    + "points INT NOT NULL DEFAULT 0,"
                    + "total_points INT NOT NULL DEFAULT 0,"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                    + "KEY idx_points(points),"
                    + "KEY idx_total_points(total_points)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci")) {
                ps.executeUpdate();
                tableChecked = true;
            } catch (SQLException e) {
                Logger.logException(BossHuntPointService.class, e);
            }
        }
    }

    private static class BossShopItem {

        final int itemId;
        final int quantity;
        final int price;
        final int[][] options;

        BossShopItem(int itemId, int quantity, int price, int[][] options) {
            this.itemId = itemId;
            this.quantity = quantity;
            this.price = price;
            this.options = options;
        }
    }
}
