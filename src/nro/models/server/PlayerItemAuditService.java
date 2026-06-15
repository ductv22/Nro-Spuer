package nro.models.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import nro.models.item.Item;
import nro.models.player.Player;
import nro.models.utils.Logger;

public final class PlayerItemAuditService {

    public static final int WATCH_ITEM_ID = 457;
    public static final int ABNORMAL_DELTA = 500;
    private static final long POLL_SECONDS = 10L;

    private static final PlayerItemAuditService INSTANCE = new PlayerItemAuditService();

    private final ScheduledExecutorService scheduler;
    private final Map<Integer, Integer> lastKnownTotal = new ConcurrentHashMap<>();
    private final List<String> recentAlerts = new ArrayList<>();
    private volatile String lastAlert = "Chưa có cảnh báo bất thường";
    private volatile boolean started;

    private PlayerItemAuditService() {
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "PlayerItemAuditService");
            t.setDaemon(true);
            return t;
        });
    }

    public static PlayerItemAuditService gI() {
        return INSTANCE;
    }

    public synchronized void ensureStarted() {
        if (started) {
            return;
        }
        started = true;
        scheduler.scheduleAtFixedRate(() -> {
            try {
                scanOnlinePlayers();
            } catch (Exception e) {
                Logger.logException(PlayerItemAuditService.class, e, "scanOnlinePlayers");
            }
        }, 8L, POLL_SECONDS, TimeUnit.SECONDS);
    }

    public int countWatchedItemInBag(Player player) {
        return countItemInList(player != null && player.inventory != null ? player.inventory.itemsBag : null, WATCH_ITEM_ID);
    }

    public int countWatchedItemInBox(Player player) {
        return countItemInList(player != null && player.inventory != null ? player.inventory.itemsBox : null, WATCH_ITEM_ID);
    }

    public int countWatchedItemTotal(Player player) {
        return countWatchedItemInBag(player) + countWatchedItemInBox(player);
    }

    public String getLastAlert() {
        return lastAlert;
    }

    public List<String> getRecentAlertsSnapshot() {
        synchronized (recentAlerts) {
            return new ArrayList<>(recentAlerts);
        }
    }

    private void scanOnlinePlayers() {
        List<Player> players = new ArrayList<>(Client.gI().getPlayers());
        for (Player player : players) {
            if (player == null || player.beforeDispose || player.inventory == null) {
                continue;
            }
            int now = countWatchedItemTotal(player);
            Integer before = lastKnownTotal.put((int) player.id, now);
            if (before != null) {
                int delta = now - before;
                if (delta >= ABNORMAL_DELTA) {
                    String msg = String.format("[%s] CANH BAO 457 | %s(id=%d) tang %d | bag=%d | box=%d | total=%d | map=%s",
                            nowText(), safeName(player), player.id, delta,
                            countWatchedItemInBag(player), countWatchedItemInBox(player), now,
                            player.zone != null && player.zone.map != null ? player.zone.map.mapName : "unknown");
                    rememberAlert(msg);
                    appendLine(Paths.get("log", "item457_watch.log"), msg);
                }
            }
        }
    }

    public void logTrade(Player from, Player to, int goldFrom, int goldTo, List<Item> itemsFrom, List<Item> itemsTo) {
        if (from == null || to == null) {
            return;
        }
        String line = String.format("[%s] TRADE | %s -> %s | gold=%d | %s | %s",
                nowText(), safeName(from), safeName(to), goldFrom,
                summarizeItems(itemsFrom), summarizeItems(itemsTo));
        appendLine(Paths.get("log", "trade_audit.log"), line);

        int watchedFrom = sumWatched(itemsFrom);
        int watchedTo = sumWatched(itemsTo);
        if (watchedFrom > 0 || watchedTo > 0) {
            String msg = String.format("[%s] TRADE_457 | %s -> %s | gui=%d | nhan=%d",
                    nowText(), safeName(from), safeName(to), watchedFrom, watchedTo);
            appendLine(Paths.get("log", "item457_watch.log"), msg);
            rememberAlert(msg);
        }
    }

    private int sumWatched(List<Item> items) {
        int total = 0;
        if (items == null) {
            return 0;
        }
        for (Item item : items) {
            if (item != null && item.isNotNullItem() && item.template.id == WATCH_ITEM_ID) {
                total += Math.max(0, item.quantity);
            }
        }
        return total;
    }

    private String summarizeItems(List<Item> items) {
        if (items == null || items.isEmpty()) {
            return "items=[]";
        }
        Map<Integer, Integer> totalById = new LinkedHashMap<>();
        Map<Integer, String> nameById = new LinkedHashMap<>();
        for (Item item : items) {
            if (item == null || !item.isNotNullItem() || item.template == null) {
                continue;
            }
            int itemId = item.template.id;
            int qty = Math.max(0, item.quantity);
            totalById.put(itemId, totalById.getOrDefault(itemId, 0) + qty);
            nameById.putIfAbsent(itemId, item.template.name == null ? "unknown" : item.template.name);
        }
        if (totalById.isEmpty()) {
            return "items=[]";
        }
        StringBuilder sb = new StringBuilder("items=[");
        boolean first = true;
        for (Map.Entry<Integer, Integer> entry : totalById.entrySet()) {
            if (!first) {
                sb.append("; ");
            }
            first = false;
            int itemId = entry.getKey();
            sb.append(nameById.get(itemId))
                    .append("(id=")
                    .append(itemId)
                    .append(",qty=")
                    .append(entry.getValue())
                    .append(')');
        }
        sb.append(']');
        return sb.toString();
    }

    private void rememberAlert(String msg) {
        lastAlert = msg;
        synchronized (recentAlerts) {
            recentAlerts.add(0, msg);
            while (recentAlerts.size() > 20) {
                recentAlerts.remove(recentAlerts.size() - 1);
            }
        }
    }

    private static int countItemInList(List<Item> items, int itemId) {
        int total = 0;
        if (items == null) {
            return 0;
        }
        for (Item item : items) {
            if (item != null && item.isNotNullItem() && item.template.id == itemId) {
                total += Math.max(0, item.quantity);
            }
        }
        return total;
    }

    private static void appendLine(Path path, String line) {
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.write(path, (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            Logger.logException(PlayerItemAuditService.class, e, "appendLine " + path);
        }
    }

    private static String safeName(Player player) {
        String name = player.name == null ? "unknown" : player.name;
        return name + "(id=" + player.id + ")";
    }

    private static String nowText() {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss dd/MM/yyyy");
        sdf.setTimeZone(TimeZone.getDefault());
        return sdf.format(new Date());
    }
}
