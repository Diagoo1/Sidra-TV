package com.sidra.tv;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Environment;
import android.os.StatFs;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

/** Memory, storage and (where the system lets us read it) processor use. Cheap reads; call off the main thread. */
final class DeviceStatus {
    private DeviceStatus() { }

    static final class Snap { double ramUsed, ramTotal, diskUsed, diskTotal; int cpu = -1; }

    private static long lastIdle, lastTotal;

    static Snap read(Context c) {
        Snap s = new Snap();
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mi);
        s.ramTotal = mi.totalMem / 1073741824.0;
        s.ramUsed = (mi.totalMem - mi.availMem) / 1073741824.0;
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        s.diskTotal = fs.getTotalBytes() / 1073741824.0;
        s.diskUsed = (fs.getTotalBytes() - fs.getAvailableBytes()) / 1073741824.0;
        s.cpu = cpu();
        return s;
    }

    private static int cpu() {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/stat"))) {
            String[] p = r.readLine().trim().split("\\s+");
            long idle = Long.parseLong(p[4]) + Long.parseLong(p[5]), total = 0;
            for (int i = 1; i < p.length; i++) total += Long.parseLong(p[i]);
            int out = -1;
            if (lastTotal > 0 && total > lastTotal) out = (int) Math.round(100.0 * (1 - (idle - lastIdle) / (double) (total - lastTotal)));
            lastIdle = idle; lastTotal = total;
            return out;
        } catch (IOException | RuntimeException e) { return -1; }
    }

    /** the cleaning button. From Android 14 an app may no longer close other apps, so the TV maker's own cleaner is opened when there is one */
    static boolean openTvCleaner(Context c) {
        if (android.os.Build.VERSION.SDK_INT < 34) return false;
        android.content.pm.PackageManager pm = c.getPackageManager();
        android.content.Intent i = pm.getLeanbackLaunchIntentForPackage("com.hikeen.cleanmaster");
        if (i == null) i = pm.getLaunchIntentForPackage("com.hikeen.cleanmaster");
        if (i == null) return false;
        try { c.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (RuntimeException e) { return false; }
    }

    /** the TV maker's own settings app (Hikeen and TCL so far), or null when this TV has none */
    static android.content.Intent makerSettings(Context c) {
        android.content.pm.PackageManager pm = c.getPackageManager();
        for (String p : new String[] {"com.hikeen.settingbase", "com.tcl.settings"}) {
            android.content.Intent i = pm.getLeanbackLaunchIntentForPackage(p);
            if (i == null) i = pm.getLaunchIntentForPackage(p);
            if (i != null) return i;
        }
        return null;
    }

    /** the cog in the control centre: Sidra's settings unless the person chose Android's or the TV maker's */
    static void openSettings(Context c) {
        String gear = Prefs.get(c, "gear", "");
        android.content.Intent other = gear.equals("android") ? new android.content.Intent(android.provider.Settings.ACTION_SETTINGS)
                : gear.equals("device") ? makerSettings(c) : null;
        if (other != null) {
            // from the first page, not wherever that app was left last time
            try { c.startActivity(other.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)); return; } catch (RuntimeException ignored) { }
        }
        c.startActivity(new android.content.Intent(c, SettingsActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** ask the system to let go of background apps (never this one, never the launcher) and empty our own cache; returns how many were asked */
    static int clean(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        int n = 0;
        for (android.content.pm.ApplicationInfo a : c.getPackageManager().getInstalledApplications(0)) {
            if (a.packageName.equals(c.getPackageName())) continue;
            if ((a.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            try { am.killBackgroundProcesses(a.packageName); n++; } catch (RuntimeException ignored) { }
        }
        AppIcons.drop();
        return n;
    }
}
