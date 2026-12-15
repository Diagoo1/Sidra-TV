package com.sidra.tv;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The apps that can be opened from the home: leanback and ordinary launcher entries, each once, never this app. */
final class AppRepo {
    private AppRepo() { }

    static final class App {
        final String pkg, cls, label;
        App(String pkg, String cls, String label) { this.pkg = pkg; this.cls = cls; this.label = label; }

        Intent launch() {
            if (Addons.is(pkg)) {   // one of Sidra's own pages; cls holds the add-on's id
                return Addons.open(cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            return new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(pkg, cls))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        }
    }

    private static final String[] POPULAR = {
        "com.google.android.youtube.tv", "com.android.vending", "com.android.chrome", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom",
        "com.disney.disneyplus", "com.shahid.tv", "com.spotify.tv.android"
    };

    /** the name the person gave an app, or "" */
    static String custom(Context c, String pkg) { return Prefs.get(c, "appname_" + pkg, ""); }

    /** an empty name gives the app its own name back */
    static void rename(Context c, String pkg, String name) {
        name = name == null ? "" : name.trim();
        if (name.isEmpty()) Prefs.remove(c, "appname_" + pkg); else Prefs.put(c, "appname_" + pkg, name);
        Prefs.bump(c);
    }

    /** every app, hidden ones too (for the screen that gives them back) */
    static List<App> load(Context c) { return load(c, true); }

    static List<App> load(Context c, boolean withHidden) {
        Set<String> hide = withHidden ? new HashSet<>() : Prefs.hidden(c);
        if (!withHidden) hide.addAll(Guard.blocked(c));
        PackageManager pm = c.getPackageManager();
        List<ResolveInfo> all = new ArrayList<>();
        for (String cat : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER})
            all.addAll(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0));
        Set<String> seen = new HashSet<>();
        List<App> out = new ArrayList<>();
        final android.content.SharedPreferences names = c.getSharedPreferences("app_names", 0);
        final java.util.Map<String, String> fresh = new java.util.HashMap<>();
        for (ResolveInfo ri : all) {
            String pkg = ri.activityInfo.packageName;
            if (hide.contains(pkg)) continue;   // Sidra itself is listed too, so its icon shows with the others
            if (!seen.add(pkg)) continue;   // one entry for each app
            String own = custom(c, pkg);   // the name the person gave it, if any
            out.add(new App(pkg, ri.activityInfo.name, own.isEmpty() ? label(c, pm, ri, names, fresh) : own));
        }
        if (!fresh.isEmpty()) {
            android.content.SharedPreferences.Editor e = names.edit();
            for (String old : names.getAll().keySet()) for (String key : fresh.keySet()) if (old.startsWith(key.substring(0, key.indexOf('@') + 1))) e.remove(old);   // the name it had before the update
            for (java.util.Map.Entry<String, String> n : fresh.entrySet()) e.putString(n.getKey(), n.getValue());
            e.apply();
        }
        // the add-ons that are on, and the page that turns them on, stand among the apps
        for (Addons.Addon a : Addons.ALL) if (Addons.on(c, a) && !hide.contains(Addons.pkg(a))) out.add(new App(Addons.pkg(a), a.id, a.name(c)));
        if (!hide.contains(Addons.pkg(Addons.STORE))) out.add(new App(Addons.pkg(Addons.STORE), Addons.STORE.id, Addons.STORE.name(c)));
        // the order the person arranged comes first; whatever they never moved follows by name
        final String order = Prefs.get(c, "order", "");
        // The same apps with the same names in the same language sort the same way: the order found last time is used again.
        // Sorting by name needs the language's sorting tables, which the TV takes a twelfth of a second to load on each cold start.
        List<String> plain = new ArrayList<>();
        for (App a : out) plain.add(a.pkg + "=" + a.label);
        java.util.Collections.sort(plain);
        String same = L.lang(c) + "|" + order + "|" + plain;
        String had = names.getString("#sorted_for", null), was = names.getString("#sorted", null);
        if (same.equals(had) && was != null) {
            final List<String> at = java.util.Arrays.asList(was.split(","));
            out.sort(Comparator.comparingInt(a -> at.indexOf(a.pkg)));
            return out;
        }
        final Collator col = Collator.getInstance(new Locale(L.lang(c)));
        final List<String> mine = java.util.Arrays.asList(order.split(","));
        out.sort(Comparator.<App>comparingInt(a -> { int i = mine.indexOf(a.pkg); return i < 0 ? Integer.MAX_VALUE : i; }).thenComparing(a -> a.label, col));
        StringBuilder sorted = new StringBuilder();
        for (App a : out) sorted.append(a.pkg).append(',');
        names.edit().putString("#sorted_for", same).putString("#sorted", sorted.toString()).apply();
        return out;
    }

    /**
     * An app's name. Asking the TV for it opens that app's package, a few thousandths for each app and a tenth of a second for
     * all of them on every cold start: so a name is asked once, and asked again only when the app is updated or the language changes.
     */
    private static String label(Context c, PackageManager pm, ResolveInfo ri, android.content.SharedPreferences names, java.util.Map<String, String> fresh) {
        String key = ri.activityInfo.packageName + "/" + ri.activityInfo.name + "@" + Integer.toHexString((ri.activityInfo.applicationInfo.sourceDir + '|' + android.os.Build.VERSION.INCREMENTAL + '|' + Locale.getDefault().toLanguageTag()).hashCode());   // where it is installed changes with every update
        String name = names.getString(key, null);
        if (name == null) { name = String.valueOf(ri.loadLabel(pm)); fresh.put(key, name); }
        return name;
    }

    /** the favourites: the saved order, else the best known streaming apps, else the first of the list */
    static List<App> favourites(Context c, List<App> apps, int n) {
        List<String> saved = Prefs.favourites(c);
        List<App> out = new ArrayList<>();
        for (String p : saved) for (App a : apps) if (a.pkg.equals(p)) { out.add(a); break; }
        if (out.isEmpty()) {
            for (String p : POPULAR) for (App a : apps) if (a.pkg.equals(p) && out.size() < n) { out.add(a); break; }
            for (App a : apps) if (out.size() < n && !out.contains(a)) out.add(a);
        }
        return out;
    }
}
