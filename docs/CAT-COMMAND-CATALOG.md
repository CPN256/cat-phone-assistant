# CAT Phone Assistant — Command Catalogue

This is the working command specification for CAT. Examples are natural-language phrases, not guaranteed exact syntax. CAT normalises phrases and routes them to Android-supported actions.

## Implemented in the current voice service

| Area | Example phrases | Result |
|---|---|---|
| Assistant | "Hello CAT", "help", "stop listening" | Wake notification, help response, or stop the microphone service |
| Apps | "open YouTube", "open camera", "open calculator" | Launches a matching installed app |
| Web | "search for Uganda news", "visit catcpn.cc.cd" | Opens a browser/search |
| Calls | "call 0700000000" | Opens the dialler with a number; user taps Call |
| Messages | "text message Hello", "WhatsApp Hello" | Opens a message/share draft; user chooses recipient and sends |
| Time | "what time is it", "what is the date" | Speaks the current local time/date |
| Alarms | "set alarm for 6:30 AM" | Opens the clock alarm form for user review |
| Timers | "set timer for 5 minutes" | Opens the clock timer form for user review |
| Maps | "navigate to Seeta", "directions to Kampala" | Opens a map app/search |
| Notes | "take a note buy books" | Opens the Android share sheet with note text |
| Email | "email Please find my report attached" | Opens an email draft; user adds recipient and sends |
| Calendar | "add calendar event team meeting" | Opens a new calendar event form |
| Phone controls | "turn on flashlight", "volume up", "battery status" | Uses supported Android controls or reports battery |
| Settings | "open Wi-Fi settings", "Bluetooth settings", "display settings" | Opens the relevant Android settings page |

## Planned command families

- Contacts and caller lookup, with confirmation before calling.
- Reminders and task lists, including recurring reminders.
- File search, document creation, and read-aloud for user-selected files.
- News briefings, weather forecasts, and webpage summaries.
- Accessibility shortcuts and voice typing in supported fields.
- Smart-home control through official device integrations.
- Better natural-language parsing, command aliases, and user-editable preferences.

## Safety and platform boundaries

- Microphone listening is started by the user and shown by an Android foreground notification.
- CAT does not silently place calls or send messages; the user reviews and confirms.
- Alarm, timer, email, calendar, note, and navigation actions open the appropriate Android app for review.
- CAT cannot bypass the lock screen, Android permission prompts, or device security, and cannot wake a powered-off phone.
- Smart-device commands require compatible devices, network access, and official integrations.
- "Planned" does not mean implemented. Device and Android-version behavior must be tested on the phone.
