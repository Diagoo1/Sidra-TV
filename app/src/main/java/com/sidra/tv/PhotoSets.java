package com.sidra.tv;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The person's own sets of backgrounds, picked photo by photo. Each set is a folder holding copies of its photos and its name, so
 * removing a section of the library never empties a set.
 */
final class PhotoSets {
    private PhotoSets() { }

    private static File root(Context c) { return new File(c.getFilesDir(), "sets"); }

    static File dir(Context c, String id) { return new File(root(c), id.replaceAll("[^0-9]", "")); }

    /** the sets on this TV, oldest first */
    static List<String> all(Context c) {
        List<String> out = new ArrayList<>();
        String[] names = root(c).list();
        if (names != null) {
            Arrays.sort(names);
            for (String n : names) if (!files(c, n).isEmpty()) out.add(n);
        }
        return out;
    }

    static List<File> files(Context c, String id) {
        List<File> out = new ArrayList<>();
        File[] f = dir(c, id).listFiles();
        if (f != null) {
            Arrays.sort(f);
            for (File x : f) if (x.getName().endsWith(".jpg")) out.add(x);
        }
        return out;
    }

    static String name(Context c, String id) {
        try (InputStream in = new FileInputStream(new File(dir(c, id), "name.txt"))) {
            byte[] b = new byte[200];
            int n = in.read(b);
            if (n > 0) return new String(b, 0, n, "UTF-8");
        } catch (IOException ignored) { }
        return L.ar(c) ? "مجموعتي" : "My set";
    }

    static void rename(Context c, String id, String name) throws IOException {
        dir(c, id).mkdirs();
        try (OutputStream out = new FileOutputStream(new File(dir(c, id), "name.txt"))) { out.write(name.getBytes("UTF-8")); }
    }

    static void add(Context c, String id, String as, File from) throws IOException {
        File to = new File(dir(c, id), as), part = new File(to.getPath() + ".part");
        dir(c, id).mkdirs();
        try (InputStream in = new FileInputStream(from); OutputStream out = new FileOutputStream(part)) {
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
        }
        if (!part.renameTo(to)) throw new IOException("could not keep " + as);
    }

    static void delete(Context c, String id) {
        File[] f = dir(c, id).listFiles();
        if (f != null) for (File x : f) x.delete();
        dir(c, id).delete();
    }
}
