package com.sidra.tv;

/**
 * What the search in the settings can find: the row's name as it is shown, other words for it, and where it is. A row renamed in
 * SettingsActivity is renamed here too.
 */
final class SettingsIndex {
    final int section;
    final String page, ar, en, also, parent, parentEn;

    private SettingsIndex(int section, String page, String ar, String en, String also, String parent, String parentEn) {
        this.section = section; this.page = page; this.ar = ar; this.en = en; this.also = also; this.parent = parent; this.parentEn = parentEn;
    }

    static final SettingsIndex[] ALL = {
        new SettingsIndex(0, "section", "اللون", "Colour", "theme ثيم الوان", null, null),
        new SettingsIndex(0, "section", "ضبابية الزجاج", "Glass blur", "blur زجاج تأثير", null, null),
        new SettingsIndex(0, "section", "الخلفيات والصور", "Backgrounds and photos", "wallpaper خلفية صور فيديو", null, null),
        new SettingsIndex(0, "section", "شاشة الترحيب", "Welcome screen", "welcome ترحيب لوجو", null, null),
        new SettingsIndex(0, "section", "الشاشة الرئيسية", "Home Screen", "home هوم", null, null),
        new SettingsIndex(0, "cards", "الشكل", "Look", "layout", "الشاشة الرئيسية", "Home Screen"),
        new SettingsIndex(0, "cards", "عناصر الشاشة", "Screen elements", "كروت الساعه التاريخ التحيه الدوك الطقس حاله الجهاز", "الشاشة الرئيسية", "Home Screen"),
        new SettingsIndex(0, "look", "ساعة الشاشة الرئيسية", "Home clock", "عقارب ساعه analog", "الشاشة الرئيسية", "Home Screen"),
        new SettingsIndex(1, "place", "المدينة", "City", "مكان بلد location", "الصلاة", "Prayer"),
        new SettingsIndex(1, "place", "طريقة الحساب", "Method", "ام القرى مواقيت", "الصلاة", "Prayer"),
        new SettingsIndex(1, "place", "حساب العصر", "Asr", "حنفي hanafi", "الصلاة", "Prayer"),
        new SettingsIndex(1, "place", "تعديل المواقيت", "Adjust the times", "دقايق فجر ظهر مغرب عشاء offset", "الصلاة", "Prayer"),
        new SettingsIndex(1, "place", "تعديل التاريخ الهجري", "Hijri date", "هلال رمضان", "الصلاة", "Prayer"),
        new SettingsIndex(1, "place", "تنبيه الصلاة", "Prayer Reminder", "اذان الأذان adhan اقامه الإقامة iqama", "الصلاة", "Prayer"),
        new SettingsIndex(1, "section", "أذكار منبّهة", "Dhikr Reminders", "ذكر تسبيح", null, null),
        new SettingsIndex(1, "section", "الأوضاع الخاصة", "Special Modes", "جمعه رمضان عيد ذي الحجه friday eid", null, null),
        new SettingsIndex(2, "section", "المصحف الشريف", "The Mushaf", "قران quran", null, null),
        new SettingsIndex(2, "section", "التلاوة", "Recitation", "قارئ شيخ reciter اذاعه radio", null, null),
        new SettingsIndex(3, "section", "أجواء الطبيعة", "Nature scenes", "مشاهد مطر بحر", null, null),
        new SettingsIndex(3, "section", "مازج الأصوات", "Sound mixer", "صوت مطر mixer", null, null),
        new SettingsIndex(3, "section", "النوم الهادئ", "Calm sleep", "مؤقت نوم sleep timer", null, null),
        new SettingsIndex(3, "section", "شاشة التوقف", "Screen Saver", "screensaver سكرين سيفر ساعه عقارب", null, null),
        new SettingsIndex(4, "section", "الإضافات", "Add-ons", "addons مكتبه", null, null),
        new SettingsIndex(4, "section", "حجم التطبيقات", "App size", "ايقونات", null, null),
        new SettingsIndex(4, "section", "عدد التطبيقات في الصف", "Apps in each row", "اعمده", null, null),
        new SettingsIndex(4, "section", "التطبيقات المخفية", "Hidden Apps", "اخفاء", null, null),
        new SettingsIndex(4, "section", "التطبيقات المثبتة", "Installed apps", "حذف الغاء تثبيت مسح uninstall", null, null),
        new SettingsIndex(5, "section", "الملفات الشخصية", "Profiles", "مستخدم حساب", null, null),
        new SettingsIndex(5, "section", "الرقابة الأبوية", "Parental Control", "رمز pin قفل اطفال", null, null),
        new SettingsIndex(5, "section", "مسح المستخدمة مؤخراً", "Clear recently used", "خصوصيه privacy سجل", null, null),
        new SettingsIndex(6, "section", "أزرار الريموت", "Remote buttons", "remote netflix youtube", null, null),
        new SettingsIndex(6, "section", "التحكم من الهاتف", "Phone Remote", "موبايل phone", null, null),
        new SettingsIndex(6, "section", "زر الترس في مركز التحكم", "The cog in the control centre", "settings", null, null),
        new SettingsIndex(7, "section", "اللغة", "Language", "عربي انجليزي", null, null),
        new SettingsIndex(7, "section", "نظام الساعة", "Clock format", "24 12", null, null),
        new SettingsIndex(7, "section", "شكل الأرقام", "Numbers", "123", null, null),
        new SettingsIndex(7, "section", "الموقع", "Location", "مدينه احداثيات", null, null),
        new SettingsIndex(7, "section", "شكل الطقس", "Weather look", "weather", null, null),
        new SettingsIndex(7, "section", "حجم الخط", "Text size", "font خط تكبير", null, null),
        new SettingsIndex(7, "section", "طريقة التنقل", "Moving around", "كبسوله animation", null, null),
        new SettingsIndex(8, "section", "إعداد تلفزيوني", "TV setup", "تجهيز setup تسريع", null, null),
        new SettingsIndex(8, "section", "المساحة والتنظيف", "Storage and cleanup", "تنظيف storage cache", null, null),
        new SettingsIndex(8, "section", "النسخ الاحتياطي", "Backup", "استرجاع restore", null, null),
        new SettingsIndex(8, "section", "الشاشة الرئيسية الافتراضية", "Default Home", "launcher", null, null),
        new SettingsIndex(8, "section", "منع الإعلانات", "Ad blocking", "dns adguard اعلانات", null, null),
        new SettingsIndex(8, "section", "النظام", "System", "اعدادات اندرويد واي فاي wifi شبكه", null, null),
        new SettingsIndex(8, "section", "الصلاحيات", "Permissions", "اذونات permissions", null, null),
        new SettingsIndex(8, "section", "التحديثات", "Updates", "تحديث update", null, null),
        new SettingsIndex(9, "credits", "المصادر والتراخيص", "Sources and licences", "رخص حقوق licences credits", "عن سِدرة", "About Sidra"),
        new SettingsIndex(8, "diag", "التشخيص", "Diagnostics", "مشكلة معلومات", "الجهاز والصيانة", "Device and maintenance"),
        new SettingsIndex(8, "help", "المساعدة", "Help", "شرح مساعده", "الجهاز والصيانة", "Device and maintenance"),
        new SettingsIndex(3, "routines", "الروتين اليومي", "Daily routines", "روتين جدول routine", "سكينة", "Serenity"),
        new SettingsIndex(6, "panel", "ترتيب مركز التحكم", "Arrange the control centre", "مركز التحكم panel arrange", "الريموت ومركز التحكم", "Remote and control centre"),
        new SettingsIndex(2, "khatma", "ختمة البيت", "Household khatma", "ختمه جزء khatma", "القرآن والتلاوات", "Quran and recitations"),
        new SettingsIndex(2, "section", "اللحظات", "Moments", "مغرب فجر جمعه الكهف moments", null, null),
        new SettingsIndex(2, "section", "المجلس", "The family session", "مسابقه سؤال وجواب قصص majlis quiz", null, null),
    };
}
