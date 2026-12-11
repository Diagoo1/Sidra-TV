package com.sidra.tv;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Room and cleanup: what takes the space, and removing it. Every removal says first what will go; the remote starts on Cancel. */
public class StorageActivity extends AddonPage {
    private static final int HOME = -1, DOWNLOADS = 0, MEDIA = 1, INSTALLERS = 2, APPS = 3;
    private static final int[] COLOURS = {0xFFFFFFFF, 0xFF7FB4FF, 0xFF5FD3C6, 0xFFB9A6FF, 0x73FFFFFF};

    private final Handler main = new Handler(Looper.getMainLooper());
    private int screen = HOME, last = DOWNLOADS, loading;
    private View overlay, before;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        home();
    }

    @Override protected void onResume() {
        super.onResume();
        // back from a system screen: a permission may have been given, an app removed
        if (overlay != null) return;
        if (screen == HOME) home();
        else list(screen);
    }

    @Override public void onBackPressed() {
        if (overlay != null) closeSheet();
        else if (screen != HOME) home();
        else super.onBackPressed();
    }

    private String size(long bytes) {
        double mb = bytes / 1048576.0;
        String s = mb >= 1024 ? String.format(Locale.US, "%.1f", mb / 1024) + t(" جيجا", " GB") : Math.round(mb) + t(" ميجا", " MB");
        return L.digits(this, s);
    }

    // ---------- the front: the bar, quick clean, four tiles ----------

    private void home() {
        screen = HOME;
        final int mine = ++loading;
        if (column.getChildCount() == 0) title(t("المساحة والتنظيف", "Storage and cleanup"), t("جارٍ الحساب…", "Working it out…"));
        new Thread(() -> {
            StatFs fs = new StatFs(getFilesDir().getPath());
            final long all = fs.getTotalBytes(), free = fs.getAvailableBytes();
            final long sidra = Storage.sidra(this), temp = Storage.temporarySize(this);
            final List<Storage.Item> down = Storage.downloads(this), media = mayRead() ? Storage.media(this) : null,
                    apks = allFiles() ? Storage.installers() : null, apps = Storage.apps(this);
            main.post(() -> {
                if (mine == loading && !isDestroyed()) draw(all, free, sidra, temp, down, media, apks, apps);
            });
        }).start();
    }

    private void draw(long all, long free, long sidra, long temp, List<Storage.Item> down, List<Storage.Item> media, List<Storage.Item> apks, List<Storage.Item> apps) {
        column.removeAllViews();
        title(t("المساحة والتنظيف", "Storage and cleanup"), t("الفارغ " + size(free) + " من " + size(all), size(free) + " free of " + size(all)));

        long used = Math.max(0, all - free), appBytes = Storage.total(apps), mediaBytes = media == null ? 0 : Storage.total(media);
        long[] parts = {sidra, appBytes, mediaBytes, temp, Math.max(0, used - sidra - appBytes - mediaBytes - temp)};
        String[] names = {t("سِدرة", "Sidra"), t("التطبيقات", "Apps"), t("صور وفيديو", "Photos and video"), t("مؤقتة", "Temporary"), t("النظام وغيره", "System and other")};
        LinearLayout bar = row();
        GradientDrawable back = new GradientDrawable();
        back.setColor(0x26FFFFFF);
        back.setCornerRadius(px(16));
        bar.setBackground(back);
        bar.setClipToOutline(true);
        bar.setGravity(Gravity.START);
        for (int i = 0; i < parts.length; i++) {
            View piece = new View(this);
            piece.setBackgroundColor(COLOURS[i]);
            bar.addView(piece, new LinearLayout.LayoutParams(0, -1, parts[i] / (float) all));
        }
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, -1, free / (float) all));
        add(bar, px(1500), px(34), 40);
        LinearLayout legend = row();
        for (int i = 0; i < parts.length; i++) {
            View dot = new View(this);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(COLOURS[i]);
            dot.setBackground(d);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(px(18), px(18));
            dl.setMarginStart(px(34));
            legend.addView(dot, dl);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
            tl.setMarginStart(px(10));
            legend.addView(text(names[i] + " " + size(parts[i]), 22, 0xC8FFFFFF, Fonts.medium(this)), tl);
        }
        add(legend, -2, -2, 22);

        TextView quick = button(temp < 1 << 20 ? t("تنظيف سريع: لا توجد ملفات مؤقتة", "Quick clean: nothing temporary")
                : t("تنظيف سريع: ملفات مؤقتة · يفضّي " + size(temp), "Quick clean: temporary files · frees " + size(temp)), temp >= 1 << 20, () -> {
            if (temp < 1 << 20) return;
            confirm(t("تمسح الملفات المؤقتة؟\nهيفضى " + size(temp) + "\nكل اللي نزّلته بنفسك هيفضل", "Remove temporary files?\nFrees " + size(temp) + "\nEverything you downloaded stays"),
                    t("امسح", "Remove"), () -> new Thread(() -> {
                        final long freed = Storage.cleanTemporary(this);
                        main.post(() -> {
                            Toast.makeText(this, t("فضّينا " + size(freed), "Freed " + size(freed)), Toast.LENGTH_SHORT).show();
                            home();
                        });
                    }).start());
        });
        add(quick, px(1100), px(100), 50);

        LinearLayout tiles = row();
        String ask = t("يحتاج إذنك", "Needs your permission");
        View[] made = {
                tile(t("منزّلات سِدرة", "Sidra's downloads"), size(Storage.total(down)), DOWNLOADS),
                tile(t("صور وفيديو", "Photos and video"), media == null ? ask : size(mediaBytes), MEDIA),
                tile(t("ملفات التثبيت", "Installer files"), apks == null ? ask : size(Storage.total(apks)), INSTALLERS),
                tile(t("التطبيقات", "Apps"), size(appBytes), APPS)};
        for (View v : made) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(360), px(220));
            l.setMargins(px(14), 0, px(14), 0);
            tiles.addView(v, l);
        }
        add(tiles, -2, -2, 50);
        View go = screen == HOME && last >= 0 ? made[last] : quick;
        if (temp >= 1 << 20 && last == DOWNLOADS) go = quick;
        go.post(go::requestFocus);
    }

    private View tile(String name, String under, int which) {
        final GlassCard card = new GlassCard(this, px(36));
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setFocusable(true);
        card.setClickable(true);
        final TextView a = text(name, 30, 0xFFFFFFFF, Fonts.bold(this)), b = text(under, 26, 0xC8FFFFFF, Fonts.medium(this));
        card.addView(a, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = px(20);
        card.addView(b, bl);
        Runnable paint = () -> {
            boolean f = card.hasFocus();
            SettingsLook.card(card, f);
            a.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            b.setTextColor(f ? SettingsLook.INK_SUB : 0xC8FFFFFF);
        };
        card.setOnFocusChangeListener((v, f) -> paint.run());
        card.setOnClickListener(v -> {
            last = which;
            list(which);
        });
        paint.run();
        return card;
    }

    // ---------- one kind, largest first ----------

    private void list(int which) {
        screen = which;
        final int mine = ++loading;
        String[] titles = {t("منزّلات سِدرة", "Sidra's downloads"), t("صور وفيديو", "Photos and video"), t("ملفات التثبيت", "Installer files"), t("التطبيقات", "Apps")};
        column.removeAllViews();

        if (which == MEDIA && !mayRead()) {
            ask(titles[which], t("علشان نعرض صورك وفيديوهاتك محتاجين إذنك", "To list your photos and videos, Sidra needs your permission"), this::askToRead);
            return;
        }
        if (which == INSTALLERS && !allFiles()) {
            ask(titles[which], t("ملفات التثبيت القديمة ممكن تكون في أي فولدر\nعلشان ندوّر عليها محتاجين إذن الوصول لكل الملفات", "Old installer files can be in any folder\nFinding them needs access to all files"), this::askAllFiles);
            return;
        }
        title(titles[which], t("جارٍ الحساب…", "Working it out…"));
        new Thread(() -> {
            final List<Storage.Item> items = which == DOWNLOADS ? Storage.downloads(this) : which == MEDIA ? Storage.media(this)
                    : which == INSTALLERS ? Storage.installers() : Storage.apps(this);
            main.post(() -> {
                if (mine == loading && !isDestroyed()) rows(which, titles[which], items);
            });
        }).start();
    }

    private void ask(String name, String why, Runnable how) {
        title(name, null);
        add(text(why, 30, 0xE6FFFFFF, Fonts.medium(this)), -2, -2, 120);
        TextView yes = button(t("اسمح", "Allow"), false, how);
        add(yes, px(420), px(80), 50);
        yes.post(yes::requestFocus);
    }

    private void rows(int which, String name, List<Storage.Item> items) {
        column.removeAllViews();
        title(name, items.isEmpty() ? t("لا يوجد شيء هنا", "Nothing here")
                : which == APPS ? t("الأكبر أولاً · الحجم هو حجم التطبيق من غير بياناته", "Largest first · the size is the app without its data")
                : t("الأكبر أولاً · المجموع " + size(Storage.total(items)), "Largest first · " + size(Storage.total(items)) + " in all"));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(0, px(10), 0, px(60));
        View first = null;
        for (int i = 0; i < items.size() && i < 100; i++) {
            final Storage.Item it = items.get(i);
            TextView b = button(it.name + "  ·  " + size(it.bytes), false, () -> chose(which, it));
            b.setSingleLine(true);
            b.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(1200), px(78));
            l.topMargin = px(14);
            box.addView(b, l);
            if (first == null) first = b;
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(box);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 0, 1);
        sl.topMargin = px(20);
        column.addView(boxed(scroll), sl);
        if (first != null) first.post(first::requestFocus);
    }

    private void chose(int which, Storage.Item it) {
        if (which == APPS) {
            confirm(t("تطبيق " + it.name + "\nإزالته تمسحه هو وبياناته", it.name + "\nRemoving it deletes the app and its data"),
                    t("إزالة التطبيق", "Uninstall"), () -> open(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + it.pkg))),
                    t("افتح صفحته لمسح ملفاته المؤقتة", "Open its page to clear its cache"), () -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + it.pkg))));
            return;
        }
        String q = which == DOWNLOADS
                ? t("تمسح " + it.name + "؟\nهيتمسح " + it.files.size() + " ملف (" + size(it.bytes) + ")\n" + it.note, "Remove " + it.name + "?\n" + it.files.size() + " files go (" + size(it.bytes) + ")\n" + it.note)
                : t("تمسح الملف ده نهائياً؟\n" + it.name + "\nهيفضى " + size(it.bytes), "Delete this file for good?\n" + it.name + "\nFrees " + size(it.bytes));
        confirm(q, t("امسح", "Delete"), () -> delete(which, it));
    }

    private void delete(int which, Storage.Item it) {
        if (it.media != null) {
            try {
                if (Build.VERSION.SDK_INT >= 30 && !allFiles()) {   // Android asks the person itself
                    startIntentSenderForResult(android.provider.MediaStore.createDeleteRequest(getContentResolver(), java.util.Collections.singletonList(it.media)).getIntentSender(), 7, null, 0, 0, 0);
                    return;
                }
                getContentResolver().delete(it.media, null, null);
            } catch (Exception e) {
                Toast.makeText(this, t("تعذّر المسح", "Could not delete it"), Toast.LENGTH_LONG).show();
            }
            list(which);
            return;
        }
        boolean all = true;
        for (File f : it.files) all &= f.delete();
        Toast.makeText(this, all ? t("تم المسح", "Deleted") : t("تعذّر مسح بعض الملفات", "Some files could not be deleted"), Toast.LENGTH_SHORT).show();
        list(which);
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == 7 && screen == MEDIA) list(MEDIA);
    }

    private boolean open(Intent i) {
        try {
            startActivity(i);
            return true;
        } catch (RuntimeException e) {
            Toast.makeText(this, t("التلفزيون ده ما بيفتحش الشاشة دي", "This TV cannot open that screen"), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    // ---------- permissions: asked for when the person gets to the thing that needs them ----------

    private boolean granted(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    private boolean allFiles() {
        return Build.VERSION.SDK_INT >= 30 ? Environment.isExternalStorageManager() : granted(Manifest.permission.WRITE_EXTERNAL_STORAGE);
    }

    private boolean mayRead() {
        if (Build.VERSION.SDK_INT >= 33) return granted(Manifest.permission.READ_MEDIA_IMAGES) && granted(Manifest.permission.READ_MEDIA_VIDEO) || allFiles();
        return granted(Manifest.permission.READ_EXTERNAL_STORAGE) || allFiles();
    }

    private void askToRead() {
        requestPermissions(Build.VERSION.SDK_INT >= 33 ? new String[] {Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO}
                : Build.VERSION.SDK_INT >= 30 ? new String[] {Manifest.permission.READ_EXTERNAL_STORAGE}
                : new String[] {Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE}, 8);
    }

    private void askAllFiles() {
        if (Build.VERSION.SDK_INT < 30) {
            requestPermissions(new String[] {Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE}, 8);
            return;
        }
        Uri me = Uri.parse("package:" + getPackageName());
        for (Intent i : new Intent[] {new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, me), new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)}) {
            try {
                startActivity(i);
                return;
            } catch (RuntimeException ignored) { }
        }
        Toast.makeText(this, t("التلفزيون ده ما فيهوش شاشة الإذن ده", "This TV has no screen for that permission"), Toast.LENGTH_LONG).show();
    }

    @Override public void onRequestPermissionsResult(int code, String[] what, int[] result) {
        super.onRequestPermissionsResult(code, what, result);
        if (screen != HOME) list(screen);
    }

    // ---------- the question before anything goes ----------

    private void confirm(String question, String yes, Runnable does) { confirm(question, yes, does, null, null); }

    private void confirm(String question, String yes, Runnable does, String other, Runnable otherDoes) {
        before = getCurrentFocus();
        FrameLayout dim = new FrameLayout(this);
        dim.setBackgroundColor(0xF20B1630);
        dim.setClickable(true);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView q = text(question, 36, 0xFFFFFFFF, Fonts.bold(this));
        q.setLineSpacing(px(16), 1);
        box.addView(q, new LinearLayout.LayoutParams(px(1300), -2));
        TextView cancel = button(t("إلغاء", "Cancel"), false, this::closeSheet);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(px(620), px(78));
        cl.topMargin = px(50);
        box.addView(cancel, cl);
        List<TextView> more = new ArrayList<>();
        more.add(button(yes, false, () -> { closeSheet(); guarded(does); }));
        if (other != null) more.add(button(other, false, () -> { closeSheet(); guarded(otherDoes); }));
        for (TextView b : more) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(620), px(78));
            l.topMargin = px(18);
            box.addView(b, l);
        }
        dim.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        column.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        ((ViewGroup) column.getParent()).addView(dim, new FrameLayout.LayoutParams(-1, -1));
        overlay = dim;
        cancel.post(cancel::requestFocus);
    }

    /** where the settings are locked by a PIN, removing things is too */
    private void guarded(Runnable does) {
        if (Guard.settingsNeedPin(this)) Guard.ask(this, does);
        else does.run();
    }

    private void closeSheet() {
        if (overlay == null) return;
        ((ViewGroup) overlay.getParent()).removeView(overlay);
        overlay = null;
        column.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (before != null) before.requestFocus();
    }
}
