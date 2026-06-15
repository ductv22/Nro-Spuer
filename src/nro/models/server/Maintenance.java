package nro.models.server;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import nro.models.services.Service;
import nro.models.utils.Logger;

/**
 * Bảo trì server (đếm ngược) - có thể gọi nhiều lần.
 *
 * Lưu ý:
 * - Không extends Thread để tránh lỗi "Thread already started" khi bảo trì nhiều lần.
 * - Mặc định chỉ tắt server sau khi bảo trì, không tự relaunch.
 * - Nếu cần khởi động lại, dùng luồng Restart riêng hoặc gọi overload có relaunch=true.
 */
public class Maintenance {

    private static Maintenance instance;

    public static volatile boolean isRunning = false;

    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "MaintenanceScheduler");
        t.setDaemon(true);
        return t;
    });

    private ScheduledFuture<?> task;
    private volatile int remainingSeconds;
    private volatile boolean relaunchAfter = true;
    private volatile int relaunchDelaySeconds = 0;

    private Maintenance() {
    }

    public static Maintenance gI() {
        if (instance == null) {
            instance = new Maintenance();
        }
        return instance;
    }

    /** Đếm ngược mặc định 60s, chỉ tắt server, không relaunch. */
    public void startCountdown() {
        startSeconds(60, false, 0);
    }

    /** Đếm ngược X giây, chỉ tắt server, không relaunch. */
    public void startSeconds(int seconds) {
        startSeconds(seconds, false, 0);
    }

    /** Đếm ngược X giây + tuỳ chọn relaunch và delay relaunch. */
    public void startSeconds(int seconds, boolean relaunch, int relaunchDelaySeconds) {
        if (seconds < 0) seconds = 0;
        if (relaunchDelaySeconds < 0) relaunchDelaySeconds = 0;

        synchronized (this) {
            if (isRunning) {
                return;
            }
            isRunning = true;
            this.remainingSeconds = seconds;
            this.relaunchAfter = relaunch;
            this.relaunchDelaySeconds = relaunchDelaySeconds;

            Logger.log(Logger.YELLOW, "Bắt đầu đếm ngược " + seconds + "s bảo trì\n");

            // cancel task cũ nếu có (an toàn)
            if (task != null) {
                task.cancel(false);
                task = null;
            }

            // Tick mỗi 1s
            task = executor.scheduleAtFixedRate(() -> {
                try {
                    tick();
                } catch (Exception e) {
                    Logger.logException(Maintenance.class, e);
                }
            }, 0, 1, TimeUnit.SECONDS);
        }
    }

    /** Bảo trì ngay lập tức, chỉ tắt server, không relaunch. */
    public void startImmediately() {
        startImmediately(false, 0);
    }

    public void startImmediately(boolean relaunch, int relaunchDelaySeconds) {
        synchronized (this) {
            if (isRunning) {
                return;
            }
            isRunning = true;
        }
        Logger.log(Logger.YELLOW, "BẮT ĐẦU BẢO TRÌ NGAY\n");
        doShutdown(relaunch, relaunchDelaySeconds);
    }

    private void tick() {
        int sec = remainingSeconds;
        if (sec > 0) {
            sendRemainingTime(sec);
            remainingSeconds = sec - 1;
            return;
        }

        // hết thời gian
        synchronized (this) {
            if (task != null) {
                task.cancel(false);
                task = null;
            }
        }
        Logger.log(Logger.YELLOW, "BẢO TRÌ BẮT ĐẦU\n");
        doShutdown(relaunchAfter, relaunchDelaySeconds);
    }

    private void doShutdown(boolean relaunch, int relaunchDelaySeconds) {
        try {
            // Giữ Maintenance.isRunning = true trong suốt quá trình shutdown để chặn login mới.
            // Nếu shutdown thành công, JVM sẽ System.exit(0); nếu thất bại/quay lại thì mới reset flag.
            ServerManager.gI().shutdownAndRelaunch(relaunch, relaunchDelaySeconds);
        } catch (Exception e) {
            Logger.logException(Maintenance.class, e);
        } finally {
            isRunning = false;
        }
    }

    private void sendRemainingTime(int secondsLeft) {
        String msg = "Hệ thống sẽ bảo trì sau " + secondsLeft + " giây nữa. Hãy thoát game để tránh mất dữ liệu.";
        Service.gI().sendThongBaoAllPlayer(msg);
        Logger.log(Logger.YELLOW, msg);
    }
}