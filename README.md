<div align="center">

<img src="docs/screenshots/banner.png" alt="Sidra TV" width="420">

# Sidra TV · سِدرة

**A premium, light Arabic launcher for Android TV.**
Prayer times, dhikr reminders, a backgrounds gallery, relaxing scenes and sounds, a screensaver and a phone remote, in a calm glass design.

<p><a href="README.md"><img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/lang-en-on.png" alt="English" height="32"></a><a href="README.ar.md"><img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/lang-ar-off.png" alt="العربية" height="32"></a></p>

<p>
  <a href="https://github.com/Diagoo1/Sidra-TV/releases/latest/download/Sidra.apk"><img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/get-apk-en.png" alt="Download the APK" height="58"></a>
  <a href="https://github.com/Diagoo1/Sidra-TV/releases/latest"><img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/get-github-en.png" alt="Get it on GitHub" height="58"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Diagoo1/Sidra-TV"><img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/get-obtainium-en.png" alt="Get it on Obtainium" height="58"></a>
</p>
<p>
  <img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/android-en.png" alt="Android TV 8.0+" height="32">
  <a href="https://github.com/Diagoo1/Sidra-TV/releases/latest"><img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/release-en.png" alt="Latest release" height="32"></a>
  <a href="https://github.com/Diagoo1/Sidra-TV/releases"><img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/downloads-en.png" alt="Downloads" height="32"></a>
  <br>
  <a href="https://github.com/Diagoo1/Sidra-TV/releases/latest"><img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/signed-en.png" alt="Signed APK, SHA-256" height="32"></a>
  <a href="https://diagoo1.github.io/Sidra-TV/"><img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/website-en.png" alt="Website" height="32"></a>
</p>

</div>

<p align="center"><img src="docs/screenshots/en/home.jpg" alt="Sidra home screen" width="860"></p>

## What you get

| | |
|---|---|
| 📖 **The Mushaf** | Reading, index, ayah-by-ayah recitation and tafsir, all with the remote. |
| 🌤️ **Atmosphere** | Photos, glass tint, lighting and nature sound that follow dawn, day, sunset, night, Friday, Ramadan and Eid, or your own mood. |
| 🕌 **Prayer & adhkar** | Times for your city, the Madinah adhan, a reminder before it, iqama. Morning and evening adhkar, and light salawat and tasbeeh reminders that stay out of the way while media plays. |
| 👨‍👩‍👧 **Family session** | Read or reflect together, dhikr, 34 Quran stories with a drawing each, short lessons on wudu, prayer and manners, a family quiz, and a household khatma (several khatmas, with an archive). |
| 🧠 **Sidra's brain** | Notices and sounds respect what is on screen and stay out of the adhan's way. Ready rules (easier nights, calm sleep, Friday, morning and evening adhkar): one press on, one press back. |
| 🖼️ **Backgrounds** | Photo library, live wallpaper, your own photos, random mix. |
| 🎧 **Relax and sleep** | Scenes, a sound mixer and a sleep timer. |
| 🌙 **Screensaver** | Starts after a time you choose, with nature, Quran or radio sound, and ends by itself. |
| ⛅ **Weather** | Now and the week ahead. |
| 📱 **Phone remote** | A page on your home network with a pairing code: arrows, OK, back, home, sending photos and links, house messages (now or later, with history and cancel), and a code to continue the Mushaf on the phone. |
| 🔄 **In-app updates** | Settings, Updates. |
| 🧰 **TV setup** | Permissions, default home, arrows service, faster animations and turning unwanted apps off (reversible) and Fix it, all from the TV. |
| 🧒 **Profiles and locks** | Profiles, parental control, locked and hidden apps, guest mode and guest Wi-Fi. |
| ♿ **Accessibility** | Reduced motion, higher contrast and spoken labels. |
| 🕐 **Clock and language** | 12 / 24-hour clock, Arabic and English. |

> The quiz questions, the lesson pages and the Eid takbeer and Arafah texts have **not been reviewed yet**; the quiz and lesson screens say so.

> **Permissions you may be asked for:** *location*, only so Android lets Sidra show your Wi-Fi network's name; *photos*, only when you open the page that adds photos from the TV. Both are optional.

<p align="center"><img src="docs/screenshots/en/dev.jpg" alt="Developer card" width="420"></p>

## Set up your TV in one press

After installing the app: **Sidra → Settings → Device and maintenance → TV setup**

<p align="center"><img src="docs/screenshots/setup-en.png" alt="Settings, then Device and maintenance, then TV setup, then Start setup" width="100%"></p>

| Button | What it does |
|---|---|
| ✅ **Start setup** | Makes Sidra your home screen, grants its permissions and speeds the TV up |
| 🧹 **Clean up apps** | You choose for each app: keep it, turn it off or remove it |
| ↩️ **Undo** | Brings back the old home screen and the apps you turned off (removed apps stay removed) |

> Turn on **USB debugging** before you start, and turn it off when you finish.

## Install: pick a way

| Way | You need | Time |
|---|---|---|
| **① The TV alone** (easiest) | the TV and its remote | 5 min |
| **② From an Android phone** | a phone on the same Wi-Fi, Termux | 10 min |
| **③ From a computer** | a computer on the same Wi-Fi | 5 min |

> Installing the app does not by itself make it your home screen or grant its permissions. **TV setup** (inside the app) or the install script does that, and everything can be undone.

### ① The TV alone
1. **Turn on debugging:** Settings, Device preferences, About, press OK on **Build** seven times, then Developer options, turn on **USB debugging**.
2. **Install the app.** Put the **Downloader** app on the TV, open it and type the code **`2675484`** (or the link below), then Go and Install (allow Downloader to install apps if it asks):
   `https://github.com/Diagoo1/Sidra-TV/releases/latest/download/Sidra.apk`
3. **Open Sidra, then Settings, then Device and maintenance, then «TV setup»** and press **Start setup**. The TV asks «Allow USB debugging?»: choose **Always allow**. Sidra then grants its own permissions, switches on the arrows service, makes itself the home screen and speeds the animations up. The key it used is deleted when it finishes.
4. When you are done, turn USB debugging off.

### ② From an Android phone
1. On the TV, turn on debugging as in step 1 above and note the TV's address (Settings, Network).
2. On the phone install **Termux**, then:
   ```
   pkg install android-tools curl
   curl -L -o install.sh https://raw.githubusercontent.com/Diagoo1/Sidra-TV/main/scripts/install.sh
   sh install.sh <the-TV-address>
   ```
3. Accept the TV's «Allow USB debugging?» prompt. The script installs Sidra and sets it up like TV setup does.

### ③ From a computer
- **Windows:** `powershell -ExecutionPolicy Bypass -File scripts\install.ps1 -Ip <the-TV-address>` (adb is downloaded for you).
- **macOS / Linux:** `sh scripts/install.sh <the-TV-address>` (needs `adb` and `curl`).

### After installing
- **Updates:** Settings, **Updates**. It checks the latest release here, downloads it and installs it over the old one with no conflict, and your settings stay.
- **Put it back as it was:** TV setup, **Undo**. Apps you turned off come back, animations return to normal and the arrows service is switched off. To remove the app, use Android's own Uninstall.
- **Arrows inside other apps:** the phone page (control centre, phone button) drives Sidra's own screens by itself; inside other apps it needs the **Sidra** accessibility service, which TV setup switches on. The same service makes the remote's app buttons (Netflix, YouTube…) keep working once the maker's launcher is off; teach it any button in Settings, **Remote buttons**.

## A look inside

| | |
|---|---|
| <img src="docs/screenshots/en/atmosphere.jpg" alt="Atmosphere" width="100%"> | <img src="docs/screenshots/en/majlis.jpg" alt="The family session" width="100%"> |
| **Atmosphere**: photos, glass and sound that follow dawn, day, sunset, night, Friday, Ramadan and Eid | **The family session**: read, reflect or remember together, for 5, 10 or 15 minutes |
| <img src="docs/screenshots/en/stories.jpg" alt="Quran stories" width="100%"> | <img src="docs/screenshots/en/kids.jpg" alt="Kids" width="100%"> |
| **Quran stories**: 34 stories recited from the Mushaf, each with a drawing | **Kids' memorising**: hear the verse, then repeat it |
| <img src="docs/screenshots/en/mushaf.jpg" alt="The Mushaf" width="100%"> | <img src="docs/screenshots/en/mushaf-index.jpg" alt="Mushaf index" width="100%"> |
| **The Mushaf**: the Madinah pages as they are, turned like a book, with recitation | **Index**: surahs and juz, then the book opens where you chose |
| <img src="docs/screenshots/en/mushaf-tafsir.jpg" alt="Tafsir" width="100%"> | <img src="docs/screenshots/en/settings.jpg" alt="settings" width="100%"> |
| **Tafsir**: beside the page, Al-Muyassar or Al-Mukhtasar | **Settings**: everything from the remote |
| <img src="docs/screenshots/en/screensaver.jpg" alt="Screensaver" width="100%"> | <img src="docs/screenshots/en/control.jpg" alt="Control centre" width="100%"> |
| **Screensaver**: a big clock, a verse, the next prayer and the next occasion | **Control centre**: Wi-Fi name, sound, calm sleep, screensaver and more |
| <img src="docs/screenshots/en/gallery.jpg" alt="Backgrounds gallery" width="100%"> | <img src="docs/screenshots/en/relax.jpg" alt="Relaxing scenes" width="100%"> |
| **Backgrounds**: a library you download from, your own photos, or a random mix | **Relax**: full-screen scenes with the sound you choose |
| <img src="docs/screenshots/en/mixer.jpg" alt="Sound mixer" width="100%"> | <img src="docs/screenshots/en/sleep.jpg" alt="Calm sleep" width="100%"> |
| **Sound mixer**: rain, thunder, waves, streams and more, up to five at once | **Calm sleep**: a timer that lowers the sound and dims the screen |
| <img src="docs/screenshots/en/addons.jpg" alt="Add-ons" width="100%"> | <img src="docs/screenshots/en/quran-library.jpg" alt="Quran library" width="100%"> |
| **Add-ons**: add only what you want to the home screen | **Quran library**: reciters with their pictures, whole or rare recordings |
| <img src="docs/screenshots/quran-player.jpg" alt="Player" width="100%"> | <img src="docs/screenshots/en/storage.jpg" alt="Space and cleanup" width="100%"> |
| **Player**: a picture, a seek line, next and repeat | **Space and cleanup**: where the room went, and a safe clean-up |
| <img src="docs/screenshots/en/husn.jpg" alt="Adhkar" width="100%"> | <img src="docs/screenshots/en/ramadan.jpg" alt="Ramadan" width="100%"> |
| **Adhkar and hadith**: morning, evening and the hadith of the day | **Ramadan**: the days left and the imsak and iftar table |

**[See more: every screen →](docs/screenshots/en/README.md)**

## What's new in 0.15.0 (beta)
- **Faster home:** up from a cold start in about 1.1 s instead of 1.9 s, with smoother motion.
- **The family session and Quran stories:** a guided sitting around one story, and the remaining stories as told by Ibn Kathir.
- **Guest Wi-Fi, Fix it, a new city picker** by country and governorate, and several khatmas with an archive.
- **Atmosphere:** photos, glass tint, lighting and nature sound that follow dawn, day, sunset, night, Friday, Ramadan and Eid, or your own mood.
- **Ready rules:** easier nights, calm sleep, Friday, morning and evening adhkar; one press on, one press back.
- **Sidra's brain:** notices and sounds respect what is on screen and stay out of the adhan's way.
- **House messages:** send now or later from your phone, with history, cancel and a repeat limit.
- **Accessibility:** reduced motion, higher contrast and spoken labels.
- **Clearer settings:** a fuller Settings search, and TV settings shared across profiles.

**[Every release's notes →](CHANGELOG.md)**

## Build
```
./gradlew assembleRelease
```
Edit `VERSION` first (the version code comes from it). Releases are signed with one stable key so each update installs over the last.

## Project layout
| Path | What it is |
|---|---|
| `app/` | the launcher (Java, native views, no libraries) |
| `scripts/` | install scripts for Windows, macOS, Linux and Termux |
| `docs/` | the website (GitHub Pages) and screenshots |

## Sources and credits
Parts of Sidra come from open-source projects, and their rights belong to their authors. [View sources](NOTICE.md)

---
<p align="center"><a href="https://github.com/Diagoo1"><img src="https://raw.githubusercontent.com/Diagoo1/Sidra-TV/badges/signature-en.png" alt="Made with love by Tarek Sadek" height="58"></a></p>
