package com.sidra.tv;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** «صلّحها» and what «عقل سِدرة» did lately, on the home's own glass: the findings, the tools, and the check run again on coming back. */
public class FixActivity extends AddonPage {
    private final List<String> before = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private Backdrop photo;
    private Health.Finding dns;
    private boolean asked;
    private int focused;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        android.view.ViewGroup root = (android.view.ViewGroup) column.getParent();
        for (int i = 0; i < root.getChildCount(); i++)
            if (root.getChildAt(i) instanceof SettingsLook.BlurBg) photo = ((SettingsLook.BlurBg) root.getChildAt(i)).photo();
    }

    @Override protected void onResume() {
        super.onResume();
        show(null);
    }

    private void show(String said) {
        final View had = getCurrentFocus();
        focused = had != null && had.getTag() instanceof Integer ? (Integer) had.getTag() : 0;
        column.removeAllViews();
        final List<Health.Finding> found = Health.check(this);
        if (dns != null) found.add(dns);
        if (!asked) {
            asked = true;
            new Thread(() -> {
                final Health.Finding f = Health.names(this);
                if (f != null) runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) { dns = f; show(null); } });
            }).start();
        }
        String fixed = null;
        for (int i = 0; i < before.size(); i++) {
            boolean still = false;
            for (Health.Finding f : found) if (f.id.equals(before.get(i))) still = true;
            if (!still) {
                if (fixed == null) fixed = names.get(i);
                Brain.note(this, "fix", "verified", before.get(i));
                PrayerAlarm.schedule(this);
                DhikrAlarm.schedule(this);
            }
        }
        before.clear();
        names.clear();
        for (Health.Finding f : found) { before.add(f.id); names.add(f.title); }
        if (fixed != null) said = t("اتصلّح واتأكدنا: ", "Fixed and checked: ") + fixed;

        final List<View> focusable = new ArrayList<>();

        // the head of the page: how things stand, at a glance
        GlassCard top = glass(false);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setLayoutDirection(L.dir(this));
        top.setPadding(px(34), px(20), px(34), px(20));
        top.addView(chip(found.isEmpty() ? R.drawable.ic_check : R.drawable.ic_tune, 92), new LinearLayout.LayoutParams(px(92), px(92)));
        LinearLayout words = stack();
        words.addView(line(t("صلّحها", "Fix it"), 44, 0xFFFFFFFF, true));
        words.addView(line(said != null ? said : found.isEmpty() ? t("كل ما فحصناه تمام", "Everything checked is in order")
                : t("حاجات محتاجة انتباهك: ", "Things needing your attention: ") + found.size(), 24, 0xD8FFFFFF, false), gapTop(6));
        top.addView(words, weighted(28));
        add(top, px(1700), -2, 40);

        LinearLayout body = new LinearLayout(this);
        body.setLayoutDirection(L.dir(this));
        body.setClipChildren(false);
        body.setClipToPadding(false);
        add(body, px(1700), 0, 22);
        ((LinearLayout.LayoutParams) column.getChildAt(column.getChildCount() - 1).getLayoutParams()).weight = 1;

        LinearLayout main = stack();
        main.setClipChildren(false);
        body.addView(main, new LinearLayout.LayoutParams(px(1130), -1));

        GlideScroll scroll = new GlideScroll(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = stack();
        list.setClipChildren(false);
        list.setPadding(px(10), px(14), px(10), px(16));
        list.setClipToPadding(false);
        scroll.setClipToPadding(false);
        scroll.addView(list);
        main.addView(boxed(scroll), new LinearLayout.LayoutParams(-1, 0, 1));

        for (final Health.Finding f : found) {
            View card = finding(f, () -> {
                if (f.fix != null) {
                    f.fix.run();
                    if (!"home".equals(f.id)) column.postDelayed(() -> show(null), 1200);
                } else {
                    try { startActivity(f.open); }
                    catch (RuntimeException e) { show(t("التلفزيون ده ما بيفتحش الصفحة دي", "This TV cannot open that page")); }
                }
            });
            list.addView(card, spaced(14));
            focusable.add(card);
        }
        if (found.isEmpty()) {
            GlassCard calm = glass(false);
            calm.setOrientation(LinearLayout.VERTICAL);
            calm.setGravity(Gravity.CENTER);
            calm.setPadding(px(30), px(52), px(30), px(52));
            calm.addView(chip(R.drawable.ic_check, 110), new LinearLayout.LayoutParams(px(110), px(110)));
            calm.addView(line(t("سِدرة بخير", "Sidra is well"), 34, 0xFFFFFFFF, true), gapTop(18));
            list.addView(calm, spaced(14));
        }

        LinearLayout tools = row();
        final boolean holds = Prefs.get(this, "brain_messages", "1").equals("1");
        tool(tools, focusable, R.drawable.ic_clock, t("اضبط المواعيد", "Set the times"), t("أذان وأذكار وروتين", "Adhan, dhikr, routines"), () -> {
            PrayerAlarm.schedule(this);
            DhikrAlarm.schedule(this);
            Routines.schedule(this);
            Brain.note(this, "fix", "rescheduled", "asked");
            show(t("اتضبطت المواعيد من جديد", "The times were set again"));
        });
        tool(tools, focusable, R.drawable.ic_refresh, t("افحص تاني", "Check again"), t("الصلاحيات والشبكة والملفات", "Permissions, network, files"), () -> {
            asked = false;
            dns = null;
            show(t("اتفحص دلوقتي", "Checked just now"));
        });
        tool(tools, focusable, R.drawable.ic_download, t("احفظ تقرير", "Save a report"), t("بلا أي بيانات شخصية", "Nothing personal"), () -> {
            try {
                boolean downloads = Health.report(this).getPath().contains("/Download/");
                show(downloads ? t("اتحفظ Sidra-report.txt في مجلد التنزيلات", "Saved Sidra-report.txt in Downloads") : t("اتحفظ Sidra-report.txt في مجلد سِدرة", "Saved Sidra-report.txt in Sidra's folder"));
            } catch (java.io.IOException e) { show(t("ما قدرناش نحفظ التقرير", "Could not save the report")); }
        });
        tool(tools, focusable, R.drawable.ic_mail, t("رسائل البيت", "House messages"), holds ? t("تتأجل وقت الصلاة والنوم", "Held at prayer and sleep") : t("تظهر فورًا", "Shown at once"), () -> {
            Prefs.put(this, "brain_messages", holds ? "0" : "1");
            show(null);
        });
        main.addView(tools, new LinearLayout.LayoutParams(-1, px(226)));

        // what Sidra did, beside it: to be read, not pressed
        GlassCard log = glass(false);
        log.setOrientation(LinearLayout.VERTICAL);
        log.setLayoutDirection(L.dir(this));
        log.setPadding(px(30), px(26), px(30), px(20));
        log.addView(line(t("آخر ما فعله سِدرة", "What Sidra did lately"), 28, 0xFFFFFFFF, true));
        int shown = 0;
        for (String row : Brain.journal(this).split("\n")) {
            String did = Brain.plain(this, row);
            if (did == null) continue;
            LinearLayout item = new LinearLayout(this);
            item.setLayoutDirection(L.dir(this));
            item.setGravity(Gravity.CENTER_VERTICAL);
            int icon = row.contains(" sound-") ? R.drawable.ic_volume : row.contains(" fix ") ? R.drawable.ic_check : row.contains(" message ") ? R.drawable.ic_mail
                    : row.contains(" routine ") ? R.drawable.ic_timer : row.contains(" dhikr ") ? R.drawable.ic_moon : R.drawable.ic_bell;
            item.addView(chip(icon, 52), new LinearLayout.LayoutParams(px(52), px(52)));
            int dot = did.indexOf(" · ");
            LinearLayout two = stack();
            two.addView(line(did.substring(dot + 3), 22, 0xF2FFFFFF, false));
            two.addView(line(did.substring(0, dot), 18, 0x99FFFFFF, false), gapTop(4));
            item.addView(two, weighted(16));
            log.addView(item, spaced(18));
            if (++shown == 6) break;
        }
        if (shown == 0) log.addView(line(t("لسه مفيش حاجة", "Nothing yet"), 22, 0xB0FFFFFF, false), gapTop(22));
        LinearLayout.LayoutParams side = new LinearLayout.LayoutParams(0, -1, 1);
        side.topMargin = px(10);
        side.bottomMargin = px(12);
        side.setMarginStart(px(26));
        body.addView(log, side);
        space(0.04f);

        for (int i = 0; i < focusable.size(); i++) focusable.get(i).setTag(i);
        if (!focusable.isEmpty()) {
            final View to = focusable.get(Math.min(focused, focusable.size() - 1));
            to.post(to::requestFocus);
        }
    }

    private GlassCard glass(boolean focusable) {
        GlassCard g = new GlassCard(this, px(34));
        g.source = photo;
        g.setFocusable(focusable);
        g.setClickable(focusable);
        return g;
    }

    /** the home's glass at rest, white and lifted under the remote; the words and signs on it turn dark with it */
    private void press(final GlassCard g, Runnable does) {
        g.setOnClickListener(v -> does.run());
        g.setOnFocusChangeListener((v, on) -> {
            g.solid = on;
            g.tintColor = on ? 0xFFFFFFFF : 0x4D1A1C24;
            g.animate().scaleX(on ? 1.012f : 1f).scaleY(on ? 1.012f : 1f).setDuration(160).start();
            ink(g, on);
            g.invalidate();
        });
    }

    private void ink(View v, boolean dark) {
        if (v instanceof TextView) {
            TextView w = (TextView) v;
            int alpha = w.getCurrentTextColor() >>> 24;
            w.setTextColor((alpha << 24) | (dark ? SettingsLook.INK & 0xFFFFFF : 0xFFFFFF));
        } else if (v instanceof ImageView) {
            ((ImageView) v).setImageTintList(ColorStateList.valueOf(dark ? SettingsLook.INK : 0xFFFFFFFF));
            v.setBackgroundTintList(ColorStateList.valueOf(dark ? 0x221D1D1F : 0x2BFFFFFF));
        } else if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup all = (android.view.ViewGroup) v;
            for (int i = 0; i < all.getChildCount(); i++) ink(all.getChildAt(i), dark);
        }
    }

    /** one of the project's own signs in a round of glass */
    private ImageView chip(int icon, int size) {
        ImageView i = new ImageView(this);
        i.setImageResource(icon);
        i.setImageTintList(ColorStateList.valueOf(0xFFFFFFFF));
        android.graphics.drawable.GradientDrawable round = new android.graphics.drawable.GradientDrawable();
        round.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        round.setColor(0xFFFFFFFF);
        i.setBackground(round);
        i.setBackgroundTintList(ColorStateList.valueOf(0x2BFFFFFF));
        int in = px(size * 0.26f);
        i.setPadding(in, in, in, in);
        return i;
    }

    private View finding(Health.Finding f, Runnable does) {
        GlassCard g = glass(true);
        g.setOrientation(LinearLayout.HORIZONTAL);
        g.setLayoutDirection(L.dir(this));
        g.setGravity(Gravity.CENTER_VERTICAL);
        g.setPadding(px(30), px(24), px(30), px(24));
        g.addView(chip(sign(f.id), 76), new LinearLayout.LayoutParams(px(76), px(76)));
        LinearLayout words = stack();
        words.addView(line(f.title, 28, 0xFFFFFFFF, true));
        words.addView(line(f.why, 21, 0xC0FFFFFF, false), gapTop(8));
        g.addView(words, weighted(24));
        LinearLayout act = new LinearLayout(this);
        act.setLayoutDirection(L.dir(this));
        act.setGravity(Gravity.CENTER_VERTICAL);
        act.addView(line(f.action, 22, 0xFFFFFFFF, true));
        ImageView go = new ImageView(this);
        go.setImageResource(R.drawable.ic_chevron);
        go.setImageTintList(ColorStateList.valueOf(0xFFFFFFFF));
        if (ar) go.setScaleX(-1);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(px(30), px(30));
        gl.setMarginStart(px(10));
        act.addView(go, gl);
        g.addView(act, new LinearLayout.LayoutParams(-2, -2));
        press(g, does);
        return g;
    }

    private static int sign(String id) {
        switch (id) {
            case "home": return R.drawable.ic_h_home;
            case "overlay": return R.drawable.ic_bell;
            case "alarms": return R.drawable.ic_clock;
            case "install": return R.drawable.ic_download;
            case "phone": return R.drawable.ic_phone;
            case "network": return R.drawable.ic_wifi;
            case "dns": return R.drawable.ic_globe;
            case "storage": return R.drawable.ic_folder;
            case "muted": return R.drawable.ic_volume;
            case "update": return R.drawable.ic_refresh;
            default: return R.drawable.ic_bin;
        }
    }

    private void tool(LinearLayout into, List<View> focusable, int icon, String name, String about, Runnable does) {
        GlassCard g = glass(true);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setGravity(Gravity.CENTER);
        g.setPadding(px(12), px(16), px(12), px(16));
        g.addView(chip(icon, 72), new LinearLayout.LayoutParams(px(72), px(72)));
        TextView n = line(name, 25, 0xFFFFFFFF, true), a = line(about, 18, 0xB0FFFFFF, false);
        n.setGravity(Gravity.CENTER);
        n.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        a.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        a.setGravity(Gravity.CENTER);
        g.addView(n, gapTop(12));
        g.addView(a, gapTop(6));
        press(g, does);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, px(200), 1);
        l.setMargins(px(10), 0, px(10), 0);
        into.addView(g, l);
        focusable.add(g);
    }

    private TextView line(String s, float size, int colour, boolean bold) {
        TextView v = text(s, size, colour, bold ? Fonts.bold(this) : Fonts.medium(this));
        v.setGravity(Gravity.START);
        v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return v;
    }

    private LinearLayout stack() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(L.dir(this));
        return l;
    }

    private LinearLayout.LayoutParams spaced(int top) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = px(top);
        return l;
    }

    private LinearLayout.LayoutParams gapTop(int top) { return spaced(top); }

    private LinearLayout.LayoutParams weighted(int start) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1);
        l.setMarginStart(px(start));
        l.setMarginEnd(px(16));
        return l;
    }
}
