package com.sidra.tv;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The home. Page one is the screen itself, laid out in a 1280 x 720 grid of units (scaled to the screen); page two, below the dock, is every app.
 * Every part of page one can be switched off in the settings. All Views of this process: no page, no script, no widget host.
 */
public class MainActivity extends Activity {
    private static final int W = 1280, H = 720;
    /** small, medium, large: how many apps in the dock and their size, then the same for the rows under it */
    private static final int[][] SIZES = {
        //  dock: count, width, height, shelf  |  rows: per row, width, height, gap  |  dock gap
        {6, 170, 96, 132, 7, 146, 82, 24, 26},
        {5, 203, 114, 150, 6, 170, 96, 28, 28},
        {4, 240, 135, 171, 5, 208, 117, 32, 32},
    };
    private int perRow = 6;

    void tidy() {
        if (DeviceStatus.openTvCleaner(this)) return;
        DeviceStatus.clean(this);
        Toast.makeText(this, L.ar(this) ? "تم التنظيف" : "Cleaned", Toast.LENGTH_SHORT).show();
        pollStatus();
    }

    /** how many apps the owner wants in each row of the list; 0 leaves it to the app size */
    static int columns(android.content.Context c) {
        try { int n = Integer.parseInt(Prefs.get(c, "columns", "0")); return n >= 4 && n <= 8 ? n : 0; }
        catch (NumberFormatException e) { return 0; }
    }

    static int designEdge(android.content.Context c,String size){
        return Prefs.on(c,"dock")?designShelf(size):632;
    }
    static int designShelf(String size){
        return 628-SIZES["s".equals(size)?0:"l".equals(size)?2:1][3];
    }
    int[] sizes() {
        String s = Prefs.get(this, "tiles", "m");
        int[] size = SIZES[s.equals("s") ? 0 : s.equals("l") ? 2 : 1].clone();
        int places=Prefs.number(this,"dock_count",0,0,12);
        if(places>=4){
            size[0]=places;
            size[8]=Math.max(10,Math.min(26,140/places));
            size[1]=Math.min(size[1],(1056-size[8]*(places-1))/places);
            size[2]=Math.round(size[1]*9f/16f);
        }
        int cols = columns(this);
        if (cols > 0) {   // a chosen number of apps in each row: their width is whatever fills the page
            size[4] = cols;
            size[7] = cols >= 7 ? 22 : cols == 4 ? 32 : 28;
            size[5] = (1280 - 2 * 52) / cols - size[7];
            size[6] = Math.round(size[5] * 9f / 16f);
        }
        return size;
    }
    private final java.util.List<AppTile> gridTiles = new java.util.ArrayList<>();
    private LinearLayout recentBox;
    private String builtRecent = "";

    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private float u;
    private boolean ar;
    private int builtRev, tileFocusIndex;
    private boolean appsDirty;
    private String builtLang;

    Backdrop backdrop;
    CardsRow cards;
    private CardStudio studio;
    private boolean studioDepth;
    private boolean editingStudio() { return studio != null && studio.editing(); }

    private CardStudio makeStudio() {
        int edge = designEdge(this,Prefs.get(this,"tiles","m"));
        CardStudio view = new CardStudio(this, cards, backdrop, studioDepth, edge, u);
        place(page, view, 0, 0, W, H);
        cards.onCardData = view::update;
        cards.onPrayerFrame = view::updatePrayer;
        return view;
    }

    void editStudio(int id) {
        if (Scenes.guests(this) || editingStudio()) return;
        Runnable open = () -> {
            if (studio == null) {
                for (View v : new View[]{cards.verseBox, cards.prayerBox, cards.dhikrBox, smart})
                    if (v != null && v.getParent() == page) v.setVisibility(View.INVISIBLE);
                studio = makeStudio();
                studio.startFrom(shownCards());   // a first edit begins with the cards where they stand, not somewhere else
            }
            scroll.jump(0);
            if (nowBar != null) nowBar.hold(true);
            studio.begin(id);
            sky();
        };
        if (Guard.settingsNeedPin(this) || (Guard.hasPin(this) && !Guard.mayEdit(this, Prefs.profile(this)))) Guard.ask(this, open);
        else open.run();
    }

    /** where the home's own cards stand, in the plane the editor works in; by the editor's numbers: 0 prayer, 1 verse, 3 adhkar */
    private java.util.Map<Integer, int[]> shownCards() {
        java.util.Map<Integer, int[]> at = new java.util.LinkedHashMap<>();
        View[] mine = {cards.prayerBox, cards.verseBox, cards.dhikrBox};
        int[] ids = {0, 1, 3};
        for (int i = 0; i < mine.length; i++) {
            if (mine[i].getParent() != page) continue;
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) mine[i].getLayoutParams();
            at.put(ids[i], new int[]{Math.round(lp.leftMargin / u), Math.round(lp.topMargin / u), Math.round(lp.width / u), Math.round(lp.height / u)});
        }
        return at;
    }

    void closeStudio(boolean saved) {
        if (nowBar != null) nowBar.hold(false);
        refreshHome(null);
        armIdle();
        if (saved) Toast.makeText(this, ar ? "تم حفظ توزيع الكروت" : "Card layout saved", Toast.LENGTH_SHORT).show();
    }
    private FrameLayout page;
    private LinearLayout content;
    private GlideScroll scroll;
    private WeatherIcon wxIcon;
    private TextView wxTemp, wxDetail;
    private TextView greeting, weatherLine, sunLine, time, period, date, banner, dockLabel, cpuV, ramV, diskV;
    private View cpuBar, ramBar, diskBar;
    private LinearLayout dock;
    /** holds the dock and the name above it: what moves in there is drawn again in there only, not over the whole screen */
    private FrameLayout dockZone;
    /** the dock itself: its glass, the plate, and the row of apps (which is {@link #dock}) one over the other */
    private FrameLayout dockBox;
    private ControlLayer control;
    private FrameLayout rootView;
    private NowPlaying nowBar;
    private View veil, allLabel;

    // ---------- the other way to change pages: each page carries its own background ----------
    // The usual way holds the photo still and lets the home's cards travel over it while the soft copy fades in: three
    // whole screens laid one over another on every frame, on a TV whose chip manages about two. This way the home, photo
    // and all, is one finished picture that slides away, and the soft copy slides in under the apps: one screen a frame.
    // Standing still, either page looks exactly as it does the usual way.
    /** which way: this one, unless {@code --es page_glide still} came on the home's intent ({@code slide} goes back), kept until changed */
    private boolean slidePages;
    private View.OnScrollChangeListener pageLook;
    /** the photo the home page is carrying while it is off its place, or null when the page stands as usual */
    private android.graphics.Bitmap carried;
    private long carriedMinute;
    private final android.graphics.Rect seam = new android.graphics.Rect();
    private static final android.graphics.Paint LAID = new android.graphics.Paint();
    static { LAID.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC)); }

    /** called with every step of the scroll; true when the page's background was looked after here */
    private boolean carry(int y, int appsTop) {
        if (page == null) return false;
        if (y <= 0 || !slidePages || appsTop <= 0) {
            if (carried != null) {   // back in its place: the photo behind it shows again, and the page is plain glass over it
                carried = null;
                page.setBackground(null);
                page.setClipBounds(null);
                carriedMinute = 0;
                page.setLayerType(View.LAYER_TYPE_NONE, null);
                veil.setTranslationY(0f);
                veil.setAlpha(0f);
                veil.setVisibility(View.INVISIBLE);
                backdrop.setVisibility(View.VISIBLE);
            }
            return false;
        }
        if (carried == null) {
            android.graphics.Bitmap photo = backdrop.still();
            if (photo == null || backdrop.veiled == null) return false;   // a video, or between two photos: the usual way this time
            carried = photo;
            page.setBackground(new Filled(photo, backdrop, page));
            carriedMinute = System.currentTimeMillis() / 60_000L;
            veil.setAlpha(1f);
            veil.setVisibility(View.VISIBLE);
            backdrop.setVisibility(View.INVISIBLE);   // wholly covered from here on
        } else if (y < page.getHeight()) {
            android.graphics.Bitmap photo = backdrop.still();   // the photo changed while the apps were up
            long minute = System.currentTimeMillis() / 60_000L;   // or the minute turned: a scene's clock is part of the picture
            if (photo != null && (photo != carried || minute != carriedMinute)) { carried = photo; carriedMinute = minute; page.setBackground(new Filled(photo, backdrop, page)); }
        }
        // Where the scroll stands when the apps are up, less a little: the focus brings the page to rest a few steps short of
        // that when it comes to the first row from below, and no sliver of the home may show above the apps then.
        int h = page.getHeight(), rest = Math.max(1, Math.min(h, appsTop - px(36)) - px(64));
        // the line between the two backgrounds: at the bottom of the screen when the home is in place, at its top when the apps are
        int line = y >= rest ? 0 : Math.round(h * (1f - y / (float) rest));
        veil.setTranslationY(line);
        boolean seen = line > 0;
        if (seen) { seam.set(0, 0, page.getWidth(), line + y); page.setClipBounds(seam); }
        // Kept as one picture for as long as it is carried (making it again as it comes back into sight cost the first frames
        // of the way up), and laid down in place of what is under it rather than mixed with it: nothing shows through a page
        // that has its own photo, and mixing a whole screen is what this TV's chip is slowest at.
        if (page.getLayerType() != View.LAYER_TYPE_HARDWARE) page.setLayerType(View.LAYER_TYPE_HARDWARE, LAID);
        return true;
    }

    /** a photo filling its bounds the way the home's background shows it: scaled to cover, cut evenly */
    private static final class Filled extends android.graphics.drawable.Drawable {
        private final android.graphics.Bitmap photo;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.Matrix fit = new android.graphics.Matrix();
        private final Backdrop over;
        private final int side;   // how far in from the background's edge the page begins: on a screen that is not 16:9
        Filled(android.graphics.Bitmap photo, Backdrop over, View page) {
            this.photo = photo;
            this.over = over;
            int[] a = new int[2], b = new int[2];
            page.getLocationInWindow(a);
            over.getLocationInWindow(b);
            side = a[0] - b[0];
            int w = over.getWidth(), h = over.getHeight();
            float s = Math.max(w / (float) photo.getWidth(), h / (float) photo.getHeight());
            fit.setScale(s, s);
            fit.postTranslate(Math.round((w - photo.getWidth() * s) / 2f), Math.round((h - photo.getHeight() * s) / 2f));
        }
        @Override public void draw(android.graphics.Canvas c) {
            int save = c.save();
            c.translate(-side, 0);
            c.drawBitmap(photo, fit, paint);
            over.drawDepth(c);
            c.restoreToCount(save);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }

    private void lab(Intent i) {
        android.content.SharedPreferences lab = getSharedPreferences("lab", 0);
        if (i != null && i.hasExtra("page_glide")) lab.edit().putString("page_glide", String.valueOf(i.getStringExtra("page_glide"))).apply();
        slidePages = !"still".equals(lab.getString("page_glide", "slide"));
    }
    private ImageView wifi;

    private final SaverSound atmoSound = new SaverSound();

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }

    /** the home is drawn on a 1280×720 sheet: the tighter side sizes it, so a screen wider than 16:9 cuts nothing off the bottom */
    static float homeScale(android.content.Context c) {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        return Math.min(dm.widthPixels / (float) W, dm.heightPixels / (float) H);
    }

    @Override
    protected void onCreate(Bundle b) {
        final Context app = getApplicationContext();
        bg.execute(() -> PrayerAlarm.schedule(app));   // off the main thread: working out the prayer times loads the Hijri calendar, a twentieth of a second the first picture need not wait for
        super.onCreate(b);
        if (HomeActivator.recordHomeHit(this, getIntent())) { /* still build normally below so Home stays warm */ }
        lab(getIntent());
        Reciters.replaceRemoved(this);
        boolean setup = SetupActivity.firstInstall(this) && !getIntent().getBooleanExtra("sidra_pair", false);
        boolean welcome = WelcomeActivity.due(this) && !setup;
        if (setup) startActivity(new Intent(this, SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("initial", true));
        if (welcome) startActivity(new Intent(this, WelcomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        build();
        if (!welcome && !setup) takePlace();
        if (welcome) {
            cover = new View(this);
            if (WelcomeActivity.picture(this).exists()) cover.setBackgroundColor(0xFF000000);
            else cover.setBackgroundResource(R.drawable.welcome_bg);
            addContentView(cover, new android.view.ViewGroup.LayoutParams(-1, -1));
            WelcomeActivity.leaving = this::uncover;
            main.postDelayed(this::uncover, 10_000);   // never left covered, whatever happens to the welcome
        }
        IntentFilter apps = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        apps.addAction(Intent.ACTION_PACKAGE_REMOVED);
        apps.addAction(Intent.ACTION_PACKAGE_CHANGED);
        apps.addDataScheme("package");
        registerReceiver(packages, apps);
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(packages); } catch (RuntimeException ignored) { }
        WelcomeActivity.leaving = null;
        main.removeCallbacks(reload);
        super.onDestroy();
    }

    /** refresh apps in-place when packages change, instead of recreating the whole window (which flashed black on TVs) */
    private final Runnable reload = () -> {
        if (isFinishing() || isDestroyed()) return;
        if (!this.resumed || editingStudio()) { appsDirty = true; return; }
        appsDirty = false;
        View had = getCurrentFocus();
        String focusPkg = had instanceof AppTile ? ((AppTile) had).app.pkg : null;
        refreshHome(focusPkg);
    };
    private final android.content.BroadcastReceiver packages = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String pkg = i.getData() == null ? null : i.getData().getSchemeSpecificPart();
            if (pkg == null || getPackageName().equals(pkg)) return;
            String action = i.getAction();
            if (Intent.ACTION_PACKAGE_REMOVED.equals(action) && i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return;
            // Ignore internal component toggles (e.g. Play Services flipping background receivers/services)
            if (Intent.ACTION_PACKAGE_CHANGED.equals(action)) {
                String[] comps = i.getStringArrayExtra(Intent.EXTRA_CHANGED_COMPONENT_NAME_LIST);
                if (comps != null && comps.length > 0) {
                    boolean wholePkg = false;
                    for (String comp : comps) if (pkg.equals(comp)) { wholePkg = true; break; }
                    if (!wholePkg) return;
                }
            }
            AppIcons.drop(pkg);   // an update may bring a new icon
            main.removeCallbacks(reload);
            main.postDelayed(reload, 2000);
        }
    };

    // ---------- building ----------

    private void build() {
        u = homeScale(this);
        ar = L.ar(this);
        builtLang = L.lang(this);
        builtRev = Prefs.rev(this);
        Glass.paint(this);

        FrameLayout root = new FrameLayout(this);
        rootView = root;
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setBackgroundColor(0xFF0B0A07);
        getWindow().setBackgroundDrawable(null);   // the root paints the screen; a second black under it is wasted work
        backdrop = new Backdrop(this, 5 * 60_000L);
        backdrop.depthUse = DepthScenes.HOME;
        backdrop.allowLive = true;
        final int[] shade = {0x66000000, 0x33000000, 0x4D000000, 0xCC000000};
        backdrop.shade = shade;
        backdrop.readAhead();
        backdrop.firstPhoto = () -> rootView.setBackground(null);   // the photo covers it all from now on
        root.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));
        final View scrim = new View(this);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, shade));
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        scrim.setVisibility(View.GONE);
        backdrop.post(() -> { if (backdrop.playsVideo()) scrim.setVisibility(View.VISIBLE); });

        // the soft blurred photo that fades in behind the list of apps once it is scrolled into view
        final android.graphics.Bitmap[] drawn = {null};
        veil = new View(this) {
            @Override public boolean hasOverlappingRendering() { return false; }   // fade it without a full-screen off-screen layer
            private final android.graphics.Rect whole = new android.graphics.Rect();
            private final android.graphics.Paint smooth = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
            @Override protected void onDraw(android.graphics.Canvas c) {
                android.graphics.Bitmap b = backdrop.veiled;
                if (b == null) { c.drawColor(0xB3101218); return; }
                whole.set(0, 0, getWidth(), getHeight());
                c.drawBitmap(b, null, whole, smooth);
            }
        };
        veil.setAlpha(0f);
        veil.setVisibility(View.INVISIBLE);   // a clear full-screen picture is still drawn by the TV on every frame, unless hidden
        root.addView(veil, new FrameLayout.LayoutParams(-1, -1));
        scroll = new GlideScroll(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        // the plate of the rows is a small view under them: it slides without the page being painted again
        final Glider.Plate rowsPlate = new Glider.Plate(this);
        content = new GlideList(this, rowsPlate);
        content.setOrientation(LinearLayout.VERTICAL);
        // each block is drawn once into a picture of its own and then only moved; the photo holds still while the page glides
        content.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override public void onChildViewAdded(View p, View child) { if (((ViewGroup) p).indexOfChild(child) == 0 && child instanceof ViewGroup) { child.post(() -> { ViewGroup home = (ViewGroup) child; for (int i = 0; i < home.getChildCount(); i++) if (home.getChildAt(i) != dockZone) home.getChildAt(i).setLayerType(View.LAYER_TYPE_HARDWARE, null); }); return; } child.setLayerType(View.LAYER_TYPE_HARDWARE, null); }
            @Override public void onChildViewRemoved(View p, View child) { }
        });
        scroll.gliding = backdrop::rest;
        FrameLayout sheet = new FrameLayout(this);
        sheet.addView(rowsPlate, new FrameLayout.LayoutParams(0, 0));
        sheet.addView(content, new FrameLayout.LayoutParams(-1, -2));
        scroll.addView(sheet, new ViewGroup.LayoutParams(-1, -2));
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        final boolean[] top = {true};
        scroll.setOnScrollChangeListener(pageLook = (v, x, y, ox, oy) -> {
            if (top[0] != y < px(30)) {   // only when it changes, not on every frame of a glide
                top[0] = y < px(30);
                if (control != null) control.pillShown(top[0]);
                if (nowBar != null) nowBar.animate().alpha(top[0] ? 1f : 0f).setDuration(150).start();
            }
            int at = allLabel == null ? 0 : allLabel.getTop();
            if (drawn[0] != backdrop.blurNew) { drawn[0] = backdrop.blurNew; veil.invalidate(); }
            if (carry(y, at)) return;
            float a = at <= 0 ? 0f : Math.max(0f, Math.min(1f, (y - (at - px(440))) / (float) px(180)));
            if (a != veil.getAlpha() && (Math.abs(a - veil.getAlpha()) > 0.01f || a == 0f || a == 1f)) { veil.setAlpha(a); veil.setVisibility(a > 0f ? View.VISIBLE : View.INVISIBLE); }
            // fully covered: what is under the veil need not be drawn
            int under = a >= 1f && backdrop.blurNew != null ? View.INVISIBLE : View.VISIBLE;
            int dark = backdrop.playsVideo() ? under : View.GONE;   // a photo carries the darkening in itself
            if (scrim.getVisibility() != dark) scrim.setVisibility(dark);
            if (backdrop.getVisibility() != under) backdrop.setVisibility(under);
        });

        cards = new CardsRow(this, backdrop);
        buildPage();
        buildApps();
        content.postDelayed(() -> AdDns.first(this), 6000);
        final Runnable sceneCame = () -> main.post(() -> {
            if (!isFinishing() && !isDestroyed()) {
                Prefs.bump(this);
                if (resumed && !editingStudio()) recreate();
            }
        });
        DepthScenes.ensureDefaultHome(this, sceneCame);
        DepthScenes.bringBack(this, sceneCame);
        content.postDelayed(() -> { for (int i = 0; i < content.getChildCount(); i++) if (content.getChildAt(i).isAttachedToWindow()) content.getChildAt(i).buildLayer(); }, 2500);
        if (show("quick")) {
            control = new ControlLayer(this, backdrop, new ControlLayer.Host() {
                @Override public void blockContent(boolean block) { if (nowBar != null) nowBar.hold(block); scroll.setDescendantFocusability(block ? ViewGroup.FOCUS_BLOCK_DESCENDANTS : ViewGroup.FOCUS_AFTER_DESCENDANTS); scroll.animate().alpha(block ? 0f : 1f).setDuration(220).start(); }
                @Override public void clean() { tidy(); }
                @Override public void profileChanged() { recreate(); }
            });
            root.addView(control, new FrameLayout.LayoutParams(-1, -1));
        } else control = null;
        // the player for the radio or the recitation, top centre; it shows itself only while something plays
        nowBar = new NowPlaying(this, backdrop, false);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        cl.topMargin = px(22);
        root.addView(nowBar, cl);
        setContentView(root);
        getWindow().getDecorView().setBackground(null);   // the theme's black would otherwise be painted under the photo on every frame
    }

    /** a view placed at x,y with size w,h in grid units; the grid is mirrored for English so the layout flips with the language */
    private void place(FrameLayout into, View v, float x, float y, float w, float h) {
        if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(w), h < 0 ? -2 : px(h));
        lp.leftMargin = px(ar ? x : W - x - w);
        lp.topMargin = px(y);
        into.addView(v, lp);
    }

    /** a soft shadow, so words laid straight on the photo stay readable over a bright sky */
    private void lift(TextView t) { t.setShadowLayer(px(5), 0, px(1.5f), 0x99000000); }

    private TextView text(float size, int color, android.graphics.Typeface face) {
        TextView t = new TextView(this);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        t.setLayoutDirection(L.dir(this));
        t.setGravity(Gravity.START);
        return t;
    }

    private GlassCard glass(float radius) {
        GlassCard g = new GlassCard(this, px(radius));
        g.source = backdrop;
        g.tintColor = 0x261A1C24;
        g.even = true;
        g.setLayoutDirection(L.dir(this));
        return g;
    }

    private ImageView icon(int res, float size, int color) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        v.setColorFilter(color);
        v.setLayoutParams(new LinearLayout.LayoutParams(px(size), px(size)));
        return v;
    }

    /** what is on the home: the person's choices, or for guests only the time, the date and the weather */
    private boolean show(String key) {
        if (!Scenes.guests(this)) return Prefs.on(this, key);
        if (key.equals("dock")) return !Scenes.guestApps(this).isEmpty();
        return key.equals("quick") || key.equals("greeting") || key.equals("clock") || key.equals("date") || key.equals("weather");
    }

    private SmartCard smart;
    /** while the card is being moved or sized: the hint on the screen; null otherwise */
    private TextView cardHint;
    private boolean cardSizing;
    private int[] cardAt;

    private void placeSmart(int[] at) { place(page, smart, at[0], at[1], at[2], at[3]); }

    /** the card stays between the capsule above and the dock below, and clear of the clock's column */
    private void keepInside(int[] at) {
        int right = show("clock") || show("date") || show("greeting") ? 975 : 1256;
        int bottom = show("dock") ? Math.round(660 - sizes()[3] - 32) : 690;
        at[2] = Math.max(330, Math.min(right - 24, at[2]));
        at[3] = Math.max(160, Math.min(bottom - 90, at[3]));
        at[0] = Math.max(24, Math.min(right - at[2], at[0]));
        at[1] = Math.max(90, Math.min(bottom - at[3], at[1]));
    }

    private void editCard() {
        if (smart == null || cardHint != null) return;
        scroll.scrollTo(0, 0);
        cardAt = SmartCard.place(this);
        cardSizing = false;
        smart.setForeground(Glass.frame(px(18), px(7)));
        cardHint = text(15, 0xFF1D1D1F, Fonts.medium(this));
        cardHint.setBackground(Glass.fill(0xF2FFFFFF, px(24)));
        cardHint.setPadding(px(26), px(10), px(26), px(12));
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        at.bottomMargin = px(14);
        rootView.addView(cardHint, at);
        cardWords();
    }

    private void cardWords() {
        cardHint.setText(cardSizing
                ? (ar ? "الحجم: الأسهم تكبّر وتصغّر  ·  OK للتحريك  ·  رجوع للحفظ" : "Size: arrows grow and shrink  ·  OK to move  ·  Back to save")
                : (ar ? "المكان: الأسهم تحرّك الكارت  ·  OK لتغيير الحجم  ·  رجوع للحفظ" : "Position: arrows move the card  ·  OK to size it  ·  Back to save"));
    }

    private void cardKey(KeyEvent e) {
        int k = e.getKeyCode();
        if (e.getAction() == KeyEvent.ACTION_UP) {
            if (k == KeyEvent.KEYCODE_BACK) {
                Prefs.put(this, "smart_place", cardAt[0] + "," + cardAt[1] + "," + cardAt[2] + "," + cardAt[3]);
                rootView.removeView(cardHint);
                cardHint = null;
                smart.setForeground(null);
                smart.requestFocus();
            } else if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) {
                cardSizing = !cardSizing;
                cardWords();
            }
            return;
        }
        int dx = k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 0;
        int dy = k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : k == KeyEvent.KEYCODE_DPAD_UP ? -1 : 0;
        if (dx == 0 && dy == 0) return;
        int gx = ar ? dx : -dx;   // the grid is mirrored for English: keep the arrows true to the screen
        if (cardSizing) {
            int grow = dx * 20;
            // the side that follows the arrows is the one away from the grid's start, so width changes keep the other edge still
            cardAt[2] += grow;
            if (!ar) cardAt[0] -= grow;
            cardAt[3] += dy * 16;
        } else {
            cardAt[0] += gx * 16;
            cardAt[1] += dy * 12;
        }
        keepInside(cardAt);
        placeSmart(cardAt);
    }

    private void buildPage() {
        paintedFor = "";
        content.removeAllViews();
        page = new FrameLayout(this);
        page.setClipChildren(false);
        carried = null;   // a new page has not been given the photo yet

        if (show("banner")) {   // a small piece of the same glass at the top; it comes for a while and goes
            GlassCard pill = new GlassCard(this, px(15));
            pill.source = backdrop;
            pill.tintColor = 0x261A1C24;
            pill.even = true;
            pill.setGravity(Gravity.CENTER);
            banner = text(14, 0xFFFFFFFF, Fonts.medium(this));
            lift(banner);
            banner.setGravity(Gravity.CENTER);
            pill.addView(banner, new LinearLayout.LayoutParams(-1, -1));
            pill.setVisibility(View.GONE);
            banner.setTag(pill);
            place(page, pill, (W - 320) / 2, 8, 320, 30);
        } else banner = null;

        // right-hand column, read from the top: the greeting, the clock (the biggest thing on the screen), the date, the weather
        // card and the device card. All five share the cards' edges (995, 249 wide), and the words sit centred over them
        float colX = 995, colW = 249;
        if (show("greeting")) {
            LinearLayout g = new LinearLayout(this);
            g.setLayoutDirection(L.dir(this));
            g.setGravity(Gravity.CENTER);
            greeting = text(18, Glass.GOLD, Fonts.medium(this));
            greeting.setIncludeFontPadding(true);   // room under the line for the tails of ق ي ر
            greeting.setSingleLine(true);
            greeting.setEllipsize(android.text.TextUtils.TruncateAt.END);
            greeting.setMaxWidth(px(218));
            lift(greeting);
            g.addView(greeting);
            wifi = icon(R.drawable.ic_wifi, 16, Glass.GOLD);
            ((LinearLayout.LayoutParams) wifi.getLayoutParams()).setMarginStart(px(9));
            wifi.setTranslationY(px(1.5f));   // Arabic sits low in its line: the sign comes down to meet it
            g.addView(wifi);
            place(page, g, colX, 16, colW, 34);
        }
        // a dial takes more height than digits: what is under it moves down by the difference
        final boolean deep = DepthScenes.active(this, DepthScenes.HOME) != null;   // the picture holds the clock: it leaves its place here
        final boolean dial = !deep && show("clock") && "analog".equals(Prefs.get(this, "home_clock", "digital"));
        final float across = 110 * Prefs.number(this, "home_clock_size", 100, 80, 200) / 100f;
        final float lower = dial ? across - 82 : 0;
        time = null;
        period = null;
        if (dial) {
            ClockFace face = new ClockFace(this, true);
            face.every = 1000;
            face.face = 0x52000000;
            // clear of the greeting above: a dial's rim reads as touching where digits would not
            place(page, face, colX + (colW - across) / 2, 56, across, across);
        } else if (show("clock") && !deep) {
            LinearLayout row = new LinearLayout(this);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            row.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            row.setClipChildren(false);
            time = text(84, 0xFFFFFFFF, Fonts.bold(this));
            time.setShadowLayer(px(14), 0, px(3), 0x8C000000);
            period = text(18, Glass.GOLD, Fonts.medium(this));
            lift(period);
            period.setPadding(ar ? 0 : px(8), 0, ar ? px(8) : 0, px(14));
            if (ar) { row.addView(period); row.addView(time); }
            else { row.addView(time); row.addView(period); }
            place(page, row, colX - 10, 36, colW + 20, 108);
        }
        if (show("date")) {
            date = text(16, Glass.TEXT, Fonts.medium(this));
            date.setGravity(Gravity.CENTER);
            date.setMaxLines(2);   // the chosen calendar above, the other under it
            date.setAutoSizeTextTypeUniformWithConfiguration(px(9), px(16), 1, android.util.TypedValue.COMPLEX_UNIT_PX);   // a long month name shrinks instead of being cut
            lift(date);
            place(page, date, colX, deep ? 52 : 131 + lower, colW, 52);
        }
        wxIcon = null;
        wxTemp = null;
        wxDetail = null;
        weatherLine = null;
        sunLine = null;
        if (!deep && show("weather") && Weather.pictures(this)) {
            // a glass card like the device card under it: same edges, same corners, same glass
            final GlassCard wx = glass(18);
            wx.setGravity(Gravity.CENTER_VERTICAL);
            wx.setPadding(px(14), px(4), px(10), px(4));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            // two lines, with air around them; the sun's times are on the weather page
            weatherLine = text(14, Glass.TEXT, Fonts.medium(this));
            wxDetail = text(10.5f, Glass.SUB, Fonts.regular(this));
            for (TextView t : new TextView[] {weatherLine, wxDetail}) {
                t.setSingleLine(true);
                t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                t.setGravity(Gravity.START);
                col.addView(t, new LinearLayout.LayoutParams(-1, -2));
            }
            wx.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            wxTemp = text(24, Glass.TEXT, Fonts.bold(this));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
            tl.setMarginStart(px(6));
            tl.setMarginEnd(px(4));
            wx.addView(wxTemp, tl);
            wxIcon = new WeatherIcon(this);
            wx.addView(wxIcon, new LinearLayout.LayoutParams(px(40), px(40)));
            opensWeather(wx);
            place(page, wx, 995, 189 + lower, 249, 66);
        } else if (!deep && show("weather")) {
            weatherLine = text(12, Glass.SUB, Fonts.regular(this));
            weatherLine.setGravity(Gravity.START);
            lift(weatherLine);
            weatherLine.setGravity(Gravity.CENTER_HORIZONTAL);
            place(page, weatherLine, colX, 188 + lower, colW, -1);
            sunLine = text(12, Glass.SUB, Fonts.regular(this));
            sunLine.setGravity(Gravity.START);
            lift(sunLine);
            sunLine.setGravity(Gravity.CENTER_HORIZONTAL);
            place(page, sunLine, colX, 214 + lower, colW, -1);
        }

        // cards
        studio = null;
        cards.onCardData = null;
        cards.onPrayerFrame = null;
        studioDepth = deep;
        final boolean noCards = Prefs.get(this, "cards_off", "0").equals("1") && !Scenes.guests(this);   // the person hid the cards
        boolean custom = !noCards && !Scenes.guests(this) && !Prefs.get(this, CardStudio.key(deep), "").isEmpty();
        cards.verseBox.setVisibility(View.VISIBLE);
        cards.prayerBox.setVisibility(View.VISIBLE);
        cards.dhikrBox.setVisibility(View.VISIBLE);
        final boolean one = !noCards && !custom && SmartCard.on(this) && !Scenes.guests(this);
        boolean p = !noCards && !one && show("prayer"), v = !noCards && !one && show("verse"), a = !noCards && !one && show("adhkar");
        smart = null;
        if (one && !deep) {
            smart = new SmartCard(this, backdrop);
            final SmartCard card = smart;
            final android.graphics.drawable.Drawable rim = Glass.frame(px(18), px(5));
            card.setOnFocusChangeListener((x, f) -> { card.setForeground(f ? rim : null); card.lift(f); });
            card.setOnLongClickListener(x -> { editCard(); return true; });
            placeSmart(SmartCard.place(this));
        }
        if (custom) { p = v = a = false; }
        else if (deep) {
            // a scene holds the clock: the middle of the screen is its own. What stays is one row of up to three compact cards
            // over the dock, chosen apart from the usual layout (which is left as it is)
            java.util.List<GlassCard> row = new java.util.ArrayList<>();
            for (String k : Prefs.get(this, "depth_cards", "prayer,verse,adhkar").split(",")) {
                if (row.size() == 3 || noCards) break;
                if (!k.isEmpty() && !show(k)) continue;
                if (k.equals("prayer")) row.add(cards.prayerBox);
                else if (k.equals("verse")) { row.add(cards.verseBox); opensMushaf(cards.verseBox); }
                else if (k.equals("adhkar")) row.add(cards.dhikrBox);
            }
            float dockTop = show("dock") ? 660 - sizes()[3] : 690, rowH = 112, cwide = 380, gap = 20;
            float x0 = (W - (row.size() * cwide + (row.size() - 1) * gap)) / 2;
            for (int i = 0; i < row.size(); i++) place(page, row.get(i), x0 + i * (cwide + gap), dockTop - 32 - rowH, cwide, rowH);
            p = false; v = false; a = false;
        }
        // the two top cards are one size and one line; the adhkar card spans both under them
        boolean both = v && p;
        float cw = both ? 366 : 747;
        // the person's order: the adhkar above or under the pair, and the pair either way round
        int order = 0;
        try { order = Integer.parseInt(Prefs.get(this, "cards_order", "0")); } catch (NumberFormatException ignored) { }
        boolean dhikrFirst = a && (order & 2) != 0, swap = both && (order & 1) != 0;
        float pairY = dhikrFirst ? 289 : 107;   // low enough to leave the player capsule its own air
        if (v) {
            place(page, cards.verseBox, swap ? 429 : 48, pairY, cw, 150);
            opensMushaf(cards.verseBox);
        }
        if (p) place(page, cards.prayerBox, v && !swap ? 429 : 48, pairY, cw, 150);
        if (a) place(page, cards.dhikrBox, 48, dhikrFirst ? 107 : 273, 747, 166);

        // device status
        if (!deep && show("device") && 263 + lower + 200 * Math.max(1f, Fonts.k) <= 495) {   // a large dial takes this card's room
            GlassCard card = glass(18);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(px(14), px(12), px(14), px(12));
            TextView title = text(14, Glass.TEXT, Fonts.medium(this));
            title.setText(ar ? "حالة الجهاز" : "Device status");
            card.addView(title);
            String[] names = ar ? new String[] {"المعالج", "الذاكرة", "المساحة"} : new String[] {"CPU", "Memory", "Storage"};
            for (int i = 0; i < 3; i++) card.addView(bar(names[i], i));
            TextView clean = text(14, 0xFF1B1710, Fonts.medium(this));
            clean.setText(ar ? "تنظيف" : "Clean");
            clean.setGravity(Gravity.CENTER);
            clean.setBackground(Glass.fill(Glass.SOFT, px(10)));
            clean.setFocusable(true);
            clean.setClickable(true);
            clean.setOnFocusChangeListener((x, f) -> clean.setBackground(Glass.fill(f ? 0xFFFFFFFF : Glass.SOFT, px(10))));
            clean.setOnClickListener(x -> {
                tidy();
            });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, px(34));
            cl.topMargin = px(10);
            card.addView(clean, cl);
            place(page, card, 995, 263 + lower, 249, Math.round(200 * Math.max(1f, Fonts.k)));
        }

        // dock
        if (show("dock")) {
            dockLabel = text(15, Glass.TEXT, Fonts.medium(this));
            dockLabel.setGravity(Gravity.CENTER_HORIZONTAL);
            dockLabel.setAlpha(0f);
            int[] shelfSize=sizes();
            float shelfH=Math.min(shelfSize[3],shelfSize[2]+36), shelfY=660-shelfH;
            // The page lets its parts reach past their edges, and a part like that makes the TV paint the whole screen again
            // whenever it changes. The dock and its name change on every press, so they live in a holder that keeps to its edges.
            dockZone = new FrameLayout(this);
            // as wide as its holder on purpose: a name of another length then needs no new layout of the screen (which paints all of it)
            dockZone.addView(dockLabel, new FrameLayout.LayoutParams(-1, -2));
            // Three sheets: the glass (painted once per photo and kept as a picture), the plate (a picture that is only moved)
            // and the apps. A move on the dock then paints again just the two apps and the plate between them.
            dockBox = new FrameLayout(this);
            GlassCard shelf = glass(26);
            shelf.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            dockBox.addView(shelf, new FrameLayout.LayoutParams(-1, -1));
            Glider.Plate plate = new Glider.Plate(this);
            dockBox.addView(plate, new FrameLayout.LayoutParams(0, 0));
            Shelf row = new Shelf(this, plate);
            row.setLayoutDirection(L.dir(this));
            row.setGravity(Gravity.CENTER);
            row.setClipChildren(Glider.on(this));   // the plain frame reaches past its app; with the plate nothing does
            row.setClipToPadding(false);
            dockBox.addView(row, new FrameLayout.LayoutParams(-1, -1));
            dock = row;
            FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(px(1110), px(shelfH));
            sl.topMargin = px(25);
            dockZone.addView(dockBox, sl);
            place(page, dockZone, 85, shelfY - 25, 1110, shelfH + 25);
        } else { dock = null; dockZone = null; dockBox = null; }

        if (custom) studio = makeStudio();
        else if (!Scenes.guests(this)) {
            View[] legacy = {cards.prayerBox, cards.verseBox, cards.dhikrBox};
            int[] ids = {0, 1, 3};
            for (int i = 0; i < legacy.length; i++) if (legacy[i].getParent() == page) {
                final int id = ids[i];
                legacy[i].setFocusable(true);
                legacy[i].setOnLongClickListener(vw -> { editStudio(id); return true; });
                if (id != 1) {
                    legacy[i].setOnFocusChangeListener((vw, f) -> vw.setForeground(f ? Glass.frame(px(18), px(4)) : null));
                    legacy[i].setOnClickListener(vw -> editStudio(id));
                }
            }
        }
        LinearLayout.LayoutParams sheet = new LinearLayout.LayoutParams(px(W), px(H));
        sheet.gravity = Gravity.CENTER_HORIZONTAL;   // the spare width of a wider screen is shared by both sides
        content.addView(page, sheet);
    }

    private GradientDrawable ring(float r) {
        GradientDrawable g = Glass.panel(px(r));
        g.setStroke(px(2), Glass.GOLD);
        return g;
    }

    private LinearLayout bar(String name, int idx) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, px(6), 0, 0);
        LinearLayout head = new LinearLayout(this);
        head.setLayoutDirection(L.dir(this));
        TextView n = text(11, Glass.SUB, Fonts.regular(this));
        n.setText(name);
        TextView v = text(11, Glass.TEXT, Fonts.regular(this));
        v.setGravity(Gravity.END);
        head.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(v, new LinearLayout.LayoutParams(0, -2, 1f));
        box.addView(head);
        FrameLayout track = new FrameLayout(this);
        track.setBackground(Glass.fill(0x33FFFFFF, px(2)));
        View fill = new View(this);
        fill.setBackground(Glass.fill(Glass.GOLD, px(2)));
        fill.setPivotX(ar ? 1 : 0);
        track.addView(fill, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, px(3));
        tl.topMargin = px(4);
        box.addView(track, tl);
        if (idx == 0) { cpuV = v; cpuBar = fill; } else if (idx == 1) { ramV = v; ramBar = fill; } else { diskV = v; diskBar = fill; }
        track.post(() -> fill.setPivotX(ar ? track.getWidth() : 0));
        fill.setScaleX(0f);
        return box;
    }

    /** the page of rows; the gliding plate is drawn under all of them */
    /** the row of apps on the dock; its plate is a view lying under it */
    private static final class Shelf extends LinearLayout implements Glider.Host {
        private final Glider glider;
        Shelf(android.content.Context c, Glider.Plate plate) { super(c); glider = new Glider(this, plate); }
        @Override public Glider glider() { return glider; }
    }

    private static final class GlideList extends LinearLayout implements Glider.Host {
        private final Glider glider;
        GlideList(android.content.Context c, Glider.Plate plate) { super(c); glider = new Glider(this, plate); }
        @Override public Glider glider() { return glider; }
    }

    private void buildApps() {
        final boolean guests = Scenes.guests(this);
        List<AppRepo.App> apps = AppRepo.load(this, false);
        if (guests) {   // only what was left for them, on the shelf; no grid, no search
            gridTiles.clear(); allLabel = null; recentBox = null;
            java.util.Set<String> theirs = Scenes.guestApps(this);
            List<AppRepo.App> kept = new java.util.ArrayList<>();
            for (AppRepo.App a : apps) if (theirs.contains(a.pkg)) kept.add(a);
            apps = kept;
        }
        int[] size = sizes();
        perRow = size[4];
        int tw = px(size[1]), th = px(size[2]), gap = px(size[8]);
        if (dock != null) {
            dock.removeAllViews();
            List<AppRepo.App> fav = guests ? apps : AppRepo.favourites(this, apps, size[0]);
            if (fav.size() > size[0]) fav = fav.subList(0, size[0]);   // bigger tiles, fewer places; the rest are kept for later
            // the shelf is only as wide as what stands on it, with the same room at both ends, in the middle of the screen
            int n0 = fav.size();
            FrameLayout.LayoutParams shelf = (FrameLayout.LayoutParams) dockBox.getLayoutParams();
            shelf.width = n0 * tw + Math.max(0, n0 - 1) * gap + 2 * px(22);
            shelf.leftMargin = (px(1110) - shelf.width) / 2;   // in the middle of its holder, which is in the middle of the screen
            dockBox.setLayoutParams(shelf);
            dockBox.setVisibility(n0 == 0 ? View.GONE : View.VISIBLE);
            for (int i = 0; i < fav.size(); i++) {
                final AppTile t = tile(fav.get(i), tw, th, i == fav.size() - 1 ? 0 : gap, false);
                t.setOnFocusChangeListener((v, f) -> {
                    t.focused(f);
                    if (f) scroll.glide(0);
                    if (f && dockLabel != null) {
                        dockLabel.setText(t.app.label);
                        final View tv = t; dock.post(() -> { float at = tv.getLeft() + tv.getWidth() / 2f - dock.getWidth() / 2f; if (dockLabel.getAlpha() == 0f || Motion.arriving()) { dockLabel.animate().cancel(); dockLabel.setTranslationX(at); } else dockLabel.animate().translationX(at).setDuration(220).setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f)).start(); });
                        dockLabel.setAlpha(1f);
                    }
                });
                dock.addView(t);
            }
        }
        if (guests) return;
        TextView all = text(16, Glass.SUB, Fonts.medium(this));
        all.setText(ar ? "كل التطبيقات" : "All apps");
        LinearLayout head = new LinearLayout(this);
        head.setLayoutDirection(L.dir(this));
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(px(52), px(6), px(52), px(6));
        head.addView(all, new LinearLayout.LayoutParams(0, -2, 1f));
        final TextView find = text(14, Glass.TEXT, Fonts.medium(this));
        find.setText(ar ? "بحث" : "Search");
        find.setCompoundDrawablePadding(px(8));
        find.setGravity(Gravity.CENTER_VERTICAL);
        find.setPadding(px(18), px(7), px(20), px(8));
        final android.graphics.drawable.Drawable glassIcon = getDrawable(R.drawable.ic_search).mutate();
        glassIcon.setBounds(0, 0, px(18), px(18));
        find.setCompoundDrawablesRelative(glassIcon, null, null, null);
        find.setFocusable(true);
        find.setClickable(true);
        final java.util.function.Consumer<Boolean> paint = f -> {
            find.setBackground(Glass.fill(f ? 0xFFFFFFFF : 0x24FFFFFF, px(20)));
            find.setTextColor(f ? 0xFF1B1710 : Glass.TEXT);
            glassIcon.setTint(f ? 0xFF1B1710 : Glass.TEXT);
        };
        paint.accept(false);
        find.setOnFocusChangeListener((v, f) -> { paint.accept(f); if (f) scroll.glide(allLabel.getTop() - px(36)); });
        find.setOnClickListener(v -> startActivity(new Intent(this, SearchActivity.class)));
        head.addView(find);
        allLabel = head;
        // The backgrounds are placed from where this label stands. Built anew (an app set down, an app installed), it has no
        // place until it is laid out: what was placed in between is put right as soon as it has one.
        head.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (t != ot && pageLook != null) pageLook.onScrollChange(scroll, 0, scroll.getScrollY(), 0, scroll.getScrollY()); });
        recentBox = new LinearLayout(this);
        recentBox.setOrientation(LinearLayout.VERTICAL);
        recentBox.setClipChildren(false);
        content.addView(recentBox, new LinearLayout.LayoutParams(-1, -2));
        fillRecent(apps);
        content.addView(head, new LinearLayout.LayoutParams(-1, -2));
        gridTiles.clear();
        int tw2 = px(size[5]), th2 = px(size[6]);
        LinearLayout row = null;
        int n = 0;
        for (AppRepo.App a : apps) {
            if (n % perRow == 0) {
                row = new NameRow(this, th2);
                row.setLayoutDirection(L.dir(this));
                row.setClipChildren(Glider.on(this));   // an app that grows then paints its own patch again, not the whole row
                row.setClipToPadding(false);
                row.setPadding(px(52), px(14), px(52), NameRow.on(this) ? ((NameRow) row).room() : px(26));
                content.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            final AppTile gt = tile(a, tw2, th2, px(size[7]), NameRow.on(this));
            gridTiles.add(gt);
            if (n < perRow) gt.setOnFocusChangeListener((v, f) -> { gt.focused(f); if (f) scroll.glide(allLabel.getTop() - px(36)); });   // coming down from the dock opens the whole page at once
            row.addView(gt);
            n++;
        }
    }

    /** one row of what was opened last, above all the apps; gone when it is switched off or there is nothing yet */
    private void fillRecent(java.util.List<AppRepo.App> apps) {
        if (recentBox == null) return;
        recentBox.removeAllViews();
        builtRecent = android.text.TextUtils.join(",", Prefs.recent(this));
        if (!Prefs.on(this, "recent")) return;
        java.util.List<AppRepo.App> found = new java.util.ArrayList<>();
        for (String pkg : Prefs.recent(this)) for (AppRepo.App a : apps) if (a.pkg.equals(pkg) && found.size() < perRow) found.add(a);
        if (found.isEmpty()) return;
        TextView label = text(18, Glass.SUB, Fonts.medium(this));
        label.setText(ar ? "المستخدمة مؤخراً" : "Recently used");
        label.setGravity(Gravity.START);
        label.setPadding(px(52), px(10), px(52), 0);
        recentBox.addView(label, new LinearLayout.LayoutParams(-1, -2));
        NameRow row = new NameRow(this, px(sizes()[6]));
        row.setLayoutDirection(L.dir(this));
        row.setClipChildren(Glider.on(this));
        row.setClipToPadding(false);
        row.setPadding(px(52), px(14), px(52), NameRow.on(this) ? row.room() : px(22));
        for (AppRepo.App a : found) {
            final AppTile t = tile(a, px(sizes()[5]), px(sizes()[6]), px(sizes()[7]), NameRow.on(this));
            t.setOnFocusChangeListener((v, f) -> { t.focused(f); if (f) scroll.glide(recentBox.getTop() - px(24)); });
            row.addView(t);
        }
        recentBox.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private AppTile tile(final AppRepo.App a, int w, int h, int endMargin, boolean named) {
        final AppTile t = new AppTile(this, a, w, h, named);
        t.setOnFocusChangeListener((v, f) -> t.focused(f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.setMarginEnd(endMargin);
        t.setLayoutParams(lp);
        t.setOnClickListener(v -> {
            // the settings ask for the PIN themselves
            if (a.pkg.equals(getPackageName())) startActivity(new Intent(this, SettingsActivity.class));
            else Guard.open(this, a.pkg, a.launch());
        });
        t.setLongClickable(true);
        t.setOnLongClickListener(v -> { appMenu(a); return true; });
        return t;
    }

    // ---------- the menu of an app (long press) ----------

    private void refreshHome(String focusPkg) {
        buildPage();
        buildApps();
        pollStatus();
        cards.refreshPrayer();
        sky();
        paintTime();
        final String want = focusPkg;
        final boolean later = focusLater;   // whoever asked for this will place the focus itself
        focusLater = false;
        content.post(() -> {
            if (later) return;
            View f = want == null ? null : findTile(content, want);
            if (f == null && dock != null && dock.getChildCount() > 0) f = dock.getChildAt(0);
            if (f != null) f.requestFocus();
        });
    }

    private int colourAt(String pkg) {
        String own = Prefs.get(this, "appcolor_" + pkg, "");
        for (int i = 0; i < AppIcons.COLOURS.length; i++) if (AppIcons.COLOURS[i].equals(own)) return i;
        return 0;
    }

    /** a window that has just closed takes the focus back after the home has asked for it: asked again a moment later */
    private void refocus(final String pkg) {
        main.postDelayed(() -> { View f = findTile(content, pkg); if (f != null && !isFinishing()) f.requestFocus(); }, 400);
    }

    /**
     * Some televisions close the home while another app plays, so where the person stood is written down on the way out and
     * taken up again when the home is built anew. Kept until the television restarts.
     */
    private void keepPlace() {
        android.content.SharedPreferences.Editor e = getSharedPreferences("sidra_place", MODE_PRIVATE).edit().clear();
        View v = getCurrentFocus();
        if (v instanceof AppTile && content != null)
            for (View at = v; at.getParent() instanceof View; at = (View) at.getParent())
                if (at.getParent() == content) { e.putString("pkg", ((AppTile) v).app.pkg).putInt("row", content.indexOfChild(at)).putLong("at", System.currentTimeMillis()); break; }
        e.apply();
    }

    private void takePlace() {
        android.content.SharedPreferences kept = getSharedPreferences("sidra_place", MODE_PRIVATE);
        final String pkg = kept.getString("pkg", null);
        final int row = kept.getInt("row", -1);
        if (pkg == null || kept.getLong("at", 0) < System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime()) return;
        content.post(() -> {
            View in = row >= 0 && row < content.getChildCount() ? content.getChildAt(row) : null;
            View f = in instanceof ViewGroup ? findTile((ViewGroup) in, pkg) : null;
            if (f == null) f = findTile(content, pkg);
            if (f != null) f.requestFocus();
        });
    }

    private View findTile(ViewGroup g, String pkg) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof AppTile && ((AppTile) v).app.pkg.equals(pkg)) return v;
            if (v instanceof ViewGroup && !(v instanceof AppTile)) { View r = findTile((ViewGroup) v, pkg); if (r != null) return r; }
        }
        return null;
    }

    private void appMenu(final AppRepo.App app) {
        final View from = getCurrentFocus();
        // a locked app, or a profile that may not rearrange things: the PIN comes before the menu
        if (Guard.hasPin(this) && (!Guard.mayEdit(this, Prefs.profile(this)) || Guard.isLocked(this, app.pkg))) Guard.ask(this, () -> showMenu(app, from, true));
        else showMenu(app, from, false);
    }

    /** the glass sheet both the menu and the details use: the app's picture and name on top */
    private LinearLayout sheet(AppRepo.App app, android.app.Dialog dlg, float width) {
        FrameLayout shade = new FrameLayout(this);
        shade.setLayoutDirection(L.dir(this));
        shade.setBackgroundColor(0x99000000);
        shade.setOnClickListener(v -> dlg.dismiss());
        final GlassCard box = glass(20);
        box.tintColor = 0x261A1C24;
        box.even = true;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(14), px(14), px(14), px(14));
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        head.setPadding(0, px(6), 0, px(12));
        ImageView appIcon = new ImageView(this);
        try { appIcon.setImageDrawable(getPackageManager().getApplicationIcon(app.pkg)); } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        appIcon.setOutlineProvider(new android.view.ViewOutlineProvider() { @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(16)); } });
        appIcon.setClipToOutline(true);
        head.addView(appIcon, new LinearLayout.LayoutParams(px(64), px(64)));
        TextView name = text(22, Glass.GOLD, Fonts.bold(this));
        name.setText(app.label);
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        name.setShadowLayer(px(4), 0, px(1), 0xB3000000);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
        nl.topMargin = px(10);
        head.addView(name, nl);
        View rule = new View(this);
        rule.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(px(200), Math.max(1, px(1)));
        rl.topMargin = px(12);
        head.addView(rule, rl);
        box.addView(head);
        shade.addView(box, new FrameLayout.LayoutParams(px(width), -2, Gravity.CENTER));
        dlg.setContentView(shade);
        return box;
    }

    /** @param trusted the PIN was already typed to get here */
    private void showMenu(final AppRepo.App app, final View from, final boolean trusted) {
        final android.app.Dialog dlg = new android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        final LinearLayout box = sheet(app, dlg, 330);
        List<AppRepo.App> all = AppRepo.load(this, false);
        final List<String> favs = new java.util.ArrayList<>();
        final int places = sizes()[0];
        for (AppRepo.App a : AppRepo.favourites(this, all, places)) favs.add(a.pkg);
        final boolean inDock = from != null && dock != null && from.getParent() == dock;
        final boolean user = isUserApp(app.pkg);
        View first = from instanceof AppTile && (gridTiles.contains(from) || inDock) ? menuRow(box, dlg, R.drawable.ic_shuffle, ar ? "نقل" : "Move", () -> startMove((AppTile) from)) : null;
        View dockRow;
        if (favs.subList(0, Math.min(places, favs.size())).contains(app.pkg)) dockRow = menuRow(box, dlg, R.drawable.ic_remove, ar ? "إزالة من الدوك" : "Remove from the dock", () -> { favs.remove(app.pkg); Prefs.setFavourites(this, favs); refreshHome(inDock ? null : app.pkg); });
        else dockRow = menuRow(box, dlg, R.drawable.ic_plus, favs.size() < places ? (ar ? "إضافة إلى الدوك" : "Add to the dock") : (ar ? "استبدال آخر تطبيق في الدوك" : "Replace the last dock app"), () -> {
            favs.remove(app.pkg);   // it may be waiting past the last place
            if (favs.size() < places) favs.add(app.pkg); else favs.set(places - 1, app.pkg);
            Prefs.setFavourites(this, favs);
            refreshHome(app.pkg);
        });
        if (first == null) first = dockRow;
        if (!app.pkg.equals(getPackageName())) {
            final boolean lk = Guard.hasPin(this) && Guard.locked(this).contains(app.pkg);
            menuRow(box, dlg, R.drawable.ic_lock, lk ? (ar ? "فتح القفل" : "Unlock") : (ar ? "قفل بالرمز" : "Lock with a PIN"), () -> {
                Runnable lock = () -> { Guard.setLocked(this, app.pkg, !lk); Toast.makeText(this, lk ? (ar ? "فُتح القفل" : "Unlocked") : (ar ? "صار يطلب الرمز" : "It now asks for the PIN"), Toast.LENGTH_SHORT).show(); };
                if (!Guard.hasPin(this)) Guard.create(this, pin -> { Guard.setPin(this, pin); lock.run(); });
                else if (lk && !trusted) Guard.ask(this, lock);
                else lock.run();
            });
        }
        if (!Addons.is(app.pkg)) menuRow(box, dlg, R.drawable.ic_h_info2, ar ? "معلومات التطبيق" : "App details", () -> showInfo(app, trusted));
        if (!Addons.is(app.pkg)) menuRow(box, dlg, R.drawable.ic_h_edit, ar ? "تغيير الاسم" : "Rename", () -> guarded(trusted, () ->
                TextSheet.ask(this, ar ? "اسم التطبيق" : "App name", new String[] {""}, new String[] {app.label}, false, 24, typed -> { AppRepo.rename(this, app.pkg, typed[0]); refreshHome(app.pkg); refocus(app.pkg); })));
        if (!Addons.is(app.pkg)) menuRow(box, dlg, R.drawable.ic_h_edit, ar ? "لون البطاقة: " + AppIcons.COLOUR_NAMES[colourAt(app.pkg)][0] : "Tile colour: " + AppIcons.COLOUR_NAMES[colourAt(app.pkg)][1], () -> guarded(trusted, () -> {
            int next = (colourAt(app.pkg) + 1) % AppIcons.COLOURS.length;
            if (next == 0) Prefs.remove(this, "appcolor_" + app.pkg); else Prefs.put(this, "appcolor_" + app.pkg, AppIcons.COLOURS[next]);
            AppIcons.drop(app.pkg);
            refreshHome(app.pkg);
            refocus(app.pkg);
        }));
        if (!Addons.is(app.pkg)) menuRow(box, dlg, R.drawable.ic_h_edit, Prefs.get(this, "appicon_" + app.pkg, "").equals("1") ? (ar ? "رجّع الصورة الأصلية" : "Use its own picture") : (ar ? "الأيقونة بدل الصورة العريضة" : "Icon instead of the wide picture"), () -> guarded(trusted, () -> {
            if (Prefs.get(this, "appicon_" + app.pkg, "").equals("1")) Prefs.remove(this, "appicon_" + app.pkg); else Prefs.put(this, "appicon_" + app.pkg, "1");
            AppIcons.drop(app.pkg);
            refreshHome(app.pkg);
            refocus(app.pkg);
        }));
        if (!Addons.is(app.pkg)) menuRow(box, dlg, R.drawable.ic_h_edit, Prefs.get(this, "appimg_" + app.pkg, "").isEmpty() ? (ar ? "صورة من صوري" : "A picture from my photos") : (ar ? "الصورة التالية من صوري" : "Next photo of mine"), () -> guarded(trusted, () -> {
            java.util.List<String> mine = new java.util.ArrayList<>();
            for (String set : PhotoSets.all(this)) for (java.io.File f : PhotoSets.files(this, set)) mine.add(f.getPath());
            if (mine.isEmpty()) { Toast.makeText(this, ar ? "مفيش صور: ضيف ألبوم من «الخلفيات والصور»" : "No photos yet: add a set under Backgrounds and photos", Toast.LENGTH_LONG).show(); return; }
            int at = mine.indexOf(Prefs.get(this, "appimg_" + app.pkg, ""));
            if (at + 1 < mine.size()) Prefs.put(this, "appimg_" + app.pkg, mine.get(at + 1)); else Prefs.remove(this, "appimg_" + app.pkg);
            AppIcons.drop(app.pkg);
            refreshHome(app.pkg);
            refocus(app.pkg);
        }));
        if (!Addons.is(app.pkg) && !AppRepo.custom(this, app.pkg).isEmpty()) menuRow(box, dlg, R.drawable.ic_remove, ar ? "الاسم الأصلي" : "Original name", () -> guarded(trusted, () -> { AppRepo.rename(this, app.pkg, ""); refreshHome(app.pkg); refocus(app.pkg); }));
        menuRow(box, dlg, R.drawable.ic_h_hide, ar ? "إخفاء من القائمة" : "Hide from the list", () -> guarded(trusted, () -> {
            java.util.Set<String> h = Prefs.hidden(this);
            h.add(app.pkg);
            Prefs.setHidden(this, h);
            favs.remove(app.pkg);
            Prefs.setFavourites(this, favs);
            refreshHome(null);
        }));
        if (user && !app.pkg.equals(getPackageName())) menuRow(box, dlg, R.drawable.ic_bin, ar ? "إلغاء التثبيت" : "Uninstall", () -> guarded(trusted, () -> {
            try { startActivity(new Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:" + app.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
        }));
        dlg.show();
        first.requestFocus();
    }

    private void guarded(boolean trusted, Runnable r) { if (trusted) r.run(); else Guard.ask(this, r); }

    private void showInfo(final AppRepo.App app, final boolean trusted) {
        final android.app.Dialog dlg = new android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        final LinearLayout box = sheet(app, dlg, 420);
        try {
            android.content.pm.PackageInfo p = getPackageManager().getPackageInfo(app.pkg, 0);
            android.content.pm.ApplicationInfo ai = p.applicationInfo;
            long bytes = new java.io.File(ai.sourceDir).length();
            if (ai.splitSourceDirs != null) for (String s : ai.splitSourceDirs) bytes += new java.io.File(s).length();
            java.text.DateFormat day = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, new java.util.Locale(ar ? "ar" : "en"));
            infoRow(box, ar ? "الإصدار" : "Version", String.valueOf(p.versionName));
            infoRow(box, ar ? "حجم التطبيق" : "App size", L.digits(this, String.valueOf(Math.max(1, Math.round(bytes / 1048576f)))) + (ar ? " م.ب" : " MB"));
            infoRow(box, ar ? "تاريخ التثبيت" : "Installed", day.format(new java.util.Date(p.firstInstallTime)));
            infoRow(box, ar ? "آخر تحديث" : "Updated", day.format(new java.util.Date(p.lastUpdateTime)));
            infoRow(box, ar ? "النوع" : "Kind", (ai.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0 ? (ar ? "من التلفزيون" : "Came with the TV") : (ar ? "أضفته أنت" : "Added by you"));
            infoRow(box, ar ? "المعرّف" : "Package", app.pkg);
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        View first = menuRow(box, dlg, R.drawable.ic_h_gear2, ar ? "الأذونات والتخزين" : "Permissions and storage", () -> guarded(trusted, () -> {
            try { startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + app.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
        }));
        dlg.show();
        first.requestFocus();
    }

    private void infoRow(LinearLayout into, String name, String value) {
        LinearLayout r = new LinearLayout(this);
        r.setLayoutDirection(L.dir(this));
        r.setPadding(px(16), px(5), px(16), px(5));
        TextView n = text(13, Glass.SUB, Fonts.regular(this));
        n.setText(name);
        r.addView(n);
        TextView v = text(13, Glass.TEXT, Fonts.medium(this));
        v.setText(value);
        v.setGravity(Gravity.END);
        v.setSingleLine(true);
        v.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(0, -2, 1f);
        vl.setMarginStart(px(16));
        r.addView(v, vl);
        into.addView(r, new LinearLayout.LayoutParams(-1, -2));
    }

    // ---------- carrying an app to a new place ----------

    private Mover mover;
    private boolean focusLater;
    private TextView moveHint;

    private void startMove(final AppTile held) {
        final boolean inDock = dock != null && held.getParent() == dock;
        final List<AppTile> tiles = new java.util.ArrayList<>();
        if (inDock) for (int i = 0; i < dock.getChildCount(); i++) tiles.add((AppTile) dock.getChildAt(i));
        else tiles.addAll(gridTiles);
        if (!tiles.contains(held)) return;
        held.requestFocus();
        content.setClipChildren(false);
        for (AppTile t : tiles) if (t.getParent() instanceof NameRow) ((NameRow) t.getParent()).quiet(true);   // the names would stay behind in the old places
        for (AppTile t : tiles) ((ViewGroup) t.getParent()).setClipChildren(false);   // the carried app rides over its neighbours
        // A row kept as one picture ends at its own edges: an app carried into another row was cut off whole, and only the
        // empty plate went with it. While an app is carried, the row it belongs to is drawn as it is; the others stay pictures.
        final java.util.List<View> kept = new java.util.ArrayList<>();
        if (!inDock && ((View) held.getParent()).getLayerType() == View.LAYER_TYPE_HARDWARE) { kept.add((View) held.getParent()); ((View) held.getParent()).setLayerType(View.LAYER_TYPE_NONE, null); }
        if (dockLabel != null) dockLabel.setAlpha(0f);
        moveHint = text(15, 0xFF1B1710, Fonts.medium(this));
        moveHint.setText(ar ? "حرّك بالأسهم  ·  OK للتثبيت  ·  رجوع للإلغاء" : "Arrows move  ·  OK sets it down  ·  Back cancels");
        moveHint.setPadding(px(22), px(9), px(22), px(10));
        moveHint.setBackground(Glass.fill(0xF2FFFFFF, px(22)));
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        at.bottomMargin = px(18);
        rootView.addView(moveHint, at);
        mover = new Mover(content, tiles, held, inDock ? 0 : perRow, ar, order -> {
            mover = null;
            rootView.removeView(moveHint);
            for (View row : kept) row.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            for (AppTile t : tiles) if (t.getParent() instanceof NameRow) ((NameRow) t.getParent()).quiet(false);
            if (order == null) { for (AppTile t : tiles) ((ViewGroup) t.getParent()).setClipChildren(Glider.on(this)); held.requestFocus(); return; }
            if (inDock) {   // those that do not fit at this size stay saved after the ones on screen
                java.util.List<String> whole = new java.util.ArrayList<>(order);
                for (String p : Prefs.favourites(this)) if (!whole.contains(p)) whole.add(p);
                Prefs.setFavourites(this, whole);
            } else Prefs.put(this, "order", android.text.TextUtils.join(",", order));
            // Set down among the apps, the page stays with the apps. (The rebuilt home used to take the focus to the dock first,
            // which started the page on its way up; the app set down was then focused out of sight, the home on the screen.)
            final int stay = inDock || allLabel == null ? 0 : Math.max(scroll.getScrollY(), allLabel.getTop() - px(36));
            focusLater = !inDock;
            refreshHome(null);
            content.post(() -> {
                if (inDock) { View v = findTile(dock, held.app.pkg); if (v != null) v.requestFocus(); }
                else {
                    for (AppTile t : gridTiles) if (t.app.pkg.equals(held.app.pkg)) t.requestFocus();
                    scroll.post(() -> scroll.jump(stay));
                }
            });
        }, slot -> scroll.glide(inDock ? 0 : slot.centerY() - scroll.getHeight() / 2));
    }

    private boolean isUserApp(String pkg) {
        try {
            android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            return (ai.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 || (ai.flags & android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) { return false; }
    }

    private View menuRow(LinearLayout into, final android.app.Dialog dlg, int iconRes, String label, final Runnable action) {
        final LinearLayout r = new LinearLayout(this);
        r.setLayoutDirection(L.dir(this));
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(16), px(11), px(16), px(11));
        final ImageView ic = new ImageView(this);
        ic.setImageResource(iconRes);
        ic.setColorFilter(Glass.TEXT);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(px(24), px(24));
        il.setMarginEnd(px(14));
        r.addView(ic, il);
        final TextView t = text(16, Glass.TEXT, Fonts.medium(this));
        t.setText(label);
        t.setShadowLayer(px(3), 0, px(1), 0x99000000);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        r.setFocusable(true);
        r.setClickable(true);
        r.setOnFocusChangeListener((v, f) -> {
            r.setBackground(f ? Glass.fill(0xFFFFFFFF, px(14)) : null);
            t.setTextColor(f ? 0xFF1B1710 : Glass.TEXT);
            t.setShadowLayer(f ? 0 : px(3), 0, px(1), 0x99000000);
            ic.setColorFilter(f ? 0xFF1B1710 : Glass.TEXT);
        });
        r.setOnClickListener(v -> { dlg.dismiss(); action.run(); });
        into.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    // ---------- updating ----------

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { paintTime(); cards.refreshPrayer(); sky(); }
    };

    private String paintedFor = "";

    private void paintTime() {
        Calendar now = Calendar.getInstance();
        // the same minute with the same settings reads the same: writing the words again only makes the TV measure them again
        String key = now.getTimeInMillis() / 60_000L + "|" + Prefs.rev(this) + "|" + Scenes.guests(this) + "|" + L.lang(this);
        if (key.equals(paintedFor)) return;
        paintedFor = key;
        if (studio != null) studio.update();
        if (time != null) { String[] t = Dates.clock(this, now); 
            android.text.SpannableString clock = new android.text.SpannableString(t[0]);
            int colon = t[0].indexOf(':');   // the two dots in the same gold as AM/PM
            if (colon >= 0) clock.setSpan(new android.text.style.ForegroundColorSpan(Glass.GOLD), colon, colon + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ClockTransition.update(time, clock);
            ClockTransition.update(period, t[1]);
        }
        if (date != null) date.setText(Dates.both(this, now, "\n"));
        if (greeting != null) {
            boolean fri = Modes.friday(this), ram = Modes.ramadan(this);
            String hello;
            if (fri && ram) hello = ar ? "جمعة رمضانية مباركة" : "Blessed Ramadan Friday";
            else if (fri) hello = ar ? "جمعة مباركة" : "Blessed Friday";
            else if (ram) hello = ar ? "رمضان كريم" : "Ramadan Kareem";
            else hello = getString(Dates.morning(now) ? R.string.good_morning : R.string.good_evening);
            String season = Modes.seasonGreeting(this);
            if (season != null) hello = season;
            greeting.setText(Scenes.guests(this) ? hello : Prefs.greet(this, hello));
        }
    }

    /** pressing the verse opens the Mushaf where the reading stopped; it takes the remote the way the weather does */
    private void opensMushaf(final GlassCard v) {
        v.setFocusable(true);
        v.setClickable(true);
        final android.graphics.drawable.Drawable rim = Glass.frame(px(18), px(5));
        v.setOnFocusChangeListener((x, f) -> {
            v.setForeground(f ? rim : null);
            v.lift(f);
            cards.mushafFocus(f);
        });
        v.setOnClickListener(x -> startActivity(new Intent(this, MushafActivity.class)));
    }

    /** pressing the weather opens its own page; focused, it rises a little inside a glass frame */
    private void opensWeather(final GlassCard v) {
        v.setFocusable(true);
        v.setClickable(true);
        final android.graphics.drawable.Drawable rim = Glass.frame(px(18), px(5));
        v.setOnFocusChangeListener((x, f) -> {
            v.setForeground(f ? rim : null);
            v.lift(f);
            v.animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).setDuration(160).start();
        });
        v.setOnClickListener(x -> startActivity(new Intent(this, WeatherActivity.class)));
        // above the weather there is only the corner button, far to the other side: take the remote there
        v.setOnKeyListener((x, key, e) -> {
            if (key != android.view.KeyEvent.KEYCODE_DPAD_UP || control == null) return false;
            if (e.getAction() == android.view.KeyEvent.ACTION_DOWN) control.focusPill();
            return true;
        });
    }

    /** weather, the sun line and the iqama banner: worked out and fetched off the main thread, drawn on it */
    private void sky() {
        final boolean card = Prefs.on(this, "adhkar") && !"adhkar".equals(Weather.thirdCard(this));
        final boolean studioWeather = studio != null && studio.needsWeather();
        if (!studioWeather && weatherLine == null && banner == null && wifi == null && !card) { cards.setWeather(null); return; }
        bg.execute(() -> {
            final Weather.Now w = weatherLine != null || card || studioWeather ? Weather.get(this) : null;
            Calendar now = Place.calendar(this);
            double nowH = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
            double[] t = Place.times(this, LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)));
            String sun;
            if (nowH < t[PrayerTimes.SUNRISE]) sun = (ar ? "الشروق " : "Sunrise ") + clock(t[PrayerTimes.SUNRISE]);
            else sun = (ar ? "الغروب " : "Sunset ") + clock(t[PrayerTimes.MAGHRIB]);
            final String sunTxt = sun;
            String ban = null, turn = null;
            String[] nm = ar ? new String[] {"الفجر", "", "الظهر", "العصر", "المغرب", "العشاء"} : new String[] {"Fajr", "", "Dhuhr", "Asr", "Maghrib", "Isha"};
            for (int i : new int[] {0, 2, 3, 4, 5}) {
                int iq = i == PrayerTimes.MAGHRIB ? 10 : 20;
                int mins = (int) Math.round((t[i] + iq / 60.0 - nowH) * 60);
                if (mins > 0 && mins <= iq) {
                    ban = (ar ? "إقامة " + nm[i] + " بعد " : "Iqama of " + nm[i] + " in ") + L.digits(this, mins + (ar ? " دقيقة" : " min"));
                    turn = i + (mins <= 2 ? "late" : "early");   // said when it starts, and once more just before
                }
            }
            final String banTxt = ban, banTurn = turn;
            final boolean online = online();
            main.post(() -> {
                if (wifi != null) { wifi.setColorFilter(online ? Glass.GOLD : 0x66FFFFFF); wifi.setAlpha(online ? 1f : 0.6f); }
                cards.setWeather(card ? w : null);
                if (studio != null && studioWeather) studio.weather(w);
                if (wxIcon != null) {
                    if (w != null) {
                        wxIcon.set(w.code, w.night, Weather.motion(this));
                        wxTemp.setText(L.digits(this, w.temp + "°"));
                        weatherLine.setText(Weather.describe(this, w.code));
                        wxDetail.setText(Place.name(this) + "  " + L.digits(this, "↑" + w.hi + "°  ↓" + w.lo + "°"));
                    }
                } else if (weatherLine != null && w != null) weatherLine.setText(Weather.sky(this, w.code) + (ar ? " في " + Place.name(this) + "، " : " in " + Place.name(this) + ", ") + L.digits(this, w.temp + "°"));
                if (sunLine != null) sunLine.setText(sunTxt);
                iqama(banTxt, banTurn);
            });
        });
    }

    private String iqamaTurn;
    private long iqamaUntil;
    private final Runnable iqamaGone = () -> { if (banner != null) ((View) banner.getTag()).setVisibility(View.GONE); };

    /** the iqama line stays for half a minute each time it has something new to say */
    private void iqama(String text, String turn) {
        if (banner == null) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (turn != null && !turn.equals(iqamaTurn)) {
            iqamaTurn = turn;
            iqamaUntil = now + 30_000;
            main.removeCallbacks(iqamaGone);
            main.postDelayed(iqamaGone, 30_000);
        }
        if (text != null) banner.setText(text);
        ((View) banner.getTag()).setVisibility(text != null && now < iqamaUntil ? View.VISIBLE : View.GONE);
    }

    private boolean online() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.Network n = cm.getActiveNetwork();
            android.net.NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
            return nc != null && nc.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (RuntimeException e) { return false; }
    }

    private String clock(double h) { return Dates.hm(this, h); }

    private final Runnable poll = new Runnable() {
        @Override public void run() { pollStatus(); if (active) main.postDelayed(this, 6000); }
    };

    private void pollStatus() {
        if (ramBar == null && (studio == null || !studio.needsStatus())) return;
        bg.execute(() -> {
            final DeviceStatus.Snap s = DeviceStatus.read(this);
            main.post(() -> {
                if (studio != null && studio.needsStatus()) studio.status(s);
                if (ramBar == null) return;
                if (cpuBar != null) setBar(cpuBar, cpuV, s.cpu < 0 ? -1 : s.cpu / 100f, s.cpu < 0 ? "—" : L.digits(this, s.cpu + (ar ? "٪" : "%")));
                setBar(ramBar, ramV, (float) (s.ramUsed / s.ramTotal), gb(s.ramUsed) + (ar ? " من " : " of ") + gb(s.ramTotal));
                setBar(diskBar, diskV, (float) (s.diskUsed / s.diskTotal), gb(s.diskUsed) + (ar ? " من " : " of ") + gb(s.diskTotal));
            });
        });
    }

    private String gb(double g) {
        String n = String.format(java.util.Locale.US, "%.1f", g);
        return ar ? L.digits(this, n.replace('.', '٫')) + " جيجا" : n + " GB";
    }

    private void setBar(View fill, TextView label, float frac, String text) {
        if (label != null && !text.contentEquals(label.getText())) label.setText(text);
        float to = Math.max(0f, Math.min(1f, frac));
        if (Math.abs(fill.getScaleX() - to) < 0.015f) return;   // a change too small to see is not drawn
        if (Motion.arriving()) { fill.animate().cancel(); fill.setScaleX(to); return; }   // coming back to the home: the bars are simply right
        fill.animate().scaleX(to).setDuration(700).start();     // GPU: no re-layout
    }

    private boolean active;

    /** the tiles' pictures are kept while the person is away, and given up only when the television asks for the memory */
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_BACKGROUND) { AppIcons.drop(); if (backdrop != null) backdrop.trimDepth(); }
    }
    private View cover;

    private void uncover() {
        if (cover != null) ((ViewGroup) cover.getParent()).removeView(cover);
        cover = null;
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (builtRev != Prefs.rev(this) || !builtLang.equals(L.lang(this))) { recreate(); return; }
        if (appsDirty && !editingStudio()) {
            appsDirty = false;
            refreshHome(null);
        }
        active = true;
        Motion.arrive(700);
        if (control != null) control.badge();
        // what the eye does not need for the first picture waits until the home is on the screen
        main.postDelayed(afterShown, 700);
        if (recentBox != null && recentBox.getChildCount() == 0 && !Prefs.on(this, "recent")) builtRecent = android.text.TextUtils.join(",", Prefs.recent(this));   // the row is off: nothing to fill, so the apps are not read again
        if (!builtRecent.equals(android.text.TextUtils.join(",", Prefs.recent(this)))) {
            View had = getCurrentFocus();
            String pkg = had instanceof AppTile && recentBox != null && had.getParent() != null && had.getParent().getParent() == recentBox ? ((AppTile) had).app.pkg : null;
            fillRecent(AppRepo.load(this, false));
            if (pkg != null) { View again = findTile(recentBox, pkg); if (again != null) again.post(again::requestFocus); }
        }
        registerReceiver(tick, new IntentFilter(Intent.ACTION_TIME_TICK));
        if (nowBar != null) nowBar.refresh();
        if (Prefs.get(this, "phone", "0").equals("1") && !PhoneService.running) PhoneService.start(this);
        paintTime();
        backdrop.start();
        cards.start();
        sky();
    }

    private final Runnable afterShown = () -> {
        if (!active) return;
        Health.tidy(this);
        Updater.peek(this, () -> { if (control != null) control.badge(); });
        main.removeCallbacks(poll);
        main.post(poll);
        pictures(true);
    };

    /** every block of the home that is kept as a finished picture (a hardware layer): the cards, the dock's glass, the rows of apps */
    private java.util.List<View> blocks() {
        java.util.List<View> all = new java.util.ArrayList<>();
        if (dockBox != null) all.add(dockBox.getChildAt(0));
        if (content.getChildCount() > 0 && content.getChildAt(0) instanceof ViewGroup) {
            ViewGroup home = (ViewGroup) content.getChildAt(0);
            for (int i = 0; i < home.getChildCount(); i++) if (home.getChildAt(i) != dockZone) all.add(home.getChildAt(i));
        }
        for (int i = 1; i < content.getChildCount(); i++) all.add(content.getChildAt(i));
        return all;
    }

    private final Runnable nextPicture = new Runnable() {
        @Override public void run() {
            if (!active) return;
            for (View v : blocks()) if (v.getLayerType() != View.LAYER_TYPE_HARDWARE) { v.setLayerType(View.LAYER_TYPE_HARDWARE, null); main.postDelayed(this, 34); return; }
        }
    };

    /**
     * The TV throws the finished pictures away whenever the home leaves the screen. Making them all again in the first frame
     * of coming back (the rows of apps too, which are not even in sight) was most of the wait before the home appeared: so the
     * home comes back painted directly, and takes its pictures again one a frame once it is up.
     */
    private void pictures(boolean on) {
        main.removeCallbacks(nextPicture);
        if (on) main.post(nextPicture);
        else for (View v : blocks()) v.setLayerType(View.LAYER_TYPE_NONE, null);
    }

    @Override
    protected void onStop() {
        if (mover != null) mover.finish(false);
        uncover();
        if (active) {
            active = false;
            main.removeCallbacks(poll);
            main.removeCallbacks(afterShown);
            pictures(false);
            backdrop.stop();
            cards.stop();
            try { unregisterReceiver(tick); } catch (RuntimeException ignored) { }
        }
        if (FloatingCardsService.running) FloatingCardsService.sync(this);
        super.onStop();
    }

    private final android.os.Handler idle = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable goSaver = () -> {
        if (!this.resumed) return;   // only ever over the home, never over an app being watched
        int run = SaverSettings.runMins(this);
        startActivity(new Intent(this, SaverPreview.class).putExtra("mins", run));
    };

    /** (re)arm the idle timer: the home keeps the screen awake while a saver is wanted, and the saver ends by itself */
    private void armIdle() {
        // a press that arrives while the app just opened is still loading reaches the home behind it: it must not start the count again
        if (!resumed) return;
        idle.removeCallbacks(goSaver);
        idle.removeCallbacks(sleepy);
        int after = SaverPreview.ranOut || SystemSaver.full(this) ? 0 : SaverSettings.afterMins(this);
        keepAwake(after > 0);
        if (after > 0) idle.postDelayed(goSaver, after * 60000L);
        idle.removeCallbacks(goPure);
        int calm = Prefs.number(this, "pure_after", 0, 0, 10);
        if (calm > 0 && resumed) idle.postDelayed(goPure, calm * 60000L);
    }

    // «صفاء»: after a while untouched the page fades away, leaving the picture (and, if asked, the clock); the first press only brings it back
    private boolean pureOn;
    private LinearLayout pureBar;
    static MainActivity front;   // the home that is in front, for the test hook
    static MainActivity lastInstance; // retains last live CardsRow when TV pauses in background
    final Runnable goPure = () -> {
        if (editingStudio() || pureOn || !this.resumed || !hasWindowFocus() || mover != null || cardHint != null || (control != null && control.isOpen())) { armIdle(); return; }
        pureOn = true;
        if (Prefs.get(this, "pure_keep", "1").equals("1")) {
            if (pureBar == null) {
                pureBar = new LinearLayout(this);
                pureBar.setOrientation(LinearLayout.VERTICAL);
                pureBar.setGravity(Gravity.CENTER_HORIZONTAL);
                TextView big = text(96, 0xFFFFFFFF, Fonts.bold(this));
                big.setTag("t");
                TextView small = text(20, Glass.TEXT, Fonts.medium(this));
                small.setTag("d");
                pureBar.addView(big);
                pureBar.addView(small);
                pureBar.setAlpha(0f);
                ((FrameLayout) scroll.getParent()).addView(pureBar, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
            }
            this.pureClock.run();
            pureBar.setVisibility(View.VISIBLE);
            pureBar.animate().alpha(0.9f).setDuration(1400).start();
        }
        scroll.animate().alpha(0f).setDuration(1400).start();
        if (control != null) control.animate().alpha(0f).setDuration(1400).start();
    };
    private final Runnable pureClock = new Runnable() {
        @Override public void run() {
            if (!pureOn || pureBar == null) return;
            Calendar now = Calendar.getInstance();
            String[] t = Dates.clock(MainActivity.this, now);
            ((TextView) pureBar.findViewWithTag("t")).setText(t[0]);
            ((TextView) pureBar.findViewWithTag("d")).setText(android.text.TextUtils.concat(t[1] + "  ·  ", Dates.both(MainActivity.this, now, " – ")));
            idle.postDelayed(this, 20000);
        }
    };

    private void unpure() {
        if (!pureOn) return;
        pureOn = false;
        idle.removeCallbacks(pureClock);
        scroll.animate().alpha(1f).setDuration(500).start();
        if (control != null) control.animate().alpha(1f).setDuration(500).start();
        if (pureBar != null) pureBar.animate().alpha(0f).setDuration(400).withEndAction(() -> pureBar.setVisibility(View.GONE)).start();
        armIdle();
    }

    private boolean awake;

    /** Only when it changes: setting the window's flag again, even to the same value, makes the TV lay the window out and paint the whole screen, and this is asked on every press of the remote. */
    private void keepAwake(boolean on) {
        if (awake == on) return;
        awake = on;
        if (on) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override public void onUserInteraction() { super.onUserInteraction(); SaverPreview.ranOut = false; unpure(); armIdle(); }
    private boolean resumed;
    private final Runnable sleepy = () -> keepAwake(false);

    @Override protected void onPause() {
        keepPlace();
        resumed = false;
        if (front == this) front = null;
        main.removeCallbacks(nature);
        atmoSound.stop();
        idle.removeCallbacks(goSaver);
        idle.removeCallbacks(goPure);
        if (pureOn) { pureOn = false; idle.removeCallbacks(pureClock); scroll.setAlpha(1f); if (control != null) control.setAlpha(1f); if (pureBar != null) pureBar.setVisibility(View.GONE); }
        // not in this very moment: changing the window now costs a whole-screen frame just as the app that was asked for is starting
        idle.postDelayed(sleepy, 1500);
        Motion.hold(1500);
        super.onPause();
    }

    // «أجواء حية»: a quiet nature sound on the home, only when asked for and only when nothing else is being heard.
    // An app that was just left takes a moment to fall silent, so it is asked again a few times.
    private int waits;
    private final Runnable nature = new Runnable() {
        @Override public void run() {
            Context c = MainActivity.this;
            atmoSound.stop();
            if (!Atmosphere.on(c) || !Prefs.get(c, "atmo_sound", "0").equals("1") || SleepActivity.slept || QuranPlayer.playing != 0 || IbtihalPlayer.active()) return;
            if (!backdrop.isLive() && Streamer.otherAudioPlaying(c)) {   // a silent video of our own counts as sound to Android
                if (waits++ < 5) main.postDelayed(this, 1200);
                return;
            }
            atmoSound.play(c, SaverSound.NATURE);
            atmoSound.volume(0.35f);
        }
    };
    @Override
    protected void onResume() {
        waits = 0;
        nature.run();
        super.onResume();
        resumed = true;
        front = this;
        lastInstance = this;
        if (FloatingCardsService.running) FloatingCardsService.sync(this);
        if(getIntent().getBooleanExtra("sidra_pair",false)){
            main.postDelayed(()->{
                if(!resumed||isFinishing()||!getIntent().getBooleanExtra("sidra_pair",false))return;
                getIntent().removeExtra("sidra_pair");
                if(!Scenes.guests(this)&&!PhoneService.running&&!editingStudio())
                    startActivity(new Intent(this,SettingsActivity.class).putExtra("page","phone"));
            },600);
        }
        if (active && "1".equals(Prefs.get(this, "studio_edit", "0"))) {
            Prefs.put(this, "studio_edit", "0");
            main.postDelayed(() -> { if (resumed && !isFinishing()) editStudio(-1); }, 500);
        }
        if (Prefs.get(this, "smart_edit", "0").equals("1")) {   // asked for in the settings: once the page has settled
            Prefs.put(this, "smart_edit", "0");
            main.postDelayed(this::editCard, 700);
        }
        armIdle();
        checkApps();
        main.postDelayed(this::whatsNew, 900);
        main.postDelayed(() -> { SystemSaver.settle(this); if (resumed) RemoteAccess.heal(this); }, 5000);   // after Android has had its own chance to start it
        if (cards != null) cards.mushafPlace();
        if (studio != null) studio.refreshData();
        if (getCurrentFocus() == null) {
            View first = dock != null && dock.getChildCount() > 0 ? dock.getChildAt(0) : null;
            if (first != null) first.requestFocus();
        }
    }

    private String appsSeen;

    /**
     * The messages about installed and removed apps can be missed (the TV may have frozen or ended this page while another app
     * installed or removed one). Each time the home comes back the list of apps is compared, off the main thread, with the one it
     * was built from; a difference builds the home again.
     */
    private void checkApps() {
        final android.content.pm.PackageManager pm = getPackageManager();
        new Thread(() -> {
            java.util.TreeSet<String> now = new java.util.TreeSet<>();
            for (String cat : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER})
                for (android.content.pm.ResolveInfo ri : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) now.add(ri.activityInfo.packageName);
            final String sig = now.toString();
            main.post(() -> {
                if (appsSeen == null) appsSeen = sig;
                else if (!appsSeen.equals(sig) && !isFinishing() && !isDestroyed()) { appsSeen = sig; main.removeCallbacks(reload); main.postDelayed(reload, 300); }
            });
        }, "apps-check").start();
    }

    private android.app.Dialog news;

    /** once after an update, over the home; never over the welcome screen */
    private void whatsNew() {
        if (isFinishing() || isDestroyed() || cover != null || news != null || !hasWindowFocus() || !WhatsNew.due(this)) return;
        news = new android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout shade = new FrameLayout(this);
        shade.setBackgroundColor(0x99000000);
        GlassCard box = glass(22);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(30), px(22), px(30), px(22));
        TextView head = text(22, Glass.TEXT, Fonts.bold(this));
        head.setText((ar ? "ما الجديد في " : "What is new in ") + "\u200E" + L.digits(this, BuildConfig.VERSION_NAME) + "\u200E");
        head.setGravity(Gravity.CENTER);
        box.addView(head, new LinearLayout.LayoutParams(-1, -2));
        for (String line : WhatsNew.lines(ar)) {
            TextView t = text(15, Glass.TEXT, Fonts.regular(this));
            t.setText("•  " + line);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
            l.topMargin = px(9);
            box.addView(t, l);
        }
        final TextView ok = text(16, 0xFF1B1710, Fonts.medium(this));
        ok.setText(ar ? "حسنًا" : "OK");
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(Glass.fill(0xFFFFFFFF, px(14)));
        ok.setFocusable(true);
        ok.setClickable(true);
        ok.setOnClickListener(v -> news.dismiss());
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(px(180), px(40));
        ol.topMargin = px(20);
        ol.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(ok, ol);
        shade.addView(box, new FrameLayout.LayoutParams(px(520), -2, Gravity.CENTER));
        news.setContentView(shade);
        news.setOnDismissListener(d -> { WhatsNew.seen(this); news = null; });
        news.show();
        ok.requestFocus();
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) main.postDelayed(this::whatsNew, 900);
    }

    @Override
    protected void onNewIntent(Intent i) {   // Home pressed on the home: back to the top
        super.onNewIntent(i);
        if (HomeActivator.recordHomeHit(this, i)) return;
        if(i.getBooleanExtra("sidra_pair",false))setIntent(i);
        lab(i);
        if (mover != null) mover.finish(false);
        if (!active) {   // stopped, so away in an app; Home on the home only pauses it, so "resumed" cannot tell them apart
            Motion.arrive(700);
            if (getCurrentFocus() != null) return;   // coming back from an app: everything is where the person left it
            scroll.jump(0);
        } else scroll.glide(0);
        if (dock != null && dock.getChildCount() > 0) dock.getChildAt(0).requestFocus();
    }

    /** the remote's Menu button does what holding OK does: the options of whatever is focused */
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_DOWN) Motion.hold(700);
        if (pureOn) { if (e.getAction() == KeyEvent.ACTION_DOWN) unpure(); return true; }   // the first press only brings the page back
        if (editingStudio()) { studio.key(e); return true; }
        if (mover != null) { mover.key(e); return true; }
        if (cardHint != null) { cardKey(e); return true; }
        if (e.getKeyCode() == KeyEvent.KEYCODE_SEARCH) {
            if (e.getAction() == KeyEvent.ACTION_UP && !(Scenes.guests(this) && Guard.hasPin(this))) startActivity(new Intent(this, SearchActivity.class));
            return true;
        }
        if (e.getKeyCode() == KeyEvent.KEYCODE_MENU && (control == null || !control.isOpen())) {
            View v = getCurrentFocus();
            if (v != null && v.isLongClickable()) {
                if (e.getAction() == KeyEvent.ACTION_UP) v.performLongClick();
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    private void exitToOtherHome() {
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        android.content.pm.PackageManager pm=getPackageManager();
        android.content.pm.ResolveInfo current=pm.resolveActivity(home,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        java.util.List<Intent> choices=new java.util.ArrayList<>();
        for(android.content.pm.ResolveInfo r:pm.queryIntentActivities(home,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)){
            android.content.pm.ActivityInfo a=r.activityInfo;
            if(a==null||!a.exported||!a.enabled||a.name.endsWith("FallbackHome")||
                    getPackageName().equals(a.packageName)||Guard.blocked(this).contains(a.packageName))continue;
            Intent to=new Intent(home).setClassName(a.packageName,a.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            if(current!=null&&current.activityInfo!=null&&a.name.equals(current.activityInfo.name)
                    &&a.packageName.equals(current.activityInfo.packageName)){choices.clear();choices.add(to);break;}
            choices.add(to);
        }
        try{
            if(choices.size()==1){startActivity(choices.get(0));return;}
            if(choices.size()>1){
                Intent chooser=Intent.createChooser(choices.remove(0),L.ar(this)?"اختر الشاشة الرئيسية":"Choose a home screen");
                chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS,choices.toArray(new Intent[0]));
                startActivity(chooser);return;
            }
        }catch(android.content.ActivityNotFoundException|SecurityException ignored){}
        android.widget.Toast.makeText(this,L.ar(this)?"لا توجد شاشة رئيسية أخرى متاحة":"No other home screen available",android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (control != null && control.isOpen()) control.close();
        else if (scroll.getScrollY() > 0 && content.getChildCount() > 0) {   // down among the apps: back up to the home
            content.getChildAt(0).requestFocus(View.FOCUS_DOWN);
            scroll.glide(0);
        }else if(!Scenes.guests(this)&&!Guard.settingsNeedPin(this)&&Guard.mayEdit(this,Prefs.profile(this))&&"1".equals(Prefs.get(this,"back_home","0"))){
            exitToOtherHome();
        }
    }
}
