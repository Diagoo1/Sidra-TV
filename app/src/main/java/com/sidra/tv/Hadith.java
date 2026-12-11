package com.sidra.tv;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.zip.GZIPInputStream;

/**
 * The Encyclopedia of Prophetic Hadiths (HadeethEnc.com) in Arabic, whole and unchanged: one compressed file of a few
 * megabytes in the library on GitHub, fetched the first time a hadith is asked for and read from the television after that.
 * The first line is the publisher's version note, then one hadith to a line: id, title, text, explanation, word meanings,
 * benefits, grade, attribution, link.
 */
final class Hadith {
    private Hadith() { }

    static final String VERSION = "1.8.0";
    private static final String FILE = "hadith/hadith-ar-v" + VERSION + ".jsonl.gz";
    private static final String SHA = "b197d8b174660725e44c2032c3c85d82c263b152346f1f8a204cedf5f916d638";
    private static final int COUNT = 3582;

    static final class One { String text, explanation, grade, attribution; }

    static boolean kept(Context c) { return Library.has(c, FILE); }

    /** the hadith for a day, or 'further' ones after it; never on the main thread */
    static One load(Context c, long day, int further) throws IOException {
        // a stride through the book, so one day's hadith is not the neighbour of the last
        int place = (int) Math.floorMod(day * 37 + further, (long) COUNT);
        File f = file(c);
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new GZIPInputStream(new FileInputStream(f)), StandardCharsets.UTF_8))) {
            for (int i = 0; i <= place; i++) in.readLine();   // the version note, and the ones before
            String line = in.readLine();
            if (line == null) throw new IOException("short file");
            JSONArray a = new JSONArray(line);
            One h = new One();
            h.text = a.getString(2);
            h.explanation = a.getString(3);
            h.grade = a.getString(6);
            h.attribution = a.getString(7);
            return h;
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }

    /** the file on the television, fetched and checked the first time */
    private static synchronized File file(Context c) throws IOException {
        if (kept(c)) return Library.file(c, FILE);
        File f = Library.get(c, FILE);
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] b = new byte[32768];
            for (int n; (n = in.read(b)) > 0; ) d.update(b, 0, n);
            StringBuilder hex = new StringBuilder();
            for (byte x : d.digest()) hex.append(String.format(java.util.Locale.US, "%02x", x & 0xff));
            if (!hex.toString().equals(SHA)) {
                f.delete();
                throw new IOException("the file did not arrive whole");
            }
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        return f;
    }
}
