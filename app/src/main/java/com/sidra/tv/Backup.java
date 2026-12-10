package com.sidra.tv;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Everything the person set, in one small zip: every profile's choices, the app limits, the remote's buttons and "My photos". The PIN
 * itself is never written into it (four digits could be worked out from the file), nor are the phones that were paired. Restoring
 * keeps the PIN the TV has now.
 */
final class Backup {
    private Backup() { }

    private static final int MARK = 1;
    private static final long MOST = 80L << 20;

    /** the copy saved by the TV, and the one a phone sent */
    static File saved(Context c) { return new File(dir(c), "Sidra-backup.zip"); }
    static File fromPhone(Context c) { return new File(dir(c), "Sidra-from-phone.zip"); }

    private static File dir(Context c) {
        File d = c.getExternalFilesDir(null);
        return d != null ? d : c.getFilesDir();
    }

    private static boolean ours(String name) { return name.equals("sidra") || name.equals("sidra_meta") || name.equals("sidra_guard") || name.equals("sidra_buttons") || name.matches("sidra_p\\d{1,2}"); }

    private static boolean secret(String file, String key) { return file.equals("sidra_guard") && (key.equals("salt") || key.equals("hash") || key.equals("until")); }

    static void write(Context c, OutputStream to) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(to)) {
            JSONObject all = new JSONObject();
            java.util.List<String> names = new java.util.ArrayList<>();
            java.util.Collections.addAll(names, "sidra_meta", "sidra", "sidra_guard", "sidra_buttons");
            for (int i = 1; i < Prefs.profiles(c).size(); i++) names.add("sidra_p" + i);
            try {
                for (String name : names) {
                    JSONObject one = new JSONObject();
                    for (Map.Entry<String, ?> e : c.getSharedPreferences(name, Context.MODE_PRIVATE).getAll().entrySet()) {
                        if (secret(name, e.getKey())) continue;
                        Object v = e.getValue();
                        String type = v instanceof Boolean ? "b" : v instanceof Integer ? "i" : v instanceof Long ? "l" : v instanceof Float ? "f" : v instanceof Set ? "a" : "s";
                        one.put(e.getKey(), new JSONArray().put(type).put(v instanceof Set ? new JSONArray((Set<?>) v) : v));
                    }
                    all.put(name, one);
                }
                zip.putNextEntry(new ZipEntry("settings.json"));
                zip.write(new JSONObject().put("sidra", MARK).put("prefs", all).toString().getBytes("UTF-8"));
                zip.closeEntry();
            } catch (JSONException e) { throw new IOException(e); }
            File[] photos = Library.mine(c).listFiles();
            if (photos != null) for (File f : photos) {
                zip.putNextEntry(new ZipEntry("photos/" + f.getName()));
                try (InputStream in = new FileInputStream(f)) { copy(in, zip, MOST); }
                zip.closeEntry();
            }
            for (String id : PhotoSets.all(c)) {   // the person's own sets: their photos and their names
                File[] inside = PhotoSets.dir(c, id).listFiles();
                if (inside != null) for (File f : inside) {
                    zip.putNextEntry(new ZipEntry("sets/" + id + "/" + f.getName()));
                    try (InputStream in = new FileInputStream(f)) { copy(in, zip, MOST); }
                    zip.closeEntry();
                }
            }
        }
    }

    /** written beside and then renamed, so a failure never spoils the copy that was there */
    static void save(Context c) throws IOException {
        File part = new File(saved(c).getPath() + ".part");
        try (OutputStream out = new FileOutputStream(part)) { write(c, out); }
        if (!part.renameTo(saved(c))) throw new IOException("cannot save");
    }

    /** reads the settings out of a backup; throws if the file is not one of ours or is damaged */
    static JSONObject check(File zip) throws IOException {
        JSONObject found = null;
        long total = 0;
        try (ZipInputStream in = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                ByteArrayOutputStream into = e.getName().equals("settings.json") ? new ByteArrayOutputStream() : null;
                total += copy(in, into, e.getName().equals("settings.json") ? 1L << 20 : 8L << 20);
                if (total > MOST) throw new IOException("too big");
                if (into != null) {
                    try {
                        JSONObject o = new JSONObject(into.toString("UTF-8"));
                        if (o.optInt("sidra") == MARK) found = o.getJSONObject("prefs");
                    } catch (JSONException x) { throw new IOException(x); }
                }
            }
        }
        if (found == null || !found.has("sidra")) throw new IOException("not a Sidra backup");
        return found;
    }

    /** puts everything back the way it was when the copy was made; nothing is touched unless the whole file reads well first */
    static void restore(Context c, File zip) throws IOException {
        JSONObject prefs = check(zip);
        try {
            for (Iterator<String> it = prefs.keys(); it.hasNext(); ) {
                String name = it.next();
                if (!ours(name)) continue;
                SharedPreferences sp = c.getSharedPreferences(name, Context.MODE_PRIVATE);
                SharedPreferences.Editor ed = sp.edit();
                for (String k : sp.getAll().keySet()) if (!secret(name, k)) ed.remove(k);
                JSONObject one = prefs.getJSONObject(name);
                for (Iterator<String> keys = one.keys(); keys.hasNext(); ) {
                    String k = keys.next();
                    if (secret(name, k)) continue;
                    JSONArray v = one.getJSONArray(k);
                    switch (v.getString(0)) {
                        case "b": ed.putBoolean(k, v.getBoolean(1)); break;
                        case "i": ed.putInt(k, v.getInt(1)); break;
                        case "l": ed.putLong(k, v.getLong(1)); break;
                        case "f": ed.putFloat(k, (float) v.getDouble(1)); break;
                        case "a": {
                            Set<String> s = new HashSet<>();
                            JSONArray a = v.getJSONArray(1);
                            for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
                            ed.putStringSet(k, s);
                            break;
                        }
                        default: ed.putString(k, v.getString(1));
                    }
                }
                ed.commit();
            }
        } catch (JSONException e) { throw new IOException(e); }
        File[] old = Library.mine(c).listFiles();
        if (old != null) for (File f : old) f.delete();
        try (ZipInputStream in = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry e;
            int n = 0, m = 0;
            while ((e = in.getNextEntry()) != null) {
                String name = e.getName();
                if (name.matches("sets/\\d{1,20}/([A-Za-z0-9_\\-]{1,70}\\.jpg|name\\.txt)") && m++ < 300) {
                    String[] part = name.split("/");
                    File dir = PhotoSets.dir(c, part[1]);
                    dir.mkdirs();
                    try (OutputStream out = new FileOutputStream(new File(dir, part[2]))) { copy(in, out, 8L << 20); }
                }
                if (n >= 100 || !name.matches("photos/[A-Za-z0-9_\\-]{1,60}\\.jpg")) continue;   // a name cannot climb out of the folder
                try (OutputStream out = new FileOutputStream(new File(Library.mine(c), name.substring(7)))) { copy(in, out, 8L << 20); }
                n++;
            }
        }
        Prefs.put(c, "bg_stamp", String.valueOf(System.currentTimeMillis()));
        Prefs.rebuild(c);
    }

    private static long copy(InputStream in, OutputStream out, long most) throws IOException {
        byte[] b = new byte[16384];
        long total = 0;
        int n;
        while ((n = in.read(b)) > 0) {
            total += n;
            if (total > most) throw new IOException("too big");
            if (out != null) out.write(b, 0, n);
        }
        return total;
    }
}
