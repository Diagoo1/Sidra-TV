package com.sidra.tv;

import android.content.Intent;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** «المجلس»: the family sits together. Pick how long, then what; a quiet line says when the time is up. */
public class MajlisActivity extends AddonPage {
    private static final int[] MINUTES = {5, 10, 15};
    private static final Handler clock = new Handler(Looper.getMainLooper());
    /** the stories: name, surah, first and last ayah */
    private static final Object[][] STORIES = {{"أصحاب الكهف", "The People of the Cave", 18, 9, 26}, {"موسى والخضر", "Musa and al-Khidr", 18, 60, 82},
            {"ذو القرنين", "Dhul-Qarnayn", 18, 83, 98}, {"وصايا لقمان", "Luqman's counsel", 31, 12, 19}, {"أصحاب الفيل", "The Elephant", 105, 1, 5}};

    private static final String[] STORY_PICTURES = {"39n8YVSn0d4", "LAj90eAXOZA", "-RlktmDy3Ec", "7vOpzRF33Zo", "9hWJs7iblh8"};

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
                cards.add(card("backgrounds/" + STORY_PICTURES[i], R.drawable.ic_book, t((String) s[0], (String) s[1]), t("تلاوة من المصحف", "Recited from the Mushaf"),
                        () -> start(new Intent(this, MushafActivity.class).putExtra("surah", (Integer) s[2]).putExtra("from", (Integer) s[3]).putExtra("to", (Integer) s[4]).putExtra("listen", true))));
            }
        }
        // three to a line
        LinearLayout line = null;
        for (int i = 0; i < cards.size(); i++) {
            if (i % 3 == 0) {
                line = row();
                add(line, -1, -2, i == 0 && stories ? 0 : 34);
            }
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
            l.setMargins(px(18), 0, px(18), 0);
            line.addView(cards.get(i), l);
        }
        space(1f);
        View first = cards.get(0);
        first.post(first::requestFocus);
    }

    /** a picture with its sign, the name and one line under it: the same glass card as the add-ons' page */
    private View card(String picture, int sign, String name, String about, Runnable does) {
        final GlassCard card = new GlassCard(this, px(30));
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(L.dir(this));
        card.setFocusable(true);
        card.setClickable(true);
        card.setPadding(px(12), px(12), px(12), px(18));
        card.photo = false;
        card.solid = true;
        card.tintColor = 0x21FFFFFF;

        FrameLayout box = new FrameLayout(this);
        box.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(20)); }
        });
        box.setClipToOutline(true);
        card.addView(box, new LinearLayout.LayoutParams(px(430), px(226)));
        ImageView photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        box.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        load(photo, picture + ".jpg");
        View shade = new View(this);
        shade.setBackgroundColor(0x33000000);
        box.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout round = new FrameLayout(this);
        round.setBackground(Glass.fill(0x59FFFFFF, px(48)));
        ImageView icon = new ImageView(this);
        icon.setImageResource(sign);
        icon.setColorFilter(0xFFFFFFFF);
        round.addView(icon, new FrameLayout.LayoutParams(px(48), px(48), Gravity.CENTER));
        box.addView(round, new FrameLayout.LayoutParams(px(96), px(96), Gravity.CENTER));

        final TextView head = text(name, 28, 0xFFFFFFFF, Fonts.bold(this));
        head.setGravity(Gravity.START);
        head.setSingleLine(true);
        head.setPadding(px(10), px(14), px(10), 0);
        card.addView(head, new LinearLayout.LayoutParams(px(430), -2));
        final TextView info = text(about, 20, 0x9EFFFFFF, Fonts.regular(this));
        info.setGravity(Gravity.START);
        info.setSingleLine(true);
        info.setPadding(px(10), px(8), px(10), 0);
        card.addView(info, new LinearLayout.LayoutParams(px(430), -2));

        card.setOnFocusChangeListener((v, f) -> {
            card.tintColor = f ? 0xFAEEF3FC : 0x21FFFFFF;
            card.invalidate();
            card.lift(f);
            head.setTextColor(f ? 0xFF14213D : 0xFFFFFFFF);
            info.setTextColor(f ? 0xFF3F4D6B : 0x9EFFFFFF);
            card.animate().scaleX(f ? 1.06f : 1f).scaleY(f ? 1.06f : 1f).setDuration(250).start();
        });
        card.setOnClickListener(v -> does.run());
        return card;
    }

    /** one of the app's own pictures, decoded small and off the main thread */
    private void load(ImageView into, String path) {
        final android.content.res.AssetManager assets = getApplicationContext().getAssets();
        new Thread(() -> {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
            try {
                o.inJustDecodeBounds = true;
                try (InputStream in = assets.open(path)) { BitmapFactory.decodeStream(in, null, o); }
                o.inSampleSize = Math.max(1, o.outWidth / 640);
                o.inJustDecodeBounds = false;
                try (InputStream in = assets.open(path)) {
                    final android.graphics.Bitmap b = BitmapFactory.decodeStream(in, null, o);
                    into.post(() -> into.setImageBitmap(b));
                }
            } catch (IOException ignored) { }
        }).start();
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
