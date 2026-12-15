package com.sidra.tv;

import android.content.Context;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The one shape every notice wears: see-through glass at the top of the screen, always as wide, the bell on the leading side, a small
 * line saying what kind it is, the words large under it, and the time it has left running along the bottom edge.
 */
final class Notice {
    static final int WIDTH = 1000, TOP = 36;

    final FrameLayout holder;
    /** the glass itself, a column: the words, then whatever a notice adds (buttons), then the bar */
    final LinearLayout box;
    final Glass.Timer bar;
    private final TextView under;
    private final Context c;
    private final float u;

    Notice(Context wrapped, String kind, String words) {
        c = wrapped;
        u = c.getResources().getDisplayMetrics().widthPixels / 1920f;
        boolean ar = L.ar(c);
        holder = new FrameLayout(c);
        holder.setLayoutDirection(L.dir(c));
        box = Glass.notice(c, holder, 48 * u);
        box.setOrientation(LinearLayout.VERTICAL);
        box.getLayoutParams().width = px(WIDTH);

        LinearLayout row = new LinearLayout(c);
        row.setLayoutDirection(L.dir(c));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(44), px(22), px(44), px(20));
        ImageView bell = new ImageView(c);
        bell.setImageResource(R.drawable.ic_bell);
        bell.setColorFilter(0xFFFFFFFF);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(px(40), px(40));
        il.setMarginEnd(px(28));
        row.addView(bell, il);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(L.dir(c));
        TextView type = line(22, 0xD9FFFFFF, Fonts.medium(c));
        type.setText(kind);
        TextView say = line(36, 0xFFFFFFFF, Fonts.bold(c));
        say.setText(words);
        say.setMaxLines(4);
        under = line(22, 0xD9FFFFFF, Fonts.medium(c));
        under.setVisibility(View.GONE);
        col.addView(type, new LinearLayout.LayoutParams(-1, -2));
        col.addView(say, spaced(8));
        col.addView(under, spaced(8));
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        bar = new Glass.Timer(c, 48 * u, ar);
        box.addView(bar, new LinearLayout.LayoutParams(-1, px(12)));
    }

    /** a third, smaller line under the words */
    void under(CharSequence s) {
        under.setText(s);
        under.setVisibility(View.VISIBLE);
    }

    private LinearLayout.LayoutParams spaced(int above) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = px(above);
        return l;
    }

    private TextView line(float size, int colour, android.graphics.Typeface face) {
        TextView t = new TextView(c);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * u * Fonts.k);
        t.setTextColor(colour);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        t.setShadowLayer(7 * u, 0, 2 * u, 0xF2000000);   // clear glass over a pale page: the letters carry their own dark
        return t;
    }

    private int px(float v) { return Math.round(v * u); }

    /** over other apps: at the top, taking no focus */
    WindowManager.LayoutParams window() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = px(TOP);
        // what is behind the glass is blurred where the device can (so a page's own words do not run through the notice's)
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
            if (wm != null && wm.isCrossWindowBlurEnabled()) { lp.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND; lp.setBlurBehindRadius(px(34)); }
        }
        return lp;
    }

    /** drops in, and the bar empties over its stay. By the clock: a TV that speeds up animations would empty it too soon */
    void enter(final long stay) {
        holder.setAlpha(0f);
        holder.setTranslationY(-40 * u);
        holder.animate().alpha(1f).translationY(0).setDuration(520).setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).withLayer().start();
        bar.post(() -> {
            final long from = android.os.SystemClock.uptimeMillis();
            bar.postOnAnimation(new Runnable() {
                @Override public void run() {
                    float gone = (android.os.SystemClock.uptimeMillis() - from) / (float) stay;
                    bar.left(Math.max(0f, 1f - gone));
                    if (gone < 1f && holder.isAttachedToWindow()) bar.postOnAnimation(this);
                }
            });
        });
    }

    void leave(Runnable then) {
        holder.animate().alpha(0f).translationY(-40 * u).setDuration(420).setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withLayer().withEndAction(then).start();
    }
}
