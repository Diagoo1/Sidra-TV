package com.sidra.tv;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * «مجلس متكامل»: one sitting around one of the Quran's stories, stage after stage. The family moves on when it likes; a quiet line
 * can say when a stage's time has passed, and nothing opens by itself. No scores and no ranking.
 */
public class GatheringActivity extends AddonPage {
    private static final String[][] STAGES = {
            {"التلاوة", "نسمع آيات القصة من المصحف", "Recitation", "Hear the story's ayat from the Mushaf"},
            {"القصة", "نقرأ الحكاية معاً", "The story", "Read it together"},
            {"الآيات وتفسيرها", "من التفسير المعتمد في سِدرة", "Ayat and tafsir", "From the tafsir Sidra carries"},
            {"وقفة", "كل واحد يشارك آية أو معنى وقف عنده", "A pause", "Each shares a verse or a thought that stayed"},
            {"الختام بالذكر", "أذكار الصباح أو المساء", "Closing with dhikr", "The morning or evening adhkar"},
    };
    private static final int[] EVERY = {0, 5, 10};
    private static final Handler clock = new Handler(Looper.getMainLooper());

    private Backdrop photo;
    private int done;          // stages finished in this sitting
    private int opened = -1;   // the stage now on another screen
    private String focus = "s0";

    private static GatheringActivity pausing;   // the page is in its pause and takes what the phones send
    private final java.util.List<String[]> shared = new java.util.ArrayList<>();

    /** on the main thread: a phone's message that arrives while the family is in the pause */
    static boolean take(String name, String text) {
        GatheringActivity g = pausing;
        if (g == null) return false;
        g.shared.add(new String[] {name, text});
        if (g.shared.size() > 4) g.shared.remove(0);
        g.pause();
        return true;
    }

    /** the pause on its own: what was sent from the phones, and one frame to move on */
    private void pause() {
        pausing = this;
        column.removeAllViews();
        space(1f);
        title(t("وقفة", "A pause"), t("كل واحد يشارك آية أو معنى وقف عنده", "Each shares a verse or a thought that stayed"));
        for (int i = 0; i < shared.size(); i++)
            add(frame("m" + i, null, shared.get(i)[0], shared.get(i)[1], () -> { }), px(980), px(84), i == 0 ? 30 : 10);
        TextView how = text(Messages.on(this) ? t("ومن حب، يبعت من صفحة الموبايل (رسائل البيت) وتظهر هنا", "Or send it from the phone page (House messages) and it appears here")
                : t("للمشاركة من الموبايل فعّل «رسائل البيت» من الإعدادات", "To share from a phone, turn on House messages in Settings"), 22, 0xB8FFFFFF, Fonts.medium(this));
        add(how, -2, -2, 24);
        View go = frame("go", null, t("تمّت الوقفة", "Done"), t("على الختام بالذكر", "On to the closing"), () -> {
            pausing = null;
            done = Math.max(done, 4);
            focus = "s4";
            show();
        });
        add(go, px(980), px(84), 24);
        space(1.2f);
        go.post(go::requestFocus);
    }

    @Override public void onBackPressed() {
        if (pausing == this) { pausing = null; show(); } else super.onBackPressed();
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        android.view.ViewGroup root = (android.view.ViewGroup) column.getParent();
        for (int i = 0; i < root.getChildCount(); i++)
            if (root.getChildAt(i) instanceof SettingsLook.BlurBg) photo = ((SettingsLook.BlurBg) root.getChildAt(i)).photo();
        if (state != null) done = state.getInt("done");
        show();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("done", done);
    }

    @Override protected void onRestart() {
        super.onRestart();
        clock.removeCallbacksAndMessages(null);
        if (opened < 0) return;
        done = Math.max(done, opened + 1);
        focus = "s" + Math.min(done, STAGES.length - 1);
        opened = -1;
        show();
    }

    @Override protected void onDestroy() {
        if (isFinishing()) clock.removeCallbacksAndMessages(null);
        if (pausing == this) pausing = null;
        super.onDestroy();
    }

    private Object[] story() {
        int at = Integer.parseInt(Prefs.get(this, "gathering_story", "0"));
        return MajlisActivity.STORIES[Math.floorMod(at, MajlisActivity.STORIES.length)];
    }

    private int every() { return Integer.parseInt(Prefs.get(this, "gathering_every", "0")); }

    private void show() {
        column.removeAllViews();
        final Object[] s = story();
        final boolean ar = L.ar(this);
        space(1f);
        title(t("مجلس متكامل", "A guided sitting"), done >= STAGES.length ? t("تم المجلس، تقبل الله منكم", "The sitting is complete. May it be accepted")
                : t("قصة واحدة، على مراحل، على راحتكم", "One story, in stages, at your own pace"));

        add(frame("story", null, t("قصة المجلس", "The story"), t((String) s[1], (String) s[2]), () -> {
            Prefs.put(this, "gathering_story", String.valueOf((Integer.parseInt(Prefs.get(this, "gathering_story", "0")) + 1) % MajlisActivity.STORIES.length));
            done = 0;
            show();
        }), px(980), px(84), 30);

        for (int i = 0; i < STAGES.length; i++) {
            final int n = i;
            String state = i < done ? t("تم", "Done") : i == done ? t("الدور عليها", "Next") : "";
            add(frame("s" + i, String.valueOf(i + 1), STAGES[i][ar ? 0 : 2], state.isEmpty() ? STAGES[i][ar ? 1 : 3] : STAGES[i][ar ? 1 : 3] + "  ·  " + state,
                    () -> open(n)), px(980), px(84), i == 0 ? 22 : 10);
        }

        int m = every();
        add(frame("time", null, t("تنبيه المرحلة", "Stage reminder"), m == 0 ? t("من غير، بإيدينا", "Off") : t("بعد " + m + " دقايق", "After " + m + " minutes"), () -> {
            int at = 0;
            for (int i = 0; i < EVERY.length; i++) if (EVERY[i] == every()) at = i;
            Prefs.put(this, "gathering_every", String.valueOf(EVERY[(at + 1) % EVERY.length]));
            show();
        }), px(980), px(84), 22);
        space(1.2f);

        final View to = column.findViewWithTag(focus);
        if (to != null) to.post(to::requestFocus);
    }

    private void open(int stage) {
        final Object[] s = story();
        final boolean ar = L.ar(this);
        if (stage == 3) {   // the pause stays on this page: it is for talking
            focus = "s3";
            pause();
            return;
        }
        Intent to;
        if (stage == 0) to = new Intent(this, MushafActivity.class).putExtra("surah", (Integer) s[3]).putExtra("from", (Integer) s[4]).putExtra("to", (Integer) s[5]).putExtra("listen", true);
        else if (stage == 4) to = new Intent(this, AdhkarActivity.class);
        else to = new Intent(this, StoryActivity.class).putExtra("id", (String) s[0]).putExtra("name", t((String) s[1], (String) s[2]))
                    .putExtra("surah", (Integer) s[3]).putExtra("from", (Integer) s[4]).putExtra("to", (Integer) s[5]).putExtra("ayat", stage == 2);
        opened = stage;
        focus = "s" + stage;
        startActivity(to);
        clock.removeCallbacksAndMessages(null);
        if (every() > 0 && stage < STAGES.length - 1) {
            final android.content.Context app = getApplicationContext();
            final String next = STAGES[stage + 1][ar ? 0 : 2];
            clock.postDelayed(() -> Messages.notice(app, ar ? "المجلس" : "The sitting", (ar ? "لما تحبوا، المرحلة الجاية: " : "When you like, next: ") + next), every() * 60_000L);
        }
    }

    /** the slim frame of glass: a number or nothing, what it is, and what about it */
    private View frame(final String tag, String number, String name, String about, final Runnable does) {
        final GlassCard g = new GlassCard(this, px(30));
        g.source = photo;
        g.setFocusable(true);
        g.setClickable(true);
        g.setTag(tag);
        g.setLayoutDirection(L.dir(this));
        g.setOrientation(LinearLayout.HORIZONTAL);
        g.setGravity(Gravity.CENTER_VERTICAL);
        g.setPaddingRelative(px(18), 0, px(34), 0);
        if (number != null) {
            TextView n = text(number, 26, 0xFFFFFFFF, Fonts.bold(this));
            android.graphics.drawable.GradientDrawable round = new android.graphics.drawable.GradientDrawable();
            round.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            round.setColor(0x2BFFFFFF);
            n.setBackground(round);
            g.addView(n, new LinearLayout.LayoutParams(px(54), px(54)));
        }
        TextView a = text(name, 28, 0xFFFFFFFF, Fonts.bold(this));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-2, -2);
        al.setMarginStart(px(number == null ? 16 : 22));
        g.addView(a, al);
        TextView b = text(about, 23, 0xB8FFFFFF, Fonts.medium(this));
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -2, 1f);
        bl.setMarginStart(px(24));
        g.addView(b, bl);
        g.setOnFocusChangeListener((v, on) -> {
            g.animate().scaleX(on ? 1.025f : 1f).scaleY(on ? 1.025f : 1f).setDuration(140).start();   // the glass stays dark, so the words stay readable
            android.graphics.drawable.GradientDrawable edge = new android.graphics.drawable.GradientDrawable();
            edge.setCornerRadius(px(30));
            edge.setStroke(Math.max(2, px(3)), 0xE6FFFFFF);
            g.setForeground(on ? edge : null);
            g.invalidate();
        });
        g.setOnClickListener(v -> does.run());
        return g;
    }
}
