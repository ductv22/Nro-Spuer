package nro.models.utils;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
/**
 *
 * @author By Đức Đẹp Trai
 * 
 */

public class Logger {

    // -------------------------------------------------------------------------
    // Async file logger (FIX leak thread: không tạo executor mới mỗi lần log)
    // -------------------------------------------------------------------------
    private static final ExecutorService FILE_LOG_EXECUTOR = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "Logger-File");
            t.setDaemon(true);
            return t;
        }
    });

    // Throttle spam exception theo key -> tránh spam CMD gây lag
    private static final ConcurrentHashMap<String, Long> THROTTLE = new ConcurrentHashMap<>();

    // Reset
    public static final String RESET = "\033[0m";  // Text Reset

    // Regular Colors
    public static final String BLACK = "\033[0;30m";   // BLACK
    public static final String RED = "\033[0;31m";     // RED
    public static final String GREEN = "\033[0;32m";   // GREEN
    public static final String YELLOW = "\033[0;33m";  // YELLOW
    public static final String BLUE = "\033[0;34m";    // BLUE
    public static final String PURPLE = "\033[0;35m";
    public static final String CYAN = "\033[0;36m";    // CYAN
    public static final String WHITE = "\033[0;37m";   // WHITE
    public static final String PINK = "\033[95m"; // Mã màu hồng tạo bằng cách kết hợp màu đỏ và màu xanh dương

    // Bold
    public static final String BLACK_BOLD = "\033[1;30m";  // BLACK
    public static final String RED_BOLD = "\033[1;31m";    // RED
    public static final String GREEN_BOLD = "\033[1;32m";  // GREEN
    public static final String YELLOW_BOLD = "\033[1;33m"; // YELLOW
    public static final String BLUE_BOLD = "\033[1;34m";   // BLUE
    public static final String PURPLE_BOLD = "\033[1;35m"; // PURPLE
    public static final String CYAN_BOLD = "\033[1;36m";   // CYAN
    public static final String WHITE_BOLD = "\033[1;37m";  // WHITE

    // Underline
    public static final String BLACK_UNDERLINED = "\033[4;30m";  // BLACK
    public static final String RED_UNDERLINED = "\033[4;31m";    // RED
    public static final String GREEN_UNDERLINED = "\033[4;32m";  // GREEN
    public static final String YELLOW_UNDERLINED = "\033[4;33m"; // YELLOW
    public static final String BLUE_UNDERLINED = "\033[4;34m";   // BLUE
    public static final String PURPLE_UNDERLINED = "\033[4;35m"; // PURPLE
    public static final String CYAN_UNDERLINED = "\033[4;36m";   // CYAN
    public static final String WHITE_UNDERLINED = "\033[4;37m";  // WHITE

    // Background
    public static final String BLACK_BACKGROUND = "\033[40m";  // BLACK
    public static final String RED_BACKGROUND = "\033[41m";    // RED
    public static final String GREEN_BACKGROUND = "\033[42m";  // GREEN
    public static final String YELLOW_BACKGROUND = "\033[43m"; // YELLOW
    public static final String BLUE_BACKGROUND = "\033[44m";   // BLUE
    public static final String PURPLE_BACKGROUND = "\033[45m"; // PURPLE
    public static final String CYAN_BACKGROUND = "\033[46m";   // CYAN
    public static final String WHITE_BACKGROUND = "\033[47m";  // WHITE

    // High Intensity
    public static final String BLACK_BRIGHT = "\033[0;90m";  // BLACK
    
    
    
    
    
    
    
     
    public static final String RED_BRIGHT = "\033[0;91m";    // RED
    public static final String GREEN_BRIGHT = "\033[0;92m";  // GREEN
    public static final String YELLOW_BRIGHT = "\033[0;93m"; // YELLOW
    public static final String BLUE_BRIGHT = "\033[0;94m";   // BLUE
    public static final String PURPLE_BRIGHT = "\033[0;95m"; // PURPLE
    public static final String CYAN_BRIGHT = "\033[0;96m";   // CYAN
    public static final String WHITE_BRIGHT = "\033[0;97m";  // WHITE

    // Bold High Intensity
    public static final String BLACK_BOLD_BRIGHT = "\033[1;90m"; // BLACK
    public static final String RED_BOLD_BRIGHT = "\033[1;91m";   // RED
    public static final String GREEN_BOLD_BRIGHT = "\033[1;92m"; // GREEN
    public static final String YELLOW_BOLD_BRIGHT = "\033[1;93m";// YELLOW
    public static final String BLUE_BOLD_BRIGHT = "\033[1;94m";  // BLUE
    public static final String PURPLE_BOLD_BRIGHT = "\033[1;95m";// PURPLE
    public static final String CYAN_BOLD_BRIGHT = "\033[1;96m";  // CYAN
    public static final String WHITE_BOLD_BRIGHT = "\033[1;97m"; // WHITE

    // High Intensity backgrounds
    public static final String BLACK_BACKGROUND_BRIGHT = "\033[0;100m";// BLACK
    public static final String RED_BACKGROUND_BRIGHT = "\033[0;101m";// RED
    public static final String GREEN_BACKGROUND_BRIGHT = "\033[0;102m";// GREEN
    public static final String YELLOW_BACKGROUND_BRIGHT = "\033[0;103m";// YELLOW
    public static final String BLUE_BACKGROUND_BRIGHT = "\033[0;104m";// BLUE
    public static final String PURPLE_BACKGROUND_BRIGHT = "\033[0;105m"; // PURPLE
    public static final String CYAN_BACKGROUND_BRIGHT = "\033[0;106m";  // CYAN
    public static final String WHITE_BACKGROUND_BRIGHT = "\033[0;107m";   // WHITE

    public static void log(String text) {
        System.out.print(text);
    }

    public static void logln(String text) {
        System.out.println(text);
    }

    public static void log(String color, String text) {
        System.out.print(color + text + RESET);
    }

    public static void logln(String color, String text) {
        System.out.println(color + text + RESET);
    }

    public static void success(String text) {
        System.out.print(GREEN + text + RESET);
    }
     public static void ThongBao(String text) {
        System.out.print(BLACK+ text + RESET);
    }

    public static void successln(String text) {
        System.out.println(GREEN + text + RESET);
    }

    public static void warning(String text) {
        System.out.print(YELLOW + text + RESET);
    }

    public static void warningln(String text) {
        System.out.println(YELLOW + text + RESET);
    }

    public static void error(String text) {
        System.out.print(RED + text + RESET);
    }

    public static void errorln(String text) {
        System.out.println(RED + text + RESET);
    }

    public static void primary(String text) {
        System.out.print(BLUE + text + RESET);
    }

    public static void primaryln(String text) {
        System.out.println(BLUE + text + RESET);
    }

    public static void logException(Class<?> clazz, Exception ex, String... log) {
        try {
            if (log != null && log.length > 0) {
                log(PURPLE, log[0] + "\n");
            }

            String methodName = Thread.currentThread().getStackTrace()[2].getMethodName();

            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            ex.printStackTrace(pw);
            String exceptionDetails = sw.toString();

            Logger.warning("Error in class: ");
            Logger.error(clazz.getName());
            Logger.warning(" - in method: ");
            Logger.error(methodName + "\n");
            Logger.warning("Error details:\n");
            for (String line : exceptionDetails.split("\n")) {
                Logger.error(line + "\n");
            }
            Logger.log("--------------------------------------------------------\n");
        } catch (Exception e) {
            Logger.error("Failed to log exception: " + e.getMessage());
        }
    }

    public static void fileLog(String playerName, String string) {
        FILE_LOG_EXECUTOR.submit(() -> {
            try {
                SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy + HH:mm:ss");
                String timeNow = formatter.format(new Date());
                String logEntry = timeNow + " + " + string;
                writeFile("log/" + playerName + "_log.txt", logEntry);
            } catch (IOException e) {
            }
        });
    }

    /**
     * Ghi log audit đăng nhập/đăng xuất vào: log/auth_session.log
     * Dùng để truy vết tình trạng session cao, multi-login, reject IP...
     */
    public static void sessionAudit(String line) {
        if (line == null) {
            return;
        }
        FILE_LOG_EXECUTOR.submit(() -> {
            try {
                SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
                String timeNow = formatter.format(new Date());
                writeFile("log/auth_session.log", timeNow + " | " + line);
            } catch (IOException ignored) {
            }
        });
    }

    /**
     * Log exception nhưng có throttle để tránh spam liên tục (gây lag server).
     * @param clazz class nguồn lỗi
     * @param ex exception
     * @param msg thông tin thêm (ip/cmd/user...)
     * @param throttleMs thời gian tối thiểu giữa 2 lần log cùng key
     */
    public static void logThrowableThrottled(Class<?> clazz, Exception ex, String msg, int throttleMs) {
        try {
            String key = (clazz != null ? clazz.getName() : "null")
                    + "|" + (msg != null ? msg : "")
                    + "|" + (ex != null ? ex.getClass().getName() : "null");
            long now = System.currentTimeMillis();
            Long last = THROTTLE.get(key);
            if (last != null && (now - last) < throttleMs) {
                return;
            }
            THROTTLE.put(key, now);
            if (ex == null) {
                Logger.warningln("[THROTTLED] " + (msg != null ? msg : ""));
                return;
            }
            Logger.logException(clazz != null ? clazz : Logger.class, ex, msg);
        } catch (Exception ignored) {
        }
    }

    /** Overload để nhận Throwable (Error/RuntimeException...) */
    public static void logThrowableThrottled(Class<?> clazz, Throwable ex, String msg, int throttleMs) {
        if (ex instanceof Exception) {
            logThrowableThrottled(clazz, (Exception) ex, msg, throttleMs);
            return;
        }
        // Error hoặc Throwable khác Exception -> log thô nhưng vẫn throttle
        try {
            String key = (clazz != null ? clazz.getName() : "null")
                    + "|" + (msg != null ? msg : "")
                    + "|" + (ex != null ? ex.getClass().getName() : "null");
            long now = System.currentTimeMillis();
            Long last = THROTTLE.get(key);
            if (last != null && (now - last) < throttleMs) {
                return;
            }
            THROTTLE.put(key, now);
            Logger.warningln(msg != null ? msg : "");
            if (ex != null) {
                ex.printStackTrace();
            }
        } catch (Exception ignored) {
        }
    }

    private static void writeFile(String filePath, String content) throws IOException {
        File file = new File(filePath);
        file.getParentFile().mkdirs();
        try (FileWriter fw = new FileWriter(file, true); BufferedWriter bw = new BufferedWriter(fw); PrintWriter out = new PrintWriter(bw)) {
            out.println(content);
        }
    }
    
            // ====== NPE audit (throttle + file log) ======
        private static final String LOG_DIR = "log";
        private static final String NPE_FILE = LOG_DIR + File.separator + "npe.log";

        // dùng 1 luồng ghi file để tránh race / lag
        private static final ExecutorService NPE_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "npe-log-writer");
            t.setDaemon(true);
            return t;
        });

        // throttle theo key (loại lỗi + dòng code)
        private static final ConcurrentHashMap<String, Long> NPE_LAST_MS = new ConcurrentHashMap<>();

        public static void logNpeThrottled(Throwable e, String context, int throttleMs) {
            if (e == null) return;

            // chỉ log NPE (bạn có thể bỏ if này nếu muốn log mọi exception)
            if (!(e instanceof NullPointerException)) return;

            String key = buildKey(e, context);
            long now = System.currentTimeMillis();
            Long last = NPE_LAST_MS.get(key);
            if (last != null && now - last < throttleMs) {
                return; // chặn spam
            }
            NPE_LAST_MS.put(key, now);

            // ghi file async
            NPE_EXECUTOR.execute(() -> appendStacktrace(NPE_FILE, e, context));
        }

        private static String buildKey(Throwable e, String context) {
            StackTraceElement[] st = e.getStackTrace();
            String top = (st != null && st.length > 0) ? (st[0].getClassName() + ":" + st[0].getLineNumber()) : "unknown";
            return e.getClass().getName() + "|" + top + "|" + (context == null ? "" : context);
        }

        private static void appendStacktrace(String path, Throwable e, String context) {
            try {
                File dir = new File(LOG_DIR);
                if (!dir.exists()) dir.mkdirs();

                String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date());
                try (OutputStream os = new FileOutputStream(path, true);
                     OutputStreamWriter ow = new OutputStreamWriter(os, StandardCharsets.UTF_8);
                     PrintWriter pw = new PrintWriter(ow)) {

                    pw.println("==================================================");
                    pw.println(time + " | " + e.getClass().getName());
                    if (context != null && !context.isEmpty()) {
                        pw.println("Context: " + context);
                    }
                    e.printStackTrace(pw);
                    pw.flush();
                }
            } catch (Exception ignored) {
                // tuyệt đối không throw ngược lại, tránh vòng lặp lỗi -> lỗi
            }
        }

}
