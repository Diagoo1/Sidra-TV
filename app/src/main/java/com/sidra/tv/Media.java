package com.sidra.tv;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

/** What a reminder does about whatever else is playing, and how long its own recording lasts. */
final class Media {
    private Media() { }

    /** asks the other app to pause; a player that honours audio focus goes on by itself after release() */
    static AudioFocusRequest hold(Context c) {
        AudioFocusRequest r = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .build();
        ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).requestAudioFocus(r);
        return r;
    }

    static void release(Context c, AudioFocusRequest r) {
        if (r != null) ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).abandonAudioFocusRequest(r);
    }

    /** milliseconds of a recording inside the app; 0 when it cannot be read */
    static long length(Context c, int res) {
        MediaMetadataRetriever m = new MediaMetadataRetriever();
        try {
            m.setDataSource(c, Uri.parse("android.resource://" + c.getPackageName() + "/" + res));
            return Long.parseLong(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
        } catch (Exception e) { return 0; }
        finally { try { m.release(); } catch (Exception ignored) { } }
    }

    static final String[] KEYS = {"pause", "silent", "hide"};
    static String[] names(boolean ar) {
        return ar ? new String[] {"يوقف التشغيل ويكمّل بعده", "يظهر بلا صوت", "لا يظهر"} : new String[] {"Pause, then resume", "Shown, silent", "Not shown"};
    }
    static int index(String mode) { return mode.equals("pause") ? 0 : mode.equals("hide") ? 2 : 1; }
}
