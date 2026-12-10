package com.sidra.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** The person's own live wallpaper: a copy of one video, so it keeps playing after the stick is taken out, and a still from it. */
final class MyVideo {
    private MyVideo() { }

    static final long MOST = 300L << 20;

    private static File dir(Context c) { File d = new File(c.getFilesDir(), "video"); d.mkdirs(); return d; }
    static File file(Context c) { return new File(dir(c), "mine.vid"); }
    static File still(Context c) { return new File(dir(c), "still.jpg"); }
    static boolean there(Context c) { return file(c).length() > 0; }

    /** a frame from one second in, no wider than the screen; null if the TV cannot read the file */
    static Bitmap frame(File video, int width) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(video.getPath());
            Bitmap b = r.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (b == null || b.getWidth() <= width) return b;
            return Bitmap.createScaledBitmap(b, width, Math.max(1, b.getHeight() * width / b.getWidth()), true);
        } catch (RuntimeException | OutOfMemoryError e) { return null; }
        finally { try { r.release(); } catch (Exception ignored) { } }
    }

    /** copied beside and then renamed, so a failure never spoils the video that was there */
    static void keep(Context c, File from) throws IOException {
        Bitmap shot = frame(from, 1920);
        if (shot == null) throw new IOException("not a video this TV can read");
        File part = new File(dir(c), "mine.part");
        try (InputStream in = new FileInputStream(from); OutputStream out = new FileOutputStream(part)) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
        } catch (IOException e) { part.delete(); throw e; }
        if (!part.renameTo(file(c))) throw new IOException("could not keep the video");
        try (OutputStream out = new FileOutputStream(still(c))) { shot.compress(Bitmap.CompressFormat.JPEG, 88, out); }
    }

    static void delete(Context c) { file(c).delete(); still(c).delete(); }
}
