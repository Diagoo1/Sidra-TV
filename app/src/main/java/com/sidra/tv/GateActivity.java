package com.sidra.tv;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** The PIN pad for a locked app asked for from outside Sidra's screens (the phone, a button of the remote). Nothing else on it. */
public class GateActivity extends Activity {
    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final Intent app = getIntent().getParcelableExtra("app");
        if (app == null) { finish(); return; }
        Dialog pad = Guard.ask(this, () -> { try { startActivity(app); } catch (RuntimeException ignored) { } });
        if (pad == null) finish();
        else pad.setOnDismissListener(d -> finish());
    }
}
