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
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * A surah as one recording from mp3quran.net, with where each ayah begins in it, as the site publishes that for the
 * same recording. Only the reciters whose surahs it has timed; the others are heard ayah by ayah.
 */
final class SurahStream {
    /** our reciter, the recording's folder, and the site's number for its timing */
    private static final String[][] READS = {
            {"ar.husary", "mahmoud-husary/r1", "118"},
            {"ar.minshawi", "muhammad-minshawi/r1", "112"},
            {"ar.abdulbasitmurattal", "abdulbasit-abdulsamad/r3", "53"},
            {"ar.alafasy", "mishary-alafasy/r1", "123"},
            {"ar.mahermuaiqly", "maher-muaiqly/r1", "102"},
            {"ar.ahmedajamy", "ahmad-ajmi/r1", "5"},
    };

    private SurahStream() { }

    private static String[] read(String edition) {
        for (String[] r : READS) if (r[0].equals(edition)) return r;
        return null;
    }

    static boolean has(String edition) { return read(edition) != null; }

    static String url(String edition, int surah) {
        return String.format(Locale.US, "https://cdn.mp3quran.net/audio/%s/%03d.mp3", read(edition)[1], surah);
    }

    /** where each ayah begins, in milliseconds; kept once read. Never on the main thread */
    static int[] starts(Context c, String edition, int surah, int ayat) throws IOException {
        File file = new File(c.getFilesDir(), "ayat-times/" + edition + "-" + surah + ".json");
        if (file.length() > 0) {
            try (InputStream in = new FileInputStream(file)) { return parse(text(in), ayat); }
            catch (IOException cutShort) { file.delete(); }
        }
        HttpURLConnection h = (HttpURLConnection) new URL("https://www.mp3quran.net/api/v3/ayat_timing?surah=" + surah + "&read=" + read(edition)[2]).openConnection();
        h.setConnectTimeout(12000);
        h.setReadTimeout(20000);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            String body;
            try (InputStream in = h.getInputStream()) { body = text(in); }
            int[] out = parse(body, ayat);
            File dir = file.getParentFile();
            if (dir.isDirectory() || dir.mkdirs()) {
                try (OutputStream o = new FileOutputStream(file)) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
            }
            return out;
        } finally { h.disconnect(); }
    }

    private static String text(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int n; (n = in.read(b)) > 0; ) {
            o.write(b, 0, n);
            if (o.size() > 1_000_000) throw new IOException("too large");
        }
        return new String(o.toByteArray(), StandardCharsets.UTF_8);
    }

    /** every ayah there and in order, or nothing */
    private static int[] parse(String body, int ayat) throws IOException {
        try {
            JSONArray rows = new JSONArray(body);
            Map<Integer, Integer> at = new HashMap<>();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject r = rows.getJSONObject(i);
                at.put(r.getInt("ayah"), r.getInt("start_time"));
            }
            int[] out = new int[ayat];
            for (int i = 0; i < ayat; i++) {
                Integer ms = at.get(i + 1);
                if (ms == null || i > 0 && ms <= out[i - 1]) throw new IOException("order");
                out[i] = ms;
            }
            return out;
        } catch (JSONException e) { throw new IOException(e); }
    }
}
