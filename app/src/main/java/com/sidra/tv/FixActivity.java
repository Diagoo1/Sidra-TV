package com.sidra.tv;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** «صلّحها» and what «عقل سِدرة» did lately: the findings, a way to put each right, and the check run again on coming back. */
public class FixActivity extends AddonPage {
    private final List<String> before = new ArrayList<>();
    private final List<String> names = new ArrayList<>();

    @Override protected void onResume() {
        super.onResume();
        show(null);
    }

    private Health.Finding dns;
    private boolean asked;

    private void show(String said) {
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
        List<String> fixed = new ArrayList<>();
        for (int i = 0; i < before.size(); i++) {
            boolean still = false;
            for (Health.Finding f : found) if (f.id.equals(before.get(i))) still = true;
            if (!still) {
                fixed.add(names.get(i));
                Brain.note(this, "fix", "verified", before.get(i));
                PrayerAlarm.schedule(this);
                DhikrAlarm.schedule(this);
            }
        }
        before.clear();
        names.clear();
        for (Health.Finding f : found) { before.add(f.id); names.add(f.title); }

        title(t("صلّحها", "Fix it"), L.digits(this, found.isEmpty() ? t("الفحص ما لقاش مشاكل", "The check found nothing")
                : t("محتاج انتباهك: ", "Needs your attention: ") + found.size()));
        if (!fixed.isEmpty()) add(text(t("اتصلّح واتأكدنا: ", "Fixed and checked: ") + fixed.get(0), 27, 0xFFFFFFFF, Fonts.bold(this)), -2, -2, 14);
        else if (said != null) add(text(said, 27, 0xFFFFFFFF, Fonts.bold(this)), -2, -2, 14);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(260), px(10), px(260), px(40));
        scroll.addView(list);
        add(boxed(scroll), -1, 0, 16);
        ((LinearLayout.LayoutParams) column.getChildAt(column.getChildCount() - 1).getLayoutParams()).weight = 1;

        for (final Health.Finding f : found)
            list.addView(line(f.title, f.why, f.action, () -> {
                if (f.fix != null) {
                    f.fix.run();
                    column.postDelayed(() -> show(null), 1200);
                } else {
                    try { startActivity(f.open); }
                    catch (RuntimeException e) { show(t("التلفزيون ده ما بيفتحش الصفحة دي", "This TV cannot open that page")); }
                }
            }), space());
        list.addView(line(t("أعد ضبط المواعيد", "Set the times again"), t("الأذان والأذكار والروتين", "Adhan, dhikr and routines"), t("اضبط", "Do it"), () -> {
            PrayerAlarm.schedule(this);
            DhikrAlarm.schedule(this);
            Routines.schedule(this);
            Brain.note(this, "fix", "rescheduled", "asked");
            show(t("اتضبطت المواعيد من جديد", "The times were set again"));
        }), space());
        list.addView(line(t("افحص تاني", "Check again"), t("الفحص لا يشمل سماعة التلفزيون ولا خوادم الإنترنت", "Does not test the speaker or online servers"), t("افحص", "Check"), () -> { asked = false; dns = null; show(t("اتفحص دلوقتي", "Checked just now")); }), space());

        list.addView(line(t("احفظ تقرير", "Save a report"), t("الجهاز والمشاكل وآخر القرارات، بلا أي بيانات شخصية", "Device, findings and latest decisions; nothing personal"), t("احفظ", "Save"), () -> {
            try { boolean downloads = Health.report(this).getPath().contains("/Download/");
                show(downloads ? t("اتحفظ Sidra-report.txt في مجلد التنزيلات", "Saved Sidra-report.txt in Downloads") : t("اتحفظ Sidra-report.txt في مجلد سِدرة", "Saved Sidra-report.txt in Sidra's folder")); }
            catch (java.io.IOException e) { show(t("ما قدرناش نحفظ التقرير", "Could not save the report")); }
        }), space());

        final boolean holds = Prefs.get(this, "brain_messages", "1").equals("1");
        list.addView(line(t("رسائل البيت وقت الصلاة والنوم", "House messages at prayer and sleep"),
                holds ? t("العقل يؤجلها لحد ما تخلص", "Held back until it is over") : t("تظهر فورًا", "Shown at once"),
                holds ? t("مؤجلة", "Held") : t("فورًا", "At once"), () -> {
            Prefs.put(this, "brain_messages", holds ? "0" : "1");
            show(null);
        }), space());

        TextView head = text(t("آخر ما فعله عقل سِدرة", "What Sidra did lately"), 30, 0xFFFFFFFF, Fonts.bold(this));
        list.addView(head, space());
        int shown = 0;
        for (String row : Brain.journal(this).split("\n")) {
            String said2 = Brain.plain(this, row);
            if (said2 == null) continue;
            list.addView(line(said2, null, null, null), space());
            if (++shown == 8) break;
        }
        if (shown == 0) list.addView(line(t("لسه مفيش حاجة", "Nothing yet"), null, null, null), space());
        if (list.getChildCount() > 0) list.getChildAt(0).post(() -> list.getChildAt(0).requestFocus());
    }

    private LinearLayout.LayoutParams space() {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = px(14);
        return l;
    }

    private View line(String title, String under, String action, Runnable does) {
        String s = under == null ? title : title + "\n" + under;
        if (action != null) s += "   ·   " + action;
        final TextView v = text(s, under == null && action == null ? 26 : 29, 0xF2FFFFFF, Fonts.medium(this));
        v.setGravity(android.view.Gravity.START);
        v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        v.setLineSpacing(0, 1.3f);
        v.setPadding(px(44), px(20), px(44), px(20));
        v.setFocusable(true);
        final android.graphics.drawable.GradientDrawable glass = new android.graphics.drawable.GradientDrawable();
        glass.setCornerRadius(px(30));
        glass.setColor(0x18FFFFFF);
        v.setBackground(glass);
        v.setOnFocusChangeListener((x, on) -> {
            glass.setColor(on ? 0x34FFFFFF : 0x18FFFFFF);
            glass.setStroke(on ? px(3) : 0, 0x99FFFFFF);
        });
        if (does != null) v.setOnClickListener(x -> does.run());
        return v;
    }
}
