package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Backgrounds and relaxing scenes. A scene is a set of photos with its sound, shown full screen. Below them are the choices for the
 * home's background: a random mix of everything, the app's own photos, the person's own, live wallpapers, and the library's sections.
 * A section is downloaded the first time it is chosen; holding OK on it removes it from the TV.
 */
public class GalleryActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService thumbs = Executors.newFixedThreadPool(2), work = Executors.newSingleThreadExecutor();
    private final List<Card> cards = new ArrayList<>();
    private boolean ar;
    private float u;
    private LinearLayout page, tabs;
    private ScrollView scroll;
    private JSONObject data;
    private int tab;   // 0: backgrounds, 1: live wallpapers, 2: relax scenes
    private boolean offline, picking;
    private boolean bar;   // the buttons being made sit together in one glass bar
    private String shown = "";   // the list the page was built from

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }

    private String t(String a, String e) { return ar ? a : e; }

    private TextView text(String s, float size, int color, android.graphics.Typeface face) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        v.setTextColor(color);
        v.setTypeface(face);
        v.setIncludeFontPadding(false);
        return v;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        FrameLayout root = new FrameLayout(this);
        tab = getIntent().getIntExtra("tab", tab);
        root.setLayoutDirection(L.dir(this));
        SettingsLook.background(this, root);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(t("الخلفيات والصور", "Backgrounds and photos"), 52, 0xFFFFFFFF, Fonts.bold(this));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, px(46), 0, px(22));
        column.addView(title, new LinearLayout.LayoutParams(-1, -2));
        bar = true;
        tabs = chips(new String[] {"0", "1", "2"}, new String[] {t("الخلفيات", "Backgrounds"), t("خلفيات لايف", "Live wallpapers"), t("أجواء الراحة", "Relax")}, () -> String.valueOf(tab), v -> {
            tab = Integer.parseInt(v);
            fill();
            scroll.scrollTo(0, 0);
        }, 28);
        bar = false;
        tabs.setPadding(px(6), px(6), px(6), px(6));
        tabs.setBackground(Glass.fill(0x1FFFFFFF, px(60)));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.gravity = Gravity.CENTER_HORIZONTAL;
        tl.bottomMargin = px(14);
        column.addView(tabs, tl);
        final LinearLayout chosen = tabs;
        chosen.post(() -> { if (tab > 0 && tab < chosen.getChildCount()) chosen.getChildAt(tab).requestFocus(); });   // opened on one tab: the focus starts there
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(40));
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(0, 0, 0, px(80));
        page.setClipChildren(false);
        scroll.addView(page);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        final Context app = getApplicationContext();
        if (Library.cached(this) != null) build(Library.cached(this));
        else page.addView(message(t("جارٍ تحميل المكتبة…", "Loading the library…")));
        work.execute(() -> {
            final int had = DepthScenes.list(app).size();
            final boolean newScenes = DepthScenes.refresh(app) | DepthScenes.list(app).size() != had;
            final JSONObject cat = Library.refresh(app);
            main.post(() -> {
                if (isDestroyed()) return;
                if (cat != null && (newScenes || !cat.toString().equals(shown))) build(cat);   // the library has something new
                else if (cat == null && data == null) { offline = true; build(new JSONObject()); }
            });
        });
    }

    // ---------- the page ----------

    private void build(JSONObject cat) {
        data = cat;
        shown = cat.toString();
        fill();
        main.post(() -> { if (!cards.isEmpty() && getCurrentFocus() == null) cards.get(0).requestFocus(); });
    }

    private void fill() {
        if (data == null) return;
        page.removeAllViews();
        cards.clear();
        if (offline) page.addView(message(t("تعذّر الوصول للمكتبة. تأكد من الإنترنت", "Cannot reach the library. Check the internet")));
        if (tab == 0) backgrounds(data); else if (tab == 1) liveWallpapers(data); else relax(data);
        refresh();
    }

    private void backgrounds(JSONObject cat) {
        LinearLayout every = chips(new String[] {"1", "5", "15", "30", "60"},
            ar ? new String[] {"دقيقة", L.digits(this, "٥ دقائق"), L.digits(this, "١٥ دقيقة"), L.digits(this, "٣٠ دقيقة"), "ساعة"} : new String[] {"1 min", "5 min", "15 min", "30 min", "1 hour"},
            () -> Backdrop.minutes(this), v -> { Prefs.put(this, "bg_every", v); Prefs.bump(this); }, 22);
        heading(t("خلفية الشاشة الرئيسية", "Home background"), null, t("تتغير كل", "Changes every"), every);
        LinearLayout order = chips(new String[] {"random", "list"}, new String[] {t("عشوائي", "Shuffled"), t("بالترتيب", "In order")},
            () -> Prefs.get(this, "bg_order", "random"), v -> { Prefs.put(this, "bg_order", v); Prefs.bump(this); }, 22);
        order.setGravity(Gravity.END);   // under the other choice, on its side
        order.setPadding(px(86), px(8), px(86), 0);
        page.addView(order, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout top = grid();
        source(top, t("ميكس عشوائي", "Random mix"), "mix", null, t("من كل الصور على الجهاز", "From every photo on the TV"));
        source(top, t("صور سِدرة", "Sidra's photos"), "builtin", null, t("المضمّنة في البرنامج", "Inside the app"));
        source(top, t("صوري", "My photos"), "mine", null, null);
        Card more = new Card(top, t("إضافة صور", "Add photos"), null);
        more.art("add");
        more.status = () -> t("من التلفزيون أو فلاشة", "From the TV or a USB stick");
        more.setOnClickListener(v -> { picking = true; startActivity(new Intent(this, PhotosActivity.class)); });

        heading(t("مجموعاتي", "My sets"), t("اختر صورك المفضلة من المكتبة · ضغطة مطوّلة للتعديل", "Pick your favourite photos · hold to edit"), null, null);
        LinearLayout sets = grid();
        for (final String id : PhotoSets.all(this)) {
            final String key = "set:" + id;
            Card c = new Card(sets, PhotoSets.name(this, id), null);
            c.key = key;
            c.picture.addView(c.photo(PhotoSets.files(this, id).get(0).getPath(), false), new FrameLayout.LayoutParams(-1, -1));
            c.status = () -> L.digits(this, PhotoSets.files(this, id).size() + t(" صور", " photos"));
            c.setOnClickListener(v -> choose(key));
            c.setOnLongClickListener(v -> {
                picking = true;
                startActivity(new Intent(this, SetActivity.class).putExtra("id", id));
                return true;
            });
        }
        Card make = new Card(sets, t("مجموعة جديدة", "New set"), null);
        make.art("add");
        make.status = () -> t("من أي قسم في المكتبة", "From any section");
        make.setOnClickListener(v -> { picking = true; startActivity(new Intent(this, SetActivity.class)); });

        List<DepthScenes.Scene> deep = DepthScenes.list(this);
        if (!deep.isEmpty()) {
            heading(t("مشاهد العمق", "Depth scenes"), t("OK للرئيسية · ضغطة مطوّلة لشاشة التوقف · أقل عدد من الكروت أجمل", "OK for the home screen · hold for the screensaver · fewer cards looks best"), null, null);
            LinearLayout cardsPick = chips(new String[] {"none", "prayer", "verse", "prayer,verse", "prayer,verse,adhkar"},
                new String[] {t("بدون كروت", "No cards"), t("الصلاة", "Prayer"), t("آية", "Verse"), t("الصلاة وآية", "Prayer + verse"), t("ثلاثة كروت", "Three cards")},
                () -> Prefs.get(this, "depth_cards", "prayer,verse"), v -> { Prefs.put(this, "depth_cards", v); Prefs.bump(this); }, 22);
            cardsPick.setGravity(Gravity.END);
            cardsPick.setPadding(px(86), px(8), px(86), px(8));
            page.addView(cardsPick, new LinearLayout.LayoutParams(-1, -2));
            for (final String use : new String[] {DepthScenes.HOME, DepthScenes.SAVER}) {   // the clock, for each place apart: its size and where it stands
                final boolean home = use.equals(DepthScenes.HOME);
                final String who = home ? t("الرئيسية", "Home") : t("شاشة التوقف", "Screensaver");
                heading(t("الساعة · ", "Clock · ") + who, null, t("الحجم", "Size"), chips(new String[] {"80", "100", "120"},
                    new String[] {t("أصغر", "Smaller"), t("الأصلي", "Original"), t("أكبر", "Larger")},
                    () -> Prefs.get(this, "depth_" + use + "_size", "100"), v -> { Prefs.put(this, "depth_" + use + "_size", v); Prefs.bump(this); }, 22));
                LinearLayout vertical = chips(new String[] {"-4", "0", "4"}, new String[] {t("أعلى", "Higher"), t("الأصلي", "Original"), t("أسفل", "Lower")},
                    () -> Prefs.get(this, "depth_" + use + "_dy", "0"), v -> { Prefs.put(this, "depth_" + use + "_dy", v); Prefs.bump(this); }, 22);
                vertical.setGravity(Gravity.END);
                vertical.setPadding(px(86), px(4), px(86), px(4));
                page.addView(vertical, new LinearLayout.LayoutParams(-1, -2));
                LinearLayout sideways = chips(new String[] {"-10", "0", "10"}, new String[] {t("يسار", "Left"), t("الوسط", "Centre"), t("يمين", "Right")},
                    () -> Prefs.get(this, "depth_" + use + "_dx", "0"), v -> { Prefs.put(this, "depth_" + use + "_dx", v); Prefs.bump(this); }, 22);
                sideways.setGravity(Gravity.END);
                sideways.setPadding(px(86), px(4), px(86), px(8));
                page.addView(sideways, new LinearLayout.LayoutParams(-1, -2));
            }
            LinearLayout depth = grid();
            for (final DepthScenes.Scene sc : deep) {
                final Card c = new Card(depth, sc.name(ar), null);
                if (sc.thumb != null && DepthScenes.file(this, sc.thumb).length() > 0) c.picture.addView(c.photo(DepthScenes.file(this, sc.thumb).getPath(), false), new FrameLayout.LayoutParams(-1, -1));
                else c.art("add");
                c.status = () -> {
                    boolean h = sc.id.equals(Prefs.get(this, "depth_home", "")), s2 = sc.id.equals(Prefs.get(this, "depth_saver", ""));
                    if (!DepthScenes.ready(this, sc)) return t("تُنزَّل عند أول اختيار", "Downloads on first choice");
                    return h && s2 ? t("الرئيسية · شاشة التوقف", "Home · Screensaver") : h ? t("الرئيسية", "Home") : s2 ? t("شاشة التوقف", "Screensaver") : t("على الجهاز", "On the TV");
                };
                c.setOnClickListener(v -> pickDepth(c, sc, DepthScenes.HOME));
                c.setOnLongClickListener(v -> { pickDepth(c, sc, DepthScenes.SAVER); return true; });
            }
            if (deep.size() > 1) {
                heading(t("مدة تبديل مشاهد العمق", "Depth scene rotation"), null, t("المدة", "Interval"),
                    chips(new String[] {"1", "3", "5", "10", "15"},
                        new String[] {t("دقيقة", "1 min"), t("٣ د", "3 min"), t("٥ د", "5 min"),
                            t("١٠ د", "10 min"), t("١٥ د", "15 min")},
                        () -> DepthScenes.mixMinutes(this),
                        value -> { Prefs.put(this, "depth_mix_minutes", value); Prefs.bump(this); refresh(); }, 22));
                Card mix = new Card(depth, t("مزيج", "Mix"), null);
                mix.art("add");
                mix.status = () -> {
                    boolean inHome = "mix".equals(Prefs.get(this, "depth_home", ""));
                    boolean inSaver = "mix".equals(Prefs.get(this, "depth_saver", ""));
                    if (inHome && inSaver) return L.digits(this, t("شغّال · كل ", "On · every ") + DepthScenes.mixMinutes(this) + t(" د", " min"));
                    if (inHome) return t("الرئيسية", "Home");
                    if (inSaver) return t("شاشة التوقف", "Screensaver");
                    return L.digits(this, t("يتبدّل كل ", "Changes every ") + DepthScenes.mixMinutes(this) + t(" د", " min"));
                };
                mix.setOnClickListener(v -> pickDepth(mix, "mix", deep, DepthScenes.HOME));
            }
            Card off = new Card(depth, t("بدون مشهد", "No scene"), null);
            off.art("add");
            off.status = () -> t("يعيد الشكل المعتاد", "Back to the usual look");
            off.setOnClickListener(v -> { Prefs.put(this, "depth_home", ""); Prefs.put(this, "depth_saver", ""); Prefs.bump(this); Toast.makeText(this, t("تم إيقاف المشاهد", "Scenes are off"), Toast.LENGTH_SHORT).show(); refresh(); });
        }

        List<JSONObject> sections = new ArrayList<>();
        for (JSONObject g : Library.list(cat, "groups"))
            for (JSONObject s : Library.list(cat, "categories"))
                if (s.optString("group").equals(g.optString("id")) && !Library.photosOf(cat, s.optString("id")).isEmpty()) sections.add(s);
        if (sections.isEmpty()) return;
        heading(t("مكتبة الصور", "Photo library"), t("اضغط OK للتحميل · ضغطة مطوّلة للحذف", "OK to download and choose · hold to remove"), null, null);
        LinearLayout library = grid();
        for (JSONObject s : sections) source(library, Library.name(this, s), "cat:" + s.optString("id"), Library.photosOf(cat, s.optString("id")), null);
    }

    /** every moving wallpaper the library has; new ones show up here by themselves */
    private void liveWallpapers(JSONObject cat) {
        heading(t("خلفيات لايف", "Live wallpapers"), t("فيديو هادئ يتحرك خلف الشاشة، بدون صوت", "A quiet moving picture, no sound"), null, null);
        LinearLayout grid = grid();
        Card add = new Card(grid, t("إضافة فيديو", "Add a video"), null);
        add.art("add");
        add.status = () -> t("من التلفزيون أو فلاشة", "From the TV or a USB stick");
        add.setOnClickListener(v -> { picking = true; startActivity(new Intent(this, PhotosActivity.class).putExtra("video", true)); });
        if (MyVideo.there(this)) {
            Card own = new Card(grid, t("الفيديو الخاص بي", "My video"), null);
            own.key = "video";
            own.picture.addView(own.photo(MyVideo.still(this).getPath(), false), new FrameLayout.LayoutParams(-1, -1));
            own.status = () -> t("ضغطة مطوّلة للحذف", "Hold to remove");
            own.setOnClickListener(v -> choose("video"));
            own.setOnLongClickListener(v -> {
                MyVideo.delete(this);
                if ("video".equals(Backdrop.chosen(this))) Prefs.put(this, "bg_source", "builtin");
                removed();
                fill();
                return true;
            });
        }
        for (JSONObject l : Library.list(cat, "live")) live(grid, l);
    }

    private void relax(final JSONObject cat) {
        heading(t("أجواء الراحة", "Relax"), t("صورة وصوت بملء الشاشة", "Photos and sound, full screen"), null, null);
        page.addView(soundChoice());
        LinearLayout grid = grid();
        for (final JSONObject s : Library.list(cat, "scenes")) {
            Card c = new Card(grid, Library.name(this, s), cover(cat, s.optString("photos")));
            c.status = () -> s.optString(ar ? "subAr" : "subEn");
            c.setOnClickListener(v -> openScene(cat, s, c));
        }
    }

    private void live(LinearLayout grid, final JSONObject l) {
        final String key = "live:" + l.optString("id");
        Card c = new Card(grid, Library.name(this, l), l.optString("thumb"));
        c.key = key;
        c.status = () -> Library.has(this, l.optString("file")) ? (key.equals(Backdrop.chosen(this)) ? t("مختارة", "Chosen") : t("على الجهاز", "On the TV"))
            : size(l.optLong("size"));
        c.setOnClickListener(v -> {
            List<String> need = new ArrayList<>();
            need.add(l.optString("thumb"));
            need.add(l.optString("file"));
            download(c, need, () -> previewLive(Library.file(this, l.optString("file")), () -> choose(key)));
        });
        c.setOnLongClickListener(v -> { Library.file(this, l.optString("file")).delete(); removed(); return true; });
    }

    /** the live wallpaper seen full screen before it is taken */
    private void previewLive(File video, Runnable take) {
        final android.app.Dialog d = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout root = new FrameLayout(this);
        final LiveView view = new LiveView(this, video, () -> android.widget.Toast.makeText(this, t("تعذّر تشغيلها على هذا التلفزيون", "This TV cannot play it"), android.widget.Toast.LENGTH_LONG).show());
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout bar = new LinearLayout(this);
        bar.setLayoutDirection(L.dir(this));
        TextView first = null;
        String[] names = {t("اختيارها خلفية", "Use as wallpaper"), t("رجوع", "Back")};
        for (int i = 0; i < 2; i++) {
            final boolean use = i == 0;
            final TextView b = text(names[i], 28, 0xFFFFFFFF, Fonts.bold(this));
            b.setGravity(Gravity.CENTER);
            b.setFocusable(true);
            b.setClickable(true);
            b.setBackground(SettingsLook.pill(false, px(42)));
            b.setOnFocusChangeListener((v, f) -> { b.setBackground(SettingsLook.pill(f, px(42))); b.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF); });
            b.setOnClickListener(v -> { d.dismiss(); if (use) take.run(); });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(380), px(84));
            l.setMargins(px(12), 0, px(12), 0);
            bar.addView(b, l);
            if (use) first = b;
        }
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bl.bottomMargin = px(60);
        root.addView(bar, bl);
        d.setContentView(root);
        d.setOnDismissListener(x -> view.play(false));
        d.show();
        first.requestFocus();
    }

    private View message(String s) {
        TextView v = text(s, 28, Glass.TEXT, Fonts.medium(this));
        v.setGravity(Gravity.CENTER);
        v.setPadding(px(80), px(30), px(80), px(10));
        return v;
    }

    /** a section's name, with what to know about it, and sometimes a choice at the other end of the line */
    private void heading(String name, String sub, String label, View choice) {
        LinearLayout head = new LinearLayout(this);
        head.setLayoutDirection(L.dir(this));
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(px(80), px(22), px(80), px(8));
        head.setClipChildren(false);
        head.addView(text(name, 32, 0xFFFFFFFF, Fonts.bold(this)));
        if (sub != null) {
            TextView s = text(sub, 21, 0x9EFFFFFF, Fonts.regular(this));
            s.setPadding(px(18), 0, px(18), 0);
            head.addView(s);
        }
        head.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        if (choice != null) {
            TextView l = text(label, 22, 0x9EFFFFFF, Fonts.medium(this));
            l.setPadding(px(16), 0, px(16), 0);
            head.addView(l);
            head.addView(choice);
        }
        page.addView(head);
    }

    /** cards in rows of four; a short last row starts where the others start */
    private LinearLayout grid() {
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setPadding(px(68), 0, px(68), 0);
        g.setClipChildren(false);
        g.setClipToPadding(false);
        page.addView(g, new LinearLayout.LayoutParams(-1, -2));
        return g;
    }

    private interface Pick { void pick(String value); }

    /** a row of pill buttons, one of them on */
    private LinearLayout chips(final String[] values, final String[] names, final java.util.function.Supplier<String> now, final Pick pick, float size) {
        LinearLayout line = new LinearLayout(this);
        line.setLayoutDirection(L.dir(this));
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setClipChildren(false);
        final TextView[] chips = new TextView[values.length];
        final boolean inBar = bar;
        final Runnable paint = () -> {
            String on = now.get();
            for (int i = 0; i < values.length; i++) {
                boolean f = chips[i].isFocused(), is = values[i].equals(on);
                chips[i].setBackground(Glass.fill(f ? 0xFFFFFFFF : is ? 0x5CFFFFFF : inBar ? 0 : SettingsLook.GLASS, px(40)));
                chips[i].setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            }
        };
        for (int i = 0; i < values.length; i++) {
            final String value = values[i];
            TextView c = text(names[i], size, 0xFFFFFFFF, Fonts.medium(this));
            c.setPadding(px(size), px(size * 0.45f), px(size), px(size * 0.55f));
            c.setFocusable(true);
            c.setClickable(true);
            c.setOnFocusChangeListener((v, f) -> paint.run());
            c.setOnClickListener(v -> { pick.pick(value); paint.run(); });
            chips[i] = c;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginStart(px(6));
            lp.setMarginEnd(px(6));
            line.addView(c, lp);
        }
        paint.run();
        return line;
    }

    /** what plays with a scene: its own sound, or any of the app's sounds over its photos */
    private View soundChoice() {
        final String[] modes = {"scene", SaverSound.MIX, SaverSound.RADIO, SaverSound.RECITER, SaverSound.NATURE, SaverSound.OFF};
        String[] names = new String[modes.length];
        for (int i = 0; i < modes.length; i++) names[i] = i == 0 ? t("صوت المشهد", "The scene's own") : SaverSound.modeName(this, modes[i]);
        LinearLayout line = chips(modes, names, () -> Prefs.get(this, "scene_sound", "scene"), m -> {
            Prefs.put(this, "scene_sound", m);
            if (m.equals(SaverSound.MIX) && MixPlayer.saved(this).isEmpty()) startActivity(new Intent(this, MixerActivity.class));   // nothing mixed yet
            else if (m.equals(SaverSound.RECITER)) startActivity(Addons.quranLibrary(this) ? new Intent(this, QuranLibActivity.class).putExtra("saver", true) : new Intent(this, SettingsActivity.class).putExtra("page", SettingsActivity.SAVERREC));
        }, 22);
        TextView label = text(t("الصوت", "Sound"), 22, 0x9EFFFFFF, Fonts.medium(this));
        label.setPadding(px(10), 0, px(10), 0);
        line.addView(label, 0);
        line.setPadding(px(70), px(6), px(70), px(8));
        return line;
    }

    private void source(LinearLayout row, String name, final String key, final List<JSONObject> photos, final String sub) {
        final String id = key.startsWith("cat:") ? key.substring(4) : null;
        final Card c = new Card(row, name, photos == null ? null : photos.get(0).optString("thumb"));
        c.key = key;
        c.status = () -> {
            if (key.equals("mine")) {
                File[] f = Library.mine(this).listFiles();
                int n = f == null ? 0 : f.length;
                return (n == 0 ? t("أرسلها من الهاتف", "Send them from your phone") : L.digits(this, n + t(" صورة · طوّل للإدارة", " photos · hold to manage")));
            }
            if (photos == null) return sub;
            int have = Library.downloaded(this, id).size();
            if (have >= photos.size()) return L.digits(this, photos.size() + t(" صور على الجهاز", " photos on the TV"));
            long bytes = 0;
            for (JSONObject p : photos) bytes += p.optLong("size");
            return size(bytes);
        };
        if (photos == null) c.art(key);
        c.setOnClickListener(v -> {
            if (key.equals("mine")) {
                File[] f = Library.mine(this).listFiles();
                if (f == null || f.length == 0) { startActivity(new Intent(this, SettingsActivity.class).putExtra("page", "phone")); return; }
            }
            if (photos == null) { choose(key); return; }
            List<String> need = new ArrayList<>();
            for (JSONObject p : photos) need.add(p.optString("file"));
            download(c, need, () -> choose(key));
        });
        if (photos != null) c.setOnLongClickListener(v -> { Library.deleteSection(this, id); removed(); return true; });
        if (key.equals("mine")) c.setOnLongClickListener(v -> {
            picking = true;
            startActivity(new Intent(this, PhotosActivity.class).putExtra("manage", true));
            return true;
        });
    }

    private String size(long bytes) { return L.digits(this, "⤓ " + Math.max(1, Math.round(bytes / 1048576f)) + t(" م.ب", " MB")); }

    private static String cover(JSONObject cat, String category) {
        List<JSONObject> p = Library.photosOf(cat, category);
        return p.isEmpty() ? null : p.get(0).optString("thumb");
    }

    // ---------- a card ----------

    private static final int REST = 0x21FFFFFF, LIGHT = 0xFAEEF3FC;

    private static GradientDrawable cover(boolean focus) {
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR, focus ? new int[] {0xFF3A4E7A, 0xFF1C2B4F} : new int[] {0x8C16285A, 0xB30C1A40});
    }

    private interface Status { String text(); }

    private final class Card extends GlassCard {
        final FrameLayout picture;
        final TextView info;
        final ImageView mark;   // the tick on the background that is showing now
        Status status;
        String key;
        boolean busy;
        private View wash;   // the cover of a card that has no photo of its own

        Card(LinearLayout grid, String name, final String thumb) {
            super(GalleryActivity.this, GalleryActivity.this.px(30));
            setOrientation(VERTICAL);
            setFocusable(true);
            setClickable(true);
            setPadding(px(12), px(12), px(12), px(16));
            photo = false;
            solid = true;   // one flat sheet of glass: no rim, no sheen, nothing that reads as a frame
            tintColor = REST;
            picture = new FrameLayout(GalleryActivity.this);
            picture.setBackgroundColor(0x1FFFFFFF);
            picture.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(20)); }
            });
            picture.setClipToOutline(true);
            addView(picture, new LayoutParams(px(398), px(224)));
            mark = new ImageView(GalleryActivity.this);
            mark.setImageResource(R.drawable.ic_tick);
            mark.setVisibility(View.GONE);
            FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(px(50), px(50), Gravity.BOTTOM | Gravity.END);
            ml.setMargins(px(14), px(14), px(14), px(14));
            picture.addView(mark, ml);
            final TextView title = text(name, 26, 0xFFFFFFFF, Fonts.medium(GalleryActivity.this));
            title.setSingleLine(true);
            title.setPadding(px(10), px(14), px(10), 0);
            addView(title, new LayoutParams(px(398), -2));
            info = text("", 20, 0x9EFFFFFF, Fonts.regular(GalleryActivity.this));
            info.setSingleLine(true);
            info.setPadding(px(10), px(5), px(10), 0);
            addView(info, new LayoutParams(px(398), -2));
            setOnFocusChangeListener((v, f) -> {
                // two glasses that never run into each other: a faint frost at rest; light under the remote, with what it holds turned dark
                tintColor = f ? LIGHT : REST;
                invalidate();
                lift(f);   // the lit card is nearly solid, so its soft shadow stays underneath
                title.setTextColor(f ? 0xFF14213D : 0xFFFFFFFF);
                info.setTextColor(f ? 0xFF3F4D6B : 0x9EFFFFFF);
                if (wash != null) wash.setBackground(cover(f));
                animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).setDuration(250).start();
            });
            LinearLayout row = grid.getChildCount() == 0 ? null : (LinearLayout) grid.getChildAt(grid.getChildCount() - 1);
            if (row == null || row.getChildCount() == 4) {
                row = new LinearLayout(GalleryActivity.this);
                row.setLayoutDirection(L.dir(GalleryActivity.this));
                row.setClipChildren(false);
                row.setClipToPadding(false);
                row.setPadding(0, px(14), 0, px(10));
                grid.addView(row);
            }
            LayoutParams at = new LayoutParams(-2, -2);
            at.setMarginStart(px(12));
            at.setMarginEnd(px(12));
            row.addView(this, at);
            cards.add(this);
            if (thumb != null && !thumb.isEmpty()) load(thumb);
        }

        /** the cover of a choice that is not one section: real photos, with a round badge saying what it does */
        void art(String what) {
            if (what.equals("mix")) {   // four photos in one: a bit of everything
                LinearLayout grid = new LinearLayout(GalleryActivity.this);
                grid.setOrientation(VERTICAL);
                for (int y = 0; y < 2; y++) {
                    LinearLayout line = new LinearLayout(GalleryActivity.this);
                    for (int x = 0; x < 2; x++) {
                        LayoutParams cell = new LayoutParams(0, -1, 1f);
                        if (x == 1) cell.setMarginStart(px(3));
                        line.addView(still(3 + (y * 2 + x) * 4), cell);
                    }
                    LayoutParams lp = new LayoutParams(-1, 0, 1f);
                    if (y == 1) lp.topMargin = px(3);
                    grid.addView(line, lp);
                }
                picture.addView(grid, new FrameLayout.LayoutParams(-1, -1));
                badge(R.drawable.ic_shuffle);
            } else if (what.equals("builtin")) {
                picture.addView(still(1), new FrameLayout.LayoutParams(-1, -1));
                badge(R.drawable.ic_photo_stack);
            } else {
                File[] f = what.equals("mine") ? Library.mine(GalleryActivity.this).listFiles() : null;
                if (f != null && f.length > 0) picture.addView(photo(f[f.length - 1].getPath(), false), new FrameLayout.LayoutParams(-1, -1));
                else {
                    wash = new View(GalleryActivity.this);
                    wash.setBackground(cover(false));
                    picture.addView(wash, new FrameLayout.LayoutParams(-1, -1));
                }
                badge(what.equals("mine") ? R.drawable.ic_phone : R.drawable.ic_add_photo);
            }
        }

        /** a round dark glass badge in the middle of the cover */
        private void badge(int icon) {
            View shade = new View(GalleryActivity.this);
            shade.setBackgroundColor(0x14000000);
            picture.addView(shade, new FrameLayout.LayoutParams(-1, -1));
            FrameLayout round = new FrameLayout(GalleryActivity.this);
            GradientDrawable bg = Glass.fill(0x59FFFFFF, px(48));
            round.setBackground(bg);
            ImageView i = new ImageView(GalleryActivity.this);
            i.setImageResource(icon);
            round.addView(i, new FrameLayout.LayoutParams(px(48), px(48), Gravity.CENTER));
            picture.addView(round, new FrameLayout.LayoutParams(px(96), px(96), Gravity.CENTER));
        }

        /** one of the photos that come inside the app */
        private ImageView still(int n) {
            try {
                List<String> names = new ArrayList<>();
                String[] all = getAssets().list("backgrounds");
                if (all != null) for (String s : all) if (s.endsWith(".jpg")) names.add(s);
                if (!names.isEmpty()) return photo(names.get(n % names.size()), true);
            } catch (IOException ignored) { }
            return new ImageView(GalleryActivity.this);
        }

        /** a small copy of a photo, decoded off the main thread */
        private ImageView photo(final String name, final boolean asset) {
            final ImageView v = new ImageView(GalleryActivity.this);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            final Context app = getApplicationContext();
            thumbs.execute(() -> {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                o.inSampleSize = 4;
                try (InputStream in = asset ? app.getAssets().open(name.startsWith("depth/") ? name : "backgrounds/" + name) : new FileInputStream(name)) {
                    final Bitmap bm = BitmapFactory.decodeStream(in, null, o);
                    main.post(() -> v.setImageBitmap(bm));
                } catch (IOException ignored) { }
            });
            return v;
        }

        private void load(final String rel) {
            final Context app = getApplicationContext();
            thumbs.execute(() -> {
                try {
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inPreferredConfig = Bitmap.Config.RGB_565;
                    final Bitmap bm = BitmapFactory.decodeFile(Library.get(app, rel).getPath(), o);
                    if (bm != null) main.post(() -> {
                        ImageView v = new ImageView(GalleryActivity.this);
                        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        v.setImageBitmap(bm);
                        picture.addView(v, 0, new FrameLayout.LayoutParams(-1, -1));
                    });
                } catch (IOException ignored) { }
            });
        }
    }

    private void refresh() {
        String on = Backdrop.chosen(this);
        for (Card c : cards) {
            c.mark.setVisibility(c.key != null && c.key.equals(on) ? View.VISIBLE : View.GONE);
            c.mark.bringToFront();
            if (!c.busy && c.status != null) c.info.setText(c.status.text());
        }
    }

    // ---------- doing things ----------

    private void download(final Card card, final List<String> files, final Runnable then) {
        if (card.busy) return;
        boolean all = true;
        for (String f : files) all &= Library.has(this, f);
        if (all) { then.run(); return; }
        card.busy = true;
        card.info.setText(t("جارٍ التحميل…", "Downloading…"));
        final Context app = getApplicationContext();
        work.execute(() -> {
            boolean ok = true;
            for (int i = 0; i < files.size() && ok; i++) {
                final int n = i + 1;
                main.post(() -> card.info.setText(L.digits(this, t("جارٍ التحميل ", "Downloading ") + n + " / " + files.size())));
                try { Library.get(app, files.get(i)); } catch (IOException e) { ok = false; }
            }
            final boolean done = ok;
            main.post(() -> {
                card.busy = false;
                if (isDestroyed()) return;
                if (done) then.run();
                else { Toast.makeText(app, t("تعذّر التحميل. تأكد من الإنترنت", "Download failed. Check the internet"), Toast.LENGTH_LONG).show(); refresh(); }
            });
        });
    }

    /** chooses a depth scene for the home or the screensaver (again to turn it off); the files come first, and the old background stays if they do not */
    private void pickDepth(final Card card, final DepthScenes.Scene sc, final String use) {
        pickDepth(card, sc.id, java.util.Collections.singletonList(sc), use);
    }

    private void pickDepth(final Card card, final String id, final List<DepthScenes.Scene> scenes, final String use) {
        final String key = "depth_" + use;
        final boolean mix = "mix".equals(id);
        if (!mix && id.equals(Prefs.get(this, key, ""))) {
            Prefs.put(this, key, ""); Prefs.bump(this); refresh(); return;
        }
        final Runnable set = () -> {
            if (mix) {
                Prefs.put(this, "depth_home", id);
                Prefs.put(this, "depth_saver", id);
            } else {
                Prefs.put(this, key, id);
            }
            Prefs.bump(this);
            Toast.makeText(this, mix ? t("تم تفعيل تناوب المشاهد", "Scene rotation is on")
                : t("تم تفعيل المشهد", "Scene is on"), Toast.LENGTH_SHORT).show();
            refresh();
        };
        if (scenes.stream().allMatch(scene -> DepthScenes.ready(this, scene))) { set.run(); return; }
        if (card.busy) return;
        card.busy = true;
        final Context app = getApplicationContext();
        work.execute(() -> {
            final boolean ok = scenes.stream().allMatch(scene -> DepthScenes.ready(app, scene)
                || DepthScenes.download(app, scene, (n, total) -> main.post(() -> {
                    if (!isDestroyed()) card.info.setText(L.digits(this, t("جارٍ التحميل ", "Downloading ") + scene.name(ar) + " · " + n + " / " + total));
                })));
            main.post(() -> {
                card.busy = false;
                if (isDestroyed()) return;
                if (ok) set.run();
                else { Toast.makeText(app, t("تعذّر التحميل. تأكد من الإنترنت", "Download failed. Check the internet"), Toast.LENGTH_LONG).show(); refresh(); }
            });
        });
    }

    private void choose(String key) {
        Prefs.put(this, "bg_source", key);
        stamp();
        Toast.makeText(this, t("تم تغيير الخلفية", "Background changed"), Toast.LENGTH_SHORT).show();
        refresh();
    }

    private void removed() {
        stamp();
        Toast.makeText(this, t("تم الحذف من الجهاز", "Removed from the TV"), Toast.LENGTH_SHORT).show();
        refresh();
    }

    private void stamp() { Prefs.put(this, "bg_stamp", String.valueOf(System.currentTimeMillis())); Prefs.bump(this); }

    private void openScene(JSONObject cat, final JSONObject scene, Card card) {
        final List<String> need = new ArrayList<>();
        final String section = scene.optString("photos");
        for (JSONObject p : Library.photosOf(cat, section)) need.add(p.optString("file"));
        final JSONObject mix = scene.optJSONObject("mix");
        if (mix != null) for (java.util.Iterator<String> i = mix.keys(); i.hasNext(); ) {
            JSONObject s = Library.byId(cat, "sounds", i.next());
            if (s != null) need.add(s.optString("file"));
        }
        if (!"scene".equals(Prefs.get(this, "scene_sound", "scene"))) {   // the person's own sound: the scene's files are not needed
            need.removeIf(f -> f.startsWith("sounds/"));
        }
        download(card, need, () -> {
            refresh();
            startActivity(new Intent(this, SaverPreview.class).putExtra("source", "cat:" + section)
                .putExtra("mix", mix == null ? "{}" : mix.toString()).putExtra("radio", scene.optBoolean("radio")));
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (picking) { picking = false; fill(); }   // new photos: "My photos" has a new cover
        else refresh();
    }
    @Override protected void onDestroy() { thumbs.shutdownNow(); work.shutdown(); super.onDestroy(); }
}
