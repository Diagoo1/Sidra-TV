package com.sidra.tv;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.Locale;

/**
 * The sound of one ayah, from AlQuran Cloud's CDN (api: alquran.cloud/cdn). Their terms: personal and educational use,
 * and keep what has been fetched instead of asking for it again. So every ayah heard is kept in the app's cache, up to a
 * limit, the longest unused going first.
 */
final class Recitations {
    private Recitations() { }

    private static final long ROOM = 120L * 1024 * 1024;

    /** number is the ayah counted through the whole Quran, 1 to 6236. Never on the main thread */
    static File get(Context c, String edition, int bitrate, int number) throws IOException {
        File mine = kept(c, edition, number);   // brought to stay: never trimmed away
        if (mine.length() > 0) return mine;
        File dir = new File(c.getCacheDir(), "recite/" + edition);
        File file = new File(dir, number + ".mp3");
        if (file.length() > 0) {
            file.setLastModified(System.currentTimeMillis());
            return file;
        }
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("no room");
        File half = new File(dir, number + "." + Thread.currentThread().getId() + ".part");
        HttpURLConnection h = (HttpURLConnection) new URL(String.format(Locale.US, "https://cdn.islamic.network/quran/audio/%d/%s/%d.mp3", bitrate, edition, number)).openConnection();
        h.setConnectTimeout(12000);
        h.setReadTimeout(20000);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            long expected = h.getContentLength(), got = 0;
            try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(half)) {
                byte[] b = new byte[16384];
                for (int n; (n = in.read(b)) > 0; got += n) {
                    out.write(b, 0, n);
                    if (got > 20_000_000) throw new IOException("too large");
                }
            }
            if (got == 0 || expected > 0 && got != expected) throw new IOException("cut short");
            if (!half.renameTo(file) && file.length() == 0) throw new IOException("not kept");
            return file;
        } finally {
            half.delete();
            h.disconnect();
        }
    }

    static File kept(Context c, String edition, int number) { return new File(c.getFilesDir(), "recite_kept/" + edition + "/" + number + ".mp3"); }

    /** fetches one ayah to stay on the television. Never on the main thread */
    static void keep(Context c, String edition, int bitrate, int number) throws IOException {
        File stay = kept(c, edition, number);
        if (stay.length() > 0) return;
        File got = get(c, edition, bitrate, number);
        File dir = stay.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs() || dir.getUsableSpace() < 200L << 20) throw new IOException("no room");
        File half = new File(stay.getPath() + ".part");
        try {
            java.nio.file.Files.copy(got.toPath(), half.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            if (!half.renameTo(stay)) throw new IOException("not kept");
        } finally {
            half.delete();
        }
    }

    /** drops the longest unused until what is kept fits the limit */
    static void trim(Context c) {
        File[] editions = new File(c.getCacheDir(), "recite").listFiles();
        if (editions == null) return;
        java.util.List<File> all = new java.util.ArrayList<>();
        long size = 0;
        for (File dir : editions) {
            File[] files = dir.listFiles();
            if (files != null) for (File f : files) {
                all.add(f);
                size += f.length();
            }
        }
        if (size <= ROOM) return;
        File[] byAge = all.toArray(new File[0]);
        final long[] when = new long[byAge.length];
        Integer[] order = new Integer[byAge.length];
        for (int i = 0; i < byAge.length; i++) {
            when[i] = byAge[i].lastModified();
            order[i] = i;
        }
        Arrays.sort(order, (a, b) -> Long.compare(when[a], when[b]));
        for (int i = 0; i < order.length && size > ROOM * 3 / 4; i++) {
            long length = byAge[order[i]].length();
            if (byAge[order[i]].delete()) size -= length;
        }
    }
}
