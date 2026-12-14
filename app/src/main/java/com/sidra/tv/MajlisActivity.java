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
    /** the Quran's stories, the prophets' first in their order: picture, names, surah and ayahs; written as the ayat and their tafsir, nothing is retold in our words */
    static final Object[][] STORIES = {
            {"adam", "آدم عليه السلام", "Adam", 2, 30, 39},
            {"sons", "ابنا آدم", "The two sons of Adam", 5, 27, 31},
            {"nuh", "نوح عليه السلام", "Nuh", 11, 25, 48},
            {"hud", "هود وعاد", "Hud and 'Ad", 11, 50, 60},
            {"salih", "صالح وناقة ثمود", "Salih and the she-camel", 11, 61, 68},
            {"ibrahim", "إبراهيم والنار", "Ibrahim and the fire", 21, 51, 70},
            {"ram", "إبراهيم وإسماعيل والذِّبح", "Ibrahim, Isma'il and the sacrifice", 37, 99, 111},
            {"lut", "لوط عليه السلام", "Lut", 11, 77, 83},
            {"yusuf", "يوسف عليه السلام", "Yusuf", 12, 4, 101},
            {"shuayb", "شعيب ومدين", "Shu'ayb and Madyan", 11, 84, 95},
            {"basket", "مولد موسى", "The birth of Musa", 28, 3, 13},
            {"madyan", "موسى في مدين", "Musa in Madyan", 28, 22, 28},
            {"staff", "موسى والسحرة", "Musa and the magicians", 20, 56, 73},
            {"crossing", "نجاة موسى من فرعون", "Musa crosses the sea", 26, 52, 68},
            {"cow", "قصة البقرة", "The cow", 2, 67, 73},
            {"cave", "أصحاب الكهف", "The People of the Cave", 18, 9, 26},
            {"garden2", "صاحب الجنتين", "The owner of two gardens", 18, 32, 44},
            {"sea", "موسى والخضر", "Musa and al-Khidr", 18, 60, 82},
            {"barrier", "ذو القرنين", "Dhul-Qarnayn", 18, 83, 98},
            {"qarun", "قارون", "Qarun", 28, 76, 82},
            {"river", "طالوت وجالوت", "Talut and Jalut", 2, 246, 251},
            {"dawud", "داود والخصمان", "Dawud and the two litigants", 38, 17, 26},
            {"hoopoe", "سليمان والهدهد وملكة سبأ", "Sulayman and the Queen of Saba", 27, 15, 44},
            {"dam", "سبأ وسيل العرم", "Saba and the flood", 34, 15, 19},
            {"spring", "أيوب عليه السلام", "Ayyub", 38, 41, 44},
            {"whale", "يونس عليه السلام", "Yunus", 37, 139, 148},
            {"mihrab", "زكريا ويحيى", "Zakariya and Yahya", 19, 2, 15},
            {"palm", "مريم وميلاد عيسى", "Maryam and the birth of 'Isa", 19, 16, 34},
            {"table", "المائدة", "The table from heaven", 5, 112, 115},
            {"tree", "وصايا لقمان", "Luqman's counsel", 31, 12, 19},
            {"orchard", "أصحاب الجنة", "The owners of the garden", 68, 17, 33},
            {"town", "أصحاب القرية", "The people of the town", 36, 13, 29},
            {"trench", "أصحاب الأخدود", "The people of the trench", 85, 1, 11},
            {"elephant", "أصحاب الفيل", "The Elephant", 105, 1, 5},
    };

    private int minutes = 1;
    private boolean stories;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        show();
    }

    private void show() {
        column.removeAllViews();
        column.setClipChildren(false);
        title(t("المجلس", "The family session"), stories ? t("قصص القرآن", "Stories of the Quran") : null);
        if (!stories) space(1f);
        List<View> cards = new ArrayList<>();
        if (!stories) {
            LinearLayout times = row();
            for (int i = 0; i < MINUTES.length; i++) {
                final int n = i;
                put(times, button(L.digits(this, MINUTES[i] + t(" دقايق", " min")), n == minutes, () -> { minutes = n; show(); }), 240);
            }
            // the whole sitting in order, beside the lengths
            put(times, button(t("مجلس متكامل", "Guided sitting"), false, () -> startActivity(new Intent(this, GatheringActivity.class))), 300);
            add(times, -1, -2, 0);
            space(0.2f);
            cards.add(card("cards/quran", R.drawable.ic_book, t("نقرأ معًا", "Read together"), t("من المصحف", "From the Mushaf"), () -> start(new Intent(this, MushafActivity.class))));
            cards.add(card("cards/husn", R.drawable.ic_volume, t("نتدبر معًا", "Reflect together"), t("تلاوة ثم تفسير", "Recitation, then tafsir"), () -> start(new Intent(this, MushafActivity.class).putExtra("listen", true))));
            cards.add(card("cards/adhkar", R.drawable.ic_bell, t("مجلس الذكر", "Dhikr together"), t("أذكار الصباح والمساء", "Morning and evening adhkar"), () -> start(new Intent(this, AdhkarActivity.class))));
            cards.add(card("cards/ibtihal", R.drawable.ic_moon, t("قصص القرآن", "Stories of the Quran"), t(L.digits(this, STORIES.length + " قصة مكتوبة وبالتلاوة"), STORIES.length + " stories, written and recited"), () -> { stories = true; show(); }));
            cards.add(card("cards/kids", R.drawable.ic_h_person2, t("نتعلم معًا", "Learn together"), t("الوضوء والصلاة والآداب", "Wudu, prayer and manners"), () -> start(new Intent(this, LearnActivity.class))));
            cards.add(card("cards/ramadan", R.drawable.ic_tick, t("سؤال وجواب", "Questions and answers"), t("مسابقة أهل البيت", "A family quiz"), () -> startActivity(new Intent(this, QuizActivity.class))));
        } else {
            for (int i = 0; i < STORIES.length; i++) {
                final Object[] s = STORIES[i];
                cards.add(card("art/" + s[0], 0, t((String) s[1], (String) s[2]), t("القصة مكتوبة، وتلاوتها", "Written out, and recited"),
                        () -> start(new Intent(this, StoryActivity.class).putExtra("id", (String) s[0]).putExtra("name", t((String) s[1], (String) s[2])).putExtra("surah", (Integer) s[3]).putExtra("from", (Integer) s[4]).putExtra("to", (Integer) s[5]))));
            }
        }
        if (stories) scroll(cards);
        else grid(cards);
        if (!stories) space(1f);
        View first = cards.get(0);
        first.post(first::requestFocus);
    }

    /** more cards than a screen holds: the same three to a line, under a title that stays */
    private void scroll(List<View> cards) {
        LinearLayout page = column, inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        inner.setClipChildren(false);
        inner.setPadding(0, px(24), 0, px(48));
        column = inner;
        grid(cards);
        column = page;
        android.widget.ScrollView down = new android.widget.ScrollView(this);
        down.setVerticalScrollBarEnabled(false);
        down.setVerticalFadingEdgeEnabled(true);
        down.setFadingEdgeLength(px(36));
        down.addView(inner, new android.widget.FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, 0, 1f);
        l.topMargin = px(12);
        page.setClipChildren(true);   // the cards pass under the title, never over it
        page.addView(down, l);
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
