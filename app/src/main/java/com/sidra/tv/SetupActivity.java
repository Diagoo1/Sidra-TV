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
    static final String EXTRA_REPAIR_HOME = "repair_home_only";
    private boolean ar, busy, repairOnly;
    private float u;
    private int boxWidth = 1000;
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
        repairOnly = getIntent().getBooleanExtra(EXTRA_REPAIR_HOME, false);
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
        if (repairOnly) repairHomePage();
        else home();
    }

    private void repairHomePage() {
        page(1000, false);
        marks.clear();
        box.addView(heading(t("إصلاح وتأكيد زر الهوم", "Fix & Verify Home Button")));
        box.addView(note(24, Glass.SUB, t(
            "يكتشف اللانشر الأصلي تلقائيًا، يعيّن سِدرة افتراضيًا، يعطّل اللانشر المنافس بأمان، يضغط زر الهوم للتأكد، ويسترجع اللانشر القديم لو فشل.",
            "Detects the stock launcher, sets Sidra as default, safely disables competing launchers, tests the Home key, and rolls back automatically on failure.")), below(10));

        String[] steps = {
            t("الاتصال بتصحيح الأخطاء في التلفزيون", "Connect to TV debugging"),
            t("تعيين سِدرة وتعطيل اللانشر المنافس بأمان", "Set Sidra & disable competing launcher safely"),
            t("اختبار زر الهوم الفعلي والتحقق", "Test real Home key & verify Sidra opens")
        };
        for (int i = 0; i < steps.length; i++) {
            TextView m = tv(27, 0xB3FFFFFF, Fonts.medium(this));
            m.setText("○   " + steps[i]);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
            mp.topMargin = px(i == 0 ? 28 : 16);
            mp.setMarginStart(px(24));
            box.addView(m, mp);
            marks.add(m);
        }
        List<String> competing = HomeActivator.competingEnabledLaunchers(this);
        String hint = competing.isEmpty()
            ? t("قبل البدء: فعّل «تصحيح أخطاء USB» (أو ADB عبر الشبكة) من خيارات المطوّر.", "Before starting: enable USB debugging (or Network ADB) in Developer options.")
            : t("تم رصد لانشر منافس مفعّل: ", "Competing enabled launcher(s) detected: ") + android.text.TextUtils.join("، ", competing);
        info = note(22, 0xFFF0D79A, hint);
        box.addView(info, below(26));

        View start = button(t("ابدأ الإصلاح الآن", "Start Repair"), true, this::runRepairHomeOnly);
        View sysBtn = button(t("إعدادات النظام", "System Home"), false, () -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
            catch (RuntimeException e) { say(t("تعذّر فتح إعدادات الشاشة الرئيسية في هذا التلفزيون.", "This TV cannot open Home settings.")); }
        });
        View back = button(t("رجوع", "Back"), false, this::finish);
        box.addView(buttons(start, sysBtn, back), below(22));
        start.requestFocus();
    }

    private void runRepairHomeOnly() {
        if (busy) return;
        busy = true;
        for (int i = 0; i < marks.size(); i++) mark(i, stripMark(marks.get(i).getText()), 3);
        new Thread(() -> {
            AdbSelf a = null;
            try {
                mk(0, t("الاتصال بتصحيح الأخطاء في التلفزيون", "Connect to TV debugging"), 0);
                a = open(t("الآن يظهر على التلفزيون «السماح بتصحيح USB؟». اختر «السماح دائماً» ثم OK.", "The TV now shows 'Allow USB debugging?'. Choose Always allow, then OK."));
                if (a == null) { mk(0, t("الاتصال بتصحيح الأخطاء (مغلق أو مرفوض)", "TV debugging closed or refused"), 2); return; }
                mk(0, t("متصل بتصحيح الأخطاء", "Connected to debugging"), 1);

                mk(1, t("تعيين سِدرة وتعطيل اللانشر المنافس بأمان…", "Setting Sidra & safely disabling competing launcher…"), 0);
                mk(2, t("اختبار زر الهوم الفعلي…", "Testing real Home key…"), 0);
                say(t("سيظهر سطح المكتب لحظة لاختبار زر الهوم ثم نعود تلقائيًا…", "Home will flash briefly to test the Home button, then return here…"));
                HomeActivator.Result res = HomeActivator.activateAndVerify(this, a);
                HomeActivator.bringToFront(a, PKG + "/.SetupActivity");
                if (res.success()) {
                    mk(1, res.disabled.isEmpty()
                        ? t("سِدرة هي اللانشر الافتراضي دون حاجة لتعطيل أي تطبيق", "Sidra is default without disabling any package")
                        : t("عُطّل اللانشر المنافس بأمان: ", "Safely disabled: ") + android.text.TextUtils.join("، ", res.disabled), 1);
                    mk(2, res.verifiedByKey
                        ? t("تم التحقق: زر الهوم يفتح سِدرة فعلًا", "Verified: Home key opens Sidra")
                        : t("تم تعيين سِدرة افتراضيًا (الشاشة كانت نائمة أثناء الفحص)", "Sidra set as default (screen was asleep during key test)"), 1);
                    say(res.message(ar));
                } else {
                    mk(1, t("تم التراجع واسترجاع اللانشر القديم", "Rolled back & restored previous launcher"), 2);
                    mk(2, t("فشل اختبار زر الهوم", "Home key verification failed"), 2);
                    say(res.message(ar));
                }
            } catch (Exception e) {
                Brain.note(this, "fix", "repair_err", e.getClass().getSimpleName() + ":" + safeMsg(e));
                mk(2, t("حدث خطأ أثناء الإصلاح", "Error during repair"), 2);
                say(t("تعذّر إكمال إصلاح زر الهوم. السبب: ", "Could not complete Home repair. Reason: ") + safeMsg(e));
            } finally {
                if (a != null) a.close();
                AdbSelf.forgetKey(this);
                busy = false;
            }
        }, "sidra-repair-home").start();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (busy || i == null) return;
        setIntent(i);
        boolean wantRepair = i.getBooleanExtra(EXTRA_REPAIR_HOME, false);
        if (wantRepair != repairOnly) {
            repairOnly = wantRepair;
            if (repairOnly) repairHomePage();
            else home();
        }
    }

    @Override protected void onStart() { super.onStart(); bd.start(); }
    @Override protected void onStop() { bd.stop(); super.onStop(); }
    @Override public void onBackPressed() { if (busy) return; finish(); }

    // ---------- pages ----------
    private void home() {
        page(1240, false);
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
        String lastTrace = traceGet();
        String startHint = lastTrace.isEmpty()
            ? t("قبل البدء: فعّل «تصحيح أخطاء USB» من خيارات المطوّر، واختر «السماح دائماً» حين يسألك التلفزيون.", "Before you start: turn on USB debugging in Developer options, and choose Always allow when the TV asks.")
            : t("آخر خطوة توقف عندها الإعداد السابق: ", "Last step before previous setup stopped: ") + lastTrace;
        info = note(22, 0xFFF0D79A, startHint);
        box.addView(info, below(26));
        View start = button(t("ابدأ الإعداد", "Start setup"), true, this::runSetup);
        box.addView(buttons(start, button(t("نمط الواجهة", "Home style"), false, () -> startActivity(new android.content.Intent(this, HomeStyleActivity.class))), button(t("تنظيف التطبيقات", "Clean up apps"), false, this::appsPage), button(t("تراجع", "Undo"), false, this::undo)), below(22));
        start.requestFocus();
    }

    // ---------- the pieces every page is made of ----------
    /** empties the window and sizes it: as tall as its content, or the whole screen for a long list */
    private void page(int width, boolean tall) {
        box.removeAllViews();
        boxWidth = width;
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

    /** equal buttons side by side, sized to fit inside the card with room for focus growth */
    private LinearLayout buttons(View... all) {
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, px(8), 0, px(8));
        row.setClipChildren(false);
        row.setClipToPadding(false);
        int count = Math.max(1, all.length);
        int gap = count >= 4 ? px(10) : px(14);
        int avail = Math.max(px(400), px(boxWidth) - px(96));
        int bw = Math.min(px(260), Math.max(px(140), (avail - gap * 2 * count) / count));
        for (View b : all) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(bw, px(72));
            l.setMargins(gap, 0, gap, 0);
            row.addView(b, l);
        }
        return row;
    }

    private static String stripMark(CharSequence cs) {
        String s = cs == null ? "" : cs.toString();
        return s.length() > 4 ? s.substring(4) : s;
    }

    private static String safeMsg(Throwable e) {
        if (e == null) return "unknown";
        String m = e.getMessage();
        return (m == null || m.trim().isEmpty()) ? e.getClass().getSimpleName() : m.trim();
    }

    private void mark(int i, String text, int state) {
        if (i < 0 || i >= marks.size() || isFinishing() || isDestroyed()) return;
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

    private void say(final String s) { ui.post(() -> { if (info != null && !isFinishing() && !isDestroyed()) info.setText(s); }); }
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

    private void trace(String step) {
        getSharedPreferences("sidra_setup_trace", MODE_PRIVATE).edit().putString("last", step).commit();
    }

    private String traceGet() {
        return getSharedPreferences("sidra_setup_trace", MODE_PRIVATE).getString("last", "");
    }

    private void traceClear() {
        getSharedPreferences("sidra_setup_trace", MODE_PRIVATE).edit().remove("last").commit();
    }

    private void runSetup() {
        if (busy) return;
        busy = true;
        for (int i = 0; i < marks.size(); i++) mark(i, stripMark(marks.get(i).getText()), 3);
        new Thread(() -> {
            AdbSelf a = null;
            try {
                trace("adb_connect");
                mk(0, t("الاتصال بتصحيح الأخطاء في التلفزيون", "Connect to the TV's debugging"), 0);
                a = open(t("الآن يظهر على التلفزيون «السماح بتصحيح USB؟». اختر «السماح دائماً» ثم OK.", "The TV now shows 'Allow USB debugging?'. Choose Always allow, then OK."));
                if (a == null) { traceClear(); mk(0, t("الاتصال بتصحيح الأخطاء في التلفزيون", "Connect to the TV's debugging"), 2); return; }
                mk(0, t("متصل بتصحيح الأخطاء", "Connected to debugging"), 1);

                mk(1, t("الصلاحيات", "Permissions"), 0);
                // Only apply permissions/appops that are NOT already granted.
                // IMPORTANT: On Android 11 (API 30), calling `appops set REQUEST_INSTALL_PACKAGES allow`
                // triggers ActivityManager killUid() and immediately kills the running app mid-setup!
                // That permission is safely requested later from Settings / Fix it when updating.
                if (!Settings.canDrawOverlays(this)) {
                    trace("overlay");
                    a.shell("appops set " + PKG + " SYSTEM_ALERT_WINDOW allow");
                }
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    android.app.AlarmManager am = (android.app.AlarmManager) getSystemService(Context.ALARM_SERVICE);
                    if (am != null && !am.canScheduleExactAlarms()) {
                        trace("exact_alarm");
                        a.shell("appops set " + PKG + " SCHEDULE_EXACT_ALARM allow");
                    }
                }
                if (android.os.Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                    trace("post_notifications");
                    a.shell("pm grant " + PKG + " android.permission.POST_NOTIFICATIONS");
                }
                android.os.PowerManager pmgr = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pmgr != null && !pmgr.isIgnoringBatteryOptimizations(PKG)) {
                    trace("battery_whitelist");
                    a.shell("dumpsys deviceidle whitelist +" + PKG);
                }
                if (checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") != PackageManager.PERMISSION_GRANTED) {
                    trace("write_secure_settings");
                    a.shell("pm grant " + PKG + " android.permission.WRITE_SECURE_SETTINGS");
                }
                if (!Keeper.allowed(this)) {
                    trace("notification_listener");
                    a.shell("cmd notification allow_listener " + PKG + "/" + PKG + ".Keeper");
                }
                boolean needsInstallPerm = android.os.Build.VERSION.SDK_INT >= 26
                        && !getPackageManager().canRequestPackageInstalls();
                mk(1, needsInstallPerm
                    ? t("تم منح الصلاحيات الأساسية (تثبيت التحديثات يُفعّل من «صلّحها» دون إغلاق التطبيق)", "Core permissions granted (allow updates from 'Fix it' without restarting setup)")
                    : t("تم منح الصلاحيات (العرض فوق التطبيقات، التحديثات، التنبيهات، البطارية، ثبات الأذان)", "Permissions granted (overlay, updates, alarms, battery, reminders)"), 1);

                trace("accessibility");
                mk(2, t("خدمة الأسهم لباقي التطبيقات", "Arrows service for other apps"), 0);
                String cur = a.shell("settings get secure enabled_accessibility_services").trim();
                if (!cur.contains(SERVICE)) {
                    a.shell("settings put secure enabled_accessibility_services '" + (cur.isEmpty() || cur.equals("null") ? SERVICE : cur + ":" + SERVICE) + "'");
                    a.shell("settings put secure accessibility_enabled 1");
                }
                mk(2, t("خدمة الأسهم تعمل", "Arrows service is on"), 1);

                trace("home_activator");
                mk(3, t("الشاشة الرئيسية", "Home screen"), 0);
                say(t("جاري اختبار زر الهوم… ستظهر الرئيسية لحظة ثم نعود تلقائيًا.", "Testing the Home key… Home will appear briefly then return automatically."));
                HomeActivator.Result res = HomeActivator.activateAndVerify(this, a);
                HomeActivator.bringToFront(a, PKG + "/.SetupActivity");
                if (res.success()) {
                    mk(3, res.message(ar), 1);
                } else {
                    mk(3, res.message(ar), 2);
                    say(res.message(ar));
                }

                trace("animations");
                mk(4, t("تسريع الحركات", "Faster animations"), 0);
                for (String k : new String[] {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}) a.shell("settings put global " + k + " 0.5");
                mk(4, L.digits(this, t("الحركات أسرع (٠٫٥×)", "Animations faster (0.5x)")), 1);
                traceClear();
                say(needsInstallPerm
                    ? t("انتهى الإعداد بدون أي إغلاق. لتحديث سِدرة لاحقًا اسمح بـ«تثبيت التطبيقات» من «صلّحها». نراجع التطبيقات الآن…",
                        "Setup finished cleanly. To install updates later, allow 'Install apps' from Fix it. Reviewing apps now…")
                    : t("انتهى الإعداد. الآن نراجع التطبيقات المثبتة…", "Setup done. Now let's go through the installed apps…"));
                ui.postDelayed(() -> { if (!isFinishing() && !isDestroyed()) appsPage(); }, 3000);
            } catch (java.io.IOException e) {
                traceClear();
                say(t("انقطع الاتصال أثناء الإعداد. السبب: ", "The connection dropped during setup. Reason: ") + safeMsg(e));
            } catch (Exception e) {
                traceClear();
                Brain.note(this, "fix", "setup_err", e.getClass().getSimpleName() + ":" + safeMsg(e));
                say(t("حدث خطأ أثناء الإعداد. السبب: ", "An error occurred during setup. Reason: ") + safeMsg(e));
            } finally {
                if (a != null) a.close();
                AdbSelf.forgetKey(this);
                busy = false;
            }
        }, "sidra-setup").start();
    }

    // Home activation, key verification, and rollback now live in HomeActivator.java (shared across Setup, Fix it, Settings).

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
        info = note(22, 0xFFF0D79A, t("اضغط موافق (OK) لتغيير الإجراء: إبقاء، تعطيل (قابل للتراجع)، أو إزالة نهائية.", "Press OK on an app to cycle: Keep, Disable (reversible), or Remove permanently."));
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
                h.setText(section == 0 ? t("ننصح بتعطيلها", "Recommended to disable") : section == 1 ? t("تطبيقات ثبّتها أنت", "Apps you installed") : t("تطبيقات جاءت مع التلفزيون", "Apps that came with the TV"));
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
        box.addView(buttons(button(t("تطبيق الاختيارات", "Apply"), true, () -> confirm(apps)), button(t("رجوع", "Back"), false, this::home)), below(10));
        if (firstRow != null) firstRow.requestFocus();
    }

    /** one app: its icon, its name over its package, and a premium glass status toggle button */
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

        // Premium action pill button with crisp vector icon + label
        final LinearLayout chip = new LinearLayout(this);
        chip.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        chip.setOrientation(LinearLayout.HORIZONTAL);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(px(18), 0, px(20), 0);
        final ImageView chipIcon = new ImageView(this);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(px(26), px(26));
        ip.setMarginEnd(px(9));
        chip.addView(chipIcon, ip);
        final TextView chipText = tv(22, 0xFFFFFFFF, Fonts.bold(this));
        chipText.setSingleLine(true);
        chip.addView(chipText, new LinearLayout.LayoutParams(-2, -2));
        r.addView(chip, new LinearLayout.LayoutParams(px(164), px(54)));

        final GradientDrawable back = new GradientDrawable(), tag = new GradientDrawable();
        back.setCornerRadius(px(28));
        tag.setCornerRadius(px(27));
        r.setBackground(back);
        chip.setBackground(tag);

        final Runnable paint = () -> {
            boolean f = r.isFocused();
            back.setColor(f ? 0xFFFFFFFF : 0x17FFFFFF);
            back.setStroke(f ? 0 : Math.max(1, px(1)), f ? 0 : 0x22FFFFFF);
            name.setTextColor(f ? 0xFF1D1D1F : 0xFFFFFFFF);
            pkg.setTextColor(f ? 0x991D1D1F : 0x80FFFFFF);
            if (a.choice == KEEP) {
                chipIcon.setImageResource(R.drawable.ic_check);
                chipIcon.setColorFilter(f ? 0xFF047857 : 0xFF34D399);
                chipText.setText(t("إبقاء", "Keep"));
                chipText.setTextColor(f ? 0xFF064E3B : 0xFFD1FAE5);
                tag.setColor(f ? 0x1A059669 : 0x2810B981);
                tag.setStroke(Math.max(1, px(1.5f)), f ? 0x66059669 : 0x6634D399);
            } else if (a.choice == OFF) {
                chipIcon.setImageResource(R.drawable.ic_np_pause);
                chipIcon.setColorFilter(0xFF1A1405);
                chipText.setText(t("تعطيل", "Disable"));
                chipText.setTextColor(0xFF1A1405);
                tag.setColor(Glass.GOLD);
                tag.setStroke(Math.max(1, px(1.5f)), 0x80FFF1C2);
            } else {
                chipIcon.setImageResource(R.drawable.ic_bin);
                chipIcon.setColorFilter(0xFFFFFFFF);
                chipText.setText(t("إزالة", "Remove"));
                chipText.setTextColor(0xFFFFFFFF);
                tag.setColor(0xFFE5484D);
                tag.setStroke(Math.max(1, px(1.5f)), 0x88FF9A9E);
            }
        };
        r.setOnFocusChangeListener((v, f) -> {
            paint.run();
            if (!Access.reduced(this)) {
                r.animate().scaleX(f ? 1.015f : 1f).scaleY(f ? 1.015f : 1f).setDuration(160).start();
            }
        });
        r.setOnClickListener(v -> {
            a.choice = (a.choice + 1) % (a.removable ? 3 : 2);
            paint.run();
            if (!Access.reduced(this)) {
                chip.animate().cancel();
                chip.setScaleX(0.90f);
                chip.setScaleY(0.90f);
                chip.animate().scaleX(1f).scaleY(1f).setDuration(170).start();
            }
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
        if (off + removed == 0) { info.setText(t("لم يُحدَّد أي تطبيق: ستبقى جميع التطبيقات كما هي.", "Nothing selected: every app will stay.")); return; }
        page(780, false);
        box.addView(heading(t("تأكيد التغييرات", "Confirm changes")));
        LinearLayout tiles = new LinearLayout(this);
        tiles.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        tiles.setGravity(Gravity.CENTER);
        if (off > 0) tiles.addView(tile(off, t("للتعطيل", "to disable"), t("قابل للتراجع", "reversible"), 0xFFF0D79A), tileSize());
        if (removed > 0) tiles.addView(tile(removed, t("للإزالة", "to remove"), t("إزالة نهائية مع البيانات", "permanent, with data"), 0xFFFF7A7F), tileSize());
        box.addView(tiles, below(24));
        info = note(22, 0xFFFF9A9E, removed > 0 ? t("سيتم إزالة: ", "Removing: ") + gone : "");
        box.addView(info, below(removed > 0 ? 18 : 0));
        View no = button(t("رجوع", "Back"), false, this::appsPage);
        box.addView(buttons(button(t("موافق، تم", "OK, Apply"), true, () -> apply(apps)), no), below(22));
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
                final String done = t("تم التنفيذ: عُطّل " + off + "، وأُزيل " + removed + (failed > 0 ? "، ورفض التلفزيون " + failed : "") + ". لا تنسَ إيقاف «تصحيح أخطاء USB».",
                        "Done: " + off + " disabled, " + removed + " removed" + (failed > 0 ? ", " + failed + " refused" : "") + ". Remember to turn USB debugging off.");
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
        r.setPadding(px(16), 0, px(16), 0);
        r.setEllipsize(android.text.TextUtils.TruncateAt.END);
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
