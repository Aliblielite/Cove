**English** | [简体中文](README.zh-CN.md)

# Cove · 方寸

**A square inch of calm for your day.** Local-first to-dos, Eisenhower quadrants and quick notes — with three home-screen widgets that keep up with you. No account, no network, no noise.

![platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![version](https://img.shields.io/badge/version-2.0-4A6591)
![license](https://img.shields.io/badge/license-MIT-blue)
![package](https://img.shields.io/badge/com.cove.todo-2F4858)

## Screenshots

| To-do | Quadrants | Notes |
| --- | --- | --- |
| <img src="docs/screenshots/app-todo-light.png" width="240"> | <img src="docs/screenshots/app-quadrant-light.png" width="240"> | <img src="docs/screenshots/app-notes-light.png" width="240"> |

| Dark | English |
| --- | --- |
| <img src="docs/screenshots/app-todo-dark.png" width="240"> | <img src="docs/screenshots/app-todo-en.png" width="240"> |

Three home-screen widgets — light and dark, side by side:

| Light | Dark |
| --- | --- |
| <img src="docs/screenshots/widgets-light.png" width="480"> | <img src="docs/screenshots/widgets-dark.png" width="480"> |

| Widget | Light | Dark |
| --- | --- | --- |
| To-do | <img src="docs/screenshots/widget-todo-light.png" width="300"> | <img src="docs/screenshots/widget-todo-dark.png" width="300"> |
| Quadrants | <img src="docs/screenshots/widget-quadrant-light.png" width="300"> | <img src="docs/screenshots/widget-quadrant-dark.png" width="300"> |
| Notes | <img src="docs/screenshots/widget-notes-light.png" width="150"> | <img src="docs/screenshots/widget-notes-dark.png" width="150"> |

## Why it feels different

- **Everything is instant.** No login, no spinner, no cloud round-trip. Open it and type.
- **Nothing leaves the device.** The app has no network permission at all — your list is a file on your phone.
- **Finished work gets out of the way.** Completed items sink to the bottom, still in reach, never in the way.
- **Widgets that respect space.** They count their own pixels: more rows when there's room, `+N` when there isn't.
- **Two languages, one switch.** Chinese or English, in-app, applied to the widgets too.

## Features

- ✅ **To-do** — check things off; done items sink below unfinished ones; uncheck and an item returns exactly where it was.
- ↔️ **Order by hand** — hold `≡` and drag. Only unfinished items move, so ordering never fights your history.
- 🧭 **Eisenhower quadrants** — long-press a to-do to file it under Important / Urgent; tap a quadrant in the widget to jump straight there.
- 📝 **Notes** — full-page editor, first line as the title, live line & character counts, a guard before you lose edits.
- 🧩 **Three resizable widgets** — To-do (4×2), Quadrants (4×3), Notes (2×3); each one lays itself out for the space it gets.
- 🌗 **Light & dark** — one palette shared by the app and every widget.
- 🌍 **Chinese & English** — follows the system, or choose a language inside the app; counts use proper plurals.
- 💾 **Survives updates** — plain local storage, so reinstalling over the top keeps every item and note.

## Install

1. Grab `Cove-2.0-release.apk` from [Releases](../../releases) (or build it yourself, below).
2. Install it:

```powershell
adb install -r Cove-2.0-release.apk
```

3. Open Cove once, then long-press the home screen → **Widgets** → add **To-do**, **Quadrants** or **Notes**.

> Coming from 1.x? Version 2.0 ships under a new application id (`com.cove.todo`). Uninstall the old build, install 2.0, and add the three widgets again.

## Build

No Gradle, no Android Studio — just the Android SDK command line. Requirements: **JDK 17**, `build-tools;35.0.0`, `platforms;android-35`.

Point the build at your SDK and JDK in one of two ways:

```powershell
# A) a git-ignored local file
#    build.local.ps1
#    $sdk = 'C:\Android\sdk'
#    $javaHome = 'C:\Program Files\...\jdk-17'

# B) environment variables
$env:ANDROID_SDK_ROOT = 'C:\Android\sdk'
$env:JAVA_HOME = 'C:\Program Files\...\jdk-17'
```

Then:

```powershell
cd Cove
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

Output: `dist/Cove-2.0-release.apk` when a release keystore is configured in `build.local.ps1` (see below), otherwise `dist/Cove-2.0-debug.apk` signed with an auto-generated `debug.keystore`.

To sign a release build, point `build.local.ps1` at your own keystore — it is git-ignored, so the key never lands in the repo:

```powershell
$releaseStore     = 'C:\keys\my-release.jks'
$releaseAlias     = 'myalias'
$releaseStorePass = '...'
$releaseKeyPass   = '...'
```

> Bumping the version means editing `$versionCode`/`$versionName` at the top of `build.ps1` (the output name follows automatically), the matching values in `AndroidManifest.xml`, and the APK path in `install.ps1`.

## Project structure

```
Cove/
├─ app/src/main/
│  ├─ java/com/cove/todo/
│  │  ├─ MainActivity.java           to-do / quadrants / notes, incl. drag-to-reorder
│  │  ├─ NoteEditorActivity.java     full-page note editor
│  │  ├─ TodoStore.java              local data: items, notes, palette, language
│  │  ├─ WidgetCore.java             palette + RemoteViews rendering for all widgets
│  │  ├─ Lang.java                   per-app locale wrapper (system / 中文 / English)
│  │  ├─ TodoWidgetProvider.java
│  │  ├─ QuadrantWidgetProvider.java
│  │  └─ NotesWidgetProvider.java
│  ├─ res/layout/                    three pages, note editor, widgets + previews
│  ├─ res/values/                    Chinese strings, colors, theme
│  ├─ res/values-en/                 English strings
│  ├─ res/drawable/, res/mipmap-*/   adaptive icon, backgrounds, checks
│  └─ AndroidManifest.xml
├─ build.ps1                         command-line build
├─ install.ps1                       install helper
├─ docs/screenshots/                 images used above
├─ dist/                             build output (git-ignored)
└─ LICENSE / README.md / README.zh-CN.md
```

## Under the hood

- **Pure Java, zero runtime dependencies** — three activities, three widget providers, one store; no Jetpack, no Gradle plugin.
- **Order is data, not layout** — the stored list never changes when you tick something off; the UI renders a stable partition, so unchecking restores the original position for free.
- **Widgets budget their pixels** — each widget measures its cell height, decides how many rows fit, and reports the rest as `+N`; text size never shrinks to force content in.
- **One palette for everything** — the app and all three widgets read the same four surface colors, so dark mode is a single switch.
- **Adaptive icon** — vector background, foreground and monochrome layer, plus five legacy PNG densities for older launchers.
- **i18n** — `values/` and `values-en/` kept key-for-key in sync, `<plurals>` for counts, and the chosen language wrapped into the context at `attachBaseContext`.

## License

[MIT](LICENSE) © 2026 Cove
