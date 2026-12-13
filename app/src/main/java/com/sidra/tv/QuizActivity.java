package com.sidra.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** «سؤال وجواب»: turns with the one remote. No sound of any kind: what is said is written on the screen. */
public class QuizActivity extends AddonPage {
    private static final int EACH = 10;
    private static final int[] SECONDS = {0, 10, 20, 30};   // off, quick, the usual quiz-show twenty, easy
    private static final String[] PRAISE = {"ما شاء الله!", "أحسنت!", "بارك الله فيك!"};
    private static final String[] KIND = {"قربت، المرة الجاية إن شاء الله 🙂", "محاولة طيبة 🙂", "ولا يهمك، اتعلمنا حاجة جديدة 🙂"};

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private int players = 2, section = 2, turn;
    private boolean children = true, answered, dial;
    private int timer;   // an index into SECONDS
    private Countdown countdown;
    private final List<String> names = new ArrayList<>();
    private int[] score;
    private List<Quiz.Q> questions = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setup(0);
    }

    private void setup(int focus) {
        main.removeCallbacksAndMessages(null);
        column.removeAllViews();
        title(t("سؤال وجواب", "Questions and answers"), null);
        String[] sections = {t("ديني", "Religious"), t("عام", "General"), t("الاتنين", "Both")};
        clearCountdown();
        space(1f);
        String change = t("اضغط للتغيير", "Press to change");
        List<View> cards = new ArrayList<>();
        cards.add(card("art/players", 0, t("المتسابقين: ", "Players: ") + players, change, () -> { players = players % 4 + 1; setup(0); }));
        cards.add(card("art/section", 0, t("القسم: ", "Section: ") + sections[section], change, () -> { section = (section + 1) % 3; setup(1); }));
        cards.add(card("art/level", 0, t("المستوى: ", "Level: ") + (children ? t("أطفال", "Children") : t("كبار", "Adults")), change, () -> { children = !children; setup(2); }));
        cards.add(card("art/timer", 0, t("المؤقت: ", "Timer: ") + (timer == 0 ? t("من غير", "Off") : SECONDS[timer] + t(" ثانية", " seconds")), change, () -> { timer = (timer + 1) % SECONDS.length; setup(3); }));
        if (timer != 0) cards.add(card("art/look", 0, t("شكل المؤقت: ", "Timer look: ") + (dial ? t("ساعة", "Clock") : t("أرقام", "Digits")), change, () -> { dial = !dial; setup(4); }));
        cards.add(card("art/start", 0, t("ابدأ", "Start"), t("يلا بينا", "Let's go"), () -> { names.clear(); ask(); }));
        grid(cards);
        String won = getSharedPreferences("sidra_quiz", MODE_PRIVATE).getString("wins", "");
        if (!won.isEmpty()) add(text(t("سجل الفائزين: ", "Winners so far: ") + board(won), 26, 0xB3FFFFFF, Fonts.medium(this)), -2, -2, 30);
        space(1.3f);
        cards.get(focus).post(cards.get(focus)::requestFocus);
    }

    /** "name\tcount" lines, most first */
    private static String board(String stored) {
        List<String[]> l = new ArrayList<>();
        for (String line : stored.split("\n")) if (line.contains("\t")) l.add(line.split("\t"));
        Collections.sort(l, (a, b) -> Integer.parseInt(b[1]) - Integer.parseInt(a[1]));
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < Math.min(5, l.size()); i++) s.append(i == 0 ? "" : "  ·  ").append(l.get(i)[0]).append(" (").append(l.get(i)[1]).append(")");
        return s.toString();
    }

    private void ask() {
        if (names.size() == players) { begin(); return; }
        final EditText box = new EditText(this);
        final int n = names.size() + 1;
        new android.app.AlertDialog.Builder(this).setTitle(t("اسم المتسابق " + n, "Player " + n)).setView(box)
                .setPositiveButton(t("تمام", "OK"), (d, w) -> {
                    String name = box.getText().toString().replaceAll("[\\t\\n]", " ").trim();
                    names.add(name.isEmpty() ? t("متسابق " + n, "Player " + n) : name);
                    ask();
                }).setNegativeButton(t("إلغاء", "Cancel"), null).show();
    }

    private void begin() {
        int need = players * EACH;
        questions = new ArrayList<>();
        String level = children ? "c" : "a";
        if (section != 1) questions.addAll(Quiz.draw(this, "religious" + level, Quiz.religious(this, children), section == 2 ? need / 2 : need));
        if (section != 0) questions.addAll(Quiz.draw(this, "general" + level, Quiz.general(this, children), need - questions.size()));
        Collections.shuffle(questions);
        questions = Quiz.mixed(questions, questions.size());
        score = new int[players];
        turn = 0;
        next();
    }

    private void next() {
        main.removeCallbacksAndMessages(null);
        if (turn >= questions.size()) { finishGame(); return; }
        final Quiz.Q q = questions.get(turn);
        final int who = turn % players;
        answered = false;
        column.removeAllViews();
        clearCountdown();
        title(t("دور ", "Turn: ") + names.get(who), null);
        add(text((turn / players + 1) + " / " + EACH, 24, 0x99FFFFFF, Fonts.medium(this)), -2, -2, 8);
        // an ayah is set larger, in the Mushaf's own letters, under the question in the usual ones
        space(1f);
        int cut = q.text.indexOf("\n﴿");
        TextView asked = text(cut < 0 ? q.text : q.text.substring(0, cut), q.text.length() > 90 && cut < 0 ? 38 : 46, 0xFFFFFFFF, Fonts.bold(this));
        add(asked, px(1300), -2, 0);
        if (cut >= 0) add(text(q.text.substring(cut + 1), q.text.length() > 140 ? 48 : 56, 0xFFFFFFFF, mushafFace()), px(1600), -2, 26);
        final List<String> shuffled = new ArrayList<>(java.util.Arrays.asList(q.choices));
        Collections.shuffle(shuffled, rnd);
        final List<TextView> buttons = new ArrayList<>();
        final TextView said = text("", 34, 0xFFFFFFFF, Fonts.bold(this));
        space(1f);
        for (int i = 0; i < shuffled.size(); i++) {
            final String choice = shuffled.get(i);
            final TextView[] me = new TextView[1];
            me[0] = button(L.digits(this, choice), false, () -> answer(q, who, choice, me[0], buttons, shuffled, said));
            buttons.add(me[0]);
            add(me[0], px(900), px(84), i == 0 ? 0 : 22);
            // they drop in one after another
            me[0].setAlpha(0f);
            me[0].setTranslationY(-px(40));
            me[0].animate().alpha(1f).translationY(0).setStartDelay(600 + i * 450L).setDuration(350).start();
        }
        add(said, px(1500), px(110), 20);
        buttons.get(0).post(buttons.get(0)::requestFocus);
        if (timer == 0) return;
        countdown = new Countdown(SECONDS[timer]);
        FrameLayout.LayoutParams where = new FrameLayout.LayoutParams(px(220), px(220), Gravity.TOP | Gravity.START);
        where.setMargins(px(90), px(70), px(90), 0);
        ViewGroup root = findViewById(android.R.id.content);
        ((ViewGroup) root.getChildAt(0)).addView(countdown, where);
        // it starts when the four choices are all in
        main.postDelayed(() -> countdown.start(), 2000);
        main.postDelayed(() -> answer(q, who, null, null, buttons, shuffled, said), 2000 + SECONDS[timer] * 1000L);
    }

    private void answer(Quiz.Q q, int who, String choice, TextView pressed, List<TextView> buttons, List<String> shuffled, TextView said) {
        if (answered) return;
        answered = true;
        main.removeCallbacksAndMessages(null);
        if (countdown != null) countdown.stop();
        boolean right = q.choices[0].equals(choice);
        TextView correct = buttons.get(shuffled.indexOf(q.choices[0]));
        for (TextView b : buttons) if (b != correct && b != pressed) b.setAlpha(0.35f);
        correct.setText("✓  " + correct.getText());
        String words;
        if (right) {
            score[who]++;
            words = PRAISE[rnd.nextInt(PRAISE.length)];
            sparkle();
        } else {
            words = KIND[rnd.nextInt(KIND.length)];
            if (pressed != null) pressed.animate().translationX(px(24)).setDuration(90).withEndAction(() ->
                    pressed.animate().translationX(-px(24)).setStartDelay(0).setDuration(90).withEndAction(() ->
                    pressed.animate().translationX(0).setDuration(90).start()).start()).setStartDelay(0).start();
        }
        said.setText(L.digits(this, words + (q.ref.isEmpty() ? "" : "\n" + q.ref)));
        main.postDelayed(() -> { turn++; next(); }, 4200);
    }

    private void clearCountdown() {
        if (countdown != null) ((ViewGroup) countdown.getParent()).removeView(countdown);
        countdown = null;
    }

    /** the time left to answer: large digits, or a clock face whose hand goes once round */
    private final class Countdown extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int seconds;
        private long from;
        private float gone;   // of the seconds, held where it was once stopped
        private boolean running;

        Countdown(int seconds) { super(QuizActivity.this); this.seconds = seconds; }

        void start() { from = android.os.SystemClock.uptimeMillis(); running = true; invalidate(); }

        void stop() { running = false; }

        @Override protected void onDraw(Canvas c) {
            if (running) gone = Math.min(seconds, (android.os.SystemClock.uptimeMillis() - from) / 1000f);
            float m = getWidth() / 2f, r = m - px(8), share = gone / seconds;
            android.graphics.RectF face = new android.graphics.RectF(m - r, m - r, m + r, m + r);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x33FFFFFF);
            c.drawCircle(m, m, r, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(px(10));
            p.setColor(0x40FFFFFF);
            c.drawCircle(m, m, r, p);
            p.setColor(0xFFFFFFFF);
            if (dial) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x59FFFFFF);   // what is left, as a slice that closes
                c.drawArc(face, -90 + 360 * share, 360 * (1 - share), true, p);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(0xFFFFFFFF);
                p.setStrokeWidth(px(5));
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * i / 6;
                    float in = r - px(i % 3 == 0 ? 26 : 16), out = r - px(10);
                    c.drawLine(m + in * (float) Math.sin(a), m - in * (float) Math.cos(a), m + out * (float) Math.sin(a), m - out * (float) Math.cos(a), p);
                }
                double a = Math.PI * 2 * share;
                p.setStrokeWidth(px(8));
                c.drawLine(m, m, m + (r - px(30)) * (float) Math.sin(a), m - (r - px(30)) * (float) Math.cos(a), p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(m, m, px(10), p);
            } else {
                c.drawArc(face, -90 + 360 * share, 360 * (1 - share), false, p);
                p.setStyle(Paint.Style.FILL);
                p.setTypeface(Fonts.bold(QuizActivity.this));
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(px(96));
                String left = L.digits(QuizActivity.this, String.valueOf((int) Math.ceil(seconds - gone)));
                c.drawText(left, m, m - (p.ascent() + p.descent()) / 2, p);
            }
            if (running && gone < seconds) postInvalidateOnAnimation();
        }
    }

    private android.graphics.Typeface mushafFace() {
        try { return android.graphics.Typeface.createFromAsset(getAssets(), "mushaf/khatt.otf"); } catch (RuntimeException e) { return Fonts.quran(this); }
    }

    /** a short shower of small lights over the page */
    private void sparkle() {
        final ViewGroup root = findViewById(android.R.id.content);
        final View v = new View(this) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final long from = android.os.SystemClock.uptimeMillis();
            @Override protected void onDraw(Canvas c) {
                float t = (android.os.SystemClock.uptimeMillis() - from) / 1600f;
                if (t >= 1) return;
                Random r = new Random(7);
                int[] colours = {0xFFFFFFFF, 0xFF9FD8FF, 0xFFB9F6CA, 0xFFFFC1E3};
                for (int i = 0; i < 90; i++) {
                    p.setColor(colours[i % 4]);
                    p.setAlpha((int) (255 * (1 - t)));
                    float x = r.nextFloat() * getWidth(), y = r.nextFloat() * getHeight() * 0.6f + t * getHeight() * (0.2f + r.nextFloat() * 0.3f);
                    c.drawCircle(x, y, px(4 + r.nextInt(7)), p);
                }
                postInvalidateOnAnimation();
            }
        };
        root.addView(v, new ViewGroup.LayoutParams(-1, -1));
        main.postDelayed(() -> root.removeView(v), 1700);
    }

    private void finishGame() {
        column.removeAllViews();
        clearCountdown();
        title(t("النتيجة", "Results"), null);
        space(1f);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < players; i++) order.add(i);
        Collections.sort(order, (a, b) -> score[b] - score[a]);
        int best = score[order.get(0)];
        List<String> winners = new ArrayList<>();
        for (int i = 0; i < players; i++) if (score[i] == best && best > 0) winners.add(names.get(i));
        if (!winners.isEmpty()) {
            add(text("🏆 " + android.text.TextUtils.join(t(" و ", " and "), winners) + t("، ما شاء الله!", ": well done!"), 54, 0xFFFFFFFF, Fonts.bold(this)), -2, -2, 50);
            sparkle();
        }
        int place = 0, last = -1;
        for (int i = 0; i < order.size(); i++) {
            int p = order.get(i);
            if (score[p] != last) { place = i + 1; last = score[p]; }
            add(text(L.digits(this, place + ".  " + names.get(p) + "  —  " + score[p] + " / " + EACH), 34, 0xFFFFFFFF, Fonts.medium(this)), -2, -2, 26);
        }
        if (players > 1) remember(winners);
        space(1f);
        TextView again = button(t("مسابقة جديدة", "Play again"), false, () -> setup(0));
        add(again, px(500), px(80), 0);
        again.post(again::requestFocus);
    }

    private void remember(List<String> winners) {
        SharedPreferences sp = getSharedPreferences("sidra_quiz", MODE_PRIVATE);
        java.util.LinkedHashMap<String, Integer> all = new java.util.LinkedHashMap<>();
        for (String line : sp.getString("wins", "").split("\n")) {
            String[] p = line.split("\t");
            if (p.length == 2) all.put(p[0], Integer.parseInt(p[1]));
        }
        for (String w : winners) all.put(w, (all.containsKey(w) ? all.get(w) : 0) + 1);
        StringBuilder s = new StringBuilder();
        for (java.util.Map.Entry<String, Integer> e : all.entrySet()) s.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
        sp.edit().putString("wins", s.toString()).apply();
    }
}
