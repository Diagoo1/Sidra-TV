package com.sidra.tv;

import android.content.Context;

import org.json.JSONObject;

/** The app stores' build: it never downloads or installs anything, it only says that a newer version is out. */
final class Installer {
    static final boolean BUILT_IN = false;

    private Installer() { }

    static boolean allowed(Context c) { return true; }   // nothing to allow

    static void start(Context c, boolean ar, String tag, JSONObject rel, Updater.Listener l) {
        Updater.post(l, "found", (ar ? "متاح " : "Available: ") + tag.replace("v", ""));
    }

    static String sentState() { return "store"; }
    static String refuse(Context c, long size) { return "store"; }
    static String take(Context c, java.io.InputStream in, long size) { return "store"; }

    static String where(boolean ar) { return ar ? "حدّث سِدرة من المتجر الذي نزّلتها منه" : "Update Sidra from the store you got it from"; }
}
