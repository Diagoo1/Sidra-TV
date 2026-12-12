package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Android's "Private DNS provider hostname", typed with the remote: a keyboard of only the characters a hostname may hold,
 * the endings people need, a check of the name as it is typed, and a real check after saving that the TV is using it.
 */
public class DnsActivity extends Activity {
    private static final int INK = 0xFF1D2A4A;
    private final StringBuilder typed = new StringBuilder();
    private TextView field, status;
    private boolean ar, busy;
    private float u;

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    private Backdrop bd;
    private int px(float v) { return Math.round(v * u); }
    private String t(String a, String e) { return ar ? a : e; }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ar = L.ar(this);
        u = getResources().getDisplayMetrics().widthPixels / 1920f;
        String now = AdDns.host(this);
        if (now != null) typed.append(now);

        FrameLayout root = new FrameLayout(this);
        bd = new Backdrop(this, 10 * 60_000L);
        root.addView(bd, new FrameLayout.LayoutParams(-1, -1));
        View scrim = new View(this);
        scrim.setBackgroundColor(0x1F000000);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        GlassCard card = new GlassCard(this, px(48));
        card.source = bd;
        card.tintColor = 0x261A1C24;   // the home cards' own glass
        card.even = true;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(px(48), px(36), px(48), px(36));
        card.setClipChildren(false);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);   // a hostname and its keys read left to right
        root.addView(card, new FrameLayout.LayoutParams(px(1180), -2, Gravity.CENTER));

        card.addView(line(44, 0xFFFFFFFF, Fonts.bold(this), t("DNS مخصّص", "Custom DNS")), row(0));
        card.addView(line(23, 0xB3FFFFFF, Fonts.regular(this), t("اسم خادم «DNS الخاص» كما يعطيه لك المزوّد. أندرويد يقبل اسماً لا أرقام IP.", "The Private DNS hostname your provider gives you. Android takes a name, not IP numbers.")), row(12));

        field = line(40, 0xFFFFFFFF, Fonts.medium(this), "");
        field.setSingleLine(true);
        field.setEllipsize(android.text.TextUtils.TruncateAt.START);
        field.setGravity(Gravity.CENTER);
        field.setBackground(Glass.fill(0x33000000, px(24)));
        field.setPadding(px(28), px(20), px(28), px(20));
        card.addView(field, row(22));
        status = line(23, 0xB3FFFFFF, Fonts.medium(this), "");
        card.addView(status, row(12));

        View first = null;
        for (String keys : new String[] {"1234567890", "qwertyuiop", "asdfghjkl-", "zxcvbnm."}) {
            LinearLayout r = keys();
            for (char ch : keys.toCharArray()) {
                View k = key(String.valueOf(ch), 84, () -> type(String.valueOf(ch)));
                if (first == null) first = k;
                r.addView(k, cell(84));
            }
            if (keys.endsWith(".")) r.addView(key("⌫", 180, this::erase), cell(180));
            card.addView(r, row(10));
        }
        LinearLayout ends = keys();
        for (String s : new String[] {"dns.", ".com", ".net", ".dns.nextdns.io"}) ends.addView(key(s, s.length() > 8 ? 320 : 150, () -> type(s)), cell(s.length() > 8 ? 320 : 150));
        card.addView(ends, row(10));
        LinearLayout acts = keys();
        acts.addView(key(t("حفظ وتأكد", "Save and check"), 340, this::save), cell(340));
        acts.addView(key(t("مسح الكل", "Clear"), 220, () -> { typed.setLength(0); show(); }), cell(220));
        card.addView(acts, row(20));

        setContentView(root);
        show();
        if (now != null) say(AdDns.working(this, now) ? t("✓ يعمل الآن", "✓ Working now") : t("محفوظ، لكنه لا يعمل الآن", "Saved, but not working right now"), AdDns.working(this, now));
        first.requestFocus();
    }

    @Override protected void onStart() { super.onStart(); bd.start(); }
    @Override protected void onStop() { bd.stop(); super.onStop(); }

    /** a real keyboard (or the phone remote) types too */
    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_DEL) { erase(); return true; }
        char c = Character.toLowerCase((char) e.getUnicodeChar());
        if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '.' || c == '-') { type(String.valueOf(c)); return true; }
        return super.onKeyDown(code, e);
    }

    private void type(String s) { if (!busy && typed.length() + s.length() <= 253) { typed.append(s); show(); } }
    private void erase() { if (!busy && typed.length() > 0) { typed.setLength(typed.length() - 1); show(); } }

    private void show() {
        field.setText(typed.length() == 0 ? "dns.example.com" : typed);
        field.setAlpha(typed.length() == 0 ? 0.4f : 1f);
        String wrong = problem(typed.toString());
        say(typed.length() == 0 ? "" : wrong == null ? t("الاسم مكتوب بشكل صحيح", "The name is well formed") : wrong, wrong == null);
    }

    /** null when the text can be a hostname */
    private String problem(String h) {
        if (h.matches("[0-9.]+")) return t("هذا عنوان IP. أندرويد يحتاج اسماً مثل dns.google", "That is an IP address. Android needs a name, like dns.google");
        if (!h.contains(".")) return t("الاسم يحتاج نقطة، مثل dns.google", "A name needs a dot, like dns.google");
        for (String part : h.split("\\.", -1))
            if (!part.matches("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?")) return t("يوجد جزء فارغ أو يبدأ أو ينتهي بشرطة", "A part is empty, or starts or ends with a dash");
        if (!h.substring(h.lastIndexOf('.') + 1).matches(".*[a-z].*")) return t("نهاية الاسم ناقصة", "The ending is missing");
        return null;
    }

    private void save() {
        if (busy) return;
        String host = typed.toString(), wrong = problem(host);
        if (wrong != null) { say(wrong, false); return; }
        if (!AdDns.allowed(this)) { say(t("محتاج إذن مرة واحدة: من «إعداد تلفزيوني»", "One permission is needed: run TV setup"), false); return; }
        busy = true;
        say(t("جارٍ التأكد…", "Checking…"), true);
        AdDns.custom(this, host, ok -> {
            busy = false;
            say(ok ? t("✓ يعمل: التلفزيون يستخدم هذا الخادم الآن", "✓ Working: the TV is using this server")
                   : t("✗ هذا الخادم لا يرد، فلم أغيّر شيئاً. راجع الاسم", "✗ That server does not answer, so nothing was changed. Check the name"), ok);
        });
    }

    private void say(String text, boolean good) {
        status.setText(text);
        status.setTextColor(good ? 0xFFFFFFFF : 0xFFFFB4B4);
    }

    private TextView line(float size, int color, android.graphics.Typeface face, String text) {
        TextView x = new TextView(this);
        x.setTextSize(TypedValue.COMPLEX_UNIT_PX, (size * u) * Fonts.k);
        x.setTextColor(color);
        x.setTypeface(face);
        x.setGravity(Gravity.CENTER);
        x.setText(text);
        return x;
    }

    private View key(String text, int width, final Runnable click) {
        final TextView k = line(text.length() == 1 ? 32 : 26, 0xFFFFFFFF, Fonts.medium(this), text);
        final GradientDrawable g = Glass.fill(0x24FFFFFF, px(22));
        k.setBackground(g);
        k.setFocusable(true);
        k.setClickable(true);
        k.setSingleLine(true);
        k.setOnFocusChangeListener((v, f) -> {
            g.setColor(f ? 0xFFFFFFFF : 0x24FFFFFF);
            k.setTextColor(f ? INK : 0xFFFFFFFF);
            float grown = f && width < 200 ? 1.06f : 1f;   // a wide key is clear enough in white, and would be cut
            k.animate().scaleX(grown).scaleY(grown).setDuration(120).start();
        });
        k.setOnClickListener(v -> click.run());
        return k;
    }

    private LinearLayout keys() {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER);
        r.setClipChildren(false);
        return r;
    }

    private LinearLayout.LayoutParams cell(int width) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(width), px(72));
        p.setMargins(px(6), 0, px(6), 0);
        return p;
    }

    private LinearLayout.LayoutParams row(int gap) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = px(gap);
        return p;
    }
}
