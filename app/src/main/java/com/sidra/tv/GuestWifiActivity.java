package com.sidra.tv;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * «واي فاي الضيوف»: the guest network's name and password, and a code a guest's camera joins it with. The network itself is made on
 * the router; a television app is not allowed to make or police one, so nothing here pretends to.
 */
public class GuestWifiActivity extends AddonPage {
    private String focus = "name";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        show();
    }

    private void show() {
        View had = getCurrentFocus();
        if (had != null && had.getTag(R.id.wifi_key) instanceof String) focus = (String) had.getTag(R.id.wifi_key);
        column.removeAllViews();
        final String name = Prefs.get(this, "guest_wifi_name", ""), pass = Prefs.get(this, "guest_wifi_pass", "");
        boolean[][] code = name.isEmpty() ? null : Qr.make(join(name, pass));

        space(1f);
        title(t("واي فاي الضيوف", "Guest Wi-Fi"), name.isEmpty() ? t("اكتب اسم شبكة الضيوف اللي عاملها في الراوتر", "Type the name of the guest network made on your router")
                : code == null ? t("الاسم وكلمة السر أطول من اللي يسعه الرمز", "Too long to fit in a code") : t("وجّه كاميرا الموبايل على الرمز علشان تتصل", "Point the phone's camera at the code to join"));
        if (code != null) add(BridgeActivity.plate(this, code), px(460), px(460), 40);
        if (!name.isEmpty()) {
            // shown exactly as typed: a password with its digits turned Arabic is a wrong password
            TextView n = text("", 40, 0xFFFFFFFF, Fonts.bold(this)), k = text(t("من غير كلمة سر", "No password"), 34, 0xE6FFFFFF, Fonts.medium(this));
            n.setText(name);
            if (!pass.isEmpty()) k.setText(pass);
            add(n, -2, -2, 30);
            add(k, -2, -2, 8);
        }
        LinearLayout buttons = row();
        key(buttons, "name", t("اسم الشبكة", "Network name"), () -> ask("guest_wifi_name", t("اسم الشبكة", "Network name"), 32));
        key(buttons, "pass", t("كلمة السر", "Password"), () -> ask("guest_wifi_pass", t("كلمة السر (٨ حروف على الأقل)", "Password (8 characters or more)"), 63));
        add(buttons, -1, -2, 36);
        space(1f);
        final View to = buttons.findViewWithTag(focus);
        if (to != null) to.post(to::requestFocus);
    }

    private void key(LinearLayout into, String tag, String label, Runnable does) {
        TextView b = button(label, false, does);
        b.setTag(R.id.wifi_key, tag);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, px(80));
        l.setMargins(px(12), 0, px(12), 0);
        into.addView(b, l);
        b.setGravity(Gravity.CENTER);
        if (tag.equals(focus)) b.post(b::requestFocus);
    }

    private void ask(final String pref, String label, int most) {
        if (Scenes.guests(this)) return;   // a guest may join, not rename
        final EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(most)});
        field.setText(Prefs.get(this, pref, ""));
        new AlertDialog.Builder(this).setTitle(label).setView(field)
                .setPositiveButton(t("حفظ", "Save"), (d, w) -> {
                    String value = field.getText().toString().trim();
                    if (pref.endsWith("pass") && !value.isEmpty() && value.length() < 8) android.widget.Toast.makeText(this, t("كلمة السر لازم ٨ حروف على الأقل", "At least 8 characters"), android.widget.Toast.LENGTH_LONG).show();
                    else Prefs.put(this, pref, value);
                    show();
                })
                .setNegativeButton(t("إلغاء", "Cancel"), null).show();
    }

    /** the text every phone camera understands as "join this network" */
    static String join(String name, String pass) {
        return "WIFI:T:" + (pass.isEmpty() ? "nopass" : "WPA") + ";S:" + safe(name) + ";" + (pass.isEmpty() ? "" : "P:" + safe(pass) + ";") + ";";
    }

    private static String safe(String s) { return s.replaceAll("([\\\\;,:\"])", "\\\\$1"); }
}
