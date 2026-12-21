# KS MPL — KS Minecraft Launcher (Android)

**KS MPL** is the KS Minecraft Launcher's native Android app for starting **Minecraft Bedrock Edition** (`com.mojang.minecraftpe`) from a landscape, game-style home screen.

- **Application ID / package:** `com.ks.andriod.mcpe.launcher` (spelling follows the requested identifier)
- **App name:** `KS MPL`
- **Owner / developer credit shown in-app:** `KS Warrior dev`
- **Orientation:** landscape (`sensorLandscape`), immersive fullscreen with display-cutout safe areas
- **Current increment:** one real action — a **Launch Minecraft** button in the bottom-right corner

> **Scope note:** This repository initially contained no Android source (only `LICENSE`, `retest.log`, and `.github/workflows/blank.yml`). KS MPL is therefore a clean, original native Android implementation. It is not a copy or asset extraction of LeviLauncher. The reverse-engineering evidence and the phased plan for adding further launcher features are in [`docs/levilauncher-rea-analysis.md`](docs/levilauncher-rea-analysis.md).

## What works now

- Opens horizontally in immersive fullscreen with safe-area/cutout padding on Android 8.0+ (API 26+).
- Shows an original KS-branded, code-drawn backdrop, `KS MPL` title, `KS Warrior dev` credit, and app version.
- Detects the real `com.mojang.minecraftpe` package and its exported launcher activity on every resume/focus change:
  - **MINECRAFT READY** — a launchable exported activity resolves.
  - **MINECRAFT NOT INSTALLED** — package is absent.
  - **MINECRAFT UNAVAILABLE** — package exists but no exported launcher activity can be started.
- **Launch Minecraft** resolves the package's launch intent first, then an explicit `com.mojang.minecraftpe/.MainActivity` (`ACTION_MAIN` + `CATEGORY_LAUNCHER`) fallback, and starts it. It adds no fake splash or simulated game UI.
- If Minecraft is absent, explains that honestly and optionally opens the Google Play listing (`market://` with an `https://` fallback). If launch fails, catches the failure and shows a readable error dialog instead of crashing.

The app has **no runtime library dependencies** (pure Java + platform Android views), requests **no Android permissions**, performs **no network requests**, and collects **no analytics**.

## Build and test

Requirements: JDK 17+ (toolchain configured for Java 17 source/target), Android SDK with **platform 36** and **build-tools 36.0.0**, and the included Gradle wrapper (Gradle 9.9.4 / Android Gradle Plugin 9.5.3).

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleRelease
```

Outputs:

- Installable debug APK: `app/build/outputs/apk/debug/app-debug.apk` (debug-signed)
- Unsigned release APK: `app/build/outputs/apk/release/app-release-unsigned.apk` (sign with your own release key before distribution)

Install and launch on a connected device/emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.ks.andriod.mcpe.launcher/.MainActivity
```

## Project layout

```text
app/src/main/
  AndroidManifest.xml                 # package query, game category, sensorLandscape
  java/com/ks/andriod/mcpe/launcher/
    MainActivity.java                 # fullscreen/insets, package detection, launch flow
    LaunchStrategy.java               # pure launch-decision table (unit-tested)
    BackdropView.java                 # original code-drawn voxel/grid backdrop
  res/
    layout/activity_main.xml          # KS MPL home screen
    values/                           # brand copy, KS colors, themes
    drawable/, mipmap-anydpi-v26/     # original badge, icons, adaptive icons
    xml/data_extraction_rules.xml     # backup/transfer exclusions
app/src/test/java/.../LaunchStrategyTest.java
docs/levilauncher-rea-analysis.md     # REA evidence report + phased implementation plan
docs/verification.md                  # build, lint, test, APK and emulator results
docs/evidence/                        # emulator screenshots from verification
```

## Verification summary

- `:app:assembleDebug`, `:app:assembleRelease`, `:app:testDebugUnitTest`, `:app:lintDebug`: **PASS**
- Unit tests: **5/5 passed**
- Android Lint: **0 errors, 7 warnings** (documented in [`docs/verification.md`](docs/verification.md))
- Emulator (Android 15 / API 35, 2340×1080 landscape): verified absent-game dialog, ready-state launch against a clearly labelled **local test stub** using package `com.mojang.minecraftpe`, and unavailable-launcher handling.

> **Honest limitation:** Real Minecraft Bedrock was not installed on the test emulator, so the delivered launch behavior was verified by dispatching to a test-only package stub. The app does not bundle, download, or bypass licensing for Minecraft. Minecraft is a trademark of Mojang Synergies AB / Microsoft; this project is unofficial and not affiliated with Mojang or Microsoft.
