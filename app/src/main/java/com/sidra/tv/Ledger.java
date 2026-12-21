package com.sidra.tv;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The record of the packages Sidra turned off on this television, so that they can be turned back on. It belongs to the
 * television, not to a profile, never travels in a backup, and a copy is left with the system so that it survives an uninstall.
 */
final class Ledger {
    private Ledger() { }

    static final String KEY = "setup_disabled";
    private static final String COPY = "sidra_setup_disabled";   // a global setting: only the shell writes it

    private static SharedPreferences device(Context c) { return c.getSharedPreferences("sidra_device", Context.MODE_PRIVATE); }

    static Set<String> read(Context c) {
        Set<String> all = parse(device(c).getString(KEY, ""));
        // it used to be kept inside whichever profile was on: every one of them is gathered, once
        for (int i = 0; i < Prefs.profiles(c).size(); i++) {
            SharedPreferences p = c.getSharedPreferences(i == 0 ? "sidra" : "sidra_p" + i, Context.MODE_PRIVATE);
            if (!p.contains(KEY)) continue;
            all.addAll(parse(p.getString(KEY, "")));
            if (write(c, all)) p.edit().remove(KEY).commit();
        }
        return all;
    }

    static boolean write(Context c, Set<String> packages) { return device(c).edit().putString(KEY, String.join(",", packages)).commit(); }

    /** this record together with the copy kept by the system, which may know of an earlier installation */
    static Set<String> withCopy(Context c, AdbSelf a) throws IOException {
        Set<String> all = read(c);
        all.addAll(parse(a.shell("settings get global " + COPY).trim()));
        return all;
    }

    static void copy(AdbSelf a, Set<String> packages) throws IOException {
        a.shell(packages.isEmpty() ? "settings delete global " + COPY : "settings put global " + COPY + " " + String.join(",", packages));
    }

    /** package names only: what is read here is later handed to the shell */
    private static Set<String> parse(String raw) {
        Set<String> out = new LinkedHashSet<>();
        for (String s : raw.split(",")) if (s.trim().matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) out.add(s.trim());
        return out;
    }
}
