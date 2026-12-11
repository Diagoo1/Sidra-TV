package com.sidra.tv;

import android.content.Context;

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
import java.util.List;

/**
 * Hisn al-Muslim (hisnmuslim.com): its chapters, and each dhikr with the words, how many times, and a recording of it,
 * as kept in the Sidra-TV library branch, so they stay if the first site goes. Everything fetched is kept on the
 * television, so what was heard or downloaded once works without the internet. All methods block.
 */
final class Husn {
    private Husn() { }

    private static final String BASE = "https://raw.githubusercontent.com/Diagoo1/Sidra-TV/library/sidra/";

    static final class Chapter { int id; String title; }
    /** file is the recording's name in the library, or empty where there is none */
    static final class Dhikr { int id, repeat; String text, file; }

    private static File dir(Context c) { return new File(c.getFilesDir(), "husn"); }

    static List<Chapter> chapters(Context c) throws IOException {
        File kept = new File(dir(c), "library.json");
        File fresh = new File(dir(c), "library.new");
        try {
            fresh.delete();
            fetch(BASE + "index.json", fresh);
            if (!fresh.renameTo(kept)) throw new IOException("not kept");
        } catch (IOException e) {
            if (kept.length() == 0) throw e;   // no internet: the list from before
        }
        try {
            JSONArray a = list(c);
            List<Chapter> out = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                Chapter k = new Chapter();
                k.id = a.getJSONObject(i).getInt("id");
                k.title = a.getJSONObject(i).getString("title").trim();
                out.add(k);
            }
            if (out.isEmpty()) throw new IOException("empty");
            return out;
        } catch (JSONException e) { throw new IOException(e); }
    }

    static List<Dhikr> adhkar(Context c, int chapter) throws IOException {
        try {
            JSONArray a = list(c);
            for (int i = 0; i < a.length(); i++) {
                if (a.getJSONObject(i).getInt("id") != chapter) continue;
                JSONArray items = a.getJSONObject(i).getJSONArray("items");
                List<Dhikr> out = new ArrayList<>();
                for (int n = 0; n < items.length(); n++) {
                    JSONObject x = items.getJSONObject(n);
                    Dhikr d = new Dhikr();
                    d.id = x.getInt("id");
                    d.repeat = Math.max(1, x.optInt("repeat", 1));
                    d.text = x.getString("text").trim();
                    d.file = x.optString("file", "");
                    if (d.file.contains("..") || d.file.contains("/")) d.file = "";
                    out.add(d);
                }
                return out;
            }
            throw new IOException("no such chapter");
        } catch (JSONException e) { throw new IOException(e); }
    }

    private static JSONArray list(Context c) throws IOException, JSONException {
        try (InputStream in = new FileInputStream(new File(dir(c), "library.json"))) {
            java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) all.write(b, 0, n);
            return new JSONObject(new String(all.toByteArray(), StandardCharsets.UTF_8)).getJSONObject("adhkar").getJSONArray("chapters");
        }
    }

    static File sound(Context c, Dhikr d) { return new File(dir(c), d.id + ".mp3"); }

    /** true when there is nothing left to fetch for this one */
    static boolean has(Context c, Dhikr d) { return d.file.isEmpty() || sound(c, d).length() > 0; }

    /** the recording of one dhikr, fetched the first time */
    static File get(Context c, Dhikr d) throws IOException {
        File f = sound(c, d);
        if (f.length() == 0) fetch(BASE + "adhkar/" + android.net.Uri.encode(d.file), f);
        return f;
    }

    private static void fetch(String address, File f) throws IOException {
        File d = f.getParentFile();
        if (!d.isDirectory() && !d.mkdirs()) throw new IOException("no room");
        if (d.getUsableSpace() < 200L << 20) throw new IOException("no room");
        File half = new File(f.getPath() + ".part" + Thread.currentThread().getId());
        HttpURLConnection h = (HttpURLConnection) new URL(address).openConnection();
        h.setConnectTimeout(12000);
        h.setReadTimeout(25000);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            long want = h.getContentLengthLong(), got = 0;
            try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(half)) {
                byte[] b = new byte[32768];
                for (int n; (n = in.read(b)) > 0; got += n) {
                    out.write(b, 0, n);
                    if (got > 40L << 20) throw new IOException("too large");
                }
            }
            if (got == 0 || want > 0 && got != want) throw new IOException("cut short");
            if (!half.renameTo(f) && f.length() == 0) throw new IOException("not kept");
        } finally {
            half.delete();
            h.disconnect();
        }
    }
}
