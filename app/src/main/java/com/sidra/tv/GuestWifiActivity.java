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

        LinearLayout both = row();
        // the code, on a card of the home's own glass
        GlassCard left = glass(false);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER);
        left.setPadding(px(34), px(34), px(34), px(34));
        if (code != null) left.addView(BridgeActivity.plate(this, code), new LinearLayout.LayoutParams(px(400), px(400)));
        else left.addView(chip(R.drawable.ic_wifi, 200), new LinearLayout.LayoutParams(px(200), px(200)));
        both.addView(left, size(468, 468, 16));

        LinearLayout fields = stack();
        fields.setClipChildren(false);
        fields.addView(field("name", R.drawable.ic_wifi, t("اسم الشبكة", "Network name"), name, () ->
                TextSheet.exact(this, t("اسم الشبكة", "Network name"), name, 32, typed -> save("guest_wifi_name", typed[0]))), size(820, 222, 0));
        LinearLayout.LayoutParams second = size(820, 222, 0);
        second.topMargin = px(24);
        fields.addView(field("pass", R.drawable.ic_lock, t("كلمة السر", "Password"), pass.isEmpty() ? (name.isEmpty() ? "" : t("من غير كلمة سر", "No password")) : pass, () ->
                TextSheet.exact(this, t("كلمة السر (٨ حروف على الأقل)", "Password (8 characters or more)"), pass, 63, typed -> save("guest_wifi_pass", typed[0]))), second);
        both.addView(fields, size(820, 468, 16));
        add(both, -1, -2, 48);
        space(1.3f);

        final View to = column.findViewWithTag(focus);
        if (to != null) to.post(to::requestFocus);
    }

    private void save(String pref, String value) {
        if (pref.endsWith("pass") && !value.isEmpty() && value.length() < 8) { show(t("كلمة السر لازم ٨ حروف على الأقل", "At least 8 characters")); return; }
        Prefs.put(this, pref, value);
        show(null);
    }

    private LinearLayout.LayoutParams size(int w, int h, int side) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(w), px(h));
        l.setMargins(px(side), 0, px(side), 0);
        return l;
    }

    private View field(final String tag, int icon, String label, String value, final Runnable edit) {
        final GlassCard g = glass(true);
        g.setTag(tag);
        g.setLayoutDirection(L.dir(this));
        g.setOrientation(LinearLayout.HORIZONTAL);
        g.setGravity(Gravity.CENTER_VERTICAL);
        g.setPadding(px(44), 0, px(44), 0);
        g.addView(chip(icon, 100), new LinearLayout.LayoutParams(px(100), px(100)));
        LinearLayout words = stack();
        words.addView(line(label, 24, 0xB0FFFFFF, false), spaced(0));
        // shown exactly as typed: a password with its digits turned Arabic is a wrong password
        TextView v = line("", 46, 0xFFFFFFFF, true);
        v.setText(value.isEmpty() ? t("اضغط للكتابة", "Press to type") : value);
        v.setSingleLine(true);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(v, spaced(14));
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, -2, 1f);
        wl.setMarginStart(px(34));
        g.addView(words, wl);
        press(g, () -> {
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

    private void press(final GlassCard g, Runnable does) {
        g.setOnClickListener(v -> does.run());
        g.setOnFocusChangeListener((v, on) -> {
            g.solid = on;
            g.tintColor = on ? 0xFFFFFFFF : 0x4D1A1C24;
            g.animate().scaleX(on ? 1.012f : 1f).scaleY(on ? 1.012f : 1f).setDuration(160).start();
            ink(g, on);
            g.invalidate();
        });
    }

    private void ink(View v, boolean dark) {
        if (v instanceof TextView) {
            TextView w = (TextView) v;
            int alpha = w.getCurrentTextColor() >>> 24;
            w.setTextColor((alpha << 24) | (dark ? SettingsLook.INK & 0xFFFFFF : 0xFFFFFF));
        } else if (v instanceof ImageView && !"photo".equals(v.getTag())) {   // a picture is not a sign: never tinted
            ((ImageView) v).setImageTintList(ColorStateList.valueOf(dark ? SettingsLook.INK : 0xFFFFFFFF));
            v.setBackgroundTintList(ColorStateList.valueOf(dark ? 0x221D1D1F : 0x2BFFFFFF));
        } else if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup all = (android.view.ViewGroup) v;
            for (int i = 0; i < all.getChildCount(); i++) ink(all.getChildAt(i), dark);
        }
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

    private LinearLayout stack() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(L.dir(this));
        return l;
    }

    private LinearLayout.LayoutParams spaced(int top) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = px(top);
        return l;
    }
}
