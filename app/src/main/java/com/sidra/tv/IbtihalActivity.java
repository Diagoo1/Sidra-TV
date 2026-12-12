package com.sidra.tv;

import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The ibtihalat: the library (the sheikhs, the person's lists, what is downloaded), a list of tracks, and the player on
 * the whole screen. While something plays, a small player sits at the bottom of the other two.
 */
public class IbtihalActivity extends AddonPage {
    private static final int LIBRARY = 0, TRACKS = 1, PLAYER = 2;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Bitmap> photos = new HashMap<>();
    /** a few at a time: the Quran library asks for dozens at once */
    private static final java.util.concurrent.ExecutorService FACES = java.util.concurrent.Executors.newFixedThreadPool(2);
    private final List<Runnable> rows = new ArrayList<>();
    List<Ibtihal.Sheikh> sheikhs;
    private int screen = LIBRARY, tab;
    /** what the list of tracks shows: a sheikh, a playlist by name, or (both null) what is downloaded */
    Ibtihal.Sheikh open;
    String openList;
    private LinearLayout dock;
    private View overlay;
    private FrameLayout drawer;
    private boolean drawerAdds;
    private String drawnKey = "";
    private TextView pList;
    // the full player's moving parts
    private TextView pTitle, pName, pNext, pTime, pAll, pPlay, pShuffle, pRepeat, dTitle, dName, dPlay;
    private SeekLine pBar;
    private ImageView pPhoto;
    private String shownKey = "";

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (screen == PLAYER) paintTime();
            main.postDelayed(this, 500);
        }
    };

    // what the Quran library does its own way
    String pageTitle() { return t("الابتهالات", "Ibtihalat"); }
    String peopleTab() { return t("الشيوخ", "Sheikhs"); }
    String listsKey() { return "ibtihal_lists"; }
    List<Ibtihal.Sheikh> read(android.content.Context app) throws IOException { return Ibtihal.load(app); }
    void underTabs() { }
    /** one more button at the head of a list of tracks, or null */
    View extraHead() { return null; }

    private Map<String, List<String>> lists() { return Ibtihal.lists(this, listsKey()); }
    private void saveLists(Map<String, List<String>> l) { Ibtihal.save(this, listsKey(), l); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        message(t("جارٍ التحميل…", "Loading…"), false);
        loadLibrary();
    }

    private void loadLibrary() {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            List<Ibtihal.Sheikh> got = null;
            try { got = read(app); } catch (IOException | RuntimeException ignored) { }
            final List<Ibtihal.Sheikh> s = got;
            main.post(() -> {
                if (isDestroyed()) return;
                if (s == null) { message(t("تعذّر تحميل المكتبة. تأكد من الإنترنت", "Could not load the library. Check the internet"), true); return; }
                sheikhs = s;
                library();
                if (getIntent().getBooleanExtra("player", false) && IbtihalPlayer.active()) player();
            });
        }).start();
    }

    private void message(String m, boolean retry) {
        column.removeAllViews();
        title(pageTitle(), m);
        if (!retry) return;
        TextView again = button(t("حاول مرة أخرى", "Try again"), false, () -> {
            message(t("جارٍ التحميل…", "Loading…"), false);
            loadLibrary();
        });
        add(again, px(420), px(80), 80);
        again.requestFocus();
    }

    // ---------- the library ----------

    void library() {
        screen = LIBRARY;
        column.removeAllViews();
        rows.clear();
        title(pageTitle(), null);
        LinearLayout tabs = row();
        String[] names = {peopleTab(), t("قوائمي", "My lists"), t("المنزّلة", "Downloaded")};
        View chosen = null;
        for (int i = 0; i < 3; i++) {
            final int n = i;
            TextView b = button(names[i], i == tab, () -> { tab = n; library(); });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(260), px(70));
            l.setMargins(px(10), 0, px(10), 0);
            tabs.addView(b, l);
            if (i == tab) chosen = b;
        }
        add(tabs, -1, -2, 28);
        View focus = chosen;
        if (tab == 0) underTabs();
        if (tab == 0) {
            View all = people();
            if (all.getTag() instanceof View) focus = (View) all.getTag();
            boolean fills = all instanceof FrameLayout;
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(fills ? -1 : -2, fills ? 0 : -2, fills ? 1f : 0f);
            al.topMargin = px(fills ? 8 : 20);
            column.addView(all, al);
        } else if (tab == 1) {
            Map<String, List<String>> lists = lists();
            if (lists.isEmpty()) add(text(t("لا توجد قوائم بعد. افتح شيخاً واضغط «أضف لقائمة» بجانب أي مقطع", "No lists yet. Open a sheikh and press “Add to a list” beside a track"), 27, 0xC8FFFFFF, Fonts.medium(this)), -2, -2, 150);
            int n = 0;
            for (Map.Entry<String, List<String>> e : lists.entrySet()) {
                if (n++ == 6) break;
                TextView b = button(e.getKey() + "  ·  " + L.digits(this, String.valueOf(e.getValue().size())), false, () -> {
                    open = null;
                    openList = e.getKey();
                    tracks();
                });
                add(b, px(900), px(84), n == 1 ? 50 : 16);
            }
        } else {
            open = null;
            openList = null;
            if (kept().isEmpty()) add(text(t("لم تنزّل شيئاً بعد", "Nothing downloaded yet"), 27, 0xC8FFFFFF, Fonts.medium(this)), -2, -2, 150);
            else {
                TextView b = button(L.digits(this, t("اعرض المنزّلة (" + kept().size() + ")", "Show downloaded (" + kept().size() + ")")), false, this::tracks);
                add(b, px(600), px(90), 80);
            }
        }
        docked();
        if (focus != null) focus.post(focus::requestFocus);
    }

    /** the sheikhs' cards; its tag is the one to put the remote on */
    View people() {
        return grid(330, 440, open != null ? open.id : "", this::card);
    }

    /** as many cards to a row as the screen holds, the rest below; its tag is the one to put the remote on */
    View grid(int w, int h, String chosen, java.util.function.Function<Ibtihal.Sheikh, View> make) {
        int columns = Math.max(1, (getResources().getDisplayMetrics().widthPixels - px(80)) / px(w + 24));
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, px(16), 0, px(30));
        grid.setClipChildren(false);
        LinearLayout line = null;
        View focus = null;
        for (int i = 0; i < sheikhs.size(); i++) {
            if (i % columns == 0) {
                line = row();
                line.setGravity(Gravity.START);
                grid.addView(line, new LinearLayout.LayoutParams(-2, -2));
            }
            final Ibtihal.Sheikh s = sheikhs.get(i);
            View card = make.apply(s);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(w), px(h));
            l.setMargins(px(12), px(12), px(12), px(12));
            line.addView(card, l);
            if (i == 0 || s.id.equals(chosen)) focus = card;
        }
        LinearLayout centred = new LinearLayout(this);
        centred.setGravity(Gravity.CENTER_HORIZONTAL);
        centred.setClipChildren(false);
        centred.addView(grid, new LinearLayout.LayoutParams(-2, -2));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(centred);
        View box = boxed(scroll);
        box.setTag(focus);
        return box;
    }

    private View card(Ibtihal.Sheikh s) {
        final GlassCard card = new GlassCard(this, px(40));
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(px(16), px(10), px(16), px(10));
        card.setFocusable(true);
        card.setClickable(true);
        card.addView(face(s, 298, 298, 24), new LinearLayout.LayoutParams(px(298), px(298)));
        final TextView name = text(s.name, 28, 0xFFFFFFFF, Fonts.bold(this));
        LinearLayout.LayoutParams n = new LinearLayout.LayoutParams(-1, -2);
        n.topMargin = px(16);
        card.addView(name, n);
        final TextView count = text(s.tracks.isEmpty() ? t("قريباً", "Soon") : t(s.tracks.size() + " مقطعاً", s.tracks.size() + " tracks"), 22, 0xC8FFFFFF, Fonts.medium(this));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
        cl.topMargin = px(8);
        card.addView(count, cl);
        Runnable paint = () -> {
            boolean f = card.hasFocus();
            SettingsLook.card(card, f);
            name.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            count.setTextColor(f ? SettingsLook.INK_SUB : 0xC8FFFFFF);
        };
        card.setOnFocusChangeListener((v, f) -> paint.run());
        card.setOnClickListener(v -> {
            open = s;
            openList = null;
            tracks();
        });
        paint.run();
        return card;
    }

    /** the sheikh's photograph, or his name set on a card where there is none */
    FrameLayout face(Ibtihal.Sheikh s, int w, int h, int radius) {
        FrameLayout f = new FrameLayout(this);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {0xFF2D5488, 0xFF122443});
        g.setCornerRadius(px(radius));
        f.setBackground(g);
        f.setClipToOutline(true);
        f.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(radius)); }
        });
        TextView name = text(s == null ? "" : s.name, Math.max(14, w / 8f), 0xFFFFFFFF, Fonts.bold(this));
        name.setPadding(px(w / 16f), 0, px(w / 16f), 0);
        f.addView(name, new FrameLayout.LayoutParams(-1, -1));
        ImageView picture = new ImageView(this);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        f.addView(picture, new FrameLayout.LayoutParams(-1, -1));
        if (s != null) photo(s, picture);
        return f;
    }

    private void photo(Ibtihal.Sheikh s, ImageView into) {
        into.setTag(s.id);
        Bitmap hit = photos.get(s.id);
        if (hit != null) { into.setImageBitmap(hit); return; }
        final android.content.Context app = getApplicationContext();
        FACES.execute(() -> {
            final Bitmap b = Ibtihal.photo(app, s);
            if (b != null) main.post(() -> {
                photos.put(s.id, b);
                if (s.id.equals(into.getTag())) into.setImageBitmap(b);
            });
        });
    }

    private Ibtihal.Sheikh sheikh(String id) {
        if (sheikhs != null) for (Ibtihal.Sheikh s : sheikhs) if (s.id.equals(id)) return s;
        return null;
    }

    List<Ibtihal.Track> kept() {
        List<Ibtihal.Track> out = new ArrayList<>();
        for (Ibtihal.Sheikh s : sheikhs) for (Ibtihal.Track r : s.tracks) if (Ibtihal.has(this, r)) out.add(r);
        return out;
    }

    // ---------- a list of tracks ----------

    private List<Ibtihal.Track> shownTracks() {
        if (open != null) return open.tracks;
        if (openList == null) return kept();
        List<Ibtihal.Track> out = new ArrayList<>();
        List<String> keys = lists().get(openList);
        if (keys != null) for (String k : keys) for (Ibtihal.Sheikh s : sheikhs) for (Ibtihal.Track r : s.tracks) if (r.key().equals(k)) out.add(r);
        return out;
    }

    void tracks() {
        screen = TRACKS;
        column.removeAllViews();
        rows.clear();
        final List<Ibtihal.Track> list = shownTracks();
        add(text(open != null ? open.name : openList != null ? openList : t("المنزّلة", "Downloaded"), 46, 0xFFFFFFFF, Fonts.bold(this)), -2, -2, 40);
        View first = null;
        if (list.isEmpty()) {
            add(text(t("لا توجد تسجيلات هنا بعد. ستظهر أول ما تُضاف إلى المكتبة", "No recordings here yet. They appear as soon as they are added to the library"), 28, 0xC8FFFFFF, Fonts.medium(this)), -2, -2, 200);
            TextView back = button(t("رجوع", "Back"), false, this::library);
            add(back, px(300), px(80), 60);
            first = back;
        } else {
            LinearLayout head = row();
            TextView all = button(t("تشغيل الكل", "Play all"), false, () -> {
                IbtihalPlayer.play(this, list, 0);
                main.postDelayed(this::docked, 300);
            });
            head.addView(all, new LinearLayout.LayoutParams(px(300), px(72)));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(300), px(72));
            l.setMarginStart(px(18));
            if (openList == null) head.addView(button(t("تنزيل الكل", "Download all"), false, () -> askDownload(list)), l);
            else head.addView(button(t("حذف القائمة", "Delete the list"), false, () -> {
                Map<String, List<String>> lists = lists();
                lists.remove(openList);
                saveLists(lists);
                openList = null;
                library();
            }), l);
            View more = extraHead();
            if (more != null) {
                LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-2, px(72));
                ml.setMarginStart(px(18));
                head.addView(more, ml);
            }
            add(head, -1, -2, 22);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(0, px(10), 0, px(30));
            box.setClipChildren(false);
            String under = "";
            for (int i = 0; i < list.size(); i++) {
                final int n = i;
                final Ibtihal.Track r = list.get(i);
                if (openList == null && !r.section.equals(under)) {
                    under = r.section;
                    LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
                    hl.topMargin = px(34);
                    hl.bottomMargin = px(8);
                    box.addView(text(under, 30, 0xFFFFFFFF, Fonts.bold(this)), hl);
                }
                LinearLayout line = row();
                // a press on the track that is already playing opens the player on the whole screen
                final TextView name = button("", false, () -> {
                    if (isPlaying(r)) { player(); return; }
                    IbtihalPlayer.play(this, list, n);
                    main.postDelayed(this::docked, 300);
                });
                name.setTextSize(TypedValue.COMPLEX_UNIT_PX, (25 * u) * Fonts.k);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                line.addView(name, new LinearLayout.LayoutParams(px(1010), px(74)));
                TextView second = button(openList == null ? t("أضف لقائمة", "Add to a list") : t("أزل من القائمة", "Remove"), false, () -> {
                    if (openList == null) addToList(r);
                    else {
                        Map<String, List<String>> lists = lists();
                        List<String> keys = lists.get(openList);
                        if (keys != null) keys.remove(r.key());
                        saveLists(lists);
                        tracks();
                    }
                });
                final TextView third = button("", false, () -> {
                    if (Ibtihal.has(this, r)) {
                        if (Ibtihal.file(this, r).delete()) Toast.makeText(this, t("حُذف من التلفزيون", "Removed from the TV"), Toast.LENGTH_SHORT).show();
                        paintRows();
                    } else askDownload(java.util.Collections.singletonList(r));
                });
                for (TextView b : new TextView[] {second, third}) {
                    b.setTextSize(TypedValue.COMPLEX_UNIT_PX, (22 * u) * Fonts.k);
                    b.setPadding(px(8), 0, px(8), px(4));
                    LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(px(230), px(74));
                    bl.setMarginStart(px(14));
                    line.addView(b, bl);
                }
                rows.add(() -> {
                    boolean playing = isPlaying(r);
                    Integer coming = Ibtihal.progress(r);
                    String who = open == null ? "  ·  " + r.sheikhName : "";
                    name.setText(L.digits(this, (playing ? t("▸ ", "▸ ") : "") + r.title + who));
                    name.setTag(playing);
                    paint(name, name.hasFocus(), playing);
                    third.setText(coming != null ? (coming < 0 ? t("في الانتظار", "Waiting") : L.digits(this, coming + "٪")) : Ibtihal.has(this, r) ? t("على الجهاز · حذف", "On the TV · remove") : t("أونلاين · تنزيل", "Online · download"));
                });
                LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, -2);
                ll.topMargin = px(12);
                box.addView(line, ll);
                if (first == null || isPlaying(r)) first = name;   // back from the player, the same row is under the hand
            }
            ScrollView scroll = new ScrollView(this);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.addView(box);
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 0, 1f);
            sl.topMargin = px(12);
            column.addView(boxed(scroll), sl);
            paintRows();
        }
        docked();
        if (first != null) first.post(first::requestFocus);
    }

    private static boolean isPlaying(Ibtihal.Track r) {
        Ibtihal.Track now = IbtihalPlayer.current();
        return IbtihalPlayer.active() && now != null && now.key().equals(r.key());
    }

    private void paintRows() {
        for (Runnable r : rows) r.run();
    }

    // ---------- downloading: the size first, then yes ----------

    void askDownload(List<Ibtihal.Track> tracks) {
        final List<Ibtihal.Track> want = new ArrayList<>();
        for (Ibtihal.Track r : tracks) if (!Ibtihal.has(this, r)) want.add(r);
        if (want.isEmpty()) {
            Toast.makeText(this, t("كلها على الجهاز", "All of it is on the TV already"), Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, t("جارٍ حساب الحجم…", "Working out the size…"), Toast.LENGTH_SHORT).show();
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            final long bytes = Ibtihal.size(app, want);
            main.post(() -> {
                if (isDestroyed() || isFinishing() || overlay != null) return;
                if (bytes == 0) {
                    Toast.makeText(this, t("تعذّر معرفة الحجم. تأكد من الإنترنت", "Could not tell the size. Check the internet"), Toast.LENGTH_LONG).show();
                    return;
                }
                long mb = Math.max(1, bytes >> 20), free = getFilesDir().getUsableSpace() >> 20;
                String size = mb >= 1024 ? String.format(java.util.Locale.US, "%.1f", mb / 1024f) + t(" جيجا", " GB") : mb + t(" ميجا", " MB");
                String room = free >= 1024 ? String.format(java.util.Locale.US, "%.1f", free / 1024f) + t(" جيجا", " GB") : free + t(" ميجا", " MB");
                if (mb + 300 > free) {
                    confirm(L.digits(this, t("المساحة لا تكفي: يحتاج " + size + " والفارغ " + room, "Not enough room: needs " + size + ", free " + room)), null, null, t("حسناً", "OK"));
                    return;
                }
                confirm(L.digits(this, (want.size() == 1 ? want.get(0).title : t(want.size() + " ملف", want.size() + " files")) + t("\nالحجم حوالي " + size + "\nالفارغ على الجهاز " + room, "\nAbout " + size + "\n" + room + " free")),
                        t("نزّل", "Download"), () -> { for (Ibtihal.Track r : want) Ibtihal.download(this, r); }, t("إلغاء", "Cancel"));
            });
        }).start();
    }

    /** a question on a sheet: one button that does it (none if null), one that only closes */
    void confirm(String question, String yes, Runnable does, String no) {
        closeDrawer();
        final View from = getCurrentFocus();
        LinearLayout box = sheet(question, from);
        View first = null;
        if (yes != null) {
            TextView b = button(yes, false, () -> { closeSheet(); does.run(); });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(560), px(74));
            l.topMargin = px(30);
            box.addView(b, l);
            first = b;
        }
        TextView b = button(no, false, this::closeSheet);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(560), px(74));
        l.topMargin = px(14);
        box.addView(b, l);
        View go = first != null ? first : b;
        go.post(go::requestFocus);
    }

    // ---------- adding to a playlist ----------

    private void addToList(Ibtihal.Track r) {
        final View from = getCurrentFocus();
        LinearLayout box = sheet(t("أضف إلى قائمة", "Add to a list"), from);
        View first = null;
        int n = 0;
        for (String name : lists().keySet()) {
            if (n++ == 5) break;
            TextView b = button(name, false, () -> put(name, r, from));
            first = first == null ? b : first;
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(560), px(72));
            l.topMargin = px(14);
            box.addView(b, l);
        }
        final EditText name = new EditText(this);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.setSingleLine(true);
        name.setText(L.digits(this, t("قائمتي ", "My list ") + (lists().size() + 1)));
        name.setTextColor(0xFFFFFFFF);
        name.setTextSize(TypedValue.COMPLEX_UNIT_PX, (28 * u) * Fonts.k);
        name.setGravity(Gravity.CENTER);
        name.setBackground(Glass.fill(0x26FFFFFF, px(30)));
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(px(560), px(72));
        el.topMargin = px(30);
        box.addView(name, el);
        TextView make = button(t("أنشئ قائمة بهذا الاسم", "Make a list with this name"), false, () -> {
            String s = name.getText().toString().trim();
            if (!s.isEmpty()) put(s, r, from);
        });
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(px(560), px(72));
        ml.topMargin = px(14);
        box.addView(make, ml);
        View go = first == null ? make : first;
        go.post(go::requestFocus);
    }

    /** a sheet of glass over the page; what is under it cannot be reached until it goes */
    private LinearLayout sheet(String heading, View from) {
        ViewGroup root = (ViewGroup) column.getParent();
        FrameLayout shade = new FrameLayout(this);
        shade.setBackgroundColor(0xCC0A1224);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(px(50), px(40), px(50), px(44));
        box.setBackground(Glass.fill(0x33FFFFFF, px(44)));
        box.addView(text(heading, 36, 0xFFFFFFFF, Fonts.bold(this)));
        shade.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        column.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        overlay = shade;
        shade.setTag(from);
        return box;
    }

    private void closeSheet() {
        if (overlay == null) return;
        View from = (View) overlay.getTag();
        ((ViewGroup) overlay.getParent()).removeView(overlay);
        overlay = null;
        column.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (from != null) from.requestFocus();
    }

    private void put(String list, Ibtihal.Track r, View from) {
        Map<String, List<String>> lists = lists();
        List<String> keys = lists.get(list);
        if (keys == null) lists.put(list, keys = new ArrayList<>());
        if (!keys.contains(r.key())) keys.add(r.key());
        saveLists(lists);
        closeSheet();
        Toast.makeText(this, t("أضيف إلى ", "Added to ") + list, Toast.LENGTH_SHORT).show();
    }

    // ---------- the small player ----------

    private void docked() {
        if (dock != null && dock.getParent() != null) column.removeView(dock);
        dock = null;
        Ibtihal.Track now = IbtihalPlayer.current();
        if (screen == PLAYER || !IbtihalPlayer.active() || now == null) return;
        dock = row();
        dock.setBackground(Glass.fill(0x33FFFFFF, px(48)));
        dock.setPadding(px(18), px(12), px(18), px(12));
        dock.addView(face(sheikh(now.sheikh), 76, 76, 38), new LinearLayout.LayoutParams(px(76), px(76)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        dTitle = text("", 25, 0xFFFFFFFF, Fonts.bold(this));
        dTitle.setSingleLine(true);
        dTitle.setEllipsize(TextUtils.TruncateAt.END);
        dTitle.setGravity(Gravity.START);
        dName = text("", 20, 0xC8FFFFFF, Fonts.medium(this));
        dName.setGravity(Gravity.START);
        words.addView(dTitle, new LinearLayout.LayoutParams(-1, -2));
        words.addView(dName, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(px(520), -2);
        wl.setMarginStart(px(22));
        dock.addView(words, wl);
        dock.addView(new EqBars(this, 6, 0xFFFFFFFF), new LinearLayout.LayoutParams(px(70), px(44)));
        dPlay = button("", false, IbtihalPlayer::toggle);
        TextView[] controls = {button(t("السابق", "Previous"), false, IbtihalPlayer::previous), dPlay,
                button(t("التالي", "Next"), false, IbtihalPlayer::next), button(t("تكبير", "Expand"), false, this::player)};
        for (TextView b : controls) {
            b.setTextSize(TypedValue.COMPLEX_UNIT_PX, (22 * u) * Fonts.k);
            b.setPadding(px(6), 0, px(6), px(4));
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(160), px(66));
            l.setMarginStart(px(14));
            dock.addView(b, l);
        }
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.topMargin = px(10);
        l.bottomMargin = px(22);
        column.addView(dock, l);
        paintPlaying();
    }

    // ---------- the player on the whole screen ----------

    /** the photograph on one side; the words, the line and the buttons on the other, with room between them */
    private void player() {
        Ibtihal.Track now = IbtihalPlayer.current();
        if (now == null) return;
        screen = PLAYER;
        shownKey = "";
        rows.clear();
        column.removeAllViews();
        dock = null;
        FrameLayout stage = new FrameLayout(this);
        stage.setLayoutDirection(L.dir(this));
        stage.setClipChildren(false);

        TextView small = button(t("تصغير", "Minimise"), false, this::smaller);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(px(220), px(66), Gravity.TOP | Gravity.START);
        tl.setMargins(px(100), px(56), px(100), 0);
        stage.addView(small, tl);
        pList = button(t("قائمة التشغيل", "Playlist"), false, this::openDrawer);
        FrameLayout.LayoutParams ql = new FrameLayout.LayoutParams(px(300), px(66), Gravity.TOP | Gravity.END);
        ql.setMargins(px(100), px(56), px(100), 0);
        stage.addView(pList, ql);

        LinearLayout middle = row();
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(Glass.fill(0x26FFFFFF, px(60)));
        FrameLayout photoBox = face(sheikh(now.sheikh), 540, 540, 46);
        pPhoto = (ImageView) photoBox.getChildAt(1);
        frame.addView(photoBox, new FrameLayout.LayoutParams(px(540), px(540), Gravity.CENTER));
        middle.addView(frame, new LinearLayout.LayoutParams(px(572), px(572)));

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        side.setClipChildren(false);
        side.setClipToPadding(false);
        pTitle = text("", 52, 0xFFFFFFFF, Fonts.bold(this));
        pTitle.setMaxLines(2);
        pTitle.setEllipsize(TextUtils.TruncateAt.END);
        side.addView(pTitle, new LinearLayout.LayoutParams(-1, -2));
        pName = text("", 28, 0xC8FFFFFF, Fonts.medium(this));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2);
        nl.topMargin = px(20);
        side.addView(pName, nl);
        LinearLayout.LayoutParams eq = new LinearLayout.LayoutParams(px(520), px(46));
        eq.topMargin = px(40);
        side.addView(new EqBars(this, 28, 0xB3FFFFFF), eq);
        pBar = new SeekLine(this, u);
        LinearLayout.LayoutParams bar = new LinearLayout.LayoutParams(-1, px(96));
        bar.topMargin = px(20);
        side.addView(pBar, bar);
        LinearLayout time = row();
        time.setPadding(px(40), 0, px(40), 0);
        pTime = text("", 22, 0xD9FFFFFF, Fonts.medium(this));
        pTime.setGravity(Gravity.START);
        pAll = text("", 22, 0xD9FFFFFF, Fonts.medium(this));
        pAll.setGravity(Gravity.END);
        time.addView(pTime, new LinearLayout.LayoutParams(0, -2, 1f));
        time.addView(pAll, new LinearLayout.LayoutParams(0, -2, 1f));
        side.addView(time, new LinearLayout.LayoutParams(-1, -2));

        pPlay = button("", false, IbtihalPlayer::toggle);
        pPlay.setTextSize(TypedValue.COMPLEX_UNIT_PX, (30 * u) * Fonts.k);
        LinearLayout main3 = row();
        TextView[] three = {button(t("السابق", "Previous"), false, IbtihalPlayer::previous), pPlay, button(t("التالي", "Next"), false, IbtihalPlayer::next)};
        for (TextView b : three) {
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(b == pPlay ? 330 : 240), px(b == pPlay ? 94 : 80));
            l.setMargins(px(14), 0, px(14), 0);
            main3.addView(b, l);
        }
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, -2);
        ml.topMargin = px(38);
        side.addView(main3, ml);
        pShuffle = button("", false, () -> { IbtihalPlayer.shuffle = !IbtihalPlayer.shuffle; paintPlaying(); });
        pRepeat = button("", false, () -> { IbtihalPlayer.repeat = (IbtihalPlayer.repeat + 1) % 4; paintPlaying(); });
        LinearLayout two = row();
        for (TextView b : new TextView[] {pShuffle, pRepeat}) {
            b.setTextSize(TypedValue.COMPLEX_UNIT_PX, (22 * u) * Fonts.k);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(260), px(62));
            l.setMargins(px(12), 0, px(12), 0);
            two.addView(b, l);
        }
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-1, -2);
        wl.topMargin = px(30);
        side.addView(two, wl);

        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(px(980), -2);
        sl.setMarginStart(px(120));
        middle.addView(side, sl);
        FrameLayout.LayoutParams md = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        md.topMargin = px(40);
        stage.addView(middle, md);

        pNext = text("", 23, 0xA8FFFFFF, Fonts.medium(this));
        pNext.setSingleLine(true);
        pNext.setEllipsize(TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams xl = new FrameLayout.LayoutParams(px(1400), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        xl.bottomMargin = px(48);
        stage.addView(pNext, xl);

        column.addView(stage, new LinearLayout.LayoutParams(-1, -1));
        paintPlaying();
        paintTime();
        pPlay.post(pPlay::requestFocus);
    }

    // ---------- the playlist, drawn in from the side ----------

    private void openDrawer() {
        if (drawer != null) return;
        ViewGroup root = (ViewGroup) column.getParent();
        FrameLayout shade = new FrameLayout(this);
        shade.setLayoutDirection(L.dir(this));
        shade.setBackgroundColor(0x800A1224);
        shade.setOnClickListener(v -> closeDrawer());
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(px(34), px(40), px(34), px(30));
        panel.setBackground(Glass.fill(0xF21A2947, px(48)));
        panel.setClickable(true);
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(px(760), -1, Gravity.END);
        l.setMargins(px(24), px(24), px(24), px(24));
        shade.addView(panel, l);
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        column.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        drawer = shade;
        drawerAdds = false;
        fillDrawer(-1);
        float away = L.dir(this) == View.LAYOUT_DIRECTION_RTL ? -px(800) : px(800);
        shade.setAlpha(0f);
        shade.animate().alpha(1f).setDuration(220).start();
        panel.setTranslationX(away);
        panel.animate().translationX(0).setDuration(320).setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f)).start();
    }

    private void closeDrawer() {
        final FrameLayout shade = drawer;
        if (shade == null) return;
        drawer = null;
        column.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (pList != null) pList.requestFocus();
        View panel = shade.getChildAt(0);
        float away = L.dir(this) == View.LAYOUT_DIRECTION_RTL ? -px(800) : px(800);
        panel.animate().translationX(away).setDuration(220).start();
        shade.animate().alpha(0f).setDuration(240).withEndAction(() -> ((ViewGroup) shade.getParent()).removeView(shade)).start();
    }

    /** what is in the list now, or what can be added to it; 'row' is the line to put the focus back on, -1 for the one playing */
    private void fillDrawer(int row) {
        if (drawer == null) return;
        LinearLayout panel = (LinearLayout) drawer.getChildAt(0);
        panel.removeAllViews();
        panel.addView(text(t("قائمة التشغيل", "Playlist"), 36, 0xFFFFFFFF, Fonts.bold(this)));
        final List<Ibtihal.Track> queue = IbtihalPlayer.queued();
        Ibtihal.Track now = IbtihalPlayer.current();
        drawnKey = now == null ? "" : now.key();
        LinearLayout tabs = row();
        TextView in = button(L.digits(this, t("في القائمة (", "In the list (") + queue.size() + ")"), !drawerAdds, () -> { drawerAdds = false; fillDrawer(-1); });
        TextView more = button(t("أضف مقاطع", "Add tracks"), drawerAdds, () -> { drawerAdds = true; fillDrawer(0); });
        for (TextView b : new TextView[] {in, more}) {
            b.setTextSize(TypedValue.COMPLEX_UNIT_PX, (23 * u) * Fonts.k);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, px(62), 1f);
            l.setMargins(px(8), 0, px(8), 0);
            tabs.addView(b, l);
        }
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
        tl.topMargin = px(24);
        panel.addView(tabs, tl);

        List<Ibtihal.Track> shown = queue;
        if (drawerAdds) {
            shown = new ArrayList<>();
            java.util.Set<String> have = new java.util.HashSet<>();
            for (Ibtihal.Track r : queue) have.add(r.key());
            Ibtihal.Sheikh s = now == null ? null : sheikh(now.sheikh);
            if (s != null) for (Ibtihal.Track r : s.tracks) if (!have.contains(r.key())) shown.add(r);
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, px(6), 0, px(10));
        final int want = Math.min(row >= 0 ? row : drawerAdds ? 0 : IbtihalPlayer.index(), shown.size() - 1);
        View focus = null;
        for (int i = 0; i < shown.size(); i++) {
            final int n = i;
            final Ibtihal.Track r = shown.get(i);
            final boolean playing = !drawerAdds && i == IbtihalPlayer.index();
            Runnable add = () -> { IbtihalPlayer.append(r); fillDrawer(n); };
            LinearLayout line = row();
            TextView name = button(L.digits(this, (playing ? "▸ " : "") + r.title), playing, drawerAdds ? add : () -> { IbtihalPlayer.jump(n); fillDrawer(n); });
            name.setTextSize(TypedValue.COMPLEX_UNIT_PX, (22 * u) * Fonts.k);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setPadding(px(22), 0, px(22), px(4));
            line.addView(name, new LinearLayout.LayoutParams(0, px(66), 1f));
            TextView act = button(drawerAdds ? t("أضف", "Add") : t("حذف", "Remove"), false, drawerAdds ? add : () -> {
                if (!IbtihalPlayer.remove(n)) Toast.makeText(this, t("هذا آخر مقطع في القائمة", "This is the last one in the list"), Toast.LENGTH_SHORT).show();
                else fillDrawer(n);
            });
            act.setTextSize(TypedValue.COMPLEX_UNIT_PX, (21 * u) * Fonts.k);
            act.setPadding(px(6), 0, px(6), px(4));
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(px(130), px(66));
            al.setMarginStart(px(10));
            line.addView(act, al);
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, -2);
            ll.topMargin = px(10);
            box.addView(line, ll);
            if (i == want) focus = name;
        }
        if (shown.isEmpty()) box.addView(text(t("كل مقاطع الشيخ في القائمة", "All of this sheikh's tracks are in the list"), 24, 0xC8FFFFFF, Fonts.medium(this)), new LinearLayout.LayoutParams(-1, px(160)));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(box);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 0, 1f);
        sl.topMargin = px(14);
        panel.addView(scroll, sl);
        TextView keep = button(t("احفظها في قوائمي", "Save to my lists"), false, () -> {
            Map<String, List<String>> lists = lists();
            String title = L.digits(this, t("قائمتي ", "My list ") + (lists.size() + 1));
            for (int k = lists.size() + 2; lists.containsKey(title); k++) title = L.digits(this, t("قائمتي ", "My list ") + k);
            List<String> keys = new ArrayList<>();
            for (Ibtihal.Track r : IbtihalPlayer.queued()) keys.add(r.key());
            lists.put(title, keys);
            saveLists(lists);
            Toast.makeText(this, t("حُفظت باسم ", "Saved as ") + title, Toast.LENGTH_SHORT).show();
        });
        keep.setTextSize(TypedValue.COMPLEX_UNIT_PX, (23 * u) * Fonts.k);
        LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(-1, px(68));
        kl.topMargin = px(16);
        panel.addView(keep, kl);
        View go = focus != null ? focus : more;
        go.post(go::requestFocus);
    }

    private void smaller() {
        if (open == null && openList == null && tab == 0) library();
        else tracks();
    }

    /** whatever shows what is playing */
    private void paintPlaying() {
        Ibtihal.Track now = IbtihalPlayer.current();
        if (now == null || !IbtihalPlayer.active()) return;
        String state = IbtihalPlayer.failed ? t("تعذّر التشغيل", "Could not play") : !IbtihalPlayer.ready && !IbtihalPlayer.paused ? t("جارٍ التحميل…", "Loading…") : now.sheikhName;
        String playLabel = IbtihalPlayer.paused ? t("تشغيل", "Play") : t("إيقاف", "Pause");
        if (screen == PLAYER) {
            pTitle.setText(L.digits(this, now.title));
            pName.setText(state);
            Ibtihal.Track then = IbtihalPlayer.upcoming();
            pNext.setText(then == null ? "" : L.digits(this, t("التالي: ", "Next: ") + then.title));
            pPlay.setText(playLabel);
            pShuffle.setText(IbtihalPlayer.shuffle ? t("عشوائي: نعم", "Shuffle: on") : t("عشوائي: لا", "Shuffle: off"));
            pShuffle.setTag(IbtihalPlayer.shuffle);
            paint(pShuffle, pShuffle.hasFocus(), IbtihalPlayer.shuffle);
            String[] modes = ar ? new String[] {"متتابع", "تكرار الكل", "تكرار المقطع", "مقطع واحد"} : new String[] {"In order", "Repeat all", "Repeat one", "Just one"};
            pRepeat.setText(modes[IbtihalPlayer.repeat]);
            if (!shownKey.equals(now.key())) {
                shownKey = now.key();
                Ibtihal.Sheikh s = sheikh(now.sheikh);
                pPhoto.setImageDrawable(null);
                if (s != null) {
                    ((TextView) ((ViewGroup) pPhoto.getParent()).getChildAt(0)).setText(s.name);
                    photo(s, pPhoto);
                }
            }
        } else if (dock != null) {
            dTitle.setText(L.digits(this, now.title));
            dName.setText(state);
            dPlay.setText(playLabel);
        }
    }

    private static String clock(int millis) {
        int s = millis / 1000;
        return s >= 3600 ? String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private void paintTime() {
        int all = IbtihalPlayer.length(), now = IbtihalPlayer.position();
        pBar.set(now, all);
        pTime.setText(L.digits(this, clock(pBar.shown())));
        pAll.setText(L.digits(this, clock(all)));
    }

    @Override protected void onResume() {
        super.onResume();
        IbtihalPlayer.watcher = () -> main.post(() -> {
            if (isDestroyed() || sheikhs == null) return;
            Ibtihal.Track playing = IbtihalPlayer.current();
            if (drawer != null && IbtihalPlayer.active() && playing != null && !playing.key().equals(drawnKey)) fillDrawer(-1);
            if (!IbtihalPlayer.active()) {
                closeDrawer();
                if (screen == PLAYER) smaller();
                else if (dock != null) docked();
            } else paintPlaying();
            paintRows();
        });
        Ibtihal.watcher = () -> {
            paintRows();
            if (Ibtihal.failed) {
                Ibtihal.failed = false;
                Toast.makeText(this, t("تعذّر التنزيل. تأكد من الإنترنت والمساحة", "Download failed. Check the internet and the room left"), Toast.LENGTH_LONG).show();
            }
        };
        tick.run();
    }

    @Override protected void onPause() {
        IbtihalPlayer.watcher = null;
        Ibtihal.watcher = null;
        main.removeCallbacks(tick);
        super.onPause();
    }

    /** where the remote was before it jumped to the small player */
    private View before;

    /**
     * The small player without scrolling to it: Left or Right past the end of a row jumps to it, Up goes back to
     * where you were. Menu opens the whole player.
     */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        int key = e.getKeyCode();
        boolean down = e.getAction() == android.view.KeyEvent.ACTION_DOWN;
        if (overlay == null && drawer == null && screen != PLAYER && IbtihalPlayer.active()) {
            if (key == android.view.KeyEvent.KEYCODE_MENU) {
                if (!down) player();
                return true;
            }
            View f = getCurrentFocus();
            if (dock != null && f != null) {
                boolean docked = f.getParent() == dock;
                if (docked && key == android.view.KeyEvent.KEYCODE_DPAD_UP && before != null && before.isAttachedToWindow()) {
                    if (down) before.requestFocus();
                    return true;
                }
                int to = key == android.view.KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : key == android.view.KeyEvent.KEYCODE_DPAD_RIGHT ? View.FOCUS_RIGHT : 0;
                if (!docked && to != 0 && android.view.FocusFinder.getInstance().findNextFocus((android.view.ViewGroup) column, f, to) == null) {
                    if (down) { before = f; dPlay.requestFocus(); }
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(e);
    }

    @Override public void onBackPressed() {
        if (overlay != null) closeSheet();
        else if (drawer != null) closeDrawer();
        else if (screen == PLAYER) smaller();
        else if (screen == TRACKS) library();
        else super.onBackPressed();
    }
}
