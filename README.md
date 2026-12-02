<div align="center">

<img src="docs/assets/logo.png" width="112" alt="Start Logo" />

# START

**A lightweight, offline-first Android tasks and notes app built with Jetpack Compose and Material You.**

Version 2.1.0 | Min SDK 26 (Android 8.0+) | Target SDK 35 | Release APK 1.3 MB

[Features](#features) · [Screenshots](#screenshots) · [Tech Stack](#tech-stack) · [Build and Install](#build-and-install)

</div>

---

<div align="center">

## Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/assets/tasks.png" width="210" alt="Tasks List" /><br />
      <sub><b>Tasks</b> — Filters, priorities, repeating schedules, and due dates</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/task-details.png" width="210" alt="Task Details" /><br />
      <sub><b>Task Details</b> — Interactive steps and recurring reminders</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/assets/notes.png" width="210" alt="Notes Grid" /><br />
      <sub><b>Notes</b> — Instant search, pinning, and layout switch</sub>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/assets/note-view.png" width="210" alt="View Note" /><br />
      <sub><b>View Note</b> — Pin, copy, share, and convert to task</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/assets/settings.png" width="210" alt="Settings" /><br />
      <sub><b>Settings</b> — Notifications and JSON backup / restore</sub>
    </td>
  </tr>
</table>

</div>

---

<div align="center">

## Features

<table>
  <tr>
    <th align="center">Tasks (START)</th>
    <th align="center">Notes</th>
    <th align="center">Design and Efficiency</th>
  </tr>
  <tr>
    <td valign="top">
      <ul>
        <li><b>Repeating Tasks</b>: Daily and Weekly schedules that reset automatically on the next period, including all subtasks.</li>
        <li><b>Timed Reminders</b>: Daily/weekly recurring alarms with 1-tap presets, notification tap-to-open, and a Mark Done action.</li>
        <li><b>Subtasks</b>: Add checklists when creating or editing tasks and toggle steps directly from Task Details.</li>
        <li><b>Priorities and Sorting</b>: Low, Medium, and High priorities sorted automatically with smart filter chips (All, Today, Active, Done).</li>
        <li><b>Collapsible Completed</b>: Keeps active work focused with swipe-to-delete and instant Undo.</li>
      </ul>
    </td>
    <td valign="top">
      <ul>
        <li><b>Pinned Notes</b>: Keep important notes anchored at the top with a dedicated badge.</li>
        <li><b>Live Search</b>: Filter across titles and content as you type.</li>
        <li><b>Grid and List Views</b>: Switch between a 2-column staggered grid and a single-column list.</li>
        <li><b>Quick Actions</b>: Copy, share, or convert any note directly into a task.</li>
        <li><b>Metadata</b>: Automatic last-edited timestamps, word/character counts, and Undo on delete.</li>
      </ul>
    </td>
    <td valign="top">
      <ul>
        <li><b>Material You</b>: Full wallpaper-based dynamic theming on Android 12+ with system light/dark support.</li>
        <li><b>Monochrome Icon</b>: Adaptive launcher icon tinted from wallpaper colors, including Android 13+ themed icons.</li>
        <li><b>Zero Bloat</b>: Built-in Android/Kotlin APIs for JSON (<code>org.json</code>), preferences (<code>SharedPreferences</code>), vectors, and navigation.</li>
        <li><b>Fast Rendering</b>: No screen blurs, no idle shader loops, and zero-allocation date/word helpers.</li>
        <li><b>Portable Backup</b>: Export and restore tasks, subtasks, and notes as JSON.</li>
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
| **Persistence** | Room (`TodoDatabase` v4 with migrations) & `SharedPreferences` |
| **Reminders** | `AlarmManager` with `BroadcastReceiver` & idle-safe fallback |
| **Serialization** | Built-in `org.json` for JSON backup and restore |
| **Shrinking** | R8 minification (`isMinifyEnabled = true`) & resource shrinking |

</div>

---

<div align="center">

## Build and Install

</div>

<div align="left">

```bash
# Build the minified release APK (~1.3 MB)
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
