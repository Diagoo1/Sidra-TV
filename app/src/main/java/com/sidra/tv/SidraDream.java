package com.sidra.tv;

import android.content.Context;
import android.service.dreams.DreamService;

/** The system screensaver: the SaverView, started and stopped with the dream. */
public class SidraDream extends DreamService {
    private SaverView view;

    @Override
    protected void attachBaseContext(Context base) { super.attachBaseContext(L.wrap(base)); }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        view = new SaverView(this);
        setContentView(view);
    }

    @Override
    public void onDreamingStarted() { super.onDreamingStarted(); view.start(); }

    @Override
    public void onDreamingStopped() { view.stop(); super.onDreamingStopped(); }
}
