package com.sidra.tv;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * A welcome screen of the owner's own: their picture and a line of words, shown by the home screen once after the TV starts.
 * With the extra "pick" it is the page that chooses the picture. (The idea comes from Startup & Branding of Clean Your TV, MIT.)
 */
public class WelcomeActivity extends Activity {
    private float u;
    private boolean ar;
    private FrameLayout root;
    /** the folder being browsed; null is the first page */
    private File at;

    /** what waits behind for the screen to leave: the home takes its cover off then (this screen is see-through, so the home is never "stopped") */
    static Runnable leaving;

    private static void left() {
        Runnable r = leaving;
        leaving = null;
        if (r != null) r.run();
    }

    static File picture(Context c) { return new File(c.getFilesDir(), "welcome.jpg"); }

    static int seconds(Context c) {
        try { int v = Integer.parseInt(Prefs.get(c, "welcome_secs", "3")); return v == 2 || v == 5 ? v : 3; }
        catch (NumberFormatException e) { return 3; }
    }

    static boolean yes(Context c, String key) { return !Prefs.get(c, key, "1").equals("0"); }

    /** line 1 or 2, in the interface's language; an empty one is the default */
    static String words(Context c, int line) {
        boolean ar = L.ar(c);
        String s = Prefs.get(c, (line == 1 ? "welcome_" : "welcome2_") + (ar ? "ar" : "en"), "");
        if (!s.isEmpty()) return s;
        return line == 1 ? (ar ? "أهلًا بك" : "Welcome") : (ar ? "سكينةٌ تبدأ من هنا" : "Serenity begins here");
    }

    static void restore(Context c) {
        for (String k : new String[] {"welcome_ar", "welcome_en", "welcome2_ar", "welcome2_en", "welcome_secs", "welcome_sub", "welcome_logo", "welcome_anim",
                "welcome_pos_logo", "welcome_pos_one", "welcome_pos_two"}) Prefs.put(c, k, "");
        picture(c).delete();
    }

    /** true once after each start of the TV, when the owner asked for the screen */
    static boolean due(Context c) {
        if (!Prefs.get(c, "welcome_on", "1").equals("1")) return false;
        int boot = Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
        String seen = Prefs.get(c, "welcome_boot", "");
        if (seen.equals(String.valueOf(boot))) return false;
        Prefs.put(c, "welcome_boot", String.valueOf(boot));
        return SystemClock.elapsedRealtime() < 5 * 60_000;   // turned on in the middle of a day, it waits for the next start
    }

    private int px(float v) { return Math.round(v * u); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        if (getIntent().getBooleanExtra("pick", false)) {
            String p = Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE;
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[] {p}, 1);
            else picker();
        } else welcome();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) { picker(); }

    /** "arrange": the screen stays, and the remote moves its pieces */
    private boolean arranging;
    private final List<View> pieces = new ArrayList<>();
    private final List<String> places = new ArrayList<>();
    private int held;

    /** a piece and where the owner put it, as an offset from its usual place on a 1920 wide screen */
    private void place(View v, String key) {
        int[] at = offset(key);
        v.setTranslationX(px(at[0]));
        v.setTranslationY(px(at[1]));
        pieces.add(v);
        places.add(key);
    }

    private int[] offset(String key) {
        String[] p = Prefs.get(this, key, "").split(",");
        try { return new int[] {Integer.parseInt(p[0]), Integer.parseInt(p[1])}; }
        catch (RuntimeException e) { return new int[] {0, 0}; }
    }

    private void select(int i) {
        held = i;
        for (int k = 0; k < pieces.size(); k++) pieces.get(k).setForeground(k == i ? Glass.frame(px(24), px(6)) : null);
    }

    private void move(int dx, int dy) {
        View v = pieces.get(held);
        int[] where = new int[2], at = offset(places.get(held));
        v.getLocationOnScreen(where);
        // never off the screen
        dx = Math.max(-Math.round(where[0] / u), Math.min(dx, Math.round((root.getWidth() - where[0] - v.getWidth()) / u)));
        dy = Math.max(-Math.round(where[1] / u), Math.min(dy, Math.round((root.getHeight() - where[1] - v.getHeight()) / u)));
        at[0] += dx;
        at[1] += dy;
        Prefs.put(this, places.get(held), at[0] + "," + at[1]);
        v.setTranslationX(px(at[0]));
        v.setTranslationY(px(at[1]));
    }

    /** the designer's signature: always there, in one place; no setting reaches it */
    private void signature() {
        LinearLayout sign = new LinearLayout(this);
        sign.setLayoutDirection(L.dir(this));
        sign.setGravity(Gravity.CENTER_VERTICAL);
        // the maker's own words, as on his card: «made with ♥ love by», and the heart beats
        TextView before = line(ar ? "صُنع بكل" : "Made with", 26, Fonts.medium(this));
        final ImageView heart = new ImageView(this);
        heart.setImageResource(R.drawable.ic_heart);
        TextView after = line(ar ? "حب بواسطة" : "love by", 26, Fonts.medium(this));
        before.setAlpha(0.75f);
        after.setAlpha(0.75f);
        TextView name = line(ar ? "طارق صادق" : "Tarek Sadek", 30, Fonts.bold(this));
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(px(30), px(30));
        hl.leftMargin = hl.rightMargin = px(10);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
        nl.setMarginStart(px(14));
        sign.addView(before);
        sign.addView(heart, hl);
        sign.addView(after);
        sign.addView(name, nl);
        heart.postDelayed(new Runnable() {
            int count;
            @Override public void run() {   // lub-dub, a rest, again
                if (!heart.isAttachedToWindow()) return;
                heart.animate().scaleX(1.3f).scaleY(1.3f).setDuration(120).withEndAction(() -> heart.animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();
                heart.postDelayed(this, ++count % 2 == 1 ? 300 : 1200);
            }
        }, 500);
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        sl.bottomMargin = px(48);
        root.addView(sign, sl);
    }

    /** background, a soft dim, the logo and two lines, each its own layer */
    private void welcome() {
        arranging = getIntent().getBooleanExtra("arrange", false);
        final boolean anim = !arranging && yes(this, "welcome_anim");
        root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {0xFF22355A, 0xFF0B0F1A}));
        int screen = getResources().getDisplayMetrics().widthPixels;
        Bitmap bm = picture(this).exists() ? decode(Uri.fromFile(picture(this)), screen) : null;
        // the app's own artwork (from a Freepik template, credited in About)
        int art = R.drawable.welcome_bg;
        if (bm == null) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(getResources(), art, o);
            int k = 1;
            while (o.outWidth / (k * 2) >= screen) k *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = k;
            bm = BitmapFactory.decodeResource(getResources(), art, o);
        }
        if (bm != null) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(bm);
            root.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            View shade = new View(this);
            shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0x8C000000, 0x33000000, 0x00000000}));
            root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        }
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        View logo = null;
        if (yes(this, "welcome_logo")) {
            ImageView l = new ImageView(this);
            l.setImageResource(R.drawable.logo_mark);   // the symbol alone, no tile behind it
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(232), px(232));
            lp.bottomMargin = px(14);
            l.setPadding(px(16), px(16), px(16), px(16));
            col.addView(l, lp);
            logo = l;
        }
        TextView one = line(words(this, 1), 84, Fonts.bold(this));
        one.setPadding(px(32), px(10), px(32), px(10));
        col.addView(one, new LinearLayout.LayoutParams(-2, -2));
        TextView two = null;
        if (yes(this, "welcome_sub")) {
            two = line(words(this, 2), 40, Fonts.medium(this));
            two.setPadding(px(28), px(10), px(28), px(10));
            col.addView(two, new LinearLayout.LayoutParams(-2, -2));
        }
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(px(900), -2, Gravity.CENTER_VERTICAL | Gravity.LEFT);
        cl.leftMargin = px(150);
        col.setClipChildren(false);
        root.setClipChildren(false);
        root.addView(col, cl);
        if (logo != null) place(logo, "welcome_pos_logo");
        place(one, "welcome_pos_one");
        if (two != null) place(two, "welcome_pos_two");
        signature();
        setContentView(root);
        if (arranging) {
            TextView how = line(ar ? "\u200fOK: اختار العنصر · الأسهم: حرّكه · الرجوع: حفظ" : "OK: next piece · Arrows: move · Back: save", 26, Fonts.medium(this));
            how.setBackground(Glass.fill(0xB3202634, px(40)));
            how.setPadding(px(36), px(14), px(36), px(14));
            FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            hl.topMargin = px(40);
            root.addView(how, hl);
            select(0);
            return;
        }
        if (anim) {
            root.setAlpha(0f);
            root.animate().alpha(1f).setDuration(350).start();
            if (logo != null) {
                logo.setScaleX(0.92f);
                logo.setScaleY(0.92f);
                logo.animate().scaleX(1f).scaleY(1f).setDuration(700).start();
            }
            for (TextView t : new TextView[] {one, two}) {
                if (t == null) continue;
                t.setAlpha(0f);
                t.animate().alpha(1f).setStartDelay(t == one ? 250 : 400).setDuration(400).start();
            }
        }
        root.postDelayed(() -> {
            if (isFinishing()) return;
            left();   // the fade goes straight into the home
            if (!anim) finish();
            else root.animate().alpha(0f).setStartDelay(0).setDuration(300).withEndAction(this::finish).start();
        }, seconds(this) * 1000L);
    }

    private TextView line(String s, int size, android.graphics.Typeface face) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(0xFFFFFFFF);
        t.setTypeface(face);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (px(size)) * Fonts.k);
        t.setGravity(Gravity.CENTER);
        t.setShadowLayer(px(12), 0, px(3), 0x99000000);
        return t;
    }

    @Override
    public void finish() {
        left();
        super.finish();
        overridePendingTransition(0, 0);
    }

    @Override
    public boolean onKeyDown(int key, KeyEvent e) {
        if (getIntent().getBooleanExtra("pick", false)) {
            // Back goes up one folder before it leaves
            if (key == KeyEvent.KEYCODE_BACK && at != null) { browse(isTop(at) ? null : at.getParentFile()); return true; }
            return super.onKeyDown(key, e);
        }
        if (arranging) {
            if (key == KeyEvent.KEYCODE_DPAD_LEFT) move(-20, 0);
            else if (key == KeyEvent.KEYCODE_DPAD_RIGHT) move(20, 0);
            else if (key == KeyEvent.KEYCODE_DPAD_UP) move(0, -20);
            else if (key == KeyEvent.KEYCODE_DPAD_DOWN) move(0, 20);
            else if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER) { if (e.getRepeatCount() == 0) select((held + 1) % pieces.size()); }
            else if (key == KeyEvent.KEYCODE_BACK) finish();
            else return super.onKeyDown(key, e);
            return true;
        }
        if (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_BACK) { finish(); return true; }
        return super.onKeyDown(key, e);
    }

    private void picker() { browse(null); }

    private boolean isTop(File f) {
        for (File t : tops()) if (t.equals(f)) return true;
        return false;
    }

    /** the TV's own memory and every plugged stick */
    private List<File> tops() {
        List<File> out = new ArrayList<>();
        out.add(Environment.getExternalStorageDirectory());
        StorageManager sm = getSystemService(StorageManager.class);
        if (sm != null) for (StorageVolume v : sm.getStorageVolumes()) {
            if (v.isPrimary() || !Environment.MEDIA_MOUNTED.equals(v.getState())) continue;
            File r = Build.VERSION.SDK_INT >= 30 ? v.getDirectory() : v.getUuid() == null ? null : new File("/storage/" + v.getUuid());
            if (r != null) out.add(r);
        }
        return out;
    }

    private static boolean isPicture(File f) {
        String n = f.getName().toLowerCase(java.util.Locale.ROOT);
        return f.isFile() && (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp") || n.endsWith(".heic"));
    }

    private void browse(File dir) {
        at = dir;
        FrameLayout box = new FrameLayout(this);
        box.setLayoutDirection(L.dir(this));
        SettingsLook.background(this, box);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(px(90), px(60), px(90), px(60));
        page.setClipChildren(false);
        TextView head = line(dir == null ? (ar ? "صورة الترحيب" : "Welcome picture") : dir.getName(), 52, Fonts.bold(this));
        page.addView(head);
        TextView how = line(ar ? "من فلاشة أو ذاكرة التلفزيون، أو ابعتها من الموبايل وهتظهر هنا" : "From a USB stick or the TV, or send one from the phone and it shows here", 26, Fonts.regular(this));
        how.setAlpha(0.7f);
        page.addView(how);
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        grid.setClipChildren(false);
        grid.setPadding(0, px(30), 0, 0);
        View first;
        List<File> pictures = new ArrayList<>(), folders = new ArrayList<>();
        if (dir == null) {
            first = cell(grid, null);
            for (File f : tops()) folder(grid, f, f.equals(Environment.getExternalStorageDirectory()) ? (ar ? "ذاكرة التلفزيون" : "TV memory") : (ar ? "فلاشة" : "USB"));
            File[] sent = Library.mine(this).listFiles();
            if (sent != null) for (File f : sent) if (isPicture(f)) pictures.add(f);
        } else {
            File[] all = dir.listFiles();
            if (all != null) for (File f : all) {
                if (f.getName().startsWith(".") || f.getName().equals("Android")) continue;
                if (f.isDirectory()) folders.add(f); else if (isPicture(f)) pictures.add(f);
            }
            java.util.Collections.sort(folders);
            first = null;
            for (File f : folders) { View v = folder(grid, f, f.getName()); if (first == null) first = v; }
        }
        java.util.Collections.sort(pictures, (x, y) -> Long.compare(y.lastModified(), x.lastModified()));
        for (int i = 0; i < pictures.size() && i < 40; i++) { View v = cell(grid, Uri.fromFile(pictures.get(i))); if (first == null) first = v; }
        page.addView(grid);
        if (dir != null && first == null) {
            TextView hint = line(ar ? "مفيش صور هنا. ارجع واختار فولدر تاني" : "No pictures here", 30, Fonts.regular(this));
            hint.setPadding(0, px(40), 0, 0);
            page.addView(hint);
        }
        scroll.addView(page);
        box.addView(scroll);
        setContentView(box);
        if (first != null) first.requestFocus(); else scroll.requestFocus();
    }

    private View folder(GridLayout grid, final File dir, String name) {
        FrameLayout box = tile(grid);
        TextView t = line(name, 32, Fonts.medium(this));
        box.addView(t, new FrameLayout.LayoutParams(-1, -1));
        box.setOnClickListener(v -> browse(dir));
        return box;
    }

    private FrameLayout tile(GridLayout grid) {
        final FrameLayout box = new FrameLayout(this);
        box.setFocusable(true);
        box.setClickable(true);
        box.setBackground(Glass.fill(0x33FFFFFF, px(24)));
        box.setClipToOutline(true);
        box.setOnFocusChangeListener((v, f) -> {
            box.setForeground(f ? Glass.frame(px(24), px(8)) : null);
            box.animate().scaleX(f ? 1.06f : 1f).scaleY(f ? 1.06f : 1f).setDuration(150).start();
        });
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = px(405);
        lp.height = px(228);
        lp.setMargins(px(15), px(15), px(15), px(15));
        grid.addView(box, lp);
        return box;
    }

    private View cell(GridLayout grid, final Uri uri) {
        final FrameLayout box = tile(grid);
        if (uri == null) {
            box.addView(line(ar ? "الخلفية الأساسية" : "Default background", 32, Fonts.medium(this)), new FrameLayout.LayoutParams(-1, -1));
        } else {
            final ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            box.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            new Thread(() -> { Bitmap b = decode(uri, 480); if (b != null) iv.post(() -> iv.setImageBitmap(b)); }).start();
        }
        box.setOnClickListener(v -> {
            if (uri == null) picture(this).delete();
            else {
                Bitmap b = decode(uri, getResources().getDisplayMetrics().widthPixels);
                if (b == null) return;
                try (OutputStream out = new FileOutputStream(picture(this))) { b.compress(Bitmap.CompressFormat.JPEG, 90, out); } catch (Exception e) { return; }
            }
            finish();
        });
        return box;
    }

    private Bitmap decode(Uri uri, int width) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, null, o); }
            int s = 1;
            while (o.outWidth / (s * 2) >= width) s *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = s;
            try (InputStream in = getContentResolver().openInputStream(uri)) { return BitmapFactory.decodeStream(in, null, o); }
        } catch (Exception | OutOfMemoryError e) { return null; }
    }
}
