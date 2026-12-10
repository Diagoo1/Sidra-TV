<div align="center">

<img src="docs/screenshots/banner.png" alt="Sidra TV" width="420">

# Sidra TV · سِدرة

**A premium, light Arabic launcher for Android TV.**
Prayer times, dhikr reminders, a screensaver, a phone remote and a calm gold-and-glass design. Every element can be switched off.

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
2. **Install the app.** Put the **Downloader** app on the TV, open it and type this link, then Go and Install (allow Downloader to install apps if it asks):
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
- **Arrows inside other apps:** the phone page (control centre, phone button) drives Sidra's own screens by itself; inside other apps it needs the **Sidra** accessibility service, which TV setup switches on. It reads nothing and acts only on a key from your phone.

## What you get

| | | |
|---|---|---|
| <img src="docs/screenshots/home.jpg" alt="Home" width="100%"> | <img src="docs/screenshots/apps.jpg" alt="Apps" width="100%"> | <img src="docs/screenshots/settings.jpg" alt="Settings" width="100%"> |
| **Home** | **All apps** | **Settings** |

| | |
|---|---|
| 🕌 **Prayer & adhkar** | Times for your city, the Madinah adhan, a reminder before it, iqama. Salawat and tasbeeh reminders as a light notch that drops from the top; silent or hidden while media plays. |
| 🌙 **Screensaver** | Starts from the home after a time you choose, crossfading photos with nature, Quran or radio sound, and ends by itself. Never leaves the TV stuck on black. |
| 📱 **Phone remote** | A page on your home network with a pairing code: arrows, OK, back, home. |
| 🔄 **In-app updates** | Settings, Developer, Update. |
| 🧰 **TV setup** | Permissions, default home, arrows service, faster animations and turning unwanted apps off (reversible), all from the TV. |
| 🪟 **Glass and light** | Gold-and-charcoal glass over photo backgrounds; no widgets; it updates only when something changes. |
| 🧒 **Profiles and locks** | Profiles, parental control, locked and hidden apps. |
| 🕐 **Clock and language** | 12 / 24-hour clock, Arabic and English. |

<p align="center"><img src="docs/screenshots/dev.jpg" alt="Developer card" width="640"></p>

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
