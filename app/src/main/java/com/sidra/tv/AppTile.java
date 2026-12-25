package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** One app: its banner, or its icon and name on a gradient of its own colour; a glass frame and a lift when it has the focus. */
final class AppTile extends FrameLayout {
    final AppRepo.App app;
    private final View ring;
    private final float radius;

    /** @param named its name is shown under it, so the picture does not carry it too */
    AppTile(Context c, AppRepo.App app, int wPx, int hPx, boolean named) {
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
        AppIcons.get(c.getApplicationContext(), app.pkg, named ? "" : app.label, wPx, hPx, (Bitmap b) -> { if (b != null) { pic.setImageBitmap(b); pic.setBackground(null); } });   // the dark fill only stands in until the picture is here

        ring = new View(c) { @Override public boolean hasOverlappingRendering() { return false; } };   // fades without an off-screen buffer
        // a glass frame just outside the icon, so a bright icon can never hide it and nothing crops it
        final int s = Math.max(6, hPx / 17);
        ring.setBackground(glassFrame(radius, s));
        ring.setAlpha(0f);
        LayoutParams rl = new LayoutParams(-1, -1);
        rl.setMargins(-s, -s, -s, -s);
        addView(ring, rl);
    }

    /** a see-through band with a lit edge (bright where the light falls, top-left, and again bottom-right) and a soft shine over the icon */
    private static android.graphics.drawable.Drawable glassFrame(final float inner, final float band) {
        return new android.graphics.drawable.Drawable() {
            private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), lip = new Paint(Paint.ANTI_ALIAS_FLAG), shine = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();
            private final RectF out = new RectF(), in = new RectF();

            @Override protected void onBoundsChange(android.graphics.Rect b) {
                float w = Math.max(1, b.width()), h = Math.max(1, b.height()), line = Math.max(2f, band * 0.22f);
                out.set(b);
                in.set(b);
                in.inset(band, band);
                path.reset();
                path.setFillType(Path.FillType.EVEN_ODD);
                path.addRoundRect(out, inner + band, inner + band, Path.Direction.CW);
                path.addRoundRect(in, inner, inner, Path.Direction.CW);
                fill.setShader(new LinearGradient(0, 0, w, h, new int[] {0x80FFFFFF, 0x38FFFFFF, 0x55FFFFFF}, null, Shader.TileMode.CLAMP));
                edge.setStyle(Paint.Style.STROKE);
                edge.setStrokeWidth(line);
                edge.setShader(new LinearGradient(0, 0, w, h, new int[] {0xFFFFFFFF, 0x66FFFFFF, 0x40FFFFFF, 0xD9FFFFFF}, new float[] {0f, 0.3f, 0.65f, 1f}, Shader.TileMode.CLAMP));
                lip.setStyle(Paint.Style.STROKE);
                lip.setStrokeWidth(Math.max(1f, line * 0.6f));
                lip.setColor(0x59FFFFFF);
                shine.setShader(new LinearGradient(0, 0, w * 0.35f, h, new int[] {0x40FFFFFF, 0x0DFFFFFF, 0x00FFFFFF}, new float[] {0f, 0.45f, 0.65f}, Shader.TileMode.CLAMP));
            }

            @Override public void draw(Canvas c) {
                c.drawRoundRect(in, inner, inner, shine);
                c.drawPath(path, fill);
                c.drawRoundRect(in, inner, inner, lip);
                float h = edge.getStrokeWidth() / 2f;
                c.drawRoundRect(out.left + h, out.top + h, out.right - h, out.bottom - h, inner + band - h, inner + band - h, edge);
            }

            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(android.graphics.ColorFilter f) { }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    /** the gliding plate of the surface this tile stands on; null where there is none, and the tile then wears its own frame */
    Glider glider() {
        if (!Glider.on(getContext())) return null;
        for (android.view.ViewParent p = getParent(); p instanceof View; p = p.getParent()) if (p instanceof Glider.Host) return ((Glider.Host) p).glider();
        return null;
    }

    /** called by the owner's focus listener, so the dock can add its own label work */
    void focused(boolean has) {
        Glider plate = glider();
        if (plate != null) { if (has) plate.aim(this, 0, 0); else plate.release(this); }
        float frame = plate == null && has ? 1f : 0f;
        if (GlideScroll.busy || Motion.arriving() || !Glider.on(getContext())) {   // the plain way, or moving between rows: the page and the plate move, the tile takes its size at once
            animate().cancel(); ring.animate().cancel();
            setScaleX(has ? 1.07f : 1f); setScaleY(has ? 1.07f : 1f); ring.setAlpha(frame);
            return;
        }
        // no raised shadow: the TV's chip redraws it on every frame of the move, and that was most of the stutter
        animate().scaleX(has ? 1.07f : 1f).scaleY(has ? 1.07f : 1f).setDuration(has ? 260 : 160)
                .setInterpolator(has ? new android.view.animation.OvershootInterpolator(1.4f) : new android.view.animation.DecelerateInterpolator(1.6f)).start();
        ring.animate().alpha(frame).setDuration(140).start();
    }
}
