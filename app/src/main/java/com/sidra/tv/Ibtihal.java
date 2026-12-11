package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The ibtihalat library: its list is index.json in the Sidra-Ibtihalat-Library repository, so recordings can be added without
 * a new app. A track is streamed, or downloaded and then heard without the internet. Playlists are kept on the television.
 */
final class Ibtihal {
    private Ibtihal() { }

    private static final String BASE = "https://raw.githubusercontent.com/Diagoo1/Sidra-Ibtihalat-Library/main/";
    /** the sheikhs' photographs, public domain on Wikimedia Commons; the list may name others */
    private static final String COMMONS = "https://commons.wikimedia.org/wiki/Special:FilePath/";

    static final class Track {
        String sheikh, sheikhName, title, path, url;
        /** a heading this track stands under, empty for none; the surah it is, 0 for none; its size where known */
        String section = "";
        int surah;
        long bytes;
        String key() { return path; }
    }

    static final class Sheikh {
        String id, name, photo, server = "";
        int surahs;
        final List<Track> tracks = new ArrayList<>();
    }

    private static File dir(Context c) { return new File(c.getFilesDir(), "ibtihalat"); }

    /** the newest list, or the one kept from before. Blocks */
    static List<Sheikh> load(Context c) throws IOException {
        File kept = new File(dir(c), "index.json");
        try { fetch(BASE + "index.json", kept, null); } catch (IOException e) { if (kept.length() == 0) throw e; }
        try (InputStream in = new FileInputStream(kept)) {
            java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) all.write(b, 0, n);
            JSONArray a = new JSONObject(new String(all.toByteArray(), StandardCharsets.UTF_8)).getJSONArray("ibtihalat");
            List<Sheikh> out = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Sheikh s = new Sheikh();
                s.id = o.getString("id");
                s.name = o.getString("name");
                String file = s.id.equals("naqshbandi") ? "Syed_Naqshbandi.jpg" : s.id.equals("tobar") ? "Nasr_El-Din_Tobar.jpg" : s.id.equals("fashni") ? "Taha_al-Fashni01.jpg"
                        : s.id.equals("bahtimi") ? Uri.encode("الشيخ_كامل_يوسف.jpg") : "";
                s.photo = versioned(o.optString("photo", file.isEmpty() ? "" : COMMONS + file + "?width=500"), o.optInt("v"));
                String folder = o.getString("folder");
                JSONArray t = o.getJSONArray("tracks");
                for (int k = 0; k < t.length(); k++) {
                    JSONObject x = t.getJSONObject(k);
                    Track r = new Track();
                    r.sheikh = s.id;
                    r.sheikhName = s.name;
                    r.title = x.getString("title");
                    r.bytes = x.optLong("bytes");
                    r.path = folder + "/" + x.getString("file");
                    if (r.path.contains("..")) continue;
                    r.url = x.optString("url", BASE + Uri.encode(r.path, "/"));
                    s.tracks.add(r);
                }
                out.add(s);
            }
            return out;
        } catch (JSONException e) { throw new IOException(e); }
    }

    // ---------- downloads ----------

    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<String, Integer> busy = new ConcurrentHashMap<>();
    static volatile Runnable watcher;
    static volatile boolean failed;

    static File file(Context c, Track t) { return new File(c.getFilesDir(), t.path); }
    static boolean has(Context c, Track t) { return file(c, t).length() > 0; }
    /** null when it is neither waiting nor coming; -1 while waiting */
    static Integer progress(Track t) { return busy.get(t.key()); }
    static String source(Context c, Track t) { return has(c, t) ? file(c, t).getPath() : t.url; }

    /**
     * About how much these would take, in bytes, not counting what is already here; 0 if it cannot be told.
     * Where a size is not known, a few are asked for and the rest taken to be like them. Blocks
     */
    static long size(Context c, List<Track> tracks) {
        long known = 0, sampled = 0;
        List<Track> unknown = new ArrayList<>();
        for (Track t : tracks) {
            if (has(c, t)) continue;
            if (t.bytes > 0) known += t.bytes;
            else unknown.add(t);
        }
        int asked = 0, step = Math.max(1, unknown.size() / 6);
        for (int i = 0; i < unknown.size() && asked < 6; i += step) {
            try {
                HttpURLConnection h = (HttpURLConnection) new URL(unknown.get(i).url).openConnection();
                h.setConnectTimeout(12000);
                h.setReadTimeout(15000);
                h.setRequestProperty("User-Agent", "Sidra-TV");
                h.setRequestProperty("Accept-Encoding", "identity");
                h.setRequestProperty("Range", "bytes=0-0");   // one byte: the answer says how long the whole is
                long n = -1;
                int code = h.getResponseCode();
                String range = h.getHeaderField("Content-Range");
                if (code == 206 && range != null && range.indexOf('/') > 0) {
                    try { n = Long.parseLong(range.substring(range.indexOf('/') + 1).trim()); } catch (NumberFormatException ignored) { }
                } else if (code == 200) n = h.getContentLengthLong();
                h.disconnect();
                if (n > 0) { sampled += n; asked++; }
            } catch (IOException | RuntimeException ignored) { }
        }
        if (!unknown.isEmpty() && asked == 0) return 0;
        return known + (asked == 0 ? 0 : sampled / asked * unknown.size());
    }

    static void download(Context c, Track t) {
        final Context app = c.getApplicationContext();
        if (has(app, t) || busy.putIfAbsent(t.key(), -1) != null) return;
        failed = false;
        tell();
        QUEUE.execute(() -> {
            try {
                fetch(t.url, file(app, t), percent -> { busy.put(t.key(), percent); tell(); });
            } catch (IOException | RuntimeException e) {
                failed = true;
            }
            busy.remove(t.key());
            tell();
        });
    }

    private static void tell() { MAIN.post(() -> { Runnable w = watcher; if (w != null) w.run(); }); }

    private interface Percent { void at(int percent); }

    static void fetch(String address, File f, Percent progress) throws IOException {
        File d = f.getParentFile();
        if (!d.isDirectory() && !d.mkdirs()) throw new IOException("no room");
        File half = new File(f.getPath() + ".part" + Thread.currentThread().getId());
        HttpURLConnection h = (HttpURLConnection) new URL(address).openConnection();
        h.setConnectTimeout(12000);
        h.setReadTimeout(25000);
        h.setRequestProperty("User-Agent", "Sidra-TV");
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            long want = h.getContentLengthLong(), got = 0;
            if (d.getUsableSpace() < Math.max(0, want) + (300L << 20)) throw new IOException("no room");
            int shown = -10;
            try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(half)) {
                byte[] b = new byte[32768];
                for (int n; (n = in.read(b)) > 0; ) {
                    out.write(b, 0, n);
                    got += n;
                    if (got > 400L << 20) throw new IOException("too large");
                    int p = want > 0 ? (int) (got * 100 / want) : 0;
                    if (progress != null && p >= shown + 5) { shown = p; progress.at(p); }
                }
            }
            if (got == 0 || want > 0 && got < want) throw new IOException("cut short");
            if (!half.renameTo(f)) throw new IOException("not kept");
        } finally {
            half.delete();
            h.disconnect();
        }
    }

    /** a sheikh's picture, small enough for this television, or null. Blocks */
    static String versioned(String url, int v) {
        return v == 0 || url.isEmpty() ? url : url + (url.indexOf('?') < 0 ? "?" : "&") + "v=" + v;
    }

    static Bitmap photo(Context c, Sheikh s) {
        if (s.photo.isEmpty()) return null;
        // named after its address, so a changed address (or a raised "v") is fetched anew
        File f = new File(dir(c), "photos/" + s.id + "-" + Integer.toHexString(s.photo.hashCode()) + ".jpg");
        File[] older = f.getParentFile().listFiles((d, n) -> !n.equals(f.getName()) && n.endsWith(".jpg") && (n.equals(s.id + ".jpg") || n.startsWith(s.id + "-")));
        // asked for many at once, Wikimedia turns some away: wait a little and ask again
        for (int tried = 1; f.length() == 0; tried++) {
            try {
                fetch(s.photo, f, null);
            } catch (IOException | RuntimeException e) {
                if (tried == 3) break;
                try { Thread.sleep(2500L * tried); } catch (InterruptedException stop) { break; }
            }
        }
        File show = f;
        if (f.length() == 0) {   // no internet: the picture from before stays
            if (older == null || older.length == 0) return null;
            show = older[0];
        } else if (older != null) for (File old : older) old.delete();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(show.getPath(), o);
        o.inSampleSize = Math.max(1, Math.min(o.outWidth, o.outHeight) / 600);
        o.inJustDecodeBounds = false;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap b = BitmapFactory.decodeFile(show.getPath(), o);
        return b;
    }

    // ---------- playlists: a name, and the tracks in it, from any sheikh ----------

    static Map<String, List<String>> lists(Context c) { return lists(c, "ibtihal_lists"); }

    static Map<String, List<String>> lists(Context c, String where) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        try {
            JSONArray a = new JSONArray(Prefs.get(c, where, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                List<String> keys = new ArrayList<>();
                JSONArray t = o.getJSONArray("tracks");
                for (int k = 0; k < t.length(); k++) keys.add(t.getString(k));
                out.put(o.getString("name"), keys);
            }
        } catch (JSONException ignored) { }
        return out;
    }

    static void save(Context c, String where, Map<String, List<String>> lists) {
        JSONArray a = new JSONArray();
        try {
            for (Map.Entry<String, List<String>> e : lists.entrySet()) a.put(new JSONObject().put("name", e.getKey()).put("tracks", new JSONArray(e.getValue())));
        } catch (JSONException ignored) { }
        Prefs.put(c, where, a.toString());
    }
}
