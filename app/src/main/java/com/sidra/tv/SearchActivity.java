package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Finding an app by a few letters, with a keyboard made for the remote. Arabic is matched loosely (hamzas, taa marbuta, harakat), the
 * well-known apps answer to their Arabic names, and one wrong letter is forgiven. It only lists what the current profile may see,
 * opening goes through the same PIN check as the home, and nothing typed is kept or sent anywhere.
 */
public class SearchActivity extends Activity {
    private static final String AR = "ابتثجحخدذرزسشصضطظعغفقكلمنهويةءىأإآئؤ", EN = "abcdefghijklmnopqrstuvwxyz";
    private static final String[][] NAMES = {
        {"youtube", "يوتيوب يوتوب"}, {"netflix", "نتفليكس نتفلكس"}, {"amazonvideo", "برايم امازون prime"}, {"shahid", "شاهد"},
        {"chrome", "كروم متصفح"}, {"vending", "متجر بلاي play"}, {"spotify", "سبوتيفاي"}, {"disney", "ديزني"}, {"facebook", "فيسبوك"},
        {"settings", "الاعدادات ضبط"}, {"tiktok", "تيك توك"}, {"watchit", "واتش ات"}, {"downloader", "داونلودر تحميل"},
    };

    private final StringBuilder typed = new StringBuilder();
    private List<AppRepo.App> apps;
    private boolean ar, arabicKeys;
    /** true when this page is for the person's name: two boxes, Arabic and English, typed with the same keyboard */
    private boolean naming;
    private boolean finding;   // looking for a setting, not an app
    private String[] nameKeys = {"name_ar", "name_en"};
    /** the same two boxes, for the words of the welcome screen */
    private boolean welcoming;
    private final String[] names = new String[2];
    private final TextView[] boxes = new TextView[2];
    private TextView hello;
    private int active;
    private float u;
    private TextView query, none;
    private LinearLayout keys, results;
    private ScrollView scroll;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }

    private TextView text(String s, float size, int color, android.graphics.Typeface face) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        v.setTextColor(color);
        v.setTypeface(face);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Scenes.guests(this) && Guard.hasPin(this)) { finish(); return; }   // no searching the apps while guests are here
        ar = arabicKeys = L.ar(this);
        welcoming = getIntent().getBooleanExtra("welcome", false);
        naming = welcoming || getIntent().getBooleanExtra("name", false);
        finding = getIntent().getBooleanExtra("settings", false);
        if (welcoming) nameKeys = getIntent().getIntExtra("line", 1) == 2 ? new String[] {"welcome2_ar", "welcome2_en"} : new String[] {"welcome_ar", "welcome_en"};
        if (naming) {
            for (int i = 0; i < 2; i++) names[i] = Prefs.get(this, nameKeys[i], "");
            active = ar ? 0 : 1;
            arabicKeys = active == 0;
            typed.append(names[active]);
        }
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        SettingsLook.background(this, root);

        LinearLayout page = new LinearLayout(this);
        page.setLayoutDirection(L.dir(this));
        page.setPadding(px(90), px(70), px(90), px(40));

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        query = text("", 36, 0xFFFFFFFF, Fonts.bold(this));
        query.setSingleLine(true);
        query.setBackground(Glass.fill(0x2EFFFFFF, px(40)));
        side.addView(query, new LinearLayout.LayoutParams(-1, px(92)));
        keys = new LinearLayout(this);
        keys.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(-1, -2);
        kl.topMargin = px(26);
        side.addView(keys, kl);
        page.addView(side, new LinearLayout.LayoutParams(px(600), -1));

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFocusable(false);   // only the apps in it take the focus; an empty panel must not swallow it
        scroll.setFadingEdgeLength(px(60));
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        results.setPadding(px(30), px(20), px(30), px(60));
        results.setClipChildren(false);
        results.setClipToPadding(false);
        scroll.addView(results);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(0, -1, 1f);
        rl.setMarginStart(px(40));
        page.addView(scroll, rl);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        if (naming) { query.setVisibility(View.GONE); fields(); }
        else if (!finding) apps = AppRepo.load(this, false);
        keyboard();
        show();
    }

    private void keyboard() {
        keys.removeAllViews();
        keys.setLayoutDirection(arabicKeys ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        String letters = arabicKeys ? AR : EN;
        LinearLayout row = null;
        View first = null;
        for (int i = 0; i < letters.length(); i++) {
            if (i % 6 == 0) {
                row = new LinearLayout(this);
                keys.addView(row);
            }
            final String ch = String.valueOf(letters.charAt(i));
            View k = key(row, ch, 100, () -> add(ch.charAt(0)));
            if (first == null) first = k;
        }
        LinearLayout tools = new LinearLayout(this);
        keys.addView(tools);
        key(tools, ar ? "مسافة" : "Space", 200, () -> { if (typed.length() > 0 && typed.length() < 30) typed.append(' '); show(); });
        key(tools, "⌫", 100, this::erase);
        key(tools, ar ? "مسح" : "Clear", 150, () -> { typed.setLength(0); show(); });
        if (!naming) key(tools, arabicKeys ? "EN" : "عربي", 150, () -> { arabicKeys = !arabicKeys; keyboard(); });
        else key(tools, ar ? "حفظ" : "Save", 150, this::saveNames);
        if (first != null) first.requestFocus();
    }

    private View key(LinearLayout row, String label, int width, Runnable press) {
        final TextView k = text(label, label.length() > 1 ? 24 : 34, 0xFFFFFFFF, Fonts.medium(this));
        k.setFocusable(true);
        k.setClickable(true);
        k.setBackground(Glass.fill(0x1FFFFFFF, px(18)));
        k.setOnFocusChangeListener((v, f) -> {
            k.setBackground(Glass.fill(f ? 0xFFFFFFFF : 0x1FFFFFFF, px(18)));
            k.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            k.animate().scaleX(f ? 1.08f : 1f).scaleY(f ? 1.08f : 1f).setDuration(120).start();
        });
        k.setOnClickListener(v -> press.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(width) - px(10), px(80));
        lp.setMargins(px(5), px(5), px(5), px(5));
        row.addView(k, lp);
        return k;
    }

    /** the two boxes, how the greeting will read, and Save */
    private void fields() {
        results.setPadding(px(60), px(30), px(60), px(40));
        String[] labels = ar ? new String[] {"اسمك بالعربي", "اسمك بالإنجلش"} : new String[] {"Your name in Arabic", "Your name in English"};
        if (welcoming) labels = ar ? new String[] {"النص بالعربي", "النص بالإنجلش"} : new String[] {"The line in Arabic", "The line in English"};
        for (int i = 0; i < 2; i++) {
            final int which = i;
            TextView label = text(labels[i], 28, Glass.SUB, Fonts.medium(this));
            label.setGravity(Gravity.START);
            label.setPadding(px(10), px(i == 0 ? 0 : 36), px(10), px(14));
            results.addView(label, new LinearLayout.LayoutParams(-1, -2));
            final TextView box = text("", 38, 0xFFFFFFFF, Fonts.bold(this));
            box.setSingleLine(true);
            box.setFocusable(true);
            box.setClickable(true);
            box.setOnFocusChangeListener((v, f) -> paintBoxes());
            box.setOnClickListener(v -> choose(which));
            boxes[i] = box;
            results.addView(box, new LinearLayout.LayoutParams(-1, px(104)));
        }
        hello = text("", 40, Glass.GOLD, Fonts.bold(this));
        hello.setPadding(0, px(56), 0, px(44));
        results.addView(hello, new LinearLayout.LayoutParams(-1, -2));
        if (welcoming) hello.setVisibility(View.INVISIBLE);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER);
        key(bar, ar ? "حفظ" : "Save", 330, this::saveNames);
        results.addView(bar, new LinearLayout.LayoutParams(-1, -2));
    }

    /** OK on a box: type into it, with the keyboard of its language */
    private void choose(int which) {
        names[active] = typed.toString();
        active = which;
        typed.setLength(0);
        typed.append(names[which]);
        arabicKeys = which == 0;
        keyboard();
        show();
    }

    private void paintBoxes() {
        for (int i = 0; i < 2; i++) {
            if (boxes[i] == null) continue;
            android.graphics.drawable.GradientDrawable g = Glass.fill(boxes[i].isFocused() ? 0x4DFFFFFF : 0x24FFFFFF, px(30));
            if (i == active && !boxes[i].isFocused()) g.setStroke(px(4), welcoming ? 0xB3FFFFFF : Glass.GOLD);
            boxes[i].setBackground(g);
            boxes[i].setForeground(boxes[i].isFocused() ? Glass.frame(px(30), px(8)) : null);
        }
    }

    private void saveNames() {
        names[active] = typed.toString();
        for (int i = 0; i < 2; i++) Prefs.put(this, nameKeys[i], names[i].trim());
        Prefs.bump(this);
        finish();
    }

    private void showNames() {
        names[active] = typed.toString();
        for (int i = 0; i < 2; i++) {
            boolean empty = names[i].isEmpty();
            boxes[i].setText(empty ? (i == 0 ? "اكتب هنا بالعربي" : "Type here in English") : names[i]);
            boxes[i].setAlpha(empty ? 0.6f : 1f);
        }
        paintBoxes();
        String name = names[ar ? 0 : 1].trim();
        if (name.isEmpty()) name = names[ar ? 1 : 0].trim();
        String morning = ar ? "صباح الخير" : "Good morning";
        hello.setText(name.isEmpty() ? morning : morning + (ar ? " يا " : ", ") + name);
    }

    private void add(int ch) {
        if (typed.length() >= (welcoming ? 40 : naming ? 18 : 30)) return;
        // a name starts each word with a capital
        if (naming && (typed.length() == 0 || typed.charAt(typed.length() - 1) == ' ')) ch = Character.toUpperCase(ch);
        typed.appendCodePoint(ch);
        show();
    }

    private void erase() { if (typed.length() > 0) typed.setLength(typed.length() - 1); show(); }

    /** a keyboard plugged into the TV, or the phone's, types here too */
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int ch = e.getUnicodeChar();
        boolean letter = ch > 0 && Character.isLetterOrDigit(ch);
        if (letter || e.getKeyCode() == KeyEvent.KEYCODE_DEL) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (!letter) erase();
                else add(ch);
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private static String plain(String s) {
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}|ـ", "");
        return n.replace('ى', 'ي').replace('ة', 'ه').replace('ٱ', 'ا').trim();
    }

    /** lower is better; -1 is not a match */
    static int score(String label, String pkg, String typed) {
        String q = plain(typed), name = plain(label), id = pkg.toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return 0;
        if (name.startsWith(q)) return 0;
        for (String w : name.split(" ")) if (w.startsWith(q)) return 1;
        if (name.contains(q)) return 2;
        String also = "";
        for (String[] n : NAMES) if (id.contains(n[0])) also += " " + n[0] + " " + n[1];
        if (plain(also).contains(q) || (q.length() > 2 && id.contains(q))) return 3;
        if (q.length() >= 4) for (String w : (name + " " + plain(also)).split(" ")) if (nearly(w, q)) return 4;
        return -1;
    }

    /** the start of the word is the typed text with one letter wrong, missing or extra */
    private static boolean nearly(String word, String q) {
        for (int len = q.length() - 1; len <= q.length() + 1; len++) {
            if (len > word.length() || len < 1) continue;
            String w = word.substring(0, len);
            int i = 0;
            while (i < w.length() && i < q.length() && w.charAt(i) == q.charAt(i)) i++;
            int skipW = w.length() >= q.length() ? 1 : 0, skipQ = q.length() >= w.length() ? 1 : 0;
            if (i == w.length() && i == q.length()) return true;
            if (w.substring(Math.min(w.length(), i + skipW)).equals(q.substring(Math.min(q.length(), i + skipQ)))) return true;
        }
        return false;
    }

    private void showSettings() {
        query.setText(typed.length() == 0 ? (ar ? "اكتب اسم الإعداد" : "Type a setting's name") : typed);
        query.setAlpha(typed.length() == 0 ? 0.55f : 1f);
        results.removeAllViews();
        scroll.scrollTo(0, 0);
        List<Integer> found = new ArrayList<>();
        for (int rank = 0; rank <= 4; rank++) for (int i = 0; i < SettingsIndex.ALL.length; i++) {
            SettingsIndex e = SettingsIndex.ALL[i];
            if (score(e.ar + " " + e.en + " " + e.also, "", typed.toString()) == rank) found.add(i);
        }
        if (found.isEmpty()) {
            none = text(ar ? "لا يوجد إعداد بهذا الاسم" : "No setting by that name", 30, Glass.SUB, Fonts.medium(this));
            none.setPadding(0, px(120), 0, 0);
            results.addView(none, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        for (final int i : found) {
            SettingsIndex e = SettingsIndex.ALL[i];
            String where = e.parent == null ? "" : "   ·   " + (ar ? e.parent : e.parentEn);
            final TextView t = text((ar ? e.ar : e.en) + where, 30, 0xFFFFFFFF, Fonts.medium(this));
            t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            t.setLayoutDirection(L.dir(this));
            t.setPadding(px(34), 0, px(34), 0);
            t.setFocusable(true);
            t.setClickable(true);
            t.setBackground(Glass.fill(0x24FFFFFF, px(40)));
            t.setOnFocusChangeListener((v, f) -> {
                t.setBackground(f ? SettingsLook.pill(true, px(40)) : Glass.fill(0x24FFFFFF, px(40)));
                t.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            });
            t.setOnClickListener(v -> { setResult(RESULT_OK, new Intent().putExtra("entry", i)); finish(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, px(80));
            lp.bottomMargin = px(12);
            results.addView(t, lp);
        }
    }

    private void show() {
        if (naming) { showNames(); return; }
        if (finding) { showSettings(); return; }
        query.setText(typed.length() == 0 ? (ar ? "اكتب اسم التطبيق" : "Type an app's name") : typed);
        query.setAlpha(typed.length() == 0 ? 0.55f : 1f);
        List<AppRepo.App> found = new ArrayList<>();
        for (int rank = 0; rank <= 4; rank++) for (AppRepo.App a : apps) if (score(a.label, a.pkg, typed.toString()) == rank) found.add(a);
        results.removeAllViews();
        scroll.scrollTo(0, 0);
        if (found.isEmpty()) {
            none = text(ar ? "لا يوجد تطبيق بهذا الاسم" : "No app by that name", 30, Glass.SUB, Fonts.medium(this));
            none.setPadding(0, px(120), 0, 0);
            results.addView(none, new LinearLayout.LayoutParams(-1, -2));
            return;
        }
        LinearLayout row = null;
        for (int i = 0; i < found.size() && i < (typed.length() == 0 ? 12 : 30); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setLayoutDirection(L.dir(this));
                row.setClipChildren(false);
                row.setClipToPadding(false);
                row.setPadding(0, px(16), 0, px(16));
                results.addView(row);
            }
            final AppRepo.App a = found.get(i);
            final AppTile t = new AppTile(this, a, px(300), px(170), false);
            t.setOnFocusChangeListener((v, f) -> t.focused(f));
            t.setOnClickListener(v -> {
                if (a.pkg.equals(getPackageName())) startActivity(new Intent(this, SettingsActivity.class));
                else Guard.open(this, a.pkg, a.launch());
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(300), px(170));
            lp.setMarginEnd(px(34));
            row.addView(t, lp);
        }
    }
}
