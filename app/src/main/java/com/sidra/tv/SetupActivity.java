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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * «TV setup»: Sidra sets itself up from the TV, with no computer. It talks to the TV's own debugging service (AdbSelf), asks the person's OK once
 * on the TV, then grants its permissions, switches on the arrows service, makes itself the home and (optionally) speeds the TV up. Everything can be undone.
 */
public class SetupActivity extends Activity {
    private static final String PKG = "com.sidra.tv", SERVICE = "com.sidra.tv/com.sidra.tv.RemoteAccess";
    private static final Pattern PROTECTED = Pattern.compile("^(android|com\\.android\\..*|com\\.google\\.android\\.(gms|gsf|webview|permissioncontroller|packageinstaller|inputmethod.*|tvlauncher|tts|tv.*)|com\\.sidra\\.tv|com\\.google\\.android\\.apps\\.tv\\..*)$");
    private static final String LEDGER = "setup_disabled";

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
        scrim.setBackgroundColor(0x40000000);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        GlassCard card = new GlassCard(this, px(56));
        card.source = bd;
        card.tintColor = 0x66161A28;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(px(60), px(44), px(60), px(40));
        GradientDrawable rim = new GradientDrawable();
        rim.setCornerRadius(px(56));
        rim.setStroke(Math.max(2, px(3)), 0xB3D9B25F);
        card.setForeground(rim);
        box = card;
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        sv.addView(card, new FrameLayout.LayoutParams(-1, -2));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(1100), -1, Gravity.CENTER_HORIZONTAL);
        lp.topMargin = px(50);
        lp.bottomMargin = px(50);
        root.addView(sv, lp);
        setContentView(root);
        home();
    }

    @Override protected void onStart() { super.onStart(); bd.start(); }
    @Override protected void onStop() { bd.stop(); super.onStop(); }
    @Override public void onBackPressed() { if (busy) return; finish(); }

    // ---------- pages ----------
    private void home() {
        box.removeAllViews();
        marks.clear();
        TextView title = tv(54, Glass.TEXT, Fonts.bold(this));
        title.setText(t("إعداد تلفزيوني", "TV setup"));
        box.addView(title);
        TextView sub = tv(26, Glass.SUB, Fonts.regular(this));
        sub.setText(t("يجهّز سِدرة من التلفزيون نفسه بلا كمبيوتر: الصلاحيات، خدمة الأسهم، الشاشة الرئيسية، وتسريع الحركات. كل شيء يمكن التراجع عنه.", "Sets Sidra up from the TV itself, no computer: permissions, the arrows service, the home screen and faster animations. Everything can be undone."));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = px(10);
        box.addView(sub, sp);

        String[] steps = {t("الاتصال بتصحيح الأخطاء في التلفزيون", "Connect to the TV's debugging"), t("الصلاحيات", "Permissions"), t("خدمة الأسهم لباقي التطبيقات", "Arrows service for other apps"), t("الشاشة الرئيسية", "Home screen"), t("تسريع الحركات", "Faster animations")};
        for (String s : steps) {
            TextView m = tv(30, 0xB3FFFFFF, Fonts.medium(this));
            m.setText("○   " + s);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
            mp.topMargin = px(18);
            box.addView(m, mp);
            marks.add(m);
        }
        info = tv(24, 0xFFF0D79A, Fonts.regular(this));
        info.setText(t("قبل البدء: فعّل «تصحيح أخطاء USB» من خيارات المطوّر في إعدادات التلفزيون. سيسألك التلفزيون «السماح؟» مرة واحدة، اختر «السماح دائماً».", "Before you start: turn on USB debugging in the TV's Developer options. The TV will ask 'Allow?' once; choose Always allow."));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = px(26);
        box.addView(info, ip);

        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        View start = button(t("ابدأ الإعداد", "Start setup"), true, this::runSetup);
        row.addView(start, bw());
        row.addView(button(t("تعطيل تطبيقات", "Turn off apps"), false, this::appsPage), bw());
        row.addView(button(t("تراجع", "Undo"), false, this::undo), bw());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = px(30);
        box.addView(row, rp);
        start.requestFocus();
    }

    private LinearLayout.LayoutParams bw() {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, px(76), 1f);
        l.setMargins(px(8), 0, px(8), 0);
        return l;
    }

    private void mark(int i, String text, int state) {
        TextView m = marks.get(i);
        m.setText((state == 0 ? "…   " : state == 1 ? "✓   " : state == 2 ? "✗   " : "○   ") + text);
        m.setTextColor(state == 0 ? 0xFFF0D79A : state == 1 ? 0xFF6FE39A : state == 2 ? 0xFFFF7A7F : 0xB3FFFFFF);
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
                for (String c : new String[] {"appops set " + PKG + " SYSTEM_ALERT_WINDOW allow", "appops set " + PKG + " REQUEST_INSTALL_PACKAGES allow", "appops set " + PKG + " SCHEDULE_EXACT_ALARM allow", "pm grant " + PKG + " android.permission.POST_NOTIFICATIONS", "dumpsys deviceidle whitelist +" + PKG}) a.shell(c);
                mk(1, t("تم منح الصلاحيات (العرض فوق التطبيقات، التحديثات، التنبيهات، البطارية)", "Permissions granted (overlay, updates, alarms, battery)"), 1);

                mk(2, t("خدمة الأسهم لباقي التطبيقات", "Arrows service for other apps"), 0);
                String cur = a.shell("settings get secure enabled_accessibility_services").trim();
                if (!cur.contains(SERVICE)) {
                    a.shell("settings put secure enabled_accessibility_services '" + (cur.isEmpty() || cur.equals("null") ? SERVICE : cur + ":" + SERVICE) + "'");
                    a.shell("settings put secure accessibility_enabled 1");
                }
                mk(2, t("خدمة الأسهم تعمل", "Arrows service is on"), 1);

                mk(3, t("الشاشة الرئيسية", "Home screen"), 0);
                a.shell("cmd role add-role-holder --user 0 android.app.role.HOME " + PKG);
                boolean home = a.shell("cmd role get-role-holders --user 0 android.app.role.HOME").contains(PKG);
                mk(3, home ? t("سِدرة هي الشاشة الرئيسية", "Sidra is the home screen") : t("لم يقبل التلفزيون الضبط: اضغط زر الرئيسية واختر سِدرة", "The TV did not accept it: press Home and choose Sidra"), home ? 1 : 2);

                mk(4, t("تسريع الحركات", "Faster animations"), 0);
                for (String k : new String[] {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}) a.shell("settings put global " + k + " 0.5");
                mk(4, t("الحركات أسرع (٠٫٥×)", "Animations faster (0.5x)"), 1);
                say(t("انتهى الإعداد. سأحذف مفتاح الاتصال الآن. لا تنسَ إيقاف «تصحيح أخطاء USB» من خيارات المطوّر.", "Setup done. The connection key is being deleted now. Remember to turn USB debugging off in Developer options."));
            } catch (java.io.IOException e) {
                say(t("انقطع الاتصال أثناء الإعداد. أعد المحاولة.", "The connection dropped during setup. Try again."));
            } finally {
                if (a != null) a.close();
                AdbSelf.forgetKey(this);
                busy = false;
            }
        }, "sidra-setup").start();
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

    // ---------- apps to turn off ----------
    private void appsPage() {
        if (busy) return;
        busy = true;
        box.removeAllViews();
        TextView title = tv(46, Glass.TEXT, Fonts.bold(this));
        title.setText(t("تعطيل تطبيقات", "Turn off apps"));
        box.addView(title);
        info = tv(24, 0xFFF0D79A, Fonts.regular(this));
        info.setText(t("جارٍ القراءة من التلفزيون… قد يظهر «السماح؟» مرة.", "Reading from the TV… it may ask 'Allow?' once."));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = px(10);
        box.addView(info, ip);
        new Thread(() -> {
            AdbSelf a = null;
            List<String> pk = new ArrayList<>();
            try {
                a = open(t("اختر «السماح دائماً» على التلفزيون.", "Choose Always allow on the TV."));
                if (a != null) for (String l : a.shell("pm list packages -e").split("\n")) {
                    l = l.trim();
                    if (l.startsWith("package:")) { String p = l.substring(8); if (!PROTECTED.matcher(p).matches()) pk.add(p); }
                }
            } catch (java.io.IOException ignored) {
            } finally { if (a != null) a.close(); }
            final boolean ok = !pk.isEmpty();
            ui.post(() -> { busy = false; if (ok) listPage(pk); else { home(); } });
        }, "sidra-apps").start();
    }

    private void listPage(List<String> pk) {
        box.removeAllViews();
        final List<String> picked = new ArrayList<>();
        TextView title = tv(46, Glass.TEXT, Fonts.bold(this));
        title.setText(t("اختر ما تريد تعطيله", "Pick what to turn off"));
        box.addView(title);
        info = tv(24, 0xFFF0D79A, Fonts.regular(this));
        info.setText(t("التعطيل قابل للتراجع (زر «تراجع»). تجنّب ما لا تعرفه: خدمات النظام والتطبيقات الأساسية مخفية من القائمة.", "Turning off is reversible (Undo). Avoid what you do not know; system essentials are hidden from the list."));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = px(8);
        box.addView(info, ip);
        PackageManager pm = getPackageManager();
        for (final String p : pk) {
            String label = p;
            try { ApplicationInfo ai = pm.getApplicationInfo(p, 0); CharSequence c = pm.getApplicationLabel(ai); if (c != null && !c.toString().equals(p)) label = c + "  ·  " + p; } catch (PackageManager.NameNotFoundException ignored) { }
            final TextView r = pill(label);
            r.setOnClickListener(v -> {
                if (picked.contains(p)) { picked.remove(p); r.setText(r.getText().toString().replace("☑", "☐")); }
                else { picked.add(p); r.setText(r.getText().toString().replace("☐", "☑")); }
            });
            r.setText("☐   " + label);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, px(64));
            rp.topMargin = px(8);
            box.addView(r, rp);
        }
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        row.addView(button(t("تعطيل المحدد", "Turn off selected"), true, () -> disable(picked)), bw());
        row.addView(button(t("رجوع", "Back"), false, this::home), bw());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = px(24);
        box.addView(row, rp);
    }

    private void disable(final List<String> picked) {
        if (busy || picked.isEmpty()) return;
        busy = true;
        info.setText(t("جارٍ التعطيل…", "Turning off…"));
        new Thread(() -> {
            AdbSelf a = null;
            try {
                a = open(t("اختر «السماح دائماً» على التلفزيون.", "Choose Always allow on the TV."));
                if (a == null) return;
                StringBuilder ledger = new StringBuilder(Prefs.get(this, LEDGER, ""));
                int n = 0;
                for (String p : picked) if (a.shell("pm disable-user --user 0 " + p).contains("disabled")) { ledger.append(ledger.length() > 0 ? "," : "").append(p); n++; }
                Prefs.put(this, LEDGER, ledger.toString());
                final int done = n;
                say(t("عُطّل " + done + " تطبيق. «تراجع» في الصفحة الأولى يعيدها.", done + " apps turned off. Undo on the first page brings them back."));
            } catch (java.io.IOException e) {
                say(t("انقطع الاتصال.", "The connection dropped."));
            } finally {
                if (a != null) a.close();
                AdbSelf.forgetKey(this);
                busy = false;
            }
        }, "sidra-disable").start();
    }

    // ---------- bits ----------
    private TextView tv(float size, int color, Typeface face) {
        TextView x = new TextView(this);
        x.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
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
        g.setColor(primary ? 0xFFD9B25F : 0x24FFFFFF);
        r.setBackground(g);
        r.setTextColor(primary ? 0xFF1A1405 : 0xFFFFFFFF);
        r.setOnFocusChangeListener((v, f) -> {
            g.setColor(f ? 0xFFFFFFFF : primary ? 0xFFD9B25F : 0x24FFFFFF);
            r.setTextColor(f ? 0xFF1A1405 : primary ? 0xFF1A1405 : 0xFFFFFFFF);
            r.animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).setDuration(200).start();
        });
        r.setOnClickListener(v -> click.run());
        return r;
    }
}
