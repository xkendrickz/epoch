# Noonmark — Elapsed Time Tracker

A minimal Android app that tracks how much time has passed since a moment that matters to you.

---

## Overview

Noonmark counts elapsed time from a user-defined starting point and displays it in a clean, progressive format — showing seconds first, then revealing days, months, and years only as they become relevant.

```
00:00:45        →   just started
1D 04:30:00     →   over a day
2M 3D 00:00:00  →   over two months
1Y 1M 0D ...    →   over a year
```

Sessions can be paused, resumed, and restarted. Every restart is logged and viewable in the history list. An Insights screen visualizes session data with interactive bar and line charts. The app supports both light and dark themes.

---

## Built With

- **Kotlin** · Jetpack Compose · Material 3 · Navigation 3
- **SharedPreferences + kotlinx.serialization** for local persistence
- AGP 9.3 · Gradle 9.8 · Min SDK 26

## Structure

| Package | What it holds |
|---|---|
| `domain` | Timer rules, history and statistics. Plain Kotlin, no Android. |
| `data` | `TimerRepository`, the only place that reads or changes the saved timer, and the theme choice. |
| `ui` | One view model, and a folder per screen. Screens only get state and callbacks. |

The app does no work in the background. The clock wakes up once a second while its screen is visible, and not at all while paused.

## Build

```
./gradlew testDebugUnitTest   # tests
./gradlew installRelease      # small, fast build for daily use
```

Release builds use the same key as debug builds, so either one installs over the other on the same computer without losing history.
