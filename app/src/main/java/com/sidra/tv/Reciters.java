package com.sidra.tv;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** The reciters (a curated list in the app, their audio streams from mp3quran.net), and the names of the 114 surahs. */
final class Reciters {
    private Reciters() { }

    static final class Reciter { String id, name, server; }

    /** the curated list kept in the app (assets/quran/reciters.json): no call is needed to choose a reciter */
    static List<Reciter> load(Context c) {
        List<Reciter> out = new ArrayList<>();
        try (InputStream in = c.getAssets().open("quran/reciters.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) bo.write(b, 0, n);
            JSONArray a = new JSONObject(bo.toString("UTF-8")).getJSONArray("reciters");
            for (int i = 0; i < a.length(); i++) {
                JSONObject r = a.getJSONObject(i);
                Reciter x = new Reciter();
                x.id = r.getString("id"); x.name = L.ar(c) ? r.getString("name") : r.optString("en", r.getString("name")); x.server = r.getString("server");
                out.add(x);
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** if the saved reciter is no longer in the list, Al-Afasy takes the place */
    static void replaceRemoved(Context c) {
        String saved = Prefs.get(c, "reciter_server", "");
        if (saved.isEmpty()) return;
        List<Reciter> all = load(c);
        for (Reciter r : all) if (r.server.equals(saved)) return;
        for (Reciter r : all) if (r.id.equals("afasy")) {
            Prefs.put(c, "reciter_server", r.server);
            Prefs.put(c, "reciter_name", r.name);
        }
    }

    static final class Station { String name, url; }

    /** the radio stations kept in the app (live streams); a station with an «alt» that is not HLS uses it, as the platform player cannot play HLS */
    static List<Station> stations(Context c) {
        List<Station> out = new ArrayList<>();
        try (InputStream in = c.getAssets().open("quran/stations.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) bo.write(b, 0, n);
            JSONArray a = new JSONObject(bo.toString("UTF-8")).getJSONArray("stations");
            for (int i = 0; i < a.length(); i++) {
                JSONObject s = a.getJSONObject(i);
                Station x = new Station();
                x.name = L.ar(c) ? s.getString("name") : s.optString("en", s.getString("name"));
                String u = s.getString("url");
                if (u.contains(".m3u8") && !s.optString("alt").isEmpty()) u = s.getString("alt");
                if (u.contains(".m3u8")) continue;
                x.url = u;
                out.add(x);
            }
        } catch (Exception ignored) { }
        return out;
    }

    static String[] surahNames(Context c) {
        try (InputStream in = c.getAssets().open(L.ar(c) ? "suwar_ar.json" : "suwar_en.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            for (int r; (r = in.read(b)) > 0; ) bo.write(b, 0, r);
            JSONArray a = new JSONArray(bo.toString("UTF-8"));
            String[] n = new String[a.length()];
            for (int i = 0; i < n.length; i++) n[i] = a.getString(i);
            return n;
        } catch (Exception e) { return new String[0]; }
    }

    static String url(String server, int surah) { return server + String.format(java.util.Locale.US, "%03d.mp3", surah); }
}
