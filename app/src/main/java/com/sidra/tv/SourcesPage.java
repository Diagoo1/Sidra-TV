package com.sidra.tv;

import android.os.Bundle;
import android.widget.TextView;

/** «المصادر والتراخيص» on GitHub: a code the phone's camera opens, as most televisions have no browser. The list itself stays in the app. */
public class SourcesPage extends AddonPage {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        title(t("المصادر والتراخيص", "Sources and licences"), null);
        space(1f);
        boolean[][] code = Qr.make("https://github.com/Diagoo1/Sidra-TV/blob/main/NOTICE.md");
        if (code != null) add(BridgeActivity.plate(this, code), px(560), px(560), 40);
        TextView how = text(t("صوّر الرمز بكاميرا الموبايل لتفتح صفحة المصادر والتراخيص على GitHub.",
                "Point the phone's camera at it to open the sources and licences page on GitHub."), 28, 0xFFFFFFFF, Fonts.medium(this));
        add(how, -2, -2, 40);
        space(1f);
        how.setFocusable(true);
        how.requestFocus();
    }
}
