package com.sidra.tv;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** The weather from Open-Meteo, kept in the preferences; fetched off the main thread at most every 30 minutes. */
final class Weather {
    private Weather() { }

    static final class Now { int temp, hi, lo; int code; long at; boolean night; Day[] week = new Day[0]; }
    /** one day of the week ahead; rain is the chance of it, 0..100 */
    static final class Day { String date; int code, hi, lo, rain; }

    /** the person's choices in settings */
    static boolean pictures(Context c) { return !"0".equals(Prefs.get(c, "wx_icons", "1")); }
    static boolean motion(Context c) { return !"0".equals(Prefs.get(c, "wx_motion", "1")); }
    /** what the third card shows: "adhkar", "weather" or "both" taking turns */
    static String thirdCard(Context c) { return Prefs.get(c, "card3", "adhkar"); }

    static Now cached(Context c) {
        String s = Prefs.get(c, "weather", "");
        if (s.isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(s);
            Now n = new Now();
            if (!Place.city(c).id.equals(o.optString("city", "makkah"))) return null;   // it was for another city
            n.temp = o.getInt("t"); n.hi = o.getInt("h"); n.lo = o.getInt("l"); n.code = o.getInt("c"); n.at = o.getLong("at");
            n.night = o.optInt("day", 1) == 0;
            org.json.JSONArray w = o.optJSONArray("week");
            if (w != null) {
                n.week = new Day[w.length()];
                for (int i = 0; i < w.length(); i++) {
                    JSONObject d = w.getJSONObject(i);
                    Day x = new Day();
                    x.date = d.getString("d"); x.code = d.getInt("c"); x.hi = d.getInt("h"); x.lo = d.getInt("l"); x.rain = d.optInt("r", 0);
                    n.week[i] = x;
                }
            }
            return n;
        } catch (org.json.JSONException e) { return null; }
    }

    /** call off the main thread: returns the cache when it is fresh, else asks and stores */
    static Now get(Context c) {
        Now n = cached(c);
        if (n != null && n.week.length > 0 && System.currentTimeMillis() - n.at < 30 * 60_000L) return n;
        try {
            URL u = new URL("https://api.open-meteo.com/v1/forecast?latitude=" + Place.city(c).lat + "&longitude=" + Place.city(c).lng
                + "&current=temperature_2m,weather_code,is_day&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=7");
            HttpURLConnection h = (HttpURLConnection) u.openConnection();
            h.setConnectTimeout(6000);
            h.setReadTimeout(6000);
            try (InputStream in = h.getInputStream()) {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                byte[] b = new byte[4096];
                for (int r; (r = in.read(b)) > 0; ) o.write(b, 0, r);
                JSONObject j = new JSONObject(o.toString("UTF-8"));
                JSONObject cur = j.getJSONObject("current"), daily = j.getJSONObject("daily");
                JSONObject store = new JSONObject();
                store.put("t", (int) Math.round(cur.getDouble("temperature_2m")));
                store.put("c", cur.getInt("weather_code"));
                store.put("h", (int) Math.round(daily.getJSONArray("temperature_2m_max").getDouble(0)));
                store.put("l", (int) Math.round(daily.getJSONArray("temperature_2m_min").getDouble(0)));
                store.put("day", cur.optInt("is_day", 1));
                org.json.JSONArray week = new org.json.JSONArray(), dates = daily.getJSONArray("time"), codes = daily.getJSONArray("weather_code"),
                    hi = daily.getJSONArray("temperature_2m_max"), lo = daily.getJSONArray("temperature_2m_min"), rain = daily.optJSONArray("precipitation_probability_max");
                for (int i = 0; i < dates.length(); i++) {
                    JSONObject d = new JSONObject();
                    d.put("d", dates.getString(i));
                    d.put("c", codes.optInt(i, 0));
                    d.put("h", (int) Math.round(hi.optDouble(i, 0)));
                    d.put("l", (int) Math.round(lo.optDouble(i, 0)));
                    d.put("r", rain == null ? 0 : rain.optInt(i, 0));
                    week.put(d);
                }
                store.put("week", week);
                store.put("at", System.currentTimeMillis());
                store.put("city", Place.city(c).id);
                Prefs.put(c, "weather", store.toString());
                return cached(c);
            } finally { h.disconnect(); }
        } catch (Exception e) {
            return n;   // offline: the last one we had, if any
        }
    }

    /** the sentence for the home: «سماء صافية غالباً في مكة المكرمة» */
    static String sky(Context c, int code) {
        if (!L.ar(c)) return describe(c, code);
        if (code == 0) return "سماء صافية";
        if (code == 1) return "سماء صافية غالباً";
        if (code == 2) return "غائم جزئياً";
        if (code == 3) return "سماء غائمة";
        if (code == 45 || code == 48) return "ضباب";
        if (code >= 51 && code <= 57) return "رذاذ";
        if (code >= 61 && code <= 67) return "أمطار";
        if (code >= 71 && code <= 77) return "ثلوج";
        if (code >= 80 && code <= 82) return "زخات مطر";
        if (code >= 95) return "عاصفة رعدية";
        return "طقس";
    }

    static String describe(Context c, int code) {
        boolean ar = L.ar(c);
        if (code == 0) return ar ? "صافي" : "Clear";
        if (code == 1) return ar ? "صافي غالباً" : "Mostly clear";
        if (code == 2) return ar ? "غائم جزئياً" : "Partly cloudy";
        if (code == 3) return ar ? "غائم" : "Cloudy";
        if (code == 45 || code == 48) return ar ? "ضباب" : "Fog";
        if (code >= 51 && code <= 57) return ar ? "رذاذ" : "Drizzle";
        if (code >= 61 && code <= 67) return ar ? "مطر" : "Rain";
        if (code >= 71 && code <= 77) return ar ? "ثلج" : "Snow";
        if (code >= 80 && code <= 82) return ar ? "زخات مطر" : "Showers";
        if (code >= 95) return ar ? "عاصفة رعدية" : "Thunderstorm";
        return ar ? "طقس" : "Weather";
    }
}
