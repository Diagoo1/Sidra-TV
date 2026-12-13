package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** «من الموبايل»: what was sent, with Open and Reject. The remote starts on Reject, so a stray OK opens nothing. */
public class SendActivity extends Activity {
    private float u;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        show();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        show();
    }

    private void show() {
        final boolean ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        final String address = getIntent().getStringExtra("address"), typed = getIntent().getStringExtra("typed");
        if (address == null) { finish(); return; }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x80000000);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setLayoutDirection(L.dir(this));
        box.setPadding(px(60), px(46), px(60), px(46));
        box.setBackground(Glass.fill(0xCC2A2C36, px(56)));

        box.addView(line(ar ? "من الموبايل" : "From a phone", 40, 0xFFFFFFFF, Fonts.bold(this), 0));
        TextView what = line(typed, 28, 0xFFFFFFFF, Fonts.medium(this), 22);
        what.setMaxLines(3);
        what.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(what);
        String host = Uri.parse(address).getHost();
        box.addView(line("\u200E" + host, 24, 0xB3FFFFFF, Fonts.medium(this), 14));

        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(L.dir(this));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
        rl.topMargin = px(36);
        row.addView(button(ar ? "افتح" : "Open", () -> open(address)));
        View reject = button(ar ? "ارفض" : "Reject", this::finish);
        row.addView(reject);
        box.addView(row, rl);

        root.addView(box, new FrameLayout.LayoutParams(px(900), -2, Gravity.CENTER));
        setContentView(root);
        reject.requestFocus();
    }

    private void open(String address) {
        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(address)).addCategory(Intent.CATEGORY_BROWSABLE);
        ResolveInfo to = getPackageManager().resolveActivity(view, 0);
        if (to == null) {
            Toast.makeText(this, L.ar(this) ? "مفيش تطبيق على التلفزيون يفتح الرابط ده" : "No app on this TV opens that link", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        Guard.open(this, to.activityInfo.packageName, view);   // a locked app still asks for the PIN
    }

    /** the other app is up: nothing left to ask */
    @Override
    protected void onStop() {
        super.onStop();
        finish();
    }

    private int px(float v) { return Math.round(v * u); }

    private TextView line(String s, float size, int color, android.graphics.Typeface face, int above) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(above);
        t.setLayoutParams(lp);
        return t;
    }

    private View button(String label, Runnable run) {
        final TextView t = line(label, 30, 0xFFFFFFFF, Fonts.medium(this), 0);
        t.setFocusable(true);
        t.setClickable(true);
        t.setBackground(SettingsLook.pill(false, px(40)));
        t.setOnClickListener(v -> run.run());
        t.setOnFocusChangeListener((v, f) -> {
            t.setBackground(SettingsLook.pill(f, px(40)));
            t.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(280), px(80));
        lp.setMargins(px(12), 0, px(12), 0);
        t.setLayoutParams(lp);
        return t;
    }
}
