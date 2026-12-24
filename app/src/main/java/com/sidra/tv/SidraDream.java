package com.sidra.tv;

import android.content.Context;
import android.service.dreams.DreamService;

/** The system screensaver: the SaverView, started and stopped with the dream. */
public class SidraDream extends DreamService {
    /** any key ends the screensaver, but mute and volume do what they say instead */
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (!Volume.is(e.getKeyCode())) return super.dispatchKeyEvent(e);
        if (e.getAction() == android.view.KeyEvent.ACTION_DOWN) Volume.press(this, e.getKeyCode());
        return true;
    }

    private SaverView view;
    private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        if (SleepActivity.slept) {   // someone fell asleep to a sleep session: keep the room dark
            dark();
            return;
        }
        view = new SaverView(this);
        setContentView(view);
    }

    @Override
    public void onDreamingStarted() { super.onDreamingStarted(); if (view != null) view.start();
        int mins = SaverSettings.runMins(this);
        // its time is over: dark and silent until the TV's own sleep timer (SystemSaver) comes. Ending it here would wake the TV instead
        if (mins > 0 && view != null) h.postDelayed(() -> { view.stop(); view = null; dark(); SystemSaver.hurry(this); }, mins * 60_000L);
    }

    private void dark() {
        android.view.View black = new android.view.View(this);
        black.setBackgroundColor(0xFF000000);
        setScreenBright(false);
        setContentView(black);
    }

    @Override
    public void onDreamingStopped() { h.removeCallbacksAndMessages(null); SystemSaver.settle(this); if (view != null) view.stop(); super.onDreamingStopped(); }
}
