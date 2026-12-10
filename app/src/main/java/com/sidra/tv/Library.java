package com.sidra.tv;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * The online library: photos, live wallpapers and sounds kept on GitHub (the "library" branch), listed in catalog.json. Nothing is
 * fetched until the person asks for it; what they download stays on the TV and works without the internet. Every method that touches
 * the network blocks, so call it off the main thread.
 */
final class Library {
    static final String BASE = "https://raw.githubusercontent.com/Diagoo1/Sidra-TV/library/";

    interface Progress { void at(int done, int total); }

    private static volatile JSONObject catalog;

    static File file(Context c, String rel) { return new File(c.getFilesDir(), "library/" + rel); }
    static boolean has(Context c, String rel) { return file(c, rel).length() > 0; }
    static File mine(Context c) { File d = new File(c.getFilesDir(), "mine"); d.mkdirs(); return d; }

    /** the list kept from last time, or null */
    static JSONObject cached(Context c) {
        if (catalog == null) {
            File f = file(c, "catalog.json");
            if (f.length() > 0) try (InputStream in = new FileInputStream(f)) { catalog = new JSONObject(new String(all(in), "UTF-8")); } catch (IOException | JSONException ignored) { }
        }
        return catalog;
    }

    /** the newest list; falls back to the kept one when there is no internet */
    static JSONObject refresh(Context c) {
        try {
            fetch(c, "catalog.json");
            catalog = null;
        } catch (IOException ignored) { }
        return cached(c);
    }

    /** downloads one file unless it is already here (the catalogue is always fetched again) */
    static File get(Context c, String rel) throws IOException {
        if (has(c, rel) && !rel.equals("catalog.json")) return file(c, rel);
        return fetch(c, rel);
    }

    private static File fetch(Context c, String rel) throws IOException {
        if (rel.contains("..")) throw new IOException("bad path");
        File f = file(c, rel), part = new File(f.getPath() + ".part" + Thread.currentThread().getId());
        File dir = f.getParentFile();
        if (dir != null) dir.mkdirs();
        HttpURLConnection h = (HttpURLConnection) new URL(BASE + rel).openConnection();
        h.setConnectTimeout(10000);
        h.setReadTimeout(20000);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            long want = h.getContentLengthLong(), got = 0;
            try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                byte[] b = new byte[32768];
                int n;
                while ((n = in.read(b)) > 0) {
                    out.write(b, 0, n);
                    got += n;
                    if (got > 120L << 20) throw new IOException("too big");
                }
            }
            if (want > 0 && got < want && h.getContentEncoding() == null) throw new IOException("cut short");
            if (!part.renameTo(f)) throw new IOException("cannot save");
            return f;
        } finally {
            part.delete();
            h.disconnect();
        }
    }

    static byte[] all(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        return o.toByteArray();
    }

    // ---------- reading the list ----------

    static List<JSONObject> list(JSONObject cat, String name) {
        List<JSONObject> out = new ArrayList<>();
        JSONArray a = cat == null ? null : cat.optJSONArray(name);
        if (a != null) for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null) out.add(o); }
        return out;
    }

    static JSONObject byId(JSONObject cat, String name, String id) {
        for (JSONObject o : list(cat, name)) if (o.optString("id").equals(id)) return o;
        return null;
    }

    static String name(Context c, JSONObject o) { return o == null ? "" : o.optString(L.ar(c) ? "ar" : "en"); }

    static List<JSONObject> photosOf(JSONObject cat, String category) {
        List<JSONObject> out = new ArrayList<>();
        for (JSONObject p : list(cat, "photos")) if (p.optString("cat").equals(category)) out.add(p);
        return out;
    }

    /** the photos of a section that are already on the TV: they are stored as photos/<section>_<n>.jpg */
    static List<File> downloaded(Context c, String category) {
        List<File> out = new ArrayList<>();
        File[] all = file(c, "photos").listFiles();
        if (all != null) for (File f : all) if (f.getName().endsWith(".jpg") && (category == null || f.getName().startsWith(category + "_"))) out.add(f);
        return out;
    }

    static void deleteSection(Context c, String category) { for (File f : downloaded(c, category)) f.delete(); }
}
