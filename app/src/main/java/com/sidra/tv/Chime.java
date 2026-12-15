package com.sidra.tv;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;

/** The short notification sound for what reaches the TV from outside (a message, a link from a phone). Never for the adhan, the adhkar or the app's own words. */
final class Chime {
    private Chime() { }

    private static MediaPlayer player;

    static void play(Context c) {
        try {
            final Context app = c.getApplicationContext();
            if (player != null) { try { player.release(); } catch (RuntimeException ignored) { } player = null; }
            final MediaPlayer m = MediaPlayer.create(app, R.raw.notify_message, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                    ((android.media.AudioManager) app.getSystemService(Context.AUDIO_SERVICE)).generateAudioSessionId());
            if (m == null) return;
            player = m;
            m.setOnCompletionListener(p -> { try { p.release(); } catch (RuntimeException ignored) { } if (player == p) player = null; });
            m.start();
        } catch (RuntimeException ignored) { }
    }
}
