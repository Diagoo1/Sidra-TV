package com.sidra.tv;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * The order of the control centre's rows and which are put away. Whole rows move, so no arrangement can overlap or leave a tile out of
 * reach; the row holding the cog cannot be hidden, so the settings are always one press away.
 */
final class PanelLayout {
    private PanelLayout() { }

    static final String[][] ROWS = {
        {"المصحف والواي فاي وعدم الإزعاج", "Mushaf, Wi-Fi, Do Not Disturb"},
        {"الصوت والنوم الهادئ", "Audio and calm sleep"},
        {"نوم وتنظيف والإعدادات والمصادر", "Power, clean, settings, sources"},
        {"مستوى الصوت", "Volume"},
        {"السطوع", "Brightness"},
        {"شاشة التوقف والمشاهد", "Screensaver and scenes"},
        {"البحث والهاتف", "Search and phone"},
    };
    static final int COG = 2;

    /** every row's number once, in the chosen order */
    static List<Integer> order(Context c) {
        List<Integer> out = new ArrayList<>();
        for (String s : Prefs.get(c, "cc_order", "").split(",")) {
            try { int i = Integer.parseInt(s); if (i >= 0 && i < ROWS.length && !out.contains(i)) out.add(i); } catch (NumberFormatException ignored) { }
        }
        for (int i = 0; i < ROWS.length; i++) if (!out.contains(i)) out.add(i);
        return out;
    }

    static boolean hidden(Context c, int row) { return row != COG && ("," + Prefs.get(c, "cc_hidden", "") + ",").contains("," + row + ","); }

    static void toggle(Context c, int row) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ROWS.length; i++) if (i != row && hidden(c, i) || i == row && !hidden(c, i)) b.append(i).append(',');
        Prefs.put(c, "cc_hidden", b.toString());
        Prefs.bump(c);
    }

    static void move(Context c, int row, int by) {
        List<Integer> o = order(c);
        int from = o.indexOf(row), to = Math.max(0, Math.min(o.size() - 1, from + by));
        o.remove(from);
        o.add(to, row);
        StringBuilder b = new StringBuilder();
        for (int i : o) b.append(i).append(',');
        Prefs.put(c, "cc_order", b.toString());
        Prefs.bump(c);
    }

    static void restore(Context c) {
        Prefs.put(c, "cc_order", "");
        Prefs.put(c, "cc_hidden", "");
        Prefs.bump(c);
    }
}
