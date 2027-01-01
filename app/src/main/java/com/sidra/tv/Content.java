package com.sidra.tv;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** The verses and the adhkar, read from the app's own files; call off the main thread. */
final class Content {
    private Content() { }

    static final class Verse { String text, surah, key; int ayah; boolean khatt; }
    static final class Dhikr { String text, source, when; int count; boolean quran; }

    private static android.graphics.Typeface ornaments;

    /**
     * A dhikr from the Quran with each ayah's number inside its ornament, as in the Mushaf: the digits alone are set in
     * the Mushaf's Hafs font, which draws the ornament around them.
     */
    static synchronized CharSequence numbered(Context c, String text, boolean quran) {
        if (!quran) return text;
        if (ornaments == null) ornaments = android.graphics.Typeface.createFromAsset(c.getAssets(), "mushaf-fine/MushafHafs.ttf");
        text = MushafFine.signs(text, ornaments);
        android.text.SpannableString s = new android.text.SpannableString(text);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[\u0660-\u0669]+").matcher(text);
        while (m.find()) s.setSpan(new FontSpan(ornaments), m.start(), m.end(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private static JSONArray read(Context c, String name) throws IOException, org.json.JSONException {
        try (InputStream in = c.getAssets().open(name)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return new JSONArray(o.toString("UTF-8"));
        }
    }

    static Verse[] verses(Context c) { return verses(c, "verses.json"); }

    static Verse[] verses(Context c, String file) {
        try {
            JSONArray a = read(c, file);
            Verse[] out = new Verse[a.length()];
            for (int i = 0; i < out.length; i++) {
                JSONObject o = a.getJSONObject(i);
                Verse v = new Verse();
                v.text = o.getString("t"); v.surah = plain(o.getString("s")); v.ayah = o.getInt("a"); v.key = o.optString("r");
                out[i] = v;
            }
            return out;
        } catch (IOException | org.json.JSONException e) { return new Verse[0]; }
    }

    /** a surah's name without its vowel marks: the names carry marks of the Quran's script that the interface font cannot draw */
    private static String plain(String name) {
        return java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFC).replaceAll("[\u064B-\u065F\u0670\u06D6-\u06ED]", "");
    }

    static Dhikr[] adhkar(Context c) {
        try {
            JSONArray a = read(c, "adhkar.json");
            Dhikr[] out = new Dhikr[a.length()];
            for (int i = 0; i < out.length; i++) {
                JSONObject o = a.getJSONObject(i);
                Dhikr d = new Dhikr();
                d.text = o.optString("uthmani", o.getString("text"));
                if (d.text.isEmpty()) d.text = o.getString("text");
                d.quran = !o.optString("quran").isEmpty();
                // the Quran font draws an ayah's digits inside its ornament by itself; the sign before them made a
                // second, empty ornament with the number beside it
                if (d.quran) d.text = d.text.replace("\u06dd", ""); d.source = o.optString("source"); d.when = o.optString("when", "both"); d.count = o.optInt("count", 1);
                out[i] = d;
            }
            return out;
        } catch (IOException | org.json.JSONException e) { return new Dhikr[0]; }
    }
}
