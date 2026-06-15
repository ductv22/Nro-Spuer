package nro.models.services;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import nro.models.data.LocalManager;
import nro.models.item.Item;
import nro.models.network.Message;
import nro.models.player.Player;
import nro.models.utils.Logger;
import nro.models.utils.Util;
import org.json.simple.JSONArray;
import org.json.simple.JSONValue;

/**
 * Quà Top Mùa Nạp cho NPC Lý Tiểu Nương (npc 54 - map 5).
 *
 * Cơ chế:
 * - Mỗi mùa kéo dài 7 ngày và chốt lúc 00h00 theo giờ server.
 * - Điểm mùa lấy trực tiếp từ SQL topup_orders đã thanh toán: 10.000 VND = 10 điểm.
 * - Chỉ tài khoản đạt tối thiểu 100 điểm mùa mới được vào top.
 * - Top được chốt theo điểm mùa riêng, không dùng account.tongnap tổng đời.
 * - Quà được lưu riêng trong DB dạng rương ảo, chỉ được lấy ra hành trang, không cất đồ ngược lại.
 */
public final class TopSeasonService implements Runnable {

    private static final TopSeasonService INSTANCE = new TopSeasonService();

    private static final int DAYS_PER_SEASON = 7;
    private static final int MIN_POINTS = 100;
    private static final int VND_PER_POINT = 1_000;
    private static final int MAX_RANK = 5;
    private static final int VIRTUAL_BOX_SIZE = 20;

    private static final int OPTION_DAME_PERCENT = 50;
    private static final int OPTION_HP_PERCENT = 77;
    private static final int OPTION_KI_PERCENT = 103;
    private static final int OPTION_CANNOT_TRADE = 30;
    private static final int OPTION_CRIT_DAME_PERCENT = 5;
    private static final int OPTION_EXPIRE_DAYS = 93;
    private static final int OPTION_SEXY_DAME_PERCENT = 117;

    private static final int[] TOP_SEASON_DISGUISE_IDS = {1851, 1852, 1853, 1854, 1855, 1856, 1857, 1858, 1859, 1860};
    private static final int[] TOP_SEASON_PET_IDS = {1765, 1766, 1767, 1768, 1769, 1770, 1771};

    private static final ZoneId ZONE_ID = ZoneId.systemDefault();
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private volatile boolean initialized;
    private volatile boolean running;
    private long lastSyncMs;

    private TopSeasonService() {
    }

    public static TopSeasonService gI() {
        return INSTANCE;
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        Thread t = new Thread(this, "Update Top Season Nap");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void run() {
        while (running) {
            try {
                syncSeasonState();
                Thread.sleep(60_000L);
            } catch (InterruptedException ignored) {
            } catch (Exception e) {
                Logger.logException(TopSeasonService.class, e, "Lỗi update top mùa nạp");
                try {
                    Thread.sleep(60_000L);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    public synchronized void syncSeasonState() {
        long now = System.currentTimeMillis();
        if (initialized && now - lastSyncMs < 5_000L) {
            return;
        }
        lastSyncMs = now;
        try (Connection con = LocalManager.getConnection()) {
            ensureTables(con);
            ensureCurrentSeason(con);
            finalizeDueSeasons(con);
            initialized = true;
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi đồng bộ top mùa nạp");
        }
    }

    public void openBaseMenu(Player player) {
        if (player == null) {
            return;
        }
        syncSeasonState();
        SeasonInfo current = getCurrentSeason();
        int myPoints = getCurrentSeasonPoints(player);
        StringBuilder sb = new StringBuilder();
        sb.append("Quà Top Mùa Nạp\n");
        if (current != null) {
            sb.append("Mùa hiện tại: ").append(current.seasonNo).append(current.finalized ? " (đã chốt)" : " (đang đua)").append("\n");
            sb.append("Bắt đầu: ").append(format(current.startTime)).append("\n");
            sb.append("Chốt top: ").append(format(current.lockTime)).append("\n");
            sb.append("Điểm mùa của bạn: ").append(formatNumber(myPoints)).append(" điểm\n");
        }
        sb.append("Điều kiện vào top: tối thiểu ").append(MIN_POINTS).append(" điểm mùa.");
        player.getSession().is_gift_box = false;
        player.getSession().topSeasonSelectedSeasonNo = 0;
        player.getSession().topSeasonMenuSeasonNos = null;
        player.getSession().topSeasonRewardId = 0;
        player.getSession().topSeasonRewardSeasonId = 0;
        player.idMark.getNpcChose().createOtherMenu(player, nro.models.consts.ConstNpc.BASE_MENU,
                sb.toString(),
                "Top mùa\nnạp",
                "Rương quà\ncủa tôi",
                "Đóng");
    }

    public void showSeasonList(Player player) {
        if (player == null || player.getSession() == null) {
            return;
        }
        syncSeasonState();
        List<SeasonInfo> seasons = getSeasonsForMenu();
        if (seasons.isEmpty()) {
            Service.gI().sendThongBao(player, "Chưa có mùa nạp nào.");
            return;
        }
        int[] seasonNos = new int[seasons.size()];
        String[] menus = new String[seasons.size() + 1];
        StringBuilder sb = new StringBuilder("Danh sách Top Mùa Nạp\n");
        sb.append("Mỗi mùa kéo dài ").append(DAYS_PER_SEASON).append(" ngày và chốt lúc 00h00.\n");
        sb.append("10.000 VND = 10 điểm mùa.\n");
        for (int i = 0; i < seasons.size(); i++) {
            SeasonInfo season = seasons.get(i);
            seasonNos[i] = season.seasonNo;
            menus[i] = "Mùa " + season.seasonNo + "\n" + (season.finalized ? "Đã chốt" : "Đang đua");
        }
        menus[menus.length - 1] = "Đóng";
        player.getSession().topSeasonMenuSeasonNos = seasonNos;
        player.idMark.getNpcChose().createOtherMenu(player, nro.models.consts.ConstNpc.TOP_SEASON_LIST, sb.toString(), menus);
    }

    public void handleSeasonSelect(Player player, int select) {
        if (player == null || player.getSession() == null) {
            return;
        }
        int[] seasonNos = player.getSession().topSeasonMenuSeasonNos;
        if (seasonNos == null || select < 0 || select >= seasonNos.length) {
            return;
        }
        showSeasonDetail(player, seasonNos[select]);
    }

    public void showSeasonDetail(Player player, int seasonNo) {
        if (player == null || player.getSession() == null) {
            return;
        }
        syncSeasonState();
        SeasonInfo season = getSeason(seasonNo);
        if (season == null) {
            Service.gI().sendThongBao(player, "Không tìm thấy mùa nạp này.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Top Mùa ").append(season.seasonNo).append(" Nạp\n");
        sb.append("Trạng thái: ").append(season.finalized ? "Đã chốt" : "Đang đua").append("\n");
        sb.append("Bắt đầu: ").append(format(season.startTime)).append("\n");
        sb.append("Chốt top: ").append(format(season.lockTime)).append("\n\n");
        if (season.finalized) {
            appendFinalTop(sb, season.id, player);
        } else {
            appendLiveTop(sb, season, player);
        }
        player.getSession().topSeasonSelectedSeasonNo = season.seasonNo;
        boolean canOpenReward = season.finalized && hasReward(player, season.id);
        if (canOpenReward) {
            player.idMark.getNpcChose().createOtherMenu(player, nro.models.consts.ConstNpc.TOP_SEASON_DETAIL,
                    sb.toString(), "Mở rương\nquà", "Quay lại", "Đóng");
        } else {
            player.idMark.getNpcChose().createOtherMenu(player, nro.models.consts.ConstNpc.TOP_SEASON_DETAIL,
                    sb.toString(), "Quay lại", "Đóng");
        }
    }

    public void handleSeasonDetail(Player player, int select) {
        if (player == null || player.getSession() == null) {
            return;
        }
        int seasonNo = player.getSession().topSeasonSelectedSeasonNo;
        SeasonInfo season = getSeason(seasonNo);
        boolean canOpenReward = season != null && season.finalized && hasReward(player, season.id);
        if (canOpenReward) {
            if (select == 0) {
                openRewardChest(player, season.seasonNo);
            } else if (select == 1) {
                showSeasonList(player);
            }
        } else {
            if (select == 0) {
                showSeasonList(player);
            }
        }
    }

    public void openMyRewardChest(Player player) {
        openRewardChest(player, 0);
    }

    public void openRewardChest(Player player, int seasonNo) {
        if (player == null || player.getSession() == null) {
            return;
        }
        syncSeasonState();
        List<RewardRow> rewards = getUnclaimedRewards(player);
        List<Item> items = collectRewardItems(rewards);
        if (items.isEmpty()) {
            Service.gI().sendThongBao(player, "Bạn chưa có rương quà top mùa nạp nào có thể nhận.");
            return;
        }
        player.getSession().is_gift_box = true;
        // Rương quà đã gộp nhiều mùa, không khóa vào 1 reward_id riêng nữa.
        // Khi người chơi click item, server sẽ đọc lại toàn bộ quà chưa nhận và map index theo DB.
        player.getSession().topSeasonRewardId = -1;
        player.getSession().topSeasonRewardSeasonId = 0;
        player.getSession().topSeasonSelectedSeasonNo = seasonNo;
        sendRewardBox(player, items, true);
        Service.gI().sendThongBao(player, "Rương đang gộp toàn bộ quà top mùa chưa nhận. Ấn vào vật phẩm để chuyển vào hành trang.");
    }

    public void claimRewardItem(Player player, int index) {
        if (player == null || player.getSession() == null || !player.getSession().is_gift_box) {
            return;
        }
        int accountId = player.getSession().userId;
        try (Connection con = LocalManager.getConnection()) {
            con.setAutoCommit(false);
            try {
                List<RewardRow> rewards = getUnclaimedRewardsForUpdate(con, accountId);
                if (rewards.isEmpty()) {
                    con.rollback();
                    Service.gI().sendThongBao(player, "Bạn chưa có quà top mùa nào có thể nhận.");
                    player.getSession().is_gift_box = false;
                    return;
                }

                RewardRow targetReward = null;
                List<Item> targetItems = null;
                Item rewardItem = null;
                int targetItemIndex = -1;
                int cursor = 0;

                for (RewardRow row : rewards) {
                    List<Item> rowItems = parseItems(row.rewardsJson);
                    if (rowItems.isEmpty()) {
                        updateRewardJson(con, row.id, "[]", true);
                        continue;
                    }
                    if (targetReward == null && index >= cursor && index < cursor + rowItems.size()) {
                        targetReward = row;
                        targetItems = rowItems;
                        targetItemIndex = index - cursor;
                        rewardItem = rowItems.get(targetItemIndex);
                    }
                    cursor += rowItems.size();
                }

                if (targetReward == null || targetItems == null || rewardItem == null
                        || !rewardItem.isNotNullItem() || rewardItem.quantity <= 0) {
                    List<Item> currentItems = collectRewardItems(rewards);
                    con.rollback();
                    sendRewardBox(player, currentItems, true);
                    return;
                }

                if (!canAddRewards(player, rewardItem)) {
                    List<Item> currentItems = collectRewardItems(rewards);
                    con.rollback();
                    Service.gI().sendThongBao(player, "Hành trang không đủ chỗ để nhận vật phẩm này.");
                    sendRewardBox(player, currentItems, true);
                    return;
                }

                Item itemToAdd = ItemService.gI().copyItem(rewardItem);
                targetItems.remove(targetItemIndex);
                updateRewardJson(con, targetReward.id, toJson(targetItems), targetItems.isEmpty());
                con.commit();

                boolean added = InventoryService.gI().addItemBag(player, itemToAdd);
                if (!added) {
                    // Pre-check đã pass nhưng vẫn phòng lỗi race/hành trang đổi bất thường.
                    try {
                        restoreRewardItem(targetReward.id, rewardItem);
                    } catch (Exception e) {
                        Logger.logException(TopSeasonService.class, e, "Không khôi phục được quà top mùa sau khi add bag lỗi");
                    }
                    Service.gI().sendThongBao(player, "Hành trang vừa thay đổi, nhận quà thất bại. Vui lòng thử lại.");
                    openRewardChest(player, player.getSession().topSeasonSelectedSeasonNo);
                    return;
                }

                InventoryService.gI().sendItemBags(player);
                List<RewardRow> remainingRewards = getUnclaimedRewards(player);
                List<Item> remainingItems = collectRewardItems(remainingRewards);
                player.getSession().is_gift_box = true;
                player.getSession().topSeasonRewardId = -1;
                player.getSession().topSeasonRewardSeasonId = 0;
                sendRewardBox(player, remainingItems, true);
                if (remainingItems.isEmpty()) {
                    Service.gI().sendThongBao(player, "Bạn đã nhận hết tất cả quà Top Mùa chưa nhận.");
                } else {
                    Service.gI().sendThongBao(player, "Đã chuyển vật phẩm vào hành trang.");
                }
            } catch (Exception e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi nhận item quà top mùa");
            Service.gI().sendThongBao(player, "Có lỗi khi nhận quà top mùa, vui lòng thử lại.");
        }
    }

    public void blockPutItemIntoRewardChest(Player player) {
        if (player == null || player.getSession() == null) {
            return;
        }
        Service.gI().sendThongBao(player, "Rương quà top mùa chỉ cho nhận ra, không thể cất vật phẩm vào.");
        List<Item> items = collectRewardItems(getUnclaimedRewards(player));
        sendRewardBox(player, items, true);
    }

    private void sendRewardBox(Player player, List<Item> rewards, boolean openUi) {
        if (player == null) {
            return;
        }
        List<Item> items = rewards != null ? rewards : new ArrayList<>();
        int size = Math.max(VIRTUAL_BOX_SIZE, items.size());
        Message msg = null;
        try {
            msg = new Message(-35);
            msg.writer().writeByte(0);
            msg.writer().writeByte(size);
            for (int i = 0; i < size; i++) {
                Item it = i < items.size() ? items.get(i) : null;
                msg.writer().writeShort(it != null && it.isNotNullItem() ? it.template.id : -1);
                if (it != null && it.isNotNullItem()) {
                    msg.writer().writeInt(it.quantity);
                    msg.writer().writeUTF(it.getInfo());
                    msg.writer().writeUTF(it.getContent());
                    msg.writer().writeByte(it.itemOptions.size());
                    for (Item.ItemOption io : it.itemOptions) {
                        msg.writer().writeByte(io.optionTemplate.id);
                        msg.writer().writeShort(io.param);
                    }
                }
            }
            player.sendMessage(msg);
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi gửi rương quà top mùa");
        } finally {
            if (msg != null) {
                msg.cleanup();
            }
        }
        if (openUi) {
            try {
                msg = new Message(-35);
                msg.writer().writeByte(1);
                player.sendMessage(msg);
            } catch (Exception e) {
                Logger.logException(TopSeasonService.class, e, "Lỗi mở UI rương quà top mùa");
            } finally {
                if (msg != null) {
                    msg.cleanup();
                }
            }
        }
    }

    private void ensureTables(Connection con) throws Exception {
        try (PreparedStatement ps = con.prepareStatement(
                "CREATE TABLE IF NOT EXISTS top_seasons ("
                + "id INT NOT NULL AUTO_INCREMENT,"
                + "season_no INT NOT NULL,"
                + "start_time DATETIME NOT NULL,"
                + "lock_time DATETIME NOT NULL,"
                + "finalized TINYINT(1) NOT NULL DEFAULT 0,"
                + "finalized_at DATETIME DEFAULT NULL,"
                + "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                + "PRIMARY KEY (id),"
                + "UNIQUE KEY uk_top_seasons_no (season_no),"
                + "KEY idx_top_seasons_lock (finalized, lock_time)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4")) {
            ps.executeUpdate();
        }
        try (PreparedStatement ps = con.prepareStatement(
                "CREATE TABLE IF NOT EXISTS top_season_rewards ("
                + "id BIGINT NOT NULL AUTO_INCREMENT,"
                + "season_id INT NOT NULL,"
                + "account_id INT NOT NULL,"
                + "player_id INT NOT NULL DEFAULT 0,"
                + "player_name VARCHAR(64) DEFAULT NULL,"
                + "rank_no INT NOT NULL,"
                + "points INT NOT NULL,"
                + "rewards_json LONGTEXT NOT NULL,"
                + "claimed TINYINT(1) NOT NULL DEFAULT 0,"
                + "claimed_at DATETIME DEFAULT NULL,"
                + "created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                + "PRIMARY KEY (id),"
                + "UNIQUE KEY uk_top_season_account (season_id, account_id),"
                + "KEY idx_top_season_rank (season_id, rank_no),"
                + "KEY idx_top_season_account_claim (account_id, claimed)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4")) {
            ps.executeUpdate();
        }
    }

    private void ensureCurrentSeason(Connection con) throws Exception {
        try (PreparedStatement ps = con.prepareStatement("SELECT id FROM top_seasons ORDER BY season_no DESC LIMIT 1");
                ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                LocalDateTime start = LocalDateTime.now(ZONE_ID);
                LocalDateTime lock = nextLockTime(start);
                insertSeason(con, 1, start, lock);
            }
        }
    }

    private void finalizeDueSeasons(Connection con) throws Exception {
        List<SeasonInfo> due = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT id, season_no, start_time, lock_time, finalized FROM top_seasons WHERE finalized = 0 AND lock_time <= NOW() ORDER BY season_no ASC" );
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                SeasonInfo s = new SeasonInfo();
                s.id = rs.getInt("id");
                s.seasonNo = rs.getInt("season_no");
                s.startTime = toLocal(rs.getTimestamp("start_time"));
                s.lockTime = toLocal(rs.getTimestamp("lock_time"));
                s.finalized = rs.getBoolean("finalized");
                due.add(s);
            }
        }
        for (SeasonInfo season : due) {
            finalizeSeason(season);
        }
    }

    private void finalizeSeason(SeasonInfo season) throws Exception {
        try (Connection con = LocalManager.getConnection()) {
            con.setAutoCommit(false);
            try {
                boolean locked = false;
                try (PreparedStatement ps = con.prepareStatement("SELECT finalized FROM top_seasons WHERE id = ? FOR UPDATE")) {
                    ps.setInt(1, season.id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next() && !rs.getBoolean("finalized")) {
                            locked = true;
                        }
                    }
                }
                if (!locked) {
                    con.rollback();
                    return;
                }

                List<TopEntry> top = loadTopEntries(con, season.startTime, season.lockTime);
                for (TopEntry entry : top) {
                    List<Item> rewards = createRewardsForRank(entry.rank);
                    try (PreparedStatement ps = con.prepareStatement(
                            "INSERT IGNORE INTO top_season_rewards "
                            + "(season_id, account_id, player_id, player_name, rank_no, points, rewards_json, claimed) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, 0)")) {
                        ps.setInt(1, season.id);
                        ps.setInt(2, entry.accountId);
                        ps.setInt(3, entry.playerId);
                        ps.setString(4, entry.playerName);
                        ps.setInt(5, entry.rank);
                        ps.setInt(6, entry.points);
                        ps.setString(7, toJson(rewards));
                        ps.executeUpdate();
                    }
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE top_seasons SET finalized = 1, finalized_at = NOW() WHERE id = ?")) {
                    ps.setInt(1, season.id);
                    ps.executeUpdate();
                }
                createNextSeasonIfMissing(con, season);
                con.commit();
                Logger.success("Đã chốt Top Mùa Nạp " + season.seasonNo + " với " + top.size() + " người đủ điều kiện");
            } catch (Exception e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    private List<TopEntry> loadTopEntries(Connection con, LocalDateTime start, LocalDateTime lock) throws Exception {
        List<TopEntry> list = new ArrayList<>();
        String sql = "SELECT a.id AS account_id, "
                + "COALESCE(MIN(p.id), 0) AS player_id, "
                + "COALESCE(MIN(p.name), a.username) AS player_name, "
                + "FLOOR(SUM(o.amount) / ?) AS points, "
                + "MAX(COALESCE(o.paid_at, o.updated_at, o.created_at)) AS last_paid_at "
                + "FROM topup_orders o "
                + "JOIN account a ON a.id = o.user_id "
                + "LEFT JOIN player p ON p.account_id = a.id "
                + "WHERE LOWER(o.status) IN ('paid','success','succeeded','completed','complete','done') "
                + "AND COALESCE(o.paid_at, o.updated_at, o.created_at) >= ? "
                + "AND COALESCE(o.paid_at, o.updated_at, o.created_at) < ? "
                + "GROUP BY a.id, a.username "
                + "HAVING points >= ? "
                + "ORDER BY points DESC, last_paid_at ASC, a.id ASC "
                + "LIMIT ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, VND_PER_POINT);
            ps.setTimestamp(2, Timestamp.valueOf(start));
            ps.setTimestamp(3, Timestamp.valueOf(lock));
            ps.setInt(4, MIN_POINTS);
            ps.setInt(5, MAX_RANK);
            try (ResultSet rs = ps.executeQuery()) {
                int rank = 1;
                while (rs.next()) {
                    TopEntry e = new TopEntry();
                    e.rank = rank++;
                    e.accountId = rs.getInt("account_id");
                    e.playerId = rs.getInt("player_id");
                    e.playerName = rs.getString("player_name");
                    e.points = rs.getInt("points");
                    list.add(e);
                }
            }
        }
        return list;
    }

    private void createNextSeasonIfMissing(Connection con, SeasonInfo finalizedSeason) throws Exception {
        try (PreparedStatement ps = con.prepareStatement("SELECT id FROM top_seasons WHERE finalized = 0 LIMIT 1");
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return;
            }
        }
        int nextNo = finalizedSeason.seasonNo + 1;
        LocalDateTime start = finalizedSeason.lockTime;
        LocalDateTime lock = start.toLocalDate().plusDays(DAYS_PER_SEASON).atStartOfDay();
        insertSeason(con, nextNo, start, lock);
    }

    private void insertSeason(Connection con, int seasonNo, LocalDateTime start, LocalDateTime lock) throws Exception {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT IGNORE INTO top_seasons (season_no, start_time, lock_time, finalized) VALUES (?, ?, ?, 0)")) {
            ps.setInt(1, seasonNo);
            ps.setTimestamp(2, Timestamp.valueOf(start));
            ps.setTimestamp(3, Timestamp.valueOf(lock));
            ps.executeUpdate();
        }
    }

    private LocalDateTime nextLockTime(LocalDateTime start) {
        LocalDateTime afterFiveDays = start.plusDays(DAYS_PER_SEASON);
        LocalDateTime lock = afterFiveDays.toLocalDate().atStartOfDay();
        if (lock.isBefore(afterFiveDays)) {
            lock = lock.plusDays(1);
        }
        return lock;
    }

    private SeasonInfo getCurrentSeason() {
        try (Connection con = LocalManager.getConnection();
                PreparedStatement ps = con.prepareStatement("SELECT id, season_no, start_time, lock_time, finalized FROM top_seasons ORDER BY season_no DESC LIMIT 1");
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return readSeason(rs);
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi lấy mùa hiện tại");
        }
        return null;
    }

    private SeasonInfo getSeason(int seasonNo) {
        try (Connection con = LocalManager.getConnection();
                PreparedStatement ps = con.prepareStatement("SELECT id, season_no, start_time, lock_time, finalized FROM top_seasons WHERE season_no = ? LIMIT 1")) {
            ps.setInt(1, seasonNo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return readSeason(rs);
                }
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi lấy mùa nạp " + seasonNo);
        }
        return null;
    }

    private List<SeasonInfo> getSeasonsForMenu() {
        List<SeasonInfo> list = new ArrayList<>();
        try (Connection con = LocalManager.getConnection()) {
            SeasonInfo current = null;
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT id, season_no, start_time, lock_time, finalized FROM top_seasons ORDER BY season_no DESC LIMIT 1");
                    ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    current = readSeason(rs);
                    list.add(current);
                }
            }
            if (current != null) {
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT id, season_no, start_time, lock_time, finalized "
                        + "FROM top_seasons WHERE season_no < ? AND finalized = 1 "
                        + "ORDER BY season_no DESC LIMIT 1")) {
                    ps.setInt(1, current.seasonNo);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            list.add(readSeason(rs));
                        }
                    }
                }
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi lấy danh sách mùa nạp");
        }
        return list;
    }

    private int getCurrentSeasonPoints(Player player) {
        if (player == null || player.getSession() == null) {
            return 0;
        }
        SeasonInfo current = getCurrentSeason();
        if (current == null || current.finalized) {
            return 0;
        }
        return getLivePoints(player.getSession().userId, current.startTime, current.lockTime);
    }

    private int getLivePoints(int accountId, LocalDateTime start, LocalDateTime lock) {
        String sql = "SELECT COALESCE(FLOOR(SUM(amount) / ?), 0) AS points FROM topup_orders "
                + "WHERE user_id = ? "
                + "AND LOWER(status) IN ('paid','success','succeeded','completed','complete','done') "
                + "AND COALESCE(paid_at, updated_at, created_at) >= ? "
                + "AND COALESCE(paid_at, updated_at, created_at) < ?";
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, VND_PER_POINT);
            ps.setInt(2, accountId);
            ps.setTimestamp(3, Timestamp.valueOf(start));
            ps.setTimestamp(4, Timestamp.valueOf(lock));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("points");
                }
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi lấy điểm mùa nạp account=" + accountId);
        }
        return 0;
    }

    private void appendLiveTop(StringBuilder sb, SeasonInfo season, Player player) {
        List<TopEntry> list = new ArrayList<>();
        try (Connection con = LocalManager.getConnection()) {
            list = loadTopEntries(con, season.startTime, season.lockTime);
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi lấy top live mùa " + season.seasonNo);
        }
        if (list.isEmpty()) {
            sb.append("Chưa có người chơi đủ ").append(MIN_POINTS).append(" điểm mùa.\n");
        } else {
            for (TopEntry e : list) {
                sb.append(e.rank).append(". ").append(e.playerName).append(" - ").append(formatNumber(e.points)).append(" điểm\n");
            }
        }
        int myPoints = getLivePoints(player.getSession().userId, season.startTime, season.lockTime);
        sb.append("\nĐiểm mùa của bạn: ").append(formatNumber(myPoints)).append(" điểm");
    }

    private void appendFinalTop(StringBuilder sb, int seasonId, Player player) {
        boolean hasRow = false;
        String sql = "SELECT account_id, player_name, rank_no, points, claimed FROM top_season_rewards WHERE season_id = ? ORDER BY rank_no ASC";
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, seasonId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    hasRow = true;
                    boolean mine = player.getSession() != null && rs.getInt("account_id") == player.getSession().userId;
                    sb.append(rs.getInt("rank_no")).append(". ")
                            .append(rs.getString("player_name"))
                            .append(" - ").append(formatNumber(rs.getInt("points"))).append(" điểm")
                            .append(mine ? " <- Bạn" : "")
                            .append(rs.getBoolean("claimed") && mine ? " (đã nhận hết)" : "")
                            .append("\n");
                }
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi lấy top đã chốt mùa id=" + seasonId);
        }
        if (!hasRow) {
            sb.append("Mùa này chưa có tài khoản nào đủ điều kiện vào top.\n");
        }
    }

    private boolean hasReward(Player player, int seasonId) {
        if (player == null || player.getSession() == null) {
            return false;
        }
        String sql = "SELECT id, rewards_json FROM top_season_rewards WHERE season_id = ? AND account_id = ? LIMIT 1";
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, seasonId);
            ps.setInt(2, player.getSession().userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return !parseItems(rs.getString("rewards_json")).isEmpty();
                }
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi check quà top mùa");
        }
        return false;
    }

    private List<RewardRow> getUnclaimedRewards(Player player) {
        List<RewardRow> rewards = new ArrayList<>();
        if (player == null || player.getSession() == null) {
            return rewards;
        }
        String sql = "SELECT r.id, r.season_id, s.season_no, r.account_id, r.rank_no, r.points, r.rewards_json "
                + "FROM top_season_rewards r JOIN top_seasons s ON s.id = r.season_id "
                + "WHERE r.account_id = ? AND r.claimed = 0 ORDER BY s.season_no ASC, r.id ASC";
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, player.getSession().userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    RewardRow r = readReward(rs);
                    if (parseItems(r.rewardsJson).isEmpty()) {
                        markClaimedIfEmpty(r.id);
                    } else {
                        rewards.add(r);
                    }
                }
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi lấy toàn bộ rương quà chưa nhận");
        }
        return rewards;
    }

    private List<RewardRow> getUnclaimedRewardsForUpdate(Connection con, int accountId) throws Exception {
        List<RewardRow> rewards = new ArrayList<>();
        String sql = "SELECT r.id, r.season_id, s.season_no, r.account_id, r.rank_no, r.points, r.rewards_json "
                + "FROM top_season_rewards r JOIN top_seasons s ON s.id = r.season_id "
                + "WHERE r.account_id = ? AND r.claimed = 0 ORDER BY s.season_no ASC, r.id ASC FOR UPDATE";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rewards.add(readReward(rs));
                }
            }
        }
        return rewards;
    }

    private List<Item> collectRewardItems(List<RewardRow> rewards) {
        List<Item> items = new ArrayList<>();
        if (rewards == null || rewards.isEmpty()) {
            return items;
        }
        for (RewardRow reward : rewards) {
            items.addAll(copyItems(parseItems(reward.rewardsJson)));
        }
        return items;
    }

    private RewardRow getReward(Player player, int seasonNo) {
        String sql = "SELECT r.id, r.season_id, s.season_no, r.account_id, r.rank_no, r.points, r.rewards_json "
                + "FROM top_season_rewards r JOIN top_seasons s ON s.id = r.season_id "
                + "WHERE r.account_id = ? AND s.season_no = ? LIMIT 1";
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, player.getSession().userId);
            ps.setInt(2, seasonNo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return readReward(rs);
                }
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi lấy quà mùa " + seasonNo);
        }
        return null;
    }

    private RewardRow getRewardById(long rewardId, int accountId) {
        String sql = "SELECT r.id, r.season_id, s.season_no, r.account_id, r.rank_no, r.points, r.rewards_json "
                + "FROM top_season_rewards r JOIN top_seasons s ON s.id = r.season_id "
                + "WHERE r.id = ? AND r.account_id = ? LIMIT 1";
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, rewardId);
            ps.setInt(2, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return readReward(rs);
                }
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi lấy reward id=" + rewardId);
        }
        return null;
    }

    private RewardRow getRewardForUpdate(Connection con, long rewardId, int accountId) throws Exception {
        String sql = "SELECT r.id, r.season_id, s.season_no, r.account_id, r.rank_no, r.points, r.rewards_json "
                + "FROM top_season_rewards r JOIN top_seasons s ON s.id = r.season_id "
                + "WHERE r.id = ? AND r.account_id = ? FOR UPDATE";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, rewardId);
            ps.setInt(2, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return readReward(rs);
                }
            }
        }
        return null;
    }

    private void updateRewardJson(Connection con, long rewardId, String newJson, boolean empty) throws Exception {
        try (PreparedStatement ps = con.prepareStatement(
                "UPDATE top_season_rewards SET rewards_json = ?, claimed = ?, claimed_at = " + (empty ? "NOW()" : "NULL") + " WHERE id = ?")) {
            ps.setString(1, newJson);
            ps.setInt(2, empty ? 1 : 0);
            ps.setLong(3, rewardId);
            ps.executeUpdate();
        }
    }

    private void restoreRewardItem(long rewardId, Item item) throws Exception {
        try (Connection con = LocalManager.getConnection()) {
            con.setAutoCommit(false);
            try {
                RewardRow reward = null;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT r.id, r.season_id, s.season_no, r.account_id, r.rank_no, r.points, r.rewards_json "
                        + "FROM top_season_rewards r JOIN top_seasons s ON s.id = r.season_id WHERE r.id = ? FOR UPDATE")) {
                    ps.setLong(1, rewardId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            reward = readReward(rs);
                        }
                    }
                }
                if (reward != null) {
                    List<Item> items = parseItems(reward.rewardsJson);
                    items.add(0, ItemService.gI().copyItem(item));
                    try (PreparedStatement ps = con.prepareStatement(
                            "UPDATE top_season_rewards SET rewards_json = ?, claimed = 0, claimed_at = NULL WHERE id = ?")) {
                        ps.setString(1, toJson(items));
                        ps.setLong(2, rewardId);
                        ps.executeUpdate();
                    }
                }
                con.commit();
            } catch (Exception e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    private void markClaimedIfEmpty(long rewardId) {
        try (Connection con = LocalManager.getConnection(); PreparedStatement ps = con.prepareStatement(
                "UPDATE top_season_rewards SET claimed = 1, claimed_at = IFNULL(claimed_at, NOW()) WHERE id = ? AND (rewards_json = '[]' OR rewards_json IS NULL)")) {
            ps.setLong(1, rewardId);
            ps.executeUpdate();
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi mark claimed reward id=" + rewardId);
        }
    }

    private List<Item> createRewardsForRank(int rank) {
        List<Item> rewards = new ArrayList<>();
        if (rank < 1 || rank > MAX_RANK) {
            return rewards;
        }

        int disguisePercent = getDisguisePercent(rank);
        int petPercent = getPetPercent(rank);
        int goldQuantity = getGoldQuantity(rank);

        Item disguise = createRewardItem(randomDisguiseId(), 1);
        addPercentOptions(disguise, disguisePercent, disguisePercent, disguisePercent);
        if (rank <= 3) {
            disguise.itemOptions.add(new Item.ItemOption(OPTION_CRIT_DAME_PERCENT, getCritDamePercent(rank)));
        }
        if (rank == 1) {
            disguise.itemOptions.add(new Item.ItemOption(OPTION_SEXY_DAME_PERCENT, 10));
        }
        if (rank >= 4) {
            disguise.itemOptions.add(new Item.ItemOption(OPTION_EXPIRE_DAYS, 2));
        }
        rewards.add(disguise);

        Item pet = createRewardItem(randomPetId(), 1);
        addPercentOptions(pet, petPercent, petPercent, petPercent);
        if (rank >= 4) {
            pet.itemOptions.add(new Item.ItemOption(OPTION_EXPIRE_DAYS, 1));
        }
        rewards.add(pet);

        Item thoiVang = createRewardItem(457, goldQuantity);
        thoiVang.itemOptions.add(new Item.ItemOption(OPTION_CANNOT_TRADE, 0));
        rewards.add(thoiVang);

        return rewards;
    }

    private int getDisguisePercent(int rank) {
        return switch (rank) {
            case 1 -> 40;
            case 2, 4 -> 35;
            case 3, 5 -> 30;
            default -> 0;
        };
    }

    private int getCritDamePercent(int rank) {
        return switch (rank) {
            case 1 -> 25;
            case 2 -> 20;
            case 3 -> 15;
            default -> 0;
        };
    }

    private int getPetPercent(int rank) {
        return switch (rank) {
            case 1 -> 20;
            case 2, 4 -> 15;
            case 3, 5 -> 10;
            default -> 0;
        };
    }

    private int getGoldQuantity(int rank) {
        return Math.max(1_000, 6_000 - rank * 1_000);
    }

    private int randomDisguiseId() {
        return TOP_SEASON_DISGUISE_IDS[Util.nextInt(0, TOP_SEASON_DISGUISE_IDS.length - 1)];
    }

    private int randomPetId() {
        return TOP_SEASON_PET_IDS[Util.nextInt(0, TOP_SEASON_PET_IDS.length - 1)];
    }

    private Item createRewardItem(int itemId, int quantity) {
        Item item = ItemService.gI().createNewItem((short) itemId, quantity);
        item.itemOptions.clear();
        return item;
    }

    private void addPercentOptions(Item item, int dame, int hp, int ki) {
        item.itemOptions.add(new Item.ItemOption(OPTION_DAME_PERCENT, dame));
        item.itemOptions.add(new Item.ItemOption(OPTION_HP_PERCENT, hp));
        item.itemOptions.add(new Item.ItemOption(OPTION_KI_PERCENT, ki));
    }

    private boolean canAddRewards(Player player, Item... rewards) {
        if (player == null || player.inventory == null || rewards == null || rewards.length == 0) {
            return false;
        }
        List<Item> preview = InventoryService.gI().copyItemsBag(player);
        for (Item reward : rewards) {
            if (reward == null || !reward.isNotNullItem() || reward.quantity <= 0) {
                return false;
            }
            if (!InventoryService.gI().addItemList(preview, ItemService.gI().copyItem(reward))) {
                return false;
            }
        }
        return true;
    }

    private List<Item> copyItems(List<Item> items) {
        List<Item> copies = new ArrayList<>();
        if (items != null) {
            for (Item item : items) {
                copies.add(ItemService.gI().copyItem(item));
            }
        }
        return copies;
    }

    @SuppressWarnings("unchecked")
    private String toJson(List<Item> items) {
        JSONArray arr = new JSONArray();
        if (items != null) {
            for (Item item : items) {
                if (item == null || !item.isNotNullItem() || item.quantity <= 0) {
                    continue;
                }
                JSONArray dataItem = new JSONArray();
                JSONArray options = new JSONArray();
                dataItem.add((int) item.template.id);
                dataItem.add(item.quantity);
                for (Item.ItemOption io : item.itemOptions) {
                    JSONArray opt = new JSONArray();
                    opt.add(io.optionTemplate.id);
                    opt.add(io.param);
                    options.add(opt.toJSONString());
                }
                dataItem.add(options.toJSONString());
                dataItem.add(item.createTime);
                arr.add(dataItem.toJSONString());
            }
        }
        return arr.toJSONString();
    }

    private List<Item> parseItems(String json) {
        List<Item> items = new ArrayList<>();
        try {
            Object parsed = JSONValue.parse(json == null || json.isEmpty() ? "[]" : json);
            if (!(parsed instanceof JSONArray)) {
                return items;
            }
            JSONArray arr = (JSONArray) parsed;
            for (Object obj : arr) {
                JSONArray dataItem = (JSONArray) JSONValue.parse(String.valueOf(obj));
                if (dataItem == null || dataItem.size() < 4) {
                    continue;
                }
                short tempId = Short.parseShort(String.valueOf(dataItem.get(0)));
                int quantity = Integer.parseInt(String.valueOf(dataItem.get(1)));
                if (tempId == -1 || quantity <= 0) {
                    continue;
                }
                Item item = ItemService.gI().createNewItem(tempId, quantity);
                item.itemOptions.clear();
                JSONArray options = (JSONArray) JSONValue.parse(String.valueOf(dataItem.get(2)).replaceAll("\\\"", ""));
                if (options != null) {
                    for (Object opObj : options) {
                        JSONArray opt = (JSONArray) JSONValue.parse(String.valueOf(opObj));
                        if (opt != null && opt.size() >= 2) {
                            item.itemOptions.add(new Item.ItemOption(
                                    Integer.parseInt(String.valueOf(opt.get(0))),
                                    Integer.parseInt(String.valueOf(opt.get(1)))));
                        }
                    }
                }
                item.createTime = Long.parseLong(String.valueOf(dataItem.get(3)));
                items.add(item);
            }
        } catch (Exception e) {
            Logger.logException(TopSeasonService.class, e, "Lỗi parse rewards_json top mùa");
        }
        return items;
    }

    private SeasonInfo readSeason(ResultSet rs) throws Exception {
        SeasonInfo s = new SeasonInfo();
        s.id = rs.getInt("id");
        s.seasonNo = rs.getInt("season_no");
        s.startTime = toLocal(rs.getTimestamp("start_time"));
        s.lockTime = toLocal(rs.getTimestamp("lock_time"));
        s.finalized = rs.getBoolean("finalized");
        return s;
    }

    private RewardRow readReward(ResultSet rs) throws Exception {
        RewardRow r = new RewardRow();
        r.id = rs.getLong("id");
        r.seasonId = rs.getInt("season_id");
        r.seasonNo = rs.getInt("season_no");
        r.accountId = rs.getInt("account_id");
        r.rank = rs.getInt("rank_no");
        r.points = rs.getInt("points");
        r.rewardsJson = rs.getString("rewards_json");
        return r;
    }

    private LocalDateTime toLocal(Timestamp timestamp) {
        return timestamp.toInstant().atZone(ZONE_ID).toLocalDateTime();
    }

    private String format(LocalDateTime time) {
        return time != null ? time.format(DATE_TIME) : "Không rõ";
    }

    private String formatNumber(long value) {
        return String.format("%,d", value).replace(',', '.');
    }

    private static final class SeasonInfo {
        int id;
        int seasonNo;
        LocalDateTime startTime;
        LocalDateTime lockTime;
        boolean finalized;
    }

    private static final class TopEntry {
        int rank;
        int accountId;
        int playerId;
        String playerName;
        int points;
    }

    private static final class RewardRow {
        long id;
        int seasonId;
        int seasonNo;
        int accountId;
        int rank;
        int points;
        String rewardsJson;
    }
}
