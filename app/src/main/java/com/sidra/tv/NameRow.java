package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;

/** A row of apps with each one's name under it. The names are painted by the row itself: no extra views to lay out or to take the focus. */
final class NameRow extends LinearLayout {
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final float gap;
    private final boolean named;
    private boolean quiet;

    /** names under the tiles: a choice. Unless it is made, the name is inside the card */
    static boolean on(Context c) { return Prefs.get(c, "app_names", "0").equals("1"); }

    NameRow(Context c, int tileHeight) {
        super(c);
        named = on(c);
        paint.setTypeface(Fonts.medium(c));
        paint.setColor(Glass.TEXT);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(tileHeight * 0.15f);
        paint.setShadowLayer(tileHeight * 0.04f, 0, tileHeight * 0.01f, 0xB3000000);
        gap = tileHeight * 0.12f;   // clear of the tile when it grows under the focus
    }

    /** the space the names need under the tiles */
    int room() { return Math.round(gap + paint.getFontSpacing() + gap); }

    /** no names while an app is carried to another place */
    void quiet(boolean q) { quiet = q; invalidate(); }

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (!named || quiet) return;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (!(v instanceof AppTile)) continue;
            CharSequence name = TextUtils.ellipsize(((AppTile) v).app.label, paint, v.getWidth(), TextUtils.TruncateAt.END);
            canvas.drawText(name, 0, name.length(), v.getLeft() + v.getWidth() / 2f, v.getBottom() + gap - paint.ascent(), paint);
        }
    }
}
