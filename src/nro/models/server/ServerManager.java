package nro.models.server;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import nro.models.database.HistoryTransactionDAO;
import nro.models.boss.Boss_Manager.BossManager;
import nro.models.boss.Boss_Manager.OtherBossManager;
import nro.models.boss.Boss_Manager.TreasureUnderSeaManager;
import nro.models.boss.Boss_Manager.SnakeWayManager;
import nro.models.boss.Boss_Manager.RedRibbonHQManager;
import nro.models.boss.Boss_Manager.GasDestroyManager;
import nro.models.boss.Boss_Manager.YardartManager;
import nro.models.boss.Boss_Manager.SkillSummonedManager;
import nro.models.interfaces.ISession;
import nro.models.network.Network;
import nro.models.network.MyKeyHandler;
import nro.models.network.MySession;
import nro.models.services_dungeon.NgocRongNamecService;
import nro.models.utils.Logger;
import nro.models.utils.TimeUtil;
import java.util.*;
import java.lang.management.ManagementFactory;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import nro.models.matches.giai_dau.The23rdMartialArtCongressManager;
import nro.models.matches.giai_dau.DeathOrAliveArenaManager;
import nro.models.matches.giai_dau.WorldMartialArtsTournamentManager;
import nro.models.network.MessageSendCollect;
import nro.models.managers.SuperRankManager;
import nro.models.interfaces.ISessionAcceptHandler;
import nro.models.boss.Boss_Manager.BrolyManager;
import nro.models.boss.Boss_Manager.LunarNewYearEventManager;
import nro.models.boss.Boss_Manager.HalloweenEventManager;
import nro.models.boss.Boss_Manager.ChristmasEventManager;
import nro.models.boss.Boss_Manager.HungVuongEventManager;
import nro.models.boss.Boss_Manager.TrungThuEventManager;
import nro.models.event.EventManager;
import nro.models.Bot.BotManager;
import nro.models.boss.Boss_Manager.FinalBossManager;
import nro.models.data.LocalManager;
import nro.models.managers.ShenronEventManager;
import nro.models.minigame.ChonAiDay_Gem;
import nro.models.minigame.ChonAiDay_Gold;
import nro.models.minigame.ConSoMayManGem;
import nro.models.minigame.ConSoMayManGold;
import nro.models.services.ClanService;
import nro.models.services.TaskService;
import nro.models.database.PlayerDAO;
import nro.models.player.Player;
//import nro.models.shop.ShopTab;
import nro.models.shop_ky_gui.ConsignShopManager;
import nro.models.services.RankBoardService;
import nro.models.services.TopSeasonService;
import nro.models.services.VoiceChatService;


/**
 *
 * @author By Đức Đẹp Trai
 *
 */
public class ServerManager {

    public static String timeStart;
    public static final ConcurrentHashMap<String, AtomicInteger> CLIENTS = new ConcurrentHashMap<>();
    public static String NAME_SERVER = "Ngọc Rồng Onlime";
    public static String DOMAIN = "Server 1";
    public static String NAME = "Ngọc Rồng Online";
    public static String IP = "163.227.230.24";
    public static int PORT = 14445;
    public static int EVENT_SEVER = 0;
    private static ServerManager instance;
    public static boolean isRunning;
    private ScheduledExecutorService topUpdater;
    private static volatile boolean isShuttingDown = false;
    private ScheduledExecutorService powerUpdater;
    public void init() {
        Manager.gI();
        TaskService.gI().loadTask();
        HistoryTransactionDAO.deleteHistory();
        // FIX(DDOS): khởi động guard nội bộ ngay khi server init.
        ConnectionGuardService.gI().start();
        RankBoardService.gI().start();
        TopSeasonService.gI().start();
    }

    public static ServerManager gI() {
        if (instance == null) {
            instance = new ServerManager();
            instance.init();
        }
        return instance;
    }
    
    public static void main(String[] args) {
        try {
            // Hỗ trợ relaunch có delay mà không cần bat/cmd quoting (Windows-friendly).
            // Khi relaunch, process mới sẽ được start kèm arg: --relaunchDelay=<seconds>
            // Process sẽ sleep trước khi khởi động server socket để tránh race port.
            int relaunchDelay = 0;
            int waitPort = -1;
            int waitPortTimeout = 180;
            int waitPortPollMs = 250;
            if (args != null) {
                for (String a : args) {
                    if (a != null && a.startsWith("--relaunchDelay=")) {
                        try {
                            relaunchDelay = Integer.parseInt(a.substring("--relaunchDelay=".length()).trim());
                        } catch (Exception ignored) {
                            relaunchDelay = 0;
                        }
                    }
                    if (a != null && a.startsWith("--waitPort=")) {
                        try { waitPort = Integer.parseInt(a.substring("--waitPort=".length()).trim()); } catch (Exception ignored) { }
                    }
                    if (a != null && a.startsWith("--waitPortTimeout=")) {
                        try { waitPortTimeout = Integer.parseInt(a.substring("--waitPortTimeout=".length()).trim()); } catch (Exception ignored) { }
                    }
                    if (a != null && a.startsWith("--waitPortPollMs=")) {
                        try { waitPortPollMs = Integer.parseInt(a.substring("--waitPortPollMs=".length()).trim()); } catch (Exception ignored) { }
                    }
                }
            }
            if (waitPort > 0) {
                waitForPortFree(waitPort, waitPortTimeout, waitPortPollMs);
            }
            if (relaunchDelay > 0) {
                try {
                    Thread.sleep(relaunchDelay * 1000L);
                } catch (InterruptedException ignored) {
                }
            }

            // load cấu hình auto-maintenance (để sau restart vẫn giữ)
            try { AutoMaintenance.loadConfig(); } catch (Exception ignored) {}
            timeStart = TimeUtil.getTimeNow("dd/MM/yyyy HH:mm:ss");
            //ShopTab.loadItem();
            new Thread(() -> {
                try {
                    ServerManager.gI().run();
                } catch (Exception e) {
                    Logger.logException(ServerManager.class, e);
                }
            }, "ServerMain").start();

            // UI quản lý server chạy chung JVM (không dùng bat). Nếu môi trường headless thì bỏ qua.
            try {
                if (!java.awt.GraphicsEnvironment.isHeadless()) {
                    ManagerUI.launch();
                }
            } catch (Exception e) {
                Logger.logException(ServerManager.class, e);
            }

            activeCommandLine();
        } catch (Exception e) {
            Logger.logException(ServerManager.class, e);
        }
    }

    public static void logException(Class<?> clazz, Exception e) {
        System.err.println("Lỗi tại " + clazz.getSimpleName() + ": " + e.getMessage());
        e.printStackTrace();
    }

    public void run() {
        try {
            isRunning = false;
            boolean socketOk = activeServerSocket();
            if (!socketOk) {
                Logger.error("Không thể khởi động server socket (port=" + PORT + ")!");
                return;
            }
            isRunning = true;
            try {
                VoiceChatService.gI().start(PORT + 1);
            } catch (Exception e) {
                Logger.logException(VoiceChatService.class, e);
            }

            // Gửi các nhiệm vụ cập nhật theo từng dịch vụ
            new Thread(NgocRongNamecService.gI(), "Update NRNM").start();
            new Thread(SuperRankManager.gI(), "Update Super Rank").start();
            new Thread(The23rdMartialArtCongressManager.gI(), "Update DHVT23").start();
            new Thread(DeathOrAliveArenaManager.gI(), "Update Võ Đài Sinh Tử").start();
            new Thread(WorldMartialArtsTournamentManager.gI(), "Update WMAT").start();
            // AutoMaintenance chạy nền (daemon) - bật/tắt bằng UI hoặc config
            AutoMaintenance.ensureStarted();
            if (AutoMaintenance.AutoMaintenance) {
                AutoMaintenance.rescheduleNow();
            }
            // FIX(AUDIT): giám sát item 457 realtime và ghi log giao dịch/cảnh báo riêng.
            PlayerItemAuditService.gI().ensureStarted();
new Thread(ShenronEventManager.gI(), "Update Shenron").start();

            BossManager.gI().loadBoss();
            Manager.MAPS.forEach(nro.models.map.Map::initBoss);
            EventManager.gI().init();

            new Thread(BossManager.gI(), "Update boss").start();
            new Thread(YardartManager.gI(), "Update yardart boss").start();
            new Thread(FinalBossManager.gI(), "Update final boss").start();
            new Thread(SkillSummonedManager.gI(), "Update skill-summoned boss").start();
            new Thread(BrolyManager.gI(), "Update broly boss").start();
            new Thread(OtherBossManager.gI(), "Update other boss").start();
            new Thread(RedRibbonHQManager.gI(), "Update red ribbon hq boss").start();
            new Thread(TreasureUnderSeaManager.gI(), "Update treasure under sea boss").start();
            new Thread(SnakeWayManager.gI(), "Update snake way boss").start();
            new Thread(GasDestroyManager.gI(), "Update gas destroy boss").start();
            // FIX(HUNG_VUONG_EVENT_BOSS_THREAD): boss su kien duoc quan ly boi manager rieng
            // nen can co thread update rieng de boss co the spawn/active va duoc admin nhin thay.
            new Thread(LunarNewYearEventManager.gI(), "Update lunar event boss").start();
            new Thread(HalloweenEventManager.gI(), "Update halloween event boss").start();
            new Thread(ChristmasEventManager.gI(), "Update christmas event boss").start();
            new Thread(HungVuongEventManager.gI(), "Update hung vuong event boss").start();
            new Thread(TrungThuEventManager.gI(), "Update trung thu event boss").start();

            new Thread(BotManager.gI(), "Thread Bot Game").start();
            new Thread(ChonAiDay_Gem.gI(), "Thread MiniGame").start();
            new Thread(ChonAiDay_Gold.gI(), "Thread MiniGame").start();
            new Thread(ConSoMayManGold.gI(), "ConSoMayManGoldThread").start();
            new Thread(ConSoMayManGem.gI(), "ConSoMayManGemThread").start();

            startTopUpdater();
        } catch (Exception e) {
            Logger.logException(this.getClass(), e);
        }
    }

    private void startTopUpdater() {
        topUpdater = Executors.newSingleThreadScheduledExecutor();
        topUpdater.scheduleAtFixedRate(() -> {
            if (shouldUpdateTop()) {
                updateTop();
                Manager.resetTopFlags();
            }
        }, 0, 3000, TimeUnit.MILLISECONDS);
    }

    private boolean shouldUpdateTop() {
        return Manager.isTopMaydamChanged
                || Manager.isTopSukienChanged
                || Manager.isTopSukien1Changed
                || Manager.isTopSukien2Changed
                || Manager.isTopWhisChanged;
    }

    private void stopTopUpdater() {
        if (topUpdater != null && !topUpdater.isShutdown()) {
            topUpdater.shutdown();
            System.out.println("Top updater stopped.");
        }
    }

    private void updateTop() {
        try (Connection con = LocalManager.gI().getConnection()) {
            if (Manager.isTopMaydamChanged) {
                Manager.Topmaydam = Manager.realTop(Manager.queryTopmaydam, con);
            }
            if (Manager.isTopSukienChanged) {
                Manager.Topsukien = Manager.realTop(Manager.queryTopsukien, con);
            }
            if (Manager.isTopSukien1Changed) {
                Manager.Topsukien1 = Manager.realTop(Manager.queryTopsukien1, con);
            }
            if (Manager.isTopSukien2Changed) {
                Manager.Topsukien2 = Manager.realTop(Manager.queryTopsukien2, con);
            }
            if (Manager.isTopWhisChanged) {
                Manager.Topwhis = Manager.realTop(Manager.queryTopwhis, con);
            }

            Manager.resetTopFlags();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

        public boolean activeServerSocket() {
        int tries = 0;
        while (tries < 120) { // tối đa 120s thử lại nếu port chưa nhả kịp
            try {
                Network.gI().init().setAcceptHandler(new ISessionAcceptHandler() {
                    @Override
                    public void sessionInit(ISession is) {
                        if (!canConnectWithIp(is.getIP())) {
                            is.disconnect();
                            return;
                        }
                        is.setMessageHandler(Controller.gI())
                                .setSendCollect(new MessageSendCollect())
                                .setKeyHandler(new MyKeyHandler())
                                .startCollect();
                    }

                    @Override
                    public void sessionDisconnect(ISession session) {
                        // Session đã disconnect rồi -> chỉ cleanup player + decrement IP
                        Client.gI().onSessionDisconnected((MySession) session);
                    }
                }).setTypeSessioClone(MySession.class)
                        .setDoSomeThingWhenClose(() -> {
                            Logger.error("SERVER CLOSE");
                            //System.exit(0);
                        })
                        .start(PORT);

                // cleanup session rác (disconnect nhưng chưa remove)
                nro.models.network.SessionManager.gI().startCleanupThread();

                Logger.success("Server socket started on port " + PORT);
                return true;
            } catch (Exception e) {
                tries++;
                Logger.logException(ServerManager.class, e);
                Logger.error("Không thể bind port " + PORT + " (lần " + tries + "), sẽ thử lại...");
                try {
                    Thread.sleep(1000);
                } catch (Exception ignored) {
                }
            }
        }
        Logger.error("Không thể khởi động server socket sau 120 lần thử.");
        return false;
    }
    private boolean canConnectWithIp(String ipAddress) {
        if (ipAddress == null || ipAddress.isEmpty()) {
            return false;
        }
        // FIX(DDOS): chặn burst connect / blocklist trước khi tăng session counter.
        if (!ConnectionGuardService.gI().allowIncoming(ipAddress)) {
            return false;
        }
        AtomicInteger counter = CLIENTS.computeIfAbsent(ipAddress, k -> new AtomicInteger(0));
        while (true) {
            int cur = counter.get();
            if (cur >= Manager.MAX_PER_IP) {
                return false;
            }
            if (counter.compareAndSet(cur, cur + 1)) {
                return true;
            }
        }
    }

    public void disconnect(MySession session) {
        if (session == null) {
            return;
        }
        String ip = session.getIP();
        if (ip == null || ip.isEmpty()) {
            return;
        }
        AtomicInteger counter = CLIENTS.get(ip);
        if (counter == null) {
            return;
        }
        int after = counter.decrementAndGet();
        if (after <= 0) {
            CLIENTS.remove(ip, counter);
        }
        ConnectionGuardService.gI().onConnectionClosed(ip);
    }

    public void resetNhanQuaHangNgay() {
        String url = "jdbc:mysql://localhost:3306/ngocrong";
        String username = "root";
        String password = "";
        String resetJson = "[1,1,\"1970-01-01T00:00:00\"]";

        try (Connection conn = DriverManager.getConnection(url, username, password)) {
            String sql = "UPDATE player SET checkNhanQua = ? WHERE checkNhanQua != ?";
            PreparedStatement statement = conn.prepareStatement(sql);

            statement.setString(1, resetJson);
            statement.setString(2, resetJson);

            int rowsUpdated = statement.executeUpdate();
            Logger.success("Đã reset nhận quà hằng ngày cho " + rowsUpdated + " người chơi với dữ liệu: " + resetJson);
        } catch (SQLException e) {
            System.err.println("Lỗi reset nhận quà hằng ngày: " + e.getMessage());
        }
    }

    public void close() {
        shutdownAndRelaunch(true, 0);
    }

    /** Alias ngắn gọn cho UI gọi. */
    public void shutdown(boolean relaunch, int relaunchDelaySeconds) {
        shutdownAndRelaunch(relaunch, relaunchDelaySeconds);
    }

    /**
     * Tắt server và (tuỳ chọn) relaunch lại jar hiện tại sau X giây.
     * - relaunch=true: đóng server -> spawn process mới -> exit JVM hiện tại
     * - relaunch=false: chỉ đóng server và exit
     */
        public void shutdownAndRelaunch(boolean relaunch, int relaunchDelaySeconds) {
        if (isShuttingDown) {
            return;
        }
        isShuttingDown = true;

        // Nếu relaunch lỗi thì KHÔNG shutdown để tránh tắt server mà không tự lên lại được
        if (relaunch) {
            boolean spawned = false;
            try {
                spawned = relaunchCurrentJar(Math.max(0, relaunchDelaySeconds));
            } catch (Exception e) {
                Logger.logException(ServerManager.class, e);
            }
            if (!spawned) {
                isShuttingDown = false;
                Logger.error("Relaunch thất bại => hủy shutdown để tránh downtime.");
                return;
            }
        }

        isRunning = false;

        try {
            stopTopUpdater();
        } catch (Exception ignored) {
        }

        try {
            ClanService.gI().close();
        } catch (Exception e) {
            Logger.error("Lỗi save clan!");
        }
        try {
            ConsignShopManager.gI().save();
        } catch (Exception e) {
            Logger.error("Lỗi save shop ký gửi!");
        }

        try {
            Client.gI().close();
        } catch (Exception ignored) {
        }

        try {
            Network.gI().close();
        } catch (Exception ignored) {
        }

        try {
            ConnectionGuardService.gI().stop();
        } catch (Exception ignored) {
        }

        Logger.success("SUCCESSFULLY MAINTENANCE!");

        // Thoát process cũ để giải phóng port
        System.exit(0);
    }

    /**
     * Relaunch lại jar hiện tại (không dùng restart_server.bat).
     * Hỗ trợ delay bằng shell/cmd (sleep/timeout).
     */
        private boolean relaunchCurrentJar(int delaySeconds) {
        if (delaySeconds < 0) {
            delaySeconds = 0;
        }

        // Ưu tiên lấy jarPath từ CodeSource (an toàn hơn khi jar có khoảng trắng)
        String jarPath = null;
        List<String> appArgs = new ArrayList<>();
        try {
            java.net.URL url = ServerManager.class.getProtectionDomain().getCodeSource().getLocation();
            java.io.File f = new java.io.File(url.toURI());
            if (f.isFile() && f.getName().toLowerCase().endsWith(".jar")) {
                jarPath = f.getAbsolutePath();
            }
        } catch (Exception ignored) {
        }

        // Fallback: parse sun.java.command (tôn trọng quote)
        String sunCmd = System.getProperty("sun.java.command");
        if (jarPath == null && sunCmd != null && !sunCmd.isEmpty()) {
            List<String> parts = splitArgsPreserveQuotes(sunCmd);
            if (!parts.isEmpty()) {
                String first = parts.get(0);
                if (first.toLowerCase().endsWith(".jar")) {
                    jarPath = first;
                    if (parts.size() > 1) {
                        appArgs.addAll(parts.subList(1, parts.size()));
                    }
                }
            }
        }

        if (jarPath == null) {
            Logger.error("Không xác định được file .jar để relaunch (bạn có đang chạy bằng IDE không?).");
            return false;
        }

        java.io.File jarFile = new java.io.File(jarPath);
        if (!jarFile.exists()) {
            Logger.error("Không tìm thấy jar để relaunch: " + jarFile.getAbsolutePath());
            return false;
        }

        // java executable (Windows cần .exe)
        String javaBin = System.getProperty("java.home") + java.io.File.separator + "bin" + java.io.File.separator + "java";
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win") && !javaBin.toLowerCase().endsWith(".exe")) {
            javaBin = javaBin + ".exe";
        }

        // Spawn process Java mới, kèm các JVM args quan trọng để tránh khác cấu hình RAM/encoding so với run.bat
        List<String> cmd = new ArrayList<>();
        cmd.add(javaBin);
        cmd.addAll(getRelaunchJvmArgs());
        cmd.add("-jar");
        cmd.add(jarFile.getAbsolutePath());

        // Process mới sẽ đợi port trống rồi mới start socket
        cmd.add("--waitPort=" + PORT);
        cmd.add("--waitPortTimeout=180");
        cmd.add("--waitPortPollMs=250");

        // Delay thêm (tính từ lúc port đã free)
        if (delaySeconds > 0) {
            cmd.add("--relaunchDelay=" + delaySeconds);
        }

        // giữ lại các args khác (nếu có)
        cmd.addAll(appArgs);

        java.io.File workDir = null;
        java.io.File logFile = null;
        try {
            // Ưu tiên thư mục chạy hiện tại (ví dụ chạy bằng run.bat ở root project)
            String userDir = System.getProperty("user.dir");
            if (userDir != null && !userDir.isEmpty()) {
                java.io.File d = new java.io.File(userDir);
                if (d.exists() && d.isDirectory()) {
                    workDir = d;
                }
            }
        } catch (Exception ignored) {
        }
        if (workDir == null) {
            // Fallback: thư mục chứa jar (thường là dist/)
            workDir = jarFile.getAbsoluteFile().getParentFile();
        }
        if (workDir == null) {
            workDir = new java.io.File(".");
        }
        logFile = new java.io.File(workDir, "relaunch.log");

        // FIX(AUTO_MAINTENANCE_RELAUNCH_CMD): Trên Windows mở lại server bằng CMD mới
        // thay vì spawn java nền và redirect toàn bộ log vào relaunch.log.
        // Script được tạo không có lệnh pause, nên auto bảo trì không cần bấm phím bất kỳ.
        if (os.contains("win")) {
            return relaunchCurrentJarVisibleCmd(cmd, workDir, logFile, delaySeconds, jarFile);
        }

        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            if (workDir.exists() && workDir.isDirectory()) {
                pb.directory(workDir);
            }
            // Ghi log để dễ debug khi relaunch fail (log đặt ở user.dir để dễ tìm)
            pb.redirectErrorStream(true);
            pb.redirectOutput(ProcessBuilder.Redirect.appendTo(logFile));

            // Nếu muốn nhìn log trực tiếp trên console (debug): chạy jar với -Dmanagerui.relaunch.inheritIO=true
            if ("true".equalsIgnoreCase(System.getProperty("managerui.relaunch.inheritIO", "false"))) {
                pb.inheritIO();
            }

            pb.start();
            Logger.success("Đã relaunch server: " + jarFile.getName()
                    + " (delay=" + delaySeconds + "s)"
                    + " | workDir=" + workDir.getAbsolutePath()
                    + " | log=" + logFile.getAbsolutePath());
            return true;
        } catch (Exception e) {
            Logger.logException(ServerManager.class, e);
            Logger.error("Không thể relaunch server: " + e.getMessage());
            try {
                Logger.error("Xem log tại: " + (logFile != null ? logFile.getAbsolutePath() : "(null)"));
            } catch (Exception ignored) {
            }
            return false;
        }
    }



    /**
     * Windows relaunch bằng CMD mới và batch tạm không có pause.
     * Mục tiêu:
     * - Auto bảo trì hằng ngày chạy xong sẽ tự bật lại server trong cửa sổ CMD mới.
     * - Không cần bấm "Press any key" vì batch relaunch không dùng pause.
     * - Vẫn giữ cơ chế waitPort/relaunchDelay đã có trong javaCmd.
     */
    private boolean relaunchCurrentJarVisibleCmd(List<String> javaCmd, java.io.File workDir,
                                                 java.io.File logFile, int delaySeconds,
                                                 java.io.File jarFile) {
        java.io.File batFile = new java.io.File(workDir, "relaunch_server_auto.bat");
        try {
            StringBuilder bat = new StringBuilder();
            bat.append("@echo off\r\n");
            bat.append("chcp 65001 >nul\r\n");
            bat.append("title NRO Server - Auto Relaunch\r\n");
            bat.append("cd /d ").append(quoteBatchArg(workDir.getAbsolutePath())).append("\r\n");
            bat.append("echo [AutoMaintenance] Dang khoi dong lai server...\r\n");
            bat.append("echo [AutoMaintenance] Jar: ").append(jarFile.getName()).append("\r\n");
            bat.append("echo [AutoMaintenance] Delay: ").append(delaySeconds).append("s\r\n");
            bat.append(commandLineForBatch(javaCmd)).append("\r\n");
            bat.append("exit /b %ERRORLEVEL%\r\n");

            java.nio.file.Files.write(batFile.toPath(), bat.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));

            List<String> startCmd = new ArrayList<>();
            startCmd.add("cmd.exe");
            startCmd.add("/c");
            startCmd.add("start");
            startCmd.add("NRO Server");
            startCmd.add("cmd.exe");
            startCmd.add("/c");
            startCmd.add(batFile.getAbsolutePath());

            ProcessBuilder pb = new ProcessBuilder(startCmd);
            if (workDir.exists() && workDir.isDirectory()) {
                pb.directory(workDir);
            }
            pb.start();

            Logger.success("Đã mở CMD relaunch server: " + jarFile.getName()
                    + " (delay=" + delaySeconds + "s)"
                    + " | workDir=" + workDir.getAbsolutePath()
                    + " | script=" + batFile.getAbsolutePath()
                    + " | logFallback=" + (logFile != null ? logFile.getAbsolutePath() : "(none)"));
            return true;
        } catch (Exception e) {
            Logger.logException(ServerManager.class, e);
            Logger.error("Không thể mở CMD relaunch server: " + e.getMessage());
            return false;
        }
    }

    private static String commandLineForBatch(List<String> args) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < args.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(quoteBatchArg(args.get(i)));
        }
        return sb.toString();
    }

    private static String quoteBatchArg(String arg) {
        if (arg == null) {
            return "\"\"";
        }
        String v = arg.replace("%", "%%");
        v = v.replace("\"", "");
        return "\"" + v + "\"";
    }


/**
 * Lấy các JVM args quan trọng (Xms/Xmx/encoding...) để process relaunch chạy giống process hiện tại.
 * Tránh lỗi relaunch lên nhưng thiếu RAM => OOM hoặc config encoding sai.
 */
private static List<String> getRelaunchJvmArgs() {
    List<String> out = new ArrayList<>();
    try {
        List<String> in = ManagementFactory.getRuntimeMXBean().getInputArguments();
        if (in != null) {
            for (String a : in) {
                if (a == null || a.isEmpty()) continue;
                // Bỏ agent/attach để tránh side-effect khi relaunch
                if (a.startsWith("-javaagent") || a.startsWith("-agentlib") || a.startsWith("-agentpath")) continue;
                if (a.startsWith("-Xms") || a.startsWith("-Xmx") || a.startsWith("-Xss")) {
                    out.add(a);
                    continue;
                }
                if (a.startsWith("-Dfile.encoding=") || a.startsWith("-Djava.awt.headless=")) {
                    out.add(a);
                    continue;
                }
            }
        }
    } catch (Exception ignored) {
    }
    boolean hasEncoding = false;
    for (String a : out) {
        if (a != null && a.startsWith("-Dfile.encoding=")) {
            hasEncoding = true;
            break;
        }
    }
    if (!hasEncoding) {
        out.add("-Dfile.encoding=UTF-8");
    }
    return out;
}

private static void activeCommandLine() {
        Scanner sc = new Scanner(System.in);
        while (true) {
            String line = sc.nextLine();
            switch (line) {
                case "bt":
                    Maintenance.gI().startSeconds(5);
                    break;
                case "bat":
                    AutoMaintenance.AutoMaintenance = true;
                    AutoMaintenance.rescheduleNow();
                    AutoMaintenance.saveConfig();
                    System.out.println("Đã bật chế độ bảo trì tự động.");
                    break;
                case "tat":
                    AutoMaintenance.AutoMaintenance = false;
                    AutoMaintenance.rescheduleNow();
                    AutoMaintenance.saveConfig();
                    System.out.println("Đã tắt chế độ bảo trì tự động.");
                    break;
                case "run":
                try {
                    ProcessBuilder pb = new ProcessBuilder("cmd", "/c", "run.bat");
                    pb.inheritIO();
                    pb.start();
                    System.out.println("Đã chạy run.bat");
                } catch (IOException e) {
                    System.out.println("Lỗi khi chạy run.bat: " + e.getMessage());
                }
                break;
                default:
                    System.out.println("Lệnh không hợp lệ.");
                    break;
            }
        }
    }


    // -------------------- relaunch helpers --------------------

    /**
     * Tách command line thành list arg, hỗ trợ dấu ngoặc kép.
     */
    private static List<String> splitArgsPreserveQuotes(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        StringBuilder cur = new StringBuilder();
        boolean inQuote = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') {
                inQuote = !inQuote;
                continue;
            }
            if (!inQuote && Character.isWhitespace(c)) {
                if (cur.length() > 0) {
                    out.add(cur.toString());
                    cur.setLength(0);
                }
            } else {
                cur.append(c);
            }
        }
        if (cur.length() > 0) {
            out.add(cur.toString());
        }
        return out;
    }

    /**
     * Chờ port rảnh trước khi start server socket (tránh bind fail khi process cũ chưa thoát hẳn).
     */
    private static void waitForPortFree(int port, int timeoutSeconds, int pollMs) {
        if (port <= 0) return;
        if (timeoutSeconds < 1) timeoutSeconds = 1;
        if (pollMs < 50) pollMs = 50;

        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        while (System.currentTimeMillis() < deadline) {
            java.net.ServerSocket ss = null;
            try {
                ss = new java.net.ServerSocket();
                ss.setReuseAddress(true);
                ss.bind(new java.net.InetSocketAddress("0.0.0.0", port));
                try { ss.close(); } catch (Exception ignored) {}
                return;
            } catch (Exception ignored) {
                try {
                    Thread.sleep(pollMs);
                } catch (Exception ignored2) {
                }
            } finally {
                if (ss != null) {
                    try { ss.close(); } catch (Exception ignored3) {}
                }
            }
        }
    }
    
        private void startPowerUpdater() {
        powerUpdater = Executors.newSingleThreadScheduledExecutor();
        powerUpdater.scheduleAtFixedRate(() -> {
            try (Connection con = LocalManager.getConnection()) {
                for (Player p : Client.gI().getPlayers()) {
                    // FIX(NPE_GUARD): power updater chạy nền, phải kiểm tra idMark còn sống.
                    if (p != null && p.isPl() && p.idMark != null && p.idMark.isLoadedAllDataPlayer()) {
                        PlayerDAO.updatePowerOnly(con, p);
                    }
                }
            } catch (Exception ignored) {}
        }, 10, 30, TimeUnit.SECONDS);
    }

}
