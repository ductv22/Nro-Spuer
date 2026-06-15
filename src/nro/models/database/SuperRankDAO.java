package nro.models.database;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import nro.models.data.LocalManager;
import nro.models.matches.dai_hoi_vo_thuat.SuperRank;
import nro.models.matches.dai_hoi_vo_thuat.SuperRankBuilder;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import nro.models.player.Player;
import nro.models.player.Inventory;
import org.json.simple.parser.JSONParser;
import nro.models.utils.Logger;
import nro.models.utils.TimeUtil;
import nro.models.utils.Util;
import nro.models.data.LocalResultSet;

public class SuperRankDAO {

    private static long safeGold(long value) {
        if (value < 0) {
            return 0;
        }
        return Math.min(value, Inventory.LIMIT_GOLD);
    }

    private static int safeCurrency(int value) {
        return Math.max(0, value);
    }

    public static List<SuperRankBuilder> getPlayerListInRankRange(int rank, int limit) {
        List<SuperRankBuilder> list = new ArrayList<>();
        try {
            addRankRangeToList(list, 1, 10, 10); // Luôn hiển thị Top 10 đầu bảng.
            addRankRangeToList(list, Math.max(1, rank - 10), rank - 1, 10); // 10 hạng phía trên để thách đấu.
            addRankRangeToList(list, rank, rank, 1); // Luôn hiển thị vị trí hiện tại của bản thân.
            addRankRangeToList(list, rank + 1, rank + 10, 10); // 10 hạng phía dưới để người chơi dễ theo dõi.
            sortByRank(list);
        } catch (Exception e) {
            Logger.logException(SuperRankDAO.class, e, "Lỗi lấy danh sách thách đấu Siêu Hạng");
        }
        return list;
    }

    public static List<SuperRankBuilder> getPlayerListInRank(int rank, int limit) {
        List<SuperRankBuilder> list = new ArrayList<>();
        try {
            LocalResultSet rs = LocalManager.executeQuery(
                    "SELECT sr.* FROM super_rank sr JOIN player p ON p.id = sr.player_id "
                    + "WHERE sr.rank > 0 ORDER BY sr.rank ASC LIMIT ?", limit);
            while (rs.next()) {
                addUniqueByPlayerId(list, readData(rs));
            }
        } catch (Exception e) {
            Logger.logException(SuperRankDAO.class, e, "Lỗi lấy Top 100 Siêu Hạng");
        }
        try {
            addRankRangeToList(list, Math.max(1, rank - 10), rank - 1, 10);
            addRankRangeToList(list, rank, rank, 1);
            addRankRangeToList(list, rank + 1, rank + 10, 10);
            sortByRank(list);
        } catch (Exception e) {
            Logger.logException(SuperRankDAO.class, e, "Lỗi lấy danh sách quanh hạng người chơi Siêu Hạng");
        }
        return list;
    }

    private static void addRankRangeToList(List<SuperRankBuilder> list, int fromRank, int toRank, int limit) throws Exception {
        if (list == null || limit <= 0 || toRank < fromRank || toRank <= 0) {
            return;
        }
        int safeFromRank = Math.max(1, fromRank);
        LocalResultSet rs = LocalManager.executeQuery(
                "SELECT sr.* FROM super_rank sr JOIN player p ON p.id = sr.player_id "
                + "WHERE sr.rank >= ? AND sr.rank <= ? AND sr.rank > 0 "
                + "ORDER BY sr.rank ASC LIMIT ?",
                safeFromRank, toRank, limit);
        while (rs.next()) {
            addUniqueByPlayerId(list, readData(rs));
        }
    }

    private static void addUniqueByPlayerId(List<SuperRankBuilder> list, SuperRankBuilder builder) {
        if (builder == null) {
            return;
        }
        for (SuperRankBuilder item : list) {
            if (item != null && item.getId() == builder.getId()) {
                builder.dispose();
                return;
            }
        }
        list.add(builder);
    }

    private static void sortByRank(List<SuperRankBuilder> list) {
        Collections.sort(list, (a, b) -> Integer.compare(a.getRank(), b.getRank()));
    }

    public static int random(int rank) {
        if (rank > 10000) {
            return Util.nextInt(6666, 10000);
        } else if (rank > 6666) {
            return Util.nextInt(3333, 6666);
        } else if (rank > 3333) {
            return Util.nextInt(1000, 3333);
        } else if (rank > 1000) {
            return Util.nextInt(666, 1000);
        } else if (rank > 666) {
            return Util.nextInt(333, 666);
        } else if (rank > 333) {
            return Util.nextInt(100, 333);
        }
        return -1;
    }


    public static synchronized void syncPlayersFromPlayerTable() {
        try {
            LocalManager.executeUpdate(
                    "DELETE sr FROM super_rank sr LEFT JOIN player p ON p.id = sr.player_id WHERE p.id IS NULL");
            LocalResultSet rs = LocalManager.executeQuery(
                    "SELECT p.id, p.name, p.head, p.gender, p.data_point "
                    + "FROM player p LEFT JOIN super_rank sr ON sr.player_id = p.id "
                    + "WHERE sr.player_id IS NULL ORDER BY p.create_time ASC, p.id ASC");
            while (rs.next()) {
                int playerId = rs.getInt("id");
                String name = rs.getString("name");
                int head = rs.getInt("head");
                int gender = rs.getInt("gender");
                String info = buildDefaultInfo(head, gender, rs.getString("data_point"));
                LocalManager.executeUpdate(
                        "INSERT INTO super_rank (player_id, rank, name, info, last_pk_time, last_reward_time, ticket, win, lose, history) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        playerId, 0, name, info, System.currentTimeMillis(), System.currentTimeMillis(), 3, 0, 0, "[]");
            }
            normalizeRanksFromPlayerTable();
        } catch (Exception e) {
            Logger.logException(SuperRankDAO.class, e, "Lỗi đồng bộ player vào bảng super_rank");
        }
    }

    private static void normalizeRanksFromPlayerTable() throws Exception {
        List<RankRow> played = new ArrayList<>();
        List<RankRow> notPlayed = new ArrayList<>();
        LocalResultSet rs = LocalManager.executeQuery(
                "SELECT sr.player_id, sr.rank, sr.win, sr.lose, sr.history "
                + "FROM super_rank sr JOIN player p ON p.id = sr.player_id "
                + "ORDER BY sr.rank ASC, p.create_time ASC, p.id ASC");
        while (rs.next()) {
            RankRow row = new RankRow(rs.getInt("player_id"), Math.max(1, rs.getInt("rank")));
            if (isPlayedRank(rs.getInt("win"), rs.getInt("lose"), rs.getString("history"))) {
                played.add(row);
            } else {
                notPlayed.add(row);
            }
        }
        int notPlayedIndex = 0;
        int nextRank = 1;
        for (RankRow row : played) {
            int targetRank = Math.max(nextRank, row.rank);
            while (nextRank < targetRank && notPlayedIndex < notPlayed.size()) {
                updateRank(notPlayed.get(notPlayedIndex++).playerId, nextRank++);
            }
            updateRank(row.playerId, nextRank++);
        }
        while (notPlayedIndex < notPlayed.size()) {
            updateRank(notPlayed.get(notPlayedIndex++).playerId, nextRank++);
        }
    }

    private static boolean isPlayedRank(int win, int lose, String history) {
        if (win > 0 || lose > 0) {
            return true;
        }
        return history != null && !history.trim().isEmpty() && !"[]".equals(history.trim());
    }

    private static void updateRank(int playerId, int rank) throws Exception {
        LocalManager.executeUpdate("UPDATE super_rank SET rank = ? WHERE player_id = ?", rank, playerId);
    }

    private static String buildDefaultInfo(int head, int gender, String dataPoint) {
        JSONObject info = new JSONObject();
        info.put("head", head > 0 ? head : defaultHead(gender));
        info.put("body", defaultBody(gender));
        info.put("leg", defaultLeg(gender));
        info.put("hp", 1000);
        info.put("dame", 100);
        info.put("def", 0);
        try {
            JSONArray data = (JSONArray) new JSONParser().parse(dataPoint);
            if (data != null) {
                if (data.size() > 5) {
                    info.put("hp", Long.parseLong(String.valueOf(data.get(5))));
                }
                if (data.size() > 7) {
                    info.put("dame", Long.parseLong(String.valueOf(data.get(7))));
                }
                if (data.size() > 8) {
                    info.put("def", Integer.parseInt(String.valueOf(data.get(8))));
                }
            }
        } catch (Exception e) {
        }
        return info.toString();
    }

    private static int defaultHead(int gender) {
        return switch (gender) {
            case 1 -> 9;
            case 2 -> 6;
            default -> 64;
        };
    }

    private static int defaultBody(int gender) {
        return switch (gender) {
            case 1 -> 10;
            case 2 -> 7;
            default -> 14;
        };
    }

    private static int defaultLeg(int gender) {
        return switch (gender) {
            case 1 -> 11;
            case 2 -> 8;
            default -> 15;
        };
    }

    private static class RankRow {

        private final int playerId;
        private final int rank;

        private RankRow(int playerId, int rank) {
            this.playerId = playerId;
            this.rank = rank;
        }
    }

    public static SuperRankBuilder readData(LocalResultSet rs) throws Exception {

        SuperRankBuilder superRankbuilder = new SuperRankBuilder();

        if (rs != null) {
            superRankbuilder.setId(rs.getInt("player_id"));
            superRankbuilder.setName(rs.getString("name"));
            superRankbuilder.setRank(rs.getInt("rank"));
            superRankbuilder.setLastPKTime(rs.getLong("last_pk_time"));
            superRankbuilder.setLastTimeReward(rs.getLong("last_reward_time"));
            superRankbuilder.setTicket(rs.getInt("ticket"));

            StringBuilder text = new StringBuilder();
            JSONParser parser = new JSONParser();
            JSONObject info;

            try {
                info = (JSONObject) parser.parse(rs.getString("info"));
                if (info != null) {
                    superRankbuilder.setHead(((Long) info.get("head")).intValue());
                    superRankbuilder.setBody(((Long) info.get("body")).intValue());
                    superRankbuilder.setLeg(((Long) info.get("leg")).intValue());
                    text.append("HP: ").append(Util.formatNumber(((Long) info.get("hp")).intValue())).append("\n");
                    text.append("Sức đánh: ").append(Util.formatNumber(((Long) info.get("dame")).intValue())).append("\n");
                    text.append("Giáp: ").append(Util.formatNumber(((Long) info.get("def")).intValue())).append("\n");
                }
            } catch (Exception e) {
            }

            JSONArray historyList;

            try {
                historyList = (JSONArray) parser.parse(rs.getString("history"));
                if (historyList != null) {
                    text.append(rs.getInt("win")).append(":").append(rs.getInt("lose"));
                    for (Object obj : historyList) {
                        JSONObject history = (JSONObject) obj;
                        text.append("\n").append((String) history.get("event")).append(" ")
                                .append(TimeUtil.getTimeLeft((Long) history.get("timestamp")));
                    }
                } else {
                    text.append("Thắng/Thua: ").append(rs.getInt("win")).append("/").append(rs.getInt("lose"));
                }
            } catch (Exception e) {
            }

            superRankbuilder.setInfo(text.toString());
        }

        return superRankbuilder;
    }

    public static void updatePlayer(Player player) {
        // FIX(NPE_GUARD): tránh save super rank khi player/idMark đã bị dispose.
        if (player == null || player.idMark == null || !player.idMark.isLoadedAllDataPlayer()) {
            return;
        }
        {
            try {
                JSONArray dataArray = new JSONArray();

                player.inventory.gold = safeGold(player.inventory.gold);
                player.inventory.gem = safeCurrency(player.inventory.gem);
                player.inventory.ruby = safeCurrency(player.inventory.ruby);
                player.inventory.coupon = safeCurrency(player.inventory.coupon);
                player.inventory.event = safeCurrency(player.inventory.event);
                dataArray.add(player.inventory.gold);
                dataArray.add(player.inventory.gem);
                dataArray.add(player.inventory.ruby);
                dataArray.add(player.inventory.coupon);
                dataArray.add(player.inventory.event);
                String inventory = dataArray.toJSONString();
                dataArray.clear();
                updateData(player);
                String query = "UPDATE player SET data_inventory = ? WHERE id = ?";
                LocalManager.executeUpdate(query, inventory, player.id);
            } catch (Exception e) {
                Logger.logException(SuperRankDAO.class, e);
            }
        }
    }

    public static void loadData(Player player) {
        try {
            LocalResultSet rs = LocalManager.executeQuery("SELECT * FROM super_rank WHERE player_id = ?", player.id);
            if (rs.first()) {
                player.superRank.rank = rs.getInt("rank");
                player.superRank.lastPKTime = rs.getLong("last_pk_time");
                player.superRank.lastRewardTime = rs.getLong("last_reward_time");
                player.superRank.ticket = rs.getInt("ticket");
                player.superRank.win = rs.getInt("win");
                player.superRank.lose = rs.getInt("lose");

                JSONParser parser = new JSONParser();
                JSONArray history = (JSONArray) parser.parse(rs.getString("history"));
                for (Object doc : history) {
                    JSONObject obj = (JSONObject) doc;
                    String event = (String) obj.get("event");
                    Long timestamp = (Long) obj.get("timestamp");
                    player.superRank.history.add(event);
                    player.superRank.lastTime.add(timestamp);
                }
            }

            if (Util.isAfterMidnight(player.superRank.lastPKTime)) {
                if (player.superRank.ticket < 3) {
                    player.superRank.ticket++;
                }
                player.superRank.lastPKTime = System.currentTimeMillis();
            }
        } catch (Exception e) {
        }
    }

    public static int getRank(int playerId) {
        try {
            LocalResultSet rs = LocalManager.executeQuery("SELECT rank FROM super_rank WHERE player_id = ?", playerId);
            if (rs.first()) {
                return rs.getInt("rank");
            }
        } catch (Exception e) {
        }
        return getCurrentHighestRank() + 1;
    }

    public static int getCurrentHighestRank() {
        try {
            LocalResultSet rs = LocalManager.executeQuery("SELECT rank FROM super_rank ORDER BY rank DESC LIMIT 1");
            if (rs.first()) {
                return rs.getInt("rank");
            }
        } catch (Exception e) {
            Logger.logException(SuperRankDAO.class, e);
        }
        return 0;
    }

    public static void insertData(Player player) {
        JSONArray historyList = new JSONArray();
        for (int i = 0; i < player.superRank.history.size(); i++) {
            JSONObject history = new JSONObject();
            history.put("event", player.superRank.history.get(i));
            history.put("timestamp", player.superRank.lastPKTime);
            historyList.add(history.toJSONString());
        }
        JSONObject info = new JSONObject();
        info.put("head", player.getHead());
        info.put("body", player.getBody());
        info.put("leg", player.getLeg());
        info.put("hp", player.nPoint.hpMax);
        info.put("dame", player.nPoint.dame);
        info.put("def", player.nPoint.def);
        try {
            LocalManager.executeUpdate("INSERT INTO `super_rank` (`player_id`, `rank`, `name`, `info`, `last_pk_time`, `last_reward_time`, `ticket`, `win`, `lose`, `history`)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    player.id,
                    player.superRank.rank,
                    player.name,
                    info.toString(),
                    player.superRank.lastPKTime,
                    player.superRank.lastRewardTime,
                    player.superRank.ticket,
                    player.superRank.win,
                    player.superRank.lose,
                    historyList.toString());
            Logger.successln(player.name + ": Data inserted successfully....");
        } catch (Exception e) {
            Logger.logException(SuperRankDAO.class, e);
        }
    }

    public static void updateData(Player player) {
        JSONArray historyList = new JSONArray();
        for (int i = 0; i < player.superRank.history.size(); i++) {
            JSONObject history = new JSONObject();
            history.put("event", player.superRank.history.get(i));
            history.put("timestamp", player.superRank.lastTime.get(i));
            historyList.add(history.toJSONString());
        }
        JSONObject info = new JSONObject();
        info.put("head", player.getHead());
        info.put("body", player.getBody());
        info.put("leg", player.getLeg());
        info.put("hp", player.nPoint.hpMax);
        info.put("dame", player.nPoint.dame);
        info.put("def", player.nPoint.def);
        try {
            LocalManager.executeUpdate("UPDATE `super_rank` SET `rank` = ?, `name` = ?, `info` = ?,"
                    + "last_pk_time = ?, last_reward_time = ?, `ticket` = ?, `win` = ?, `lose` = ?, `history` = ? WHERE `player_id` = ?",
                    player.superRank.rank,
                    player.name,
                    info.toString(),
                    player.superRank.lastPKTime,
                    player.superRank.lastRewardTime,
                    player.superRank.ticket,
                    player.superRank.win,
                    player.superRank.lose,
                    historyList.toString(),
                    player.id);
            Logger.successln(Logger.PURPLE + player.name + ": Data update successfully....");
        } catch (Exception e) {
            Logger.logException(SuperRank.class, e);
        }
    }
}
