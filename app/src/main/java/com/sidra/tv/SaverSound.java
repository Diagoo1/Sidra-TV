package com.sidra.tv;

import android.content.Context;

import java.util.List;

/**
 * The sound under the screensaver, chosen in settings: nothing, a nature loop (rain, birds, waterfall, sea, wind), a radio station, or a
 * reciter going through the surahs. It runs only while the screensaver does. If the Quran player is already playing, it leaves it be.
 */
final class SaverSound {
    static final String OFF = "off", NATURE = "nature", RADIO = "radio", RECITER = "reciter";
    static final String[] NATURES = {"rain", "birds", "river", "sea", "wind"};
    static final String[] NATURE_AR = {"مطر", "عصافير", "شلال", "بحر", "رياح"};
    static final String[] NATURE_EN = {"Rain", "Birds", "Waterfall", "Sea", "Wind"};
    static final int[] NATURE_RES = {R.raw.amb_rain, R.raw.amb_birds, R.raw.amb_river, R.raw.amb_sea, R.raw.amb_wind};

    private final Streamer s = new Streamer();
    private boolean on;

    static String mode(Context c) { return Prefs.get(c, "saver_sound", OFF); }
    static String next(String m) { return m.equals(OFF) ? NATURE : m.equals(NATURE) ? RADIO : m.equals(RADIO) ? RECITER : OFF; }
    static int natureIndex(Context c) { String n = Prefs.get(c, "saver_nature", "rain"); for (int i = 0; i < NATURES.length; i++) if (NATURES[i].equals(n)) return i; return 0; }

    static String modeName(Context c, String m) {
        boolean ar = L.ar(c);
        switch (m) {
            case NATURE: return ar ? "أصوات الطبيعة" : "Nature sounds";
            case RADIO: return ar ? "إذاعة القرآن" : "Quran radio";
            case RECITER: return ar ? "تلاوة قارئ" : "A reciter";
            default: return ar ? "بدون صوت" : "No sound";
        }
    }

    /** starts the chosen sound; returns the line to show on the screensaver, or null for silence */
    String start(final Context c) {
        final boolean ar = L.ar(c);
        if (QuranPlayer.playing != 0) return QuranPlayer.label(c);   // already playing from settings: leave it
        String m = mode(c);
        on = true;
        switch (m) {
            case NATURE: {
                int i = natureIndex(c);
                s.loopRaw(c, NATURE_RES[i]);
                return (ar ? NATURE_AR : NATURE_EN)[i];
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

    void stop() { on = false; s.stop(); }
}
