# Salarm Features

Salarm combines a full-featured clock suite with powerful, dynamic Islamic prayer calculations, community mosque management, and flexible home screen widgets.

---

## <img src="images/tab_alarm.svg" width="28" height="28" align="absmiddle" /> Alarms

Salarm provides a complete alarm suite with features tailored for everyday events as well as dynamic prayer-based schedules.

<img src="fastlane/metadata/android/en-US/gifs/new_normal_alarm.gif" alt="New Normal Alarm" />

### Relative & Quick Alarms
Set quick one-time alarms for $X$ minutes from now without manually calculating the target time.

<img src="fastlane/metadata/android/en-US/gifs/new_alarm_after.gif" alt="New Alarm After" />

### Dynamic Relational Salah Alarms *(Salarm Exclusive)*
Set alarms dynamically linked to Islamic prayer times (e.g., 15 minutes before Fajr, 30 minutes after Dhuhr, or halfway between Fajr and Dhuhr).
* **Year-Round Single Rule:** A single alarm rule automatically adjusts as seasons change and daytime lengths shift throughout the year.
* **Automatic Background Recalculation:** Alarm timings update dynamically when location or coordinates change via GPS or city selection.
* **Window Caps:** Configure "no earlier than" or "no later than" time limits to prevent dynamic alarms from shifting into unwanted hours.
* **Auto-Silence Cutoffs:** Dynamic cutoff times automatically dismiss missed alarms before the subsequent prayer window begins.
* **School of Thought Support:** Dynamic calculation options for both Shafi'i and Hanafi Asr prayer times.

<img src="fastlane/metadata/android/en-US/gifs/new_salah_alarm.gif" alt="New Salah Alarm" />

### Advanced Alarm Customization
* **Labels & Tagging:** Add custom labels and tags to filter and organize alarms effortlessly.

<img src="fastlane/metadata/android/en-US/gifs/edit_alarm_label_tags.gif" alt="Edit Alarm Labels and Tags" />

* **Flexible Scheduling:** Set alarms to repeat on specific days or target a single specific date in the future.

<img src="fastlane/metadata/android/en-US/gifs/edit_alarm_schedule.gif" alt="Edit Alarm Schedule" />

* **International Timezone Lock:** Lock alarms to specific target timezones (e.g., `America/New_York`, `Asia/Riyadh`, `Europe/London`) so you never miss an event when traveling across borders.
  * Automatic adjustment for Daylight Saving Time (DST) and regional time changes.
  * Live display of target local time and UTC offset (e.g., `UTC+3`) on alarm cards, edit sheets, and notifications.
  * Automatic `"International"` tag generation for organized filtering and full JSON backup/restore support.

<img src="fastlane/metadata/android/en-US/gifs/edit_alarm_international.gif" alt="Edit International Alarm" />

* **Gesture & Hardware Controls:** Flip or shake device to dismiss or snooze; use power or volume buttons to control alarms.
* **Custom Ringtones & Audio:** Supports custom titles, background artwork, custom audio files, and random ringtone playback.

---

## <img src="images/tab_clock.svg" width="28" height="28" align="absmiddle" /> World Clock

Keep track of global time zones and stay synchronized wherever you are.
* Display home time automatically when traveling abroad.
* Add and monitor local times for multiple cities worldwide.

<img src="fastlane/metadata/android/en-US/gifs/world_clock.gif" alt="World Clock" />

---

## <img src="images/tab_timer.svg" width="28" height="28" align="absmiddle" /> Timer

Full-featured countdown timer for daily activities.
* Quick time adjustments and reusable presets.
* Concurrent timer support with custom labels.

<img src="fastlane/metadata/android/en-US/gifs/timer.gif" alt="Timer" />

---

## <img src="images/tab_stopwatch.svg" width="28" height="28" align="absmiddle" /> Stopwatch

Precise time tracking for workouts, tasks, or events.
* Lap time recording and history log.
* Share stopwatch and lap results directly with contacts.

<img src="fastlane/metadata/android/en-US/gifs/stopwatch.gif" alt="Stopwatch" />

---

## <img src="images/tab_salah.svg" width="28" height="28" align="absmiddle" /> Salah Times

Comprehensive Islamic prayer timing tools for daily worship.
* **Live Countdown:** Real-time countdown to the next prayer event alongside full daily prayer schedules.

<img src="fastlane/metadata/android/en-US/gifs/salah_times.gif" alt="Salah Times" />

* **Schedule Inspection:** View past or future prayer schedules for any city or custom coordinates worldwide.

<img src="fastlane/metadata/android/en-US/gifs/salah_times_city.gif" alt="Salah Times City Selection" />

---

## <img src="images/tab_qibla.svg" width="28" height="28" align="absmiddle" /> Qibla Direction

Directional visualizer to accurately locate the Qibla.
* **Compass Visualizer:** Real-time Qibla pointer overlay on a digital compass.

<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/qibla.jpeg" alt="Qibla Compass" />

* **Interactive Map Alignment:** View location on a map to visually align the Qibla relative to real-world landmarks.

<img src="fastlane/metadata/android/en-US/gifs/qibla_advanced.gif" alt="Qibla Advanced Map View" />

---

## <img src="images/tab_masjid.svg" width="28" height="28" align="absmiddle" /> Masjid Alarms & Community Suite *(Salarm Exclusive)*

Manage community mosques, congregational *(jama'at)* timings, and automated quiet modes.

<img src="fastlane/metadata/android/en-US/gifs/add_masjid_full.gif" alt="Add Masjid" />

### Features & Capabilities
* **Custom Jama'at Schedules:** Configure 2 to 3 date intervals per month (e.g., 1st–15th and 16th–31st) to accurately match changing congregational times.
* **Flexible Calculation Rules:** Supports both fixed jama'at times (e.g., Dhuhr/Juma) and relational offsets (e.g., 10 minutes after Adhan).
* **Automated Device DND:** Automatically enables Do Not Disturb (DND) mode on device during jama'at times with customizable pre- and post-buffer minutes.
* **Masjid Alarm Synchronization:** Select which masjid events sync directly into active alarms. All synced masjid events integrate seamlessly with the alarm suite like standard prayer events.

<img src="fastlane/metadata/android/en-US/gifs/add_masjid_alarm.gif" alt="Add Masjid Alarm" />

* **Printable Timesheets Export:** Generate downloadable yearly timesheets in PNG, PDF, or SVG formats, supporting A4 Portrait, A4 Landscape, or Pocket Card dimensions.
* **QR Code Sharing:** Export and import complete masjid configurations instantly via compact QR codes.
* **Multi-Masjid Management:** Store multiple mosque profiles and switch between them seamlessly.

<img src="fastlane/metadata/android/en-US/gifs/masjid_card.gif" alt="Masjid Card Export" />

---

## <img src="images/widget.svg" width="28" height="28" align="absmiddle" /> Home Screen Widgets

Salarm includes 6 customizable Android home screen widgets, allowing you to access clock data, upcoming alarms, and prayer schedules directly from your launcher.

<br>

| Widget | Preview | Description & Customization |
| :--- | :---: | :--- |
| **Digital Clock** | <img src="images/appwidget_digital_clock_preview.png" width="140" alt="Digital Clock Widget" /> | **Full Digital Suite**<br>• Displays time, date, next alarm, and world clock cities.<br>• Toggle seconds display, 12/24-hour mode, and text shadows.<br>• Customize font sizes, background colors, corner radius, and side padding. |
| **Analog Clock** | <img src="images/appwidget_analog_clock_preview.png" width="140" alt="Analog Clock Widget" /> | **Classic Clock Dials**<br>• Multiple dial styles: Default, Flower, Sun, With Numbers, Roman Numerals, Without Numbers.<br>• Optional second hand with distinct styles (Default, Circle, Lollipop, Vintage).<br>• Independent color customization for dial, hour hand, minute hand, and second hand. |
| **Vertical Clock** | <img src="images/appwidget_vertical_preview.png" width="140" alt="Vertical Clock Widget" /> | **Modern Stacked Layout**<br>• Vertical hour and minute text arrangement.<br>• Integrated date display and next alarm indicator.<br>• Customizable hour/minute colors, font sizes, corner radius, and text shadows. |
| **Next Alarm** | <img src="images/appwidget_next_alarm_preview.png" width="140" alt="Next Alarm Widget" /> | **Alarm Quick View**<br>• Prominently displays the time and custom label of the next scheduled alarm.<br>• Configurable font size, text color, background transparency, and corner radius.<br>• Clear placeholder indicator when no alarm is set. |
| **Salah Times (Timeline)** | <img src="images/appwidget_salah_timeline_preview.png" width="140" alt="Salah Timeline Widget" /> | **Complete Prayer Schedule**<br>• Live timeline displaying all daily prayer times.<br>• Distinct highlight colors for current active and upcoming prayer events.<br>• Option to display prayer symbols instead of names, show/hide alarms, and customize background styling. |
| **Salah Countdown** | <img src="images/appwidget_salah_countdown_preview.png" width="140" alt="Salah Countdown Widget" /> | **Focused Countdown**<br>• Live countdown display to the next prayer event.<br>• Optional live seconds counter and symbol indicators.<br>• Custom text size, label colors, background opacity, and corner rounding. |

---

## Customization & Extra Features

Salarm offers extensive user interface theme options and system-level integrations.

### Appearance & Themes
* **Light, Dark & AMOLED Themes:** Includes a pure black AMOLED mode to optimize battery consumption on OLED displays.
* **Dynamic Colors:** Material You dynamic color palette integration for Android 12+.
* **Clock Styles:** Switchable digital and analog clock visual styles across screensavers and main tabs.

<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/select_tab.jpeg" alt="Select Tab Theme Customization" />

### System & Power Features
* **Quick Settings Tiles:** Toggle app functions directly from the Android Quick Settings shade (Android 7+).
* **Backup & Restore:** Full JSON backup and restore for alarms, locations, and application preferences.
* **Direct Boot Support:** Operates seamlessly during system boot before device unlocking ([Direct Boot](https://developer.android.com/privacy-and-security/direct-boot)).
* **Snapdragon Power-Off Alarms:** Compatibility with hardware power-off alarm triggers on select Snapdragon devices.
* **Reproducible Builds:** Fully transparent open-source builds ([Reproducible Builds](https://reproducible-builds.org/)).
