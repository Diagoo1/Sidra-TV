package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * «TV setup»: Sidra sets itself up from the TV, with no computer. It talks to the TV's own debugging service (AdbSelf), asks the person's OK once
 * on the TV, then grants its permissions, switches on the arrows service, makes itself the home and speeds the TV up. Then it goes through the installed
 * apps and asks what to keep, turn off (reversible) or, for apps the person installed, remove.
 */
public class SetupActivity extends Activity {
    private static final String PKG = "com.sidra.tv", SERVICE = "com.sidra.tv/com.sidra.tv.RemoteAccess";
    private static final Pattern PROTECTED = Pattern.compile("^(android|com\\.android\\..*|com\\.google\\.android\\.(gms|gsf|webview|permissioncontroller|packageinstaller|inputmethod.*|tvlauncher|tts|tv.*)|com\\.sidra\\.tv|com\\.google\\.android\\.apps\\.tv\\..*)$");
    /** system parts that must never be offered, even though they have an icon */
    private static final Pattern RISKY = Pattern.compile("(?i).*(factory|setting|menu|launcher|fota|inputmethod|keyboard|bluetooth|remote|tvui|tvinput|\\.tv\\.service|rmservice).*");
    private static final String LEDGER = "setup_disabled";
    private static final int KEEP = 0, OFF = 1, REMOVE = 2;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean ar, busy;
    private float u;
    private LinearLayout box;
    private TextView info;
    private final List<TextView> marks = new ArrayList<>();
    private Backdrop bd;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }
    private String t(String a, String e) { return ar ? a : e; }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        bd = new Backdrop(this, 10 * 60_000L);
        root.addView(bd, new FrameLayout.LayoutParams(-1, -1));
        View scrim = new View(this);
        scrim.setBackgroundColor(0x1F000000);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        GlassCard card = new GlassCard(this, px(48));
        card.source = bd;
        card.tintColor = 0x261A1C24;   // one glass everywhere: the home cards'
        card.even = true;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(px(48), px(40), px(48), px(32));
        box = card;
        root.addView(card, new FrameLayout.LayoutParams(px(1000), -2, Gravity.CENTER));
        setContentView(root);
        home();
    }

    @Override protected void onStart() { super.onStart(); bd.start(); }
    @Override protected void onStop() { bd.stop(); super.onStop(); }
    @Override public void onBackPressed() { if (busy) return; finish(); }

    // ---------- pages ----------
    private void home() {
        page(1000, false);
        marks.clear();
        box.addView(heading(t("إعداد تلفزيوني", "TV setup")));
        box.addView(note(24, Glass.SUB, t("الصلاحيات وخدمة الأسهم والتسريع، وسِدرة بدل الواجهة القديمة، ثم تختار ماذا تفعل بكل تطبيق.", "Permissions, arrows, speed-up, and Sidra in place of the old home screen, then you choose what happens to each app.")), below(10));

        String[] steps = {t("الاتصال بتصحيح الأخطاء في التلفزيون", "Connect to the TV's debugging"), t("الصلاحيات", "Permissions"), t("خدمة الأسهم لباقي التطبيقات", "Arrows service for other apps"), t("الشاشة الرئيسية", "Home screen"), t("تسريع الحركات", "Faster animations")};
        for (int i = 0; i < steps.length; i++) {
            TextView m = tv(27, 0xB3FFFFFF, Fonts.medium(this));
            m.setText("○   " + steps[i]);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
            mp.topMargin = px(i == 0 ? 28 : 16);
            mp.setMarginStart(px(24));
            box.addView(m, mp);
            marks.add(m);
        }
        info = note(22, 0xFFF0D79A, t("قبل البدء: فعّل «تصحيح أخطاء USB» من خيارات المطوّر، واختر «السماح دائماً» حين يسألك التلفزيون.", "Before you start: turn on USB debugging in Developer options, and choose Always allow when the TV asks."));
        box.addView(info, below(26));
        View start = button(t("ابدأ الإعداد", "Start setup"), true, this::runSetup);
        box.addView(buttons(start, button(t("نمط الواجهة", "Home style"), false, () -> startActivity(new android.content.Intent(this, HomeStyleActivity.class))), button(t("تنظيف التطبيقات", "Clean up apps"), false, this::appsPage), button(t("تراجع", "Undo"), false, this::undo)), below(22));
        start.requestFocus();
    }

    // ---------- the pieces every page is made of ----------
    /** empties the window and sizes it: as tall as its content, or the whole screen for a long list */
    private void page(int width, boolean tall) {
        box.removeAllViews();
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(width), tall ? -1 : -2, Gravity.CENTER);
        lp.topMargin = lp.bottomMargin = px(40);
        box.setLayoutParams(lp);
    }

    private TextView heading(String text) {
        TextView h = tv(44, Glass.TEXT, Fonts.bold(this));
        h.setText(text);
        h.setGravity(Gravity.CENTER);
        return h;
    }

    private TextView note(float size, int color, String text) {
        TextView n = tv(size, color, Fonts.regular(this));
        n.setText(text);
        n.setGravity(Gravity.CENTER);
        n.setLineSpacing(0, 1.15f);
        return n;
    }

    private LinearLayout.LayoutParams below(float gap) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = px(gap);
        return p;
    }

    /** equal buttons side by side, with room around each for the focused one to grow without being cut */
    private LinearLayout buttons(View... all) {
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, px(8), 0, px(8));
        row.setClipChildren(false);
        row.setClipToPadding(false);
        for (View b : all) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(260), px(72));
            l.setMargins(px(14), 0, px(14), 0);
            row.addView(b, l);
        }
        return row;
    }

    private void mark(int i, String text, int state) {
        TextView m = marks.get(i);
        m.setText((state == 0 ? "…   " : state == 1 ? "✓   " : state == 2 ? "✗   " : "○   ") + text);
        m.setTextColor(state == 0 ? 0xFFF0D79A : state == 1 ? 0xFF6FE39A : state == 2 ? 0xFFFF7A7F : 0xB3FFFFFF);
        m.animate().cancel();
        if (m.isShown() && !Access.reduced(this)) {
            m.setAlpha(0.68f);
            m.setTranslationY(3f * getResources().getDisplayMetrics().density);
            m.animate().alpha(1f).translationY(0f).setDuration(220).start();
        } else {
            m.setAlpha(1f);
            m.setTranslationY(0f);
        }
    }

    private void say(final String s) { ui.post(() -> { if (info != null) info.setText(s); }); }
    private void mk(final int i, final String s, final int st) { ui.post(() -> mark(i, s, st)); }

    // ---------- the setup ----------
    private AdbSelf open(final String waitText) {
        try {
            return AdbSelf.connect(this, 90_000, () -> say(waitText));
        } catch (java.io.IOException e) {
            String m = e.getMessage();
            say("closed".equals(m) ? t("التصحيح مغلق. فعّل «تصحيح أخطاء USB» (وبعضها «ADB عبر الشبكة») من خيارات المطوّر ثم أعد المحاولة.", "Debugging is off. Turn on USB debugging (on some TVs also Network ADB) in Developer options, then try again.")
                    : "refused".equals(m) ? t("لم يُسمح بالتصحيح على التلفزيون. أعد المحاولة واختر «السماح دائماً».", "Debugging was not allowed on the TV. Try again and choose Always allow.")
                    : t("لم يرد التلفزيون. أعد المحاولة.", "The TV did not answer. Try again."));
            return null;
        }
    }

    private void runSetup() {
        if (busy) return;
        busy = true;
        for (int i = 0; i < marks.size(); i++) mark(i, ((TextView) marks.get(i)).getText().toString().substring(4), 3);
        new Thread(() -> {
            AdbSelf a = null;
            try {
                mk(0, t("الاتصال بتصحيح الأخطاء في التلفزيون", "Connect to the TV's debugging"), 0);
                a = open(t("الآن يظهر على التلفزيون «السماح بتصحيح USB؟». اختر «السماح دائماً» ثم OK.", "The TV now shows 'Allow USB debugging?'. Choose Always allow, then OK."));
                if (a == null) { mk(0, t("الاتصال بتصحيح الأخطاء في التلفزيون", "Connect to the TV's debugging"), 2); return; }
                mk(0, t("متصل بتصحيح الأخطاء", "Connected to debugging"), 1);

                mk(1, t("الصلاحيات", "Permissions"), 0);
                for (String c : new String[] {"appops set " + PKG + " SYSTEM_ALERT_WINDOW allow", "appops set " + PKG + " REQUEST_INSTALL_PACKAGES allow", "appops set " + PKG + " SCHEDULE_EXACT_ALARM allow", "pm grant " + PKG + " android.permission.POST_NOTIFICATIONS", "dumpsys deviceidle whitelist +" + PKG, "pm grant " + PKG + " android.permission.WRITE_SECURE_SETTINGS", "cmd notification allow_listener " + PKG + "/" + PKG + ".Keeper"}) a.shell(c);
                mk(1, t("تم منح الصلاحيات (العرض فوق التطبيقات، التحديثات، التنبيهات، البطارية، ثبات الأذان)", "Permissions granted (overlay, updates, alarms, battery, reminders)"), 1);

                mk(2, t("خدمة الأسهم لباقي التطبيقات", "Arrows service for other apps"), 0);
                String cur = a.shell("settings get secure enabled_accessibility_services").trim();
                if (!cur.contains(SERVICE)) {
                    a.shell("settings put secure enabled_accessibility_services '" + (cur.isEmpty() || cur.equals("null") ? SERVICE : cur + ":" + SERVICE) + "'");
                    a.shell("settings put secure accessibility_enabled 1");
                }
                mk(2, t("خدمة الأسهم تعمل", "Arrows service is on"), 1);

                mk(3, t("الشاشة الرئيسية", "Home screen"), 0);
                int old = takeHome(a);
                if (old == WIFI_AT_RISK) mk(3, t("لم تتغير الواجهة: انسَ شبكة الواي فاي من الإعدادات، اتصل بها من جديد، ثم أعد الإعداد", "Home not changed: forget the Wi-Fi in Settings, connect again, then run setup again"), 2);
                else if (old == REFUSED) mk(3, t("لم يقبل التلفزيون تغيير الواجهة، فبقيت كما كانت", "The TV did not accept the new home screen, so it was left as it was"), 2);
                else mk(3, old == 0 ? t("سِدرة هي الشاشة الرئيسية", "Sidra is the home screen") : t("سِدرة هي الشاشة الرئيسية، وعُطّلت الواجهة القديمة", "Sidra is the home screen, and the old one is off"), 1);

                mk(4, t("تسريع الحركات", "Faster animations"), 0);
                for (String k : new String[] {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}) a.shell("settings put global " + k + " 0.5");
                mk(4, L.digits(this, t("الحركات أسرع (٠٫٥×)", "Animations faster (0.5x)")), 1);
                say(t("انتهى الإعداد. الآن نراجع التطبيقات المثبتة…", "Setup done. Now let's go through the installed apps…"));
                ui.postDelayed(() -> { if (!isFinishing() && !isDestroyed()) appsPage(); }, 3000);
            } catch (java.io.IOException e) {
                say(t("انقطع الاتصال أثناء الإعداد. أعد المحاولة.", "The connection dropped during setup. Try again."));
            } finally {
                if (a != null) a.close();
                AdbSelf.forgetKey(this);
                busy = false;
            }
        }, "sidra-setup").start();
    }

    private static final String HOME_QUERY = " -a android.intent.action.MAIN -c android.intent.category.HOME";
    /** home screens that must stay: Android's last resort, the settings, CVTE boards */
    private static final Pattern KEEP_HOME = Pattern.compile("^(android|com\\.sidra\\..*|com\\.cvte\\..*|.*settings.*)$");
    /** setup wizards claim Home too (Google TV), and one may own the saved Wi-Fi network */
    private static final Pattern WIZARD = Pattern.compile(".*(setup|wraith|provision).*");
    private static final int REFUSED = -1, WIFI_AT_RISK = -2;

    /** whether pressing Home opens Sidra */
    private boolean homeIsSidra(AdbSelf a) throws IOException {
        return a.shell("cmd package resolve-activity --brief" + HOME_QUERY).contains(PKG + "/");
    }

    private void claimHome(AdbSelf a) throws IOException {
        a.shell("cmd role add-role-holder --user 0 android.app.role.HOME " + PKG);
        a.shell("cmd package set-home-activity " + PKG + "/.MainActivity");
    }

    /**
     * Makes the Home button mean Sidra. Where the maker's launcher outranks every other app (Google TV), it has to be turned off first,
     * and then so does the setup wizard behind it, unless the Wi-Fi in use belongs to that wizard. If Home still does not open Sidra,
     * everything is switched back on. Returns how many were turned off, REFUSED or WIFI_AT_RISK.
     */
    private int takeHome(AdbSelf a) throws IOException {
        List<String> launchers = new ArrayList<>(), wizards = new ArrayList<>(), off = new ArrayList<>();
        for (String l : a.shell("cmd package query-activities --brief" + HOME_QUERY).split("\n")) {
            l = l.trim();
            int slash = l.indexOf('/');
            if (slash <= 0 || l.contains(" ")) continue;
            String p = l.substring(0, slash);
            List<String> into = WIZARD.matcher(p).matches() ? wizards : launchers;
            if (!KEEP_HOME.matcher(p).matches() && !into.contains(p)) into.add(p);
        }
        // on some Google TVs the remote's app buttons crash without the stock launcher
        if (a.shell("pm path com.smartdevice.global.service").contains("package:")) launchers.remove("com.google.android.apps.tv.launcherx");
        claimHome(a);
        for (String p : launchers) if (a.shell("pm disable-user --user 0 " + p).contains("disabled")) off.add(p);
        claimHome(a);
        boolean wifi = false;
        if (!homeIsSidra(a)) {
            for (String p : wizards) {
                if (!safeForWifi(a, p)) wifi = true;
                else if (a.shell("pm disable-user --user 0 " + p).contains("disabled")) off.add(p);
            }
            claimHome(a);
        }
        if (!homeIsSidra(a)) {
            for (String p : off) a.shell("pm enable --user 0 " + p);
            return wifi ? WIFI_AT_RISK : REFUSED;
        }
        if (!off.isEmpty()) {
            String ledger = Prefs.get(this, LEDGER, "");
            Prefs.put(this, LEDGER, (ledger.isEmpty() ? "" : ledger + ",") + android.text.TextUtils.join(",", off));   // so Undo brings them back
        }
        return off.size();
    }

    /** Android forgets a Wi-Fi network when the app that saved it is turned off: true only if the one in use is not this app's */
    private boolean safeForWifi(AdbSelf a, String pkg) throws IOException {
        String dump = a.shell("dumpsys wifi | grep -E 'mWifiInfo|ID: [0-9]+ SSID|cname='");
        if (!dump.contains("cname=" + pkg)) return true;
        java.util.regex.Matcher now = Pattern.compile("mWifiInfo.*Net ID: (-?\\d+)").matcher(dump);
        if (!now.find() || now.group(1).equals("-1")) return a.shell("ip route").contains("dev eth");   // on a cable
        java.util.regex.Matcher saved = Pattern.compile("\\bID: " + now.group(1) + " SSID[\\s\\S]*?cname=(\\S+)").matcher(dump);
        return saved.find() && !saved.group(1).equals(pkg);
    }

    private void undo() {
        if (busy) return;
        busy = true;
        new Thread(() -> {
            AdbSelf a = null;
            try {
                a = open(t("اختر «السماح دائماً» على التلفزيون.", "Choose Always allow on the TV."));
                if (a == null) return;
                String ledger = Prefs.get(this, LEDGER, "");
                int n = 0;
                for (String p : ledger.split(",")) if (!p.isEmpty()) { a.shell("pm enable --user 0 " + p); n++; }
                Prefs.put(this, LEDGER, "");
                for (String k : new String[] {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}) a.shell("settings put global " + k + " 1");
                String cur = a.shell("settings get secure enabled_accessibility_services").trim();
                if (cur.contains(SERVICE)) {
                    StringBuilder v = new StringBuilder();
                    for (String s : cur.split(":")) if (!s.equals(SERVICE) && !s.isEmpty()) v.append(v.length() > 0 ? ":" : "").append(s);
                    a.shell(v.length() == 0 ? "settings delete secure enabled_accessibility_services" : "settings put secure enabled_accessibility_services '" + v + "'");
                }
                say(t("تم التراجع: أُعيد تفعيل " + n + " تطبيق، والحركات عادية، وخدمة الأسهم متوقفة.", "Undone: " + n + " apps turned back on, animations normal, arrows service off."));
            } catch (java.io.IOException e) {
                say(t("انقطع الاتصال. أعد المحاولة.", "The connection dropped. Try again."));
            } finally {
                if (a != null) a.close();
                AdbSelf.forgetKey(this);
                busy = false;
            }
        }, "sidra-undo").start();
    }

    // ---------- the installed apps: keep, turn off or remove ----------
    private static final class App {
        final String pkg, label, note;
        final boolean removable;   // installed by the person, not part of the TV
        int choice;
        App(String pkg, String label, String note, boolean removable, int choice) { this.pkg = pkg; this.label = label; this.note = note; this.removable = removable; this.choice = choice; }
    }

    /** assets/debloat.txt: package → what it is, in the person's language */
    private Map<String, String> recommended() {
        Map<String, String> m = new LinkedHashMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(getAssets().open("debloat.txt"), StandardCharsets.UTF_8))) {
            for (String l; (l = in.readLine()) != null; ) {
                String[] p = l.split("\\|");
                if (!l.startsWith("#") && p.length == 3) m.put(p[0].trim(), p[ar ? 1 : 2].trim());
            }
        } catch (IOException ignored) { }
        return m;
    }

    /** what is installed and switched on: the ones we recommend turning off first, then the apps the person can see */
    private List<App> installed() {
        PackageManager pm = getPackageManager();
        Map<String, String> known = recommended();
        List<App> first = new ArrayList<>(), rest = new ArrayList<>();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            String p = ai.packageName;
            if (!ai.enabled || p.startsWith(PKG)) continue;
            boolean system = (ai.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            String label = String.valueOf(pm.getApplicationLabel(ai));
            if (label.trim().isEmpty()) label = p.substring(p.lastIndexOf('.') + 1);
            String note = known.get(p);
            if (note != null) { first.add(new App(p, note, p, false, OFF)); continue; }
            if (system && (PROTECTED.matcher(p).matches() || RISKY.matcher(p).matches()
                    || (pm.getLeanbackLaunchIntentForPackage(p) == null && pm.getLaunchIntentForPackage(p) == null))) continue;
            rest.add(new App(p, label, p, !system, KEEP));
        }
        Collections.sort(rest, (x, y) -> x.removable != y.removable ? (x.removable ? -1 : 1) : x.label.compareToIgnoreCase(y.label));
        first.addAll(rest);
        return first;
    }

    private void appsPage() {
        if (busy) return;
        final List<App> apps = installed();
        page(1120, true);
        box.addView(heading(t("التطبيقات المثبتة", "Installed apps")));
        info = note(22, 0xFFF0D79A, t("اضغط OK على التطبيق لتغيّر قرارك. التعطيل يمكن التراجع عنه، أما المسح فنهائي.", "Press OK on an app to change your choice. Turning off can be undone; removing is permanent."));
        box.addView(info, below(6));

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(24), px(8), px(24), px(48));
        list.setClipToPadding(false);
        View firstRow = null;
        int section = -1;
        for (final App a : apps) {
            int now = a.choice == OFF ? 0 : a.removable ? 1 : 2;   // choices only change after the list is built
            if (now != section) {
                section = now;
                TextView h = tv(24, 0xFFF0D79A, Fonts.bold(this));
                h.setText(section == 0 ? t("ننصح بتعطيلها", "Safe to turn off") : section == 1 ? t("تطبيقات نزّلتها أنت", "Apps you installed") : t("تطبيقات جاءت مع التلفزيون", "Apps that came with the TV"));
                LinearLayout.LayoutParams hp = below(22);
                hp.setMarginStart(px(12));
                list.addView(h, hp);
            }
            View r = appRow(a);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, px(92));
            rp.topMargin = px(10);
            list.addView(r, rp);
            if (firstRow == null) firstRow = r;
        }
        ScrollView sc = new ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.setVerticalFadingEdgeEnabled(true);
        sc.setFadingEdgeLength(px(56));
        sc.addView(list, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1f);
        sp.topMargin = px(10);
        box.addView(sc, sp);
        box.addView(buttons(button(t("نفّذ اختياراتي", "Apply my choices"), true, () -> confirm(apps)), button(t("رجوع", "Back"), false, this::home)), below(10));
        if (firstRow != null) firstRow.requestFocus();
    }

    /** one app: its icon, its name over its package, and what will happen to it */
    private View appRow(final App a) {
        final LinearLayout r = new LinearLayout(this);
        r.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(22), 0, px(20), 0);
        r.setFocusable(true);
        r.setClickable(true);
        ImageView icon = new ImageView(this);
        try { icon.setImageDrawable(getPackageManager().getApplicationIcon(a.pkg)); } catch (PackageManager.NameNotFoundException ignored) { }
        r.addView(icon, new LinearLayout.LayoutParams(px(56), px(56)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        final TextView name = tv(27, 0xFFFFFFFF, Fonts.bold(this)), pkg = tv(18, 0x99FFFFFF, Fonts.regular(this));
        name.setText(a.label);
        pkg.setText(a.note);
        for (TextView x : new TextView[] {name, pkg}) { x.setSingleLine(true); x.setEllipsize(android.text.TextUtils.TruncateAt.END); }
        col.addView(name, new LinearLayout.LayoutParams(-2, -2));   // as wide as its text, so an English name still sits beside its icon
        col.addView(pkg, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1f);
        cp.setMarginStart(px(22));
        cp.setMarginEnd(px(22));
        r.addView(col, cp);
        final TextView chip = tv(23, 0xFFFFFFFF, Fonts.bold(this));
        chip.setGravity(Gravity.CENTER);
        r.addView(chip, new LinearLayout.LayoutParams(px(150), px(52)));
        final GradientDrawable back = new GradientDrawable(), tag = new GradientDrawable();
        back.setCornerRadius(px(28));
        tag.setCornerRadius(px(26));
        r.setBackground(back);
        chip.setBackground(tag);
        final Runnable paint = () -> {
            boolean f = r.isFocused();
            back.setColor(f ? 0xFFFFFFFF : 0x17FFFFFF);
            name.setTextColor(f ? 0xFF1D1D1F : 0xFFFFFFFF);
            pkg.setTextColor(f ? 0x991D1D1F : 0x80FFFFFF);
            chip.setText(a.choice == KEEP ? t("سيبه", "Keep") : a.choice == OFF ? t("عطّله", "Turn off") : t("امسحه", "Remove"));
            tag.setColor(a.choice == KEEP ? (f ? 0x14000000 : 0x1FFFFFFF) : a.choice == OFF ? Glass.GOLD : 0xFFE5484D);
            chip.setTextColor(a.choice == KEEP ? (f ? 0xFF1D1D1F : 0xFFFFFFFF) : a.choice == OFF ? 0xFF1A1405 : 0xFFFFFFFF);
        };
        r.setOnFocusChangeListener((v, f) -> paint.run());
        r.setOnClickListener(v -> {
            a.choice = (a.choice + 1) % (a.removable ? 3 : 2);
            paint.run();
        });
        paint.run();
        return r;
    }

    /** says what is about to happen before anything does */
    private void confirm(final List<App> apps) {
        int off = 0, removed = 0;
        StringBuilder gone = new StringBuilder();
        for (App a : apps) {
            if (a.choice == OFF) off++;
            if (a.choice == REMOVE) { removed++; gone.append(gone.length() > 0 ? "، " : "").append(a.label); }
        }
        if (off + removed == 0) { info.setText(t("لم تختر شيئاً: كل التطبيقات باقية.", "Nothing chosen: every app stays.")); return; }
        page(780, false);
        box.addView(heading(t("نبدأ؟", "Go ahead?")));
        LinearLayout tiles = new LinearLayout(this);
        tiles.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        tiles.setGravity(Gravity.CENTER);
        if (off > 0) tiles.addView(tile(off, t("للتعطيل", "to turn off"), t("يمكن التراجع", "can be undone"), 0xFFF0D79A), tileSize());
        if (removed > 0) tiles.addView(tile(removed, t("للمسح", "to remove"), t("نهائي مع بياناته", "for good, with data"), 0xFFFF7A7F), tileSize());
        box.addView(tiles, below(24));
        info = note(22, 0xFFFF9A9E, removed > 0 ? t("سيُمسح: ", "Removing: ") + gone : "");
        box.addView(info, below(removed > 0 ? 18 : 0));
        View no = button(t("رجوع", "Back"), false, this::appsPage);
        box.addView(buttons(button(t("نعم، نفّذ", "Yes, do it"), true, () -> apply(apps)), no), below(22));
        no.requestFocus();
    }

    private LinearLayout.LayoutParams tileSize() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(260), -2);
        p.setMargins(px(14), 0, px(14), 0);
        return p;
    }

    private View tile(int count, String what, String how, int color) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(0, px(18), 0, px(20));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(30));
        g.setColor(0x17FFFFFF);
        c.setBackground(g);
        TextView n = tv(64, color, Fonts.bold(this));
        n.setText(L.digits(this, String.valueOf(count)));
        n.setGravity(Gravity.CENTER);
        c.addView(n);
        c.addView(note(26, 0xFFFFFFFF, what), below(4));
        c.addView(note(19, 0x99FFFFFF, how), below(6));
        return c;
    }

    private void apply(final List<App> apps) {
        if (busy) return;
        busy = true;
        info.setText(t("جارٍ التنفيذ…", "Working…"));
        new Thread(() -> {
            AdbSelf a = null;
            try {
                a = open(t("اختر «السماح دائماً» على التلفزيون.", "Choose Always allow on the TV."));
                if (a == null) return;
                StringBuilder ledger = new StringBuilder(Prefs.get(this, LEDGER, ""));
                int off = 0, removed = 0, failed = 0;
                for (App x : apps) {
                    if (x.choice == OFF) {
                        if (a.shell("pm disable-user --user 0 " + x.pkg).contains("disabled")) {
                            ledger.append(ledger.length() > 0 ? "," : "").append(x.pkg);
                            Prefs.put(this, LEDGER, ledger.toString());   // saved at once, so Undo works even if the connection drops
                            off++;
                        } else failed++;
                    } else if (x.choice == REMOVE && x.removable) {
                        if (a.shell("pm uninstall --user 0 " + x.pkg).contains("Success")) removed++; else failed++;
                    }
                }
                final String done = t("تم: عُطّل " + off + "، ومُسح " + removed + (failed > 0 ? "، ولم يقبل التلفزيون " + failed : "") + ". لا تنسَ إيقاف «تصحيح أخطاء USB».",
                        "Done: " + off + " turned off, " + removed + " removed" + (failed > 0 ? ", " + failed + " refused" : "") + ". Remember to turn USB debugging off.");
                ui.post(() -> { home(); info.setText(done); });
            } catch (IOException e) {
                say(t("انقطع الاتصال. أعد المحاولة.", "The connection dropped. Try again."));
            } finally {
                if (a != null) a.close();
                AdbSelf.forgetKey(this);
                busy = false;
            }
        }, "sidra-apps").start();
    }

    // ---------- bits ----------
    private TextView tv(float size, int color, Typeface face) {
        TextView x = new TextView(this);
        x.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        x.setTextColor(color);
        x.setTypeface(face);
        x.setIncludeFontPadding(false);
        return x;
    }

    private TextView pill(String text) {
        final TextView r = tv(26, 0xFFFFFFFF, Fonts.medium(this));
        r.setText(text);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(28), 0, px(28), 0);
        r.setFocusable(true);
        r.setClickable(true);
        r.setSingleLine(true);
        final GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(32));
        g.setColor(0x24FFFFFF);
        r.setBackground(g);
        r.setOnFocusChangeListener((v, f) -> { g.setColor(f ? 0xFFFFFFFF : 0x24FFFFFF); r.setTextColor(f ? 0xFF1D1D1F : 0xFFFFFFFF); });
        return r;
    }

    private View button(String text, boolean primary, final Runnable click) {
        final TextView r = pill(text);
        r.setGravity(Gravity.CENTER);
        r.setTypeface(Fonts.bold(this));
        final GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(38));
        g.setColor(primary ? Glass.GOLD : 0x24FFFFFF);
        r.setBackground(g);
        r.setTextColor(primary ? 0xFF1A1405 : 0xFFFFFFFF);
        r.setOnFocusChangeListener((v, f) -> {
            g.setColor(f ? 0xFFFFFFFF : primary ? Glass.GOLD : 0x24FFFFFF);
            r.setTextColor(f ? 0xFF1A1405 : primary ? 0xFF1A1405 : 0xFFFFFFFF);
            r.animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).setDuration(200).start();
        });
        r.setOnClickListener(v -> click.run());
        return r;
    }
}
