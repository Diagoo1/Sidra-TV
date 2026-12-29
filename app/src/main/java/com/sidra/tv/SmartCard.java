package com.sidra.tv;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * One card that stands for all of them: verses, adhkar, hadiths, the prayers and the weather take turns in it. What takes a turn,
 * how long it stays, where the card sits and how big it is are the person's choices. A text too long for the card is shown in parts,
 * never cut.
 */
final class SmartCard extends GlassCard {
    static final String[][] KINDS = {{"verse", "آيات القرآن", "Verses"}, {"adhkar", "الأذكار", "Adhkar"}, {"hadith", "الأحاديث", "Hadiths"},
            {"prayer", "مواقيت الصلاة", "Prayer times"}, {"weather", "الطقس", "Weather"}};
    static final int[] EVERY = {15, 30, 60, 120, 300};
    /** where it starts, in the home's grid of 1280 x 720: x, y, width, height */
    static final int[] START = {48, 107, 747, 332};

    static boolean on(Context c) { return Prefs.get(c, "smart_on", "0").equals("1"); }
    static boolean shows(Context c, String kind) { return Prefs.get(c, "smart_" + kind, "1").equals("1"); }

    static int every(Context c) {
        try { return Integer.parseInt(Prefs.get(c, "smart_every", "30")); } catch (NumberFormatException e) { return 30; }
    }

    static int[] place(Context c) {
        int[] out = START.clone();
        String[] p = Prefs.get(c, "smart_place", "").split(",");
        if (p.length == 4) try { for (int i = 0; i < 4; i++) out[i] = Integer.parseInt(p[i]); } catch (NumberFormatException e) { return START.clone(); }
        return out;
    }

    private static final class Page {
        String title, note = "", body = "", foot = "", middle = "";
        int icon = R.drawable.ic_book, kind, lit;
        Typeface face;
        /** the prayers or the days of the week: a name over a number, side by side */
        String[][] cells;
        /** a moment: what OK starts */
        Intent go;
    }

    private final float u;
    private final boolean ar;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final TextView title, note, body, foot, middle;
    private final ImageView icon;
    private final LinearLayout cells;
    private final FrameLayout stage;
    private final CardsRow.DotsView dots;
    private final List<Page> parts = new ArrayList<>();
    private int part, turn, verseAt, dhikrAt, hadithAt;
    private Content.Verse[] verses;
    private Content.Dhikr[] adhkar;
    private boolean running, loading;
    private final Runnable next = this::advance;

    SmartCard(Context c, Backdrop backdrop) {
        super(c, MainActivity.homeScale(c) * 18);
        u = MainActivity.homeScale(c);
        ar = L.ar(c);
        source = backdrop;
        tintColor = 0x261A1C24;
        even = true;
        setOrientation(VERTICAL);
        setLayoutDirection(L.dir(c));
        setPadding(px(14), px(10), px(14), px(10));
        // the same three lines as the other cards: the title with its fading rule, the words, and where they came from
        LinearLayout head = new LinearLayout(c);
        head.setLayoutDirection(L.dir(c));
        head.setGravity(Gravity.CENTER_VERTICAL);
        icon = new ImageView(c);
        icon.setColorFilter(Glass.TEXT);
        LayoutParams ip = new LayoutParams(px(16), px(16));
        ip.setMarginEnd(px(6));
        head.addView(icon, ip);
        title = label(13, Glass.TEXT, Fonts.medium(c));
        head.addView(title);
        View rule = new View(c);
        rule.setBackground(new GradientDrawable(ar ? GradientDrawable.Orientation.RIGHT_LEFT : GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0x66FFFFFF, 0x00FFFFFF}));
        LayoutParams lp = new LayoutParams(0, Math.max(1, px(1)), 1f);
        lp.setMarginStart(px(10));
        lp.setMarginEnd(px(10));
        head.addView(rule, lp);
        note = label(11, Glass.SUB, Fonts.regular(c));
        head.addView(note);
        addView(head, new LayoutParams(-1, -2));
        stage = new FrameLayout(c);
        body = label(19, Glass.TEXT, Fonts.regular(c));
        body.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        body.setIncludeFontPadding(true);
        stage.addView(body, new FrameLayout.LayoutParams(-1, -1));
        cells = new LinearLayout(c);
        cells.setLayoutDirection(L.dir(c));
        cells.setGravity(Gravity.CENTER_VERTICAL);
        stage.addView(cells, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        addView(stage, new LayoutParams(-1, 0, 1f));
        LinearLayout under = new LinearLayout(c);
        under.setLayoutDirection(L.dir(c));
        under.setGravity(Gravity.CENTER_VERTICAL);
        foot = label(11, Glass.TEXT, Fonts.regular(c));
        foot.setSingleLine(true);
        foot.setEllipsize(TextUtils.TruncateAt.END);
        foot.setMaxWidth(px(420));
        middle = label(11, Glass.SUB, Fonts.regular(c));
        middle.setGravity(Gravity.CENTER);
        dots = new CardsRow.DotsView(c, u);
        under.addView(foot);
        under.addView(middle, new LayoutParams(0, -2, 1f));
        under.addView(dots);
        addView(under, new LayoutParams(-1, -2));
        setFocusable(true);
        setClickable(true);
        setLongClickable(true);
        setOnClickListener(v -> getContext().startActivity(current != null && current.go != null ? started(current.go)
                : new Intent(getContext(), SettingsActivity.class).putExtra("page", "cardset")));
    }

    private Intent started(Intent go) { Moments.started(getContext(), go); return go; }

    private int px(float v) { return Math.round(v * u); }

    private TextView label(float size, int color, Typeface face) {
        TextView t = new TextView(getContext());
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setLayoutDirection(L.dir(getContext()));
        t.setGravity(Gravity.START);
        t.setIncludeFontPadding(false);
        t.setShadowLayer(px(3), 0, px(1), 0x80000000);
        return t;
    }

    private String t(String a, String e) { return ar ? a : e; }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); running = true; main.post(next); }
    @Override protected void onDetachedFromWindow() { running = false; main.removeCallbacks(next); super.onDetachedFromWindow(); }

    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        boolean seen = v == VISIBLE && isAttachedToWindow();
        if (seen == running) return;
        running = seen;
        main.removeCallbacks(next);
        if (seen) main.postDelayed(next, every(getContext()) * 1000L);
    }

    /** the size changed: cut the words again for the new room */
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (current != null) main.post(() -> { fit(current); paint(); });
    }

    private Page current;

    /** the next part of what is showing, or the next thing */
    private void advance() {
        main.removeCallbacks(next);
        if (!running) return;
        if (body.getHeight() == 0) { main.postDelayed(next, 200); return; }
        if (part + 1 < parts.size()) { part++; Motion.words(this::paint, stage, middle); main.postDelayed(next, every(getContext()) * 1000L); return; }
        if (loading) return;
        loading = true;
        final Context c = getContext().getApplicationContext();
        final List<String> kinds = new ArrayList<>();
        for (String[] k : KINDS) if (shows(c, k[0])) kinds.add(k[0]);
        if (kinds.isEmpty()) kinds.add("verse");
        final int from = turn;
        // a moment takes every other turn while its time lasts
        final boolean between = current != null && current.go != null;
        new Thread(() -> {
            Page p = between ? null : moment(c);
            int i = from;
            if (p != null) p.kind = i % kinds.size();
            for (int tries = 0; tries < kinds.size() && p == null; tries++, i++) {
                p = make(c, kinds.get(i % kinds.size()));
                if (p != null) p.kind = i % kinds.size();
            }
            final Page made = p;
            final int after = i;
            final int many = kinds.size();
            main.post(() -> {
                loading = false;
                turn = after;
                if (made == null) { if (running) main.postDelayed(next, 15_000); return; }
                current = made;
                Motion.words(() -> { dots.setCount(many); fit(made); paint(); }, title, stage, foot, middle);
                if (running) main.postDelayed(next, every(c) * 1000L);
            });
        }, "smart-card").start();
    }

    private Page moment(Context c) {
        Moments.One m;
        try { m = Moments.now(c); } catch (RuntimeException e) { return null; }
        if (m == null) return null;
        Page p = new Page();
        p.face = Fonts.medium(c);
        p.icon = R.drawable.ic_clock;
        p.title = t("لحظة", "A moment");
        p.body = m.line;
        p.foot = t("اضغط OK للبدء", "Press OK to start");
        p.go = m.go;
        return p;
    }

    /** one turn's words; null when there is nothing to show (no internet, say). Never on the main thread */
    private Page make(Context c, String kind) {
        Page p = new Page();
        p.face = Fonts.regular(c);
        try {
            if (kind.equals("verse")) {
                if (verses == null) verses = Content.verses(c);
                if (verses.length == 0) return null;
                Content.Verse v = verses[(int) Math.floorMod(System.currentTimeMillis() / 86_400_000L * 7 + verseAt++, (long) verses.length)];
                p.title = t("المصحف الشريف", "The Mushaf");
                p.body = v.text;
                p.face = Fonts.quran(c);
                p.foot = L.digits(c, v.surah + " · " + v.ayah);
            } else if (kind.equals("adhkar")) {
                if (adhkar == null) adhkar = Content.adhkar(c);
                boolean morning = Dates.morning(Calendar.getInstance());
                Content.Dhikr pick = null;
                for (int tries = 0; tries < adhkar.length && pick == null; tries++) {
                    Content.Dhikr x = adhkar[dhikrAt++ % adhkar.length];
                    if (x.when.equals("both") || x.when.equals(morning ? "morning" : "evening") || (!morning && x.when.equals("night"))
                        || (x.when.equals("takbeer") || x.when.equals("arafah")) && Modes.dhikrNow(c, x.when, morning)) pick = x;
                }
                if (pick == null) return null;
                p.title = morning ? t("أذكار الصباح", "Morning adhkar") : t("أذكار المساء", "Evening adhkar");
                p.icon = morning ? R.drawable.ic_sun : R.drawable.ic_moon;
                p.note = morning ? t("حتى الضحى", "until Duha") : t("حتى الفجر", "until Fajr");
                p.body = pick.text;
                if (pick.quran) p.face = Fonts.quran(c);
                p.foot = pick.source;
                p.middle = L.digits(c, pick.count > 1 ? (ar ? pick.count + " مرات" : pick.count + " times") : t("مرة واحدة", "Once"));
            } else if (kind.equals("hadith")) {
                Hadith.One h = Hadith.load(c, System.currentTimeMillis() / 86_400_000L, hadithAt++);
                p.title = t("الحديث الشريف", "A hadith");
                p.note = h.grade;
                p.body = h.text;
                p.foot = h.attribution;
            } else if (kind.equals("prayer")) {
                Calendar now = Place.calendar(c);
                double h = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
                double[] times = Place.times(c, LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)));
                int[] at = {0, 2, 3, 4, 5};
                String[] names = ar ? new String[] {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"} : new String[] {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"};
                int coming = 0;
                for (int i = 0; i < 5; i++) if (times[at[i]] > h) { coming = i; break; }
                int left = (int) Math.round(((times[at[coming]] - h + 24) % 24) * 60);
                p.icon = R.drawable.ic_clock;
                p.title = L.digits(c, names[coming] + " " + (left >= 60 ? t("بعد " + left / 60 + " س و " + left % 60 + " د", "in " + left / 60 + " h " + left % 60 + " m") : t("بعد " + left + " دقيقة", "in " + left + " min")));
                p.cells = new String[5][];
                for (int i = 0; i < 5; i++) p.cells[i] = new String[] {names[i], L.digits(c, clock(times[at[i]]))};
                p.lit = coming;
                p.foot = Place.name(c);
            } else {
                Weather.Now w = Weather.get(c);
                if (w == null) return null;
                p.icon = R.drawable.ic_sun;
                p.title = t("طقس الأسبوع · ", "This week · ") + Place.name(c);
                p.note = L.digits(c, t("الآن ", "Now ") + w.temp + "°" + t("، ", ", ") + Weather.describe(c, w.code));
                int days = Math.min(5, w.week.length);
                if (days == 0) return null;
                p.cells = new String[days][];
                for (int i = 0; i < days; i++) {
                    String name = t("اليوم", "Today");
                    if (i > 0) name = LocalDate.parse(w.week[i].date).getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, ar ? new java.util.Locale("ar") : java.util.Locale.ENGLISH);
                    p.cells[i] = new String[] {name, L.digits(c, w.week[i].hi + "°  " + w.week[i].lo + "°")};
                }
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
        return p;
    }

    private static String clock(double h) {
        int m = (int) Math.round(h * 60) % 1440;
        int hh = m / 60 % 12;
        return (hh == 0 ? 12 : hh) + ":" + String.format(java.util.Locale.US, "%02d", m % 60);
    }

    /** the biggest size at which the words fit whole; if even the smallest doesn't, parts of them, line by line */
    private void fit(Page p) {
        parts.clear();
        part = 0;
        if (p.cells != null) { parts.add(p); return; }
        int w = getWidth() - getPaddingLeft() - getPaddingRight(), h = body.getHeight() - px(6);
        TextPaint tp = new TextPaint(body.getPaint());
        tp.setTypeface(p.face);
        StaticLayout l = null;
        // the sizes of the other cards, a little more when the card is made big
        float size = Math.max(19, Math.min(30, getHeight() / u / 11));
        for (; ; size -= 1) {
            tp.setTextSize(size * u * Fonts.k);
            l = StaticLayout.Builder.obtain(p.body, 0, p.body.length(), tp, Math.max(1, w)).setLineSpacing(0, 1.15f).setIncludePad(true).build();
            if (l.getHeight() <= h || size <= 17) break;
        }
        body.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        body.setTypeface(p.face);
        body.setLineSpacing(0, 1.15f);
        for (int from = 0, n = l.getLineCount(); from < n; ) {
            int to = from;
            while (to < n && l.getLineBottom(to) - l.getLineTop(from) <= h) to++;
            if (to == from) to++;
            Page one = new Page();
            one.title = p.title;
            one.go = p.go;
            one.note = p.note;
            one.icon = p.icon;
            one.kind = p.kind;
            one.middle = p.middle;
            one.foot = p.foot;
            one.face = p.face;
            one.body = p.body.substring(l.getLineStart(from), l.getLineEnd(to - 1)).trim();
            parts.add(one);
            from = to;
        }
    }

    private void paint() {
        if (parts.isEmpty()) return;
        Page p = parts.get(Math.min(part, parts.size() - 1));
        icon.setImageResource(p.icon);
        title.setText(p.title);
        note.setText(p.note);
        body.setText(p.cells == null ? Content.numbered(body.getContext(), p.body, p.face == Fonts.quran(body.getContext())) : "");
        foot.setText(p.foot);
        String of = parts.size() < 2 ? "" : L.digits(getContext(), (part + 1) + "/" + parts.size());
        middle.setText(p.middle.isEmpty() || of.isEmpty() ? p.middle + of : p.middle + "  ·  " + of);
        dots.setIndex(p.kind);
        cells.removeAllViews();
        if (p.cells == null) return;
        for (int i = 0; i < p.cells.length; i++) {
            LinearLayout cell = new LinearLayout(getContext());
            cell.setOrientation(VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(px(2), px(10), px(2), px(10));
            TextView name = label(15, Glass.TEXT, Fonts.medium(getContext()));
            TextView value = label(12, Glass.SUB, Fonts.regular(getContext()));
            name.setGravity(Gravity.CENTER);
            value.setGravity(Gravity.CENTER);
            name.setText(p.cells[i][0]);
            value.setText(p.cells[i][1]);
            cell.addView(name, new LayoutParams(-1, -2));
            cell.addView(value, new LayoutParams(-1, -2));
            if (i == p.lit) {
                GradientDrawable on = new GradientDrawable();
                on.setColor(0x1FFFFFFF);
                on.setCornerRadius(px(12));
                on.setStroke(Math.max(1, px(1.2f)), 0x73FFFFFF);
                cell.setBackground(on);
            }
            cells.addView(cell, new LayoutParams(0, -2, 1f));
        }
    }
}
