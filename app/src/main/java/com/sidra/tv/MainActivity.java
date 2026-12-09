package com.sidra.tv;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

/** The home: a photo, the time, the favourites on a glass shelf, then every app. */
public class MainActivity extends Activity {
    private static final int PER_ROW = 7;

    private Backdrop backdrop;
    private TextView greeting, hijri, time, period, date;
    private LinearLayout content;
    private CardsRow cards;
    private float d;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int dp(float v) { return Math.round(v * d); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        root.setBackgroundColor(0xFF0B0A07);

        backdrop = new Backdrop(this, 5 * 60_000L);
        root.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));

        View scrim = new View(this);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xB3000000, 0x33000000, 0x66000000, 0xD9000000}));
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setClipToPadding(false);
        scroll.setSmoothScrollingEnabled(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(48), dp(160), dp(48), dp(60));
        scroll.addView(content, new ViewGroup.LayoutParams(-1, -2));
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        root.addView(topBar(), new FrameLayout.LayoutParams(-1, dp(150)));
        setContentView(root);
        buildApps();
    }

    private View topBar() {
        FrameLayout bar = new FrameLayout(this);
        bar.setPadding(dp(48), dp(34), dp(48), 0);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        greeting = text(26, Glass.TEXT, Fonts.medium(this));
        hijri = text(16, Glass.GOLD, Fonts.regular(this));
        left.addView(greeting);
        left.addView(hijri);
        bar.addView(left, new FrameLayout.LayoutParams(-2, -2, Gravity.START | Gravity.TOP));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.BOTTOM);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        time = text(48, Glass.TEXT, Fonts.light(this));
        period = text(16, Glass.SUB, Fonts.regular(this));
        period.setPadding(dp(6), 0, 0, dp(10));
        row.addView(time);
        row.addView(period);
        date = text(15, Glass.SUB, Fonts.regular(this));
        date.setGravity(Gravity.END);
        right.addView(row, new LinearLayout.LayoutParams(-2, -2, Gravity.END));
        right.addView(date, new LinearLayout.LayoutParams(-2, -2, Gravity.END));
        bar.addView(right, new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.TOP));
        return bar;
    }

    private TextView text(int sp, int color, android.graphics.Typeface face) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    private void buildApps() {
        content.removeAllViews();
        if (cards == null) cards = new CardsRow(this);
        if (cards.getParent() != null) ((ViewGroup) cards.getParent()).removeView(cards);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.bottomMargin = dp(22);
        content.addView(cards, cp);
        List<AppRepo.App> apps = AppRepo.load(this);
        int tw = dp(148), th = dp(83), gap = dp(12);

        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setPadding(dp(16), dp(16), dp(16), dp(16));
        dock.setBackground(Glass.panel(dp(26)));
        dock.setClipChildren(false);
        dock.setClipToPadding(false);
        List<AppRepo.App> fav = AppRepo.favourites(this, apps, PER_ROW);
        addTiles(dock, fav, tw, th, gap);
        content.addView(dock, new LinearLayout.LayoutParams(-2, -2));

        TextView all = text(18, Glass.SUB, Fonts.medium(this));
        all.setText(R.string.all_apps);
        all.setPadding(dp(8), dp(28), 0, dp(12));
        content.addView(all);

        LinearLayout row = null;
        int n = 0;
        for (AppRepo.App a : apps) {
            if (n % PER_ROW == 0) {
                row = new LinearLayout(this);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                row.setPadding(dp(16), dp(10), dp(16), dp(26));
                content.addView(row, new LinearLayout.LayoutParams(-2, -2));
            }
            addTile(row, a, tw, th, n % PER_ROW == PER_ROW - 1 ? 0 : gap);
            n++;
        }
    }

    private void addTiles(LinearLayout into, List<AppRepo.App> apps, int tw, int th, int gap) {
        for (int i = 0; i < apps.size(); i++) addTile(into, apps.get(i), tw, th, i == apps.size() - 1 ? 0 : gap);
    }

    private void addTile(LinearLayout into, final AppRepo.App a, int tw, int th, int gapEnd) {
        AppTile t = new AppTile(this, a, tw, th);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tw, th);
        lp.setMarginEnd(gapEnd);
        t.setLayoutParams(lp);
        t.setOnClickListener(v -> {
            try { startActivity(a.launch()); } catch (RuntimeException ignored) { }
        });
        into.addView(t);
    }

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { paintTime(); cards.refreshPrayer(); }
    };

    private void paintTime() {
        Calendar now = Calendar.getInstance();
        String[] t = Dates.clock(this, now);
        time.setText(t[0]);
        period.setText(t[1]);
        date.setText(Dates.gregorian(this, now));
        hijri.setText(Dates.hijri(this, now));
        greeting.setText(Dates.morning(now) ? R.string.good_morning : R.string.good_evening);
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerReceiver(tick, new IntentFilter(Intent.ACTION_TIME_TICK));
        paintTime();
        backdrop.start();
        cards.start();
    }

    @Override
    protected void onStop() {
        backdrop.stop();
        cards.stop();
        unregisterReceiver(tick);
        AppIcons.drop();
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (getCurrentFocus() == null && content.getChildCount() > 1) {
            View dock = content.getChildAt(1);
            if (dock instanceof ViewGroup && ((ViewGroup) dock).getChildCount() > 0) ((ViewGroup) dock).getChildAt(0).requestFocus();
        }
    }

    @Override
    protected void onNewIntent(Intent i) {   // Home pressed on the home: back to the top and the first app
        super.onNewIntent(i);
        buildApps();
        onResume();
    }

    @Override
    public void onBackPressed() { /* this is the home: nowhere to go back to */ }
}
