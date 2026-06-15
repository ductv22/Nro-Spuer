package nro.models.services;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import nro.models.utils.Logger;

/**
 * Voice chat upload endpoint for Chat chung.
 * Voice chat HTTP endpoint for Chat chung.
 * Upload stores WAV files and returns voiceId.
 * Download lets other clients fetch voice files by voiceId.
 */
public class VoiceChatService {

    private static final VoiceChatService INSTANCE = new VoiceChatService();
    private static final int MAX_VOICE_BYTES = 350 * 1024;
    private static final long UPLOAD_COOLDOWN_MS = 3000L;
    private static final long FILE_TTL_MS = 60L * 60L * 1000L;
    private static final String VOICE_DIR = "data/voice_chat";

    private final Map<String, Long> lastUploadByIp = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "VoiceChat-Cleanup");
        t.setDaemon(true);
        return t;
    });

    private volatile boolean started;
    private HttpServer httpServer;

    public static VoiceChatService gI() {
        return INSTANCE;
    }

    public synchronized void start(int port) throws IOException {
        if (started) {
            return;
        }
        File dir = new File(VOICE_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        httpServer = HttpServer.create(new InetSocketAddress(port), 0);
        httpServer.createContext("/voice/upload", new UploadHandler());
        httpServer.createContext("/voice/file", new FileHandler());
        httpServer.setExecutor(Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "VoiceChat-HTTP");
            t.setDaemon(true);
            return t;
        }));
        httpServer.start();
        scheduler.scheduleAtFixedRate(this::cleanupOldFilesSafe, 10, 10, TimeUnit.MINUTES);
        started = true;
        Logger.successln("[VoiceChat] HTTP upload started on port " + port + "\n");
    }

    private class UploadHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    write(exchange, 405, "ERR|METHOD");
                    return;
                }
                String ip = exchange.getRemoteAddress() != null && exchange.getRemoteAddress().getAddress() != null
                        ? exchange.getRemoteAddress().getAddress().getHostAddress()
                        : "unknown";
                long now = System.currentTimeMillis();
                Long last = lastUploadByIp.get(ip);
                if (last != null && now - last < UPLOAD_COOLDOWN_MS) {
                    write(exchange, 429, "ERR|COOLDOWN");
                    return;
                }
                byte[] data = readLimited(exchange.getRequestBody(), MAX_VOICE_BYTES + 1);
                if (data == null || data.length <= 44) {
                    write(exchange, 400, "ERR|EMPTY");
                    return;
                }
                if (data.length > MAX_VOICE_BYTES) {
                    write(exchange, 413, "ERR|TOO_LARGE");
                    return;
                }
                if (!isWav(data)) {
                    write(exchange, 400, "ERR|FORMAT");
                    return;
                }
                String voiceId = System.currentTimeMillis() + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
                File file = new File(VOICE_DIR, voiceId + ".wav");
                try (FileOutputStream fos = new FileOutputStream(file)) {
                    fos.write(data);
                }
                lastUploadByIp.put(ip, now);
                write(exchange, 200, "OK|" + voiceId);
            } catch (Exception e) {
                Logger.logException(VoiceChatService.class, e);
                try {
                    write(exchange, 500, "ERR|SERVER");
                } catch (Exception ignored) {
                }
            } finally {
                try {
                    exchange.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private class FileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                    write(exchange, 405, "ERR|METHOD");
                    return;
                }
                String voiceId = getQueryParam(exchange.getRequestURI() != null ? exchange.getRequestURI().getRawQuery() : null, "id");
                if (!isSafeVoiceId(voiceId)) {
                    write(exchange, 400, "ERR|ID");
                    return;
                }
                File file = getVoiceFile(voiceId);
                if (file == null || !file.exists() || !file.isFile()) {
                    write(exchange, 404, "ERR|NOT_FOUND");
                    return;
                }
                exchange.getResponseHeaders().set("Content-Type", "audio/wav");
                exchange.sendResponseHeaders(200, file.length());
                try (java.io.FileInputStream fis = new java.io.FileInputStream(file); OutputStream os = exchange.getResponseBody()) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = fis.read(buffer)) != -1) {
                        os.write(buffer, 0, read);
                    }
                }
            } catch (Exception e) {
                Logger.logException(VoiceChatService.class, e);
                try {
                    write(exchange, 500, "ERR|SERVER");
                } catch (Exception ignored) {
                }
            } finally {
                try {
                    exchange.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private byte[] readLimited(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        int total = 0;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > limit) {
                return out.toByteArray();
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private boolean isWav(byte[] data) {
        return data.length >= 44
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'A' && data[10] == 'V' && data[11] == 'E';
    }

    private void write(HttpExchange exchange, int code, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String getQueryParam(String query, String key) {
        if (query == null || key == null) {
            return null;
        }
        String[] parts = query.split("&");
        for (String part : parts) {
            int idx = part.indexOf('=');
            if (idx <= 0) {
                continue;
            }
            String k = part.substring(0, idx);
            if (key.equals(k)) {
                try {
                    return java.net.URLDecoder.decode(part.substring(idx + 1), "UTF-8");
                } catch (Exception e) {
                    return part.substring(idx + 1);
                }
            }
        }
        return null;
    }

    private boolean isSafeVoiceId(String voiceId) {
        return voiceId != null && voiceId.matches("[0-9]+_[a-zA-Z0-9]{12}");
    }

    private File getVoiceFile(String voiceId) {
        if (!isSafeVoiceId(voiceId)) {
            return null;
        }
        return new File(VOICE_DIR, voiceId + ".wav");
    }

    public boolean hasVoice(String voiceId) {
        File file = getVoiceFile(voiceId);
        return file != null && file.exists() && file.isFile() && file.length() > 44 && file.length() <= MAX_VOICE_BYTES;
    }

    private void cleanupOldFilesSafe() {
        try {
            File dir = new File(VOICE_DIR);
            File[] files = dir.listFiles((d, name) -> name != null && name.endsWith(".wav"));
            if (files == null) {
                return;
            }
            long now = System.currentTimeMillis();
            for (File file : files) {
                if (now - file.lastModified() > FILE_TTL_MS) {
                    file.delete();
                }
            }
            Iterator<Map.Entry<String, Long>> it = lastUploadByIp.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<String, Long> e = it.next();
                if (now - e.getValue() > FILE_TTL_MS) {
                    it.remove();
                }
            }
        } catch (Exception e) {
            Logger.logException(VoiceChatService.class, e);
        }
    }
}
