package com.sidra.tv;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Adhkar and hadith on one sheet of glass. Three tabs: the morning's, the evening's, and the hadith of the day. On the
 * sheet, left and right go to the next one, OK counts a dhikr down, up and down read a long text on.
 */
public class AdhkarActivity extends AddonPage {
    private static final int HADITH = 2;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final TextView[] tabs = new TextView[3];
    private TextView body, under, hint;
    private ScrollView scroll;
    private Content.Dhikr[] all = new Content.Dhikr[0];
    private final List<Content.Dhikr> shown = new ArrayList<>();
    private int tab, at, left, asked;
    private Hadith.One hadith;
    private boolean explained;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        title(t("أذكار وأحاديث", "Adhkar and hadith"), null);
        LinearLayout row = row();
        String[] names = {t("أذكار الصباح", "Morning"), t("أذكار المساء", "Evening"), t("حديث اليوم", "Hadith of the day")};
        for (int i = 0; i < 3; i++) {
            final int n = i;
            tabs[i] = button(names[i], false, () -> choose(n));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(300), px(72));
            l.setMargins(px(10), 0, px(10), 0);
            row.addView(tabs[i], l);
        }
        LinearLayout.LayoutParams far = new LinearLayout.LayoutParams(px(340), px(72));
        far.setMargins(px(10), 0, px(10), 0);
        row.addView(button(t("كمّل على الموبايل", "Continue on the phone"), false,
                () -> startActivity(new android.content.Intent(this, BridgeActivity.class).putExtra("what", tab == HADITH ? "hadith" : "adhkar").putExtra("at", tab == HADITH ? at : tab == 1 ? 1 : 0))), far);
        add(row, -1, -2, 30);

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(px(60), px(34), px(60), px(26));
        sheet.setBackground(Glass.fill(SettingsLook.GLASS, px(44)));
        sheet.setFocusable(true);
        sheet.setOnFocusChangeListener((v, f) -> v.setBackground(Glass.fill(f ? 0x45FFFFFF : SettingsLook.GLASS, px(44))));
        sheet.setOnClickListener(v -> count());
        sheet.setOnKeyListener((v, k, e) -> {
            if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
                // the next one is to the left, as Arabic reads
                if (e.getAction() == KeyEvent.ACTION_DOWN) step((k == KeyEvent.KEYCODE_DPAD_LEFT) == ar ? 1 : -1);
                return true;
            }
            boolean down = k == KeyEvent.KEYCODE_DPAD_DOWN, up = k == KeyEvent.KEYCODE_DPAD_UP;
            if (down && scroll.canScrollVertically(1) || up && scroll.canScrollVertically(-1)) {
                if (e.getAction() == KeyEvent.ACTION_DOWN) scroll.smoothScrollBy(0, down ? px(190) : -px(190));
                return true;
            }
            return false;
        });
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        scroll.setFillViewport(true);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(40));
        body = text("", 44, 0xFFFFFFFF, Fonts.medium(this));
        body.setLineSpacing(0, 1.25f);
        body.setGravity(Gravity.CENTER);
        scroll.addView(body);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        under = text("", 26, 0xFFFFFFFF, Fonts.bold(this));
        LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(-1, -2);
        ul.topMargin = px(18);
        sheet.addView(under, ul);
        add(sheet, px(1500), px(650), 26);
        hint = text("", 21, 0xA8FFFFFF, Fonts.medium(this));
        add(hint, -2, -2, 18);

        // morning before noon, evening after
        choose(getIntent().getIntExtra("tab", Dates.morning(Place.calendar(this)) ? 0 : 1));
        sheet.post(sheet::requestFocus);
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            final Content.Dhikr[] got = Content.adhkar(app);
            main.post(() -> {
                all = got;
                if (tab != HADITH) choose(tab);
            });
        }).start();
    }

    private void choose(int n) {
        tab = n;
        at = 0;
        for (int i = 0; i < 3; i++) {
            tabs[i].setTag(i == n);
            paint(tabs[i], tabs[i].hasFocus(), i == n);
        }
        shown.clear();
        String when = n == 0 ? "morning" : "evening";
        for (Content.Dhikr d : all) if (d.when.equals(when) || d.when.equals("both")) shown.add(d);
        hint.setText(n == HADITH ? t("اضغط OK للشرح  ·  فوق وتحت للقراءة  ·  يمين ويسار لحديث آخر", "OK for the explanation  ·  up and down to read  ·  left and right for another")
                : t("اضغط OK للعدّ  ·  يمين ويسار للتنقل", "OK to count  ·  left and right for the next"));
        fill();
    }

    private void step(int by) {
        if (tab == HADITH) at = Math.max(0, at + by);
        else if (!shown.isEmpty()) at = Math.floorMod(at + by, shown.size());
        fill();
    }

    private void fill() {
        scroll.scrollTo(0, 0);
        final int ticket = ++asked;
        if (tab != HADITH) {
            if (shown.isEmpty()) { body.setText(""); under.setText(""); return; }
            Content.Dhikr d = shown.get(at);
            left = d.count;
            body.setTypeface(d.quran ? Fonts.quran(this) : Fonts.medium(this));
            body.setText(Content.numbered(this, d.text, d.quran));
            counted();
            return;
        }
        body.setTypeface(Fonts.medium(this));
        hadith = null;
        explained = false;
        body.setText(Hadith.kept(this) ? "" : t("جارٍ تنزيل الأحاديث لأول مرة (٢٫٥ ميجا)، وبعدها تعمل بدون إنترنت", "Fetching the hadiths once (2.5 MB); after that they work offline"));
        under.setText("");
        final android.content.Context app = getApplicationContext();
        final long day = Modes.today(this).toEpochDay();
        final int further = at;
        new Thread(() -> {
            Hadith.One got = null;
            try { got = Hadith.load(app, day, further); } catch (IOException ignored) { }
            final Hadith.One h = got;
            main.post(() -> {
                if (ticket != asked) return;
                if (h == null) {
                    body.setText(t("تعذّر تنزيل الأحاديث. تأكد من الإنترنت ثم اضغط OK", "The hadiths could not be fetched. Check the internet, then press OK"));
                    return;
                }
                hadith = h;
                body.setText(h.text);
                under.setText(L.digits(this, h.grade + " · " + h.attribution + "\nموسوعة الأحاديث النبوية · HadeethEnc.com · " + Hadith.VERSION));
            });
        }).start();
    }

    private void count() {
        if (tab == HADITH) {   // the text, or what it means
            if (hadith == null) { fill(); return; }
            if (hadith.explanation.isEmpty()) return;
            explained = !explained;
            scroll.scrollTo(0, 0);
            body.setText(explained ? hadith.explanation : hadith.text);
            return;
        }
        if (shown.isEmpty()) return;
        if (left > 0) left--;
        if (left == 0 && shown.get(at).count > 0) {
            counted();
            final int ticket = asked;
            main.postDelayed(() -> { if (ticket == asked) step(1); }, 600);
        } else counted();
    }

    private void counted() {
        Content.Dhikr d = shown.get(at);
        String times = left == 0 ? t("تم", "Done") : t("باقي " + left, left + " left");
        under.setText(L.digits(this, times + "     " + (at + 1) + " / " + shown.size() + (d.source.isEmpty() ? "" : "\n" + d.source)));
    }
}
