package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;
import android.util.TypedValue;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The Mushaf as one long sheet that moves up by itself: letters of any size, lines broken to fit them, and one surah
 * following another. The words, the fonts and the colours are the Mushaf's own; it opens at the ayah in the intent's
 * "ayah" and hands back the one the reader reached. It moves at a chosen speed, or with a reciter.
 */
public class MushafReader extends Activity {
    /** letter sizes on the 1920 grid; how far the sheet moves in a second, on the same grid, with letters of 92 */
    private static final int[] SIZES = {60, 74, 92, 112, 136, 164}, SPEEDS = {6, 10, 14, 19, 25, 32, 40, 50, 64};
    private static final float SIDE = 116, HEAD = 102, FOOT = 1054, TRIM = 1.35f, TOP = HEAD + 38, END = FOOT - 38, PITCH = 1.9f, BAND = 128, GAP = .26f;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService loader = Executors.newSingleThreadExecutor(), fetcher = Executors.newSingleThreadExecutor();
    private Mushaf mushaf;
    private boolean ar, plain, running, aloud, moved, held;   // aloud: it runs with the recitation, not at its own speed
    private float u;
    private int size, speed, theme;
    private Sheet sheet;
    private FrameLayout root;
    private GlassCard bar, note;
    private TextView play, listen, sizeWord, speedWord, faceWord, hint;
    private MushafIndex index;
    private final Runnable hideHint = () -> note.animate().alpha(0f).setDuration(250).start();
    private final Runnable rest = () -> getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        ar = L.ar(this);
        plain = MushafFine.simple(this);
        try {
            mushaf = new Mushaf(this);
            MushafFine.load(this);
        } catch (IOException | RuntimeException e) {
            finish();
            return;
        }
        size = Prefs.number(this, "reader_size", 2, 0, SIZES.length - 1);
        speed = Prefs.number(this, "reader_speed", 3, 0, SPEEDS.length - 1);
        theme = MushafThemeEngine.resolve(this, Prefs.number(this, "mushaf_theme3", MushafThemeEngine.CLASSIC, MushafThemeEngine.AUTO, MushafThemeEngine.ALL.length - 1));

        root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        sheet = new Sheet(this);
        root.addView(sheet, new FrameLayout.LayoutParams(-1, -1));

        bar = glass(48);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(px(20), px(14), px(20), px(14));
        play = button(t("ابدأ", "Start"), this::toggle);
        listen = button(t("استماع", "Listen"), this::listen);
        gap();
        button(t("أبطأ", "Slower"), () -> speed(-1));
        speedWord = word();
        button(t("أسرع", "Faster"), () -> speed(1));
        gap();
        button(t("أصغر", "Smaller"), () -> size(-1));
        sizeWord = word();
        button(t("أكبر", "Larger"), () -> size(1));
        gap();
        faceWord = button("", this::nextFace);
        button(t("الألوان", "Colours"), this::nextTheme);
        button(t("الفهرس", "Index"), this::openIndex);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bl.bottomMargin = px(76);
        root.addView(bar, bl);

        hint = text(Fonts.medium(this), 24);
        note = glass(34);
        note.setPadding(px(36), px(12), px(36), px(14));
        note.addView(hint);
        note.setAlpha(0f);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hl.bottomMargin = px(76);
        root.addView(note, hl);

        words();
        paint();
        getWindow().setBackgroundDrawable(null);
        setContentView(root);
        int key = state != null ? state.getInt("ayah") : getIntent().getIntExtra("ayah", 1001);
        sheet.open(key);
        play.requestFocus();
        awake();
        String start = state == null ? getIntent().getStringExtra("start") : null;
        if ("run".equals(start)) toggle();
        else if ("listen".equals(start)) listen();
    }

    @Override protected void onResume() {
        super.onResume();
        if (sheet != null) live = this;
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (sheet != null) out.putInt("ayah", sheet.ayah());
    }

    @Override protected void onPause() {
        live = null;
        if (sheet != null) {
            stop();
            save();
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        loader.shutdownNow();
        fetcher.shutdownNow();
        super.onDestroy();
    }

    /** the place is the Mushaf's own, so the book opens where the sheet was left */
    private void save() {
        if (!moved) return;
        Prefs.put(this, "mushaf_ayah", String.valueOf(sheet.ayah()));
        Prefs.put(this, "mushaf_page", String.valueOf(mushaf.pageOf(sheet.ayah())));
    }

    @Override public void finish() {
        if (moved) setResult(RESULT_OK, new Intent().putExtra("ayah", sheet.ayah()));
        super.finish();
    }

    // ---------- the controls ----------

    private int px(float v) { return Math.round(v * u); }

    private String t(String arabic, String english) { return ar ? arabic : english; }

    /** Sidra's glass, clear over the page itself: what is behind it is the text, blurred */
    private GlassCard glass(float radius) {
        final GlassCard g = new GlassCard(this, px(radius));
        g.photo = false;
        g.setLayoutDirection(L.dir(this));
        g.setBackground(new Behind(px(radius)));
        g.lift(true);   // no drawn edge: a soft shadow alone parts it from the page
        g.setElevation(8 * u);
        g.setTranslationZ(0);
        g.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { seen = 0; g.post(this::see); });
        return g;
    }

    private long seen;

    /** what lies behind the glass now; while the sheet moves, ten times a second is enough for a blur */
    private void see() {
        long now = android.os.SystemClock.uptimeMillis();
        if (sheet.ticking && now - seen < 100) return;
        seen = now;
        for (GlassCard g : new GlassCard[] {bar, note}) {
            if (g.getVisibility() != View.VISIBLE || g.getAlpha() == 0 || g.getWidth() == 0 || g.getHeight() == 0) continue;
            Bitmap b = Bitmap.createBitmap(Math.max(1, g.getWidth() / 4), Math.max(1, g.getHeight() / 4), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.scale(.25f, .25f);
            c.translate(-g.getLeft(), -g.getTop());
            sheet.draw(c);
            ((Behind) g.getBackground()).set(Backdrop.blur(b));
        }
    }

    private static final class Behind extends android.graphics.drawable.Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final float radius;
        private Bitmap page;

        Behind(float radius) { this.radius = radius; }

        void set(Bitmap b) {
            page = b;
            p.setShader(new android.graphics.BitmapShader(b, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP));
            invalidateSelf();
        }

        @Override public void draw(Canvas c) {
            if (page == null) return;
            android.graphics.Rect r = getBounds();
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.setScale(r.width() / (float) page.getWidth(), r.height() / (float) page.getHeight());
            p.getShader().setLocalMatrix(m);
            c.drawRoundRect(new RectF(r), radius, radius, p);
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private TextView text(Typeface face, float size) {
        TextView v = new TextView(this);
        v.setTypeface(face);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u * Fonts.k);
        v.setTextColor(0xFFFFFFFF);
        v.setGravity(Gravity.CENTER);
        v.setSingleLine(true);
        return v;
    }

    private TextView button(String label, Runnable does) {
        final TextView b = text(Fonts.bold(this), 25);
        b.setText(label);
        b.setPadding(px(26), 0, px(26), px(4));
        b.setFocusable(true);
        b.setClickable(true);
        b.setOnFocusChangeListener((v, f) -> {
            paint(b, f);
        });
        b.setOnClickListener(v -> does.run());
        bar.addView(b, new LinearLayout.LayoutParams(-2, px(68)));
        return b;
    }

    /** what the two buttons on its sides change */
    private TextView word() {
        TextView w = text(Fonts.medium(this), 23);
        bar.addView(w, new LinearLayout.LayoutParams(px(124), -2));
        return w;
    }

    private void gap() {
        View line = new View(this);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Math.max(1, px(1.5f)), px(40));
        l.setMargins(px(12), 0, px(12), 0);
        bar.addView(line, l);
    }

    /** white words on a dark page, the page's own dark ones on a light page; the focus as in the Mushaf's index */
    private void paint(TextView b, boolean focus) {
        MushafThemeEngine.Theme t = MushafThemeEngine.ALL[theme];
        android.graphics.drawable.GradientDrawable pill = SettingsLook.pill(true, px(34));
        if (t.light) pill.setColor(t.cover);
        b.setBackground(focus ? pill : null);
        b.setTextColor(focus ? (t.light ? 0xFFF6ECD2 : SettingsLook.INK) : t.light ? t.ink : 0xFFFFFFFF);
    }

    private void paint() {
        MushafThemeEngine.Theme t = MushafThemeEngine.ALL[theme];
        for (int i = 0; i < bar.getChildCount(); i++) {
            View v = bar.getChildAt(i);
            if (v instanceof TextView) paint((TextView) v, v.isFocused());
            else v.setBackgroundColor(t.gold & 0xFFFFFF | 0x80000000);
        }
        paint(hint, false);
        boolean clear = GlassCard.blurOn(this);
        for (GlassCard g : new GlassCard[] {bar, note}) {
            // a shade lighter than the page, and closed enough that only a hint of the text comes through under the words
            g.tintColor = mix(t.paper, 0xFFFFFF, t.light ? .75f : .16f) | (clear ? 0xCC000000 : 0xF5000000);
            g.invalidate();
        }
    }

    private static int mix(int a, int b, float k) {
        int out = 0;
        for (int at = 0; at <= 16; at += 8) out |= Math.round((a >> at & 255) * (1 - k) + (b >> at & 255) * k) << at;
        return out;
    }

    private void words() {
        speedWord.setText(L.digits(this, t("السرعة ", "Speed ") + (speed + 1)));
        sizeWord.setText(L.digits(this, t("الحجم ", "Size ") + (size + 1)));
        faceWord.setText(plain ? t("الخط: العادي", "Lettering: Simple") : t("الخط: الاحترافي", "Lettering: Professional"));
    }

    private void say(String s) {
        hint.setText(L.digits(this, s));
        note.animate().cancel();
        note.setTranslationY(bar.getVisibility() == View.VISIBLE ? -px(118) : 0);   // above the buttons, not over them
        note.setAlpha(1f);
        handler.removeCallbacks(hideHint);
        handler.postDelayed(hideHint, 3500);
    }

    private void speed(int by) {
        speed = Math.max(0, Math.min(SPEEDS.length - 1, speed + by));
        Prefs.put(this, "reader_speed", String.valueOf(speed));
        words();
        if (running && !aloud) say(speedWord.getText().toString());
    }

    private void size(int by) {
        int to = Math.max(0, Math.min(SIZES.length - 1, size + by));
        if (to == size) return;
        int word = sheet.word();   // asked while the lines still stand at the old size
        size = to;
        Prefs.put(this, "reader_size", String.valueOf(size));
        words();
        sheet.resize(word);
    }

    /** the Mushaf's theme, so the book wears it too */
    private void nextTheme() {
        theme = (theme + 1) % MushafThemeEngine.ALL.length;
        Prefs.put(this, "mushaf_theme3", String.valueOf(theme));
        paint();
        sheet.recolour();
    }

    /** the Mushaf's other lettering, on the same words */
    private void nextFace() {
        int word = sheet.word();
        plain = !plain;
        Prefs.put(this, "mushaf_style", plain ? "plain" : "fine");
        words();
        sheet.reface(word);
    }

    private void toggle() {
        if (running) stop();
        else if (sheet.ended()) say(t("هذا آخر المصحف", "This is the end of the Mushaf"));
        else {
            running = true;
            bar.setVisibility(View.GONE);
            say(t("◄ أسرع    ► أبطأ    ▲▼ تحريك    OK إيقاف", "► Faster    ◄ Slower    ▲▼ Move    OK Stop"));
            sheet.wake();
        }
        awake();
    }

    private void stop() {
        if (!running) return;
        TextView back = aloud ? listen : play;
        hush();
        running = aloud = false;
        handler.removeCallbacks(hideHint);
        note.animate().cancel();
        note.setAlpha(0f);
        bar.setVisibility(View.VISIBLE);
        back.requestFocus();
        sheet.invalidate();
        awake();
    }

    // ---------- with a reciter ----------

    private MediaPlayer voice, ahead;   // the sound heard, and the one after it, waiting so that no gap is heard
    private boolean opening;            // the basmala before a surah's first ayah
    private volatile int turn;          // sounds asked for before this turn are no longer wanted

    /** recites from the ayah in sight, the sheet moving along; the Mushaf's own reciter */
    private void listen() {
        if (running) stop();
        running = aloud = moved = true;
        bar.setVisibility(View.GONE);
        QuranPlayer.stop(this);   // never two recitations at once
        recite(sheet.ayah());
        say(reciter()[ar ? 1 : 2] + t("    ◄ التالية    ► السابقة    OK إيقاف", "    ► Next    ◄ Previous    OK Stop"));
        awake();
    }

    private String[] reciter() { return MushafActivity.RECITERS[Prefs.number(this, "mushaf_reciter", 0, 0, MushafActivity.RECITERS.length - 1)]; }

    private void recite(int key) {
        hush();
        sheet.spoken = key;
        opening = Mushaf.basmala(key);
        sheet.wake();
        sound(opening ? 1001 : key, this::begin);
    }

    private int after(int key) { return key % 1000 < mushaf.surahAyat[key / 1000] ? key + 1 : key / 1000 < 114 ? (key / 1000 + 1) * 1000 + 1 : 0; }

    private int before(int key) { return key % 1000 > 1 ? key - 1 : key > 1001 ? (key / 1000 - 1) * 1000 + mushaf.surahAyat[key / 1000 - 1] : 0; }

    /** gets one ayah's sound ready, then hands it over on the main thread (null if it couldn't) */
    private void sound(int key, java.util.function.Consumer<MediaPlayer> then) {
        final int mine = turn;
        final String[] who = reciter();
        fetcher.execute(() -> {
            if (mine != turn) return;
            MediaPlayer p = new MediaPlayer();
            try {
                p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
                p.setDataSource(Recitations.get(getApplicationContext(), who[0], Integer.parseInt(who[3]), mushaf.through(key)).getPath());
                p.prepare();
            } catch (IOException | RuntimeException e) {
                p.release();
                p = null;
            }
            final MediaPlayer got = p;
            handler.post(() -> {
                if (mine == turn) then.accept(got);
                else if (got != null) got.release();
            });
        });
    }

    private void begin(MediaPlayer p) {
        if (p == null) {
            stop();
            say(t("تعذّر تشغيل التلاوة، تأكد من الإنترنت", "Couldn't play. Check the internet connection"));
            return;
        }
        voice = p;
        p.setOnCompletionListener(x -> { if (voice == p) next(); });
        p.setOnErrorListener((x, a, b) -> {
            if (voice == p) begin(null);
            return true;
        });
        if (!p.isPlaying()) p.start();
        MushafActivity.pace(this, p);
        int key = opening ? sheet.spoken : after(sheet.spoken);
        if (key != 0) sound(!opening && Mushaf.basmala(key) ? 1001 : key, q -> {
            ahead = q;
            if (q != null) try { p.setNextMediaPlayer(q); } catch (RuntimeException tooLate) { }
        });
    }

    /** the sound has ended: what waited has begun by itself, or is still to come */
    private void next() {
        MediaPlayer p = ahead;
        ahead = null;
        voice.release();
        voice = null;
        turn++;
        if (opening) opening = false;
        else {
            ReadLog.add(this, 0, 1);
            int key = after(sheet.spoken);
            if (key == 0) {
                stop();
                say(t("صدق الله العظيم", "The end of the Mushaf"));
                return;
            }
            sheet.spoken = key;
            opening = Mushaf.basmala(key);
        }
        if (p != null) begin(p);
        else sound(opening ? 1001 : sheet.spoken, this::begin);
    }

    private void hush() {
        turn++;
        if (voice != null) voice.release();
        if (ahead != null) ahead.release();
        voice = ahead = null;
    }

    // ---------- from the phone ----------

    static final int SPEED_COUNT = SPEEDS.length, SIZE_COUNT = SIZES.length;
    private static volatile MushafReader live;   // the sheet on screen now

    /** does what the phone asks, if the sheet is on screen, and tells what it does now; never on the main thread */
    static org.json.JSONObject phone(Context c, String does, int speed, int size) throws Exception {
        final MushafReader r = live;
        String state = "off";
        if (r != null) {
            java.util.concurrent.FutureTask<String> t = new java.util.concurrent.FutureTask<>(() -> {
                if (live != r) return "off";
                if (speed >= 0) r.speed(speed - r.speed);
                if (size >= 0) r.size(size - r.size);
                if (r.index != null && !does.isEmpty()) r.closeIndex();
                if ("stop".equals(does)) r.stop();
                else if ("run".equals(does) && (!r.running || r.aloud)) { r.stop(); r.toggle(); }
                else if ("listen".equals(does) && !r.aloud) r.listen();
                r.awake();
                return !r.running ? "still" : r.aloud ? "listen" : "run";
            });
            r.handler.post(t);
            state = t.get(3, java.util.concurrent.TimeUnit.SECONDS);
        }
        if (state.equals("off")) {
            if (speed >= 0) Prefs.put(c, "reader_speed", String.valueOf(speed));
            if (size >= 0) Prefs.put(c, "reader_size", String.valueOf(size));
            if ("run".equals(does) || "listen".equals(does)) {
                c.startActivity(new Intent(c, MushafActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("reader", does));
                state = does;
            }
        }
        return new org.json.JSONObject().put("state", state)
                .put("speed", Prefs.number(c, "reader_speed", 3, 0, SPEED_COUNT - 1)).put("speeds", SPEED_COUNT)
                .put("size", Prefs.number(c, "reader_size", 2, 0, SIZE_COUNT - 1)).put("sizes", SIZE_COUNT);
    }

    /** the screen stays on while the sheet moves, and for a quarter of an hour after the last key */
    private void awake() {
        handler.removeCallbacks(rest);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (!running) handler.postDelayed(rest, 15 * 60_000L);
    }

    private void openIndex() {
        int key = sheet.ayah();
        index = new MushafIndex(this, mushaf, theme, u, mushaf.pageOf(key), key / 1000, 0, new MushafIndex.Pick() {
            @Override public void mark() { }
            @Override public void scroll() { closeIndex(); toggle(); }
            @Override public void resume() { closeIndex(); }
            @Override public void surah(int s) { go(s * 1000 + 1); }
            @Override public void juz(int j) { go(mushaf.juzKey[j - 1]); }
        });
        root.addView(index, new FrameLayout.LayoutParams(-1, -1));
        bar.setVisibility(View.GONE);
        index.ready();
        index.post(() -> { if (index != null && index.findFocus() == null) index.ready(); });
    }

    private void go(int key) {
        closeIndex();
        moved = true;
        sheet.open(key);
    }

    private void closeIndex() {
        root.removeView(index);
        index = null;
        bar.setVisibility(View.VISIBLE);
        play.requestFocus();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (sheet == null) return super.dispatchKeyEvent(e);
        awake();
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN, ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER;
        if (index != null) {
            if (k != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e);
            if (!down && !index.back()) closeIndex();
            return true;
        }
        if (aloud && k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (down && e.getRepeatCount() == 0) {
                boolean on = k == KeyEvent.KEYCODE_DPAD_DOWN || k == (ar ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
                int key = on ? after(sheet.spoken) : before(sheet.spoken);
                if (key != 0) recite(key);
            }
            return true;
        }
        if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (down) sheet.nudge(k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : -1);
            return true;
        }
        if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { if (!down) toggle(); return true; }
        if (running) {
            if (ok || k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_MENU) {
                // the press that started the sheet is still to be let go: only one begun here stops it
                if (down) held = true;
                else if (held) { held = false; stop(); }
                return true;
            }
            // the reading goes to the left in Arabic, so left is faster there
            if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
                if (down) speed((k == KeyEvent.KEYCODE_DPAD_LEFT) == ar ? 1 : -1);
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    // ---------- the sheet ----------

    /** one surah: its words, and where its lines begin at the size in use */
    private static final class Part {
        int surah;
        String[] words;
        int[] keys;
        float[] wide;    // each word's width with letters of 100
        boolean basmala;
        int[] first;     // the word each line begins with, and the number of words at the end
        Bitmap title;
    }

    /** a surah's words with their ayat, from the pages it stands on; fails rather than show a surah with an ayah missing */
    static void collect(List<String[]> pages, int surah, int ayat, List<String> words, List<Integer> keys) throws IOException {
        for (String[] page : pages)
            for (String line : page) {
                if (!line.startsWith("a\t")) continue;
                String[] part = line.split("\t");
                for (int i = 2; i < part.length; i++) {
                    int eq = part[i].indexOf('=');
                    String[] k = part[i].substring(0, eq).split(":");
                    if (Integer.parseInt(k[0]) != surah) continue;
                    int key = surah * 1000 + Integer.parseInt(k[1]), last = keys.isEmpty() ? surah * 1000 : keys.get(keys.size() - 1);
                    if (key != last && (key != last + 1 || !words.isEmpty() && !Mushaf.isMark(words.get(words.size() - 1)))) throw new IOException("ayah missing");
                    for (String w : part[i].substring(eq + 1).split(" ")) { words.add(w); keys.add(key); }
                }
            }
        if (keys.isEmpty() || keys.get(keys.size() - 1) != surah * 1000 + ayat || !Mushaf.isMark(words.get(words.size() - 1))) throw new IOException("ayah missing");
    }

    private final class Sheet extends View implements Choreographer.FrameCallback {
        private final SparseArray<Part> parts = new SparseArray<>();
        private final List<Integer> asked = new ArrayList<>();
        private final Paint ink, sign, shade = new Paint(), lamp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String[] basmala;
        private Bitmap page, crown;   // the paper with its border; the name of the surah being read, in its band
        private int crowned;
        private int surah = 1;      // the surah at the top of the screen
        private float y;            // how much of it has gone up past the top, in pixels
        private float glide;        // still to move, from the keys
        private int again = -1;     // and the word in it, when the same place is laid out anew
        private int wanted;         // the ayah to open at, once its surah is ready
        private int anchor = -1;    // the word the top line was chosen for, until the sheet moves: sizes tried one after another lose no place
        int spoken;                 // the ayah heard, or heard last until the sheet is moved
        private float part;         // how much of it has been heard, 0 to 1
        private long listened, before;
        private boolean ticking;
        private int counted = -1;   // the ayat gone past the top, out of the whole Quran; -1 until the sheet moves from where it was opened

        Sheet(Context c) {
            super(c);
            ink = MushafFine.text(face(plain), 100, 0);
            sign = MushafFine.text(MushafFine.hafs(), 100, 0);   // the ayah numbers are the Hafs font's in both looks
            basmala = MushafFine.basmala(plain);
        }

        private Typeface face(boolean simple) { return simple ? mushaf.khatt : MushafFine.hafs(); }

        private MushafThemeEngine.Theme look() { return MushafThemeEngine.ALL[theme]; }

        // ---------- the measures, in pixels ----------

        private float letters() { return SIZES[size] * u; }
        private float pitch() { return Math.round(letters() * PITCH); }
        private float room() { return getWidth() - 2 * SIDE * u; }
        private float tall() { return (END - TOP) * u; }
        private float above(Part p) { return Math.round(BAND * u + 50 * u) + (p.basmala ? pitch() : 0); }
        private float height(Part p) { return above(p) + (p.first.length - 1) * pitch() + Math.round(40 * u); }
        private float wide(Part p, int i) { return p.wide[i] * letters() / 100; }

        private void lay(Part p) {
            List<Integer> first = new ArrayList<>();
            float gap = GAP * letters(), x = 0;
            for (int i = 0; i < p.words.length; i++) {
                float w = wide(p, i);
                if (Mushaf.isMark(p.words[i])) { x += gap + w; continue; }   // room was kept for it with its word
                float with = i + 1 < p.words.length && Mushaf.isMark(p.words[i + 1]) ? w + gap + wide(p, i + 1) : w;
                if (first.isEmpty() || x + gap + with > room()) { first.add(i); x = w; }
                else x += gap + w;
            }
            p.first = new int[first.size() + 1];
            for (int i = 0; i < first.size(); i++) p.first[i] = first.get(i);
            p.first[first.size()] = p.words.length;
        }

        // ---------- the surahs ----------

        private void ask(int s) {
            if (s < 1 || s > 114 || parts.get(s) != null || asked.contains(s) || loader.isShutdown()) return;
            asked.add(s);
            final int look = theme;
            final boolean simple = plain;
            loader.execute(() -> {
                Part made = null;
                try { made = read(s, look, simple); } catch (IOException | RuntimeException ignored) { }
                final Part p = made;
                handler.post(() -> {
                    asked.remove((Integer) s);
                    if (isDestroyed()) return;
                    if (simple != plain) { ask(s); return; }   // the lettering changed meanwhile
                    if (p == null) {
                        android.widget.Toast.makeText(MushafReader.this, t("تعذّر فتح السورة", "The surah could not be opened"), android.widget.Toast.LENGTH_LONG).show();
                        MushafReader.this.finish();
                        return;
                    }
                    if (look != theme) p.title = title(s);
                    parts.put(s, p);
                    if (getWidth() > 0) lay(p);
                    settle();
                    invalidate();
                });
            });
        }

        private Part read(int s, int look, boolean simple) throws IOException {
            List<String[]> pages = new ArrayList<>();
            for (int n = mushaf.surahPage[s]; n <= mushaf.pageOf(s * 1000 + mushaf.surahAyat[s]); n++) pages.add(MushafFine.lines(MushafReader.this, n, simple));
            List<String> words = new ArrayList<>();
            List<Integer> keys = new ArrayList<>();
            collect(pages, s, mushaf.surahAyat[s], words, keys);
            Part p = new Part();
            p.surah = s;
            p.words = words.toArray(new String[0]);
            p.keys = new int[p.words.length];
            p.wide = new float[p.words.length];
            Paint a = MushafFine.text(face(simple), simple ? 100 * MushafFine.LIGHTER : 100, 0), b = MushafFine.text(MushafFine.hafs(), 100, 0);
            for (int i = 0; i < p.words.length; i++) {
                p.keys[i] = keys.get(i);
                p.wide[i] = Mushaf.isMark(p.words[i]) ? b.measureText(p.words[i], 1, p.words[i].length()) : a.measureText(p.words[i]);
            }
            p.basmala = s != 1 && s != 9;   // the first ayah in one, not written in the other
            p.title = title(s, look, 1100, BAND);
            return p;
        }

        private Bitmap title(int s) { return title(s, theme, 1100, BAND); }

        private Bitmap title(int s, int look, float wide, float high) {
            Bitmap b = Bitmap.createBitmap(Math.round(wide * u), Math.round(high * u), Bitmap.Config.ARGB_8888);
            MushafThemeEngine.Theme t = MushafThemeEngine.ALL[look];
            MushafFine.band(new Canvas(b), new RectF(3, 3, b.getWidth() - 3, b.getHeight() - 3), s, t.gold, t.ink);
            return b;
        }

        void open(int key) {
            if (key < 1001 || key / 1000 > 114 || key % 1000 < 1 || key % 1000 > mushaf.surahAyat[key / 1000]) key = 1001;
            wanted = key;
            again = -1;
            surah = key / 1000;
            y = glide = 0;
            anchor = -1;
            counted = -1;
            spoken = 0;
            ask(surah);
            settle();
            invalidate();
        }

        /** goes to the ayah asked for once it can, then keeps the neighbours ready and lets the far ones go */
        private void settle() {
            Part p = parts.get(surah);
            if (p == null || p.first == null) return;
            if (wanted != 0) {
                int word = Math.max(0, again);
                while (p.keys[word] != wanted) word++;
                wanted = 0;
                again = -1;
                top(p, word);
            }
            ask(surah + 1);
            ask(surah - 1);
            for (int i = parts.size() - 1; i >= 0; i--) if (Math.abs(parts.keyAt(i) - surah) > 6) parts.removeAt(i);
        }

        /** the line with this word at the top; with the first one, the surah's name above it */
        private void top(Part p, int word) {
            int l = 0;
            while (l < p.first.length - 2 && p.first[l + 1] <= word) l++;
            y = l == 0 ? 0 : above(p) + l * pitch();
            anchor = word;
        }

        private int line(Part p) { return Math.max(0, Math.min(p.first.length - 2, (int) Math.ceil((y - above(p)) / pitch() - .4f))); }

        /** the first ayah that begins on the top line or after it on the screen; within a long ayah, that one */
        int ayah() {
            if (spoken != 0) return spoken;
            Part p = parts.get(surah);
            if (p == null || p.first == null || wanted != 0) return wanted != 0 ? wanted : surah * 1000 + 1;
            if (anchor >= 0) return p.keys[anchor];
            int from = p.first[line(p)], to = p.first[Math.min(p.first.length - 1, line(p) + Math.max(1, (int) (tall() / pitch())))];
            for (int i = from; i < to; i++) if (i == 0 || p.keys[i] != p.keys[i - 1]) return p.keys[i];
            return p.keys[from];
        }

        /** the first word of the top line, 0 while the surah's name is still in sight */
        int word() {
            Part p = parts.get(surah);
            if (p != null && spoken / 1000 == surah) return start(p, spoken);
            if (anchor >= 0) return anchor;
            return p == null || p.first == null || y < above(p) ? 0 : p.first[line(p)];
        }

        /** the ayat that have gone up past the top, counted through the whole Quran */
        private int gone() {
            Part p = parts.get(surah);
            if (p == null || p.first == null || wanted != 0) return -1;
            int line = Math.max(0, Math.min(p.first.length - 1, (int) ((y - above(p)) / pitch())));
            return line == p.first.length - 1 ? mushaf.through(p.keys[p.keys.length - 1]) : mushaf.through(p.keys[p.first[line]]) - 1;
        }

        /** counts as read what went past by itself; what the keys moved, or the reciter, only moves the mark */
        private void count(boolean read, int now) {
            if (now <= counted) return;
            if (read && counted >= 0) ReadLog.add(MushafReader.this, now - counted, 0);
            counted = now;
        }

        /** where an ayah's words begin */
        private int start(Part p, int key) {
            int i = 0;
            while (p.keys[i] != key) i++;
            return i;
        }

        /** how far the sheet still is from having the words now heard a third of the way down */
        private float away(long now) {
            if (now - listened > 200_000_000L || voice == null) {   // five looks a second at the player's clock are enough
                listened = now;
                part = voice == null || opening ? 0 : Math.min(1, voice.getCurrentPosition() / (float) Math.max(1, voice.getDuration()));
            }
            int s = spoken / 1000;
            Part p = parts.get(s);
            if (Math.abs(s - surah) > 1) { go(); return 0; }
            if (p == null || p.first == null || parts.get(surah) == null) { ask(s); return 0; }
            int from = start(p, spoken), to = from;
            while (to < p.keys.length && p.keys[to] == spoken) to++;
            float word = from + part * (to - from), line = 0;
            while (line < p.first.length - 2 && p.first[(int) line + 1] <= word) line++;
            int l = (int) line;
            line += (word - p.first[l]) / (p.first[l + 1] - p.first[l]);
            float at = above(p) + (opening ? -1 : line) * pitch() - tall() * .34f - y;
            if (s > surah) at += height(parts.get(surah));
            if (s < surah) at -= height(p);
            if (Math.abs(at) > 2 * tall()) { go(); return 0; }
            return at;
        }

        /** straight to the ayah heard, when it is too far to glide to */
        private void go() {
            int key = spoken;
            open(key);
            spoken = key;
        }

        void resize(int word) {
            Part p = parts.get(surah);
            if (p == null || p.first == null) return;
            for (int i = 0; i < parts.size(); i++) lay(parts.valueAt(i));
            glide = 0;
            top(p, word);
            move(0);
            invalidate();
        }

        void reface(int word) {
            ink.setTypeface(face(plain));
            basmala = MushafFine.basmala(plain);
            Part p = parts.get(surah);
            if (p != null) {
                wanted = p.keys[word];
                again = word;
            }
            parts.clear();
            glide = 0;
            ask(surah);
        }

        /** drawn once for a theme: the border has hundreds of small curves */
        private Bitmap page() {
            if (page != null) return page;
            page = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(page);
            c.drawColor(look().paper);
            c.scale(TRIM * u, TRIM * u);
            MushafFine.border(c, new RectF(36 / TRIM, HEAD / TRIM, (1920 - 36) / TRIM, FOOT / TRIM), look().gold);
            return page;
        }

        void recolour() {
            page = crown = null;
            for (int i = 0; i < parts.size(); i++) parts.valueAt(i).title = title(parts.keyAt(i));
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            page = null;
            for (int i = 0; i < parts.size(); i++) lay(parts.valueAt(i));
            settle();
        }

        // ---------- moving ----------

        void nudge(int way) {
            moved = true;
            glide = Math.max(-tall(), Math.min(tall(), glide + way * pitch()));
            wake();
        }

        void wake() {
            if (ticking) return;
            ticking = true;
            before = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }

        @Override public void doFrame(long now) {
            float s = before == 0 ? 0 : Math.min(.05f, (now - before) / 1e9f);
            before = now;
            float by = 0;
            if (glide != 0) {
                by = Math.abs(glide) < 1 ? glide : glide * Math.min(1, s * 9);
                glide -= by;
            }
            if (aloud) {
                float far = away(now);
                by = far * Math.min(1, s * 1.6f);
            } else if (running) {
                // larger letters put fewer words in a line and the lines further apart: the words keep their pace
                float k = SIZES[size] / 92f;
                by += SPEEDS[speed] * u * k * k * s;
                moved = true;
            }
            if (!move(by) && by > 0) {
                glide = 0;
                if (running && !aloud && ended()) { count(true, 6236); stop(); say(t("صدق الله العظيم", "The end of the Mushaf")); }
            }
            count(running && !aloud && glide == 0, gone());
            invalidate();
            ticking = running || glide != 0;
            if (ticking) Choreographer.getInstance().postFrameCallback(this);
        }

        private float last() {
            Part p = parts.get(114);
            return p == null || p.first == null ? Float.MAX_VALUE : Math.max(0, height(p) + 120 * u - tall());
        }

        boolean ended() { return surah == 114 && y >= last(); }

        /** false when there is nowhere further to go, or the next surah is not ready yet */
        private boolean move(float by) {
            Part p = parts.get(surah);
            if (p == null || p.first == null) return false;
            if (by != 0) {
                anchor = -1;
                if (!aloud) spoken = 0;
            }
            y += by;
            while (y < 0) {
                Part up = parts.get(surah - 1);
                if (up == null) { y = 0; ask(surah - 1); return false; }
                surah--;
                y += height(up);
                settle();
            }
            while (surah < 114 && y >= height(parts.get(surah))) {
                Part next = parts.get(surah + 1);
                if (next == null) { y = height(parts.get(surah)) - 1; ask(surah + 1); return false; }
                y -= height(parts.get(surah));
                surah++;
                settle();
            }
            if (surah == 114 && y > last()) { y = last(); return false; }
            return true;
        }

        // ---------- drawing ----------

        @Override protected void onDraw(Canvas c) {
            MushafThemeEngine.Theme t = look();
            c.drawBitmap(page(), 0, 0, null);
            ink.setTextSize(letters() * (plain ? MushafFine.LIGHTER : 1));
            sign.setTextSize(letters());
            ink.setColor(t.ink);
            sign.setColor(t.gold);
            float at = Math.round(TOP * u) - Math.round(y);
            c.save();
            c.clipRect(0, TOP * u, getWidth(), END * u);
            for (int s = surah; s <= 114 && at < END * u; s++) {
                Part p = parts.get(s);
                if (p == null || p.first == null) { ask(s); break; }
                part(c, p, at);
                at += height(p);
            }
            c.restore();
            int key = ayah();
            MushafFine.digits(c, mushaf.pageOf(key), getWidth() / 2f, (FOOT - 14 * TRIM) * u, TRIM * u, t.gold);
            // above the border: the part, the surah in its band, the ayah. The band waits while the surah's own is in sight
            MushafFine.above(c, juz(key), key % 1000, 60 * u, getWidth() - 60 * u, 54 * u, 72 * u, t.ink);
            if (crown == null || crowned != surah) crown = title(crowned = surah, theme, 900, 92);
            shade.setAlpha(key / 1000 != surah ? 0 : Math.round(255 * Math.max(0, Math.min(1, (y / u - 60) / 90))));
            if (c.isHardwareAccelerated()) post(MushafReader.this::see);   // not for the glass's own look at the page
            c.drawBitmap(crown, Math.round((getWidth() - crown.getWidth()) / 2f), Math.round(6 * u), shade);
        }

        private int juz(int key) {
            int j = 1;
            while (j < 30 && mushaf.juzKey[j] <= key) j++;
            return j;
        }

        private void part(Canvas c, Part p, float top) {
            float middle = getWidth() / 2f, line = pitch(), gap = GAP * letters();
            if (top + BAND * u + 30 * u > 0) c.drawBitmap(p.title, Math.round(middle - p.title.getWidth() / 2f), top + Math.round(24 * u), null);
            float text = top + above(p), base = line * .62f;
            if (p.basmala) {
                float all = -gap;
                for (String w : basmala) all += gap + ink.measureText(w);
                float x = middle + all / 2;
                for (String w : basmala) {
                    x -= ink.measureText(w);
                    c.drawText(w, x, Math.round(text - line + base), ink);
                    x -= gap;
                }
            }
            for (int l = Math.max(0, (int) (-text / line) - 1); l < p.first.length - 1; l++) {
                float up = text + l * line;
                if (up > END * u) break;
                int from = p.first[l], to = p.first[l + 1];
                float all = 0, space = gap;
                for (int i = from; i < to; i++) all += wide(p, i);
                boolean end = to == p.words.length;
                if (!end && to - from > 1) space = (room() - all) / (to - from - 1);   // both edges straight, as in the book
                float x = end ? middle + (all + gap * (to - from - 1)) / 2 : getWidth() - SIDE * u;
                if (spoken / 1000 == p.surah && !(aloud && opening)) {   // the ayah heard, lit as in the book
                    float right = 0, left = 0, at = x;
                    for (int i = from; i < to; i++) {
                        if (p.keys[i] == spoken) {
                            if (right == 0) right = at;
                            left = at - wide(p, i);
                        }
                        at -= wide(p, i) + space;
                    }
                    if (right != 0) {
                        lamp.setColor(look().highlight);
                        c.drawRoundRect(left - gap / 2, up + line * .04f, right + gap / 2, up + line * .96f, 14 * u, 14 * u, lamp);
                    }
                }
                for (int i = from; i < to; i++) {
                    x -= wide(p, i);
                    String w = p.words[i];
                    if (Mushaf.isMark(w)) c.drawText(w, 1, w.length(), x, Math.round(up + base), sign);
                    else c.drawText(w, x, Math.round(up + base), ink);
                    x -= space;
                }
            }
        }
    }
}
