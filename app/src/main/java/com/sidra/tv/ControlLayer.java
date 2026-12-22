package com.sidra.tv;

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
    private int tile = 0x261A1C24;   // every button of the panel, the same: the home cards' glass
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
    /** the little gold "1" on the corner button while a newer version is waiting */
    private final TextView mark;
    private final ImageView pillFace;
    private TextView volumeValue;
    private View volumeFill;
    private FrameLayout volumeTrack;
    ControlLayer(Context c, Backdrop backdrop, Host host) {
        super(c);
        this.host = host;
        this.backdrop = backdrop;
        // drawn for 1920×1080: the tighter side decides, or a screen wider than 16:9 stacks the lower rows on each other
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        u = Math.min(dm.widthPixels / (float) W, dm.heightPixels / 1080f);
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
        pill.tintColor = 0x261A1C24;   // the same glass as the home cards: the photo shows through
        pill.even = true;
        pill.setForeground(glassRing(px(6), false));
        pill.setGravity(Gravity.CENTER);
        pillFace = new ImageView(c);
        pill.addView(pillFace, new LinearLayout.LayoutParams(px(50), px(50)));
        pill.setFocusable(true);
        pill.setClickable(true);
        pill.setOnFocusChangeListener((v, f) -> { pill.animate().scaleX(f ? 1.12f : 1f).scaleY(f ? 1.12f : 1f).setDuration(200).start(); pill.setForeground(glassRing(px(6), f)); });   // one band of glass between the picture and the rim
        pill.setOnClickListener(v -> openPanel());
        LayoutParams pl = new LayoutParams(px(62), px(62));
        pl.topMargin = px(32);
        if (ar) pl.leftMargin = px(42); else pl.leftMargin = px(W - 42 - 62);
        addView(pill, pl);
        paintFace(pillFace, Prefs.profile(c));
        mark = txt(15, 0xFF1A1405, Fonts.bold(c));
        mark.setText(L.digits(c, "1"));
        mark.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable gold = new android.graphics.drawable.GradientDrawable();
        gold.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        gold.setColor(Glass.GOLD);
        gold.setStroke(px(2), 0xCCFFFFFF);
        mark.setBackground(gold);
        mark.setElevation(px(40));
        LayoutParams ml = new LayoutParams(px(26), px(26));
        ml.topMargin = px(26);
        ml.leftMargin = pl.leftMargin + (ar ? px(42) : -px(6));
        addView(mark, ml);
        badge();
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

    /** one see-through ring: an even band of frosted white with a single fine edge that catches the light */
    private static android.graphics.drawable.Drawable glassRing(final float band, final boolean lit) {
        return new android.graphics.drawable.Drawable() {
            private final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG),
                edge = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            @Override protected void onBoundsChange(android.graphics.Rect r) {
                fill.setStyle(android.graphics.Paint.Style.STROKE);
                fill.setStrokeWidth(band);
                fill.setShader(new android.graphics.LinearGradient(r.left, r.top, r.right, r.bottom,
                    lit ? new int[] {0x8CFFFFFF, 0x4DFFFFFF, 0x73FFFFFF} : new int[] {0x59FFFFFF, 0x26FFFFFF, 0x40FFFFFF}, null, android.graphics.Shader.TileMode.CLAMP));
                edge.setStyle(android.graphics.Paint.Style.STROKE);
                edge.setStrokeWidth(Math.max(1.5f, band * 0.18f));
                edge.setShader(new android.graphics.LinearGradient(r.left, r.top, r.right, r.bottom,
                    lit ? new int[] {0xF2FFFFFF, 0x73FFFFFF, 0xCCFFFFFF} : new int[] {0x99FFFFFF, 0x33FFFFFF, 0x66FFFFFF}, null, android.graphics.Shader.TileMode.CLAMP));
            }

            @Override public void draw(android.graphics.Canvas c) {
                android.graphics.Rect r = getBounds();
                float x = r.exactCenterX(), y = r.exactCenterY(), out = Math.min(r.width(), r.height()) / 2f;
                c.drawCircle(x, y, out - band / 2f, fill);
                c.drawCircle(x, y, out - edge.getStrokeWidth() / 2f, edge);
            }

            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(android.graphics.ColorFilter f) { }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    /** the profile's white symbol; the glass under it belongs to whatever holds it */
    private void paintFace(ImageView v, int index) {
        v.setImageResource(Prefs.FACES[index % Prefs.FACES.length]);
        java.util.List<String> names = Prefs.profiles(v.getContext());
        if (index < names.size()) v.setContentDescription(names.get(index));
        v.setColorFilter(0xFFFFFFFF);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        // the symbol takes the middle half of the circle, whatever its size
        v.addOnLayoutChangeListener((x, l, t, r, b, ol, ot, orr, ob) -> {
            final int p = Math.round((r - l) * 0.24f);
            if (x.getPaddingLeft() != p) x.post(() -> x.setPadding(p, p, p, p));
        });
    }

    /** the name of the network the TV is on, or null. Android tells it only with the location permission: asked once, never again if refused */
    private String wifiName() {
        Context c = getContext();
        if (c.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            if (c instanceof android.app.Activity && !BuildConfig.VERSION_NAME.equals(meta().getString("asked_wifi_name_for", ""))) {
                // once per version: a "no" given once must not hide the name for good
                meta().edit().putString("asked_wifi_name_for", BuildConfig.VERSION_NAME).apply();
                ((android.app.Activity) c).requestPermissions(new String[] {android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, 7);
            }
            return null;
        }
        android.net.wifi.WifiManager w = c.getApplicationContext().getSystemService(android.net.wifi.WifiManager.class);
        String name = w == null || w.getConnectionInfo() == null ? null : w.getConnectionInfo().getSSID();
        if (name == null || name.isEmpty() || name.contains("unknown ssid")) return null;   // a cable, or the TV's location is switched off
        return name.length() > 1 && name.startsWith("\"") && name.endsWith("\"") ? name.substring(1, name.length() - 1) : name;
    }

    private TextView txt(float size, int color, android.graphics.Typeface face) {
        TextView t = new TextView(getContext());
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        t.setLayoutDirection(L.dir(getContext()));
        return t;
    }

    /** the pill steps aside when the home is scrolled down to the apps, so it never sits on top of anything */
    void pillShown(boolean shown) {
        if (isOpen()) return;
        pill.animate().alpha(shown ? 1f : 0f).setDuration(150).start();
        mark.animate().alpha(shown ? 1f : 0f).setDuration(150).start();
    }

    void focusPill() { pill.requestFocus(); }

    void badge() { mark.setVisibility(Updater.waiting(getContext()) != null ? VISIBLE : GONE); }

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

    /** while the panel is open the remote stays in it: pushing past an edge must not send the focus somewhere unseen */
    @Override
    public View focusSearch(View focused, int direction) {
        View next = super.focusSearch(focused, direction);
        if (isOpen() && inPanel(focused) && (next == null || !inPanel(next))) return focused;
        return next;
    }

    private boolean inPanel(View v) {
        for (android.view.ViewParent p = v == null ? null : v.getParent(); p != null; p = p.getParent())
            if (p == panelBox || p == playerBox || p == pickerBox) return true;
        return false;
    }

    void close() {
        dim.setVisibility(GONE);
        panelBox.setVisibility(GONE);
        playerBox.setVisibility(GONE);
        playerBox.removeAllViews();
        pickerBox.setVisibility(GONE);
        pill.setAlpha(1f);
        mark.setAlpha(1f);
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
        private boolean big;
        int tint;
        boolean on;
        boolean focused;

        T(int iconRes, String t, String s, int tint, int kind, float w, float h, final Runnable action) {
            Context c = getContext();
            round = kind == ROUND;
            this.tint = tint;
            float radius = kind == BIG ? 44 : h / 2f;
            card = new GlassCard(c, px(radius));
            card.source = backdrop;
            card.even = true;
            card.tintColor = tile;
            card.setContentDescription(t);   // the round ones show a sign only; a screen reader says their name
            big = kind == BIG;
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
                ico.setPadding(px(17), px(17), px(17), px(17));   // the symbol stays inside its circle
                card.addView(ico, new LinearLayout.LayoutParams(px(84), px(84)));
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
                tl.topMargin = px(16);
                card.addView(title, tl);
            } else if (kind == ROUND) {
                card.setGravity(Gravity.CENTER);
                card.addView(ico, new LinearLayout.LayoutParams(px(h * 0.44f), px(h * 0.44f)));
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
                // both lines start from the same side, also when one of them is in English (a network's name)
                title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                sub.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                title.setMaxLines(1);
                if (ar) { title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (21 * u) * Fonts.k); sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (17 * u) * Fonts.k); }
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
            card.tintColor = focused ? WHITE_FOCUS : (round && on ? tint : tile);
            title.setTextColor(ink);
            sub.setTextColor(focused ? INK_SUB : 0x9EFFFFFF);
            ico.setColorFilter(round && on && focused ? tint : ink);
            if (!round) {
                int bg = on ? tint : (focused ? 0x12000000 : 0x1FFFFFFF);
                ico.setBackground(Glass.fill(bg, px(big ? 42 : 24)));   // always a circle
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

    // ---------- the control centre ----------

    void openPanel() {
        final Context c = getContext();
        tile = 0x261A1C24;
        panelBox.removeAllViews();
        pickerBox.setVisibility(GONE);
        dim.setVisibility(VISIBLE);
        panelBox.setVisibility(VISIBLE);
        playerBox.removeAllViews();
        playerBox.addView(new NowPlaying(c, backdrop, true), new LayoutParams(-1, -2));
        playerBox.setVisibility(VISIBLE);
        unclip(panelBox);
        pill.setAlpha(0f);
        mark.setAlpha(0f);
        host.blockContent(true);

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(24), 0, px(24), px(12));
        col.setClipChildren(false);
        col.setClipToPadding(false);
        panelBox.addView(col, new LayoutParams(-1, -2));

        // head: the time and the profile's face
        LinearLayout head = row(col, 12);
        head.setPadding(px(6), 0, px(6), 0);
        TextView time = txt(34, 0xFFFFFFFF, Fonts.bold(c));
        time.setText(Dates.clockShort(c));
        head.addView(time, new LinearLayout.LayoutParams(0, px(60), 1f));
        time.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(new T(Prefs.FACES[Prefs.profile(c) % Prefs.FACES.length], Prefs.profiles(c).get(Prefs.profile(c)), null, 0, ROUND, 58, 58, this::openPicker).card);

        // 240 + 14 + 240: the big Mushaf tile is as tall as the two cells beside it (113 + 14 + 113)
        LinearLayout r1 = row(col, 14);
        T mushaf = new T(R.drawable.ic_book, ar ? "المصحف" : "Mushaf", null, 0, BIG, 240, 240,
                () -> { close(); c.startActivity(new Intent(c, MushafActivity.class)); });
        r1.addView(mushaf.card);
        gap(r1, 14);
        LinearLayout side = new LinearLayout(c);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setClipChildren(false);
        side.setGravity(Gravity.CENTER_VERTICAL);
        r1.addView(side, new LinearLayout.LayoutParams(px(240), px(240)));
        final boolean on = online();
        final String net = on ? wifiName() : null;
        T wifi = new T(R.drawable.ic_wifi, ar ? "واي فاي" : "Wi-Fi", net != null ? net : on ? (ar ? "متصل" : "Connected") : (ar ? "غير متصل" : "Not connected"), 0xFF0A84FF, PILL, 240, 113, () -> launch(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        wifi.setOn(on);
        side.addView(wifi.card);
        // our own quiet: the TV's settings have no such page on these sets. Off, one hour, two hours, off
        final T[] hush = new T[1];
        hush[0] = new T(R.drawable.ic_moon, ar ? "عدم الإزعاج" : "Do Not Disturb", hushText(), 0xFF5E5CE6, PILL, 240, 113, () -> {
            int now = Scenes.hush(c);
            Scenes.setHush(c, now == 0 ? 1 : now == 1 ? 2 : 0);
            hush[0].setSub(hushText());
            hush[0].setOn(Scenes.hush(c) != 0);
        });
        T dnd = hush[0];
        dnd.setOn(Scenes.hush(c) != 0);
        ((LinearLayout.LayoutParams) dnd.card.getLayoutParams()).topMargin = px(14);
        side.addView(dnd.card);

        LinearLayout r2 = row(col, 14);
        r2.addView(new T(R.drawable.ic_volume, ar ? "الصوت" : "Audio", ar ? "سماعات التلفزيون" : "TV Speakers", 0, PILL, 240, 113, () -> launch(new Intent(Settings.ACTION_SOUND_SETTINGS))).card);
        gap(r2, 14);
        r2.addView(new T(R.drawable.ic_timer, ar ? "النوم الهادئ" : "Calm sleep", ar ? "مؤقت وتعتيم" : "Timer and dimming", 0, PILL, 240, 113, () -> { close(); c.startActivity(new Intent(c, SleepActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }).card);

        LinearLayout r3 = row(col, 14);
        r3.setGravity(Gravity.CENTER);
        r3.addView(new T(R.drawable.ic_power, ar ? "نوم" : "Sleep", null, 0, ROUND, 113, 113, () -> { close(); RemoteAccess.sleepOrAsk(c); }).card);
        gap(r3, 14);
        r3.addView(new T(R.drawable.ic_bin, ar ? "تنظيف" : "Free memory", null, 0, ROUND, 113, 113, () -> host.clean()).card);
        gap(r3, 14);
        // the one cog. Sidra's settings say what a press opens; holding it always brings Sidra's own, so they can't be locked out
        T cog = new T(R.drawable.ic_gear, ar ? "الإعدادات" : "Settings", null, 0, ROUND, 113, 113, () -> { close(); DeviceStatus.openSettings(c); });
        cog.card.setOnLongClickListener(v -> { close(); c.startActivity(new Intent(c, SettingsActivity.class)); return true; });
        r3.addView(cog.card);
        gap(r3, 14);
        r3.addView(new T(R.drawable.ic_input, ar ? "المصادر" : "Sources", null, 0, ROUND, 113, 113, () -> Sources.open(getContext())).card);   // its menu comes up over the control centre, which stays

        LinearLayout r4 = row(col, 14);
        r4.addView(volumeTile());

        LinearLayout rb = row(col, 14);
        rb.addView(brightTile());

        LinearLayout r5 = row(col, 14);
        r5.addView(new T(R.drawable.ic_image, ar ? "شاشة التوقف" : "Screensaver", ar ? "ابدأ" : "Start", 0, PILL, 240, 113, () -> { close(); launch(new Intent(c, SaverPreview.class)); }).card);
        gap(r5, 14);
        // the scenes, lit while one is on
        T scenes = new T(R.drawable.av_star, ar ? "المشاهد" : "Scenes", Scenes.guests(c) ? (ar ? "الضيوف" : "Guests") : Scenes.cinema(c) ? (ar ? "السينما" : "Cinema") : (ar ? "بضغطة واحدة" : "One press"), Glass.GOLD, PILL, 240, 113, this::openScenes);
        scenes.setOn(Scenes.guests(c) || Scenes.cinema(c));
        r5.addView(scenes.card);

        LinearLayout r6 = row(col, 0);
        r6.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        r6.addView(new T(R.drawable.ic_search, ar ? "بحث" : "Search", null, 0, ROUND, 113, 113, () -> { close(); launch(new Intent(c, SearchActivity.class)); }).card);
        gap(r6, 14);
        r6.addView(new T(R.drawable.ic_phone, ar ? "الهاتف" : "Phone", null, 0, ROUND, 113, 113, () -> { close(); c.startActivity(new Intent(c, SettingsActivity.class).putExtra("page", "phone").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }).card);


        // the add-ons the person pinned here: beside Search and Phone, so the panel grows no taller
        boolean pinned = false;
        for (final Addons.Addon a : Addons.ALL) {
            if (!Addons.shortcut(c, a)) continue;
            gap(r6, 14);
            T pin = new T(a.icon, a.name(c), null, 0, ROUND, 113, 113, () -> { close(); launch(Addons.open(a.id)); });
            pin.card.setContentDescription(a.name(c));
            r6.addView(pin.card);
            pinned = true;
        }

        final String newer = Updater.waiting(c);
        if (newer != null) {
            gap(r6, 14);
            T up = new T(R.drawable.ic_refresh, ar ? "تحديث جديد" : "New update", pinned ? null : L.digits(c, newer.replace("v", "")), Glass.GOLD, pinned ? ROUND : PILL, pinned ? 113 : 240, 113, () -> { close(); c.startActivity(new Intent(c, SettingsActivity.class).putExtra("page", "updates").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); });
            up.setOn(true);
            r6.addView(up.card);
        }

        // the person's own order: the same rows, moved or put away
        LinearLayout[] rows = {r1, r2, r3, r4, rb, r5, r6};
        for (LinearLayout r : rows) col.removeView(r);
        LinearLayout last = null;
        for (int i : PanelLayout.order(c)) {
            if (PanelLayout.hidden(c, i)) continue;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) rows[i].getLayoutParams();
            lp.bottomMargin = px(14);
            col.addView(rows[i], lp);
            last = rows[i];
        }
        if (last != null) ((LinearLayout.LayoutParams) last.getLayoutParams()).bottomMargin = 0;

        // Android 11 refuses focus to a view that has not been laid out yet, which left the panel deaf to the remote
        final View start = wifi.card.getParent() != null && !PanelLayout.hidden(c, 0) ? wifi.card : cog.card;
        if (!start.requestFocus()) start.post(start::requestFocus);
        start.post(() -> { if (panelBox.getVisibility() == VISIBLE && !panelBox.hasFocus()) start.requestFocus(); });
    }

    private String hushText() {
        int h = Scenes.hush(getContext());
        return h == 0 ? (ar ? "متوقف" : "Off") : h == 1 ? (ar ? "لمدة ساعة" : "For an hour") : (ar ? "لمدة ساعتين" : "For two hours");
    }

    private View volumeTile() {
        final Context c = getContext();
        final GlassCard t = new GlassCard(c, px(40));
        t.source = backdrop;
        t.even = true;
        t.tintColor = tile;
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
            t.tintColor = f ? WHITE_FOCUS : tile;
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
        t.setLayoutParams(new LinearLayout.LayoutParams(px(494), px(80)));
        return t;
    }

    /** how bright the picture is: left and right change it, OK opens night mode and warmth */
    private View brightTile() {
        final Context c = getContext();
        final GlassCard t = new GlassCard(c, px(40));
        t.source = backdrop;
        t.even = true;
        t.tintColor = tile;
        t.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(px(24), 0, px(26), 0);
        t.setFocusable(true);
        t.setClickable(true);
        final ImageView ic = new ImageView(c);
        ic.setImageResource(R.drawable.ic_sun);
        ic.setColorFilter(0xFFFFFFFF);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(px(40), px(40));
        il.setMarginEnd(px(20));
        t.addView(ic, il);
        final FrameLayout track = new FrameLayout(c);
        track.setBackground(Glass.fill(0x33FFFFFF, px(8)));
        final View fill = new View(c);
        fill.setBackground(Glass.fill(0xFFFFFFFF, px(8)));
        track.addView(fill, new FrameLayout.LayoutParams(0, -1, Gravity.LEFT));
        t.addView(track, new LinearLayout.LayoutParams(0, px(16), 1f));
        final TextView value = txt(25, 0xFFFFFFFF, Fonts.bold(c));
        value.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(px(64), -2);
        vl.setMarginStart(px(16));
        t.addView(value, vl);
        final Runnable paint = () -> {
            int level = Dimmer.isNight(c) ? Dimmer.nightLevel(c) : Dimmer.day(c);
            ViewGroup.LayoutParams lp = fill.getLayoutParams();
            lp.width = Math.round(track.getWidth() * (level / 100f));
            fill.setLayoutParams(lp);
            value.setText(String.valueOf(level));
        };
        track.post(paint);
        brightPaint = paint;
        t.setOnFocusChangeListener((v, f) -> {
            t.solid = f;
            t.tintColor = f ? WHITE_FOCUS : tile;
            ic.setColorFilter(f ? INK : 0xFFFFFFFF);
            value.setTextColor(f ? INK : 0xFFFFFFFF);
            track.setBackground(Glass.fill(f ? 0x1F000000 : 0x33FFFFFF, px(8)));
            fill.setBackground(Glass.fill(f ? 0xFF1D1D1F : 0xFFFFFFFF, px(8)));
            t.animate().scaleX(f ? 1.06f : 1f).scaleY(f ? 1.06f : 1f).setDuration(320).setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
            t.lift(f);
            t.invalidate();
        });
        t.setOnKeyListener((v, key, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN || (key != KeyEvent.KEYCODE_DPAD_RIGHT && key != KeyEvent.KEYCODE_DPAD_LEFT)) return false;
            if (!mayDim()) return true;
            boolean night = Dimmer.isNight(c);
            int now = night ? Dimmer.nightLevel(c) : Dimmer.day(c);
            int next = Math.max(Dimmer.LOWEST, Math.min(100, now + (key == KeyEvent.KEYCODE_DPAD_RIGHT ? 5 : -5)));
            Prefs.put(c, night ? "dim_night_level" : "dim_level", String.valueOf(next));
            Prefs.put(c, "dim_on", "1");
            Dimmer.apply(c);
            paint.run();
            return true;
        });
        t.setOnClickListener(v -> openBright(0));
        t.setLayoutParams(new LinearLayout.LayoutParams(px(494), px(80)));
        return t;
    }

    private Runnable brightPaint;

    private boolean mayDim() {
        if (android.provider.Settings.canDrawOverlays(getContext())) return true;
        android.widget.Toast.makeText(getContext(), ar ? "اسمح لسِدرة بالظهور فوق التطبيقات أولاً" : "Allow Sidra to display over apps first", android.widget.Toast.LENGTH_LONG).show();
        return false;
    }

    private String clock(int m) {
        int h = m / 60 % 12 == 0 ? 12 : m / 60 % 12;
        return L.digits(getContext(), h + ":" + (m % 60 < 10 ? "0" : "") + m % 60) + (m < 720 ? (ar ? " ص" : " AM") : (ar ? " م" : " PM"));
    }

    private String percent(int v) { return L.digits(getContext(), v + "%"); }

    /** every setting of the dimming: left and right change a row, OK switches it */
    private void openBright(int focus) {
        final Context c = getContext();
        panelBox.setVisibility(GONE);
        playerBox.setVisibility(GONE);
        playerBox.removeAllViews();
        pickerBox.removeAllViews();
        pickerBox.setVisibility(VISIBLE);
        pickerBox.setLayoutParams(edge(660, 120, 70));
        unclip(pickerBox);
        dim.setVisibility(VISIBLE);
        host.blockContent(true);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(L.dir(c));
        col.setClipChildren(false);
        pickerBox.addView(col, new LayoutParams(-1, -2));
        TextView head = txt(30, 0xFFFFFFFF, Fonts.bold(c));
        head.setText(ar ? "السطوع" : "Brightness");
        head.setGravity(Gravity.CENTER);
        col.addView(head, new LinearLayout.LayoutParams(-1, -2));
        final TextView status = txt(20, 0xC7FFFFFF, Fonts.regular(c));
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, -2);
        sl.bottomMargin = px(14);
        col.addView(status, sl);
        final TextView hint = txt(19, 0xB3FFFFFF, Fonts.regular(c));
        hint.setGravity(Gravity.CENTER);
        final java.util.List<Runnable> paints = new java.util.ArrayList<>();
        final Runnable all = () -> {
            status.setText(!Dimmer.on(c) ? (ar ? "التعتيم متوقف، الشاشة عادية" : "Dimming is off")
                    : Dimmer.isNight(c) ? (ar ? "الوضع الليلي شغال: " : "Night mode now: ") + percent(Dimmer.nightLevel(c)) + (ar ? "، دفء " : ", warmth ") + percent(Dimmer.warmth(c))
                            + (Dimmer.mode(c) == 2 ? (ar ? "، لحد " : ", until ") + clock(Dimmer.to(c)) : "")
                    : (ar ? "السطوع دلوقتي " : "Brightness now ") + percent(Dimmer.day(c)));
            for (Runnable r : paints) r.run();
        };
        final String[] names = ar ? new String[] {"التعتيم", "السطوع", "الوضع الليلي", "سطوع الليل", "دفء اللون", "بداية الليل", "نهاية الليل"}
                : new String[] {"Dimming", "Brightness", "Night mode", "Night brightness", "Warmth", "Night starts", "Night ends"};
        final String[] about = ar ? new String[] {"إيقافه يرجّع الشاشة عادية فوراً، والإعدادات تفضل محفوظة", "سطوع الصورة خارج الوضع الليلي", "متوقف، أو شغال دلوقتي، أو بمواعيد كل يوم", "سطوع الصورة في الوضع الليلي", "في الوضع الليلي بس: أزرق أقل وصورة أدفى", "كل ضغطة يمين أو شمال ربع ساعة", "كل ضغطة يمين أو شمال ربع ساعة"}
                : new String[] {"Off puts the screen back to normal; the settings stay", "Outside night mode", "Off, on now, or between two times every day", "In night mode", "Night mode only: less blue", "Left and right move 15 minutes", "Left and right move 15 minutes"};
        final String[] modes = ar ? new String[] {"متوقف", "شغال دلوقتي", "بمواعيد"} : new String[] {"Off", "On now", "Scheduled"};
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            final GlassCard card = new GlassCard(c, px(32));
            card.source = backdrop;
            card.even = true;
            card.tintColor = tile;
            card.setLayoutDirection(L.dir(c));
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(px(30), 0, px(30), 0);
            card.setFocusable(true);
            card.setClickable(true);
            final boolean slides = k == 1 || k == 3 || k == 4;
            final TextView name = txt(23, 0xFFFFFFFF, Fonts.bold(c)), now = txt(22, 0x9EFFFFFF, Fonts.regular(c));
            name.setText(names[k]);
            now.setGravity(Gravity.END);
            card.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            final FrameLayout track = slides ? new FrameLayout(c) : null;
            final View fill = slides ? new View(c) : null;
            if (slides) {
                track.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                track.addView(fill, new FrameLayout.LayoutParams(0, -1, Gravity.LEFT));
                card.addView(track, new LinearLayout.LayoutParams(px(210), px(10)));
            }
            card.addView(now, new LinearLayout.LayoutParams(px(150), -2));
            final Runnable paint = () -> {
                boolean f = card.isFocused();
                int level = k == 1 ? Dimmer.day(c) : k == 3 ? Dimmer.nightLevel(c) : Dimmer.warmth(c);
                now.setText(k == 0 ? (Dimmer.on(c) ? (ar ? "مفعّل" : "On") : (ar ? "متوقف" : "Off")) : k == 2 ? modes[Dimmer.mode(c)] : k == 5 ? clock(Dimmer.from(c)) : k == 6 ? clock(Dimmer.to(c)) : percent(level));
                name.setTextColor(f ? INK : 0xFFFFFFFF);
                now.setTextColor(f ? INK_SUB : 0x9EFFFFFF);
                if (slides) {
                    track.setBackground(Glass.fill(f ? 0x1F000000 : 0x33FFFFFF, px(5)));
                    fill.setBackground(Glass.fill(f ? 0xFF1D1D1F : 0xFFFFFFFF, px(5)));
                    ViewGroup.LayoutParams lp = fill.getLayoutParams();
                    lp.width = px(210) * level / 100;
                    fill.setLayoutParams(lp);
                }
            };
            paints.add(paint);
            card.setOnFocusChangeListener((v, f) -> {
                card.solid = f;
                card.tintColor = f ? WHITE_FOCUS : tile;
                if (f) hint.setText(about[k]);
                paint.run();
                card.invalidate();
            });
            final java.util.function.IntConsumer change = step -> {
                if (!mayDim()) return;
                if (k == 0) Prefs.put(c, "dim_on", Dimmer.on(c) ? "0" : "1");
                else if (k == 1) Prefs.put(c, "dim_level", String.valueOf(Math.max(Dimmer.LOWEST, Math.min(100, Dimmer.day(c) + 5 * step))));
                else if (k == 2) Prefs.put(c, "dim_night", String.valueOf((Dimmer.mode(c) + step + 3) % 3));
                else if (k == 3) Prefs.put(c, "dim_night_level", String.valueOf(Math.max(Dimmer.LOWEST, Math.min(100, Dimmer.nightLevel(c) + 5 * step))));
                else if (k == 4) Prefs.put(c, "dim_warm", String.valueOf(Math.max(0, Math.min(100, Dimmer.warmth(c) + 10 * step))));
                else Prefs.put(c, k == 5 ? "dim_from_m" : "dim_to_m", String.valueOf(((k == 5 ? Dimmer.from(c) : Dimmer.to(c)) + 15 * step + 1440) % 1440));
                if (k != 0) Prefs.put(c, "dim_on", "1");
                Dimmer.apply(c);
                if (brightPaint != null) brightPaint.run();
                all.run();
            };
            card.setOnKeyListener((v, key, e) -> {
                if (e.getAction() != KeyEvent.ACTION_DOWN || (key != KeyEvent.KEYCODE_DPAD_RIGHT && key != KeyEvent.KEYCODE_DPAD_LEFT)) return false;
                change.accept(key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                return true;
            });
            card.setOnClickListener(v -> { if (!slides) change.accept(1); });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, px(66));
            cl.bottomMargin = px(9);
            col.addView(card, cl);
            if (i == focus) card.postDelayed(card::requestFocus, 80);
        }
        col.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        all.run();
    }

    private void paintVolume() {
        int max = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        ViewGroup.LayoutParams lp = volumeFill.getLayoutParams();
        lp.width = Math.round(volumeTrack.getWidth() * (cur / (float) max));
        volumeFill.setLayoutParams(lp);
        volumeValue.setText(String.valueOf(Math.round(100f * cur / max)));
    }

    // ---------- the scenes ----------

    private void openScenes() {
        final Context c = getContext();
        panelBox.setVisibility(GONE);
        playerBox.setVisibility(GONE);
        playerBox.removeAllViews();
        pickerBox.removeAllViews();
        pickerBox.setVisibility(VISIBLE);
        pickerBox.setLayoutParams(edge(420, 120, 70));
        unclip(pickerBox);
        dim.setVisibility(VISIBLE);
        host.blockContent(true);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(L.dir(c));
        col.setClipChildren(false);
        pickerBox.addView(col, new LayoutParams(-1, -2));
        TextView head = txt(30, 0xFFFFFFFF, Fonts.bold(c));
        head.setText(ar ? "المشاهد" : "Scenes");
        head.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.bottomMargin = px(22);
        col.addView(head, hl);

        T sleep = scene(col, R.drawable.ic_moon, ar ? "النوم" : "Sleep", ar ? "صوت هادئ وشاشة تعتم ثم تقف" : "A quiet sound while the screen fades", false,
            () -> { close(); Scenes.sleep(c); });
        scene(col, R.drawable.ic_book, ar ? "القرآن" : "Quran", ar ? "قارئك المختار مع خلفية هادئة" : "Your reciter over a calm picture", false,
            () -> { close(); Scenes.quran(c); });
        final boolean film = Scenes.cinema(c);
        scene(col, R.drawable.ic_movie, ar ? "السينما" : "Cinema", film ? (ar ? "مفعّل · اضغط لإيقافه" : "On · press to end") : L.digits(c, ar ? "تسكت تنبيهات الأذكار 3 ساعات" : "No dhikr pop-ups for 3 hours"), film, () -> {
            Scenes.setCinema(c, !film);
            android.widget.Toast.makeText(c, film ? (ar ? "رجعت تنبيهات الأذكار" : "Dhikr reminders are back") : (ar ? "وضع السينما: لا تنبيهات أذكار" : "Cinema: no dhikr reminders"), android.widget.Toast.LENGTH_LONG).show();
            close();
        });
        final boolean guests = Scenes.guests(c);
        scene(col, R.drawable.ic_h_person2, ar ? "الضيوف" : "Guests", guests ? (ar ? "مفعّل · اضغط لإيقافه" : "On · press to end") : (ar ? "تختفي التطبيقات والبطاقات" : "Apps and cards are put away"), guests, () -> {
            Runnable flip = () -> { Scenes.setGuests(c, !guests); host.profileChanged(); };
            if (guests && Guard.hasPin(c)) Guard.ask(c, flip); else flip.run();   // a guest cannot bring everything back without the PIN
        });
        if (!sleep.card.requestFocus()) sleep.card.post(sleep.card::requestFocus);
    }

    private T scene(LinearLayout col, int icon, String name, String about, boolean on, Runnable action) {
        T t = new T(icon, name, about, Glass.GOLD, PILL, 440, 113, action);
        t.setOn(on);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) t.card.getLayoutParams();
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = px(16);
        col.addView(t.card);
        return t;
    }

    // ---------- the profiles ----------

    private void openPicker() {
        final Context c = getContext();
        panelBox.setVisibility(GONE);
        playerBox.setVisibility(GONE);
        playerBox.removeAllViews();
        pickerBox.removeAllViews();
        pickerBox.setVisibility(VISIBLE);
        pickerBox.setLayoutParams(edge(420, 120, 70));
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
                Runnable page = () -> { close(); c.startActivity(new android.content.Intent(c, SettingsActivity.class).putExtra("page", "profile").putExtra("who", add ? Prefs.profile(c) : idx)); };
                if (add) Guard.addProfile(c, () -> { host.profileChanged(); page.run(); }); else page.run();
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
            face.setImageResource(R.drawable.ic_plus);
            face.setColorFilter(0xFFFFFFFF);
            face.setPadding(px(50), px(50), px(50), px(50));
        } else paintFace(face, index);
        GlassCard round = new GlassCard(c, px(80));   // frosted glass, like the home cards
        round.source = backdrop;
        round.tintColor = 0x261A1C24;
        round.even = true;
        faceBox.addView(round, new LayoutParams(-1, -1));
        faceBox.addView(face, new LayoutParams(-1, -1));
        col.addView(faceBox, new LinearLayout.LayoutParams(px(160), px(160)));
        TextView n = txt(26, 0xD9FFFFFF, Fonts.bold(c));
        n.setText(add ? (ar ? "إضافة" : "Add") : name);
        n.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
        nl.topMargin = px(24);   // clear of the focus ring around the picture
        col.addView(n, nl);
        box.addView(col, new LayoutParams(-1, -2));
        if (selected) {
            ImageView ck = new ImageView(c);
            ck.setImageResource(R.drawable.ic_tick);
            LayoutParams cl = new LayoutParams(px(46), px(46), Gravity.TOP | Gravity.END);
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
