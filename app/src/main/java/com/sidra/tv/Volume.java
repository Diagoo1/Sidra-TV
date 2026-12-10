package com.sidra.tv;

import android.content.Context;
import android.media.AudioManager;
import android.view.KeyEvent;

final class Volume {
    private Volume() { }

    static boolean is(int k) {
        return k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_MUTE || k == KeyEvent.KEYCODE_MUTE;
    }

    static void press(Context c, int k) {
        AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        int how = k == KeyEvent.KEYCODE_VOLUME_UP ? AudioManager.ADJUST_RAISE : k == KeyEvent.KEYCODE_VOLUME_DOWN ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_TOGGLE_MUTE;
        a.adjustStreamVolume(AudioManager.STREAM_MUSIC, how, AudioManager.FLAG_SHOW_UI);
    }
}
