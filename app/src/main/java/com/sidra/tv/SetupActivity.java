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
    private static final String PKG = BuildConfig.APPLICATION_ID, SERVICE = PKG + "/com.sidra.tv.RemoteAccess";
    private static final Pattern PROTECTED = Pattern.compile("^(android|com\\.android\\..*|com\\.google\\.android\\.(gms|gsf|webview|permissioncontroller|packageinstaller|inputmethod.*|tvlauncher|tts|tv.*)|com\\.sidra\\.tv|com\\.google\\.android\\.apps\\.tv\\..*)$");
    /** system parts that must never be offered, even though they have an icon */
    private static final Pattern RISKY = Pattern.compile("(?i).*(factory|setting|menu|launcher|fota|inputmethod|keyboard|bluetooth|remote|tvui|tvinput|\\.tv\\.service|rmservice).*");
    /** updaters and screen casting that nothing above gives away */
    private static final Pattern ESSENTIAL = Pattern.compile("(?i).*(update|upgrade|fota|[._]ota([._]|$)|miracast|mediashell|airplay|screencast|partnercustomizer).*");
    private static final int KEEP = 0, OFF = 1, REMOVE = 2;

    private final Handler ui = new Handler(Looper.getMainLooper());
    static final String EXTRA_REPAIR_HOME = "repair_home_only";
    private boolean ar, repairOnly;
    private volatile boolean busy;
    private static volatile boolean testingInitial;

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
        initial = !repairOnly && (testingInitial || getIntent().getBooleanExtra("initial", false));
        if (repairOnly) repairHomePage();
        else if (initial && getIntent().hasExtra("result")) resultPage(getIntent());
        else if (initial && testingInitial) {
            page(1120,false);
            stage(false);
            box.addView(heading(t("جارٍ التحقق من زر الرئيسية…","Checking the Home button…")));
        }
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
                ui.post(() -> startActivity(new Intent(this,SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).putExtra(EXTRA_REPAIR_HOME,repairOnly).putExtra("initial",initial)));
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
        if (i == null) return;
        if (initial && i.hasExtra("result")) {
            resultPage(i);
            return;
        }
        if (busy) return;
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
    @Override public void onBackPressed() { if (busy) return; if (initial && reviewing) home(); else finish(); }

    // ---------- pages ----------
    private boolean initial, reviewing;
    static boolean firstInstall(Activity activity) {
        android.content.SharedPreferences state = activity.getSharedPreferences("setup_flow", 0);
        if (state.contains("seen")) return false;
        try {
            android.content.pm.PackageInfo pkg = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            state.edit().putBoolean("seen", true).apply();
            return pkg.firstInstallTime == pkg.lastUpdateTime;
        } catch (PackageManager.NameNotFoundException ignored) { return false; }
    }

    private void style() {
        if (!busy) startActivityForResult(new Intent(this, HomeStyleActivity.class).putExtra("initial",initial), 31);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 31 && result == RESULT_OK) {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        }
    }

    private void showSetupResult(String summary) {
        ui.post(() -> startActivity(new Intent(this, SetupActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("initial",true).putExtra("result",summary)));
    }

    private void resultPage(Intent result) {
        page(1180,false);
        stage(false);
        box.addView(heading(t("نتيجة الإعداد","Setup results")));
        box.addView(note(27,Glass.TEXT,result.getStringExtra("result")),below(18));
        View next = button(t("مراجعة التطبيقات","Review apps"),true,this::appsPage);
        box.addView(buttons(next),below(24));
        next.requestFocus();
    }

    private void stage(boolean apps) {
        reviewing = apps;
        if (!initial) return;
        LinearLayout row = new LinearLayout(this);
        String[] names = {t("التلفزيون","TV"), t("التطبيقات","Apps"), t("الواجهة","Style")};
        for (int i=0;i<3;i++) {
            boolean active = i == (apps ? 1 : 0);
            TextView label = tv(23, active ? 0xff18212c : Glass.TEXT, Fonts.medium(this));
            label.setGravity(Gravity.CENTER);
            label.setText((i+1)+"   "+names[i]);
            android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
            pill.setCornerRadius(px(30));
            pill.setColor(active ? 0xf5ffffff : 0x22ffffff);
            label.setBackground(pill);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,px(52),1);
            lp.setMargins(px(6),0,px(6),0);
            row.addView(label,lp);
        }
        row.setPadding(0,0,0,px(22));
        box.addView(row);
        if (Access.reduced(this)) return;
        box.setAlpha(.55f);
        box.animate().alpha(1f).setDuration(220).start();
    }

    private void home() {
        page(1240, false);
        stage(false);
        marks.clear();
        box.addView(heading(t("إعداد تلفزيوني", "TV setup")));
        box.addView(note(24, Glass.SUB, t("يُفعّل الإعداد الصلاحيات وخدمة التنقّل بالأسهم، ويضبط سرعة الحركة ويجعل سِدرة واجهتك الرئيسية.", "Permissions, arrows, speed-up, and Sidra in place of the old home screen, then you choose what happens to each app.")), below(10));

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
        if (initial) box.addView(buttons(start, button(t("تخطّي إلى التطبيقات", "Skip to apps"), false, this::appsPage)), below(22));
        else box.addView(buttons(start, button(t("نمط الواجهة", "Home style"), false, () -> startActivity(new android.content.Intent(this, HomeStyleActivity.class))), button(t("إدارة التطبيقات", "Clean up apps"), false, this::appsPage), button(t("تراجع", "Undo"), false, this::undo)), below(22));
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
        int bw = Math.min(px(initial ? 440 : 260), Math.max(px(140), (avail - gap * 2 * count) / count));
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
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    trace("restricted_settings");   // Android 13 greys out Accessibility for apps from outside the store
                    a.shell("appops set " + PKG + " ACCESS_RESTRICTED_SETTINGS allow");
                }
                if (AppSaver.wanted(this) && SaverSettings.afterMins(this) > 0) {
                    trace("screen_saver");
                    SystemSaver.turnOn(this);
                }
                if (!Keeper.allowed(this)) {
                    trace("notification_listener");
                    a.shell("cmd notification allow_listener " + PKG + "/com.sidra.tv.Keeper");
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

                testingInitial = initial;
                trace("home_activator");
                mk(3, t("الشاشة الرئيسية", "Home screen"), 0);
                say(t("جاري اختبار زر الهوم… ستظهر الرئيسية لحظة ثم نعود تلقائيًا.", "Testing the Home key… Home will appear briefly then return automatically."));
                HomeActivator.Result res = HomeActivator.activateAndVerify(this, a);
                ui.post(() -> startActivity(new Intent(this,SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT).putExtra(EXTRA_REPAIR_HOME,repairOnly).putExtra("initial",initial)));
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
                if (initial) {
                    String summary = res.message(ar) + "\n" + t("سرعة الحركات","Animation scale") + "   " +
                        a.shell("settings get global animator_duration_scale").trim() + "×" +
                        (needsInstallPerm ? "\n" + t("اسمح بتثبيت التحديثات لاحقًا من «صلّحها».","Allow updates later in Fix it.") : "");
                    showSetupResult(summary);
                } else ui.postDelayed(() -> { if (!isFinishing() && !isDestroyed()) appsPage(); }, 3000);
            } catch (java.io.IOException e) {
                traceClear();
                String reason = t("انقطع الاتصال أثناء الإعداد. السبب: ", "The connection dropped during setup. Reason: ") + safeMsg(e);
                if (testingInitial) showSetupResult(reason); else say(reason);
            } catch (Exception e) {
                traceClear();
                Brain.note(this, "fix", "setup_err", e.getClass().getSimpleName() + ":" + safeMsg(e));
                String reason = t("حدث خطأ أثناء الإعداد. السبب: ", "An error occurred during setup. Reason: ") + safeMsg(e);
                if (testingInitial) showSetupResult(reason); else say(reason);
            } finally {
                if (a != null) a.close();
                AdbSelf.forgetKey(this);
                testingInitial = false;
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
                int n = 0, stuck = 0;
                // what the television would not turn back on stays written down, to be tried again; one it no longer has is let go
                java.util.Set<String> left = new java.util.LinkedHashSet<>();
                for (String p : Ledger.withCopy(this, a)) {
                    String out = a.shell("pm enable --user 0 " + p);
                    if (out.contains("new state: enabled")) n++;
                    else if (!out.contains("Unknown package")) { left.add(p); stuck++; }
                }
                Ledger.write(this, left);
                Ledger.copy(a, left);
                for (String k : new String[] {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}) a.shell("settings put global " + k + " 1");
                SystemSaver.turnOff(this);
                String cur = a.shell("settings get secure enabled_accessibility_services").trim();
                if (cur.contains(SERVICE)) {
                    StringBuilder v = new StringBuilder();
                    for (String s : cur.split(":")) if (!s.equals(SERVICE) && !s.isEmpty()) v.append(v.length() > 0 ? ":" : "").append(s);
                    a.shell(v.length() == 0 ? "settings delete secure enabled_accessibility_services" : "settings put secure enabled_accessibility_services '" + v + "'");
                }
                say(t("تم التراجع: أُعيد تفعيل " + n + " تطبيق، والحركات عادية، وخدمة الأسهم متوقفة." + (stuck > 0 ? " وتعذّر تفعيل " + stuck + "، وما زالت محفوظة: أعد المحاولة." : ""),
                        "Undone: " + n + " apps turned back on, animations normal, arrows service off." + (stuck > 0 ? " " + stuck + " could not be turned on and are still listed: try again." : "")));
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

    /** packages of the television that the remote, the inputs or its updates depend on, told by what they do: never offered */
    private java.util.Set<String> essential() {
        PackageManager pm = getPackageManager();
        java.util.Set<String> out = new java.util.HashSet<>();
        for (android.view.inputmethod.InputMethodInfo i : ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).getInputMethodList()) out.add(i.getPackageName());
        for (android.content.pm.ResolveInfo r : pm.queryIntentServices(new android.content.Intent("android.media.tv.TvInputService"), 0)) out.add(r.serviceInfo.packageName);
        for (android.content.pm.ResolveInfo r : pm.queryIntentActivities(new android.content.Intent("android.settings.SYSTEM_UPDATE_SETTINGS"), 0)) out.add(r.activityInfo.packageName);
        for (ApplicationInfo a : pm.getInstalledApplications(0))
            if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 && ((a.flags & ApplicationInfo.FLAG_PERSISTENT) != 0 || ESSENTIAL.matcher(a.packageName).matches())) out.add(a.packageName);
        return out;
    }

    /** what is installed and switched on: the ones we recommend turning off first, then the apps the person can see */
    private List<App> installed() {
        PackageManager pm = getPackageManager();
        Map<String, String> known = recommended();
        List<App> first = new ArrayList<>(), rest = new ArrayList<>();
        java.util.Set<String> kept = essential();
        for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
            String p = ai.packageName;
            if (!ai.enabled || p.startsWith(PKG)) continue;
            boolean system = (ai.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            String label = String.valueOf(pm.getApplicationLabel(ai));
            if (label.trim().isEmpty()) label = p.substring(p.lastIndexOf('.') + 1);
            if (kept.contains(p)) continue;
            String note = known.get(p);
            if (note != null) { first.add(new App(p, note, p, false, initial ? KEEP : OFF)); continue; }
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
        stage(true);
        box.addView(heading(t("إدارة التطبيقات", "Installed apps")));
        info = note(22, 0xFFF0D79A, t("استخدم السهمين الأيمن والأيسر أو زر (OK) لتغيير الخيار. لن تُطبّق التغييرات قبل تأكيدها.", "Use Left, Right or OK to change the action. Review changes before applying."));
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
                h.setText(section == 0 ? t("تطبيقات يُنصح بتعطيلها", "Recommended to disable") : section == 1 ? t("التطبيقات التي ثبّتها المستخدم", "Apps you installed") : t("تطبيقات النظام المثبّتة مسبقًا", "Apps that came with the TV"));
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
        if (initial) {
            View keep = button(t("المتابعة دون تغييرات","Keep all & choose style"), true, this::style);
            box.addView(buttons(keep, button(t("مراجعة التغييرات","Review changes"), false, () -> confirm(apps))), below(10));
            keep.requestFocus();
            return;
        }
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

        int count = a.removable ? 3 : 2;
        boolean motion = !Access.reduced(this);
        int[] colors = {0xff57ecb1, 0xffffcc62, 0xffff6d7a};
        int[] icons = {R.drawable.ic_check, R.drawable.ic_np_pause, R.drawable.ic_bin};
        String[] labels = {t("احتفاظ","Keep"),t("تعطيل","Disable"),t("حذف التطبيق","Remove")};
        TextView hint = tv(22, Glass.TEXT, Fonts.bold(this));
        hint.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        hint.setSingleLine(true);
        hint.setAlpha(0);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(px(166),px(58));
        hp.setMarginEnd(px(16));
        r.addView(hint,hp);
        int step=px(46), inset=px(5);
        FrameLayout track=new FrameLayout(this);
        track.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        GradientDrawable glass=new GradientDrawable(), dot=new GradientDrawable(), back=new GradientDrawable();
        glass.setCornerRadius(px(30));
        dot.setShape(GradientDrawable.OVAL);
        back.setCornerRadius(px(28));
        track.setBackground(glass);
        r.setBackground(back);
        r.addView(track,new LinearLayout.LayoutParams(count*step+2*inset,step+2*inset));
        View cursor=new View(this);
        cursor.setBackground(dot);
        cursor.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams circle=new FrameLayout.LayoutParams(step,step,Gravity.LEFT|Gravity.CENTER_VERTICAL);
        circle.leftMargin=inset;
        track.addView(cursor,circle);
        ImageView[] glyph=new ImageView[count];
        for(int n=0;n<count;n++){
            ImageView g=glyph[n]=new ImageView(this);
            g.setImageResource(icons[n]);
            FrameLayout.LayoutParams gp=new FrameLayout.LayoutParams(px(25),px(25),Gravity.LEFT|Gravity.CENTER_VERTICAL);
            gp.leftMargin=inset+(ar?count-1-n:n)*step+(step-gp.width)/2;
            track.addView(g,gp);
        }
        class Switch {
            android.animation.ValueAnimator fade;
            int tint=colors[a.choice];
            void color(int c){
                tint=c;
                glass.setColor((c&0xffffff)|0x1d000000);
                dot.setColor((c&0xffffff)|0x38000000);
                hint.setTextColor(c);
            }
            void render(boolean animate){
                int target=colors[a.choice];
                if(fade!=null) fade.cancel();
                cursor.animate().cancel();
                float x=(ar?count-1-a.choice:a.choice)*step;
                if(animate && motion){
                    cursor.animate().translationX(x).setDuration(380)
                        .setInterpolator(new android.view.animation.PathInterpolator(.2f,.8f,.24f,1f)).start();
                    fade=android.animation.ValueAnimator.ofArgb(tint,target);
                    fade.setDuration(320);
                    fade.addUpdateListener(v->color((int)v.getAnimatedValue()));
                    fade.start();
                }else{cursor.setTranslationX(x);color(target);}
                for(int n=0;n<count;n++)glyph[n].setColorFilter(n==a.choice?target:0x85d4dfec);
                hint.setText(labels[a.choice]);
                r.setContentDescription(a.label+"، "+labels[a.choice]);
            }
            final Runnable hide=()->hint.animate().alpha(0).translationX(ar?-px(7):px(7)).setDuration(motion?320:0).start();
            void reveal(){
                hint.removeCallbacks(hide);
                hint.animate().cancel();
                hint.animate().alpha(1).translationX(0).setDuration(motion?160:0).start();
                hint.postDelayed(hide,1500);
            }
            void cycle(int delta){
                a.choice=(a.choice+count+delta)%count;
                render(true);
                reveal();
            }
        }
        Switch control=new Switch();
        control.render(false);
        back.setColor(0x17ffffff);
        r.setOnFocusChangeListener((v,f)->{
            back.setColor(f?0x99212d3b:0x17ffffff);
            back.setStroke(f?Math.max(1,px(2)):0,0xd9ffffff);
            if(f) control.reveal();
            else {hint.removeCallbacks(control.hide);control.hide.run();}
            if(motion)r.animate().scaleX(f?1.015f:1).scaleY(f?1.015f:1).setDuration(160).start();
        });
        r.setOnClickListener(v->control.cycle(1));
        r.setOnKeyListener((v,key,event)->{
            boolean left=key==android.view.KeyEvent.KEYCODE_DPAD_LEFT;
            if(!left && key!=android.view.KeyEvent.KEYCODE_DPAD_RIGHT)return false;
            if(event.getAction()==android.view.KeyEvent.ACTION_DOWN && event.getRepeatCount()==0)
                control.cycle(left==ar?1:-1);
            return true;
        });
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
        if (off + removed == 0) { info.setText(t("لم تختر أي تطبيق للتعطيل أو الحذف.", "Nothing selected: every app will stay.")); return; }
        page(780, false);
        box.addView(heading(t("تأكيد التغييرات", "Confirm changes")));
        LinearLayout tiles = new LinearLayout(this);
        tiles.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        tiles.setGravity(Gravity.CENTER);
        if (off > 0) tiles.addView(tile(off, t("للتعطيل", "to disable"), t("يمكن تفعيله لاحقًا", "reversible"), 0xFFF0D79A), tileSize());
        if (removed > 0) tiles.addView(tile(removed, t("للحذف", "to remove"), t("يشمل بيانات التطبيق", "permanent, with data"), 0xFFFF7A7F), tileSize());
        box.addView(tiles, below(24));
        info = note(22, 0xFFFF9A9E, removed > 0 ? t("ستُحذف التطبيقات التالية وبياناتها من الجهاز: ", "Removing: ") + gone : "");
        box.addView(info, below(removed > 0 ? 18 : 0));
        View no = button(t("رجوع", "Back"), false, this::appsPage);
        box.addView(buttons(button(t("تأكيد وتنفيذ", "OK, Apply"), true, () -> apply(apps)), no), below(22));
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
                java.util.Set<String> ledger = Ledger.withCopy(this, a);
                java.util.Set<String> kept = essential();
                int off = 0, removed = 0, failed = 0;
                for (App x : apps) {
                    if (x.choice != KEEP && kept.contains(x.pkg)) { failed++; continue; }
                    if (x.choice == OFF) {
                        if (a.shell("pm disable-user --user 0 " + x.pkg).contains("disabled")) {
                            ledger.add(x.pkg);
                            Ledger.write(this, ledger);   // saved at once, so Undo works even if the connection drops
                            Ledger.copy(a, ledger);
                            off++;
                        } else failed++;
                    } else if (x.choice == REMOVE && x.removable) {
                        if (a.shell("pm uninstall --user 0 " + x.pkg).contains("Success")) removed++; else failed++;
                    }
                }
                final String done = t("عدد التطبيقات المعطّلة: " + off + "، والمحذوفة: " + removed + (failed > 0 ? "، وتعذّر تنفيذ الإجراء على " + failed : "") + ". لا تنسَ إيقاف «تصحيح أخطاء USB».",
                        "Done: " + off + " disabled, " + removed + " removed" + (failed > 0 ? ", " + failed + " refused" : "") + ". Remember to turn USB debugging off.");
                ui.post(() -> {
                    if (!initial) { home(); info.setText(done); return; }
                    page(1120,false);
                    stage(true);
                    box.addView(note(26,Glass.TEXT,done));
                    View next = button(t("اختيار الواجهة","Choose style"),true,this::style);
                    box.addView(buttons(next),below(20));
                    next.requestFocus();
                });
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
        g.setColor(primary ? (initial ? 0xCCFFFFFF : Glass.GOLD) : 0x24FFFFFF);
        r.setBackground(g);
        r.setTextColor(primary ? 0xFF1A1405 : 0xFFFFFFFF);
        r.setOnFocusChangeListener((v, f) -> {
            g.setColor(f ? 0xFFFFFFFF : primary ? (initial ? 0xCCFFFFFF : Glass.GOLD) : 0x24FFFFFF);
            r.setTextColor(f ? 0xFF1A1405 : primary ? 0xFF1A1405 : 0xFFFFFFFF);
            r.animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).setDuration(200).start();
        });
        r.setOnClickListener(v -> click.run());
        return r;
    }
}
