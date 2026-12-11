<!--suppress CheckImageSize -->
# <img width="48" height="48" alt="image" src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp" /> Salarm
**Salarm** is a customizable, privacy‑friendly, open-source clock/salah app forked from BlackyHawky's Clock.  
It combines modern design, powerful features, and transparency — giving you full control over your time.

# 📑 Table of Contents

- [Download](#-download)
- [Features](#-features)
- [Common Issues](#-common-issues)
- [Contributing](#-contributing)
- [License](#-license)
- [Screenshots](#-screenshots)
- [Privacy Policy](#-privacy-policy)
- [Credits](#-credits)

# 📥 Download

[<img src="/images/badge_github.png" alt="Get it on GitHub" height="80">](https://github.com/qwibbler/Salarm/releases)

> [!NOTE]  
> **Build variants:**
> - **Release:** Stable versions recommended for everyday use (available on all platforms above).
> - **Nightly:** Experimental builds with the latest changes, may be unstable (available on GitHub, and also on Obtainium if you enable _"Include prereleases"_).
> - **Debug:** Developer-oriented builds with extra logging and diagnostics (available only on GitHub).
>
> All variants (Release, Nightly, Debug) can be installed side by side without conflict.

# ✨ Features

### • 🕌 **Relational & Salah Alarms (Salarm Exclusive)**
  * **Alarms dynamically linked to prayer times:** Set alarms relative to salahs, eg 15 mins before Fajr, or 30 mins after Dhuhr). 
  * **Year-Round Single Rule:** A single alarm rule automatically adjusts as seasons change and daytime lengths shift throughout the year. 
  * **Automatic Background Recalculation:** Alarm timings update dynamically when location or coordinates change via GPS or manual city selection. 
  * **Window Caps:** Configure "no earlier than" or "no later than" time limits to prevent dynamic alarms from shifting into unwanted hours. 
  * **Auto-Silence Cutoffs:** Dynamic cutoff times automatically dismiss missed alarms before the subsequent prayer window begins. 
  * **School of Thought Support:** Dynamic calculation options for both Shafi'i and Hanafi Asr prayer times.

### • 🕌 **Masjid Alarms & Community Suite (Salarm Exclusive)**
  * **Dedicated Masjid Management:** Manage community mosques with custom calculation methods and localized coordinates.
  * **Custom Jama'at Schedules:** Configure 2 to 3 date intervals per month (e.g., 1st–15th and 16th–31st) to accurately match changing congregational times.
  * **Flexible Calculation Rules:** Supports both fixed jama'at times (for Dhuhr/Juma) and relational offsets (e.g., 10 minutes after latest prayer start time).
  * **Automated Device DND:** Automatically enables Do Not Disturb (DND) mode on device during jama'at times with customizable pre- and post-buffer minutes.
  * **Masjid Alarm Synchronization:** Select which masjid prayer events sync directly into active alarms—integrating seamlessly like standard prayer events.
  * **Printable Timesheets Export:** Generate downloadable yearly timesheets in PNG, PDF (A4 Portrait, A4 Landscape, Pocket Cards), or SVG formats.
  * **QR Code Sharing & Multi-Masjid:** Export and import complete masjid configurations via compact QR codes, and switch between multiple saved mosque profiles.

### • 🧭 **Salah & Qibla Suite**
  * **Live Countdown & Daily Schedule:** Real-time countdown to the next prayer event alongside full daily prayer schedules. 
  * **Schedule Inspection:** View past or future prayer schedules for any city or custom coordinates worldwide. 
  * **Compass Visualizer:** Real-time Qibla pointer overlay on a digital compass.
  * **Interactive Map Alignment (Salarm Exclusive):** View your location on an interactive map to visually align the Qibla direction relative to real-world landmarks—without relying solely on magnetometer calibration.

### • ⏰ **Alarm Suite & Advanced Controls**
  * **Relative & Quick Alarms:** Set quick one-time alarms for X minutes from now without manually calculating target times.
  * **Labels & Tagging:** Add custom labels and tags to filter and organize alarms effortlessly.
  * **Flexible Scheduling:** Set alarms to repeat on specific days or target a single specific date in the future.
  * **International Timezone Lock:** Lock alarms to specific target timezones (e.g., `America/New_York`, `Asia/Riyadh`, `Europe/London`) so you never miss an event when traveling or coordinating across borders. Auto-adjusts for DST, displays live local time & UTC offset, and supports full JSON backup/restore.
  * **Gesture & Hardware Controls:** Flip or shake device to dismiss or snooze; use power or volume buttons to control alarms.
  * **Custom Ringtones & Audio:** Supports custom titles, background artwork, custom audio files, and random ringtone playback.

### • 📱 **6 Home Screen Widgets**
  * **Digital Clock:** Full digital suite displaying time, date, next alarm, and world clock cities. Supports seconds toggle, 12/24-hour mode, text shadows, custom fonts, colors, radius, and padding.
  * **Analog Clock:** Multiple dial styles (Default, Flower, Sun, With Numbers, Roman Numerals, Without Numbers) with optional second hand styles (Default, Circle, Lollipop, Vintage) and independent color customization.
  * **Vertical Clock:** Modern stacked hour and minute text layout with integrated date display, next alarm indicator, and full color/font customization.
  * **Next Alarm:** Prominently displays the time and label of the next scheduled alarm with configurable styling and clear placeholder indicator.
  * **Salah Times (Timeline):** Live timeline displaying all daily prayer times with distinct active/upcoming highlights, prayer symbol toggle, show/hide alarms, and background styling.
  * **Salah Countdown:** Focused live countdown to the next prayer event with optional seconds counter, symbol indicators, and rounded background styling.

### • 🌍 **World Clock, Timer & Stopwatch**
  * **World Clock:** Display home time automatically when traveling abroad, and add/monitor local times for multiple cities worldwide.
  * **Timer:** Quick time adjustments, reusable presets, and concurrent timer support with custom labels.
  * **Stopwatch:** Precise lap time recording, history log, and direct sharing of lap results with contacts.

### • 🎨 **Customization & System Features**
  * **Appearance & Themes:** Light, Dark, and pure black AMOLED mode for battery optimization on OLED displays.
  * **Dynamic Colors:** Material You dynamic color palette integration for Android 12+.
  * **Clock Styles:** Switchable digital and analog clock visual styles across screensavers and main tabs.
  * **Quick Settings Tiles:** Toggle app functions directly from the Android Quick Settings shade (Android 7+).
  * **Backup & Restore:** Full JSON backup and restore for alarms, locations, and application preferences.
  * **Direct Boot Support:** Operates seamlessly during system boot before device unlocking.
  * **Snapdragon Power-Off Alarms:** Compatibility with hardware power-off alarm triggers on select Snapdragon devices.
  * **Reproducible Builds:** Fully transparent open-source builds.

> [!NOTE]  
> Some extra features may not work on certain devices:
> - **Direct Boot support**: see the discussion [here](https://github.com/BlackyHawky/Clock/issues/396).
> - **Power‑off alarm on Snapdragon devices**: may fail even if the _"com.qualcomm.qti.poweroffalarm"_ system app is present. See the discussion [here](https://github.com/BlackyHawky/Clock/issues/88).

# 🐞 Common Issues

* Device-specific issues may occur due to limited testing.
* On Android 14+ with HyperOS, the _"Full screen notification"_ permission may be revoked. Possible solution [here](https://github.com/BlackyHawky/Clock/discussions/303#discussioncomment-13407709).
* MIUI users may face problems due to aggressive battery optimizations.
  * Please make sure that battery optimizations are disabled for the app before opening an issue.

> [!NOTE]  
> I’m not an expert developer, so some problems may require community help to solve.

# 🤝 Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for guidelines on reporting issues, translations, and code contributions.

[//]: # ()
[//]: # (<details>)

[//]: # (<summary><b>Click here to see the translation status</b></summary>)

[//]: # (<br>)

[//]: # ()
[//]: # ([![Translation status]&#40;https://translate.codeberg.org/widget/clock/clock/multi-auto.svg&#41;]&#40;https://translate.codeberg.org/engage/clock/&#41;)

[//]: # (</details>)

# 📜 License

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

Salarm is licensed under **GNU General Public License v3.0 (GPLv3)**.
This strong copyleft license requires that any modifications or larger works using Clock must also be distributed under the same license, with complete source code available.

See the [LICENSE](LICENSE) file for full details.

> [!NOTE]  
> Since Salarm is based on **AOSP Clock**, which is licensed under **Apache License 2.0**, an additional [Apache 2.0](LICENSE-Apache-2.0) license file is provided in this repository.

# 📷 Screenshots

<details>
<summary><b>Click here to see screenshots</b></summary>
<br>
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/AlarmPage.jpeg" alt="Screenshot Alarm Page" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/SetSalarmAlarm.jpeg" alt="Screenshot Set Salarm Alarm" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/SalarmAlarm.jpeg" alt="Screenshot Salarm Alarm" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/NamazTimes.jpeg" alt="Screenshot Salah Times" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/QiblaPage.jpeg" alt="Screenshot Qibla" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/01.jpg" alt="Screenshot 01" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/02.jpg" alt="Screenshot 02" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/03.jpg" alt="Screenshot 03" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/04.jpg" alt="Screenshot 04" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/05.jpg" alt="Screenshot 05" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/06.jpg" alt="Screenshot 06" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/07.jpg" alt="Screenshot 07" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/08.jpg" alt="Screenshot 08" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/09.jpg" alt="Screenshot 09" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/10.jpg" alt="Screenshot 10" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/11.jpg" alt="Screenshot 11" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/12.jpg" alt="Screenshot 12" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/13.jpg" alt="Screenshot 13" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/14.jpg" alt="Screenshot 14" width="200" />
</details>

# 🔒 Privacy Policy

Your privacy matters. Salarm is designed with a privacy-first approach:

* **Minimal data:** Only the data necessary for app functionality is used.
* **Local storage:** Your alarms, locations, settings, and other app data remain on your device.
* **No tracking:** No advertising, analytics, or user profiling.
* **Optional permissions:** Location, internet-based city lookup, and camera access are optional and used only for their respective features.
* **No data sharing:** We do not collect, sell, or share your personal information.

Read our full [Privacy Policy](PRIVACY.md).

# 🏅 Credits
* 🖼️ **App** forked from [BlackyHawkyClock](https://github.com/BlackyHawky)/[Clock](https://github.com/BlackyHawky/Clock)
* 💻 Code references and inspiration from:
    * [LineageOS](https://github.com/LineageOS/android_packages_apps_DeskClock)
    * [crDroid Android](https://github.com/crdroidandroid/android_packages_apps_DeskClock)

[//]: # (* 🌍 Translations provided by the community via [Weblate]&#40;https://translate.codeberg.org/projects/Salarm/&#41;)
* 🤝 Thanks to all [contributors](https://github.com/BlackyHawky/Clock/graphs/contributors) who help improve Salarm
