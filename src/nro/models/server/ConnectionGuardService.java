package nro.models.server;

import nro.models.network.MySession;
import nro.models.utils.Logger;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public final class ConnectionGuardService {

    private static final ConnectionGuardService INSTANCE = new ConnectionGuardService();

    private static final Path DIR = Paths.get("chongddos");
    private static final Path ACTION_LOG = DIR.resolve("action.log");
    private static final Path ACTIVE_IP_LOG = DIR.resolve("ip.txt");
    private static final Path BLOCKED_IP_FILE = DIR.resolve("blocked_ips.txt");
    private static final Path WHITELIST_FILE = DIR.resolve("allow_ips.txt");
    private static final Path README_FILE = DIR.resolve("README.txt");

    private final ConcurrentMap<String, IpState> ipStates = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, BlockEntry> blockedIps = new ConcurrentHashMap<>();
    private final Set<String> whitelist = ConcurrentHashMap.newKeySet();

    private final AtomicLong totalAccepted = new AtomicLong();
    private final AtomicLong totalRejected = new AtomicLong();
    private final AtomicLong totalAutoBlocked = new AtomicLong();
    private final AtomicLong totalFirewallApplied = new AtomicLong();

    private volatile boolean enabled = true;
    private volatile boolean autoBlock = false;
    private volatile boolean packetGuard = true;
    private volatile boolean firewallEnabled = false;
    private volatile boolean protectLocalhost = false;

    // burst connect guard
    private volatile int burstWindowMs = 10_000;
    // FIX(SHIELD_SENSITIVE_BLOCK): nới mặc định để người chơi reconnect/login lại không bị block nhầm.
    private volatile int burstConnectLimit = 35;

    // login guard: chỉ auto block khi sai đăng nhập quá nhanh trong cửa sổ thời gian này.
    private static final int LOGIN_FAILURE_WINDOW_MS = 60_000;

    // packet/message guard
    private volatile int packetWindowMs = 10_000;
    private volatile int maxPreAuthPacketsPerWindow = 80;
    private volatile int maxAuthedPacketsPerWindow = 300;

    // brute-force login guard
    // FIX(SHIELD_SENSITIVE_BLOCK): yêu cầu >20 lần sai nhanh mới block thay vì cộng dồn vô hạn.
    private volatile int maxWrongLoginBeforeBlock = 20;
    private volatile int tempBlockSeconds = 900;

    private volatile String lastAction = "Chưa có hoạt động";
    private volatile boolean started;
    private ScheduledExecutorService scheduler;

    public static ConnectionGuardService gI() {
        return INSTANCE;
    }

    private ConnectionGuardService() {
        ensureFiles();
        loadWhitelist();
        loadBlockedIps();
    }

    public synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "ConnectionGuardService");
                t.setDaemon(true);
                return t;
            }
        });
        this.scheduler.scheduleAtFixedRate(() -> {
            try {
                cleanupExpiredBlocks();
                cleanupIdleStates();
                flushActiveIps();
            } catch (Exception e) {
                Logger.logThrowableThrottled(ConnectionGuardService.class, e, "ConnectionGuardService.tick", 3000);
            }
        }, 3, 10, TimeUnit.SECONDS);
        logAction("START", "-", "Connection guard started");
    }

    public synchronized void stop() {
        if (!started) {
            return;
        }
        started = false;
        try {
            if (this.scheduler != null) {
                this.scheduler.shutdownNow();
            }
        } catch (Exception ignored) {
        }
        persistBlockedIps();
        flushActiveIps();
        logAction("STOP", "-", "Connection guard stopped");
    }

    public boolean allowIncoming(String ip) {
        if (!enabled) {
            return true;
        }
        if (ip == null || ip.trim().isEmpty()) {
            totalRejected.incrementAndGet();
            return false;
        }
        ip = ip.trim();
        if (isTrusted(ip)) {
            totalAccepted.incrementAndGet();
            noteAccept(ip);
            return true;
        }
        BlockEntry block = blockedIps.get(ip);
        if (block != null && block.isActive()) {
            totalRejected.incrementAndGet();
            touchLastAction("REJECT", ip + " đang nằm trong danh sách block");
            return false;
        }
        long now = System.currentTimeMillis();
        IpState state = ipStates.computeIfAbsent(ip, k -> new IpState());
        synchronized (state) {
            state.acceptTimestamps.addLast(now);
            pruneOld(state.acceptTimestamps, burstWindowMs, now);
            state.lastSeenAt = now;
            state.totalAccepted++;
            if (autoBlock && state.acceptTimestamps.size() > burstConnectLimit) {
                state.connectViolations++;
                blockIp(ip, "Burst connect > " + burstConnectLimit + "/" + burstWindowMs + "ms", tempBlockSeconds, firewallEnabled);
                totalRejected.incrementAndGet();
                return false;
            }
        }
        totalAccepted.incrementAndGet();
        return true;
    }

    public void onConnectionClosed(String ip) {
        if (ip == null || ip.isEmpty()) {
            return;
        }
        IpState state = ipStates.get(ip);
        if (state != null) {
            state.lastSeenAt = System.currentTimeMillis();
        }
    }

    public boolean onMessage(MySession session, byte command) {
        if (!enabled || !packetGuard || session == null) {
            return true;
        }
        String ip = session.getIP();
        if (ip == null || ip.isEmpty() || isTrusted(ip)) {
            return true;
        }
        BlockEntry block = blockedIps.get(ip);
        if (block != null && block.isActive()) {
            return false;
        }
        long now = System.currentTimeMillis();
        IpState state = ipStates.computeIfAbsent(ip, k -> new IpState());
        int limit = (session.player == null) ? maxPreAuthPacketsPerWindow : maxAuthedPacketsPerWindow;
        synchronized (state) {
            state.packetTimestamps.addLast(now);
            pruneOld(state.packetTimestamps, packetWindowMs, now);
            state.lastSeenAt = now;
            state.lastCommand = command;
            if (state.packetTimestamps.size() > limit) {
                state.packetViolations++;
                String reason = "Packet flood > " + limit + "/" + packetWindowMs + "ms";
                if (autoBlock) {
                    blockIp(ip, reason, tempBlockSeconds, firewallEnabled);
                } else {
                    touchLastAction("DROP", ip + " - " + reason);
                }
                return false;
            }
        }
        return true;
    }

    public void onLoginSuccess(String ip, String user) {
        if (ip == null || ip.isEmpty()) {
            return;
        }
        IpState state = ipStates.computeIfAbsent(ip, k -> new IpState());
        synchronized (state) {
            state.loginFailureTimestamps.clear();
            state.wrongLogins = 0;
            state.lastUser = user;
            state.lastSeenAt = System.currentTimeMillis();
        }
        touchLastAction("LOGIN_OK", ip + (user != null ? " user=" + user : ""));
    }

    public void onLoginFailure(String ip, String user, String reason) {
        if (!enabled || ip == null || ip.isEmpty() || isTrusted(ip)) {
            return;
        }
        long now = System.currentTimeMillis();
        IpState state = ipStates.computeIfAbsent(ip, k -> new IpState());
        synchronized (state) {
            state.lastUser = user;
            state.lastSeenAt = now;
            pruneOld(state.loginFailureTimestamps, LOGIN_FAILURE_WINDOW_MS, now);

            // Không tính các lần reconnect hợp lệ/đụng anti-login/đăng nhập trùng session vào auto-block.
            // Chỉ các lỗi xác thực thật sự, ví dụ AUTH_FAIL, mới được tính là brute-force.
            if (shouldCountLoginFailureForAutoBlock(reason)) {
                state.loginFailureTimestamps.addLast(now);
                pruneOld(state.loginFailureTimestamps, LOGIN_FAILURE_WINDOW_MS, now);
                state.wrongLogins = state.loginFailureTimestamps.size();
                if (autoBlock && state.loginFailureTimestamps.size() > maxWrongLoginBeforeBlock) {
                    blockIp(ip, "Sai đăng nhập quá nhanh > " + maxWrongLoginBeforeBlock
                            + "/" + (LOGIN_FAILURE_WINDOW_MS / 1000) + "s"
                            + (reason != null ? " (" + reason + ")" : ""),
                            tempBlockSeconds, firewallEnabled);
                    state.loginFailureTimestamps.clear();
                    state.wrongLogins = 0;
                    return;
                }
            } else {
                state.wrongLogins = state.loginFailureTimestamps.size();
            }
        }
        touchLastAction("LOGIN_FAIL", ip + (user != null ? " user=" + user : "") + (reason != null ? " | " + reason : ""));
    }

    public synchronized void blockIp(String ip, String reason, int durationSeconds, boolean applyFirewall) {
        if (ip == null || ip.trim().isEmpty() || isTrusted(ip)) {
            return;
        }
        ip = ip.trim();
        long expiresAt = durationSeconds > 0 ? (System.currentTimeMillis() + durationSeconds * 1000L) : 0L;
        BlockEntry entry = new BlockEntry(ip, expiresAt, reason, applyFirewall, durationSeconds <= 0);
        blockedIps.put(ip, entry);
        persistBlockedIps();
        if (applyFirewall) {
            boolean ok = ensureFirewallRule(ip, true);
            entry.firewallApplied = ok;
            if (ok) {
                totalFirewallApplied.incrementAndGet();
            }
        }
        totalAutoBlocked.incrementAndGet();
        touchLastAction("BLOCK", ip + " | " + reason);
        logAction("BLOCK", ip, reason + (durationSeconds > 0 ? " | " + durationSeconds + "s" : " | permanent"));
    }

    public synchronized void unblockIp(String ip, String reason) {
        if (ip == null || ip.trim().isEmpty()) {
            return;
        }
        BlockEntry removed = blockedIps.remove(ip.trim());
        persistBlockedIps();
        if (removed != null && removed.firewallApplied) {
            ensureFirewallRule(ip.trim(), false);
        }
        touchLastAction("UNBLOCK", ip + (reason != null ? " | " + reason : ""));
        logAction("UNBLOCK", ip, reason != null ? reason : "manual");
    }

    public synchronized void reloadFiles() {
        ensureFiles();
        loadWhitelist();
        loadBlockedIps();
        touchLastAction("RELOAD", "Nạp lại file cấu hình chongddos");
    }

    public GuardConfigSnapshot getConfigSnapshot() {
        return new GuardConfigSnapshot(enabled, autoBlock, packetGuard, firewallEnabled, protectLocalhost,
                burstWindowMs, burstConnectLimit, packetWindowMs, maxPreAuthPacketsPerWindow,
                maxAuthedPacketsPerWindow, maxWrongLoginBeforeBlock, tempBlockSeconds);
    }

    public synchronized void applyConfig(boolean enabled, boolean autoBlock, boolean packetGuard,
                                         boolean firewallEnabled, boolean protectLocalhost,
                                         int burstWindowMs, int burstConnectLimit,
                                         int packetWindowMs, int maxPreAuthPackets,
                                         int maxAuthedPackets, int maxWrongLoginBeforeBlock,
                                         int tempBlockSeconds) {
        this.enabled = enabled;
        this.autoBlock = autoBlock;
        this.packetGuard = packetGuard;
        this.firewallEnabled = firewallEnabled;
        this.protectLocalhost = protectLocalhost;
        this.burstWindowMs = Math.max(1000, burstWindowMs);
        this.burstConnectLimit = Math.max(25, burstConnectLimit);
        this.packetWindowMs = Math.max(1000, packetWindowMs);
        this.maxPreAuthPacketsPerWindow = Math.max(10, maxPreAuthPackets);
        this.maxAuthedPacketsPerWindow = Math.max(this.maxPreAuthPacketsPerWindow, maxAuthedPackets);
        this.maxWrongLoginBeforeBlock = Math.max(20, maxWrongLoginBeforeBlock);
        this.tempBlockSeconds = Math.max(30, tempBlockSeconds);
        touchLastAction("CONFIG", "Đã cập nhật cấu hình chống flood/DDOS");
        logAction("CONFIG", "-", getSummaryText());
    }

    public String getSummaryText() {
        return String.format(Locale.US,
                "%s | auto=%s | pkt=%s | fw=%s | blocked=%d | ok=%d | reject=%d | wl=%d",
                enabled ? "ON" : "OFF",
                autoBlock ? "ON" : "OFF",
                packetGuard ? "ON" : "OFF",
                firewallEnabled ? "ON" : "OFF",
                blockedIps.size(), totalAccepted.get(), totalRejected.get(), whitelist.size());
    }

    public String getLastAction() {
        return lastAction;
    }

    public long getTotalAccepted() {
        return totalAccepted.get();
    }

    public long getTotalRejected() {
        return totalRejected.get();
    }

    public long getTotalAutoBlocked() {
        return totalAutoBlocked.get();
    }

    public long getTotalFirewallApplied() {
        return totalFirewallApplied.get();
    }

    public int getBlockedCount() {
        return blockedIps.size();
    }

    public int getWhitelistCount() {
        return whitelist.size();
    }

    public List<BlockRow> getBlockedRows() {
        List<BlockRow> rows = new ArrayList<>();
        List<Map.Entry<String, BlockEntry>> entries = new ArrayList<>(blockedIps.entrySet());
        Collections.sort(entries, Comparator.comparing(Map.Entry::getKey));
        long now = System.currentTimeMillis();
        for (Map.Entry<String, BlockEntry> en : entries) {
            BlockEntry b = en.getValue();
            long remain = (b.expiresAt <= 0) ? -1 : Math.max(0L, (b.expiresAt - now) / 1000L);
            rows.add(new BlockRow(b.ip, b.reason, remain, b.firewallApplied, b.permanent));
        }
        return rows;
    }

    public List<IpRow> getTopIpRows(int limit) {
        List<IpRow> rows = new ArrayList<>();
        for (Map.Entry<String, IpState> en : ipStates.entrySet()) {
            String ip = en.getKey();
            IpState state = en.getValue();
            int activeConnections = 0;
            try {
                java.util.concurrent.atomic.AtomicInteger ai = ServerManager.CLIENTS.get(ip);
                activeConnections = ai != null ? Math.max(0, ai.get()) : 0;
            } catch (Exception ignored) {
            }
            int packetRecent;
            int burstRecent;
            synchronized (state) {
                long now = System.currentTimeMillis();
                pruneOld(state.packetTimestamps, packetWindowMs, now);
                pruneOld(state.acceptTimestamps, burstWindowMs, now);
                pruneOld(state.loginFailureTimestamps, LOGIN_FAILURE_WINDOW_MS, now);
                state.wrongLogins = state.loginFailureTimestamps.size();
                packetRecent = state.packetTimestamps.size();
                burstRecent = state.acceptTimestamps.size();
            }
            if (activeConnections <= 0 && packetRecent <= 0 && burstRecent <= 0 && state.wrongLogins <= 0) {
                continue;
            }
            rows.add(new IpRow(ip, activeConnections, burstRecent, packetRecent, state.wrongLogins,
                    state.packetViolations, state.connectViolations, state.lastUser, state.lastCommand));
        }
        rows.sort((a, b) -> {
            int scoreA = a.activeConnections * 100 + a.packetRecent * 2 + a.burstRecent * 10 + a.wrongLogins * 20;
            int scoreB = b.activeConnections * 100 + b.packetRecent * 2 + b.burstRecent * 10 + b.wrongLogins * 20;
            return Integer.compare(scoreB, scoreA);
        });
        if (rows.size() > limit) {
            return new ArrayList<>(rows.subList(0, limit));
        }
        return rows;
    }

    private void noteAccept(String ip) {
        if (ip == null || ip.isEmpty()) {
            return;
        }
        IpState state = ipStates.computeIfAbsent(ip, k -> new IpState());
        synchronized (state) {
            long now = System.currentTimeMillis();
            state.acceptTimestamps.addLast(now);
            pruneOld(state.acceptTimestamps, burstWindowMs, now);
            state.lastSeenAt = now;
            state.totalAccepted++;
        }
    }

    private void cleanupExpiredBlocks() {
        long now = System.currentTimeMillis();
        List<String> expired = new ArrayList<>();
        for (Map.Entry<String, BlockEntry> en : blockedIps.entrySet()) {
            BlockEntry b = en.getValue();
            if (b.expiresAt > 0 && b.expiresAt <= now) {
                expired.add(en.getKey());
            }
        }
        for (String ip : expired) {
            unblockIp(ip, "expired");
        }
    }

    private void cleanupIdleStates() {
        long now = System.currentTimeMillis();
        for (Map.Entry<String, IpState> en : ipStates.entrySet()) {
            IpState s = en.getValue();
            int active = 0;
            try {
                java.util.concurrent.atomic.AtomicInteger ai = ServerManager.CLIENTS.get(en.getKey());
                active = ai != null ? ai.get() : 0;
            } catch (Exception ignored) {
            }
            if (active > 0) {
                continue;
            }
            if ((now - s.lastSeenAt) > 15 * 60_000L) {
                ipStates.remove(en.getKey(), s);
            }
        }
    }

    private void flushActiveIps() {
        ensureFiles();
        List<String> lines = new ArrayList<>();
        lines.add("# active connection snapshot @ " + ts());
        for (IpRow row : getTopIpRows(200)) {
            lines.add(String.format(Locale.US,
                    "%s | active=%d | burst=%d | packets=%d | wrong=%d | pViol=%d | cViol=%d | user=%s | lastCmd=%d",
                    row.ip, row.activeConnections, row.burstRecent, row.packetRecent,
                    row.wrongLogins, row.packetViolations, row.connectViolations,
                    row.lastUser != null ? row.lastUser : "", row.lastCommand));
        }
        try {
            Files.write(ACTIVE_IP_LOG, lines, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private void ensureFiles() {
        try {
            Files.createDirectories(DIR);
            if (!Files.exists(ACTION_LOG)) {
                Files.write(ACTION_LOG, Collections.singletonList("# action log"), StandardCharsets.UTF_8);
            }
            if (!Files.exists(ACTIVE_IP_LOG)) {
                Files.write(ACTIVE_IP_LOG, Collections.singletonList("# active ip snapshot"), StandardCharsets.UTF_8);
            }
            if (!Files.exists(BLOCKED_IP_FILE)) {
                Files.write(BLOCKED_IP_FILE, Collections.singletonList("# ip|expiresAtMillis|reason|firewall|permanent"), StandardCharsets.UTF_8);
            }
            if (!Files.exists(WHITELIST_FILE)) {
                Files.write(WHITELIST_FILE, Collections.singletonList("127.0.0.1"), StandardCharsets.UTF_8);
            }
            if (!Files.exists(README_FILE)) {
                List<String> readme = new ArrayList<>();
                readme.add("Thu muc chongddos duoc Java server su dung de luu: action.log, ip.txt, blocked_ips.txt, allow_ips.txt");
                readme.add("blocked_ips.txt format: ip|expiresAtMillis|reason|firewall|permanent");
                readme.add("allow_ips.txt: moi dong 1 IP duoc bo qua bo loc");
                readme.add("Firewall rule Windows duoc tao theo ten: NRO-DDOS-<ip>");
                Files.write(README_FILE, readme, StandardCharsets.UTF_8);
            }
        } catch (Exception ignored) {
        }
    }

    private void persistBlockedIps() {
        ensureFiles();
        List<String> lines = new ArrayList<>();
        lines.add("# ip|expiresAtMillis|reason|firewall|permanent");
        List<BlockEntry> sorted = new ArrayList<>(blockedIps.values());
        sorted.sort(Comparator.comparing(o -> o.ip));
        for (BlockEntry entry : sorted) {
            lines.add(entry.ip + "|" + entry.expiresAt + "|" + sanitize(entry.reason) + "|" + entry.firewallApplied + "|" + entry.permanent);
        }
        try {
            Files.write(BLOCKED_IP_FILE, lines, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    private void loadBlockedIps() {
        ensureFiles();
        blockedIps.clear();
        try (BufferedReader br = Files.newBufferedReader(BLOCKED_IP_FILE, StandardCharsets.UTF_8)) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\\|", 5);
                if (parts.length < 5) {
                    continue;
                }
                String ip = parts[0].trim();
                long expiresAt = parseLong(parts[1], 0L);
                String reason = parts[2].trim();
                boolean firewallApplied = Boolean.parseBoolean(parts[3].trim());
                boolean permanent = Boolean.parseBoolean(parts[4].trim());
                BlockEntry entry = new BlockEntry(ip, expiresAt, reason, firewallApplied, permanent);
                if (entry.isActive()) {
                    blockedIps.put(ip, entry);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void loadWhitelist() {
        ensureFiles();
        whitelist.clear();
        whitelist.add("127.0.0.1");
        whitelist.add("0:0:0:0:0:0:0:1");
        try (BufferedReader br = Files.newBufferedReader(WHITELIST_FILE, StandardCharsets.UTF_8)) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                whitelist.add(line);
            }
        } catch (Exception ignored) {
        }
    }

    private boolean isTrusted(String ip) {
        if (ip == null) {
            return false;
        }
        ip = ip.trim();
        if (whitelist.contains(ip)) {
            return true;
        }
        if (!protectLocalhost) {
            return "127.0.0.1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip);
        }
        return false;
    }

    private void touchLastAction(String action, String details) {
        this.lastAction = "[" + ts() + "] " + action + " | " + details;
    }

    private void logAction(String action, String ip, String details) {
        touchLastAction(action, (ip != null ? ip : "-") + (details != null ? " | " + details : ""));
        String line = "[" + ts() + "] " + action + " | ip=" + ip + (details != null ? " | " + details : "");
        try (BufferedWriter bw = Files.newBufferedWriter(ACTION_LOG, StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND)) {
            bw.write(line);
            bw.newLine();
        } catch (IOException ignored) {
        }
    }

    private String ts() {
        return new SimpleDateFormat("HH:mm:ss dd/MM/yyyy").format(new Date());
    }

    private boolean ensureFirewallRule(String ip, boolean block) {
        if (!isWindows()) {
            return false;
        }
        String ruleName = "NRO-DDOS-" + ip;
        List<String> cmd = new ArrayList<>();
        cmd.add("cmd");
        cmd.add("/c");
        if (block) {
            cmd.add("netsh advfirewall firewall add rule name=\"" + ruleName + "\" dir=in action=block remoteip=" + ip);
        } else {
            cmd.add("netsh advfirewall firewall delete rule name=\"" + ruleName + "\"");
        }
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            p.waitFor(10, TimeUnit.SECONDS);
            return p.exitValue() == 0;
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean isWindows() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return os.contains("win");
    }

    private static void pruneOld(ArrayDeque<Long> deque, int windowMs, long now) {
        while (!deque.isEmpty()) {
            Long first = deque.peekFirst();
            if (first == null || (now - first) > windowMs) {
                deque.pollFirst();
            } else {
                break;
            }
        }
    }

    private static long parseLong(String value, long def) {
        try {
            return Long.parseLong(value.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static String sanitize(String text) {
        if (text == null) {
            return "";
        }
        return text.replace('\n', ' ').replace('\r', ' ').replace('|', '/');
    }

    private static boolean shouldCountLoginFailureForAutoBlock(String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            return true;
        }
        String r = reason.toUpperCase(Locale.ROOT);
        return !r.contains("ANTI_LOGIN")
                && !r.contains("DUPLICATE_SESSION")
                && !r.contains("MAINTENANCE")
                && !r.contains("SERVER_FULL")
                && !r.contains("LOCAL_ONLY");
    }

    public static final class GuardConfigSnapshot {
        public final boolean enabled;
        public final boolean autoBlock;
        public final boolean packetGuard;
        public final boolean firewallEnabled;
        public final boolean protectLocalhost;
        public final int burstWindowMs;
        public final int burstConnectLimit;
        public final int packetWindowMs;
        public final int maxPreAuthPacketsPerWindow;
        public final int maxAuthedPacketsPerWindow;
        public final int maxWrongLoginBeforeBlock;
        public final int tempBlockSeconds;

        private GuardConfigSnapshot(boolean enabled, boolean autoBlock, boolean packetGuard, boolean firewallEnabled,
                                    boolean protectLocalhost, int burstWindowMs, int burstConnectLimit,
                                    int packetWindowMs, int maxPreAuthPacketsPerWindow,
                                    int maxAuthedPacketsPerWindow, int maxWrongLoginBeforeBlock,
                                    int tempBlockSeconds) {
            this.enabled = enabled;
            this.autoBlock = autoBlock;
            this.packetGuard = packetGuard;
            this.firewallEnabled = firewallEnabled;
            this.protectLocalhost = protectLocalhost;
            this.burstWindowMs = burstWindowMs;
            this.burstConnectLimit = burstConnectLimit;
            this.packetWindowMs = packetWindowMs;
            this.maxPreAuthPacketsPerWindow = maxPreAuthPacketsPerWindow;
            this.maxAuthedPacketsPerWindow = maxAuthedPacketsPerWindow;
            this.maxWrongLoginBeforeBlock = maxWrongLoginBeforeBlock;
            this.tempBlockSeconds = tempBlockSeconds;
        }
    }

    public static final class BlockRow {
        public final String ip;
        public final String reason;
        public final long remainSeconds;
        public final boolean firewall;
        public final boolean permanent;

        private BlockRow(String ip, String reason, long remainSeconds, boolean firewall, boolean permanent) {
            this.ip = ip;
            this.reason = reason;
            this.remainSeconds = remainSeconds;
            this.firewall = firewall;
            this.permanent = permanent;
        }
    }

    public static final class IpRow {
        public final String ip;
        public final int activeConnections;
        public final int burstRecent;
        public final int packetRecent;
        public final int wrongLogins;
        public final int packetViolations;
        public final int connectViolations;
        public final String lastUser;
        public final int lastCommand;

        private IpRow(String ip, int activeConnections, int burstRecent, int packetRecent, int wrongLogins,
                     int packetViolations, int connectViolations, String lastUser, int lastCommand) {
            this.ip = ip;
            this.activeConnections = activeConnections;
            this.burstRecent = burstRecent;
            this.packetRecent = packetRecent;
            this.wrongLogins = wrongLogins;
            this.packetViolations = packetViolations;
            this.connectViolations = connectViolations;
            this.lastUser = lastUser;
            this.lastCommand = lastCommand;
        }
    }

    private static final class BlockEntry {
        private final String ip;
        private final long expiresAt;
        private final String reason;
        private volatile boolean firewallApplied;
        private final boolean permanent;

        private BlockEntry(String ip, long expiresAt, String reason, boolean firewallApplied, boolean permanent) {
            this.ip = ip;
            this.expiresAt = expiresAt;
            this.reason = reason != null ? reason : "";
            this.firewallApplied = firewallApplied;
            this.permanent = permanent;
        }

        private boolean isActive() {
            return permanent || expiresAt <= 0 || expiresAt > System.currentTimeMillis();
        }
    }

    private static final class IpState {
        private final ArrayDeque<Long> acceptTimestamps = new ArrayDeque<>();
        private final ArrayDeque<Long> packetTimestamps = new ArrayDeque<>();
        private final ArrayDeque<Long> loginFailureTimestamps = new ArrayDeque<>();
        private volatile long lastSeenAt = System.currentTimeMillis();
        private volatile int wrongLogins;
        private volatile int packetViolations;
        private volatile int connectViolations;
        private volatile long totalAccepted;
        private volatile String lastUser;
        private volatile int lastCommand;
    }
}
