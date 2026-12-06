# AndroidSweeper

A clean, modern Android batch app uninstaller and leftover storage cleaner built with Kotlin, Jetpack Compose, and Material You on a pure `#000000` AMOLED black theme.

## Features

- **Batch App Uninstall (Non-Root):**
  - Works out of the box on stock Android via a rotation-safe sequential system uninstall queue (`Intent.ACTION_DELETE`).
  - Automatically unlocks **1-tap silent batch uninstall** and protected `/Android/data` & `/Android/obb` cleanup when [Shizuku](https://shizuku.rikka.app/) is running and authorized (`ISweeperShellService`).
- **Related Leftover File Review:**
  - Scans `Android/data`, `Android/obb`, `Android/media`, and shared storage folders for residual files belonging to uninstalled apps.
  - Presents an interactive review checklist grouped by app with file counts, sizes, and confidence badges (`App Folder` vs. `Review · Shared`) before deleting anything.
  - Includes an on-demand **Orphaned Leftover Folders** scanner in **Sweeper Settings**.
- **Smart Sorting:**
  - Sort by **Sweep Score** (combined Size + Last Opened), **Size**, or **Last Opened** in ascending or descending order.
  - Expandable **Sweep Weight** slider (`Prioritize Unused` ↔ `Prioritize Large`) dynamically tunes rankings in real time.
- **Live 1-Second Free Storage Monitor:**
  - Refreshes free storage capacity every 1 second via `StatFs` while in the foreground, with tabular animated numerals and a dual-segment bar previewing reclaimable space for selected apps.
- **Pure `#000000` AMOLED Material You UI:**
  - Uses `dynamicDarkColorScheme` on Android 12+ (with a curated dark OLED fallback on Android 8.0–11) anchored on true `#000000` surfaces and responsive spring animations.

## Permissions

- **Usage Access (`PACKAGE_USAGE_STATS`):** Enables exact app footprint breakdowns (APK, user data, cache) and last-opened timestamps.
- **All Files Access (`MANAGE_EXTERNAL_STORAGE`):** Allows scanning and removing leftover app folders in shared storage.
- **Shizuku (`moe.shizuku.manager.permission.API_V23`, optional):** Enables silent batch uninstalls and deep `Android/data` & `Android/obb` cleanup without root.

## Build & Test

Requires JDK 17+ and Android SDK (`compileSdk 35`, `minSdk 26`).

```bash
# Run unit & Robolectric Compose runtime tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build debug / release APKs
./gradlew assembleDebug
./gradlew assembleRelease
```
