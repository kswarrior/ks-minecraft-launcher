# KS MPL — KS Minecraft Launcher (Android)

**KS MPL** is the KS Minecraft Launcher's native Android app. It **manages the installed Minecraft Bedrock Edition (`com.mojang.minecraftpe`) runtime and launches it reliably** from a landscape, game-style home screen. A built-in **KS Native Runtime Manager** detects and validates the game (version, split APKs, native libraries, ABI, storage, launcher activity) using only supported `PackageManager` APIs, and hands launch control to Android so the game runs in its own process with its full native runtime and licensing.

- **Application ID / package:** `com.ks.andriod.mcpe.launcher` (spelling follows the requested identifier)
- **App name:** `KS MPL`
- **Owner / developer credit shown in-app:** `KS Warrior dev`
- **Orientation:** landscape (`sensorLandscape`), immersive fullscreen with display-cutout safe areas
- **Current increment:** one real action — a **Launch Minecraft** button in the bottom-right corner, plus tap-the-status-pill runtime diagnostics

> **Scope note:** This repository initially contained no Android source (only `LICENSE`, `retest.log`, and `.github/workflows/blank.yml`). KS MPL is a clean, original native Android implementation. It is **not** a copy or asset extraction of LeviLauncher, and it **bundles, copies, loads, or re-hosts no Mojang code** — the game is inspected through `PackageManager` and started through Android's launcher. The reverse-engineering evidence (including why in-process hosting is not viable for a protected title) and the phased plan are in [`docs/levilauncher-rea-analysis.md`](docs/levilauncher-rea-analysis.md).

## What works now

- Opens horizontally in immersive fullscreen with safe-area/cutout padding on Android 8.0+ (API 26+).
- Shows an original KS-branded, code-drawn backdrop, `KS MPL` title, `KS Warrior dev` credit, and app version.
- **KS Native Runtime Manager** detects the real `com.mojang.minecraftpe` package on every resume:
  - **MINECRAFT READY** — installed with a resolvable launcher activity.
  - **MINECRAFT NOT INSTALLED** — package is absent.
  - **MINECRAFT UNAVAILABLE** — installed but no launcher activity resolves.
- **Tap the status pill** for a detailed runtime diagnostics report: version, base APK path + readability, split APKs, native-library directory + `.so` list, native-library ABI (derived from the ABI-specific path) vs the device's supported ABIs, data dir, launcher activity, and warnings.
- **Launch Minecraft** validates readiness, then starts the installed game through Android's launcher mechanism (`getLaunchIntentForPackage` → `startActivity`). The game runs **in its own process** with its complete native runtime and Play licensing — no fake splash, no re-hosting.
- If Minecraft is absent, explains that honestly and optionally opens the Google Play listing (`market://` with an `https://` fallback). If a launch is rejected, catches the failure and shows a readable error dialog instead of crashing. Every detection and launch/failure is logged under the `KSMplRuntime` tag.

The app has **no runtime library dependencies** (pure Java + platform Android views), requests **no Android permissions**, performs **no network requests**, collects **no analytics**, and uses only **public SDK** platform APIs.

> **Why not run Minecraft inside KS MPL's process?** That was tried and removed. Running a protected commercial game in-process requires bundling Mojang's classes and a proprietary native bootstrap/preloader (as LeviLauncher does) — which would mean redistributing Mojang code — and re-hosting the game in a foreign `DexClassLoader` fails against its runtime/licensing (the `RXI7JKRpFqNtBTS9 not found` error). See [`docs/verification.md`](docs/verification.md) §1. KS MPL therefore manages the runtime and launches it the reliable, redistribution-free way.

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
adb logcat -s KSMplRuntime:V    # detection + launch/failure diagnostics
```

## Project layout

```text
app/src/main/
  AndroidManifest.xml                 # package query, game category, sensorLandscape
  java/com/ks/andriod/mcpe/launcher/
    MainActivity.java                 # fullscreen/insets, status pill, launch + diagnostics dialogs
    NativeRuntimeManager.java         # KS Native Runtime Manager: detect / diagnose / reliable launch
    RuntimeInfo.java                  # immutable detection snapshot
    RuntimeDiagnostics.java           # diagnostics report (status lines + warnings)
    LaunchResult.java                 # launch outcome (LAUNCHED / NOT_INSTALLED / …)
    LaunchStrategy.java               # pure launch-readiness decision table (unit-tested)
    RuntimePaths.java                 # pure APK-path normalization (unit-tested)
    BackdropView.java                 # original code-drawn voxel/grid backdrop
  res/
    layout/activity_main.xml          # KS MPL home screen
    values/                           # brand copy, KS colors, themes
    drawable/, mipmap-anydpi-v26/     # original badge, icons, adaptive icons
    xml/data_extraction_rules.xml     # backup/transfer exclusions
app/src/test/java/.../LaunchStrategyTest.java, RuntimePathsTest.java
docs/levilauncher-rea-analysis.md     # REA evidence report + phased implementation plan
docs/verification.md                  # build, lint, test, APK, emulator results, RXI7JKRpFqNtBTS9 analysis
docs/evidence/                        # emulator screenshots from verification
.opencode/skills/                     # project skills (build-verify, emulator-test, release, REA, brand, conventions)
```

## Verification summary

- `:app:assembleDebug`, `:app:assembleRelease`, `:app:testDebugUnitTest`, `:app:lintDebug`: **PASS**
- Unit tests: **8/8 passed** (4 launch-readiness + 4 APK-path)
- Android Lint: **0 errors, 8 warnings** (documented in [`docs/verification.md`](docs/verification.md))
- Emulator (Android 15 / API 35, 2340×1080 landscape), against a clearly labelled **local test stub** using package `com.mojang.minecraftpe`: verified runtime detection (version/splits/native libs/ABI/launcher activity via supported APIs), the diagnostics dialog, the **reliable launch** (game started in its own process with its normal `PathClassLoader` and native library loaded), and the not-installed dialog.

> **Honest limitation:** Real Minecraft Bedrock was not installed on the test emulator, so verification used a test-only package stub, not the Mojang runtime. The launch path is the standard Android launch the real game is designed to receive, but the Mojang binary itself was not tested here. The app does not bundle, download, copy, load, or bypass licensing for Minecraft. Minecraft is a trademark of Mojang Synergies AB / Microsoft; this project is unofficial and not affiliated with Mojang or Microsoft.