package com.sidra.tv;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;

/**
 * «مشاهد العمق»: a nature picture cut in two, the scenery behind and a layer of it in front. The clock is not on the page but
 * between the two, tucked behind the ridge, so it reads as far away. Each scene is a photo, the front layer cut from it
 * (a picture with see-through sky) and where the clock stands. The scenes are listed in assets/depth/scenes.json.
 */
final class DepthScenes {
    private DepthScenes() { }

    static final class Scene {
        String id, ar, en;
        int color = 0xFFFFFFFF;
        float cx, cy, size;   // the clock's centre, as parts of the screen, and how tall its digits are
        String name(boolean arabic) { return arabic ? ar : en; }
    }

    private static java.util.List<Scene> all;

    static synchronized java.util.List<Scene> list(Context c) {
        if (all != null) return all;
        java.util.List<Scene> out = new java.util.ArrayList<>();
        try (InputStream in = c.getAssets().open("depth/scenes.json")) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            JSONArray a = new JSONArray(b.toString("UTF-8"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Scene s = new Scene();
                s.id = o.getString("id"); s.ar = o.getString("ar"); s.en = o.getString("en");
                s.cx = (float) o.getDouble("cx"); s.cy = (float) o.getDouble("cy"); s.size = (float) o.getDouble("size");
                s.color = 0xFF000000 | Integer.parseInt(o.optString("color", "FFFFFF"), 16);
                out.add(s);
            }
        } catch (java.io.IOException | org.json.JSONException ignored) { }
        all = out;
        return out;
    }

    static Scene byId(Context c, String id) {
        for (Scene s : list(c)) if (s.id.equals(id)) return s;
        return null;
    }

    /** the scene the background is set to, or null */
    static Scene active(Context c) {
        String src = Backdrop.chosen(c);
        return src.startsWith("depth:") ? byId(c, src.substring(6)) : null;
    }
}
