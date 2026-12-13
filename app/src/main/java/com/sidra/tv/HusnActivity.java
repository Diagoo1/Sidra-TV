package com.sidra.tv;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * Adhkar to hear. In «ردّد معه» each is said, then there is a quiet as long as the recording to say it in, as many times
 * as it is to be said, and on to the next. In listening only there is no quiet.
 */
public class HusnActivity extends AddonPage {
    /** morning and evening, sleep, after the prayer: the ones asked for every day */
    private static final int[] FIRST = {27, 28, 25};
    private final Handler main = new Handler(Looper.getMainLooper());
    private List<Husn.Chapter> chapters;
    private List<Husn.Dhikr> adhkar;
    private Husn.Chapter chapter;
    private MediaPlayer player;
    private int at, time, ticket;
    private boolean paused;
    private TextView where, words, turn, pause, mode, keep;
    private View bar;
    private ScrollView scroll;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        pick(FIRST[0]);
    }

    private boolean listenOnly() { return Prefs.get(this, "husn_listen", "0").equals("1"); }

    /** the chapters */
    private void pick(int focus) {
        hush();
        chapter = null;
        column.removeAllViews();
        title(t("الأذكار الصوتية", "Adhkar to hear"), t("اختر الباب، ثم اسمع وردّد", "Choose a chapter, listen and say it"));
        if (chapters == null) {
            add(text(t("جارٍ التحميل…", "Loading…"), 30, 0xFFFFFFFF, Fonts.medium(this)), -2, -2, 120);
            final android.content.Context app = getApplicationContext();
            new Thread(() -> {
                List<Husn.Chapter> got = null;
                try { got = Husn.chapters(app); } catch (IOException | RuntimeException ignored) { }
                final List<Husn.Chapter> k = got;
                main.post(() -> {
                    if (isDestroyed()) return;
                    if (k == null) {
                        column.removeAllViews();
                        title(t("الأذكار الصوتية", "Adhkar to hear"), t("تعذّر التحميل. تأكد من الإنترنت", "Could not load. Check the internet"));
                        TextView again = button(t("حاول مرة أخرى", "Try again"), false, () -> pick(focus));
                        add(again, px(420), px(80), 80);
                        again.requestFocus();
                        return;
                    }
                    chapters = k;
                    pick(focus);
                });
            }).start();
            return;
        }
        LinearLayout top = row();
        View first = null;
        for (int id : FIRST) {
            for (Husn.Chapter k : chapters) {
                if (k.id != id) continue;
                TextView b = button(k.title, false, () -> open(k));
                b.setTextSize(TypedValue.COMPLEX_UNIT_PX, (28 * u) * Fonts.k);
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(520), px(120));
                l.setMargins(px(12), 0, px(12), 0);
                top.addView(b, l);
                if (first == null || id == focus) first = b;
            }
        }
        add(top, -1, -2, 32);
        add(text(t("كل الأبواب", "Every chapter"), 26, 0xC8FFFFFF, Fonts.bold(this)), -2, -2, 28);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, px(8), 0, px(40));
        grid.setClipChildren(false);
        LinearLayout line = null;
        int n = 0;
        for (Husn.Chapter k : chapters) {
            if (n++ % 4 == 0) {
                line = row();
                line.setGravity(Gravity.START);
                grid.addView(line);
            }
            TextView b = button(k.title, false, () -> open(k));
            b.setTextSize(TypedValue.COMPLEX_UNIT_PX, (21 * u) * Fonts.k);
            b.setMaxLines(2);
            b.setPadding(px(18), 0, px(18), px(4));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(390), px(96));
            l.setMargins(px(9), px(9), px(9), px(9));
            line.addView(b, l);
            if (k.id == focus && k.id != 27 && k.id != 28 && k.id != 25) first = b;
        }
        ScrollView list = new ScrollView(this);
        list.setVerticalScrollBarEnabled(false);
        LinearLayout middle = new LinearLayout(this);
        middle.setGravity(Gravity.CENTER_HORIZONTAL);
        middle.addView(grid, new LinearLayout.LayoutParams(-2, -2));
        list.addView(middle);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, 0, 1f);
        ll.topMargin = px(8);
        column.addView(boxed(list), ll);
        if (first != null) first.post(first::requestFocus);
    }

    /** one chapter: the dhikr large, and what to do now */
    private void open(Husn.Chapter k) {
        chapter = k;
        adhkar = null;
        at = 0;
        column.removeAllViews();
        add(text(k.title, 42, 0xFFFFFFFF, Fonts.bold(this)), -2, -2, 40);
        where = text(t("جارٍ التحميل…", "Loading…"), 26, 0xD9FFFFFF, Fonts.medium(this));
        add(where, -2, -2, 12);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(px(60), px(26), px(60), px(26));
        sheet.setBackground(Glass.fill(SettingsLook.GLASS, px(44)));
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(40));
        words = text("", 46, 0xFFFFFFFF, Fonts.medium(this));
        words.setLineSpacing(0, 1.25f);
        scroll.addView(words);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        add(sheet, px(1560), px(520), 20);
        LinearLayout track = new LinearLayout(this);
        track.setLayoutDirection(L.dir(this));
        track.setBackground(Glass.fill(0x33FFFFFF, px(5)));
        bar = new View(this);
        bar.setBackground(Glass.fill(0xFFFFFFFF, px(5)));
        track.addView(bar, new LinearLayout.LayoutParams(0, -1));
        add(track, px(1480), px(9), 18);
        turn = text("", 34, 0xFFFFFFFF, Fonts.bold(this));
        add(turn, -2, -2, 18);
        LinearLayout buttons = row();
        TextView again = button(t("إعادة", "Again"), false, () -> {
            if (adhkar == null) return;
            paused = false;
            labels();
            show();
        });
        pause = button("", false, () -> {
            if (adhkar == null) return;
            paused = !paused;
            if (paused) hush();
            else play();
            labels();
        });
        TextView next = button(t("التالي", "Next"), false, () -> step(1));
        mode = button("", false, () -> {
            Prefs.put(this, "husn_listen", listenOnly() ? "0" : "1");
            labels();
        });
        keep = button(t("تنزيل الباب", "Keep on the TV"), false, this::download);
        for (TextView b : new TextView[] {again, pause, next, mode, keep}) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(290), px(80));
            l.setMargins(px(12), 0, px(12), 0);
            buttons.addView(b, l);
        }
        add(buttons, -1, -2, 22);
        paused = false;
        labels();
        pause.post(pause::requestFocus);
        final android.content.Context app = getApplicationContext();
        final int mine = ++ticket;
        new Thread(() -> {
            List<Husn.Dhikr> got = null;
            try { got = Husn.adhkar(app, k.id); } catch (IOException | RuntimeException ignored) { }
            final List<Husn.Dhikr> d = got;
            main.post(() -> {
                if (mine != ticket || chapter != k) return;
                if (d == null || d.isEmpty()) {
                    where.setText(t("تعذّر التحميل. تأكد من الإنترنت", "Could not load. Check the internet"));
                    return;
                }
                adhkar = d;
                if (allKept()) keep.setText(t("على الجهاز", "On the TV"));
                show();
            });
        }).start();
    }

    private boolean allKept() {
        for (Husn.Dhikr d : adhkar) if (!Husn.has(this, d)) return false;
        return true;
    }

    private void download() {
        if (adhkar == null || allKept()) return;
        final List<Husn.Dhikr> all = adhkar;
        final android.content.Context app = getApplicationContext();
        final TextView b = keep;
        b.setEnabled(false);
        new Thread(() -> {
            int n = 0;
            for (Husn.Dhikr d : all) {
                try { if (!d.file.isEmpty()) Husn.get(app, d); } catch (IOException | RuntimeException e) {
                    main.post(() -> { b.setText(t("تعذّر، أعد المحاولة", "Failed, try again")); b.setEnabled(true); });
                    return;
                }
                final int have = ++n;
                main.post(() -> b.setText(L.digits(this, t(have + " من " + all.size(), have + " of " + all.size()))));
            }
            main.post(() -> { b.setText(t("على الجهاز", "On the TV")); b.setEnabled(true); });
        }).start();
    }

    private void labels() {
        pause.setText(paused ? t("تابع", "Go on") : t("إيقاف", "Pause"));
        mode.setText(listenOnly() ? t("استماع فقط", "Listen only") : t("ردّد معه", "Say it after"));
        if (paused && turn != null) turn.setText("");
    }

    private void step(int by) {
        if (adhkar == null || at + by < 0 || at + by >= adhkar.size()) return;
        at += by;
        paused = false;
        labels();
        show();
    }

    private void show() {
        hush();
        time = 1;
        words.setText(adhkar.get(at).text);
        words.setTextSize(TypedValue.COMPLEX_UNIT_PX, ((adhkar.get(at).text.length() > 350 ? 36 : 46) * u) * Fonts.k);
        scroll.scrollTo(0, 0);
        play();
    }

    private void count() {
        where.setText(L.digits(this, t("الذكر " + (at + 1) + " من " + adhkar.size() + "  ·  المرة " + time + " من " + adhkar.get(at).repeat,
                (at + 1) + " of " + adhkar.size() + "  ·  time " + time + " of " + adhkar.get(at).repeat)));
    }

    private void progress(float part) {
        View track = (View) bar.getParent();
        bar.getLayoutParams().width = Math.round(track.getWidth() * Math.max(0, Math.min(1, part)));
        bar.requestLayout();
    }

    private void play() {
        hush();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        QuranPlayer.stop(this);   // never two voices at once
        IbtihalPlayer.stop(this);
        final int mine = ticket;
        final Husn.Dhikr d = adhkar.get(at);
        count();
        if (d.file.isEmpty()) {   // there is no recording of this one: it is read, then on to the next
            turn.setText(t("لا يوجد تسجيل لهذا الذكر، اقرأه", "No recording for this one. Read it"));
            progress(0);
            main.postDelayed(() -> { if (mine == ticket) said(Math.max(6000, d.text.length() * 90), true); }, 100);
            return;
        }
        turn.setText(t("اسمع", "Listen"));
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            File got = null;
            try { got = Husn.get(app, d); } catch (IOException | RuntimeException ignored) { }
            final File f = got;
            main.post(() -> {
                if (mine != ticket) return;
                if (f == null) { failed(); return; }
                try {
                    player = new MediaPlayer();
                    player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
                    player.setDataSource(f.getPath());
                    player.setOnCompletionListener(p -> said(p.getDuration(), false));
                    player.setOnErrorListener((p, a, b) -> { failed(); return true; });
                    player.prepare();
                    player.start();
                    follow(mine);
                } catch (IOException | RuntimeException e) {
                    failed();
                }
            });
        }).start();
    }

    /** the bar follows the recording */
    private void follow(final int mine) {
        if (mine != ticket || player == null) return;
        try {
            int all = player.getDuration();
            if (all > 0 && player.isPlaying()) progress(player.getCurrentPosition() / (float) all);
        } catch (IllegalStateException ignored) { }
        main.postDelayed(() -> follow(mine), 300);
    }

    /** after one saying: a quiet to say it in; 'silent' where nothing was heard, so the quiet is all there is */
    private void said(int length, boolean silent) {
        final int mine = ++ticket;
        progress(1);
        Runnable on = () -> {
            if (mine != ticket) return;
            if (time < adhkar.get(at).repeat) {
                time++;
                play();
            } else if (at < adhkar.size() - 1) {
                at++;
                show();
            } else {
                hush();
                paused = true;
                labels();
                turn.setText(t("تقبّل الله. أتممت الباب", "You finished the chapter"));
            }
        };
        if (listenOnly() && !silent) {
            main.postDelayed(on, 700);
            return;
        }
        turn.setText(silent ? t("لا يوجد تسجيل لهذا الذكر، اقرأه", "No recording for this one. Read it") : t("دورك، ردّد الآن", "Your turn, say it now"));
        main.postDelayed(on, Math.max(2500, length + 1000));
    }

    private void failed() {
        hush();
        paused = true;
        labels();
        turn.setText(t("تعذّر تشغيل الصوت، تأكد من الإنترنت", "Could not play. Check the internet"));
    }

    /** stops the sound and forgets whatever was waiting to happen */
    private void hush() {
        ticket++;
        if (player != null) {
            player.release();
            player = null;
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override public void onBackPressed() {
        if (chapter != null) pick(chapter.id);
        else super.onBackPressed();
    }

    /** steps aside for the prayer, and goes on only if the prayer is what stopped it */
    private final Brain.Voice voice = new Brain.Voice() {
        private boolean held;
        @Override public void hold() {
            if (chapter == null || adhkar == null || paused) return;
            held = true;
            hush();
            paused = true;
            labels();
        }
        @Override public void back() {
            if (!held) return;
            held = false;
            if (!paused || chapter == null || adhkar == null) return;
            paused = false;
            labels();
            play();
        }
    };

    @Override protected void onStart() {
        super.onStart();
        Brain.voice(voice);
    }

    @Override protected void onStop() {
        Brain.silent(voice);
        if (chapter != null && adhkar != null && !paused) {
            hush();
            paused = true;
            labels();
        }
        super.onStop();
    }
}
