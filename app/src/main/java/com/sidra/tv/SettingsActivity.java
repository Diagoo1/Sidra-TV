package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Toast;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Settings, laid out as APL Launcher's own (tvOS split view, on its 1920 x 1080 measures): a centred title, a big rounded icon with
 * a sentence about the focused row on one side, and a list of white-when-focused pill rows on the other. Back goes up one page.
 */
public class SettingsActivity extends Activity {
    private static final String EDITLIST = "editlist", EDITONE = "editone", BACKUP = "backup";
    private int editWho;
    private String sure = "";   // the row that was pressed once and waits to be pressed again
    private static final String PERMS = "perms", PERMUSER = "permuser", PERMAPPS = "permapps";
    private int permWho = 1;
    private boolean proven, only;
    private boolean radioDirect;   // the stations were opened from Sounds, not from the recitation page
    static final String SAVERREC = "saverrec";
    private static final String HOME = "home", CARDS = "cards", ABOUT = "about", PLACE = "place", HIDDEN = "hidden", PROFILES = "profiles", CITY = "city", METHOD = "method", ALERT = "alert", QURAN = "quran", RECITER = "reciter", SURAH = "surah", RADIO = "radio", PARENT = "parent", LOCKED = "locked", MODES = "modes", SAVER = "saver", SAVERST = "saverst", PHONE = "phone", DHIKR = "dhikr", PICK = "pick", BUTTONS = "buttons", SOURCES = "sources", UPDATES = "updates", WEATHER = "wx", FOUND = "found", COUNTRIES = "countries", REGIONS = "regions", TOWNS = "towns";
    private String updateText;
    private boolean updating;
    private String pickTitle, pickBack, pickLabel;
    private String[] pickNames;
    private int pickCur;
    private java.util.function.IntConsumer pickDo;

    /** a list of choices on a page of its own: OK picks one and goes back; Back goes back without changing anything */
    private void pick(String title, String[] names, int cur, java.util.function.IntConsumer onPick) {
        pickTitle = title; pickNames = names; pickCur = cur; pickDo = onPick; pickBack = page; pickLabel = title;
        page = PICK;
        render(null);
    }
    private static final int W = 1920;

    // the first page lists these; each opens a page of its own rows
    private String hideBack = SECTION;
    private static final String SECTION = "section";
    private static final int DEVICE = 10;
    private static final int SCENES = 0, SOUNDS = 1, SCREEN = 2, LOOK = 3, RECITE = 4, PRAYER = 5, APPS = 6, PEOPLE = 7, REMOTE = 8, GENERAL = 9;
    private static final String[][] SECTION_NAMES = {{"المشاهد والخلفيات", "Scenes and backgrounds"}, {"الأصوات", "Sounds"}, {"شاشة التوقف", "Screen Saver"},
            {"المظهر", "Appearance"}, {"القرآن", "Quran"}, {"الصلاة والأذكار", "Prayer and reminders"},
            {"التطبيقات والإضافات", "Apps and add-ons"}, {"الملفات والأمان", "Profiles and safety"}, {"الريموت ومركز التحكم", "Remote and control centre"},
            {"عام وإمكانية الوصول", "General and accessibility"}, {"الجهاز والصيانة", "Device and maintenance"}, {"عن سِدرة", "About Sidra"}};
    private static final String[][] SECTION_ABOUT = {
            {"مشاهد العمق وتناوبها، والخلفيات، والخلفيات اللايف، وأجواء الراحة", "Depth scenes and their rotation, backgrounds, live wallpapers and relax scenes"},
            {"شغّل إذاعة أو قارئ، واختر صوت شاشة التوقف", "Play a radio or a reciter, and choose the screen saver's sound"},
            {"شكل شاشة التوقف وتوقيتها", "How the screen saver looks and when it starts"},
            {"الشاشة الرئيسية والألوان والزجاج وشاشة الترحيب", "Home screen, colours, glass and welcome screen"},
            {"المصحف والختمة والمجلس والتلاوة", "The Mushaf, khatma, family session and recitation"},
            {"المواقيت والأذان والأذكار والمناسبات والقواعد والروتين", "Prayer times, adhan, dhikr, occasions, rules and routines"},
            {"الإضافات وحجم التطبيقات والمخفية والمثبتة", "Add-ons, app size, hidden and installed apps"},
            {"الملفات الشخصية والرقابة الأبوية والخصوصية", "Profiles, parental control and privacy"},
            {"أزرار الريموت والتحكم من الهاتف وزر الترس", "Remote buttons, the phone remote and the cog"},
            {"اللغة والساعة والموقع والطقس وحجم الخط والتنقل", "Language, clock, location, weather, text size and moving around"},
            {"التحديثات والنسخ الاحتياطي وإعداد التلفزيون", "Updates, backup and TV setup"},
            {"المطوّر والإصدار", "The developer and the version"}};
    private int section;
    private String opened;   // the row of the section that was pressed, to come back to

    private String sectionName(int i) { return SECTION_NAMES[i][ar ? 0 : 1]; }

    /** Back from a page lands in its section, on the row that led there */
    private void toSection() { page = SECTION; render(opened); }

    private float u;
    private boolean ar;
    private String page = HOME;
    private FrameLayout root;
    private TextView title, desc;
    private ImageView hero;
    private FrameLayout heroCard;
    private ScrollView scroll;
    private View updateRow;
    private ProgressFill updateFill;
    private LinearLayout list;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        u = getResources().getDisplayMetrics().widthPixels / (float) W;
        ar = L.ar(this);
        root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        SettingsLook.background(this, root);

        title = t(52, 0xFFFFFFFF, Fonts.bold(this));
        title.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-1, -2);
        tl.topMargin = px(62);
        root.addView(title, tl);

        // search is a button at the top, not one more row among the sections
        find = new ImageView(this);
        find.setImageResource(R.drawable.ic_search);
        find.setContentDescription(L.ar(this) ? "بحث في الإعدادات" : "Search the settings");
        find.setPadding(px(22), px(22), px(22), px(22));
        find.setId(View.generateViewId());
        find.setFocusable(true);
        find.setClickable(true);
        find.setContentDescription(ar ? "بحث في الإعدادات" : "Search settings");
        find.setOnFocusChangeListener((v, f) -> paintFind());
        find.setOnClickListener(v -> startActivityForResult(new Intent(this, SearchActivity.class).putExtra("settings", true), FIND));
        paintFind();
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(px(84), px(84));
        fl.topMargin = px(54);
        fl.leftMargin = px(ar ? 100 : W - 100 - 84);
        root.addView(find, fl);

        // the hero: a 560 px rounded square holding the icon, and a sentence under it
        LinearLayout heroCol = new LinearLayout(this);
        heroCol.setOrientation(LinearLayout.VERTICAL);
        heroCol.setGravity(Gravity.CENTER_HORIZONTAL);
        heroCard = new FrameLayout(this);
        heroCard.setBackground(Glass.fill(0x40FFFFFF, px(120)));
        hero = new ImageView(this);
        hero.setColorFilter(0xE6FFFFFF);
        heroCard.addView(hero, new FrameLayout.LayoutParams(px(300), px(300), Gravity.CENTER));
        heroCol.addView(heroCard, new LinearLayout.LayoutParams(px(560), px(560)));
        desc = t(25, 0xC7FFFFFF, Fonts.medium(this));
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(0, 1.3f);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(px(560), -2);
        dl.topMargin = px(44);
        heroCol.addView(desc, dl);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(px(600), -2);
        hl.topMargin = px(230);
        hl.leftMargin = ar ? px(W - 200 - 600) : px(200);
        hl.leftMargin += px(20);
        root.addView(heroCol, hl);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        // the rows fade out at the edges instead of being cut, and the focused one is always kept clear of them
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(64));
        scroll.setClipChildren(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(L.dir(this));
        list.setClipChildren(false);
        list.setClipToPadding(false);
        list.setPadding(px(20), px(20), px(20), px(64));
        scroll.addView(list, new ViewGroupLP());
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(px(800), px(880));
        sl.topMargin = px(160);
        sl.leftMargin = ar ? px(W - 1040 - 800) : px(1040);
        root.addView(scroll, sl);
        setContentView(root);
        String want = getIntent().getStringExtra("page"); if (want != null) page = want;
        // a page opened from outside belongs to a section, so that Back walks up the same way
        if (QURAN.equals(want)) { section = RECITE; opened = ar ? "التلاوة" : "Recitation"; }
        else if (SAVERREC.equals(want)) { section = SOUNDS; }
        else if (PHONE.equals(want)) { section = REMOTE; opened = ar ? "التحكم من الهاتف" : "Phone Remote"; }
        else if (UPDATES.equals(want)) { section = DEVICE; opened = ar ? "التحديثات" : "Updates"; }
        if (b != null) { section = b.getInt("section", section); opened = b.getString("opened"); if (b.getBoolean("inside")) page = SECTION; }
        only = SOURCES.equals(want);   // the list of inputs is harmless by itself, and leads nowhere else
        // a profile's page from the top menu: entering it needs no settings PIN, changing it does
        outside = "profile".equals(want);
        if (outside && b == null) editWho = getIntent().getIntExtra("who", 0);
        proven = b != null && b.getBoolean("proven");
        if (only || outside || proven || !Guard.settingsNeedPin(this)) render(null);
        else {
            root.setVisibility(View.INVISIBLE);
            android.app.Dialog pad = Guard.ask(this, () -> { proven = true; root.setVisibility(View.VISIBLE); render(null); });
            if (pad == null) finish();
            else pad.setOnDismissListener(d -> { if (!proven) finish(); });
        }
    }

    private static final class ViewGroupLP extends FrameLayout.LayoutParams { ViewGroupLP() { super(-1, -2); } }

    // ---------- pieces ----------

    private TextView t(float size, int color, android.graphics.Typeface face) {
        TextView v = new TextView(this);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        v.setTextColor(color);
        v.setTypeface(face);
        v.setIncludeFontPadding(false);
        v.setLayoutDirection(L.dir(this));
        return v;
    }

    /** one pill row: label, value, an accessory (chevron or tick); white and a little larger when focused */
    private final java.util.Map<String, Boolean> switches = new java.util.HashMap<>();

    private View row(final int iconRes, String label, String value, final String about, boolean chevron, boolean ticked, final Runnable click) {
        final LinearLayout r = new LinearLayout(this);
        r.setLayoutDirection(L.dir(this));
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(34), 0, px(30), 0);
        r.setFocusable(true);
        r.setClickable(true);
        r.setBackground(pill(false));
        final TextView n = t(30, 0xFFFFFFFF, Fonts.medium(this));
        n.setText(label);
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
        // a row that only says on or off is a switch, not a word
        final boolean yes = java.util.Arrays.asList("مفعّل", "مفعّلة", "On", "Shown", "ظاهر").contains(value);
        final boolean isSwitch = !chevron && (yes || java.util.Arrays.asList("متوقف", "متوقفة", "Off", "Hidden", "مخفي").contains(value));
        final boolean ticks = ticked && !isSwitch;
        final ToggleView[] knob = {null};
        final TextView v = t(28, 0x9EFFFFFF, Fonts.regular(this));
        v.setText(value);
        v.setTag("value");
        v.setSingleLine(true);
        v.setMaxWidth(px(380));
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(-2, -2);
        vl.setMarginStart(px(20));
        if (!value.isEmpty() && !isSwitch) r.addView(v, vl);
        if (isSwitch) {
            String key = page + "/" + label;
            Boolean was = switches.put(key, yes);
            knob[0] = new ToggleView(this, yes, was != null && was != yes);
            r.addView(knob[0], new LinearLayout.LayoutParams(px(70), px(38)));
            r.setContentDescription(label + (yes ? " on" : " off"));
        }
        final ImageView acc = new ImageView(this);
        if (chevron || ticks) {
            acc.setImageResource(ticks ? R.drawable.ic_check : R.drawable.ic_chevron);
            acc.setColorFilter(0x8CFFFFFF);
            if (ar && !ticks) acc.setRotation(180f);
            if (ticks) acc.setColorFilter(0xFFFFFFFF);
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(px(ticks ? 42 : 30), px(ticks ? 42 : 30));
            al.setMarginStart(px(14));
            r.addView(acc, al);
        }
        r.setOnFocusChangeListener((x, f) -> {
            r.setBackground(back(r, f));
            n.setTextColor(0xFFFFFFFF);
            v.setTextColor(f ? 0xE6FFFFFF : 0x9EFFFFFF);
            acc.setColorFilter(f || ticks ? 0xFFFFFFFF : 0x8CFFFFFF);
            r.animate().scaleX(f ? 1.04f : 1f).scaleY(f ? 1.04f : 1f).setDuration(250).start();
            if (f && page.equals("profile")) desc.setText(about);
            else if (f) { hero.setBackground(null); hero.setPadding(0, 0, 0, 0); boolean logo = iconRes == R.drawable.logo_card_ar || iconRes == R.drawable.logo_card_en; hero.setColorFilter(logo ? 0 : 0xE6FFFFFF); if (logo) hero.setColorFilter(null); FrameLayout.LayoutParams hp = (FrameLayout.LayoutParams) hero.getLayoutParams(); hp.width = px(logo ? 500 : 300); hp.height = px(logo ? 281 : 300); hero.setLayoutParams(hp); hero.setImageResource(iconRes); desc.setText(about); }
        });
        r.setOnClickListener(x -> { if (page.equals(SECTION)) opened = label; click.run(); });
        // the picture's square is never left empty: until a row takes the focus it shows the page's first
        if (list.getChildCount() == 0 && !page.equals("profile")) {
            boolean logo = iconRes == R.drawable.logo_card_ar || iconRes == R.drawable.logo_card_en;
            hero.setImageResource(iconRes);
            hero.setColorFilter(logo ? 0 : 0xE6FFFFFF);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, px(72));
        lp.bottomMargin = px(11);
        list.addView(r, lp);
        r.setTag(label);
        return r;
    }

    /** text size: the arrows move it a step at a time along a bar, never past either end */
    private void fontRow() {
        barRow(R.drawable.ic_book, ar ? "حجم الخط" : "Text size", ar ? "حرّك بالسهمين يمين وشمال لتصغير الخط أو تكبيره" : "Use left and right to make the text smaller or larger",
                Fonts.size(this), Fonts.SMALLEST, Fonts.LARGEST, Fonts.STEP, next -> {
                    title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, title.getTextSize() * next / Fonts.size(this));
                    Fonts.size(this, next);
                    Prefs.bump(this);
                });
    }

    /** a percentage the left and right arrows move along a bar, between two ends */
    private void barRow(int icon, String name, String about, final int now, final int min, final int max, final int step, final java.util.function.IntConsumer set) {
        barRow(icon, name, L.digits(this, now + (ar ? "٪" : "%")), about, now, min, max, step, set);
    }

    private void barRow(int icon, String name, String shown, String about, final int now, final int min, final int max, final int step, final java.util.function.IntConsumer set) {
        final LinearLayout r = (LinearLayout) row(icon, name, shown, about, false, false, () -> { });
        android.widget.FrameLayout bar = new android.widget.FrameLayout(this);
        bar.setLayoutDirection(L.dir(this));
        GradientDrawable track = new GradientDrawable();
        track.setCornerRadius(px(5));
        track.setColor(0x40FFFFFF);
        bar.setBackground(track);
        View fill = new View(this);
        GradientDrawable full = new GradientDrawable();
        full.setCornerRadius(px(5));
        full.setColor(0xFFFFFFFF);
        fill.setBackground(full);
        int wide = px(260);
        bar.addView(fill, new android.widget.FrameLayout.LayoutParams(Math.max(px(10), wide * (now - min) / (max - min)), -1, Gravity.START));
        r.addView(bar, 1, new LinearLayout.LayoutParams(wide, px(10)));
        r.setOnKeyListener((x, code, e) -> {
            if (code != android.view.KeyEvent.KEYCODE_DPAD_LEFT && code != android.view.KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (e.getAction() != android.view.KeyEvent.ACTION_DOWN) return true;
            boolean up = (code == android.view.KeyEvent.KEYCODE_DPAD_LEFT) == ar;   // the bar grows towards the reading direction
            int next = Math.max(min, Math.min(max, now + (up ? step : -step)));
            if (next != now) { set.accept(next); render(name); }
            return true;
        });
    }

    /** a switch row for one part of the home screen */
    private void shownRow(String name, String key, boolean on, Runnable flip) {
        row(R.drawable.ic_h_layout, name, on ? (ar ? "ظاهر" : "Shown") : (ar ? "مخفي" : "Hidden"), ar ? "اضغط للإظهار أو الإخفاء" : "Select to show or hide", false, on, () -> {
            flip.run();
            Prefs.bump(this);
            render(name);
        });
    }

    private void saverRow(String name, String key) {
        final boolean on = !Prefs.get(this, "sv_" + key, "1").equals("0");
        shownRow(name, key, on, () -> Prefs.put(this, "sv_" + key, on ? "0" : "1"));
    }

    private void part(String key) {
        for (final Object[] p : Prefs.PARTS) {
            if (!p[0].equals(key)) continue;
            final String name = (String) p[ar ? 1 : 2];
            final boolean on = Prefs.on(this, key);
            row(R.drawable.ic_h_layout, name, on ? (ar ? "ظاهر" : "Shown") : (ar ? "مخفي" : "Hidden"), ar ? "اضغط لإظهار العنصر أو إخفائه" : "Select to show or hide this element", false, on, () -> {
                Prefs.set(this, key, !Prefs.on(this, key));
                Prefs.bump(this);
                render(name);
            });
        }
    }

    /** a row's background; the update row also carries the download's green fill */
    private android.graphics.drawable.Drawable back(View r, boolean focus) {
        if (r != updateRow || updateFill == null) return pill(focus);
        return new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {pill(focus), updateFill});
    }

    /** moves the download along inside its row, without rebuilding the page */
    private void showProgress(String text, float part) {
        TextView value = updateRow.findViewWithTag("value");
        value.setText(text);
        if (updateFill == null) {
            updateFill = new ProgressFill(px(36), ar);
            updateRow.setBackground(back(updateRow, updateRow.isFocused()));
        }
        updateFill.to(part);
    }

    private GradientDrawable pill(boolean focus) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(px(36));
        g.setColor(focus ? 0x47FFFFFF : 0x24FFFFFF);
        // focus is brighter glass in a soft white frame, not solid white: the marks on the row stay readable
        if (focus) g.setStroke(px(2), 0x99FFFFFF);
        return g;
    }

    // ---------- pages ----------

    private boolean outside;
    private String appsBack = PERMUSER;

    /** changing a profile is the manager's: the PIN, once while the page is open */
    private void manager(Runnable r) {
        if (!Guard.hasPin(this) || proven) r.run();
        else Guard.ask(this, () -> { proven = true; r.run(); });
    }

    /** the profile's face, large and round, where the page's picture stands */
    private void face() {
        FrameLayout.LayoutParams hp = (FrameLayout.LayoutParams) hero.getLayoutParams();
        hp.width = hp.height = px(320);
        hero.setLayoutParams(hp);
        hero.setImageResource(Prefs.FACES[editWho % Prefs.FACES.length]);
        hero.setColorFilter(0xFFFFFFFF);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(0x33FFFFFF);
        g.setStroke(px(3), 0x80FFFFFF);
        hero.setBackground(g);
        hero.setPadding(px(76), px(76), px(76), px(76));
    }

    /** shows the notice now, as it would come */
    private void previewPrayer(int prayer, int kind) {
        if (!mayPreview()) return;
        try { startForegroundService(new Intent(this, PrayerBanner.class).putExtra("prayer", prayer).putExtra("kind", kind)); } catch (RuntimeException ignored) { }
    }

    private boolean mayPreview() {
        if (Settings.canDrawOverlays(this)) return true;
        android.widget.Toast.makeText(this, L.ar(this) ? "اسمح بالظهور فوق التطبيقات أولاً" : "Allow display over apps first", android.widget.Toast.LENGTH_LONG).show();
        return false;
    }

    /** what plays under the screen saver: the kind, then the station or the reciter */
    private void saverSound() {
            final String sl = ar ? "صوت شاشة التوقف" : "Screen saver sound";
            row(R.drawable.ic_bell, sl, SaverSound.modeName(this, SaverSound.mode(this)), ar ? "ما يُسمع أثناء شاشة التوقف: أصوات الطبيعة أو إذاعة القرآن أو تلاوة قارئ. يتوقف عند انتهائها" : "What plays under the screen saver: nature sounds, a Quran radio or a reciter. It stops when the saver does", true, false, () -> {
                final String[] ms = {SaverSound.OFF, SaverSound.NATURE, SaverSound.MIX, SaverSound.RADIO, SaverSound.RECITER};
                String[] nm = new String[ms.length];
                int cu = 0;
                for (int i = 0; i < ms.length; i++) { nm[i] = SaverSound.modeName(this, ms[i]); if (ms[i].equals(SaverSound.mode(this))) cu = i; }
                pick(sl, nm, cu, i -> {
                    Prefs.put(this, "saver_sound", ms[i]);
                    if (ms[i].equals(SaverSound.RECITER)) pickSaverReciter();
                });
            });
            String m = SaverSound.mode(this);
            if (m.equals(SaverSound.RADIO)) {
                String cur = Prefs.get(this, "saver_station", "");
                row(R.drawable.ic_h_globe2, ar ? "محطة شاشة التوقف" : "Screen saver station", cur.isEmpty() ? (ar ? "الأولى" : "First") : cur, ar ? "اختر الإذاعة" : "Choose the station", true, false, () -> go(SAVERST));
            } else if (m.equals(SaverSound.RECITER)) {
                row(R.drawable.ic_h_person2, ar ? "قارئ شاشة التوقف" : "Screen saver reciter", QuranLib.saverName(this).isEmpty() ? (ar ? "اختر القارئ" : "Choose the reciter") : QuranLib.saverName(this), ar ? "قارئ شاشة التوقف يظل ثابتاً حتى لو سمعت غيره" : "The saver keeps this reciter even when you listen to another", true, false, this::pickSaverReciter);
            }
    }

    /** a row that opens one tab of the backgrounds page */
    private void gallery(int tab, String name, String about) {
        row(R.drawable.ic_h_photos, name, "", about, true, false, () -> startActivity(new Intent(this, GalleryActivity.class).putExtra("tab", tab)));
    }

    /** from the library when it was added, else from the plain list here */
    private void pickSaverReciter() {
        if (Addons.quranLibrary(this)) startActivity(new Intent(this, QuranLibActivity.class).putExtra("saver", true));
        else go(SAVERREC);
    }

    private ImageView find;

    private void paintFind() {
        boolean f = find.isFocused();
        find.setBackground(Glass.fill(f ? 0xFFFFFFFF : 0x2EFFFFFF, px(42)));
        find.setColorFilter(f ? SettingsLook.INK : 0xFFFFFFFF);
        find.animate().scaleX(f ? 1.1f : 1f).scaleY(f ? 1.1f : 1f).setDuration(200).start();
    }

    private void render(String focusLabel) {
        list.removeAllViews();
        find.setVisibility(page.equals(HOME) ? View.VISIBLE : View.GONE);
        updateRow = null;
        updateFill = null;
        View first = null;
        if (page.equals(HOME)) {
            title.setText(ar ? "الإعدادات" : "Settings");
            final String waits = Updater.waiting(this);
            final int[] icons = {R.drawable.ic_h_photos, R.drawable.ic_volume, R.drawable.ic_clock, R.drawable.ic_h_layout, R.drawable.ic_book, R.drawable.ic_h_pin2, R.drawable.ic_shapes, R.drawable.ic_h_person2, R.drawable.ic_phone, R.drawable.ic_h_globe2, R.drawable.ic_h_gear2, R.drawable.ic_h_info2};
            for (int i = 0; i < icons.length; i++) {
                final int k = i;
                // a new version waiting shows on the section that installs it
                View c = row(icons[i], sectionName(i), i == DEVICE && waits != null ? (ar ? "● جديد" : "● New") : "", SECTION_ABOUT[i][ar ? 0 : 1], true, false, () -> { section = k; opened = null; go(k == SECTION_NAMES.length - 1 ? ABOUT : k == SCREEN ? SAVER : SECTION); });
                if (first == null) {
                    first = c;
                    if (c.getId() == View.NO_ID) c.setId(View.generateViewId());
                    c.setNextFocusUpId(find.getId());
                    find.setNextFocusDownId(c.getId());
                }
            }
        } else if (page.equals(SECTION)) {
            title.setText(sectionName(section));
            if (section == LOOK) {
                row(R.drawable.ic_h_layout, ar ? "نمط الواجهة الرئيسية" : "Home interface style", HomeStyleActivity.label(this),
                    ar ? "اختر بين الكلاسيكي الرقمي، ساعة العقارب، أو مشاهد العمق (يتزامن مع شاشة التوقف)" : "Pick Classic Digital, Classic Analog, or Depth Scenes (syncs with Screensaver)",
                    true, false, () -> startActivity(new Intent(this, HomeStyleActivity.class)));
                int shown = 0;
                for (Object[] p : Prefs.PARTS) if (Prefs.on(this, (String) p[0])) shown++;
                row(R.drawable.ic_h_layout, ar ? "الشاشة الرئيسية" : "Home Screen", L.digits(this, shown + (ar ? " من " : " of ") + Prefs.PARTS.length), ar ? "القالب وترتيب البطاقات وما يظهر منها" : "Layout, colour, app size, card order and which cards appear", true, false, () -> go(CARDS));
                final String[] colours = ar ? new String[] {"ذهبي", "فضي", "زمردي", "وردي"} : new String[] {"Gold", "Silver", "Emerald", "Rose"};
                final int colour = Glass.theme(this);
                final String col = ar ? "اللون" : "Colour";
                row(R.drawable.ic_image, col, colours[colour], ar ? "بيغيّر لون التحية والساعة والأشرطة في البرنامج كله" : "Recolours the greeting, the clock and the bars everywhere", true, false,
                        () -> pick(col, colours, colour, i -> { Prefs.put(this, "theme", Glass.THEMES[i]); Glass.paint(this); Prefs.bump(this); if (FloatingCardsService.running) FloatingCardsService.sync(this); }));
                final String bl = ar ? "ضبابية الزجاج" : "Glass blur";
                row(R.drawable.ic_image, bl, GlassCard.blurOn(this) ? (ar ? "مفعّلة" : "On") : (ar ? "متوقفة" : "Off"), ar ? "مفعّلة: زجاج مصنفر يغبّش الصورة خلفه. متوقفة: زجاج شفاف تظهر الصورة من خلاله كما هي" : "On: frosted glass that blurs the photo behind it. Off: clear glass, the photo shows through as it is", false, false, () -> {
                    Prefs.put(this, "glass_blur", GlassCard.blurOn(this) ? "0" : "1");
                    Prefs.bump(this);
                    if (FloatingCardsService.running) FloatingCardsService.sync(this);
                    render(bl);
                });
                row(R.drawable.ic_h_photos, ar ? "شاشة الترحيب" : "Welcome screen", Prefs.get(this, "welcome_on", "1").equals("1") ? (ar ? "مفعّلة" : "On") : (ar ? "متوقفة" : "Off"), ar ? "صورتك وكلامك أول ما التلفزيون يشتغل" : "Your picture and words when the TV starts", true, false, () -> go("welcome"));
                FloatingCardsConfig fcSummary = FloatingCardsConfig.load(this);
                String fcVal = fcSummary.enabled ? L.digits(this, fcSummary.cards.size() + (ar ? " كروت" : " cards")) : (ar ? "متوقفة" : "Off");
                row(R.drawable.ic_h_layout, ar ? "الكروت العائمة" : "Floating Cards", fcVal, ar ? "كروت خفيفة للصلاة والساعة والأذكار فوق التطبيقات دون مقاطعة الريموت أو الفيديو" : "Lightweight prayer, clock and adhkar overlays that never block remote or video", true, false, () -> go("floating"));
                row(R.drawable.ic_h_layout, ar ? "إظهار وإخفاء" : "Show or hide", "", ar ? "الساعة والكروت، في الرئيسية وفي شاشة التوقف" : "The clock and the cards, on the home and on the screen saver", true, false, () -> { hideBack = page; go("hide"); });
            } else if (section == SCENES) {
                gallery(0, ar ? "مشاهد العمق" : "Depth scenes", ar ? "مشهد ثابت أو تناوب بين المشاهد، للرئيسية ولشاشة التوقف" : "One scene or a rotation, for the home screen and the screen saver");
                gallery(1, ar ? "الخلفيات والصور" : "Backgrounds and photos", ar ? "صور من المكتبة وصورك الخاصة" : "Photos from the library, and your own");
                gallery(2, ar ? "خلفيات لايف" : "Live wallpapers", ar ? "فيديو هادئ يتحرك خلف الشاشة" : "A quiet moving picture");
                gallery(3, ar ? "أجواء الراحة" : "Relax scenes", ar ? "صورة وصوت بملء الشاشة" : "Photos and sound, full screen");
                row(R.drawable.ic_shapes, ar ? "أجواء حية" : "Atmosphere", Atmosphere.on(this) ? Atmosphere.name(this, Atmosphere.now(this)) : (ar ? "متوقفة" : "Off"), ar ? "خلفية وزجاج وإضاءة تتغير مع الوقت والمناسبة، وكل واحد بزراره" : "Background, glass and lighting that follow the hour and the occasion, each with its own switch", true, false, () -> startActivity(new Intent(this, AtmosphereActivity.class)));
                row(R.drawable.ic_clock, ar ? "الخلفية تتبع الوقت" : "Background follows the time", "", ar ? "صور من التطبيق للفجر والنهار والغروب والليل، بدل اختيارك ما دامت مفعّلة" : "The app's own photos for dawn, day, sunset and night, in place of your choice while on", false, Backdrop.followsTime(this), () -> { Prefs.put(this, "bg_time", Backdrop.followsTime(this) ? "0" : "1"); Prefs.bump(this); render(ar ? "الخلفية تتبع الوقت" : "Background follows the time"); });
            } else if (section == SOUNDS) {
                row(R.drawable.ic_h_globe2, ar ? "إذاعات القرآن" : "Quran Radio", QuranPlayer.playing != 0 ? QuranPlayer.station : "", ar ? "شغّل إذاعة الآن" : "Play a station now", true, false, () -> { radioDirect = true; go(RADIO); });
                row(R.drawable.ic_book, ar ? "تشغيل قارئ أو سورة" : "Play a reciter or a surah", "", ar ? "شغّل تلاوة الآن" : "Start a recitation now", true, false, () -> go(QURAN));
                if (QuranPlayer.playing != 0) {
                    final String stop = ar ? "إيقاف الصوت" : "Stop playing";
                    row(R.drawable.ic_volume, stop, "", ar ? "يوقف ما يعمل الآن" : "Stops what is playing now", false, false, () -> { QuranPlayer.stop(this); list.postDelayed(() -> render(null), 600); });
                }
                saverSound();
                row(R.drawable.ic_bell, ar ? "خلطة الأصوات" : "Sound mixer", "", ar ? "اخلط المطر والبحر والطيور والنار على ذوقك" : "Blend rain, sea, birds and fire the way you like", true, false, () -> startActivity(new Intent(this, MixerActivity.class)));
                row(R.drawable.ic_moon, ar ? "النوم الهادئ" : "Calm sleep", "", ar ? "صوت هادئ يخفت وشاشة تعتم تدريجياً حتى تنام" : "A quiet sound that fades and a screen that darkens while you fall asleep", true, false, () -> startActivity(new Intent(this, SleepActivity.class)));
            } else if (section == PRAYER) {
                row(R.drawable.ic_h_pin2, ar ? "الصلاة" : "Prayer", Place.name(this), ar ? "المدينة وطريقة حساب المواقيت وتنبيه الصلاة" : "City, prayer-time method and the prayer reminder", true, false, () -> go(PLACE));
                row(R.drawable.ic_moon, ar ? "أذكار منبّهة" : "Dhikr Reminders", DhikrAlarm.enabled(this) ? (ar ? "كل " + L.digits(this, String.valueOf(DhikrAlarm.every(this))) + " د" : "every " + DhikrAlarm.every(this) + " min") : (ar ? "متوقفة" : "Off"), ar ? "تسبيح وتهليل وصلاة على النبي في إشعار خفيف أعلى الشاشة" : "A light notch with a dhikr or blessings on the Prophet", true, false, () -> go(DHIKR));
                row(R.drawable.ic_moon, ar ? "الأوضاع الخاصة" : "Special Modes", ar ? "الجمعة ورمضان والعيد" : "Friday, Ramadan and Eid", ar ? "تغييرات تلقائية في الشاشة الرئيسية يوم الجمعة وفي رمضان" : "Automatic changes to the home on Fridays and in Ramadan", true, false, () -> go(MODES));
                row(R.drawable.ic_shapes, ar ? "قواعد جاهزة" : "Ready rules", "", ar ? "قواعد بسيطة تشغّلها أو تطفيها: متى، وإيه اللي يحصل" : "Simple rules to switch on or off: when, and what happens", true, false, () -> go(RECIPES));
                row(R.drawable.ic_clock, ar ? "الروتين اليومي" : "Daily routines", "", ar ? "أذكار أو قرآن أو نوم هادئ في وقت تختاره كل يوم" : "Adhkar, Quran or calm sleep at a time you choose, every day", true, false, () -> go(ROUTINES));
            } else if (section == RECITE) {
                row(R.drawable.ic_book, ar ? "المصحف الشريف" : "The Mushaf", "", ar ? "افتح المصحف وكمّل من آخر صفحة" : "Open the Mushaf where you left it", true, false, () -> startActivity(new Intent(this, MushafActivity.class)));
                final String[] flowKeys = {"gapless", "surah", "each"};
                final String[] flows = ar ? new String[] {"متصلة بين الآيات", "السورة كاملة", "آية آية"} : new String[] {"No gap between ayat", "Whole surah", "Ayah by ayah"};
                final int flow = Math.max(0, java.util.Arrays.asList(flowKeys).indexOf(Prefs.get(this, "recite_flow", "gapless")));
                final String flowName = ar ? "تلاوة المصحف" : "Mushaf recitation";
                row(R.drawable.ic_h_person2, flowName, flows[flow], ar ? "السورة كاملة متاحة للحصري والمنشاوي وعبد الباسط والعفاسي والمعيقلي والعجمي، وغيرهم يقرأ متصلاً" : "Whole surah: Al-Husary, Al-Minshawi, Abdul Basit, Al-Afasy, Al-Muaiqly and Al-Ajamy; others play with no gap", true, false,
                        () -> pick(flowName, flows, flow, i -> Prefs.put(this, "recite_flow", flowKeys[i])));
                final String[] speedKeys = {"1", "1.25", "1.5"};
                final String[] speeds = ar ? new String[] {"عادية", "أسرع قليلاً (١٫٢٥)", "أسرع (١٫٥)"} : new String[] {"Normal", "A little faster (1.25)", "Faster (1.5)"};
                final int speed = Math.max(0, java.util.Arrays.asList(speedKeys).indexOf(Prefs.get(this, "recite_speed", "1")));
                final String speedName = ar ? "سرعة التلاوة" : "Recitation speed";
                row(R.drawable.ic_clock, speedName, speeds[speed], ar ? "سرعة قراءة القارئ في المصحف" : "How fast the reciter reads in the Mushaf", true, false,
                        () -> pick(speedName, speeds, speed, i -> Prefs.put(this, "recite_speed", speedKeys[i])));
                row(R.drawable.ic_h_person2, ar ? "ختمة البيت" : "Household khatma", Khatma.running(this) ? L.digits(this, Khatma.title(this, Khatma.cur(this)) + " · " + Khatma.finished(this) + (ar ? " من ٣٠" : " of 30")) : "", ar ? "ختمة للبيت أو لشخص، وأرشيف للختمات" : "Share the juz among the family and mark what was read", true, false, () -> go(KHATMA));
                row(R.drawable.ic_h_person2, ar ? "المجلس" : "The family session", "", ar ? "قراءة وتدبر وذكر وقصص وسؤال وجواب مع أهل البيت" : "Reading, reflection, dhikr, stories and a quiz together", true, false, () -> startActivity(new Intent(this, MajlisActivity.class)));
                row(R.drawable.ic_clock, ar ? "اللحظات" : "Moments", "", SmartCard.on(this) ? (ar ? "سطر في الكارت الذكي قرب المغرب وبعد الفجر ويوم الجمعة، ومش بيشتغل غير بضغطك" : "A line in the smart card near Maghrib, after Fajr and on Friday; nothing starts unless you press") : (ar ? "بيظهر في الكارت الذكي: اختاره من «كروت الرئيسية» الأول" : "Shown in the smart card: choose it under Home cards first"), false, Moments.on(this), () -> { Prefs.put(this, "moments", Moments.on(this) ? "0" : "1"); Prefs.bump(this); render(ar ? "اللحظات" : "Moments"); });
                if (Moments.on(this)) {
                    String[][] kinds = {{"adhkar", "أذكار الصباح والمساء", "Morning and evening adhkar"}, {"kahf", "سورة الكهف", "Surat Al-Kahf"}, {"occasions", "يوم عرفة والعيد", "The day of Arafah and Eid"}};
                    for (String[] k : kinds) row(R.drawable.ic_clock, ar ? k[1] : k[2], "", "", false, Moments.allows(this, k[0]), () -> { Moments.set(this, k[0], !Moments.allows(this, k[0])); render(ar ? "اللحظات" : "Moments"); });
                }
                row(R.drawable.ic_book, ar ? "التلاوة" : "Recitation", Addons.quranLibrary(this) ? (ar ? "مكتبة القرآن" : "Quran library") : Prefs.get(this, "reciter_name", "").isEmpty() ? (ar ? "اختر قارئاً" : "Choose a reciter") : Prefs.get(this, "reciter_name", ""), ar ? "استمع إلى القرآن الكريم من الإنترنت بصوت القارئ الذي تختاره" : "Listen to the Quran, streamed in the voice of the reciter you pick", true, false, () -> go(QURAN));
            } else if (section == APPS) {
                row(R.drawable.ic_shapes, ar ? "الإضافات" : "Add-ons", "", ar ? "رمضان والأذان والمكتبة وغيرها" : "Ramadan, adhan voices, the library and more", true, false, () -> startActivity(new Intent(this, AddonsActivity.class)));
                final String[] sizeNames = ar ? new String[] {"صغيرة", "متوسطة", "كبيرة"} : new String[] {"Small", "Medium", "Large"};
                final String[] sizeKeys = {"s", "m", "l"};
                final int size = Math.max(0, java.util.Arrays.asList(sizeKeys).indexOf(Prefs.get(this, "tiles", "m")));
                final String siz = ar ? "حجم التطبيقات" : "App size";
                row(R.drawable.ic_h_layout, siz, sizeNames[size], ar ? "حجم أيقونات التطبيقات في الشاشة الرئيسية" : "How big the app tiles are on the home screen", true, false,
                        () -> pick(siz, sizeNames, size, i -> { Prefs.put(this, "tiles", sizeKeys[i]); Prefs.bump(this); }));
                final String dockCount=ar?"عدد تطبيقات الدوك":"Dock capacity";
                final String[] capacities={"0","4","5","6","7","8","9","10","11","12"};
                final String[] captions=capacities.clone();
                captions[0]=ar?"تلقائي":"Automatic";
                for(int i=1;i<captions.length;i++)captions[i]=L.digits(this,captions[i]);
                int currentDock=Math.max(0,java.util.Arrays.asList(capacities).indexOf(Prefs.get(this,"dock_count","0")));
                row(R.drawable.ic_h_layout,dockCount,captions[currentDock],ar?"اختر عدد الأماكن، وأضف التطبيقات من قائمة كل تطبيق":"Choose the number of slots, then pin apps from their menus",true,false,
                    ()->pick(dockCount,captions,currentDock,i->{Prefs.put(this,"dock_count",capacities[i]);Prefs.bump(this);}));
                final int[] counts = {0, 4, 5, 6, 7, 8};
                final String[] countNames = new String[counts.length];
                for (int i = 0; i < counts.length; i++) countNames[i] = counts[i] == 0 ? (ar ? "تلقائي" : "Automatic") : L.digits(this, String.valueOf(counts[i]));
                int chosen = 0;
                for (int i = 0; i < counts.length; i++) if (counts[i] == MainActivity.columns(this)) chosen = i;
                final int count = chosen;
                final String per = ar ? "عدد التطبيقات في الصف" : "Apps in each row";
                row(R.drawable.ic_h_layout, per, countNames[count], ar ? "عدد الأعمدة في قايمة كل التطبيقات" : "Columns in the list of all apps", true, false,
                        () -> pick(per, countNames, count, i -> { Prefs.put(this, "columns", String.valueOf(counts[i])); Prefs.bump(this); }));
                final String under = ar ? "أسماء التطبيقات" : "App names";
                row(R.drawable.ic_h_info2, under, NameRow.on(this) ? (ar ? "تحت الكارت" : "Under the card") : (ar ? "داخل الكارت" : "Inside the card"), ar ? "مكان اسم التطبيق في قائمة كل التطبيقات. اضغط للتبديل" : "Where an app's name goes in the list of all apps. Select to switch", false, false, () -> {
                    Prefs.put(this, "app_names", NameRow.on(this) ? "0" : "1"); Prefs.bump(this); render(under); });
                row(R.drawable.ic_h_hide, ar ? "التطبيقات المخفية" : "Hidden Apps", L.digits(this, String.valueOf(Prefs.hidden(this).size())), ar ? "التطبيقات التي أخفيتها من القائمة" : "Apps you hid from the list", true, false, () -> go(HIDDEN));
                row(R.drawable.ic_h_gear2, ar ? "التطبيقات المثبتة" : "Installed apps", "", ar ? "معلومات التطبيق ومساحته وحذفه، من إعدادات التلفزيون" : "An app's details, storage and removal, in the TV's settings", true, false, () -> asManager(() -> { try { startActivity(new Intent(Settings.ACTION_APPLICATION_SETTINGS)); } catch (RuntimeException ignored) { } }));
            } else if (section == PEOPLE) {
                row(R.drawable.ic_h_person2, ar ? "الملفات الشخصية" : "Profiles", Prefs.profiles(this).get(Prefs.profile(this)), ar ? "لكل ملف بطاقاته وتفضيلاته" : "Each profile keeps its own cards and choices", true, false, () -> go(PROFILES));
                row(R.drawable.ic_lock, ar ? "الرقابة الأبوية" : "Parental Control", Guard.hasPin(this) ? (ar ? "مفعّلة" : "On") : (ar ? "متوقفة" : "Off"), ar ? "رمز سري يقفل تطبيقات تختارها والإعدادات" : "A PIN that locks the apps you choose, and the settings", true, false, () -> { if (proven) go(PARENT); else Guard.ask(this, () -> { proven = true; go(PARENT); }); });
                row(R.drawable.ic_h_person2, ar ? "تطبيقات الضيوف" : "Apps for guests", L.digits(this, "" + Scenes.guestApps(this).size()), ar ? "ما يظهر للضيف في وضع الضيوف. الباقي يختفي، ومع رمز المدير لا يُفتح إلا به" : "What guests see in Guests mode. The rest is put away, and with a PIN opens only with it", true, false, () -> go(GUEST));
                final String cl = ar ? "مسح المستخدمة مؤخراً" : "Clear recently used";
                row(R.drawable.ic_bin, cl, "", ar ? "يمسح قايمة التطبيقات المستخدمة مؤخراً لهذا الملف" : "Empties this profile's list of recently used apps", false, false, () -> {
                    Prefs.put(this, "recent", ""); Prefs.bump(this); say(ar ? "اتمسحت" : "Cleared"); });
            } else if (section == REMOTE) {
                row(R.drawable.ic_h_layout, ar ? "ترتيب مركز التحكم" : "Arrange the control centre", "", ar ? "انقل الصفوف أو أخفها، وارجع للأصل وقت ما تحب" : "Move or hide its rows, and go back to the original any time", true, false, () -> go(PANEL));
                row(R.drawable.ic_h_gear2, ar ? "أزرار الريموت" : "Remote buttons", "", ar ? "ماذا تفتح أزرار Netflix وYouTube وغيرها" : "What the Netflix, YouTube and other buttons open", true, false, () -> go(BUTTONS));
                row(R.drawable.ic_phone, ar ? "التحكم من الهاتف" : "Phone Remote", PhoneService.running ? (ar ? "يعمل" : "On") : (ar ? "متوقف" : "Off"), ar ? "استخدم هاتفك كريموت: صفحة تُفتح من المتصفح بلا تطبيق" : "Use your phone as a remote: a web page, no app to install", true, false, () -> go(PHONE));
                if (Prefs.on(this, "quick")) {
                    final boolean maker = DeviceStatus.makerSettings(this) != null;   // the third choice only on a TV that has it
                    final String cog = ar ? "زر الترس في مركز التحكم" : "The cog in the control centre";
                    final String[] kinds = ar ? (maker ? new String[] {"إعدادات سِدرة", "إعدادات أندرويد", "إعدادات الجهاز"} : new String[] {"إعدادات سِدرة", "إعدادات أندرويد"})
                            : (maker ? new String[] {"Sidra's settings", "Android settings", "This TV's settings"} : new String[] {"Sidra's settings", "Android settings"});
                    final String[] keys = {"", "android", "device"};
                    final int kind = Math.min(kinds.length - 1, Math.max(0, java.util.Arrays.asList(keys).indexOf(Prefs.get(this, "gear", ""))));
                    row(R.drawable.ic_gear, cog, kinds[kind], ar ? "اختر ما يفتحه بالضغط. والضغط المطوّل يفتح إعدادات سِدرة دائماً" : "What a press opens. Holding it always opens Sidra's settings", true, false,
                            () -> pick(cog, kinds, kind, i -> Prefs.put(this, "gear", keys[i])));
                }
            } else if (section == GENERAL) {
                final String lang = ar ? "اللغة" : "Language";
                row(R.drawable.ic_h_globe2, lang, ar ? "العربية" : "English", ar ? "لغة سِدرة كلها" : "The language of all of Sidra", true, false,
                        () -> pick(lang, new String[] {"العربية", "\u200fEnglish"}, L.ar(this) ? 0 : 1, i -> {
                            if ((i == 0) == L.ar(this)) return;
                            L.setLang(this, i == 0 ? "ar" : "en");
                            Prefs.bump(this);
                            recreate();
                        }));
                final String clk = ar ? "نظام الساعة" : "Clock format";
                row(R.drawable.ic_clock, clk, L.digits(this, Dates.h24(this) ? (ar ? "٢٤ ساعة" : "24-hour") : (ar ? "١٢ ساعة" : "12-hour")), ar ? "يظهر في الساعة الكبيرة ومركز التحكم والمواقيت وشاشة التوقف" : "Used on the home clock, control centre, prayer times and the screen saver", true, false, () -> pick(clk, new String[] {L.digits(this, ar ? "١٢ ساعة" : "12-hour"), L.digits(this, ar ? "٢٤ ساعة" : "24-hour")}, Dates.h24(this) ? 1 : 0, i -> Prefs.put(this, "clock24", i == 1 ? "1" : "0")));
                final String df = ar ? "التاريخ الأساسي" : "Main date";
                final String[] cals = ar ? new String[] {"الهجري", "الميلادي"} : new String[] {"Hijri", "Gregorian"};
                final int cal = Dates.gregFirst(this) ? 1 : 0;
                row(R.drawable.ic_clock, df, cals[cal], ar ? "يظهر أولًا وبخط أعرض، والآخر تحته أو بعده" : "Shown first and larger; the other one follows", true, false,
                        () -> pick(df, cals, cal, i -> { Prefs.put(this, "date_first", i == 1 ? "greg" : "hijri"); Prefs.bump(this); }));
                final String dw = ar ? "خط التاريخين" : "Date style";
                final String[] looks = ar ? new String[] {"الأساسي أعرض", "الاثنين بنفس الخط"} : new String[] {"Main date bolder", "Both alike"};
                final int look = Dates.alike(this) ? 1 : 0;
                row(R.drawable.ic_clock, dw, looks[look], ar ? "الأساسي أوضح من الآخر، أو الاثنين بالحجم والخط نفسه" : "The main date stands out, or the two look the same", true, false,
                        () -> pick(dw, looks, look, i -> { Prefs.put(this, "date_weight", i == 1 ? "both" : "main"); Prefs.bump(this); }));
                if (ar) {
                    final String num = "شكل الأرقام";
                    row(R.drawable.ic_clock, num, L.western(this) ? "123" : "١٢٣", "الواجهة تبقى عربية، وتختار أنت شكل الأرقام في الساعة والتاريخ والمواقيت", true, false, () -> pick(num, new String[] {"عربية  ١٢٣", "إنجليزية  123"}, L.western(this) ? 1 : 0, i -> { Prefs.put(this, "digits", i == 1 ? "en" : ""); Prefs.bump(this); }));
                }
                row(R.drawable.ic_h_pin2, ar ? "الموقع" : "Location", Place.name(this), ar ? "المدينة للمواقيت والطقس" : "The city for prayer times and weather", true, false, () -> go(PLACE));
                if (Prefs.on(this, "weather"))
                    row(R.drawable.ic_sun, ar ? "شكل الطقس" : "Weather look", "", ar ? "أيقونات الطقس وحركتها" : "The weather pictures and their movement", true, false, () -> go(WEATHER));
                fontRow();
                final String nav = ar ? "طريقة التنقل" : "Moving around";
                final String[] ways = ar ? new String[] {"الكبسولة المتحركة", "تقليدي"} : new String[] {"Gliding capsule", "Classic"};
                final int way = Glider.on(this) ? 0 : 1;
                row(R.drawable.ic_h_layout, nav, ways[way], ar ? "الكبسولة المتحركة: لوح زجاجي ينزلق بين التطبيقات والصفحة تنساب. تقليدي: إطار على التطبيق المحدد من غير حركة انتقال" : "Gliding capsule: a glass plate slides between apps and the page flows. Classic: a frame on the chosen app, with no travelling motion", true, false,
                        () -> pick(nav, ways, way, i -> { Prefs.put(this, "nav_motion", i == 0 ? "1" : "0"); Prefs.bump(this); }));
                final String calm = ar ? "تقليل الحركة" : "Reduce motion";
                row(R.drawable.ic_h_layout, calm, "", ar ? "الكلمات تتغير فوراً، والصورة ثابتة، ومفيش حاجة بتتحرك لوحدها" : "Words change at once, the photo stays still, nothing moves on its own", false, Prefs.get(this, "reduce_motion", "0").equals("1"), () -> { Prefs.put(this, "reduce_motion", Prefs.get(this, "reduce_motion", "0").equals("1") ? "0" : "1"); Prefs.bump(this); render(calm); });
                final String strong = ar ? "تباين عالٍ" : "High contrast";
                row(R.drawable.ic_h_layout, strong, "", ar ? "زجاج أغمق خلف الكلام علشان يبان أكتر" : "Darker glass behind the words so they stand out", false, Access.contrast(this), () -> { Prefs.put(this, "high_contrast", Access.contrast(this) ? "0" : "1"); Prefs.bump(this); render(strong); });
            } else if (section == DEVICE) {
                row(R.drawable.ic_h_gear2, ar ? "إعداد تلفزيوني" : "TV setup", "", ar ? "يجهّز سِدرة من التلفزيون نفسه: الصلاحيات، الأسهم، الشاشة الرئيسية، التسريع، وتنظيف التطبيقات" : "Sets Sidra up from the TV itself: permissions, arrows, home screen, speed-up and cleaning up apps", true, false, () -> startActivity(new Intent(this, SetupActivity.class)));
                row(R.drawable.ic_refresh, ar ? "المساحة والتنظيف" : "Storage and cleanup", "", ar ? "شوف إيه واخد المساحة، وامسح المؤقت والمنزّلات والتطبيقات اللي مش محتاجها" : "See what takes the room; remove temporary files, downloads and apps you do not need", true, false, () -> asManager(() -> startActivity(new Intent(this, StorageActivity.class))));
                row(R.drawable.ic_download, ar ? "النسخ الاحتياطي" : "Backup", Backup.copies(this).isEmpty() ? "" : when(Backup.copies(this).get(0)), ar ? "احفظ كل إعداداتك واسترجعها، أو انقلها إلى تلفزيون آخر" : "Save all your settings and bring them back, or move them to another TV", true, false, () -> asManager(() -> go(BACKUP)));
                boolean homeOk = isDefaultHome() && (HomeActivator.competingEnabledLaunchers(this).isEmpty() || "1".equals(Prefs.get(this, HomeActivator.PREF_VERIFIED, "")));
                String homeVal = !isDefaultHome() ? (ar ? "ليست سِدرة" : "Not Sidra") : (!homeOk ? (ar ? "تحتاج تأكيد" : "Needs verify") : (ar ? "سِدرة" : "Sidra"));
                row(R.drawable.ic_h_home, ar ? "الشاشة الرئيسية الافتراضية" : "Default Home", homeVal, ar ? "يعيّن سِدرة، يعطّل اللانشر المنافس بأمان، ويختبر زر الهوم مع تراجع تلقائي عند الفشل" : "Sets Sidra, safely disables competing launcher, verifies Home key with auto-rollback", true, false, () -> makeDefaultHome());
                final String backHome=ar?"الرجوع إلى اللانشر الآخر":"Back to another launcher";
                boolean returnHome="1".equals(Prefs.get(this,"back_home","0"));
                row(R.drawable.ic_h_home,backHome,"",ar?"من أعلى الرئيسية، زر الرجوع يفتح لانشر آخر بدون تغيير الافتراضي. يتوقف في الضيافة وعند قفل الإعدادات.":"At the top of Home, Back opens another launcher without changing the default. Disabled in guest mode and while settings are locked.",false,returnHome,()->{
                    Prefs.put(this,"back_home",returnHome?"0":"1");render(backHome);
                });
                if (AdDns.supported()) {
                    final String ads = ar ? "منع الإعلانات" : "Ad blocking";
                    final String[] dns = new String[AdDns.HOSTS.length + 1];
                    for (int i = 0; i < AdDns.HOSTS.length; i++) dns[i] = AdDns.name(i, ar);
                    dns[AdDns.HOSTS.length] = ar ? "مخصّص…" : "Custom…";
                    final int using = AdDns.current(this);
                    row(R.drawable.ic_globe, ads, using < 0 ? (ar ? "سيرفر تاني" : "Another server") : using == 0 ? (ar ? "غير مفعّل" : "Off") : AdDns.HOSTS[using].contains("adguard") ? "AdGuard" : dns[using].replace("\u200f", "").split("[ ,]")[0],
                            ar ? "خادم DNS الخاص في أندرويد: اختار AdGuard عشان تمنع الإعلانات. مش بيمنع إعلانات يوتيوب" : "Android's Private DNS: pick AdGuard to block ads. YouTube's own ads stay", true, false, () -> {
                        if (AdDns.allowed(this)) pick(ads, dns, using < 0 ? AdDns.HOSTS.length : using, i -> {
                            if (i < AdDns.HOSTS.length) AdDns.set(this, i); else startActivity(new Intent(this, DnsActivity.class));
                        });
                        else Toast.makeText(this, ar ? "محتاج إذن مرة واحدة: شغّل «التجهيز» من جديد" : "One permission is needed: run Setup again", Toast.LENGTH_LONG).show();
                    });
                }
                row(R.drawable.ic_h_gear2, ar ? "النظام" : "System", "", ar ? "إعدادات التلفزيون: الشبكة والصوت والصورة" : "TV settings: network, sound and picture", true, false, () -> {
                    try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (RuntimeException ignored) { }
                });
                row(R.drawable.ic_lock, ar ? "الصلاحيات" : "Permissions", "", ar ? "ما المسموح لسِدرة وما الناقص" : "What Sidra is allowed and what is missing", true, false, () -> go(PERMIT));
                row(R.drawable.ic_check, ar ? "صلّحها" : "Fix it", needs(), ar ? "يفحص سِدرة ويصلّح الناقص، وآخر ما فعله العقل" : "Checks Sidra, puts right what it can, and shows what it did", true, false, () -> startActivity(new Intent(this, FixActivity.class)));
                row(R.drawable.ic_h_info2, ar ? "التشخيص" : "Diagnostics", "", ar ? "معلومات الجهاز وسِدرة، لما يكون فيه مشكلة" : "About this TV and Sidra, for when something is wrong", true, false, () -> go(DIAG));
                row(R.drawable.ic_book, ar ? "المساعدة" : "Help", "", ar ? "إزاي تستخدم سِدرة بالريموت" : "How to use Sidra with the remote", true, false, () -> go(HELP));
                final String waits = Updater.waiting(this);
                row(R.drawable.ic_refresh, ar ? "التحديثات" : "Updates", waits == null ? BuildConfig.VERSION_NAME : (ar ? "● جديد " : "● New ") + waits.replace("v", ""), Installer.BUILT_IN ? (ar ? "ابحث عن إصدار جديد وثبّته" : "Look for a new version and install it") : ar ? "اعرف إن كان هناك إصدار جديد" : "See if a new version is out", true, false, () -> go(UPDATES));
            }
            View back = focusLabel == null ? null : list.findViewWithTag(focusLabel);
            if (back != null) first = back;
            if (first == null) first = list.getChildAt(0);
        } else if (page.equals(CARDS) || page.equals("look") || page.equals("shown")) {
            final boolean look = page.equals("look"), shown = page.equals("shown");
            title.setText(look ? (ar ? "الشكل" : "Look") : shown ? (ar ? "عناصر الشاشة" : "Screen elements") : (ar ? "الشاشة الرئيسية" : "Home Screen"));
            if (!look && !shown) {
                row(R.drawable.ic_h_layout, ar ? "الشكل" : "Look", "", ar ? "الزجاج وطريقة التنقل وشكل الطقس وأحجام التطبيقات" : "Glass, moving around, weather look and app sizes", true, false, () -> go("look"));
                row(R.drawable.ic_shapes, ar ? "عناصر الشاشة" : "Screen elements", "", ar ? "القالب الجاهز والكروت والساعة والتحية والطقس والدوك" : "Ready layout, cards, clock, greeting, weather and the dock", true, false, () -> go("shown"));
            } else if (look) {
                final String hc = ar ? "ساعة الشاشة الرئيسية" : "Home clock";
                final String[] looks = ar ? new String[] {"أرقام", "عقارب"} : new String[] {"Digits", "Analog"};
                final int dial = "analog".equals(Prefs.get(this, "home_clock", "digital")) ? 1 : 0;
                row(R.drawable.ic_clock, hc, looks[dial], ar ? "الساعة أعلى الشاشة الرئيسية: أرقام أو عقارب" : "The clock at the top of the home screen: digits or a dial", true, false,
                        () -> pick(hc, looks, dial, i -> {
                            Prefs.put(this, "home_clock", i == 1 ? "analog" : "digital");
                            if (i == 1) Prefs.put(this, "depth_home", "");
                            Prefs.bump(this);
                        }));
                if (dial == 1)
                    barRow(R.drawable.ic_clock, ar ? "حجم ساعة العقارب" : "Dial size", ar ? "يمين وشمال. الأكبر من ١٠٠٪ ياخد مكان كارت حالة الجهاز" : "Left and right. Above 100% it takes the device card's place",
                            Prefs.number(this, "home_clock_size", 100, 80, 200), 80, 200, 20, v -> { Prefs.put(this, "home_clock_size", "" + v); Prefs.bump(this); });
            } else {
                final String[] layouts = ar ? new String[] {"كامل", "إسلامي", "هادئ"} : new String[] {"Everything", "Islamic", "Calm"};
                final int layout = Prefs.layout(this);
                final String lay = ar ? "قالب جاهز" : "Ready layout";
                row(R.drawable.ic_h_layout, lay, layout < 0 ? (ar ? "مخصص" : "Custom") : layouts[layout], ar ? "كامل: كل شيء. إسلامي: المواقيت والآية والأذكار. هادئ: الساعة والطقس والتطبيقات فقط" : "Everything; Islamic: prayer, verse and adhkar; Calm: clock, weather and apps only", true, false,
                        () -> pick(lay, layouts, layout, i -> Prefs.useLayout(this, i)));
                row(R.drawable.ic_h_layout, ar ? "كروت الرئيسية" : "Home cards", SmartCard.on(this) ? (ar ? "الكارت الذكي" : "Smart card") : (ar ? "الكروت التلاتة" : "Three cards"),
                        ar ? "اختر بين الكروت التلاتة أو كارت ذكي واحد، وتحكم في كل منهما" : "Three cards or one smart card, and what each of them does", true, false, () -> go("cardset"));
                part("clock");
                part("date");
                part("greeting");
                if (Prefs.on(this, "greeting")) {
                    final String myName = Prefs.get(this, ar ? "name_ar" : "name_en", Prefs.get(this, ar ? "name_en" : "name_ar", ""));
                    row(R.drawable.ic_h_person2, ar ? "اسمك في التحية" : "Your name in the greeting", myName, ar ? "فتظهر التحية: صباح الخير يا … اكتبه بالعربي والإنجليزي" : "So the greeting reads: Good morning, … Write it in Arabic and in English", true, false, () -> { named = true; startActivity(new Intent(this, SearchActivity.class).putExtra("name", true)); });
                }
                part("weather");
                part("device");
                part("dock");
                part("recent");
                part("quick");
            }
            first = focusLabel == null ? null : list.findViewWithTag(focusLabel);
            if (first == null) first = list.getChildAt(0);
        } else if (page.equals("welcome")) {
            title.setText(ar ? "شاشة الترحيب" : "Welcome screen");
            final boolean on = Prefs.get(this, "welcome_on", "1").equals("1");
            final String t = ar ? "تفعيل" : "Enable";
            row(R.drawable.ic_h_photos, t, on ? (ar ? "مفعّلة" : "On") : (ar ? "متوقفة" : "Off"), ar ? "بعد تشغيل التلفزيون أو بعد نوم ساعة أو أكتر. زر OK أو الرجوع يتخطاها" : "After the TV starts or wakes from an hour's sleep. OK or Back skips it", false, false, () -> {
                Prefs.put(this, "welcome_on", on ? "0" : "1");
                render(t);
            });
            row(R.drawable.ic_image, ar ? "صورة الخلفية" : "Background", WelcomeActivity.picture(this).exists() ? (ar ? "صورتك" : "Yours") : (ar ? "الأساسية" : "Default"), ar ? "من فلاشة أو ذاكرة التلفزيون أو الموبايل" : "From a stick, the TV or the phone", true, false,
                    () -> { named = true; startActivity(new Intent(this, WelcomeActivity.class).putExtra("pick", true)); });
            row(R.drawable.ic_book, ar ? "النص الأساسي" : "Main line", WelcomeActivity.words(this, 1), "", true, false,
                    () -> { named = true; startActivity(new Intent(this, SearchActivity.class).putExtra("welcome", true).putExtra("line", 1)); });
            row(R.drawable.ic_book, ar ? "النص الثانوي" : "Second line", WelcomeActivity.words(this, 2), "", true, false,
                    () -> { named = true; startActivity(new Intent(this, SearchActivity.class).putExtra("welcome", true).putExtra("line", 2)); });
            final String[][] flags = {{"welcome_sub", ar ? "إظهار النص الثانوي" : "Show second line"}, {"welcome_logo", ar ? "إظهار الشعار" : "Show logo"}, {"welcome_anim", ar ? "الحركة" : "Animation"}};
            for (final String[] f : flags) {
                final boolean yes = WelcomeActivity.yes(this, f[0]);
                row(R.drawable.ic_h_photos, f[1], yes ? (ar ? "مفعّل" : "On") : (ar ? "متوقف" : "Off"), "", false, false, () -> {
                    Prefs.put(this, f[0], yes ? "0" : "1");
                    render(f[1]);
                });
            }
            final String dl = ar ? "مدة الظهور" : "Shown for";
            final int[] secs = {2, 3, 5};
            final String[] sn = new String[secs.length];
            int at = 1;
            for (int i = 0; i < secs.length; i++) { sn[i] = L.digits(this, secs[i] + (ar ? " ثواني" : " s")); if (secs[i] == WelcomeActivity.seconds(this)) at = i; }
            final int cur = at;
            row(R.drawable.ic_clock, dl, sn[cur], "", true, false, () -> pick(dl, sn, cur, i -> Prefs.put(this, "welcome_secs", String.valueOf(secs[i]))));
            row(R.drawable.ic_h_layout, ar ? "أماكن العناصر" : "Positions", "", ar ? "حرّك الشعار والنصوص بالريموت وشوف النتيجة" : "Move the logo and the lines with the remote", true, false,
                    () -> startActivity(new Intent(this, WelcomeActivity.class).putExtra("arrange", true)));
            row(R.drawable.ic_h_photos, ar ? "معاينة" : "Preview", "", ar ? "شوفها دلوقتي على الشاشة كلها" : "Full screen, now", false, false, () -> startActivity(new Intent(this, WelcomeActivity.class)));
            final String back = ar ? "الرجوع للوضع الأساسي" : "Restore defaults";
            row(R.drawable.ic_h_photos, back, "", ar ? "الخلفية والنصوص والأماكن والمدة ترجع زي الأول" : "Background, lines, places and duration as they were", false, false, () -> {
                WelcomeActivity.restore(this);
                render(back);
            });
        } else if (page.equals("hide")) {
            title.setText(ar ? "إظهار وإخفاء" : "Show or hide");
            final boolean deep = DepthScenes.active(this, DepthScenes.HOME) != null;
            final String home = ar ? "الرئيسية: " : "Home: ", saver = ar ? "التوقف: " : "Saver: ";
            shownRow(home + (ar ? "الساعة" : "clock"), "show_clock", Prefs.on(this, "clock"), () -> Prefs.set(this, "clock", !Prefs.on(this, "clock")));
            shownRow(home + (ar ? "التاريخ" : "date"), "show_date", Prefs.on(this, "date"), () -> Prefs.set(this, "date", !Prefs.on(this, "date")));
            final boolean cards = !Prefs.get(this, "cards_off", "0").equals("1");
            shownRow(home + (ar ? "الكروت" : "cards"), "cards", cards, () -> Prefs.put(this, "cards_off", cards ? "1" : "0"));
            // the person's own layout and the one smart card choose their contents elsewhere
            if (cards && Prefs.get(this, CardStudio.key(deep), "").isEmpty() && (deep || !SmartCard.on(this)))
                for (final String[] k : new String[][] {{"prayer", "بطاقة الصلاة", "prayer card"}, {"verse", "بطاقة الآية", "verse card"}, {"adhkar", "بطاقة الأذكار", "adhkar card"}})
                    shownRow(home + k[ar ? 1 : 2], k[0], Prefs.on(this, k[0]), () -> Prefs.set(this, k[0], !Prefs.on(this, k[0])));
            saverRow(saver + (ar ? "الساعة" : "clock"), "clock");
            saverRow(saver + (ar ? "التاريخ" : "date"), "date");
            saverRow(saver + (ar ? "الكروت" : "cards"), "cards");
            if (!Prefs.get(this, "sv_cards", "1").equals("0")) {
                saverRow(saver + (ar ? "الآية" : "verse"), "verse");
                saverRow(saver + (ar ? "الصلاة القادمة" : "next prayer"), "prayer");
                saverRow(saver + (ar ? "المناسبة" : "occasion"), "occasion");
                saverRow(saver + (ar ? "الموسم" : "season"), "season");
            }
            saverRow(saver + (ar ? "الطقس" : "weather"), "weather");
        } else if (page.equals("floating")) {
            title.setText(ar ? "الكروت العائمة" : "Floating Cards");
            final FloatingCardsConfig fc = FloatingCardsConfig.load(this);
            final boolean canOv = FloatingCardsConfig.canDrawOverlays(this);
            final boolean canUsg = FloatingCardsConfig.hasUsageStatsPermission(this);
            final String lblEn = ar ? "تفعيل الكروت العائمة" : "Enable Floating Cards";
            row(R.drawable.ic_h_layout, lblEn, fc.enabled ? (ar ? "مفعّلة" : "On") : (ar ? "متوقفة" : "Off"),
                ar ? "معطّلة افتراضيًا. عند التعطيل تُزال كل النوافذ وتتوقف الخدمة فورًا" : "Off by default. Disabling removes all overlays and stops the service immediately",
                false, fc.enabled, () -> {
                    if (!fc.enabled && !FloatingCardsConfig.canDrawOverlays(this)) {
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:" + getPackageName())));
                        } catch (RuntimeException ignored) {}
                        return;
                    }
                    fc.enabled = !fc.enabled;
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                    render(lblEn);
                });
            row(R.drawable.ic_lock, ar ? "إذن الظهور فوق التطبيقات" : "Display over other apps",
                canOv ? (ar ? "ممنوح" : "Granted") : (ar ? "مطلوب" : "Required"),
                ar ? "الصلاحية الرسمية الوحيدة لعرض الكروت دون Root أو إمكانية وصول" : "Official Android permission required to render floating cards",
                true, false, () -> {
                    try {
                        startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            android.net.Uri.parse("package:" + getPackageName())));
                    } catch (RuntimeException ignored) {}
                });
            row(R.drawable.ic_lock, ar ? "إذن قواعد التطبيقات (اختياري)" : "App rules permission (optional)",
                canUsg ? (ar ? "ممنوح" : "Granted") : (ar ? "غير ممنوح" : "Not granted"),
                ar ? "مطلوب فقط لاستثناء أو تحديد تطبيقات معينة عبر Usage Access الرسمي" : "Needed only for per-app exclusions/allowlists via official Usage Access",
                true, false, () -> {
                    try { startActivity(new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
                    catch (RuntimeException ignored) {}
                });
            final String lblShow = ar ? "إظهار مؤقت الآن (٢٥ ثانية)" : "Show temporarily now (25s)";
            row(R.drawable.ic_clock, lblShow, "",
                ar ? "يعرض الكروت مؤقتًا للمعاينة أو عند الطلب" : "Displays floating cards temporarily on demand",
                false, false, () -> {
                    if (fc.cards.isEmpty()) { fc.cards.add(FloatingCardsConfig.defaultFirstCard()); FloatingCardsConfig.save(this, fc); }
                    FloatingCardsService.showOnDemand(this, "", 25);
                });
            // Direct TV controls for Floating Card Position, Size, and Opacity
            final FloatingCardsConfig.CardSpec firstCard = fc.cards.isEmpty() ? FloatingCardsConfig.defaultFirstCard() : fc.cards.get(0);
            final String lblPos = ar ? "موقع الكارت العائم" : "Floating card position";
            final String[] posLbls = ar
                ? new String[]{"أعلى اليمين", "أعلى اليسار", "أسفل اليمين", "أسفل اليسار", "أعلى المنتصف", "أسفل المنتصف", "تحريك حر"}
                : new String[]{"Top Right", "Top Left", "Bottom Right", "Bottom Left", "Top Center", "Bottom Center", "Free move"};
            final int[][] posVals = {{100, 0}, {0, 0}, {100, 100}, {0, 100}, {50, 0}, {50, 100}};
            int curPos = 0;
            int bestD = Integer.MAX_VALUE;
            for (int i = 0; i < posVals.length; i++) {
                int dist = Math.abs(firstCard.xPct - posVals[i][0]) + Math.abs(firstCard.yPct - posVals[i][1]);
                if (dist < bestD) { bestD = dist; curPos = i; }
            }
            final int selPos = bestD == 0 ? curPos : posVals.length;
            row(R.drawable.ic_h_layout, lblPos, posLbls[selPos],
                ar ? "اختر مكان ظهور الكارت فوق التطبيقات (أو اسحبه بحرية من تطبيق الموبايل)" : "Choose where the card floats over apps (or drag freely in Sidra Mobile)",
                true, false, () -> pick(lblPos, posLbls, selPos, i -> {
                    if (fc.cards.isEmpty()) fc.cards.add(firstCard);
                    if (i == posVals.length) {
                        if (!FloatingCardsConfig.canDrawOverlays(this)) {
                            say(ar ? "امنح إذن الظهور فوق التطبيقات أولاً" : "Allow display over other apps first");
                            return;
                        }
                        beginMove(firstCard);
                        return;
                    }
                    firstCard.xPct = posVals[i][0];
                    firstCard.yPct = posVals[i][1];
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                }));
            final String lblSize = ar ? "حجم الكارت العائم" : "Floating card size";
            final String[] sizeLbls = ar
                ? new String[]{"صغير جدًا (٥٥٪)", "صغير (٧٠٪)", "متوسط (٨٥٪)", "كبير (١٠٠٪)", "كبير جدًا (١٢٥٪)", "ضخم (١٤٥٪)", "أقصى حجم (١٦٠٪)"}
                : new String[]{"Extra Small (55%)", "Small (70%)", "Medium (85%)", "Large (100%)", "Extra Large (125%)", "Huge (145%)", "Maximum (160%)"};
            final float[] sizeVals = {0.55f, 0.70f, 0.85f, 1.00f, 1.25f, 1.45f, 1.60f};
            int curSz = 1;
            float bestSz = 99f;
            for (int i = 0; i < sizeVals.length; i++) {
                float diff = Math.abs(firstCard.scale - sizeVals[i]);
                if (diff < bestSz) { bestSz = diff; curSz = i; }
            }
            final int selSz = curSz;
            row(R.drawable.ic_shapes, lblSize, sizeLbls[selSz],
                ar ? "صغّر الكارت ليكون مريحًا أثناء مشاهدة الأفلام أو كبّره للوضوح" : "Shrink for unobtrusive movie watching or enlarge for readability",
                true, false, () -> pick(lblSize, sizeLbls, selSz, i -> {
                    if (fc.cards.isEmpty()) fc.cards.add(firstCard);
                    firstCard.scale = sizeVals[i];
                    if (firstCard.framePct == 0) firstCard.fontScale = Math.max(0.70f, Math.min(1.50f, sizeVals[i] + 0.10f));
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                }));
            final String lblText = ar ? "حجم الخط والأرقام في الكارت" : "Card text and figures size";
            final int[] textVals = {50, 60, 70, 80, 90, 100, 115, 130, 150, 175, 200};
            final String[] textLbls = new String[textVals.length];
            int curText = 5;
            for (int i = 0; i < textVals.length; i++) {
                textLbls[i] = L.digits(this, textVals[i] + "%");
                if (firstCard.textPct == textVals[i]) curText = i;
            }
            final int selText = curText;
            row(R.drawable.ic_shapes, lblText, L.digits(this, firstCard.textPct + "%"),
                firstCard.framePct > 0
                    ? (ar ? "يتغيّر الخط ويبقى الكارت كما هو. إن لم يكبر أكثر فقد امتلأ الكارت، فكبّر حجمه" : "The text changes and the card stays. If it grows no more the card is full: enlarge the card")
                    : (ar ? "يكبر الكارت مع الخط. لتثبيته اختر «ثابت» من «مقاس الكارت مع الخط»" : "The card grows with the text. To hold it, choose Fixed under “Card when text changes”"),
                true, false, () -> pick(lblText, textLbls, selText, i -> {
                    if (fc.cards.isEmpty()) fc.cards.add(firstCard);
                    for (FloatingCardsConfig.CardSpec s : fc.cards) s.textPct = textVals[i];
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                }));
            final String lblFix = ar ? "مقاس الكارت مع الخط" : "Card when text changes";
            row(R.drawable.ic_h_layout, lblFix, firstCard.framePct > 0 ? (ar ? "ثابت" : "Fixed") : (ar ? "يتبع الخط" : "Follows the text"),
                ar ? "ثابت: تتحكم في حجم الكارت وحده، وحجم الخط والأرقام وحده" : "Fixed: the card's size and its text size are each set on their own",
                false, false, () -> {
                    if (fc.cards.isEmpty()) fc.cards.add(firstCard);
                    final boolean fix = firstCard.framePct == 0;
                    for (FloatingCardsConfig.CardSpec s : fc.cards) { s.framePct = fix ? s.textPct : 0; s.textBase = s.scale; }
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                    render(lblFix);
                });
            final String lblGap = ar ? "المسافة بين الأسطر في الكارت" : "Space between the card's lines";
            final int[] gapVals = {-25, -15, 0, 20, 40};
            final String[] gapLbls = ar ? new String[]{"متقاربة جدًا", "متقاربة", "عادية", "متباعدة", "متباعدة جدًا"}
                : new String[]{"Very close", "Close", "Normal", "Open", "Very open"};
            int curGap = 2;
            for (int i = 0; i < gapVals.length; i++) if (firstCard.gapPct == gapVals[i]) curGap = i;
            final int selGap = curGap;
            row(R.drawable.ic_h_layout, lblGap, gapLbls[selGap],
                ar ? "قرّب الأسطر من بعضها أو باعدها" : "Draw the lines closer or farther apart",
                true, false, () -> pick(lblGap, gapLbls, selGap, i -> {
                    if (fc.cards.isEmpty()) fc.cards.add(firstCard);
                    for (FloatingCardsConfig.CardSpec s : fc.cards) s.gapPct = gapVals[i];
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                }));
            final String lblOp = ar ? "شفافية الكارت العائم" : "Floating card opacity";
            final int[] opVals = {5, 10, 15, 20, 30, 40, 50, 70, 85, 100};
            final String[] opLbls = new String[opVals.length];
            for (int i = 0; i < opVals.length; i++) opLbls[i] = L.digits(this, opVals[i] + "%");
            int curOp = 2;
            int bestOp = 999;
            for (int i = 0; i < opVals.length; i++) {
                int diff = Math.abs(firstCard.opacity - opVals[i]);
                if (diff < bestOp) { bestOp = diff; curOp = i; }
            }
            final int selOp = curOp;
            row(R.drawable.ic_moon, lblOp, L.digits(this, firstCard.opacity + "%"),
                ar ? "تحكّم في وضوح الكارت فوق الفيديو والتطبيقات" : "Adjust card transparency over video and apps",
                true, false, () -> pick(lblOp, opLbls, selOp, i -> {
                    if (fc.cards.isEmpty()) fc.cards.add(firstCard);
                    firstCard.opacity = opVals[i];
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                }));
            final String lblBacking = ar ? "خلفية الكارت العائم" : "Floating card background";
            final int[] backgrounds = {-1, 0, 3, 5, 10, 15, 25, 40, 60};
            String[] backLabels = new String[backgrounds.length];
            backLabels[0] = ar ? "النمط الأصلي" : "Original style";
            backLabels[1] = ar ? "نص فقط" : "Text only";
            int chosen = 0;
            for (int i = 1; i < backgrounds.length; i++) {
                if (i > 1) backLabels[i] = L.digits(this, backgrounds[i] + "%");
                if (backgrounds[i] == firstCard.backing) chosen = i;
            }
            final int selectedBacking = chosen;
            row(R.drawable.ic_h_layout, lblBacking, backLabels[selectedBacking],
                ar ? "نص فقط أو خلفية خفيفة بلا تمويه للفيديو. النسبة الأقل تُظهر ما وراء الكارت أكثر."
                   : "Keep text visible without blurring video. Lower percentages reveal more of the picture.",
                true, false, () -> pick(lblBacking, backLabels, selectedBacking, i -> {
                    if (fc.cards.isEmpty()) fc.cards.add(firstCard);
                    firstCard.backing = backgrounds[i];
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                }));
            final String lblShift = ar ? "حماية OLED — تحريك طفيف" : "OLED protection — subtle shift";
            row(R.drawable.ic_shapes, lblShift, "",
                ar ? "يحرك الكارت بضع بكسلات دوريًا لحماية شاشات OLED" : "Subtle periodic pixel drift to protect OLED panels",
                false, fc.oledShift, () -> {
                    fc.oledShift = !fc.oledShift;
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                    render(lblShift);
                });
            final String lblDim = ar ? "تعتيم OLED للسطوع" : "OLED brightness dim";
            final String[] dimLbls = {L.digits(this, "100%"), L.digits(this, "80%"), L.digits(this, "60%"), L.digits(this, "45%")};
            final int[] dimVals = {100, 80, 60, 45};
            int curDim = 0;
            for (int i = 0; i < dimVals.length; i++) if (fc.oledDimPct == dimVals[i]) curDim = i;
            final int selDim = curDim;
            row(R.drawable.ic_moon, lblDim, L.digits(this, fc.oledDimPct + "%"),
                ar ? "يقلل سطوع الكروت العائمة لحماية الشاشة وراحة العين" : "Reduces card luminance for OLED safety and eye comfort",
                true, false, () -> pick(lblDim, dimLbls, selDim, i -> {
                    fc.oledDimPct = dimVals[i];
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                }));
            final String lblHide = ar ? "إخفاء دوري للراحة (OLED)" : "Periodic OLED rest-hide";
            final String[] hideLbls = ar ? new String[]{"متوقف", "كل ١٥ دقيقة", "كل ٣٠ دقيقة", "كل ٦٠ دقيقة"} : new String[]{"Off", "Every 15 min", "Every 30 min", "Every 60 min"};
            final int[] hideVals = {0, 15, 30, 60};
            int curHide = 0;
            for (int i = 0; i < hideVals.length; i++) if (fc.oledHideEveryMin == hideVals[i]) curHide = i;
            final int selHide = curHide;
            row(R.drawable.ic_clock, lblHide, hideLbls[selHide],
                ar ? "يخفي الكروت ٢٥ ثانية دوريًا لراحة بكسلات الشاشة" : "Briefly hides cards for 25s periodically to rest screen pixels",
                true, false, () -> pick(lblHide, hideLbls, selHide, i -> {
                    fc.oledHideEveryMin = hideVals[i];
                    FloatingCardsConfig.save(this, fc);
                    FloatingCardsService.sync(this);
                }));
            final String lblReset = ar ? "إعادة الكروت العائمة للافتراضي" : "Reset Floating Cards";
            row(R.drawable.ic_h_layout, lblReset, L.digits(this, fc.cards.size() + " / " + FloatingCardsConfig.MAX_CARDS),
                ar ? "يمكنك تخصيص المواقع والألوان والكروت المركّبة بالكامل من تطبيق الموبايل" : "Customize positions, colors, schedules and composite cards from Sidra Mobile",
                false, false, () -> {
                    FloatingCardsConfig.save(this, FloatingCardsConfig.defaults());
                    FloatingCardsService.sync(this);
                    render(lblReset);
                });
        } else if (page.equals("cardset")) {
            title.setText(ar ? "كروت الرئيسية" : "Home cards");
            final String studioKey = CardStudio.key(DepthScenes.active(this, DepthScenes.HOME) != null);
            row(R.drawable.ic_h_layout, ar ? "تخصيص الكروت" : "Card studio", ar ? "موصى به" : "Recommended",
                    ar ? "أضف كروت وحرّكها وغيّر حجمها أو أضف صفًا ثانيًا" : "Add, move and resize cards or add a second row", true, false, () -> {
                Prefs.put(this, "studio_edit", "1");
                startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
                finish();
            });
            if (!Prefs.get(this, studioKey, "").isEmpty()) {
                row(R.drawable.ic_h_layout, ar ? "العودة للتخطيط السابق" : "Restore previous layout", "",
                        ar ? "إلغاء التوزيع المخصص لهذا الوضع" : "Clear the custom layout for this mode", false, false, () -> {
                    Prefs.put(this, studioKey, "");
                    Prefs.bump(this);
                    render(null);
                });
                return;
            }
            final boolean one = SmartCard.on(this);
            final String kindLabel = ar ? "نوع العرض" : "What to show";
            final String[] kindNames = ar ? new String[] {"الكروت التلاتة", "الكارت الذكي"} : new String[] {"Three cards", "Smart card"};
            row(R.drawable.ic_h_layout, kindLabel, kindNames[one ? 1 : 0], ar ? "الكروت التلاتة: الصلاة والآية والأذكار. الكارت الذكي: كارت واحد يقلّب بين ما تختاره" : "Three cards: prayer, verse, adhkar. Smart card: one card that takes turns", true, false,
                    () -> pick(kindLabel, kindNames, one ? 1 : 0, i -> { Prefs.put(this, "smart_on", i == 1 ? "1" : "0"); Prefs.bump(this); }));
            if (!one) {
                part("prayer");
                part("verse");
                part("adhkar");
                int shown = 0;
                for (String k : new String[] {"prayer", "verse", "adhkar"}) if (Prefs.on(this, k)) shown++;
                if (shown > 1) {
                    final String[] orders = ar ? new String[] {"الآية ثم الصلاة، والأذكار تحتهما", "الصلاة ثم الآية، والأذكار تحتهما", "الأذكار فوق، وتحتها الآية ثم الصلاة", "الأذكار فوق، وتحتها الصلاة ثم الآية"}
                            : new String[] {"Verse, prayer; adhkar below", "Prayer, verse; adhkar below", "Adhkar on top; verse, prayer", "Adhkar on top; prayer, verse"};
                    int o = 0;
                    try { o = Integer.parseInt(Prefs.get(this, "cards_order", "0")) & 3; } catch (NumberFormatException ignored) { }
                    final int order = o;
                    final String ord = ar ? "ترتيب البطاقات" : "Card order";
                    row(R.drawable.ic_h_layout, ord, "", ar ? "أماكن بطاقة الآية والصلاة والأذكار" : "Where the verse, prayer and adhkar cards sit", true, false,
                            () -> pick(ord, orders, order, i -> { Prefs.put(this, "cards_order", String.valueOf(i)); Prefs.bump(this); }));
                }
                if (Prefs.on(this, "adhkar")) {
                    final String cl = ar ? "الكارت العريض يعرض" : "The wide card shows";
                    final String[] keys = {"adhkar", "weather", "both"};
                    final int cur3 = Math.max(0, java.util.Arrays.asList(keys).indexOf(Weather.thirdCard(this)));
                    row(R.drawable.ic_h_layout, cl, cardName(keys[cur3]), ar ? "الأذكار، أو طقس سبعة أيام، أو الاثنين بالتناوب" : "Adhkar, the week's weather, or both in turn", true, false,
                            () -> pick(cl, new String[] {cardName("adhkar"), cardName("weather"), cardName("both")}, cur3, i -> { Prefs.put(this, "card3", keys[i]); Prefs.bump(this); }));
                }
            } else {
                final String on = ar ? "مفعّل" : "On", off = ar ? "متوقف" : "Off";
                for (final String[] k : SmartCard.KINDS) {
                    final String name = k[ar ? 1 : 2];
                    row(R.drawable.ic_h_layout, name, SmartCard.shows(this, k[0]) ? on : off, ar ? "يأخذ دوره في التقليب" : "Takes its turn in the card", false, false, () -> {
                        int left = 0;
                        for (String[] other : SmartCard.KINDS) if (SmartCard.shows(this, other[0])) left++;
                        if (SmartCard.shows(this, k[0]) && left < 2) { android.widget.Toast.makeText(this, ar ? "لازم محتوى واحد على الأقل" : "Keep at least one", android.widget.Toast.LENGTH_SHORT).show(); return; }
                        Prefs.put(this, "smart_" + k[0], SmartCard.shows(this, k[0]) ? "0" : "1");
                        Prefs.bump(this);
                        render(name);
                    });
                }
                final String ev = ar ? "يقلّب كل" : "Turn every";
                final String[] names = ar ? new String[] {"١٥ ثانية", "٣٠ ثانية", "دقيقة", "دقيقتين", "٥ دقائق"} : new String[] {"15 s", "30 s", "1 min", "2 min", "5 min"};
                int cur = 1;
                for (int i = 0; i < SmartCard.EVERY.length; i++) if (SmartCard.EVERY[i] == SmartCard.every(this)) cur = i;
                final int at = cur;
                row(R.drawable.ic_clock, ev, names[at], ar ? "المدة التي يبقى فيها كل شيء" : "How long each one stays", true, false,
                        () -> pick(ev, names, at, i -> { Prefs.put(this, "smart_every", String.valueOf(SmartCard.EVERY[i])); Prefs.bump(this); }));
                row(R.drawable.ic_h_layout, ar ? "المكان والحجم" : "Position and size", "", ar ? "حرّكه وكبّره بالريموت وأنت تراه على الشاشة الرئيسية" : "Move and size it with the remote, watching it on the home", true, false, () -> {
                    Prefs.put(this, "smart_edit", "1");
                    startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
                    finish();
                });
                row(R.drawable.ic_h_layout, ar ? "المكان والحجم الأصليان" : "Original position and size", "", ar ? "يرجع الكارت إلى مكانه الأول" : "Puts the card back where it started", false, false, () -> {
                    Prefs.put(this, "smart_place", "");
                    Prefs.bump(this);
                    android.widget.Toast.makeText(this, ar ? "رجع لمكانه" : "Put back", android.widget.Toast.LENGTH_SHORT).show();
                });
            }
            first = focusLabel == null ? null : list.findViewWithTag(focusLabel);
            if (first == null) first = list.getChildAt(0);
        } else if (page.equals(PROFILES)) {
            title.setText(ar ? "الملفات الشخصية" : "Profiles");
            List<String> names = Prefs.profiles(this);
            for (int i = 0; i < names.size(); i++) {
                final int idx = i;
                View c = row(Prefs.FACES[i % Prefs.FACES.length], names.get(i), i == Prefs.profile(this) ? (ar ? "الحالي" : "Current") : "", ar ? "الدخول والاسم والصلاحيات" : "Enter, name and permissions", true, false, () -> { editWho = idx; sure = ""; go("profile"); });
                if (first == null || idx == Prefs.profile(this)) first = c;
            }
            if (names.size() < Prefs.FACES.length) row(R.drawable.ic_plus, ar ? "إضافة ملف" : "Add Profile", "", ar ? "ملف جديد بإعداداته الخاصة" : "A new profile with its own settings", false, false, () -> Guard.addProfile(this, () -> { editWho = Prefs.profile(this); Prefs.bump(this); go("profile"); }));
        } else if (page.equals("profile")) {
            final List<String> names = Prefs.profiles(this);
            if (editWho >= names.size()) editWho = 0;
            title.setText(names.get(editWho));
            face();
            final boolean here = editWho == Prefs.profile(this);
            first = row(R.drawable.ic_person, ar ? "دخول" : "Enter", here ? (ar ? "أنت هنا" : "You are here") : "", ar ? "التبديل إلى هذا الملف" : "Switch to this profile", false, false,
                    () -> Guard.switchProfile(this, editWho, () -> { Prefs.bump(this); if (outside) finish(); else render(null); }));
            final String ren = ar ? "تغيير الاسم" : "Rename";
            row(R.drawable.ic_h_person2, ren, "", ar ? "اختر اسماً جاهزاً أو اكتب اسماً" : "Pick a ready name or type one", true, false, () -> manager(() -> {
                final String[] ready = ar ? new String[] {"اكتب اسماً…", "الأطفال", "أبي", "أمي", "العائلة", "الضيوف"} : new String[] {"Type a name…", "Kids", "Dad", "Mum", "Family", "Guests"};
                pick(ren, ready, -1, i -> { if (i == 0) typeName(editWho); else Prefs.renameProfile(this, editWho, ready[i]); });
            }));
            if (editWho == 0) {
                row(R.drawable.ic_lock, ar ? "المدير" : "Manager", Guard.hasPin(this) ? (ar ? "كل الصلاحيات، ودخوله برمز" : "Everything, entered by PIN") : (ar ? "بدون رمز" : "No PIN yet"), ar ? "الرمز السري للمدير من الرقابة الأبوية" : "The manager's PIN, under parental control", true, false, () -> manager(() -> go(PARENT)));
            } else if (!Guard.hasPin(this)) {
                row(R.drawable.ic_lock, ar ? "الصلاحيات" : "Permissions", ar ? "اعمل رمز أولاً" : "Set a PIN first", ar ? "من غير رمز للمدير الصلاحيات مش هتمنع حاجة" : "Without the manager's PIN, limits hold nothing back", true, false, () -> go(PARENT));
            } else {
                final String a1 = ar ? "التطبيقات" : "Apps", s1 = ar ? "الإعدادات" : "Settings", e1 = ar ? "ترتيب التطبيقات وحذفها" : "Arranging and removing apps", in1 = ar ? "الدخول برمز" : "PIN to enter";
                final String pin = ar ? "برمز" : "PIN", free = ar ? "مفتوح" : "Free";
                int n = Guard.limitedApps(this, editWho);
                row(R.drawable.ic_shapes, a1, n == 0 ? (ar ? "كلها مفتوحة" : "All free") : L.digits(this, n + (ar ? " مقيّدة" : " limited")), ar ? "لكل تطبيق: مسموح، أو برمز، أو مخفي" : "Each app: allowed, behind the PIN, or hidden", true, false, () -> manager(() -> { permWho = editWho; appsBack = "profile"; go(PERMAPPS); }));
                row(R.drawable.ic_h_gear2, s1, Guard.settingsOpen(this, editWho) ? free : pin, ar ? "هل يفتح الإعدادات بلا رمز؟" : "Can it open the settings without the PIN?", false, false, () -> manager(() -> { Guard.setSettingsOpen(this, editWho, !Guard.settingsOpen(this, editWho)); render(s1); }));
                row(R.drawable.ic_h_layout, e1, Guard.mayEdit(this, editWho) ? free : pin, ar ? "الضغط المطوّل: النقل والإخفاء وإلغاء التثبيت" : "Holding OK: moving, hiding and uninstalling", false, false, () -> manager(() -> { Guard.setMayEdit(this, editWho, !Guard.mayEdit(this, editWho)); render(e1); }));
                row(R.drawable.ic_lock, in1, Guard.entryLocked(this, editWho) ? (ar ? "مفعّل" : "On") : (ar ? "متوقف" : "Off"), ar ? "يطلب الرمز عند التبديل إلى هذا الملف" : "Ask for the PIN when switching to this profile", false, false, () -> manager(() -> { Guard.setEntryLocked(this, editWho, !Guard.entryLocked(this, editWho)); render(in1); }));
            }
            if (editWho > 0) {
                final String del = ar ? "حذف الملف" : "Remove profile";
                final boolean armed = sure.equals(del);
                row(R.drawable.ic_bin, del, armed ? (ar ? "اضغط ثانية للتأكيد" : "Press again") : "", ar ? "تُحذف إعدادات هذا الملف وصلاحياته. لا يمكن التراجع" : "Its settings and limits are removed. This cannot be undone", false, armed, () -> manager(() -> {
                    if (!armed) { sure = del; render(del); return; }
                    sure = "";
                    Prefs.deleteProfile(this, editWho);
                    editWho = 0;
                    if (outside) finish(); else go(PROFILES);
                }));
            }
        } else if (page.equals(EDITLIST)) {
            title.setText(ar ? "تعديل الملفات" : "Edit profiles");
            List<String> names = Prefs.profiles(this);
            for (int i = 0; i < names.size(); i++) {
                final int who = i;
                View c = row(R.drawable.ic_person, names.get(i), "", "", true, false, () -> { editWho = who; sure = ""; go(EDITONE); });
                if (first == null || i == editWho) first = c;
            }
        } else if (page.equals(EDITONE)) {
            final List<String> names = Prefs.profiles(this);
            title.setText(names.get(editWho));
            final String ren = ar ? "تغيير الاسم" : "Rename";
            first = row(R.drawable.ic_h_person2, ren, "", ar ? "اختر اسماً جاهزاً أو اكتب اسماً" : "Pick a ready name or type one", true, false, () -> {
                final String[] ready = ar ? new String[] {"اكتب اسماً…", "الأطفال", "أبي", "أمي", "العائلة", "الضيوف"} : new String[] {"Type a name…", "Kids", "Dad", "Mum", "Family", "Guests"};
                pick(ren, ready, -1, i -> { if (i == 0) typeName(editWho); else Prefs.renameProfile(this, editWho, ready[i]); });
            });
            if (editWho > 0) {
                final String del = ar ? "حذف الملف" : "Remove profile";
                final boolean armed = sure.equals(del);
                row(R.drawable.ic_bin, del, armed ? (ar ? "اضغط ثانية للتأكيد" : "Press again") : "", ar ? "تُحذف إعدادات هذا الملف وصلاحياته. لا يمكن التراجع" : "Its settings and limits are removed. This cannot be undone", false, armed, () -> {
                    if (!armed) { sure = del; render(del); return; }
                    sure = "";
                    Prefs.deleteProfile(this, editWho);
                    editWho = 0;
                    go(EDITLIST);
                });
            }
        } else if (page.equals(BACKUP)) {
            title.setText(ar ? "النسخ الاحتياطي" : "Backup");
            final java.util.List<java.io.File> copies = Backup.copies(this);
            final java.io.File sent = Backup.fromPhone(this);
            final String save = ar ? "حفظ نسخة الآن" : "Save a copy now";
            first = row(R.drawable.ic_download, save, saving ? (ar ? "جارٍ…" : "Working…") : copies.isEmpty() ? "" : when(copies.get(0)), ar ? "تُحفظ في مجلد التنزيلات على التلفزيون، وتبقى بعد حذف سِدرة. فيها كل الملفات والإعدادات والصور، ولا يُحفظ فيها الرمز السري ولا كلمة سر واي فاي الضيوف" : "Kept in the TV's Downloads folder, and stays there if Sidra is removed. Every profile, setting and picture; not the PIN, nor the guest Wi-Fi password", false, false, () -> {
                if (android.os.Build.VERSION.SDK_INT < 30 && !Backup.maySearch(this)) { saveAfter = true; askFiles(); return; }
                saveCopy(save);
            });
            for (int i = 0; i < copies.size(); i++)
                restoreRow(copies.get(i), (ar ? "استرجاع النسخة المحفوظة" : "Restore the saved copy") + (i == 0 ? "" : L.digits(this, " " + (i + 1))), when(copies.get(i)));
            if (sent.exists()) restoreRow(sent, ar ? "استرجاع النسخة المرسلة من الهاتف" : "Restore the copy sent from the phone", when(sent));
            if (!Backup.maySearch(this)) row(R.drawable.ic_search, ar ? "البحث عن نسخة سابقة" : "Look for an earlier copy", "", ar ? "بعد حذف سِدرة وتثبيتها من جديد: اسمح لها بالوصول إلى الملفات، فتظهر هنا النسخة المحفوظة في التنزيلات" : "After removing and installing Sidra again: allow it to reach the files, and the copy in Downloads shows here", true, false, this::askFiles);
            row(R.drawable.ic_phone, ar ? "عبر الهاتف" : "Through your phone", "", ar ? "من صفحة الهاتف تنزّل النسخة وتحتفظ بها، أو ترسل نسخة إلى هذا التلفزيون أو تلفزيون آخر" : "From the phone page, download the copy to keep, or send one to this TV or another", true, false, () -> go(PHONE));
        } else if (page.equals(SOURCES)) {
            title.setText(ar ? "المصادر" : "Sources");
            for (android.media.tv.TvInputInfo in : Sources.inputs(this)) {
                View r = row(R.drawable.ic_input, String.valueOf(in.loadLabel(this)), "", ar ? "اضغط للانتقال إلى هذا المدخل" : "Press to switch to this input", true, false, () -> { Sources.switchTo(this, in); finish(); });
                if (first == null) first = r;
            }
        } else if (page.equals(BUTTONS)) {
            title.setText(ar ? "أزرار الريموت" : "Remote buttons");
            if (RemoteAccess.live == null) {
                first = row(R.drawable.ic_info, ar ? "فعّل خدمة سِدرة أولاً" : "Switch on Sidra's service first", "", ar ? "من إعدادات إمكانية الوصول، أو من «إعداد تلفزيوني»" : "In the accessibility settings, or through TV setup", true, false, () -> {
                    RemoteAccess.openSettings(this);
                });
            } else {
                final boolean waiting = RemoteAccess.learner != null;
                first = row(R.drawable.ic_plus, waiting ? (ar ? "اضغط الزر الآن…" : "Press the button now…") : (ar ? "إضافة زر" : "Add a button"), "",
                        ar ? "اضغط هنا، ثم اضغط في الريموت الزر الذي تريده، ثم اختر ما يفتحه" : "Press here, then press the button on the remote, then choose what it opens", false, false, () -> {
                    RemoteAccess.learner = scan -> runOnUiThread(() -> chooseApp(scan));
                    render(null);
                });
                java.util.Map<String, String> apps = Buttons.apps(this);
                for (java.util.Map.Entry<Integer, String> b : Buttons.all(this).entrySet()) {
                    final int scan = b.getKey();
                    String name = b.getValue().isEmpty() ? (ar ? "بدون" : "Nothing") : apps.get(b.getValue());
                    if (name == null) continue;   // the app is not on this TV
                    row(R.drawable.ic_h_gear2, name, (ar ? "زر " : "button ") + L.digits(this, String.valueOf(scan)), ar ? "اضغط لتغيير ما يفتحه هذا الزر" : "Press to change what this button opens", true, false, () -> chooseApp(scan));
                }
            }
        } else if (page.equals(HIDDEN)) {
            title.setText(ar ? "التطبيقات المخفية" : "Hidden Apps");
            java.util.Set<String> hid = Prefs.hidden(this);
            if (hid.isEmpty()) first = row(R.drawable.ic_info, ar ? "لا يوجد تطبيقات مخفية" : "No hidden apps", "", ar ? "اضغط مطولاً على تطبيق في الشاشة الرئيسية لإخفائه" : "Long-press an app on the home screen to hide it", false, false, () -> { });
            for (final String pkg : new ArrayList<>(hid)) {
                String label = pkg;
                try { label = String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0))); } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
                View c = row(R.drawable.ic_shapes, label, ar ? "إظهار" : "Show", ar ? "اضغط لإظهار التطبيق في القائمة" : "Select to bring the app back", false, false, () -> {
                    java.util.Set<String> h = Prefs.hidden(this);
                    h.remove(pkg);
                    Prefs.setHidden(this, h);
                    Prefs.bump(this);
                    render(null);
                });
                if (first == null) first = c;
            }
        } else if (page.equals(PLACE)) {
            title.setText(ar ? "الصلاة" : "Prayer");
            Place.Method cm = Place.method(this);
            first = row(R.drawable.ic_h_pin2, ar ? "المدينة" : "City", Place.name(this), ar ? "المدينة التي تُحسب لها المواقيت والطقس" : "The city the prayer times and the weather are for", true, false, () -> go(CITY));
            row(R.drawable.ic_bell, ar ? "طريقة الحساب" : "Method", (Place.autoMethod(this) ? (ar ? "تلقائي · " : "Auto · ") : "") + (ar ? cm.ar : cm.en), cm.note, true, false, () -> go(METHOD));
            final String al = ar ? "حساب العصر" : "Asr";
            final String[] schools = ar ? new String[] {"الجمهور", "الحنفي"} : new String[] {"Standard", "Hanafi"};
            final int school = Place.hanafi(this) ? 1 : 0;
            row(R.drawable.ic_bell, al, schools[school], ar ? "الجمهور: ظل الشيء مثله. الحنفي: ظل الشيء مثلاه" : "Standard: a shadow of one height. Hanafi: two", true, false,
                    () -> pick(al, schools, school, i -> { Prefs.put(this, "asr", i == 1 ? "2" : "1"); retime(); }));
            row(R.drawable.ic_clock, ar ? "تعديل المواقيت" : "Adjust the times", "", ar ? "زوّد أو قلّل دقايق على كل صلاة لتطابق مسجدك" : "Add or take minutes so each prayer matches your mosque", true, false, () -> go(OFFSETS));
            final String hj = ar ? "تعديل التاريخ الهجري" : "Hijri date";
            final String[] shifts = ar ? new String[] {"ناقص يومين", "ناقص يوم", "بدون تعديل", "زائد يوم", "زائد يومين"} : new String[] {"2 days earlier", "1 day earlier", "No change", "1 day later", "2 days later"};
            final int at = Dates.hijriShift(this) + 2;
            row(R.drawable.ic_clock, hj, shifts[at], ar ? "لو رؤية الهلال في بلدك مختلفة عن الحساب" : "Where the moon's sighting differs from the calculation", true, false,
                    () -> pick(hj, shifts, at, i -> { Prefs.put(this, "hijri_adj", "" + (i - 2)); retime(); }));
            row(R.drawable.ic_bell, ar ? "تنبيه الصلاة" : "Prayer Reminder", PrayerAlarm.enabled(this) ? (ar ? "مفعّل" : "On") : (ar ? "متوقف" : "Off"), ar ? "إشعار في أعلى الشاشة عند دخول وقت الصلاة" : "A banner at the top of the screen when a prayer is due", true, false, () -> go(ALERT));
            part("banner");
        } else if (page.equals(CREDITS)) {
            title.setText(ar ? "المصادر والتراخيص" : "Sources and licences");
            row(R.drawable.ic_h_globe2, ar ? "الصفحة على GitHub" : "The page on GitHub", "", ar ? "افتحها على موبايلك بالكاميرا" : "Open it on your phone with the camera", true, false, () -> startActivity(new Intent(this, SourcesPage.class)));
            row(R.drawable.ic_h_person2, ar ? "صور القراء" : "Reciters' photographs", L.digits(this, "" + Credits.PHOTOS.length), ar ? "رخصة كل صورة ومصدرها" : "Each picture's licence and source", true, false, () -> go(CREDITS_PHOTOS));
            row(R.drawable.ic_h_photos, ar ? "مكتبة الصور والأصوات" : "Picture and sound library", L.digits(this, "" + Credits.LIBRARY.length), ar ? "المؤلف والرخصة والمصدر لكل ملف" : "Author, licence and source of each file", true, false, () -> go(CREDITS_LIBRARY));
            credits(Credits.MAIN);
        } else if (page.equals(CREDITS_PHOTOS)) {
            title.setText(ar ? "صور القراء" : "Reciters' photographs");
            credits(Credits.PHOTOS);
        } else if (page.equals(CREDITS_LIBRARY)) {
            title.setText(ar ? "مكتبة الصور والأصوات" : "Picture and sound library");
            credits(Credits.LIBRARY);
        } else if (page.equals(OFFSETS)) {
            title.setText(ar ? "تعديل المواقيت" : "Adjust the times");
            final String[] names = ar ? new String[] {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"} : new String[] {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
            double[] t = Place.worked(this, Modes.today(this));
            for (int i = 0; i < names.length; i++) {
                if (i == PrayerTimes.SUNRISE) continue;
                final int k = i, now = Place.shift(this, i);
                int m = (int) Math.round(t[i] * 60), h = (m / 60) % 24;
                String clock = String.format(java.util.Locale.US, "%d:%02d", Dates.h24(this) ? h : (h + 11) % 12 + 1, m % 60);
                String by = now == 0 ? "" : (now > 0 ? "+" : "−") + Math.abs(now) + (ar ? " د · " : " min · ");
                barRow(R.drawable.ic_clock, names[i], L.digits(this, by + clock), ar ? "يمين وشمال دقيقة بدقيقة" : "Left and right, a minute at a time", now, -30, 30, 1,
                        v -> { Prefs.put(this, "adj_" + k, "" + v); retime(); });
            }
            final String jn = ar ? "وقت ثابت للجمعة" : "Fixed Jumu'ah time";
            final boolean jOn = Place.fixedJumua(this);
            row(R.drawable.ic_bell, jn, jOn ? (ar ? "مفعّل" : "On") : (ar ? "متوقف" : "Off"), ar ? "لو مسجدك يصلي الجمعة في ساعة ثابتة، يحل محل الظهر يوم الجمعة" : "Where the mosque keeps one hour for Jumu'ah; it replaces Dhuhr on Fridays", false, false,
                    () -> { Prefs.put(this, "jumua_on", jOn ? "0" : "1"); retime(); render(jn); });
            if (jOn) {
                final boolean two = Place.clockChanges(this);
                for (final boolean summer : two ? new boolean[] {false, true} : new boolean[] {false}) {
                    int at = Place.jumua(this, summer);
                    barRow(R.drawable.ic_clock, !two ? (ar ? "وقت الجمعة" : "Jumu'ah") : summer ? (ar ? "الجمعة صيفًا" : "Jumu'ah in summer") : (ar ? "الجمعة شتاءً" : "Jumu'ah in winter"), Dates.hm(this, at / 60.0),
                            two ? (ar ? "٥ دقائق في كل مرة. يتبدّل وحده مع التوقيت الصيفي" : "5 minutes at a time. It follows the clock change by itself") : (ar ? "يمين وشمال، ٥ دقائق في كل مرة" : "Left and right, 5 minutes at a time"),
                            at, Place.JUMUA_MIN, Place.JUMUA_MAX, 5, v -> { Prefs.put(this, summer ? "jumua_summer" : "jumua_winter", "" + v); retime(); });
                }
            }
        } else if (page.equals(DIAG)) {
            title.setText(ar ? "التشخيص" : "Diagnostics");
            diagnostics();
        } else if (page.equals(HELP)) {
            title.setText(ar ? "المساعدة" : "Help");
            help();
        } else if (page.equals(GUEST)) {
            title.setText(ar ? "تطبيقات الضيوف" : "Apps for guests");
            for (final AppRepo.App ap : AppRepo.load(this)) {
                final boolean on = Scenes.guestApps(this).contains(ap.pkg);
                View r = row(R.drawable.ic_shapes, ap.label, "", ar ? "اضغط لإظهاره للضيوف أو إخفائه" : "Press to show it to guests or put it away", false, on, () -> {
                    Scenes.setGuestApp(this, ap.pkg, !on);
                    render(ap.label);
                });
                if (first == null || ap.label.equals(focusLabel)) first = r;
            }
        } else if (page.equals(RECIPES)) {
            title.setText(ar ? "قواعد جاهزة" : "Ready rules");
            for (final String id : Recipes.IDS) {
                final String name = Recipes.name(this, id);
                View r = row(R.drawable.ic_shapes, name, "", Recipes.about(this, id), false, Recipes.on(this, id), () -> { Recipes.set(this, id, !Recipes.on(this, id)); render(name); });
                if (first == null || name.equals(focusLabel)) first = r;
            }
            final String mine = ar ? "قواعدي" : "My rules";
            View mr = row(R.drawable.ic_shapes, mine, L.digits(this, String.valueOf(MyRules.all(this).size())), ar ? "اكتب قاعدتك: وقت، وأيام، وإيه اللي يحصل" : "Write your own: a time, the days, and what happens", true, false, () -> go(MYRULES));
            if (mine.equals(focusLabel)) first = mr;
        } else if (page.equals(MYRULES)) {
            title.setText(ar ? "قواعدي" : "My rules");
            final java.util.List<MyRules.One> mine = MyRules.all(this);
            for (int i = 0; i < mine.size(); i++) {
                final int at = i;
                MyRules.One one = mine.get(i);
                String when = Dates.hm(this, one.quarter * Routines.STEP / 60.0) + " · " + MyRules.daysName(ar, one.days);
                View r = row(R.drawable.ic_clock, MyRules.doesName(ar, one.does), when, ar ? "اضغط للتعديل أو الحذف" : "Press to change or delete", true, false, () -> { ruleAt = at; go(RULE); });
                if (first == null) first = r;
            }
            if (mine.size() < MyRules.MAX) {
                final String add = ar ? "إضافة قاعدة" : "Add a rule";
                View r = row(R.drawable.ic_plus, add, "", ar ? "بحد أقصى " + L.digits(this, "" + MyRules.MAX) + " قواعد. تحتاج إذن «الظهور فوق التطبيقات» زي الروتين اليومي" : "Up to " + MyRules.MAX + " rules. They need Display over apps, like the daily routines", false, false, () -> {
                    java.util.List<MyRules.One> l = MyRules.all(this);
                    l.add(new MyRules.One());
                    MyRules.save(this, l);
                    ruleAt = l.size() - 1;
                    go(RULE);
                });
                if (first == null || add.equals(focusLabel)) first = r;
            }
        } else if (page.equals(RULE)) {
            final java.util.List<MyRules.One> all = MyRules.all(this);
            if (ruleAt < 0 || ruleAt >= all.size()) { page = MYRULES; render(null); return; }
            final MyRules.One one = all.get(ruleAt);
            title.setText(ar ? "قاعدة" : "Rule");
            final String wl = ar ? "يحصل" : "Then";
            first = row(R.drawable.ic_shapes, wl, MyRules.doesName(ar, one.does), ar ? "اللي يشتغل في الوقت ده" : "What starts at that time", true, false, () -> {
                String[] nm = new String[MyRules.DOES.length];
                int cu = 0;
                for (int i = 0; i < nm.length; i++) { nm[i] = MyRules.doesName(ar, MyRules.DOES[i]); if (MyRules.DOES[i].equals(one.does)) cu = i; }
                pick(wl, nm, cu, i -> mutate(o -> o.does = MyRules.DOES[i]));
            });
            barRow(R.drawable.ic_clock, ar ? "الوقت" : "Time", Dates.hm(this, one.quarter * Routines.STEP / 60.0), ar ? "يمين وشمال بربع ساعة" : "Left and right by a quarter of an hour", one.quarter, 0, 24 * 60 / Routines.STEP - 1, 1, v -> mutate(o -> o.quarter = v));
            final String dl = ar ? "الأيام" : "Days";
            row(R.drawable.ic_h_layout, dl, MyRules.daysName(ar, one.days), "", true, false, () -> {
                String[] nm = new String[MyRules.DAY_SETS.length];
                int cu = 0;
                for (int i = 0; i < nm.length; i++) { nm[i] = MyRules.daysName(ar, MyRules.DAY_SETS[i]); if (MyRules.DAY_SETS[i] == one.days) cu = i; }
                pick(dl, nm, cu, i -> mutate(o -> o.days = MyRules.DAY_SETS[i]));
            });
            row(R.drawable.ic_bin, ar ? "حذف القاعدة" : "Delete the rule", "", "", false, false, () -> {
                java.util.List<MyRules.One> l = MyRules.all(this);
                if (ruleAt < l.size()) l.remove(ruleAt);
                MyRules.save(this, l);
                page = MYRULES;
                render(null);
            });
        } else if (page.equals(ROUTINES)) {
            title.setText(ar ? "الروتين اليومي" : "Daily routines");
            final String[] names = ar ? new String[] {"أذكار الصباح", "أذكار المساء", "تشغيل القرآن", "النوم الهادئ", "ساعة بدون إزعاج"}
                    : new String[] {"Morning adhkar", "Evening adhkar", "Play the Quran", "Calm sleep", "An hour of quiet"};
            boolean can = Settings.canDrawOverlays(this);
            for (int i = 0; i < names.length; i++) {
                final String kind = Routines.KINDS[i], name = names[i];
                int now = Routines.at(this, kind);
                String shown = now < 0 ? (ar ? "متوقف" : "Off") : Dates.hm(this, now * Routines.STEP / 60.0);
                String about = !can && i < 4 ? (ar ? "محتاج إذن «الظهور فوق التطبيقات» من صفحة الصلاحيات" : "Needs Display over apps, on the Permissions page")
                        : (ar ? "يمين وشمال بربع ساعة. ما يشتغلش والشاشة مطفية" : "Left and right by a quarter of an hour. Nothing runs with the screen off");
                barRow(R.drawable.ic_clock, name, shown, about, now, -1, 24 * 60 / Routines.STEP - 1, 1, v -> Routines.set(this, kind, v));
                if (i == 0 || name.equals(focusLabel)) first = list.getChildAt(i);
            }
        } else if (page.equals(PANEL)) {
            title.setText(ar ? "ترتيب مركز التحكم" : "Arrange the control centre");
            for (final int i : PanelLayout.order(this)) {
                final String name = PanelLayout.ROWS[i][ar ? 0 : 1];
                View r = row(R.drawable.ic_h_layout, name, PanelLayout.hidden(this, i) ? (ar ? "مخفي" : "Hidden") : (ar ? "ظاهر" : "Shown"),
                        i == PanelLayout.COG ? (ar ? "يمين وشمال لتحريكه. ما يتخفيش علشان الإعدادات تفضل متاحة" : "Left and right move it. It cannot be hidden, so settings stay reachable")
                                : (ar ? "OK للإظهار أو الإخفاء، يمين لتحت وشمال لفوق" : "OK shows or hides it, left and right move it"), false, false, () -> {
                    if (i != PanelLayout.COG) { PanelLayout.toggle(this, i); render(name); }
                });
                r.setOnKeyListener((x, code, e) -> {
                    if (code != android.view.KeyEvent.KEYCODE_DPAD_LEFT && code != android.view.KeyEvent.KEYCODE_DPAD_RIGHT) return false;
                    if (e.getAction() == android.view.KeyEvent.ACTION_DOWN) { PanelLayout.move(this, i, code == android.view.KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1); render(name); }
                    return true;
                });
                if (first == null || name.equals(focusLabel)) first = r;
            }
            // shortcuts to add-ons, under the rows; none until chosen
            for (final Addons.Addon a : Addons.ALL) {
                if (!Addons.SHORTCUTS.contains(a.id)) continue;
                final String name = (ar ? "اختصار: " : "Shortcut: ") + a.name(this);
                View r = row(a.icon, name, Addons.shortcut(this, a) ? (ar ? "ظاهر" : "Shown") : (ar ? "مخفي" : "Hidden"), ar ? "زر صغير في مركز التحكم، اتنين بالكتير" : "A small button in the control centre, two at most", false, false, () -> {
                    if (!Addons.shortcut(this, a, !Addons.shortcut(this, a))) android.widget.Toast.makeText(this, ar ? "اختصارين بالكتير" : "Two shortcuts at most", android.widget.Toast.LENGTH_SHORT).show();
                    render(name);
                });
                if (name.equals(focusLabel)) first = r;
            }
            row(R.drawable.ic_h_gear2, ar ? "رجّع الترتيب الأصلي" : "Restore the original", "", ar ? "كل الصفوف ظاهرة وبترتيبها الأول" : "Every row shown, in its first order", false, false, () -> { PanelLayout.restore(this); render(null); });
        } else if (page.equals(MSGS)) {
            title.setText(ar ? "رسائل البيت" : "House messages");
            final String on = ar ? "استقبال الرسائل" : "Receive messages";
            first = row(R.drawable.ic_bell, on, "", ar ? "رسالة قصيرة من موبايل مسموح له، تظهر وتختفي لوحدها" : "A short line from an allowed phone; it shows and goes by itself", false, Messages.on(this), () -> { Prefs.put(this, "messages", Messages.on(this) ? "0" : "1"); render(on); });
            for (final String t : Messages.senders(this)) {
                final String who = Messages.name(this, t);
                row(R.drawable.ic_h_person2, who, "", ar ? "اضغط علشان تسمح أو تمنع. الموبايل بيظهر هنا بعد أول رسالة" : "Press to allow or stop. A phone appears here after its first message", false, Messages.allowed(this, t), () -> { Messages.allow(this, t, !Messages.allowed(this, t)); render(who); });
            }
            java.text.DateFormat when = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT);
            for (final Messages.Line m : Messages.scheduled(this)) {
                final String lbl = (ar ? "مجدولة: " : "Scheduled: ") + m.name + " · " + L.digits(this, when.format(new java.util.Date(m.at)));
                row(R.drawable.ic_clock, lbl, "", m.text + (ar ? "  (اضغط علشان تلغيها)" : "  (press to cancel)"), true, false, () ->
                        pick(lbl, new String[] {ar ? "إلغاء الرسالة" : "Cancel the message"}, -1, i -> Messages.cancel(this, m.id)));
            }
            java.text.DateFormat day = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT);
            for (String[] h : Messages.history(this)) {
                String st = h[2].equals("shown") ? (ar ? "ظهرت" : "Shown") : h[2].equals("held") ? (ar ? "اتأجلت للصلاة أو النوم" : "Held for prayer or sleep") : h[2].equals("expired") ? (ar ? "انتهت صلاحيتها" : "Expired")
                        : h[2].equals("cancelled") ? (ar ? "اتلغت" : "Cancelled") : h[2].equals("stopped") ? (ar ? "المرسل اتوقف قبل ما توصل" : "Sender stopped before it arrived") : (ar ? "ما ظهرتش" : "Not shown");
                row(R.drawable.ic_bell, h[0] + " · " + L.digits(this, day.format(new java.util.Date(Long.parseLong(h[3])))), st, h[1], false, false, () -> { });
            }
        } else if (page.equals(KHATMA)) {
            title.setText(ar ? "ختمة البيت" : "Household khatma");
            first = khatma(focusLabel);
        } else if (page.equals(PERMIT)) {
            title.setText(ar ? "الصلاحيات" : "Permissions");
            permits();
        } else if (page.equals(QURAN)) {
            title.setText(ar ? "التلاوة" : "Recitation");
            final String[] names = Reciters.surahNames(this);
            int cur = Math.max(1, Math.min(114, Integer.parseInt(Prefs.get(this, "surah", "1"))));
            final boolean has = !Prefs.get(this, "reciter_server", "").isEmpty();
            final boolean now = QuranPlayer.playing != 0;
            final boolean library = Addons.quranLibrary(this);
            if (library) {
                first = row(R.drawable.ic_book, ar ? "مكتبة القرآن" : "Quran library", "", ar ? "كل القراء: استمع أونلاين أو نزّل على التلفزيون" : "Every reciter: listen online or download", true, false, () -> startActivity(new Intent(this, QuranLibActivity.class)));
            } else {
            first = row(R.drawable.ic_h_person2, ar ? "القارئ" : "Reciter", Prefs.get(this, "reciter_name", ""), ar ? "اختر القارئ" : "Choose the reciter", true, false, () -> go(RECITER));
            row(R.drawable.ic_book, ar ? "السورة" : "Surah", names.length > 0 ? names[cur - 1] : "", ar ? "اختر السورة لتبدأ التلاوة" : "Pick a surah to start", true, false, () -> go(SURAH));
            }
            row(R.drawable.ic_h_globe2, ar ? "إذاعات القرآن" : "Quran Radio", "", ar ? "بث مباشر من الإنترنت: إذاعات رسمية وقرّاء" : "Live from the internet: official stations and reciters", true, false, () -> { radioDirect = false; go(RADIO); });
            if (!library) {
            final String playLabel = now ? (ar ? "إيقاف" : "Stop") : (ar ? "تشغيل" : "Play");
            row(R.drawable.ic_h_photos, playLabel, now ? (QuranPlayer.playing > 0 && QuranPlayer.playing <= names.length ? names[QuranPlayer.playing - 1] : QuranPlayer.station) : "", ar ? "تُكمل السورة التالية تلقائياً حتى تُوقفها" : "Continues with the next surah until you stop it", false, false, () -> {
                if (now) QuranPlayer.stop(this);
                else if (has) QuranPlayer.start(this, cur);
                else { android.widget.Toast.makeText(this, ar ? "اختر قارئاً أولاً" : "Choose a reciter first", android.widget.Toast.LENGTH_SHORT).show(); return; }
                list.postDelayed(() -> render(null), 600);
            });
            }
        } else if (page.equals(WEATHER)) {
            title.setText(ar ? "الطقس" : "Weather");
            final String on = ar ? "مفعّلة" : "On", off = ar ? "متوقفة" : "Off";
            final String pl = ar ? "أيقونات الطقس" : "Weather pictures";
            first = row(R.drawable.ic_sun, pl, Weather.pictures(this) ? on : off, ar ? "أيقونة ملوّنة ودرجة الحرارة بخط كبير أعلى الشاشة. متوقفة: سطر نصي بسيط" : "A coloured picture and a large temperature at the top. Off: a plain line of text", false, false, () -> {
                Prefs.put(this, "wx_icons", Weather.pictures(this) ? "0" : "1");
                Prefs.bump(this);
                render(pl);
            });
            final String ml = ar ? "حركة الأيقونات" : "Moving pictures";
            if (Weather.pictures(this)) row(R.drawable.ic_h_photos, ml, Weather.motion(this) ? on : off, ar ? "دوران أشعة الشمس وحركة السحب وسقوط المطر" : "The sun's rays turn, clouds drift and rain falls", false, false, () -> {
                Prefs.put(this, "wx_motion", Weather.motion(this) ? "0" : "1");
                Prefs.bump(this);
                render(ml);
            });
        } else if (page.equals(UPDATES)) {
            title.setText(ar ? "التحديثات" : "Updates");
            final String ck = Installer.BUILT_IN ? (ar ? "تحديث الآن" : "Update now") : ar ? "ابحث عن تحديث" : "Check for an update";
            first = row(R.drawable.ic_refresh, ck, updateText == null ? "" : updateText, Installer.where(ar), false, false, () -> {
                if (updating) return;
                updating = true;
                Updater.run(this, ar, (state, text) -> {
                    updateText = text;
                    if (!state.equals("checking") && !state.equals("loading")) updating = false;
                    if (!page.equals(UPDATES)) return;
                    boolean moving = state.equals("loading") || state.equals("installing");
                    if (moving && updateRow != null && updateRow.findViewWithTag("value") != null) showProgress(text, state.equals("installing") ? 1f : Math.max(0, Updater.percent) / 100f);
                    else render(ck);
                });
            });
            updateRow = first;
            if (updating && Updater.percent >= 0) showProgress(updateText, Updater.percent / 100f);
            row(R.drawable.ic_h_info2, ar ? "الإصدار الحالي" : "Current version", BuildConfig.VERSION_NAME, ar ? "النسخة المثبّتة على هذا الجهاز" : "The version on this device", false, false, () -> { });
            row(R.drawable.ic_download, ar ? "كل الإصدارات" : "All releases", "GitHub", ar ? "صفحة الإصدارات وما الجديد في كل منها" : "The releases page and what changed in each", true, false, () -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/Diagoo1/Sidra-TV/releases"))); }
                catch (RuntimeException e) { android.widget.Toast.makeText(this, ar ? "لا يوجد تطبيق لفتحه" : "No app to open it", android.widget.Toast.LENGTH_LONG).show(); }
            });
            row(R.drawable.ic_h_info2, ar ? "عندك نسخة قديمة؟" : "Have an older version?", "", ar ? "كيف تنتقل منها إلى الجديدة" : "How to move from it to the new one", true, false, () -> startActivity(new Intent(this, CompanionActivity.class).putExtra("old", true)));
        } else if (page.equals(PICK)) {
            title.setText(pickTitle);
            for (int i = 0; i < pickNames.length; i++) {
                final int k = i;
                View c = row(R.drawable.ic_check, pickNames[i], "", "", false, i == pickCur, () -> { pickDo.accept(k); page = pickBack; render(pickLabel); });
                if (first == null || i == pickCur) first = c;
            }
        } else if (page.equals(DHIKR)) {
            title.setText(ar ? "أذكار منبّهة" : "Dhikr Reminders");
            final String on = ar ? "مفعّل" : "On", off = ar ? "متوقف" : "Off";
            final String t1 = ar ? "تفعيل" : "Enable";
            first = row(R.drawable.ic_moon, t1, DhikrAlarm.enabled(this) ? on : off, ar ? "متوقف = لا شيء يعمل ولا استهلاك. مفعّل = إشعار خفيف كل فترة فوق أي تطبيق" : "Off = nothing runs. On = a light notch every so often, over any app", false, false, () -> {
                Prefs.put(this, "dhikr_on", DhikrAlarm.enabled(this) ? "0" : "1");
                DhikrAlarm.schedule(this);
                if (DhikrAlarm.enabled(this) && !Settings.canDrawOverlays(this)) {
                    try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName()))); } catch (RuntimeException ignored) { }
                }
                render(t1);
            });
            if (DhikrAlarm.enabled(this) && !Settings.canDrawOverlays(this)) {
                row(R.drawable.ic_h_gear2, ar ? "السماح بالظهور فوق التطبيقات" : "Allow display over apps", off, ar ? "مطلوب كي يظهر الإشعار فوق أي تطبيق" : "Needed so the notch can show over any app", false, false, () -> {
                    try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName()))); } catch (RuntimeException ignored) { }
                });
            }
            row(R.drawable.ic_h_photos, ar ? "معاينة" : "Preview", "", ar ? "اعرض إشعار الذكر الآن" : "Show a dhikr notice now", false, false, () -> {
                if (!mayPreview()) return;
                try { startForegroundService(new Intent(this, DhikrBanner.class).putExtra("preview", true)); } catch (RuntimeException ignored) { }
            });
            final String t2 = ar ? "كل كم" : "Every";
            row(R.drawable.ic_clock, t2, ar ? L.digits(this, DhikrAlarm.every(this) >= 60 ? (DhikrAlarm.every(this) / 60) + " ساعة" : DhikrAlarm.every(this) + " دقيقة") : (DhikrAlarm.every(this) >= 60 ? (DhikrAlarm.every(this) / 60) + " h" : DhikrAlarm.every(this) + " min"), ar ? "الفاصل بين الإشعارات" : "The gap between reminders", true, false, () -> {
                final int[] ev = DhikrAlarm.EVERY;
                String[] nm = new String[ev.length];
                int cu = 0;
                for (int i = 0; i < ev.length; i++) { nm[i] = ar ? L.digits(this, ev[i] >= 60 ? (ev[i] / 60) + " ساعة" : ev[i] + " دقيقة") : (ev[i] >= 60 ? (ev[i] / 60) + " h" : ev[i] + " min"); if (ev[i] == DhikrAlarm.every(this)) cu = i; }
                pick(t2, nm, cu, i -> { Prefs.put(this, "dhikr_every", String.valueOf(ev[i])); DhikrAlarm.schedule(this); });
            });
            final String t3 = ar ? "مدة الظهور" : "Shown for";
            row(R.drawable.ic_clock, t3, L.digits(this, DhikrAlarm.seconds(this) + (ar ? " ثوانٍ" : " s")), ar ? "كم ثانية يبقى الإشعار قبل أن يصعد" : "How long the notch stays before it goes back up", true, false, () -> {
                final int[] sc = DhikrAlarm.SECS;
                String[] nm = new String[sc.length];
                int cu = 0;
                for (int i = 0; i < sc.length; i++) { nm[i] = L.digits(this, sc[i] + (ar ? " ثوانٍ" : " s")); if (sc[i] == DhikrAlarm.seconds(this)) cu = i; }
                pick(t3, nm, cu, i -> Prefs.put(this, "dhikr_secs", String.valueOf(sc[i])));
            });
            final String t4 = ar ? "الصوت" : "Sound";
            row(R.drawable.ic_bell, t4, DhikrAlarm.sound(this) ? on : off, ar ? "مقطع قصير مع الإشعار (صلاة على النبي أو تسبيح)" : "A short clip with the notch (blessings or tasbeeh)", false, false, () -> {
                Prefs.put(this, "dhikr_sound", DhikrAlarm.sound(this) ? "0" : "1");
                render(t4);
            });
            final String t5 = ar ? "الصلاة على النبي" : "Blessings on the Prophet";
            row(R.drawable.ic_moon, t5, DhikrAlarm.salatOn(this) ? on : off, ar ? "اللهم صلِّ وسلِّم على نبينا محمد" : "Salawat among the reminders", false, false, () -> {
                Prefs.put(this, "dhikr_salat", DhikrAlarm.salatOn(this) ? "0" : "1");
                render(t5);
            });
            final String t6 = ar ? "التسبيح والتهليل والتكبير" : "Tasbeeh, tahlil, takbeer";
            row(R.drawable.ic_moon, t6, DhikrAlarm.tasbeehOn(this) ? on : off, ar ? "سبحان الله، الحمد لله، لا إله إلا الله، الله أكبر، اذكر الله" : "Subhan Allah, Alhamdulillah, La ilaha illa Allah, Allahu Akbar", false, false, () -> {
                Prefs.put(this, "dhikr_tasbeeh", DhikrAlarm.tasbeehOn(this) ? "0" : "1");
                render(t6);
            });
            final String t7 = ar ? "عند تشغيل ميديا" : "While media plays";
            final int dm = Media.index(Prefs.get(this, "dhikr_media", "silent"));
            row(R.drawable.ic_image, t7, Media.names(ar)[dm], ar ? "لو فيديو أو صوت شغال، زي يوتيوب. بعض التطبيقات مش بتقف لما يتطلب منها" : "When a video or audio is playing. Not every app pauses when asked", true, false,
                    () -> pick(t7, Media.names(ar), dm, i -> Prefs.put(this, "dhikr_media", Media.KEYS[i])));
        } else if (page.equals(PHONE)) {
            title.setText(ar ? "التحكم من الهاتف" : "Phone Remote");
            final String tl = ar ? "تفعيل" : "Enable";
            first = row(R.drawable.ic_phone, tl, PhoneService.running ? (ar ? "مفعّل" : "On") : (ar ? "متوقف" : "Off"), ar ? "يشغّل خادماً صغيراً على شبكة البيت ما دام مفعّلاً. وهو متوقف تماماً ولا يستهلك شيئاً إذا أُوقف" : "Runs a small server on the home network while on. When off it is fully stopped and costs nothing", false, false, () -> {
                if (PhoneService.running) { Prefs.put(this, "phone", "0"); PhoneService.stop(this); } else { Prefs.put(this, "phone", "1"); PhoneService.start(this); }
                list.postDelayed(() -> render(tl), 600);
            });
            final String axl = ar ? "الأسهم في كل التطبيقات" : "Arrows in every app";
            row(R.drawable.ic_access, axl, RemoteAccess.live != null ? (ar ? "مفعّل" : "On") : (ar ? "متوقف" : "Off"), ar ? "يفتح إعدادات الإتاحة لتشغيل «سِدرة». يسمح للهاتف بتحريك التحديد والضغط والرجوع داخل أي تطبيق. لا يقرأ شيئاً" : "Opens accessibility settings to switch Sidra on, so the phone can move, press and go back inside any app. It reads nothing", false, false, () -> {
                RemoteAccess.openSettings(this);
            });
            if (PhoneService.running) {
                row(R.drawable.ic_globe, ar ? "العنوان" : "Address", PhoneService.address().replace("http://", ""), ar ? "افتح هذا العنوان في متصفح الهاتف (نفس شبكة الواي فاي)" : "Open this address in the phone's browser (same Wi-Fi)", false, false, () -> { });
                final String layoutLabel=ar?"تخصيص سِدرة من الهاتف":"Customize Sidra from phone";
                row(R.drawable.ic_lock,layoutLabel,PhoneService.layoutOpen(this)?(ar?"مفتوح":"Open"):(ar?"مقفول":"Locked"),
                    ar?"تعديل الكروت والتطبيقات والمشاهد وصوت شاشة التوقف من الهواتف المقترنة لمدة ١٠ دقائق":"Allow paired phones to edit cards, apps, scenes and screensaver sound for 10 minutes",false,false,()->{
                        if(android.os.SystemClock.elapsedRealtime()-PhoneService.phoneKeyAt<1500){say(ar?"استخدم ريموت التلفزيون":"Use the TV remote");return;}
                        if(PhoneService.layoutOpen(this)){PhoneService.layoutAccess(this,false);render(layoutLabel);return;}
                        Guard.ask(this,()->{PhoneService.layoutAccess(this,true);render(layoutLabel);});
                    });
                final String al = ar ? "نسخ الإعدادات من الموبايل" : "Settings copies from the phone";
                final int open = PhoneService.adminLeft();
                row(R.drawable.ic_lock, al, open > 0 ? L.digits(this, ar ? "مسموح " + open + " د" : "Open " + open + " min") : (ar ? "مقفول" : "Locked"),
                        ar ? "تنزيل نسخة الإعدادات أو إرسالها من الموبايل. يفتح عشر دقايق، وبريموت التلفزيون فقط" : "Downloading or sending a settings copy from a phone. Opens for ten minutes, from the TV's remote only", false, false, () -> {
                    if (android.os.SystemClock.elapsedRealtime() - PhoneService.phoneKeyAt < 1500) { say(ar ? "استخدم ريموت التلفزيون لفتحها" : "Use the TV's own remote to open this"); return; }
                    if (PhoneService.adminLeft() > 0) { PhoneService.admin(false); render(al); return; }
                    Guard.ask(this, () -> { PhoneService.admin(true); render(al); });
                });
                row(R.drawable.ic_lock, ar ? "رمز الاقتران" : "Pairing code", L.digits(this, PhoneService.code), ar ? "اكتبه مرة واحدة في الهاتف" : "Type it once on the phone", false, false, () -> { });
            }
            row(R.drawable.ic_download, ar ? "تطبيق الموبايل" : "The phone app", "", ar ? "رمز تصوّره بالموبايل لتنزيل التطبيق" : "A code to scan with the phone to get the app", true, false, () -> startActivity(new Intent(this, CompanionActivity.class)));
            row(R.drawable.ic_book, ar ? "جسر سِدرة" : "Sidra bridge", "", ar ? "رمز تصوّره بالموبايل تكمّل عليه الأذكار" : "A code for the phone's camera: carry the adhkar on there", true, false, () -> startActivity(new android.content.Intent(this, BridgeActivity.class).putExtra("what", "adhkar")));
            row(R.drawable.ic_globe, ar ? "واي فاي الضيوف" : "Guest Wi-Fi", Prefs.get(this, "guest_wifi_name", ""), ar ? "رمز على الشاشة يتصل بيه موبايل الضيف بشبكة الضيوف" : "A code on screen that joins a guest's phone to the guest network", true, false, () -> startActivity(new android.content.Intent(this, GuestWifiActivity.class)));
            row(R.drawable.ic_bell, ar ? "رسائل البيت" : "House messages", "", ar ? "رسائل قصيرة من موبايلات البيت المسموح لها" : "Short messages from the phones you allow", true, false, () -> go(MSGS));
            final String sl = ar ? "استقبال روابط من الموبايل" : "Links from a phone";
            row(R.drawable.ic_phone, sl, Send.on(this) ? (ar ? "مفعّل" : "On") : (ar ? "متوقف" : "Off"), ar ? "من صفحة الموبايل تبعت رابط أو كلمة بحث (تتفتح في YouTube). التلفزيون بيسأل دايماً قبل الفتح" : "Send a link or words (searched on YouTube) from the phone page. The TV always asks before opening", false, false, () -> {
                Prefs.put(this, "send", Send.on(this) ? "0" : "1");
                render(sl);
            });
            if (PhoneService.anyPaired(this)) {
                final String off = ar ? "فصل كل الموبايلات" : "Unpair all phones";
                final boolean armed = sure.equals(off);
                row(R.drawable.ic_bin, off, armed ? (ar ? "اضغط ثانية للتأكيد" : "Press again") : "", ar ? "كل موبايل اتربط قبل كده لازم يكتب الرمز من جديد" : "Every phone paired before must type the code again", false, armed, () -> {
                    if (!armed) { sure = off; render(off); return; }
                    sure = "";
                    PhoneService.forget(this);
                    render(tl);
                });
            }
        } else if (page.equals(SAVER)) {
            title.setText(ar ? "شاشة التوقف" : "Screen Saver");
            first = row(R.drawable.ic_h_photos, ar ? "معاينة" : "Preview", "", ar ? "شاهد شاشة التوقف الآن بصوتها" : "See the screen saver now, with its sound", false, false, () -> startActivity(new Intent(this, SaverPreview.class)));
            final String tvs = ar ? "شاشة توقف التلفزيون" : "The TV's screen saver";
            final boolean official = SystemSaver.full(this), may = AdDns.allowed(this);
            if (SaverSettings.afterMins(this) > 0) row(R.drawable.ic_h_gear2, tvs, official ? (ar ? "سِدرة" : "Sidra") : (ar ? "اضغط للتفعيل" : "Press to switch on"),
                    official ? (ar ? "تظهر في كل التطبيقات إذا تُرك التلفزيون. ولا تظهر أثناء تشغيل فيديو" : "Comes in every app once the TV is left. Never while a video plays")
                            : may ? (ar ? "الطريقة الأفضل: تعمل في كل التطبيقات، ولا تحتاج إلى تسهيلات الوصول" : "The best way: works in every app and needs no Accessibility")
                            : (ar ? "أكمل «إعداد تلفزيوني» مرة واحدة لتظهر في كل التطبيقات" : "Complete TV setup once and it comes in every app"), true, false, () -> {
                if (!may) {
                    Toast.makeText(this, ar ? "شغّل «إعداد تلفزيوني» حتى النهاية، ثم ارجع إلى هنا" : "Run TV setup to the end, then come back here", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(this, SetupActivity.class));
                    return;
                }
                if (!official) {   // never silent: a press that changes nothing says so
                    boolean done = SystemSaver.turnOn(this);
                    Toast.makeText(this, done ? (ar ? "تم. سِدرة هي شاشة توقف التلفزيون" : "Done. Sidra is the TV's screen saver")
                            : (ar ? "لم يقبل التلفزيون التغيير. أعد «إعداد تلفزيوني» ثم حاول ثانية" : "The TV did not accept the change. Run TV setup again, then retry"), Toast.LENGTH_LONG).show();
                    render(tvs);
                    return;
                }
                pick(tvs, ar ? new String[] {"سِدرة", "كما كانت قبل سِدرة"} : new String[] {"Sidra", "As it was before Sidra"}, 0, k -> { if (k == 1) SystemSaver.turnOff(this); });
            });
            row(R.drawable.ic_h_layout, ar ? "إظهار وإخفاء" : "Show or hide", "", ar ? "الساعة والكروت، في الرئيسية وفي شاشة التوقف" : "The clock and the cards, on the home and on the screen saver", true, false, () -> { hideBack = page; go("hide"); });
            final String face = ar ? "شكل الساعة" : "Clock style";
            final String[] faces = ar ? new String[] {"رقمية متحركة", "عقارب"} : new String[] {"Animated digital", "Analog"};
            final int f0 = Prefs.get(this, "saver_clock", "digital").equals("analog") ? 1 : 0;
            row(R.drawable.ic_clock, face, faces[f0], ar ? "الساعة اللي في نص شاشة التوقف" : "The clock in the middle of the screen saver", true, false,
                    () -> pick(face, faces, f0, i -> Prefs.put(this, "saver_clock", i == 1 ? "analog" : "digital")));
            if (f0 == 1) {
                barRow(R.drawable.ic_clock, ar ? "حجم ساعة العقارب" : "Dial size", ar ? "يمين وشمال. الكبيرة تقف الآية بجانبها" : "Left and right. A large one has the verse beside it",
                        Prefs.number(this, "saver_clock_size", 80, 50, 140), 50, 140, 10, v -> Prefs.put(this, "saver_clock_size", "" + v));
                final String pl = ar ? "ترتيب الساعة والآية" : "Clock and verse";
                final String[] keys = {"", "stack", "right", "left"};
                final String[] places = ar ? new String[] {"تلقائي", "الآية تحت الساعة", "الساعة يمين", "الساعة شمال"}
                        : new String[] {"Automatic", "Verse under the clock", "Clock on the right", "Clock on the left"};
                final int at = Math.max(0, java.util.Arrays.asList(keys).indexOf(Prefs.get(this, "saver_layout", "")));
                row(R.drawable.ic_h_layout, pl, places[at], ar ? "تلقائي: الساعة الكبيرة والآية جنب بعض، والصغيرة فوق الآية" : "Automatic: a large dial and the verse side by side, a small one above it", true, false,
                        () -> pick(pl, places, at, i -> Prefs.put(this, "saver_layout", keys[i])));
            }
            final String pa = ar ? "صفاء: يبدأ بعد" : "Pure View starts after";
            final int[] pv = {0, 1, 2, 3, 5};
            final int pureNow = Prefs.number(this, "pure_after", 0, 0, 10);
            row(R.drawable.ic_h_home, pa, SaverSettings.label(ar, pureNow), ar ? "تختفي الرئيسية بهدوء وتبقى الخلفية، وأول ضغطة ترجّعها من غير ما تفتح شيء" : "The home fades away and only the picture stays; the first press brings it back without opening anything", true, false, () -> {
                String[] nm = new String[pv.length];
                int cu = 0;
                for (int i = 0; i < pv.length; i++) { nm[i] = SaverSettings.label(ar, pv[i]); if (pv[i] == pureNow) cu = i; }
                pick(pa, nm, cu, i -> Prefs.put(this, "pure_after", String.valueOf(pv[i])));
            });
            if (pureNow > 0) {
                final String pk = ar ? "صفاء: الساعة" : "Pure View: the clock";
                final boolean keep = Prefs.get(this, "pure_keep", "1").equals("1");
                row(R.drawable.ic_clock, pk, keep ? (ar ? "تبقى ظاهرة" : "Stays") : (ar ? "تختفي" : "Hidden"), ar ? "الساعة والتاريخ يبقوا على الخلفية أو يختفوا معاها" : "Keep the time and date on the picture, or hide them too", true, false, () ->
                        pick(pk, new String[] {ar ? "تبقى ظاهرة" : "Stays", ar ? "تختفي" : "Hidden"}, keep ? 0 : 1, i -> Prefs.put(this, "pure_keep", i == 0 ? "1" : "0")));
            }
            final String af = ar ? "تبدأ بعد" : "Starts after";
            row(R.drawable.ic_h_gear2, af, SaverSettings.label(ar, SaverSettings.afterMins(this)), ar ? "تظهر وحدها إذا تُرك الريموت هذه المدة" : "Comes by itself once the remote is left for this long", true, false, () -> {
                final int[] aa = SaverSettings.AFTER;
                String[] nm = new String[aa.length];
                int cu = 0;
                for (int i = 0; i < aa.length; i++) { nm[i] = SaverSettings.label(ar, aa[i]); if (aa[i] == SaverSettings.afterMins(this)) cu = i; }
                pick(af, nm, cu, i -> { Prefs.put(this, "saver_after", String.valueOf(aa[i])); SystemSaver.timeChanged(this); });
            });
            if (SaverSettings.afterMins(this) > 0 && !official && (!may || RemoteAccess.live != null)) {
                final String ov = ar ? "وأنت داخل تطبيق" : "Inside other apps";
                final boolean on = AppSaver.wanted(this), ready = RemoteAccess.live != null;
                row(R.drawable.ic_h_layout, ov, !on ? (ar ? "لا تظهر" : "Off") : ready ? (ar ? "تظهر إذا تُرك" : "When left idle") : (ar ? "اضغط للتفعيل" : "Press to switch on"),
                        !on ? (ar ? "تظهر على الشاشة الرئيسية فقط" : "Only on the home screen")
                                : ready ? (ar ? "تظهر إذا توقف الفيديو وتُرك الريموت. ولا تظهر أثناء التشغيل" : "Comes once the video has stopped and the remote is left. Never while playing")
                                : (ar ? "تحتاج تفعيل «سِدرة» في تسهيلات الوصول مرة واحدة. لا تسجّل ما تضغطه" : "Needs Sidra switched on once under Accessibility. It records no presses"), true, false, () -> {
                    if (on && !ready) {
                        if (RemoteAccess.switchOn(this)) list.postDelayed(() -> render(ov), 2500);
                        else RemoteAccess.openSettings(this);
                        return;
                    }
                    pick(ov, ar ? new String[] {"تظهر إذا تُرك", "لا تظهر"} : new String[] {"When left idle", "Off"}, on ? 0 : 1, i -> Prefs.put(this, "saver_apps", i == 0 ? "1" : "0"));
                });
            }
            final String rn = ar ? "تعمل لمدة" : "Runs for";
            row(R.drawable.ic_h_gear2, rn, SaverSettings.runLabel(ar, SaverSettings.runMins(this)), official ? PrayerAlarm.enabled(this) ? (ar ? "بعدها تسودّ الشاشة ويبقى التلفزيون جاهزًا للأذان" : "Then the screen goes dark, and the TV stays ready for the adhan") : (ar ? "بعدها ينام التلفزيون. «دائم» تبقى ظاهرة" : "Then the TV goes to sleep. Always keeps it showing")
                    : ar ? "بعدها تنتهي وتُترك الشاشة للنوم العادي. «دائم» تبقى ما دامت شاشة التوقف ظاهرة" : "Then it ends and the TV is left to sleep as usual. Always keeps it on for as long as it shows", true, false, () -> {
                final int[] rr = SaverSettings.RUN;
                String[] nm = new String[rr.length];
                int cu = 0;
                for (int i = 0; i < rr.length; i++) { nm[i] = SaverSettings.runLabel(ar, rr[i]); if (rr[i] == SaverSettings.runMins(this)) cu = i; }
                pick(rn, nm, cu, i -> { Prefs.put(this, "saver_run", String.valueOf(rr[i])); SystemSaver.timeChanged(this); });
            });
            final String zl = ar ? "حركة الصور" : "Photo movement";
            final boolean moving = !"off".equals(Prefs.get(this, "saver_zoom", "on"));
            row(R.drawable.ic_h_photos, zl, moving ? (ar ? "تقريب بطيء" : "Slow zoom") : (ar ? "ثابتة" : "Still"), ar ? "الصورة تقترب ببطء شديد ثم تعود" : "The photo comes closer very slowly, then goes back", true, false, () ->
                pick(zl, new String[] {ar ? "تقريب بطيء" : "Slow zoom", ar ? "ثابتة" : "Still"}, moving ? 0 : 1, i -> Prefs.put(this, "saver_zoom", i == 0 ? "on" : "off")));
            row(R.drawable.ic_bell, ar ? "الصوت" : "Sound", SaverSound.modeName(this, SaverSound.mode(this)), ar ? "يتغيّر من قسم «الأصوات»" : "Changed under Sounds", true, false,
                    () -> { section = SOUNDS; opened = ar ? "صوت شاشة التوقف" : "Screen saver sound"; page = SECTION; render(opened); });
        } else if (page.equals(SAVERREC)) {
            title.setText(ar ? "القارئ" : "Reciter");
            String cur = Prefs.get(this, "saver_reciter", "");
            for (final Reciters.Reciter r : Reciters.load(this)) {
                boolean sel = cur.equals(QuranLib.PREFIX + r.id);
                View c = row(R.drawable.ic_h_person2, r.name, "", ar ? "اضغط لاختيار هذا القارئ" : "Select this reciter", false, sel, () -> {
                    Prefs.put(this, "saver_reciter", QuranLib.PREFIX + r.id);
                    toSection();
                });
                if (first == null || sel) first = c;
            }
        } else if (page.equals(SAVERST)) {
            title.setText(ar ? "المحطة" : "Station");
            String cur = Prefs.get(this, "saver_station", "");
            for (final Reciters.Station st : Reciters.stations(this)) {
                View c = row(R.drawable.ic_h_globe2, st.name, "", ar ? "اضغط لاختيار هذه الإذاعة" : "Select this station", false, st.name.equals(cur), () -> { Prefs.put(this, "saver_station", st.name); toSection(); });
                if (first == null || st.name.equals(cur)) first = c;
            }
        } else if (page.equals(MODES)) {
            title.setText(ar ? "الأوضاع الخاصة" : "Special Modes");
            final String[] names = ar ? new String[] {"تلقائي", "مفعّل دائماً", "متوقف"} : new String[] {"Automatic", "Always on", "Off"};
            final String fl = ar ? "وضع الجمعة" : "Friday mode", rl = ar ? "وضع رمضان" : "Ramadan mode", sl = ar ? "تنبيه السحور" : "Suhoor reminder";
            first = row(R.drawable.ic_h_home, fl, names[java.util.Arrays.asList(Modes.AUTO, Modes.ON, Modes.OFF).indexOf(Modes.state(this, "friday"))], ar ? "تحية الجمعة، «الجمعة» بدل الظهر، آيات من سورة الكهف، والصلاة على النبي. تلقائي = يوم الجمعة فقط" : "Friday greeting, Jumu'ah in place of Dhuhr, Al-Kahf verses and salawat. Automatic = on Fridays only", true, false, () -> {
                final java.util.List<String> st = java.util.Arrays.asList(Modes.AUTO, Modes.ON, Modes.OFF);
                pick(fl, names, st.indexOf(Modes.state(this, "friday")), i -> { Prefs.put(this, "mode_friday", st.get(i)); Prefs.bump(this); PrayerAlarm.schedule(this); });
            });
            row(R.drawable.ic_moon, rl, names[java.util.Arrays.asList(Modes.AUTO, Modes.ON, Modes.OFF).indexOf(Modes.state(this, "ramadan"))], ar ? "عدّاد الإفطار والإمساك، تحية رمضان، أدعية الإفطار وليلة القدر. تلقائي = في شهر رمضان فقط" : "Iftar and imsak countdown, Ramadan greeting, iftar and Laylat al-Qadr duas. Automatic = in the month of Ramadan only", true, false, () -> {
                final java.util.List<String> st = java.util.Arrays.asList(Modes.AUTO, Modes.ON, Modes.OFF);
                pick(rl, names, st.indexOf(Modes.state(this, "ramadan")), i -> { Prefs.put(this, "mode_ramadan", st.get(i)); Prefs.bump(this); PrayerAlarm.schedule(this); });
            });
            season("eid", R.drawable.ic_h_home, ar ? "وضع العيد" : "Eid mode", ar ? "تحية العيد والتكبير. تلقائي = أيام عيد الفطر، وعيد الأضحى وأيام التشريق" : "Eid greeting and takbeer. Automatic = the days of Eid al-Fitr, and Eid al-Adha with tashreeq", names);
            season("hajj", R.drawable.ic_moon, ar ? "وضع ذي الحجة" : "Dhul Hijjah mode", ar ? "تحية العشر، التكبير، ودعاء يوم عرفة. تلقائي = من ١ إلى ٩ ذي الحجة" : "Greeting of the ten days, takbeer and the Arafah dua. Automatic = 1 to 9 Dhul Hijjah", names);
            row(R.drawable.ic_bell, sl, Modes.suhoorAlert(this) ? (ar ? "مفعّل" : "On") : (ar ? "متوقف" : "Off"), ar ? "إشعار قبل الفجر بنصف ساعة في رمضان. يتبع تنبيه الصلاة والفجر" : "A banner 30 minutes before Fajr in Ramadan. Follows the prayer reminder and Fajr", false, false, () -> {
                Prefs.put(this, "suhoor_alert", Modes.suhoorAlert(this) ? "0" : "1");
                PrayerAlarm.schedule(this);
                render(sl);
            });
            row(R.drawable.ic_h_photos, ar ? "معاينة تنبيه السحور" : "Preview the suhoor reminder", "", ar ? "اعرض الإشعار الآن" : "Show the notice now", false, false, () -> previewPrayer(5, PrayerAlarm.ADHAN));
        } else if (page.equals(PARENT)) {
            title.setText(ar ? "الرقابة الأبوية" : "Parental Control");
            if (!Guard.hasPin(this)) {
                first = row(R.drawable.ic_lock, ar ? "تعيين رمز" : "Set a PIN", "", ar ? "رمز من ٤ أرقام. بعده تقفل التطبيقات والإعدادات" : "A 4-digit PIN. Then you can lock apps and the settings", false, false, () -> Guard.create(this, pin -> { Guard.setPin(this, pin); proven = true; render(null); }));
            } else {
                first = row(R.drawable.ic_shapes, ar ? "التطبيقات المقفلة" : "Locked apps", L.digits(this, String.valueOf(Guard.locked(this).size())), ar ? "اختر التطبيقات التي تطلب الرمز قبل فتحها" : "Choose the apps that ask for the PIN", true, false, () -> go(LOCKED));
                final String so = ar ? "إعدادات سِدرة" : "Sidra's settings";
                row(R.drawable.ic_h_gear2, so, Guard.settingsOpen(this, 0) ? (ar ? "مفتوحة" : "Free") : (ar ? "برمز" : "PIN"), ar ? "اجعلها مفتوحة ليُطلب الرمز للتطبيقات المقفلة وحدها. تبقى الرقابة والنسخ الاحتياطي والتنظيف وصلاحيات الملفات برمز" : "Free: only the locked apps ask for the PIN. Parental control, backup, cleanup and profile limits still ask", false, false, () -> { Guard.setSettingsOpen(this, 0, !Guard.settingsOpen(this, 0)); render(so); });
                row(R.drawable.ic_h_person2, ar ? "صلاحيات المستخدمين" : "What each profile may do", L.digits(this, String.valueOf(Prefs.profiles(this).size() - 1)), ar ? "لكل ملف: ما يفتحه، وما يُطلب له الرمز، وما لا يظهر له" : "For each profile: what it may open, what asks for the PIN and what it never sees", true, false, () -> go(PERMS));
                row(R.drawable.ic_lock, ar ? "تغيير الرمز" : "Change the PIN", "", ar ? "اكتب الرمز الحالي ثم الجديد" : "Type the current PIN, then the new one", false, false, () -> Guard.ask(this, () -> Guard.create(this, pin -> { Guard.setPin(this, pin); render(null); })));
                row(R.drawable.ic_bin, ar ? "إيقاف الرقابة" : "Turn off", "", ar ? "يمسح الرمز ويفتح كل التطبيقات" : "Removes the PIN and unlocks every app", false, false, () -> Guard.ask(this, () -> { Guard.clear(this); render(null); }));
            }
        } else if (page.equals(LOCKED)) {
            title.setText(ar ? "التطبيقات المقفلة" : "Locked apps");
            for (final AppRepo.App ap : AppRepo.load(this)) {
                final boolean lk = Guard.locked(this).contains(ap.pkg);
                View c = row(R.drawable.ic_lock, ap.label, lk ? (ar ? "مقفل" : "Locked") : "", ar ? "اضغط للقفل أو الفتح" : "Select to lock or unlock", false, lk, () -> {
                    Guard.setLocked(this, ap.pkg, !Guard.locked(this).contains(ap.pkg));
                    render(ap.label);
                });
                if (first == null) first = c;
            }
        } else if (page.equals(PERMS)) {
            title.setText(ar ? "صلاحيات المستخدمين" : "Profile limits");
            List<String> names = Prefs.profiles(this);
            for (int i = 1; i < names.size(); i++) {
                final int who = i;
                int n = Guard.limitedApps(this, i);
                View c = row(R.drawable.ic_person, names.get(i), n == 0 ? "" : L.digits(this, String.valueOf(n)), ar ? "الملف الأول «" + names.get(0) + "» هو المدير وله كل شيء" : "The first profile, " + names.get(0) + ", is the manager and may do everything", true, false, () -> { permWho = who; go(PERMUSER); });
                if (first == null || i == permWho) first = c;
            }
            if (names.size() < Prefs.FACES.length) {
                View c = row(R.drawable.ic_plus, ar ? "إضافة ملف (للأطفال مثلاً)" : "Add a profile (for a child, say)", "", ar ? "ملف جديد تحدد له صلاحياته" : "A new profile, with the limits you choose", false, false, () -> { int cur = Prefs.profile(this); Prefs.addProfile(this); permWho = Prefs.profile(this); Prefs.setProfile(this, cur); go(PERMUSER); });
                if (first == null) first = c;
            }
        } else if (page.equals(PERMUSER)) {
            title.setText(Prefs.profiles(this).get(permWho));
            final String a = ar ? "التطبيقات" : "Apps", s = ar ? "الإعدادات" : "Settings", e = ar ? "ترتيب التطبيقات وحذفها" : "Arranging and removing apps", in = ar ? "الدخول إلى هذا الملف" : "Entering this profile";
            final String pin = ar ? "برمز" : "PIN", free = ar ? "مفتوح" : "Free";
            int n = Guard.limitedApps(this, permWho);
            first = row(R.drawable.ic_shapes, a, n == 0 ? (ar ? "كلها مفتوحة" : "All free") : L.digits(this, String.valueOf(n)), ar ? "لكل تطبيق: مسموح، أو برمز، أو مخفي" : "Each app: allowed, behind the PIN, or hidden", true, false, () -> go(PERMAPPS));
            row(R.drawable.ic_h_gear2, s, Guard.settingsOpen(this, permWho) ? free : pin, ar ? "هل يفتح الإعدادات بلا رمز؟" : "Can it open the settings without the PIN?", false, false, () -> { Guard.setSettingsOpen(this, permWho, !Guard.settingsOpen(this, permWho)); render(s); });
            row(R.drawable.ic_h_layout, e, Guard.mayEdit(this, permWho) ? free : pin, ar ? "الضغط المطوّل: النقل والإخفاء وإلغاء التثبيت" : "Holding OK: moving, hiding and uninstalling", false, false, () -> { Guard.setMayEdit(this, permWho, !Guard.mayEdit(this, permWho)); render(e); });
            row(R.drawable.ic_lock, in, Guard.entryLocked(this, permWho) ? pin : free, ar ? "هل يُطلب الرمز عند التبديل إلى هذا الملف؟" : "Ask for the PIN when switching to this profile?", false, false, () -> { Guard.setEntryLocked(this, permWho, !Guard.entryLocked(this, permWho)); render(in); });
        } else if (page.equals(PERMAPPS)) {
            title.setText(ar ? "التطبيقات" : "Apps");
            final String[] states = ar ? new String[] {"مسموح", "برمز", "مخفي"} : new String[] {"Allowed", "PIN", "Hidden"};
            for (final AppRepo.App ap : AppRepo.load(this)) {
                if (ap.pkg.equals(getPackageName())) continue;
                final int now = Guard.appState(this, permWho, ap.pkg);
                View c = row(now == Guard.GONE ? R.drawable.ic_h_hide : now == Guard.ASK_PIN ? R.drawable.ic_lock : R.drawable.ic_check, ap.label, states[now], ar ? "اضغط للتبديل: مسموح، برمز، مخفي" : "Press to change: allowed, PIN, hidden", false, now != Guard.FREE, () -> {
                    Guard.setAppState(this, permWho, ap.pkg, (now + 1) % 3);
                    Prefs.bump(this);
                    render(ap.label);
                });
                if (first == null) first = c;
            }
        } else if (page.equals(RADIO)) {
            title.setText(ar ? "إذاعات القرآن" : "Quran Radio");
            for (final Reciters.Station st : Reciters.stations(this)) {
                View c = row(R.drawable.ic_h_globe2, st.name, "", ar ? "اضغط للاستماع المباشر" : "Select to listen live", false, st.name.equals(QuranPlayer.station), () -> {
                    QuranPlayer.radio(this, st.name, st.url);
                    page = radioDirect ? SECTION : QURAN;
                    list.postDelayed(() -> render(radioDirect ? opened : null), 800);
                });
                if (first == null) first = c;
            }
        } else if (page.equals(RECITER)) {
            title.setText(ar ? "القارئ" : "Reciter");
            final String lbl = ar ? "جارٍ التحميل…" : "Loading…";
            first = row(R.drawable.ic_h_person2, lbl, "", ar ? "القرآن يُبثّ من الإنترنت" : "The Quran streams from the internet", false, false, () -> { });
            new Thread(() -> {
                final java.util.List<Reciters.Reciter> rs = Reciters.load(this);
                runOnUiThread(() -> {
                    if (isFinishing() || !page.equals(RECITER)) return;
                    list.removeAllViews();
                    View f = null;
                    if (rs.isEmpty()) { f = row(R.drawable.ic_h_person2, ar ? "تعذّر التحميل" : "Could not load", "", ar ? "تحقق من الإنترنت ثم أعد المحاولة" : "Check the internet and try again", false, false, () -> go(RECITER)); }
                    String cur = Prefs.get(this, "reciter_id", "");
                    for (final Reciters.Reciter r : rs) {
                        boolean sel = r.id.equals(cur);
                        View c = row(R.drawable.ic_h_person2, r.name, "", ar ? "اضغط لاختيار هذا القارئ" : "Select this reciter", false, sel, () -> {
                            Prefs.put(this, "reciter_id", r.id);
                            Prefs.put(this, "reciter_name", r.name);
                            Prefs.put(this, "reciter_server", r.server);
                            go(QURAN);
                        });
                        if (f == null || sel) f = c;
                    }
                    if (f != null) f.requestFocus();
                });
            }).start();
        } else if (page.equals(SURAH)) {
            title.setText(ar ? "السورة" : "Surah");
            String[] names = Reciters.surahNames(this);
            int cur = Integer.parseInt(Prefs.get(this, "surah", "1"));
            for (int i = 0; i < names.length; i++) {
                final int n = i + 1;
                View c = row(R.drawable.ic_book, L.digits(this, n + ".  ") + names[i], "", ar ? "اضغط لتشغيل هذه السورة" : "Select to play this surah", false, n == cur, () -> {
                    if (Prefs.get(this, "reciter_server", "").isEmpty()) { android.widget.Toast.makeText(this, ar ? "اختر قارئاً أولاً" : "Choose a reciter first", android.widget.Toast.LENGTH_SHORT).show(); return; }
                    Prefs.put(this, "surah", String.valueOf(n));
                    QuranPlayer.start(this, n);
                    page = QURAN;
                    list.postDelayed(() -> render(null), 600);
                });
                if (first == null || n == cur) first = c;
            }
        } else if (page.equals(ALERT) || page.startsWith("alert")) {
            final boolean gen = page.equals("alertgen"), snds = page.equals("alertsnd"), each = page.equals("alertfive"), pre = page.equals("alertpre"), iq = page.equals("alertiq");
            title.setText(pre ? (ar ? "تذكير قبل الأذان" : "Before the adhan") : iq ? (ar ? "تذكير الإقامة" : "Iqama reminder") : gen ? (ar ? "التنبيه" : "Notice") : snds ? (ar ? "الصوت" : "Sound") : each ? (ar ? "الصلوات الخمس" : "The five prayers") : (ar ? "تنبيه الصلاة" : "Prayer Reminder"));
            final String on = ar ? "مفعّل" : "On", off = ar ? "متوقف" : "Off";
            if (gen) {
                row(R.drawable.ic_bell, ar ? "تفعيل التنبيه" : "Reminder", PrayerAlarm.enabled(this) ? on : off, ar ? "متوقف = لا خدمة ولا استهلاك. مفعّل = منبّه واحد فقط للصلاة القادمة" : "Off = nothing runs. On = a single alarm for the next prayer", false, false, () -> {
                    Prefs.put(this, "alert_on", PrayerAlarm.enabled(this) ? "0" : "1");
                    PrayerAlarm.schedule(this);
                    if (PrayerAlarm.enabled(this) && !Settings.canDrawOverlays(this)) {
                        try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName()))); } catch (RuntimeException ignored) { }
                    }
                    render(ar ? "تفعيل التنبيه" : "Reminder");
                });
                if (PrayerAlarm.enabled(this) && !Settings.canDrawOverlays(this)) {
                    row(R.drawable.ic_h_gear2, ar ? "السماح بالظهور فوق التطبيقات" : "Allow display over apps", off, ar ? "مطلوب كي يظهر الإشعار فوق أي تطبيق يعمل" : "Needed so the banner can show over any running app", true, false, () -> {
                        try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName()))); } catch (RuntimeException ignored) { }
                    });
                }
                final String styleLabel = ar ? "شكل التنبيه عند الأذان" : "At the adhan";
                final String[] styles = ar ? new String[] {"إشعار أعلى الشاشة", "شاشة كاملة"} : new String[] {"A banner at the top", "The whole screen"};
                row(R.drawable.ic_image, styleLabel, styles[PrayerAlarm.fullScreen(this) ? 1 : 0], ar ? "الشاشة الكاملة: مسجد في الخلفية والأذان كاملاً، وتوقف ما يعمل حتى تغلقها" : "The whole screen: a mosque behind and the full adhan; it pauses what is playing until you close it", true, false, () -> {
                    pick(styleLabel, styles, PrayerAlarm.fullScreen(this) ? 1 : 0, i -> Prefs.put(this, "alert_style", i == 1 ? "full" : "banner"));
                });
                final String clear = ar ? "زجاج الإشعارات" : "Notice glass";
                final String[] how = ar ? new String[] {"شفاف", "متوسط", "معتم"} : new String[] {"Clear", "Medium", "Dense"};
                row(R.drawable.ic_image, clear, how[Glass.noticeClarity(this)], ar ? "لكل الإشعارات: الصلاة والأذكار والرسائل والروابط" : "For every notice: prayer, dhikr, messages and links", true, false,
                        () -> pick(clear, how, Glass.noticeClarity(this), k -> Prefs.put(this, "notice_glass", String.valueOf(k))));
                final String shine = ar ? "لمعة الزجاج" : "Light on the glass";
                row(R.drawable.ic_sun, shine, "", ar ? "لكل الإشعارات" : "For every notice", false, Glass.noticeLight(this), () -> { Prefs.put(this, "notice_light", Glass.noticeLight(this) ? "0" : "1"); render(shine); });
                final boolean banners = !PrayerAlarm.fullScreen(this);
                final String secLabel = ar ? "مدة الظهور" : "Show for";
                if (banners) row(R.drawable.ic_h_layout, secLabel, L.digits(this, PrayerAlarm.seconds(this) + (ar ? " ثانية" : " s")), ar ? "كم ثانية يبقى الإشعار. لو الصوت أطول، يفضل لحد ما يخلص" : "How long the banner stays; it waits for its sound to end", true, false, () -> {
                    final int[] opts = {5, 10, 15, 20, 30, 45, 60};
                    String[] nm = new String[opts.length];
                    int cu = 0;
                    for (int i = 0; i < opts.length; i++) { nm[i] = L.digits(this, opts[i] + (ar ? " ثانية" : " s")); if (opts[i] == PrayerAlarm.seconds(this)) cu = i; }
                    pick(secLabel, nm, cu, i -> Prefs.put(this, "alert_secs", String.valueOf(opts[i])));
                });
                final String mdl = ar ? "عند تشغيل ميديا" : "While media plays";
                final int am = Media.index(PrayerAlarm.media(this));
                row(R.drawable.ic_image, mdl, Media.names(ar)[am], ar ? "للأذان والتذكيرين. بعض التطبيقات مش بتقف لما يتطلب منها" : "For the adhan and both reminders. Not every app pauses when asked", true, false,
                        () -> pick(mdl, Media.names(ar), am, i -> Prefs.put(this, "alert_media", Media.KEYS[i])));
            } else if (snds) {
                final String sndLabel = ar ? "الصوت" : "Sound";
                final String[] modes = ar ? new String[] {"بدون صوت", "نغمة قصيرة", "الأذان"} : new String[] {"Silent", "Short tone", "Adhan"};
                row(R.drawable.ic_bell, sndLabel, modes[PrayerAlarm.soundMode(this)], ar ? "إن كان هناك شيء يعمل أصلاً يظهر الإشعار بلا صوت. الأذان داخل التطبيق بلا إنترنت" : "If something is already playing the banner comes without sound. The adhan is inside the app, no internet needed", true, false, () -> {
                    pick(sndLabel, modes, PrayerAlarm.soundMode(this), i -> Prefs.put(this, "alert_sound", String.valueOf(i)));
                });
                final String vLabel = ar ? "صوت المؤذن" : "Muezzin";
                row(R.drawable.ic_h_person2, vLabel, (ar ? PrayerAlarm.VOICES_AR : PrayerAlarm.VOICES_EN)[PrayerAlarm.voice(this)], ar ? "الأذان محفوظ داخل التطبيق. الفجر له تسجيله الخاص" : "Kept inside the app. Fajr has its own recording", true, false, () -> {
                    pick(vLabel, ar ? PrayerAlarm.VOICES_AR : PrayerAlarm.VOICES_EN, PrayerAlarm.voice(this), i -> Prefs.put(this, "adhan_voice", String.valueOf(i)));
                });
                final String rvLabel = ar ? "صوت الأذان القصير" : "Short adhan sound";
                final String[] reminders = ar ? new String[] {"حي على الصلاة · محمد جازي", "التذكير القصير"} : new String[] {"Muhammad Jazi", "The short call"};
                row(R.drawable.ic_volume, rvLabel, reminders[PrayerAlarm.jazi(this) ? 0 : 1], ar ? "يستخدم لما طول الأذان يكون قصير" : "Used when the adhan length is short", true, false, () -> {
                    pick(rvLabel, reminders, PrayerAlarm.jazi(this) ? 0 : 1, i -> Prefs.put(this, "reminder_voice", i == 0 ? "jazi" : "short"));
                });
                final String lenLabel = ar ? "طول الأذان" : "Adhan length";
                row(R.drawable.ic_clock, lenLabel, PrayerAlarm.shortAdhan(this) ? (ar ? "قصير (تذكير)" : "Short (reminder)") : (ar ? "كامل" : "Full"), ar ? "كامل: الأذان بصوت المؤذن المختار. قصير: تسجيل تذكير مدته نحو ٢٠ ثانية" : "Full: the adhan in the chosen voice. Short: a reminder recording of about 20 seconds", true, false, () -> {
                    pick(lenLabel, new String[] {ar ? "كامل" : "Full", ar ? "قصير (تذكير)" : "Short (reminder)"}, PrayerAlarm.shortAdhan(this) ? 1 : 0, i -> Prefs.put(this, "adhan_len", i == 1 ? "short" : "full"));
                });
            } else if (pre || iq) {
                final int kind = pre ? PrayerAlarm.BEFORE : PrayerAlarm.IQAMA;
                final String key = pre ? "alert_pre" : "alert_iqama";
                final boolean active = pre ? PrayerAlarm.preMinutes(this) > 0 : PrayerAlarm.iqamaAlert(this);
                final String en = ar ? "تفعيل" : "Enable";
                row(R.drawable.ic_bell, en, active ? on : off, pre ? (ar ? "إشعار قبل دخول الوقت" : "A banner before the time") : (ar ? "إشعار عند وقت الإقامة" : "A banner when the iqama is due"), false, false, () -> {
                    Prefs.put(this, key, active ? "0" : pre ? "10" : "1");
                    PrayerAlarm.schedule(this);
                    render(en);
                });
                final String when = ar ? "الموعد" : "When";
                final int[] mins = pre ? new int[] {5, 10, 15, 20, 30} : new int[] {0, 5, 10, 15, 20, 25, 30};
                final int now = pre ? PrayerAlarm.preMinutes(this) : Integer.parseInt(Prefs.get(this, "alert_iqama_min", "0"));
                final String[] whens = new String[mins.length];
                int w = 0;
                for (int i = 0; i < mins.length; i++) {
                    whens[i] = mins[i] == 0 ? (ar ? "المعتاد (المغرب ١٠، الباقي ٢٠ دقيقة)" : "Usual (Maghrib 10, others 20 min)") : L.digits(this, pre ? (ar ? "قبلها بـ " + mins[i] + " دقيقة" : mins[i] + " min before") : (ar ? "بعد الأذان بـ " + mins[i] + " دقيقة" : mins[i] + " min after"));
                    if (mins[i] == now) w = i;
                }
                final int wat = w;
                if (active) row(R.drawable.ic_clock, when, !pre && now == 0 ? (ar ? "المعتاد" : "Usual") : whens[wat], "", true, false,
                        () -> pick(when, whens, wat, i -> { Prefs.put(this, pre ? "alert_pre" : "alert_iqama_min", String.valueOf(mins[i])); PrayerAlarm.schedule(this); }));
                final String snd = ar ? "الصوت" : "Sound";
                final String[] keys = {"jazi", "short", "tone", "off"};
                final String[] sounds = ar ? new String[] {"حي على الصلاة · محمد جازي", "التذكير القصير", "نغمة قصيرة", "بدون صوت"} : new String[] {"Muhammad Jazi", "The short call", "Short tone", "Silent"};
                final int sat = Math.max(0, java.util.Arrays.asList(keys).indexOf(PrayerAlarm.reminderSound(this, kind)));
                if (active) row(R.drawable.ic_volume, snd, sounds[sat], "", true, false, () -> pick(snd, sounds, sat, i -> Prefs.put(this, key + "_sound", keys[i])));
                final String dur = ar ? "مدة الظهور" : "Show for";
                final int[] opts = {5, 10, 15, 20, 30, 45, 60};
                final String[] nm = new String[opts.length];
                int cu = 2;
                for (int i = 0; i < opts.length; i++) { nm[i] = L.digits(this, opts[i] + (ar ? " ثانية" : " s")); if (opts[i] == PrayerAlarm.bannerSeconds(this, kind)) cu = i; }
                final int cat = cu;
                if (active) row(R.drawable.ic_h_layout, dur, nm[cat], ar ? "لو الصوت أطول، يفضل لحد ما يخلص" : "It waits for its sound to end", true, false, () -> pick(dur, nm, cat, i -> Prefs.put(this, key + "_secs", String.valueOf(opts[i]))));
                if (active) row(R.drawable.ic_h_photos, ar ? "معاينة" : "Preview", "", "", false, false, () -> previewPrayer(1, kind));
            } else if (each) {
                for (int i = 0; i < 5; i++) {
                    final int k = i;
                    final String nm = ar ? PrayerAlarm.AR[i] : PrayerAlarm.EN[i];
                    row(R.drawable.ic_h_pin2, nm, PrayerAlarm.prayerOn(this, i) ? on : off, ar ? "تنبيه عند دخول وقت هذه الصلاة" : "Remind at the time of this prayer", false, false, () -> {
                        Prefs.put(this, PrayerAlarm.KEYS[k], PrayerAlarm.prayerOn(this, k) ? "0" : "1");
                        PrayerAlarm.schedule(this);
                        render(nm);
                    });
                }
            } else {
                row(R.drawable.ic_bell, ar ? "التنبيه" : "Notice", PrayerAlarm.enabled(this) ? on : off, ar ? "التفعيل وشكل التنبيه عند الأذان" : "On or off, and its look at the adhan", true, false, () -> go("alertgen"));
                row(R.drawable.ic_volume, ar ? "الصوت" : "Sound", "", ar ? "صوت الأذان والمؤذن" : "The adhan and the muezzin", true, false, () -> go("alertsnd"));
                row(R.drawable.ic_clock, ar ? "تذكير قبل الأذان" : "Before the adhan", PrayerAlarm.preMinutes(this) > 0 ? on : off, ar ? "تفعيله وموعده وصوته ومدته" : "Its switch, time, sound and length", true, false, () -> go("alertpre"));
                row(R.drawable.ic_clock, ar ? "تذكير الإقامة" : "Iqama reminder", PrayerAlarm.iqamaAlert(this) ? on : off, ar ? "تفعيله وموعده وصوته ومدته" : "Its switch, time, sound and length", true, false, () -> go("alertiq"));
                row(R.drawable.ic_bell, ar ? "جرّب الأذان" : "Try the adhan", "", ar ? "بعد نصف دقيقة بالمنبّه الحقيقي. افتح أي فيديو وانتظر" : "In half a minute, by the real alarm. Open a video and wait", false, false, () -> {
                    String why = PrayerAlarm.test(this, ar);
                    if (why == null) why = !Keeper.allowed(this) ? (ar ? "سيؤذّن بعد ٣٠ ثانية. تنبيه: شغّل «إعداد تلفزيوني» أولاً، وإلا فقد لا يصل فوق يوتيوب." : "In 30 seconds. Note: run TV setup first, or it may not arrive over YouTube.")
                            : (ar ? "سيؤذّن بعد ٣٠ ثانية" : "The adhan will sound in 30 seconds");
                    android.widget.Toast.makeText(this, why, android.widget.Toast.LENGTH_LONG).show();
                });
                row(R.drawable.ic_h_pin2, ar ? "الصلوات الخمس" : "The five prayers", "", ar ? "اختر الصلوات التي تنبّهك" : "Which prayers remind you", true, false, () -> go("alertfive"));
                final String view = ar ? "معاينة" : "Preview";
                final java.util.List<String> names = new java.util.ArrayList<>();
                final java.util.List<Integer> kinds = new java.util.ArrayList<>();
                names.add(ar ? "الأذان" : "The adhan"); kinds.add(PrayerAlarm.ADHAN);
                if (PrayerAlarm.preMinutes(this) > 0) { names.add(ar ? "قبل الأذان" : "Before the adhan"); kinds.add(PrayerAlarm.BEFORE); }
                if (PrayerAlarm.iqamaAlert(this)) { names.add(ar ? "الإقامة" : "The iqama"); kinds.add(PrayerAlarm.IQAMA); }
                row(R.drawable.ic_h_photos, view, "", ar ? "شاهد التنبيه كما سيظهر" : "See a notice as it will look", true, false,
                        () -> pick(view, names.toArray(new String[0]), -1, k -> previewPrayer(1, kinds.get(k))));
            }
        } else if (page.equals(CITY)) {
            title.setText(ar ? "المدينة" : "City");
            int cur = Place.custom(this) ? -1 : Place.cityIndex(this);
            boolean found = Place.custom(this) && !Prefs.get(this, "city_en", "").isEmpty(), typed = Place.custom(this) && !found;
            boolean ready = Cities.ready(this);
            if (ready) {
                first = row(R.drawable.ic_h_pin2, ar ? "اختر البلد" : "Choose the country", Place.name(this),
                        ar ? "البلد، ثم المحافظة أو المنطقة، ثم المدينة" : "Country, then governorate, then city", true, false, this::openCountries);
                row(R.drawable.ic_h_pin2, ar ? "ابحث بالاسم" : "Search by name", "", ar ? "اكتب اسم المدينة بالعربي أو الإنجليزي" : "Type the city's name in Arabic or English", true, false, this::searchCity);
            } else {
                first = row(R.drawable.ic_h_pin2, ar ? "تنزيل مدن العالم" : "Download the world's cities", fetching ? (ar ? "جارٍ التنزيل" : "Downloading") : (ar ? "أقل من ١ ميجا" : "Under 1 MB"),
                        ar ? "مرة واحدة: كل البلاد بمحافظاتها ومدنها، وتعمل بعدها بلا إنترنت" : "Once: every country with its governorates and cities, then works offline", true, false, this::fetchCities);
            }
            row(R.drawable.ic_h_pin2, ar ? "موقع بالإحداثيات" : "My own coordinates", typed ? Prefs.get(this, "lat", "") + " , " + Prefs.get(this, "lng", "") : "",
                    ar ? "اكتب خط العرض والطول. التوقيت هو توقيت التلفزيون" : "Type latitude and longitude. The TV's own time zone is used", true, typed, this::typePlace);
            if (!ready) for (int i = 0; i < Place.CITIES.length; i++) {   // a short list until the full one is here
                final Place.City k = Place.CITIES[i];
                View c = row(R.drawable.ic_h_pin2, ar ? k.ar : k.en, ar ? k.en : k.ar, ar ? "اضغط لاختيار المدينة" : "Select to use this city", false, i == cur, () -> {
                    Prefs.put(this, "city", k.id);
                    Prefs.bump(this);
                    page = PLACE;
                    render(null);
                });
                if (i == cur) first = c;
            }
        } else if (page.equals(COUNTRIES)) {
            title.setText(ar ? "اختر البلد" : "Country");
            for (final String cc : countryList) {
                View c = row(R.drawable.ic_h_pin2, Cities.country(cc, ar), "", ar ? "محافظاته ومناطقه" : "Its governorates and regions", true, false, () -> openRegions(cc));
                if (first == null || cc.equals(pickCc)) first = c;
            }
        } else if (page.equals(REGIONS)) {
            title.setText(Cities.country(pickCc, ar));
            for (final Cities.Found g : regionList) {
                View c = row(R.drawable.ic_h_pin2, ar ? g.ar : g.en, "", ar ? "مدنها" : "Its cities", true, false, () -> { pickRegion = g; openTowns(g.code); });
                if (first == null || (pickRegion != null && g.code.equals(pickRegion.code))) first = c;
            }
        } else if (page.equals(TOWNS)) {
            title.setText(pickRegion == null ? Cities.country(pickCc, ar) : ar ? pickRegion.ar : pickRegion.en);
            for (final Cities.Found k : townList) {
                View c = row(R.drawable.ic_h_pin2, ar ? k.ar : k.en, "", ar ? "اضغط لاختيار المدينة" : "Select to use this city", false, false, () -> useCity(k));
                if (first == null) first = c;
            }
        } else if (page.equals(FOUND)) {
            title.setText(ar ? "نتائج البحث" : "Search results");
            first = row(R.drawable.ic_h_pin2, ar ? "بحث جديد" : "Search again", cityTyped,
                    cityFound.isEmpty() ? (ar ? "مفيش مدينة بالاسم ده. جرّب كتابة تانية أو أقرب مدينة كبيرة" : "No city by that name. Try another spelling or the nearest larger city")
                            : (ar ? "لو مدينتك مش ظاهرة" : "If your city is not here"), true, false, this::searchCity);
            boolean chosen = false;
            for (final Cities.Found k : cityFound) {
                View c = row(R.drawable.ic_h_pin2, ar ? k.ar : k.en, Cities.country(k.cc, ar), ar ? "اضغط لاختيار المدينة" : "Select to use this city", false, false, () -> useCity(k));
                if (!chosen) { first = c; chosen = true; }
            }
        } else if (page.equals(METHOD)) {
            title.setText(ar ? "طريقة الحساب" : "Method");
            first = row(R.drawable.ic_bell, ar ? "تلقائي" : "Automatic", (ar ? Place.METHODS[Place.city(this).method].ar : Place.METHODS[Place.city(this).method].en), ar ? "الطريقة المتبعة في مدينتك" : "The method your city's authorities use", false, Place.autoMethod(this), () -> {
                Prefs.put(this, "method", "auto");
                retime();
                page = PLACE;
                render(null);
            });
            final String own = ar ? "زوايا مخصصة" : "Custom angles";
            View cr = row(R.drawable.ic_bell, own, Place.customMethod(this) ? L.digits(this, Place.degrees(Place.fajrAngle(this))) : "",
                    ar ? "حدّد زاوية الفجر والعشاء بنفسك" : "Set the Fajr and Isha angles yourself", true, Place.customMethod(this), () -> { Place.useCustom(this); retime(); go(ANGLES); });
            if (Place.customMethod(this)) first = cr;
            for (int i = 0; i < Place.METHODS.length; i++) {
                final int idx = i;
                Place.Method m = Place.METHODS[i];
                boolean sel = !Place.autoMethod(this) && Place.methodIndex(this) == i;
                View c = row(R.drawable.ic_bell, ar ? m.ar : m.en, "", m.note, false, sel, () -> {
                    Prefs.put(this, "method", String.valueOf(idx));
                    retime();
                    page = PLACE;
                    render(null);
                });
                if (sel) first = c;
            }
        } else if (page.equals(ANGLES)) {
            title.setText(ar ? "زوايا مخصصة" : "Custom angles");
            double[] t = Place.times(this, Modes.today(this));
            final boolean byMin = Place.ishaByMinutes(this);
            final String tip = ar ? "يمين وشمال، عُشر درجة في كل مرة" : "Left and right, a tenth of a degree at a time";
            final String gap = "  ·  ";
            barRow(R.drawable.ic_clock, ar ? "زاوية الفجر" : "Fajr angle", L.digits(this, Place.degrees(Place.fajrAngle(this))) + gap + Dates.hm(this, t[PrayerTimes.FAJR]), tip,
                    Place.fajrAngle(this), Place.ANGLE_MIN, Place.ANGLE_MAX, 1, v -> { Prefs.put(this, "angle_fajr", "" + v); retime(); });
            final String by = ar ? "حساب العشاء" : "Isha by";
            final String[] ways = ar ? new String[] {"بالزاوية", "بالدقائق بعد المغرب"} : new String[] {"Angle", "Minutes after Maghrib"};
            row(R.drawable.ic_bell, by, ways[byMin ? 1 : 0], ar ? "بعض البلاد تحسب العشاء بعد المغرب بوقت ثابت" : "Some countries put Isha a fixed time after Maghrib", true, false,
                    () -> pick(by, ways, byMin ? 1 : 0, i -> { Prefs.put(this, "isha_by", i == 1 ? "min" : "angle"); retime(); }));
            if (byMin) barRow(R.drawable.ic_clock, ar ? "العشاء بعد المغرب" : "Isha after Maghrib", L.digits(this, Place.ishaMinutes(this) + (ar ? " د" : " min")) + gap + Dates.hm(this, t[PrayerTimes.ISHA]),
                    ar ? "يمين وشمال، ٥ دقائق في كل مرة" : "Left and right, 5 minutes at a time", Place.ishaMinutes(this), Place.ISHA_MIN, Place.ISHA_MAX, 5, v -> { Prefs.put(this, "isha_min", "" + v); retime(); });
            else barRow(R.drawable.ic_clock, ar ? "زاوية العشاء" : "Isha angle", L.digits(this, Place.degrees(Place.ishaAngle(this))) + gap + Dates.hm(this, t[PrayerTimes.ISHA]), tip,
                    Place.ishaAngle(this), Place.ANGLE_MIN, Place.ANGLE_MAX, 1, v -> { Prefs.put(this, "angle_isha", "" + v); retime(); });
        } else {
            title.setText(ar ? "عن سِدرة" : "About");
            first = row(ar ? R.drawable.logo_card_ar : R.drawable.logo_card_en, ar ? "سِدرة" : "Sidra", BuildConfig.VERSION_NAME, ar ? "تطبيق أصلي بلا ودجات" : "A native launcher with no widgets", false, false, () -> { });
            row(R.drawable.ic_person, ar ? "المطوّر" : "Developer", ar ? "طارق صادق" : "Tarek Sadek", ar ? "صُنع بكل حب بواسطة طارق صادق" : "Made with love by Tarek Sadek", true, false, () -> startActivity(new Intent(this, DevActivity.class)));
            row(R.drawable.ic_h_info2, ar ? "المصادر والتراخيص" : "Sources and licences", "", ar ? "من أين جاء كل شيء، وبأي رخصة" : "Where everything comes from, and under what licence", true, false, () -> go(CREDITS));
            row(R.drawable.ic_heart, ar ? "الداعمون" : "Supporters", "", ar ? "قلوبٌ تقف خلف سِدرة" : "Hearts that stand behind Sidra", true, false, () -> startActivity(new Intent(this, SupportersActivity.class)));
        }
        if (focusLabel != null) for (int i = 0; i < list.getChildCount(); i++) if (focusLabel.equals(list.getChildAt(i).getTag())) { first = list.getChildAt(i); break; }
        if (first == null) first = list.getChildAt(0);
        if (first != null) first.requestFocus();
    }

    private boolean isDefaultHome() {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        android.content.pm.ResolveInfo r = getPackageManager().resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && getPackageName().equals(r.activityInfo.packageName);
    }

    /** Launches the unified Home activation + verification + auto-rollback repair flow (with system settings fallback inside). */
    private void makeDefaultHome() {
        startActivity(new Intent(this, SetupActivity.class).putExtra(SetupActivity.EXTRA_REPAIR_HOME, true));
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) { super.onActivityResult(req, res, data); if (req == 77) render(null); if (req == FIND && res == RESULT_OK && data != null) found(data); }

    /** for what changes everyone's settings: the PIN first, unless it was already typed on this visit */
    private void asManager(Runnable r) { if (proven) r.run(); else Guard.ask(this, () -> { proven = true; r.run(); }); }

    private void say(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show(); }

    private String when(java.io.File f) { return L.digits(this, new java.text.SimpleDateFormat("d/M  HH:mm", java.util.Locale.US).format(new java.util.Date(f.lastModified()))); }

    private void restoreRow(final java.io.File file, final String label, String value) {
        final boolean armed = sure.equals(label);
        row(R.drawable.ic_refresh, label, armed ? (ar ? "اضغط ثانية للتأكيد" : "Press again") : value, ar ? "تحل محل كل الإعدادات الحالية و«صوري»" : "Replaces all current settings and My photos", false, armed, () -> {
            if (!armed) { sure = label; render(label); return; }
            sure = "";
            if (saving) return;
            saving = true;
            say(ar ? "جارٍ الاسترجاع…" : "Restoring…");
            final String[] failed = {null};
            final android.content.Context app = getApplicationContext();
            new Thread(() -> {   // with a video in it a copy takes a while: not on the screen's thread
                try {
                    Backup.restore(app, file);
                    DhikrAlarm.schedule(app);
                    PrayerAlarm.schedule(app);
                    Routines.schedule(app);
                } catch (Backup.NoRoom e) {
                    failed[0] = ar ? "لا توجد مساحة كافية على التلفزيون، ولم يتغير شيء" : "Not enough space on the TV; nothing was changed";
                } catch (java.io.IOException e) {
                    failed[0] = ar ? "الملف غير سليم، ولم يتغير شيء" : "That file is damaged; nothing was changed";
                }
                runOnUiThread(() -> {
                    saving = false;
                    android.widget.Toast.makeText(app, failed[0] != null ? failed[0] : ar ? "تم استرجاع الإعدادات" : "Settings restored", android.widget.Toast.LENGTH_LONG).show();
                    if (isDestroyed()) return;
                    if (failed[0] == null) recreate(); else render(label);
                });
            }).start();
        });
    }

    private boolean saving, saveAfter;   // a copy is being made or put back; save as soon as the right to the files is given

    private void saveCopy(final String label) {
        if (saving) return;
        saving = true;
        render(label);
        final int[] how = {-1};
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            try { how[0] = Backup.save(app); } catch (java.io.IOException ignored) { }
            runOnUiThread(() -> {
                saving = false;
                android.widget.Toast.makeText(app, how[0] < 0 ? (ar ? "تعذّر حفظ النسخة" : "Could not save the copy")
                        : (how[0] & Backup.NO_VIDEO) != 0 ? (ar ? "حُفظت النسخة من دون الفيديو، فالمساحة لا تكفيه" : "Copy saved without the video: there is no room for it")
                        : (how[0] & Backup.OUTSIDE) != 0 ? (ar ? "حُفظت النسخة في مجلد التنزيلات" : "Copy saved in Downloads")
                        : (ar ? "حُفظت النسخة داخل سِدرة فقط، وتُحذف معها" : "Copy saved inside Sidra only: it goes if Sidra is removed"), android.widget.Toast.LENGTH_LONG).show();
                if (!isDestroyed() && page.equals(BACKUP)) render(label);
            });
        }).start();
    }

    /** the right to see the files other installations left; the page is drawn again on the way back */
    private void askFiles() {
        if (android.os.Build.VERSION.SDK_INT < 30) {
            requestPermissions(new String[] {android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 78);
            return;
        }
        for (Intent i : new Intent[] {new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, android.net.Uri.parse("package:" + getPackageName())), new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)}) {
            try { startActivityForResult(i, 77); return; } catch (RuntimeException ignored) { }
        }
        say(ar ? "هذا التلفزيون لا يفتح صفحة الإذن. أرسل النسخة من الهاتف" : "This TV cannot open that page. Send the copy from the phone");
    }

    @Override public void onRequestPermissionsResult(int code, String[] what, int[] result) {
        super.onRequestPermissionsResult(code, what, result);
        if (code != 78) return;
        boolean save = saveAfter;
        saveAfter = false;
        if (save) saveCopy(null); else render(null);
    }

    /** the times or the date changed: alarms are set again and the home redrawn */
    private void retime() {
        Prefs.bump(this);
        PrayerAlarm.schedule(this);
    }

    private String cityTyped = "", pickCc = "";
    private boolean fetching;
    private Cities.Found pickRegion;
    private java.util.List<Cities.Found> cityFound = new java.util.ArrayList<>(), regionList = new java.util.ArrayList<>(), townList = new java.util.ArrayList<>();
    private java.util.List<String> countryList = new java.util.ArrayList<>();

    /** reading thirty thousand names, or the network: not on the screen's thread; the page follows if the person is still here */
    private void later(Runnable work, Runnable then) {
        final String from = page;
        new Thread(() -> {
            work.run();
            runOnUiThread(() -> { if (!isDestroyed() && page.equals(from)) then.run(); });
        }).start();
    }

    private void fetchCities() {
        if (fetching) return;
        fetching = true;
        render(null);
        final boolean[] ok = {false};
        later(() -> {
            try { Library.get(getApplicationContext(), Cities.FILE); ok[0] = true; } catch (java.io.IOException ignored) { }
            fetching = false;
        }, () -> {
            if (!ok[0]) say(ar ? "لم يتم التنزيل. تأكد من الإنترنت وحاول لاحقاً" : "Not downloaded. Check the internet and try again");
            render(null);
        });
    }

    private void openCountries() {
        later(() -> countryList = Cities.countries(getApplicationContext(), ar), () -> { page = COUNTRIES; render(null); });
    }

    private void openRegions(String cc) {
        pickCc = cc;
        pickRegion = null;
        later(() -> {
            regionList = Cities.regions(getApplicationContext(), cc, ar);
            if (regionList.size() < 2) townList = Cities.towns(getApplicationContext(), cc, null);
        }, () -> { page = regionList.size() < 2 ? TOWNS : REGIONS; render(null); });
    }

    private void openTowns(String code) {
        later(() -> townList = Cities.towns(getApplicationContext(), pickCc, code), () -> { page = TOWNS; render(null); });
    }

    private void useCity(Cities.Found k) {
        Prefs.put(this, "lat", "" + k.lat);
        Prefs.put(this, "lng", "" + k.lng);
        Prefs.put(this, "city_ar", k.ar);
        Prefs.put(this, "city_en", k.en);
        Prefs.put(this, "city_cc", k.cc);
        Prefs.put(this, "city_zone", k.zone);
        Prefs.put(this, "city", "custom");
        retime();
        page = PLACE;
        render(null);
    }

    private void searchCity() {
        TextSheet.ask(this, ar ? "ابحث عن مدينتك" : "Search for your city", new String[] {""}, new String[] {""}, false, 30, typed -> {
            cityTyped = typed[0].trim();
            if (cityTyped.length() < 2) return;
            later(() -> cityFound = Cities.search(getApplicationContext(), cityTyped, 12), () -> { page = FOUND; render(null); });
        });
    }

    private void typePlace() {
        final String[] hints = ar ? new String[] {"خط العرض، مثال 30.04", "خط الطول، مثال 31.23"} : new String[] {"Latitude, e.g. 30.04", "Longitude, e.g. 31.23"};
        String[] now = Place.custom(this) ? new String[] {Prefs.get(this, "lat", ""), Prefs.get(this, "lng", "")} : new String[] {"", ""};
        TextSheet.ask(this, ar ? "موقعي" : "My location", hints, now, true, 12, typed -> {
            try {
                double lat = Double.parseDouble(typed[0]), lng = Double.parseDouble(typed[1]);
                if (Math.abs(lat) > 65 || Math.abs(lng) > 180) throw new NumberFormatException();   // further north the sun gives no Fajr or Isha
                Prefs.put(this, "lat", "" + lat);
                Prefs.put(this, "lng", "" + lng);
                for (String k : new String[] {"city_ar", "city_en", "city_cc", "city_zone"}) Prefs.put(this, k, "");
                Prefs.put(this, "city", "custom");
                retime();
                render(null);
            } catch (NumberFormatException e) { say(ar ? "الأرقام غير صحيحة (العرض حتى 65)" : "Those numbers are not valid (latitude up to 65)"); }
        });
    }

    /** plain facts about this television and Sidra; nothing that names a person or a network */
    private void diagnostics() {
        String version = "";
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        android.app.ActivityManager.MemoryInfo memory = new android.app.ActivityManager.MemoryInfo();
        ((android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(memory);
        java.io.File data = getFilesDir();
        android.net.NetworkInfo net = ((android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).getActiveNetworkInfo();
        android.util.DisplayMetrics screen = getResources().getDisplayMetrics();
        Weather.Now weather = Weather.cached(this);
        row(R.drawable.ic_h_info2, ar ? "أبلغ عن مشكلة" : "Report a problem", "", ar ? "رمز تفتحه بالموبايل وفيه تفاصيل جهازك" : "A code to open on your phone, with this TV's details", true, false,
                () -> startActivity(new android.content.Intent(this, ReportActivity.class))).requestFocus();
        fact(ar ? "إصدار سِدرة" : "Sidra version", version);
        fact(ar ? "الجهاز" : "Device", android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL);
        fact(ar ? "أندرويد" : "Android", android.os.Build.VERSION.RELEASE + " (API " + android.os.Build.VERSION.SDK_INT + ")");
        fact(ar ? "الشاشة" : "Screen", "\u200E" + screen.widthPixels + "×" + screen.heightPixels);
        fact(ar ? "المساحة الفاضية" : "Free storage", android.text.format.Formatter.formatShortFileSize(this, data.getUsableSpace()) + " / " + android.text.format.Formatter.formatShortFileSize(this, data.getTotalSpace()));
        fact(ar ? "الذاكرة الفاضية" : "Free memory", android.text.format.Formatter.formatShortFileSize(this, memory.availMem) + " / " + android.text.format.Formatter.formatShortFileSize(this, memory.totalMem));
        fact(ar ? "الإنترنت" : "Internet", net != null && net.isConnected() ? (ar ? "متصل" : "Connected") : (ar ? "غير متصل" : "Not connected"));
        fact(ar ? "المنطقة الزمنية" : "Time zone", java.util.TimeZone.getDefault().getID());
        fact(ar ? "آخر تحديث للطقس" : "Weather updated", weather == null ? (ar ? "لم يحدث" : "Never") : android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(weather.at)));
    }

    private void fact(String name, String value) {
        View r = row(R.drawable.ic_h_info2, name, value, ar ? "صوّر الصفحة دي لو بتبلّغ عن مشكلة" : "Take a picture of this page when reporting a problem", false, false, () -> { });
    }

    private void help() {
        String[][] all = {
            {"البحث في الإعدادات", "Search the settings", "أيقونة العدسة أعلى صفحة الإعدادات", "The magnifier at the top of the settings page"},
            {"خيارات تطبيق أو كارت", "Options of an app or card", "اضغط مطوّلاً على OK، أو زر القائمة في الريموت", "Hold OK, or press the remote's menu button"},
            {"الشاشة الرئيسية", "Home button", "لو الهوم ما بيفتحش سِدرة: الجهاز والصيانة ← الصلاحيات", "If Home does not open Sidra: Device and maintenance, Permissions"},
            {"التحكم من الموبايل", "Phone remote", "من «الريموت ومركز التحكم»، والموبايل على نفس الشبكة", "Under Remote and control centre, with the phone on the same network"},
            {"مواقيت غير مظبوطة", "Wrong prayer times", "راجع المدينة وطريقة الحساب، أو عدّل الدقايق من صفحة الصلاة", "Check the city and method, or adjust minutes on the Prayer page"},
            {"نقل الإعدادات", "Moving your settings", "اعمل نسخة من «النسخ الاحتياطي» ثم استرجعها", "Make a copy under Backup, then restore it"},
        };
        for (String[] h : all) {
            View r = row(R.drawable.ic_book, h[ar ? 0 : 1], "", h[ar ? 2 : 3], false, false, () -> { });
            if (list.getChildCount() == 1) r.requestFocus();
        }
    }

    private String needs() {
        int n = Health.check(this).size();
        return n == 0 ? "" : L.digits(this, (ar ? "محتاج انتباهك " : "Needs attention ") + n);
    }

    /** what Sidra may do on this TV, read from the system each time; a row opens the page that grants it */
    private void permits() {
        android.net.Uri me = android.net.Uri.parse("package:" + getPackageName());
        boolean homeHealthy = isDefaultHome() && (HomeActivator.competingEnabledLaunchers(this).isEmpty() || "1".equals(Prefs.get(this, HomeActivator.PREF_VERIFIED, "")));
        permit(ar ? "الشاشة الرئيسية الافتراضية" : "Default home", homeHealthy, ar ? "يصلّح زر الهوم ويتأكد إنه يفتح سِدرة" : "Repairs and verifies Home opens Sidra", new Intent(this, SetupActivity.class).putExtra(SetupActivity.EXTRA_REPAIR_HOME, true));
        permit(ar ? "تسهيلات الوصول" : "Accessibility", RemoteAccess.live != null, ar ? "الأسهم من الموبايل وأزرار الريموت في كل التطبيقات" : "Phone arrows and remote buttons in every app", new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        permit(ar ? "الظهور فوق التطبيقات" : "Display over apps", Settings.canDrawOverlays(this), ar ? "تنبيه الصلاة والأذكار فوق أي تطبيق" : "Prayer and dhikr notices over any app", new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, me));
        String listeners = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        permit(ar ? "معرفة ما يعمل الآن" : "Now playing", listeners != null && listeners.contains(getPackageName() + "/"), ar ? "الوصول للإشعارات، لمعرفة وإيقاف ما يشتغل" : "Notification access, to see and pause what plays", new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
        if (Installer.BUILT_IN) permit(ar ? "تثبيت التحديثات" : "Installing updates", Installer.allowed(this), ar ? "علشان التحديث ينزل من جوه سِدرة" : "So updates install from inside Sidra", new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, me));
        boolean files = android.os.Build.VERSION.SDK_INT >= 30 ? android.os.Environment.isExternalStorageManager() : checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        permit(ar ? "الملفات" : "Files", files, ar ? "للمساحة والتنظيف وصورك من التلفزيون" : "For storage cleanup and your own pictures", new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, me));
        permit(ar ? "منع الإعلانات" : "Ad blocking", checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == android.content.pm.PackageManager.PERMISSION_GRANTED,
                ar ? "يتفعّل مرة واحدة من «إعداد تلفزيوني»" : "Given once, from TV setup", new Intent(this, SetupActivity.class));
    }

    private void permit(String name, boolean has, String about, Intent open) {
        View r = row(has ? R.drawable.ic_check : R.drawable.ic_lock, name, has ? (ar ? "مسموح" : "Granted") : (ar ? "ناقص" : "Missing"), about, true, false, () -> {
            try { startActivity(open); }
            catch (RuntimeException e) { say(ar ? "التلفزيون ده ما بيفتحش الصفحة دي" : "This TV cannot open that page"); }
        });
        if (list.getChildCount() == 1) r.requestFocus();
    }

    private void typeName(final int who) {
        TextSheet.ask(this, ar ? "اسم الملف" : "Profile name", new String[] {""}, new String[] {Prefs.profiles(this).get(who)}, false, 24,
                typed -> { Prefs.renameProfile(this, who, typed[0]); render(null); });
    }

    private boolean named;

    /** coming back from the name page: show what was saved */
    private static final int FIND = 41;
    private static final String OFFSETS = "offsets", ANGLES = "angles", PERMIT = "permit", DIAG = "diag", GUEST = "guest", ROUTINES = "routines", RECIPES = "recipes", MYRULES = "myrules", RULE = "rule", PANEL = "panel", KHATMA = "khatma", MSGS = "msgs", HELP = "help", CREDITS = "credits", CREDITS_PHOTOS = "credits_photos", CREDITS_LIBRARY = "credits_library";

    private void season(String which, int icon, String label, String about, String[] names) {
        final java.util.List<String> st = java.util.Arrays.asList(Modes.AUTO, Modes.ON, Modes.OFF);
        row(icon, label, names[st.indexOf(Modes.state(this, which))], about, true, false, () ->
            pick(label, names, st.indexOf(Modes.state(this, which)), i -> { Prefs.put(this, "mode_" + which, st.get(i)); Prefs.bump(this); }));
    }

    private View khatma(String focusLabel) {
        if (Khatma.cur(this).isEmpty()) {
            return row(R.drawable.ic_book, ar ? "ابدأ ختمة" : "Start a khatma", "", ar ? "ختمة للبيت توزَّع أجزاؤها على أهله، أو ختمة لشخص واحد" : "A household khatma shared among the family, or one for a single person", true, false, this::newKhatma);
        }
        final String id = Khatma.cur(this);
        final boolean mine = Khatma.self(this, id), shelved = Khatma.archived(this, id);
        final int read = Khatma.finished(this);
        final String top = Khatma.title(this, id) + (shelved ? (ar ? " (مؤرشفة)" : " (archived)") : "");
        java.text.DateFormat df = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM);
        String when = Khatma.closed(this, id) > 0 ? (ar ? "تمت في " : "Completed ") + df.format(new java.util.Date(Khatma.closed(this, id)))
                : Khatma.made(this, id) > 0 ? (ar ? "بدأت في " : "Started ") + df.format(new java.util.Date(Khatma.made(this, id))) : "";
        View first = row(R.drawable.ic_check, top, L.digits(this, read + (ar ? " من ٣٠" : " of 30")), read == Khatma.JUZ ? (ar ? "تمت الختمة، تقبل الله منكم" : "The khatma is complete") : L.digits(this, when.isEmpty() ? (ar ? "الأجزاء اللي اتقرت" : "Juz read so far") : when), false, false, () -> { });
        for (int j = 1; j <= Khatma.JUZ; j++) {
            final int juz = j;
            final String name = L.digits(this, (ar ? "الجزء " : "Juz ") + juz) + " · " + Khatma.who(this, juz);
            View r = row(R.drawable.ic_book, name, Khatma.done(this, juz) ? (ar ? "تمت" : "Read") : "", mine ? (ar ? "اضغط علشان تأكد القراءة" : "Press to confirm it was read") : (ar ? "اضغط علشان تأكد القراءة أو تغيّر القارئ" : "Press to confirm it was read, or give it to someone else"), true, Khatma.done(this, juz), () -> {
                final java.util.List<String> who = mine ? new java.util.ArrayList<>() : Khatma.names(this);
                String[] choices = new String[who.size() + 1];
                choices[0] = Khatma.done(this, juz) ? (ar ? "رجّعه «لسه»" : "Mark as not read") : (ar ? "أيوه، اتقرا" : "Yes, it was read");
                for (int i = 0; i < who.size(); i++) choices[i + 1] = (ar ? "يقرأه: " : "Give to: ") + who.get(i);
                pick(L.digits(this, (ar ? "الجزء " : "Juz ") + juz), choices, -1, i -> {
                    if (i == 0) Khatma.mark(this, juz, !Khatma.done(this, juz)); else Khatma.give(this, juz, who.get(i - 1));
                });
            });
            if (focusLabel != null && (name.equals(focusLabel) || name.startsWith(focusLabel + " ·"))) first = r;
        }
        // the other khatmas, a new one, the archive, and the way out
        final String other = ar ? "ختمة أخرى" : "Another khatma";
        row(R.drawable.ic_h_person2, other, L.digits(this, Khatma.running(this, false) + (ar ? " جارية" : " running") + (Khatma.running(this, true) > 0 ? (ar ? "، " + Khatma.running(this, true) + " في الأرشيف" : ", " + Khatma.running(this, true) + " archived") : "")), ar ? "اختر ختمة تانية، أو شوف الأرشيف" : "Choose another one, or look in the archive", true, false, () -> {
            final java.util.List<String> all = Khatma.ids(this);
            String[] labels = new String[all.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = Khatma.title(this, all.get(i)) + " · " + L.digits(this, Khatma.finished(this, all.get(i)) + (ar ? "/٣٠" : "/30")) + (Khatma.archived(this, all.get(i)) ? (ar ? " · أرشيف" : " · archive") : "");
            pick(other, labels, all.indexOf(id), i -> Khatma.select(this, all.get(i)));
        });
        row(R.drawable.ic_h_person2, ar ? "ختمة جديدة" : "New khatma", "", ar ? "ختمة تانية بجانب اللي موجودة، من غير ما تتمسح" : "Another one beside these; nothing is cleared", true, false, this::newKhatma);
        row(R.drawable.ic_check, shelved ? (ar ? "إرجاع من الأرشيف" : "Bring back from the archive") : (ar ? "أرشفة هذه الختمة" : "Archive this khatma"), "", shelved ? (ar ? "ترجع للختمات الجارية" : "Back among the running ones") : (ar ? "تروح للأرشيف وتفضل محفوظة" : "Goes to the archive and stays saved"), false, false, () -> Khatma.archive(this, !shelved));
        final String drop = ar ? "حذف هذه الختمة" : "Delete this khatma";
        final boolean armed = sure.equals(drop);
        View last = row(R.drawable.ic_bin, drop, armed ? (ar ? "اضغط ثانية للتأكيد" : "Press again") : "", ar ? "تمسح هذه الختمة وحدها، والباقي كما هو" : "Removes this one only; the others stay", false, false, () -> {
            if (!sure.equals(drop)) { sure = drop; render(drop); return; }
            sure = "";
            Khatma.end(this);
            render(null);
        });
        if (drop.equals(focusLabel)) first = last;
        return first;
    }

    /** a khatma for the home, or for one person; then its name and the names that share it */
    private void newKhatma() {
        final String[] kinds = {ar ? "ختمة البيت (توزيع على أهله)" : "Household khatma (shared out)", ar ? "ختمة لشخص واحد" : "A khatma for one person"};
        pick(ar ? "نوع الختمة" : "Kind of khatma", kinds, 0, i -> {
            final boolean mine = i == 1;
            TextSheet.ask(this, ar ? "ختمة جديدة" : "New khatma", new String[] {ar ? "اسم الختمة (اختياري)" : "A name for it (optional)", mine ? (ar ? "اسم القارئ" : "The reader") : (ar ? "الأسماء، بينها فاصلة" : "Names, separated by commas")}, new String[] {"", ""}, false, 200,
                    typed -> { if (Khatma.create(this, typed[0], typed[1], mine)) render(null); });
        });
    }

    private void credits(String[][] all) {
        for (String[] c : all) row(R.drawable.ic_h_info2, (ar ? "\u200F" : "") + c[ar ? 0 : 1], c[ar ? 2 : 3], c[ar ? 4 : 5], false, false, () -> { });
        if (!page.equals(CREDITS)) list.getChildAt(0).requestFocus();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (named) { named = false; render(page.equals("welcome") ? null : ar ? "اسمك في التحية" : "Your name in the greeting"); }
    }

    private FloatingCardsConfig.CardSpec moving;
    private FrameLayout moveLayer;
    private TextView moveHint;

    private void beginMove(FloatingCardsConfig.CardSpec card) {
        moving = card;
        moveLayer = new FrameLayout(this);
        moveLayer.setClickable(true);
        moveLayer.setBackgroundColor(0xBA071018);
        moveHint = t(25, Glass.TEXT, Fonts.medium(this));
        moveHint.setBackground(Glass.fill(0xAA18232D, px(40)));
        moveHint.setPadding(px(34), px(14), px(34), px(14));
        moveLayer.addView(moveHint, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL));
        root.addView(moveLayer, new FrameLayout.LayoutParams(-1, -1));
        updateMoveHint();
        FloatingCardsService.previewPosition(this, card);
    }

    private void updateMoveHint() {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) moveHint.getLayoutParams();
        lp.gravity = Gravity.CENTER_HORIZONTAL | (moving.yPct < 50 ? Gravity.BOTTOM : Gravity.TOP);
        lp.topMargin = lp.bottomMargin = px(48);
        moveHint.setLayoutParams(lp);
        moveHint.setText(ar ? "حرّك بالأسهم     ·     OK للحفظ     ·     رجوع للإلغاء"
                            : "Arrows to move     ·     OK to save     ·     Back to cancel");
    }

    private void endMove(boolean save) {
        if (moving == null) return;
        if (save) {
            FloatingCardsConfig latest = FloatingCardsConfig.load(this);
            if (latest.cards.isEmpty()) latest.cards.add(moving);
            for (FloatingCardsConfig.CardSpec card : latest.cards) {
                if (card.id.equals(moving.id)) {
                    card.xPct = moving.xPct;
                    card.yPct = moving.yPct;
                    break;
                }
            }
            FloatingCardsConfig.save(this, latest);
        }
        moving = null;
        root.removeView(moveLayer);
        moveLayer = null;
        moveHint = null;
        FloatingCardsService.endPosition(this);
        if (save) render(ar ? "موقع الكارت العائم" : "Floating card position");
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (moving == null) return super.dispatchKeyEvent(event);
        int code = event.getKeyCode();
        boolean up = event.getAction() == KeyEvent.ACTION_UP;
        int dx = 0, dy = 0;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: dx = -1; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dx = 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: dy = -1; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dy = 1; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (up && !event.isCanceled()) endMove(true);
                return true;
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE:
                if (up) endMove(false);
                return true;
            default: return super.dispatchKeyEvent(event);
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int step = event.getRepeatCount() >= 5 ? 3 : 1;
            int oldY = moving.yPct;
            moving.xPct = Math.max(0, Math.min(100, moving.xPct + dx * step));
            moving.yPct = Math.max(0, Math.min(100, moving.yPct + dy * step));
            if ((oldY < 50) != (moving.yPct < 50)) updateMoveHint();
            FloatingCardsService.movePreview();
        }
        return true;
    }

    @Override protected void onPause() {
        endMove(false);
        super.onPause();
    }

    private int ruleAt = -1;

    private void mutate(java.util.function.Consumer<MyRules.One> change) {
        java.util.List<MyRules.One> l = MyRules.all(this);
        if (ruleAt < 0 || ruleAt >= l.size()) return;
        change.accept(l.get(ruleAt));
        MyRules.save(this, l);
    }

    private void go(String p) { RemoteAccess.learner = null; page = p; render(null); }

    private void chooseApp(final int scan) {
        if (isFinishing() || isDestroyed()) return;
        java.util.Map<String, String> apps = Buttons.apps(this);
        final java.util.List<String> packages = new java.util.ArrayList<>(apps.keySet());
        String[] names = new String[packages.size() + 1];
        names[0] = ar ? "بدون" : "Nothing";
        for (int i = 0; i < packages.size(); i++) names[i + 1] = apps.get(packages.get(i));
        page = BUTTONS;
        pick(ar ? "ماذا يفتح هذا الزر؟" : "What should this button open?", names, packages.indexOf(Buttons.all(this).get(scan)) + 1,
                i -> Buttons.set(this, scan, i == 0 ? "" : packages.get(i - 1)));
    }

    @Override protected void onStop() { RemoteAccess.learner = null; super.onStop(); }
    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putBoolean("proven", proven); out.putInt("section", section); out.putString("opened", opened); out.putBoolean("inside", page.equals(SECTION)); }

    private String cardName(String key) {
        if (key.equals("weather")) return ar ? "طقس الأسبوع" : "Week's weather";
        if (key.equals("both")) return ar ? "الأذكار والطقس" : "Adhkar and weather";
        return ar ? "الأذكار" : "Adhkar";
    }

    @Override
    public void onBackPressed() {
        if (page.equals(PICK)) { page = pickBack; render(pickLabel); }
        else if (page.equals(ANGLES)) { page = METHOD; render(null); }
        else if (page.equals(OFFSETS)) { page = PLACE; render(ar ? "تعديل المواقيت" : "Adjust the times"); }
        else if (page.equals(PERMIT) || page.equals(DIAG) || page.equals(HELP) || page.equals(GUEST) || page.equals(ROUTINES) || page.equals(RECIPES) || page.equals(PANEL) || page.equals(KHATMA)) toSection();
        else if (page.equals(RULE)) { page = MYRULES; render(null); }
        else if (page.equals(MYRULES)) { page = RECIPES; render(ar ? "قواعدي" : "My rules"); }
        else if (page.equals(MSGS)) { page = PHONE; render(ar ? "رسائل البيت" : "House messages"); }
        else if (page.equals(CREDITS)) { page = ABOUT; render(ar ? "المصادر والتراخيص" : "Sources and licences"); }
        else if (page.equals(CREDITS_PHOTOS)) { page = CREDITS; render(ar ? "صور القراء" : "Reciters' photographs"); }
        else if (page.equals(CREDITS_LIBRARY)) { page = CREDITS; render(ar ? "مكتبة الصور والأصوات" : "Picture and sound library"); }
        else if (page.equals(FOUND) || page.equals(COUNTRIES)) { page = CITY; render(null); }
        else if (page.equals(REGIONS)) { page = COUNTRIES; render(null); }
        else if (page.equals(TOWNS)) { page = pickRegion == null ? COUNTRIES : REGIONS; render(null); }
        else if (page.equals(CITY) || page.equals(METHOD)) { page = PLACE; render(null); }
        else if (only) finish();
        else if (page.equals("profile")) { if (outside) finish(); else { page = PROFILES; render(null); } }
        else if (outside && page.equals(PARENT)) { page = "profile"; render(null); }
        else if (page.equals(LOCKED) || page.equals(PERMS)) { page = PARENT; render(null); }
        else if (page.equals(PERMUSER)) { page = PERMS; render(null); }
        else if (page.equals(PERMAPPS)) { page = appsBack; appsBack = PERMUSER; render(null); }
        else if (page.equals(EDITLIST)) { page = PROFILES; render(null); }
        else if (page.equals(EDITONE)) { sure = ""; page = EDITLIST; render(null); }
        else if (page.equals(SAVERST) || page.equals(SAVERREC)) toSection();
        else if (page.equals(SAVER)) { page = HOME; render(sectionName(SCREEN)); }
        else if (page.equals(RADIO) && radioDirect) toSection();
        else if (page.equals(RECITER) || page.equals(SURAH) || page.equals(RADIO)) { page = QURAN; render(null); }
        else if (page.equals(QURAN)) toSection();
        else if (page.equals("welcome")) { page = SECTION; render(ar ? "شاشة الترحيب" : "Welcome screen"); }
        else if (page.equals("hide")) { page = hideBack; render(ar ? "إظهار وإخفاء" : "Show or hide"); }
        else if (page.equals("floating")) { page = SECTION; render(ar ? "الكروت العائمة" : "Floating Cards"); }
        else if (page.equals("cardset")) { page = "shown"; render(ar ? "كروت الرئيسية" : "Home cards"); }
        else if (page.equals("look")) { page = CARDS; render(ar ? "الشكل" : "Look"); }
        else if (page.equals("shown")) { page = CARDS; render(ar ? "عناصر الشاشة" : "Screen elements"); }
        else if (page.equals("alertgen")) { PrayerAlarm.schedule(this); page = ALERT; render(ar ? "التنبيه" : "Notice"); }
        else if (page.equals("alertpre")) { page = ALERT; render(ar ? "تذكير قبل الأذان" : "Before the adhan"); }
        else if (page.equals("alertiq")) { page = ALERT; render(ar ? "تذكير الإقامة" : "Iqama reminder"); }
        else if (page.equals("alertsnd")) { page = ALERT; render(ar ? "الصوت" : "Sound"); }
        else if (page.equals("alertfive")) { page = ALERT; render(ar ? "الصلوات الخمس" : "The five prayers"); }
        else if (page.equals(ABOUT)) { page = HOME; render(sectionName(SECTION_NAMES.length - 1)); }
        else if (page.equals(WEATHER)) toSection();
        else if (page.equals(ALERT)) { PrayerAlarm.schedule(this); page = PLACE; render(ar ? "تنبيه الصلاة" : "Prayer Reminder"); }
        else if (page.equals(DHIKR)) { DhikrAlarm.schedule(this); toSection(); }
        else if (page.equals(SECTION)) { page = HOME; render(sectionName(section)); }
        else if (!page.equals(HOME)) toSection();
        else finish();
    }

    /** a result of the search: open its page with the focus on its row. Guarded pages are never opened this way, only their row */
    private void found(Intent data) {
        int k = data.getIntExtra("entry", -1);
        if (k < 0 || k >= SettingsIndex.ALL.length) return;
        SettingsIndex e = SettingsIndex.ALL[k];
        if (!proven && e.page.equals(PARENT)) { asManager(() -> found(data)); return; }   // the search is no way round the PIN
        section = e.section;
        opened = e.parent == null ? null : ar ? e.parent : e.parentEn;
        page = e.page;
        render(ar ? e.ar : e.en);
    }
}
