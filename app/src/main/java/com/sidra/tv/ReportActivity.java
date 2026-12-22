package com.sidra.tv;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.TextView;

/**
 * «أبلغ عن مشكلة»: a code the phone's camera opens as a filled-in GitHub issue, under the person's own account. The TV sends
 * nothing and holds no token. An issue is public, so it carries only the version, the model, finding names and where Sidra
 * last crashed.
 */
public class ReportActivity extends AddonPage {
    private static final String NEW_ISSUE = "https://github.com/Diagoo1/Sidra-TV/issues/new?body=";
    private static final int ROOM = 230;   // what Qr holds

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        title(t("أبلغ عن مشكلة", "Report a problem"), null);
        space(1f);
        boolean[][] code = Qr.make(address(this));
        if (code != null) add(BridgeActivity.plate(this, code), px(560), px(560), 40);
        TextView how = text(t("صوّر الرمز بكاميرا الموبايل، واكتب المشكلة وأرسلها. تحتاج حساب GitHub، والبلاغ علني.",
                "Point the phone's camera at it, describe the problem and send. You need a GitHub account; reports are public."), 28, 0xFFFFFFFF, Fonts.medium(this));
        add(how, -2, -2, 40);
        space(1f);
        how.setFocusable(true);
        how.requestFocus();
    }

    /** the link, with as much as fits: when it does not, the findings give way before the crash does */
    static String address(Context c) {
        StringBuilder ids = new StringBuilder();
        for (Health.Finding f : Health.check(c)) ids.append(ids.length() == 0 ? "" : ",").append(f.id);
        String head = "\n\n---\nSidra " + BuildConfig.VERSION_NAME + ", " + Build.MODEL + ", Android " + Build.VERSION.RELEASE;
        String found = ids.length() == 0 ? "" : "\nChecks: " + ids;
        String crash = Prefs.get(c, "last_crash", "");
        if (!crash.isEmpty()) crash = "\nCrash: " + crash;
        for (String body : new String[] {head + found + crash, head + crash, head + found, head}) {
            String url = NEW_ISSUE + Uri.encode(body, " ,:").replace(' ', '+');
            if (url.length() <= ROOM) return url;
        }
        return NEW_ISSUE;
    }

    /** keeps where Sidra crashed for the next report; the system still handles the crash */
    static void watchCrashes(Context c) {
        final Context app = c.getApplicationContext();
        final Thread.UncaughtExceptionHandler next = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
            try {
                StackTraceElement[] at = e.getStackTrace();
                String where = "";
                for (StackTraceElement s : at) if (s.getClassName().startsWith("com.sidra.tv")) { where = " " + s.getFileName() + ":" + s.getLineNumber(); break; }
                Prefs.put(app, "last_crash", BuildConfig.VERSION_NAME + " " + e.getClass().getSimpleName() + where);
                Thread.sleep(150);   // let it reach disk before the process goes
            } catch (RuntimeException | InterruptedException ignored) { }
            if (next != null) next.uncaughtException(thread, e);
        });
    }
}
