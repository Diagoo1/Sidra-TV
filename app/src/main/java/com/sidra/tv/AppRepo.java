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
        for (ResolveInfo ri : all) {
            String pkg = ri.activityInfo.packageName;
            if (hide.contains(pkg)) continue;   // Sidra itself is listed too, so its icon shows with the others
            if (!seen.add(pkg)) continue;   // one entry for each app
            out.add(new App(pkg, ri.activityInfo.name, String.valueOf(ri.loadLabel(pm))));
        }
        // the add-ons that are on, and the page that turns them on, stand among the apps
        for (Addons.Addon a : Addons.ALL) if (Addons.on(c, a) && !hide.contains(Addons.pkg(a))) out.add(new App(Addons.pkg(a), a.id, a.name(c)));
        if (!hide.contains(Addons.pkg(Addons.STORE))) out.add(new App(Addons.pkg(Addons.STORE), Addons.STORE.id, Addons.STORE.name(c)));
        final Collator col = Collator.getInstance(new Locale(L.lang(c)));
        // the order the person arranged comes first; whatever they never moved follows by name
        final List<String> mine = java.util.Arrays.asList(Prefs.get(c, "order", "").split(","));
        out.sort(Comparator.<App>comparingInt(a -> { int i = mine.indexOf(a.pkg); return i < 0 ? Integer.MAX_VALUE : i; }).thenComparing(a -> a.label, col));
        return out;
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
