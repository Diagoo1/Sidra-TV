package com.sidra.tv;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Test builds only. Puts the real alarm a few seconds ahead, so the reminder arrives the way it does on any day:
 *   adb shell am broadcast -n com.sidra.tv.app/com.sidra.tv.TestHook --es what adhan --ei secs 30     (what: adhan | dhikr | routine, with --es kind quiet|quran|sleep|morning|evening; --ei kind 1 = the reminder before the adhan)
 * Send it after the video is already on screen. Nothing to restore: the receiver sets the true next time after it rings.
 */
public class TestHook extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Context app = c.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        long at = System.currentTimeMillis() + Math.max(5, i.getIntExtra("secs", 30)) * 1000L;
        // --es what moment --es kind maghrib|fajr|kahf, or --es what time --es kind dawn|day|sunset|night; "off" clears either
        String what = i.getStringExtra("what"), k = i.getStringExtra("kind");
        if ("moment".equals(what) || "time".equals(what)) {
            if ("moment".equals(what)) Moments.forced = "off".equals(k) ? null : k; else Backdrop.forcedTime = "off".equals(k) ? null : k;
            Prefs.bump(app);
            return;
        }
        // --es what link: the question a link from a phone brings up
        if ("link".equals(what)) { Send.ask(app, "https://example.com", "example.com"); return; }
        if ("get".equals(what)) { android.util.Log.i("SidraBrain", "get " + k + "=" + Prefs.get(app, k, "(unset)")); return; }
        // --es what places: the cities file pushed to the app's outside folder, taken as if it had been downloaded
        if ("places".equals(what)) {
            java.io.File to = Library.file(app, Cities.FILE);
            to.getParentFile().mkdirs();
            try { java.nio.file.Files.copy(new java.io.File(app.getExternalFilesDir(null), "places.dat").toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
            catch (java.io.IOException e) { android.util.Log.i("SidraBrain", "places " + e); }
            return;
        }
        // --es what send --es kind "a link or words": the question «from a phone» as it would come
        if ("send".equals(what)) { String to = Send.target(k); android.util.Log.i("SidraBrain", "send " + to + " " + (to != null && Send.ask(app, to, k))); return; }
        // --es what bridge --es kind mushaf|tafsir|hadith [--es at n] [--es ayah n]: the page a phone would get, written to the app's outside folder
        if ("bridge".equals(what)) {
            new Thread(() -> {
                try (java.io.Writer w = new java.io.OutputStreamWriter(new java.io.FileOutputStream(new java.io.File(app.getExternalFilesDir(null), "bridge.html")), "UTF-8")) {
                    w.write(String.valueOf(Bridge.page(app, k, i.getStringExtra("at"), i.getStringExtra("ayah"))));
                    android.util.Log.i("SidraBrain", "bridge written");
                } catch (Exception e) { android.util.Log.i("SidraBrain", "bridge " + e); }
            }).start();
            return;
        }
        // --es what guests --es kind on|off: guest mode, as the scenes page switches it
        if ("guests".equals(what)) { Scenes.setGuests(app, "on".equals(k)); return; }
        if ("pure".equals(what)) { final MainActivity m = MainActivity.front; if (m != null) m.runOnUiThread(m.goPure); return; }
        if ("lang".equals(what)) { L.setLang(app, i.getStringExtra("v")); return; }
        if ("depthget".equals(what)) {   // the real download of a scene from the library, as the gallery does it
            final String id = i.getStringExtra("v");
            new Thread(() -> {
                DepthScenes.refresh(app);
                DepthScenes.Scene sc = DepthScenes.byId(app, id);
                android.util.Log.i("SidraBrain", "depthget " + id + " " + (sc != null && DepthScenes.download(app, sc, null)));
            }).start();
            return;
        }
        if ("fontin".equals(what)) {   // fonts pushed to files/fontin/ are taken into the library folder
            java.io.File[] fs = new java.io.File(app.getExternalFilesDir(null), "fontin").listFiles();
            try { if (fs != null) for (java.io.File f : fs) { java.io.File to = Library.file(app, "fonts/" + f.getName()); to.getParentFile().mkdirs(); java.nio.file.Files.copy(f.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); } }
            catch (java.io.IOException e) { android.util.Log.i("SidraBrain", "fontin " + e); }
            android.util.Log.i("SidraBrain", "fontin " + (fs == null ? 0 : fs.length));
            return;
        }
        // the sounds that can play behind another app: --es what mix (the saved mix, as the phone starts it) | quran --ei n surah | radio
        // --es what soundin: library files pushed to the app's outside folder (soundin/): catalog.json and the sounds
        if ("soundin".equals(what)) {
            java.io.File[] fs = new java.io.File(app.getExternalFilesDir(null), "soundin").listFiles();
            if (fs != null) for (java.io.File f : fs) try {
                java.io.File to = Library.file(app, (f.getName().endsWith(".json") ? "" : "sounds/") + f.getName());
                to.getParentFile().mkdirs();
                java.nio.file.Files.copy(f.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException e) { android.util.Log.i("SidraBrain", "soundin " + e); }
            android.util.Log.i("SidraBrain", "soundin " + (fs == null ? 0 : fs.length));
            return;
        }
        if ("mix".equals(what)) { android.util.Log.i("SidraBrain", "mix " + PhoneExtra.startMix(app)); return; }
        if ("quran".equals(what)) { QuranPlayer.start(app, i.getIntExtra("n", 112)); return; }
        if ("toggle".equals(what)) { QuranPlayer.toggle(app); return; }
        if ("state".equals(what)) { android.util.Log.i("SidraBrain", "state quran=" + QuranPlayer.playing + " paused=" + QuranPlayer.paused); return; }
        // --es what card --es v type --ei n scale: one floating card over everything
        if ("card".equals(what)) {
            FloatingCardsConfig f = FloatingCardsConfig.defaults();
            FloatingCardsConfig.CardSpec s = FloatingCardsConfig.defaultFirstCard();
            if (i.getStringExtra("v") != null) s.type = i.getStringExtra("v");
            s.scale = i.getIntExtra("n", 100) / 100f;
            s.fontScale = Math.max(0.70f, Math.min(1.50f, s.scale + 0.10f));
            f.enabled = true;
            f.cards.clear();
            f.cards.add(s);
            FloatingCardsConfig.save(app, f);
            FloatingCardsService.sync(app);
            return;
        }
        if ("calm".equals(what)) { Scenes.setHush(app, 0); return; }
        if ("slow".equals(what)) { MushafActivity.ribbonStretch = i.getIntExtra("n", 1); return; }
        if ("journal".equals(what)) { android.util.Log.i("SidraBrain", Brain.journal(app)); return; }
        if ("session".equals(what)) { MajlisActivity.over(app); return; }
        // --es what depthin: the scene files pushed to the app's outside folder (depthin/), taken as if the library had given them
        if ("depthin".equals(what)) {
            java.io.File[] fs = new java.io.File(app.getExternalFilesDir(null), "depthin").listFiles();
            if (fs != null) for (java.io.File f : fs) try {
                java.io.File to = Library.file(app, "depth/" + f.getName());
                to.getParentFile().mkdirs();
                java.nio.file.Files.copy(f.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException e) { android.util.Log.i("SidraBrain", "depthin " + e); }
            android.util.Log.i("SidraBrain", "depthin " + (fs == null ? 0 : fs.length));
            return;
        }
        if ("pref".equals(what)) { Prefs.put(app, k, i.getStringExtra("v")); Prefs.bump(app); return; }
        // --es what open --es kind MushafActivity [--es page p] [--ei tab n] [--ei surah n]: any screen, for pictures of it
        if ("open".equals(what)) {
            Intent go = new Intent().setClassName(app, "com.sidra.tv." + k).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            if (i.getStringExtra("page") != null) go.putExtra("page", i.getStringExtra("page"));
            if (i.getStringExtra("id") != null) go.putExtra("id", i.getStringExtra("id"));
            for (String n : new String[] {"tab", "surah"}) if (i.hasExtra(n)) go.putExtra(n, i.getIntExtra(n, 0));
            if (i.hasExtra("hold")) go.putExtra("arrange", true);
            app.startActivity(go);
            return;
        }
        // a message set for later, rung in a few seconds through the real receiver
        if ("message".equals(what)) {
            Prefs.put(app, "messages", "1");
            Messages.allow(app, "test", true);
            // --ei secs n (default 5): goes through the real send path, so the queue, the id and the history are all exercised
            Messages.send(app, "test", "Test", "Scheduled message " + (System.currentTimeMillis() % 1000), 0 == i.getIntExtra("secs", 5) ? 0 : 1);
            return;
        }
        if ("routine".equals(i.getStringExtra("what"))) {
            String kind = i.getStringExtra("kind");
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, Routines.intent(app, kind == null ? "quiet" : kind, at));
        } else if ("dhikr".equals(i.getStringExtra("what"))) DhikrAlarm.set(app, am, at);
        else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, PrayerAlarm.intent(app, 3, at, i.getIntExtra("kind", PrayerAlarm.ADHAN)));
    }
}
