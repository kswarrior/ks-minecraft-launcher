# KS MCL

KS MCL is a minimal Android Minecraft Bedrock launcher built with Rust and
Slint. It provides three simple black-and-white screens:

1. **Loading** - brief startup screen.
2. **Home** - import a Minecraft APK, import the installed Minecraft app,
   select/delete an imported version, and launch it.
3. **Launching** - shows real progress reported by the isolated game process,
   or the actual failure message with a Back button.

Minecraft runs inside the KS MCL app process (`:game`) through KS MCL's
host activity; it is not launched through an external Minecraft Intent.
Each imported version gets its own copied APK(s), extracted `arm64-v8a`
native libraries, and isolated game storage directories.

## Package

- App name: `KS MCL`
- Application ID: `com.ks.android.minecrft.launcher`
- Minimum Android API: 28
- Target Android API: 36
- ABI: `arm64-v8a`
- UI stack: Rust + Slint 1.19.1
- Host bridge: Java 17 + JNI

## Project layout

- `src/` - Rust Slint application state, version store, JNI platform bridge.
- `ui/app.slint` - Loading, Home, and Launching UI.
- `android/app/` - Android application host:
  - `KsNativeActivity` hosts the Rust/Slint `NativeActivity`.
  - `KsHost` handles APK picker, import, installed-app import, extraction,
    and game process launch.
  - `GameHostActivity` runs in the `:game` process, redirects storage and
    assets to the selected version, loads the Minecraft native libraries,
    and starts the vendored `MainActivity`.
  - `KsApplication` redirects `Context` storage and `AssetManager` lookups
    while the game process is active.
- `android/minecraft-compat/` - vendored Java compatibility layer derived
  from LeviLauncher-Android (Apache-2.0).

## Building

Requirements:

- Android SDK with platform 36 and build-tools 36
- Android NDK `27.3.13750724`
- CMake `3.31.5`
- Rust with the `aarch64-linux-android` target
- JDK 17 or 21 (JDK 25 is not supported by the Gradle/Kotlin version used
  here)

Create `android/local.properties` (or set `ANDROID_HOME`) with your SDK path:

```properties
sdk.dir=/path/to/android-sdk
```

Build:

```bash
rustup target add aarch64-linux-android
cd android
JAVA_HOME=/path/to/jdk-21 ./gradlew :app:assembleDebug :app:assembleRelease
```

Outputs:

- `android/app/build/outputs/apk/debug/app-debug.apk`
- `android/app/build/outputs/apk/release/app-release.apk`

The release build is signed using `release/key.properties` and
`release/ks-mcl-release.jks` when present.

Run Rust tests and the Android cross-check:

```bash
cargo test
cargo check --target aarch64-linux-android
```

## Usage

1. Install the APK on an arm64 Android device.
2. On Home, choose **Import APK** and pick a Minecraft Bedrock APK you own,
   or choose **Use Installed Minecraft** to copy the installed Minecraft
   app (including split APKs).
3. Select the imported version and choose **Launch Selected**.
4. KS MCL starts the `:game` process and shows real launch progress. Any
   missing/incompatible library or startup failure is shown on the
   Launching screen.

## Support boundary

KS MCL loads the `arm64-v8a` libraries extracted from the imported
Minecraft APK(s) directly and redirects the game's assets and storage to
the imported version. It does not ship or link LeviLauncher's closed-source
`libgxcore.so` / Discord runtime. Consequently:

- Older Minecraft versions whose native dependencies are all contained in
  the imported APK are the primary supported target.
- Minecraft versions that require launcher-bundled native components not
  present in the APK (for example `libMediaDecoders_Android.so` bundled in
  `libgxcore.so` for 1.27+, or the custom 1.26.70+ runtime bootstrap) fail
  with a clear launch error instead of pretending to launch.
- This repository does not contain a Minecraft APK or an ARM Android
  device, so actual in-game rendering could not be executed in the local
  build environment used for this revision. Build, signing, manifest,
  native library, and Rust unit checks were performed locally.

## Legal

Minecraft is a trademark of Mojang Synergies AB. KS MCL does not include
Minecraft. Only import Minecraft APKs you legally own. See `NOTICE` and
`LICENSE` for licensing and third-party attribution.
