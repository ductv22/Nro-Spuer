package nro.models.utils;

/**
 * Helper chạy tác vụ nền bằng Thread đặt tên rõ ràng.
 *
 * FIX: tránh tạo nhiều newSingleThreadExecutor().submit(...) rồi bỏ quên shutdown,
 * vì pattern đó làm rò rỉ executor/thread sau thời gian dài chạy server.
 */
public final class AsyncTask {

    private AsyncTask() {
    }

    public static Thread startDaemon(Runnable task, String threadName) {
        Thread thread = new Thread(task, normalizeThreadName(threadName));
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    public static Thread runAfter(long delayMillis, String threadName, Runnable task) {
        return startDaemon(() -> {
            Functions.sleep(delayMillis);
            task.run();
        }, threadName);
    }

    private static String normalizeThreadName(String threadName) {
        if (threadName == null || threadName.isBlank()) {
            return "AsyncTask";
        }
        return threadName;
    }
}
