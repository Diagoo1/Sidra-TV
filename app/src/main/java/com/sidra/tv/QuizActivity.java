package com.sidra.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** «سؤال وجواب»: turns with the one remote. No sound of any kind: what is said is written on the screen. */
public class QuizActivity extends AddonPage {
    private static final int EACH = 10, SECONDS = 30;
    private static final String[] PRAISE = {"ما شاء الله!", "أحسنت!", "بارك الله فيك!"};
    private static final String[] KIND = {"قربت، المرة الجاية إن شاء الله 🙂", "محاولة طيبة 🙂", "ولا يهمك، اتعلمنا حاجة جديدة 🙂"};

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private int players = 2, section = 2, turn;
    private boolean children = true, timed = false, answered;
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
        List<TextView> rows = new ArrayList<>();
        rows.add(entry(t("المتسابقين: ", "Players: ") + players, () -> { players = players % 4 + 1; setup(0); }));
        rows.add(entry(t("القسم: ", "Section: ") + sections[section], () -> { section = (section + 1) % 3; setup(1); }));
        rows.add(entry(t("المستوى: ", "Level: ") + (children ? t("أطفال", "Children") : t("كبار", "Adults")), () -> { children = !children; setup(2); }));
        rows.add(entry(t("المؤقت: ", "Timer: ") + (timed ? t("نص دقيقة", "30 seconds") : t("من غير", "Off")), () -> { timed = !timed; setup(3); }));
        rows.add(entry(t("ابدأ", "Start"), () -> { names.clear(); ask(); }));
        String won = getSharedPreferences("sidra_quiz", MODE_PRIVATE).getString("wins", "");
        if (!won.isEmpty()) add(text(t("سجل الفائزين: ", "Winners so far: ") + board(won), 26, 0xB3FFFFFF, Fonts.medium(this)), -2, -2, 30);
        rows.get(focus).post(rows.get(focus)::requestFocus);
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
        title(t("دور ", "Turn: ") + names.get(who), null);
        add(text((turn / players + 1) + " / " + EACH, 24, 0x99FFFFFF, Fonts.medium(this)), -2, -2, 8);
        // an ayah is set larger, in the Mushaf's own letters, under the question in the usual ones
        int cut = q.text.indexOf("\n﴿");
        TextView asked = text(cut < 0 ? q.text : q.text.substring(0, cut), q.text.length() > 90 && cut < 0 ? 38 : 46, 0xFFFFFFFF, Fonts.bold(this));
        add(asked, px(1500), -2, cut < 0 ? 34 : 16);
        if (cut >= 0) add(text(q.text.substring(cut + 1), q.text.length() > 140 ? 48 : 56, 0xFFFFFFFF, mushafFace()), px(1600), -2, 26);
        final List<String> shuffled = new ArrayList<>(java.util.Arrays.asList(q.choices));
        Collections.shuffle(shuffled, rnd);
        final List<TextView> buttons = new ArrayList<>();
        final TextView said = text("", 34, 0xFFFFFFFF, Fonts.bold(this));
        for (int i = 0; i < shuffled.size(); i++) {
            final String choice = shuffled.get(i);
            final TextView[] me = new TextView[1];
            me[0] = button(L.digits(this, choice), false, () -> answer(q, who, choice, me[0], buttons, shuffled, said));
            buttons.add(me[0]);
            add(me[0], px(900), px(80), i == 0 ? 34 : 16);
            // they drop in one after another
            me[0].setAlpha(0f);
            me[0].setTranslationY(-px(40));
            me[0].animate().alpha(1f).translationY(0).setStartDelay(600 + i * 450L).setDuration(350).start();
        }
        add(said, px(1500), -2, 26);
        buttons.get(0).post(buttons.get(0)::requestFocus);
        if (timed) main.postDelayed(() -> answer(q, who, null, null, buttons, shuffled, said), 2000 + SECONDS * 1000L);
    }

    private void answer(Quiz.Q q, int who, String choice, TextView pressed, List<TextView> buttons, List<String> shuffled, TextView said) {
        if (answered) return;
        answered = true;
        main.removeCallbacksAndMessages(null);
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
        title(t("النتيجة", "Results"), null);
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
        TextView again = button(t("مسابقة جديدة", "Play again"), false, () -> setup(0));
        add(again, px(500), px(80), 50);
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

    private TextView entry(String name, Runnable does) {
        TextView b = button(L.digits(this, name), false, does);
        add(b, px(820), px(80), 22);
        return b;
    }
}
