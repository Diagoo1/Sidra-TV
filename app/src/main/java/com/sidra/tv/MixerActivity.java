package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The sound mixer: every sound of the library with its own level. OK downloads a sound or switches it on and off, left and right
 * change how loud it is, and what you hear is saved as your mix for the screensaver and calm sleep.
 */
public class MixerActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final MixPlayer player = new MixPlayer();
    private Map<String, Integer> mix;
    private boolean ar, active;
    private JSONObject displayed;
    private final java.util.Set<String> retry = new java.util.HashSet<>();
    private int generation;

    private static void download(Context app, JSONObject sound, boolean force) throws IOException {
        if (sound == null || sound.optString("file").isEmpty()) throw new IOException("Missing sound");
        if (!force && MixPlayer.available(app, sound)) return;
        java.io.File downloaded = Library.fetch(app, sound.optString("file"));
        if (!downloaded.equals(MixPlayer.local(app, sound))) throw new IOException("Incomplete sound");
    }

    private void repaintRows() {
        for (int i = 0; i < list.getChildCount(); i++)
            if (list.getChildAt(i) instanceof Row) ((Row) list.getChildAt(i)).paint();
        tickMixes();
    }

    private float u;
    private LinearLayout list, sets;
    /** the ready mixes and what each holds, so the one playing is ticked */
    private final Map<TextView, Map<String, Integer>> chosen = new java.util.LinkedHashMap<>();
    private TextView hint;
    private String how;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private int px(float v) { return Math.round(v * u); }

    private TextView text(String s, float size, int color, android.graphics.Typeface face) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        mix = MixPlayer.saved(this);
        player.setErrorListener((failedId, what, extra) -> {
            android.util.Log.w("SidraMixer", "Playback failed: " + failedId + " (" + what + "/" + extra + ")");
            retry.add(failedId);
            main.post(() -> {
                if (!active || isDestroyed() || isFinishing() || !retry.contains(failedId)) return;
                repaintRows();
                Toast.makeText(this, ar ? "تعذّر التشغيل. اختر الصوت لإعادة تنزيله" :
                    "Playback failed. Select the sound to download it again.", Toast.LENGTH_SHORT).show();
            });
        });

        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        SettingsLook.background(this, root);

        TextView title = text(ar ? "خلطة الأصوات" : "Sound mixer", 52, 0xFFFFFFFF, Fonts.bold(this));
        title.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-1, -2);
        tl.topMargin = px(62);
        root.addView(title, tl);

        // two columns that are not the same thing: whole mixes on one side, single sounds and their levels on the other
        root.addView(heading(ar ? "تشكيلات جاهزة" : "Ready mixes"), column(ar ? 1180 : 100, 660, 170, -2));
        root.addView(heading(ar ? "الأصوات" : "Sounds"), column(ar ? 80 : 820, 1020, 170, -2));
        sets = new LinearLayout(this);
        sets.setOrientation(LinearLayout.VERTICAL);
        sets.setLayoutDirection(L.dir(this));
        sets.setClipChildren(false);
        sets.setClipToPadding(false);
        sets.setPadding(px(20), px(20), px(20), px(20));
        final String words = ar ? "اختر تشكيلة جاهزة، أو شغّل الأصوات بنفسك: OK للتشغيل والإيقاف، ويمين ويسار للقوة. حتى خمسة أصوات معاً" : "Pick a ready mix, or build your own: OK switches a sound on or off, left and right set its level. Up to five at once";
        how = words;
        hint = text(how, 24, 0xC7FFFFFF, Fonts.medium(this));
        hint.setGravity(Gravity.CENTER);
        hint.setLineSpacing(0, 1.3f);
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setClipChildren(false);
        side.addView(sets, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(-1, -2);
        under.leftMargin = under.rightMargin = px(30);
        under.topMargin = px(14);
        side.addView(hint, under);
        root.setClipChildren(false);
        root.addView(side, column(ar ? 1180 : 100, 660, 220, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        // the rows fade out at the edges instead of being cut, and the focused one is always kept clear of them
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(64));
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(L.dir(this));
        list.setClipChildren(false);
        list.setClipToPadding(false);
        list.setPadding(px(20), px(20), px(20), px(64));
        scroll.setClipChildren(false);
        scroll.addView(list);
        root.addView(scroll, column(ar ? 80 : 820, 1020, 220, 830));
        setContentView(root);

        final Context app = getApplicationContext();
        if (Library.cached(this) != null) rows(Library.cached(this));
        else list.addView(text(ar ? "جارٍ تحميل قائمة الأصوات…" : "Loading the list of sounds…", 28, Glass.TEXT, Fonts.medium(this)));
        bg.execute(() -> {
            final JSONObject cat = Library.refresh(app);
            main.post(() -> {
                if (isDestroyed()) return;
                if (cat == null) hint.setText(ar ? "تعذّر الوصول للمكتبة. تأكد من الإنترنت" : "Cannot reach the library. Check the internet");
                else if (displayed == null || cat.optJSONArray("sounds") != null && !cat.optJSONArray("sounds").toString().equals(
                        String.valueOf(displayed.optJSONArray("sounds")))) rows(cat);
            });
        });
    }

    private TextView heading(String s) {
        TextView t = text(s, 30, 0xE6FFFFFF, Fonts.bold(this));
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private FrameLayout.LayoutParams column(int left, int width, int top, int height) {
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(px(width), height < 0 ? height : px(height));
        l.leftMargin = px(left);
        l.topMargin = px(top);
        return l;
    }

    /** the app's own tick, a filled circle, on the mix that is playing; an empty space of the same size keeps the name centred */
    private void tickMixes() {
        for (Map.Entry<TextView, Map<String, Integer>> e : chosen.entrySet()) {
            TextView t = e.getKey();
            boolean on = e.getValue().equals(mix) && java.util.Collections.disjoint(retry, mix.keySet());
            if (on) for (String id : mix.keySet()) {
                JSONObject sound = Library.byId(displayed, "sounds", id);
                if (sound == null || !MixPlayer.available(this, sound)) { on = false; break; }
            }
            android.graphics.drawable.Drawable room = new android.graphics.drawable.ColorDrawable(0);
            room.setBounds(0, 0, px(38), px(38));
            t.setPadding(px(22), 0, px(22), 0);
            t.setCompoundDrawablesRelative(room, null, on ? tick(t.isFocused()) : room, null);
        }
    }

    private android.graphics.drawable.Drawable tick(boolean onWhite) {
        int size = px(38);
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(b);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        float r = size * 0.45f, m = size / 2f;
        p.setColor(onWhite ? SettingsLook.INK : 0xFFFFFFFF);
        c.drawCircle(m, m, r, p);
        android.graphics.Path mark = new android.graphics.Path();
        mark.moveTo(m - r * 0.46f, m + r * 0.02f);
        mark.lineTo(m - r * 0.14f, m + r * 0.34f);
        mark.lineTo(m + r * 0.46f, m - r * 0.32f);
        p.setStyle(android.graphics.Paint.Style.STROKE);
        p.setStrokeWidth(size * 0.095f);
        p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        p.setColor(onWhite ? 0xFFFFFFFF : 0xFF1D2A4A);
        c.drawPath(mark, p);
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(getResources(), b);
        d.setBounds(0, 0, size, size);
        return d;
    }

    private void rows(JSONObject cat) {
        displayed = cat;
        generation++;
        fetching = false;
        hint.setText(how);
        list.removeAllViews();
        sets.removeAllViews();
        chosen.clear();
        List<JSONObject> sounds = Library.list(cat, "sounds");
        String mine = Prefs.get(this, "mix_mine", "");
        if (!mine.isEmpty()) preset(cat, ar ? "تشكيلتي" : "My mix", MixPlayer.parse(mine));
        preset(cat, ar ? "مطر ونار" : "Rain and fire", MixPlayer.parse("{\"rain\":60,\"fire\":45}"));
        preset(cat, ar ? "شاطئ البحر" : "Sea shore", MixPlayer.parse("{\"sea\":60,\"gulls\":30}"));
        preset(cat, ar ? "فجر في الغابة" : "Forest dawn", MixPlayer.parse("{\"dawn\":55,\"forest\":40,\"creek\":35}"));
        preset(cat, ar ? "ليلة عاصفة" : "Stormy night", MixPlayer.parse("{\"storm\":50,\"rain-window\":55}"));
        sets.addView(pill(ar ? "احفظ الأصوات الحالية في «تشكيلتي»" : "Keep what plays now as My mix", () -> {
            if (mix.isEmpty()) { Toast.makeText(this, ar ? "شغّل صوتاً أولاً" : "Switch a sound on first", Toast.LENGTH_SHORT).show(); return; }
            boolean first = Prefs.get(this, "mix_mine", "").isEmpty();
            Prefs.put(this, "mix_mine", new JSONObject(mix).toString());
            Toast.makeText(this, ar ? "تم الحفظ" : "Saved", Toast.LENGTH_SHORT).show();
            if (first) rows(cat);
            else { chosen.values().iterator().next().clear(); chosen.values().iterator().next().putAll(mix); tickMixes(); }
        }));
        for (JSONObject s : sounds) list.addView(new Row(s));
        if (active) player.play(this, mix);
        tickMixes();
        if (sets.getChildCount() > 0) sets.getChildAt(0).requestFocus();
    }

    /** a row that does one thing, in the same glass as the sounds */
    private TextView pill(String label, Runnable run) {
        TextView t = text(label, 28, 0xFFFFFFFF, Fonts.medium(this));
        t.setGravity(Gravity.CENTER);
        t.setFocusable(true);
        t.setClickable(true);
        t.setBackground(SettingsLook.pill(false, px(36)));
        t.setOnClickListener(v -> run.run());
        t.setOnFocusChangeListener((v, f) -> {
            t.setBackground(SettingsLook.pill(f, px(36)));
            t.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            t.animate().scaleX(f ? 1.04f : 1f).scaleY(f ? 1.04f : 1f).setDuration(250).start();
            if (chosen.containsKey(t)) tickMixes();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, px(72));
        lp.bottomMargin = px(11);
        t.setLayoutParams(lp);
        return t;
    }

    private boolean fetching;

    /** a ready set of sounds: what is missing is downloaded first, then it replaces what was playing */
    private void preset(JSONObject cat, String name, Map<String, Integer> levels) {
        final TextView made = pill(name, () -> {
            if (fetching) return;
            fetching = true;
            final int request = ++generation;
            final java.util.Set<String> broken = new java.util.HashSet<>(retry);
            final Map<String, Integer> selection = new java.util.LinkedHashMap<>(levels);
            hint.setText(ar ? "جارٍ تجهيز التشكيلة…" : "Getting the sounds…");
            final Context app = getApplicationContext();
            bg.execute(() -> {
                boolean ok = true;
                for (String id : selection.keySet()) {
                    JSONObject s = Library.byId(cat, "sounds", id);
                    try { download(app, s, broken.contains(id)); } catch (IOException e) { ok = false; break; }
                }
                final boolean done = ok;
                main.post(() -> {
                    if (!active || request != generation || isFinishing()) return;
                    fetching = false;
                    if (!done) {
                        hint.setText(ar ? "تعذّر التحميل، احتفظنا بالتشكيلة السابقة" : "Download failed. Your previous mix is unchanged.");
                        return;
                    }
                    hint.setText(how);
                    retry.removeAll(selection.keySet());
                    mix.clear();
                    mix.putAll(selection);
                    MixPlayer.save(this, mix);
                    player.play(this, mix);
                    repaintRows();
                });
            });
        });
        sets.addView(made);
        chosen.put(made, levels);
    }

    private final class Row extends LinearLayout {
        private final JSONObject sound;
        private final String id;
        private final TextView name, value;
        private final View fill, rest;
        private boolean loading;

        Row(JSONObject s) {
            super(MixerActivity.this);
            sound = s;
            id = s.optString("id");
            setLayoutDirection(L.dir(MixerActivity.this));
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(px(34), 0, px(30), 0);
            setFocusable(true);
            setClickable(true);
            name = text(Library.name(MixerActivity.this, s), 28, 0xFFFFFFFF, Fonts.medium(MixerActivity.this));
            name.setSingleLine(true);
            addView(name, new LayoutParams(px(260), -2));
            LinearLayout track = new LinearLayout(MixerActivity.this);
            track.setLayoutDirection(L.dir(MixerActivity.this));
            track.setBackground(Glass.fill(0x33808890, px(8)));
            fill = new View(MixerActivity.this);
            fill.setBackground(Glass.fill(0xFFD9C39A, px(8)));
            rest = new View(MixerActivity.this);
            track.addView(fill, new LayoutParams(0, -1, 0f));
            track.addView(rest, new LayoutParams(0, -1, 100f));
            addView(track, new LayoutParams(0, px(14), 1f));
            value = text("", 24, 0xFFD9C39A, Fonts.medium(MixerActivity.this));
            value.setGravity(Gravity.END);
            addView(value, new LayoutParams(px(150), -2));
            LayoutParams lp = new LayoutParams(-1, px(72));
            lp.bottomMargin = px(11);
            setLayoutParams(lp);
            setOnClickListener(v -> toggle());
            setOnFocusChangeListener((v, f) -> {
                animate().scaleX(f ? 1.04f : 1f).scaleY(f ? 1.04f : 1f).setDuration(250).start();
                paint();
            });
            paint();
        }

        private boolean here() { return !retry.contains(id) && MixPlayer.available(MixerActivity.this, sound); }

        private void paint() {
            boolean f = isFocused();
            setBackground(SettingsLook.pill(f, px(36)));
            name.setTextColor(f ? SettingsLook.INK : 0xFFFFFFFF);
            value.setTextColor(f ? SettingsLook.INK_SUB : 0x9EFFFFFF);
            int level = mix.containsKey(id) && here() ? mix.get(id) : 0;
            ((LayoutParams) fill.getLayoutParams()).weight = level;
            ((LayoutParams) rest.getLayoutParams()).weight = 100 - level;
            fill.requestLayout();
            if (loading) value.setText(ar ? "جارٍ التحميل…" : "Downloading…");
            else if (retry.contains(id)) value.setText(ar ? "إعادة التنزيل" : "Retry download");
            else if (!here()) value.setText(L.digits(MixerActivity.this, "⤓ " + Math.max(1, Math.round(sound.optInt("size") / 1048576f)) + (ar ? " م.ب" : " MB")));
            else value.setText(level == 0 ? (ar ? "متوقف" : "Off") : L.digits(MixerActivity.this, level + (ar ? "٪" : "%")));
        }

        private void toggle() {
            if (loading || fetching) return;
            if (here()) { level(mix.containsKey(id) ? 0 : 50); return; }
            final boolean force = retry.contains(id);
            final int request = generation;
            loading = true;
            paint();
            final Context app = getApplicationContext();
            bg.execute(() -> {
                boolean ok;
                try { download(app, sound, force); ok = true; } catch (IOException e) { ok = false; }
                final boolean done = ok;
                main.post(() -> {
                    if (isDestroyed()) return;
                    loading = false;
                    if (!active || request != generation || isFinishing()) { paint(); return; }
                    if (done) {
                        retry.remove(id);
                        level(mix.containsKey(id) ? mix.get(id) : 50);
                    }
                    else { Toast.makeText(app, ar ? "تعذّر التحميل" : "Download failed", Toast.LENGTH_SHORT).show(); paint(); }
                });
            });
        }

        private void level(int v) {
            if (fetching || loading) return;
            if ((v > 0 && !mix.containsKey(id) && mix.size() >= MixPlayer.MOST) || !player.set(id, MixPlayer.local(MixerActivity.this, sound), v)) {
                paint();
                Toast.makeText(MixerActivity.this, ar ? "خمسة أصوات تكفي. أوقف واحداً أولاً" : "Five sounds is the most. Switch one off first", Toast.LENGTH_SHORT).show();
                return;
            }
            if (v <= 0) mix.remove(id); else mix.put(id, v);
            MixPlayer.save(MixerActivity.this, mix);
            paint();
            tickMixes();
        }

        @Override
        public boolean onKeyDown(int key, KeyEvent e) {
            if (!here() && mix.containsKey(id) && key == (ar ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT)) {
                level(0);
                return true;
            }
            if ((key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) && here()) {
                boolean up = key == (ar ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
                int now = mix.containsKey(id) ? mix.get(id) : 0;
                if (!up && now == 0) return super.onKeyDown(key, e);   // nothing to lower: the arrow crosses to the ready mixes
                level(Math.max(0, Math.min(100, now + (up ? 10 : -10))));
                return true;
            }
            return super.onKeyDown(key, e);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        active = true;
        QuranPlayer.stop(this);
        player.back(); // Clear a hold that may have ended while this voice was unregistered.
        PhoneExtra.stopMix();
        Brain.voice(player);
        if (displayed != null) {
            retry.clear();
            player.play(this, mix);
            repaintRows();
        }
    }

    @Override protected void onPause() {
        active = false;
        generation++;
        fetching = false;
        hint.setText(how);
        Brain.silent(player);
        player.stop();
        super.onPause();
    }

    @Override protected void onDestroy() { bg.shutdown(); super.onDestroy(); }
}
