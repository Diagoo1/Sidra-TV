# Sidra TV · سِدرة

A premium, light Arabic launcher for Android TV. Native Java, no widgets, no heavy background work: it updates only when something changes.

**Site:** https://diagoo1.github.io/Sidra-TV/ · **Download:** [latest release](https://github.com/Diagoo1/Sidra-TV/releases/latest)

## What it does
- Home with glass cards over rotating photos; every element can be hidden from Settings. Arabic and English.
- Prayer times for your city, the Madinah adhan, a reminder before it, iqama.
- Dhikr reminders (salawat and tasbeeh) as a small notch that drops from the top, with its own sound, frequency and duration; can be silent or hidden while media plays.
- Screensaver that starts from the home after a time you choose, with nature, Quran or radio sound, and ends by itself.
- Phone remote: a page on your home network with a pairing code. Arrows work inside other apps once the Sidra accessibility service is switched on (it reads nothing; it only acts on a key from the phone).
- Profiles, parental control, locked and hidden apps, 12/24-hour clock.
- In-app updates: Settings, Developer, Update. It checks the latest GitHub release, downloads the APK and installs it over the old one.

## Install
1. Download `Sidra-x.y.z.apk` from the [Releases](https://github.com/Diagoo1/Sidra-TV/releases) page (for example with the Downloader app on the TV) and install it.
2. Settings, Default home screen, to make Sidra your home.
3. Later versions: Settings, Developer, Update.

Requires Android 8 (API 26) or newer.

## Build
```
./gradlew assembleRelease
```
Set `VERSION` first; the version code is derived from it. Releases are signed with one stable key so updates install over each other.

## Credits
See [NOTICE.md](NOTICE.md). Design follows APL Launcher (MIT).

---

# سِدرة

لانشر عربي فاخر وخفيف لتلفزيون أندرويد، مكتوب بـ Java الأصلية، بلا ويدجت ولا عمل ثقيل في الخلفية: لا يتحدّث إلا عند التغيير.

**الموقع:** https://diagoo1.github.io/Sidra-TV/ · **التحميل:** [آخر إصدار](https://github.com/Diagoo1/Sidra-TV/releases/latest)

## المميزات
- شاشة رئيسية ببطاقات زجاجية فوق صور متبدّلة، وكل عنصر قابل للإخفاء. عربي وإنجليزي.
- مواقيت الصلاة لمدينتك، أذان المدينة، تنبيه قبل الأذان وإقامة.
- أذكار منبّهة (الصلاة على النبي والتسبيح) كنوتش خفيف ينزل من أعلى الشاشة، بصوتها ومدة ظهورها وتكرارها، وتظهر بلا صوت أو تُخفى أثناء تشغيل ميديا.
- شاشة توقف تبدأ من الشاشة الرئيسية بعد المدة التي تختارها، بصوت طبيعة أو قرآن أو إذاعة، وتنتهي بنفسها.
- تحكم من الهاتف بكود اقتران، والأسهم تعمل داخل التطبيقات الأخرى بعد تفعيل خدمة الإتاحة «سِدرة».
- ملفات شخصية، رقابة أبوية، تطبيقات مقفلة ومخفية، ساعة 12/24.
- تحديث من داخل التطبيق: الإعدادات ← المطوّر ← تحديث.

## التثبيت
نزّل `Sidra-x.y.z.apk` من صفحة الإصدارات وثبّته، ثم اجعل سِدرة الشاشة الرئيسية الافتراضية. التحديثات بعد ذلك من داخل التطبيق.

---
صُنع بكل ♥ بواسطة طارق صادق · Made with ♥ by Tarek Sadek · tarek.sadek44@gmail.com
