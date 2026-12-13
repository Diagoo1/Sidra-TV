package com.sidra.tv;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;

/**
 * «نتعلم معًا»: short written pages turned with the remote. The texts are in assets/learn.json: the hadiths as HadeethEnc words
 * them, the ayat taken from the Mushaf itself. Not reviewed yet, and each page says so.
 */
public class LearnActivity extends AddonPage {
    private JSONArray topics;
    private JSONArray pages;   // of the open topic; null on the list of topics
    private int at, topic;
    private Mushaf mushaf;
    private Typeface quran;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try (InputStream in = getAssets().open("learn.json")) {
            java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
            byte[] part = new byte[4096];
            for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
            topics = new JSONArray(all.toString("UTF-8"));
        } catch (IOException | JSONException e) {
            finish();
            return;
        }
        try {
            mushaf = new Mushaf(this);
            quran = Typeface.createFromAsset(getAssets(), "mushaf/khatt.otf");
        } catch (IOException | RuntimeException ignored) { }   // a build without the Mushaf shows the surah and number only
        show();
    }

    private void show() {
        column.removeAllViews();
        if (pages == null) {
            title(t("نتعلم معًا", "Learn together"), t("صفحات قصيرة تقلبها بالريموت", "Short pages you turn with the remote"));
            space(1f);
            java.util.List<View> cards = new java.util.ArrayList<>();
            String[] art = {"wudu", "prayer", "manners"};
            for (int i = 0; i < topics.length(); i++) {
                final int k = i;
                JSONObject s = topics.optJSONObject(i);
                int n = s.optJSONArray("p").length();
                cards.add(card("art/" + art[i % art.length], 0, pair(s, "t"), t(n + " صفحات", n + " pages"), () -> { topic = k; pages = s.optJSONArray("p"); at = 0; show(); }));
            }
            grid(cards);
            space(1.4f);
            cards.get(topic).post(cards.get(topic)::requestFocus);
            return;
        }
        JSONObject p = pages.optJSONObject(at);
        add(text(pair(p, "t"), 52, 0xFFFFFFFF, Fonts.bold(this)), -2, -2, 46);
        space(1f);
        TextView line = text(pair(p, "l"), 30, 0xF2FFFFFF, Fonts.medium(this));
        add(line, px(1500), -2, 0);
        int key = p.optInt("a");
        String words = key == 0 ? p.optString("q") : mushaf == null ? "" : mushaf.ayahText(key);
        if (!words.isEmpty()) {
            TextView q = text("", words.length() > 320 ? 30 : 38, 0xFFFFFFFF, key != 0 ? quran : Fonts.regular(this));
            q.setText(words);   // as it is written: no digit changes inside a text
            q.setTextDirection(View.TEXT_DIRECTION_RTL);
            q.setLineSpacing(0, 1.35f);
            add(q, px(1500), -2, 56);
        }
        add(text(pair(p, "r") + " · " + t("لم يُراجَع بعد", "not reviewed yet"), 22, 0xB3FFFFFF, Fonts.medium(this)), px(1500), -2, 40);
        space(1.2f);
        TextView next = button(at + 1 < pages.length() ? t("التالية", "Next") : t("تم", "Done"), false, () -> turn(1));
        add(next, -2, px(80), 0);
        add(text(t("يمين وشمال للتقليب", "Left and right turn the page") + " · " + (at + 1) + " / " + pages.length(), 22, 0x99FFFFFF, Fonts.regular(this)), -2, -2, 24);
        next.requestFocus();
    }

    private String pair(JSONObject o, String name) { return o.optJSONArray(name).optString(ar ? 0 : 1); }

    private void turn(int step) {
        int n = at + step;
        if (n < 0) return;
        if (n >= pages.length()) pages = null; else at = n;
        show();
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (pages != null && (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            // the page turns the way the language reads
            turn((code == KeyEvent.KEYCODE_DPAD_LEFT) == ar ? 1 : -1);
            return true;
        }
        return super.onKeyDown(code, e);
    }

    @Override public void onBackPressed() {
        if (pages != null) { pages = null; show(); } else super.onBackPressed();
    }
}
