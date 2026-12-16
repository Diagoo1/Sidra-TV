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
    private static final long WAIT = 30_000;
    private final android.os.Handler wait = new android.os.Handler(android.os.Looper.getMainLooper());
    private float u;
    private LinearLayout buttons;

    @Override
    protected void onDestroy() {
        wait.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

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
        String host = Uri.parse(address).getHost();
        Chime.play(this);   // a link from a phone: from outside
        Notice n = new Notice(this, ar ? "من الموبايل" : "From a phone", typed.length() > 120 ? typed.substring(0, 120) + "…" : typed);
        n.under("\u200E" + host);
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(L.dir(this));
        row.setGravity(Gravity.CENTER);
        buttons = row;
        row.addView(button(ar ? "افتح" : "Open", () -> open(address)));
        View reject = button(ar ? "ارفض" : "Reject", this::finish);
        row.addView(reject);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.bottomMargin = px(18);
        n.box.addView(row, n.box.indexOfChild(n.bar), rl);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = px(Notice.TOP - 20);
        root.addView(n.holder, lp);
        setContentView(root);
        reject.requestFocus();
        android.app.Activity behind = SidraApp.under();
        if (behind != null && !behind.isDestroyed()) Messages.frostUnder(n, behind);
        n.enter(WAIT);
        wait.removeCallbacksAndMessages(null);
        wait.postDelayed(this::finish, WAIT);
    }

    private void open(final String address) {
        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(address)).addCategory(Intent.CATEGORY_BROWSABLE);
        java.util.List<ResolveInfo> apps = getPackageManager().queryIntentActivities(view, 0);
        if (apps.isEmpty()) {
            Toast.makeText(this, L.ar(this) ? "مفيش تطبيق على التلفزيون يفتح الرابط ده" : "No app on this TV opens that link", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        ResolveInfo to = getPackageManager().resolveActivity(view, 0);
        // one app, or one the person already chose as the usual: it opens there. With several and no usual one, they are offered by name
        boolean usual = to != null && to.activityInfo != null && !"android".equals(to.activityInfo.packageName) && !to.activityInfo.packageName.equals("com.android.internal.app");
        if (apps.size() == 1 || usual) {
            ResolveInfo use = apps.size() == 1 ? apps.get(0) : to;
            Guard.open(this, use.activityInfo.packageName, view);   // a locked app still asks for the PIN, for the app that really opens it
            return;
        }
        buttons.removeAllViews();
        java.util.Set<String> seen = new java.util.HashSet<>();
        View first = null;
        for (final ResolveInfo r : apps) {
            if (!seen.add(r.activityInfo.packageName) || seen.size() > 3) continue;
            final Intent one = new Intent(view).setPackage(r.activityInfo.packageName);
            View b = button(String.valueOf(r.loadLabel(getPackageManager())), () -> Guard.open(this, r.activityInfo.packageName, one));
            buttons.addView(b);
            if (first == null) first = b;
        }
        View reject = button(L.ar(this) ? "ارفض" : "Reject", this::finish);
        buttons.addView(reject);
        reject.requestFocus();   // still starts on Reject
        wait.removeCallbacksAndMessages(null);
        wait.postDelayed(this::finish, WAIT);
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
