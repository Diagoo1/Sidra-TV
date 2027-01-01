package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Arrays;

/**
 * The Mushaf's index, drawn as a page of the book itself: ivory paper in a double gold rule, a wide button back to where
 * the reader was, and the surahs or the juz to choose from. Colours follow the Mushaf's theme.
 */
final class MushafIndex extends FrameLayout {
    interface Pick {
        void resume();
        void surah(int surah);
        void juz(int juz);
        void mark();
        void scroll();
    }

    /** the surahs the Madinah Mushaf heads as revealed in Madinah */
    private static final int[] MADANI = {2, 3, 4, 5, 8, 9, 13, 22, 24, 33, 47, 48, 49, 55, 57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 76, 98, 99, 110};
    private static final float RADIUS = 18;

    final float u;
    private final boolean ar;
    private final Mushaf mushaf;
    final MushafThemeEngine.Theme look;
    private final Pick pick;
    final int accent, onAccent, titles;
    private final GlideScroll scroll;
    private final TextView[] tabs = new TextView[2];
    private final TextView resume;
    private final LinearLayout column;
    private final TextView numbers;
    private MushafStats stats;
    private LinearLayout surahs, juz;
    private int shown = -1;

    MushafIndex(Context c, Mushaf mushaf, int theme, float u, int page, int surahNow, int mark, Pick pick) {
        super(c);
        this.u = u;
        this.mushaf = mushaf;
        this.pick = pick;
        ar = L.ar(c);
        look = MushafThemeEngine.ALL[theme];
        boolean classic = theme == MushafThemeEngine.CLASSIC;
        // on a dark page the cover's colour all but vanishes: a wash of the theme's gold stands out instead
        accent = classic ? 0xFF24463B : look.light ? look.cover : (look.gold & 0xFFFFFF) | 0x59000000;
        onAccent = 0xFFF6ECD2;
        titles = classic ? 0xFF24463B : look.title;
        setLayoutDirection(L.dir(c));
        setClickable(true);

        final int top = classic ? 0xFFFBF4E3 : look.paper, bottom = classic ? 0xFFF1E4C4 : look.paper;
        addView(new View(c) {
            private final Paint p = new Paint();

            @Override protected void onDraw(Canvas cv) {
                p.setShader(new LinearGradient(0, 0, 0, getHeight(), top, bottom, Shader.TileMode.CLAMP));
                cv.drawRect(0, 0, getWidth(), getHeight(), p);
                // the page's own rules and corners, a size up for the whole screen
                float k = 1.5f * u;
                cv.save();
                cv.scale(k, k);
                OrnamentRenderer.frame(cv, look, getWidth() / k, getHeight() / k);
                cv.restore();
            }
        }, new LayoutParams(-1, -1));

        column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setPadding(0, px(46), 0, px(40));
        column.setClipChildren(false);
        addView(column, new LayoutParams(-1, -1));

        TextView head = text(Fonts.bold(c), 44, titles);
        head.setText(ar ? "فهرس المصحف الشريف" : "The Mushaf's index");
        column.addView(head, new LinearLayout.LayoutParams(-2, -2));

        resume = text(Fonts.bold(c), 29, onAccent);
        resume.setText(L.digits(c, (ar ? "متابعة القراءة  ·  سورة " : "Continue reading  ·  ") + mushaf.names[surahNow] + (ar ? "  ·  صفحة " : "  ·  page ") + page));
        button(resume, true);
        resume.setOnClickListener(v -> pick.resume());
        LinearLayout ways = new LinearLayout(c);
        ways.setClipChildren(false);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(px(mark == 0 ? 820 : 760), px(78));
        rl.setMargins(px(10), 0, px(10), 0);
        ways.addView(resume, rl);
        if (mark != 0) {   // beside it, the way to where the ribbon lies
            TextView ribbon = text(Fonts.bold(c), 29, titles);
            ribbon.setText(L.digits(c, (ar ? "العلامة  ·  سورة " : "Bookmark  ·  ") + mushaf.names[mark / 1000] + (ar ? "  ·  آية " : "  ·  ") + mark % 1000));
            button(ribbon, false);
            sign(ribbon, R.drawable.ic_q_mark);
            ribbon.setOnClickListener(v -> pick.mark());
            LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(px(600), px(78));
            ml.setMargins(px(10), 0, px(10), 0);
            ways.addView(ribbon, ml);
        }
        LinearLayout.LayoutParams yl = new LinearLayout.LayoutParams(-2, -2);
        yl.topMargin = px(12);
        column.addView(ways, yl);

        LinearLayout row = new LinearLayout(c);
        row.setClipChildren(false);
        for (int i = 0; i < 2; i++) {
            final int at = i;
            tabs[i] = text(Fonts.bold(c), 25, titles);
            tabs[i].setText(L.digits(c, i == 0 ? (ar ? "السور  (114)" : "Surahs  (114)") : (ar ? "الأجزاء  (30)" : "Juz  (30)")));
            button(tabs[i], false);
            tabs[i].setOnFocusChangeListener((v, f) -> {
                if (f) show(at);
                paintTabs();
            });
            tabs[i].setOnClickListener(v -> show(at));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(px(250), px(58));
            tl.setMargins(px(10), 0, px(10), 0);
            row.addView(tabs[i], tl);
        }
        TextView flow = text(Fonts.bold(c), 25, titles);
        flow.setText(ar ? "قراءة بنزول تلقائي" : "Automatic scrolling");
        button(flow, false);
        sign(flow, R.drawable.ic_q_scroll);
        flow.setOnClickListener(v -> pick.scroll());
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(px(370), px(58));
        fl.setMargins(px(10), 0, px(10), 0);
        row.addView(flow, fl);
        numbers = text(Fonts.bold(c), 25, titles);
        numbers.setText(ar ? "إحصائيات القراءة" : "Reading statistics");
        button(numbers, false);
        sign(numbers, R.drawable.ic_q_stats);
        numbers.setOnClickListener(v -> {
            stats = new MushafStats(c, this);
            addView(stats, new LayoutParams(-1, -1));
            column.setVisibility(INVISIBLE);
            stats.ready();
        });
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(px(340), px(58));
        nl.setMargins(px(10), 0, px(10), 0);
        row.addView(numbers, nl);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-2, -2);
        wl.topMargin = px(16);
        column.addView(row, wl);

        scroll = new GlideScroll(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(false);
        scroll.setPadding(0, px(6), 0, px(6));
        scroll.setClipChildren(false);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(px(1560), 0, 1f);
        sl.topMargin = px(12);
        column.addView(scroll, sl);
        show(0);
    }

    /** the remote starts on the way back to where the reader was: one press of OK */
    void ready() { resume.requestFocus(); }

    /** from the statistics back to the index; false when they are not open */
    boolean back() {
        if (stats == null) return false;
        column.setVisibility(VISIBLE);
        numbers.requestFocus();
        removeView(stats);
        stats = null;
        return true;
    }

    int px(float v) { return Math.round(v * u); }

    TextView text(android.graphics.Typeface face, float size, int colour) {
        TextView t = new TextView(getContext());
        t.setTypeface(face);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(colour);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, px(5));
        return t;
    }

    GradientDrawable plate(int fill, int edge, float width) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(RADIUS * u);
        g.setColor(fill);
        g.setStroke(Math.max(1, px(width)), edge);
        return g;
    }

    /** the darker gold of whatever the remote is on */
    int deepGold() { return look.light ? 0xFF8A6A22 : look.gold; }

    private void button(final TextView b, final boolean filled) {
        b.setFocusable(true);
        b.setClickable(true);
        b.setBackground(plate(filled ? accent : 0, look.gold, 1.5f));
        raise(b);
        if (filled) b.setOnFocusChangeListener((v, f) -> {
            b.setBackground(plate(accent, f ? deepGold() : look.gold, f ? 5 : 1.5f));
            lift(b, f);
        });
    }

    /** a button with a gold sign beside its words */
    private void sign(TextView b, int icon) {
        android.graphics.drawable.Drawable symbol = getContext().getDrawable(icon).mutate();
        symbol.setTint(deepGold());
        symbol.setBounds(0, 0, px(32), px(36));
        b.setCompoundDrawablesRelative(symbol, null, null, null);
        b.setCompoundDrawablePadding(px(10));
        b.setPaddingRelative(px(22), 0, px(22), 0);
        b.setOnFocusChangeListener((v, f) -> {
            b.setBackground(plate(!f ? 0 : look.light ? 0xFFFFFBF0 : look.paper, f ? deepGold() : look.gold, f ? 5 : 1.5f));
            lift(b, f);
        });
    }

    private void paintTabs() {
        for (int i = 0; i < 2; i++) {
            boolean on = i == shown, here = tabs[i].isFocused();
            tabs[i].setBackground(plate(on ? accent : 0, here ? deepGold() : look.gold, here ? 5 : 1.5f));
            tabs[i].setTextColor(on ? onAccent : titles);
            lift(tabs[i], here);
        }
    }

    void raise(View v) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View w, Outline o) {
                o.setRoundRect(0, 0, w.getWidth(), w.getHeight(), RADIUS * u);
                o.setAlpha(0.8f);
            }
        });
    }

    void lift(View v, boolean up) {
        v.setElevation(up ? px(14) : 0);
        v.animate().scaleX(up ? 1.035f : 1f).scaleY(up ? 1.035f : 1f).setDuration(120).start();
    }

    private void show(int which) {
        if (which == shown) return;
        shown = which;
        scroll.removeAllViews();
        if (which == 0 && surahs == null) surahs = grid(114, 2, 92, true);
        if (which == 1 && juz == null) juz = grid(30, 6, 132, false);
        scroll.addView(which == 0 ? surahs : juz);
        scroll.scrollTo(0, 0);
        paintTabs();
    }

    private LinearLayout grid(int count, int across, int height, boolean ofSurahs) {
        LinearLayout all = new LinearLayout(getContext());
        all.setOrientation(LinearLayout.VERTICAL);
        all.setClipChildren(false);
        all.setClipToPadding(false);
        all.setPadding(px(30), px(4), px(30), px(20));
        LinearLayout row = null;
        for (int i = 0; i < count; i++) {
            if (i % across == 0) {
                row = new LinearLayout(getContext());
                row.setClipChildren(false);
                all.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            final int n = i + 1;
            Cell cell = new Cell(getContext(), n, ofSurahs);
            cell.setOnClickListener(v -> {
                if (ofSurahs) pick.surah(n);
                else pick.juz(n);
            });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, px(height), 1f);
            cl.setMargins(px(9), px(7), px(9), px(7));
            row.addView(cell, cl);
        }
        return all;
    }

    /** one surah or one juz: a single view that draws itself, so a hundred of them stay light */
    private final class Cell extends View {
        private final int n;
        private final boolean surah;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();

        Cell(Context c, int n, boolean surah) {
            super(c);
            this.n = n;
            this.surah = surah;
            setFocusable(true);
            setClickable(true);
            raise(this);
            setContentDescription(surah ? mushaf.names[n] : mushaf.juzName(n));
        }

        @Override protected void onFocusChanged(boolean on, int direction, android.graphics.Rect from) {
            super.onFocusChanged(on, direction, from);
            lift(this, on);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), edge = (isFocused() ? 5 : 1.3f) * u;
            box.set(edge / 2, edge / 2, w - edge / 2, h - edge / 2);
            p.setStyle(Paint.Style.FILL);
            p.setColor(look.light ? (isFocused() ? 0xFFFFFBF0 : 0x80FFFCF2) : (isFocused() ? 0x33FFFFFF : 0x14FFFFFF));
            c.drawRoundRect(box, RADIUS * u, RADIUS * u, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(edge);
            p.setColor(isFocused() ? deepGold() : (look.gold & 0xFFFFFF) | 0x80000000);
            c.drawRoundRect(box, RADIUS * u, RADIUS * u, p);
            p.setStyle(Paint.Style.FILL);
            if (!surah) {
                p.setTextAlign(Paint.Align.CENTER);
                p.setTypeface(Fonts.bold(getContext()));
                p.setTextSize(34 * u);
                p.setColor(titles);
                c.drawText(L.digits(getContext(), (ar ? "جزء " : "Juz ") + n), w / 2, h * 0.48f, p);
                p.setTypeface(Fonts.medium(getContext()));
                p.setTextSize(21 * u);
                p.setColor((look.ink & 0xFFFFFF) | 0xB0000000);
                c.drawText(L.digits(getContext(), (ar ? "صفحة " : "Page ") + mushaf.juzPage[n - 1]), w / 2, h * 0.78f, p);
                return;
            }
            // from the reading side: the number in its star, the name, and at the far end where it was revealed
            float star = 52 * u;
            c.save();
            c.translate(ar ? w - star : star, h / 2);
            c.scale(u, u);
            OrnamentRenderer.ayahMark(c, look, 0, 0, 30, L.digits(getContext(), String.valueOf(n)), Fonts.bold(getContext()));
            c.restore();
            p.setTextAlign(ar ? Paint.Align.RIGHT : Paint.Align.LEFT);
            p.setTypeface(ar ? mushaf.khatt : Fonts.bold(getContext()));
            p.setTextSize((ar ? 40 : 30) * u);
            p.setColor(look.ink);
            if (ar) {
                // word by word: the Mushaf font's own space is too narrow for a title
                float x = w - star * 2, gap = p.getTextSize() * 0.3f;
                for (String word : ("سورة " + mushaf.names[n]).split(" ")) {
                    c.drawText(word, x, h / 2 + 13 * u, p);
                    x -= p.measureText(word) + gap;
                }
            } else c.drawText(mushaf.names[n], star * 2, h / 2 + 13 * u, p);
            p.setTextAlign(ar ? Paint.Align.LEFT : Paint.Align.RIGHT);
            p.setTypeface(Fonts.medium(getContext()));
            p.setTextSize(20 * u);
            p.setColor((look.ink & 0xFFFFFF) | 0xB0000000);
            boolean madani = Arrays.binarySearch(MADANI, n) >= 0;
            int ayat = mushaf.surahAyat[n];
            String about = (ar ? (madani ? "مدنية" : "مكية") : (madani ? "Madani" : "Makki")) + "  ·  " + ayat + (ar ? (ayat >= 3 && ayat <= 10 ? " آيات" : " آية") : " ayat");
            c.drawText(L.digits(getContext(), about), ar ? 28 * u : w - 28 * u, h / 2 + 7 * u, p);
        }
    }
}
