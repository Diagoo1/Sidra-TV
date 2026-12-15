package com.sidra.tv;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * One way to bring a file to the television: written beside its place under another name and moved into place only when whole,
 * so a cut connection never leaves half a file behind. The quran, the ibtihal, the library and the pictures all use it.
 * A transient failure (the connection cut, a slow answer) is tried once more; "no_room", "too big" and an HTTP refusal are not.
 */
final class Fetch {
    private Fetch() { }

    interface Percent { void at(int percent); }

    /**
     * @param most  the most bytes accepted
     * @param spare free room that must remain after the file (a negative number skips the check)
     * @param step  tell the progress each time it moves by this many percent (0 for never)
     */
    static void to(String address, File f, long most, long spare, int step, Percent progress) throws IOException {
        try {
            once(address, f, most, spare, step, progress);
        } catch (IOException first) {
            String m = String.valueOf(first.getMessage());
            if (m.equals("no_room") || m.equals("too big") || m.startsWith("HTTP 4") || m.equals("bad path")) throw first;
            try { Thread.sleep(1500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw first; }
            once(address, f, most, spare, step, progress);
        }
    }

    private static void once(String address, File f, long most, long spare, int step, Percent progress) throws IOException {
        File dir = f.getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs()) throw new IOException("no_room");
        File half = new File(f.getPath() + ".part" + Thread.currentThread().getId());
        HttpURLConnection h = (HttpURLConnection) new URL(address).openConnection();
        h.setConnectTimeout(12000);
        h.setReadTimeout(25000);
        h.setRequestProperty("User-Agent", "Sidra-TV");
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            long want = h.getContentLengthLong(), got = 0;
            if (spare >= 0 && dir != null && dir.getUsableSpace() < Math.max(0, want) + spare) throw new IOException("no_room");
            int shown = -1000;
            try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(half)) {
                byte[] b = new byte[32768];
                for (int n; (n = in.read(b)) > 0; ) {
                    out.write(b, 0, n);
                    got += n;
                    if (got > most) throw new IOException("too big");
                    if (progress != null && step > 0) {
                        int p = want > 0 ? (int) (got * 100 / want) : 0;
                        if (p >= shown + step || shown < 0) { shown = p; progress.at(p); }
                    }
                }
            }
            // a compressed answer has a length of its own: only a plain one can be compared with what arrived
            if (got == 0 || want > 0 && got < want && h.getContentEncoding() == null) throw new IOException("cut short");
            if (!half.renameTo(f)) throw new IOException("not kept");
        } finally {
            half.delete();
            h.disconnect();
        }
    }
}
