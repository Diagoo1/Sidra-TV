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

    static String page(Context c, String what, String at) {
        boolean ar = L.ar(c);
        StringBuilder b = new StringBuilder("<!doctype html><html lang=\"ar\" dir=\"rtl\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>سِدرة</title><style>"
                + "@font-face{font-family:khatt;src:url(/font)}body{margin:0;padding:22px;background:#14151b;color:#fff;font-family:sans-serif;line-height:2;text-align:center}"
                + "h1{font-size:20px;opacity:.7;font-weight:400}.q{font-family:khatt,serif;font-size:26px;line-height:2.3;text-align:justify;text-align-last:center}"
                + ".card{background:#ffffff14;border:1px solid #ffffff22;border-radius:22px;padding:18px;margin:14px 0;font-size:21px}.card small{display:block;opacity:.6;font-size:13px}"
                + "a{color:#fff;text-decoration:none;display:inline-block;background:#ffffff1f;border-radius:30px;padding:8px 26px;margin:14px 6px}</style></head><body>");
        int n = 1;
        try { n = Integer.parseInt(at); } catch (NumberFormatException ignored) { }
        if ("mushaf".equals(what)) {
            n = Math.max(1, Math.min(Mushaf.PAGES, n));
            try {
                Mushaf m = new Mushaf(c);
                b.append("<h1>").append(ar ? "صفحة " : "Page ").append(n).append("</h1><div class=\"q\">");
                for (Mushaf.Row r : m.rows(n)) {
                    if (r.surah > 0) b.append("<h1>سورة ").append(esc(m.names[r.surah])).append("</h1>");
                    if (r.words != null) for (String w : r.words) b.append(esc(w)).append(' ');
                    else if (r.basmala) b.append("<br>بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ<br>");
                }
                b.append("</div>");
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
                b.append("<div class=\"card\" data-n=\"").append(d.count).append("\">").append(esc(d.text))
                        .append("<small>").append(esc(d.source)).append("</small><small class=\"left\">×").append(d.count).append("</small></div>");
            }
            // a tap counts one off
            b.append("<script>document.querySelectorAll('.card').forEach(function(c){c.onclick=function(){var n=+c.dataset.n-1;if(n<0)return;c.dataset.n=n;c.querySelector('.left').textContent=n?'×'+n:'✓';if(!n)c.style.opacity=.4}})</script>");
        }
        return b.append("</body></html>").toString();
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }
}
