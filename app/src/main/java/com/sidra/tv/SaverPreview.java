package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.KeyEvent;

/** The screensaver shown on demand (from the settings), so it can be seen without waiting for the TV to idle; any key closes it. */
public class SaverPreview extends Activity {
    private SaverView view;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new SaverView(this);
        setContentView(view);
    }

    @Override protected void onStart() { super.onStart(); view.start(); }
    @Override protected void onStop() { view.stop(); super.onStop(); }
    @Override public boolean onKeyDown(int k, KeyEvent e) { finish(); return true; }
}
