# Noonmark — Elapsed Time Tracker

A minimal Android app that shows how much time has passed since you last pressed Restart.

---

## Overview

The home screen is a 24-hour dial with noon at the top. The arc runs from the last restart to now, the red hand is the current time, and the small marks are past restarts. The bottom quarter of the screen is one big Restart button.

- **Restart from anywhere**: in the app, from three home screen widgets, or from a Quick Settings tile.
- **Easy to correct**: for a minute after a restart, undo it or say that it happened earlier.
- **Log**: every run with its length. Tap one to change or delete it, or add one you missed. Pause is here too.
- **Insights**: whether runs are getting longer or shorter, how the current one compares, restarts per week, and the time of day they happen.
- **Target**: an optional 3, 5 or 7 days, with one silent notification when you get there.

It follows the phone's light or dark theme.

---

## Built With

- **Kotlin** · Jetpack Compose · Material 3 · Navigation 3
- **SharedPreferences + kotlinx.serialization** for local persistence
- AGP 9.3 · Gradle 9.8 · Min SDK 26

## Structure

| Package | What it holds |
|---|---|
| `domain` | Timer rules, the log and insights. Plain Kotlin, no Android. |
| `data` | `TimerRepository`, the only place that reads or changes the saved timer, and the target. |
| `ui` | One view model, and a folder per screen. Screens only get state and callbacks. |
| `system` | Everything outside the app's own screens: widgets, tile, alarms and the notification. |

## Background work

There is no service and no standing notification. While the home screen is visible, the clock wakes up once a second in the first hour and once a minute after that. Without a widget or a target, nothing runs once the app is closed. With one, the app sets a few alarms that wait until the phone is awake anyway: a widget with the dial moves every half hour, the others change at most once an hour.

## Build

```
./gradlew testDebugUnitTest   # tests
./gradlew installRelease      # small, fast build for daily use
```

Release builds use the same key as debug builds, so either one installs over the other on the same computer without losing history.

## Font

[Barlow](https://github.com/jpt/barlow) by Jeremy Tribby, under the SIL Open Font License. The license is in `app/src/main/assets/licenses`.
