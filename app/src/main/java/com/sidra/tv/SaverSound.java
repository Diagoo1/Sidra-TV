package com.sidra.tv;

import android.content.Context;

import java.util.List;

/**
 * The sound under the screensaver, chosen in settings: nothing, a nature loop (rain, birds, waterfall, sea, wind), a radio station, or a
 * reciter going through the surahs. It runs only while the screensaver does. If the Quran player is already playing, it leaves it be.
 */
final class SaverSound implements Brain.Voice {
    static final String OFF = "off", NATURE = "nature", RADIO = "radio", RECITER = "reciter", MIX = "mix";

    private final Streamer s = new Streamer();
    private final MixPlayer mixer = new MixPlayer();
    private boolean on;

    static String mode(Context c) { return Prefs.get(c, "saver_sound", OFF); }
    static String next(String m) { return m.equals(OFF) ? NATURE : m.equals(NATURE) ? MIX : m.equals(MIX) ? RADIO : m.equals(RADIO) ? RECITER : OFF; }

    static String modeName(Context c, String m) {
        boolean ar = L.ar(c);
        if(m.startsWith("relax:"))return Library.name(c,Library.byId(Library.cached(c),"sounds",m.substring(6)));
        switch (m) {
            case "tasbeeh":return ar?"تسبيح وتهليل":"Dhikr";
            case "salat":return ar?"الصلاة على النبي":"Salawat";
            case MIX: return ar ? "خلطتي" : "My mix";
            case NATURE: return ar ? "أصوات الطبيعة" : "Nature sounds";
            case RADIO: return ar ? "إذاعة القرآن" : "Quran radio";
            case RECITER: return ar ? "تلاوة قارئ" : "A reciter";
            default: return ar ? "بدون صوت" : "No sound";
        }
    }

    /** starts the chosen sound; returns the line to show on the screensaver, or null for silence */
    @Override public void hold() { s.pause(); mixer.hold(); }
    @Override public void back() { s.resume(); mixer.back(); }
    @Override public void quit() { stop(); }

    String start(final Context c) {
        if (SleepActivity.slept) return null;   // someone fell asleep: stay quiet
        if (QuranPlayer.playing != 0) return QuranPlayer.label(c);   // already playing from settings: leave it
        Ibtihal.Track now = IbtihalPlayer.current();
        if (IbtihalPlayer.active() && !IbtihalPlayer.paused && now != null) return now.sheikhName + " · " + now.title;   // from a library
        return play(c, mode(c));
    }

    /** plays one of the choices by name */
    String play(final Context c, String m) {
        final boolean ar = L.ar(c);
        on = true;
        PhoneExtra.stopMix();
        String shown = choose(c, m, ar);
        if (on) { Brain.voice(this); Brain.claimSound(c); }
        return shown;
    }

    private String choose(final Context c, String m, final boolean ar) {
        if(m.startsWith("relax:")){
            java.util.Map<String,Integer> track=java.util.Collections.singletonMap(m.substring(6),70);
            return mixer.play(c,track)>0?modeName(c,m):null;
        }
        switch (m) {
            case "tasbeeh":s.loopRaw(c,R.raw.dhikr_tasbeeh);return modeName(c,m);
            case "salat":s.loopRaw(c,R.raw.dhikr_salat);return modeName(c,m);
            case MIX:
                if (mixer.play(c, MixPlayer.saved(c)) > 0) return modeName(c, MIX);
                // nothing mixed yet: the built-in nature loop
            case NATURE: {
                s.loopRaw(c, R.raw.mix_nature);
                return ar ? "أصوات الطبيعة" : "Nature sounds";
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
                Ibtihal.Sheikh who = QuranLib.saver(c);
                if (who == null || who.tracks.isEmpty()) return null;
                int from = 0, surah = Integer.parseInt(Prefs.get(c, "surah", "1"));
                for (int i = 0; i < who.tracks.size(); i++) if (who.tracks.get(i).surah == surah) from = i;
                if (online(c)) chain(c, who.tracks, from, 0);
                else {
                    List<Ibtihal.Track> here = new java.util.ArrayList<>();
                    for (Ibtihal.Track r : who.tracks) if (Ibtihal.has(c, r)) here.add(r);
                    if (here.isEmpty()) return play(c, NATURE);
                    chain(c, here, 0, 0);
                }
                return who.name;
            }
            default: on = false; return null;
        }
    }

    private static boolean online(Context c) {
        android.net.ConnectivityManager m = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        android.net.NetworkCapabilities n = m == null ? null : m.getNetworkCapabilities(m.getActiveNetwork());
        return n != null && n.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    /** one after another; one that will not play is passed over, and after three in a row it gives way to nature sounds */
    private void chain(final Context c, final List<Ibtihal.Track> list, final int at, final int failures) {
        if (!on || at >= list.size()) return;
        s.play(Ibtihal.source(c, list.get(at)), failed -> {
            if (failed && failures >= 2) play(c, NATURE);
            else chain(c, list, at + 1, failed ? failures + 1 : 0);
        });
    }

    /** a scene's own blend of sounds */
    String blend(Context c, java.util.Map<String, Integer> mix) {
        on = true;
        PhoneExtra.stopMix();
        mixer.play(c, mix);
        Brain.voice(this);
        Brain.claimSound(c);
        return null;
    }

    void volume(float v) { s.volume(v); mixer.volume(v); }

    void stop() { on = false; Brain.silent(this); s.stop(); mixer.stop(); }
}
