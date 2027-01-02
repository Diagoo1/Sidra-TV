package com.sidra.tv;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.StatFs;
import java.io.File;
import java.util.*;
import org.json.*;

/**
 * Unified, validated, side-effect-accurate TV control API for Sidra Mobile.
 * Respects guest mode, PIN/layout gates, profile vs device scope, and TV side effects.
 */
final class PhoneControl {
    private PhoneControl() {}

    static JSONObject handle(Context c, String domain, JSONObject post) throws Exception {
        if (domain == null) domain = "";
        boolean write = post != null && post.length() > 0;
        if (write && Scenes.guests(c)) return new JSONObject().put("ok", false).put("locked", true).put("reason", "guests");
        if (domain.startsWith("extra:")) return PhoneExtra.handle(c, domain.substring(6), write ? post : null);
        switch (domain) {
            case "home": return home(c, post);
            case "scenes": return scenes(c, post);
            case "quran": return quran(c, post);
            case "prayer": return prayer(c, post);
            case "device": return device(c, post);
            case "floating": return floating(c, post);
            default: return new JSONObject().put("ok", false).put("error", "unknown_domain");
        }
    }

    private static boolean mayWriteSettings(Context c) {
        return !Scenes.guests(c) && (PhoneService.layoutOpen(c) || !Guard.hasPin(c) || Guard.settingsOpen(c, Prefs.profile(c)));
    }

    private static JSONObject home(Context c, JSONObject post) throws Exception {
        if (post != null) {
            if (!mayWriteSettings(c)) return new JSONObject().put("ok", false).put("locked", true);
            boolean bumped = false;
            if (post.has("name_ar")) { Prefs.put(c, "name_ar", clampStr(post.optString("name_ar"), 32)); bumped = true; }
            if (post.has("name_en")) { Prefs.put(c, "name_en", clampStr(post.optString("name_en"), 32)); bumped = true; }
            if (post.has("tv_name")) { Prefs.put(c, "tv_name", clampStr(post.optString("tv_name"), 36)); bumped = true; }
            if (post.has("pure_after")) {
                int v = post.optInt("pure_after", 0);
                if (v >= 0 && v <= 10) Prefs.put(c, "pure_after", String.valueOf(v));
            }
            if (post.has("pure_keep")) Prefs.put(c, "pure_keep", post.optBoolean("pure_keep") ? "1" : "0");
            if (post.has("welcome_on")) Prefs.put(c, "welcome_on", post.optBoolean("welcome_on") ? "1" : "0");
            if (post.has("welcome_secs")) {
                String s = post.optString("welcome_secs", "3");
                if (s.matches("2|3|5")) Prefs.put(c, "welcome_secs", s);
            }
            if (post.has("smart_on")) { Prefs.put(c, "smart_on", post.optBoolean("smart_on") ? "1" : "0"); bumped = true; }
            if (post.has("cards_order")) {
                String v = post.optString("cards_order", "0");
                if (v.matches("[0-3]")) { Prefs.put(c, "cards_order", v); bumped = true; }
            }
            if (post.has("card3")) {
                String v = post.optString("card3", "adhkar");
                if (v.matches("adhkar|weather|both")) { Prefs.put(c, "card3", v); bumped = true; }
            }
            for (String k : new String[]{"smart_verse","smart_adhkar","smart_hadith","smart_prayer","smart_weather"}) {
                if (post.has(k)) { Prefs.put(c, k, post.optBoolean(k) ? "1" : "0"); bumped = true; }
            }
            if (post.has("smart_every")) {
                String v = post.optString("smart_every", "30");
                if (v.matches("15|30|60|120|300")) { Prefs.put(c, "smart_every", v); bumped = true; }
            }
            if (post.has("depth_cards")) {
                String v = post.optString("depth_cards", "prayer,verse");
                if (v.matches("none|prayer|verse|prayer,verse|prayer,verse,adhkar")) { Prefs.put(c, "depth_cards", v); bumped = true; }
            }
            if (post.has("columns")) {
                String v = post.optString("columns", "0");
                if (v.matches("0|[4-8]")) { Prefs.put(c, "columns", v); bumped = true; }
            }
            if (post.has("fav")) {
                Prefs.put(c, "fav", clampStr(post.optString("fav"), 4000));
                bumped = true;
            }
            if (post.optBoolean("clear_recent")) {
                Prefs.put(c, "recent", "");
                bumped = true;
            }
            if (post.has("app_meta")) {
                JSONObject am = post.optJSONObject("app_meta");
                if (am != null) {
                    String pkg = am.optString("pkg", "").trim();
                    if (!pkg.isEmpty() && pkg.matches("[a-zA-Z0-9._]+")) {
                        if (am.optBoolean("reset")) {
                            Prefs.put(c, "appname_" + pkg, "");
                            Prefs.put(c, "appicon_" + pkg, "");
                        } else {
                            if (am.has("name")) Prefs.put(c, "appname_" + pkg, clampStr(am.optString("name"), 24));
                            if (am.has("icon_only")) Prefs.put(c, "appicon_" + pkg, am.optBoolean("icon_only") ? "1" : "");
                        }
                        AppIcons.drop(pkg);
                        bumped = true;
                    }
                }
            }
            if (bumped) Prefs.bump(c);
        }
        JSONObject out = new JSONObject().put("ok", true).put("writable", mayWriteSettings(c));
        out.put("name_ar", Prefs.get(c, "name_ar", ""))
           .put("name_en", Prefs.get(c, "name_en", ""))
           .put("tv_name", Prefs.get(c, "tv_name", ""))
           .put("pure_after", Prefs.number(c, "pure_after", 0, 0, 10))
           .put("pure_keep", Prefs.get(c, "pure_keep", "1").equals("1"))
           .put("welcome_on", Prefs.get(c, "welcome_on", "1").equals("1"))
           .put("welcome_secs", Prefs.get(c, "welcome_secs", "3"))
           .put("smart_on", Prefs.get(c, "smart_on", "0").equals("1"))
           .put("cards_order", Prefs.get(c, "cards_order", "0"))
           .put("card3", Prefs.get(c, "card3", "adhkar"))
           .put("smart_every", Prefs.get(c, "smart_every", "30"))
           .put("depth_cards", Prefs.get(c, "depth_cards", "prayer,verse"))
           .put("columns", Prefs.get(c, "columns", "0"))
           .put("fav", Prefs.get(c, "fav", ""));
        for (String k : new String[]{"smart_verse","smart_adhkar","smart_hadith","smart_prayer","smart_weather"}) {
            out.put(k, Prefs.get(c, k, "1").equals("1"));
        }
        return out;
    }

    private static JSONObject scenes(Context c, JSONObject post) throws Exception {
        if (post != null) {
            if (!mayWriteSettings(c)) return new JSONObject().put("ok", false).put("locked", true);
            boolean atmoChanged = false, bumped = false;
            if (post.has("cinema")) Scenes.setCinema(c, post.optBoolean("cinema"));
            if (post.has("hush")) {
                int h = post.optInt("hush", 0);
                if (h == 0 || h == 1 || h == 2) Scenes.setHush(c, h);
            }
            if (post.has("scene_sound")) {
                String v = post.optString("scene_sound", "scene");
                if (v.matches("scene|mix|radio|reciter|nature|off")) { Prefs.put(c, "scene_sound", v); bumped = true; }
            }
            if (post.has("atmo")) { Prefs.put(c, "atmo", post.optBoolean("atmo") ? "1" : "0"); atmoChanged = true; }
            if (post.has("atmo_now")) {
                String v = post.optString("atmo_now", "");
                if (v.matches("|dawn|day|sunset|night|friday|ramadan|eid|hajj|mine")) {
                    Prefs.put(c, "atmo_now", v);
                    if (!v.isEmpty()) Prefs.put(c, "atmo", "1");
                    atmoChanged = true;
                }
            }
            for (String k : new String[]{"atmo_glass","atmo_dim","atmo_accent","atmo_weather","atmo_sound"}) {
                if (post.has(k)) { Prefs.put(c, k, post.optBoolean(k) ? "1" : "0"); atmoChanged = true; }
            }
            if (post.has("atmo_mine_time")) {
                String v = post.optString("atmo_mine_time", "");
                if (v.matches("|5-8|12-15|17-20|20-23|22-6")) { Prefs.put(c, "atmo_mine_time", v); atmoChanged = true; }
            }
            if (post.optBoolean("atmo_reset")) {
                for (String k : new String[]{"atmo","atmo_glass","atmo_dim","atmo_accent","atmo_weather","atmo_sound","bg_time"}) Prefs.put(c, k, "0");
                Prefs.put(c, "atmo_now", "");
                Prefs.put(c, "atmo_mine_time", "");
                atmoChanged = true;
            }
            if (post.has("saver_after")) {
                String v = post.optString("saver_after", "15");
                if (v.matches("0|5|10|15|30")) { Prefs.put(c, "saver_after", v); SystemSaver.timeChanged(c); }
            }
            if (post.has("saver_run")) {
                String v = post.optString("saver_run", "30");
                if (v.matches("0|5|15|30|60|120")) { Prefs.put(c, "saver_run", v); SystemSaver.timeChanged(c); }
            }
            if (post.has("sleep_min")) {
                String v = post.optString("sleep_min", "30");
                if (v.matches("15|30|60|120")) Prefs.put(c, "sleep_min", v);
            }
            for (String k : new String[]{"sleep_fade","sleep_dim","sleep_stop","sleep_off"}) {
                if (post.has(k)) Prefs.put(c, k, post.optBoolean(k) ? "1" : "0");
            }
            if (post.has("sleep_sound")) {
                String v = post.optString("sleep_sound", "nature");
                if (v.matches("off|nature|mix|radio|reciter")) Prefs.put(c, "sleep_sound", v);
            }
            if (post.has("photo_selection")) {
                Prefs.put(c, "photo_selection", clampStr(post.optString("photo_selection"), 8000));
                bumped = true;
            }
            if (post.has("photo_count")) {
                int pc = post.optInt("photo_count", 1);
                if (pc >= 1 && pc <= 5) { Prefs.put(c, "photo_count", String.valueOf(pc)); bumped = true; }
            }
            if (post.has("photo_mode")) {
                String pm = post.optString("photo_mode", "rotate");
                if (pm.matches("rotate|grid|row|fixed")) { Prefs.put(c, "photo_mode", pm); bumped = true; }
            }
            if (post.has("depth_home")) { Prefs.put(c, "depth_home", clampStr(post.optString("depth_home"), 64)); bumped = true; }
            if (post.has("depth_saver")) { Prefs.put(c, "depth_saver", clampStr(post.optString("depth_saver"), 64)); bumped = true; }
            if (post.has("delete_photo")) {
                String fn = post.optString("delete_photo", "");
                if (!fn.contains("/") && !fn.contains("\\") && !fn.contains("..")) {
                    File f = new File(Library.mine(c), fn);
                    if (f.exists() && f.delete()) {
                        Prefs.put(c, "bg_stamp", String.valueOf(System.currentTimeMillis()));
                        bumped = true;
                    }
                }
            }
            if (post.has("mix")) {
                JSONObject mx = post.optJSONObject("mix");
                if (mx != null) {
                    JSONObject clean = new JSONObject();
                    int count = 0;
                    for (Iterator<String> it = mx.keys(); it.hasNext() && count < 5; ) {
                        String k = it.next();
                        int v = Math.max(0, Math.min(100, mx.optInt(k, 0)));
                        if (v > 0 && k.matches("[a-zA-Z0-9_-]{1,32}")) { clean.put(k, v); count++; }
                    }
                    Prefs.put(c, "mix", clean.toString());
                }
            }
            if (post.has("depth_download")) {
                String sid = post.optString("depth_download", "");
                for (DepthScenes.Scene s : DepthScenes.list(c)) {
                    if (s.id.equals(sid) && !DepthScenes.ready(c, s)) {
                        final DepthScenes.Scene target = s;
                        new Thread(() -> DepthScenes.download(c.getApplicationContext(), target, null)).start();
                        break;
                    }
                }
            }
            if (post.has("depth_delete")) {
                String sid = post.optString("depth_delete", "");
                for (DepthScenes.Scene s : DepthScenes.list(c)) {
                    if (s.id.equals(sid)) {
                        for (DepthScenes.Part part : new DepthScenes.Part[]{s.thumb, s.bg, s.fg, s.glass}) {
                            if (part != null) { File f = DepthScenes.file(c, part); if (f.exists()) f.delete(); }
                        }
                        if (sid.equals(Prefs.get(c, "depth_home", ""))) Prefs.put(c, "depth_home", "");
                        if (sid.equals(Prefs.get(c, "depth_saver", ""))) Prefs.put(c, "depth_saver", "");
                        bumped = true;
                        break;
                    }
                }
            }
            String action = post.optString("action", "");
            if ("sleep".equals(action)) Scenes.sleep(c);
            else if ("quran".equals(action)) Scenes.quran(c);
            else if ("saver_preview".equals(action)) c.startActivity(new Intent(c, SaverPreview.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            if (atmoChanged) Atmosphere.changed(c);
            else if (bumped) Prefs.bump(c);
        }
        JSONObject out = new JSONObject().put("ok", true).put("writable", mayWriteSettings(c));
        out.put("cinema", Scenes.cinema(c))
           .put("hush", Scenes.hush(c))
           .put("guests", Scenes.guests(c))
           .put("scene_sound", Prefs.get(c, "scene_sound", "scene"))
           .put("atmo", Atmosphere.on(c))
           .put("atmo_now", Prefs.get(c, "atmo_now", ""))
           .put("atmo_glass", Prefs.get(c, "atmo_glass", "0").equals("1"))
           .put("atmo_dim", Prefs.get(c, "atmo_dim", "0").equals("1"))
           .put("atmo_accent", Prefs.get(c, "atmo_accent", "0").equals("1"))
           .put("atmo_weather", Prefs.get(c, "atmo_weather", "0").equals("1"))
           .put("atmo_sound", Prefs.get(c, "atmo_sound", "0").equals("1"))
           .put("atmo_mine_time", Prefs.get(c, "atmo_mine_time", ""))
           .put("saver_after", Prefs.get(c, "saver_after", "15"))
           .put("saver_run", Prefs.get(c, "saver_run", "30"))
           .put("sleep_min", Prefs.get(c, "sleep_min", "30"))
           .put("sleep_fade", Prefs.get(c, "sleep_fade", "1").equals("1"))
           .put("sleep_dim", Prefs.get(c, "sleep_dim", "1").equals("1"))
           .put("sleep_stop", Prefs.get(c, "sleep_stop", "1").equals("1"))
           .put("sleep_off", Prefs.get(c, "sleep_off", "0").equals("1"))
           .put("sleep_sound", Prefs.get(c, "sleep_sound", "nature"))
           .put("photo_selection", Prefs.get(c, "photo_selection", ""))
           .put("photo_count", Prefs.number(c, "photo_count", 1, 1, 5))
           .put("photo_mode", Prefs.get(c, "photo_mode", "rotate"))
           .put("depth_home", Prefs.get(c, "depth_home", ""))
           .put("depth_saver", Prefs.get(c, "depth_saver", ""));
        JSONArray photos = new JSONArray();
        File[] files = Library.mine(c).listFiles();
        if (files != null) for (File f : files) if (f.isFile()) photos.put(f.getName());
        out.put("photos", photos);
        try { out.put("mix", new JSONObject(Prefs.get(c, "mix", "{}"))); } catch (Exception e) { out.put("mix", new JSONObject()); }
        JSONArray sounds = new JSONArray();
        for (JSONObject s : Library.list(Library.cached(c), "sounds")) sounds.put(new JSONArray().put(s.optString("id")).put(Library.name(c, s)));
        out.put("sounds", sounds);
        JSONArray depthCat = new JSONArray();
        for (DepthScenes.Scene s : DepthScenes.list(c)) {
            depthCat.put(new JSONObject().put("id", s.id).put("ar", s.ar).put("en", s.en).put("ready", DepthScenes.ready(c, s)));
        }
        out.put("depth_catalog", depthCat);
        JSONArray builtinScenes = new JSONArray();
        try {
            String[] bgs = c.getAssets().list("backgrounds");
            if (bgs != null) {
                for (int i = 0; i < Math.min(bgs.length, 12); i++) builtinScenes.put(bgs[i]);
            }
        } catch (Exception ignored) {}
        out.put("builtin_scenes", builtinScenes);
        return out;
    }

    private static JSONObject quran(Context c, JSONObject post) throws Exception {
        if (post != null) {
            if (post.has("mushaf_style")) {
                String st = post.optString("mushaf_style", "");
                if ("plain".equals(st) || "print".equals(st)) Prefs.put(c, "mushaf_style", "plain".equals(st) ? st : "fine");
            }
            if (post.has("mushaf_theme3")) {
                int th = post.optInt("mushaf_theme3", 0);
                if (th >= -1 && th < MushafThemeEngine.ALL.length) Prefs.put(c, "mushaf_theme3", String.valueOf(th));
            }
            if (post.has("mushaf_view")) {
                String vw = post.optString("mushaf_view", "");
                if (vw.isEmpty() || "single".equals(vw)) Prefs.put(c, "mushaf_view", vw);
            }
            if (post.has("mushaf_turn")) {
                String tr = post.optString("mushaf_turn", "");
                if ("curl".equals(tr) || "flat".equals(tr) || tr.isEmpty()) Prefs.put(c, "mushaf_turn", tr);
            }
            if (post.has("mushaf_reciter")) {
                int r = post.optInt("mushaf_reciter", 0);
                if (r >= 0 && r <= 12) Prefs.put(c, "mushaf_reciter", String.valueOf(r));
            }
            if (post.has("mushaf_tafsir")) {
                String tf = post.optString("mushaf_tafsir", "0");
                if ("0".equals(tf) || "1".equals(tf)) Prefs.put(c, "mushaf_tafsir", tf);
            }
            if (post.has("mushaf_mark")) {
                int mk = post.optInt("mushaf_mark", 0);
                if (mk == 0 || (mk >= 1001 && mk <= 114006)) Prefs.put(c, "mushaf_mark", String.valueOf(mk));
            }
            if (post.has("reciter_id")) {
                String rid = post.optString("reciter_id", "");
                for (Reciters.Reciter r : Reciters.load(c)) {
                    if (r.id.equals(rid)) {
                        Prefs.put(c, "reciter_id", r.id);
                        Prefs.put(c, "reciter_name", r.name);
                        Prefs.put(c, "reciter_server", r.server);
                        break;
                    }
                }
            }
            String action = post.optString("action", "");
            if ("open_mushaf".equals(action)) {
                Intent i = new Intent(c, MushafActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                int s = post.optInt("surah", 0);
                if (s >= 1 && s <= 114) i.putExtra("surah", s);
                int pg = post.optInt("page", 0);
                if (pg >= 1 && pg <= 604) i.putExtra("page", pg);
                int from = post.optInt("from", 0);
                if (from >= 1) i.putExtra("from", from);
                if (post.optBoolean("listen")) i.putExtra("listen", true);
                c.startActivity(i);
            } else if ("play_surah".equals(action)) {
                int s = post.optInt("surah", 1);
                if (s >= 1 && s <= 114) {
                    Prefs.put(c, "surah", String.valueOf(s));
                    QuranPlayer.start(c, s);
                }
            } else if ("toggle_play".equals(action)) {
                if (QuranPlayer.active()) QuranPlayer.toggle(c);
                else if (IbtihalPlayer.active()) IbtihalPlayer.toggle();
            } else if ("stop_all".equals(action)) {
                QuranPlayer.stop(c);
                IbtihalPlayer.stop(c);
            } else if ("ibtihal_next".equals(action)) {
                IbtihalPlayer.next();
            } else if ("ibtihal_prev".equals(action)) {
                IbtihalPlayer.previous();
            } else if ("ibtihal_shuffle".equals(action)) {
                IbtihalPlayer.shuffle = !IbtihalPlayer.shuffle;
            } else if ("ibtihal_repeat".equals(action)) {
                int rep = post.optInt("repeat", (IbtihalPlayer.repeat + 1) % 4);
                if (rep >= 0 && rep <= 3) IbtihalPlayer.repeat = rep;
            } else if ("khatma_create".equals(action)) {
                Khatma.create(c, post.optString("title", ""), post.optString("names", ""), post.optBoolean("self", false));
            } else if ("khatma_select".equals(action)) {
                Khatma.select(c, post.optString("id", ""));
            } else if ("khatma_mark".equals(action)) {
                int j = post.optInt("juz", 0);
                if (j >= 1 && j <= 30) Khatma.mark(c, j, post.optBoolean("read", true));
            } else if ("khatma_give".equals(action)) {
                int j = post.optInt("juz", 0);
                if (j >= 1 && j <= 30) Khatma.give(c, j, post.optString("name", ""));
            } else if ("khatma_archive".equals(action)) {
                Khatma.archive(c, post.optBoolean("on", true));
            } else if ("khatma_delete".equals(action)) {
                Khatma.end(c);
            }
            if (post.has("quran_lists")) {
                JSONArray ql = post.optJSONArray("quran_lists");
                if (ql != null && ql.length() <= 20) Prefs.put(c, "quran_lists", ql.toString());
            }
            if (post.has("ibtihal_lists")) {
                JSONArray il = post.optJSONArray("ibtihal_lists");
                if (il != null && il.length() <= 20) Prefs.put(c, "ibtihal_lists", il.toString());
            }
        }
        JSONObject reader = post == null ? MushafReader.phone(c, "", -1, -1)
                : MushafReader.phone(c, post.optString("reader", ""), Math.min(post.optInt("reader_speed", -1), MushafReader.SPEED_COUNT - 1), Math.min(post.optInt("reader_size", -1), MushafReader.SIZE_COUNT - 1));
        int ayahKey = 1001;
        try { ayahKey = Integer.parseInt(Prefs.get(c, "mushaf_ayah", "1001")); } catch (NumberFormatException ignored) {}
        JSONObject out = new JSONObject().put("ok", true);
        out.put("mushaf_page", Prefs.number(c, "mushaf_page", 1, 1, 604))
           .put("mushaf_surah", ayahKey / 1000)
           .put("mushaf_ayah", ayahKey % 1000)
           .put("mushaf_style", MushafFine.simple(c) ? "plain" : "print")
           .put("print_ready", true)
           .put("print_running", false)
           .put("print_percent", 100)
           .put("mushaf_theme3", Prefs.number(c, "mushaf_theme3", 0, -1, MushafThemeEngine.ALL.length - 1))
           .put("mushaf_view", Prefs.get(c, "mushaf_view", ""))
           .put("mushaf_turn", Prefs.get(c, "mushaf_turn", ""))
           .put("mushaf_mark", Prefs.get(c, "mushaf_mark", "0"))
           .put("mushaf_reciter", Prefs.number(c, "mushaf_reciter", 0, 0, 12))
           .put("reader", reader)
           .put("stats", ReadLog.json(c))
           .put("mushaf_tafsir", Prefs.get(c, "mushaf_tafsir", "0"))
           .put("reciter_id", Prefs.get(c, "reciter_id", ""))
           .put("reciter_name", Prefs.get(c, "reciter_name", ""))
           .put("quran_active", QuranPlayer.active())
           .put("quran_label", QuranPlayer.active() ? QuranPlayer.label(c) : "")
           .put("ibtihal_active", IbtihalPlayer.active())
           .put("ibtihal_title", IbtihalPlayer.current() != null ? IbtihalPlayer.current().title : "")
           .put("ibtihal_shuffle", IbtihalPlayer.shuffle)
           .put("ibtihal_repeat", IbtihalPlayer.repeat);
        try { out.put("quran_lists", new JSONArray(Prefs.get(c, "quran_lists", "[]"))); } catch (Exception e) { out.put("quran_lists", new JSONArray()); }
        try { out.put("ibtihal_lists", new JSONArray(Prefs.get(c, "ibtihal_lists", "[]"))); } catch (Exception e) { out.put("ibtihal_lists", new JSONArray()); }
        Map<String, String> photoMap = new HashMap<>();
        try (java.io.InputStream ps = c.getAssets().open("quran/photos.json")) {
            byte[] pb = new byte[ps.available()];
            int n = ps.read(pb);
            JSONObject pj = new JSONObject(new String(pb, 0, Math.max(0, n), java.nio.charset.StandardCharsets.UTF_8));
            JSONArray parr = pj.optJSONArray("reciters");
            if (parr != null) {
                for (int i = 0; i < parr.length(); i++) {
                    JSONObject ro = parr.optJSONObject(i);
                    if (ro != null) photoMap.put(ro.optString("id", ""), ro.optString("photo", ""));
                }
            }
        } catch (Exception ignored) {}
        JSONArray recs = new JSONArray();
        for (Reciters.Reciter r : Reciters.load(c)) {
            recs.put(new JSONObject().put("id", r.id).put("name", r.name).put("photo", photoMap.getOrDefault(r.id, "")));
        }
        out.put("reciters", recs);
        JSONArray khatmas = new JSONArray();
        String curK = Khatma.cur(c);
        for (String id : Khatma.ids(c)) {
            khatmas.put(new JSONObject().put("id", id).put("title", Khatma.title(c, id))
                .put("finished", Khatma.finished(c, id)).put("archived", Khatma.archived(c, id))
                .put("self", Khatma.self(c, id)).put("current", id.equals(curK)));
        }
        out.put("khatmas", khatmas).put("khatma_cur", curK);
        if (Khatma.running(c)) {
            JSONArray juzs = new JSONArray();
            for (int j = 1; j <= 30; j++) juzs.put(new JSONObject().put("j", j).put("who", Khatma.who(c, j)).put("done", Khatma.done(c, j)));
            out.put("khatma_juzs", juzs);
            out.put("khatma_names", new JSONArray(Khatma.names(c)));
        }
        return out;
    }

    private static JSONObject prayer(Context c, JSONObject post) throws Exception {
        if (post != null) {
            if (!mayWriteSettings(c)) return new JSONObject().put("ok", false).put("locked", true);
            boolean retime = false, dhikr = false, bumped = false;
            if (post.has("city")) {
                String cid = post.optString("city", "makkah");
                Prefs.put(c, "city", cid);
                retime = true; bumped = true;
            }
            if (post.has("method")) {
                String m = post.optString("method", "auto");
                if ("custom".equals(m)) { Place.useCustom(c); retime = true; bumped = true; }
                else if ("auto".equals(m) || m.matches("1[0-4]|[0-9]")) { Prefs.put(c, "method", m); retime = true; bumped = true; }
            }
            for (String k : new String[]{"angle_fajr", "angle_isha"}) {
                int v = post.optInt(k, 0);   // tenths of a degree
                if (v >= Place.ANGLE_MIN && v <= Place.ANGLE_MAX) { Prefs.put(c, k, String.valueOf(v)); retime = true; bumped = true; }
            }
            if (post.has("jumua_on")) { Prefs.put(c, "jumua_on", post.optBoolean("jumua_on") ? "1" : "0"); retime = true; bumped = true; }
            for (String k : new String[]{"jumua_winter", "jumua_summer"}) {
                int v = post.optInt(k, 0);   // minutes of the day
                if (v >= Place.JUMUA_MIN && v <= Place.JUMUA_MAX) { Prefs.put(c, k, String.valueOf(v)); retime = true; bumped = true; }
            }
            if (post.has("isha_by")) {
                String v = post.optString("isha_by", "angle");
                if ("angle".equals(v) || "min".equals(v)) { Prefs.put(c, "isha_by", v); retime = true; bumped = true; }
            }
            if (post.has("isha_min")) {
                int v = post.optInt("isha_min", 0);
                if (v >= Place.ISHA_MIN && v <= Place.ISHA_MAX) { Prefs.put(c, "isha_min", String.valueOf(v)); retime = true; bumped = true; }
            }
            if (post.has("asr")) {
                String a = post.optString("asr", "1");
                if ("1".equals(a) || "2".equals(a)) { Prefs.put(c, "asr", a); retime = true; bumped = true; }
            }
            for (int idx : new int[]{0, 2, 3, 4, 5}) {
                String k = "adj_" + idx;
                if (post.has(k)) {
                    int v = post.optInt(k, 0);
                    if (v >= -30 && v <= 30) { Prefs.put(c, k, String.valueOf(v)); retime = true; bumped = true; }
                }
            }
            if (post.has("hijri_adj")) {
                int v = post.optInt("hijri_adj", 0);
                if (v >= -2 && v <= 2) { Prefs.put(c, "hijri_adj", String.valueOf(v)); retime = true; bumped = true; }
            }
            if (post.has("alert_on")) { Prefs.put(c, "alert_on", post.optBoolean("alert_on") ? "1" : "0"); retime = true; }
            if (post.has("alert_style")) {
                String v = post.optString("alert_style", "banner");
                if ("banner".equals(v) || "full".equals(v)) { Prefs.put(c, "alert_style", v); retime = true; }
            }
            if (post.has("notice_glass")) {
                String v = post.optString("notice_glass", "0");
                if (v.matches("[0-2]")) Prefs.put(c, "notice_glass", v);
            }
            if (post.has("notice_light")) Prefs.put(c, "notice_light", post.optBoolean("notice_light") ? "1" : "0");
            if (post.has("alert_secs")) {
                String v = post.optString("alert_secs", "15");
                if (v.matches("5|10|15|20|30|45|60")) Prefs.put(c, "alert_secs", v);
            }
            if (post.has("alert_media")) {
                String v = post.optString("alert_media", "silent");
                if (v.matches("pause|silent|hide")) Prefs.put(c, "alert_media", v);
            }
            if (post.has("alert_sound")) {
                String v = post.optString("alert_sound", "1");
                if (v.matches("[0-2]")) Prefs.put(c, "alert_sound", v);
            }
            if (post.has("adhan_voice")) {
                String v = post.optString("adhan_voice", "0");
                if (v.matches("[0-4]")) Prefs.put(c, "adhan_voice", v);
            }
            if (post.has("reminder_voice")) {
                String v = post.optString("reminder_voice", "jazi");
                if ("jazi".equals(v) || "short".equals(v)) Prefs.put(c, "reminder_voice", v);
            }
            if (post.has("adhan_len")) {
                String v = post.optString("adhan_len", "full");
                if ("full".equals(v) || "short".equals(v)) Prefs.put(c, "adhan_len", v);
            }
            for (String p : new String[]{"alert_fajr","alert_dhuhr","alert_asr","alert_maghrib","alert_isha"}) {
                if (post.has(p)) { Prefs.put(c, p, post.optBoolean(p) ? "1" : "0"); retime = true; }
            }
            if (post.has("alert_pre")) {
                String v = post.optString("alert_pre", "0");
                if (v.matches("0|5|10|15|20|30")) { Prefs.put(c, "alert_pre", v); retime = true; }
            }
            if (post.has("alert_pre_sound")) {
                String v = post.optString("alert_pre_sound", "jazi");
                if (v.matches("jazi|short|tone|off")) Prefs.put(c, "alert_pre_sound", v);
            }
            if (post.has("alert_iqama")) { Prefs.put(c, "alert_iqama", post.optBoolean("alert_iqama") ? "1" : "0"); retime = true; }
            if (post.has("alert_iqama_min")) {
                String v = post.optString("alert_iqama_min", "0");
                if (v.matches("0|5|10|15|20|25|30")) { Prefs.put(c, "alert_iqama_min", v); retime = true; }
            }
            if (post.has("alert_iqama_sound")) {
                String v = post.optString("alert_iqama_sound", "jazi");
                if (v.matches("jazi|short|tone|off")) Prefs.put(c, "alert_iqama_sound", v);
            }
            if (post.has("dhikr_on")) { Prefs.put(c, "dhikr_on", post.optBoolean("dhikr_on") ? "1" : "0"); dhikr = true; }
            if (post.has("dhikr_every")) {
                String v = post.optString("dhikr_every", "60");
                if (v.matches("15|30|60|120|180")) { Prefs.put(c, "dhikr_every", v); dhikr = true; }
            }
            if (post.has("dhikr_secs")) {
                String v = post.optString("dhikr_secs", "6");
                if (v.matches("4|6|8|10")) Prefs.put(c, "dhikr_secs", v);
            }
            for (String k : new String[]{"dhikr_sound","dhikr_salat","dhikr_tasbeeh"}) {
                if (post.has(k)) Prefs.put(c, k, post.optBoolean(k) ? "1" : "0");
            }
            if (post.has("dhikr_media")) {
                String v = post.optString("dhikr_media", "silent");
                if (v.matches("pause|silent|hide")) Prefs.put(c, "dhikr_media", v);
            }
            if (post.has("husn_listen")) Prefs.put(c, "husn_listen", post.optBoolean("husn_listen") ? "1" : "0");
            if (post.has("wx_icons")) { Prefs.put(c, "wx_icons", post.optBoolean("wx_icons") ? "1" : "0"); bumped = true; }
            if (post.has("wx_motion")) { Prefs.put(c, "wx_motion", post.optBoolean("wx_motion") ? "1" : "0"); bumped = true; }
            for (String m : new String[]{"mode_friday","mode_ramadan","mode_eid","mode_hajj"}) {
                if (post.has(m)) {
                    String v = post.optString(m, "auto");
                    if (v.matches("auto|on|off")) { Prefs.put(c, m, v); retime = true; bumped = true; }
                }
            }
            if (post.has("suhoor_alert")) { Prefs.put(c, "suhoor_alert", post.optBoolean("suhoor_alert") ? "1" : "0"); retime = true; }
            if (bumped) Prefs.bump(c);
            if (retime) PrayerAlarm.schedule(c);
            if (dhikr) DhikrAlarm.schedule(c);
        }
        JSONObject out = new JSONObject().put("ok", true).put("writable", mayWriteSettings(c));
        Place.City ctObj = Place.city(c);
        out.put("place", Place.name(c))
           .put("place_ar", ctObj.ar)
           .put("place_en", ctObj.en)
           .put("city", Prefs.get(c, "city", "makkah"))
           .put("method", Prefs.get(c, "method", "auto"))
           .put("angle_fajr", Place.fajrAngle(c))
           .put("angle_isha", Place.ishaAngle(c))
           .put("isha_by", Place.ishaByMinutes(c) ? "min" : "angle")
           .put("isha_min", Place.ishaMinutes(c))
           .put("jumua_on", Place.fixedJumua(c))
           .put("jumua_two", Place.clockChanges(c))
           .put("jumua_winter", Place.jumua(c, false))
           .put("jumua_summer", Place.jumua(c, true))
           .put("asr", Prefs.get(c, "asr", "1"))
           .put("hijri_adj", Prefs.number(c, "hijri_adj", 0, -2, 2))
           .put("alert_on", PrayerAlarm.enabled(c))
           .put("alert_style", Prefs.get(c, "alert_style", "banner"))
           .put("notice_glass", Prefs.get(c, "notice_glass", "0"))
           .put("notice_light", Prefs.get(c, "notice_light", "1").equals("1"))
           .put("alert_secs", Prefs.get(c, "alert_secs", "15"))
           .put("alert_media", PrayerAlarm.media(c))
           .put("alert_sound", Prefs.get(c, "alert_sound", "1"))
           .put("adhan_voice", Prefs.get(c, "adhan_voice", "0"))
           .put("reminder_voice", Prefs.get(c, "reminder_voice", "jazi"))
           .put("adhan_len", Prefs.get(c, "adhan_len", "full"))
           .put("alert_pre", Prefs.get(c, "alert_pre", "0"))
           .put("alert_pre_sound", Prefs.get(c, "alert_pre_sound", "jazi"))
           .put("alert_iqama", Prefs.get(c, "alert_iqama", "0").equals("1"))
           .put("alert_iqama_min", Prefs.get(c, "alert_iqama_min", "0"))
           .put("alert_iqama_sound", Prefs.get(c, "alert_iqama_sound", "jazi"))
           .put("dhikr_on", Prefs.get(c, "dhikr_on", "0").equals("1"))
           .put("dhikr_every", Prefs.get(c, "dhikr_every", "60"))
           .put("dhikr_secs", Prefs.get(c, "dhikr_secs", "6"))
           .put("dhikr_sound", Prefs.get(c, "dhikr_sound", "1").equals("1"))
           .put("dhikr_salat", Prefs.get(c, "dhikr_salat", "1").equals("1"))
           .put("dhikr_tasbeeh", Prefs.get(c, "dhikr_tasbeeh", "1").equals("1"))
           .put("dhikr_media", Prefs.get(c, "dhikr_media", "silent"))
           .put("husn_listen", Prefs.get(c, "husn_listen", "0").equals("1"))
           .put("wx_icons", Prefs.get(c, "wx_icons", "1").equals("1"))
           .put("wx_motion", Prefs.get(c, "wx_motion", "1").equals("1"))
           .put("suhoor_alert", Prefs.get(c, "suhoor_alert", "1").equals("1"));
        for (int idx : new int[]{0, 2, 3, 4, 5}) out.put("adj_" + idx, Place.shift(c, idx));
        for (String p : new String[]{"alert_fajr","alert_dhuhr","alert_asr","alert_maghrib","alert_isha"}) {
            out.put(p, Prefs.get(c, p, "1").equals("1"));
        }
        for (String m : new String[]{"mode_friday","mode_ramadan","mode_eid","mode_hajj"}) {
            out.put(m, Prefs.get(c, m, "auto"));
        }
        JSONArray citiesArr = new JSONArray();
        for (Place.City ct : Place.CITIES) citiesArr.put(new JSONObject().put("id", ct.id).put("ar", ct.ar).put("en", ct.en));
        out.put("cities", citiesArr);
        JSONArray methodsArr = new JSONArray();
        for (int i = 0; i < Place.METHODS.length; i++) {
            methodsArr.put(new JSONObject().put("id", String.valueOf(i)).put("ar", Place.METHODS[i].ar).put("en", Place.METHODS[i].en));
        }
        methodsArr.put(new JSONObject().put("id", "custom").put("ar", "\u0632\u0648\u0627\u064a\u0627 \u0645\u062e\u0635\u0635\u0629").put("en", "Custom angles"));
        out.put("methods", methodsArr);
        return out;
    }

    private static JSONObject device(Context c, JSONObject post) throws Exception {
        if (post != null) {
            if (!mayWriteSettings(c)) return new JSONObject().put("ok", false).put("locked", true);
            boolean bumped = false;
            if (post.has("addon_toggle")) {
                String id = post.optString("addon_toggle", "");
                for (Addons.Addon ad : Addons.ALL) if (ad.id.equals(id)) {
                    Prefs.put(c, "addon_" + ad.id, Addons.on(c, ad) ? "0" : "1");
                    bumped = true; break;
                }
            }
            if (post.has("addon_open")) {
                String id = post.optString("addon_open", "");
                Intent i = Addons.open(id);
                if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); c.startActivity(i); }
            }
            if (post.has("addon_cc")) {
                String id = post.optString("addon_cc", "");
                boolean cur = Prefs.get(c, "cc_" + id, "0").equals("1");
                if (cur) Prefs.put(c, "cc_" + id, "0");
                else {
                    int active = 0;
                    for (Addons.Addon ad : Addons.ALL) if (Prefs.get(c, "cc_" + ad.id, "0").equals("1")) active++;
                    if (active < 2) Prefs.put(c, "cc_" + id, "1");
                    else return device(c, null).put("ok", false).put("why", "full");
                }
            }
            if (post.has("kids_sheikh")) Prefs.put(c, "kids_sheikh", clampStr(post.optString("kids_sheikh"), 48));
            if (post.has("kids_repeat")) {
                String v = post.optString("kids_repeat", "3");
                if (v.matches("3|5|7")) Prefs.put(c, "kids_repeat", v);
            }
            if (post.has("messages")) Prefs.put(c, "messages", post.optBoolean("messages") ? "1" : "0");
            if (post.has("send")) Prefs.put(c, "send", post.optBoolean("send") ? "1" : "0");
            if (post.has("font_size")) {
                int v = post.optInt("font_size", 100);
                if (v >= 85 && v <= 110 && v % 5 == 0) { Prefs.put(c, "font_size", String.valueOf(v)); bumped = true; }
            }
            if (post.has("nav_motion")) { Prefs.put(c, "nav_motion", post.optBoolean("nav_motion") ? "1" : "0"); bumped = true; }
            if (post.has("reduce_motion")) { Prefs.put(c, "reduce_motion", post.optBoolean("reduce_motion") ? "1" : "0"); bumped = true; }
            if (post.has("high_contrast")) { Prefs.put(c, "high_contrast", post.optBoolean("high_contrast") ? "1" : "0"); bumped = true; }
            if (post.has("lang")) {
                String lg = post.optString("lang", "ar");
                if ("ar".equals(lg) || "en".equals(lg)) { L.setLang(c, lg); bumped = true; }
            }
            if (post.has("clock24")) Prefs.put(c, "clock24", post.optBoolean("clock24") ? "1" : "0");
            if (post.has("digits")) {
                String dg = post.optString("digits", "");
                if (dg.isEmpty() || "en".equals(dg)) { Prefs.put(c, "digits", dg); bumped = true; }
            }
            if (post.has("back_home")) Prefs.put(c, "back_home", post.optBoolean("back_home") ? "1" : "0");
            if (post.has("guest_app_toggle")) {
                String pkg = post.optString("guest_app_toggle", "").trim();
                if (!pkg.isEmpty() && pkg.matches("[a-zA-Z0-9._]+")) {
                    boolean cur = Scenes.guestApps(c).contains(pkg);
                    Scenes.setGuestApp(c, pkg, !cur);
                    bumped = true;
                }
            }
            if (post.has("profile_switch")) {
                int idx = post.optInt("profile_switch", -1);
                List<String> profs = Prefs.profiles(c);
                if (Guard.hasPin(c)) return device(c, null).put("ok", false).put("why", "pin");
                if (idx >= 0 && idx < profs.size()) {
                    Prefs.setProfile(c, idx);
                    PhoneService.layoutFollow(c);
                    Brain.profileChanged(c);
                    bumped = true;
                }
            }
            String action = post.optString("action", "");
            if ("open_storage".equals(action)) c.startActivity(new Intent(c, StorageActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            else if ("open_setup".equals(action)) c.startActivity(new Intent(c, SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            else if ("open_fix".equals(action)) c.startActivity(new Intent(c, FixActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            else if ("open_sources".equals(action)) Sources.open(c);
            else if ("backup_save".equals(action) && PhoneService.adminLeft() > 0 && !Scenes.guests(c)) {
                Backup.save(c);
            } else if ("backup_save".equals(action)) {
                return device(c, null).put("ok", false);
            } else if ("clean_temp".equals(action)) {
                long freedKb = Storage.cleanTemporary(c) / 1024;
                return device(c, null).put("cleaned_kb", freedKb);
            } else if ("clean_ram".equals(action)) {
                int freedApps = DeviceStatus.clean(c);
                return device(c, null).put("cleaned_apps", freedApps);
            }
            if (bumped) Prefs.bump(c);
        }
        JSONObject out = new JSONObject().put("ok", true).put("writable", mayWriteSettings(c));
        JSONArray addons = new JSONArray();
        for (Addons.Addon ad : Addons.ALL) {
            addons.put(new JSONObject().put("id", ad.id).put("ar", ad.ar).put("en", ad.en)
                .put("on", Addons.on(c, ad)).put("cc", Prefs.get(c, "cc_" + ad.id, "0").equals("1")));
        }
        StatFs sf = new StatFs(c.getFilesDir().getPath());
        long freeMb = (sf.getAvailableBlocksLong() * sf.getBlockSizeLong()) / (1024 * 1024);
        long totalMb = (sf.getBlockCountLong() * sf.getBlockSizeLong()) / (1024 * 1024);
        long usedMb = Math.max(0, totalMb - freeMb);
        DeviceStatus.Snap snap = DeviceStatus.read(c);
        JSONArray dlArr = new JSONArray();
        try {
            for (Storage.Item it : Storage.downloads(c)) {
                dlArr.put(new JSONObject().put("name", it.name).put("note", it.note).put("kb", it.bytes / 1024));
            }
        } catch (Exception ignored) {}
        out.put("addons", addons)
           .put("tv_name", Prefs.get(c, "tv_name", ""))
           .put("kids_sheikh", Prefs.get(c, "kids_sheikh", "ar.husary"))
           .put("kids_repeat", Prefs.get(c, "kids_repeat", "3"))
           .put("messages", Prefs.get(c, "messages", "0").equals("1"))
           .put("send", Prefs.get(c, "send", "0").equals("1"))
           .put("font_size", Prefs.number(c, "font_size", 100, 85, 110))
           .put("nav_motion", Prefs.get(c, "nav_motion", "1").equals("1"))
           .put("reduce_motion", Prefs.get(c, "reduce_motion", "0").equals("1"))
           .put("high_contrast", Prefs.get(c, "high_contrast", "0").equals("1"))
           .put("lang", L.lang(c))
           .put("clock24", Prefs.get(c, "clock24", "0").equals("1"))
           .put("digits", Prefs.get(c, "digits", ""))
           .put("back_home", Prefs.get(c, "back_home", "0").equals("1"))
           .put("profile", Prefs.profile(c))
           .put("profiles", new JSONArray(Prefs.profiles(c)))
           .put("guest_apps", new JSONArray(Scenes.guestApps(c)))
           .put("admin_left", PhoneService.adminLeft())
           .put("guests", Scenes.guests(c))
           .put("has_pin", Guard.hasPin(c))
           .put("model", Build.MANUFACTURER + " " + Build.MODEL)
           .put("sdk", Build.VERSION.SDK_INT)
           .put("free_mb", freeMb)
           .put("used_mb", usedMb)
           .put("total_mb", totalMb)
           .put("temp_kb", Storage.temporarySize(c) / 1024)
           .put("sidra_mb", Storage.sidra(c) / (1024 * 1024))
           .put("ram_used_mb", Math.round(snap.ramUsed * 1024))
           .put("ram_total_mb", Math.round(snap.ramTotal * 1024))
           .put("downloads", dlArr)
           .put("tv_version_code", BuildConfig.VERSION_CODE)
           .put("tv_version_name", BuildConfig.VERSION_NAME)
           .put("protocol_version", 4)
           .put("floating_supported", true)
           .put("tz", TimeZone.getDefault().getID());
        return out;
    }

    private static JSONObject floating(Context c, JSONObject post) throws Exception {
        if (post != null) {
            if (!mayWriteSettings(c)) return new JSONObject().put("ok", false).put("locked", true);
            String action = post.optString("action", "");
            if ("show_now".equals(action)) {
                if (!FloatingCardsConfig.canDrawOverlays(c)) return floating(c, null).put("ok", false).put("why", "perm");
                FloatingCardsService.showOnDemand(c, post.optString("card_id", ""), post.optInt("seconds", 25));
            } else if ("hide_now".equals(action)) {
                FloatingCardsService.hideNow(c);
            } else if ("reset".equals(action)) {
                FloatingCardsConfig.save(c, FloatingCardsConfig.defaults());
                FloatingCardsService.sync(c);
            } else if ("open_overlay_perm".equals(action)) {
                try {
                    Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        android.net.Uri.parse("package:" + c.getPackageName()))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                } catch (RuntimeException ignored) {}
            } else if ("open_usage_perm".equals(action)) {
                try {
                    Intent i = new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                } catch (RuntimeException ignored) {}
            } else if (post.has("config")) {
                // changed on the TV or by another phone since this one read it: hand it back instead of writing over it
                if (post.has("rev") && post.optInt("rev") != FloatingCardsConfig.load(c).toJson().toString().hashCode())
                    return floating(c, null).put("ok", false).put("stale", true);
                JSONObject cfgObj = post.optJSONObject("config");
                if (cfgObj != null) {
                    FloatingCardsConfig next = FloatingCardsConfig.fromJson(cfgObj);
                    // a phone that does not know the text choices leaves them out: keep what the television has
                    org.json.JSONArray sent = cfgObj.optJSONArray("cards");
                    for (int i = 0; sent != null && i < next.cards.size(); i++) {
                        FloatingCardsConfig.CardSpec card = next.cards.get(i);
                        org.json.JSONObject raw = sent.optJSONObject(i);
                        for (FloatingCardsConfig.CardSpec old : FloatingCardsConfig.load(c).cards) {
                            if (raw == null || !old.id.equals(card.id)) continue;
                            if (!raw.has("text_pct")) card.textPct = old.textPct;
                            if (!raw.has("frame_pct")) { card.framePct = old.framePct; card.textBase = old.textBase; }
                            if (!raw.has("line_gap_pct")) card.gapPct = old.gapPct;
                        }
                    }
                    FloatingCardsConfig.save(c, next);
                    FloatingCardsService.sync(c);
                }
            } else if (post.has("enabled")) {
                FloatingCardsConfig cur = FloatingCardsConfig.load(c);
                cur.enabled = post.optBoolean("enabled", false);
                FloatingCardsConfig.save(c, cur);
                FloatingCardsService.sync(c);
            }
        }
        FloatingCardsConfig cur = FloatingCardsConfig.load(c);
        JSONObject out = new JSONObject()
            .put("ok", true)
            .put("writable", mayWriteSettings(c))
            .put("can_overlay", FloatingCardsConfig.canDrawOverlays(c))
            .put("can_usage", FloatingCardsConfig.hasUsageStatsPermission(c))
            .put("service_running", FloatingCardsService.running)
            .put("active_windows", FloatingCardsService.activeWindowCount)
            .put("max_cards", FloatingCardsConfig.MAX_CARDS)
            .put("config", cur.toJson())
            .put("rev", cur.toJson().toString().hashCode())
            .put("preview_data", FloatingCardsService.buildLivePreviewData(c));
        return out;
    }

    private static String clampStr(String s, int max) {
        if (s == null) return "";
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}
