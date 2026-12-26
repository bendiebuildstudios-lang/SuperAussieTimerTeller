# SuperAussieTimerTeller

A Minecraft 26.2 Fabric client mod with a live multi-time-zone clock and timed reminders.

## Features
- Live HUD clock with configurable time zone, colour, position, and size.
- DST-aware regions: Sydney/NSW, Queensland, Victoria, South Australia, Northern Territory, Western Australia, Tasmania, ACT, UK, California/Pacific, and local computer time.
- In-game settings panel for all clock options and reminder management.
- Add a reminder directly in settings using 12-hour or 24-hour time (for example, `7 PM`, `7:30 PM`, or `19:30`), select its time zone, and cancel the active reminder.
- Large lime-green final five-second countdown.
- Settings and the active reminder are saved in the Minecraft config folder.

## Requirements
- Minecraft 26.2
- Fabric Loader 0.19.5 or newer
- Fabric API 0.161.0+26.2
- Java 25

## Commands
- `/settime <region>` — change the HUD clock region.
- `/settimereminder <time> [region]` — schedule a reminder.
- `/servertimereminder <time>` — schedule a reminder in the selected server/California time zone.
- `/settimesettings` — open the in-game settings panel.

The clock defaults to UK time. "Server" means California/Pacific time. All supported regions automatically observe daylight-saving changes where applicable.
