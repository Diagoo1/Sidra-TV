package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** One app on the home: its picture, a gold ring and a lift when it has the focus, its name rising over the bottom edge. */
final class AppTile extends FrameLayout {
    final AppRepo.App app;
    private final TextView name;
    private final View ring;
    private final float radius;

    AppTile(Context c, AppRepo.App app, int wPx, int hPx, boolean alwaysName) {
        super(c);
        this.app = app;
        radius = hPx * 0.16f;
        setFocusable(true);
        setClickable(true);
        setClipToPadding(false);
        setClipChildren(false);
        setLayoutParams(new android.widget.LinearLayout.LayoutParams(wPx, hPx));

        final ImageView pic = new ImageView(c);
        pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.setBackground(Glass.fill(0xFF26231C, radius));
        pic.setClipToOutline(true);
        pic.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius); }
        });
        addView(pic, new LayoutParams(-1, -1));
        AppIcons.get(c.getApplicationContext(), app.pkg, wPx, hPx, (Bitmap b) -> { if (b != null) pic.setImageBitmap(b); });

        name = new TextView(c);
        name.setText(app.label);
        name.setTextColor(Glass.TEXT);
        name.setTextSize(13);
        name.setTypeface(Fonts.medium(c));
        name.setSingleLine(true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(8, 6, 8, 8);
        name.setAlpha(alwaysName ? 1f : 0f);
        GradientDrawable shade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0x00000000, 0xCC000000});
        shade.setCornerRadii(new float[] {0, 0, 0, 0, radius, radius, radius, radius});
        name.setBackground(shade);
        addView(name, new LayoutParams(-1, -2, Gravity.BOTTOM));

        ring = new View(c);
        GradientDrawable r = new GradientDrawable();
        r.setCornerRadius(radius);
        r.setStroke(4, Glass.GOLD);
        ring.setBackground(r);
        ring.setAlpha(0f);
        addView(ring, new LayoutParams(-1, -1));

        setOnFocusChangeListener((v, has) -> {
            animate().scaleX(has ? 1.1f : 1f).scaleY(has ? 1.1f : 1f).translationZ(has ? 24f : 0f).setDuration(160).start();
            ring.animate().alpha(has ? 1f : 0f).setDuration(140).start();
            if (!alwaysName) name.animate().alpha(has ? 1f : 0f).setDuration(160).start();
        });
    }
}
