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
 * Everything the person set, in one small zip: every profile's choices, the app limits, the guests' apps, the remote's buttons, the khatmas, the
 * quiz's winners, "My photos", the welcome picture and the person's own video. The PIN itself is never written into it (four digits could be worked out from the file), nor are the phones that were paired. Restoring
 * keeps the PIN the TV has now.
 */
final class Backup {
    private Backup() { }

    private static final int MARK = 1;
    private static final long MOST = 80L << 20;

    /**
     * The TV's own copy lives in its Downloads folder, so that it is still there after Sidra is removed and installed again.
     * {@link #saved} is the place inside Sidra, which goes with it: used only where Downloads cannot be written.
     */
    private static File downloads() { return android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS); }

    private static SharedPreferences note(Context c) { return c.getSharedPreferences("backup_note", Context.MODE_PRIVATE); }

    /** may read what an earlier installation left in Downloads (since Android 11 an app sees only its own files there without this) */
    static boolean maySearch(Context c) {
        return android.os.Build.VERSION.SDK_INT >= 30 ? android.os.Environment.isExternalStorageManager()
                : c.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    /** the copies on this TV that can be read, newest first */
    static java.util.List<File> copies(Context c) {
        java.util.List<File> out = new java.util.ArrayList<>();
        File[] there = downloads().listFiles((d, n) -> n.startsWith("Sidra-backup") && n.endsWith(".zip"));
        if (there != null) for (File f : there) if (f.canRead() && f.length() > 0) out.add(f);
        if (saved(c).exists()) out.add(saved(c));
        java.util.Collections.sort(out, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return out.size() > 4 ? new java.util.ArrayList<>(out.subList(0, 4)) : out;
    }

    /** the copy inside Sidra, and the one a phone sent */
    static File saved(Context c) { return new File(dir(c), "Sidra-backup.zip"); }
    static File fromPhone(Context c) { return new File(dir(c), "Sidra-from-phone.zip"); }

    private static File dir(Context c) {
        File d = c.getExternalFilesDir(null);
        return d != null ? d : c.getFilesDir();
    }

    private static boolean ours(String name) { return name.equals("sidra") || name.equals("sidra_meta") || name.equals("sidra_guard") || name.equals("sidra_buttons") || name.equals("sidra_device") || name.equals("sidra_scenes") || name.equals("sidra_quiz") || name.matches("sidra_p\\d{1,2}") || name.startsWith("sidra_khatma"); }

    /** what is true of this television only: it never goes into a copy, and a restore leaves it as it is */
    private static final java.util.List<String> OF_THIS_TV = java.util.Arrays.asList(Ledger.KEY, "dns_before",
            HomeActivator.PREF_VERIFIED, HomeActivator.PREF_LAST_STATUS, HomeActivator.PREF_LAST_DETAIL, HomeActivator.PREF_COMPETING);

    /** neither written into a copy nor touched by a restore; of the scenes only the guests' apps are a choice, the rest is what is on right now */
    private static boolean secret(String file, String key) {
        return OF_THIS_TV.contains(key) || file.equals("sidra_guard") && (key.equals("salt") || key.equals("hash") || key.equals("until"))
                || file.equals("sidra_scenes") && !key.equals("guest_apps");
    }

    private static final String WIFI = "guest_wifi_pass";

    /** a copy for a phone is sent whole and must stay under what the TV accepts back, so a large video is left out of it */
    static void forPhone(Context c, File to) throws IOException {
        long others = size(Library.mine(c)) + WelcomeActivity.picture(c).length();
        for (String id : PhotoSets.all(c)) others += size(PhotoSets.dir(c, id));
        try (OutputStream out = new FileOutputStream(to)) { write(c, out, 70L << 20, others, true); }
    }

    private static long size(File dir) {
        long n = 0;
        File[] all = dir.listFiles();
        if (all != null) for (File f : all) n += f.length();
        return n;
    }

    /** @return false if the person's video had to be left out */
    private static boolean write(Context c, OutputStream to, long room, long others, boolean wifi) throws IOException {
        File video = MyVideo.file(c);
        boolean withVideo = MyVideo.there(c) && video.length() + others <= room;
        String film = withVideo ? "yes" : MyVideo.there(c) ? "left" : "no";
        try (ZipOutputStream zip = new ZipOutputStream(to)) {
            JSONObject all = new JSONObject();
            java.util.List<String> names = new java.util.ArrayList<>();
            java.util.Collections.addAll(names, "sidra_meta", "sidra", "sidra_guard", "sidra_buttons", "sidra_device", "sidra_scenes", "sidra_quiz");
            for (int i = 1; i < Prefs.profiles(c).size(); i++) names.add("sidra_p" + i);
            for (String f : Khatma.files(c)) if (!c.getSharedPreferences(f, Context.MODE_PRIVATE).getAll().isEmpty()) names.add(f);   // the khatmas, only the ones that hold something, so a restore never empties one
            try {
                for (String name : names) {
                    JSONObject one = new JSONObject();
                    for (Map.Entry<String, ?> e : c.getSharedPreferences(name, Context.MODE_PRIVATE).getAll().entrySet()) {
                        if (secret(name, e.getKey()) || !wifi && e.getKey().equals(WIFI)) continue;
                        Object v = e.getValue();
                        String type = v instanceof Boolean ? "b" : v instanceof Integer ? "i" : v instanceof Long ? "l" : v instanceof Float ? "f" : v instanceof Set ? "a" : "s";
                        one.put(e.getKey(), new JSONArray().put(type).put(v instanceof Set ? new JSONArray((Set<?>) v) : v));
                    }
                    all.put(name, one);
                }
                zip.putNextEntry(new ZipEntry("settings.json"));
                zip.write(new JSONObject().put("sidra", MARK).put("prefs", all).put("video", film).toString().getBytes("UTF-8"));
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
            if (WelcomeActivity.picture(c).exists()) add(zip, "welcome.jpg", WelcomeActivity.picture(c));
            if (withVideo) {
                add(zip, "video/mine.vid", video);
                if (MyVideo.still(c).exists()) add(zip, "video/still.jpg", MyVideo.still(c));
            }
        }
        return !film.equals("left");
    }

    private static void add(ZipOutputStream zip, String name, File f) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        try (InputStream in = new FileInputStream(f)) { copy(in, zip, MyVideo.MOST); }
        zip.closeEntry();
    }

    static final int OUTSIDE = 1, NO_VIDEO = 2;

    /**
     * Saves the TV's own copy. Written beside and then renamed, so a failure never spoils the copy that was there; and a copy that an
     * earlier installation left is never written over: saving on an empty new Sidra must not cost the person the one they came for.
     * The guests' Wi-Fi password stays out of it, for other apps may read Downloads.
     */
    static synchronized int save(Context c) throws IOException {
        File dir = downloads();
        String ours = note(c).getString("name", "");
        try {
            dir.mkdirs();
            File to = ours.isEmpty() ? null : new File(dir, ours);
            if (to == null || !to.exists()) {
                to = null;
                for (int i = 1; i < 30 && to == null; i++) {
                    File f = new File(dir, "Sidra-backup" + (i == 1 ? "" : "-" + i) + ".zip");
                    try { if (f.createNewFile()) to = f; } catch (IOException taken) { if (!dir.canWrite() && i > 2) throw taken; }
                }
                if (to == null) throw new IOException("no place");
            }
            boolean whole = store(c, to, false);
            note(c).edit().putString("name", to.getName()).apply();
            saved(c).delete();
            android.media.MediaScannerConnection.scanFile(c.getApplicationContext(), new String[] {to.getPath()}, null, null);
            return OUTSIDE | (whole ? 0 : NO_VIDEO);
        } catch (IOException | RuntimeException e) {
            return store(c, saved(c), true) ? 0 : NO_VIDEO;
        }
    }

    private static boolean store(Context c, File to, boolean wifi) throws IOException {
        File part = new File(to.getParentFile(), "Sidra-backup.part");
        boolean done = false;
        try {
            boolean whole;
            try (OutputStream out = new FileOutputStream(part)) { whole = write(c, out, to.getParentFile().getUsableSpace() - (150L << 20), 0, wifi); }
            check(part);
            if (!part.renameTo(to)) throw new IOException("cannot save");
            done = true;
            return whole;
        } finally {
            part.delete();
            if (!done && to.length() == 0) to.delete();
        }
    }

    /** reads the settings out of a backup; throws if the file is not one of ours or is damaged */
    static void check(File zip) throws IOException { read(zip); }

    private static JSONObject read(File zip) throws IOException {
        JSONObject found = null;
        long total = 0;
        try (ZipInputStream in = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                ByteArrayOutputStream into = e.getName().equals("settings.json") ? new ByteArrayOutputStream() : null;
                if (e.getName().equals("video/mine.vid")) { copy(in, null, MyVideo.MOST); continue; }
                total += copy(in, into, e.getName().equals("settings.json") ? 1L << 20 : 8L << 20);
                if (total > MOST) throw new IOException("too big");
                if (into != null) {
                    try {
                        JSONObject o = new JSONObject(into.toString("UTF-8"));
                        if (o.optInt("sidra") == MARK && o.getJSONObject("prefs").has("sidra")) found = o;
                    } catch (JSONException x) { throw new IOException(x); }
                }
            }
        }
        if (found == null) throw new IOException("not a Sidra backup");
        return found;
    }

    /**
     * puts everything back the way it was when the copy was made. All or nothing: every value is read and every picture unpacked to the
     * side before the first change, and if saving a choice fails the earlier ones are put back.
     */
    static void restore(Context c, File zip) throws IOException {
        JSONObject all = read(zip);
        Map<String, Map<String, Object>> wanted;
        try { wanted = values(all.getJSONObject("prefs")); } catch (JSONException e) { throw new IOException(e); }
        String film = all.optString("video", "");   // empty in the copies made before 0.21.2, which knew neither the video nor the welcome picture
        if (c.getFilesDir().getUsableSpace() < zip.length() + (50L << 20)) throw new NoRoom();
        File stage = new File(c.getFilesDir(), "restore.part");
        wipe(stage);
        try {
            unpack(zip, stage);
            Map<String, Map<String, ?>> before = new java.util.LinkedHashMap<>();
            for (Map.Entry<String, Map<String, Object>> e : wanted.entrySet()) {
                before.put(e.getKey(), new java.util.HashMap<>(c.getSharedPreferences(e.getKey(), Context.MODE_PRIVATE).getAll()));
                if (!put(c, e.getKey(), e.getValue())) {
                    for (Map.Entry<String, Map<String, ?>> was : before.entrySet()) put(c, was.getKey(), was.getValue());
                    throw new IOException("cannot save");
                }
            }
            // the old pictures are set aside, not deleted, until every new one is in place
            java.util.List<File[]> moved = new java.util.ArrayList<>();
            try {
                File mine = Library.mine(c), aside = new File(stage, "old");
                aside.mkdirs();
                move(mine, aside, moved);
                move(new File(stage, "photos"), mine, moved);
                File[] sets = new File(stage, "sets").listFiles();
                if (sets != null) for (File set : sets) {
                    File to = PhotoSets.dir(c, set.getName()), was = new File(aside, "set_" + set.getName());
                    to.mkdirs();
                    was.mkdirs();
                    File[] incoming = set.listFiles();
                    if (incoming != null) for (File f : incoming) if (new File(to, f.getName()).exists()) step(new File(to, f.getName()), new File(was, f.getName()), moved);
                    move(set, to, moved);
                }
                if (!film.isEmpty()) {
                    File hello = WelcomeActivity.picture(c), sent = new File(stage, "welcome.jpg");
                    if (hello.exists()) step(hello, new File(aside, "welcome.jpg"), moved);
                    if (sent.exists()) step(sent, hello, moved);
                }
                if (film.equals("yes") || film.equals("no")) {
                    File was = new File(aside, "video"), here = MyVideo.file(c).getParentFile();
                    was.mkdirs();
                    move(here, was, moved);
                    move(new File(stage, "video"), here, moved);
                }
            } catch (IOException e) {
                for (int i = moved.size() - 1; i >= 0; i--) moved.get(i)[1].renameTo(moved.get(i)[0]);
                for (Map.Entry<String, Map<String, ?>> was : before.entrySet()) put(c, was.getKey(), was.getValue());
                throw e;
            }
        } finally {
            wipe(stage);
        }
        DepthScenes.want(c);
        Prefs.put(c, "bg_stamp", String.valueOf(System.currentTimeMillis()));
        Prefs.rebuild(c);
        Routines.schedule(c);   // the restored routines and rules ring from now on, not only after the next time they are touched
        FloatingCardsService.sync(c);
    }

    static final class NoRoom extends IOException { }

    /** every value of the copy, read and typed; one that cannot be read refuses the whole file */
    private static Map<String, Map<String, Object>> values(JSONObject prefs) throws IOException {
        Map<String, Map<String, Object>> out = new java.util.LinkedHashMap<>();
        try {
            for (Iterator<String> it = prefs.keys(); it.hasNext(); ) {
                String name = it.next();
                if (!ours(name)) continue;
                JSONObject one = prefs.getJSONObject(name);
                Map<String, Object> into = new java.util.HashMap<>();
                for (Iterator<String> keys = one.keys(); keys.hasNext(); ) {
                    String k = keys.next();
                    JSONArray v = one.getJSONArray(k);
                    switch (v.getString(0)) {
                        case "b": into.put(k, v.getBoolean(1)); break;
                        case "i": into.put(k, v.getInt(1)); break;
                        case "l": into.put(k, v.getLong(1)); break;
                        case "f": into.put(k, (float) v.getDouble(1)); break;
                        case "a": {
                            Set<String> s = new HashSet<>();
                            JSONArray a = v.getJSONArray(1);
                            for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
                            into.put(k, s);
                            break;
                        }
                        case "s": into.put(k, v.getString(1)); break;
                        default: throw new IOException("unknown value");
                    }
                }
                out.put(name, into);
            }
        } catch (JSONException e) { throw new IOException(e); }
        return out;
    }

    /** replaces one file of choices, leaving the PIN as it is */
    @SuppressWarnings("unchecked")
    private static boolean put(Context c, String name, Map<String, ?> all) {
        SharedPreferences sp = c.getSharedPreferences(name, Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit();
        for (String k : sp.getAll().keySet()) if (!secret(name, k) && !(k.equals(WIFI) && !all.containsKey(k))) ed.remove(k);
        for (Map.Entry<String, ?> e : all.entrySet()) {
            if (secret(name, e.getKey())) continue;
            Object v = e.getValue();
            if (v instanceof Boolean) ed.putBoolean(e.getKey(), (Boolean) v);
            else if (v instanceof Integer) ed.putInt(e.getKey(), (Integer) v);
            else if (v instanceof Long) ed.putLong(e.getKey(), (Long) v);
            else if (v instanceof Float) ed.putFloat(e.getKey(), (Float) v);
            else if (v instanceof Set) ed.putStringSet(e.getKey(), (Set<String>) v);
            else ed.putString(e.getKey(), String.valueOf(v));
        }
        return ed.commit();
    }

    private static void unpack(File zip, File stage) throws IOException {
        if (!new File(stage, "photos").mkdirs()) throw new IOException("no room");
        try (ZipInputStream in = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry e;
            int n = 0, m = 0;
            while ((e = in.getNextEntry()) != null) {
                String name = e.getName();   // the two patterns keep a name from climbing out of the folder
                boolean set = name.matches("sets/\\d{1,20}/([A-Za-z0-9_\\-]{1,70}\\.jpg|name\\.txt)") && m++ < 300;
                boolean photo = name.matches("photos/[A-Za-z0-9_\\-]{1,60}\\.jpg") && n++ < 100;
                boolean film = name.equals("video/mine.vid");
                if (!set && !photo && !film && !name.equals("video/still.jpg") && !name.equals("welcome.jpg")) continue;
                File to = new File(stage, name);
                to.getParentFile().mkdirs();
                try (OutputStream out = new FileOutputStream(to)) { copy(in, out, film ? MyVideo.MOST : 8L << 20); }
            }
        }
    }

    private static void move(File from, File to, java.util.List<File[]> moved) throws IOException {
        File[] all = from.listFiles();
        if (all != null) for (File f : all) if (f.isFile()) step(f, new File(to, f.getName()), moved);
    }

    private static void step(File from, File to, java.util.List<File[]> moved) throws IOException {
        if (!from.renameTo(to)) throw new IOException("cannot move");
        moved.add(new File[] {from, to});
    }

    private static void wipe(File f) {
        File[] inside = f.listFiles();
        if (inside != null) for (File x : inside) wipe(x);
        f.delete();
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
