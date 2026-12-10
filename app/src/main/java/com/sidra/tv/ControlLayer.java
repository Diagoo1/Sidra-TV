package com.sidra.tv;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.List;

/**
 * The status pill (the profile's face), the control centre it opens and the profile picker, built to APL Launcher's own
 * measurements (its launcher.css, a 1920 x 1080 screen): 542 px panel, 240 px columns, 113 px cells, glass tiles that turn
 * white when focused, 160 px avatars in a two-column grid. Native Views only; nothing is drawn while it is closed.
 */
final class ControlLayer extends FrameLayout {
    interface Host {
        void blockContent(boolean block);
        void clean();
        void profileChanged();
    }

    private static final int W = 1920;
    private static final int INK = 0xFF1C1C1E, INK_SUB = 0xFF6E6E73, WHITE_FOCUS = 0xFFF5F5F7;
    private static final int TILE = 0x331A1C24;   // the picture shows through: blurred, under a light tint

    private final float u;
    private final boolean ar;
    private final Host host;
    private final Backdrop backdrop;
    private final AudioManager audio;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final View dim;
    private final FrameLayout panelBox;
    private final FrameLayout pickerBox;
    private final FrameLayout playerBox;   // the player, in its own space beside the panel
    private final GlassCard pill;
    private final ImageView pillFace;
    private TextView volumeValue;
    private View volumeFill;
    private FrameLayout volumeTrack;
    private T sleepTimer;
    private final Runnable sleepNow = new Runnable() {
        @Override public void run() {
            meta().edit().putLong("sleepAt", 0).apply();
            getContext().startActivity(new Intent(getContext(), SaverPreview.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    };

    ControlLayer(Context c, Backdrop backdrop, Host host) {
        super(c);
        this.host = host;
        this.backdrop = backdrop;
        u = c.getResources().getDisplayMetrics().widthPixels / (float) W;
        ar = L.ar(c);
        audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        setClipChildren(false);

        dim = new View(c);
        GradientDrawable g = new GradientDrawable(ar ? GradientDrawable.Orientation.LEFT_RIGHT : GradientDrawable.Orientation.RIGHT_LEFT, new int[]{0x9E000000, 0x61000000, 0x40000000});
        g.setGradientCenter(0.45f, 0.5f);
        dim.setBackground(g);
        dim.setVisibility(GONE);
        addView(dim, new LayoutParams(-1, -1));

        panelBox = new FrameLayout(c);
        panelBox.setVisibility(GONE);
        addView(panelBox, edge(542, 32, 42));
        playerBox = new FrameLayout(c);
        playerBox.setVisibility(GONE);
        playerBox.setClipChildren(false);
        addView(playerBox, edge(460, 104, 600));
        pickerBox = new FrameLayout(c);
        pickerBox.setVisibility(GONE);
        addView(pickerBox, edge(420, 120, 70));

        // the status pill: the profile's face, in glass, at the corner the control centre opens from
        pill = new GlassCard(c, px(31));
        pill.source = backdrop;
        pill.tintColor = 0x401A1C24;   // light glass, like the cards: the photo shows through
        pill.setForeground(glassRing(px(7), false));
        pill.setGravity(Gravity.CENTER);
        pillFace = new ImageView(c);
        pill.addView(pillFace, new LinearLayout.LayoutParams(px(46), px(46)));
        pill.setFocusable(true);
        pill.setClickable(true);
        pill.setOnFocusChangeListener((v, f) -> { pill.animate().scaleX(f ? 1.12f : 1f).scaleY(f ? 1.12f : 1f).setDuration(200).start(); pill.setForeground(f ? ringOutside(6, 10) : glassRing(px(7), false)); });
        pill.setOnClickListener(v -> openPanel());
        LayoutParams pl = new LayoutParams(px(62), px(62));
        pl.topMargin = px(32);
        if (ar) pl.leftMargin = px(42); else pl.leftMargin = px(W - 42 - 62);
        addView(pill, pl);
        paintFace(pillFace, Prefs.profile(c));
        long at = meta().getLong("sleepAt", 0);
        if (at > System.currentTimeMillis()) handler.postDelayed(sleepNow, at - System.currentTimeMillis());
    }

    private android.content.SharedPreferences meta() { return getContext().getSharedPreferences("sidra_meta", Context.MODE_PRIVATE); }

    private int px(float v) { return Math.round(v * u); }

    private LayoutParams edge(float w, float top, float side) {
        LayoutParams lp = new LayoutParams(px(w), -2);
        lp.topMargin = px(top);
        lp.leftMargin = ar ? px(side) : px(W - side - w);
        return lp;
    }

    /** the focus frame: a glass band around the picture, never on top of it */
    private android.graphics.drawable.Drawable ringOutside(float out, float band) { return new android.graphics.drawable.InsetDrawable(glassRing(px(band), true), -px(out)); }

    /** a see-through ring with a lit edge, bright where the light falls (top-left) and again bottom-right */
    private static android.graphics.drawable.Drawable glassRing(final float band, final boolean strong) {
        return new android.graphics.drawable.Drawable() {
            private final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG),
                edge = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG), lip = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            @Override protected void onBoundsChange(android.graphics.Rect r) {
                fill.setStyle(android.graphics.Paint.Style.STROKE);
                fill.setStrokeWidth(band);
                fill.setShader(new android.graphics.LinearGradient(r.left, r.top, r.right, r.bottom,
                    strong ? new int[] {0x99FFFFFF, 0x40FFFFFF, 0x66FFFFFF} : new int[] {0x4DFFFFFF, 0x12FFFFFF, 0x26FFFFFF}, null, android.graphics.Shader.TileMode.CLAMP));
                edge.setStyle(android.graphics.Paint.Style.STROKE);
                edge.setStrokeWidth(Math.max(1.5f, band * 0.24f));
                edge.setShader(new android.graphics.LinearGradient(r.left, r.top, r.right, r.bottom,
                    strong ? new int[] {0xFFFFFFFF, 0x66FFFFFF, 0x40FFFFFF, 0xE6FFFFFF} : new int[] {0xA6FFFFFF, 0x26FFFFFF, 0x14FFFFFF, 0x66FFFFFF},
                    new float[] {0f, 0.35f, 0.65f, 1f}, android.graphics.Shader.TileMode.CLAMP));
                lip.setStyle(android.graphics.Paint.Style.STROKE);
                lip.setStrokeWidth(1f);
                lip.setColor(strong ? 0x66FFFFFF : 0x26FFFFFF);
            }

            @Override public void draw(android.graphics.Canvas c) {
                android.graphics.Rect r = getBounds();
                float x = r.exactCenterX(), y = r.exactCenterY(), out = Math.min(r.width(), r.height()) / 2f;
                c.drawCircle(x, y, out - band / 2f, fill);
                c.drawCircle(x, y, out - edge.getStrokeWidth() / 2f, edge);
                c.drawCircle(x, y, out - band, lip);
            }

            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(android.graphics.ColorFilter f) { }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    private Bitmap face(int index) {
        String f = Prefs.FACES[index % Prefs.FACES.length];
        try (InputStream in = getContext().getAssets().open("avatars/" + f + ".png")) { return BitmapFactory.decodeStream(in); } catch (Exception e) { return null; }
    }

    /** a round badge: pastel of the profile colour with its 3D face (APL's recipe) */
    private void paintFace(ImageView v, int index) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(Prefs.pastel(Prefs.AVATAR[index % Prefs.AVATAR.length]));
        Bitmap b = face(index);
        v.setImageBitmap(b);
        v.setPadding(px(3), px(7), px(3), px(2));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setBackground(g);
    }

    private TextView txt(float size, int color, android.graphics.Typeface face) {
        TextView t = new TextView(getContext());
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * u);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        t.setLayoutDirection(L.dir(getContext()));
        return t;
    }

    /** the pill steps aside when the home is scrolled down to the apps, so it never sits on top of anything */
    void pillShown(boolean shown) { if (!isOpen()) pill.animate().alpha(shown ? 1f : 0f).setDuration(150).start(); }

    /** a lifted tile and its shadow reach past its box: nothing in the panel may crop them */
    private static void unclip(View v) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            g.setClipChildren(false);
            g.setClipToPadding(false);
            for (int i = 0; i < g.getChildCount(); i++) unclip(g.getChildAt(i));
        }
    }

    boolean isOpen() { return panelBox.getVisibility() == VISIBLE || pickerBox.getVisibility() == VISIBLE; }

    void close() {
        dim.setVisibility(GONE);
        panelBox.setVisibility(GONE);
        playerBox.setVisibility(GONE);
        playerBox.removeAllViews();
        pickerBox.setVisibility(GONE);
        pill.setAlpha(1f);
        host.blockContent(false);
        pill.requestFocus();
    }

    // ---------- a tile ----------

    /** one glass tile: pill, big, round or slider; white and a little larger when focused */
    private final class T {
        final GlassCard card;
        final ImageView ico;
        final TextView title, sub;
        final boolean round;
        int tint;
        boolean on;
        boolean focused;

        T(int iconRes, String t, String s, int tint, int kind, float w, float h, final Runnable action) {
            Context c = getContext();
            round = kind == ROUND;
            this.tint = tint;
            float radius = kind == BIG ? 44 : h / 2f;
            card = new GlassCard(c, px(radius));
            card.photo = true;
            card.source = backdrop;
            card.tintColor = TILE;
            card.setLayoutDirection(L.dir(c));
            card.setFocusable(true);
            card.setClickable(true);
            ico = new ImageView(c);
            ico.setImageResource(iconRes);
            ico.setColorFilter(0xFFFFFFFF);
            title = txt(kind == BIG ? 26 : 24, 0xFFFFFFFF, Fonts.bold(c));
            sub = txt(19, 0x9EFFFFFF, Fonts.regular(c));
            title.setText(t);
            sub.setText(s == null ? "" : s);
            if (kind == BIG) {
                card.setOrientation(LinearLayout.VERTICAL);
                card.setGravity(Gravity.CENTER);
                card.addView(ico, new LinearLayout.LayoutParams(px(84), px(84)));
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
                tl.topMargin = px(16);
                card.addView(title, tl);
            } else if (kind == ROUND) {
                card.setGravity(Gravity.CENTER);
                card.addView(ico, new LinearLayout.LayoutParams(px(50), px(50)));
            } else {
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setPadding(px(16), 0, px(16), 0);
                ico.setPadding(px(11), px(11), px(11), px(11));
                ico.setBackground(Glass.fill(0x1FFFFFFF, px(24)));
                LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(px(48), px(48));
                il.setMarginEnd(px(12));
                card.addView(ico, il);
                LinearLayout col = new LinearLayout(c);
                col.setOrientation(LinearLayout.VERTICAL);
                title.setGravity(Gravity.START);
                sub.setGravity(Gravity.START);
                title.setMaxLines(1);
                if (ar) { title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 21 * u); sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 17 * u); }
                title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                sub.setMaxLines(1);
                sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
                col.addView(title);
                col.addView(sub);
                card.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            card.setOnFocusChangeListener((v, f) -> { focused = f; look(); });
            card.setOnClickListener(v -> action.run());
            card.setLayoutParams(new LinearLayout.LayoutParams(px(w), px(h)));
            look();
        }

        void setSub(String s) { sub.setText(s); }

        void setOn(boolean o) { on = o; look(); }

        void look() {
            int ink = focused ? INK : 0xFFFFFFFF;
            card.solid = focused || (round && on);
            card.tintColor = focused ? WHITE_FOCUS : (round && on ? tint : TILE);
            title.setTextColor(ink);
            sub.setTextColor(focused ? INK_SUB : 0x9EFFFFFF);
            ico.setColorFilter(round && on && focused ? tint : ink);
            if (!round) {
                int bg = on ? tint : (focused ? 0x12000000 : 0x1FFFFFFF);
                ico.setBackground(Glass.fill(bg, px(24)));
                if (on) ico.setColorFilter(0xFFFFFFFF);
            }
            float s = focused ? (round ? 1.1f : 1.06f) : 1f;
            card.animate().scaleX(s).scaleY(s).setDuration(320).setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
            card.lift(focused);
            card.invalidate();
        }
    }

    private static final int PILL = 0, BIG = 1, ROUND = 2;

    private LinearLayout row(LinearLayout into, float gapBelow) {
        LinearLayout r = new LinearLayout(getContext());
        r.setLayoutDirection(L.dir(getContext()));
        r.setClipChildren(false);
        r.setClipToPadding(false);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = px(gapBelow);
        into.addView(r, lp);
        return r;
    }

    private void gap(LinearLayout r, float w) { r.addView(new View(getContext()), new LinearLayout.LayoutParams(px(w), 1)); }

    private void launch(Intent i) {
        try { getContext().startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
    }

    private boolean online() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.Network n = cm.getActiveNetwork();
            android.net.NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
            return nc != null && nc.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (RuntimeException e) { return false; }
    }

    private boolean quiet() {
        try { return ((NotificationManager) getContext().getSystemService(Context.NOTIFICATION_SERVICE)).getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL; } catch (RuntimeException e) { return false; }
    }

    private static final int[] TIMER_MIN = {0, 15, 30, 60, 90};

    private String timerSub() {
        long at = meta().getLong("sleepAt", 0), left = at - System.currentTimeMillis();
        if (left <= 0) return ar ? "غير مضبوط" : "Not set";
        long m = Math.max(1, Math.round(left / 60000.0));
        return L.digits(getContext(), m + (ar ? " د" : " min"));
    }

    // ---------- the control centre ----------

    void openPanel() {
        final Context c = getContext();
        panelBox.removeAllViews();
        pickerBox.setVisibility(GONE);
        dim.setVisibility(VISIBLE);
        panelBox.setVisibility(VISIBLE);
        playerBox.removeAllViews();
        playerBox.addView(new NowPlaying(c, backdrop, true), new LayoutParams(-1, -2));
        playerBox.setVisibility(VISIBLE);
        unclip(panelBox);
        pill.setAlpha(0f);
        host.blockContent(true);

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(24), 0, px(24), px(12));
        col.setClipChildren(false);
        col.setClipToPadding(false);
        panelBox.addView(col, new LayoutParams(-1, -2));

        // head: the time, the settings circle and the profile's face
        LinearLayout head = row(col, 12);
        head.setPadding(px(6), 0, px(6), 0);
        TextView time = txt(34, 0xFFFFFFFF, Fonts.bold(c));
        time.setText(Dates.clockShort(c));
        head.addView(time, new LinearLayout.LayoutParams(0, px(60), 1f));
        time.setGravity(Gravity.CENTER_VERTICAL);
        final GlassCard tune = new GlassCard(c, px(29));
        tune.photo = true;
        tune.source = backdrop;
        tune.tintColor = 0x4D788092;
        tune.setGravity(Gravity.CENTER);
        final ImageView ti = new ImageView(c);
        ti.setImageResource(R.drawable.ic_tune);
        ti.setColorFilter(0xFFFFFFFF);
        tune.addView(ti, new LinearLayout.LayoutParams(px(30), px(30)));
        tune.setFocusable(true);
        tune.setClickable(true);
        tune.setOnFocusChangeListener((v, f) -> { tune.solid = f; tune.tintColor = f ? WHITE_FOCUS : 0x4D788092; ti.setColorFilter(f ? INK : 0xFFFFFFFF); tune.animate().scaleX(f ? 1.1f : 1f).scaleY(f ? 1.1f : 1f).setDuration(200).start(); tune.invalidate(); });
        tune.setOnClickListener(v -> { close(); Guard.ask(c, () -> c.startActivity(new Intent(c, SettingsActivity.class))); });
        head.addView(tune, new LinearLayout.LayoutParams(px(58), px(58)));
        gap(head, 14);
        final ImageView avatar = new ImageView(c);
        paintFace(avatar, Prefs.profile(c));
        final FrameLayout av = new FrameLayout(c);
        av.addView(avatar, new LayoutParams(-1, -1));
        av.setFocusable(true);
        av.setClickable(true);
        av.setOnFocusChangeListener((v, f) -> {
            av.setForeground(f ? ringOutside(9, 8) : null);
            av.animate().scaleX(f ? 1.18f : 1f).scaleY(f ? 1.18f : 1f).setDuration(220).start();
        });
        av.setOnClickListener(v -> openPicker());
        head.addView(av, new LinearLayout.LayoutParams(px(58), px(58)));

        // 240 + 14 + 240: the big power tile is as tall as the two cells beside it (113 + 14 + 113)
        LinearLayout r1 = row(col, 14);
        T sleep = new T(R.drawable.ic_power, ar ? "نوم" : "Sleep", null, 0, BIG, 240, 240, () -> { close(); launch(new Intent(c, SaverPreview.class)); });
        r1.addView(sleep.card);
        gap(r1, 14);
        LinearLayout side = new LinearLayout(c);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setClipChildren(false);
        side.setGravity(Gravity.CENTER_VERTICAL);
        r1.addView(side, new LinearLayout.LayoutParams(px(240), px(240)));
        final boolean on = online();
        T wifi = new T(R.drawable.ic_wifi, "Wi-Fi", on ? (ar ? "متصل" : "Connected") : (ar ? "غير متصل" : "Not connected"), 0xFF0A84FF, PILL, 240, 113, () -> launch(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        wifi.setOn(on);
        side.addView(wifi.card);
        T dnd = new T(R.drawable.ic_moon, ar ? "عدم الإزعاج" : "Do Not Disturb", quiet() ? (ar ? "مفعّل" : "On") : (ar ? "متوقف" : "Off"), 0xFF5E5CE6, PILL, 240, 113, () -> launch(new Intent("android.settings.ZEN_MODE_SETTINGS")));
        dnd.setOn(quiet());
        ((LinearLayout.LayoutParams) dnd.card.getLayoutParams()).topMargin = px(14);
        side.addView(dnd.card);

        LinearLayout r2 = row(col, 14);
        r2.addView(new T(R.drawable.ic_volume, ar ? "الصوت" : "Audio", ar ? "سماعات التلفزيون" : "TV Speakers", 0, PILL, 240, 113, () -> launch(new Intent(Settings.ACTION_SOUND_SETTINGS))).card);
        gap(r2, 14);
        sleepTimer = new T(R.drawable.ic_timer, ar ? "مؤقت النوم" : "Sleep Timer", timerSub(), 0xFFFF9F0A, PILL, 240, 113, this::cycleTimer);
        sleepTimer.setOn(meta().getLong("sleepAt", 0) > System.currentTimeMillis());
        r2.addView(sleepTimer.card);

        LinearLayout r3 = row(col, 14);
        r3.setGravity(Gravity.CENTER);
        r3.addView(new T(R.drawable.ic_bin, ar ? "تنظيف" : "Free memory", null, 0, ROUND, 113, 113, () -> host.clean()).card);
        gap(r3, 14);
        r3.addView(new T(R.drawable.ic_access, ar ? "تسهيلات الوصول" : "Accessibility", null, 0, ROUND, 113, 113, () -> launch(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).card);
        gap(r3, 14);
        r3.addView(new T(R.drawable.ic_cast, ar ? "البث" : "Cast", null, 0, ROUND, 113, 113, () -> launch(new Intent("android.settings.CAST_SETTINGS"))).card);
        gap(r3, 14);
        r3.addView(new T(R.drawable.ic_input, ar ? "المصادر" : "Sources", null, 0, ROUND, 113, 113, () -> { close(); launch(new Intent("android.settings.SETTINGS")); }).card);

        LinearLayout r4 = row(col, 14);
        r4.addView(volumeTile());

        LinearLayout r5 = row(col, 14);
        r5.addView(new T(R.drawable.ic_image, ar ? "شاشة التوقف" : "Screensaver", ar ? "ابدأ" : "Start", 0, PILL, 240, 113, () -> { close(); launch(new Intent(c, SaverPreview.class)); }).card);
        gap(r5, 14);
        r5.addView(new T(R.drawable.ic_gear, ar ? "الإعدادات" : "Settings", ar ? "كل الإعدادات" : "All settings", 0, PILL, 240, 113, () -> { close(); Guard.ask(c, () -> c.startActivity(new Intent(c, SettingsActivity.class))); }).card);

        LinearLayout r6 = row(col, 0);
        r6.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        r6.addView(new T(R.drawable.ic_search, ar ? "بحث" : "Search", null, 0, ROUND, 113, 113, () -> { close(); launch(new Intent(Intent.ACTION_ASSIST)); }).card);
        gap(r6, 14);
        r6.addView(new T(R.drawable.ic_phone, ar ? "الهاتف" : "Phone", null, 0, ROUND, 113, 113, () -> { close(); c.startActivity(new Intent(c, SettingsActivity.class).putExtra("page", "phone").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }).card);

        wifi.card.requestFocus();
    }

    private void cycleTimer() {
        long at = meta().getLong("sleepAt", 0), left = at - System.currentTimeMillis();
        int cur = 0;
        if (left > 0) { long m = Math.round(left / 60000.0); for (int i = 1; i < TIMER_MIN.length; i++) if (m <= TIMER_MIN[i]) { cur = i; break; } if (cur == 0) cur = TIMER_MIN.length - 1; }
        int next = (cur + 1) % TIMER_MIN.length;
        handler.removeCallbacks(sleepNow);
        if (TIMER_MIN[next] == 0) meta().edit().putLong("sleepAt", 0).apply();
        else {
            long when = System.currentTimeMillis() + TIMER_MIN[next] * 60000L;
            meta().edit().putLong("sleepAt", when).apply();
            handler.postDelayed(sleepNow, TIMER_MIN[next] * 60000L);
        }
        sleepTimer.setSub(timerSub());
        sleepTimer.setOn(TIMER_MIN[next] != 0);
    }

    private View volumeTile() {
        final Context c = getContext();
        final GlassCard t = new GlassCard(c, px(56.5f));
        t.photo = true;
        t.source = backdrop;
        t.tintColor = TILE;
        t.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(24), 0, px(26), 0);
        t.setFocusable(true);
        t.setClickable(true);
        final ImageView ic = new ImageView(c);
        ic.setImageResource(R.drawable.ic_volume);
        ic.setColorFilter(0xFFFFFFFF);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(px(40), px(40));
        il.setMarginEnd(px(20));
        t.addView(ic, il);
        volumeTrack = new FrameLayout(c);
        volumeTrack.setBackground(Glass.fill(0x33FFFFFF, px(8)));
        volumeFill = new View(c);
        volumeFill.setBackground(Glass.fill(0xFFFFFFFF, px(8)));
        volumeTrack.addView(volumeFill, new FrameLayout.LayoutParams(0, -1, Gravity.LEFT));
        t.addView(volumeTrack, new LinearLayout.LayoutParams(0, px(16), 1f));
        volumeValue = txt(25, 0xFFFFFFFF, Fonts.bold(c));
        volumeValue.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(px(64), -2);
        vl.setMarginStart(px(16));
        t.addView(volumeValue, vl);
        volumeTrack.post(this::paintVolume);
        t.setOnFocusChangeListener((v, f) -> {
            t.solid = f;
            t.tintColor = f ? WHITE_FOCUS : TILE;
            ic.setColorFilter(f ? INK : 0xFFFFFFFF);
            volumeValue.setTextColor(f ? INK : 0xFFFFFFFF);
            volumeTrack.setBackground(Glass.fill(f ? 0x1F000000 : 0x33FFFFFF, px(8)));
            volumeFill.setBackground(Glass.fill(f ? 0xFF1D1D1F : 0xFFFFFFFF, px(8)));
            t.animate().scaleX(f ? 1.06f : 1f).scaleY(f ? 1.06f : 1f).setDuration(320).setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
            t.lift(f);
            t.invalidate();
        });
        t.setOnKeyListener((v, key, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (key == KeyEvent.KEYCODE_DPAD_RIGHT || key == KeyEvent.KEYCODE_DPAD_LEFT) {
                int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.max(0, Math.min(max, cur + (key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1))), 0);
                paintVolume();
                return true;
            }
            return false;
        });
        t.setLayoutParams(new LinearLayout.LayoutParams(px(494), px(113)));
        return t;
    }

    private void paintVolume() {
        int max = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        ViewGroup.LayoutParams lp = volumeFill.getLayoutParams();
        lp.width = Math.round(volumeTrack.getWidth() * (cur / (float) max));
        volumeFill.setLayoutParams(lp);
        volumeValue.setText(String.valueOf(Math.round(100f * cur / max)));
    }

    // ---------- the profiles ----------

    private void openPicker() {
        final Context c = getContext();
        panelBox.setVisibility(GONE);
        playerBox.setVisibility(GONE);
        playerBox.removeAllViews();
        pickerBox.removeAllViews();
        pickerBox.setVisibility(VISIBLE);
        unclip(pickerBox);
        dim.setVisibility(VISIBLE);
        host.blockContent(true);
        List<String> names = Prefs.profiles(c);
        int cur = Prefs.profile(c);
        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setLayoutDirection(L.dir(c));
        grid.setClipChildren(false);
        pickerBox.addView(grid, new LayoutParams(-1, -2));
        int total = names.size() + (names.size() < Prefs.FACES.length ? 1 : 0);
        LinearLayout row = null;
        View first = null;
        for (int i = 0; i < total; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(c);
                row.setLayoutDirection(L.dir(c));
                row.setClipChildren(false);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                rl.bottomMargin = px(26);
                grid.addView(row, rl);
            }
            final boolean add = i == names.size();
            final int idx = i;
            View item = profile(add ? null : names.get(i), i, !add && i == cur, add);
            item.setOnClickListener(v -> {
                if (add) Prefs.addProfile(c); else Prefs.setProfile(c, idx);
                host.profileChanged();
            });
            LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(px(190), -2);
            if (i % 2 == 1) il.setMarginStart(px(40));
            row.addView(item, il);
            if (first == null || (!add && i == cur)) first = item;
        }
        if (first != null) first.requestFocus();
    }

    private View profile(String name, int index, boolean selected, boolean add) {
        final Context c = getContext();
        FrameLayout box = new FrameLayout(c);
        box.setClipChildren(false);
        box.setFocusable(true);
        box.setClickable(true);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setClipChildren(false);
        final FrameLayout faceBox = new FrameLayout(c);
        faceBox.setClipChildren(false);
        ImageView face = new ImageView(c);
        if (add) {
            face.setBackground(Glass.fill(0x59768092, px(80)));
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(0x59768092);
            face.setBackground(g);
            face.setImageResource(R.drawable.ic_plus);
            face.setColorFilter(0xFFFFFFFF);
            face.setPadding(px(50), px(50), px(50), px(50));
        } else paintFace(face, index);
        faceBox.addView(face, new LayoutParams(-1, -1));
        col.addView(faceBox, new LinearLayout.LayoutParams(px(160), px(160)));
        TextView n = txt(26, 0xD9FFFFFF, Fonts.bold(c));
        n.setText(add ? (ar ? "إضافة" : "Add") : name);
        n.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
        nl.topMargin = px(12);
        col.addView(n, nl);
        box.addView(col, new LayoutParams(-1, -2));
        if (selected) {
            ImageView ck = new ImageView(c);
            ck.setImageResource(R.drawable.ic_check);
            ck.setColorFilter(0xFFFFFFFF);
            ck.setPadding(px(8), px(8), px(8), px(8));
            GradientDrawable gb = new GradientDrawable();
            gb.setShape(GradientDrawable.OVAL);
            gb.setColor(0xFF30D158);
            ck.setBackground(gb);
            LayoutParams cl = new LayoutParams(px(40), px(40), Gravity.TOP | Gravity.END);
            cl.setMarginEnd(px(14));
            cl.topMargin = px(2);
            box.addView(ck, cl);
        }
        box.setOnFocusChangeListener((v, f) -> {
            faceBox.setForeground(f ? ringOutside(13, 11) : null);
            faceBox.animate().scaleX(f ? 1.12f : 1f).scaleY(f ? 1.12f : 1f).setDuration(240).start();
            n.setTextColor(f ? 0xFFFFFFFF : 0xD9FFFFFF);
        });
        return box;
    }
}
