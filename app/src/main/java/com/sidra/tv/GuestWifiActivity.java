package com.sidra.tv;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * «واي فاي الضيوف»: the guest network's name and password, and a code a guest's camera joins it with. The network itself is made on
 * the router; a television app is not allowed to make or police one, so nothing here pretends to.
 */
public class GuestWifiActivity extends AddonPage {
    private Backdrop photo;
    private String focus = "name";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        android.view.ViewGroup root = (android.view.ViewGroup) column.getParent();
        for (int i = 0; i < root.getChildCount(); i++)
            if (root.getChildAt(i) instanceof SettingsLook.BlurBg) photo = ((SettingsLook.BlurBg) root.getChildAt(i)).photo();
        show(null);
    }

    private void show(String said) {
        column.removeAllViews();
        final String name = Prefs.get(this, "guest_wifi_name", ""), pass = Prefs.get(this, "guest_wifi_pass", "");
        final boolean[][] code = name.isEmpty() ? null : Qr.make(join(name, pass));

        space(1f);
        title(t("واي فاي الضيوف", "Guest Wi-Fi"), said != null ? said : name.isEmpty() ? t("اكتب اسم شبكة الضيوف اللي عاملها في الراوتر", "Type the name of the guest network made on your router")
                : code == null ? t("الاسم وكلمة السر أطول من اللي يسعه الرمز", "Too long to fit in a code") : t("أهلاً بالضيف: وجّه كاميرا الموبايل على الرمز", "Welcome: point the phone's camera at the code"));

        // one quiet column: the code in its frame, and under it two small frames of the same width
        GlassCard card = glass(false);
        card.setGravity(Gravity.CENTER);
        if (code != null) card.addView(BridgeActivity.plate(this, code), new LinearLayout.LayoutParams(px(360), px(360)));
        else card.addView(chip(R.drawable.ic_wifi, 160), new LinearLayout.LayoutParams(px(160), px(160)));
        add(card, px(560), px(420), 34);
        add(field("name", R.drawable.ic_wifi, t("الشبكة", "Network"), name, () ->
                TextSheet.exact(this, t("اسم الشبكة", "Network name"), name, 32, typed -> save("guest_wifi_name", typed[0]))), px(560), px(92), 16);
        add(field("pass", R.drawable.ic_lock, t("كلمة السر", "Password"), pass.isEmpty() ? (name.isEmpty() ? "" : t("من غير كلمة سر", "No password")) : pass, () ->
                TextSheet.exact(this, t("كلمة السر (٨ حروف على الأقل)", "Password (8 characters or more)"), pass, 63, typed -> save("guest_wifi_pass", typed[0]))), px(560), px(92), 12);
        space(1.2f);

        final View to = column.findViewWithTag(focus);
        if (to != null) to.post(to::requestFocus);
    }

    private void save(String pref, String value) {
        if (pref.endsWith("pass") && !value.isEmpty() && value.length() < 8) { show(t("كلمة السر لازم ٨ حروف على الأقل", "At least 8 characters")); return; }
        Prefs.put(this, pref, value);
        show(null);
    }

    /** a slim frame of glass: the sign and what it is on one side, the value on the other */
    private View field(final String tag, int icon, String label, String value, final Runnable edit) {
        final GlassCard g = new GlassCard(this, px(30));
        g.source = photo;
        g.setFocusable(true);
        g.setClickable(true);
        g.setTag(tag);
        g.setLayoutDirection(L.dir(this));
        g.setOrientation(LinearLayout.HORIZONTAL);
        g.setGravity(Gravity.CENTER_VERTICAL);
        g.setPadding(px(18), 0, px(30), 0);
        g.setPaddingRelative(px(18), 0, px(30), 0);
        g.addView(chip(icon, 58), new LinearLayout.LayoutParams(px(58), px(58)));
        TextView l = line(label, 23, 0xB8FFFFFF, false);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
        ll.setMarginStart(px(18));
        g.addView(l, ll);
        // shown exactly as typed: a password with its digits turned Arabic is a wrong password
        TextView v = line("", 30, 0xFFFFFFFF, true);
        v.setText(value.isEmpty() ? t("اضغط للكتابة", "Press to type") : value);
        v.setSingleLine(true);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(0, -2, 1f);
        vl.setMarginStart(px(20));
        g.addView(v, vl);
        // a calm focus: the glass brightens a little and takes a fine white edge
        g.setOnFocusChangeListener((x, on) -> {
            g.animate().scaleX(on ? 1.025f : 1f).scaleY(on ? 1.025f : 1f).setDuration(140).start();   // the glass stays dark, so the words stay readable
            android.graphics.drawable.GradientDrawable edge = new android.graphics.drawable.GradientDrawable();
            edge.setCornerRadius(px(30));
            edge.setStroke(Math.max(2, px(3)), 0xE6FFFFFF);
            g.setForeground(on ? edge : null);
            g.invalidate();
        });
        g.setOnClickListener(x -> {
            if (Scenes.guests(this)) return;   // a guest may join, not rename
            focus = tag;
            edit.run();
        });
        return g;
    }

    /** the text every phone camera understands as "join this network" */
    static String join(String name, String pass) {
        return "WIFI:T:" + (pass.isEmpty() ? "nopass" : "WPA") + ";S:" + safe(name) + ";" + (pass.isEmpty() ? "" : "P:" + safe(pass) + ";") + ";";
    }

    private static String safe(String s) { return s.replaceAll("([\\\\;,:\"])", "\\\\$1"); }

    private GlassCard glass(boolean focusable) {
        GlassCard g = new GlassCard(this, px(40));
        g.source = photo;
        g.setFocusable(focusable);
        g.setClickable(focusable);
        return g;
    }

    /** one of the project's own signs in a round of glass */
    private ImageView chip(int icon, int size) {
        ImageView i = new ImageView(this);
        i.setImageResource(icon);
        i.setImageTintList(ColorStateList.valueOf(0xFFFFFFFF));
        android.graphics.drawable.GradientDrawable round = new android.graphics.drawable.GradientDrawable();
        round.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        round.setColor(0xFFFFFFFF);
        i.setBackground(round);
        i.setBackgroundTintList(ColorStateList.valueOf(0x2BFFFFFF));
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
