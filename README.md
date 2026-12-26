# Uptime — Elapsed Time Tracker

A minimal Android app that tracks how much time has passed since a moment that matters to you.

---

## Overview

Uptime counts elapsed time from a user-defined starting point and displays it in a clean, progressive format — showing seconds first, then revealing days, months, and years only as they become relevant.

```
00:00:45        →   just started
1D 04:30:00     →   over a day
2M 3D 00:00:00  →   over two months
1Y 1M 0D ...    →   over a year
```

Sessions can be paused, resumed, and restarted. Every restart is logged and viewable in the history list. An Insights screen visualizes session data with interactive bar and line charts. The app supports both light and dark themes.

---

## Built With

- **Kotlin** · MVVM · Material3
- **MPAndroidChart** for session visualizations
- **SharedPreferences + Gson** for local persistence
- AGP 9.1.0 · Gradle 9.3.1 · Min SDK 26
