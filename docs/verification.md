# KS MPL Verification Report

**Date:** 2026-12-21
**Build:** KS MPL v1.0.0 (versionCode 1), in-process Minecraft runtime host.
**Scope of this report:** build, unit tests, lint, APK inspection, and Android 15 emulator runtime verification of the **in-process** launch path that loads the installed `com.mojang.minecraftpe` runtime inside KS MPL's own process.

> **Honest headline:** KS MPL now *loads Minecraft inside itself* — it does **not** merely fire an external launch intent. The game's `Application`, `MainActivity`, resources, and native libraries are instantiated and driven inside the KS MPL process and rendered inside the KS MPL window. This was verified end-to-end on an Android 15 emulator against a clearly-labelled local test stub that mimics a real game package (custom `Application`, custom theme, game resources, and a native `.so`). **Real Minecraft Bedrock was not available**, so the Mojang runtime itself is not claimed to be tested here; see §5.

---

## 1. Environment

| Component | Version / detail |
|---|---|
| OS / host | Linux x86_64 runner, AMD EPYC, KVM available |
| JDK | Java 17 source/target (Gradle toolchain) |
| Build system | Gradle **9.9.4** (wrapper committed) |
| Android Gradle Plugin | **9.5.3** |
| Android SDK | `compileSdk 36`, `build-tools 36.0.0`, `targetSdk 35`, `minSdk 26` |
| Emulator | Android 15 (API 35), Pixel 5 AVD, `google_apis/x86_64`, 2340×1080 @ 440 dpi (landscape) |
| Device build | `ro.debuggable=1` (emulator) |

---

## 2. Build, unit tests, and lint

```bash
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug
# BUILD SUCCESSFUL
```

| Task | Result |
|---|---|
| `:app:assembleDebug` | **PASS** — `app/build/outputs/apk/debug/app-debug.apk` |
| `:app:assembleRelease` | **PASS** — `app/build/outputs/apk/release/app-release-unsigned.apk` |
| `:app:testDebugUnitTest` | **PASS** — **10 tests, 0 failures, 0 errors, 0 skipped** |
| `:app:lintDebug` | **PASS** — **0 errors, 9 warnings** (all accepted/documented below) |

### 2.1 Unit tests (10)

`app/build/test-results/testDebugUnitTest/`:

- `LaunchStrategyTest` — **6 tests**: in-process decision table
  1. `installedReadablePackageWithMainActivityIsHostedInProcess` → `HOST_IN_PROCESS`
  2. `missingPackageIsReportedHonestly` → `NOT_INSTALLED`
  3. `missingPackageWinsOverStaleCapabilityFlags` → `NOT_INSTALLED`
  4. `unreadableInstalledRuntimeIsReported` → `RUNTIME_UNREADABLE`
  5. `readablePackageWithoutMainActivityIsReported` → `MAIN_ACTIVITY_MISSING`
  6. `unreadableRuntimeWinsOverMissingActivity` → `RUNTIME_UNREADABLE`
- `RuntimePathsTest` — **4 tests**: APK/dex/native path normalization
  1. `dexPathsKeepBaseFirstAndDropDuplicates`
  2. `dexPathsIgnoreEmptyInputs`
  3. `librarySearchPathPrefersInstalledLibrariesThenExtractedFallback`
  4. `collectedApkPathsPreserveStableOrder`

### 2.2 Lint (0 errors, 9 warnings — all accepted)

| Warning | Location | Disposition |
|---|---|---|
| `OldTargetApi` | `build.gradle.kts` | targetSdk pinned to 35 deliberately for this increment. |
| `GradleDependency` | `build.gradle.kts` | compileSdk pinned to 36 per configured SDK. |
| `UseRequiresApi` ×3 | `MainActivity`, `MinecraftRuntimeHost` | API-specific nested helpers use framework `@TargetApi`; AndroidX `@RequiresApi` intentionally not added (no runtime AndroidX dependency). Every call site is guarded by an explicit `SDK_INT` check. |
| `SetWorldReadable` | `MinecraftRuntimeHost` (native-lib extraction) | Extracted `.so` files are marked world-readable/executable so the dynamic linker can load them. They live inside KS MPL's **app-private** `codeCacheDir` (parent dir is mode 700), so they are not reachable by other apps. |
| `ObsoleteSdkInt` | `res/mipmap-anydpi-v26` | Adaptive icons kept in the conventional `-v26` bucket; harmless. |
| `MergeRootFrame` | `activity_main.xml` | Root `FrameLayout` kept for a self-contained, layered home/runtime layout. |
| `UselessParent` | `activity_main.xml` (loading overlay) | The overlay's centering `LinearLayout` is kept for clarity; harmless. |

### 2.3 Gradle wrapper

`gradle/wrapper/` (Gradle 9.9.4) is committed; `./gradlew --version` reports 9.9.4.

---

## 3. APK inspection (aapt2)

```bash
$AAPT2 dump badging release/KS-MPL-v1.0.0.apk
```

Verified facts:

- `package: name='com.ks.andriod.mcpe.launcher' versionCode='1' versionName='1.0.0'`
- `minSdkVersion:'26'`, `targetSdkVersion:'35'`, compileSdk 36
- `application-label:'KS MPL'`
- `application-isGame` present
- `launchable-activity: name='com.ks.andriod.mcpe.launcher.MainActivity'`
- `<queries>` contains package `com.mojang.minecraftpe` (Android 11+ visibility)
- **`uses-permission` count: 0** — the packaged manifest declares no permissions.
- Debug signature: Android debug certificate. Release APK is **unsigned** (no release keystore committed).

Artifact hashes (this build):

| Artifact | SHA-256 |
|---|---|
| `release/KS-MPL-v1.0.0.apk` (debug-signed) | `3b1d7e968253dd35ba413397aba4649a43880ff89e08465e6c70dbd5f87a1716` |
| `release/KS-MPL-v1.0.0-release-unsigned.apk` | `f3ec8031d03574ed2cc1fc38c70ea95ed2769cba666274b67ef9480cc635367c` |

The release build is reproducible: two consecutive `:app:assembleRelease` runs produce the identical `f3ec8031…` SHA-256.

---

## 4. Emulator runtime verification — in-process host (Android 15 / API 35)

All runtime checks installed the final debug APK and used a **local test-only stub** package `com.mojang.minecraftpe` built outside the repository (`/tmp/opencode/mcstub_rich/`). The stub is **not Minecraft**; it exists solely to exercise the in-process host against a realistic game-package shape:

- custom `Application` (`com.mojang.minecraftpe.GameApplication`),
- custom theme + game-owned string/layout resources,
- an exported `.MainActivity` with `MAIN`/`LAUNCHER`,
- a native library (`libgametest.so`) loaded via `System.loadLibrary` in a static initializer,
- a clickable button and lifecycle logging.

The stub is **not committed** and **not bundled** with KS MPL.

### 4.1 Case A — Minecraft not installed

With `com.mojang.minecraftpe` uninstalled:

- Status pill: **MINECRAFT NOT INSTALLED** (amber).
- Tapping **LAUNCH MINECRAFT** opens the themed dialog: title *Minecraft not installed*, message naming `com.mojang.minecraftpe`, buttons **OK** / **OPEN GOOGLE PLAY**.
- No crash.

Evidence: `docs/evidence/01-home-not-installed.png`, `docs/evidence/02-not-installed-dialog.png`.

### 4.2 Case B — In-process launch (core requirement)

With the stub installed, tapping **LAUNCH MINECRAFT** produced the following, all inside the **KS MPL process** (single PID) and with the top activity remaining `com.ks.andriod.mcpe.launcher/.MainActivity`:

```
KSMplRuntime:      Prepared Minecraft runtime: /data/app/~~.../com.mojang.minecraftpe-.../base.apk
MinecraftRichStub: GameApplication.onCreate pkg=com.mojang.minecraftpe res=GAME-RESOURCE-HELLO ctx=com.mojang.minecraftpe.GameApplication
MinecraftRichStub: onCreate appClass=...GameApplication appIsGame=true appCreated=true pkg=com.mojang.minecraftpe res=GAME-RESOURCE-HELLO ctxRes=GAME-RESOURCE-HELLO classLoader=dalvik.system.DexClassLoader native=NATIVE-HELLO
MinecraftRichStub: onStart
MinecraftRichStub: onResume
KSMplRuntime:      Minecraft runtime attached in-process: /data/app/~~.../base.apk
```

What this proves:

- The installed game APK's **dex code** was loaded with a `DexClassLoader` **inside KS MPL's process** (no separate game process, no external intent).
- The game's **custom `Application`** was instantiated and `onCreate()` ran against a game-scoped `Context` (package identity, resources, assets, and class loader are the game's).
- The game's **`MainActivity`** was instantiated via the public `Instrumentation.newActivity(...)` with the KS MPL window token, and driven through `onCreate`/`onStart`/`onResume`.
- The game's **native library** loaded successfully (`native=NATIVE-HELLO`) from the installed package's native-library directory.
- The game's **own resources** resolved (`GAME-RESOURCE-HELLO`) while KS MPL host resources stayed separate.
- The game UI **rendered inside the KS MPL window** and filled the screen (2340×1080).

Evidence: `docs/evidence/05-inprocess-game-loaded.png`.

### 4.3 Case C — Input passes through to the hosted game

Tapping the game's button (at its rendered bounds) logged `MinecraftRichStub: button clicked 1` and the on-screen text changed to `GAME-RESOURCE-HELLO NATIVE-HELLO CLICK-1`. Touch events flow from the KS MPL window through the hosted decor view into the game's views.

Evidence: `docs/evidence/06-inprocess-game-button-clicked.png`.

### 4.4 Case D — Back returns to KS MPL and tears the runtime down

Pressing Back logged the full forwarded teardown and returned to the KS home screen (brand, `MINECRAFT READY`, `LAUNCH MINECRAFT`):

```
MinecraftRichStub: onBackPressed
MinecraftRichStub: onPause
MinecraftRichStub: onStop
MinecraftRichStub: onDestroy
```

The host called `callActivityOnPause/Stop/Destroy` on the hosted activity, removed its decor from the KS window, and restored the home UI.

Evidence: `docs/evidence/07-back-to-ks-home.png`.

### 4.5 Case E — Relaunch reuses the cached runtime (no native double-load)

Launching again in the same KS MPL process:

```
KSMplRuntime:      Reusing cached Minecraft runtime for relaunch
MinecraftRichStub: onCreate ... native=NATIVE-HELLO
MinecraftRichStub: onStart
MinecraftRichStub: onResume
KSMplRuntime:      Minecraft runtime attached in-process: ...
```

- `grep -c UnsatisfiedLinkError` over logcat: **0**.
- The game's `Application.onCreate` did **not** re-run (the `Application` is created once per process and reused); a fresh `MainActivity` was created.
- This is the fix for the `UnsatisfiedLinkError: Shared library ... already opened by ClassLoader` that occurs if a new `DexClassLoader` re-opens an already-loaded native library. KS MPL caches the class loader, resources, and `Application` per process, keyed by the installed APK identity.

Evidence: `docs/evidence/08-inprocess-game-relaunched.png`.

### 4.6 Case F — Uninstall/ready transitions

Re-installing the stub and returning to KS MPL restored **MINECRAFT READY**; uninstalling it returned **MINECRAFT NOT INSTALLED**. The status pill reflects the real `PackageManager` state on every resume/focus change.

---

## 5. Not verified at runtime (honest limitations)

- **Real Minecraft Bedrock gameplay was not launched** — the official game binary was not present on the emulator/runner. The stub verifies the *hosting mechanism* (in-process dex/native/resource/Application/Activity loading and lifecycle), not Mojang's game runtime.
- **Retail-device hidden-API enforcement:** every platform method KS MPL uses (`Instrumentation.newActivity` 10-arg, `callActivityOnCreate/Start/Resume/Pause/Stop/Destroy`, `Instrumentation.newApplication`) is **public SDK** (confirmed present in `android.jar` and flagged `SDK,TEST-API`, not `BLOCKED`, in the Android 15 framework dump). They are therefore not subject to hidden-API blocking. Behavior was confirmed on the API 35 emulator; a retail-device pass is still recommended.
- **Real-Minecraft specifics unverified:** native library discovery for Mojang's multi-ABI/`extractNativeLibs=false` packaging, Play licensing/signature checks, `GameActivity`/AndroidX lifecycle expectations, storage/world access, split-APK resource handling, and any game-internal `startActivity` calls that would leave the hosted activity. These are inherent risks of in-process hosting without the real APK and are documented, not claimed.
- **Physical-device form factors** (foldables, notches, API 26–29 legacy inset path) were not hardware-tested; the API 35 immersive path was exercised.
- **Open Google Play** action was present but not exercised against a signed-in Play Store flow.
- **Release APK** is compiled but unsigned (no release keystore created/committed).
- **Performance/memory profiling** was not performed.

---

## 6. How to reproduce

```bash
# Build + static checks
./gradlew --no-daemon clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug

# Install on emulator/device
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.ks.andriod.mcpe.launcher/.MainActivity

# Watch the in-process host
adb logcat -s KSMplRuntime:V MinecraftRichStub:V AndroidRuntime:E
```

To exercise the ready path on an emulator without the real game, install a temporary debug-signed stub with applicationId/package `com.mojang.minecraftpe`, a custom `Application`, a themed exported `MAIN`/`LAUNCHER` `.MainActivity`, game resources, and a native `.so`; then repeat §4.2–§4.5. Remove the stub afterward (`adb uninstall com.mojang.minecraftpe`). The stub used for this report lives outside the repository and is never committed.