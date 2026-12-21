# KS MPL Verification Report

**Date:** 2026-12-21  
**Commit state:** source changes uncommitted at time of verification (working tree contains the implementation, Gradle wrapper, docs, and evidence screenshots).

---

## 1. Environment

| Component | Version / detail |
|---|---|
| OS / host | Linux x86_64 runner, AMD EPYC, 15 GiB RAM, `/dev/kvm` available |
| JDK | Java 25 runtime (compiling Java 17 source/target via Gradle) |
| Build system | Gradle **9.9.4** (wrapper committed; distribution fetched and verified) |
| Android Gradle Plugin | **9.5.3** |
| Android SDK | `ANDROID_HOME=/usr/local/lib/android/sdk`, compileSdk 36, build-tools 36.0.0 |
| Emulator | Android 15 (API 35), Pixel 5 AVD, `google_apis/x86_64`, 1080×2340 @ 440 dpi, landscape = 2340×1080 |

The emulator was created fresh with `avdmanager` and booted headless with KVM, `-no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot -wipe-data`.

---

## 2. Build, unit tests, and lint

### 2.1 Final commands and results

```bash
./gradlew --no-daemon :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug
# BUILD SUCCESSFUL in 12s (incremental after earlier clean build)
```

A full clean build was also run earlier with the same configuration:

```bash
./gradlew --no-daemon clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug
# BUILD SUCCESSFUL in 35s, 91 actionable tasks: 91 executed
```

| Task | Result |
|---|---|
| `:app:assembleDebug` | **PASS** — `app/build/outputs/apk/debug/app-debug.apk` (876 KB, debug-signed) |
| `:app:assembleRelease` | **PASS** — `app/build/outputs/apk/release/app-release-unsigned.apk` (645 KB, unsigned) |
| `:app:testDebugUnitTest` | **PASS** — 5 tests, 0 failures, 0 errors, 0 skipped |
| `:app:lintDebug` | **PASS** — **0 errors, 7 warnings** |

Final artifact hashes (debug APK unchanged from the last emulator install because the API-annotation experiment was reverted exactly):

| Artifact | SHA-256 |
|---|---|
| `app-debug.apk` | `a6496d1625e9676e36ad9480215dbc562201bc316b9c2060b743d82c35f8316c` |
| `app-release-unsigned.apk` | `4f790bbf54bfeb143ac82672d442273af9863b75fa2d2fad7955d427a7e1029e` |

Build outputs are ignored by `.gitignore` (`**/build/`, `*.apk`, `*.aab`) and are not committed.

### 2.2 Unit tests — `LaunchStrategyTest`

`grep` of `app/build/test-results/testDebugUnitTest/TEST-com.ks.andriod.mcpe.launcher.LaunchStrategyTest.xml`:

```xml
<testsuite name="com.ks.andriod.mcpe.launcher.LaunchStrategyTest"
           tests="5" skipped="0" failures="0" errors="0">
```

Covered cases:

1. `packageLaunchIntentWinsWhenItResolves`
2. `explicitMainActivityIsUsedAsFallback`
3. `missingPackageIsReportedHonestly`
4. `installedPackageWithoutLaunchableActivityIsReported`
5. `missingPackageWinsOverStaleExplicitResolution`

### 2.3 Lint results (0 errors, 7 warnings)

Warnings are non-blocking and accepted/documented:

| Warning | Location | Reason / disposition |
|---|---|---|
| `OldTargetApi` | `app/build.gradle.kts:13` | targetSdk 35 while compileSdk 36/latest is 36+; Android 16 edge-to-edge behavior changes intentionally deferred for this increment |
| `GradleDependency` | `app/build.gradle.kts:7` | compileSdk 37 available; project pinned to 36 per configured SDK/tooling |
| `UseRequiresApi` × 3 | `MainActivity.java:318,337,367` | API-specific nested helpers use framework `@TargetApi`; AndroidX `@RequiresApi` is intentionally not added because the app has no runtime AndroidX dependency. Version guards are explicit at every call site and exercised on API 35 emulator. (`android.annotation.RequiresApi` is not in the public SDK, confirmed by compile attempt.) |
| `ObsoleteSdkInt` | `res/mipmap-anydpi-v26` | Adaptive icons kept in `-v26` conventional resource bucket; harmless |
| `MergeRootFrame` | `res/layout/activity_main.xml:2` | Root `FrameLayout` keeps layout self-contained and simple; harmless |

### 2.4 Gradle wrapper

`gradle wrapper --gradle-version 9.9.4 --distribution-type bin` generated:

- `gradlew`, `gradlew.bat`
- `gradle/wrapper/gradle-wrapper.jar`
- `gradle/wrapper/gradle-wrapper.properties`

`./gradlew --version` downloaded and reported Gradle **9.9.4** successfully.

---

## 3. APK inspection (aapt2 / apksigner)

Command:

```bash
AAPT2=$ANDROID_HOME/build-tools/36.0.0/aapt2
$AAPT2 dump badging app/build/outputs/apk/debug/app-debug.apk
$AAPT2 dump xmltree app/build/outputs/apk/debug/app-debug.apk --file AndroidManifest.xml
```

Key verified facts:

- `package: name='com.ks.andriod.mcpe.launcher' versionCode='1' versionName='1.0.0'`
- `minSdkVersion:'26'`, `targetSdkVersion:'35'`, compileSdkVersion 36
- `application-label:'KS MPL'`
- `application-isGame` present (and `appCategory="game"` in manifest tree)
- `launchable-activity: name='com.ks.andriod.mcpe.launcher.MainActivity'`
- `MainActivity`: `exported=true`, `screenOrientation=6` (`sensorLandscape`), `MAIN`/`LAUNCHER` filter
- `<queries>` contains package `com.mojang.minecraftpe`
- implied feature `android.hardware.screen.landscape`
- **no `<uses-permission>` entries** in the packaged manifest
- debug signature: `Signer #1 certificate DN: C=US, O=Android, CN=Android Debug` (SHA-256 `fe064c6ae70bcbd0c48459d249c5105d824460d8f6ebc8ad24f31176a18290f4`)

---

## 4. Emulator runtime verification (Android 15 / API 35)

All tests installed the final debug APK (`adb install -r`) and inspected the live UI via `uiautomator dump` and screenshots (`adb exec-out screencap -p`).

### 4.1 First run bug found and fixed

Initial launch crashed with a `NullPointerException` inside Android 15's `PhoneWindow.getInsetsController()` because `configureWindow()` requested the controller before a `DecorView` existed:

```text
java.lang.RuntimeException: Unable to start activity ...
Caused by: java.lang.NullPointerException: Attempt to invoke virtual method
'android.view.WindowInsetsController android.view.WindowInsetsController...'
on a null object reference
```

Fix: call `window.getDecorView()` before `setDecorFitsSystemWindows(false)` / `hide(window)` in `Api30Impl.configure`. After rebuilding, cold launch succeeded (`LaunchState: COLD`) with no crash. The fix is covered by every later emulator run.

### 4.2 Case A — Minecraft not installed

Environment: package `com.mojang.minecraftpe` uninstalled.

- Device display in landscape: screenshot PNG dimensions **2340×1080**.
- UI hierarchy verified all required elements:

| Element | Text / description | Bounds (px) |
|---|---|---|
| Brand badge | `KS` | `[213,113][345,245]` |
| Brand title | `KS MPL` | `[378,110][685,207]` |
| Tagline | `MINECRAFT BEDROCK LAUNCHER` | `[378,213][954,248]` |
| Status pill | `MINECRAFT NOT INSTALLED` | text `[1774,161][2222,196]` |
| Hero | `READY WHEN YOU ARE` / `Bedrock awaits.` / `Jump straight into Minecraft with one tap.` | — |
| Developer credit | `DEVELOPED BY` + `KS Warrior dev` | `[213,830][481,865]` + `[213,873][487,921]` |
| Version | `KS MPL v1.0.0` | `[213,929][407,964]` |
| Launch button | `LAUNCH MINECRAFT`, content-desc `Launch Minecraft Bedrock` | **`[1570,793][2263,964]`** (bottom-right, 693×171 px) |

- Tapping the launch button at `(1916, 878)` opened the themed dialog:
  - Title: **`Minecraft not installed`**
  - Message: `Minecraft Bedrock Edition (com.mojang.minecraftpe) is not installed on this device. Install the official Minecraft app, then return and tap Launch.`
  - Buttons: `OPEN GOOGLE PLAY`, `OK`
- No crash entries in logcat.

Evidence: `docs/evidence/01-home-not-installed.png`, `docs/evidence/02-not-installed-dialog.png`.

### 4.3 Case B — Launchable package present (local test stub)

Because no legal/real Minecraft Bedrock APK was available for the emulator, a minimal **test-only stub APK** was built outside the repository (`/tmp/opencode/mcstub/`) with:

- package `com.mojang.minecraftpe`
- exported `.MainActivity` (`sensorLandscape`) with `MAIN`/`LAUNCHER`
- a simple TextView and log line `MinecraftTestStub: Stub Minecraft MainActivity started by launcher`

The stub is **not Minecraft** and is not included in the repository or app. It exists solely to verify that KS MPL detects a package named `com.mojang.minecraftpe` and dispatches an actual Android launch to it.

After installing the stub and restarting KS MPL:

- Status pill changed to **`MINECRAFT READY`** (bounds `[1920,161][2222,196]`).
- Tapping `LAUNCH MINECRAFT` at `(1916, 878)` produced:
  - `topResumedActivity=ActivityRecord{... com.mojang.minecraftpe/.MainActivity}`
  - Stub logcat line: `I/MinecraftTestStub: Stub Minecraft MainActivity started by launcher`
  - Stub screen displayed `Minecraft Test Stub / com.mojang.minecraftpe.MainActivity was started`
  - No FATAL EXCEPTION.
- Pressing Back returned focus to KS MPL (`com.ks.andriod.mcpe.launcher/.MainActivity`), and `onResume` kept status as **`MINECRAFT READY`**.

Evidence: `docs/evidence/03-home-ready-test-stub.png`, `docs/evidence/04-stub-launched.png`.

### 4.4 Case C — Package installed without a launchable exported activity

A second test-only stub (`/tmp/opencode/mcstub_noactivity/`) declared package `com.mojang.minecraftpe` with a **non-exported** `.MainActivity` and no launcher filter.

- First iteration of KS MPL resolved the non-exported component, reported READY, then failed at `startActivity` with a caught `SecurityException` and showed an error dialog (no crash). This exposed an accuracy gap in the status pill.
- Fix: `isExportedMinecraftActivity(Intent)` now requires the resolved `ActivityInfo` to be `exported` and belong to `com.mojang.minecraftpe`.
- Re-test result:
  - Status pill: **`MINECRAFT UNAVAILABLE`**
  - Tapping launch opened dialog:
    - Title: **`Could not launch Minecraft`**
    - Message: `Minecraft is installed, but its launcher screen could not be opened. Try opening Minecraft once from your home screen, then try again.`
    - Button: `OK`
  - No crash entries in logcat.

### 4.5 Not verified at runtime (honest limitations)

- **Real Minecraft Bedrock gameplay** was not launched because the official game binary was not present on the emulator/runner. The test stub confirms package resolution and intent dispatch, not Mojang's game runtime.
- **Real in-app state on a physical device** (foldables, notched displays, API 26–29 legacy inset path) was not hardware-tested; safe-area branches are covered by code review and lint, and API 35 immersive path was exercised.
- **Open Google Play action** was present in the dialog but tapping it was not exercised against a Play Store account/install flow.
- **Release APK** was compiled but not signed (no release keystore was created/committed).
- **Performance/memory profiling** was not performed; the app has no runtime libraries and a single static custom view.

---

## 5. How to reproduce verification locally

```bash
# Build and static checks
./gradlew --no-daemon clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug

# Verify badging (Linux/macOS; adjust SDK path as needed)
$ANDROID_HOME/build-tools/36.0.0/aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk

# Install on emulator/device and inspect
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n com.ks.andriod.mcpe.launcher/.MainActivity
adb shell uiautomator dump /sdcard/ks_ui.xml && adb pull /sdcard/ks_ui.xml
adb exec-out screencap -p > ks_home.png
```

To test the ready path on an emulator without the real game, create a temporary debug-signed stub APK with applicationId/package `com.mojang.minecraftpe` and an exported `MAIN`/`LAUNCHER` activity, install it, and repeat the launch test. Remove the stub afterward (`adb uninstall com.mojang.minecraftpe`).
