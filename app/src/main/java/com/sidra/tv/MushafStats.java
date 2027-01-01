package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;

/** The reading in numbers, on the index's own paper: the day's, the week's and the month's ayat, and a bar for each hour or day. */
final class MushafStats extends LinearLayout {
    private final MushafIndex on;
    private final boolean ar;
    private final TextView[] tabs = new TextView[3];
    private final Chart chart;
    private int span = ReadLog.WEEK;

    MushafStats(Context c, MushafIndex on) {
        super(c);
        this.on = on;
        ar = L.ar(c);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setPadding(0, on.px(46), 0, on.px(56));
        setClipChildren(false);

        TextView head = on.text(Fonts.bold(c), 44, on.titles);
        head.setText(ar ? "إحصائيات القراءة" : "Reading statistics");
        addView(head, new LayoutParams(-2, -2));

        int[][] month = ReadLog.bars(c, ReadLog.MONTH), week = ReadLog.bars(c, ReadLog.WEEK);
        LinearLayout row = row();
        tile(row, month[29][0], ar ? "آيات اليوم" : "Ayat today");
        tile(row, ReadLog.sum(week, 0), ar ? "آيات آخر 7 أيام" : "Ayat in the last 7 days");
        tile(row, ReadLog.sum(month, 0), ar ? "آيات آخر 30 يومًا" : "Ayat in the last 30 days");
        tile(row, ReadLog.streak(c), ar ? "أيام القراءة المتتالية" : "Reading days in a row");

        String[] names = ar ? new String[] {"اليوم", "الأسبوع", "الشهر"} : new String[] {"Day", "Week", "Month"};
        row = row();
        for (int i = 0; i < 3; i++) {
            final int at = i;
            TextView t = tabs[i] = on.text(Fonts.bold(c), 25, on.titles);
            t.setText(names[i]);
            t.setFocusable(true);
            t.setClickable(true);
            on.raise(t);
            t.setOnFocusChangeListener((v, f) -> {
                if (f) show(at);
                else paint();
            });
            t.setOnClickListener(v -> show(at));
            LayoutParams l = new LayoutParams(on.px(250), on.px(58));
            l.setMargins(on.px(10), 0, on.px(10), 0);
            row.addView(t, l);
        }

        chart = new Chart(c);
        LayoutParams l = new LayoutParams(on.px(1560), 0, 1f);
        l.topMargin = on.px(20);
        addView(chart, l);
        show(span);
    }

    void ready() { tabs[span].requestFocus(); }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(getContext());
        r.setClipChildren(false);
        LayoutParams l = new LayoutParams(-2, -2);
        l.topMargin = on.px(18);
        addView(r, l);
        return r;
    }

    private void tile(LinearLayout row, int value, String name) {
        LinearLayout t = new LinearLayout(getContext());
        t.setOrientation(VERTICAL);
        t.setGravity(Gravity.CENTER);
        t.setBackground(on.plate(on.look.light ? 0x80FFFCF2 : 0x14FFFFFF, on.look.gold & 0xFFFFFF | 0x80000000, 1.3f));
        TextView number = on.text(Fonts.bold(getContext()), 52, on.look.ink), label = on.text(Fonts.medium(getContext()), 23, on.look.ink);
        number.setText(L.digits(getContext(), String.valueOf(value)));
        label.setText(L.digits(getContext(), name));
        t.addView(number, new LayoutParams(-1, on.px(76)));
        t.addView(label, new LayoutParams(-1, on.px(44)));
        LayoutParams l = new LayoutParams(on.px(372), on.px(140));
        l.setMargins(on.px(12), 0, on.px(12), 0);
        row.addView(t, l);
    }

    private void show(int which) {
        span = which;
        chart.set(which);
        paint();
    }

    private void paint() {
        for (int i = 0; i < 3; i++) {
            boolean it = i == span, here = tabs[i].isFocused();
            tabs[i].setBackground(on.plate(it ? on.accent : 0, here ? on.deepGold() : on.look.gold, here ? 5 : 1.5f));
            tabs[i].setTextColor(it ? on.onAccent : on.titles);
            on.lift(tabs[i], here);
        }
    }

    /** what was heard stands on what was read; in Arabic the days run from the right */
    private final class Chart extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // told apart by every kind of colour sight, on all seven papers
        private final int[] colours = on.look.light ? new int[] {0xFF0F7A5A, 0xFFAB7419} : new int[] {0xFF2FA583, 0xFFC48A2C};
        private int[][] bars;
        private int now, most;
        private String[] names;

        Chart(Context c) {
            super(c);
            setBackground(on.plate(on.look.light ? 0x80FFFCF2 : 0x14FFFFFF, on.look.gold & 0xFFFFFF | 0x80000000, 1.3f));
        }

        void set(int which) {
            bars = ReadLog.bars(getContext(), which);
            now = which == ReadLog.DAY ? java.time.LocalTime.now().getHour() : bars.length - 1;
            most = 0;
            for (int[] b : bars) most = Math.max(most, b[0] + b[1]);
            names = new String[bars.length];
            LocalDate today = LocalDate.now();
            for (int i = 0; i < names.length; i++) {
                LocalDate d = today.minusDays(names.length - 1 - i);
                if (which == ReadLog.WEEK) names[i] = d.getDayOfWeek().getDisplayName(TextStyle.FULL, ar ? new Locale("ar") : Locale.ENGLISH);
                else if (which == ReadLog.MONTH) names[i] = (names.length - 1 - i) % 5 == 0 ? d.getDayOfMonth() + "/" + d.getMonthValue() : null;
                else names[i] = i % 3 == 0 ? (i % 12 == 0 ? 12 : i % 12) + (i < 12 ? (ar ? " ص" : " am") : ar ? " م" : " pm") : null;
            }
            setContentDescription(legend(0) + "، " + legend(1));
            invalidate();
        }

        private String legend(int which) {
            return L.digits(getContext(), (which == 0 ? (ar ? "قراءة: " : "Read: ") : ar ? "استماع: " : "Heard: ") + ReadLog.sum(bars, which));
        }

        private void word(Canvas c, String s, float x, float y, float size, boolean bold, Paint.Align side) {
            p.setColor(on.look.ink);
            p.setTypeface(bold ? Fonts.bold(getContext()) : Fonts.medium(getContext()));
            p.setTextSize(size * on.u * Fonts.k);
            p.setTextAlign(side);
            c.drawText(L.digits(getContext(), s), x, y, p);
        }

        @Override protected void onDraw(Canvas c) {
            float u = on.u, w = getWidth(), h = getHeight(), side = 44 * u;
            if (most == 0) {
                word(c, ar ? "لا توجد قراءة مسجّلة في هذه المدة" : "Nothing was recorded in this time", w / 2, h / 2 - 8 * u, 30, true, Paint.Align.CENTER);
                word(c, ar ? "اقرأ في المصحف أو استمع، ويظهر العدد هنا" : "Read or listen in the Mushaf and it shows here", w / 2, h / 2 + 40 * u, 24, false, Paint.Align.CENTER);
                return;
            }
            float x = ar ? w - side : side, way = ar ? -1 : 1;
            for (int i = 0; i < 2; i++) {
                p.setColor(colours[i]);
                c.drawCircle(x + way * 10 * u, 44 * u, 10 * u, p);
                word(c, legend(i), x + way * 32 * u, 53 * u, 24, true, ar ? Paint.Align.RIGHT : Paint.Align.LEFT);
                x += way * (p.measureText(legend(i)) + 80 * u);
            }
            float base = h - 66 * u, top = 124 * u, slot = (w - 2 * side) / bars.length, wide = Math.min(slot * .62f, 84 * u);
            for (int i = 0; i < bars.length; i++) {
                float mid = ar ? w - side - (i + .5f) * slot : side + (i + .5f) * slot;
                if (i == now) {
                    p.setColor(on.look.gold & 0xFFFFFF | 0x2E000000);
                    c.drawRoundRect(mid - slot * .47f, top - 44 * u, mid + slot * .47f, h - 14 * u, 12 * u, 12 * u, p);
                }
                int all = bars[i][0] + bars[i][1];
                float y = base;
                for (int k = 0; k < 2; k++) {
                    if (bars[i][k] == 0) continue;
                    float tall = Math.max(4 * u, (base - top) * bars[i][k] / most);
                    boolean last = k == 1 || bars[i][1] == 0;
                    float r = last ? Math.min(6 * u, tall) : 0;
                    Path bar = new Path();
                    bar.addRoundRect(new RectF(mid - wide / 2, y - tall, mid + wide / 2, y), new float[] {r, r, r, r, 0, 0, 0, 0}, Path.Direction.CW);
                    p.setColor(colours[k]);
                    c.drawPath(bar, p);
                    y -= tall + 3 * u;
                }
                if (all > 0 && (bars.length == 7 || all == most || i == now)) word(c, String.valueOf(all), mid, y - 8 * u, bars.length == 7 ? 26 : 21, true, Paint.Align.CENTER);
                if (names[i] != null) word(c, names[i], mid, h - 28 * u, bars.length == 7 ? 23 : 19, i == now, Paint.Align.CENTER);
            }
            p.setColor(on.look.ink & 0xFFFFFF | 0x59000000);
            c.drawRect(side, base, w - side, base + Math.max(1, 1.5f * u), p);
        }
    }
}
