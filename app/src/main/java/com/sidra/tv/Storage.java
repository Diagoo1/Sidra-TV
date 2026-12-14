package com.sidra.tv;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** What is taking the room on the television, for the cleanup page. Everything here reads the disk: not on the main thread. */
final class Storage {
    private Storage() { }

    /** one thing that can be removed: some of Sidra's downloads, a photo or video, an installer, an app */
    static final class Item {
        String name, note = "";
        long bytes;
        final List<File> files = new ArrayList<>();
        Uri media;
        String pkg;
    }

    // ---------- temporary files: what quick clean removes, and nothing else ----------

    private static List<File> temporary(Context c) {
        List<File> all = new ArrayList<>();
        long fresh = System.currentTimeMillis() - 2 * 60_000;   // something being fetched right now is left alone
        for (File dir : new File[] {c.getCacheDir(), c.getExternalCacheDir()}) walk(dir, all);
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).lastModified() > fresh) all.remove(i);
        return all;
    }

    static long temporarySize(Context c) { return size(temporary(c)); }

    /** returns how much was freed */
    static long cleanTemporary(Context c) {
        long freed = 0;
        for (File f : temporary(c)) {
            long n = f.length();
            if (f.delete()) freed += n;
        }
        return freed;
    }

    // ---------- what was downloaded inside Sidra ----------

    static List<Item> downloads(Context c) {
        List<Item> out = new ArrayList<>();
        boolean ar = L.ar(c);
        File files = c.getFilesDir();
        List<Ibtihal.Sheikh> reciters = new ArrayList<>();
        try { reciters = QuranLib.load(c); } catch (IOException ignored) { }
        File[] surahs = new File(files, "surahs").listFiles();
        if (surahs != null) for (File dir : surahs) {
            String who = "";
            for (Ibtihal.Sheikh s : reciters) if (!s.server.isEmpty() && Integer.toHexString(s.server.hashCode()).equals(dir.getName())) who = s.name;
            add(out, (ar ? "القرآن" : "Quran") + (who.isEmpty() ? "" : " · " + who), ar ? "تشتغل أونلاين بعد المسح" : "It will still play online", dir, null);
        }
        File[] extra = new File(files, "quranx").listFiles();
        if (extra != null) for (File dir : extra) {
            String who = "";
            for (Ibtihal.Sheikh s : reciters) if (s.id.equals(QuranLib.PREFIX + dir.getName())) who = s.name;
            add(out, (ar ? "تلاوات" : "Recordings") + " · " + (who.isEmpty() ? dir.getName() : who), ar ? "تشتغل أونلاين بعد المسح" : "They will still play online", dir, null);
        }
        add(out, ar ? "الابتهالات" : "Ibtihalat", ar ? "قوايمك هتفضل، والمقاطع هتشتغل أونلاين" : "Your lists stay; the tracks will play online", new File(files, "ibtihalat"), ".mp3");
        add(out, ar ? "الأذكار الصوتية" : "Adhkar audio", ar ? "تتنزّل تاني لما تسمعها" : "Fetched again when you play them", new File(files, "husn"), ".mp3");
        add(out, ar ? "تلاوة المصحف المحفوظة" : "Kept ayah recitations", ar ? "تشتغل أونلاين بعد المسح" : "They will still play online", new File(files, "recite_kept"), null);
        add(out, ar ? "صفحات المصحف المطبوع" : "Printed Mushaf pages", ar ? "هتحتاج تنزّلها تاني علشان تشوف الطبعة" : "You will need to download them again", new File(files, "mushaf-print"), null);
        add(out, ar ? "التفسير" : "Tafsir", ar ? "يتنزّل تاني لما تفتحه" : "Fetched again when you open it", new File(files, "tafsir"), null);
        // the library's own folders (backgrounds, sounds, cities): what the person imported is elsewhere and is not listed
        File[] library = new File(files, "library").listFiles();
        if (library != null) for (File dir : library) if (dir.isDirectory())
            add(out, (ar ? "المكتبة" : "Library") + " · " + section(dir.getName(), ar), ar ? "تتنزّل تاني من المكتبة لما تحتاجها" : "Fetch it again from the library when needed", dir, null);
        Collections.sort(out, (a, b) -> Long.compare(b.bytes, a.bytes));
        return out;
    }

    private static String section(String folder, boolean ar) {
        if (folder.startsWith("wall") || folder.startsWith("background")) return ar ? "الخلفيات" : "Backgrounds";
        if (folder.startsWith("live") || folder.startsWith("video")) return ar ? "الخلفيات المتحركة" : "Live backgrounds";
        if (folder.startsWith("sound")) return ar ? "الأصوات" : "Sounds";
        if (folder.equals("places")) return ar ? "مدن العالم" : "World cities";
        return folder;
    }

    private static void add(List<Item> out, String name, String note, File dir, String ending) {
        Item i = new Item();
        i.name = name;
        i.note = note;
        walk(dir, i.files);
        if (ending != null) for (int k = i.files.size() - 1; k >= 0; k--) if (!i.files.get(k).getName().endsWith(ending)) i.files.remove(k);
        i.bytes = size(i.files);
        if (i.bytes > 0) out.add(i);
    }

    // ---------- photos and video, installers, apps ----------

    static List<Item> media(Context c) {
        List<Item> out = new ArrayList<>();
        for (Uri from : new Uri[] {MediaStore.Images.Media.EXTERNAL_CONTENT_URI, MediaStore.Video.Media.EXTERNAL_CONTENT_URI}) {
            try (Cursor k = c.getContentResolver().query(from, new String[] {"_id", "_display_name", "_size"}, null, null, null)) {
                while (k != null && k.moveToNext()) {
                    Item i = new Item();
                    i.media = Uri.withAppendedPath(from, k.getString(0));
                    i.name = k.getString(1) == null ? "?" : k.getString(1);
                    i.bytes = k.getLong(2);
                    out.add(i);
                }
            } catch (RuntimeException ignored) { }
        }
        Collections.sort(out, (a, b) -> Long.compare(b.bytes, a.bytes));
        return out;
    }

    static List<Item> installers() {
        List<File> all = new ArrayList<>();
        File[] top = Environment.getExternalStorageDirectory().listFiles();
        if (top != null) for (File f : top) {
            if (f.getName().equals("Android")) continue;
            if (f.isDirectory()) walk(f, all);
            else all.add(f);
        }
        List<Item> out = new ArrayList<>();
        for (File f : all) {
            if (!f.getName().toLowerCase(java.util.Locale.US).endsWith(".apk")) continue;
            Item i = new Item();
            i.name = f.getName();
            i.bytes = f.length();
            i.files.add(f);
            out.add(i);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.bytes, a.bytes));
        return out;
    }

    /** the apps the person installed, largest first. The size is the app's own file: Android keeps its data to itself */
    static List<Item> apps(Context c) {
        PackageManager pm = c.getPackageManager();
        List<Item> out = new ArrayList<>();
        for (ApplicationInfo a : pm.getInstalledApplications(0)) {
            if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || a.packageName.equals(c.getPackageName())) continue;
            Item i = new Item();
            i.pkg = a.packageName;
            i.name = String.valueOf(pm.getApplicationLabel(a));
            if (i.name.replaceAll("[\\s\\p{C}\\p{Z}]", "").isEmpty()) i.name = a.packageName;   // some give themselves no name
            i.bytes = apk(a);
            out.add(i);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.bytes, a.bytes));
        return out;
    }

    private static long apk(ApplicationInfo a) {
        long n = a.sourceDir == null ? 0 : new File(a.sourceDir).length();
        if (a.splitSourceDirs != null) for (String s : a.splitSourceDirs) n += new File(s).length();
        return n;
    }

    /** Sidra itself: its app file and everything it keeps, temporary files apart */
    static long sidra(Context c) {
        List<File> all = new ArrayList<>();
        walk(c.getFilesDir(), all);
        return size(all) + apk(c.getApplicationInfo());
    }

    // ----------

    static long total(List<Item> items) {
        long n = 0;
        for (Item i : items) n += i.bytes;
        return n;
    }

    private static long size(List<File> files) {
        long n = 0;
        for (File f : files) n += f.length();
        return n;
    }

    private static void walk(File dir, List<File> into) {
        File[] inside = dir == null ? null : dir.listFiles();
        if (inside != null) for (File f : inside) {
            if (f.isDirectory()) walk(f, into);
            else into.add(f);
        }
    }
}
