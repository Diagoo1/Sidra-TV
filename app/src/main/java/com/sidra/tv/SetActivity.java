package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Making or changing one of the person's sets: a name, the library's sections along the top, and the photos under them. OK on a photo
 * puts it in the set or takes it out. Saving makes the set the home's background.
 */
public class SetActivity extends Activity {
    private static final String CHOSEN = "chosen", MINE = "mine";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService thumbs = Executors.newFixedThreadPool(2), work = Executors.newSingleThreadExecutor();
    /** the name each photo has inside the set → where it comes from ("lib:<path in the library>" or "path:<file on the TV>") */
    private final Map<String, String> chosen = new LinkedHashMap<>();
    /** the same names → the small picture to show */
    private final Map<String, String> small = new LinkedHashMap<>();
    private final List<TextView> chips = new ArrayList<>();
    private final List<String> keys = new ArrayList<>();
    private JSONObject cat;
    private boolean ar, saving, sure;
    private float u;
    private String id, section = CHOSEN;
    private EditText name;
    private TextView save, hint;
    private LinearLayout photos;
    private ScrollView scroll;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }

    private String t(String a, String e) { return ar ? a : e; }

    private TextView text(String s, float size, int color, android.graphics.Typeface face) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        v.setTextColor(color);
        v.setTypeface(face);
        v.setIncludeFontPadding(false);
        return v;
    }

    /** a pill button: white when focused, like every button in the app */
    private TextView button(String s) {
        final TextView v = text(s, 25, 0xFFFFFFFF, Fonts.medium(this));
        v.setPadding(px(30), px(13), px(30), px(15));
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnFocusChangeListener((x, f) -> paint());
        return v;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        cat = Library.cached(this);
        if (cat == null) cat = new JSONObject();
        id = getIntent().getStringExtra("id");
        final boolean fresh = id == null;
        if (fresh) id = String.valueOf(System.currentTimeMillis());
        else for (File f : PhotoSets.files(this, id)) {
            chosen.put(f.getName(), "path:" + f.getPath());
            small.put(f.getName(), f.getPath());
        }

        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        SettingsLook.background(this, root);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        LinearLayout head = new LinearLayout(this);
        head.setLayoutDirection(L.dir(this));
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(px(80), px(44), px(80), px(20));
        name = new EditText(this);
        name.setSingleLine(true);
        name.setText(fresh ? L.digits(this, t("مجموعتي ", "My set ") + (PhotoSets.all(this).size() + 1)) : PhotoSets.name(this, id));
        name.setTextSize(TypedValue.COMPLEX_UNIT_PX, (34 * u) * Fonts.k);
        name.setTextColor(0xFFFFFFFF);
        name.setTypeface(Fonts.bold(this));
        name.setImeOptions(EditorInfo.IME_ACTION_DONE);
        name.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(24)});
        name.setShowSoftInputOnFocus(false);   // the keyboard comes when OK is pressed, not just by passing over
        name.setOnClickListener(v -> {
            android.view.inputmethod.InputMethodManager k = (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (k != null) k.showSoftInput(name, 0);
        });
        name.setPadding(px(30), px(10), px(30), px(14));
        name.setBackground(Glass.fill(SettingsLook.GLASS, px(30)));
        name.setOnFocusChangeListener((v, f) -> name.setForeground(f ? Glass.frame(px(30), px(7)) : null));
        head.addView(name, new LinearLayout.LayoutParams(px(560), -2));
        hint = text("", 21, 0x9EFFFFFF, Fonts.regular(this));
        hint.setPadding(px(26), 0, px(26), 0);
        head.addView(hint, new LinearLayout.LayoutParams(0, -2, 1f));
        save = button("");
        save.setOnClickListener(v -> save());
        head.addView(save);
        if (!fresh) {
            final TextView drop = button(t("حذف المجموعة", "Delete the set"));
            drop.setOnClickListener(v -> {
                if (!sure) { sure = true; drop.setText(t("اضغط مرة أخرى للحذف", "Press again to delete")); return; }
                PhotoSets.delete(this, id);
                if (("set:" + id).equals(Backdrop.chosen(this))) Prefs.put(this, "bg_source", "builtin");
                stamp();
                finish();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.setMarginStart(px(14));
            head.addView(drop, lp);
            chips.add(drop);
            keys.add(null);
        }
        chips.add(save);
        keys.add(null);
        column.addView(head, new LinearLayout.LayoutParams(-1, -2));

        HorizontalScrollView along = new HorizontalScrollView(this);
        along.setHorizontalScrollBarEnabled(false);
        LinearLayout line = new LinearLayout(this);
        line.setLayoutDirection(L.dir(this));
        line.setPadding(px(6), px(6), px(6), px(6));
        chip(line, CHOSEN, "");
        for (JSONObject s : Library.list(cat, "categories"))
            if (!Library.photosOf(cat, s.optString("id")).isEmpty()) chip(line, s.optString("id"), Library.name(this, s));
        File[] own = Library.mine(this).listFiles();
        if (own != null && own.length > 0) chip(line, MINE, t("صوري", "My photos"));
        along.addView(line);
        along.setBackground(Glass.fill(0x1FFFFFFF, px(60)));   // the bar stays round however far it is scrolled
        along.setClipToOutline(true);
        along.setLayoutDirection(L.dir(this));
        if (ar) along.post(() -> along.fullScroll(View.FOCUS_RIGHT));   // start from the first button
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, -2);
        al.setMargins(px(74), 0, px(74), px(8));
        column.addView(along, al);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        photos = new LinearLayout(this);
        photos.setOrientation(LinearLayout.VERTICAL);
        photos.setPadding(px(68), px(10), px(68), px(60));
        photos.setClipChildren(false);
        photos.setClipToPadding(false);
        scroll.addView(photos);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        if (fresh && keys.size() > 2) for (String k : keys) if (k != null && !k.equals(CHOSEN)) { section = k; break; }
        fill();
        paint();
        for (int i = 0; i < keys.size(); i++) if (section.equals(keys.get(i))) chips.get(i).requestFocus();
    }

    private void chip(LinearLayout line, final String key, String label) {
        TextView c = button(label);
        c.setOnClickListener(v -> { section = key; fill(); paint(); scroll.scrollTo(0, 0); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginStart(px(2));
        lp.setMarginEnd(px(2));
        line.addView(c, lp);
        chips.add(c);
        keys.add(key);
    }

    private void paint() {
        for (int i = 0; i < chips.size(); i++) {
            TextView c = chips.get(i);
            String key = keys.get(i);
            boolean f = c.isFocused(), on = c == save || section.equals(key);
            boolean inBar = key != null;
            c.setBackground(Glass.fill(f ? 0xFFFFFFFF : on ? 0x5CFFFFFF : inBar ? 0 : SettingsLook.GLASS, px(40)));
            c.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            if (CHOSEN.equals(key)) c.setText(L.digits(this, t("المختارة (", "Chosen (") + chosen.size() + ")"));
        }
        if (!saving) save.setText(t("حفظ وتشغيل", "Save and use"));
        hint.setText(t("اضغط OK على الصورة لإضافتها أو إزالتها", "Press OK on a photo to add or remove it"));
    }

    /** the photos of the section on show, five to a row */
    private void fill() {
        photos.removeAllViews();
        if (section.equals(CHOSEN)) {
            for (String n : new ArrayList<>(chosen.keySet())) tile(n, chosen.get(n), small.get(n));
            if (chosen.isEmpty()) {
                TextView none = text(t("لم تختر صوراً بعد. افتح قسماً من الأعلى", "No photos yet. Open a section above"), 28, Glass.TEXT, Fonts.medium(this));
                none.setGravity(Gravity.CENTER);
                none.setPadding(0, px(80), 0, 0);
                photos.addView(none, new LinearLayout.LayoutParams(-1, -2));
            }
        } else if (section.equals(MINE)) {
            File[] own = Library.mine(this).listFiles();
            if (own != null) for (File f : own) if (f.getName().endsWith(".jpg")) tile("mine_" + f.getName(), "path:" + f.getPath(), f.getPath());
        } else {
            for (JSONObject p : Library.photosOf(cat, section)) {
                String rel = p.optString("file");
                tile(new File(rel).getName(), "lib:" + rel, "lib:" + p.optString("thumb"));
            }
        }
    }

    private void tile(final String as, final String from, final String picture) {
        final FrameLayout tile = new FrameLayout(this);
        tile.setFocusable(true);
        tile.setClickable(true);
        final FrameLayout inside = new FrameLayout(this);
        inside.setBackgroundColor(0x1FFFFFFF);
        inside.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(22)); }
        });
        inside.setClipToOutline(true);
        final ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        inside.addView(image, new FrameLayout.LayoutParams(-1, -1));
        final ImageView tick = new ImageView(this);
        tick.setImageResource(R.drawable.ic_tick);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(px(46), px(46), Gravity.BOTTOM | Gravity.END);
        tl.setMargins(px(12), px(12), px(12), px(12));
        inside.addView(tick, tl);
        tile.setPadding(px(9), px(9), px(9), px(9));
        tile.addView(inside, new FrameLayout.LayoutParams(-1, -1));
        final Runnable look = () -> {
            tick.setVisibility(chosen.containsKey(as) ? View.VISIBLE : View.GONE);   // the tick says "chosen"
            tile.setBackground(tile.isFocused() ? Glass.hug(px(30)) : null);   // the glass says "here"
        };
        look.run();
        tile.setOnFocusChangeListener((v, f) -> {
            look.run();
            tile.animate().scaleX(f ? 1.06f : 1f).scaleY(f ? 1.06f : 1f).setDuration(200).start();
        });
        tile.setOnClickListener(v -> {
            if (saving) return;
            if (chosen.containsKey(as)) chosen.remove(as);
            else { chosen.put(as, from); small.put(as, picture); }
            look.run();
            paint();
        });
        LinearLayout row = photos.getChildCount() == 0 ? null : (LinearLayout) photos.getChildAt(photos.getChildCount() - 1);
        if (row == null || row.getChildCount() == 5) {
            row = new LinearLayout(this);
            row.setLayoutDirection(L.dir(this));
            row.setClipChildren(false);
            row.setClipToPadding(false);
            row.setPadding(0, px(12), 0, px(12));
            photos.addView(row);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(340), px(199));
        lp.setMarginStart(px(8));
        lp.setMarginEnd(px(8));
        row.addView(tile, lp);

        final Context app = getApplicationContext();
        thumbs.execute(() -> {
            try {
                boolean lib = picture.startsWith("lib:");
                String path = lib ? Library.get(app, picture.substring(4)).getPath() : picture;
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(path, o);
                o.inSampleSize = 1;
                while (o.outWidth / (o.inSampleSize * 2) >= 320) o.inSampleSize *= 2;
                o.inJustDecodeBounds = false;
                final Bitmap bm = BitmapFactory.decodeFile(path, o);
                main.post(() -> image.setImageBitmap(bm));
            } catch (IOException ignored) { }
        });
    }

    /** brings every chosen photo into the set's folder, drops the ones taken out, and shows the set on the home */
    private void save() {
        if (saving) return;
        if (chosen.isEmpty()) { Toast.makeText(this, t("اختر صورة واحدة على الأقل", "Choose at least one photo"), Toast.LENGTH_SHORT).show(); return; }
        saving = true;
        save.setText(t("جارٍ الحفظ…", "Saving…"));
        final Context app = getApplicationContext();
        final Map<String, String> want = new LinkedHashMap<>(chosen);
        final String typed = name.getText().toString().trim();
        work.execute(() -> {
            boolean ok = true;
            try {
                for (Map.Entry<String, String> e : want.entrySet()) {
                    if (new File(PhotoSets.dir(app, id), e.getKey()).length() > 0) continue;
                    String from = e.getValue();
                    PhotoSets.add(app, id, e.getKey(), from.startsWith("lib:") ? Library.get(app, from.substring(4)) : new File(from.substring(5)));
                }
                for (File f : PhotoSets.files(app, id)) if (!want.containsKey(f.getName())) f.delete();
                PhotoSets.rename(app, id, typed.isEmpty() ? t("مجموعتي", "My set") : typed);
            } catch (IOException e) { ok = false; }
            final boolean done = ok;
            main.post(() -> {
                saving = false;
                if (isDestroyed()) return;
                if (!done) { Toast.makeText(app, t("تعذّر الحفظ. تأكد من الإنترنت", "Could not save. Check the internet"), Toast.LENGTH_LONG).show(); paint(); return; }
                Prefs.put(this, "bg_source", "set:" + id);
                stamp();
                Toast.makeText(app, t("تم الحفظ، وهي الخلفية الآن", "Saved, and showing now"), Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    private void stamp() { Prefs.put(this, "bg_stamp", String.valueOf(System.currentTimeMillis())); Prefs.bump(this); }

    @Override protected void onDestroy() { thumbs.shutdownNow(); work.shutdown(); super.onDestroy(); }
}
