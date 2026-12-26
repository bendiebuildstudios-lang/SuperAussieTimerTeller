# SuperAussieTimerTeller

A Minecraft 26.2 Fabric client mod with a live multi-time-zone clock and timed reminders.

## Features
- Live HUD clock, shown in the top-right by default.
- `/settime Aussie`, `/settime Server`, and `/settime UK`.
- DST-aware zones: Sydney, California (Los Angeles), and the United Kingdom.
- `/settimereminder HH:mm <region>` schedules the next occurrence in that region's local time. A countdown appears for the final five seconds.
- `/settimesettings` opens the settings screen for clock colour, position, and size.
- Settings are saved in the Minecraft config folder.

## Requirements
- Minecraft 26.2
- Fabric Loader 0.19.5 or newer
- Fabric API 0.161.0+26.2
- Java 25

## Commands
- `/settime <Aussie|Server|UK>`
- `/settimereminder <HH:mm> <Aussie|Server|UK>`
- `/settimesettings`

The clock defaults to UK time. "Aussie" means Sydney time; "Server" means California/Pacific time. All zones automatically observe daylight-saving changes.
