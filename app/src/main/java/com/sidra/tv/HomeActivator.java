package com.sidra.tv;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.text.TextUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Unified, safe default-launcher activation, Home-key verification, and automatic rollback.
 *
 * Flow:
 * 1. Detect Sidra HOME capability and all competing launchers/setup-wizards.
 * 2. Snapshot previous default Home component so rollback always restores cleanly.
 * 3. Claim HOME role & activity for Sidra.
 * 4. Test real Home routing (resolve + KEYCODE_HOME foreground check).
 * 5. Only if Home still opens another launcher, safely disable competing launchers
 *    (protecting Android/Settings/Fallback/CVTE/Wi-Fi-owning setup wizards).
 * 6. Re-test KEYCODE_HOME. If it fails for any reason, automatically re-enable every
 *    package disabled in this run and restore the previous Home default.
 */
final class HomeActivator {
    private HomeActivator() { }

    static final String PKG = "com.sidra.tv";
    static final String MAIN_ACT = "com.sidra.tv/.MainActivity";
    static final String LEDGER = "setup_disabled";
    static final String PREF_VERIFIED = "home_verified_ok";
    static final String PREF_LAST_STATUS = "home_last_status";
    static final String PREF_LAST_DETAIL = "home_last_detail";
    static final String PREF_COMPETING = "home_competing_pkgs";

    private static final String HOME_QUERY = " -a android.intent.action.MAIN -c android.intent.category.HOME";
    /** Home components that must NEVER be disabled. */
    private static final Pattern KEEP_HOME = Pattern.compile(
        "^(android|com\\.sidra\\..*|com\\.cvte\\..*|.*settings.*|.*fallback.*|com\\.android\\.systemui|.*packageinstaller.*|.*permissioncontroller.*)$",
        Pattern.CASE_INSENSITIVE
    );
    /** Setup wizards that also claim HOME (and may own the active Wi-Fi profile). */
    private static final Pattern WIZARD = Pattern.compile(".*(setup|wraith|provision).*", Pattern.CASE_INSENSITIVE);
    private static final String COMPONENT_LINE = Pattern.compile("([A-Za-z0-9_.-]+/[A-Za-z0-9_.$]+)").pattern();
    private static final Pattern COMP_PATTERN = Pattern.compile(COMPONENT_LINE);
    private static volatile long testingHomeUntilMs;
    private static volatile boolean homeKeyHit;

    /** Called by MainActivity when a real CATEGORY_HOME intent arrives; returns true if it fulfilled an active probe. */
    static boolean recordHomeHit(Context c, Intent i) {
        if (i == null || !i.hasCategory(Intent.CATEGORY_HOME)) return false;
        if (android.os.SystemClock.elapsedRealtime() >= testingHomeUntilMs) return false;
        homeKeyHit = true;
        testingHomeUntilMs = 0L;
        try {
            c.startActivity(new Intent(c, SetupActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch (RuntimeException ignored) { }
        return true;
    }

    static final int OK = 0;
    static final int REFUSED = -1;
    static final int WIFI_AT_RISK = -2;
    static final int SIDRA_MISSING = -3;
    static final int DISABLE_REFUSED = -4;
    static final int HOME_INTERCEPTED = -5;

    static final class Result {
        final int code;
        final List<String> disabled;
        final List<String> refused;
        final String wifiBlocker;
        final String actualHome;
        final String prevHome;
        final String errorDetail;
        final boolean verifiedByKey;

        Result(int code, List<String> disabled, List<String> refused, String wifiBlocker,
               String actualHome, String prevHome, String errorDetail, boolean verifiedByKey) {
            this.code = code;
            this.disabled = disabled;
            this.refused = refused;
            this.wifiBlocker = wifiBlocker;
            this.actualHome = actualHome;
            this.prevHome = prevHome;
            this.errorDetail = errorDetail;
            this.verifiedByKey = verifiedByKey;
        }

        boolean success() { return code == OK; }

        String message(boolean ar) {
            switch (code) {
                case OK:
                    if (disabled.isEmpty()) {
                        return ar
                            ? (verifiedByKey ? "تم التفعيل والتحقق: زر الهوم يفتح سِدرة مباشرة." : "سِدرة هي الشاشة الرئيسية الافتراضية.")
                            : (verifiedByKey ? "Activated & verified: Home opens Sidra directly." : "Sidra is the default home screen.");
                    }
                    return ar
                        ? ("تم التفعيل والتحقق: زر الهوم يفتح سِدرة، وعُطّل اللانشر المنافس (" + TextUtils.join("، ", disabled) + ").")
                        : ("Activated & verified: Home opens Sidra. Disabled competing launcher(s): " + TextUtils.join(", ", disabled) + ".");
                case WIFI_AT_RISK:
                    return ar
                        ? ("لم نغيّر الواجهة لحماية شبكة الواي فاي: معالج الإعداد (" + wifiBlocker + ") هو مالك الشبكة الحالية. انسَ الشبكة واتصل بها من جديد من إعدادات التلفزيون ثم أعد المحاولة.")
                        : ("Home left unchanged to protect your Wi-Fi: setup wizard (" + wifiBlocker + ") owns the saved network. Forget and reconnect Wi-Fi in TV Settings, then retry.");
                case SIDRA_MISSING:
                    return ar
                        ? "لم يتم العثور على سِدرة كواجهة رئيسية صالحة على التلفزيون، فتم الإلغاء دون تعطيل أي تطبيق."
                        : "Sidra is not registered as a valid HOME activity on this TV; aborted without disabling anything.";
                case DISABLE_REFUSED:
                    return ar
                        ? ("رفض التلفزيون تعطيل اللانشر الأصلي وتم استرجاع الحالة السابقة. السبب: " + shortReason())
                        : ("The TV refused to disable the stock launcher; previous state restored. Reason: " + shortReason());
                case HOME_INTERCEPTED:
                    return ar
                        ? ("رغم تعيين سِدرة افتراضيًا، زر الهوم ما زال يفتح (" + safePkg(actualHome, ar) + "). تم استرجاع اللانشر القديم تلقائيًا."
                            + (errorDetail.isEmpty() ? "" : "\nالسبب: " + errorDetail))
                        : ("Even after setting Sidra as default, Home still opened (" + safePkg(actualHome, ar) + "). Previous launcher restored."
                            + (errorDetail.isEmpty() ? "" : "\nReason: " + errorDetail));
                default:
                    return ar
                        ? ("لم يقبل التلفزيون تغيير الشاشة الرئيسية وتم استرجاع اللانشر القديم تلقائيًا."
                            + (errorDetail.isEmpty() ? "" : " السبب: " + errorDetail))
                        : ("The TV refused to switch the Home launcher; previous launcher restored."
                            + (errorDetail.isEmpty() ? "" : " Reason: " + errorDetail));
            }
        }

        private String shortReason() {
            if (!errorDetail.isEmpty()) return errorDetail;
            if (!refused.isEmpty()) return TextUtils.join(" | ", refused);
            return actualHome;
        }

        private static String safePkg(String s, boolean ar) {
            return (s == null || s.isEmpty()) ? (ar ? "لانشر غير معروف" : "unknown launcher") : s;
        }
    }

    /** Non-ADB check for Health/Settings: competing HOME launcher packages currently enabled on this TV. */
    static List<String> competingEnabledLaunchers(Context c) {
        Set<String> out = new LinkedHashSet<>();
        try {
            PackageManager pm = c.getPackageManager();
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> list = pm.queryIntentActivities(home, 0);
            if (list != null) {
                for (ResolveInfo ri : list) {
                    if (ri.activityInfo == null || !ri.activityInfo.enabled) continue;
                    String p = ri.activityInfo.packageName;
                    if (p == null || KEEP_HOME.matcher(p).matches() || WIZARD.matcher(p).matches()) continue;
                    out.add(p);
                }
            }
        } catch (RuntimeException ignored) { }
        return new ArrayList<>(out);
    }

    static boolean resolveIsSidra(Context c) {
        try {
            ResolveInfo home = c.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY
            );
            return home != null && home.activityInfo != null && PKG.equals(home.activityInfo.packageName);
        } catch (RuntimeException e) {
            return false;
        }
    }

    static void saveResult(Context c, Result r) {
        Prefs.put(c, PREF_VERIFIED, r.success() ? "1" : "0");
        Prefs.put(c, PREF_LAST_STATUS, String.valueOf(r.code));
        Prefs.put(c, PREF_LAST_DETAIL, r.errorDetail == null ? "" : r.errorDetail);
        if (r.success()) {
            Prefs.put(c, PREF_COMPETING, TextUtils.join(",", r.disabled));
            if (!r.disabled.isEmpty()) {
                String ledger = Prefs.get(c, LEDGER, "");
                Set<String> merged = new LinkedHashSet<>();
                for (String s : ledger.split(",")) if (!s.trim().isEmpty()) merged.add(s.trim());
                merged.addAll(r.disabled);
                Prefs.put(c, LEDGER, TextUtils.join(",", merged));
            }
            Brain.note(c, "fix", "home_ok", "off=" + r.disabled.size());
        } else {
            Brain.note(c, "fix", "home_fail", "code=" + r.code + " actual=" + r.actualHome);
        }
    }

    /** Full unified activation + real Home key verification + automatic rollback on failure. */
    static Result activateAndVerify(Context c, AdbSelf a) throws IOException {
        List<String> launchers = new ArrayList<>();
        List<String> wizards = new ArrayList<>();
        List<String> disabledNow = new ArrayList<>();
        List<String> refused = new ArrayList<>();
        StringBuilder reasons = new StringBuilder();

        // 1. Query all HOME candidates and confirm Sidra itself is registered.
        String queryOut = a.shell("cmd package query-activities --brief" + HOME_QUERY);
        boolean sidraCapable = queryOut.contains(PKG + "/");
        if (!sidraCapable) {
            Result r = new Result(SIDRA_MISSING, disabledNow, refused, "", "", "",
                "query-activities missing " + PKG, false);
            saveResult(c, r);
            return r;
        }

        // Snapshot previous default HOME component before modifying anything.
        String prevHome = resolveHomeComponent(a);

        for (String raw : queryOut.split("\n")) {
            String comp = extractComponent(raw);
            if (comp.isEmpty()) continue;
            String p = comp.substring(0, comp.indexOf('/'));
            if (KEEP_HOME.matcher(p).matches()) continue;
            if (WIZARD.matcher(p).matches()) {
                if (!wizards.contains(p)) wizards.add(p);
            } else {
                if (!launchers.contains(p)) launchers.add(p);
            }
        }

        // Known Google TV safety rule: disabling launcherx breaks remote app keys when global service exists.
        if (a.shell("pm path com.smartdevice.global.service").contains("package:")) {
            launchers.remove("com.google.android.apps.tv.launcherx");
        }

        // 2. Claim HOME role & activity first, and check if Home already works without disabling anything.
        String claimErr = claimHome(a);
        boolean resolved = homeResolvesToSidra(a);
        String wakeOut = a.shell("dumpsys power | grep -E 'mWakefulness='");
        boolean screenAwake = wakeOut.isEmpty() || wakeOut.contains("Awake");

        if (resolved) {
            String opened = screenAwake ? testHomeKey(a) : MAIN_ACT;
            if (opened.contains(PKG + "/")) {
                Result r = new Result(OK, disabledNow, refused, "", opened, prevHome, "", screenAwake);
                saveResult(c, r);
                return r;
            }
            if (!opened.isEmpty()) {
                appendReason(reasons, "before_disable_opened=" + opened);
                String openedPkg = pkgOf(opened);
                if (!openedPkg.isEmpty() && !KEEP_HOME.matcher(openedPkg).matches()
                        && !WIZARD.matcher(openedPkg).matches() && !launchers.contains(openedPkg)) {
                    launchers.add(0, openedPkg);
                }
            }
        }

        // 3. Safely disable competing launchers (never touching system/settings/fallback/Sidra).
        for (String p : launchers) {
            String out = a.shell("pm disable-user --user 0 " + p).trim();
            if (out.contains("disabled")) {
                disabledNow.add(p);
            } else {
                String clean = compactError(out);
                refused.add(p + (clean.isEmpty() ? "" : ": " + clean));
                appendReason(reasons, p + "=>" + (clean.isEmpty() ? "refused" : clean));
            }
        }
        String claimErr2 = claimHome(a);
        if (!claimErr2.isEmpty()) appendReason(reasons, claimErr2);
        else if (!claimErr.isEmpty() && disabledNow.isEmpty()) appendReason(reasons, claimErr);

        // 4. If still not resolving to Sidra, check setup wizards with Wi-Fi ownership protection.
        boolean wifiRisk = false;
        String wifiBlocker = "";
        if (!homeResolvesToSidra(a)) {
            for (String p : wizards) {
                if (!safeForWifi(a, p)) {
                    wifiRisk = true;
                    wifiBlocker = p;
                } else {
                    String out = a.shell("pm disable-user --user 0 " + p).trim();
                    if (out.contains("disabled")) disabledNow.add(p);
                    else {
                        String clean = compactError(out);
                        refused.add(p + (clean.isEmpty() ? "" : ": " + clean));
                        appendReason(reasons, p + "=>" + (clean.isEmpty() ? "refused" : clean));
                    }
                }
            }
            claimHome(a);
        }

        // 5. Final verification: BOTH resolve-activity AND real Home key press!
        boolean finalResolved = homeResolvesToSidra(a);
        String actualOpened = "";
        boolean keyOk = false;
        if (finalResolved) {
            actualOpened = screenAwake ? testHomeKey(a) : MAIN_ACT;
            keyOk = actualOpened.contains(PKG + "/");
        } else {
            actualOpened = resolveHomeComponent(a);
        }

        if (finalResolved && keyOk) {
            Result r = new Result(OK, disabledNow, refused, "", actualOpened, prevHome, "", screenAwake);
            saveResult(c, r);
            return r;
        }

        // 6. Auto-rollback: restore everything we disabled and restore previous default home.
        rollback(a, disabledNow, prevHome);

        int code;
        if (wifiRisk && !finalResolved) code = WIFI_AT_RISK;
        else if (finalResolved && !keyOk) code = HOME_INTERCEPTED;
        else if (!refused.isEmpty() && disabledNow.isEmpty()) code = DISABLE_REFUSED;
        else code = REFUSED;

        Result fail = new Result(code, disabledNow, refused, wifiBlocker, actualOpened, prevHome,
            reasons.toString(), screenAwake);
        saveResult(c, fail);
        return fail;
    }

    private static void rollback(AdbSelf a, List<String> disabledNow, String prevHome) {
        for (String p : disabledNow) {
            try { a.shell("pm enable --user 0 " + p); } catch (IOException ignored) { }
        }
        String prevPkg = pkgOf(prevHome);
        if (!prevPkg.isEmpty() && !prevPkg.equals(PKG) && !KEEP_HOME.matcher(prevPkg).matches()
                && !prevHome.contains("ResolverActivity")) {
            try {
                a.shell("cmd role add-role-holder --user 0 android.app.role.HOME " + prevPkg);
                a.shell("cmd package set-home-activity " + prevHome);
            } catch (IOException ignored) { }
        }
    }

    private static String claimHome(AdbSelf a) throws IOException {
        String r1 = a.shell("cmd role add-role-holder --user 0 android.app.role.HOME " + PKG).trim();
        String r2 = a.shell("cmd package set-home-activity " + MAIN_ACT).trim();
        StringBuilder sb = new StringBuilder();
        if (r1.contains("Error") || r1.contains("Exception") || r1.contains("denied")) {
            sb.append("role:").append(compactError(r1));
        }
        if (r2.contains("Error") || r2.contains("Exception") || r2.contains("denied")) {
            if (sb.length() > 0) sb.append(" ");
            sb.append("set-home:").append(compactError(r2));
        }
        return sb.toString();
    }

    private static boolean homeResolvesToSidra(AdbSelf a) throws IOException {
        return resolveHomeComponent(a).contains(PKG + "/");
    }

    private static String resolveHomeComponent(AdbSelf a) throws IOException {
        String out = a.shell("cmd package resolve-activity --brief" + HOME_QUERY);
        String found = "";
        for (String line : out.split("\n")) {
            String comp = extractComponent(line);
            if (!comp.isEmpty()) found = comp;
        }
        return found;
    }

    /** Sends a real KEYCODE_HOME and confirms what actually opened (fast in-app callback + dumpsys fallback). */
    private static String testHomeKey(AdbSelf a) throws IOException {
        homeKeyHit = false;
        testingHomeUntilMs = android.os.SystemClock.elapsedRealtime() + 6000L;
        try {
            a.shell("input keyevent KEYCODE_HOME");
            String lastSeen = "";
            for (int i = 0; i < 12; i++) {
                if (homeKeyHit) return MAIN_ACT;
                try { Thread.sleep(250L); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
                if (homeKeyHit) return MAIN_ACT;
                // Only run dumpsys occasionally to keep 1GB RAM TVs responsive
                if (i == 2 || i == 5 || i == 8 || i == 11) {
                    String act = topComponent(a);
                    if (!act.isEmpty()) lastSeen = act;
                    if (act.contains(PKG + "/.MainActivity") || act.contains(PKG + "/" + PKG + ".MainActivity")) {
                        return act;
                    }
                    if (!act.isEmpty() && !act.contains(PKG + "/")) {
                        return act;
                    }
                }
            }
            return homeKeyHit ? MAIN_ACT : lastSeen;
        } finally {
            testingHomeUntilMs = 0L;
        }
    }

    private static String topComponent(AdbSelf a) throws IOException {
        String out = a.shell("dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity|ResumedActivity|mFocusedActivity'");
        for (String line : out.split("\n")) {
            String c = extractComponent(line);
            if (!c.isEmpty()) return c;
        }
        String win = a.shell("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'");
        for (String line : win.split("\n")) {
            String c = extractComponent(line);
            if (!c.isEmpty()) return c;
        }
        return "";
    }

    private static boolean safeForWifi(AdbSelf a, String pkg) throws IOException {
        try {
            String dump = a.shell("dumpsys wifi | grep -E 'mWifiInfo|ID: [0-9]+ SSID|cname='");
            if (!dump.contains("cname=" + pkg)) return true;
            Matcher now = Pattern.compile("mWifiInfo.*Net ID: (-?\\d+)").matcher(dump);
            if (!now.find() || "-1".equals(now.group(1))) {
                return a.shell("ip route").contains("dev eth");
            }
            Matcher saved = Pattern.compile("\\bID: " + now.group(1) + " SSID[\\s\\S]*?cname=(\\S+)").matcher(dump);
            return saved.find() && !saved.group(1).equals(pkg);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String extractComponent(String line) {
        if (line == null) return "";
        String s = line.trim();
        if (s.isEmpty() || s.startsWith("priority=") || s.startsWith("name=")) {
            Matcher m = COMP_PATTERN.matcher(s);
            return m.find() ? m.group(1) : "";
        }
        Matcher m = COMP_PATTERN.matcher(s);
        while (m.find()) {
            String cand = m.group(1);
            if (cand.startsWith("http") || cand.startsWith("android.intent.")) continue;
            return cand;
        }
        return "";
    }

    private static String pkgOf(String comp) {
        if (comp == null) return "";
        int slash = comp.indexOf('/');
        return slash > 0 ? comp.substring(0, slash) : "";
    }

    private static String compactError(String out) {
        if (out == null) return "";
        String s = out.replace('\r', ' ').replace('\n', ' ').trim();
        return s.length() > 120 ? s.substring(0, 120) : s;
    }

    private static void appendReason(StringBuilder sb, String part) {
        if (part == null || part.trim().isEmpty()) return;
        if (sb.length() > 0) sb.append(" · ");
        sb.append(part.trim());
    }

    /** Convenience helper to bring back an Activity after a successful KEYCODE_HOME check. */
    static void bringToFront(AdbSelf a, String component) {
        try { a.shell("am start -f 0x10020000 -n " + component); } catch (IOException ignored) { }
    }

    /** Returns competing packages previously disabled by us so callers can inspect or restore. */
    static List<String> disabledLedger(Context c) {
        String raw = Prefs.get(c, LEDGER, "");
        if (raw.isEmpty()) return Arrays.asList();
        List<String> out = new ArrayList<>();
        for (String s : raw.split(",")) if (!s.trim().isEmpty()) out.add(s.trim());
        return out;
    }
}
