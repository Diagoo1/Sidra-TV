package com.sidra.tv;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;

/**
 * The sheet of glass that stands beside the book with the meaning of the chosen ayah. It takes no focus of its own:
 * the activity hands it the remote's keys (up and down read on, OK goes from one tab to the next).
 */
final class TafsirPanel extends GlassCard {
    /** short names for the tabs; the full ones stand under the text */
    private static final String[] TABS = {"الميسر", "المختصر", "معاني الكلمات"};
    private final float u;
    private final TextView title, body, credit;
    private final TextView[] tabs = new TextView[Tafsir.KEYS.length];
    private final ScrollView scroll;
    private final Handler main = new Handler(Looper.getMainLooper());
    private int which, key, asked;
    private String name = "";
    private Tafsir.Sura held;
    private int heldSurah, heldWhich = -1;

    TafsirPanel(Context c, float u) {
        super(c, 48 * u);
        this.u = u;
        photo = false;
        tintColor = SettingsLook.GLASS;
        setOrientation(VERTICAL);
        setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setPadding(px(38), px(30), px(38), px(22));
        which = "1".equals(Prefs.get(c, "mushaf_tafsir", "0")) ? 1 : 0;

        title = text(Fonts.bold(c), 34, 0xFFFFFFFF);
        title.setGravity(Gravity.CENTER);
        addView(title, new LayoutParams(-1, -2));
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < tabs.length; i++) {
            tabs[i] = text(Fonts.bold(c), 22, 0xFFFFFFFF);
            tabs[i].setText(TABS[i]);
            tabs[i].setSingleLine(true);
            tabs[i].setGravity(Gravity.CENTER);
            tabs[i].setPadding(px(26), 0, px(26), px(4));
            row.addView(tabs[i], new LinearLayout.LayoutParams(-2, px(54)));
        }
        LayoutParams rl = new LayoutParams(-1, -2);
        rl.topMargin = px(12);
        addView(row, rl);
        addView(rule());

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(40));
        scroll.setFocusable(false);
        body = text(Fonts.medium(c), 33, 0xFFFFFFFF);
        body.setShadowLayer(px(3),0,px(1),0x99000000);
        body.setLineSpacing(0, 1.12f);
        body.setPadding(0, px(8), 0, px(24));
        scroll.addView(body);
        addView(scroll, new LayoutParams(-1, 0, 1f));
        addView(rule());

        credit = text(Fonts.medium(c), 17, 0xE6FFFFFF);
        credit.setGravity(Gravity.CENTER);
        addView(credit, new LayoutParams(-1, -2));
        TextView keys = text(Fonts.bold(c), 18, 0xE6FFFFFF);
        keys.setText("▲▼ قراءة     ◄ ► الآية     OK التبويب التالي");
        keys.setGravity(Gravity.CENTER);
        LayoutParams kl = new LayoutParams(-1, -2);
        kl.topMargin = px(8);
        addView(keys, kl);
        tabs();
    }

    private int px(float v) { return Math.round(v * u); }

    private TextView text(android.graphics.Typeface face, float size, int colour) {
        TextView t = new TextView(getContext());
        t.setTypeface(face);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(colour);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        return t;
    }

    private View rule() {
        View v = new View(getContext());
        v.setBackgroundColor(0x33FFFFFF);
        LayoutParams l = new LayoutParams(-1, Math.max(1, px(1.5f)));
        l.setMargins(0, px(16), 0, px(12));
        v.setLayoutParams(l);
        return v;
    }

    private void tabs() {
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setBackground(i == which ? SettingsLook.pill(true, px(27)) : null);
            tabs[i].setTextColor(i == which ? SettingsLook.INK : 0xE6FFFFFF);
        }
    }

    /** the meaning of this ayah (surah * 1000 + ayah) */
    void show(int ayah, String heading) {
        key = ayah;
        name = heading;
        title.setText(heading);
        fill();
    }

    /** from one tab to the next */
    void other() {
        which = (which + 1) % tabs.length;
        if (which != Tafsir.WORDS) Prefs.put(getContext(), "mushaf_tafsir", String.valueOf(which));
        tabs();
        fill();
    }

    /** opens on the tafsir the reader last read */
    void tafsir() {
        which = "1".equals(Prefs.get(getContext(), "mushaf_tafsir", "0")) ? 1 : 0;
        tabs();
    }

    /** opens on the meanings of the words */
    void words() {
        which = Tafsir.WORDS;
        tabs();
    }

    void read(int way) { scroll.smoothScrollBy(0, way * px(210)); }

    private void fill() {
        final int surah = key / 1000, from = which, ticket = ++asked;
        if (held != null && heldSurah == surah && heldWhich == from) {
            put(held);
            return;
        }
        body.setText("جارٍ التحميل…");
        credit.setText("");
        final Context c = getContext().getApplicationContext();
        new Thread(() -> {
            Tafsir.Sura got = null;
            try { got = Tafsir.load(c, from, surah); } catch (IOException ignored) { }
            final Tafsir.Sura s = got;
            main.post(() -> {
                if (ticket != asked) return;
                if (s == null) {
                    body.setText("تعذّر التحميل. تأكد من الإنترنت، ثم ارجع وافتحه من جديد.");
                    return;
                }
                held = s;
                heldSurah = surah;
                heldWhich = from;
                put(s);
            });
        }, "tafsir").start();
    }

    /** each line is "word: meaning"; the word is set bolder, not a letter changed */
    private static CharSequence marked(String text) {
        android.text.SpannableString all = new android.text.SpannableString(text);
        for (int from = 0; from < text.length(); ) {
            int end = text.indexOf('\n', from);
            if (end < 0) end = text.length();
            int colon = text.indexOf(':', from);
            if (colon > from && colon < end) {
                all.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), from, colon + 1, 0);
                all.setSpan(new android.text.style.ForegroundColorSpan(0xFFFFFFFF), from, colon + 1, 0);
                all.setSpan(new android.text.style.RelativeSizeSpan(1.12f), from, colon + 1, 0);
                if (colon + 1 < end) all.setSpan(new android.text.style.ForegroundColorSpan(0xCCFFFFFF), colon + 1, end, 0);
            }
            from = end + 1;
        }
        return all;
    }

    private void put(Tafsir.Sura s) {
        int a = key % 1000;
        String text = a < s.ayat.length && s.ayat[a] != null ? s.ayat[a] : "";
        if (which == Tafsir.WORDS) body.setText(text.trim().isEmpty() ? "لا توجد في هذه الآية كلمات يشرحها «السراج»." : marked(text));
        else body.setText(text.isEmpty() ? "لا يوجد تفسير لهذه الآية" : text);
        scroll.scrollTo(0, 0);
        credit.setText(Tafsir.NAMES[which] + " · " + Tafsir.PUBLISHERS[which] + "\nالمصدر: QuranEnc.com · الإصدار " + L.digits(getContext(), s.version));
    }
}
