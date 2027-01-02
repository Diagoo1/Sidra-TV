# Sidra TV: release notes

[Back](README.md) · [عربي](CHANGELOG.ar.md)

## 0.27.3
- **The size of the figures alone:** a new choice for floating cards, “Card when text changes”: set it to Fixed to make the figures larger or smaller while the card stays, or to resize the card while the figures stay. The figures grow until the card is full.
- Smaller text sizes for floating cards: 50, 60 and 70%.
- The combined card no longer stretches across the whole screen.

## 0.27.2
- **The PIN for apps only:** a new choice in Parental Control, “Sidra's settings”: set it to Free and only the locked apps ask for the PIN. Parental control, backup, cleanup and profile limits still ask.
- Searching the settings no longer opens the Parental Control page without the PIN.

## 0.27.1
- **Urgent fix for ayah numbers:** on Android 11 and older, ayah numbers came out reversed (45 as 54) and many above 100 split into two circles. They are right again in the Mushaf, automatic scrolling, stories and adhkar. The text of the ayat was never affected.

## 0.27.0
- **Reading statistics:** a new button in the Mushaf's index shows how many ayat you read and how many you heard, as bars for the day, the week and the month, with your reading days in a row.
- **An honest number:** a page counts once it has stayed open for 20 seconds, and in automatic scrolling an ayah counts after it has gone past. Turning pages quickly counts nothing.
- **Yours alone:** each profile has its own numbers. They stay on the TV and in your backup. Counting starts with this version.

## 0.26.0
- **Listen while it scrolls:** in the scrolling Mushaf choose Listen. The reciter reads, the text moves with the recitation, and the ayah heard is lit. Left and right go to the next or the previous ayah.
- **Easier to find:** automatic scrolling is now a button in the Mushaf's index.
- **From the phone:** Sidra Mobile 0.7.0 starts and stops it, and changes its speed and letter size.

## 0.25.0
- **Read with automatic scrolling:** the Mushaf's text as one long page that moves by itself while you read. Nine speeds, six letter sizes, both letterings and all the Mushaf's colours. Open it from the Mushaf's menu, or from an ayah's options.
- **With the remote:** left and right change the speed, up and down move the text, OK stops. When you go back, the Mushaf opens at the ayah you reached.

## 0.24.0
- **An app from your phone:** send an APK from Sidra Mobile 0.6.0. The TV shows its name and installs it only after you approve with the remote.
- Only a paired phone can send, and never in guest mode. The app stores' edition does not install apps.

## 0.23.3
- **Supporters:** a new page under About for the people who stood behind the app.
- **Show or hide (since 0.23.2):** choose whether the clock, the date and the cards show on the home and on the screen saver.

## 0.23.2
- **Show or hide:** a new page in Settings hides the clock, the date or the cards, separately on the home screen and on the screen saver.
- **Floating cards:** the words and figures have their own size (80% to 200%), apart from the card size, and the lines can be drawn closer or farther apart.

## 0.23.1
- **Fixed:** the ayah numbers in the adhkar, the cards and the stories now sit inside their ornament, as in the Mushaf.
- **Fixed:** the brackets around an ayah looked like plain angles; they are ornate now.
- **The depth clock:** the hour has two figures (03:53), so the time sits evenly on both sides.

## 0.23.0
- **A new Mushaf page:** a decorated border, surah bands and a page medallion. The professional look is written in the King Fahd Complex's Hafs font and needs no download; the pages an earlier version downloaded are removed. The simple look keeps its lettering inside the same page. New colour: white and teal.
- **Fixed in the simple look:** an ayah's number could start the next line, three words were written as two, and words stood far apart.
- **Recitation in the Mushaf:** no gap between ayat. Under Settings, Quran: whole surah (Al-Husary, Al-Minshawi, Abdul Basit, Al-Afasy, Al-Muaiqly, Al-Ajamy), and the reading speed.

## 0.22.0
- **Your main date:** Hijri or Gregorian, under Settings, General and accessibility. It sits on top in bold with the other under it, on the home screen, the screen saver and the floating cards. Date style can make both alike. Hijri is the default.

## 0.21.3
- **Fixed the screensaver clock:** a digit moved to the other end of the time when the minute turned, so the clock read scrambled. The old digit's shadow no longer stays behind the new one.
- **Search and name keyboard:** added ى أ إ آ ئ ؤ.

## 0.21.2
- **The backup stays after Sidra is removed:** it is now kept in the TV's Downloads folder. After installing again: Settings, Backup, Look for an earlier copy. A factory reset still erases it, so keep a copy on the phone too.
- **The backup holds more:** the welcome picture, your own video, the guests' apps and the quiz's record. A large video (about 70 MB or more) is left out of the phone's copy. The PIN is never saved in any copy, nor the guest Wi-Fi password in the TV's.
- The depth scenes you chose are downloaded by themselves after a restore.
- Fixed: after a restore a card kept the app's old name until Sidra was started again.

## 0.21.1
- **The clock of the depth scenes, laid out anew:** it stands plainly behind the mountain, with its colon over the peak, even spaces between the digits, and the Arabic zero in its right place. When the minute turns, the old digit leaves before the new one comes, and nothing jumps when 9 turns to 10 or AM to PM.
- **App names:** under Settings, choose whether the name is inside the card, as now, or under it. The choice stays through updates.
- The sources and licences are now one page, with a code that opens them on GitHub.
- Fixed: a second mountain could appear on screens that are not 16:9, the mountain could show alone while Sidra opened, and the clock could follow a change of the TV's time up to a minute late.
- Fixed: pressing Up twice quickly could stop the page half-way.

## 0.21.0
- **Sidra as the TV's own screen saver:** Android itself starts it, so it comes in every app once the TV is left for the chosen time, and never while a video plays. It needs no Accessibility and nothing runs in the background for it. In the Screen Saver settings under "The TV's screen saver". It needs TV setup once, and the previous screen saver can be put back from the same place.
- When its time is over the TV goes to sleep. With the adhan reminder on, the screen only goes dark, so the adhan still arrives on time.
- The clock of a depth scene sometimes stood in front of the mountain instead of behind it.
- The button for it used to open a page many TVs do not have.
- TV setup switches it on, and allows Accessibility on Android 13 and later.

## 0.20.2
- Fixed the screen saver inside apps on TVs that close Sidra when an app such as YouTube opens: Sidra's Accessibility service was switched off with it, and now comes back by itself within seconds. It needs TV setup completed and Sidra allowed to access notifications. If you switch the service off yourself, it stays off.

## 0.20.1
- **The screen saver inside apps:** once a video has stopped and the remote is left for the time set under "Starts after", the TV returns home and the screen saver starts. While a video or sound is playing it never comes. In the Screen Saver settings under "Inside other apps"; it needs Sidra switched on once under Accessibility.
- When the screen saver's time is over the TV is left to sleep as usual. It used to start over.
- Fixed Sidra's Accessibility service: some TVs, such as TCL, stopped it at every update or restart. It now comes back by itself where TV setup was completed.

## 0.20.0
- **A fixed Jumu'ah time (optional):** if your mosque keeps one hour for Jumu'ah, turn it on under "Adjust the times" and set a winter and a summer hour. It replaces Dhuhr on Fridays and follows your city's clock change.
- Fixed the screen saver: it could appear over an open app if a remote button was pressed while that app was opening. It still starts by itself when the home screen is left idle.

## 0.19.0
- **Custom angles for prayer times:** set the Fajr and Isha angles from 10° to 22°, or put Isha a fixed number of minutes after Maghrib. In the prayer settings under Method, or from the phone app 0.3.0.
- Fixed the floating prayer card: "Adjust the times" was applied to the wrong prayer there. It now shows the same times as the home screen.
- Fixed a square box that some devices showed behind the selected item.

## 0.18.1
- The phone app page shows the Downloader code for the full edition: `4149828`.

## 0.18.0
- **A separate install.** The signing key changed, so 0.17.12 and older cannot update to it. How to move is in the [README](README.md).
- Background sounds and the Quran stop on their own when another app, such as YouTube, starts playing.
- A larger clock on the floating prayer card, and two new card sizes, up to 160%.
- The phone app: a code to download it, in Settings under Phone Remote.
- When the system refuses an update, the Updates page says so.

## 0.17.12
- "Report a problem" under Diagnostics: scan a code with your phone to open a filled-in GitHub report.

## 0.17.11
- The phone now says why a command could not run: app not installed, missing permission, or guest lock.
- Changing floating cards from the phone no longer wipes what you changed on the TV.
- The home screen updates as soon as the phone changes a setting, and the phone link restarts by itself if it stops.
- Fixed the control centre overlapping and the bottom bar being cut on screens wider than 16:9.
- Fixed the clock digits sometimes swapping places when the minute changed.

## 0.17.10
- When the phone sends several changes, the valid ones are applied and you are told what could not be, instead of all being refused.
- A setting you did not change no longer blocks saving the others.
- The app tile size can be changed from the phone just as with the remote.

## 0.17.9
- Most TV settings can now be changed from the Sidra phone app: apps, night mode, profiles, routines, the control centre and more.
- The phone now lists every sound of the mix.
- Fixed a sudden stop that could happen while the home screen was being rebuilt.
- The phone no longer reports a saved backup when backup permission is closed.
- A new glass PIN screen.
- The control centre shows the Wi-Fi name once location access is allowed.

## 0.17.8
- Moving between the home and the apps is faster and smoother.
- You return to the same place after any app, and reminders survive opening YouTube.
- A new floating prayer card: the time now, what is left, and the adhan and iqama times.
- The card editor starts from where the cards are; the Mushaf card no longer shakes and the scene clock stays.
- TV cleanup is safer and keeps its record for undo.
- The prayer countdown shows minutes, which is lighter on the TV.

## 0.17.7
- First-time setup now walks you through TV setup, app management and a choice of three home styles. Use the remote arrows to review app actions before confirming.
- Improved local sound checks, download retries and synchronized starts for ambient mixes. The 19 stereo tracks are available on demand.

## 0.17.6
- **Unified Home activation & repair:** One safe pipeline across TV, install scripts, and Sidra Mobile that detects competing launchers, sets Sidra as default, safely disables competitors while protecting system and Wi-Fi owners, verifies the real `KEYCODE_HOME` press, auto-rolls back on failure, and shows the real reason. **Fix it** now launches the real repair flow.
- **Fixed Android TV 11 setup crash:** Removed mid-setup `REQUEST_INSTALL_PACKAGES` appop (which triggered system `killUid`) and checked each permission before applying so `WRITE_SECURE_SETTINGS` (Ad Blocking) and subsequent steps complete cleanly.
- **Seamless Home-key probe:** Isolated `SetupActivity` in its own task affinity with an instant in-app return callback from `MainActivity` so pressing `KEYCODE_HOME` during setup never destroys the setup flow.
- **Fixed clipped setup buttons & black screen flicker:** Dynamically sized all 4 setup buttons to prevent clipping, avoided full-window `recreate()` on background component toggles, and hardened `Backdrop` transition animations.
- **Refined app cleanup UI:** Upgraded row actions into premium glass icon-pills (**Keep** check, **Disable** pause, **Remove** crimson trash) with clear formal Arabic wording.
- **Fixed & normalized ambient sounds:** Normalized all 19 library sound loops (including **Fire**, **River**, **Garden birds**, **Rain**) plus bundled `mix_nature` to balanced TV loudness (`-19 LUFS`) in compact, universally compatible 44.1 kHz stereo MP3, and added proper `OnErrorListener` cleanup in `MixPlayer`.

## 0.17.5

Fix Home crashes after style selection. Improve focus and selected indicators. Move the floating card with the remote or show text only over video.

**Signing change** Back up your data before uninstalling. Each app previously installed with the old debug certificate requires a one-time clean install.

## 0.17.4
- **Dual-view animated Prayer card:** The Home Prayer card now smoothly flips every 12s between the 5 prayer times and a live countdown to the next prayer (or live Iqama countdown during the Iqama window, returning automatically afterward) with a smooth seconds/minutes animated gold progress bar.
- **Home D-pad navigation fix:** Fixed CardStudio card layout coordinates so Left/Right moves smoothly across all Home cards and Up reaches the Control Center reliably.
- **Greeting fix:** Fixed the top greeting disappearing after page rebuilds (leaving only the Wi-Fi icon) and added `"TV"` as the clean default greeting name until customized.
- **Consistent default Home:** Standardized the default Home layout to a Depth scene background, 3 bottom cards (Prayer, Quran, Adhkar), and default `"TV"` greeting.

## 0.17.3
- **Sidra Mobile companion support:** Full local-network API for [Sidra Mobile](https://github.com/Diagoo1/Sidra-Mobile) — pair once, edit Home cards & layouts live, manage prayer times, Quran library, backgrounds, screensaver, add-ons, backups and Floating Cards right from your phone.
- **Floating Cards:** Optional lightweight glass overlay cards (next prayer, clock, adhkar, weather, composite) that inherit Sidra's exact glass design and global Glass Blur setting, with OLED pixel-shift/dim/hide protection, temporary 25s preview, and per-app rules. Disabled by default.

## 0.17.2
- Select photos in batches and customize the home photo card with up to five visible photos and four rotation modes.
- Customize the dock with four to twelve apps.
- Match the Quran commentary panel to the reader sidebar glass.

## 0.17.1
- Restore all 604 offline Mushaf pages and the original DigitalKhatt font. The index shows a bookmark shortcut when a bookmark exists.
- Improve depth clock spacing and show all five prayer times with a distinct highlight on compact cards.
- Add photos from the file manager and optionally return to another launcher with Back from Home.

## 0.17.0
- Customize your home screen with 11 cards, free positioning, resizing and an optional second row. Save separate layouts for standard and depth backgrounds.
- Control playback from the home screen with icons, reciter portraits, an animated equalizer, seeking, shuffle and repeat.
- Browse photos in a slideshow that holds each image still and fades into the next.

## 0.16.0
- **Settings:** Scenes and backgrounds, and Sounds, are now separate sections; Screen saver opens directly.
- **Backgrounds and photos:** a gear with each tab's settings and a speaker for sound, station and reciter, in a frosted panel.
- **Depth scenes:** the "No scene" card is gone; press the running scene again to stop it. Every card has a picture.
- **Font:** Sidra Pro 1.1 with fixed letter joins, keeping the earlier line height so text is not clipped.

## 0.15.2
- **Depth scenes:** Mix rotates the downloaded scenes on Home and the Screensaver. Choose 1, 3, 5, 10, or 15 minutes.
- **Digital clock:** Only changed digits or period markers animate. Each depth scene keeps its own clock placement and foreground while the scenes fade. Reduce motion disables the animations.

## 0.15.0 (beta)
- **Faster home:** up from a cold start in about 1.1 s instead of 1.9 s, with smoother motion.
- **The family session and Quran stories:** a guided sitting around one story, and the remaining stories as told by Ibn Kathir.
- **Guest Wi-Fi, Fix it, a new city picker** by country and governorate, and several khatmas with an archive.
- **Atmosphere:** photos, glass tint, lighting and nature sound that follow dawn, day, sunset, night, Friday, Ramadan and Eid, or your own mood.
- **Ready rules:** easier nights, calm sleep, Friday, morning and evening adhkar; one press on, one press back.
- **Sidra's brain:** notices and sounds respect what is on screen and stay out of the adhan's way.
- **House messages:** send now or later from your phone, with history, cancel and a repeat limit.
- **Accessibility:** reduced motion, higher contrast and spoken labels.
- **Clearer settings:** a fuller Settings search, and TV settings shared across profiles.

## 0.14.0
- **Sound mixer** in two columns: ready mixes on one side, single sounds on the other, with the playing mix ticked.
- **Search in Settings** is now a button at the top that opens a search box with its keyboard.
- **Typing** (quiz and khatma names, location, profile, list and photo set names) happens in Sidra's own window and keyboard instead of Android's.

## 0.13.0
- **The family session:** read or reflect together, dhikr, **34 Quran stories** (recited from the Mushaf, each with a drawing), short lesson pages on wudu, prayer and manners, and a family quiz with a timer. Add it from Apps and add-ons.
- **Household khatma:** the thirty juz shared among the family.
- **From your phone:** send a link or words to the TV, leave a house message, or scan a code to continue the Mushaf on the phone.
- **Daily routines, guest mode, a sound mixer, Eid and Dhul Hijjah modes**, and moments on the home card with a background that follows the time.
- **Settings** in ten clear sections, with diagnostics, help and a sources page. The home clock can have hands.
- The date under the clock is no longer cut in English.

The quiz questions, the lesson pages and the Eid takbeer and Arafah texts have **not been reviewed yet**; the quiz and lesson screens say so.

## 0.12.0
- **Text size:** make the words smaller or larger, 85% to 110%, with a bar you move by the remote (Settings, Appearance, Home Screen, Look).
- **Removed apps disappear at once** from the dock and the app list.
- **The welcome screen comes first** after the TV starts, then the home.
- **Iqama banner** in the same glass, shown for a short while at the start and again in the last two minutes.
- Two backgrounds that were nearly black are gone.

<p align="center"><img src="docs/screenshots/en/text-size.jpg" alt="Text size" width="420"> <img src="docs/screenshots/en/welcome.jpg" alt="Welcome screen" width="420"></p>

## 0.11.0
- **One glass everywhere:** the settings, the control centre and the inner screens wear the home cards' glass, and the home cards no longer turn flat after scrolling.
- **Reminders over other apps:** the adhan and dhikr now arrive over YouTube on TVs that force-stop background apps, on the exact minute, in a new glass notice. Run TV setup once to allow it, and try it with "Try the adhan".
- **Two ways to move:** the gliding capsule or the classic frame.
- **Welcome screen** with a picture and your own words, on for new installs.
- **Smart card:** one card that takes turns between verses, adhkar, hadiths, prayers and weather.
- **Your own DNS server:** typed with the remote and tested before the TV is pointed at it.
- **Settings tidied:** "Screen elements" holds what shows on the home; settings pages skip photos too dark to see.
- "Quran offline" left the add-ons; the Quran library's downloads do its job.

## 0.10.0
- **Add-ons:** a page to add or remove what you want on the home screen: Ramadan, adhan voices, live wallpapers, adhkar and hadith, voiced adhkar, Quran offline, kids' memorising, Ibtihalat, the Quran library and Space and cleanup.
- **Quran library:** 48 reciters with their pictures, whole Mushafs or rare recordings, a player with a seek line, playlists, and downloads you can delete. Any reciter can be the screensaver's sound.
- **Ibtihalat:** six munshids with their recordings, to play or download.
- **Space and cleanup:** see where the room went, clear temporary files in one press, and remove Sidra downloads, old installers or apps.
- **Ramadan, adhan voices, adhkar and hadith, kids' memorising, Quran offline** as add-ons you switch on.

## 0.9.6
- **A professional Mushaf look:** the Madinah print's lettering and decorated surah frames, with the surah, juz and hizb at the head of the page.
- **Your choice:** on first opening the Mushaf you pick Professional (a 138 MB download, once; 210 MB of room) or Simple with nothing to download, and you can change it from the Mushaf's menu.

## 0.9.5
- **The Mushaf** inside the launcher: pages laid out as the Madinah Mushaf, turning like a book, an index of surahs and juz, six paper themes and a bookmark.
- **Ayah-by-ayah recitation** by six reciters, with repeat for memorising.
- **Tafsir** beside the page: Al-Muyassar or Al-Mukhtasar.
- **A notice when a new version is out**, on the home screen and in the control centre (from this version on).
- **Limits per profile:** choose what a child may open, what asks for the PIN and what they never see.
- **Backup:** save your settings and bring them back, or move them to another TV.
- **App search** with a keyboard made for the remote, Arabic included.
- **Scenes:** one press for sleep, Quran, cinema or guests.
- **Your own backgrounds:** sets you pick photo by photo, and your own video as a live wallpaper.
- **Settings** in eight clear sections.
