package com.sidra.tv;

import android.content.Context;

import java.time.LocalDate;
import java.util.Calendar;

/**
 * The Mushaf's themes: colours only. Every theme shares the same page geometry, the same text and the same ornament,
 * so a theme costs a few numbers, never another copy of the data, the font or the pages.
 */
final class MushafThemeEngine {
    static final class Theme {
        final String ar, en;
        /** the page, its edges, the Quran's ink, the two golds, the binding, headings, the chosen ayah, the room around the book */
        final int paper, edge, ink, gold, gold2, cover, title, highlight, room;
        final boolean light, minimal;

        private Theme(String ar, String en, boolean light, boolean minimal, int paper, int edge, int ink, int gold, int gold2, int cover, int title, int highlight, int room) {
            this.ar = ar;
            this.en = en;
            this.light = light;
            this.minimal = minimal;
            this.paper = paper;
            this.edge = edge;
            this.ink = ink;
            this.gold = gold;
            this.gold2 = gold2;
            this.cover = cover;
            this.title = title;
            this.highlight = highlight;
            this.room = room;
        }
    }

    static final Theme[] ALL = {
            new Theme("كلاسيك فاخر (عاجي وزمردي)", "Classic Premium", true, false,
                    0xFFF8F3E7, 0xFFE8DDC5, 0xFF202820, 0xFFB49A61, 0xFFD5C39A, 0xFF193D32, 0xFF345044, 0xFFE7DEBE, 0xFF101816),
            new Theme("ليلي فاخر", "Midnight Premium", false, false,
                    0xFF151B20, 0xFF0D1216, 0xFFECE5D6, 0xFFB8A16A, 0xFF665B40, 0xFF080D12, 0xFFC9B47C, 0x40B8A16A, 0xFF030405),
            new Theme("زمردي ملكي", "Royal Emerald", false, false,
                    0xFF112E27, 0xFF0B221D, 0xFFF1E9D6, 0xFFC6AA70, 0xFF70633F, 0xFF071B17, 0xFFD6BF8A, 0x40C6AA70, 0xFF030907),
            new Theme("ياقوتي ملكي", "Royal Sapphire", false, false,
                    0xFF13213B, 0xFF0C172C, 0xFFEFE8D8, 0xFFC2AA74, 0xFF6C6044, 0xFF0A1226, 0xFFD4BF8E, 0x40C2AA74, 0xFF04070E),
            new Theme("بسيط ونقي", "Pure Minimal", true, true,
                    0xFFFBFAF6, 0xFFE9E7E0, 0xFF1B1D1B, 0xFFA79F8C, 0xFFD6D2C6, 0xFF303432, 0xFF4C524E, 0xFFE8E5D8, 0xFF121413),
            new Theme("مخطوطة عتيقة", "Vintage Manuscript", true, false,
                    0xFFF1E5C8, 0xFFDDC99F, 0xFF2A1F12, 0xFF8E6C30, 0xFFC0A36C, 0xFF4A2B1B, 0xFF5C3B1F, 0xFFE3CD95, 0xFF16100B),
            new Theme("أبيض وفيروزي", "White and teal", true, false,
                    0xFFF7F8FB, 0xFFE4E7EE, 0xFF15162A, 0xFF127566, 0xFF8FC4BA, 0xFF12343B, 0xFF1F5C52, 0xFFD5ECE7, 0xFF0C1216),
    };

    static final int CLASSIC = 0, MIDNIGHT = 1;
    /** the person's choice "automatic": classic while the sun is up, midnight after it sets */
    static final int AUTO = -1;

    static int resolve(Context c, int choice) {
        if (choice >= 0 && choice < ALL.length) return choice;
        Calendar now = Place.calendar(c);
        double hour = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0;
        double[] t = Place.times(c, LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH)));
        return hour >= t[PrayerTimes.SUNRISE] && hour < t[PrayerTimes.MAGHRIB] ? CLASSIC : MIDNIGHT;
    }
}
