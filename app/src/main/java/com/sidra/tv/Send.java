package com.sidra.tv;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Something sent from a paired phone: a web link, or words to look for. Nothing opens by itself; the television shows it and asks.
 * Only http and https leave this class, so a message can never name another kind of address.
 */
final class Send {
    private Send() { }

    private static final Pattern LINK = Pattern.compile("(?i)\\b(?:https?://|www\\.)\\S+");
    private static final Pattern SCHEME = Pattern.compile("(?i)^[a-z][a-z0-9+.-]*:\\S*$");

    static boolean on(Context c) { return Prefs.get(c, "send", "0").equals("1"); }

    /** the address to offer for what was typed or pasted, or null where it must not be opened */
    static String target(String typed) {
        if (typed == null) return null;
        String s = typed.replaceAll("\\p{Cntrl}", " ").trim();
        if (s.isEmpty() || s.length() > 1000) return null;
        Matcher m = LINK.matcher(s);
        if (m.find()) {
            String link = m.group();
            if (link.regionMatches(true, 0, "www.", 0, 4)) link = "https://" + link;
            Uri u = Uri.parse(link).normalizeScheme();
            if (u.getHost() == null || u.getHost().isEmpty() || u.getUserInfo() != null) return null;
            return u.toString();
        }
        if (SCHEME.matcher(s).matches()) return null;
        return "https://www.youtube.com/results?search_query=" + Uri.encode(s);
    }

    /** puts the question on the screen; false where Android would not let it appear over another app */
    static boolean ask(Context c, String address, String typed) {
        Context from = SidraApp.top();
        if (from == null && !android.provider.Settings.canDrawOverlays(c)) return false;
        Intent i = new Intent(c, SendActivity.class).putExtra("address", address).putExtra("typed", typed)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try { (from != null ? from : c).startActivity(i); } catch (RuntimeException e) { return false; }
        return true;
    }
}
