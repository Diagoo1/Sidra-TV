package com.sidra.tv;

import android.content.Context;

import java.io.IOException;
import java.util.Calendar;

/**
 * «كمّل على الموبايل»: the reading that is on the TV, as a plain page the phone opens on the home network. Read only; it shows the
 * Mushaf's page or the adhkar and nothing of the household's.
 */
final class Bridge {
    private Bridge() { }

    static String page(Context c, String what, String at) { return page(c, what, at, null); }

    /** @param ayah an exact place in the Quran, surah*1000+ayah, which the page then marks; null for none */
    static String page(Context c, String what, String at, String ayah) {
        boolean ar = L.ar(c);
        StringBuilder b = new StringBuilder("<!doctype html><html lang=\"ar\" dir=\"rtl\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>سِدرة</title><style>"
                + "@font-face{font-family:khatt;src:url(/font)}@font-face{font-family:hafs;src:url(/font-hafs)}.card.h{font-family:hafs,serif;font-size:25px;line-height:2.2}body{margin:0;padding:22px;background:#14151b;color:#fff;font-family:sans-serif;line-height:2;text-align:center}"
                + "h1{font-size:20px;opacity:.7;font-weight:400}.q{font-family:khatt,serif;font-size:26px;line-height:2.3;text-align:justify;text-align-last:center}"
                + ".card{background:#ffffff14;border:1px solid #ffffff22;border-radius:22px;padding:18px;margin:14px 0;font-size:21px}.card small{display:block;opacity:.6;font-size:13px}"
                + "mark{background:#ffffff33;color:#fff;border-radius:8px;padding:0 4px}a{color:#fff;text-decoration:none;display:inline-block;background:#ffffff1f;border-radius:30px;padding:8px 26px;margin:14px 6px}</style></head><body>");
        int n = 1;
        try { n = Integer.parseInt(at); } catch (NumberFormatException ignored) { }
        int key = 0;
        try { key = ayah == null ? 0 : Integer.parseInt(ayah); } catch (NumberFormatException ignored) { }
        if ("tafsir".equals(what)) return tafsir(c, b, key);
        if ("hadith".equals(what)) return hadith(c, b, n);
        if ("mushaf".equals(what)) {
            if (key / 1000 >= 1 && key / 1000 <= 114) { try { n = new Mushaf(c).pageOf(key); } catch (IOException | RuntimeException ignored) { } }
            n = Math.max(1, Math.min(Mushaf.PAGES, n));
            try {
                Mushaf m = new Mushaf(c);
                b.append("<h1>").append(ar ? "صفحة " : "Page ").append(n).append("</h1><div class=\"q\">");
                for (Mushaf.Row r : m.rows(n)) {
                    if (r.surah > 0) b.append("<h1>سورة ").append(esc(m.names[r.surah])).append("</h1>");
                    if (r.words != null) for (int i = 0; i < r.words.length; i++) {
                        boolean on = key != 0 && r.keys != null && i < r.keys.length && r.keys[i] == key;
                        b.append(on ? "<mark>" : "").append(esc(r.words[i])).append(on ? "</mark> " : " ");
                    }
                    else if (r.basmala) b.append("<br>بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ<br>");
                }
                b.append("</div>");
                if (key != 0) b.append("<a href=\"/r?k=tafsir&a=").append(key).append("\">").append(ar ? "تفسير الآية" : "Tafsir of the ayah").append("</a>");
                if (n > 1) b.append("<a href=\"/r?k=mushaf&p=").append(n - 1).append("\">").append(ar ? "السابقة" : "Previous").append("</a>");
                if (n < Mushaf.PAGES) b.append("<a href=\"/r?k=mushaf&p=").append(n + 1).append("\">").append(ar ? "التالية" : "Next").append("</a>");
            } catch (IOException | RuntimeException e) {
                b.append("<h1>").append(ar ? "المصحف غير متاح" : "The Mushaf is not available").append("</h1>");
            }
        } else {
            boolean morning = at == null || at.isEmpty() ? Dates.morning(Calendar.getInstance()) : n == 0;
            String when = morning ? "morning" : "evening";
            b.append("<h1>").append(morning ? (ar ? "أذكار الصباح" : "Morning adhkar") : (ar ? "أذكار المساء" : "Evening adhkar")).append("</h1>");
            for (Content.Dhikr d : Content.adhkar(c)) {
                if (!d.when.equals(when) && !d.when.equals("both")) continue;
                // from the Quran: the Hafs font draws each ayah's digits inside their ornament
                b.append(d.quran ? "<div class=\"card h\" data-n=\"" : "<div class=\"card\" data-n=\"").append(d.count).append("\">").append(esc(d.text))
                        .append("<small>").append(esc(d.source)).append("</small><small class=\"left\">×").append(d.count).append("</small></div>");
            }
            // a tap counts one off
            b.append("<script>document.querySelectorAll('.card').forEach(function(c){c.onclick=function(){var n=+c.dataset.n-1;if(n<0)return;c.dataset.n=n;c.querySelector('.left').textContent=n?'×'+n:'✓';if(!n)c.style.opacity=.4}})</script>");
        }
        return b.append("</body></html>").toString();
    }

    /** the tafsir of one ayah, with the book and the publisher it is taken from; what the book says and nothing added */
    private static String tafsir(Context c, StringBuilder b, int key) {
        boolean ar = L.ar(c);
        int s = key / 1000, a = key % 1000;
        if (s < 1 || s > 114) return b.append("<h1>").append(ar ? "الآية غير محددة" : "No ayah chosen").append("</h1></body></html>").toString();
        try {
            Mushaf m = new Mushaf(c);
            b.append("<h1>").append(ar ? "سورة " : "Surah ").append(esc(m.names[s])).append(ar ? " · آية " : " · ").append(a).append("</h1>");
            for (int i = 0; i < 2; i++) {   // the two tafsir books, not the word meanings
                Tafsir.Sura t = Tafsir.load(c, i, s);
                if (t == null || t.ayat == null || a >= t.ayat.length || t.ayat[a] == null) continue;
                b.append("<div class=\"card\">").append(esc(t.ayat[a])).append("<small>").append(esc(Tafsir.NAMES[i])).append(" · ").append(esc(Tafsir.PUBLISHERS[i])).append("</small></div>");
            }
            b.append("<a href=\"/r?k=mushaf&a=").append(key).append("\">").append(ar ? "رجوع للآية" : "Back to the ayah").append("</a>");
        } catch (IOException | RuntimeException e) {
            b.append("<h1>").append(ar ? "التفسير غير متاح الآن" : "The tafsir is not available now").append("</h1>");
        }
        return b.append("</body></html>").toString();
    }

    /** the hadith on the TV (the same day's, the same one in the row), with the source and the grade as the book gives them */
    private static String hadith(Context c, StringBuilder b, int further) {
        boolean ar = L.ar(c);
        try {
            Hadith.One h = Hadith.load(c, Modes.today(c).toEpochDay(), Math.max(0, further));
            b.append("<h1>").append(ar ? "حديث" : "Hadith").append("</h1><div class=\"card\">").append(esc(h.text)).append("<small>").append(esc(h.attribution)).append("</small>");
            if (!h.grade.isEmpty()) b.append("<small>").append(esc(h.grade)).append("</small>");
            b.append("</div>");
            if (!h.explanation.isEmpty()) b.append("<div class=\"card\">").append(esc(h.explanation)).append("<small>").append(ar ? "الشرح من مصدر الحديث" : "Explanation from the hadith's source").append("</small></div>");
        } catch (IOException | RuntimeException e) {
            b.append("<h1>").append(ar ? "الأحاديث غير متاحة الآن" : "The hadith are not available now").append("</h1>");
        }
        return b.append("</body></html>").toString();
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }
}
