package com.sidra.tv;

import android.content.Context;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The quiz's questions, from assets/quiz.json (a file of the same name in the app's files folder takes its place, so the bank
 * grows without an update). Each carries its source: an ayah, al-Bukhari or Muslim by way of HadeethEnc, or an Arabic Wikipedia
 * article. Those a person has not checked say so on the screen.
 */
final class Quiz {
    private Quiz() { }

    static final class Q {
        String id, text, ref = "", kind = "";
        String[] choices;   // the first is the right one
    }

    static List<Q> religious(Context c, boolean children) { return read(c, "r", children); }

    static List<Q> general(Context c, boolean children) { return read(c, "g", children); }

    /** rows of: level, question, right, three wrong, section, reference, reviewed */
    private static List<Q> read(Context c, String section, boolean children) {
        List<Q> out = new ArrayList<>();
        try {
            java.io.File mine = new java.io.File(c.getExternalFilesDir(null), "quiz.json");
            java.io.InputStream in = mine.exists() ? new java.io.FileInputStream(mine) : c.getAssets().open("quiz.json");
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            try (in) {
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) bytes.write(b, 0, n);
            }
            org.json.JSONArray a = new org.json.JSONArray(bytes.toString("UTF-8"));
            for (int i = 0; i < a.length(); i++) {
                org.json.JSONArray one = a.getJSONArray(i);
                if (!one.getString(0).equals(children ? "c" : "a") || !one.getString(6).equals(section)) continue;
                Q q = new Q();
                q.text = one.getString(1);
                q.id = section + q.text.hashCode();
                q.kind = one.optString(9, section);
                q.choices = new String[] {one.getString(2), one.getString(3), one.getString(4), one.getString(5)};
                q.ref = "المرجع: " + one.getString(7) + (one.getInt(8) == 0 ? "  ·  لم يُراجَع بعد" : "");
                out.add(q);
            }
        } catch (IOException | org.json.JSONException ignored) { }
        return out;
    }

    /** one from each category in turn, so the same shape of question never comes twice in a row */
    static List<Q> mixed(List<Q> shuffled, int count) {
        java.util.Map<String, java.util.ArrayDeque<Q>> by = new java.util.LinkedHashMap<>();
        for (Q q : shuffled) by.computeIfAbsent(q.kind, k -> new java.util.ArrayDeque<>()).add(q);
        List<String> kinds = new ArrayList<>(by.keySet());
        List<Q> out = new ArrayList<>();
        String last = null;
        while (out.size() < count && !by.isEmpty()) {
            Collections.shuffle(kinds);
            if (kinds.size() > 1 && kinds.get(0).equals(last)) Collections.swap(kinds, 0, kinds.size() - 1);
            for (java.util.Iterator<String> i = kinds.iterator(); i.hasNext() && out.size() < count; ) {
                String k = i.next();
                java.util.ArrayDeque<Q> left = by.get(k);
                out.add(left.poll());
                last = k;
                if (left.isEmpty()) { by.remove(k); i.remove(); }
            }
        }
        return out;
    }

    /** questions not yet asked in this section; when they run short, the section starts over */
    static List<Q> draw(Context c, String section, List<Q> bank, int count) {
        android.content.SharedPreferences sp = c.getSharedPreferences("sidra_quiz", Context.MODE_PRIVATE);
        java.util.Set<String> asked = new java.util.HashSet<>(sp.getStringSet("asked_" + section, new java.util.HashSet<>()));
        List<Q> fresh = new ArrayList<>();
        for (Q q : bank) if (!asked.contains(q.id)) fresh.add(q);
        if (fresh.size() < count) {
            for (Q q : bank) asked.remove(q.id);
            fresh = new ArrayList<>(bank);
        }
        Collections.shuffle(fresh);
        List<Q> out = mixed(fresh, count);
        for (Q q : out) asked.add(q.id);
        sp.edit().putStringSet("asked_" + section, asked).apply();
        return out;
    }
}
