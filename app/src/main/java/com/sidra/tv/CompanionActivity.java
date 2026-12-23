package com.sidra.tv;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * «تطبيق الموبايل»: a code the phone's camera opens on the app's page, with a code to type beside it for a phone that cannot scan.
 * How to move from a copy that came before the new signing key is behind a button, so only who needs it reads it.
 * Extra "old" opens straight on that part.
 */
public class CompanionActivity extends AddonPage {
    static final String PAGE = "diagoo1.github.io/Sidra-Mobile";
    /** the Downloader app's code for Sidra TV; it always leads to the latest release */
    private static final String TV_CODE = "2675484";
    /** the same for the full phone app; a browser takes it after aftv.news/ */
    private static final String PHONE_CODE = "4149828";

    private Backdrop photo;
    private boolean old;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        old = state != null ? state.getBoolean("old") : getIntent().getBooleanExtra("old", false);
        android.view.ViewGroup root = (android.view.ViewGroup) column.getParent();
        for (int i = 0; i < root.getChildCount(); i++)
            if (root.getChildAt(i) instanceof SettingsLook.BlurBg) photo = ((SettingsLook.BlurBg) root.getChildAt(i)).photo();
        show();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("old", old);
    }

    private void show() {
        column.removeAllViews();
        if (old) moving(); else app();
        TextView other = button(old ? t("رمز التطبيق", "The app's code") : t("عندك نسخة قديمة؟", "Have an older version?"), false, () -> { old = !old; show(); });
        other.setMinWidth(px(320));
        add(other, -2, px(80), 40);
        space(1f);
        other.requestFocus();
    }

    /** one wide card: the code on one side, what it is and the address on the other */
    private void app() {
        title(t("تطبيق الموبايل", "The phone app"), t("تحكّم في التلفزيون وخصّصه من موبايلك", "Control and customise the TV from your phone"));
        space(1f);
        GlassCard card = glass(44);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(px(52), px(52), px(52), px(52));
        boolean[][] code = Qr.make("https://" + PAGE + "/");
        if (code != null) card.addView(BridgeActivity.plate(this, code), new LinearLayout.LayoutParams(px(440), px(440)));
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, -2, 1f);
        sl.setMarginStart(px(64));
        card.addView(side, sl);
        side.addView(way(R.drawable.ic_phone, t("بالكاميرا", "With the camera"), t("صوّر الرمز، وافتح الصفحة، ثم نزّل التطبيق", "Scan the code, open the page, then get the app")));
        View line = new View(this);
        line.setBackgroundColor(0x24FFFFFF);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, Math.max(1, px(2)));
        ll.setMargins(0, px(30), 0, px(30));
        side.addView(line, ll);
        side.addView(way(R.drawable.ic_globe, t("أو اكتب الكود", "Or type the code"), t("في تطبيق Downloader، أو العنوان في متصفح الموبايل", "In Downloader, or the address in the phone's browser")));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, px(84));
        cl.topMargin = px(26);
        side.addView(code(PHONE_CODE), cl);
        TextView address = text("", 28, 0xFFFFFFFF, Fonts.bold(this));
        address.setText("aftv.news/" + PHONE_CODE);   // an address keeps its own digits
        address.setTextDirection(View.TEXT_DIRECTION_LTR);
        address.setSingleLine(true);
        address.setBackground(Glass.fill(0x24FFFFFF, px(24)));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, px(60));
        al.topMargin = px(14);
        side.addView(address, al);
        add(card, px(1320), -2, 40);
        space(1f);
    }

    /** six cards, three to a line, each one thing to do */
    private void moving() {
        title(t("الانتقال من نسخة قديمة", "Moving from an older version"),
                t("الجديدة تُثبَّت بجانب القديمة. الخطوات من ٢ إلى ٤ لنقل إعداداتك فقط", "The new one installs beside the old one. Steps 2 to 4 are only for keeping your settings"));
        space(1f);
        View[] steps = {
            step(1, R.drawable.ic_download, t("ثبّت الجديدة", "Install the new one"), t("افتح Downloader على التلفزيون واكتب الكود", "Open Downloader and type the code"), code(TV_CODE)),
            step(2, R.drawable.ic_phone, t("خذ نسخة من القديمة", "Copy your settings"), t("شغّل «التحكم من الهاتف»، ثم نزّلها من «نسخ الإعدادات من الموبايل»", "In the old one: Phone Remote, then \"Settings copies from the phone\""), hint(t("التنزيل متاح ١٠ دقائق", "Open for 10 minutes"))),
            step(3, R.drawable.ic_refresh, t("أرسلها إلى الجديدة", "Send them over"), t("أوقف «التحكم من الهاتف» في القديمة، وشغّله في الجديدة، ثم أرسل النسخة", "Turn Phone Remote off in the old one, on in the new one, then send"), hint(t("للجديدة رمز اقتران خاص بها", "The new one has its own pairing code"))),
            step(4, R.drawable.ic_tick, t("استرجع إعداداتك", "Restore them"), t("في الجديدة: «النسخ الاحتياطي»، ثم «استرجاع النسخة المرسلة من الهاتف»", "In the new one: Backup, then \"Restore the copy sent from the phone\""), hint(t("الرمز السري لا يُنقل، عيّنه من جديد", "The PIN is not copied: set it again"))),
            step(5, R.drawable.ic_h_home, t("اجعلها الرئيسية", "Make it your home"), t("في الجديدة: «إعداد تلفزيوني»، ثم «ابدأ الإعداد». يضبط الصلاحيات أيضًا", "In the new one: TV setup, then Start setup. It sets the permissions too"), hint(t("بعدها يفتح زر الهوم الجديدة", "The Home button then opens it"))),
            step(6, R.drawable.ic_bin, t("احذف القديمة", "Remove the old one"), t("من إعدادات التلفزيون، ثم التطبيقات، بعد أن تتأكد أن كل شيء في مكانه", "In the TV's settings, under Apps, once everything is in its place"), hint(t("القديمة إصدارها 0.17 أو أقل", "The old one is version 0.17 or lower"))),
        };
        LinearLayout line = null;
        for (int i = 0; i < steps.length; i++) {
            if (i % 3 == 0) add(line = row(), -2, -2, i == 0 ? 30 : 28);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(520), px(306));
            l.setMargins(px(14), 0, px(14), 0);
            line.addView(steps[i], l);
        }
        space(1f);
    }

    private View step(int number, int icon, String name, String about, View foot) {
        GlassCard g = glass(36);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setPadding(px(32), px(28), px(32), px(24));
        LinearLayout top = row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(chip(icon, 64), new LinearLayout.LayoutParams(px(64), px(64)));
        TextView n = line(name, 30, 0xFFFFFFFF, true);
        n.setSingleLine(true);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, -2, 1f);
        nl.setMarginStart(px(20));
        top.addView(n, nl);
        TextView no = text(String.valueOf(number), 44, Glass.GOLD, Fonts.bold(this));
        no.setTranslationY(-px(9));   // the font's digits sit low in their line
        top.addView(no, new LinearLayout.LayoutParams(-2, -2));
        g.addView(top, new LinearLayout.LayoutParams(-1, px(64)));
        TextView a = line(about, 23, 0xC8FFFFFF, false);
        a.setMaxLines(2);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, -2);
        al.topMargin = px(16);
        g.addView(a, al);
        g.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));   // what stands at the foot lines up across the cards
        g.addView(foot, new LinearLayout.LayoutParams(-1, px(foot.getTag() == null ? 56 : 76)));
        return g;
    }

    /** the number to type, in a gold frame of its own: the one thing on this page the eye must find first */
    private View code(String number) {
        TextView b = text("", 46, Glass.LIGHT, Fonts.bold(this));
        b.setText(number);   // typed on a keyboard with Latin digits
        b.setTextDirection(View.TEXT_DIRECTION_LTR);
        b.setLetterSpacing(0.16f);
        android.graphics.drawable.GradientDrawable frame = Glass.fill(Glass.tone(0x2E), px(22));
        frame.setStroke(Math.max(2, px(3)), Glass.GOLD);
        b.setTranslationY(-px(6));   // the font's digits sit low in their line
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.addView(b, new android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        box.setBackground(frame);
        box.setTag("code");
        return box;
    }

    /** one thing worth knowing about the step, on a quiet strip */
    private View hint(String s) {
        TextView v = text(s, 21, 0xE6FFFFFF, Fonts.medium(this));
        if (s.contains("0.1")) v.setText(s);   // a version is read as it is written in the TV's settings
        v.setSingleLine(true);
        v.setBackground(Glass.fill(0x1FFFFFFF, px(18)));
        return v;
    }

    /** a sign in a round of glass, a heading and one line under it */
    private View way(int icon, String name, String about) {
        LinearLayout r = row();
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(chip(icon, 76), new LinearLayout.LayoutParams(px(76), px(76)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(line(name, 34, 0xFFFFFFFF, true), new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, -2);
        al.topMargin = px(8);
        words.addView(line(about, 24, 0xC8FFFFFF, false), al);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, -2, 1f);
        wl.setMarginStart(px(24));
        r.addView(words, wl);
        return r;
    }

    private GlassCard glass(float radius) {
        GlassCard g = new GlassCard(this, px(radius));
        g.source = photo;
        g.even = true;
        g.setLayoutDirection(L.dir(this));
        return g;
    }

    private ImageView chip(int icon, int size) {
        ImageView i = new ImageView(this);
        i.setImageResource(icon);
        i.setImageTintList(ColorStateList.valueOf(0xFFFFFFFF));
        i.setBackground(Glass.fill(0x2BFFFFFF, px(size)));
        int in = px(size * 0.26f);
        i.setPadding(in, in, in, in);
        return i;
    }

    private TextView line(String s, float size, int colour, boolean bold) {
        TextView v = text(s, size, colour, bold ? Fonts.bold(this) : Fonts.medium(this));
        v.setGravity(Gravity.START);
        v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return v;
    }
}
