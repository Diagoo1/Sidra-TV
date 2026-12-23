package com.sidra.tv;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.view.Surface;
import android.view.TextureView;

import java.io.File;

/**
 * A live wallpaper: one silent video going round. It holds the TV's video decoder only while it is really on screen — leaving the
 * screen, hiding it or opening an app lets go of it at once — and a video the TV cannot play is simply dropped, leaving the still
 * picture underneath.
 */
final class LiveView extends TextureView implements TextureView.SurfaceTextureListener {
    private final File video;
    private final Runnable failed;
    private MediaPlayer mp;
    private Surface surface;
    private boolean playing = true;

    LiveView(Context c, File video, Runnable failed) {
        super(c);
        this.video = video;
        this.failed = failed;
        setAlpha(0f);   // the still picture shows until the first frame is ready
        setSurfaceTextureListener(this);
    }

    void play(boolean on) {
        playing = on;
        if (on) open(); else close();
    }

    private void open() {
        if (mp != null || surface == null || !playing) return;
        try {
            mp = new MediaPlayer();
            mp.setDataSource(video.getPath());
            mp.setSurface(surface);
            mp.setLooping(true);
            mp.setVolume(0f, 0f);
            mp.setOnVideoSizeChangedListener((p, w, h) -> crop(w, h));
            mp.setOnPreparedListener(p -> { p.setVolume(0f, 0f); p.start(); });   // again: some TVs forget a volume set before the video is ready
            mp.setOnInfoListener((p, what, extra) -> {
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) animate().alpha(1f).setDuration(600).start();
                return false;
            });
            mp.setOnErrorListener((p, w, e) -> { close(); post(failed); return true; });
            mp.prepareAsync();
        } catch (Exception e) { close(); post(failed); }
    }

    /** fills the screen, cutting off what does not fit, instead of stretching */
    private void crop(int vw, int vh) {
        if (vw <= 0 || vh <= 0 || getWidth() == 0) return;
        float view = getWidth() / (float) getHeight(), v = vw / (float) vh;
        Matrix m = new Matrix();
        m.setScale(v > view ? v / view : 1f, v > view ? 1f : view / v, getWidth() / 2f, getHeight() / 2f);
        setTransform(m);
    }

    private void close() {
        setAlpha(0f);
        if (mp != null) { try { mp.release(); } catch (RuntimeException ignored) { } mp = null; }
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) { surface = new Surface(t); open(); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) { }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture t) { }

    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture t) {
        close();
        if (surface != null) { surface.release(); surface = null; }
        return true;
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) open(); else close();
    }
}
