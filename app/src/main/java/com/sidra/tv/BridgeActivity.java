package com.sidra.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

/**
 * The code that carries the reading to the phone. The phone server runs while this is up (and stays if it was already on), so the
 * page is read while the code is on the screen.
 */
public class BridgeActivity extends AddonPage {
    private boolean started;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        started = !PhoneService.running;
        if (started) PhoneService.start(this);
        title(t("كمّل على الموبايل", "Continue on the phone"), null);
        space(1f);
        String address = PhoneService.address();
        String what = getIntent().getStringExtra("what");
        boolean[][] code = address.isEmpty() ? null : Qr.make(address + "/r?k=" + what + "&p=" + getIntent().getIntExtra("at", 0) + (getIntent().getIntExtra("ayah", 0) > 0 ? "&a=" + getIntent().getIntExtra("ayah", 0) : ""));
        if (code != null) add(plate(this, code), px(560), px(560), 50);
        TextView how = text(code == null ? t("التلفزيون مش على شبكة البيت", "The TV is not on the home network")
                : t("صوّر الرمز بكاميرا الموبايل، وهو على نفس شبكة الواي فاي", "Point the phone's camera at it, on the same Wi-Fi"), 30, 0xFFFFFFFF, Fonts.medium(this));
        add(how, -2, -2, 44);
        space(1f);
        how.setFocusable(true);
        how.requestFocus();
    }

    /** dark on a pale plate with a clear margin, which is what a camera needs */
    static View plate(Context c, final boolean[][] code) {
        return new View(c) {
            private final Paint p = new Paint();
            @Override protected void onDraw(Canvas canvas) {
                p.setAntiAlias(true);
                p.setColor(0xFFF5F5F7);
                canvas.drawRoundRect(0, 0, getWidth(), getHeight(), getWidth() * 0.08f, getWidth() * 0.08f, p);
                p.setAntiAlias(false);
                p.setColor(0xFF14151B);
                int cell = getWidth() / (code.length + 8), edge = (getWidth() - cell * code.length) / 2;
                for (int y = 0; y < code.length; y++) for (int x = 0; x < code.length; x++)
                    if (code[y][x]) canvas.drawRect(edge + x * cell, edge + y * cell, edge + (x + 1) * cell, edge + (y + 1) * cell, p);
            }
        };
    }

    @Override protected void onDestroy() {
        if (started) PhoneService.stop(this);
        super.onDestroy();
    }
}
