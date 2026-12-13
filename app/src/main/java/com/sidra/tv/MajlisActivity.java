package com.sidra.tv;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** «المجلس»: the family sits together. Pick how long, then what; a quiet line says when the time is up. */
public class MajlisActivity extends AddonPage {
    private static final int[] MINUTES = {5, 10, 15};
    private static final Handler clock = new Handler(Looper.getMainLooper());
    /** the stories: name, surah, first and last ayah */
    private static final Object[][] STORIES = {{"أصحاب الكهف", "The People of the Cave", 18, 9, 26}, {"موسى والخضر", "Musa and al-Khidr", 18, 60, 82},
            {"ذو القرنين", "Dhul-Qarnayn", 18, 83, 98}, {"وصايا لقمان", "Luqman's counsel", 31, 12, 19}, {"أصحاب الفيل", "The Elephant", 105, 1, 5}};

    private static final String[] STORY_PICTURES = {"cave", "sea", "barrier", "tree", "elephant"};

    private int minutes = 1;
    private boolean stories;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        show();
    }

    private void show() {
        column.removeAllViews();
        title(t("المجلس", "The family session"), stories ? t("قصص القرآن", "Stories of the Quran") : null);
        space(1f);
        List<View> cards = new ArrayList<>();
        if (!stories) {
            LinearLayout times = row();
            for (int i = 0; i < MINUTES.length; i++) {
                final int n = i;
                put(times, button(L.digits(this, MINUTES[i] + t(" دقايق", " min")), n == minutes, () -> { minutes = n; show(); }), 240);
            }
            add(times, -1, -2, 0);
            space(0.2f);
            cards.add(card("cards/quran", R.drawable.ic_book, t("نقرأ معًا", "Read together"), t("من المصحف", "From the Mushaf"), () -> start(new Intent(this, MushafActivity.class))));
            cards.add(card("cards/husn", R.drawable.ic_volume, t("نتدبر معًا", "Reflect together"), t("تلاوة ثم تفسير", "Recitation, then tafsir"), () -> start(new Intent(this, MushafActivity.class).putExtra("listen", true))));
            cards.add(card("cards/adhkar", R.drawable.ic_bell, t("مجلس الذكر", "Dhikr together"), t("أذكار الصباح والمساء", "Morning and evening adhkar"), () -> start(new Intent(this, AdhkarActivity.class))));
            cards.add(card("cards/ibtihal", R.drawable.ic_moon, t("قصص القرآن", "Stories of the Quran"), t("خمس قصص بالتلاوة", "Five stories, recited"), () -> { stories = true; show(); }));
            cards.add(card("cards/kids", R.drawable.ic_h_person2, t("نتعلم معًا", "Learn together"), t("الوضوء والصلاة والآداب", "Wudu, prayer and manners"), () -> start(new Intent(this, LearnActivity.class))));
            cards.add(card("cards/ramadan", R.drawable.ic_tick, t("سؤال وجواب", "Questions and answers"), t("مسابقة أهل البيت", "A family quiz"), () -> startActivity(new Intent(this, QuizActivity.class))));
        } else {
            for (int i = 0; i < STORIES.length; i++) {
                final Object[] s = STORIES[i];
                cards.add(card("art/" + STORY_PICTURES[i], 0, t((String) s[0], (String) s[1]), t("تلاوة من المصحف", "Recited from the Mushaf"),
                        () -> start(new Intent(this, MushafActivity.class).putExtra("surah", (Integer) s[2]).putExtra("from", (Integer) s[3]).putExtra("to", (Integer) s[4]).putExtra("listen", true))));
            }
        }
        grid(cards);
        space(1f);
        View first = cards.get(0);
        first.post(first::requestFocus);
    }

    private void put(LinearLayout row, TextView b, int width) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(width), px(72));
        l.setMargins(px(10), 0, px(10), 0);
        row.addView(b, l);
    }

    private void start(Intent what) {
        startActivity(what);
        clock.removeCallbacksAndMessages(null);
        final android.content.Context app = getApplicationContext();
        clock.postDelayed(() -> over(app), MINUTES[minutes] * 60_000L);
    }

    static void over(android.content.Context c) {
        boolean ar = L.ar(c);
        Messages.notice(c, ar ? "المجلس" : "The session", ar ? "انتهى وقت المجلس، تقبل الله منكم" : "The time is up. May it be accepted");
    }

    @Override public void onBackPressed() {
        if (stories) { stories = false; show(); } else super.onBackPressed();
    }
}
