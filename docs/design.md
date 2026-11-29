# Design

## Screens

- **予定**: the next alarm on top, then a 今日 / 明日 / 今週 / 来週 switcher, then events. Each alarm of an event is a chip. Tapping an event opens a sheet to turn it on or off and to override its lead times, including any custom number of minutes. Pull to refresh asks the OS to sync.
- **ルール**: lead times (multi-select), target, exclusions, sound, and permissions. No explanatory text.
- **Alarm screen**: always dark, shown over the lock screen, with stop and 5-minute snooze.
- **Widget**: next alarm and the following events.

Weeks start on Monday, and 今週 starts today.

## Colors

| Role | Light | Dark |
|---|---|---|
| Background | `#EEF1F6` | `#0E1117` |
| Surface | `#FFFFFF` | `#1A1F29` |
| Text | `#10131A` | `#F2F4F8` |
| Secondary text | `#5B6270` | `#A7AEBB` |
| Accent | `#C2410C` | `#FF8A5B` |
| Accent container | `#FFE8DC` / text `#7C2D12` | `#4A1F0E` / text `#FFD2BF` |

Values live in `ui/theme/Theme.kt`.

## Type

M PLUS Rounded 1c everywhere, including the time digits. The widget uses the system font because Glance cannot load custom fonts.

## Icon

A ringing bell in front of a calendar page, on a `#FFE8DC` adaptive icon background. The themed (monochrome) icon uses a vector bell.
