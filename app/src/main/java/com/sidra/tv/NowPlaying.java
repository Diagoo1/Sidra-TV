package com.sidra.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The player for the radio or the recitation: moving bars, what is playing, pause/resume and stop. It shows itself only while
 * something is playing or paused. Wide on the home header; compact (title above the buttons) in the control centre.
 */
final class NowPlaying extends GlassCard {
    private final float u;
    private final SoundBars bars;
    private final TextView title;
    private final ImageView playIcon;
    private final View playButton;
    private boolean held;

    private final BroadcastReceiver changed = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { refresh(); } };

    NowPlaying(Context c, Backdrop backdrop, boolean compact) {
        super(c, c.getResources().getDisplayMetrics().widthPixels / 1920f * (compact ? 40 : 36));
        u = c.getResources().getDisplayMetrics().widthPixels / 1920f;
        source = backdrop;
        tintColor = 0x991A1C24;
        setLayoutDirection(L.dir(c));
        setGravity(Gravity.CENTER);
        setClipChildren(false);
        setClipToPadding(false);

        bars = new SoundBars(c);
        title = new TextView(c);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, (compact ? 18 : 23) * u);
        title.setTextColor(Glass.TEXT);
        title.setTypeface(Fonts.medium(c));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setIncludeFontPadding(false);
        if (compact) {   // little room in the control centre: a long station name scrolls by
            title.setEllipsize(TextUtils.TruncateAt.MARQUEE);
            title.setMarqueeRepeatLimit(-1);
            title.setSelected(true);
        }

        playIcon = new ImageView(c);
        playButton = button(playIcon, compact ? 48 : 52, () -> QuranPlayer.toggle(getContext()));
        ImageView stopIcon = new ImageView(c);
        stopIcon.setImageResource(R.drawable.ic_np_stop);
        View stopButton = button(stopIcon, compact ? 48 : 52, () -> QuranPlayer.stop(getContext()));

        if (compact) {
            setOrientation(VERTICAL);
            setPadding(px(18), px(10), px(18), px(10));
            LinearLayout top = new LinearLayout(c);
            top.setGravity(Gravity.CENTER);
            top.setLayoutDirection(L.dir(c));
            top.addView(bars, new LayoutParams(px(26), px(20)));
            LayoutParams tl = new LayoutParams(-2, -2);
            tl.setMarginStart(px(10));
            title.setMaxWidth(px(160));
            top.addView(title, tl);
            addView(top, new LayoutParams(-1, -2));
            LinearLayout keys = new LinearLayout(c);
            keys.setGravity(Gravity.CENTER);
            keys.setLayoutDirection(L.dir(c));
            keys.setClipChildren(false);
            keys.addView(playButton, new LayoutParams(px(48), px(48)));
            LayoutParams sl = new LayoutParams(px(48), px(48));
            sl.setMarginStart(px(28));
            keys.addView(stopButton, sl);
            LayoutParams kl = new LayoutParams(-1, -2);
            kl.topMargin = px(9);
            addView(keys, kl);
        } else {
            setOrientation(HORIZONTAL);
            setPadding(px(24), px(10), px(12), px(10));
            setPaddingRelative(px(24), px(10), px(12), px(10));
            addView(bars, new LayoutParams(px(32), px(26)));
            LayoutParams tl = new LayoutParams(-2, -2);
            tl.setMargins(px(18), 0, px(18), 0);
            title.setMaxWidth(px(520));
            addView(title, tl);
            addView(playButton, new LayoutParams(px(52), px(52)));
            LayoutParams sl = new LayoutParams(px(52), px(52));
            sl.setMarginStart(px(14));
            addView(stopButton, sl);
        }
        refresh();
    }

    private int px(float v) { return Math.round(v * u); }

    private View button(final ImageView icon, int size, final Runnable action) {
        FrameLayout b = new FrameLayout(getContext());
        final GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0x26FFFFFF);
        b.setBackground(g);
        b.setFocusable(true);
        b.setClickable(true);
        icon.setColorFilter(0xFFFFFFFF);
        b.addView(icon, new FrameLayout.LayoutParams(px(size * 0.55f), px(size * 0.55f), Gravity.CENTER));
        b.setOnFocusChangeListener((v, f) -> {
            g.setColor(f ? 0xFFF5F5F7 : 0x26FFFFFF);
            icon.setColorFilter(f ? 0xFF1C1C1E : 0xFFFFFFFF);
            b.animate().scaleX(f ? 1.15f : 1f).scaleY(f ? 1.15f : 1f).setDuration(180).start();
        });
        b.setOnClickListener(v -> action.run());
        return b;
    }

    /** the home hides it while the control centre is open (which has its own) */
    void hold(boolean h) { held = h; refresh(); }

    void refresh() {
        boolean on = QuranPlayer.active() && !held;
        setVisibility(on ? VISIBLE : GONE);
        if (!on) return;
        title.setText(QuranPlayer.label(getContext()));
        bars.setMoving(!QuranPlayer.paused);
        playIcon.setImageResource(QuranPlayer.paused ? R.drawable.ic_np_play : R.drawable.ic_np_pause);
        playButton.setContentDescription(QuranPlayer.paused ? "play" : "pause");
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getContext().registerReceiver(changed, new IntentFilter("com.sidra.tv.NOW"), Context.RECEIVER_NOT_EXPORTED);
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        try { getContext().unregisterReceiver(changed); } catch (IllegalArgumentException ignored) { }
        super.onDetachedFromWindow();
    }
}
