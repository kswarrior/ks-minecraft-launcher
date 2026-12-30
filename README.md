# KS MCL

KS MCL is a minimal Android Minecraft Bedrock launcher built with Rust and
Slint. It provides three simple black-and-white screens:

1. **Loading** - brief startup screen.
2. **Home** - import a Minecraft APK, import the installed Minecraft app,
   select/delete an imported version, and launch it.
3. **Launching** - shows real progress reported by the game host activity,
   or the actual failure message with a Back button.

Minecraft runs inside the KS MCL app process through KS MCL's host activity;
it is not launched through an external Minecraft Intent. Each imported
version gets its own copied APK(s), extracted `arm64-v8a` native libraries,
and isolated game storage directories.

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
    and game launch.
  - `GameHostActivity` redirects storage and assets to the selected version,
    prepares the Minecraft native image and runtime libraries, and starts the
    vendored `MainActivity` in the main app process (matching LeviLauncher, so
    Minecraft's Xbox/browser helper activities share the loaded native runtime).
  - `KsApplication` redirects `Context` storage and `AssetManager` lookups
    while the game host activity is active.
  - `org.levimc.launcher.util.NativeBridgeHelper` and `NativeImageGuard`,
    plus `GxCoreLibraryBundle` and `NativeRuntimeSupport`, implement the
    bundled runtime bridge, ELF image preparation, and appended-library
    extraction used by Minecraft 1.26.70+.
- `android/minecraft-compat/` - vendored Java compatibility layer derived
  from LeviLauncher-Android (Apache-2.0).
- `android/app/src/main/jniLibs/arm64-v8a/` - bundled LeviLauncher-derived
  native runtime libraries (`libgxcore.so`, `libPlayFabMultiplayer.so`,
  `libHttpClient.Android.so`, and `libdiscord_partner_sdk.so`). See
  `NOTICE` for provenance and modification details.
- `tools/patch_gxcore.py` - reproducible patch script for the KS MCL
  modification applied to the bundled `libgxcore.so`.

## Building

Requirements:

- Android SDK with platform 36 and build-tools 36
- Android NDK `30.0.16248370`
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
4. KS MCL starts the game host activity and shows real launch progress. Any
   missing/incompatible library or startup failure is shown on the
   Launching screen.

## Support boundary

KS MCL loads the `arm64-v8a` libraries extracted from the imported
Minecraft APK(s) and redirects the game's assets and storage to the
imported version. Imported native libraries are prepared through the
bundled LeviLauncher-derived runtime, and `libmaesdk.so` /
`libMediaDecoders_Android.so` are extracted from the appended archive inside
the bundled patched `libgxcore.so`.

- Minecraft versions up to 1.21.110 use the classic loaded-library path.
- Minecraft 1.21.110+ uses the bundled-library load order.
- Minecraft 1.26.70+ links the Minecraft dependency graph through
  `libgxcore.so` before loading the bundled PlayFab/telemetry runtime, and
  does not load `libc++_shared.so` separately. The bundled `libgxcore.so`
  retains LeviLauncher's full JNI initialization/validation routine with only
  its three launcher-package identity branches NOP-patched (see `NOTICE` and
  `tools/patch_gxcore.py`).
- Minecraft 1.27+ uses the bundled `libMediaDecoders_Android.so` and omits
  the legacy telemetry SDK.
- KS MCL does not include LeviLauncher's native preloader/mod loader, mod
  management, Discord Rich Presence UI, content browser, or launcher-managed
  Microsoft account integration. Only vanilla launching of a legally owned
  imported APK is provided.
- This repository does not contain a Minecraft APK or an ARM Android
  device, so actual in-game rendering could not be executed in the local
  build environment used for this revision. Build, signing, manifest,
  native library, ELF image preparation compatibility, and Rust unit checks
  were performed locally.

## Legal

Minecraft is a trademark of Mojang Synergies AB. KS MCL does not include
Minecraft. Only import Minecraft APKs you legally own. See `NOTICE` and
`LICENSE` for licensing and third-party attribution.
