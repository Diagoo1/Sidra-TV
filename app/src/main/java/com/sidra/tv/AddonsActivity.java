package com.sidra.tv;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The add-ons, drawn like the photo library: a photograph with a round badge, the name under it, a tick on the ones
 * that are on. OK adds one, or opens it if it is added; holding OK takes it away.
 */
public class AddonsActivity extends AddonPage {
    private static final int REST = 0x21FFFFFF, LIGHT = 0xFAEEF3FC;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService pictures = Executors.newSingleThreadExecutor();
    private final List<Runnable> cards = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        title(t("الإضافات", "Add-ons"), t("اضغط OK للإضافة أو الفتح  ·  ضغطة مطوّلة للإزالة", "OK to add or open  ·  hold to remove"));
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setGravity(Gravity.CENTER_HORIZONTAL);
        grid.setPadding(0, px(14), 0, px(60));
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        LinearLayout line = null;
        View first = null;
        int n = 0;
        for (Addons.Addon a : Addons.ALL) {
            if (n % 4 == 0) {
                line = row();
                line.setClipToPadding(false);
                line.setPadding(0, px(14), 0, px(10));
                // a short last row starts where the others start
                grid.addView(line, new LinearLayout.LayoutParams(px(4 * 446), -2));
                line.setGravity(Gravity.START);
            }
            View card = card(a);
            n++;
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
            l.setMargins(px(12), 0, px(12), 0);
            line.addView(card, l);
            if (first == null) first = card;
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(px(40));
        scroll.addView(grid);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, 0, 1f);
        sl.topMargin = px(24);
        column.addView(boxed(scroll), sl);   // kept in its own box, so cards scrolled up do not cover the title
        first.post(first::requestFocus);
    }

    private View card(Addons.Addon a) {
        final GlassCard card = new GlassCard(this, px(30));
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(L.dir(this));
        card.setFocusable(true);
        card.setClickable(true);
        card.setPadding(px(12), px(12), px(12), px(18));
        card.photo = false;
        card.solid = true;   // one flat sheet of glass, as in the photo library
        card.tintColor = REST;

        FrameLayout picture = new FrameLayout(this);
        picture.setBackgroundColor(0x1FFFFFFF);
        picture.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(20)); }
        });
        picture.setClipToOutline(true);
        card.addView(picture, new LinearLayout.LayoutParams(px(398), px(224)));
        ImageView photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        picture.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        load(photo, a.id);
        View shade = new View(this);
        shade.setBackgroundColor(0x33000000);
        picture.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout round = new FrameLayout(this);
        round.setBackground(Glass.fill(0x59FFFFFF, px(48)));
        ImageView icon = new ImageView(this);
        icon.setImageResource(a.icon);
        icon.setColorFilter(0xFFFFFFFF);
        round.addView(icon, new FrameLayout.LayoutParams(px(48), px(48), Gravity.CENTER));
        picture.addView(round, new FrameLayout.LayoutParams(px(96), px(96), Gravity.CENTER));
        final ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.ic_tick);
        FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(px(50), px(50), Gravity.BOTTOM | Gravity.END);
        ml.setMargins(px(14), px(14), px(14), px(14));
        picture.addView(mark, ml);

        final TextView name = text(a.name(this), 26, 0xFFFFFFFF, Fonts.medium(this));
        name.setGravity(Gravity.START);
        name.setSingleLine(true);
        name.setPadding(px(10), px(14), px(10), 0);
        card.addView(name, new LinearLayout.LayoutParams(px(398), -2));
        final TextView info = text("", 19, 0x9EFFFFFF, Fonts.regular(this));
        info.setGravity(Gravity.START);
        info.setSingleLine(true);
        info.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.setPadding(px(10), px(6), px(10), 0);
        card.addView(info, new LinearLayout.LayoutParams(px(398), -2));

        final Runnable show = () -> {
            boolean on = Addons.on(this, a);
            mark.setVisibility(on ? View.VISIBLE : View.GONE);
            info.setText(on ? a.about(this) : t("اضغط OK لإضافتها إلى تطبيقاتك", "Press OK to add it to your apps"));
        };
        cards.add(show);
        card.setOnFocusChangeListener((v, f) -> {
            card.tintColor = f ? LIGHT : REST;
            card.invalidate();
            card.lift(f);
            name.setTextColor(f ? 0xFF14213D : 0xFFFFFFFF);
            info.setTextColor(f ? 0xFF3F4D6B : 0x9EFFFFFF);
            card.animate().scaleX(f ? 1.05f : 1f).scaleY(f ? 1.05f : 1f).setDuration(250).start();
        });
        card.setOnClickListener(v -> {
            if (Addons.on(this, a)) { startActivity(Addons.open(a.id)); return; }
            Addons.set(this, a, true);
            show.run();
            Toast.makeText(this, t("أُضيفت إلى تطبيقاتك. اضغط مرة أخرى لفتحها", "Added to your apps. Press again to open it"), Toast.LENGTH_SHORT).show();
        });
        card.setOnLongClickListener(v -> {
            if (!Addons.on(this, a)) return false;
            Addons.set(this, a, false);
            show.run();
            Toast.makeText(this, t("أُزيلت من تطبيقاتك", "Removed from your apps"), Toast.LENGTH_SHORT).show();
            return true;
        });
        show.run();
        return card;
    }

    /** the card's own photo (from Unsplash), decoded off the main thread */
    private void load(ImageView into, String id) {
        final android.content.Context app = getApplicationContext();
        pictures.execute(() -> {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            try (InputStream in = app.getAssets().open("cards/" + id + ".jpg")) {
                final Bitmap b = BitmapFactory.decodeStream(in, null, o);
                main.post(() -> into.setImageBitmap(b));
            } catch (IOException ignored) { }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        for (Runnable r : cards) r.run();
    }

    @Override protected void onDestroy() {
        pictures.shutdownNow();
        super.onDestroy();
    }
}
