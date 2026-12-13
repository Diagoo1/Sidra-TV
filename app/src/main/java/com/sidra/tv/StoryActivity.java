package com.sidra.tv;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;

/**
 * A story of the Quran, written out: each ayah as the Mushaf has it and under it its explanation from «المختصر في التفسير».
 * Nothing is retold in our own words; the recitation is one press away, in the Mushaf.
 */
public class StoryActivity extends AddonPage {
    private static final int TAFSIR = 1;   // المختصر

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        final int surah = getIntent().getIntExtra("surah", 105), from = getIntent().getIntExtra("from", 1), to = getIntent().getIntExtra("to", 5);
        String name = getIntent().getStringExtra("name");
        column.setClipChildren(true);
        title(name == null ? t("قصص القرآن", "Stories of the Quran") : name,
                L.digits(this, t("الشرح من «المختصر في التفسير»، مركز تفسير · عبر QuranEnc.com", "Explained by al-Mukhtasar fi al-Tafsir, Tafsir Center, via QuranEnc.com (Arabic)")));

        final TextView listen = button(t("استمع من المصحف", "Listen in the Mushaf"), true, () -> startActivity(new Intent(this, MushafActivity.class)
                .putExtra("surah", surah).putExtra("from", from).putExtra("to", to).putExtra("listen", true)));
        add(listen, px(440), px(68), 20);

        final LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setGravity(Gravity.CENTER_HORIZONTAL);
        words.setPadding(0, px(10), 0, px(60));
        android.widget.ScrollView down = new android.widget.ScrollView(this);
        down.setVerticalScrollBarEnabled(false);
        down.setVerticalFadingEdgeEnabled(true);
        down.setFadingEdgeLength(px(50));
        down.addView(words, new android.widget.FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(1400), 0, 1f);
        l.topMargin = px(14);
        column.addView(down, l);

        final TextView wait = text(t("لحظة…", "One moment…"), 28, 0xC8FFFFFF, Fonts.medium(this));
        words.addView(wait);
        listen.post(listen::requestFocus);

        new Thread(() -> {
            try {
                final Mushaf mushaf = new Mushaf(getApplicationContext());
                final String[] ayat = new String[to - from + 1];
                for (int a = from; a <= to; a++) ayat[a - from] = mushaf.ayahText(surah * 1000 + a);
                Tafsir.Sura said = null;
                try { said = Tafsir.load(getApplicationContext(), TAFSIR, surah); } catch (IOException ignored) { }
                final String[] explained = said == null ? null : said.ayat;
                final String version = said == null ? "" : said.version;
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    words.removeView(wait);
                    // the source asks that its version be named with its words
                    if (!version.isEmpty()) words.addView(text(t("نسخة الشرح ", "Explanation version ") + version, 20, 0x99FFFFFF, Fonts.medium(this)));
                    if (explained == null) words.addView(text(t("الشرح يحتاج إنترنت أول مرة. الآيات تحت.", "The explanation needs the internet the first time. The ayat are below."), 26, 0xFFFFFFFF, Fonts.medium(this)));
                    for (int a = from; a <= to; a++)
                        words.addView(block(mushaf, ayat[a - from], a, explained != null && a < explained.length ? explained[a] : null), wide());
                });
            } catch (IOException e) {
                runOnUiThread(() -> wait.setText(t("تعذّر فتح المصحف", "The Mushaf could not be opened")));
            }
        }).start();
    }

    private LinearLayout.LayoutParams wide() {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = px(16);
        return l;
    }

    /** one ayah and its explanation on a sheet of glass; it takes the focus, so the remote's arrows walk down the story */
    private View block(Mushaf mushaf, String ayah, int number, String explanation) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setPadding(px(48), px(24), px(48), px(28));
        TextView quran = text(ayah.replace(" ", "\u2002") + "\u2002﴿" + L.digits(this, String.valueOf(number)) + "﴾", 46, 0xFFFFFFFF, mushaf.khatt);
        quran.setGravity(Gravity.START);
        quran.setTextDirection(View.TEXT_DIRECTION_RTL);
        quran.setLineSpacing(0, 1.25f);
        card.addView(quran, new LinearLayout.LayoutParams(-1, -2));
        if (explanation != null && !explanation.isEmpty()) {
            TextView plain = text(explanation, 29, 0xDCFFFFFF, Fonts.medium(this));
            plain.setGravity(Gravity.START);
            plain.setTextDirection(View.TEXT_DIRECTION_RTL);
            plain.setLineSpacing(0, 1.35f);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
            l.topMargin = px(14);
            card.addView(plain, l);
        }
        card.setFocusable(true);
        final android.graphics.drawable.GradientDrawable glass = new android.graphics.drawable.GradientDrawable();
        glass.setCornerRadius(px(34));
        glass.setColor(0x1CFFFFFF);
        card.setBackground(glass);
        card.setOnFocusChangeListener((v, on) -> {
            glass.setColor(on ? 0x38FFFFFF : 0x1CFFFFFF);
            glass.setStroke(on ? px(3) : 0, 0x99FFFFFF);
        });
        return card;
    }
}
