package com.sidra.tv;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;

/**
 * A story of the Quran, written out, as Ibn Kathir tells it in «قصص الأنبياء» or «البداية والنهاية» (long out of copyright, the text
 * as Arabic Wikisource has it); any story can also be read ayah by ayah with «المختصر في التفسير». Nothing is in our own
 * words, and the recitation is one press away, in the Mushaf.
 */
public class StoryActivity extends AddonPage {
    private static final int TAFSIR = 1;   // المختصر

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        final int surah = getIntent().getIntExtra("surah", 105), from = getIntent().getIntExtra("from", 1), to = getIntent().getIntExtra("to", 5);
        final String name = getIntent().getStringExtra("name"), id = getIntent().getStringExtra("id");
        final org.json.JSONArray chapters = getIntent().getBooleanExtra("ayat", false) ? null : told(id);
        column.setClipChildren(true);
        final boolean history = chapters != null && inHistory(id);
        title(name == null ? t("قصص القرآن", "Stories of the Quran") : name, L.digits(this, chapters != null
                ? history ? t("من «البداية والنهاية» للإمام ابن كثير · عن ويكي مصدر", "From Ibn Kathir's al-Bidaya wan-Nihaya, via Wikisource (Arabic)")
                        : t("من «قصص الأنبياء» للإمام ابن كثير · عن ويكي مصدر", "From Ibn Kathir's Stories of the Prophets, via Wikisource (Arabic)")
                : t("الشرح من «المختصر في التفسير»، مركز تفسير · عبر QuranEnc.com", "Explained by al-Mukhtasar fi al-Tafsir, Tafsir Center, via QuranEnc.com (Arabic)")));

        final TextView listen = button(t("استمع من المصحف", "Listen in the Mushaf"), true, () -> startActivity(new Intent(this, MushafActivity.class)
                .putExtra("surah", surah).putExtra("from", from).putExtra("to", to).putExtra("listen", true)));
        LinearLayout ways = row();
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(px(440), px(68));
        wl.setMargins(px(10), 0, px(10), 0);
        ways.addView(listen, wl);
        if (told(id) != null) {
            LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(px(440), px(68));
            ol.setMargins(px(10), 0, px(10), 0);
            ways.addView(button(chapters != null ? t("الآيات وتفسيرها", "The ayat, explained") : t("القصة كما رواها ابن كثير", "As Ibn Kathir tells it"), false, () -> {
                getIntent().putExtra("ayat", chapters != null);
                recreate();
            }), ol);
        }
        add(ways, -1, -2, 20);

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

        if (chapters != null) {
            tell(words, chapters);
            listen.post(listen::requestFocus);
            return;
        }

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

    private org.json.JSONObject book;

    /** the chapters of Ibn Kathir that tell this story, or null when his book of the prophets does not */
    private org.json.JSONArray told(String id) {
        if (id == null) return null;
        try {
            if (book == null) {
                try (java.io.InputStream in = getAssets().open("stories/kathir.json")) {
                    java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
                    byte[] b = new byte[16384];
                    for (int n; (n = in.read(b)) > 0; ) all.write(b, 0, n);
                    book = new org.json.JSONObject(all.toString("UTF-8"));
                }
            }
            return book.getJSONObject("stories").optJSONArray(id);
        } catch (IOException | org.json.JSONException e) { return null; }
    }

    /** the stories his book of the prophets does not hold, taken from his history */
    private boolean inHistory(String id) {
        org.json.JSONArray all = book.optJSONArray("bidaya");
        for (int i = 0; all != null && i < all.length(); i++) if (all.optString(i).equals(id)) return true;
        return false;
    }

    /** pieces small enough that each press of the arrow moves the reader on by less than a screen */
    private static final int PIECE = 520;

    private void tell(final LinearLayout words, org.json.JSONArray chapters) {
        final java.util.ArrayList<Object[]> pieces = new java.util.ArrayList<>();   // {text, is a heading}
        try {
            for (int c = 0; c < chapters.length(); c++) {
                org.json.JSONObject chapter = book.getJSONObject("chapters").getJSONObject(chapters.getString(c));
                pieces.add(new Object[] {chapter.getString("h"), true});
                org.json.JSONArray all = chapter.getJSONArray("p");
                for (int i = 0; i < all.length(); i++) {
                    String left = all.getString(i);
                    while (left.length() > PIECE) {   // cut after a sentence, else between words; not a letter is changed
                        int cut = left.lastIndexOf('.', PIECE);
                        if (cut < PIECE / 3) cut = left.lastIndexOf(' ', PIECE);
                        if (cut < 1) break;
                        pieces.add(new Object[] {left.substring(0, cut + 1).trim(), false});
                        left = left.substring(cut + 1).trim();
                    }
                    if (!left.isEmpty()) pieces.add(new Object[] {left, false});
                }
            }
        } catch (org.json.JSONException ignored) { }
        // a long story is laid out a little at a time, so the page opens at once
        new Runnable() {
            int next;
            @Override public void run() {
                if (isDestroyed()) return;
                for (int n = 0; n < 12 && next < pieces.size(); n++, next++)
                    words.addView(piece((String) pieces.get(next)[0], (Boolean) pieces.get(next)[1]), wide());
                if (next < pieces.size()) words.postDelayed(this, 30);
            }
        }.run();
    }

    private View piece(String said, boolean heading) {
        TextView t = text(said, heading ? 38 : 31, 0xF2FFFFFF, heading ? Fonts.bold(this) : Fonts.medium(this));
        t.setGravity(Gravity.START);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setLineSpacing(0, 1.35f);
        t.setPadding(px(48), px(20), px(48), px(20));
        t.setFocusable(true);
        final android.graphics.drawable.GradientDrawable glass = new android.graphics.drawable.GradientDrawable();
        glass.setCornerRadius(px(30));
        glass.setColor(0x18FFFFFF);
        t.setBackground(glass);
        t.setOnFocusChangeListener((v, on) -> {
            glass.setColor(on ? 0x34FFFFFF : 0x18FFFFFF);
            glass.setStroke(on ? px(3) : 0, 0x99FFFFFF);
        });
        return t;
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
        // the ayah's number inside its ornament, as in the Mushaf, whichever digits the app is set to
        StringBuilder end = new StringBuilder();
        for (char d : String.valueOf(number).toCharArray()) end.append((char) ('\u0660' + d - '0'));
        TextView quran = text("", 46, 0xFFFFFFFF, mushaf.khatt);
        quran.setText(Content.numbered(this, ayah.replace(" ", "\u2002") + "\u2002" + end, true));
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
