package com.sidra.tv;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Configuration model & persistence for SIDRA Floating Cards on TV.
 *
 * Stored in "sidra_device" SharedPreferences so Backup.java backs up and restores
 * Floating Cards atomically alongside all other TV settings.
 *
 * Disabled by default; first enable creates 1 card (next_prayer); hard cap of 3 concurrent cards.
 */
final class FloatingCardsConfig {
    static final int MAX_CARDS = 3;
    private static final String PREF_FILE = "sidra_device";
    private static final String KEY_JSON = "floating_cards_v1";

    static final String TYPE_NEXT_PRAYER   = "next_prayer";
    static final String TYPE_PRAYER_TIMES  = "prayer_times";
    static final String TYPE_CLOCK_DATE    = "clock_date";
    static final String TYPE_ADHKAR_VERSE  = "adhkar_verse";
    static final String TYPE_WEATHER       = "weather";
    static final String TYPE_DEVICE_STATUS = "device_status";
    static final String TYPE_CUSTOM_TEXT   = "custom_text";
    static final String TYPE_COMPOSITE     = "composite";

    static final String SCHED_ALWAYS        = "always";
    static final String SCHED_BEFORE_PRAYER = "before_prayer";
    static final String SCHED_PERIODIC      = "periodic";
    static final String SCHED_SCHEDULED     = "scheduled";
    static final String SCHED_ON_DEMAND     = "on_demand";

    static final String RULE_ALL     = "all";
    static final String RULE_EXCLUDE = "exclude";
    static final String RULE_ONLY    = "only";

    static final List<String> VALID_TYPES = Arrays.asList(
        TYPE_NEXT_PRAYER, TYPE_PRAYER_TIMES, TYPE_CLOCK_DATE, TYPE_ADHKAR_VERSE,
        TYPE_WEATHER, TYPE_DEVICE_STATUS, TYPE_CUSTOM_TEXT, TYPE_COMPOSITE
    );
    static final List<String> VALID_SCHEDS = Arrays.asList(
        SCHED_ALWAYS, SCHED_BEFORE_PRAYER, SCHED_PERIODIC, SCHED_SCHEDULED, SCHED_ON_DEMAND
    );

    static final class CardSpec {
        String id = "fc_1";
        boolean enabled = true;
        String type = TYPE_NEXT_PRAYER;
        int xPct = 100;            // 0..100 horizontal anchor %
        int yPct = 0;             // 0..100 vertical anchor %
        float scale = 0.75f;      // 0.55..1.60 (compact default so it never blocks movies)
        int opacity = 82;         // 5..100
        int backing = -1;         // -1 follows glass style, 0..100 flat background opacity
        float fontScale = 0.90f;  // 0.70..1.50
        int textPct = 100;         // 50..200: the words and figures alone, on top of the card size
        int framePct = 0;          // 0: the card grows with its text. Else its size is fixed, as it was with the text at this percent
        float textBase = 1f;       // the card size when it was fixed: later card sizes leave the text alone
        int gapPct = 0;            // -25..40: lines closer or farther, in percent of the text height
        int textColor = 0xFFF5F1E8;
        int accentColor = 0xFFD9B25F;
        int bgColor = 0xFF0A1C22;
        String bgStyle = "glass"; // glass | solid | minimal
        int paddingDp = 10;       // 6..28
        int cornerDp = 16;        // 8..28
        String customTitle = "";
        String customBody = "";
        List<String> elements = new ArrayList<>(Arrays.asList(TYPE_CLOCK_DATE, TYPE_NEXT_PRAYER, TYPE_WEATHER));
        String scheduleMode = SCHED_ALWAYS;
        int beforePrayerMin = 15;  // 5..60
        int periodicEveryMin = 30; // 5..120
        int periodicShowSec = 20;  // 5..120
        int schedStartMin = 1080;  // 18:00 (0..1439)
        int schedEndMin = 1380;    // 23:00 (0..1439)
        int onDemandSec = 25;      // 5..180

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("enabled", enabled);
            o.put("type", type);
            o.put("position_v2", true);
            o.put("x_pct", xPct);
            o.put("y_pct", yPct);
            o.put("scale", Math.round(scale * 100f) / 100.0);
            o.put("opacity", opacity);
            o.put("backing_pct", backing);
            o.put("font_scale", Math.round(fontScale * 100f) / 100.0);
            o.put("text_pct", textPct);
            o.put("frame_pct", framePct);
            o.put("text_base", Math.round(textBase * 100f) / 100.0);
            o.put("line_gap_pct", gapPct);
            o.put("text_color", String.format("#%06X", textColor & 0xFFFFFF));
            o.put("accent_color", String.format("#%06X", accentColor & 0xFFFFFF));
            o.put("bg_color", String.format("#%06X", bgColor & 0xFFFFFF));
            o.put("bg_style", bgStyle);
            o.put("padding_dp", paddingDp);
            o.put("corner_dp", cornerDp);
            o.put("custom_title", customTitle);
            o.put("custom_body", customBody);
            JSONArray els = new JSONArray();
            for (String e : elements) els.put(e);
            o.put("elements", els);
            o.put("schedule_mode", scheduleMode);
            o.put("before_prayer_min", beforePrayerMin);
            o.put("periodic_every_min", periodicEveryMin);
            o.put("periodic_show_sec", periodicShowSec);
            o.put("sched_start_min", schedStartMin);
            o.put("sched_end_min", schedEndMin);
            o.put("on_demand_sec", onDemandSec);
            return o;
        }

        static CardSpec fromJson(JSONObject o, int idx) {
            CardSpec s = new CardSpec();
            if (o == null) return s;
            String rawId = o.optString("id", "fc_" + (idx + 1)).trim();
            s.id = rawId.isEmpty() ? ("fc_" + (idx + 1)) : rawId.substring(0, Math.min(24, rawId.length()));
            s.enabled = o.optBoolean("enabled", true);
            String t = o.optString("type", TYPE_NEXT_PRAYER);
            s.type = VALID_TYPES.contains(t) ? t : TYPE_NEXT_PRAYER;
            s.xPct = clampInt(o.optInt("x_pct", 100), 0, 100);
            s.yPct = clampInt(o.optInt("y_pct", 0), 0, 100);
            // Old TV presets applied only to the first card. Keep arbitrary mobile positions.
            if (idx == 0 && !o.has("position_v2")) {
                if (s.xPct == 82 && s.yPct == 8) {
                    s.xPct = 100;
                    s.yPct = 0;
                } else if ((s.yPct == 6 || s.yPct == 86)
                        && (s.xPct == 6 || s.xPct == 50 || s.xPct == 88)) {
                    s.xPct = s.xPct == 6 ? 0 : s.xPct == 88 ? 100 : 50;
                    s.yPct = s.yPct == 6 ? 0 : 100;
                }
            }
            s.scale = clampFloat((float) o.optDouble("scale", 0.75), 0.55f, 1.60f);
            s.opacity = clampInt(o.optInt("opacity", 82), 5, 100);
            s.backing = clampInt(o.optInt("backing_pct", -1), -1, 100);
            s.fontScale = clampFloat((float) o.optDouble("font_scale", 0.90), 0.70f, 1.50f);
            s.textPct = clampInt(o.optInt("text_pct", 100), 50, 200);
            s.framePct = o.optInt("frame_pct", 0) <= 0 ? 0 : clampInt(o.optInt("frame_pct"), 50, 200);
            s.textBase = clampFloat((float) o.optDouble("text_base", 1), 0.55f, 1.60f);
            s.gapPct = clampInt(o.optInt("line_gap_pct", 0), -25, 40);
            s.textColor = parseHexColor(o.optString("text_color", "#F5F1E8"), 0xFFF5F1E8);
            s.accentColor = parseHexColor(o.optString("accent_color", "#D9B25F"), 0xFFD9B25F);
            s.bgColor = parseHexColor(o.optString("bg_color", "#0A1C22"), 0xFF0A1C22);
            String bs = o.optString("bg_style", "glass");
            s.bgStyle = (bs.equals("solid") || bs.equals("minimal")) ? bs : "glass";
            s.paddingDp = clampInt(o.optInt("padding_dp", 14), 8, 28);
            s.cornerDp = clampInt(o.optInt("corner_dp", 18), 8, 28);
            s.customTitle = clampStr(o.optString("custom_title", ""), 60);
            s.customBody = clampStr(o.optString("custom_body", ""), 220);
            JSONArray els = o.optJSONArray("elements");
            if (els != null && els.length() > 0) {
                s.elements.clear();
                for (int i = 0; i < Math.min(els.length(), 6); i++) {
                    String el = els.optString(i, "");
                    if (VALID_TYPES.contains(el) && !TYPE_COMPOSITE.equals(el) && !s.elements.contains(el)) {
                        s.elements.add(el);
                    }
                }
                if (s.elements.isEmpty()) s.elements.add(TYPE_NEXT_PRAYER);
            }
            String sm = o.optString("schedule_mode", SCHED_ALWAYS);
            s.scheduleMode = VALID_SCHEDS.contains(sm) ? sm : SCHED_ALWAYS;
            s.beforePrayerMin = clampInt(o.optInt("before_prayer_min", 15), 5, 60);
            s.periodicEveryMin = clampInt(o.optInt("periodic_every_min", 30), 5, 120);
            s.periodicShowSec = clampInt(o.optInt("periodic_show_sec", 20), 5, 120);
            s.schedStartMin = clampInt(o.optInt("sched_start_min", 1080), 0, 1439);
            s.schedEndMin = clampInt(o.optInt("sched_end_min", 1380), 0, 1439);
            s.onDemandSec = clampInt(o.optInt("on_demand_sec", 25), 5, 180);
            return s;
        }
    }

    boolean enabled = false;           // OFF by default!
    boolean oledShift = true;          // Subtle ±5dp pixel drift for OLED safety
    int oledHideEveryMin = 0;          // 0 = off, else hide 25s every N minutes (5..60)
    int oledDimPct = 100;              // 30..100 brightness multiplier
    String appRuleMode = RULE_ALL;     // all | exclude | only
    List<String> appRulePackages = new ArrayList<>();
    List<CardSpec> cards = new ArrayList<>();

    static FloatingCardsConfig defaults() {
        return new FloatingCardsConfig();
    }

    static CardSpec defaultFirstCard() {
        CardSpec c = new CardSpec();
        c.id = "fc_1";
        c.enabled = true;
        c.type = TYPE_NEXT_PRAYER;
        c.scale = 1.0f;
        c.opacity = 88;
        c.scheduleMode = SCHED_ALWAYS;
        return c;
    }

    static FloatingCardsConfig load(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_JSON, "");
        if (raw == null || raw.isEmpty()) return defaults();
        try {
            return fromJson(new JSONObject(raw));
        } catch (Exception ignored) {
            return defaults();
        }
    }

    static void save(Context ctx, FloatingCardsConfig cfg) {
        if (cfg == null) cfg = defaults();
        // Guarantee 1 default card on first enable if empty
        if (cfg.enabled && cfg.cards.isEmpty()) {
            cfg.cards.add(defaultFirstCard());
        }
        // Enforce MAX_CARDS hard cap
        while (cfg.cards.size() > MAX_CARDS) {
            cfg.cards.remove(cfg.cards.size() - 1);
        }
        try {
            ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_JSON, cfg.toJson().toString())
                .apply();
        } catch (Exception ignored) {}
    }

    JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("enabled", enabled);
        o.put("max_cards", MAX_CARDS);
        o.put("oled_shift", oledShift);
        o.put("oled_hide_every_min", oledHideEveryMin);
        o.put("oled_dim_pct", oledDimPct);
        o.put("app_rule_mode", appRuleMode);
        JSONArray pkgs = new JSONArray();
        for (String p : appRulePackages) pkgs.put(p);
        o.put("app_rule_packages", pkgs);
        JSONArray arr = new JSONArray();
        for (int i = 0; i < Math.min(cards.size(), MAX_CARDS); i++) {
            arr.put(cards.get(i).toJson());
        }
        o.put("cards", arr);
        return o;
    }

    static FloatingCardsConfig fromJson(JSONObject o) {
        FloatingCardsConfig cfg = new FloatingCardsConfig();
        if (o == null) return cfg;
        cfg.enabled = o.optBoolean("enabled", false);
        cfg.oledShift = o.optBoolean("oled_shift", true);
        int hideM = o.optInt("oled_hide_every_min", 0);
        cfg.oledHideEveryMin = hideM <= 0 ? 0 : clampInt(hideM, 5, 60);
        cfg.oledDimPct = clampInt(o.optInt("oled_dim_pct", 100), 30, 100);
        String rm = o.optString("app_rule_mode", RULE_ALL);
        cfg.appRuleMode = (rm.equals(RULE_EXCLUDE) || rm.equals(RULE_ONLY)) ? rm : RULE_ALL;
        JSONArray pkgs = o.optJSONArray("app_rule_packages");
        if (pkgs != null) {
            for (int i = 0; i < Math.min(pkgs.length(), 40); i++) {
                String p = pkgs.optString(i, "").trim();
                if (!p.isEmpty() && p.matches("[a-zA-Z0-9._]+") && !cfg.appRulePackages.contains(p)) {
                    cfg.appRulePackages.add(p);
                }
            }
        }
        JSONArray arr = o.optJSONArray("cards");
        if (arr != null) {
            for (int i = 0; i < Math.min(arr.length(), MAX_CARDS); i++) {
                JSONObject co = arr.optJSONObject(i);
                if (co != null) cfg.cards.add(CardSpec.fromJson(co, i));
            }
        }
        if (cfg.enabled && cfg.cards.isEmpty()) {
            cfg.cards.add(defaultFirstCard());
        }
        return cfg;
    }

    static boolean canDrawOverlays(Context ctx) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(ctx);
    }

    static boolean hasUsageStatsPermission(Context ctx) {
        try {
            AppOpsManager ops = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            int mode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName())
                : ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static int clampInt(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    static float clampFloat(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    static String clampStr(String s, int max) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    static int parseHexColor(String s, int def) {
        if (s == null) return def;
        String t = s.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (t.length() == 6) {
            try { return 0xFF000000 | Integer.parseInt(t, 16); } catch (Exception ignored) {}
        } else if (t.length() == 8) {
            try { return (int) Long.parseLong(t, 16); } catch (Exception ignored) {}
        }
        return def;
    }
}
