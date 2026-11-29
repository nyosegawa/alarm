<p align="center">
  <img src="art/app-icon.png" width="96" alt="">
</p>

<h1 align="center">Alarm</h1>

<p align="center">
  An Android app that rings a real alarm before your Google Calendar events.<br>
  It uses the alarm stream, so it sounds even in silent mode.
</p>

<p align="center">
  <img src="docs/screenshots/events.png" width="200" alt="Events with the next alarm">
  <img src="docs/screenshots/event-sheet.png" width="200" alt="Per-event lead times">
  <img src="docs/screenshots/rules.png" width="200" alt="Rules">
  <img src="docs/screenshots/ringing.png" width="200" alt="Alarm over the lock screen">
</p>

## Features

- Rings before every event by default, at one or more lead times (10 and 5 minutes before out of the box).
- Shows a full-screen alarm over the lock screen, with stop and snooze.
- Lets you turn a single event off or give it its own lead times.
- Skips all-day events, declined events, and events tagged `#noalarm`.
- Lists today, tomorrow, this week, or next week, and has a home screen widget.
- Reads events from the calendars already synced to the phone. No sign-in, no network, nothing leaves the device.

## Install

The app is not on the Play Store. Build it and install the APK yourself.

Requirements: JDK 17+ and the Android SDK (compileSdk 36). The phone needs Android 10 or later.

```bash
./gradlew :app:assembleRelease
```

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

## Setup

1. Open the app and allow calendar and notification access.
2. In the ルール tab, finish everything listed under 権限. On Android 14+, sideloaded apps must be allowed to show full-screen alarms by hand.
3. Tap テストで鳴らす to check the volume and the alarm screen.

To avoid double alerts, turn off event notifications in Google Calendar.

## How it works

Android syncs your Google account into the on-device Calendar Provider. The app reads events from there, plans the alarms, and registers only the next one with `AlarmManager.setAlarmClock()`. When it fires, a foreground service plays `USAGE_ALARM` audio and opens the alarm screen. The plan is rebuilt whenever the calendar changes, every 30 minutes, and after a reboot or a time zone change.

See [docs/design.md](docs/design.md) for the screen design.

## Development

```bash
./gradlew :app:testDebugUnitTest
```

```text
app/src/main/java/com/nyosegawa/alarm/
├── calendar/   reads the Calendar Provider
├── rules/      decides what rings and when (pure Kotlin, unit-tested)
├── schedule/   AlarmManager registration and rescheduling
├── ring/       ringing service, alarm screen, notification
├── data/       settings and per-event changes
├── system/     permission and device-setting checks
├── ui/         Compose screens
└── widget/     Glance widget
```

## Credits

- [M PLUS Rounded 1c](https://fonts.google.com/specimen/M+PLUS+Rounded+1c), SIL Open Font License 1.1 (`third_party/mplus-rounded-1c/`)
- The app icon was generated with an image model.

## License

[MIT](LICENSE). The bundled font is under the SIL Open Font License 1.1.
