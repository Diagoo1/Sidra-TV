package com.sidra.tv;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.Formatter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** The Quran without the internet: OK on a surah brings it to the television; OK again plays it; a long press removes it. */
public class OfflineQuranActivity extends AddonPage {
    private static final int ACROSS = 5;
    private final TextView[] surahs = new TextView[115];
    private String[] names;
    private String server = "";
    private TextView reciter, hint;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        names = Reciters.surahNames(this);
        title(t("القرآن بدون نت", "Quran offline"), t("نزّل السورة مرة واحدة، واسمعها في أي وقت بدون إنترنت", "Fetch a surah once and hear it any time without the internet"));
        LinearLayout top = row();
        reciter = button("", false, () -> startActivity(new Intent(this, SettingsActivity.class).putExtra("page", "quran")));
        top.addView(reciter, new LinearLayout.LayoutParams(-2, px(72)));
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, px(72));
        l.setMarginStart(px(20));
        top.addView(button(t("نزّل جزء عمّ كله", "Fetch all of Juz Amma"), false, () -> {
            for (int s = 78; s <= 114; s++) OfflineQuran.fetch(this, server, s);
        }), l);
        add(top, -1, -2, 26);

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, px(14), 0, px(30));
        grid.setClipChildren(false);
        LinearLayout line = null;
        for (int s = 1; s <= names.length; s++) {
            if ((s - 1) % ACROSS == 0) {
                line = new LinearLayout(this);
                line.setLayoutDirection(L.dir(this));
                line.setClipChildren(false);
                grid.addView(line);
            }
            final int n = s;
            surahs[s] = button("", false, () -> press(n));
            surahs[s].setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 24 * u);
            surahs[s].setLineSpacing(0, 1.05f);
            surahs[s].setPadding(px(8), 0, px(8), px(4));
            surahs[s].setOnLongClickListener(v -> { remove(n); return true; });
            LinearLayout.LayoutParams c = new LinearLayout.LayoutParams(px(300), px(104));
            c.setMargins(px(9), px(9), px(9), px(9));
            line.addView(surahs[s], c);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(30));
        LinearLayout middle = new LinearLayout(this);
        middle.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        middle.addView(grid, new LinearLayout.LayoutParams(-2, -2));
        scroll.addView(middle);
        column.addView(boxed(scroll), new LinearLayout.LayoutParams(-1, 0, 1f));
        hint = text("", 21, 0xA8FFFFFF, Fonts.medium(this));
        add(hint, -2, -2, 10);
        ((LinearLayout.LayoutParams) hint.getLayoutParams()).bottomMargin = px(24);
        if (surahs[1] != null) surahs[1].post(surahs[1]::requestFocus);
    }

    private void press(int s) {
        if (OfflineQuran.progress(this, server, s) != null) return;
        if (!OfflineQuran.has(this, server, s)) {
            OfflineQuran.fetch(this, server, s);
        } else if (QuranPlayer.playing == s) {
            QuranPlayer.stop(this);
        } else {
            Prefs.put(this, "surah", String.valueOf(s));
            QuranPlayer.start(this, s);
        }
        column.postDelayed(this::paintAll, 500);
    }

    private void remove(int s) {
        if (!OfflineQuran.has(this, server, s)) return;
        if (QuranPlayer.playing == s) QuranPlayer.stop(this);
        if (OfflineQuran.file(this, server, s).delete()) Toast.makeText(this, t("حُذفت من التلفزيون", "Removed from the TV"), Toast.LENGTH_SHORT).show();
        paintAll();
    }

    private void paintAll() {
        long size = 0;
        int count = 0;
        for (int s = 1; s <= names.length; s++) {
            boolean kept = OfflineQuran.has(this, server, s);
            Integer coming = OfflineQuran.progress(this, server, s);
            if (kept) {
                count++;
                size += OfflineQuran.file(this, server, s).length();
            }
            String state = coming != null ? (coming < 0 ? t("في الانتظار", "Waiting") : t("يُنزَّل " + coming + "٪", "Fetching " + coming + "%"))
                    : kept ? (QuranPlayer.playing == s ? t("تُتلى الآن", "Playing") : t("على التلفزيون", "On the TV")) : t("تنزيل", "Fetch");
            surahs[s].setText(L.digits(this, s + ". " + names[s - 1] + "\n" + state));
            surahs[s].setTag(kept);
            paint(surahs[s], surahs[s].hasFocus(), kept);
        }
        String problem = OfflineQuran.failed.equals("room") ? t("المساحة على التلفزيون لا تكفي", "Not enough room on the TV")
                : OfflineQuran.failed.equals("net") ? t("تعذّر التنزيل، تأكد من الإنترنت", "Could not fetch. Check the internet") : null;
        hint.setText(L.digits(this, problem != null ? problem
                : t("على التلفزيون: " + count + " سورة · " + Formatter.formatShortFileSize(this, size) + "     ضغطة مطوّلة على السورة تحذفها",
                "On the TV: " + count + " · " + Formatter.formatShortFileSize(this, size) + "     Hold OK on a surah to remove it")));
    }

    @Override protected void onResume() {
        super.onResume();
        // no reciter chosen yet: the first of the list
        if (Prefs.get(this, "reciter_server", "").isEmpty()) {
            List<Reciters.Reciter> all = Reciters.load(this);
            if (!all.isEmpty()) {
                Prefs.put(this, "reciter_id", all.get(0).id);
                Prefs.put(this, "reciter_name", all.get(0).name);
                Prefs.put(this, "reciter_server", all.get(0).server);
            }
        }
        server = Prefs.get(this, "reciter_server", "");
        reciter.setText(t("القارئ: ", "Reciter: ") + Prefs.get(this, "reciter_name", ""));
        OfflineQuran.watcher = this::paintAll;
        paintAll();
    }

    @Override protected void onPause() {
        OfflineQuran.watcher = null;
        super.onPause();
    }
}
