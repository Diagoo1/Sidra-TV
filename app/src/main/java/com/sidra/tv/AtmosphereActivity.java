package com.sidra.tv;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** «أجواء حية»: the atmospheres, each with its picture, and what is allowed to follow them. */
public class AtmosphereActivity extends AddonPage {
    private Backdrop photo;
    private String focus = "master";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        android.view.ViewGroup root = (android.view.ViewGroup) column.getParent();
        for (int i = 0; i < root.getChildCount(); i++)
            if (root.getChildAt(i) instanceof SettingsLook.BlurBg) photo = ((SettingsLook.BlurBg) root.getChildAt(i)).photo();
        show(null);
    }

    private void show(String said) {
        View had = getCurrentFocus();
        if (had != null && had.getTag() instanceof String) focus = (String) had.getTag();
        column.removeAllViews();
        final boolean on = Atmosphere.on(this);
        final String now = Atmosphere.now(this), picked = Prefs.get(this, "atmo_now", "");

        space(1);
        title(t("أجواء حية", "Atmosphere"), said != null ? said : !on ? t("متوقفة: كل حاجة على اختيارك", "Off: everything is as you chose it")
                : t("الجو الآن: ", "Now: ") + Atmosphere.name(this, now) + (picked.isEmpty() ? t("  ·  تلقائي", "  ·  automatic") : t("  ·  باختيارك", "  ·  your pick")));

        // a depth scene is its own picture and clock: an atmosphere never changes it. Said here, with the way to stop it
        final boolean deep = DepthScenes.active(this, DepthScenes.HOME) != null || DepthScenes.active(this, DepthScenes.SAVER) != null;
        if (deep) {
            add(text(t("مشهد عمق شغّال: صورته وساعته ما بتتغيرش بالأجواء. الأجواء بتشتغل معاه في الصوت والألوان والإضاءة بس. لو عايز صور الأجواء، وقّف المشهد",
                    "A depth scene is on: its picture and clock are never changed by an atmosphere. The atmosphere still works with it for sound, colours and lighting. For the atmosphere's pictures, stop the scene"), 21, 0xFFFFFFFF, Fonts.medium(this)), -2, -2, 14);
        }
        LinearLayout moods = row();
        for (int i = 0; i < Atmosphere.IDS.length; i++) moods.addView(mood(Atmosphere.IDS[i], on && Atmosphere.IDS[i].equals(now)), gap(190, 270, 7));
        add(moods, -1, -2, 40);
        add(text(t("اضغط على جو علشان تعاينه، وتاني علشان يرجع تلقائي. ضغطة مطوّلة تغيّر صوره من ألبوماتك",
                "Press to try an atmosphere, again for automatic. Hold to give it photos from your sets"), 21, 0xB0FFFFFF, Fonts.medium(this)), -2, -2, 22);

        LinearLayout parts = row();
        if (deep) part(parts, "stopdeep", R.drawable.ic_image, t("مشهد العمق", "Depth scene"), true, t("اضغط للإيقاف", "Press to stop"), () -> {
            Prefs.put(this, "depth_home", "");
            Prefs.put(this, "depth_saver", "");
            Prefs.bump(this);
            recreateLook();
        });
        part(parts, "master", R.drawable.ic_shapes, t("أجواء حية", "Atmosphere"), on, () -> flip("atmo"));
        part(parts, "bg", R.drawable.ic_image, t("الخلفية", "Background"), Backdrop.followsTime(this), () -> flip("bg_time"));
        part(parts, "glass", R.drawable.ic_tune, t("لون الزجاج", "Glass colour"), Prefs.get(this, "atmo_glass", "0").equals("1"), () -> flip("atmo_glass"));
        part(parts, "dim", R.drawable.ic_sun, t("الإضاءة", "Lighting"), Prefs.get(this, "atmo_dim", "0").equals("1"), () -> {
            if (!android.provider.Settings.canDrawOverlays(this)) { show(t("الإضاءة محتاجة صلاحية «الظهور فوق التطبيقات»، من صلّحها", "Lighting needs Display over apps; see Fix it")); return; }
            flip("atmo_dim");
        });
        part(parts, "accent", R.drawable.ic_heart, t("لون التمييز", "Accent"), Prefs.get(this, "atmo_accent", "0").equals("1"), () -> flip("atmo_accent"));
        part(parts, "weather", R.drawable.ic_globe, t("الطقس", "Weather"), Prefs.get(this, "atmo_weather", "0").equals("1"), () -> flip("atmo_weather"));
        part(parts, "sound", R.drawable.ic_volume, t("صوت الطبيعة", "Nature sound"), Prefs.get(this, "atmo_sound", "0").equals("1"), () -> flip("atmo_sound"));
        final String hours = Prefs.get(this, "atmo_mine_time", "");
        part(parts, "hours", R.drawable.ic_clock, t("موعد «جوّي»", "My hours"), !hours.isEmpty(), () -> {
            int at = java.util.Arrays.asList(Atmosphere.HOURS).indexOf(hours);
            Prefs.put(this, "atmo_mine_time", Atmosphere.HOURS[(at + 1) % Atmosphere.HOURS.length]);
            Atmosphere.changed(this);
            recreateLook();
        });
        if (!hours.isEmpty()) {
            View last = parts.getChildAt(parts.getChildCount() - 1);
            TextView under = (TextView) ((LinearLayout) last).getChildAt(2);
            under.setText(L.digits(this, hours.replace("-", t(" إلى ", " to "))));
        }
        part(parts, "restore", R.drawable.ic_refresh, t("الشكل الأصلي", "Original look"), false, sure ? t("اضغط تاني للتأكيد", "Press again") : t("رجّع الأصل", "Reset"), () -> {
            if (!sure) { sure = true; show(t("اضغط تاني علشان ترجّع كل الأجواء لأصلها (الخلفيات والصور بتاعتك ما بتتمسحش)", "Press again to put every atmosphere setting back (your own backgrounds and photos stay)")); return; }
            sure = false;
            for (String k : new String[] {"atmo", "bg_time", "atmo_glass", "atmo_dim", "atmo_accent", "atmo_weather", "atmo_sound", "atmo_mine_time", "atmo_now"}) Prefs.put(this, k, k.equals("atmo_mine_time") || k.equals("atmo_now") ? "" : "0");
            for (String id : Atmosphere.IDS) Prefs.put(this, "atmo_set_" + id, "");
            Atmosphere.changed(this);
            recreateLook();
        });
        add(parts, -1, -2, 46);
        space(1);

        final View to = column.findViewWithTag(focus);
        if (to != null) to.post(to::requestFocus);
    }

    private void flip(String key) {
        Prefs.put(this, key, Prefs.get(this, key, "0").equals("1") ? "0" : "1");
        Atmosphere.changed(this);
        recreateLook();
    }

    /** the page's own picture follows too, so what was switched is seen here */
    private void recreateLook() {
        getIntent().putExtra("focus", focused());
        recreate();
    }

    private String focused() {
        View had = getCurrentFocus();
        return had != null && had.getTag() instanceof String ? (String) had.getTag() : focus;
    }

    @Override protected void onStart() {
        super.onStart();
        String f = getIntent().getStringExtra("focus");
        if (f != null) { focus = f; getIntent().removeExtra("focus"); show(null); }
    }

    private LinearLayout.LayoutParams gap(int w, int h, int side) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(w), px(h));
        l.setMargins(px(side), 0, px(side), 0);
        return l;
    }

    private View mood(final String id, boolean current) {
        final GlassCard g = glass(true);
        g.setTag(id);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setGravity(Gravity.CENTER_HORIZONTAL);
        g.setPadding(px(10), px(10), px(10), px(10));
        final FrameLayout box = new FrameLayout(this);
        box.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(24)); }
        });
        box.setClipToOutline(true);
        ImageView picture = new ImageView(this);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        picture.setTag("photo");
        box.addView(picture, new FrameLayout.LayoutParams(-1, -1));
        picture.setImageBitmap(thumb(id));
        g.addView(box, new LinearLayout.LayoutParams(-1, px(132)));
        TextView n = line(Atmosphere.name(this, id), 26, 0xFFFFFFFF, true);
        n.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        g.addView(n, spaced(12));
        String set = Atmosphere.photos(this, id);
        TextView a = line(current ? t("الآن", "Now") : set.isEmpty() ? t("صور سِدرة", "Sidra's photos") : PhotoSets.name(this, set), 18, 0xB0FFFFFF, false);
        a.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        a.setSingleLine(true);
        g.addView(a, spaced(6));
        press(g, () -> {
            boolean same = Prefs.get(this, "atmo_now", "").equals(id);
            Prefs.put(this, "atmo_now", same ? "" : id);
            if (!Atmosphere.on(this)) Prefs.put(this, "atmo", "1");
            Atmosphere.changed(this);
            Brain.note(this, "atmosphere", same ? "auto" : "picked", id);
            recreateLook();
        });
        g.setOnLongClickListener(v -> {
            java.util.List<String> all = PhotoSets.all(this);
            if (all.isEmpty()) { show(t("مفيش ألبومات لسه: اعمل ألبوم من «الخلفيات والصور»", "No photo sets yet: make one under Backgrounds and photos")); return true; }
            int at = all.indexOf(Atmosphere.photos(this, id)) + 1;
            Prefs.put(this, "atmo_set_" + id, at < all.size() ? all.get(at) : "");
            Atmosphere.changed(this);
            recreateLook();
            return true;
        });
        return g;
    }

    /** a small copy of the atmosphere's first picture */
    private android.graphics.Bitmap thumb(String id) {
        android.graphics.BitmapFactory.Options small = new android.graphics.BitmapFactory.Options();
        small.inSampleSize = 8;
        String set = Atmosphere.photos(this, id);
        if (!set.isEmpty()) {
            java.util.List<java.io.File> mine = PhotoSets.files(this, set);
            if (!mine.isEmpty()) return android.graphics.BitmapFactory.decodeFile(mine.get(0).getPath(), small);
        }
        // a picture that says what the atmosphere is, and for the occasions the very one the home will show
        String[] made = Atmosphere.pictures(id);
        String file = made.length > 0 ? made[0] : id.equals("dawn") ? "cards/adhan.jpg" : id.equals("day") ? "backgrounds/7vOpzRF33Zo.jpg"
                : id.equals("sunset") ? "backgrounds/9hWJs7iblh8.jpg" : id.equals("night") ? "backgrounds/cyt-twilight-01-fuji-twilight.jpg" : "cards/husn.jpg";
        small.inSampleSize = file.startsWith("cards/") ? 2 : file.startsWith("atmosphere/") ? 4 : 8;
        try (java.io.InputStream in = getAssets().open(file)) {
            return android.graphics.BitmapFactory.decodeStream(in, null, small);
        } catch (java.io.IOException e) { return null; }
    }

    private boolean sure;

    private void part(LinearLayout into, String tag, int icon, String name, boolean on, Runnable does) { part(into, tag, icon, name, on, null, does); }

    /** {@code status} replaces the on/off word for a card that is a button, not a switch */
    private void part(LinearLayout into, String tag, int icon, String name, boolean on, String status, Runnable does) {
        GlassCard g = glass(true);
        g.setTag(tag);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setGravity(Gravity.CENTER);
        g.addView(chip(icon, 72), new LinearLayout.LayoutParams(px(72), px(72)));
        TextView n = line(name, 25, 0xFFFFFFFF, true), a = line(status != null ? status : on ? t("مفعّل", "On") : t("متوقف", "Off"), 19, on || status != null ? 0xFFFFFFFF : 0x80FFFFFF, false);
        n.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        a.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        g.addView(n, spaced(12));
        g.addView(a, spaced(6));
        press(g, does);
        into.addView(g, gap(176, 200, 5));   // ten of them have to fit the screen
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
        } else if (v instanceof ImageView && !"photo".equals(v.getTag())) {   // a picture is not a sign: never tinted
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

}
