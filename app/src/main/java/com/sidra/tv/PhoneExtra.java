package com.sidra.tv;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * The rest of the settings, for the phone. Each page is a list of rows that the phone draws as they come, so a new setting
 * here needs nothing new there. Reading is for any paired phone; changing needs the window a person opened at the TV.
 */
final class PhoneExtra {
    private PhoneExtra() {}

    private static String typedCity = "";
    private static List<Cities.Found> foundCities = new ArrayList<>();
    private static int pinFails;
    private static long unlockedUntil;
    private static final MixPlayer mixer = new MixPlayer();

    /** the mix the phone started; another player of ours taking over stops it first */
    static int startMix(Context c) {
        int n = mixer.play(c.getApplicationContext(), MixPlayer.saved(c));
        Brain.voice(mixer);   // so an adhan holds it, like every other sound of ours
        return n;
    }

    static void stopMix() { Brain.silent(mixer); mixer.stop(); }
    private static long pinWait;

    static JSONObject handle(Context c, String page, JSONObject post) throws Exception {
        boolean open = PhoneService.layoutOpen(c);
        Page p = new Page(c);
        if (post != null) {
            if (!open) return new JSONObject().put("ok", false).put("locked", true);
            String said = change(c, page, post.optString("id"), post.optString("value"));
            JSONObject done = new JSONObject().put("ok", said == null || !said.startsWith("!"));
            if (said != null) done.put("message", said.startsWith("!") ? said.substring(1) : said);
            return done;
        }
        build(p, page);
        return new JSONObject().put("ok", true).put("writable", open).put("title", p.title).put("rows", p.rows);
    }

    /** the rows of one page */
    private static final class Page {
        final Context c;
        final boolean ar;
        final JSONArray rows = new JSONArray();
        String title = "";
        Page(Context c) { this.c = c; ar = L.ar(c); }
        String t(String a, String e) { return ar ? a : e; }
        private JSONObject row(String type, String id, String label) throws Exception {
            JSONObject o = new JSONObject().put("type", type).put("id", id).put("label", label);
            rows.put(o);
            return o;
        }
        void head(String label) throws Exception { row("head", "", label); }
        void info(String label, String sub) throws Exception { row("info", "", label).put("sub", sub); }
        void open(String page, String label, String sub) throws Exception { row("open", page, label).put("sub", sub); }
        void toggle(String id, String label, boolean on) throws Exception { row("toggle", id, label).put("value", on); }
        void action(String id, String label, String confirm) throws Exception { row("action", id, label).put("confirm", confirm); }
        void text(String id, String label, String value) throws Exception { row("text", id, label).put("value", value); }
        /** pairs of value then label */
        void choice(String id, String label, String value, String... pairs) throws Exception {
            JSONArray a = new JSONArray();
            for (int i = 0; i + 1 < pairs.length; i += 2) a.put(new JSONArray().put(pairs[i]).put(pairs[i + 1]));
            row("choice", id, label).put("value", value).put("options", a);
        }
        /** the phone asks this before it changes the last row */
        void confirm(String question) throws Exception { rows.getJSONObject(rows.length() - 1).put("confirm", question); }
    }

    private static String onOff(Context c, String key, String def) { return Prefs.get(c, key, def); }
    private static boolean yes(String v) { return "1".equals(v) || "true".equals(v); }

    private static void build(Page p, String page) throws Exception {
        Context c = p.c;
        int colon = page.indexOf(':');
        String kind = colon < 0 ? page : page.substring(0, colon), arg = colon < 0 ? "" : page.substring(colon + 1);
        switch (kind) {
            case "apps": apps(p); break;
            case "app": app(p, arg); break;
            case "screen": screen(p); break;
            case "place": place(p); break;
            case "family": family(p); break;
            case "system": system(p); break;
            case "auto": auto(p); break;
            case "welcome": welcome(p); break;
            case "content": content(p); break;
            case "sheikhs": sheikhs(p, arg); break;
            case "sheikh": sheikh(p, arg); break;
            case "pages": pages(p); break;
            case "control": control(p); break;
            case "more": more(p); break;
            default:
                p.title = p.t("كل خواص التلفزيون", "All TV features");
                p.open("apps", p.t("التطبيقات", "Apps"), p.t("الترتيب والاسم واللون والقفل والإزالة", "Order, name, colour, lock and removal"));
                p.open("screen", p.t("الشاشة والمظهر", "Screen and look"), p.t("الوضع الليلي والضيوف وشكل الرئيسية", "Night mode, guests and home style"));
                p.open("place", p.t("الموقع", "Location"), p.t("البحث عن مدينة أو الإحداثيات", "Search a city or enter coordinates"));
                p.open("family", p.t("الملفات الشخصية والرمز", "Profiles and PIN"), "");
                p.open("content", p.t("التنزيلات والألبومات والابتهالات", "Downloads, photo sets and ibtihalat"), "");
                p.open("auto", p.t("الروتين والقواعد", "Routines and rules"), "");
                p.open("welcome", p.t("شاشة الترحيب", "Welcome screen"), "");
                p.open("system", p.t("النظام", "System"), p.t("التحديثات وحجب الإعلانات وواي فاي الضيوف وأزرار الريموت", "Updates, ad blocking, guest Wi-Fi and remote buttons"));
                p.open("control", p.t("مركز التحكم", "Control centre"), p.t("الصفوف الظاهرة وترتيبها وزر الترس", "Rows shown, their order, the cog"));
                p.open("more", p.t("المزيد", "More"), p.t("التنبيهات والأصوات وجلسة العائلة", "Alerts, sounds and family sitting"));
                p.open("pages", p.t("صفحات ورسائل ومناسبات", "Pages, messages and occasions"), "");
        }
    }

    // ---------- apps ----------

    private static void apps(Page p) throws Exception {
        p.title = p.t("التطبيقات", "Apps");
        for (AppRepo.App a : AppRepo.load(p.c, false)) if (!Addons.is(a.pkg)) p.open("app:" + a.pkg, a.label, "");
    }

    private static AppRepo.App find(Context c, String pkg) {
        for (AppRepo.App a : AppRepo.load(c)) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    private static void app(Page p, String pkg) throws Exception {
        Context c = p.c;
        AppRepo.App a = find(c, pkg);
        if (a == null) { p.info(p.t("التطبيق غير موجود", "App not found"), ""); return; }
        p.title = a.label;
        p.action("grid_up", p.t("قدّمه في القائمة", "Move earlier in the list"), "");
        p.action("grid_down", p.t("أخّره في القائمة", "Move later in the list"), "");
        List<String> fav = dock(c);
        p.toggle("dock", p.t("في الدوك", "In the dock"), fav.contains(pkg));
        if (fav.contains(pkg)) {
            p.action("dock_up", p.t("قدّمه في الدوك", "Move earlier in the dock"), "");
            p.action("dock_down", p.t("أخّره في الدوك", "Move later in the dock"), "");
        }
        p.text("name", p.t("الاسم (اتركه فارغًا للاسم الأصلي)", "Name (empty for its own)"), a.label);
        List<String> colours = new ArrayList<>();
        for (int i = 0; i < AppIcons.COLOURS.length; i++) { colours.add(AppIcons.COLOURS[i]); colours.add(AppIcons.COLOUR_NAMES[i][p.ar ? 0 : 1]); }
        p.choice("colour", p.t("لون البطاقة", "Tile colour"), Prefs.get(c, "appcolor_" + pkg, ""), colours.toArray(new String[0]));
        p.toggle("icon_only", p.t("الأيقونة بدل الصورة العريضة", "Icon instead of the wide picture"), yes(Prefs.get(c, "appicon_" + pkg, "")));
        p.action("photo", p.t("الصورة التالية من صوري", "Next photo of mine as its picture"), "");
        if (Guard.hasPin(c)) p.toggle("lock", p.t("قفل بالرمز", "Lock with the PIN"), Guard.locked(c).contains(pkg));
        else p.info(p.t("القفل بالرمز", "Lock with the PIN"), p.t("اضبط رمزًا أولًا من «الملفات الشخصية والرمز»", "Set a PIN first under Profiles and PIN"));
        List<String> who = Prefs.profiles(c);
        if (Guard.hasPin(c)) for (int i = 1; i < who.size(); i++)
            p.choice("limit:" + i, p.t("في ملف ", "In profile ") + who.get(i), "" + Guard.appState(c, i, pkg),
                    "" + Guard.FREE, p.t("متاح", "Open"), "" + Guard.ASK_PIN, p.t("بالرمز", "Asks the PIN"), "" + Guard.GONE, p.t("مخفي", "Hidden"));
        if (userApp(c, pkg)) p.action("uninstall", p.t("إزالة التطبيق", "Uninstall"), p.t("سيطلب التلفزيون تأكيد الإزالة", "The TV will ask to confirm"));
    }

    /** what the dock shows now, which until it is first arranged is nothing saved */
    private static List<String> dock(Context c) {
        MainActivity home = MainActivity.front;
        List<String> out = new ArrayList<>();
        for (AppRepo.App a : AppRepo.favourites(c, AppRepo.load(c, false), home == null ? 6 : home.sizes()[0])) out.add(a.pkg);
        return out;
    }

    private static boolean userApp(Context c, String pkg) {
        try {
            android.content.pm.ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            return !pkg.equals(c.getPackageName()) && ((ai.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0
                    || (ai.flags & android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) { return false; }
    }

    /** what the TV asks its PIN for, the phone asks it for too */
    private static boolean guarded(Context c) { return Guard.hasPin(c) && SystemClock.elapsedRealtime() >= unlockedUntil; }

    private static String needPin(Context c) {
        return "!" + (L.ar(c) ? "افتح القفل بالرمز من «الملفات الشخصية والرمز» أولًا" : "Unlock with the PIN under Profiles and PIN first");
    }

    /** moves one entry a step; false when it is already at that end */
    private static boolean step(List<String> list, String pkg, int by) {
        int i = list.indexOf(pkg), j = i + by;
        if (i < 0 || j < 0 || j >= list.size()) return false;
        java.util.Collections.swap(list, i, j);
        return true;
    }

    private static String appChange(Context c, String pkg, String id, String v) {
        if (find(c, pkg) == null) return "!" + (L.ar(c) ? "التطبيق غير موجود" : "App not found");
        List<String> fav = dock(c);
        if (guarded(c) && (id.equals("lock") || id.equals("uninstall") || id.startsWith("limit:"))) return needPin(c);
        if (id.startsWith("limit:")) {
            int who = Integer.parseInt(id.substring(6));
            if (!Guard.hasPin(c) || who < 1 || who >= Prefs.profiles(c).size() || !v.matches("[0-2]")) return "!";
            Guard.setAppState(c, who, pkg, Integer.parseInt(v));
            refresh(c);
            return null;
        }
        switch (id) {
            case "grid_up": case "grid_down": {
                List<String> order = new ArrayList<>();
                for (AppRepo.App a : AppRepo.load(c)) order.add(a.pkg);
                if (step(order, pkg, id.endsWith("up") ? -1 : 1)) Prefs.put(c, "order", android.text.TextUtils.join(",", order));
                break;
            }
            case "dock":
                if (yes(v)) { if (!fav.contains(pkg)) fav.add(pkg); } else fav.remove(pkg);
                Prefs.setFavourites(c, fav);
                break;
            case "dock_up": case "dock_down":
                if (step(fav, pkg, id.endsWith("up") ? -1 : 1)) Prefs.setFavourites(c, fav);
                break;
            case "name": AppRepo.rename(c, pkg, v.length() > 24 ? v.substring(0, 24) : v); break;
            case "colour":
                if (!Arrays.asList(AppIcons.COLOURS).contains(v)) return "!";
                if (v.isEmpty()) Prefs.remove(c, "appcolor_" + pkg); else Prefs.put(c, "appcolor_" + pkg, v);
                break;
            case "icon_only": if (yes(v)) Prefs.put(c, "appicon_" + pkg, "1"); else Prefs.remove(c, "appicon_" + pkg); break;
            case "photo": {
                List<String> mine = new ArrayList<>();
                for (String set : PhotoSets.all(c)) for (File f : PhotoSets.files(c, set)) mine.add(f.getPath());
                if (mine.isEmpty()) return "!" + (L.ar(c) ? "لا توجد صور: أضف ألبومًا أولًا" : "No photos yet: add a set first");
                int at = mine.indexOf(Prefs.get(c, "appimg_" + pkg, ""));
                if (at + 1 < mine.size()) Prefs.put(c, "appimg_" + pkg, mine.get(at + 1)); else Prefs.remove(c, "appimg_" + pkg);
                break;
            }
            case "lock": Guard.setLocked(c, pkg, yes(v)); break;
            case "uninstall":
                if (!userApp(c, pkg)) return "!";
                c.startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return L.ar(c) ? "أكّد الإزالة على التلفزيون" : "Confirm on the TV";
            default: return "!";
        }
        AppIcons.drop(pkg);
        refresh(c);
        return null;
    }

    /** the home on screen draws itself again */
    private static void refresh(Context c) {
        Prefs.bump(c);
        new Handler(Looper.getMainLooper()).post(() -> {
            MainActivity a = MainActivity.front;
            if (a != null && !a.isFinishing() && !a.isDestroyed()) a.recreate();
        });
    }

    // ---------- screen ----------

    private static void screen(Page p) throws Exception {
        Context c = p.c;
        p.title = p.t("الشاشة والمظهر", "Screen and look");
        p.head(p.t("الوضع الليلي (تعتيم)", "Night mode (dimming)"));
        p.toggle("dim_on", p.t("التعتيم", "Dimming"), Dimmer.on(c));
        p.choice("dim_level", p.t("السطوع نهارًا", "Day brightness"), "" + Dimmer.day(c), "100", "100%", "80", "80%", "60", "60%", "40", "40%", "20", "20%");
        p.choice("dim_night", p.t("الوضع الليلي", "Night"), "" + Dimmer.mode(c), "0", p.t("متوقف", "Off"), "1", p.t("يعمل", "On"), "2", p.t("في ساعات محددة", "Scheduled"));
        p.choice("dim_night_level", p.t("السطوع ليلًا", "Night brightness"), "" + Dimmer.nightLevel(c), "70", "70%", "50", "50%", "35", "35%", "20", "20%");
        p.choice("dim_warm", p.t("دفء اللون", "Warmth"), "" + Dimmer.warmth(c), "0", "0%", "20", "20%", "40", "40%", "70", "70%", "100", "100%");
        p.text("dim_from_m", p.t("يبدأ الساعة (مثال 21:00)", "Starts at (21:00)"), clock(Dimmer.from(c)));
        p.text("dim_to_m", p.t("ينتهي الساعة", "Ends at"), clock(Dimmer.to(c)));
        p.head(p.t("الضيوف", "Guests"));
        p.action("guests_on", p.t("تشغيل وضع الضيافة", "Turn guest mode on"), p.t("الخروج من وضع الضيافة يكون من التلفزيون", "Guest mode is left on the TV"));
        p.head(p.t("الرئيسية", "Home"));
        p.choice("home_style", p.t("شكل جاهز", "Ready style"), Prefs.get(c, "home_style", ""), "digital", p.t("رقمية", "Digital"), "analog", p.t("عقارب", "Analog"), "depth", p.t("عمق", "Depth"));
        p.confirm(p.t("يستبدل ترتيب الرئيسية وتصميمك الحالي", "This replaces how your home is arranged"));
        List<String> layouts = new ArrayList<>();
        for (int i = 0; i < Prefs.LAYOUTS.length; i++) { layouts.add("" + i); layouts.add(Prefs.LAYOUTS[i][p.ar ? 0 : 1]); }
        p.choice("layout", p.t("تخطيط جاهز", "Ready layout"), "" + Prefs.layout(c), layouts.toArray(new String[0]));
        p.confirm(p.t("يستبدل ترتيب الرئيسية الحالي", "This replaces how your home is arranged"));
    }

    private static String clock(int minutes) { return String.format(java.util.Locale.US, "%02d:%02d", minutes / 60, minutes % 60); }

    private static int minutes(String v) {
        if (!v.trim().matches("([01]?\\d|2[0-3]):[0-5]\\d")) return -1;
        String[] p = v.trim().split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }

    private static String screenChange(Context c, String id, String v) {
        boolean ar = L.ar(c);
        if (id.startsWith("dim_")) {
            if (!android.provider.Settings.canDrawOverlays(c)) return "!" + (ar ? "اسمح لسِدرة بالظهور فوق التطبيقات من التلفزيون" : "Allow Sidra to draw over apps on the TV");
            if (id.equals("dim_from_m") || id.equals("dim_to_m")) {
                int m = minutes(v);
                if (m < 0) return "!" + (ar ? "اكتب الوقت هكذا 21:00" : "Type the time as 21:00");
                Prefs.put(c, id, "" + m);
            } else if (id.equals("dim_on")) Prefs.put(c, id, yes(v) ? "1" : "0");
            else if (v.matches("\\d{1,3}")) Prefs.put(c, id, v);
            else return "!";
            if (!id.equals("dim_on")) Prefs.put(c, "dim_on", "1");
            new Handler(Looper.getMainLooper()).post(() -> Dimmer.apply(c));
            return null;
        }
        switch (id) {
            case "guests_on": Scenes.setGuests(c, true); break;
            case "home_style":
                if (!v.matches("digital|analog|depth")) return "!";
                HomeStyleActivity.applyStyle(c, v);
                break;
            case "layout":
                if (!v.matches("\\d") || Integer.parseInt(v) >= Prefs.LAYOUTS.length) return "!";
                Prefs.useLayout(c, Integer.parseInt(v));
                break;
            default: return "!";
        }
        refresh(c);
        return null;
    }

    // ---------- place ----------

    private static void place(Page p) throws Exception {
        Context c = p.c;
        p.title = p.t("الموقع", "Location");
        p.info(p.t("الموقع الحالي", "Current place"), Place.name(c));
        if (Cities.ready(c)) {
            p.text("search", p.t("ابحث عن مدينة", "Search for a city"), typedCity);
            for (int i = 0; i < foundCities.size(); i++) {
                Cities.Found k = foundCities.get(i);
                p.action("city:" + i, (p.ar ? k.ar : k.en) + " · " + Cities.country(k.cc, p.ar), "");
            }
        } else p.action("cities", p.t("تنزيل دليل المدن على التلفزيون", "Download the city list on the TV"), "");
        boolean custom = Place.custom(c);
        p.text("coords", p.t("الإحداثيات: خط العرض ثم الطول، مثال 30.04,31.23", "Coordinates: latitude,longitude"),
                custom ? Prefs.get(c, "lat", "") + "," + Prefs.get(c, "lng", "") : "");
    }

    private static void retime(Context c) {
        PrayerAlarm.schedule(c);
        refresh(c);
    }

    private static String placeChange(Context c, String id, String v) {
        boolean ar = L.ar(c);
        if (id.equals("search")) {
            typedCity = v.trim();
            foundCities = typedCity.length() < 2 ? new ArrayList<>() : Cities.search(c, typedCity, 12);
            return foundCities.isEmpty() ? "!" + (ar ? "لا توجد نتائج" : "Nothing found") : null;
        }
        if (id.equals("cities")) {
            new Thread(() -> { try { Library.get(c.getApplicationContext(), Cities.FILE); } catch (java.io.IOException ignored) { } }).start();
            return ar ? "بدأ التنزيل، افتح الصفحة بعد لحظات" : "Downloading, open the page again shortly";
        }
        if (id.startsWith("city:")) {
            int i = Integer.parseInt(id.substring(5));
            if (i < 0 || i >= foundCities.size()) return "!";
            Cities.Found k = foundCities.get(i);
            Prefs.put(c, "lat", "" + k.lat);
            Prefs.put(c, "lng", "" + k.lng);
            Prefs.put(c, "city_ar", k.ar);
            Prefs.put(c, "city_en", k.en);
            Prefs.put(c, "city_cc", k.cc);
            Prefs.put(c, "city_zone", k.zone);
            Prefs.put(c, "city", "custom");
            retime(c);
            return null;
        }
        if (id.equals("coords")) {
            String[] s = v.split("[,،]");
            try {
                double lat = Double.parseDouble(s[0].trim()), lng = Double.parseDouble(s[1].trim());
                if (Math.abs(lat) > 65 || Math.abs(lng) > 180) throw new NumberFormatException();
                Prefs.put(c, "lat", "" + lat);
                Prefs.put(c, "lng", "" + lng);
            } catch (RuntimeException bad) {
                return "!" + (ar ? "اكتبها هكذا 30.04,31.23" : "Type them as 30.04,31.23");
            }
            for (String k : new String[] {"city_ar", "city_en", "city_cc", "city_zone"}) Prefs.remove(c, k);
            Prefs.put(c, "city", "custom");
            retime(c);
            return null;
        }
        return "!";
    }

    // ---------- family ----------

    private static void family(Page p) throws Exception {
        Context c = p.c;
        p.title = p.t("الملفات الشخصية والرمز", "Profiles and PIN");
        if (Guard.hasPin(c)) {
            if (guarded(c)) p.text("unlock", p.t("اكتب الرمز لفتح هذه الإعدادات خمس دقائق", "Type the PIN to unlock these for five minutes"), "");
            else p.info(p.t("القفل مفتوح", "Unlocked"), p.t("لخمس دقائق", "For five minutes"));
        }
        List<String> all = Prefs.profiles(c);
        int cur = Prefs.profile(c);
        List<String> pairs = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) { pairs.add("" + i); pairs.add(all.get(i)); }
        p.choice("switch", p.t("الملف المستخدم", "Profile in use"), "" + cur, pairs.toArray(new String[0]));
        p.action("add", p.t("إضافة ملف", "Add a profile"), "");
        p.text("rename", p.t("اسم الملف المستخدم", "Name of the profile in use"), all.get(cur));
        if (cur > 0) {
            p.action("delete", p.t("حذف الملف المستخدم", "Delete the profile in use"), p.t("تُحذف إعدادات هذا الملف", "Its settings are removed"));
            if (Guard.hasPin(c)) {
                p.toggle("may_settings", p.t("يفتح الإعدادات بلا رمز", "Opens settings without the PIN"), Guard.settingsOpen(c, cur));
                p.toggle("may_edit", p.t("يغيّر ترتيب الرئيسية", "May arrange the home"), Guard.mayEdit(c, cur));
                p.toggle("enter_lock", p.t("الدخول إليه بالرمز", "Entering it asks for the PIN"), Guard.entryLocked(c, cur));
            }
        }
        p.head(p.t("رمز القفل", "PIN"));
        if (Guard.hasPin(c)) {
            p.text("pin_change", p.t("تغيير الرمز: الحالي ثم مسافة ثم الجديد", "Change: current, a space, new"), "");
            p.text("pin_off", p.t("إلغاء الرمز: اكتب الرمز الحالي", "Remove: type the current PIN"), "");
        } else p.text("pin_set", p.t("رمز جديد من 4 أرقام", "New 4 digit PIN"), "");
    }

    private static boolean currentPin(Context c, String typed) {
        if (SystemClock.elapsedRealtime() < pinWait) return false;
        if (Guard.check(c, typed)) { pinFails = 0; return true; }
        if (++pinFails >= 5) { pinFails = 0; pinWait = SystemClock.elapsedRealtime() + 5 * 60_000L; }
        return false;
    }

    private static String familyChange(Context c, String id, String v) {
        boolean ar = L.ar(c);
        String wrong = "!" + (ar ? "الرمز غير صحيح، أو محاولات كثيرة" : "Wrong PIN, or too many tries");
        int cur = Prefs.profile(c), count = Prefs.profiles(c).size();
        if (guarded(c) && !id.equals("unlock") && !id.startsWith("pin_")) return needPin(c);
        switch (id) {
            case "unlock":
                if (!currentPin(c, v.trim())) return wrong;
                unlockedUntil = SystemClock.elapsedRealtime() + 5 * 60_000L;
                break;
            case "switch":
                if (!v.matches("\\d{1,2}") || Integer.parseInt(v) >= count) return "!";
                Prefs.setProfile(c, Integer.parseInt(v));
                Brain.profileChanged(c);
                break;
            case "add": Prefs.addProfile(c); Brain.profileChanged(c); break;
            case "rename":
                if (v.trim().isEmpty()) return "!";
                Prefs.renameProfile(c, cur, v.trim().length() > 24 ? v.trim().substring(0, 24) : v.trim());
                break;
            case "delete":
                if (cur == 0) return "!";
                Prefs.deleteProfile(c, cur);
                Brain.profileChanged(c);
                break;
            case "may_settings": Guard.setSettingsOpen(c, cur, yes(v)); break;
            case "may_edit": Guard.setMayEdit(c, cur, yes(v)); break;
            case "enter_lock": Guard.setEntryLocked(c, cur, yes(v)); break;
            case "pin_set":
                if (Guard.hasPin(c) || !v.matches("\\d{4}")) return "!" + (ar ? "أربعة أرقام" : "Four digits");
                Guard.setPin(c, v);
                break;
            case "pin_change": {
                String[] s = v.trim().split("\\s+");
                if (s.length != 2 || !s[1].matches("\\d{4}")) return "!" + (ar ? "اكتب الحالي ثم مسافة ثم الجديد" : "Current, space, new");
                if (!currentPin(c, s[0])) return wrong;
                Guard.setPin(c, s[1]);
                break;
            }
            case "pin_off":
                if (!currentPin(c, v.trim())) return wrong;
                Guard.clear(c);
                break;
            default: return "!";
        }
        PhoneService.layoutFollow(c);
        refresh(c);
        return null;
    }

    // ---------- system ----------

    private static void system(Page p) throws Exception {
        Context c = p.c;
        p.title = p.t("النظام", "System");
        p.head(p.t("التحديثات", "Updates"));
        String waiting = Updater.waiting(c);
        p.info(p.t("الإصدار المثبت", "Installed version"), BuildConfig.VERSION_NAME + (waiting == null ? "" : " · " + p.t("يتوفر ", "available ") + waiting));
        p.action("check", p.t("البحث عن تحديث", "Check for an update"), "");
        if (waiting != null && !Installer.BUILT_IN) p.info(p.t("كيف تحدّثها؟", "How to update"), Installer.where(p.ar));
        else if (waiting != null) p.action("install", p.t("تنزيل التحديث وتثبيته", "Download and install"), p.t("سيطلب التلفزيون تأكيد التثبيت", "The TV will ask to confirm"));
        p.head(p.t("حجب الإعلانات (DNS)", "Ad blocking (DNS)"));
        if (AdDns.supported() && AdDns.allowed(c)) {
            String[] pairs = new String[AdDns.HOSTS.length * 2];
            for (int i = 0; i < AdDns.HOSTS.length; i++) { pairs[2 * i] = "" + i; pairs[2 * i + 1] = AdDns.name(i, p.ar); }
            p.choice("dns", p.t("الخادم", "Server"), "" + AdDns.current(c), pairs);
            p.text("dns_host", p.t("خادم آخر (اسم المضيف)", "Another server (host name)"), AdDns.current(c) < 0 ? AdDns.host(c) : "");
        } else p.info(p.t("غير مهيأ", "Not set up"), p.t("يُفعَّل مرة واحدة من التلفزيون", "It is allowed once on the TV"));
        p.head(p.t("واي فاي الضيوف", "Guest Wi-Fi"));
        p.text("wifi_name", p.t("اسم الشبكة", "Network name"), Prefs.get(c, "guest_wifi_name", ""));
        p.text("wifi_pass", p.t("كلمة المرور (8 أحرف أو أكثر، أو فارغة)", "Password (8 or more, or empty)"), Prefs.get(c, "guest_wifi_pass", ""));
        p.action("wifi_show", p.t("عرض رمز الشبكة على التلفزيون", "Show the code on the TV"), "");
        p.head(p.t("أزرار الريموت", "Remote buttons"));
        List<String> pairs = new ArrayList<>(Arrays.asList("", p.t("كما هو", "Leave it")));
        for (java.util.Map.Entry<String, String> e : Buttons.apps(c).entrySet()) { pairs.add(e.getKey()); pairs.add(e.getValue()); }
        int n = 0;
        for (java.util.Map.Entry<Integer, String> e : Buttons.all(c).entrySet())
            p.choice("button:" + e.getKey(), p.t("الزر ", "Button ") + (++n), e.getValue(), pairs.toArray(new String[0]));
        if (n == 0) p.info(p.t("لا توجد أزرار بعد", "No buttons yet"), p.t("يُتعرَّف على الزر من التلفزيون", "A button is learned on the TV"));
    }

    private static String systemChange(Context c, String id, String v) {
        boolean ar = L.ar(c);
        if (id.equals("check")) {
            Updater.peek(c, () -> { });
            return ar ? "جارٍ البحث، افتح الصفحة مرة أخرى" : "Looking, open the page again";
        }
        if (id.equals("install")) {
            if (!Installer.BUILT_IN) return Installer.where(ar);
            Updater.run(c, ar, (state, text) -> { });
            return ar ? "بدأ التنزيل، أكّد التثبيت على التلفزيون" : "Downloading, confirm on the TV";
        }
        if (id.equals("dns")) {
            if (!AdDns.supported() || !AdDns.allowed(c) || !v.matches("\\d") || Integer.parseInt(v) >= AdDns.HOSTS.length) return "!";
            AdDns.set(c, Integer.parseInt(v));
            return null;
        }
        if (id.equals("dns_host")) {
            String host = v.trim().toLowerCase(java.util.Locale.US);
            if (!AdDns.supported() || !AdDns.allowed(c) || !host.matches("[a-z0-9-]+(\\.[a-z0-9-]+)+")) return "!" + (ar ? "اسم مضيف غير صحيح" : "Not a host name");
            AdDns.custom(c, host, ok -> { });
            return ar ? "جارٍ التجربة، افتح الصفحة بعد لحظات" : "Trying it, open the page again shortly";
        }
        if (id.equals("wifi_name")) { Prefs.put(c, "guest_wifi_name", v.length() > 32 ? v.substring(0, 32) : v); return null; }
        if (id.equals("wifi_pass")) {
            if (!v.isEmpty() && (v.length() < 8 || v.length() > 63)) return "!" + (ar ? "من 8 إلى 63 حرفًا" : "8 to 63 characters");
            Prefs.put(c, "guest_wifi_pass", v);
            return null;
        }
        if (id.equals("wifi_show")) return start(c, GuestWifiActivity.class);
        if (id.startsWith("button:")) {
            int scan = Integer.parseInt(id.substring(7));
            if (!Buttons.all(c).containsKey(scan) || (!v.isEmpty() && !Buttons.apps(c).containsKey(v))) return "!";
            Buttons.set(c, scan, v);
            return null;
        }
        return "!";
    }

    private static String start(Context c, Class<?> what) {
        c.startActivity(new Intent(c, what).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        return L.ar(c) ? "فُتحت على التلفزيون" : "Opened on the TV";
    }

    // ---------- routines and rules ----------

    private static void auto(Page p) throws Exception {
        Context c = p.c;
        p.title = p.t("الروتين والقواعد", "Routines and rules");
        List<String> times = new ArrayList<>(Arrays.asList("-1", p.t("متوقف", "Off")));
        for (int q = 0; q < 96; q++) { times.add("" + q); times.add(clock(q * Routines.STEP)); }
        String[] kinds = {"morning", "evening", "quran", "sleep", "quiet"};
        p.head(p.t("الروتين اليومي", "Daily routines"));
        for (int i = 0; i < kinds.length; i++)
            p.text("routine:" + kinds[i], MyRules.doesName(p.ar, MyRules.DOES[i]) + p.t(" (وقت مثل 06:30 أو فارغ)", " (time, or empty)"),
                    Routines.at(c, kinds[i]) < 0 ? "" : clock(Routines.at(c, kinds[i]) * Routines.STEP));
        p.head(p.t("جاهزة", "Ready made"));
        for (String id : new String[] {"night", "sleep", "friday", "adhkar"}) p.toggle("recipe:" + id, Recipes.name(c, id), Recipes.on(c, id));
        p.head(p.t("في وقتها", "In their time"));
        p.toggle("moments", p.t("اقتراحات المناسبات والأذكار", "Suggest adhkar and occasions"), Moments.on(c));
        p.toggle("moments:adhkar", p.t("أذكار الصباح والمساء", "Morning and evening adhkar"), Moments.allows(c, "adhkar"));
        p.toggle("moments:kahf", p.t("سورة الكهف", "Surat Al-Kahf"), Moments.allows(c, "kahf"));
        p.toggle("moments:occasions", p.t("المناسبات", "Occasions"), Moments.allows(c, "occasions"));
        p.toggle("brain_messages", p.t("رسائل ذكاء سِدرة", "Sidra's own notes"), yes(Prefs.get(c, "brain_messages", "1")));
        p.head(p.t("قواعدي", "My rules"));
        List<MyRules.One> rules = MyRules.all(c);
        List<String> does = new ArrayList<>(), days = new ArrayList<>(Arrays.asList(
                "" + MyRules.ALL_DAYS, p.t("كل يوم", "Every day"), "62", p.t("الاثنين للجمعة", "Mon to Fri"), "65", p.t("السبت والأحد", "Sat and Sun"), "32", p.t("الجمعة", "Friday")));
        for (String d : MyRules.DOES) { does.add(d); does.add(MyRules.doesName(p.ar, d)); }
        for (int i = 0; i < rules.size(); i++) {
            MyRules.One r = rules.get(i);
            p.choice("rule_does:" + i, p.t("القاعدة ", "Rule ") + (i + 1), r.does, does.toArray(new String[0]));
            p.text("rule_time:" + i, p.t("وقتها", "Its time"), clock(r.quarter * Routines.STEP));
            p.choice("rule_days:" + i, p.t("أيامها", "Its days"), "" + r.days, days.toArray(new String[0]));
            p.action("rule_delete:" + i, p.t("حذف القاعدة ", "Delete rule ") + (i + 1), "");
        }
        if (rules.size() < 6) p.action("rule_add", p.t("إضافة قاعدة", "Add a rule"), "");
    }

    private static String autoChange(Context c, String id, String v) {
        boolean ar = L.ar(c);
        String bad = "!" + (ar ? "اكتب الوقت هكذا 06:30" : "Type the time as 06:30");
        if (id.startsWith("routine:")) {
            String kind = id.substring(8);
            if (!kind.matches("morning|evening|quran|sleep|quiet")) return "!";
            int m = v.trim().isEmpty() ? -1 : minutes(v);
            if (m < 0 && !v.trim().isEmpty()) return bad;
            Routines.set(c, kind, m < 0 ? -1 : m / Routines.STEP);
            return null;
        }
        if (id.matches("recipe:(night|sleep|friday|adhkar)")) { Recipes.set(c, id.substring(7), yes(v)); return null; }
        if (id.equals("moments")) { Prefs.put(c, "moments", yes(v) ? "1" : "0"); refresh(c); return null; }
        if (id.startsWith("moments:")) { Moments.set(c, id.substring(8), yes(v)); return null; }
        if (id.equals("brain_messages")) { Prefs.put(c, id, yes(v) ? "1" : "0"); return null; }
        if (!id.startsWith("rule_")) return "!";
        List<MyRules.One> rules = MyRules.all(c);
        if (id.equals("rule_add")) {
            if (rules.size() >= 6) return "!";
            MyRules.One r = new MyRules.One();
            r.quarter = 7 * 60 / Routines.STEP;
            r.does = MyRules.DOES[0];
            r.days = MyRules.ALL_DAYS;
            rules.add(r);
        } else {
            int i = Integer.parseInt(id.substring(id.indexOf(':') + 1));
            if (i < 0 || i >= rules.size()) return "!";
            if (id.startsWith("rule_delete")) rules.remove(i);
            else if (id.startsWith("rule_does")) {
                if (!Arrays.asList(MyRules.DOES).contains(v)) return "!";
                rules.get(i).does = v;
            } else if (id.startsWith("rule_time")) {
                int m = minutes(v);
                if (m < 0) return bad;
                rules.get(i).quarter = m / Routines.STEP;
            } else {
                if (!v.matches("\\d{1,3}") || Integer.parseInt(v) < 1 || Integer.parseInt(v) > 127) return "!";
                rules.get(i).days = Integer.parseInt(v);
            }
        }
        MyRules.save(c, rules);
        Routines.schedule(c);
        return null;
    }

    // ---------- welcome ----------

    private static void welcome(Page p) throws Exception {
        Context c = p.c;
        p.title = p.t("شاشة الترحيب", "Welcome screen");
        p.toggle("welcome_on", p.t("تظهر عند التشغيل", "Shown at start"), yes(onOff(c, "welcome_on", "1")));
        p.choice("welcome_secs", p.t("مدتها", "How long"), Prefs.get(c, "welcome_secs", "3"), "2", "2", "3", "3", "5", "5");
        p.text("welcome_ar", p.t("السطر الأول بالعربية", "First line, Arabic"), Prefs.get(c, "welcome_ar", ""));
        p.text("welcome2_ar", p.t("السطر الثاني بالعربية", "Second line, Arabic"), Prefs.get(c, "welcome2_ar", ""));
        p.text("welcome_en", p.t("السطر الأول بالإنجليزية", "First line, English"), Prefs.get(c, "welcome_en", ""));
        p.text("welcome2_en", p.t("السطر الثاني بالإنجليزية", "Second line, English"), Prefs.get(c, "welcome2_en", ""));
        p.toggle("welcome_sub", p.t("السطر الثاني", "Show the second line"), yes(Prefs.get(c, "welcome_sub", "1")));
        p.toggle("welcome_logo", p.t("الشعار", "Show the logo"), yes(Prefs.get(c, "welcome_logo", "1")));
        p.toggle("welcome_anim", p.t("الحركة", "Animation"), yes(Prefs.get(c, "welcome_anim", "1")));
        p.action("preview", p.t("عرضها على التلفزيون", "Show it on the TV"), "");
        p.action("pick", p.t("اختيار صورتها على التلفزيون", "Choose its picture on the TV"), "");
        p.action("arrange", p.t("ترتيب عناصرها على التلفزيون", "Arrange it on the TV"), "");
        p.action("restore", p.t("استعادة شاشة الترحيب الأصلية", "Restore the original"), p.t("تُمسح نصوصك وصورتك", "Your lines and picture are removed"));
    }

    private static String welcomeChange(Context c, String id, String v) {
        if (id.matches("welcome_(on|sub|logo|anim)")) Prefs.put(c, id, yes(v) ? "1" : "0");
        else if (id.equals("welcome_secs") && v.matches("2|3|5")) Prefs.put(c, id, v);
        else if (id.matches("welcome2?_(ar|en)")) {
            if (v.trim().isEmpty()) Prefs.remove(c, id); else Prefs.put(c, id, v.length() > 60 ? v.substring(0, 60) : v);
        } else if (id.equals("preview")) return start(c, WelcomeActivity.class);
        else if (id.equals("pick") || id.equals("arrange")) {
            c.startActivity(new Intent(c, WelcomeActivity.class).putExtra(id, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return L.ar(c) ? "فُتحت على التلفزيون" : "Opened on the TV";
        } else if (id.equals("restore")) WelcomeActivity.restore(c);
        else return "!";
        return null;
    }

    // ---------- content ----------

    private static void content(Page p) throws Exception {
        Context c = p.c;
        p.title = p.t("التنزيلات والألبومات", "Downloads and photo sets");
        p.open("sheikhs:ibtihal", p.t("الابتهالات حسب المنشد", "Ibtihalat by munshid"), p.t("استماع وتنزيل", "Play and download"));
        p.open("sheikhs:quran", p.t("تلاوات حسب القارئ", "Recitations by reciter"), p.t("استماع وتنزيل", "Play and download"));
        p.head(p.t("ألبومات الصور", "Photo sets"));
        List<String> sets = PhotoSets.all(c);
        p.action("set_new:", p.t("ألبوم جديد من الصور المرسلة من الهاتف", "New set from the photos sent from the phone"), "");
        if (sets.isEmpty()) p.info(p.t("لا توجد ألبومات", "No sets yet"), "");
        for (String s : sets) {
            p.text("set_name:" + s, p.t("ألبوم (", "Set (") + PhotoSets.files(c, s).size() + p.t(" صورة)", " pictures)"), PhotoSets.name(c, s));
            p.action("set_use:" + s, p.t("اجعله خلفية الرئيسية", "Use as home background"), "");
            p.action("set_delete:" + s, p.t("حذف الألبوم", "Delete the set"), p.t("تُحذف صوره من التلفزيون", "Its pictures are removed"));
        }
        p.head(p.t("التنزيلات", "Downloads"));
        List<Storage.Item> items = Storage.downloads(c);
        if (items.isEmpty()) p.info(p.t("لا توجد تنزيلات", "Nothing downloaded"), "");
        for (Storage.Item i : items)
            p.action("delete:" + i.name, p.t("حذف: ", "Delete: ") + i.name + " · " + android.text.format.Formatter.formatShortFileSize(c, i.bytes), p.t("لا يمكن التراجع", "This cannot be undone"));
    }

    private static List<Ibtihal.Sheikh> library(Context c, String which) throws Exception {
        return "quran".equals(which) ? QuranLib.load(c) : Ibtihal.load(c);
    }

    private static void sheikhs(Page p, String which) throws Exception {
        p.title = "quran".equals(which) ? p.t("القراء", "Reciters") : p.t("المنشدون", "Munshids");
        for (Ibtihal.Sheikh s : library(p.c, which)) p.open("sheikh:" + which + ":" + s.id, s.name, s.tracks.size() + p.t(" مقطع", " tracks"));
    }

    private static Ibtihal.Sheikh sheikhOf(Context c, String arg) throws Exception {
        int colon = arg.indexOf(':');
        if (colon < 0) return null;
        for (Ibtihal.Sheikh s : library(c, arg.substring(0, colon))) if (s.id.equals(arg.substring(colon + 1))) return s;
        return null;
    }

    private static void sheikh(Page p, String arg) throws Exception {
        Ibtihal.Sheikh s = sheikhOf(p.c, arg);
        if (s == null) return;
        p.title = s.name;
        for (int i = 0; i < s.tracks.size(); i++) {
            Ibtihal.Track t = s.tracks.get(i);
            Integer at = Ibtihal.progress(t);
            String state = Ibtihal.has(p.c, t) ? p.t("على الجهاز", "On the TV") : at == null ? "" : at < 0 ? p.t("في الانتظار", "Waiting") : at + "%";
            p.choice("track:" + i, t.title + (state.isEmpty() ? "" : " · " + state), "",
                    "play", p.t("تشغيل", "Play"), Ibtihal.has(p.c, t) ? "delete" : "download", Ibtihal.has(p.c, t) ? p.t("حذف", "Delete") : p.t("تنزيل", "Download"));
        }
    }

    private static String contentChange(Context c, String page, String id, String v) throws Exception {
        boolean ar = L.ar(c);
        if (page.startsWith("sheikh:")) {
            Ibtihal.Sheikh s = sheikhOf(c, page.substring(7));
            int i = id.startsWith("track:") ? Integer.parseInt(id.substring(6)) : -1;
            if (s == null || i < 0 || i >= s.tracks.size()) return "!";
            Ibtihal.Track t = s.tracks.get(i);
            if (v.equals("play")) {
                new Handler(Looper.getMainLooper()).post(() -> IbtihalPlayer.play(c, s.tracks, i));
                return ar ? "يعمل على التلفزيون" : "Playing on the TV";
            }
            if (v.equals("download")) { Ibtihal.download(c, t); return ar ? "بدأ التنزيل" : "Downloading"; }
            if (v.equals("delete")) return Ibtihal.file(c, t).delete() ? null : "!";
            return "!";
        }
        int colon = id.indexOf(':');
        if (colon < 0) return "!";
        String what = id.substring(0, colon), key = id.substring(colon + 1);
        if (what.equals("delete")) {
            for (Storage.Item i : Storage.downloads(c)) if (i.name.equals(key)) {
                for (File f : i.files) f.delete();
                return null;
            }
            return "!";
        }
        if (what.equals("set_new")) {
            File[] sent = Library.mine(c).listFiles();
            if (sent == null || sent.length == 0) return "!" + (ar ? "أرسل صورًا من الهاتف أولًا" : "Send photos from the phone first");
            String fresh = String.valueOf(System.currentTimeMillis() / 1000);
            int n = 0;
            for (File f : sent) if (f.isFile() && n < 60) PhotoSets.add(c, fresh, (n++) + "_" + f.getName(), copyOf(c, f));
            PhotoSets.rename(c, fresh, ar ? "من الهاتف" : "From the phone");
            return null;
        }
        if (!PhotoSets.all(c).contains(key)) return "!";
        if (what.equals("set_name")) PhotoSets.rename(c, key, v.length() > 30 ? v.substring(0, 30) : v);
        else if (what.equals("set_delete")) {
            PhotoSets.delete(c, key);
            if (("set:" + key).equals(Backdrop.chosen(c))) Prefs.put(c, "bg_source", "builtin");
            refresh(c);
        }
        else if (what.equals("set_use")) {
            Prefs.put(c, "bg_source", "set:" + key);
            Prefs.put(c, "bg_stamp", String.valueOf(System.currentTimeMillis()));
            refresh(c);
            if (DepthScenes.active(c, DepthScenes.HOME) != null)
                return ar ? "حُفظت، وستظهر في الرئيسية عند إيقاف مشهد العمق" : "Saved; it shows on the home screen once the depth scene is off";
        } else return "!";
        return null;
    }

    /** PhotoSets.add moves what it is given, so it gets a copy */
    private static File copyOf(Context c, File f) throws java.io.IOException {
        File out = new File(c.getCacheDir(), "set_" + f.getName());
        java.nio.file.Files.copy(f.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        return out;
    }

    // ---------- control centre ----------

    private static void control(Page p) throws Exception {
        Context c = p.c;
        p.title = p.t("مركز التحكم", "Control centre");
        List<String> gear = new ArrayList<>(Arrays.asList("", p.t("إعدادات سِدرة", "Sidra settings"), "android", p.t("إعدادات أندرويد", "Android settings")));
        if (DeviceStatus.makerSettings(c) != null) { gear.add("device"); gear.add(p.t("إعدادات الجهاز", "This TV\'s settings")); }
        p.choice("gear", p.t("زر الترس يفتح", "The cog opens"), Prefs.get(c, "gear", ""), gear.toArray(new String[0]));
        for (int row : PanelLayout.order(c)) {
            String name = PanelLayout.ROWS[row][p.ar ? 0 : 1];
            p.head(name);
            if (row != PanelLayout.COG) p.toggle("show:" + row, p.t("يظهر", "Shown"), !PanelLayout.hidden(c, row));
            p.action("up:" + row, p.t("قدّم: ", "Move up: ") + name, "");
            p.action("down:" + row, p.t("أخّر: ", "Move down: ") + name, "");
        }
        p.action("reset", p.t("الترتيب الأصلي", "Original order"), "");
    }

    private static String controlChange(Context c, String id, String v) {
        if (id.equals("gear")) {
            if (!v.matches("|android|device")) return "!";
            Prefs.put(c, "gear", v);
            return null;
        }
        if (id.equals("reset")) { PanelLayout.restore(c); return null; }
        int colon = id.indexOf(':');
        if (colon < 0) return "!";
        int row = Integer.parseInt(id.substring(colon + 1));
        if (row < 0 || row >= PanelLayout.ROWS.length) return "!";
        if (id.startsWith("show")) { if (yes(v) == PanelLayout.hidden(c, row)) PanelLayout.toggle(c, row); }
        else PanelLayout.move(c, row, id.startsWith("up") ? -1 : 1);
        return null;
    }

    // ---------- more ----------

    private static void more(Page p) throws Exception {
        Context c = p.c;
        p.title = p.t("المزيد", "More");
        p.head(p.t("مدة بقاء التنبيه (ثوانٍ)", "How long an alert stays (seconds)"));
        for (String kind : new String[] {"alert_pre", "alert_iqama"})
            p.choice(kind + "_secs", kind.equals("alert_pre") ? p.t("تنبيه ما قبل الأذان", "Before the adhan") : p.t("تنبيه الإقامة", "Iqama"),
                    Prefs.get(c, kind + "_secs", "" + PrayerAlarm.seconds(c)), "5", "5", "10", "10", "15", "15", "20", "20", "30", "30", "45", "45", "60", "60");
        p.head(p.t("خلطة الأصوات", "Sound mix"));
        p.action("mix_play", p.t("تشغيل خلطتك", "Play your mix"), "");
        p.action("mix_stop", p.t("إيقاف الخلطة", "Stop the mix"), "");
        p.head(p.t("جلسة العائلة", "Family sitting"));
        p.choice("gathering_every", p.t("تنبيه المرحلة (دقائق)", "Stage reminder (minutes)"), Prefs.get(c, "gathering_every", "0"), "0", p.t("بلا", "Off"), "5", "5", "10", "10");
        List<String> stories = new ArrayList<>();
        for (int i = 0; i < MajlisActivity.STORIES.length; i++) { stories.add("" + i); stories.add((String) MajlisActivity.STORIES[i][p.ar ? 1 : 2]); }
        p.choice("gathering_story", p.t("قصة المجلس", "The story"), Prefs.get(c, "gathering_story", "0"), stories.toArray(new String[0]));
        List<String> sets = new ArrayList<>(Arrays.asList("", p.t("بلا", "None")));
        for (String s : PhotoSets.all(c)) { sets.add(s); sets.add(PhotoSets.name(c, s)); }
        if (sets.size() > 2) {
            p.head(p.t("صور الأجواء", "Pictures of the atmospheres"));
            for (int i = 0; i < Atmosphere.IDS.length; i++)
                p.choice("atmo_set_" + Atmosphere.IDS[i], (p.ar ? Atmosphere.AR : Atmosphere.EN)[i], Prefs.get(c, "atmo_set_" + Atmosphere.IDS[i], ""), sets.toArray(new String[0]));
        }
    }

    private static String moreChange(Context c, String id, String v) {
        boolean ar = L.ar(c);
        if (id.matches("alert_(pre|iqama)_secs") && v.matches("5|10|15|20|30|45|60")) Prefs.put(c, id, v);
        else if (id.equals("mix_play")) {
            if (MixPlayer.saved(c).isEmpty()) return "!" + (ar ? "لا توجد خلطة محفوظة" : "No mix saved yet");
            new Handler(Looper.getMainLooper()).post(() -> startMix(c));
        } else if (id.equals("mix_stop")) new Handler(Looper.getMainLooper()).post(PhoneExtra::stopMix);
        else if (id.equals("gathering_every") && v.matches("0|5|10")) Prefs.put(c, id, v);
        else if (id.equals("gathering_story") && v.matches("\\d{1,2}") && Integer.parseInt(v) < MajlisActivity.STORIES.length) Prefs.put(c, id, v);
        else if (id.startsWith("atmo_set_") && Arrays.asList(Atmosphere.IDS).contains(id.substring(9)) && (v.isEmpty() || PhotoSets.all(c).contains(v))) {
            Prefs.put(c, id, v);
            Atmosphere.changed(c);
        } else return "!";
        return null;
    }

    // ---------- pages, messages, occasions ----------

    private static final Object[][] OPEN = {
        {"quiz", "المسابقة", "Quiz", QuizActivity.class},
        {"learn", "نتعلّم", "Learn", LearnActivity.class},
        {"gathering", "جلسة العائلة", "Gathering", GatheringActivity.class},
        {"majlis", "المجلس", "Majlis", MajlisActivity.class},
        {"ramadan", "رمضان والإمساكية", "Ramadan", RamadanActivity.class},
        {"adhkar", "الأذكار والأحاديث", "Adhkar and hadith", AdhkarActivity.class},
        {"husn", "الأذكار الصوتية", "Adhkar to hear", HusnActivity.class},
        {"mixer", "خلطة الأصوات", "Sound mixer", MixerActivity.class},
        {"gallery", "المعرض", "Gallery", GalleryActivity.class},
        {"setup", "إعداد الجهاز والتراجع عن التنظيف", "Device setup and cleanup undo", SetupActivity.class},
    };

    private static void pages(Page p) throws Exception {
        Context c = p.c;
        p.title = p.t("صفحات ورسائل ومناسبات", "Pages, messages and occasions");
        p.head(p.t("فتح على التلفزيون", "Open on the TV"));
        for (Object[] o : OPEN) p.action("open:" + o[0], (String) o[p.ar ? 1 : 2], "");
        p.head(p.t("المناسبات", "Occasions"));
        java.time.LocalDate today = java.time.LocalDate.now();
        Occasions.Next next = Occasions.next(c, today, false), ramadan = Occasions.ramadan(c, today);
        if (next != null) p.info(next.name, p.t("بعد ", "in ") + next.days + p.t(" يوم", " days"));
        if (ramadan != null) p.info(p.t("رمضان", "Ramadan"), p.t("بعد ", "in ") + ramadan.days + p.t(" يوم", " days"));
        p.head(p.t("الرسائل المجدولة", "Scheduled messages"));
        List<Messages.Line> waiting = Messages.scheduled(c);
        if (waiting.isEmpty()) p.info(p.t("لا توجد رسائل مجدولة", "Nothing scheduled"), "");
        for (Messages.Line m : waiting) p.action("cancel:" + m.id, p.t("إلغاء: ", "Cancel: ") + m.name + " · " + m.text, "");
        p.head(p.t("سجل الرسائل", "Message log"));
        List<String[]> log = Messages.history(c);
        if (log.isEmpty()) p.info(p.t("لا يوجد سجل", "Empty"), "");
        for (String[] l : log) p.info(android.text.TextUtils.join(" · ", l), "");
    }

    private static String pagesChange(Context c, String id) {
        if (id.startsWith("open:")) {
            for (Object[] o : OPEN) if (id.substring(5).equals(o[0])) return start(c, (Class<?>) o[3]);
            return "!";
        }
        if (id.startsWith("cancel:")) { Messages.cancel(c, Integer.parseInt(id.substring(7))); return null; }
        return "!";
    }

    // ---------- writing ----------

    /** the phone's keyboard may type Arabic or Persian digits */
    private static String latin(String v) {
        StringBuilder b = new StringBuilder(v.length());
        for (char ch : v.toCharArray()) {
            if (ch >= '\u0660' && ch <= '\u0669') b.append((char) ('0' + ch - '\u0660'));
            else if (ch >= '\u06f0' && ch <= '\u06f9') b.append((char) ('0' + ch - '\u06f0'));
            else b.append(ch);
        }
        return b.toString();
    }

    private static String change(Context c, String page, String id, String v) throws Exception {
        if (id.matches("dim_from_m|dim_to_m|coords|unlock|pin_\\w+|routine:\\w+|rule_time:\\d+")) v = latin(v);
        int colon = page.indexOf(':');
        String kind = colon < 0 ? page : page.substring(0, colon);
        switch (kind) {
            case "app": return appChange(c, page.substring(colon + 1), id, v);
            case "screen": return screenChange(c, id, v);
            case "place": return placeChange(c, id, v);
            case "family": return familyChange(c, id, v);
            case "system": return systemChange(c, id, v);
            case "auto": return autoChange(c, id, v);
            case "welcome": return welcomeChange(c, id, v);
            case "content": case "sheikh": return contentChange(c, page, id, v);
            case "pages": return pagesChange(c, id);
            case "control": return controlChange(c, id, v);
            case "more": return moreChange(c, id, v);
            default: return "!";
        }
    }
}
