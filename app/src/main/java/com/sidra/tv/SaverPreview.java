package com.sidra.tv;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.WindowManager;

/** The screensaver shown on demand (from the settings), so it can be seen without waiting for the TV to idle; any key closes it. */
public class SaverPreview extends Activity {
    /** it ran for its whole time and no one has touched the TV since: the home then lets the TV sleep instead of starting over */
    static volatile boolean ranOut;

    private SaverView view;
    private final Handler h = new Handler(Looper.getMainLooper());

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view = new SaverView(this);
        view.quiet = getIntent().getBooleanExtra("quiet", false);
        String source = getIntent().getStringExtra("source");
        if (source != null) view.scene(source, getIntent().getStringExtra("mix"), getIntent().getBooleanExtra("radio", false));
        setContentView(view);
    }

    @Override protected void onStart() {
        super.onStart();
        view.start();
        int mins = getIntent().getIntExtra("mins", 0);   // 0: until a key is pressed (preview)
        if (mins > 0) h.postDelayed(() -> { ranOut = true; finish(); }, mins * 60000L);
    }
    @Override protected void onStop() { h.removeCallbacksAndMessages(null); view.stop(); super.onStop(); finish(); }
    @Override public boolean onKeyDown(int k, KeyEvent e) { if (Volume.is(k)) return super.onKeyDown(k, e); finish(); return true; }
}
