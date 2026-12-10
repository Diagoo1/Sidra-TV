package com.sidra.tv;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Size;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Photos that are already on the TV or on a USB stick, to use as backgrounds. The person marks the ones they want; each is copied,
 * no larger than the screen needs, next to the photos sent from the phone ("My photos"), so it stays when the stick is taken out.
 */
public class PhotosActivity extends Activity {
    private static final int SHOW = 80, KEEP = 100, ASK = 3;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService work = Executors.newFixedThreadPool(2);
    private final Set<Uri> picked = new LinkedHashSet<>();
    private boolean ar, copying;
    private float u;
    private LinearLayout page;
    private TextView add;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }

    private String t(String a, String e) { return ar ? a : e; }

    private TextView text(String s, float size, int color, android.graphics.Typeface face) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
        v.setTextColor(color);
        v.setTypeface(face);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        SettingsLook.background(this, root);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = text(t("صور من الجهاز", "Photos on this TV"), 52, 0xFFFFFFFF, Fonts.bold(this));
        title.setPadding(0, px(46), 0, px(22));
        column.addView(title);
        add = text("", 28, 0xFFFFFFFF, Fonts.medium(this));
        add.setPadding(px(40), px(13), px(40), px(15));
        add.setFocusable(true);
        add.setClickable(true);
        add.setOnFocusChangeListener((v, f) -> paintAdd());
        add.setOnClickListener(v -> copy());
        column.addView(add, new LinearLayout.LayoutParams(-2, -2));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(50));
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(px(68), px(14), px(68), px(70));
        page.setClipChildren(false);
        scroll.addView(page);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        paintAdd();
        if (allowed()) list();
        else requestPermissions(new String[] {permission()}, ASK);
    }

    private static String permission() { return Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE; }

    private boolean allowed() { return checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED; }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (code != ASK) return;
        if (allowed()) list();
        else message(t("لم يُسمح بقراءة الصور. اسمح لسِدرة من إعدادات التطبيقات", "Sidra is not allowed to read photos. Allow it in the app settings"));
    }

    private void message(String s) {
        page.removeAllViews();
        TextView v = text(s, 28, Glass.TEXT, Fonts.medium(this));
        v.setPadding(0, px(80), 0, 0);
        page.addView(v, new LinearLayout.LayoutParams(-1, -2));
    }

    /** the newest photos from the TV's own memory and from any stick that is plugged in */
    private void list() {
        message(t("جارٍ البحث عن الصور…", "Looking for photos…"));
        final Context app = getApplicationContext();
        work.execute(() -> {
            final List<Uri> found = new ArrayList<>();
            List<String> volumes = new ArrayList<>();
            if (Build.VERSION.SDK_INT >= 29) volumes.addAll(MediaStore.getExternalVolumeNames(app));
            else volumes.add("external");
            for (String volume : volumes) {
                Uri base = MediaStore.Images.Media.getContentUri(volume);
                try (Cursor c = app.getContentResolver().query(base, new String[] {MediaStore.Images.Media._ID}, null, null, MediaStore.Images.Media.DATE_MODIFIED + " DESC")) {
                    while (c != null && c.moveToNext() && found.size() < SHOW) found.add(ContentUris.withAppendedId(base, c.getLong(0)));
                } catch (RuntimeException ignored) { }   // a stick pulled out while reading
            }
            main.post(() -> { if (!isDestroyed()) show(found); });
        });
    }

    private void show(List<Uri> found) {
        if (found.isEmpty()) {
            message(t("لا توجد صور على التلفزيون. انقل الصور إليه أو وصّل فلاشة", "No photos on this TV. Copy some to it or plug in a USB stick"));
            return;
        }
        page.removeAllViews();
        LinearLayout row = null;
        View first = null;
        for (Uri uri : found) {
            if (row == null || row.getChildCount() == 4) {
                row = new LinearLayout(this);
                row.setLayoutDirection(L.dir(this));
                row.setClipChildren(false);
                row.setClipToPadding(false);
                row.setPadding(0, px(14), 0, px(10));
                page.addView(row);
            }
            View tile = tile(uri);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(422), px(238));
            lp.setMarginStart(px(12));
            lp.setMarginEnd(px(12));
            row.addView(tile, lp);
            if (first == null) first = tile;
        }
        if (first != null) first.requestFocus();
    }

    private View tile(final Uri uri) {
        final FrameLayout tile = new FrameLayout(this);
        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setBackgroundColor(0x24FFFFFF);
        tile.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(22)); }
        });
        tile.setClipToOutline(true);
        final ImageView picture = new ImageView(this);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        tile.addView(picture, new FrameLayout.LayoutParams(-1, -1));
        final ImageView check = new ImageView(this);
        check.setImageResource(R.drawable.ic_check);
        check.setColorFilter(SettingsLook.INK);
        check.setPadding(px(9), px(9), px(9), px(9));
        GradientDrawable round = new GradientDrawable();
        round.setShape(GradientDrawable.OVAL);
        round.setColor(0xFFFFFFFF);
        check.setBackground(round);
        check.setVisibility(View.GONE);
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(px(52), px(52), Gravity.TOP | Gravity.END);
        at.setMargins(px(14), px(14), px(14), px(14));
        tile.addView(check, at);
        tile.setOnFocusChangeListener((v, f) -> {
            GradientDrawable ring = new GradientDrawable();
            ring.setCornerRadius(px(22));
            ring.setStroke(px(7), 0xFFFFFFFF);
            tile.setForeground(f ? ring : null);
            tile.animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).setDuration(200).start();
        });
        tile.setOnClickListener(v -> {
            if (!picked.remove(uri)) picked.add(uri);
            check.setVisibility(picked.contains(uri) ? View.VISIBLE : View.GONE);
            paintAdd();
        });
        final Context app = getApplicationContext();
        work.execute(() -> {
            try {
                final Bitmap small = Build.VERSION.SDK_INT >= 29 ? app.getContentResolver().loadThumbnail(uri, new Size(422, 238), null) : decode(app, uri, 422);
                main.post(() -> picture.setImageBitmap(small));
            } catch (IOException | RuntimeException | OutOfMemoryError ignored) { }
        });
        return tile;
    }

    private void paintAdd() {
        boolean f = add.isFocused();
        add.setText(copying ? t("جارٍ الإضافة…", "Adding…") : picked.isEmpty() ? t("اختر الصور بزر OK", "Mark photos with OK")
            : L.digits(this, t("إضافة إلى صوري (" + picked.size() + ")", "Add to my photos (" + picked.size() + ")")));
        add.setBackground(Glass.fill(f ? 0xFFFFFFFF : picked.isEmpty() ? SettingsLook.GLASS : 0x59D9C39A, px(40)));
        add.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
    }

    /** a picture no wider than about the screen, turned the right way up */
    private static Bitmap decode(Context c, Uri uri, final int width) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), uri), (decoder, info, source) -> {
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                if (w > width) decoder.setTargetSize(width, Math.max(1, Math.round(h * (width / (float) w))));
            });
        }
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (java.io.InputStream in = c.getContentResolver().openInputStream(uri)) { android.graphics.BitmapFactory.decodeStream(in, null, o); }
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= width) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        try (java.io.InputStream in = c.getContentResolver().openInputStream(uri)) {
            Bitmap b = android.graphics.BitmapFactory.decodeStream(in, null, o);
            if (b == null) throw new IOException("not a picture");
            return b;
        }
    }

    private void copy() {
        if (copying || picked.isEmpty()) return;
        copying = true;
        paintAdd();
        final Context app = getApplicationContext();
        final List<Uri> take = new ArrayList<>(picked);
        work.execute(() -> {
            File dir = Library.mine(app);
            dir.mkdirs();
            File[] have = dir.listFiles();
            int room = KEEP - (have == null ? 0 : have.length), done = 0;
            for (int i = 0; i < take.size() && done < room; i++) {
                File to = new File(dir, "tv_" + System.currentTimeMillis() + "_" + i + ".jpg");
                try (OutputStream out = new FileOutputStream(to)) {
                    Bitmap picture = decode(app, take.get(i), 1920);
                    picture.compress(Bitmap.CompressFormat.JPEG, 88, out);
                    picture.recycle();
                    done++;
                } catch (IOException | RuntimeException | OutOfMemoryError e) { to.delete(); }
            }
            final int added = done;
            final boolean full = room <= take.size() && done >= room;
            main.post(() -> {
                if (added > 0) {   // they become the background straight away
                    Prefs.put(this, "bg_source", "mine");
                    Prefs.put(this, "bg_stamp", String.valueOf(System.currentTimeMillis()));
                    Prefs.bump(this);
                }
                String said = added == 0 ? (full ? t("«صوري» ممتلئة. احذف منها أولاً", "My photos is full. Remove some first") : t("تعذّرت إضافة الصور", "The photos could not be added"))
                    : L.digits(this, t("أضيفت " + added + " صورة وأصبحت الخلفية", added + " photos added and set as the background"));
                Toast.makeText(app, said, Toast.LENGTH_LONG).show();
                finish();
            });
        });
    }

    @Override protected void onDestroy() { work.shutdown(); super.onDestroy(); }
}
