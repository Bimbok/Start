<div align="center">

<img src="docs/assets/logo.png" width="112" alt="Start Logo" />

# START

**A lightweight, offline-first Android tasks, notes, and Hisaber Khata ledger app built with Jetpack Compose and Material You.**

Version 2.2.1 | Min SDK 26 (Android 8.0+) | Target SDK 35 | Release APK 1.4 MB

[Features](#features) · [Screenshots](#screenshots) · [Tech Stack](#tech-stack) · [Build and Install](#build-and-install)

</div>

---

<div align="center">

## Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/assets/tasks.png" width="210" alt="Tasks List" /><br />
      <sub><b>Tasks</b> — Categories, streaks, priorities, and repeating schedules</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/task-details.png" width="210" alt="Task Details" /><br />
      <sub><b>Task Details</b> — Circular steps, 25m focus timer, and schedules</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/notes.png" width="210" alt="Notes Grid" /><br />
      <sub><b>Notes</b> — Instant search, pinning, checklists, and layout switch</sub>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/assets/note-view.png" width="210" alt="View Note" /><br />
      <sub><b>View Note</b> — Pin, interactive checks, copy, share, and convert to task</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/assets/khata.png" width="210" alt="Hisaber Khata" /><br />
      <sub><b>Khata</b> — Cashbook In/Out, People Len-Den, and category breakdown</sub>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/assets/khata-entry.png" width="210" alt="New Khata Entry" /><br />
      <sub><b>New Entry</b> — Money Out/In cards, person tracking, and bill splitting</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/assets/settings.png" width="210" alt="Settings" /><br />
      <sub><b>Settings</b> — Morning digest, Khata currency, CSV export, and JSON backup</sub>
    </td>
  </tr>
</table>

</div>

---

<div align="center">

## Features

<table>
  <tr>
    <th align="center" width="50%">Tasks (START)</th>
    <th align="center" width="50%">Khata (Hisaber Khata)</th>
  </tr>
  <tr>
    <td valign="top">
      <ul>
        <li><b>Custom Repeat &amp; Streaks</b>: Daily, Weekdays (Mon–Fri), Weekly, Monthly, and custom Mon–Sun day-mask schedules with habit streaks (preserving streaks on off-days) and auto subtask reset.</li>
        <li><b>Focus / Pomodoro Timer</b>: Built-in <code>Focus 25m</code> session with circular progress ring, Pause/Resume/Stop controls, pinned live banner, and completion alerts.</li>
        <li><b>Categories, Pin &amp; Duplicate</b>: Filterable tags (<code>Study</code>, <code>Work</code>, <code>Personal</code>, <code>CP</code>, or custom), pinned top sorting, and 1-tap task duplication.</li>
        <li><b>Smart Gestures &amp; Checklists</b>: Circular Material 3 checkboxes, swipe-right to postpone to tomorrow with Undo, swipe-left to delete, and 1-tap Clear Completed (keeping repeating habits intact).</li>
        <li><b>Weekly Stats &amp; Reminders</b>: 7-day completion bar strip, configurable <b>Morning Digest</b> notification, <code>Snooze 30m</code>, reboot-safe alarms (<code>BOOT_COMPLETED</code>), and launcher shortcuts.</li>
      </ul>
    </td>
    <td valign="top">
      <ul>
        <li><b>Unified Cashbook (In / Out)</b>: Log Money In and Money Out with exact integer-paise arithmetic, past-date picker, category chips, and live <b>Total In</b>, <b>Total Out</b>, and <b>Net Balance</b> totals.</li>
        <li><b>People Ledger (Len-Den)</b>: Track who gave what per person with automatic <i>You'll Get</i> / <i>You'll Give</i> balances, quick <code>+ Gave</code> / <code>+ Took</code>, 1-tap <b>Settle Up</b>, and WhatsApp/SMS share summaries.</li>
        <li><b>Split Expenses</b>: Split any bill evenly (down to the exact paise) when paid by you or someone else, without inflating cash income totals.</li>
        <li><b>Filters &amp; Breakdown</b>: Filter by <code>All</code>, <code>Today</code>, or month stepper, search across notes/people/categories, and inspect horizontal Out/In category bars.</li>
        <li><b>Multi-Currency &amp; Export</b>: Switch between <code>₹</code>, <code>৳</code>, and <code>$</code> in Settings, export full ledger spreadsheets to CSV, and swipe entries to delete with Undo.</li>
      </ul>
    </td>
  </tr>
  <tr>
    <th align="center" width="50%">Notes</th>
    <th align="center" width="50%">Design and Efficiency</th>
  </tr>
  <tr>
    <td valign="top">
      <ul>
        <li><b>Interactive Checklists</b>: Create markdown checklists with the <code>Checkbox</code> editor chip, preview clean circular indicators on note cards, and toggle items right inside View Note.</li>
        <li><b>Pinned Notes &amp; Search</b>: Anchor important notes at the top and filter across titles and content as you type.</li>
        <li><b>Grid and List Views</b>: Switch between a 2-column staggered grid and a single-column list.</li>
        <li><b>Quick Actions &amp; Share-to-App</b>: Copy, share, convert notes into tasks, or share text from other apps directly into a new note.</li>
      </ul>
    </td>
    <td valign="top">
      <ul>
        <li><b>Material You</b>: Full wallpaper-based dynamic theming on Android 12+ with system light/dark support and monochrome adaptive icon.</li>
        <li><b>Zero Bloat</b>: Zero third-party UI/JSON/chart libraries — built purely on Android/Kotlin APIs (<code>org.json</code>, <code>SharedPreferences</code>, <code>java.time</code>, hand-coded vectors).</li>
        <li><b>Fast Rendering</b>: No screen blurs, no idle shader loops, and allocation-free formatting/word-count helpers.</li>
        <li><b>Portable Backup &amp; Restore</b>: Full JSON export, share via <code>FileProvider</code>, and restore across tasks, subtasks, notes, and khata entries.</li>
      </ul>
    </td>
  </tr>
</table>

</div>

---

<div align="center">

## Tech Stack

| Layer | Implementation |
| :--- | :--- |
| **UI** | Jetpack Compose, Material 3 (`dynamicDarkColorScheme` / `dynamicLightColorScheme`) |
| **Architecture** | MVVM, Hilt DI, Kotlin Coroutines & StateFlow |
| **Persistence** | Room (`TodoDatabase` v6 with migrations `MIGRATION_1_2`–`MIGRATION_5_6`) & `SharedPreferences` |
| **Reminders & Focus** | `AlarmManager` (`BOOT_COMPLETED`, Morning Digest, Snooze 30m) & Coroutine `FocusTimerManager` |
| **Serialization & Export** | Built-in `org.json` backup/restore & RFC-4180 CSV ledger export |
| **Shrinking** | R8 minification (`isMinifyEnabled = true`) & resource shrinking |

</div>

---

<div align="center">

## Build and Install

</div>

<div align="left">

```bash
# Build the minified release APK (~1.4 MB)
./gradlew assembleRelease

# Run unit tests
./gradlew testDebugUnitTest

# Install directly onto a connected Android device
adb install -r app/build/outputs/apk/release/app-release.apk
```

</div>

<div align="center">

<br />

<sub>Built for speed, clarity, and minimal footprint.</sub>

</div>
