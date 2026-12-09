package com.sidra.tv;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** What the person chose. Small, read on demand. */
final class Prefs {
    private Prefs() { }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("sidra", Context.MODE_PRIVATE); }

    static List<String> favourites(Context c) {
        List<String> out = new ArrayList<>();
        for (String s : sp(c).getString("fav", "").split(",")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    static void setFavourites(Context c, List<String> pkgs) {
        sp(c).edit().putString("fav", android.text.TextUtils.join(",", pkgs)).apply();
    }
}
