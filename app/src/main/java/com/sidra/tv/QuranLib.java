package com.sidra.tv;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The Quran library: every reciter with the surahs he has, in the same shape as the ibtihalat so one player serves both.
 * The names are in the app; the sound is streamed from where it lives, or downloaded. A surah is kept in the same place
 * as the offline Quran keeps it, so a surah fetched there is already here. Reciters with the whole mushaf are in
 * reciters.json; those with part of it, or with old recordings of their own, are in extra.json.
 */
final class QuranLib {
    private QuranLib() { }

    static final String PREFIX = "q_";

    private static List<Ibtihal.Sheikh> read;

    static synchronized List<Ibtihal.Sheikh> load(Context c) throws IOException {
        if (read != null) return read;
        String[] names = Reciters.surahNames(c);
        boolean ar = L.ar(c);
        List<Ibtihal.Sheikh> first = new ArrayList<>(), out = new ArrayList<>(), after = new ArrayList<>();
        try {
            JSONArray extra = list(c, "quran/extra.json");
            for (int i = 0; i < extra.length(); i++) {
                JSONObject o = extra.getJSONObject(i);
                Ibtihal.Sheikh s = sheikh(o, ar);
                JSONArray have = o.getJSONArray("have");
                for (int k = 0; k < have.length(); k++) surah(c, s, o.getString("server"), have.getInt(k), names, ar);
                s.surahs = have.length();
                JSONArray t = o.optJSONArray("tracks");
                if (t != null) for (int k = 0; k < t.length(); k++) {
                    JSONObject x = t.getJSONObject(k);
                    Ibtihal.Track r = new Ibtihal.Track();
                    r.artist = s; r.sheikh = s.id;
                    r.sheikhName = s.name;
                    r.title = x.getString("t");
                    r.url = x.getString("u");
                    r.bytes = x.optLong("b");
                    r.path = "quranx/" + o.getString("id") + "/" + Integer.toHexString(r.url.hashCode()) + ".mp3";
                    r.section = o.optString("section");
                    s.tracks.add(r);
                }
                (o.optBoolean("first") ? first : after).add(s);
            }
            JSONArray all = list(c, "quran/reciters.json");
            for (int i = 0; i < all.length(); i++) {
                JSONObject o = all.getJSONObject(i);
                Ibtihal.Sheikh s = sheikh(o, ar);
                for (int n = 1; n <= 114; n++) surah(c, s, o.getString("server"), n, names, ar);
                s.surahs = 114;
                out.add(s);
            }
        } catch (JSONException e) { throw new IOException(e); }
        first.addAll(out);
        first.addAll(after);
        pictures(c, first);
        remote(c, first);
        return read = first;
    }

    private static final String PHOTOS = "https://raw.githubusercontent.com/Diagoo1/Sidra-TV/library/sidra/photos/reciters.json";

    private static final String REMOTE = "https://raw.githubusercontent.com/Diagoo1/Sidra-Quran-Library/main/";

    private static File remoteFile(Context c) { return new File(c.getFilesDir(), "quran-remote.json"); }

    /** reciters whose recordings are kept in the Sidra-Quran-Library repository, in groups: their tracks come from its list */
    private static void remote(Context c, List<Ibtihal.Sheikh> all) {
        if (remoteFile(c).length() == 0) return;
        try (InputStream in = new FileInputStream(remoteFile(c))) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) bo.write(b, 0, n);
            JSONArray a = new JSONObject(new String(bo.toByteArray(), StandardCharsets.UTF_8)).getJSONArray("reciters");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                for (Ibtihal.Sheikh s : all) {
                    if (!s.id.equals(PREFIX + o.getString("id"))) continue;
                    s.tracks.clear();
                    JSONArray t = o.getJSONArray("tracks");
                    for (int k = 0; k < t.length(); k++) {
                        JSONObject x = t.getJSONObject(k);
                        String file = x.getString("file");
                        if (file.contains("..")) continue;
                        Ibtihal.Track r = new Ibtihal.Track();
                        r.artist = s; r.sheikh = s.id;
                        r.sheikhName = s.name;
                        r.title = x.getString("title");
                        r.section = x.optString("group");
                        r.bytes = x.optLong("bytes");
                        r.url = REMOTE + android.net.Uri.encode(file, "/");
                        r.path = "quranx/" + file;
                        s.tracks.add(r);
                    }
                }
            }
        } catch (IOException | JSONException ignored) { }
    }

    private static File newest(Context c) { return new File(c.getFilesDir(), "quran-photos.json"); }

    /** asks the library for the newest list of pictures, so one changed there reaches the television. Blocks */
    static synchronized void refreshPictures(Context c) {
        try {
            Ibtihal.fetch(PHOTOS, newest(c), null);
            if (read != null) pictures(c, read);
        } catch (IOException | RuntimeException ignored) { }   // no internet: the list from before
        try {
            Ibtihal.fetch(REMOTE + "index.json", remoteFile(c), null);
            if (read != null) remote(c, read);
        } catch (IOException | RuntimeException ignored) { }
    }

    /** the list in the app, then over it the newest one fetched */
    private static void pictures(Context c, List<Ibtihal.Sheikh> all) {
        java.util.Map<String, String> found = new java.util.HashMap<>();
        try { addPictures(list(c, "quran/photos.json"), found); } catch (IOException | JSONException ignored) { }
        if (newest(c).length() > 0) {
            try (InputStream in = new FileInputStream(newest(c))) { addPictures(reciters(in), found); } catch (IOException | JSONException ignored) { }
        }
        for (Ibtihal.Sheikh s : all) if (found.containsKey(s.id)) s.photo = found.get(s.id);
    }

    private static void addPictures(JSONArray a, java.util.Map<String, String> into) throws JSONException {
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            into.put(PREFIX + o.getString("id"), Ibtihal.versioned(o.getString("photo"), o.optInt("v")));
        }
    }

    private static Ibtihal.Sheikh sheikh(JSONObject o, boolean ar) throws JSONException {
        Ibtihal.Sheikh s = new Ibtihal.Sheikh();
        s.id = PREFIX + o.getString("id");
        s.name = ar ? o.getString("name") : o.optString("en", o.getString("name"));
        s.photo = "";
        s.server = o.optString("server");
        return s;
    }

    private static void surah(Context c, Ibtihal.Sheikh s, String server, int n, String[] names, boolean ar) {
        Ibtihal.Track r = new Ibtihal.Track();
        r.artist = s; r.sheikh = s.id;
        r.sheikhName = s.name;
        r.surah = n;
        String name = n <= names.length ? names[n - 1] : String.valueOf(n);
        r.title = ar ? "سورة " + name : "Surah " + name;
        r.url = Reciters.url(server, n);
        r.path = "surahs/" + Integer.toHexString(server.hashCode()) + "/" + n + ".mp3";
        r.section = "";
        s.tracks.add(r);
    }

    private static JSONArray list(Context c, String asset) throws IOException, JSONException {
        try (InputStream in = c.getAssets().open(asset)) {
            return reciters(in);
        }
    }

    private static JSONArray reciters(InputStream in) throws IOException, JSONException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) all.write(b, 0, n);
        return new JSONObject(new String(all.toByteArray(), StandardCharsets.UTF_8)).getJSONArray("reciters");
    }

    // ---------- the screen saver's reciter: its own choice, so listening to someone else does not move it ----------

    static Ibtihal.Sheikh saver(Context c) {
        try {
            String id = Prefs.get(c, "saver_reciter", ""), server = Prefs.get(c, "reciter_server", "");
            Ibtihal.Sheikh older = null, usual = null;
            for (Ibtihal.Sheikh s : load(c)) {
                if (s.id.equals(id)) return s;
                if (!server.isEmpty() && server.equals(s.server)) older = s;
                if (s.id.equals(PREFIX + "afasy")) usual = s;
            }
            // chosen before this library, or one no longer in it: the Recitation page's reciter, else Al-Afasy
            return older != null ? older : id.isEmpty() && server.isEmpty() ? null : usual;
        } catch (IOException e) {
            return null;
        }
    }

    static void useForSaver(Context c, Ibtihal.Sheikh s) {
        Prefs.put(c, "saver_reciter", s.id);
        Prefs.put(c, "saver_sound", SaverSound.RECITER);
    }

    static String saverName(Context c) {
        Ibtihal.Sheikh s = saver(c);
        return s == null ? "" : s.name;
    }
}
