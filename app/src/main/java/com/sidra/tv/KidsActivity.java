package com.sidra.tv;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;

/**
 * Memorising for children: Al-Fatiha and Juz Amma, the shortest first. Each ayah is heard, then there is a quiet as long
 * as the ayah for the child to say it, a few times over, and on to the next. What has been heard once is kept.
 */
public class KidsActivity extends AddonPage {
    /** AlQuran Cloud's name for the recitation, the sheikh in Arabic and in English, its bitrate. Al-Husary first: slow and clear */
    private static final String[][] SHEIKHS = {
            {"ar.husary", "الحصري", "Al-Husary", "128"},
            {"ar.minshawi", "المنشاوي", "Al-Minshawi", "128"},
            {"ar.abdulbasitmurattal", "عبد الباسط", "Abdul Basit", "192"},
            {"ar.alafasy", "العفاسي", "Al-Afasy", "128"},
            {"ar.abdurrahmaansudais", "السديس", "As-Sudais", "192"},
            {"ar.mahermuaiqly", "المعيقلي", "Al-Muaiqly", "128"},
            {"ar.hudhaify", "الحذيفي", "Al-Hudhaify", "128"},
            {"ar.muhammadayyoub", "محمد أيوب", "Muhammad Ayyub", "128"},
    };
    /** what is being brought to stay, one ayah after another; it goes on if the page is left */
    private static final java.util.concurrent.ExecutorService KEEPER = java.util.concurrent.Executors.newSingleThreadExecutor();
    private static volatile int wanted, brought;
    private static volatile boolean broke;
    private static volatile Runnable watcher;
    private final java.util.Map<Integer, TextView> tiles = new java.util.HashMap<>();
    private TextView fetchAll, fetchOne;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Mushaf mushaf;
    private MediaPlayer player;
    private int surah, ayah, time, ticket;
    private boolean paused;
    private TextView where, words, turn, pause, repeatButton;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            mushaf = new Mushaf(this);
        } catch (IOException | RuntimeException e) {
            finish();
            return;
        }
        pick(114);
    }

    private int repeats() {
        try { return Integer.parseInt(Prefs.get(this, "kids_repeat", "3")); } catch (NumberFormatException e) { return 3; }
    }

    private String[] sheikh() {
        String id = Prefs.get(this, "kids_sheikh", SHEIKHS[0][0]);
        for (String[] s : SHEIKHS) if (s[0].equals(id)) return s;
        return SHEIKHS[0];
    }

    private int first(int s) {
        int n = 1;
        for (int i = 1; i < s; i++) n += mushaf.surahAyat[i];
        return n;
    }

    private boolean onDevice(int s) {
        String edition = sheikh()[0];
        for (int a = 0, n = first(s); a < mushaf.surahAyat[s]; a++) if (Recitations.kept(this, edition, n + a).length() == 0) return false;
        return true;
    }

    /** brings these surahs in the chosen sheikh's voice, to be heard without the internet from then on */
    private void fetch(int... surahs) {
        if (brought < wanted) return;   // one lot at a time
        final String[] who = sheikh();
        final java.util.List<Integer> numbers = new java.util.ArrayList<>();
        for (int s : surahs) for (int a = 0, n = first(s); a < mushaf.surahAyat[s]; a++) if (Recitations.kept(this, who[0], n + a).length() == 0) numbers.add(n + a);
        if (numbers.isEmpty()) return;
        wanted = numbers.size();
        brought = 0;
        broke = false;
        final android.content.Context app = getApplicationContext();
        final Handler ui = new Handler(Looper.getMainLooper());
        KEEPER.execute(() -> {
            for (int n : numbers) {
                try {
                    Recitations.keep(app, who[0], Integer.parseInt(who[3]), n);
                } catch (IOException | RuntimeException e) {
                    broke = true;
                    break;
                }
                brought++;
                ui.post(() -> { if (watcher != null) watcher.run(); });
            }
            wanted = brought = 0;
            ui.post(() -> { if (watcher != null) watcher.run(); });
        });
        paintFetch();
    }

    private String coming() { return L.digits(this, t("يُنزَّل " + brought + " من " + wanted, "Fetching " + brought + " of " + wanted)); }

    /** the download buttons and the marks on the surahs */
    private void paintFetch() {
        boolean busy = brought < wanted;
        if (surah == 0) {
            int have = 0;
            for (java.util.Map.Entry<Integer, TextView> e : tiles.entrySet()) {
                int s = e.getKey();
                boolean here = onDevice(s);
                if (here) have++;
                String under = done(s) ? t("أتممتها", "Done") : L.digits(this, mushaf.surahAyat[s] + t(" آيات", " ayat"));
                e.getValue().setText(mushaf.names[s] + "\n" + under + (here ? t(" · على الجهاز", " · kept") : ""));
            }
            if (fetchAll != null) fetchAll.setText(busy ? coming() : broke ? t("تعذّر التنزيل، اضغط للمحاولة", "Failed. Press to try again")
                    : have == tiles.size() ? t("كل السور على الجهاز", "All surahs are on the TV") : t("نزّل كل السور بصوته", "Fetch every surah in this voice"));
        } else if (fetchOne != null) {
            fetchOne.setText(busy ? coming() : onDevice(surah) ? t("على الجهاز", "On the TV") : t("تنزيل السورة", "Fetch the surah"));
        }
    }

    private boolean done(int s) { return Prefs.get(this, "kids_done_" + s, "0").equals("1"); }

    /** the page of surahs */
    private void pick(int focus) {
        hush();
        surah = 0;
        column.removeAllViews();
        tiles.clear();
        int learnt = done(1) ? 1 : 0;
        for (int s = 78; s <= 114; s++) if (done(s)) learnt++;
        title(t("تحفيظ الأطفال", "Memorising for children"), learnt == 0 ? t("اختر سورة، واسمع ثم ردّد  ·  الضغطة المطوّلة تنزّلها على الجهاز", "Choose a surah, listen, then say it  ·  hold OK to keep it on the TV")
                : t("أتممت " + learnt + " من 38 سورة، أحسنت", learnt + " of 38 surahs done. Well done"));
        String[] chosen = sheikh();
        LinearLayout voices = row();
        for (final String[] who : SHEIKHS) {
            TextView v = button(ar ? who[1] : who[2], who == chosen, () -> {
                Prefs.put(this, "kids_sheikh", who[0]);
                pick(surah == 0 ? focus : surah);
            });
            v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (23 * u) * Fonts.k);
            v.setPadding(px(6), 0, px(6), px(4));
            LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(px(184), px(62));
            vl.setMargins(px(6), 0, px(6), 0);
            voices.addView(v, vl);
        }
        add(voices, -1, -2, 22);
        fetchAll = button("", false, () -> {
            int[] all = new int[38];
            all[0] = 1;
            for (int i = 1; i < 38; i++) all[i] = 115 - i;
            fetch(all);
        });
        add(fetchAll, px(620), px(66), 16);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, px(14), 0, px(40));
        grid.setClipChildren(false);
        LinearLayout line = null;
        TextView first = null;
        for (int i = 0; i < 38; i++) {
            final int s = i == 0 ? 1 : 115 - i;   // Al-Fatiha, then from An-Nas back to An-Naba
            if (i % 5 == 0) {
                line = row();
                line.setGravity(Gravity.START);
                grid.addView(line);
            }
            TextView b = button(mushaf.names[s] + "\n" + (done(s) ? t("أتممتها", "Done") : L.digits(this, mushaf.surahAyat[s] + t(" آيات", " ayat"))), done(s), () -> begin(s));
            b.setPadding(px(8), 0, px(8), px(4));
            b.setOnLongClickListener(v -> { fetch(s); return true; });
            tiles.put(s, b);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(300), px(124));
            l.setMargins(px(10), px(10), px(10), px(10));
            line.addView(b, l);
            if (s == focus || first == null) first = b;
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout middle = new LinearLayout(this);
        middle.setGravity(Gravity.CENTER_HORIZONTAL);
        middle.addView(grid, new LinearLayout.LayoutParams(-2, -2));
        scroll.addView(middle);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 0, 1f);
        sl.topMargin = px(20);
        column.addView(boxed(scroll), sl);
        paintFetch();
        first.post(first::requestFocus);
    }

    /** the lesson: one ayah large, and what to do now */
    private void begin(int s) {
        surah = s;
        ayah = 1;
        column.removeAllViews();
        title(t("سورة " + mushaf.names[s], mushaf.names[s]), null);
        where = text("", 28, 0xD9FFFFFF, Fonts.medium(this));
        add(where, -2, -2, 14);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(px(60), px(20), px(60), px(20));
        sheet.setBackground(Glass.fill(SettingsLook.GLASS, px(44)));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        words = text("", 76, 0xFFFFFFFF, mushaf.khatt);
        words.setLineSpacing(0, 1.15f);
        scroll.addView(words);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        add(sheet, px(1560), px(500), 22);
        turn = text("", 38, 0xFFFFFFFF, Fonts.bold(this));
        add(turn, -2, -2, 24);
        LinearLayout buttons = row();
        pause = button("", false, () -> {
            paused = !paused;
            if (paused) hush();
            else play();
            labels();
        });
        TextView next = button(t("الآية التالية", "Next ayah"), false, () -> step(1));
        TextView back = button(t("الآية السابقة", "Previous"), false, () -> step(-1));
        repeatButton = button("", false, () -> {
            int r = repeats();
            Prefs.put(this, "kids_repeat", String.valueOf(r == 3 ? 5 : r == 5 ? 7 : 3));
            labels();
        });
        fetchOne = button("", false, () -> fetch(surah));
        for (TextView b : new TextView[] {back, pause, next, repeatButton, fetchOne}) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(290), px(80));
            l.setMargins(px(12), 0, px(12), 0);
            buttons.addView(b, l);
        }
        add(buttons, -1, -2, 28);
        paused = false;
        labels();
        paintFetch();
        show();
        pause.post(pause::requestFocus);
    }

    private void labels() {
        pause.setText(paused ? t("تابع", "Go on") : t("توقّف", "Pause"));
        repeatButton.setText(L.digits(this, t("التكرار: " + repeats(), "Repeat: " + repeats())));
        if (paused) turn.setText("");
    }

    private void step(int by) {
        int to = ayah + by;
        if (to < 1 || to > mushaf.surahAyat[surah]) return;
        ayah = to;
        paused = false;
        labels();
        show();
    }

    private void show() {
        hush();
        time = 1;
        where.setText(L.digits(this, t("الآية " + ayah + " من " + mushaf.surahAyat[surah], "Ayah " + ayah + " of " + mushaf.surahAyat[surah])));
        words.setText(mushaf.ayahText(surah * 1000 + ayah).replace(" ", "  \u2002"));   // this font's own space is too narrow to part the words
        play();
    }

    private void play() {
        hush();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        QuranPlayer.stop(this);   // never two voices at once
        final int mine = ticket;
        int number = ayah;
        for (int s = 1; s < surah; s++) number += mushaf.surahAyat[s];
        final int n = number;
        final String[] who = sheikh();
        turn.setText(L.digits(this, t("اسمع  ·  " + time + " من " + repeats(), "Listen  ·  " + time + " of " + repeats())));
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            File got = null;
            try { got = Recitations.get(app, who[0], Integer.parseInt(who[3]), n); } catch (IOException | RuntimeException ignored) { }
            final File f = got;
            main.post(() -> {
                if (mine != ticket) return;
                if (f == null) { failed(); return; }
                try {
                    player = new MediaPlayer();
                    player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                    player.setDataSource(f.getPath());
                    player.setOnCompletionListener(p -> yourTurn(Math.max(2500, p.getDuration() + 1000)));
                    player.setOnErrorListener((p, a, b) -> { failed(); return true; });
                    player.prepare();
                    player.start();
                } catch (IOException | RuntimeException e) {
                    failed();
                }
            });
        }).start();
    }

    private void failed() {
        hush();
        paused = true;
        labels();
        turn.setText(t("تعذّر تشغيل التلاوة، تأكد من الإنترنت", "Could not play. Check the internet"));
    }

    /** the quiet in which the child says it */
    private void yourTurn(int millis) {
        final int mine = ticket;
        turn.setText(t("دورك، ردّد الآية", "Your turn, say the ayah"));
        main.postDelayed(() -> {
            if (mine != ticket) return;
            if (time < repeats()) {
                time++;
                play();
            } else if (ayah < mushaf.surahAyat[surah]) {
                ayah++;
                show();
            } else {
                Prefs.put(this, "kids_done_" + surah, "1");
                hush();
                paused = true;
                labels();
                turn.setText(t("أحسنت! أتممت سورة " + mushaf.names[surah], "Well done! You finished " + mushaf.names[surah]));
            }
        }, millis);
    }

    /** stops the sound and forgets whatever was waiting to happen */
    private void hush() {
        ticket++;
        main.removeCallbacksAndMessages(null);
        if (player != null) {
            player.release();
            player = null;
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override protected void onResume() {
        super.onResume();
        watcher = () -> { if (mushaf != null) paintFetch(); };
    }

    @Override protected void onPause() {
        watcher = null;
        super.onPause();
    }

    @Override public void onBackPressed() {
        if (surah != 0) pick(surah);
        else super.onBackPressed();
    }

    /** steps aside for the prayer, and goes on only if the prayer is what stopped it */
    private final Brain.Voice voice = new Brain.Voice() {
        private boolean held;
        @Override public void hold() {
            if (surah == 0 || paused) return;
            held = true;
            hush();
            paused = true;
            labels();
        }
        @Override public void back() {
            if (!held) return;
            held = false;
            if (!paused || surah == 0) return;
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
        if (surah != 0 && !paused) {
            hush();
            paused = true;
            labels();
        }
        super.onStop();
    }
}
