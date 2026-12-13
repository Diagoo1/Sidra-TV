package com.sidra.tv;

import android.content.Context;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The quiz's questions. Religious ones are facts of the Mushaf itself, read from the Mushaf inside the app (names, order, number of
 * ayat, juz), so none is from memory. General ones are assets/quiz.json (a file of the same name in the app's files folder takes its
 * place, so the bank grows without an update) plus sums, made as needed.
 */
final class Quiz {
    private Quiz() { }

    static final class Q {
        String id, text, ref = "";
        String[] choices;   // the first is the right one
    }

    static List<Q> religious(Context c, boolean children) {
        List<Q> out = new ArrayList<>();
        Mushaf m;
        try { m = new Mushaf(c); } catch (IOException | RuntimeException e) { return out; }
        Random r = new Random();
        String[] names = m.arabicNames();
        for (int s = children ? 78 : 1; s <= 114; s++) {
            String ref = "المرجع: المصحف، سورة " + names[s];
            int ayat = m.surahAyat[s];
            out.add(number(r, "ayat" + s, "كم عدد آيات سورة " + names[s] + "؟", ayat, ref));
            out.add(number(r, "order" + s, "ما ترتيب سورة " + names[s] + " في المصحف؟", s, ref));
            int juz = 1;
            while (juz < 30 && m.juzKey[juz] <= s * 1000 + 1) juz++;
            out.add(number(r, "juz" + s, "في أي جزء تبدأ سورة " + names[s] + "؟", juz, ref));
            if (s < 114) out.add(surah(r, "next" + s, "ما السورة التي بعد سورة " + names[s] + "؟", names, s + 1, s, ref));
        }
        return out;
    }

    static List<Q> general(Context c, boolean children) {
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
                if (!one.getString(0).equals(children ? "c" : "a")) continue;
                Q q = new Q();
                q.text = one.getString(1);
                q.id = "g" + q.text.hashCode();
                q.choices = new String[] {one.getString(2), one.getString(3), one.getString(4), one.getString(5)};
                out.add(q);
            }
        } catch (IOException | org.json.JSONException ignored) { }
        Random r = new Random();
        // sums: the answer is worked out here, so it cannot be wrong
        for (int i = 0; i < 300; i++) {
            Random seeded = new Random(i * 7919L + (children ? 1 : 2));
            int x = 2 + seeded.nextInt(children ? 11 : 80), y = 2 + seeded.nextInt(children ? 11 : 18);
            int kind = seeded.nextInt(3);
            if (kind == 1 && y > x) { int k = x; x = y; y = k; }
            boolean times = kind == 2;
            int right = kind == 0 ? x + y : kind == 1 ? x - y : x * y;
            out.add(number(r, "sum" + (children ? "c" : "a") + i, "كم يساوي " + x + (times ? " × " : kind == 1 ? " − " : " + ") + y + "؟", right, ""));
        }
        return out;
    }

    private static Q number(Random r, String id, String text, int right, String ref) {
        Q q = new Q();
        q.id = id;
        q.text = text;
        q.ref = ref;
        List<Integer> others = new ArrayList<>();
        int spread = Math.max(4, right / 8);
        while (others.size() < 3) {
            int n = right - spread + r.nextInt(spread * 2 + 1);
            if (n >= 0 && n != right && !others.contains(n)) others.add(n);
        }
        q.choices = new String[] {String.valueOf(right), String.valueOf(others.get(0)), String.valueOf(others.get(1)), String.valueOf(others.get(2))};
        return q;
    }

    private static Q surah(Random r, String id, String text, String[] names, int right, int asked, String ref) {
        Q q = new Q();
        q.id = id;
        q.text = text;
        q.ref = ref;
        List<Integer> pool = new ArrayList<>();
        for (int s = Math.max(1, right - 8); s <= Math.min(114, right + 8); s++) if (s != right && s != asked) pool.add(s);
        Collections.shuffle(pool, r);
        q.choices = new String[] {names[right], names[pool.get(0)], names[pool.get(1)], names[pool.get(2)]};
        return q;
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
        List<Q> out = fresh.subList(0, Math.min(count, fresh.size()));
        for (Q q : out) asked.add(q.id);
        sp.edit().putStringSet("asked_" + section, asked).apply();
        return out;
    }
}
