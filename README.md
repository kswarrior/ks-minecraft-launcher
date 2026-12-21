# KS MPL — KS Minecraft Launcher (Android)

**KS MPL** is the KS Minecraft Launcher's native Android app that **loads Minecraft Bedrock Edition (`com.mojang.minecraftpe`) inside its own process** from a landscape, game-style home screen — it does not just hand off to the installed game with an external launch intent.

- **Application ID / package:** `com.ks.andriod.mcpe.launcher` (spelling follows the requested identifier)
- **App name:** `KS MPL`
- **Owner / developer credit shown in-app:** `KS Warrior dev`
- **Orientation:** landscape (`sensorLandscape`), immersive fullscreen with display-cutout safe areas
- **Current increment:** one real action — a **Launch Minecraft** button in the bottom-right corner that hosts the installed runtime in-process

> **Scope note:** This repository initially contained no Android source (only `LICENSE`, `retest.log`, and `.github/workflows/blank.yml`). KS MPL is therefore a clean, original native Android implementation. It is not a copy or asset extraction of LeviLauncher, and it **bundles no Mojang code**: the game APK is read from the user's installed package at runtime. The reverse-engineering evidence and the phased plan for adding further launcher features are in [`docs/levilauncher-rea-analysis.md`](docs/levilauncher-rea-analysis.md).

## What works now

- Opens horizontally in immersive fullscreen with safe-area/cutout padding on Android 8.0+ (API 26+).
- Shows an original KS-branded, code-drawn backdrop, `KS MPL` title, `KS Warrior dev` credit, and app version.
- Detects the real `com.mojang.minecraftpe` package on every resume/focus change:
  - **MINECRAFT READY** — installed, `MainActivity` declared, base APK readable → can be hosted in-process.
  - **MINECRAFT NOT INSTALLED** — package is absent.
  - **GAME FILES UNREADABLE** / **MINECRAFT UNAVAILABLE** — installed but the APK can't be read or `MainActivity` isn't declared.
- **Launch Minecraft loads the game inside KS MPL** (no external intent, no fake splash):
  1. `DexClassLoader`-loads the **installed** game APK (base + splits) from the user's package — nothing is bundled or copied into KS MPL.
  2. Resolves native libraries from the installed package's native-library dir, with an app-private extraction fallback for `extractNativeLibs=false` packaging.
  3. Creates the game's own `Application` and `MainActivity` through the public `Instrumentation` API against a game-scoped `Context`, applies the game's theme, and drives `onCreate/onStart/onResume`.
  4. Renders the game's decor view inside the KS MPL window; touch, Back, pause/stop, focus, and configuration changes are forwarded; Back tears the runtime down and returns to the home screen.
  5. Caches the class loader / resources / `Application` per process so relaunches reuse the runtime instead of re-opening native libraries (which Android forbids within one process).
- If Minecraft is absent, explains that honestly and optionally opens the Google Play listing (`market://` with an `https://` fallback). If hosting fails, catches the failure and shows a readable error dialog instead of crashing.

The app has **no runtime library dependencies** (pure Java + platform Android views), requests **no Android permissions**, performs **no network requests**, collects **no analytics**, and uses only **public SDK** platform APIs for hosting.

> **Honest limitation:** the in-process host was verified end-to-end on an Android 15 emulator against a clearly-labelled local test stub that mimics a real game package. **Real Minecraft Bedrock was not available**, so the Mojang runtime itself is not claimed to be tested — see [`docs/verification.md`](docs/verification.md) §5.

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
    MainActivity.java                 # fullscreen/insets, status, lifecycle forwarding, dialogs
    MinecraftRuntimeHost.java         # in-process runtime host (dex/native/resources/Application/Activity)
    LaunchStrategy.java               # pure in-process launch-decision table (unit-tested)
    RuntimePaths.java                 # pure APK/dex/native path normalization (unit-tested)
    BackdropView.java                 # original code-drawn voxel/grid backdrop
  res/
    layout/activity_main.xml          # KS MPL home screen + game_container + loading overlay
    values/                           # brand copy, KS colors, themes
    drawable/, mipmap-anydpi-v26/     # original badge, icons, adaptive icons
    xml/data_extraction_rules.xml     # backup/transfer exclusions
app/src/test/java/.../LaunchStrategyTest.java, RuntimePathsTest.java
docs/levilauncher-rea-analysis.md     # REA evidence report + phased implementation plan
docs/verification.md                  # build, lint, test, APK and emulator results
docs/evidence/                        # emulator screenshots from verification
```

## Verification summary

- `:app:assembleDebug`, `:app:assembleRelease`, `:app:testDebugUnitTest`, `:app:lintDebug`: **PASS**
- Unit tests: **10/10 passed** (6 launch-strategy + 4 runtime-path)
- Android Lint: **0 errors, 9 warnings** (documented in [`docs/verification.md`](docs/verification.md))
- Emulator (Android 15 / API 35, 2340×1080 landscape), against a clearly labelled **local test stub** using package `com.mojang.minecraftpe`: verified the game's `Application`/`MainActivity`/native library load and render **inside the KS MPL process**, input passthrough, Back teardown, relaunch with runtime reuse (no native double-load), and the not-installed dialog.

> **Honest limitation:** Real Minecraft Bedrock was not installed on the test emulator, so the in-process host was verified against a test-only package stub, not the Mojang runtime. The app does not bundle, download, copy, or bypass licensing for Minecraft. Minecraft is a trademark of Mojang Synergies AB / Microsoft; this project is unofficial and not affiliated with Mojang or Microsoft.
