package com.sidra.tv;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.List;

/** The Quran library: the ibtihalat's page and player, with the reciters in a grid and the screen saver's choice. */
public class QuranLibActivity extends IbtihalActivity {

    @Override String pageTitle() { return t("مكتبة القرآن", "Quran library"); }
    @Override String peopleTab() { return t("القراء", "Reciters"); }
    @Override String listsKey() { return "quran_lists"; }
    @Override List<Ibtihal.Sheikh> read(Context app) throws IOException {
        List<Ibtihal.Sheikh> all = QuranLib.load(app);
        QuranLib.refreshPictures(app);
        return all;
    }

    private boolean forSaver() { return getIntent().getBooleanExtra("saver", false); }

    /** under the tabs: what listening costs, and, before anything is on the television, one press for Al-Baqara */
    @Override void underTabs() {
        add(text(forSaver() ? t("اختر القارئ الذي يُسمع في شاشة التوقف", "Choose the reciter for the screen saver")
                : t("الاستماع أونلاين يستهلك حوالي ٦٠ ميجا في الساعة", "Listening online uses about 60 MB an hour"), 22, 0xB3FFFFFF, Fonts.medium(this)), -2, -2, 16);
        final Ibtihal.Track baqara = starter();
        if (baqara == null || Ibtihal.has(this, baqara) || !kept().isEmpty()) return;
        TextView b = button(t("نزّل سورة البقرة لتسمعها بدون نت · " + baqara.sheikhName, "Download Al-Baqara to hear it offline · " + baqara.sheikhName), false, () -> askDownload(java.util.Collections.singletonList(baqara)));
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 22 * u);
        add(b, -2, px(60), 12);
    }

    /** Al-Baqara by the reciter chosen for the Recitation page, else by Al-Afasy */
    private Ibtihal.Track starter() {
        String server = Prefs.get(this, "reciter_server", "");
        Ibtihal.Sheikh pick = null;
        for (Ibtihal.Sheikh s : sheikhs) {
            if (!server.isEmpty() && server.equals(s.server)) { pick = s; break; }
            if (pick == null && s.id.equals(QuranLib.PREFIX + "afasy")) pick = s;
        }
        if (pick != null) for (Ibtihal.Track r : pick.tracks) if (r.surah == 2) return r;
        return null;
    }

    /** five reciters to a row; one who has only part of the mushaf says how much of it */
    @Override View people() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, px(16), 0, px(30));
        grid.setClipChildren(false);
        LinearLayout line = null;
        View focus = null;
        String chosen = open != null ? open.id : forSaver() ? Prefs.get(this, "saver_reciter", "") : "";
        for (int i = 0; i < sheikhs.size(); i++) {
            if (i % 5 == 0) {
                line = row();
                line.setGravity(Gravity.START);
                grid.addView(line, new LinearLayout.LayoutParams(-2, -2));
            }
            final Ibtihal.Sheikh s = sheikhs.get(i);
            View card = reciter(s);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(330), px(440));
            l.setMargins(px(12), px(12), px(12), px(12));
            line.addView(card, l);
            if (i == 0 || s.id.equals(chosen)) focus = card;
        }
        LinearLayout centred = new LinearLayout(this);
        centred.setGravity(Gravity.CENTER_HORIZONTAL);
        centred.setClipChildren(false);
        centred.addView(grid, new LinearLayout.LayoutParams(-2, -2));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(centred);
        View box = boxed(scroll);
        box.setTag(focus);
        return box;
    }

    private View reciter(Ibtihal.Sheikh s) {
        final GlassCard card = new GlassCard(this, px(34));
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(px(16), px(10), px(16), px(10));
        card.setFocusable(true);
        card.setClickable(true);
        final TextView name = text(s.name, s.name.length() > 18 ? 23 : 28, 0xFFFFFFFF, Fonts.bold(this));
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(face(s, 298, 298, 24), new LinearLayout.LayoutParams(px(298), px(298)));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
        nl.topMargin = px(16);
        card.addView(name, nl);
        String part = s.surahs == 114 ? t("المصحف كامل", "The whole mushaf")
                : s.surahs > 0 ? t(s.surahs + " سورة من ١١٤", s.surahs + " of 114 surahs") : t(s.tracks.size() + " تلاوة", s.tracks.size() + " recordings");
        final TextView count = text(part, 20, 0xB3FFFFFF, Fonts.medium(this));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
        cl.topMargin = px(8);
        card.addView(count, cl);
        Runnable paint = () -> {
            boolean f = card.hasFocus();
            SettingsLook.card(card, f);
            name.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            count.setTextColor(f ? SettingsLook.INK_SUB : 0xB3FFFFFF);
        };
        card.setOnFocusChangeListener((v, f) -> paint.run());
        card.setOnClickListener(v -> {
            open = s;
            openList = null;
            tracks();
        });
        paint.run();
        return card;
    }

    /** on a reciter's page: make him the screen saver's voice */
    @Override View extraHead() {
        if (open == null) return null;
        final Ibtihal.Sheikh s = open;
        boolean is = SaverSound.mode(this).equals(SaverSound.RECITER) && s.id.equals(Prefs.get(this, "saver_reciter", ""));
        final TextView[] b = new TextView[1];
        b[0] = button(is ? t("صوت شاشة الإيقاف الآن", "The screen saver's voice") : t("اجعله صوت شاشة الإيقاف", "Use for the screen saver"), is, () -> {
            QuranLib.useForSaver(this, s);
            b[0].setText(t("صوت شاشة الإيقاف الآن", "The screen saver's voice"));
            Toast.makeText(this, t("ستسمع " + s.name + " في شاشة التوقف", s.name + " will play on the screen saver"), Toast.LENGTH_SHORT).show();
            for (Ibtihal.Track r : s.tracks) if (!Ibtihal.has(this, r)) {
                confirm(t("ستعمل من الإنترنت. تحب تنزّلها؟", "It will play from the internet. Download it?"),
                        t("نزّلها على التلفزيون", "Download to the TV"), () -> askDownload(s.tracks), t("من الإنترنت", "From the internet"));
                return;
            }
        });
        return b[0];
    }
}
