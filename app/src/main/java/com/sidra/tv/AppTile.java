package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** One app: its banner, or its icon and name on a gradient of its own colour; a white ring and a lift when it has the focus. */
final class AppTile extends FrameLayout {
    final AppRepo.App app;
    private final View ring;
    private final float radius;

    AppTile(Context c, AppRepo.App app, int wPx, int hPx) {
        super(c);
        this.app = app;
        radius = hPx * 0.14f;
        setFocusable(true);
        setClickable(true);
        setClipToPadding(false);
        setClipChildren(false);

        final ImageView pic = new ImageView(c);
        pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.setBackground(Glass.fill(0xFF26231C, radius));
        pic.setClipToOutline(true);
        pic.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius); }
        });
        addView(pic, new LayoutParams(-1, -1));
        AppIcons.get(c.getApplicationContext(), app.pkg, app.label, wPx, hPx, (Bitmap b) -> { if (b != null) pic.setImageBitmap(b); });

        ring = new View(c);
        GradientDrawable r = new GradientDrawable();
        // the frame sits just outside the icon, so a bright icon can never hide it and nothing crops it
        final int s = Math.max(4, hPx / 24);
        r.setCornerRadius(radius + s);
        r.setStroke(s, 0xFFFFFFFF);
        ring.setBackground(r);
        ring.setAlpha(0f);
        LayoutParams rl = new LayoutParams(-1, -1);
        rl.setMargins(-s, -s, -s, -s);
        addView(ring, rl);
    }

    /** called by the owner's focus listener, so the dock can add its own label work */
    void focused(boolean has) {
        animate().scaleX(has ? 1.07f : 1f).scaleY(has ? 1.07f : 1f).translationZ(has ? 24f : 0f).setDuration(300).setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
        ring.animate().alpha(has ? 1f : 0f).setDuration(140).start();
    }
}
