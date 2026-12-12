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
 * something is playing or paused. A wide bar on the home header; a card of its own beside the control centre.
 */
final class NowPlaying extends GlassCard {
    private final float u;
    private final SoundBars bars;
    private final TextView title;
    private final ImageView playIcon;
    private final View playButton;
    private boolean held;

    private final BroadcastReceiver changed = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { refresh(); } };

    NowPlaying(Context c, Backdrop backdrop, boolean card) {
        super(c, c.getResources().getDisplayMetrics().widthPixels / 1920f * (card ? 48 : 48));
        u = c.getResources().getDisplayMetrics().widthPixels / 1920f;
        source = backdrop;
        tintColor = 0x261A1C24;
        even = true;
        setLayoutDirection(L.dir(c));
        setGravity(Gravity.CENTER);
        setClipChildren(false);
        setClipToPadding(false);

        bars = new SoundBars(c);
        title = new TextView(c);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, ((card ? 27 : 25) * u) * Fonts.k);
        title.setTextColor(Glass.TEXT);
        title.setTypeface(Fonts.medium(c));
        title.setMaxLines(card ? 2 : 1);   // beside the control centre a long station name takes a second line
        title.setEllipsize(TextUtils.TruncateAt.END);

        int size = card ? 84 : 52;
        playIcon = new ImageView(c);
        playButton = button(playIcon, size, () -> { if (IbtihalPlayer.active()) IbtihalPlayer.toggle(); else QuranPlayer.toggle(getContext()); refresh(); });
        ImageView stopIcon = new ImageView(c);
        stopIcon.setImageResource(R.drawable.ic_np_stop);
        View stopButton = button(stopIcon, size, () -> { if (IbtihalPlayer.active()) IbtihalPlayer.stop(getContext()); else QuranPlayer.stop(getContext()); });

        if (card) {   // beside the control centre: the name on top, two large buttons under it
            setOrientation(VERTICAL);
            setPadding(px(36), px(30), px(36), px(34));
            LinearLayout top = new LinearLayout(c);
            top.setGravity(Gravity.CENTER);
            top.setLayoutDirection(L.dir(c));
            top.addView(bars, new LayoutParams(px(36), px(30)));
            LayoutParams tl = new LayoutParams(-2, -2);
            tl.setMarginStart(px(18));
            title.setMaxWidth(px(320));
            top.addView(title, tl);
            addView(top, new LayoutParams(-1, -2));
            LinearLayout keys = new LinearLayout(c);
            keys.setGravity(Gravity.CENTER);
            keys.setLayoutDirection(L.dir(c));
            keys.setClipChildren(false);
            keys.setClipToPadding(false);
            keys.addView(playButton, new LayoutParams(px(size), px(size)));
            LayoutParams sl = new LayoutParams(px(size), px(size));
            sl.setMarginStart(px(48));
            keys.addView(stopButton, sl);
            LayoutParams kl = new LayoutParams(-1, -2);
            kl.topMargin = px(28);
            addView(keys, kl);
        } else {   // the home header
            setOrientation(HORIZONTAL);
            setPaddingRelative(px(34), px(10), px(14), px(10));
            addView(bars, new LayoutParams(px(36), px(30)));
            LayoutParams tl = new LayoutParams(-2, -2);
            tl.setMarginStart(px(22));
            tl.setMarginEnd(px(34));
            title.setMaxWidth(px(460));
            addView(title, tl);
            addView(playButton, new LayoutParams(px(size), px(size)));
            LayoutParams sl = new LayoutParams(px(size), px(size));
            sl.setMarginStart(px(16));
            addView(stopButton, sl);
        }
        // the name itself opens the whole player
        title.setFocusable(true);
        title.setClickable(true);
        title.setPadding(px(18), px(6), px(18), px(8));
        title.setOnFocusChangeListener((v, f) -> {
            title.setBackground(f ? SettingsLook.pill(true, px(40)) : null);
            title.setTextColor(f ? SettingsLook.INK : Glass.TEXT);
        });
        title.setOnClickListener(v -> open());
        refresh();
    }

    private void open() {
        Ibtihal.Track t = IbtihalPlayer.current();
        Intent i = IbtihalPlayer.active() && t != null
                ? new Intent(getContext(), t.sheikh.startsWith(QuranLib.PREFIX) ? QuranLibActivity.class : IbtihalActivity.class).putExtra("player", true)
                : new Intent(getContext(), SettingsActivity.class).putExtra("page", "quran");
        getContext().startActivity(i);
    }

    private int px(float v) { return Math.round(v * u); }

    /** a round glass button with a fine rim; with the focus it turns into soft white with a dark icon and lifts off the glass */
    private View button(final ImageView icon, int size, final Runnable action) {
        FrameLayout b = new FrameLayout(getContext());
        final int[] glass = {0x3DFFFFFF, 0x17FFFFFF}, lit = {0xFFFFFFFF, 0xFFE6E7EC};
        final GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, glass);
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(Math.max(1, px(1.5f)), 0x4DFFFFFF);
        b.setBackground(g);
        b.setFocusable(true);
        b.setClickable(true);
        icon.setColorFilter(0xFFFFFFFF);
        b.addView(icon, new FrameLayout.LayoutParams(px(size * 0.44f), px(size * 0.44f), Gravity.CENTER));
        b.setOnFocusChangeListener((v, f) -> {
            g.setColors(f ? lit : glass);
            g.setStroke(f ? 0 : Math.max(1, px(1.5f)), 0x4DFFFFFF);
            icon.setColorFilter(f ? 0xFF1C1C1E : 0xFFFFFFFF);
            b.setElevation(f ? px(12) : 0);
            b.animate().scaleX(f ? 1.08f : 1f).scaleY(f ? 1.08f : 1f).setDuration(220).setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
        });
        b.setOnClickListener(v -> action.run());
        return b;
    }

    /** the home hides it while the control centre is open (which has its own) */
    void hold(boolean h) { held = h; refresh(); }

    void refresh() {
        Ibtihal.Track t = IbtihalPlayer.current();
        boolean queued = IbtihalPlayer.active() && t != null;
        boolean on = (queued || QuranPlayer.active()) && !held;
        setVisibility(on ? VISIBLE : GONE);
        if (!on) return;
        boolean paused = queued ? IbtihalPlayer.paused : QuranPlayer.paused;
        title.setText(queued ? L.digits(getContext(), t.title + "  ·  " + t.sheikhName) : QuranPlayer.label(getContext()));
        bars.setMoving(!paused);
        playIcon.setImageResource(paused ? R.drawable.ic_np_play : R.drawable.ic_np_pause);
        playButton.setContentDescription(paused ? "play" : "pause");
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
