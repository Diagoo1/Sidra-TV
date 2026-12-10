package com.sidra.tv;

import android.content.Context;

import java.util.List;

/**
 * The sound under the screensaver, chosen in settings: nothing, a nature loop (rain, birds, waterfall, sea, wind), a radio station, or a
 * reciter going through the surahs. It runs only while the screensaver does. If the Quran player is already playing, it leaves it be.
 */
final class SaverSound {
    static final String OFF = "off", NATURE = "nature", RADIO = "radio", RECITER = "reciter", MIX = "mix";

    private final Streamer s = new Streamer();
    private final MixPlayer mixer = new MixPlayer();
    private boolean on;

    static String mode(Context c) { return Prefs.get(c, "saver_sound", OFF); }
    static String next(String m) { return m.equals(OFF) ? NATURE : m.equals(NATURE) ? MIX : m.equals(MIX) ? RADIO : m.equals(RADIO) ? RECITER : OFF; }

    static String modeName(Context c, String m) {
        boolean ar = L.ar(c);
        switch (m) {
            case MIX: return ar ? "مزيجي من المازج" : "My mix";
            case NATURE: return ar ? "أصوات الطبيعة" : "Nature sounds";
            case RADIO: return ar ? "إذاعة القرآن" : "Quran radio";
            case RECITER: return ar ? "تلاوة قارئ" : "A reciter";
            default: return ar ? "بدون صوت" : "No sound";
        }
    }

    /** starts the chosen sound; returns the line to show on the screensaver, or null for silence */
    String start(final Context c) {
        if (SleepActivity.slept) return null;   // someone fell asleep: stay quiet
        if (QuranPlayer.playing != 0) return QuranPlayer.label(c);   // already playing from settings: leave it
        return play(c, mode(c));
    }

    /** plays one of the choices by name */
    String play(final Context c, String m) {
        final boolean ar = L.ar(c);
        on = true;
        switch (m) {
            case MIX:
                if (mixer.play(c, MixPlayer.saved(c)) > 0) return modeName(c, MIX);
                // nothing mixed yet: the built-in nature loop
            case NATURE: {
                s.loopRaw(c, R.raw.mix_nature);
                return ar ? "ميكس أصوات الطبيعة" : "Mix Nature Sounds";
            }
            case RADIO: {
                List<Reciters.Station> st = Reciters.stations(c);
                String want = Prefs.get(c, "saver_station", "");
                Reciters.Station pick = null;
                for (Reciters.Station x : st) if (x.name.equals(want)) pick = x;
                if (pick == null && !st.isEmpty()) pick = st.get(0);
                if (pick == null) return null;
                s.play(pick.url, failed -> { });
                return pick.name;
            }
            case RECITER: {
                String server = Prefs.get(c, "reciter_server", "");
                if (server.isEmpty()) return null;
                chain(c, server, Math.max(1, Math.min(114, Integer.parseInt(Prefs.get(c, "surah", "1")))));
                return Prefs.get(c, "reciter_name", "");
            }
            default: on = false; return null;
        }
    }

    private void chain(final Context c, final String server, final int surah) {
        if (!on || surah > 114) return;
        s.play(Reciters.url(server, surah), failed -> { if (!failed) chain(c, server, surah + 1); });
    }

    /** a scene's own blend of sounds */
    String blend(Context c, java.util.Map<String, Integer> mix) {
        on = true;
        mixer.play(c, mix);
        return null;
    }

    void volume(float v) { s.volume(v); mixer.volume(v); }

    void stop() { on = false; s.stop(); mixer.stop(); }
}
