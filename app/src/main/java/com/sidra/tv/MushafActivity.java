package com.sidra.tv;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Mushaf, open like a book: two pages, a leaf that bends as it turns about the spine. Or one page, enlarged,
 * that moves with the reader down it.
 * Left arrow is the next page and right the one before, as in an Arabic book. Up and down walk through the ayat,
 * OK shows what can be done with the chosen one (and pauses a recitation), holding OK opens the menu, Back leaves and remembers the place.
 * Nothing of it is in memory until it is opened, and all of it goes when it is left.
 */
public class MushafActivity extends Activity {
    /** AlQuran Cloud's name for the recitation, Arabic name, English name, the bitrate it is kept at */
    static final String[][] RECITERS = {
            {"ar.husary", "محمود خليل الحصري", "Al-Husary", "128"},
            {"ar.minshawi", "محمد صديق المنشاوي", "Al-Minshawi", "128"},
            {"ar.abdulbasitmurattal", "عبد الباسط عبد الصمد", "Abdul Basit", "192"},
            {"ar.alafasy", "مشاري العفاسي", "Al-Afasy", "128"},
            {"ar.abdurrahmaansudais", "عبد الرحمن السديس", "As-Sudais", "192"},
            {"ar.mahermuaiqly", "ماهر المعيقلي", "Al-Muaiqly", "128"},
            {"ar.saoodshuraym", "سعود الشريم", "Ash-Shuraym", "64"},
            {"ar.shaatree", "أبو بكر الشاطري", "Ash-Shatri", "128"},
            {"ar.hudhaify", "علي الحذيفي", "Al-Hudhaify", "128"},
            {"ar.ahmedajamy", "أحمد العجمي", "Al-Ajamy", "128"},
            {"ar.muhammadayyoub", "محمد أيوب", "Muhammad Ayyub", "128"},
            {"ar.muhammadjibreel", "محمد جبريل", "Muhammad Jibreel", "128"},
            {"ar.husarymujawwad", "الحصري (المجوّد)", "Al-Husary (Mujawwad)", "128"},
    };
    /** the reciters as the narrow bar at the side calls them */
    private static final String[] SHORT = {"الحصري", "المنشاوي", "عبد الباسط", "العفاسي", "السديس", "المعيقلي", "الشريم", "الشاطري", "الحذيفي", "العجمي", "محمد أيوب", "جبريل", "الحصري المجوّد"};
    private static final int[] REPEATS = {1, 3, 5, 10};
    private static final int[] SLEEPS = {0, 15, 30, 60};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final java.util.concurrent.ExecutorService drawer = java.util.concurrent.Executors.newSingleThreadExecutor();
    private Mushaf mushaf;
    private Book book;
    private FrameLayout root, menu;
    private TextView hint;
    /** the bar under the book while a recitation is on: pause, what is being read and by whom, change the reader */
    private GlassCard recite;
    private TafsirPanel meaning;
    private SettingsLook.BlurBg scenery;
    private MushafIndex index;
    private boolean indexFirst;   // the index is what the Mushaf opened on: Back from it leaves
    private View dusk;            // the dark behind the book while it comes down and opens
    private int glow;             // a surah whose panel is lit, just after it was chosen from the index
    private int swallow;          // the key that skipped the opening: its release means nothing
    private boolean explaining;   // the tafsir stands beside the book
    private android.widget.ImageView reciteToggle;
    private TextView reciteTitle, reciteAyah, reciteWho;
    private int markPage;         // the page the ribbon lies in, 0 for none
    static int ribbonStretch = 1;   // raised only by the test build, to photograph the movement
    private float u;
    private boolean ar;

    private int right = 1;        // the right-hand page, always odd; with one page enlarged, that page
    private boolean single;       // one page, enlarged
    private boolean flat;         // the leaf turns stiff, for a weaker television
    /** where a session's recitation ends, or 0 */
    private int until;
    private int chosen;           // the ayah the person is on: surah * 1000 + ayah
    private boolean lit;          // whether it is shown highlighted
    private int theme, reciter, repeat = 1, sleep;
    private int choice;           // the theme the person picked, or MushafThemeEngine.AUTO
    private MediaPlayer player;
    private boolean ready;        // the player has its sound and can be paused or started
    private MediaPlayer next;     // the sound that follows, waiting so that no gap is heard
    private boolean nextReady;
    private int[] starts;         // a whole surah is playing: where each of its ayat begins
    private int streamed;         // which surah that is
    private String streamedBy;
    private final java.util.concurrent.ExecutorService fetcher = java.util.concurrent.Executors.newFixedThreadPool(2);
    private boolean playing, paused, basmala;
    private int times;            // how often the current ayah has been heard
    private final Runnable sleepNow = () -> { stopSound(); sleep = 0; };
    private final Runnable rest = () -> getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

    /** the screen stays on while the recitation plays, and for a quarter of an hour of quiet reading after the last key */
    private void awake() {
        handler.removeCallbacks(rest);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (!playing || paused) handler.postDelayed(rest, 15 * 60_000L);
    }

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        ar = L.ar(this);
        try {
            mushaf = new Mushaf(this);
        } catch (IOException | RuntimeException e) {
            Toast.makeText(this, ar ? "ملفات المصحف غير موجودة في هذه النسخة" : "The Mushaf files are not in this build", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        choice = number("mushaf_theme3", MushafThemeEngine.CLASSIC, MushafThemeEngine.AUTO, MushafThemeEngine.ALL.length - 1);
        theme = MushafThemeEngine.resolve(this, choice);
        single = "single".equals(Prefs.get(this, "mushaf_view", ""));
        flat = "flat".equals(Prefs.get(this, "mushaf_turn", weak() ? "flat" : ""));
        reciter = number("mushaf_reciter", 0, 0, RECITERS.length - 1);
        chosen = number("mushaf_ayah", 1001, 1001, 114006);
        right = view(number("mushaf_page", 1, 1, Mushaf.PAGES));

        root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        // behind the book, the same photo as behind the settings; kept as one finished picture so a turning page costs no more over it
        scenery = SettingsLook.background(this, root);
        scenery.keep = true;
        dusk = new View(this);
        dusk.setBackgroundColor(0xFF080D0F);
        dusk.setVisibility(View.GONE);
        root.addView(dusk, new FrameLayout.LayoutParams(-1, -1));
        book = new Book(this);
        book.setFocusable(true);
        root.addView(book, new FrameLayout.LayoutParams(-1, -1));
        hint = new TextView(this);
        hint.setTypeface(Fonts.medium(this));
        hint.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (24 * u) * Fonts.k);
        hint.setTextColor(0xFFFFFFFF);
        hint.setGravity(Gravity.CENTER);
        GradientDrawable pane = Glass.fill(0xE51A1C24, px(34));
        pane.setStroke(Math.max(1, px(1.5f)), 0x4DFFFFFF);
        hint.setBackground(pane);
        hint.setPadding(px(36), px(12), px(36), px(14));
        hint.setLayoutDirection(L.dir(this));
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hl.bottomMargin = px(26);
        root.addView(hint, hl);
        // one sheet of the same glass as the settings, standing in the room beside the book so it takes nothing from its
        // height; nothing on it is glass again, only what has the remote turns white
        recite = new GlassCard(this, px(52));
        readerGlass(recite);
        recite.setOrientation(LinearLayout.VERTICAL);
        recite.setLayoutDirection(L.dir(this));
        recite.setGravity(Gravity.CENTER_HORIZONTAL);
        recite.setPadding(px(9), px(18), px(9), px(18));
        reciteToggle = new android.widget.ImageView(this);
        reciteToggle.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        reciteToggle.setFocusable(true);
        reciteToggle.setClickable(true);
        reciteToggle.setOnFocusChangeListener((v, f) -> {
            v.setBackground(f ? SettingsLook.pill(true, px(39)) : null);
            reciteToggle.setColorFilter(f ? SettingsLook.INK : 0xFFFFFFFF);
        });
        reciteToggle.setOnClickListener(v -> toggle());
        recite.addView(reciteToggle, new LinearLayout.LayoutParams(px(78), px(78)));
        recite.addView(rule());
        reciteTitle = barLine(Fonts.bold(this), 22, 0xFFFFFFFF);
        reciteAyah = barLine(Fonts.medium(this), 19, 0xD9FFFFFF);
        reciteWho = barLine(Fonts.medium(this), 18, 0xA8FFFFFF);
        recite.addView(reciteTitle, new LinearLayout.LayoutParams(-1, -2));
        recite.addView(reciteAyah, new LinearLayout.LayoutParams(-1, -2));
        recite.addView(rule());
        recite.addView(reciteWho, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams change = new LinearLayout.LayoutParams(-1, px(60));
        change.topMargin = px(8);
        recite.addView(barButton(ar ? "تغيير" : "Change", this::pickReciter), change);
        recite.setVisibility(View.GONE);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(px(130), -2, Gravity.CENTER_VERTICAL | (ar ? Gravity.LEFT : Gravity.RIGHT));
        cl.leftMargin = cl.rightMargin = px(12);
        LinearLayout.LayoutParams explain = new LinearLayout.LayoutParams(-1, px(60));
        explain.topMargin = px(4);
        recite.addView(barButton(ar ? "التفسير" : "Tafsir", this::openTafsir), explain);
        root.addView(recite, cl);
        meaning = new TafsirPanel(this, u);
        readerGlass(meaning);
        meaning.setVisibility(View.GONE);
        FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(px(600), -1, ar ? Gravity.LEFT : Gravity.RIGHT);
        ml.setMargins(px(24), px(24), px(24), px(24));
        root.addView(meaning, ml);
        GlassCard beside = new GlassCard(this, px(65));
        readerGlass(beside);
        options = new AyahBar(this, beside, u);
        options.add(R.drawable.ic_np_play, ar ? "استماع" : "Listen", () -> { closeOptions(); toggle(); });
        options.add(R.drawable.ic_q_repeat, ar ? "تكرار" : "Repeat", () -> { closeOptions(); repeatAyah(); });
        options.add(R.drawable.ic_book, ar ? "التفسير" : "Tafsir", () -> { closeOptions(); openTafsir(); });
        options.add(R.drawable.ic_q_words, ar ? "المعاني" : "Words", () -> { closeOptions(); openWords(); });
        options.add(R.drawable.ic_q_mark, ar ? "علامة" : "Bookmark", () -> { closeOptions(); bookmark(); });
        options.add(R.drawable.ic_q_scroll, ar ? "نزول" : "Scroll", () -> { closeOptions(); openReader(null); });
        FrameLayout.LayoutParams ol = new FrameLayout.LayoutParams(px(130), -2, Gravity.CENTER_VERTICAL | (ar ? Gravity.LEFT : Gravity.RIGHT));
        ol.leftMargin = ol.rightMargin = px(12);
        root.addView(options.view, ol);
        int marked = number("mushaf_mark", 0, 1001, 114006);
        markPage = marked == 0 ? 0 : mushaf.pageOf(marked);
        menu = new FrameLayout(this);
        menu.setVisibility(View.GONE);
        root.addView(menu, new FrameLayout.LayoutParams(-1, -1));
        getWindow().setBackgroundDrawable(null);   // the root paints the whole screen: nothing needs painting under it
        setContentView(root);
        book.requestFocus();
        awake();
        final Context app = getApplicationContext();
        fetcher.execute(() -> {
            Recitations.trim(app);
            // the pages an earlier version downloaded for its professional look
            java.io.File old = new java.io.File(app.getFilesDir(), "mushaf-print");
            java.io.File[] files = old.listFiles();
            if (files != null) for (java.io.File f : files) f.delete();
            old.delete();
        });
        // the Mushaf opens on its index; the keys are told once the book is open
        hint.setAlpha(0f);
        String look = Prefs.get(this, "mushaf_style", "");
        // asked on first opening, and again if a download was left unfinished
        if (look.isEmpty()) openChooser(true);
        else {
            final int asked = getIntent().getIntExtra("surah", 0);
            final String start = getIntent().getStringExtra("reader");   // the phone asks for the scrolling sheet
            if (start != null) {
                enter(chosen, right, false, 0);
                if (state == null) openReader(start);
            } else if (asked >= 1 && asked <= 114) {
                final int first = asked * 1000 + Math.max(1, getIntent().getIntExtra("from", 1)), last = getIntent().getIntExtra("to", 0);
                if (last > 0) until = asked * 1000 + last;
                enter(first, mushaf.pageOf(first), true, getIntent().getIntExtra("from", 1) > 1 ? 0 : asked);
            } else if (getIntent().getBooleanExtra("listen", false)) {
                enter(chosen, right, false, 0);
                List<Integer> here = book.page(right).ayat;
                if (!here.isEmpty()) until = here.get(here.size() - 1);
            } else openIndex(true);
            if (getIntent().getBooleanExtra("listen", false)) handler.postDelayed(() -> { if (!playing && index == null) toggle(); }, 1500);
        }
    }

    // ---------- the index ----------

    private void openIndex(boolean first) {
        if (index != null) return;
        stopSound();
        indexFirst = first;
        handler.removeCallbacks(hideHint);
        hint.animate().cancel();
        hint.setAlpha(0f);
        index = new MushafIndex(this, mushaf, theme, u, right, chosen / 1000, markKey(), new MushafIndex.Pick() {
            @Override public void scroll() { openReader("run"); }
            @Override public void mark() { enter(markKey(), mushaf.pageOf(markKey()), true, 0); }
            @Override public void resume() { enter(chosen, right, false, 0); }
            @Override public void surah(int s) { enter(s * 1000 + 1, mushaf.pageOf(s * 1000 + 1), true, s); }
            @Override public void juz(int j) { enter(mushaf.juzKey[j - 1], mushaf.juzPage[j - 1], true, 0); }
        });
        root.addView(index, new FrameLayout.LayoutParams(-1, -1));
        book.setVisibility(View.INVISIBLE);
        book.prepare();
        index.ready();
        index.post(() -> { if (index != null && index.findFocus() == null) index.ready(); });
    }

    private void closeIndex() {
        if (index == null) return;
        root.removeView(index);
        index = null;
        book.setVisibility(View.VISIBLE);
        book.requestFocus();
    }

    /** from the index into the book, at this ayah */
    private void enter(int key, int page, boolean light, int surah) {
        right = view(page);
        List<Integer> all = open();
        chosen = all.contains(key) ? key : all.get(0);
        lit = light;
        glow = surah;
        closeIndex();
        book.arrive(right);
        save();
    }

    // ---------- the look ----------

    private MushafChooser chooser;

    /** the two cards: on first opening, and again from the menu */
    private void openChooser(final boolean first) {
        if (chooser != null) return;
        stopSound();
        book.setVisibility(View.INVISIBLE);
        chooser = new MushafChooser(this, u, new MushafChooser.Done() {
            @Override public void open() {
                closeChooser();
                redraw();
                if (first) openIndex(true);
            }

            @Override public void leave() {
                if (first) finish();
                else closeChooser();
            }
        });
        root.addView(chooser, new FrameLayout.LayoutParams(-1, -1));
    }

    private void closeChooser() {
        if (chooser == null) return;
        root.removeView(chooser);
        chooser = null;
        if (index == null) {
            book.setVisibility(View.VISIBLE);
            book.requestFocus();
        }
    }

    private int px(float v) { return Math.round(v * u); }

    private int number(String key, int fallback, int min, int max) {
        try {
            int v = Integer.parseInt(Prefs.get(this, key, String.valueOf(fallback)));
            return v < min || v > max ? fallback : v;
        } catch (NumberFormatException e) { return fallback; }
    }

    /** the page to open so that this one is on screen */
    private int view(int page) { return single || page % 2 == 1 ? page : page - 1; }

    /** how far one turn goes */
    private int leaves() { return single ? 1 : 2; }

    /** under about a gigabyte of memory the bending leaf is more than the box should be asked for */
    private boolean weak() {
        android.app.ActivityManager.MemoryInfo m = new android.app.ActivityManager.MemoryInfo();
        ((android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(m);
        return m.totalMem < 1_100_000_000L;
    }

    private final Runnable hideHint = () -> hint.animate().alpha(0f).setDuration(250).start();

    private void say(String text) {
        handler.removeCallbacks(hideHint);
        hint.setText(text);
        hint.animate().cancel();
        hint.setAlpha(1f);
        handler.postDelayed(hideHint, 4000);
    }

    private String keys() { return ar ? "◄ التالية    ► السابقة    ▲▼ الآيات    OK خيارات الآية    OK مطولاً: القائمة" : "◄ Next    ► Back    ▲▼ Ayah    OK Ayah options    Hold OK: Menu"; }

    private TextView barButton(String text, Runnable does) {
        final TextView b = new TextView(this);
        b.setText(text);
        b.setTypeface(Fonts.bold(this));
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (21 * u) * Fonts.k);
        b.setTextColor(0xFFFFFFFF);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, 0, 0, px(3));
        b.setFocusable(true);
        b.setClickable(true);
        b.setOnFocusChangeListener((v, f) -> {
            b.setBackground(f ? SettingsLook.pill(true, px(30)) : null);
            b.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
        });
        b.setOnClickListener(v -> does.run());
        return b;
    }

    private TextView barLine(android.graphics.Typeface face, float size, int colour) {
        TextView t = new TextView(this);
        t.setTypeface(face);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(colour);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        t.setIncludeFontPadding(false);
        t.setPadding(0, px(1), 0, px(5));
        return t;
    }

    /** a hairline between the parts of the bar */
    private View rule() {
        View v = new View(this);
        v.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(60), Math.max(1, px(1.5f)));
        l.setMargins(0, px(15), 0, px(13));
        v.setLayoutParams(l);
        return v;
    }

    /** the play triangle or the two bars of pause, drawn, in whatever colour the button asks for */
    private android.graphics.drawable.Drawable sign(final boolean play) {
        return new android.graphics.drawable.Drawable() {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            { p.setColor(0xFFFFFFFF); p.setPathEffect(new android.graphics.CornerPathEffect(3 * u)); }
            @Override public void draw(Canvas c) {
                float x = getBounds().left, y = getBounds().top, s = getBounds().width();
                if (play) {
                    android.graphics.Path t = new android.graphics.Path();
                    t.moveTo(x + s * 0.2f, y + s * 0.07f);
                    t.lineTo(x + s * 0.95f, y + s * 0.5f);
                    t.lineTo(x + s * 0.2f, y + s * 0.93f);
                    t.close();
                    c.drawPath(t, p);
                } else {
                    c.drawRect(x + s * 0.16f, y + s * 0.1f, x + s * 0.39f, y + s * 0.9f, p);
                    c.drawRect(x + s * 0.61f, y + s * 0.1f, x + s * 0.84f, y + s * 0.9f, p);
                }
            }
            @Override public void setAlpha(int a) { p.setAlpha(a); }
            @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); invalidateSelf(); }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return px(28); }
            @Override public int getIntrinsicHeight() { return px(28); }
        };
    }

    /** shows the bar as long as a recitation is on, and makes the book a little smaller so the bar covers none of it */
    private final Runnable syncBar = () -> {
        if (playing) {
            reciteToggle.setImageDrawable(sign(paused));
            reciteToggle.setColorFilter(reciteToggle.isFocused() ? SettingsLook.INK : 0xFFFFFFFF);
            reciteToggle.setContentDescription(paused ? (ar ? "متابعة" : "Resume") : (ar ? "إيقاف مؤقت" : "Pause"));
            int s = chosen / 1000, a = chosen % 1000;
            reciteTitle.setText(mushaf.names[s]);
            reciteAyah.setText(d((ar ? "آية " : "Ayah ") + a));
            reciteWho.setText(ar ? SHORT[reciter] : RECITERS[reciter][2]);
            handler.removeCallbacks(hideHint);
            hideHint.run();
        }
        boolean wanted = playing && !explaining;
        if ((recite.getVisibility() == View.VISIBLE) != wanted) {
            if (!wanted && recite.hasFocus()) book.requestFocus();
            recite.setVisibility(wanted ? View.VISIBLE : View.GONE);
        }
    };

    // ---------- the chosen ayah ----------

    private AyahBar options;

    private void openOptions() {
        if (book.turning()) return;
        List<Integer> all = open();
        if (!lit || !all.contains(chosen)) chosen = all.get(0);
        lit = true;
        book.follow(false);
        handler.removeCallbacks(hideHint);
        hideHint.run();
        options.show(mushaf.names[chosen / 1000], d((ar ? "آية " : "Ayah ") + chosen % 1000));
    }

    private void closeOptions() {
        if (!options.shown()) return;
        options.hide();
        book.requestFocus();
    }

    /** asks how many times, then recites from the chosen ayah, each one that often */
    private void repeatAyah() {
        List<String> all = ar ? java.util.Arrays.asList("مرة واحدة", "٣ مرات", "٥ مرات", "١٠ مرات") : java.util.Arrays.asList("Once", "3 times", "5 times", "10 times");
        int at = 1;
        for (int i = 1; i < REPEATS.length; i++) if (REPEATS[i] == repeat) at = i;
        list(ar ? "كرّر كل آية" : "Repeat each ayah", all, at, i -> {
            repeat = REPEATS[i];
            closeMenu();
            stopSound();
            toggle();
        });
    }

    private int markKey() {
        try { return Integer.parseInt(Prefs.get(this, "mushaf_mark", "0")); } catch (NumberFormatException e) { return 0; }
    }

    /** pressed on the ayah that holds the bookmark, or with its ribbon in front of the reader and no ayah chosen: it comes out */
    private boolean removes() {
        int key = markKey();
        return key != 0 && (lit ? chosen == key : book.shows(markPage));
    }

    private void bookmark() {
        if (removes()) {
            Prefs.put(this, "mushaf_mark", "0");
            book.moveRibbon(markPage, 0);
            markPage = 0;
            say(ar ? "اتشالت العلامة" : "Bookmark removed");
            return;
        }
        int key = lit ? chosen : open().get(0);
        Prefs.put(this, "mushaf_mark", String.valueOf(key));
        int was = markPage;
        markPage = mushaf.pageOf(key);
        if (was != markPage) book.moveRibbon(was, markPage);
        book.invalidate();
        say(d((ar ? "العلامة على: " : "Bookmarked: ") + mushaf.names[key / 1000] + " " + key % 1000));
    }

    // ---------- the tafsir ----------

    private String heading(int key) { return d((ar ? "سورة " : "") + mushaf.names[key / 1000] + (ar ? "  ·  آية " : "  ·  ") + key % 1000); }

    private void openTafsir() {
        if (explaining) return;
        meaning.tafsir();
        explain();
    }

    private void openWords() {
        if (explaining) return;
        meaning.words();
        explain();
    }

    /** the book draws back to one side and the meaning of the chosen ayah stands beside it */
    private void explain() {
        List<Integer> all = open();
        if (!lit || !all.contains(chosen)) chosen = all.get(0);
        lit = true;
        explaining = true;
        book.requestFocus();
        book.follow(false);
        book.invalidate();
        handler.removeCallbacks(hideHint);
        hideHint.run();
        meaning.show(chosen, heading(chosen));
        meaning.setVisibility(View.VISIBLE);
        meaning.setAlpha(0f);
        meaning.setTranslationX(px(ar ? -70 : 70));
        meaning.animate().alpha(1f).translationX(0).setDuration(330).setStartDelay(60).withEndAction(null).start();
        stand(0.776f, ar ? 314 : -314);
        refreshBar();
    }

    private void closeTafsir() {
        explaining = false;
        meaning.animate().alpha(0f).translationX(px(ar ? -70 : 70)).setDuration(220).setStartDelay(0).withEndAction(() -> { if (!explaining) meaning.setVisibility(View.GONE); }).start();
        stand(1f, 0);
        refreshBar();
    }

    private void stand(float size, float aside) {
        scenery.hidden(0, 0);
        book.setPivotX(960 * u);
        book.setPivotY(540 * u);
        book.animate().scaleX(size).scaleY(size).translationX(aside * u).setDuration(380).setInterpolator(new android.view.animation.PathInterpolator(0.3f, 0f, 0.15f, 1f))
                .withEndAction(this::backing).start();
    }

    /** the open book, standing in its place, hides the middle of the background: that part is left unpainted */
    private void backing() {
        if (explaining || book.shut > 0.001f) scenery.hidden(0, 0);
        else scenery.hidden(book.edge(-1), book.edge(1));
    }

    private void refreshBar() {
        handler.removeCallbacks(syncBar);
        handler.post(syncBar);
    }

    @Override protected void onResume() {
        super.onResume();
        if (mushaf != null && choice == MushafThemeEngine.AUTO) wear(MushafThemeEngine.resolve(this, choice));
        if (mushaf != null) handler.post(reading);
    }

    private void wear(int look) {
        if (look == theme) return;
        theme = look;
        book.forget();
        redraw();
    }

    private void redraw() {
        book.pages.clear();
        book.invalidate();
        book.tidy();
    }

    /** two pages, or one enlarged: the reader stays where they were */
    private void setSingle(boolean one) {
        if (one == single) return;
        int page = lit ? mushaf.pageOf(chosen) : right;
        single = one;
        Prefs.put(this, "mushaf_view", one ? "single" : "");
        right = view(page);
        book.pages.clear();
        book.turnTo(right, 0);
        book.follow(true);
        refreshBar();
        backing();
    }

    private void save() {
        if (mushaf == null) return;
        Prefs.put(this, "mushaf_page", String.valueOf(right));
        Prefs.put(this, "mushaf_ayah", String.valueOf(chosen));
    }

    @Override protected void onPause() {
        handler.removeCallbacks(reading);
        save();
        super.onPause();
    }

    /** the seconds a page must stay open to count as read: turning through the pages counts nothing */
    private static final int READ = 20;
    private int openPage, openFor;

    /** a look every second at the open pages; of two facing ones the left is counted after as long again */
    private final Runnable reading = new Runnable() {
        @Override public void run() {
            handler.postDelayed(this, 1000);
            if (index != null || chooser != null || menu.getVisibility() == View.VISIBLE || playing && !paused) return;
            if (right != openPage) {
                openPage = right;
                openFor = 0;
            }
            openFor++;
            if (openFor == READ) ReadLog.add(MushafActivity.this, mushaf.ayatOn(right), 0);
            if (openFor == 2 * READ && !single && right < Mushaf.PAGES) ReadLog.add(MushafActivity.this, mushaf.ayatOn(right + 1), 0);
        }
    };

    private void heard() { ReadLog.add(this, 0, 1); }

    /** the recitation pauses for the prayer and goes on after it, unless the reader touched it meanwhile */
    private final Brain.Voice voice = new Brain.Voice() {
        private boolean held;
        @Override public void hold() {
            if (!playing || paused || player == null) return;
            held = true;
            MushafActivity.this.toggle();
        }
        @Override public void back() {
            if (!held) return;
            held = false;
            if (playing && paused && player != null) MushafActivity.this.toggle();
        }
    };

    @Override protected void onStart() {
        super.onStart();
        Brain.voice(voice);
    }

    @Override protected void onStop() {
        Brain.silent(voice);
        stopSound();
        super.onStop();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        drawer.shutdownNow();
        fetcher.shutdown();
        if (book != null) book.pages.clear();
        super.onDestroy();
    }

    // ---------- the keys ----------

    private boolean held;

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (mushaf == null) return super.dispatchKeyEvent(e);
        awake();
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (chooser != null) {
            if (k != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e);
            if (!down) chooser.back();
            return true;
        }
        if (menu.getVisibility() == View.VISIBLE) {
            if (k == KeyEvent.KEYCODE_BACK) {
                if (!down) closeMenu();
                return true;
            }
            return super.dispatchKeyEvent(e);
        }
        if (swallow == k) {
            if (e.getAction() == KeyEvent.ACTION_UP) swallow = 0;
            return true;
        }
        if (index != null) {
            if (k != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e);
            if (e.getAction() == KeyEvent.ACTION_UP) { if (!index.back()) { if (indexFirst) finish(); else closeIndex(); } }
            return true;
        }
        if (book.arriving()) {
            // any key skips the opening and goes straight to the page
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                swallow = k;
                book.settle();
            }
            return true;
        }
        if (down && glow != 0) {
            glow = 0;
            book.invalidate();
        }
        if (book.covering()) return true;   // the cover is on its way
        if (explaining) {
            boolean press = e.getAction() == KeyEvent.ACTION_DOWN;
            if (k == KeyEvent.KEYCODE_BACK) { if (!press) closeTafsir(); }
            else if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN) { if (press) meaning.read(k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1); }
            else if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
                // the next ayah is to the left, as the reading goes
                if (press) {
                    step(k == KeyEvent.KEYCODE_DPAD_LEFT ? 1 : -1);
                    meaning.show(chosen, heading(chosen));
                }
            } else if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) { if (!press && e.getEventTime() - e.getDownTime() < 600) meaning.other(); }
            else if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { if (!press) toggle(); }
            else return super.dispatchKeyEvent(e);
            return true;
        }
        if (options.shown()) {
            if (k == KeyEvent.KEYCODE_BACK) { if (!down) closeOptions(); }
            // the strip stands upright: up and down move along it, sideways goes back to the page
            else if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN) { if (down) options.move(k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1); }
            else if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) { if (!down) closeOptions(); }
            else if (k == KeyEvent.KEYCODE_MENU) { if (!down) { closeOptions(); openMenu(); } }
            else if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { if (!down) { closeOptions(); toggle(); } }
            else return super.dispatchKeyEvent(e);
            return true;
        }
        boolean inBar = recite.hasFocus();
        if (k == KeyEvent.KEYCODE_BACK) {
            // from the bar, Back returns to the page; from the page, Back closes the book
            if (!down) {
                if (inBar) book.requestFocus();
                else book.shut(this::finish);
            }
            return true;
        }
        // the bar stands upright: up and down move along it, sideways goes back to the page
        if (inBar && (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN)) return super.dispatchKeyEvent(e);
        if (inBar && (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            if (down) book.requestFocus();
            return true;
        }
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER;
        if (ok) {
            if (down) {
                if (e.getRepeatCount() == 0) held = false;
                else if (!held && (e.isLongPress() || e.getEventTime() - e.getDownTime() > 500)) { held = true; openMenu(); }
            } else if (!held) {
                if (inBar) getCurrentFocus().performClick();
                else if (playing) toggle();
                else openOptions();
            }
            return true;
        }
        if (k == KeyEvent.KEYCODE_MENU) { if (!down) openMenu(); return true; }
        if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { if (!down) toggle(); return true; }
        if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (down) turn(k == KeyEvent.KEYCODE_DPAD_LEFT ? 1 : -1);
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (down) step(k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1);
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    // ---------- moving about ----------

    /** the ayat on screen, in reading order */
    private List<Integer> open() {
        List<Integer> all = new ArrayList<>(book.page(right).ayat);
        if (!single && right + 1 <= Mushaf.PAGES) for (int k : book.page(right + 1).ayat) if (!all.contains(k)) all.add(k);
        return all;
    }

    private void turn(int by) {
        int to = right + leaves() * by;
        if (to < 1 || to > Mushaf.PAGES || book.turning()) return;
        stopSound();
        handler.removeCallbacks(hideHint);
        hideHint.run();
        lit = false;
        right = to;
        chosen = book.page(right).ayat.get(0);
        book.turnTo(right, by);
    }

    private void step(int by) {
        if (book.turning()) return;
        List<Integer> all = open();
        int i = all.indexOf(chosen);
        if (!lit || i < 0) i = by > 0 ? 0 : all.size() - 1;
        else i += by;
        boolean wasPlaying = playing && !paused;
        stopSound();
        if (i < 0 || i >= all.size()) {
            int to = right + leaves() * by;
            if (to < 1 || to > Mushaf.PAGES) return;
            right = to;
            List<Integer> next = open();
            chosen = next.get(by > 0 ? 0 : next.size() - 1);
            lit = true;
            book.turnTo(right, by);
        } else {
            chosen = all.get(i);
            lit = true;
        }
        book.follow(false);
        if (wasPlaying) play(chosen);
    }

    private void goTo(int key, int page) {
        stopSound();
        right = view(page);
        List<Integer> all = open();
        chosen = all.contains(key) ? key : all.get(0);
        lit = all.contains(key);
        book.turnTo(right, 0);
        book.follow(true);
        save();
    }

    // ---------- the recitation ----------

    private void toggle() {
        if (playing && player != null) {
            paused = !paused;
            if (ready) { if (paused) player.pause(); else player.start(); }
            awake();
            refreshBar();
            return;
        }
        List<Integer> all = open();
        if (!lit || !all.contains(chosen)) chosen = all.get(0);
        QuranPlayer.stop(this);   // never two recitations at once
        play(chosen);
        // the bar comes up with the remote already on its pause button
        handler.post(() -> { if (playing) reciteToggle.requestFocus(); });
    }

    private void pickReciter() {
        List<String> all = new ArrayList<>();
        for (String[] r : RECITERS) all.add(r[ar ? 1 : 2]);
        list(ar ? "القارئ" : "Reciter", all, reciter, i -> {
            boolean was = playing;
            stopSound();
            reciter = i;
            Prefs.put(this, "mushaf_reciter", String.valueOf(i));
            closeMenu();
            if (was) play(chosen);
        });
    }

    private String reciterName() { return RECITERS[reciter][ar ? 1 : 2]; }

    private void play(int key) {
        times = 0;
        basmala = Mushaf.basmala(key);
        chosen = key;
        lit = true;
        show(key);
        if (explaining) meaning.show(key, heading(key));
        // a whole surah's recording has its own basmala
        if (wholeSurah(key)) basmala = false;
        sound(basmala ? 1001 : key);
    }

    /** turns the page when the recitation has moved past what is on screen */
    private void show(int key) {
        int page = view(mushaf.pageOf(key));
        if (page != right) {
            int by = page > right ? 1 : -1;
            right = page;
            book.turnTo(right, by);
        }
        book.follow(false);
    }

    private void sound(int key) {
        if (wholeSurah(key)) { stream(key / 1000); return; }
        release();
        playing = true;
        paused = false;
        awake();
        refreshBar();
        final MediaPlayer p = new MediaPlayer();
        player = p;
        p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        final String edition = RECITERS[reciter][0];
        final int rate = Integer.parseInt(RECITERS[reciter][3]), number = mushaf.through(key);
        final Context app = getApplicationContext();
        p.setOnPreparedListener(x -> {
            if (player != p) return;
            ready = true;
            if (!paused) { p.start(); pace(this, p); }
            // the next ayah is fetched while this one is heard, so it follows without a wait
            if (number < 6236) fetch(app, edition, rate, number + 1, null);
            queue(p);
        });
        p.setOnCompletionListener(x -> { if (player == p) ended(); });
        p.setOnErrorListener((x, a, b) -> {
            if (player == p) silent();
            return true;
        });
        fetch(app, edition, rate, number, file -> {
            if (player != p) return;
            try {
                if (file == null) throw new IOException();
                p.setDataSource(file.getPath());
                p.prepareAsync();
            } catch (IOException | RuntimeException e) {
                silent();
            }
        });
    }

    private String flow() { return Prefs.get(this, "recite_flow", "gapless"); }

    static void pace(Context c, MediaPlayer p) {
        float speed;
        try { speed = Float.parseFloat(Prefs.get(c, "recite_speed", "1")); } catch (NumberFormatException e) { speed = 1; }
        try {
            if (speed != p.getPlaybackParams().getSpeed()) p.setPlaybackParams(p.getPlaybackParams().setSpeed(speed));
        } catch (RuntimeException unsupported) { }
    }

    /** readies what will be heard after this ayah within its surah: the same ayah again, or the one after */
    private void queue(MediaPlayer now) {
        if (!flow().equals("gapless")) return;
        final int key;
        if (basmala || times + 1 < repeat) key = chosen;
        else if ((until == 0 || chosen < until) && chosen % 1000 < mushaf.surahAyat[chosen / 1000]) key = chosen + 1;
        else return;
        final String edition = RECITERS[reciter][0];
        fetch(getApplicationContext(), edition, Integer.parseInt(RECITERS[reciter][3]), mushaf.through(key), file -> {
            if (player != now || file == null || next != null) return;
            MediaPlayer p = new MediaPlayer();
            next = p;
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            p.setOnPreparedListener(x -> {
                if (next != p || player != now) return;
                try { now.setNextMediaPlayer(p); nextReady = true; } catch (RuntimeException tooLate) { }
            });
            p.setOnErrorListener((x, a, b) -> {
                if (next == p) { next = null; nextReady = false; p.release(); }
                else if (player == p) silent();
                return true;
            });
            try { p.setDataSource(file.getPath()); p.prepareAsync(); }
            catch (IOException | RuntimeException e) { next = null; p.release(); }
        });
    }

    /** what was waiting no longer follows: the number of turns changed */
    private void requeue() {
        if (next != null) {
            try { player.setNextMediaPlayer(null); } catch (RuntimeException ignored) { }
            next.release();
            next = null;
            nextReady = false;
        }
        if (player != null && ready && starts == null) queue(player);
    }

    /** the waiting sound has started by itself: it becomes the one playing, and the page follows it */
    private void follow() {
        MediaPlayer p = next;
        next = null;
        nextReady = false;
        player.release();
        player = p;
        p.setOnCompletionListener(x -> { if (player == p) ended(); });
        if (basmala) basmala = false;
        else if (times + 1 < repeat) times++;
        else {
            heard();
            times = 0;
            chosen++;
            lit = true;
            show(chosen);
            if (explaining) meaning.show(chosen, heading(chosen));
        }
        if (paused) p.pause(); else pace(this, p);
        refreshBar();
        final int number = mushaf.through(chosen);
        if (number < 6236) fetch(getApplicationContext(), RECITERS[reciter][0], Integer.parseInt(RECITERS[reciter][3]), number + 1, null);
        queue(p);
    }

    private boolean wholeSurah(int key) { return flow().equals("surah") && SurahStream.has(RECITERS[reciter][0]); }

    /** the surah as one recording: the pages follow its clock. Moving within the surah only seeks */
    private void stream(int surah) {
        final String edition = RECITERS[reciter][0];
        basmala = false;
        if (starts != null && streamed == surah && edition.equals(streamedBy) && player != null && ready) {
            paused = false;
            seek(chosen % 1000);
            player.start();
            pace(this, player);
            refreshBar();
            return;
        }
        release();
        playing = true;
        paused = false;
        awake();
        refreshBar();
        final MediaPlayer p = new MediaPlayer();
        player = p;
        p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        final Context app = getApplicationContext();
        final int ayat = mushaf.surahAyat[surah];
        p.setOnPreparedListener(x -> {
            if (player != p) return;
            ready = true;
            seek(chosen % 1000);
            if (!paused) { p.start(); pace(this, p); }
            handler.post(clock);
        });
        // the end of the recording is the end of the surah's last ayah
        p.setOnCompletionListener(x -> { if (player == p) { chosen = surah * 1000 + ayat; ended(); } });
        p.setOnErrorListener((x, a, b) -> {
            if (player == p) silent();
            return true;
        });
        fetcher.execute(() -> {
            int[] got = null;
            try { got = SurahStream.starts(app, edition, surah, ayat); } catch (IOException | RuntimeException ignored) { }
            final int[] times = got;
            handler.post(() -> {
                if (player != p) return;
                try {
                    if (times == null) throw new IOException();
                    starts = times;
                    streamed = surah;
                    streamedBy = edition;
                    p.setDataSource(SurahStream.url(edition, surah));
                    p.prepareAsync();
                } catch (IOException | RuntimeException e) {
                    silent();
                }
            });
        });
    }

    /** to an ayah's beginning; the first one keeps the basmala before it */
    private void seek(int ayah) {
        player.seekTo(ayah <= 1 ? 0 : starts[ayah - 1], MediaPlayer.SEEK_CLOSEST);
    }

    private final Runnable clock = new Runnable() {
        @Override public void run() {
            if (player == null || starts == null) return;
            if (ready && !paused) {
                int ayah = chosen % 1000, at = player.getCurrentPosition() + 120;
                if (ayah < starts.length && at >= starts[ayah]) passed();
            }
            if (player != null && starts != null) handler.postDelayed(this, 80);
        }
    };

    /** the recording has run into the next ayah */
    private void passed() {
        if (++times < repeat) { seek(chosen % 1000); return; }
        heard();
        if (until != 0 && chosen >= until) { until = 0; stopSound(); openTafsir(); return; }
        times = 0;
        chosen++;
        lit = true;
        show(chosen);
        if (explaining) meaning.show(chosen, heading(chosen));
        refreshBar();
    }

    /** gets one ayah's sound onto the television, then hands it over on the main thread (null if it couldn't) */
    private void fetch(Context app, String edition, int rate, int number, java.util.function.Consumer<java.io.File> then) {
        if (fetcher.isShutdown()) return;
        fetcher.execute(() -> {
            java.io.File got = null;
            try { got = Recitations.get(app, edition, rate, number); } catch (IOException | RuntimeException ignored) { }
            final java.io.File file = got;
            if (then != null) handler.post(() -> then.accept(file));
        });
    }

    private void silent() {
        stopSound();
        say(ar ? "تعذّر تشغيل التلاوة، تأكد من الإنترنت" : "Couldn't play. Check the internet connection");
    }

    private void ended() {
        if (next != null && nextReady) { follow(); return; }
        if (starts != null) {
            // a whole surah has finished; its last ayah may still have turns left
            if (++times < repeat) { seek(chosen % 1000); player.start(); handler.removeCallbacks(clock); handler.post(clock); return; }
            release();
            times = repeat;
        } else if (basmala) {
            basmala = false;
            sound(chosen);
            return;
        }
        if (player != null && ++times < repeat) {
            player.seekTo(0);
            player.start();
            return;
        }
        heard();
        int s = chosen / 1000, a = chosen % 1000;
        // a session's passage is done: the tafsir follows
        if (until != 0 && chosen >= until) { until = 0; stopSound(); openTafsir(); return; }
        if (a < mushaf.surahAyat[s]) play(chosen + 1);
        else if (s < 114) play((s + 1) * 1000 + 1);
        else stopSound();
    }

    private void release() {
        ready = false;
        nextReady = false;
        starts = null;
        handler.removeCallbacks(clock);
        if (next != null) {
            next.release();
            next = null;
        }
        if (player != null) {
            player.release();
            player = null;
        }
    }

    private void stopSound() {
        release();
        playing = false;
        paused = false;
        awake();
        refreshBar();
    }

    // ---------- the menu ----------

    /** the same words as one long sheet, from the ayah the reader is on */
    private void openReader(String start) {
        stopSound();
        startActivityForResult(new android.content.Intent(this, MushafReader.class).putExtra("ayah", chosen).putExtra("start", start), 1);
    }

    @Override protected void onActivityResult(int request, int result, android.content.Intent data) {
        super.onActivityResult(request, result, data);
        if (mushaf == null || request != 1) return;
        choice = number("mushaf_theme3", MushafThemeEngine.CLASSIC, MushafThemeEngine.AUTO, MushafThemeEngine.ALL.length - 1);
        wear(MushafThemeEngine.resolve(this, choice));
        redraw();   // the lettering may be the other one now
        if (index != null) {   // it left from the index: the book opens where the sheet was
            int key = data == null ? chosen : data.getIntExtra("ayah", chosen);
            enter(key, mushaf.pageOf(key), data != null, 0);
        } else if (data != null) goTo(data.getIntExtra("ayah", chosen), mushaf.pageOf(data.getIntExtra("ayah", chosen)));
    }

    private void closeMenu() {
        menu.setVisibility(View.GONE);
        menu.removeAllViews();
        book.requestFocus();
    }

    /** a panel of the app's own glass over the book: neutral glass with white focus */
    private void readerGlass(GlassCard g) {
        g.photo=false;
        g.tintColor=SettingsLook.GLASS;
    }
    private GlassCard glass(float radius) {
        GlassCard g = new GlassCard(this, radius);
        // The floating menu overlays the page, so sample the scenery behind the book.
        readerGlass(g);
        g.source=scenery.photo();
        g.photo=true;
        g.even=true;
        if(!GlassCard.blurOn(this))g.tintColor=0xEA1A1C24;
        g.setOrientation(LinearLayout.VERTICAL);
        g.setLayoutDirection(L.dir(this));
        return g;
    }

    /** a panel at the side with a list of rows; the row at 'focus' is ready under the thumb */
    private void list(String title, List<String> rows, int focus, java.util.function.IntConsumer pick) {
        menu.removeAllViews();
        menu.setVisibility(View.VISIBLE);
        menu.setBackgroundColor(0x49080D10);
        GlassCard panel = glass(px(36));
        panel.setPadding(px(28), px(34), px(28), px(20));
        TextView head = new TextView(this);
        head.setText(title);
        head.setTypeface(Fonts.bold(this));
        head.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (34 * u) * Fonts.k);
        head.setTextColor(0xFFFFFFFF);
        head.setGravity(Gravity.CENTER);
        panel.addView(head, new LinearLayout.LayoutParams(-1, -2));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(10), px(10), px(10), px(10));
        scroll.addView(col);
        View first = null;
        for (int i = 0; i < rows.size(); i++) {
            final int at = i;
            final TextView row = new TextView(this);
            row.setText(rows.get(i));
            row.setTypeface(Fonts.medium(this));
            row.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (28 * u) * Fonts.k);
            row.setTextColor(0xFFFFFFFF);
            row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            row.setPadding(px(28), 0, px(28), 0);
            row.setSingleLine(true);
            row.setFocusable(true);
            row.setClickable(true);
            // the panel is the one layer of glass: a row is only its words until the remote is on it, then solid white
            row.setOnFocusChangeListener((v, f) -> {
                row.setBackground(f ? SettingsLook.pill(true, px(33)) : null);
                row.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            });
            row.setOnClickListener(v -> pick.accept(at));
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, px(66));
            rl.topMargin = px(10);
            col.addView(row, rl);
            if (i == focus) first = row;
        }
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 0, 1f);
        sl.topMargin = px(10);
        panel.addView(scroll, sl);
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(px(640), -1, ar ? Gravity.LEFT : Gravity.RIGHT);
        pl.setMargins(px(36), px(36), px(36), px(36));
        menu.addView(panel, pl);
        final View f = first;
        if (f != null) f.post(f::requestFocus);
    }

    private String d(String s) { return L.digits(this, s); }

    /** who made what the Mushaf shows and plays; each of them asks to be named */
    private void credits() {
        menu.removeAllViews();
        menu.setVisibility(View.VISIBLE);
        menu.setBackgroundColor(0x62080D10);
        GlassCard sheet = glass(px(48));
        sheet.setPadding(px(60), px(36), px(60), px(40));
        sheet.setFocusable(true);
        TextView head = barLine(Fonts.bold(this), 36, 0xFFFFFFFF);
        head.setText(ar ? "المصادر والحقوق" : "Sources and rights");
        sheet.addView(head, new LinearLayout.LayoutParams(-1, -2));
        String[][] all = {
                {ar ? "المصحف الاحترافي" : "The professional look", ar ? "خط حفص، مجمع الملك فهد · أسماء السور: Tarteel (CC BY 4.0) · الأسطر كطبعة ١٤٤١هـ · تلاوة السورة كاملة وتوقيتها: mp3quran.net" : "Hafs font, King Fahd Complex · surah names: Tarteel (CC BY 4.0) · lines of the 1441H print · whole-surah sound and timing: mp3quran.net"},
                {ar ? "خط المصحف العادي" : "Simple look's font", "Digital Khatt · © 2020–2024 Amine Anane, © 2024 Tarteel Inc.\nSIL Open Font License 1.1"},
                {ar ? "النص وتقسيم الصفحات" : "Text and page layout", (ar ? "مصحف المدينة، ٦٠٤ صفحات · من " : "The Madinah Mushaf, 604 pages · from ") + "Quranic Universal Library (qul.tarteel.ai)"},
                {ar ? "التلاوة" : "Recitation", "AlQuran Cloud (alquran.cloud) · " + (ar ? "للاستخدام الشخصي والتعليمي" : "for personal and educational use")},
                {ar ? "التفسير الميسر" : "Al-Muyassar tafsir", Tafsir.PUBLISHERS[0] + " · QuranEnc.com"},
                {ar ? "المختصر في التفسير" : "Al-Mukhtasar tafsir", Tafsir.PUBLISHERS[1] + " · QuranEnc.com"},
                {ar ? "معاني الكلمات" : "Word meanings", Tafsir.PUBLISHERS[Tafsir.WORDS] + " · QuranEnc.com"},
        };
        for (String[] one : all) {
            TextView name = barLine(Fonts.bold(this), 24, 0xFFFFFFFF), who = barLine(Fonts.medium(this), 20, 0xC8FFFFFF);
            name.setText(one[0]);
            who.setText(one[1]);
            who.setMaxLines(3);
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
            nl.topMargin = px(24);
            sheet.addView(name, nl);
            sheet.addView(who, new LinearLayout.LayoutParams(-1, -2));
        }
        menu.addView(sheet, new FrameLayout.LayoutParams(px(980), -2, Gravity.CENTER));
        sheet.post(sheet::requestFocus);
    }

    private void openMenu() {
        List<String> rows = new ArrayList<>();
        final List<Runnable> does = new ArrayList<>();
        rows.add(ar ? "قراءة بنزول تلقائي" : "Read with automatic scrolling");
        does.add(() -> { closeMenu(); openReader(null); });
        rows.add(ar ? "تفسير الآية" : "Tafsir of the ayah");
        does.add(() -> { closeMenu(); openTafsir(); });
        rows.add(ar ? "معاني الكلمات" : "Word meanings");
        does.add(() -> { closeMenu(); openWords(); });
        rows.add(ar ? "كمّل على الموبايل" : "Continue on the phone");
        does.add(() -> { closeMenu(); startActivity(new android.content.Intent(this, BridgeActivity.class).putExtra("what", "mushaf").putExtra("at", lit ? mushaf.pageOf(chosen) : right).putExtra("ayah", lit ? chosen : 0)); });
        rows.add(ar ? "الفهرس" : "Index");
        does.add(() -> { closeMenu(); openIndex(false); });
        rows.add((ar ? "القارئ: " : "Reciter: ") + reciterName());
        does.add(this::pickReciter);
        rows.add(d((ar ? "تكرار كل آية: " : "Repeat each ayah: ") + repeat));
        does.add(() -> {
            List<String> all = ar ? java.util.Arrays.asList("مرة واحدة", "٣ مرات", "٥ مرات", "١٠ مرات") : java.util.Arrays.asList("Once", "3 times", "5 times", "10 times");
            int at = 0;
            for (int i = 0; i < REPEATS.length; i++) if (REPEATS[i] == repeat) at = i;
            list(ar ? "التكرار للحفظ" : "Repeat", all, at, i -> { repeat = REPEATS[i]; times = 0; requeue(); closeMenu(); });
        });
        rows.add(removes() ? (ar ? "شيل العلامة" : "Remove the bookmark") : ar ? "ضع علامة هنا" : "Put the bookmark here");
        does.add(() -> { closeMenu(); bookmark(); });
        final int mark = number("mushaf_mark", 0, 1001, 114006);
        if (mark != 0) {
            rows.add(d((ar ? "اذهب إلى العلامة: " : "Go to bookmark: ") + mushaf.names[mark / 1000] + " " + mark % 1000));
            does.add(() -> { closeMenu(); goTo(mark, mushaf.pageOf(mark)); });
        }
        final List<String> themes = new ArrayList<>();
        for (MushafThemeEngine.Theme t : MushafThemeEngine.ALL) themes.add(ar ? t.ar : t.en);
        themes.add(ar ? "تلقائي: كلاسيك نهاراً وليلي ليلاً" : "Automatic: classic by day, midnight after sunset");
        MushafThemeEngine.Theme now = MushafThemeEngine.ALL[theme];
        rows.add((ar ? "الشكل: " : "Theme: ") + (choice == MushafThemeEngine.AUTO ? (ar ? "تلقائي" : "Automatic") : ar ? now.ar : now.en));
        does.add(() -> list(ar ? "شكل المصحف" : "Theme", themes, choice == MushafThemeEngine.AUTO ? themes.size() - 1 : choice, i -> {
            choice = i == themes.size() - 1 ? MushafThemeEngine.AUTO : i;
            Prefs.put(this, "mushaf_theme3", String.valueOf(choice));
            wear(MushafThemeEngine.resolve(this, choice));
            closeMenu();
        }));
        rows.add((ar ? "العرض: " : "View: ") + (single ? (ar ? "صفحة مكبّرة" : "One page, large") : (ar ? "صفحتين" : "Two pages")));
        does.add(() -> list(ar ? "طريقة العرض" : "View", java.util.Arrays.asList(ar ? new String[] {"صفحتين كمصحف مفتوح", "صفحة واحدة مكبّرة"} : new String[] {"Two pages", "One page, large"}),
                single ? 1 : 0, i -> { closeMenu(); setSingle(i == 1); }));
        if (!single) {
            rows.add((ar ? "حركة التقليب: " : "Page turn: ") + (flat ? (ar ? "بسيطة" : "Simple") : (ar ? "ورقة منحنية" : "Bending leaf")));
            does.add(() -> list(ar ? "حركة التقليب" : "Page turn", java.util.Arrays.asList(ar ? new String[] {"ورقة منحنية", "بسيطة (أخف على الجهاز)"} : new String[] {"Bending leaf", "Simple (lighter)"}),
                    flat ? 1 : 0, i -> {
                        flat = i == 1;
                        Prefs.put(this, "mushaf_turn", flat ? "flat" : "curl");
                        closeMenu();
                    }));
        }
        rows.add(d((ar ? "إيقاف التلاوة بعد: " : "Stop reciting after: ") + (sleep == 0 ? (ar ? "بلا مؤقت" : "Never") : sleep + (ar ? " دقيقة" : " min"))));
        does.add(() -> {
            List<String> all = ar ? java.util.Arrays.asList("بلا مؤقت", "١٥ دقيقة", "٣٠ دقيقة", "ساعة") : java.util.Arrays.asList("Never", "15 minutes", "30 minutes", "1 hour");
            int at = 0;
            for (int i = 0; i < SLEEPS.length; i++) if (SLEEPS[i] == sleep) at = i;
            list(ar ? "مؤقت النوم" : "Sleep timer", all, at, i -> {
                sleep = SLEEPS[i];
                handler.removeCallbacks(sleepNow);
                if (sleep > 0) handler.postDelayed(sleepNow, sleep * 60_000L);
                closeMenu();
            });
        });
        rows.add((ar ? "نوع المصحف: " : "Look: ") + (MushafFine.simple(this) ? (ar ? "العادي" : "Simple") : ar ? "الاحترافي" : "Professional"));
        does.add(() -> { closeMenu(); openChooser(false); });
        rows.add(ar ? "المصادر والحقوق" : "Sources and rights");
        does.add(this::credits);
        list(ar ? "المصحف الشريف" : "The Mushaf", rows, 0, i -> does.get(i).run());
    }

    // ---------- the book ----------

    private final class Book extends View {
        /** how much larger the single page is drawn */
        private static final float LARGE = 1.62f;
        private static final int TOP = (1080 - Mushaf.H) / 2;
        /** the open book is drawn a little smaller than the screen, to leave room for its curve */
        private static final float FIT = 0.97f, PW = Mushaf.W * FIT, PH = Mushaf.H * FIT, PT = (1080 - PH) / 2;
        /** the resting page is a mesh of this many columns; the turning leaf of STRIPS by BANDS */
        private static final int COLS = 96, STRIPS = 24, BANDS = 10;
        /** how far the eye is from the page, for the leaf's perspective */
        private static final float EYE = 5200;

        final Map<Integer, Mushaf.Page> pages = new HashMap<>();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG), dim = new Paint(), soft = new Paint();
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();
        /** the two resting pages' shapes, left then right: worked out once */
        private final float[][] rest = new float[2][(COLS + 1) * 4];
        /** the leaves lying under each open page: a picture of the side of the stack and one of its foot, left then right */
        private final Bitmap[] flank = new Bitmap[2], foot = new Bitmap[2];
        private final int[] stacked = {-1, -1};
        /** how far apart two leaves show at the side, the most leaves one side can show, and the strip under the pages */
        private static final float LEAF = 2.7f, FOOT_TOP = PT + PH - 24, FOOT_HEIGHT = 1080 - FOOT_TOP;
        private static final int LEAVES = 18;
        /** the pages' upper and lower edges, traced smoothly: a picture bent over a mesh is left with steps along them */
        private final android.graphics.Path[] lips = new android.graphics.Path[2];
        private final float[] rim = new float[BANDS * 4];
        private final Matrix stretch = new Matrix();
        private final android.graphics.Shader fade = new android.graphics.LinearGradient(0, 0, 1, 0, 0xFF000000, 0, android.graphics.Shader.TileMode.CLAMP);
        private final RectF box = new RectF();
        private ValueAnimator turn;
        private float t;
        private int from, to, way;
        private float scroll, wanted, scrollBefore;   // the large page's place, in grid units
        private boolean drawing;

        Book(Context c) {
            super(c);
            from = to = right;
            for (int side = 0; side < 2; side++) {
                boolean onRight = side == 1;
                float x0 = onRight ? 960 : 960 - PW;
                for (int j = 0; j <= COLS; j++) {
                    float x = PW * j / COLS, s = onRight ? x : PW - x;
                    rest[side][j * 2] = (x0 + x) * u;
                    rest[side][j * 2 + 1] = (PT + bow(s)) * u;
                    rest[side][(COLS + 1 + j) * 2] = (x0 + x) * u;
                    rest[side][(COLS + 1 + j) * 2 + 1] = (PT + PH + bow(s)) * u;
                }
                android.graphics.Path lip = new android.graphics.Path();
                for (int edge = 0; edge < 2; edge++)
                    for (int j = 0; j <= COLS; j++) {
                        int at = (edge * (COLS + 1) + j) * 2;
                        if (j == 0) lip.moveTo(rest[side][at], rest[side][at + 1]); else lip.lineTo(rest[side][at], rest[side][at + 1]);
                    }
                lips[side] = lip;
            }
        }

        /**
         * The shape of an open book: how far down a page lies at 's' from the spine. It dives into the binding, rises to a
         * soft crest a little way out, then settles flat toward the outer edge.
         */
        private float bow(float s) {
            return 19f * (float) Math.exp(-s / 42f) - 11f * (s / 140f) * (float) Math.exp(1 - s / 140f);
        }

        private int grey(int v) {
            v = Math.max(0, Math.min(255, v));
            return 0xFF000000 | v << 16 | v << 8 | v;
        }

        boolean turning() { return turn != null; }

        private final Bitmap[] blank = new Bitmap[2];
        private android.animation.Animator opening;
        private boolean arriving;
        private int target;
        /** two openings of the book, short of the page asked for, that show on the leaves going past */
        private final int[] passing = new int[2];

        /** during the way in, a page not set yet: its leaf goes by as bare paper rather than make the movement wait */
        private boolean waiting(int n) { return arriving && !pages.containsKey(n); }

        boolean arriving() { return arriving; }

        @Override public boolean hasOverlappingRendering() { return false; }

        private Bitmap picture(int n) {
            if (n > 0 && !waiting(n)) return page(n).picture;
            int side = n % 2 != 0 ? 1 : 0;
            if (blank[side] == null) blank[side] = bare(side == 1, theme, scale());
            return blank[side];
        }

        /** a leaf of bare paper in its frame */
        private Bitmap bare(boolean onRight, int look, float k) {
            Bitmap leaf = Bitmap.createBitmap(Math.round(Mushaf.W * k), Math.round(Mushaf.H * k), Bitmap.Config.ARGB_8888);
            Canvas b = new Canvas(leaf);
            b.scale(k, k);
            OrnamentRenderer.paper(b, MushafThemeEngine.ALL[look], Mushaf.W, Mushaf.H, onRight, k);
            OrnamentRenderer.frame(b, MushafThemeEngine.ALL[look], Mushaf.W, Mushaf.H);
            return leaf;
        }

        private Bitmap bound(int look) {
            Bitmap face = Bitmap.createBitmap(Math.round((PW + 14) * u), Math.round((PH + 28) * u), Bitmap.Config.ARGB_8888);
            Canvas b = new Canvas(face);
            b.scale(u, u);
            OrnamentRenderer.cover(b, MushafThemeEngine.ALL[look], PW + 14, PH + 28, mushaf.khatt);
            return face;
        }

        /** the cover and bare leaves belong to one theme */
        void forget() {
            board = null;
            blank[0] = blank[1] = null;
        }

        /** while the index is being read: the cover and the bare leaves are made ahead, so choosing starts at once */
        void prepare() {
            if (single || drawer.isShutdown()) return;
            final int look = theme;
            final float k = scale();
            drawer.execute(() -> {
                final Bitmap face = bound(look), left = bare(false, look, k), right_ = bare(true, look, k);
                face.prepareToDraw();
                left.prepareToDraw();
                right_.prepareToDraw();
                handler.post(() -> {
                    if (look != theme) return;
                    if (board == null) board = face;
                    if (blank[0] == null) blank[0] = left;
                    if (blank[1] == null) blank[1] = right_;
                });
            });
        }

        /** how many times longer an animation must be asked to last on a television that has them sped up */
        private float slow() {
            float speed = android.provider.Settings.Global.getFloat(getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            return speed > 0 ? 1 / Math.max(0.25f, speed) : 1;
        }

        /**
         * The way in from the index: the book comes down shut and settles, its cover swings open, a few leaves riffle
         * past, quick then slowing, and it stops on the page that was asked for. The leaves going past are real pages of
         * the Mushaf, set exactly as when read, but only two openings of them, so the last surah opens as fast as the
         * first.
         */
        void arrive(int page) {
            // pages already set stay if the way in wants them; the rest go
            pages.keySet().removeIf(n -> n != page && n != page + 1);
            if (turn != null) turn.cancel();
            from = to = page;
            target = page;
            if (single) {
                shut = 0;
                follow(true);
                invalidate();
                tidy();
                setAlpha(0f);
                animate().alpha(1f).setDuration(Math.round(300 * slow())).start();
                backing();
                say(keys());
                return;
            }
            arriving = true;
            // the pages just before the one asked for; at the very start of the book, those just after
            passing[0] = page >= 5 ? page - 4 : page + 4;
            passing[1] = page >= 5 ? page - 2 : page + 2;
            from = to = passing[0];
            // every page is set off the main thread while the book is still coming down, so the press is answered at once
            final int look = theme;
            final float at = scale();
            for (int n : new int[] {passing[0] + 1, passing[0], page, page + 1, passing[1] + 1, passing[1]}) {
                if (n > Mushaf.PAGES || pages.containsKey(n)) continue;
                drawer.execute(() -> {
                    final Mushaf.Page p = mushaf.draw(n, look, at);
                    p.picture.prepareToDraw();
                    handler.post(() -> {
                        if (!arriving || look != theme || pages.containsKey(n)) return;
                        pages.put(n, p);
                        invalidate();
                    });
                });
            }
            shut = 1;
            // behind the book only a solid dark: the photo waits until the book is open
            scenery.setVisibility(View.INVISIBLE);
            dusk.animate().cancel();
            dusk.setAlpha(1f);
            dusk.setVisibility(View.VISIBLE);
            // the blank leaves are made now too, so no frame of the movement has to wait for them
            picture(-1);
            picture(0);
            setAlpha(0f);
            setPivotX(960 * u);
            setPivotY(540 * u);
            setScaleX(1.12f);
            setScaleY(1.12f);
            invalidate();
            ValueAnimator down = ValueAnimator.ofFloat(0f, 1f);
            down.setDuration(Math.round(500 * slow()));
            down.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
            down.addUpdateListener(a -> {
                float v = (float) a.getAnimatedValue();
                setAlpha(Math.min(1f, v * 1.4f));
                setScaleX(1.12f - 0.12f * v);
                setScaleY(1.12f - 0.12f * v);
            });
            down.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) {
                    if (opening != a) return;
                    opening = null;
                    swing(0f, 600, 60, () -> { if (arriving) riffle(0); });
                }
            });
            opening = down;
            down.start();
        }

        private void riffle(final int i) {
            // a weaker television turns fewer leaves
            final int[] ms = flat ? new int[] {220, 180, 340} : new int[] {210, 140, 110, 130, 200, 380};
            final boolean last = i == ms.length - 1;
            from = passing[i % 2];
            to = last ? target : passing[(i + 1) % 2];
            way = 1;
            t = 0;
            turn = ValueAnimator.ofFloat(0f, 1f);
            turn.setDuration(Math.round(ms[i] * slow()));
            turn.setInterpolator(last ? new android.view.animation.DecelerateInterpolator(1.5f) : new android.view.animation.LinearInterpolator());
            turn.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); invalidate(); });
            turn.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) {
                    if (turn != a || !arriving) return;
                    turn = null;
                    if (last) settle();
                    else riffle(i + 1);
                }
            });
            turn.start();
        }

        /** the book open and still on the page asked for: at the end of the way in, or at once when a key skips it */
        void settle() {
            if (!arriving) return;
            arriving = false;
            android.animation.Animator a = opening;
            opening = null;
            if (a != null) a.cancel();
            ValueAnimator l = lid, k = turn;
            lid = null;
            turn = null;
            if (l != null) {
                l.removeAllListeners();
                l.cancel();
            }
            if (k != null) {
                k.removeAllListeners();
                k.cancel();
            }
            shut = 0;
            from = to = target;
            setAlpha(1f);
            setScaleX(1f);
            setScaleY(1f);
            scenery.setVisibility(View.VISIBLE);
            dusk.animate().alpha(0f).setDuration(Math.round(260 * slow())).withEndAction(() -> { if (!arriving) dusk.setVisibility(View.GONE); }).start();
            blank[0] = blank[1] = null;
            backing();
            invalidate();
            tidy();
            say(keys());
        }

        private float scale() { return single ? u * LARGE : u * FIT; }

        Mushaf.Page page(int n) {
            Mushaf.Page p = pages.get(n);
            if (p == null) {
                p = mushaf.draw(n, theme, scale());
                pages.put(n, p);
            }
            return p;
        }

        /** brings the chosen ayah to where the eye is, on the large page */
        void follow(boolean atOnce) {
            if (single && lit) {
                for (Mushaf.Spot s : page(right).spots) {
                    if (s.key != chosen) continue;
                    float middle = TOP + (s.box.top + s.box.bottom) / 2 * LARGE;
                    wanted = Math.max(0, Math.min(Mushaf.H * LARGE + 2 * TOP - 1080, middle - 470));
                    break;
                }
            } else if (single) wanted = 0;
            if (atOnce) scroll = wanted;
            invalidate();
        }

        /** shows the pages starting at 'target'; way 1 turns forward, -1 back, 0 just shows them */
        void turnTo(int target, int direction) {
            if (turn != null) turn.cancel();
            from = to;
            to = target;
            way = direction;
            scrollBefore = scroll;
            if (single) scroll = wanted = 0;
            if (way == 0 || from == to) {
                from = to;
                invalidate();
                tidy();
                return;
            }
            // the pages are drawn before the leaf moves, never during
            page(to);
            if (!single) page(to + 1);
            turn = ValueAnimator.ofFloat(0f, 1f);
            // the leaf takes its own time even on a television that has its animations sped up
            float speed = android.provider.Settings.Global.getFloat(getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            long real = single ? 380 : flat ? 480 : 820;
            turn.setDuration(speed > 0 ? Math.round(real / Math.max(0.25f, speed)) : real);
            turn.setInterpolator(new android.view.animation.PathInterpolator(0.36f, 0.04f, 0.22f, 1f));
            turn.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); invalidate(); });
            turn.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) {
                    turn = null;
                    from = to;
                    invalidate();
                    tidy();
                }
            });
            turn.start();
        }

        /** keeps only the pages on screen and their neighbours */
        void tidy() {
            if (arriving) return;
            if (single) pages.keySet().removeIf(n -> n < to - 1 || n > to + 1);
            else pages.keySet().removeIf(n -> n < to - 2 || n > to + 3);
            ahead();
        }

        /** draws the neighbouring pages off the main thread, one at a time, so a turn never waits for them */
        private void ahead() {
            if (drawing || drawer.isShutdown()) return;
            for (int n : single ? new int[] {to + 1, to - 1} : new int[] {to + 2, to + 3, to - 2, to - 1}) {
                if (n < 1 || n > Mushaf.PAGES || pages.containsKey(n)) continue;
                drawing = true;
                final int look = theme;
                final float at = scale();
                drawer.execute(() -> {
                    final Mushaf.Page p = mushaf.draw(n, look, at);
                    p.picture.prepareToDraw();
                    handler.post(() -> {
                        drawing = false;
                        if (look == theme && at == scale() && !pages.containsKey(n)) pages.put(n, p);
                        if (turn == null) tidy();
                    });
                });
                return;
            }
        }

        /** a page with its top left corner at x, y in screen pixels, and the light behind the chosen ayah */
        private void sheet(Canvas c, int n, float x, float y) {
            if (n < 1 || n > Mushaf.PAGES) return;
            Mushaf.Page p = page(n);
            c.drawBitmap(p.picture, x, y, paint);
            float k = (Mushaf.H * LARGE + 10) / 1040;
            if (n == markPage || n == gonePage) ribbon(c, n % 2 == 1, x / u + (n % 2 == 1 ? 0 : Mushaf.W * LARGE), y / u - 13 * k, k, n);
            if (!lit) return;
            readyMark();
            float s = scale();
            for (Mushaf.Spot spot : p.spots) {
                if (spot.key != chosen && (glow == 0 || spot.key != glow * 1000)) continue;
                box.set(x + spot.box.left * s, y + spot.box.top * s, x + spot.box.right * s, y + spot.box.bottom * s);
                c.drawRoundRect(box, 10 * s, 10 * s, mark);
            }
        }

        private ValueAnimator threading;
        private int gonePage, newPage;
        private float moved = 1f;
        private static final int LINKS = 32;
        private final float[] silkMesh = new float[(LINKS + 1) * 4];

        boolean shows(int page) { return page > 0 && (page == to || !single && page == to + 1); }

        /** the ribbon is drawn back up out of one page and let down into another; either may be none (0) */
        void moveRibbon(int out, int in) {
            if (threading != null) threading.cancel();
            gonePage = out;
            newPage = in;
            float speed = android.provider.Settings.Global.getFloat(getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            if (speed <= 0) {   // animations switched off on this television: it is simply there, or gone
                gonePage = newPage = 0;
                moved = 1f;
                invalidate();
                return;
            }
            moved = 0f;
            threading = ValueAnimator.ofFloat(0f, 1f);
            // like the leaf, it takes its own time even where animations are sped up
            threading.setDuration(Math.round((in == 0 ? 700 : 1100) * ribbonStretch / Math.max(0.25f, speed)));
            threading.setInterpolator(new android.view.animation.LinearInterpolator());
            threading.addUpdateListener(a -> { moved = (float) a.getAnimatedValue(); invalidate(); });
            threading.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) {
                    threading = null;
                    gonePage = newPage = 0;
                    moved = 1f;
                    invalidate();
                }
            });
            threading.start();
            invalidate();
        }

        private static float eased(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

        private Bitmap silk;
        private final RectF laid = new RectF();

        /**
         * The silk bookmark, a picture of one: sewn in under the headband at the top of the binding, it lies down the fold,
         * comes out onto the page and hangs a little past its foot. spine is the binding's middle; on the left-hand page
         * the picture is mirrored.
         */
        private void ribbon(Canvas c, boolean onRight, float spine, float top, float k, int n) {
            if (silk == null) {
                try (java.io.InputStream in = getAssets().open("ribbon.png")) {
                    silk = android.graphics.BitmapFactory.decodeStream(in);
                } catch (IOException e) { return; }
                if (silk == null) return;
            }
            c.save();
            if (!onRight) c.scale(-1, 1, spine * u, 0);
            laid.set((spine - 24 * k) * u, top * u, (spine - 24 * k + silk.getWidth() * k) * u, (top + silk.getHeight() * k) * u);
            boolean leaving = n == gonePage, arrivingNow = n == newPage;
            if (!leaving && !arrivingNow) c.drawBitmap(silk, null, laid, paint);
            else {
                // how much of it has come out from under the headband, and how far the loose end still swings
                float out = leaving ? 1 - eased(moved) : eased(moved / 0.8f);
                float swing = leaving ? 9 * (float) Math.sin(Math.PI * moved) : 15 * (float) Math.sin(3 * Math.PI * moved) * (1 - moved);
                for (int j = 0; j <= LINKS; j++) {
                    float depth = Math.max(0, (float) j / LINKS - (1 - out));   // the tail leads: the end of the ribbon goes first
                    float dx = swing * k * u * depth * (float) Math.sin(Math.PI * (depth * 1.6f + 0.2f));
                    float y = laid.top + depth * laid.height();
                    silkMesh[j * 4] = laid.left + dx;
                    silkMesh[j * 4 + 2] = laid.right + dx;
                    silkMesh[j * 4 + 1] = silkMesh[j * 4 + 3] = y;
                }
                c.drawBitmapMesh(silk, 1, LINKS, silkMesh, 0, null, 0, paint);
            }
            c.restore();
        }

        // the book: the right page from the spine outward to the right, the left one to the left
        private void leaf(Canvas c, int n, boolean onRight) {
            if (n > Mushaf.PAGES) return;
            int side = onRight ? 1 : 0;
            if (n < 1 || waiting(n)) {
                c.drawBitmapMesh(picture(n), COLS, 1, rest[side], 0, null, 0, paint);
                smooth(c, side);
                return;
            }
            Mushaf.Page p = page(n);
            c.drawBitmapMesh(p.picture, COLS, 1, rest[side], 0, null, 0, paint);
            smooth(c, side);
            if (n == markPage || n == gonePage) ribbon(c, onRight, 960, PT + 7, 1f, n);
            if (!lit) return;
            readyMark();
            mark.setPathEffect(round);
            float x0 = onRight ? 960 : 960 - PW;
            for (Mushaf.Spot spot : p.spots) {
                if (spot.key != chosen && (glow == 0 || spot.key != glow * 1000)) continue;
                // the light follows the curve of the paper under it
                float left = spot.box.left * FIT, wide = spot.box.width() * FIT;
                int steps = 2 + (int) (wide / 24);
                path.rewind();
                for (int i = 0; i <= steps; i++) {
                    float x = left + wide * i / steps, y = PT + spot.box.top * FIT + bow(onRight ? x : PW - x);
                    if (i == 0) path.moveTo((x0 + x) * u, y * u); else path.lineTo((x0 + x) * u, y * u);
                }
                for (int i = steps; i >= 0; i--) {
                    float x = left + wide * i / steps, y = PT + spot.box.bottom * FIT + bow(onRight ? x : PW - x);
                    path.lineTo((x0 + x) * u, y * u);
                }
                path.close();
                c.drawPath(path, mark);
            }
            mark.setPathEffect(null);
        }

        private final android.graphics.PathEffect round = new android.graphics.CornerPathEffect(10 * getResources().getDisplayMetrics().widthPixels / 1920f);
        private final android.graphics.PorterDuffXfermode multiply = new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.MULTIPLY);

        private void readyMark() {
            MushafThemeEngine.Theme look = MushafThemeEngine.ALL[theme];
            // on light paper the colour is multiplied in, so the ink under it stays as dark as ever
            mark.setXfermode(look.light ? multiply : null);
            mark.setColor(look.highlight);
        }

        /** a fine soft line along a page's upper and lower edges, which rounds off the steps */
        private void smooth(Canvas c, int side) {
            MushafThemeEngine.Theme look = MushafThemeEngine.ALL[theme];
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeJoin(Paint.Join.ROUND);
            line.setStrokeWidth(2.2f * u);
            line.setColor(look.light ? 0x66E6D9B8 : 0x66000000 | (look.paper & 0xFFFFFF));
            c.drawPath(lips[side], line);
            line.setStrokeWidth(1.1f * u);
            line.setColor(look.light ? 0xB0CDBB8E : 0x80000000 | (look.gold & 0xFFFFFF));
            c.drawPath(lips[side], line);
        }

        /** how many leaves show on a side: the right-hand one holds what has been read, so they pass across as you go */
        private int leaves(int side, int page) {
            float read = Math.max(0, Math.min(1, (float) page / Mushaf.PAGES));
            return 2 + Math.round((LEAVES - 2) * (side == 1 ? read : 1 - read));
        }

        private android.graphics.Shader leather, brass;
        private int leatherOf = -1;
        private final android.graphics.Path corner = new android.graphics.Path();

        private static int mix(int a, int b, float k) {
            int r = (int) (((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
            int g = (int) (((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
            int l = (int) ((a & 255) * (1 - k) + (b & 255) * k);
            return 0xFF000000 | r << 16 | g << 8 | l;
        }

        /**
         * The binding showing around the pages, made as a Mushaf is bound: two leather boards with their thickness
         * showing underneath, the rounded back standing out between them with its striped headbands, a gilt rule, and a
         * gilt guard on each corner. On each side a board reaches just past that side's leaves.
         */
        private void binding(Canvas c, float left, float right_, float topTo, float bottomFrom) {
            MushafThemeEngine.Theme look = MushafThemeEngine.ALL[theme];
            if (leatherOf != theme) {
                leatherOf = theme;
                leather = new android.graphics.LinearGradient(0, 0, 0, 1080 * u,
                        new int[] {mix(look.cover, 0xFFFFFFFF, 0.16f), look.cover, look.cover, mix(look.cover, 0xFF000000, 0.28f)},
                        new float[] {0f, 0.08f, 0.9f, 1f}, android.graphics.Shader.TileMode.CLAMP);
                brass = new android.graphics.LinearGradient(0, 0, 46 * u, 46 * u,
                        new int[] {mix(look.gold, 0xFFFFFFFF, 0.55f), look.gold, mix(look.gold, 0xFF000000, 0.3f), mix(look.gold, 0xFFFFFFFF, 0.25f)},
                        null, android.graphics.Shader.TileMode.MIRROR);
            }
            float thickL = single ? 3 : leaves(0, arriving ? target : to) * LEAF;
            float thickR = single ? 3 : leaves(1, arriving ? target : to) * LEAF;
            float l = (left - thickL - 26) * u, r = (right_ + thickR + 26) * u;
            float top = (single ? 0 : 3) * u, bottom = (single ? 1080 : 1072) * u;
            c.save();
            c.clipOutRect((left + 2) * u, topTo * u, (right_ - 2) * u, bottomFrom * u);   // the pages hide this part
            line.setStyle(Paint.Style.FILL);
            // a soft shadow, deeper below, so the book rests on something
            for (int i = 5; i >= 1; i--) {
                line.setColor(0x16000000);
                box.set(l - i * 3 * u, top + i * u, r + i * 3 * u, bottom + (4 + i * 2) * u);
                c.drawRoundRect(box, (24 + i * 3) * u, (24 + i * 3) * u, line);
            }
            // the thickness of the boards
            line.setColor(mix(look.cover, 0xFF000000, 0.55f));
            box.set(l, top + 8 * u, r, bottom + 7 * u);
            c.drawRoundRect(box, 22 * u, 22 * u, line);
            line.setColor(0xFFFFFFFF);
            line.setShader(leather);
            box.set(l, top, r, bottom);
            c.drawRoundRect(box, 22 * u, 22 * u, line);
            if (!single) {
                // the back of the book, standing a little proud of the boards
                box.set((960 - 46) * u, top - 5 * u, (960 + 46) * u, bottom + 8 * u);
                c.drawRoundRect(box, 24 * u, 24 * u, line);
            }
            line.setShader(null);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(2 * u);
            line.setColor(0x38FFFFFF);   // light on the turned edge of the board
            box.set(l + u, top + u, r - u, bottom - u);
            c.drawRoundRect(box, 21 * u, 21 * u, line);
            line.setStrokeWidth(Math.max(1f, 1.6f * u));
            line.setColor(0xC0000000 | (look.gold & 0xFFFFFF));
            box.inset(8 * u, 8 * u);
            c.drawRoundRect(box, 13 * u, 13 * u, line);
            line.setStrokeWidth(Math.max(1f, u));
            line.setColor(0x60000000 | (look.gold & 0xFFFFFF));
            box.inset(4 * u, 4 * u);
            c.drawRoundRect(box, 9 * u, 9 * u, line);
            line.setStyle(Paint.Style.FILL);
            if (!single) {
                // the creases where each board hinges on the back
                for (int side = -1; side <= 1; side += 2) {
                    float x = (960 + side * 48) * u;
                    line.setColor(0x66000000);
                    c.drawRect(x - 1.5f * u, top, x + 1.5f * u, bottom, line);
                    line.setColor(0x30FFFFFF);
                    c.drawRect(x + 1.5f * u, top, x + 3 * u, bottom, line);
                }
                // headbands: the little striped cord at the head and the tail of the back
                for (float y : new float[] {PT - 7, PT + PH + 17}) {
                    for (int i = 0; i < 10; i++) {
                        line.setColor(i % 2 == 0 ? 0xFF8E2F2F : 0xFFE8D6A4);
                        box.set((960 - 35 + i * 7) * u, y * u, (960 - 29 + i * 7) * u, (y + 9) * u);
                        c.drawRoundRect(box, 3 * u, 3 * u, line);
                    }
                }
                // a gilt guard on each corner
                for (int i = 0; i < 4; i++) {
                    c.save();
                    c.translate(i % 2 == 0 ? l : r, i < 2 ? top : bottom);
                    c.scale(i % 2 == 0 ? 1 : -1, i < 2 ? 1 : -1);
                    corner.rewind();
                    corner.moveTo(0, 22 * u);
                    corner.quadTo(0, 0, 22 * u, 0);
                    corner.lineTo(68 * u, 0);
                    corner.quadTo(34 * u, 10 * u, 25 * u, 25 * u);
                    corner.quadTo(10 * u, 34 * u, 0, 68 * u);
                    corner.close();
                    line.setColor(0xFFFFFFFF);
                    line.setShader(brass);
                    c.drawPath(corner, line);
                    line.setShader(null);
                    line.setColor(mix(look.gold, 0xFF000000, 0.35f));
                    c.drawCircle(15 * u, 15 * u, 3.2f * u, line);
                    c.restore();
                }
            }
            c.restore();
            paint.setColor(0xFF000000);
        }

        /**
         * The leaves under the open pages, each one showing a little past the one above it, along the side and the foot,
         * following the curve of the page. Their pictures are made again only when the count on a side changes.
         */
        private void thickness(Canvas c, int page) {
            for (int side = 0; side < 2; side++) {
                int n = leaves(side, page), key = n * 100 + theme;
                float out = side == 1 ? 1 : -1;
                float wide = LEAVES * LEAF + 12;
                float flankX = side == 1 ? 960 + PW - 4 : 960 - PW + 4 - wide;
                float footX = side == 1 ? 960 : 960 - PW - wide + 4;
                if (stacked[side] != key) {
                    stacked[side] = key;
                    if (flank[side] == null) {
                        flank[side] = Bitmap.createBitmap(Math.round(wide * u), Math.round(1080 * u), Bitmap.Config.ARGB_8888);
                        foot[side] = Bitmap.createBitmap(Math.round((PW + wide - 4) * u), Math.round(FOOT_HEIGHT * u), Bitmap.Config.ARGB_8888);
                    }
                    flank[side].eraseColor(0);
                    foot[side].eraseColor(0);
                    Canvas a = new Canvas(flank[side]);
                    a.translate(-flankX * u, 0);
                    pile(a, out, n);
                    Canvas b = new Canvas(foot[side]);
                    b.translate(-footX * u, -FOOT_TOP * u);
                    pile(b, out, n);
                }
                c.drawBitmap(foot[side], footX * u, FOOT_TOP * u, paint);
                c.drawBitmap(flank[side], flankX * u, 0, paint);
            }
        }

        /** n leaves, the lowest first, on the side that 'out' points to */
        private void pile(Canvas c, float out, int n) {
            MushafThemeEngine.Theme look = MushafThemeEngine.ALL[theme];
            int plain = 0xFF000000 | ((look.paper & 0xFEFEFE) >> 1) + 0x101010;
            for (int i = n; i >= 1; i--) {
                float more = i * LEAF, down = 2 + i * 0.75f, in = i * 0.35f;
                path.rewind();
                for (int j = 0; j <= COLS; j++) {
                    float s = PW * j / COLS, x = 960 + out * s * (PW + more) / PW, y = PT + bow(s) + in + 1;
                    if (j == 0) path.moveTo(x * u, y * u); else path.lineTo(x * u, y * u);
                }
                for (int j = COLS; j >= 0; j--) {
                    float s = PW * j / COLS, x = 960 + out * s * (PW + more) / PW, y = PT + PH + bow(s) + down;
                    path.lineTo(x * u, y * u);
                }
                path.close();
                line.setStyle(Paint.Style.FILL);
                // leaves are never quite alike, and the deeper ones sit in more shade
                int tone = (i % 2 == 0 ? 0 : 9) + (i % 5 == 0 ? 7 : 0) + i;
                line.setColor(look.light ? 0xFF000000 | (246 - tone) << 16 | (238 - tone) << 8 | (216 - tone * 4 / 3) : plain);
                c.drawPath(path, line);
                line.setStyle(Paint.Style.STROKE);
                line.setStrokeWidth(Math.max(1f, 0.9f * u));
                line.setColor(look.light ? 0x8A8A7040 : 0x50000000 | (look.gold & 0xFFFFFF));
                c.drawPath(path, line);
            }
            path.rewind();
        }

        /** the fold down the middle */
        private void spine(Canvas c) {
            paint.setColor(MushafThemeEngine.ALL[theme].light ? 0x59000000 : 0x90000000);
            c.drawRect(959.2f * u, (PT + bow(0)) * u, 960.8f * u, (PT + PH + bow(0) + 9) * u, paint);
            paint.setColor(0xFF000000);
        }

        /** a soft band of shadow from x0, fading out by x1: one gradient, stretched to fit, so a turn makes nothing new */
        private void shadow(Canvas c, float x0, float x1, int strength) {
            if (Math.abs(x1 - x0) < 1 || strength <= 0) return;
            stretch.setScale(x1 - x0, 1);
            stretch.postTranslate(x0, 0);
            fade.setLocalMatrix(stretch);
            soft.setShader(fade);
            soft.setAlpha(Math.min(255, strength));
            c.drawRect(Math.min(x0, x1), (PT + 4) * u, Math.max(x0, x1), (PT + PH - 2) * u, soft);
        }

        /** how shut the book is: 1 closed under its cover, 0 open */
        private float shut = single ? 0 : 1;
        private ValueAnimator lid;
        private Bitmap board;
        private final float[] boardMesh = new float[13 * 9 * 2];
        private final int[] boardShade = new int[13 * 9];

        boolean covering() { return lid != null; }

        /** the screen column just inside the binding's left (-1) or right (1) side */
        int edge(int way) {
            float half = single ? Mushaf.W * LARGE / 2 - 8 : 0;   // the open book stops short of the screen's top and foot
            return Math.round((960 + way * half) * u);
        }

        private void swing(float to, long ms, long wait, Runnable then) {
            float speed = android.provider.Settings.Global.getFloat(getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            float k = speed > 0 ? 1 / Math.max(0.25f, speed) : 1;
            lid = ValueAnimator.ofFloat(shut, to);
            lid.setDuration(Math.round(ms * k));
            lid.setStartDelay(Math.round(wait * k));
            lid.setInterpolator(new android.view.animation.PathInterpolator(0.42f, 0.02f, 0.3f, 1f));
            lid.addUpdateListener(a -> { shut = (float) a.getAnimatedValue(); invalidate(); });
            scenery.hidden(0, 0);
            lid.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) {
                    lid = null;
                    backing();
                    invalidate();
                    if (then != null) then.run();
                }
            });
            lid.start();
        }

        /** closes the cover over the pages, then does what comes next */
        void shut(Runnable then) {
            if (single) {
                then.run();
                return;
            }
            if (turn != null) turn.cancel();
            stopSound();
            hint.setAlpha(0f);
            swing(1f, 620, 0, then);
        }

        /**
         * The cover: a stiff board that swings about the binding without ever bending. An Arabic book's cover opens from
         * the left toward the right; its inner face lands as the right-hand page.
         */
        private void cover(Canvas c) {
            float t = 1 - shut;
            if (board == null) board = bound(theme);
            c.save();
            // closed, the book rests in the middle of the screen; opening, its binding comes to the middle
            c.translate((PW / 2) * shut * u, 0);
            MushafThemeEngine.Theme look = MushafThemeEngine.ALL[theme];
            paint.setColor(look.cover);
            c.drawRect((960 - PW - 18) * u, 0, 960 * u, 1080 * u, paint);
            paint.setColor(0xFF000000);
            leaf(c, to + 1, false);
            double a = Math.PI * t;
            boolean outside = t < 0.5f;
            Bitmap face = outside ? board : picture(to);
            float wide = PW + 14 * shut, tall = PH + 28 * shut;
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            if (!outside) shadow(c, (960 - wide * cos) * u, (960 - wide * cos + 90 * sin) * u, (int) (130 * sin));
            else shadow(c, (960 - wide * cos) * u, (960 - wide * cos - 90 * sin) * u, (int) (130 * sin));
            int k = 0, light = 255 - (int) (80 * sin);
            for (int row = 0; row <= 8; row++) {
                float y = 540 - tall / 2 + tall * row / 8;
                for (int col = 0; col <= 12; col++, k++) {
                    // distance from the binding of this column of the picture
                    float s = wide * (outside ? 12 - col : col) / 12;
                    float near = EYE / (EYE - s * sin);
                    boardMesh[k * 2] = (960 - s * cos * near) * u;
                    boardMesh[k * 2 + 1] = (540 + (y - 540) * near) * u;
                    boardShade[k] = grey(light);
                }
            }
            c.drawBitmapMesh(face, 12, 8, boardMesh, 0, boardShade, 0, paint);
            c.restore();
        }

        @Override protected void onDraw(Canvas c) {
            if (single) {
                large(c);
                return;
            }
            if (shut > 0.001f) {
                cover(c);
                return;
            }
            binding(c, 960 - PW, 960 + PW, PT + 22, PT + PH - 14);
            thickness(c, arriving ? target : to);
            if (turn == null) {
                leaf(c, to, true);
                leaf(c, to + 1, false);
                spine(c);
                return;
            }
            // forward: the left page lifts and comes down on the right. Back: the other way round
            boolean forward = way > 0;
            leaf(c, forward ? from : to, true);
            leaf(c, forward ? to + 1 : from + 1, false);
            spine(c);
            int side = forward ? -1 : 1;                           // the side the leaf starts on
            int front = forward ? from + 1 : from, back = forward ? to : to + 1;
            if (flat) stiff(c, front, back, side);
            else bending(c, front, back, side);
        }

        /** one enlarged page; a turn slides the next one in from the side an Arabic book would bring it */
        private void large(Canvas c) {
            float wide = Mushaf.W * LARGE, x = (1920 - wide) / 2;
            if (Math.abs(wanted - scroll) > 0.5f) {
                scroll += (wanted - scroll) * 0.22f;
                postInvalidateOnAnimation();
            } else scroll = wanted;
            binding(c, x, x + wide, TOP, 1080 - TOP);
            if (turn == null) {
                sheet(c, to, x * u, (TOP - scroll) * u);
                return;
            }
            float step = wide + 40, dir = way > 0 ? 1 : -1;
            sheet(c, from, (x + dir * step * t) * u, (TOP - scrollBefore) * u);
            sheet(c, to, (x - dir * step * (1 - t)) * u, (TOP - scroll) * u);
        }

        private final float[][] xs = new float[BANDS + 1][STRIPS + 1], zs = new float[BANDS + 1][STRIPS + 1], angle = new float[BANDS + 1][STRIPS];
        /** in each row, how many strips from the spine are already past upright */
        private final int[] over = new int[BANDS + 1];
        private final float[] mesh = new float[(STRIPS + 1) * (BANDS + 1) * 2];
        private final int[] shade = new int[(STRIPS + 1) * (BANDS + 1)];

        /**
         * The leaf as paper bends when a hand takes it by the lower corner: cut into narrow strips from the spine outward,
         * each leaning a little less than the one before, and the lower rows a little ahead of the upper ones. It starts
         * and ends in exactly the shape of the resting page. The pages are the same pictures as ever; nothing is set again
         * while it moves.
         */
        private void bending(Canvas c, int front, int back, int side) {
            float strip = PW / STRIPS, air = (float) Math.sin(Math.PI * t);
            boolean anyOver = false, anyUnder = false;
            for (int r = 0; r <= BANDS; r++) {
                float down = (float) r / BANDS;
                float when = Math.max(0, Math.min(1, t + 0.13f * air * (down * down - 0.4f)));
                double lift = Math.PI * when, bend = 1.25 * Math.sin(Math.PI * when);
                over[r] = 0;
                for (int i = 0; i < STRIPS; i++) {
                    double along = (i + 0.5) / STRIPS;
                    double a = Math.max(0, Math.min(Math.PI, lift - bend * Math.pow(along, 1.3)));
                    angle[r][i] = (float) a;
                    if (a >= Math.PI / 2) over[r] = i + 1;
                    xs[r][i + 1] = xs[r][i] + strip * (float) Math.cos(a);
                    zs[r][i + 1] = zs[r][i] + strip * (float) Math.sin(a);
                }
                anyOver |= over[r] > 0;
                anyUnder |= over[r] < STRIPS;
            }
            // the shadow past the leaf's free edge, on whichever page it hangs over, leaning as the edge leans
            int middle = BANDS / 2;
            float edge = 960 + side * xs[middle][STRIPS], out = Math.signum(edge - 960);
            float reach = Math.min(170 * air, PW - Math.abs(edge - 960));
            c.save();
            c.translate(0, 540 * u);
            c.skew(side * (xs[BANDS][STRIPS] - xs[0][STRIPS]) / PH, 0);
            c.translate(0, -540 * u);
            shadow(c, edge * u, (edge + out * reach) * u, (int) (140 * air));
            c.restore();
            // the part near the spine lies lowest, so it goes down first
            if (anyOver) part(c, picture(back), side, -side, true, air);
            if (anyUnder) part(c, picture(front), side, side, false, air);
            // the light caught along the paper's free edge, as short straight lines: far cheaper than a path
            float lastX = 0, lastY = 0;
            for (int r = 0; r <= BANDS; r++) {
                float near = EYE / (EYE - zs[r][STRIPS]);
                float y = PT + PH * r / BANDS + bow(PW) * (1 - air);
                float px = (960 + side * xs[r][STRIPS] * near) * u, py = (540 + (y - 540) * near) * u;
                if (r > 0) {
                    int k = (r - 1) * 4;
                    rim[k] = lastX; rim[k + 1] = lastY; rim[k + 2] = px; rim[k + 3] = py;
                }
                lastX = px;
                lastY = py;
            }
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(Math.max(1.5f, 2.2f * u));
            line.setColor(MushafThemeEngine.ALL[theme].light ? 0xB3FFFDF4 : 0x59E8D9AE);
            if (air > 0.03f) c.drawLines(rim, line);
        }

        /**
         * One side of the leaf as a single mesh, so no seam can show. The mesh spans the whole picture; in each row the
         * columns that belong to the other side are folded away to nothing. 'on' is where this side's page lies when
         * flat, which decides which way its picture reads.
         */
        private void part(Canvas c, Bitmap picture, int side, int on, boolean turned, float air) {
            int k = 0;
            for (int r = 0; r <= BANDS; r++) {
                float y = PT + PH * r / BANDS;
                for (int col = 0; col <= STRIPS; col++, k++) {
                    int i = on > 0 ? col : STRIPS - col;
                    i = turned ? Math.min(over[r], i) : Math.max(over[r], i);
                    float s = PW * i / STRIPS, near = EYE / (EYE - zs[r][i]);
                    mesh[k * 2] = (960 + side * xs[r][i] * near) * u;
                    mesh[k * 2 + 1] = (540 + (y + bow(s) * (1 - air) - 540) * near) * u;
                    float lean = (angle[r][Math.max(0, i - 1)] + angle[r][Math.min(STRIPS - 1, i)]) / 2;
                    // darkest standing upright; the side coming down is in its own shade a little longer
                    double dark = (turned ? 78 : 56) * Math.pow(Math.sin(lean), 1.4);
                    shade[k] = grey(255 - (int) dark);
                }
            }
            c.drawBitmapMesh(picture, STRIPS, BANDS, mesh, 0, shade, 0, paint);
        }

        /** the light turn: the leaf closes to the spine and opens on the other side, with no bending and no perspective */
        private void stiff(Canvas c, int front, int back, int side) {
            boolean firstHalf = t < 0.5f;
            boolean onRight = (side > 0) == firstHalf;
            double a = Math.PI * (firstHalf ? t : 1f - t);
            float wide = (float) Math.cos(a), spine = 960 * u;
            float way_ = onRight ? 1 : -1, edge = spine + way_ * PW * u * wide;
            float reach = Math.min(150 * u * (float) Math.sin(a), PW * u - Math.abs(edge - spine));
            shadow(c, edge, edge + way_ * reach, (int) (115 * Math.sin(a)));
            if (wide < 0.005f) return;
            c.save();
            c.scale(wide, 1, spine, 0);
            leaf(c, firstHalf ? front : back, onRight);
            dim.setColor((int) (70 * Math.sin(a)) << 24);
            c.drawRect(onRight ? spine : spine - PW * u, (PT + 4) * u, onRight ? spine + PW * u : spine, (PT + PH - 6) * u, dim);
            c.restore();
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            tidy();
        }
    }
}
