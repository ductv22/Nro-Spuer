package nro.models.server;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import nro.models.services.Service;
import nro.models.utils.Logger;

/**
 * Bảo trì tự động:
 * - Chỉ chạy theo giờ hằng ngày (MAINT_HOUR:MAINT_MIN)
 * - Không còn chạy theo chu kỳ phút để tránh bảo trì lặp liên tục sau khi test 1 phút
 *
 * Tỉ lệ/thông số:
 * - ANNOUNCE_BEFORE_MINUTES: cảnh báo trước bao nhiêu phút
 * - ANNOUNCE_INTERVAL_SECONDS: mỗi bao nhiêu giây gửi 1 thông báo
 * - COUNTDOWN_SECONDS: khi đến giờ, bắt đầu countdown bảo trì (Maintenance)
 * - RELAUNCH_DELAY_SECONDS: delay relaunch process mới (để nhả port)
 */
public final class AutoMaintenance implements Runnable {

    private static final String CONFIG_FILE = "automaintenance.properties";

    // giữ tên biến cũ để tương thích code/commandline
    public static volatile boolean AutoMaintenance = false;

    // Daily schedule
    public static volatile int MAINT_HOUR = 4;
    public static volatile int MAINT_MIN = 30;

    // Giữ biến cũ để tương thích file cấu hình cũ, nhưng luôn ép về 0.
    // Auto bảo trì hằng ngày không được chạy theo chu kỳ phút.
    public static volatile int INTERVAL_MINUTES = 0;

    // Announcement / countdown
    public static volatile int ANNOUNCE_BEFORE_MINUTES = 5;
    public static volatile int ANNOUNCE_INTERVAL_SECONDS = 15;
    public static volatile int COUNTDOWN_SECONDS = 60;

    // Relaunch delay for restart
    public static volatile int RELAUNCH_DELAY_SECONDS = 5;

    // Trạng thái
    public static volatile boolean isRunning = false;

    private static AutoMaintenance instance;
    private static volatile boolean started = false;
    private static Thread thread;

    private volatile long nextMaintenanceAtMs = -1L;
    private volatile long lastAnnounceAtMs = 0L;
    private volatile boolean inWarnWindow = false;

    private AutoMaintenance() {
    }

    public static AutoMaintenance gI() {
        if (instance == null) {
            instance = new AutoMaintenance();
        }
        return instance;
    }

    /** Đảm bảo thread auto-maintenance đã chạy (daemon). */
    public static void ensureStarted() {
        if (started) return;
        synchronized (AutoMaintenance.class) {
            if (started) return;
            thread = new Thread(gI(), "AutoMaintenance");
            thread.setDaemon(true);
            thread.start();
            started = true;
        }
    }

    /** Gọi khi thay đổi cấu hình hoặc bật/tắt để tính lại lịch. */
    public static void rescheduleNow() {
        AutoMaintenance a = gI();
        a.nextMaintenanceAtMs = -1L;
        a.lastAnnounceAtMs = 0L;
        a.inWarnWindow = false;
    }

    @Override
    public void run() {
        while (true) {
            try {
                tick();
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                // ignore
            } catch (Exception e) {
                Logger.logException(AutoMaintenance.class, e);
            }
        }
    }

    private void tick() {
        if (!AutoMaintenance) {
            isRunning = false;
            return;
        }
        isRunning = true;

        long now = System.currentTimeMillis();

        if (nextMaintenanceAtMs <= 0) {
            nextMaintenanceAtMs = computeNextMaintenanceMs();
            lastAnnounceAtMs = 0L;
            inWarnWindow = false;
            Logger.log(Logger.PURPLE, "AutoMaintenance scheduled at: " + LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(nextMaintenanceAtMs), ZoneId.systemDefault()) + "\n");
        }

        long warnBeforeMs = Math.max(0, ANNOUNCE_BEFORE_MINUTES) * 60_000L;
        long warnStart = nextMaintenanceAtMs - warnBeforeMs;

        // vào cửa sổ cảnh báo
        if (!inWarnWindow && now >= warnStart) {
            inWarnWindow = true;
            lastAnnounceAtMs = 0L;
        }

        // gửi thông báo định kỳ trong cửa sổ cảnh báo
        if (inWarnWindow && now < nextMaintenanceAtMs) {
            long intervalMs = Math.max(5, ANNOUNCE_INTERVAL_SECONDS) * 1000L;
            if (lastAnnounceAtMs == 0L || now - lastAnnounceAtMs >= intervalMs) {
                long remainingMs = nextMaintenanceAtMs - now;
                long remainingSec = remainingMs / 1000;
                long minLeft = remainingSec / 60;
                long secLeft = remainingSec % 60;

                Service.gI().sendThongBaoAllPlayer(
                        String.format("Máy chủ sẽ bảo trì trong %d phút %d giây nữa. Vui lòng thoát game để tránh mất dữ liệu.",
                                minLeft, secLeft));
                lastAnnounceAtMs = now;
            }
        }

        // đến giờ -> chạy bảo trì
        if (now >= nextMaintenanceAtMs) {
            if (!Maintenance.isRunning) {
                Logger.log(Logger.PURPLE, "AutoMaintenance: trigger Maintenance countdown (" + COUNTDOWN_SECONDS + "s)\n");
                Maintenance.gI().startSeconds(Math.max(0, COUNTDOWN_SECONDS), true, Math.max(0, RELAUNCH_DELAY_SECONDS));
            }

            // Lập lịch lần tiếp theo
            nextMaintenanceAtMs = computeNextMaintenanceMsAfter(now);
            lastAnnounceAtMs = 0L;
            inWarnWindow = false;
        }
    }

    private long computeNextMaintenanceMs() {
        long now = System.currentTimeMillis();
        return computeNextMaintenanceMsAfter(now);
    }

    private long computeNextMaintenanceMsAfter(long nowMs) {
        // Auto bảo trì hằng ngày chỉ được chạy 1 lần mỗi ngày theo giờ/phút cấu hình.
        // Không dùng INTERVAL_MINUTES nữa, vì nếu còn intervalMinutes=1 trong file cấu hình
        // thì server sẽ bảo trì lặp lại mỗi 1 phút sau khi restart/test.
        INTERVAL_MINUTES = 0;

        int h = clamp(MAINT_HOUR, 0, 23);
        int m = clamp(MAINT_MIN, 0, 59);

        ZonedDateTime now = ZonedDateTime.now();
        ZonedDateTime target = now.with(LocalTime.of(h, m)).withSecond(0).withNano(0);
        if (!target.isAfter(now)) {
            target = target.plusDays(1);
        }
        return target.toInstant().toEpochMilli();
    }

    private int clamp(int v, int min, int max) {
        if (v < min) return min;
        if (v > max) return max;
        return v;
    }

    private static int parseIntSafe(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception ignored) {
            return def;
        }
    }

    /** Load cấu hình từ file để sau restart vẫn giữ. */
    public static synchronized void loadConfig() {
        try {
            File f = new File(CONFIG_FILE);
            if (!f.exists()) return;

            Properties p = new Properties();
            try (FileInputStream fis = new FileInputStream(f)) {
                p.load(fis);
            }

            AutoMaintenance = Boolean.parseBoolean(p.getProperty("enabled", String.valueOf(AutoMaintenance)));

            MAINT_HOUR = parseIntSafe(p.getProperty("hour", String.valueOf(MAINT_HOUR)), MAINT_HOUR);
            MAINT_MIN = parseIntSafe(p.getProperty("minute", String.valueOf(MAINT_MIN)), MAINT_MIN);
            // Bỏ chế độ chạy lặp theo chu kỳ phút. Nếu file cấu hình cũ còn intervalMinutes=1
            // thì vẫn ép về 0 để auto bảo trì chỉ chạy theo giờ hằng ngày.
            INTERVAL_MINUTES = 0;

            ANNOUNCE_BEFORE_MINUTES = parseIntSafe(p.getProperty("announceBeforeMinutes", String.valueOf(ANNOUNCE_BEFORE_MINUTES)), ANNOUNCE_BEFORE_MINUTES);
            ANNOUNCE_INTERVAL_SECONDS = parseIntSafe(p.getProperty("announceIntervalSeconds", String.valueOf(ANNOUNCE_INTERVAL_SECONDS)), ANNOUNCE_INTERVAL_SECONDS);
            COUNTDOWN_SECONDS = parseIntSafe(p.getProperty("countdownSeconds", String.valueOf(COUNTDOWN_SECONDS)), COUNTDOWN_SECONDS);

            RELAUNCH_DELAY_SECONDS = parseIntSafe(p.getProperty("relaunchDelaySeconds", String.valueOf(RELAUNCH_DELAY_SECONDS)), RELAUNCH_DELAY_SECONDS);
        } catch (Exception e) {
            Logger.logException(AutoMaintenance.class, e);
        }
    }

    /** Save cấu hình ra file. */
    public static synchronized void saveConfig() {
        try {
            Properties p = new Properties();
            p.setProperty("enabled", String.valueOf(AutoMaintenance));
            p.setProperty("hour", String.valueOf(MAINT_HOUR));
            p.setProperty("minute", String.valueOf(MAINT_MIN));
            p.setProperty("intervalMinutes", "0");
            p.setProperty("announceBeforeMinutes", String.valueOf(ANNOUNCE_BEFORE_MINUTES));
            p.setProperty("announceIntervalSeconds", String.valueOf(ANNOUNCE_INTERVAL_SECONDS));
            p.setProperty("countdownSeconds", String.valueOf(COUNTDOWN_SECONDS));
            p.setProperty("relaunchDelaySeconds", String.valueOf(RELAUNCH_DELAY_SECONDS));

            try (FileOutputStream fos = new FileOutputStream(CONFIG_FILE)) {
                p.store(fos, "AutoMaintenance config");
            }
        } catch (Exception e) {
            Logger.logException(AutoMaintenance.class, e);
        }
    }

}
