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
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * The two short tafsirs and the meanings of the difficult words (As-Siraj), from QuranEnc.com. Nothing of them is inside the app: a surah is fetched the first time it is
 * asked for and kept on the television. Their terms: not a letter changed, publisher, source and version number shown,
 * and new versions followed, which is why a kept surah is checked again after a week.
 */
final class Tafsir {
    private Tafsir() { }

    static final String[] KEYS = {"arabic_moyassar", "arabic_mokhtasar", "arabic_seraj"};
    /** the last of them: word by word, and silent on an ayah with nothing difficult in it */
    static final int WORDS = 2;
    static final String[] NAMES = {"التفسير الميسر", "المختصر في التفسير", "معاني الكلمات"};
    static final String[] PUBLISHERS = {"مجمع الملك فهد لطباعة المصحف الشريف", "مركز تفسير للدراسات القرآنية", "السراج في بيان غريب القرآن، د. محمد الخضيري"};
    private static final String API = "https://quranenc.com/api/v1/";
    private static final long WEEK = 7L * 24 * 60 * 60 * 1000;

    static final class Sura {
        String version = "";
        String[] ayat;   // by ayah number, from 1
    }

    /** reads the kept copy, or fetches it; never on the main thread */
    static Sura load(Context c, int which, int surah) throws IOException {
        File dir = new File(c.getFilesDir(), "tafsir/" + KEYS[which]);
        File file = new File(dir, surah + ".json");
        Sura kept = null;
        if (file.length() > 0) {
            try { kept = parse(read(new FileInputStream(file))); } catch (IOException | JSONException ignored) { }
        }
        if (kept != null && System.currentTimeMillis() - file.lastModified() < WEEK) return kept;
        try {
            String version = new JSONObject(get(API + "translations/updates?key=" + KEYS[which])).getString("version");
            if (kept != null && version.equals(kept.version)) {
                file.setLastModified(System.currentTimeMillis());
                return kept;
            }
            JSONObject all = new JSONObject(get(API + "translation/sura/" + KEYS[which] + "/" + surah));
            all.put("version", version);
            Sura fresh = parse(all.toString());
            if (dir.isDirectory() || dir.mkdirs()) {
                File half = new File(dir, surah + ".part");
                try (FileOutputStream out = new FileOutputStream(half)) { out.write(all.toString().getBytes(StandardCharsets.UTF_8)); }
                if (!half.renameTo(file)) half.delete();
            }
            return fresh;
        } catch (IOException | JSONException e) {
            if (kept != null) return kept;
            throw new IOException(e);
        }
    }

    private static Sura parse(String text) throws JSONException {
        JSONObject o = new JSONObject(text);
        JSONArray list = o.getJSONArray("result");
        Sura s = new Sura();
        s.version = o.optString("version");
        s.ayat = new String[list.length() + 1];
        for (int i = 0; i < list.length(); i++) {
            JSONObject a = list.getJSONObject(i);
            int n = a.getInt("aya");
            if (n < 1 || n >= s.ayat.length) continue;
            String notes = a.isNull("footnotes") ? "" : a.optString("footnotes");
            s.ayat[n] = a.getString("translation") + (notes.isEmpty() ? "" : "\n\n" + notes);
        }
        return s;
    }

    private static String get(String address) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(address).openConnection();
        h.setConnectTimeout(12000);
        h.setReadTimeout(20000);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            return read(h.getInputStream());
        } finally {
            h.disconnect();
        }
    }

    private static String read(InputStream stream) throws IOException {
        try (InputStream in = stream) {
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) {
                all.write(b, 0, n);
                if (all.size() > 4_000_000) throw new IOException("too large");
            }
            return new String(all.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
