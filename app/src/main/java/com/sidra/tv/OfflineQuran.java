package com.sidra.tv;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Surahs kept on the television, one folder to a reciter. Fetched one at a time, and only the ones asked for. */
final class OfflineQuran {
    private OfflineQuran() { }

    private static final long SPARE = 300L << 20;   // never fill the television: this much stays free
    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** what is waiting or on its way: its file's path, and how far it is (-1 = waiting its turn) */
    private static final Map<String, Integer> busy = new ConcurrentHashMap<>();
    /** the page that is open, told whenever something moves */
    static Runnable watcher;
    static volatile String failed = "";

    static File file(Context c, String server, int surah) {
        return new File(c.getFilesDir(), "surahs/" + Integer.toHexString(server.hashCode()) + "/" + surah + ".mp3");
    }

    static boolean has(Context c, String server, int surah) { return file(c, server, surah).length() > 0; }

    /** what to play: the kept file when there is one, else the stream */
    static String source(Context c, String server, int surah) {
        return has(c, server, surah) ? file(c, server, surah).getPath() : Reciters.url(server, surah);
    }

    /** null when it is neither waiting nor coming */
    static Integer progress(Context c, String server, int surah) { return busy.get(file(c, server, surah).getPath()); }

    static void fetch(Context c, String server, int surah) {
        final Context app = c.getApplicationContext();
        final File f = file(app, server, surah);
        if (f.length() > 0 || busy.putIfAbsent(f.getPath(), -1) != null) return;
        failed = "";
        tell();
        QUEUE.execute(() -> {
            try {
                download(Reciters.url(server, surah), f);
            } catch (IOException | RuntimeException e) {
                failed = "no_room".equals(e.getMessage()) ? "room" : "net";
            }
            busy.remove(f.getPath());
            tell();
        });
    }

    private static void tell() {
        MAIN.post(() -> { if (watcher != null) watcher.run(); });
    }

    private static void download(String address, File f) throws IOException {
        File dir = f.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("no_room");
        File half = new File(f.getPath() + ".part");
        HttpURLConnection h = (HttpURLConnection) new URL(address).openConnection();
        h.setConnectTimeout(12000);
        h.setReadTimeout(25000);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            long want = h.getContentLengthLong(), got = 0;
            if (dir.getUsableSpace() < Math.max(0, want) + SPARE) throw new IOException("no_room");
            int shown = -1;
            try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(half)) {
                byte[] b = new byte[32768];
                for (int n; (n = in.read(b)) > 0; ) {
                    out.write(b, 0, n);
                    got += n;
                    if (got > 300L << 20) throw new IOException("too big");
                    int percent = want > 0 ? (int) (got * 100 / want) : 0;
                    if (percent / 5 != shown / 5 || shown < 0) {
                        shown = percent;
                        busy.put(f.getPath(), percent);
                        tell();
                    }
                }
            }
            if (got == 0 || want > 0 && got != want) throw new IOException("cut short");
            if (!half.renameTo(f)) throw new IOException("not kept");
        } finally {
            half.delete();
            h.disconnect();
        }
    }
}
