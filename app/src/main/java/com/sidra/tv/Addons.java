package com.sidra.tv;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Sidra's own add-ons. None is on the home until the person turns it on; then it stands among the apps as one more icon,
 * and can be moved or hidden like any of them. Its code is part of Sidra: one that is off costs nothing.
 */
final class Addons {
    private Addons() { }

    static final class Addon {
        final String id, ar, en, aboutAr, aboutEn;
        final int icon, from, to;   // the picture, and the two colours of its tile
        Addon(String id, String ar, String en, String aboutAr, String aboutEn, int icon, int from, int to) {
            this.id = id; this.ar = ar; this.en = en; this.aboutAr = aboutAr; this.aboutEn = aboutEn; this.icon = icon; this.from = from; this.to = to;
        }
        String name(Context c) { return L.ar(c) ? ar : en; }
        String about(Context c) { return L.ar(c) ? aboutAr : aboutEn; }
    }

    static final Addon[] ALL = {
        new Addon("ramadan", "رمضان", "Ramadan", "إمساكية الشهر، والعد على الفطار والسحور", "The month's timetable, and the countdown to iftar and suhoor",
                R.drawable.ic_moon, 0xFF3B2F7A, 0xFF15123A),
        new Addon("adhan", "أصوات الأذان", "Adhan voices", "اسمع الأصوات واختر ما يرفع وقت الصلاة", "Hear the voices and choose the one for prayer time",
                R.drawable.ic_volume, 0xFF1F6B57, 0xFF0C2F28),
        new Addon("live", "خلفيات متحركة", "Live wallpapers", "مشاهد حية خلف الشاشة الرئيسية", "Moving scenes behind the home screen",
                R.drawable.ic_movie, 0xFF1E5C93, 0xFF0D2745),
        new Addon("adhkar", "أذكار وأحاديث", "Adhkar and hadith", "أذكار الصباح والمساء، وحديث اليوم بدرجة صحته", "Morning and evening adhkar, and a hadith of the day with its grade",
                R.drawable.ic_book, 0xFF7A4E2A, 0xFF33200F),
        new Addon("offline", "القرآن بدون نت", "Quran offline", "نزّل السور بصوت قارئك واسمعها بدون إنترنت", "Fetch surahs in your reciter's voice and hear them offline",
                R.drawable.ic_np_play, 0xFF1F5F6E, 0xFF0C2A32),
        new Addon("kids", "تحفيظ الأطفال", "Kids memorising", "اسمع الآية ثم ردّدها، من جزء عمّ", "Hear an ayah and say it back, from Juz Amma",
                R.drawable.ic_q_repeat, 0xFF8A3F5C, 0xFF3A1626),
        new Addon("husn", "الأذكار الصوتية", "Adhkar to hear", "اسمع الذكر وردّده، من حصن المسلم", "Hear each dhikr and say it, from Hisn al-Muslim",
                R.drawable.ic_bell, 0xFF3E6B3A, 0xFF172C16),
        new Addon("quran", "مكتبة القرآن", "Quran library", "كل القراء، سورة سورة، أونلاين أو على الجهاز", "Every reciter, surah by surah, online or on the TV",
                R.drawable.ic_book, 0xFF1D6F5C, 0xFF0B2C26),
        new Addon("ibtihal", "الابتهالات", "Ibtihalat", "مكتبة الشيوخ بمشغّل وقوائم وتنزيل", "The sheikhs' recordings, with a player, lists and downloads",
                R.drawable.ic_volume, 0xFF2C4A8A, 0xFF111D3A),
        new Addon("storage", "المساحة والتنظيف", "Storage and cleanup", "شوف إيه واخد المساحة وفضّيها", "See what takes the room, and free it",
                R.drawable.ic_refresh, 0xFF3C5A72, 0xFF162531),
    };

    /** the icon that opens the page of them all */
    static final Addon STORE = new Addon("store", "الإضافات", "Add-ons", "", "", R.drawable.ic_plus, 0xFF4A4D58, 0xFF22242B);

    private static final String PREFIX = "sidra.addon.";

    static boolean is(String pkg) { return pkg.startsWith(PREFIX); }

    static String pkg(Addon a) { return PREFIX + a.id; }

    static Addon of(String pkg) {
        if (pkg(STORE).equals(pkg)) return STORE;
        for (Addon a : ALL) if (pkg(a).equals(pkg)) return a;
        return null;
    }

    static boolean on(Context c, Addon a) { return Prefs.get(c, "addon_" + a.id, "0").equals("1"); }

    static void set(Context c, Addon a, boolean on) {
        Prefs.put(c, "addon_" + a.id, on ? "1" : "0");
        Prefs.bump(c);   // the home draws its apps again
    }

    /** the page an add-on opens */
    static Intent open(String id) {
        switch (id) {
            case "ramadan": return page("RamadanActivity");
            case "adhan": return page("AdhanActivity");
            case "adhkar": return page("AdhkarActivity");
            case "offline": return page("OfflineQuranActivity");
            case "kids": return page("KidsActivity");
            case "husn": return page("HusnActivity");
            case "ibtihal": return page("IbtihalActivity");
            case "quran": return page("QuranLibActivity");
            case "storage": return page("StorageActivity");
            case "live": return page("GalleryActivity").putExtra("tab", 1);
            default: return page("AddonsActivity");
        }
    }

    private static Intent page(String name) { return new Intent().setClassName(BuildConfig.APPLICATION_ID, "com.sidra.tv." + name); }

    /** the tile among the apps: its two colours, its picture and its name */
    static Bitmap tile(Context c, Addon a, int w, int h) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, h, a.from, a.to, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h, p);
        Drawable icon = c.getDrawable(a.icon).mutate();
        icon.setTint(0xFFFFFFFF);
        int s = Math.round(h * 0.42f), top = Math.round(h * 0.17f);
        icon.setBounds((w - s) / 2, top, (w + s) / 2, top + s);
        icon.draw(cv);
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setTypeface(Fonts.bold(c));
        text.setColor(0xFFFFFFFF);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(h * 0.14f);
        String name = a.name(c);
        while (text.measureText(name) > w * 0.9f && text.getTextSize() > 8) text.setTextSize(text.getTextSize() - 1);
        cv.drawText(name, w / 2f, h * 0.83f, text);
        return out;
    }
}
