package com.sidra.tv;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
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
 * Photos that are already on the TV or on a USB stick, to use as backgrounds. The person browses to a folder (first the place: the
 * TV's memory or a stick), marks the photos they want or the whole folder; each is copied, no larger than the screen needs, next to the photos sent from the phone ("My photos"), so it
 * stays when the stick is taken out. Opened with "manage", it shows "My photos" instead, to remove the ones no longer wanted.
 */
public class PhotosActivity extends Activity {
    private static final int PAGE_SIZE=24, ASK=3;
    private boolean card,loaded;
    private int offset,columns;
    private TextView columnsButton,rotationButton;
    private String rotation;
    private final Set<String> known=new java.util.HashSet<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService work = Executors.newFixedThreadPool(2);
    private final Set<Uri> picked = new LinkedHashSet<>();
    private boolean ar, copying, manage;
    private boolean video;   // choosing one video for the live wallpaper, instead of photos
    /** the folder on screen; null is the list of places (the TV's memory, each stick) */
    private File dir;
    private final List<Place> places = new ArrayList<>();
    private final List<Place> folders = new ArrayList<>();
    private List<Uri> here = new ArrayList<>();
    private volatile int shownNo;
    private TextView where;
    private TextView all;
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
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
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
        manage = getIntent().getBooleanExtra("manage", false);
        card=manage&&getIntent().getBooleanExtra("card",false);
        columns=Prefs.number(this,"photo_columns",3,1,5);
        rotation=Prefs.get(this,"photo_rotation","slide");
        video = getIntent().getBooleanExtra("video", false);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(L.dir(this));
        SettingsLook.background(this, root);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = text(video ? t("فيديو من الجهاز", "A video on this TV") : card?t("صور الكارت","Card photos"):manage ? t("صوري", "My photos") : t("صور من الجهاز", "Photos on this TV"), 52, 0xFFFFFFFF, Fonts.bold(this));
        title.setPadding(0, px(46), 0, px(22));
        column.addView(title);
        add = text("", 28, 0xFFFFFFFF, Fonts.medium(this));
        add.setPadding(px(40), px(13), px(40), px(15));
        add.setFocusable(true);
        add.setClickable(true);
        add.setOnFocusChangeListener((v, f) -> paintAdd());
        add.setOnClickListener(v -> { if(card)saveCard();else if (manage) remove(); else copy(); });
        all = text("", 28, 0xFFFFFFFF, Fonts.medium(this));
        all.setPadding(px(34), px(13), px(34), px(15));
        all.setFocusable(true);
        all.setClickable(true);
        all.setOnFocusChangeListener((v, f) -> paintAdd());
        all.setOnClickListener(v -> {
            if (picked.containsAll(here)) picked.removeAll(here); else picked.addAll(here);
            grid(null);
            all.postDelayed(all::requestFocus, 160);   // the new tiles ask for the focus first
            paintAdd();
        });
        LinearLayout bar = new LinearLayout(this);
        bar.setLayoutDirection(L.dir(this));
        if(manage){
            TextView browse=text(t("إضافة من الملفات","Add from files"),28,Glass.TEXT,Fonts.medium(this));
            browse.setPadding(px(34),px(13),px(34),px(15));
            browse.setFocusable(true);
            browse.setBackground(Glass.fill(SettingsLook.GLASS,px(40)));
            browse.setOnFocusChangeListener((v,on)->{
                browse.setBackground(Glass.fill(on?0xffffffff:SettingsLook.GLASS,px(40)));
                browse.setTextColor(on?SettingsLook.INK:Glass.TEXT);
            });
            browse.setOnClickListener(v->importPhotos());
            bar.addView(browse);
            TextView pin=text(t("صور الكارت","Card photos"),28,Glass.TEXT,Fonts.medium(this));
            pin.setPadding(px(26),px(13),px(26),px(15));
            pin.setFocusable(true);
            pin.setBackground(Glass.fill(SettingsLook.GLASS,px(40)));
            pin.setOnFocusChangeListener((v,on)->{
                pin.setBackground(Glass.fill(on?0xffffffff:SettingsLook.GLASS,px(40)));
                pin.setTextColor(on?SettingsLook.INK:Glass.TEXT);
            });
            if(card){
                columnsButton=pin;
                columnLabel();
                pin.setOnClickListener(v->{columns=columns%5+1;columnLabel();});
            }else pin.setOnClickListener(v->startActivity(new android.content.Intent(this,PhotosActivity.class)
                .putExtra("manage",true).putExtra("card",true)));
            LinearLayout.LayoutParams space=new LinearLayout.LayoutParams(-2,-2);
            space.setMarginStart(px(18));bar.addView(pin,space);
            if(card){
                rotationButton=text("",26,Glass.TEXT,Fonts.medium(this));
                rotationButton.setFocusable(true);
                rotationButton.setBackground(Glass.fill(SettingsLook.GLASS,px(40)));
                rotationButton.setPadding(px(24),px(13),px(24),px(15));
                rotationButton.setOnFocusChangeListener((v,on)->{
                    v.setBackground(Glass.fill(on?0xffffffff:SettingsLook.GLASS,px(40)));
                    rotationButton.setTextColor(on?SettingsLook.INK:Glass.TEXT);
                });
                rotationButton.setOnClickListener(v->{
                    rotation=rotation.equals("slide")?"one":rotation.equals("one")?"group":rotation.equals("group")?"still":"slide";
                    columnLabel();
                });
                columnLabel();
                bar.addView(rotationButton,new LinearLayout.LayoutParams(space));
            }
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
            lp.setMarginStart(px(18));bar.addView(add,lp);
        }else bar.addView(add);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-2, -2);
        gap.setMarginStart(px(18));
        bar.addView(all, gap);
        column.addView(bar, new LinearLayout.LayoutParams(-2, -2));
        where = text("", 24, 0xC7FFFFFF, Fonts.medium(this));
        where.setSingleLine(true);
        where.setEllipsize(android.text.TextUtils.TruncateAt.START);
        where.setPadding(px(80), px(18), px(80), 0);
        if (!manage) column.addView(where, new LinearLayout.LayoutParams(-2, -2));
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
        if (video) ((View) add.getParent()).setVisibility(View.GONE);   // one press on a video is the whole choice
        if (manage) mine();
        else if (allowed()) browse(null, null);
        else requestPermissions(new String[] {permission()}, ASK);
    }

    private String permission() { return Build.VERSION.SDK_INT >= 33 ? (video ? Manifest.permission.READ_MEDIA_VIDEO : Manifest.permission.READ_MEDIA_IMAGES) : Manifest.permission.READ_EXTERNAL_STORAGE; }

    private boolean allowed() { return checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED; }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (code != ASK) return;
        if (allowed()) browse(null, null);
        else message(t("لم يُسمح بقراءة الملفات. اسمح لسِدرة من إعدادات التطبيقات", "Sidra is not allowed to read the files. Allow it in the app settings"));
    }

    private void message(String s) {
        page.removeAllViews();
        TextView v = text(s, 28, Glass.TEXT, Fonts.medium(this));
        v.setPadding(0, px(80), 0, 0);
        page.addView(v, new LinearLayout.LayoutParams(-1, -2));
    }

    /** a place or a folder, with how many photos sit directly in it */
    private static final class Place {
        final File at;
        final String name;
        final int photos, inside;
        Place(File at, String name, int photos, int inside) { this.at = at; this.name = name; this.photos = photos; this.inside = inside; }
    }

    private static boolean isPhoto(String name) {
        String n = name.toLowerCase(java.util.Locale.ROOT);
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp") || n.endsWith(".heic");
    }

    private boolean wanted(String name) {
        if (!video) return isPhoto(name);
        String n = name.toLowerCase(java.util.Locale.ROOT);
        return n.endsWith(".mp4") || n.endsWith(".mkv") || n.endsWith(".webm") || n.endsWith(".mov") || n.endsWith(".m4v");
    }

    private Place look(File at, String name) {
        int photos = 0, inside = 0;
        File[] all = at.listFiles();
        if (all != null) for (File f : all) {
            if (f.getName().startsWith(".")) continue;
            if (f.isDirectory()) inside++; else if (wanted(f.getName())) photos++;
        }
        return new Place(at, name, photos, inside);
    }

    /** the TV's own memory, then every stick or card that is plugged in */
    private List<Place> volumes() {
        List<Place> out = new ArrayList<>();
        out.add(look(Environment.getExternalStorageDirectory(), t("ذاكرة التلفزيون", "TV memory")));
        StorageManager sm = getSystemService(StorageManager.class);
        if (sm != null) for (StorageVolume v : sm.getStorageVolumes()) {
            if (v.isPrimary() || !Environment.MEDIA_MOUNTED.equals(v.getState())) continue;
            File root = Build.VERSION.SDK_INT >= 30 ? v.getDirectory() : v.getUuid() == null ? null : new File("/storage/" + v.getUuid());
            if (root != null) out.add(look(root, t("فلاشة · ", "USB · ") + v.getDescription(this)));
        }
        return out;
    }

    /** shows a folder (or, for null, the places); the focus lands on "from" when coming back out of it */
    private void browse(final File to, final File from) {
        final int mine = ++shownNo;
        message(t("لحظة…", "One moment…"));
        work.execute(() -> {
            final List<Place> sub = new ArrayList<>();
            final List<File> photos = new ArrayList<>();
            if (to == null) sub.addAll(volumes());
            else {
                File[] all = to.listFiles();
                if (all != null) for (File f : all) {
                    String n = f.getName();
                    if (n.startsWith(".") || (n.equals("Android") && isRoot(to))) continue;
                    if (f.isDirectory()) sub.add(look(f, n)); else if (wanted(n)) photos.add(f);
                }
                // folders with photos first, then by name
                sub.sort((x, y) -> rank(x) != rank(y) ? rank(x) - rank(y) : x.name.compareToIgnoreCase(y.name));
                photos.sort((x, y) -> Long.compare(y.lastModified(), x.lastModified()));
            }
            main.post(() -> {
                if (isDestroyed() || mine != shownNo) return;
                dir = to;
                if (to == null) { places.clear(); places.addAll(sub); }
                folders.clear();
                folders.addAll(sub);
                here = new ArrayList<>();
                for (int i = 0; i < photos.size(); i++) here.add(Uri.fromFile(photos.get(i)));
                offset=0;grid(from);
                paintWhere(photos.size());
                paintAdd();
            });
        });
    }

    private static int rank(Place p) { return p.photos > 0 ? 0 : p.inside > 0 ? 1 : 2; }

    private boolean isRoot(File f) { for (Place p : places) if (p.at.equals(f)) return true; return false; }

    private void paintWhere(int total) {
        if (dir == null) { where.setText(t("اختر المكان", "Choose where to look")); return; }
        String path = dir.getPath();
        for (Place p : places) if (path.startsWith(p.at.getPath())) { path = p.name + path.substring(p.at.getPath().length()).replace("/", ar ? "  \u200F/  " : "  /  "); break; }
        String count = video ? t(total + " فيديو", total + " videos") : t(total + " صورة", total + " photos");
        where.setText(L.digits(this, total == 0 ? path : path + (ar ? "\u200F" : "") + "   •   " + count));
    }

    /** "My photos", newest first */
    private void importPhotos() {
        startActivityForResult(new android.content.Intent(this,PhotosActivity.class)
                .putExtra("album_only",true), 42);
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent intent){
        super.onActivityResult(request,result,intent);
        if(request==42 && result==RESULT_OK){if(!card)picked.clear();offset=0;mine();}
    }
    private void mine() {
        File[] have = Library.mine(this).listFiles();
        here = new ArrayList<>();
        if (have != null) {
            java.util.Arrays.sort(have, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            for (File f : have)if(f.isFile()&&!f.isHidden())here.add(Uri.fromFile(f));
            if(card){
                String value=Prefs.get(this,"photo_selection","");
                java.util.Map<String,Uri> index=new java.util.LinkedHashMap<>();
                for(Uri uri:here){
                    String name=new File(uri.getPath()).getName();
                    index.put(name,uri);
                    if(loaded&&!known.contains(name))picked.add(uri);
                }
                if(!loaded){
                    if(value.isEmpty())picked.addAll(here);
                    else try{
                        org.json.JSONArray names=new org.json.JSONArray(value);
                        for(int i=0;i<names.length();i++){
                            Uri uri=index.get(names.optString(i));if(uri!=null)picked.add(uri);
                        }
                    }catch(org.json.JSONException ignored){}
                }
                known.addAll(index.keySet());loaded=true;
            }
        }
        if (here.isEmpty()) message(t("لا توجد صور في «صوري»", "My photos is empty"));
        else grid(null);
        paintAdd();
    }

    private LinearLayout line() {
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(L.dir(this));
        row.setClipChildren(false);
        row.setClipToPadding(false);
        row.setPadding(0, px(14), 0, px(10));
        page.addView(row);
        return row;
    }

    private void put(LinearLayout row, View v, int height) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(422), px(height));
        lp.setMarginStart(px(12));
        lp.setMarginEnd(px(12));
        row.addView(v, lp);
    }

    /** the folders first, then the photos */
    private void grid(File focus) {
        page.removeAllViews();
        View first = null, wanted = null;
        LinearLayout row = null;
        if (!manage) for (final Place p : folders) {
            if (row == null || row.getChildCount() == 4) row = line();
            View card = folder(p);
            put(row, card, 120);
            if (first == null) first = card;
            if (p.at.equals(focus)) wanted = card;
        }
        row = null;
        offset=Math.min(offset,Math.max(0,(here.size()-1)/PAGE_SIZE*PAGE_SIZE));
        if(offset>0)pageLink(-1);
        for (Uri uri : here.subList(offset,Math.min(here.size(),offset+PAGE_SIZE))) {
            if (row == null || row.getChildCount() == 4) row = line();
            View tile = tile(uri);
            put(row, tile, 238);
            if (first == null) first = tile;
        }
        if(offset+PAGE_SIZE<here.size())pageLink(1);
        if (folders.isEmpty() && here.isEmpty() && !manage) {
            TextView none = text(video ? t("لا يوجد فيديو في هذا المجلد. اضغط رجوع", "No videos in this folder. Press Back") : t("لا توجد صور في هذا المجلد. اضغط رجوع", "No photos in this folder. Press Back"), 28, Glass.TEXT, Fonts.medium(this));
            none.setPadding(0, px(80), 0, 0);
            page.addView(none, new LinearLayout.LayoutParams(-1, -2));
        }
        if (dir == null && !manage && folders.size() == 1) {
            TextView hint = text(t("وصّل فلاشة لتظهر هنا", "Plug in a USB stick and it appears here"), 24, 0x9EFFFFFF, Fonts.regular(this));
            hint.setPadding(0, px(60), 0, 0);
            page.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        }
        final View go = wanted != null ? wanted : first;
        if (go != null) go.postDelayed(go::requestFocus, 80);   // after it is laid out: before that, focus is refused
    }

    private void pageLink(int direction){
        TextView link=text(direction>0?t("الصور التالية","Next photos"):t("الصور السابقة","Previous photos"),28,Glass.TEXT,Fonts.medium(this));
        link.setFocusable(true);link.setGravity(Gravity.CENTER);
        link.setBackground(Glass.fill(SettingsLook.GLASS,px(30)));
        link.setOnFocusChangeListener((v,f)->{
            link.setBackground(Glass.fill(f?0xffffffff:SettingsLook.GLASS,px(30)));
            link.setTextColor(f?SettingsLook.INK:Glass.TEXT);
        });
        link.setOnClickListener(v->{offset+=direction*PAGE_SIZE;shownNo++;grid(null);});
        page.addView(link,new LinearLayout.LayoutParams(-1,px(80)));
    }

    private View folder(final Place p) {
        final LinearLayout card = new LinearLayout(this);
        card.setLayoutDirection(L.dir(this));
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(px(26), 0, px(22), 0);
        card.setFocusable(true);
        card.setClickable(true);
        final ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_folder);
        card.addView(icon, new LinearLayout.LayoutParams(px(58), px(58)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        final TextView name = text(p.name, 27, 0xFFFFFFFF, Fonts.medium(this));
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setGravity(Gravity.START);
        name.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);   // an English name sits with the Arabic ones
        words.addView(name, new LinearLayout.LayoutParams(-1, -2));
        String about = p.photos > 0 ? (video ? t(p.photos + " فيديو", p.photos + " videos") : t(p.photos + " صورة", p.photos + " photos")) : p.inside > 0 ? t(p.inside + " مجلد", p.inside + " folders") : t("فارغ", "Empty");
        final TextView count = text(L.digits(this, about), 20, 0x9EFFFFFF, Fonts.regular(this));
        count.setGravity(Gravity.START);
        count.setPadding(0, px(6), 0, 0);
        words.addView(count, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, -2, 1f);
        wl.setMarginStart(px(22));
        card.addView(words, wl);
        final java.util.function.Consumer<Boolean> paint = f -> {
            card.setBackground(Glass.fill(f ? 0xFFFFFFFF : SettingsLook.GLASS, px(26)));
            icon.setColorFilter(f ? SettingsLook.INK : p.photos > 0 ? Glass.GOLD : 0xB3FFFFFF);
            name.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            count.setTextColor(f ? SettingsLook.INK_SUB : 0x9EFFFFFF);
        };
        paint.accept(false);
        card.setOnFocusChangeListener((v, f) -> {
            paint.accept(f);
            card.animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).setDuration(200).start();
        });
        card.setOnClickListener(v -> browse(p.at, null));
        return card;
    }

    /** Back climbs out one folder at a time */
    @Override
    public void onBackPressed() {
        if (manage || dir == null || copying) super.onBackPressed();
        else browse(isRoot(dir) ? null : dir.getParentFile(), dir);
    }

    private View tile(final Uri uri) {
        final FrameLayout tile = new FrameLayout(this);
        tile.setFocusable(true);
        tile.setClickable(true);
        final FrameLayout inside = new FrameLayout(this);
        inside.setBackgroundColor(0x24FFFFFF);
        inside.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(22)); }
        });
        inside.setClipToOutline(true);
        tile.setPadding(px(9), px(9), px(9), px(9));
        tile.addView(inside, new FrameLayout.LayoutParams(-1, -1));
        final ImageView picture = new ImageView(this);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        inside.addView(picture, new FrameLayout.LayoutParams(-1, -1));
        final ImageView check = new ImageView(this);
        check.setImageResource(R.drawable.ic_tick);
        // a marked photo carries the tick; the one under the remote is held in glass
        final Runnable look = () -> {
            check.setVisibility(picked.contains(uri) ? View.VISIBLE : View.GONE);
            tile.setBackground(tile.isFocused() ? Glass.hug(px(30)) : null);
        };
        look.run();
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(px(46), px(46), Gravity.BOTTOM | Gravity.END);
        at.setMargins(px(12), px(12), px(12), px(12));
        inside.addView(check, at);
        tile.setOnFocusChangeListener((v, f) -> {
            look.run();
            tile.animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).setDuration(200).start();
        });
        if (video && uri.getPath() != null) {   // the file's name along the bottom: stills can look alike
            TextView name = text(new File(uri.getPath()).getName(), 20, 0xFFFFFFFF, Fonts.medium(this));
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            name.setPadding(px(14), px(8), px(14), px(10));
            name.setBackgroundColor(0x80081430);
            inside.addView(name, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        }
        tile.setOnClickListener(v -> {
            if (video) { useVideo(new File(uri.getPath())); return; }
            if (!picked.remove(uri)) picked.add(uri);
            look.run();
            paintAdd();
        });
        final Context app = getApplicationContext();
        final int mine = shownNo;
        work.execute(() -> {
            if (mine != shownNo) return;   // the person has already moved to another folder
            try {
                final Bitmap small = video ? MyVideo.frame(new File(uri.getPath()), 422) : Build.VERSION.SDK_INT >= 29 && !"file".equals(uri.getScheme()) ? app.getContentResolver().loadThumbnail(uri, new Size(422, 238), null) : decode(app, uri, 422);
                main.post(() -> picture.setImageBitmap(small));
            } catch (IOException | RuntimeException | OutOfMemoryError ignored) { }
        });
        return tile;
    }

    /** keeps a copy of the video and puts it behind the home */
    private void useVideo(final File from) {
        if (copying) return;
        if (from.length() > MyVideo.MOST || from.length() > getFilesDir().getUsableSpace() - (200L << 20)) {
            Toast.makeText(this, L.digits(this, t("الفيديو كبير على مساحة التلفزيون (الحد 300 ميجا)", "The video is too big for the TV (300 MB at most)")), Toast.LENGTH_LONG).show();
            return;
        }
        copying = true;
        where.setText(t("جارٍ تجهيز الفيديو…", "Getting the video ready…"));
        final Context app = getApplicationContext();
        work.execute(() -> {
            boolean ok = true;
            try { MyVideo.keep(app, from); } catch (IOException e) { ok = false; }
            final boolean done = ok;
            main.post(() -> {
                copying = false;
                if (done) {
                    Prefs.put(this, "bg_source", "video");
                    Prefs.put(this, "bg_stamp", String.valueOf(System.currentTimeMillis()));
                    Prefs.bump(this);
                }
                Toast.makeText(app, done ? t("الفيديو صار خلفية الشاشة", "The video is now the background") : t("التلفزيون لا يستطيع تشغيل هذا الفيديو", "The TV cannot play this video"), Toast.LENGTH_LONG).show();
                if (done) finish();
            });
        });
    }

    private void paintAdd() {
        add.setVisibility(manage&&here.isEmpty()?View.GONE:View.VISIBLE);
        boolean f = add.isFocused();
        String n = String.valueOf(picked.size());
        add.setText(L.digits(this, copying ? t("جارٍ الإضافة…", "Adding…") : card?t("حفظ ("+n+")","Save ("+n+")"):picked.isEmpty() ? t("اختر الصور بزر OK", "Mark photos with OK")
            : manage ? t("حذف المحدد (" + n + ")", "Delete marked (" + n + ")") : t("إضافة إلى صوري (" + n + ")", "Add to my photos (" + n + ")")));
        add.setBackground(Glass.fill(f ? 0xFFFFFFFF : picked.isEmpty() ? SettingsLook.GLASS : manage&&!card ? 0x99C0453A : 0x5CFFFFFF, px(40)));
        add.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
        boolean a = all.isFocused();
        all.setVisibility(here.isEmpty() ? View.GONE : View.VISIBLE);
        all.setText(!here.isEmpty() && picked.containsAll(here) ? t("إلغاء التحديد", "Unmark all") : t("تحديد الكل", "Mark all"));
        all.setBackground(Glass.fill(a ? 0xFFFFFFFF : SettingsLook.GLASS, px(40)));
        all.setTextColor(a ? SettingsLook.INK : 0xFFFFFFFF);
    }

    private void columnLabel(){
        columnsButton.setText(L.digits(this,t("عدد الصور: ","Photos: ")+columns));
        if(rotationButton!=null){
            rotationButton.setText(rotation.equals("one")?t("واحدة بالدور","One at a time"):
                rotation.equals("group")?t("المجموعة معًا","All together"):
                rotation.equals("still")?t("ثابتة","Still"):t("تتابع الصف","Shift row"));
        }
    }
    private void saveCard(){
        if(Scenes.guests(this)||!Guard.mayEdit(this,Prefs.profile(this)))return;
        Guard.ask(this,()->{
            org.json.JSONArray names=new org.json.JSONArray();
            for(Uri u:picked)names.put(new File(u.getPath()).getName());
            java.util.Map<String,String> edits=new java.util.HashMap<>();
            edits.put("photo_selection",names.toString());
            edits.put("photo_columns",String.valueOf(columns));
            edits.put("photo_rotation",rotation);
            Prefs.applyDesign(this,edits);
            Toast.makeText(this,t("حُفظت صور الكارت","Card photos saved"),Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private void remove() {
        if (picked.isEmpty()) return;
        for (Uri uri : picked) if ("file".equals(uri.getScheme()) && uri.getPath() != null) new File(uri.getPath()).delete();
        int n = picked.size();
        picked.clear();
        Prefs.put(this, "bg_stamp", String.valueOf(System.currentTimeMillis()));
        Prefs.bump(this);
        Toast.makeText(this, L.digits(this, t("حُذفت " + n + " صورة", n + " photos removed")), Toast.LENGTH_SHORT).show();
        mine();
        add.requestFocus();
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
            int done=0;
            for (int i = 0; i < take.size(); i++) {
                if(dir.getUsableSpace()<32L*1024*1024)break;
                File to = new File(dir, "tv_" + System.currentTimeMillis() + "_" + i + ".jpg");
                try (OutputStream out = new FileOutputStream(to)) {
                    Bitmap picture = decode(app, take.get(i), 1920);
                    if(!picture.compress(Bitmap.CompressFormat.JPEG, 88, out))throw new IOException("JPEG");
                    picture.recycle();
                    done++;
                } catch (IOException | RuntimeException | OutOfMemoryError e) { to.delete(); }
            }
            final int added = done;
            final boolean full = added<take.size()&&dir.getUsableSpace()<32L*1024*1024;
            main.post(() -> {
                boolean album=getIntent().getBooleanExtra("album_only",false);
                if(added>0)setResult(RESULT_OK);
                if (added > 0 && !album) {
                    Prefs.put(this, "bg_source", "mine");
                    Prefs.put(this, "bg_stamp", String.valueOf(System.currentTimeMillis()));
                    Prefs.bump(this);
                }
                String said = added == 0 ? (full ? t("«صوري» ممتلئة. احذف منها أولاً", "My photos is full. Remove some first") : t("تعذّرت إضافة الصور", "The photos could not be added"))
                    : album ? L.digits(this,t("أضيفت " + added + " صورة إلى صوري",added+" photos added to My photos"))
                    : L.digits(this, t("أضيفت " + added + " صورة وأصبحت الخلفية", added + " photos added and set as the background"));
                if(added<take.size())said=L.digits(this,t("تمت إضافة "+added+" من "+take.size(),"Added "+added+" of "+take.size())+(full?t(" · مساحة غير كافية"," · Low storage"):""));
                Toast.makeText(app, said, Toast.LENGTH_LONG).show();
                finish();
            });
        });
    }

    @Override protected void onDestroy() { work.shutdown(); super.onDestroy(); }
}
