<div align="center">

<img src="docs/screenshots/banner.png" alt="Sidra TV" width="420">

# Sidra TV · سِدرة

**A premium, light Arabic launcher for Android TV.**
Prayer times, dhikr reminders, a backgrounds gallery, relaxing scenes and sounds, a screensaver and a phone remote, in a calm glass design.

[**العربية**](README.ar.md) · **English**

[![Download](https://img.shields.io/badge/Download-APK-d9b25f?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Diagoo1/Sidra-TV/releases/latest)

[![Release](https://img.shields.io/github/v/release/Diagoo1/Sidra-TV?color=d9b25f)](https://github.com/Diagoo1/Sidra-TV/releases)
[![Platform](https://img.shields.io/badge/platform-Android%20TV%208%2B-3ddc84.svg)](#install-pick-a-way)
[![Languages](https://img.shields.io/badge/UI-Arabic%20%7C%20English-555.svg)](#)
[![Website](https://img.shields.io/badge/site-diagoo1.github.io%2FSidra--TV-d9b25f.svg)](https://diagoo1.github.io/Sidra-TV/)

</div>

<p align="center"><img src="docs/screenshots/home.jpg" alt="Sidra home screen" width="860"></p>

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
3. **Open Sidra, then Settings, then «TV setup»** and press **Start setup**. The TV asks «Allow USB debugging?»: choose **Always allow**. Sidra then grants its own permissions, switches on the arrows service, makes itself the home screen and speeds the animations up. The key it used is deleted when it finishes.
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
- **Updates:** Settings, Developer, **Update**. It checks the latest release here, downloads it and installs it over the old one with no conflict, and your settings stay.
- **Put it back as it was:** TV setup, **Undo**. Apps you turned off come back, animations return to normal and the arrows service is switched off. To remove the app, use Android's own Uninstall.
- **Arrows inside other apps:** the phone page (control centre, phone button) drives Sidra's own screens by itself; inside other apps it needs the **Sidra** accessibility service, which TV setup switches on. The same service makes the remote's app buttons (Netflix, YouTube…) keep working once the maker's launcher is off; teach it any button in Settings, **Remote buttons**.

## A look inside

| | |
|---|---|
| <img src="docs/screenshots/screensaver.jpg" alt="Screensaver" width="100%"> | <img src="docs/screenshots/control.jpg" alt="Control centre" width="100%"> |
| **Screensaver**: a big clock, a verse, the next prayer and the next occasion | **Control centre**: Wi-Fi name, sound, calm sleep, screensaver and more |
| <img src="docs/screenshots/gallery.jpg" alt="Backgrounds gallery" width="100%"> | <img src="docs/screenshots/relax.jpg" alt="Relaxing scenes" width="100%"> |
| **Backgrounds**: a library you download from, your own photos, or a random mix | **Relax**: full-screen scenes with the sound you choose |
| <img src="docs/screenshots/mixer.jpg" alt="Sound mixer" width="100%"> | <img src="docs/screenshots/sleep.jpg" alt="Calm sleep" width="100%"> |
| **Sound mixer**: rain, thunder, waves, streams and more, up to five at once | **Calm sleep**: a timer that lowers the sound and dims the screen |

## What's new
- **Backgrounds gallery** in three tabs: photos, live wallpapers and relaxing scenes. Photos are downloaded only when you pick them.
- **Your own photos:** send them from your phone, or pick them from the TV or a USB stick.
- **Random mix**, changing every 1, 5, 15, 30 or 60 minutes.
- **Live wallpaper:** a fireplace.
- **Relaxing scenes** with their own sound, your mix, Quran radio, a reciter, nature sounds or silence.
- **Sound mixer** and **calm sleep**.
- **Weather** with icons and a week's forecast.
- A tidier **control centre** that shows the Wi-Fi network's name, simpler profile icons and a centred screensaver.

## What you get

| | |
|---|---|
| 🕌 **Prayer & adhkar** | Times for your city, the Madinah adhan, a reminder before it, iqama. Morning and evening adhkar, and light salawat and tasbeeh reminders that stay out of the way while media plays. |
| 🖼️ **Backgrounds** | Photo library, live wallpaper, your own photos, random mix. |
| 🎧 **Relax and sleep** | Scenes, a sound mixer and a sleep timer. |
| 🌙 **Screensaver** | Starts after a time you choose, with nature, Quran or radio sound, and ends by itself. |
| ⛅ **Weather** | Now and the week ahead. |
| 📱 **Phone remote** | A page on your home network with a pairing code: arrows, OK, back, home, and sending photos. |
| 🔄 **In-app updates** | Settings, Developer, Update. |
| 🧰 **TV setup** | Permissions, default home, arrows service, faster animations and turning unwanted apps off (reversible), all from the TV. |
| 🧒 **Profiles and locks** | Profiles, parental control, locked and hidden apps. |
| 🕐 **Clock and language** | 12 / 24-hour clock, Arabic and English. |

> **Permissions you may be asked for:** *location*, only so Android lets Sidra show your Wi-Fi network's name; *photos*, only when you open the page that adds photos from the TV. Both are optional.

<p align="center"><img src="docs/screenshots/apps.jpg" alt="All apps" width="420"> <img src="docs/screenshots/dev.jpg" alt="Developer card" width="420"></p>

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

## Credits
See [NOTICE.md](NOTICE.md). The design follows APL Launcher (MIT); the in-TV setup idea follows UrTV.

---
Made with ♥ by **Tarek Sadek** · tarek.sadek44@gmail.com
