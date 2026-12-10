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

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        if (SleepActivity.slept) {   // someone fell asleep to a sleep session: keep the room dark
            android.view.View black = new android.view.View(this);
            black.setBackgroundColor(0xFF000000);
            setScreenBright(false);
            setContentView(black);
            return;
        }
        view = new SaverView(this);
        setContentView(view);
    }

    @Override
    public void onDreamingStarted() { super.onDreamingStarted(); if (view != null) view.start(); }

    @Override
    public void onDreamingStopped() { if (view != null) view.stop(); super.onDreamingStopped(); }
}
