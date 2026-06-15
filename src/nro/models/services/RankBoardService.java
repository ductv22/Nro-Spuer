package nro.models.services;

import nro.models.data.LocalManager;
import nro.models.matches.TOP;
import nro.models.player.Player;
import nro.models.server.Client;
import nro.models.server.Manager;
import nro.models.task.SubTaskMain;
import nro.models.task.TaskMain;
import nro.models.utils.Util;
import org.json.simple.JSONArray;
import org.json.simple.JSONValue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import nro.models.database.MrBlue;


public class RankBoardService {

    private static final int LIMIT = 20; // top 20
    private static final long REFRESH_SECONDS = 30; // refresh 30 giây
    private static RankBoardService instance;

    private final AtomicBoolean started = new AtomicBoolean(false);
    private ScheduledExecutorService scheduler;

    private volatile List<TOP> topPower = new ArrayList<>();
    private volatile List<TOP> topTask = new ArrayList<>();
    private volatile List<TOP> topNap = new ArrayList<>();
    private volatile List<TOP> topCombat = new ArrayList<>();

    public static RankBoardService gI() {
        if (instance == null) {
            instance = new RankBoardService();
        }
        return instance;
    }

    public void start() {
        if (started.compareAndSet(false, true)) {
            scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "RankBoardService");
                t.setDaemon(true);
                return t;
            });
            scheduler.scheduleAtFixedRate(this::safeRefresh, 3, REFRESH_SECONDS, TimeUnit.SECONDS);
            safeRefresh();
        }
    }

    public void stop() {
        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.shutdown();
        }
    }

    private void safeRefresh() {
        try {
            refresh();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public List<TOP> getTopPower() {
        return topPower;
    }

    public List<TOP> getTopTask() {
        return topTask;
    }

    public List<TOP> getTopNap() {
        return topNap;
    }

    public List<TOP> getTopCombat() {
        return topCombat;
    }

    private void refresh() throws Exception {
        Map<Integer, Snapshot> byPlayer = loadSnapshotsFromDb();

        // đè dữ liệu online để realtime hơn
        overlayOnlinePlayers(byPlayer);

        List<Snapshot> values = new ArrayList<>(byPlayer.values());

        this.topPower = values.stream()
                .filter(s -> getTotalPower(s) > 0)
                .sorted(Comparator.comparingLong((Snapshot s) -> getTotalPower(s)).reversed())
                .limit(LIMIT)
                .map(this::toTopPower)
                .collect(Collectors.toList());

        this.topTask = values.stream()
                .filter(s -> s.taskId >= 0)
                .sorted(Comparator.comparingInt((Snapshot s) -> s.taskId).reversed()
                        .thenComparing(Comparator.comparingInt((Snapshot s) -> s.taskIndex).reversed()))
                .limit(LIMIT)
                .map(this::toTopTask)
                .collect(Collectors.toList());

        Map<Integer, Snapshot> bestByAccount = new HashMap<>();
        for (Snapshot s : values) {
            if (s.tongnap <= 0) {
                continue;
            }
            Snapshot old = bestByAccount.get(s.accountId);
            if (old == null || s.power > old.power) {
                bestByAccount.put(s.accountId, s);
            }
        }

        this.topNap = bestByAccount.values().stream()
                .sorted(Comparator.comparingInt((Snapshot s) -> s.tongnap).reversed())
                .limit(LIMIT)
                .map(this::toTopNap)
                .collect(Collectors.toList());

        // top chiến lực: lấy theo chỉ số thật sau khi mặc đồ
        List<CombatSnapshot> combatValues = new ArrayList<>();

        for (Snapshot s : values) {
            Player pl = getDisplayPlayer(s.playerId);

            CombatSnapshot cs = new CombatSnapshot();
            cs.playerId = s.playerId;
            cs.accountId = s.accountId;
            cs.name = s.name;

            if (pl != null) {
                cs.name = pl.name;
                cs.power = pl.nPoint.power;
                cs.hp = pl.nPoint.hpMax;
                cs.ki = pl.nPoint.mpMax;
                cs.dame = pl.nPoint.dame;
            } else {
                // fallback nếu không load được player
                cs.power = s.power;
                cs.hp = s.hp;
                cs.ki = s.ki;
                cs.dame = s.dame;
            }

            combatValues.add(cs);
        }

        this.topCombat = combatValues.stream()
                .filter(s -> s.dame > 0 || s.hp > 0 || s.ki > 0 || s.power > 0)
                .sorted(Comparator.comparingLong((CombatSnapshot s) -> s.dame).reversed()
                        .thenComparing(Comparator.comparingLong((CombatSnapshot s) -> s.hp).reversed())
                        .thenComparing(Comparator.comparingLong((CombatSnapshot s) -> s.ki).reversed())
                        .thenComparing(Comparator.comparingLong((CombatSnapshot s) -> s.power).reversed()))
                .limit(LIMIT)
                .map(s -> {
                    Snapshot snap = new Snapshot();
                    snap.playerId = s.playerId;
                    snap.accountId = s.accountId;
                    snap.name = s.name;
                    snap.power = s.power;
                    snap.hp = s.hp;
                    snap.ki = s.ki;
                    snap.dame = s.dame;
                    return toTopCombat(snap);
                })
                .collect(Collectors.toList());
    }

    private Map<Integer, Snapshot> loadSnapshotsFromDb() throws Exception {
        Map<Integer, Snapshot> map = new HashMap<>();

        String query = "SELECT p.id, p.account_id, p.name, p.data_point, p.data_task, p.pet, a.tongnap " +
                "FROM player p " +
                "JOIN account a ON a.id = p.account_id " +
                "WHERE a.is_admin = 0";

        try (Connection con = LocalManager.getConnection();
             PreparedStatement ps = con.prepareStatement(query);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Snapshot s = new Snapshot();
                s.playerId = rs.getInt("id");
                s.accountId = rs.getInt("account_id");
                s.name = rs.getString("name");
                s.tongnap = rs.getInt("tongnap");

                parseDataPoint(s, rs.getString("data_point"));
                parseDataTask(s, rs.getString("data_task"));
                parsePetPower(s, rs.getString("pet"));

                map.put(s.playerId, s);
            }
        }

        return map;
    }

    private void overlayOnlinePlayers(Map<Integer, Snapshot> map) {
        for (Player p : Client.gI().getPlayers()) {
            if (p == null || p.getSession() == null || p.getSession().isAdmin) {
                continue;
            }

            Snapshot s = map.computeIfAbsent((int) p.id, k -> new Snapshot());
            s.playerId = (int) p.id;
            s.accountId = p.getSession().userId;
            s.name = p.name;
            s.tongnap = p.getSession().tongnap;

            // realtime hơn SQL
            s.power = p.nPoint.power;
            s.petPower = p.pet != null && p.pet.nPoint != null ? p.pet.nPoint.power : 0;
            s.hp = p.nPoint.hpg;
            s.ki = p.nPoint.mpg;
            s.dame = p.nPoint.dameg;

            if (p.playerTask != null && p.playerTask.taskMain != null) {
                s.taskId = p.playerTask.taskMain.id;
                s.taskIndex = p.playerTask.taskMain.index;
            }
        }
    }

    private void parseDataPoint(Snapshot s, String dataPoint) {
        try {
            JSONArray arr = (JSONArray) JSONValue.parse(dataPoint);
            s.power = Long.parseLong(String.valueOf(arr.get(1))); // sức mạnh
            s.hp = Long.parseLong(String.valueOf(arr.get(5)));    // hp
            s.ki = Long.parseLong(String.valueOf(arr.get(6)));    // ki
            s.dame = Long.parseLong(String.valueOf(arr.get(7)));  // sức đánh
        } catch (Exception ignored) {
        }
    }

    private void parseDataTask(Snapshot s, String dataTask) {
        try {
            JSONArray arr = (JSONArray) JSONValue.parse(dataTask);
            s.taskId = Integer.parseInt(String.valueOf(arr.get(0)));
            s.taskIndex = Integer.parseInt(String.valueOf(arr.get(1)));
        } catch (Exception ignored) {
        }
    }

    private void parsePetPower(Snapshot s, String petData) {
        try {
            JSONArray pet = (JSONArray) JSONValue.parse(petData);
            if (pet == null || pet.isEmpty() || pet.size() <= 1) {
                s.petPower = 0;
                return;
            }
            JSONArray point = (JSONArray) JSONValue.parse(String.valueOf(pet.get(1)));
            if (point == null || point.size() <= 1) {
                s.petPower = 0;
                return;
            }
            s.petPower = Long.parseLong(String.valueOf(point.get(1)));
        } catch (Exception ignored) {
            s.petPower = 0;
        }
    }

    private long getTotalPower(Snapshot s) {
        if (s == null) {
            return 0;
        }
        long masterPower = Math.max(0, s.power);
        long petPower = Math.max(0, s.petPower);
        if (Long.MAX_VALUE - masterPower < petPower) {
            return Long.MAX_VALUE;
        }
        return masterPower + petPower;
    }

    private TOP toTopPower(Snapshot s) {
        long masterPower = Math.max(0, s.power);
        long petPower = Math.max(0, s.petPower);
        long totalPower = getTotalPower(s);
        String totalPowerText = Util.powerToString(totalPower);
        String masterPowerText = Util.powerToString(masterPower);
        String petPowerText = Util.powerToString(petPower);
        return TOP.builder()
                .id_player(s.playerId)
                .power(totalPower)
                .paramCompare(totalPower)
                .info1(totalPowerText)
                .info2("Sức mạnh: " + masterPowerText + "\nSức mạnh đệ tử: " + petPowerText)
                .build();
    }

    private TOP toTopTask(Snapshot s) {
        String[] taskInfo = resolveTaskInfo(s.taskId, s.taskIndex);
        return TOP.builder()
                .id_player(s.playerId)
                .info1(taskInfo[0])
                .info2(taskInfo[1])
                .build();
    }

    private TOP toTopNap(Snapshot s) {
        String napText = formatTongNap(s.tongnap);
        return TOP.builder()
                .id_player(s.playerId)
                .info1(napText)
                .info2("Tổng nạp: " + napText)
                .build();
    }

    private TOP toTopCombat(Snapshot s) {
    Player pl = getDisplayPlayer(s.playerId);

    String name = s.name;
    short head = 0;
    short body = 0;
    short leg = 0;

    long power = s.power;
    int hp = (int) s.hp;
    int mp = (int) s.ki;
    int dame = (int) s.dame;
    int def = 0;
    int crit = 0;
    String clanName = null;

        if (pl != null) {
            name = pl.name;
            head = pl.getHead();
            body = pl.getBody();
            leg = pl.getLeg();

            power = pl.nPoint.power;
            hp = pl.nPoint.hpMax;
            mp = pl.nPoint.mpMax;
            dame = pl.nPoint.dame;
            def = pl.nPoint.def;
            crit = pl.nPoint.crit;

            if (pl.clan != null && pl.clan.name != null && !pl.clan.name.isEmpty()) {
                clanName = pl.clan.name;
            }
        }

        StringBuilder detail = new StringBuilder();
        if (clanName != null) {
            detail.append("(Bang : ").append(clanName).append(")\n");
        }
        detail.append("Sức mạnh: ").append(Util.powerToString(power)).append("\n");
        detail.append("HP: ").append(Util.formatNumber(hp))
                .append(" / MP: ").append(Util.formatNumber(mp)).append("\n");
        detail.append("Sức đánh: ").append(Util.formatNumber(dame)).append("\n");
        detail.append("Giáp: ").append(Util.formatNumber(def))
                .append(", Chí mạng: ").append(crit).append("%");

        return TOP.builder()
                .id_player(s.playerId)
                .name(name)
                .head(head)
                .body(body)
                .leg(leg)
                .power(power)
                .hp(hp)
                .ki(mp)
                .sd(dame)
                .info1("SĐ: " + Util.formatNumber(dame)) // dòng ngắn cho danh sách
                .info2(detail.toString())               // popup chi tiết khi bấm vào
                .build();
    }

    private String[] resolveTaskInfo(int taskId, int taskIndex) {
        String line1 = "Nhiệm vụ " + taskId;
        String line2 = "Chưa xác định";

        for (TaskMain task : Manager.TASKS) {
            if (task.id == taskId) {
                if (taskIndex >= 0 && taskIndex < task.subTasks.size()) {
                    SubTaskMain sub = task.subTasks.get(taskIndex);
                    line2 = sub.name;
                } else {
                    line2 = task.name;
                }
                break;
            }
        }

        return new String[]{line1, line2};
    }

    // 10.500.000 -> 10tr500k
    private String formatTongNap(long amount) {
        long ty = amount / 1_000_000_000L;
        long tr = (amount % 1_000_000_000L) / 1_000_000L;
        long k = (amount % 1_000_000L) / 1_000L;

        StringBuilder sb = new StringBuilder();
        if (ty > 0) {
            sb.append(ty).append("ty");
        }
        if (tr > 0) {
            sb.append(tr).append("tr");
        }
        if (k > 0) {
            sb.append(k).append("k");
        }
        if (sb.length() == 0) {
            sb.append(amount);
        }
        return sb.toString();
    }

    private static class Snapshot {
        int playerId;
        int accountId;
        String name;
        long power;
        long petPower;
        long hp;
        long ki;
        long dame;
        int taskId;
        int taskIndex;
        int tongnap;
    }
    
    private static class CombatSnapshot {
    int playerId;
    int accountId;
    String name;
    long power;
    long hp;
    long ki;
    long dame;
}
    
    private Player getDisplayPlayer(int playerId) {
    Player pl = Client.gI().getPlayer(playerId); // ưu tiên online để đúng realtime nhất
    if (pl == null) {
        pl = MrBlue.loadById((long) playerId); // fallback offline
    }
    if (pl != null) {
        pl.setClothes.setup();
        if (pl.pet != null) {
            pl.pet.setClothes.setup();
        }
        pl.nPoint.calPoint();
    }
    return pl;
    }
    
    public TOP getCombatTopByRank(int rank) {
    if (rank < 1 || rank > topCombat.size()) {
        return null;
    }
    return topCombat.get(rank - 1);
    }

    public Player getDisplayPlayerById(int playerId) {
        return getDisplayPlayer(playerId);
    }
    
    
}