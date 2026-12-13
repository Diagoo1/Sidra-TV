package com.sidra.tv;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.TextView;

/** «المجلس»: the family sits together. Pick how long, then what; a quiet line says when the time is up. */
public class MajlisActivity extends AddonPage {
    private static final int[] MINUTES = {5, 10, 15};
    private static final Handler clock = new Handler(Looper.getMainLooper());
    /** the stories: name, surah, first and last ayah */
    private static final Object[][] STORIES = {{"أصحاب الكهف", "The People of the Cave", 18, 9, 26}, {"موسى والخضر", "Musa and al-Khidr", 18, 60, 82},
            {"ذو القرنين", "Dhul-Qarnayn", 18, 83, 98}, {"وصايا لقمان", "Luqman's counsel", 31, 12, 19}, {"أصحاب الفيل", "The Elephant", 105, 1, 5}};

    private int minutes = 1;
    private boolean stories;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        show();
    }

    private void show() {
        column.removeAllViews();
        title(t("المجلس", "The family session"), null);
        TextView first;
        if (!stories) {
            LinearLayout times = row();
            for (int i = 0; i < MINUTES.length; i++) {
                final int n = i;
                put(times, button(L.digits(this, MINUTES[i] + t(" دقايق", " min")), n == minutes, () -> { minutes = n; show(); }), 240);
            }
            add(times, -1, -2, 40);
            first = entry(t("نقرأ معًا", "Read together"), () -> start(new Intent(this, MushafActivity.class)));
            entry(t("نتدبر معًا: تلاوة ثم تفسير", "Reflect: recitation, then tafsir"), () -> start(new Intent(this, MushafActivity.class).putExtra("listen", true)));
            entry(t("مجلس الذكر", "Dhikr together"), () -> start(new Intent(this, AdhkarActivity.class)));
            entry(t("قصص القرآن", "Stories of the Quran"), () -> { stories = true; show(); });
            entry(t("نتعلم معًا", "Learn together"), () -> start(new Intent(this, LearnActivity.class)));
            entry(t("سؤال وجواب", "Questions and answers"), () -> startActivity(new Intent(this, QuizActivity.class)));
        } else {
            first = null;
            for (final Object[] s : STORIES) {
                TextView b = entry(t((String) s[0], (String) s[1]), () -> start(new Intent(this, MushafActivity.class)
                        .putExtra("surah", (Integer) s[2]).putExtra("from", (Integer) s[3]).putExtra("to", (Integer) s[4]).putExtra("listen", true)));
                if (first == null) first = b;
            }
        }
        first.post(first::requestFocus);
    }

    private void put(LinearLayout row, TextView b, int width) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(width), px(72));
        l.setMargins(px(10), 0, px(10), 0);
        row.addView(b, l);
    }

    private TextView entry(String name, Runnable does) {
        TextView b = button(name, false, does);
        add(b, px(820), px(80), 22);
        return b;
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
