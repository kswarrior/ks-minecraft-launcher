# KS MPL Verification Report

**Date:** 2026-12-21
**Build:** KS MPL v1.0.0 (versionCode 1) — KS Native Runtime Manager redesign.
**Scope:** build, unit tests, lint, APK inspection, and Android 15 emulator verification of the runtime-manager + reliable-launch system that replaced the experimental in-process `DexClassLoader` host.

> **Headline:** KS MPL now **manages** the installed Minecraft runtime (detection, version, split APKs, native libraries, ABI, storage, readiness, diagnostics) through supported `PackageManager` APIs and **launches it reliably** through Android's launcher mechanism. The fragile in-process `DexClassLoader` re-host — the source of the `RXI7JKRpFqNtBTS9 not found` failure — has been **removed**. Minecraft is never bundled, copied, subclassed, or re-hosted by KS MPL.

---

## 1. Why the in-process host was removed (the `RXI7JKRpFqNtBTS9` fix)

### The failure
On a real device with the licensed game installed, tapping **Launch** showed:

```
Minecraft could not be loaded: RXI7JKRpFqNtBTS9 not found.
```

### Root-cause analysis (REAs of LeviLauncher v1.7.8 + Android framework)
The previous build tried to run Minecraft **inside KS MPL's process**: it `DexClassLoader`-loaded the installed APK, instantiated the game's `Application`/`MainActivity` via `Instrumentation`, and drove their lifecycle inside the KS MPL window. Reverse-engineering LeviLauncher (the launcher that *does* work on the same phone) showed why that approach cannot work for a protected commercial title:

- **LeviLauncher bundles Mojang's classes.** Its own `classes.dex` contains `com.mojang.minecraftpe.MainActivity`, `BrazeManager`, `CrashManager`, `com.google.androidgamesdk.GameActivity`, and the `R$*` resource classes. Its `MinecraftActivity` literally `extends com.mojang.minecraftpe.MainActivity`.
- **It runs a proprietary native runtime.** `MinecraftRuntimePreparer.prepare` → `GamePackageManager.loadLibraryDetailed` → `NativeBridgeHelper` bootstraps `gxcore`, then loads `c++_shared`, `HttpClient.Android`, `fmod`, `MediaDecoders_Android`, `MallocRedirect`, `PlayFabMultiplayer`, `maesdk`, and finally `libminecraftpe.so` in a fixed order, plus a preloader (`ModManager.ensurePreloaderLoaded`).
- **It fakes the package environment.** `MinecraftLauncher.createFakeApplicationInfo` points the game at LeviLauncher-managed `base.apk.levi`, native-lib, data, and split directories, and `MinecraftActivity` overrides `getDataDir()`/`getCacheDir()`/`getAssets()` to redirect storage.

`RXI7JKRpFqNtBTS9` is an obfuscated/dynamically-referenced component of the game's protected runtime. When KS MPL re-hosted the game's code in a foreign `DexClassLoader` — without LeviLauncher's bundled classes, ordered native bootstrap, preloader, faked `ApplicationInfo`, and licensing environment — the game's runtime could not resolve that component, producing the "not found" error. Reproducing that environment would require **bundling Mojang's code and reimplementing LeviLauncher's proprietary native runtime**, both of which are off-limits (licensing + the project's no-redistribution rule).

### The fix
Remove the re-host entirely. KS MPL now:
1. **Detects and validates** the installed runtime with supported `PackageManager` APIs (no code loading).
2. **Launches** the game through Android's launcher mechanism (`PackageManager.getLaunchIntentForPackage` → `startActivity`), so the game runs **in its own process with its full native runtime and licensing** — exactly how every installed app is started.

Because KS MPL no longer loads or executes the game's code, the `RXI7JKRpFqNtBTS9`-class failure cannot occur. (The definitive per-device stack trace would live in logcat under the `KSMplRuntime` tag; the new manager logs detection and every launch/failure there for future diagnosis.)

---

## 2. Environment

| Component | Version / detail |
|---|---|
| OS / host | Linux x86_64 runner, KVM available |
| JDK | Java 17 source/target (Gradle toolchain) |
| Build system | Gradle **9.9.4** (wrapper committed) |
| Android Gradle Plugin | **9.5.3** |
| Android SDK | `compileSdk 36`, `build-tools 36.0.0`, `targetSdk 35`, `minSdk 26` |
| Emulator | Android 15 (API 35), Pixel 5 AVD, `google_apis/x86_64`, 2340×1080 @ 440 dpi (landscape) |

---

## 3. Build, unit tests, and lint

```bash
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug
# BUILD SUCCESSFUL
```

| Task | Result |
|---|---|
| `:app:assembleDebug` | **PASS** |
| `:app:assembleRelease` | **PASS** (reproducible across consecutive runs) |
| `:app:testDebugUnitTest` | **PASS** — **8 tests, 0 failures, 0 errors** |
| `:app:lintDebug` | **PASS** — **0 errors, 8 warnings** (accepted/documented) |

### 3.1 Unit tests (8)
- `LaunchStrategyTest` — **4 tests**: `LAUNCH_READY` / `NOT_INSTALLED` / `NO_LAUNCH_ACTIVITY` decision table (installed-with-activity, missing package, missing package beats stale flag, installed-without-activity).
- `RuntimePathsTest` — **4 tests**: base+split APK collection keeps order/drops duplicates, ignores null/empty, base-only install, result is unmodifiable.

### 3.2 Lint (0 errors, 8 warnings — accepted)
`OldTargetApi`, `GradleDependency` (SDK pinned deliberately); `UseRequiresApi` ×4 (nested `@TargetApi` helpers — AndroidX `@RequiresApi` intentionally not added because the app has no runtime AndroidX dependency; every call site is guarded by an explicit `SDK_INT` check); `ObsoleteSdkInt` (mipmap `-v26` bucket); `MergeRootFrame` (root `FrameLayout` kept for the layered home layout).

---

## 4. APK inspection (aapt2)

- `package: name='com.ks.andriod.mcpe.launcher' versionCode='1' versionName='1.0.0'`
- `minSdkVersion:'26'`, `targetSdkVersion:'35'`, compileSdk 36
- `application-label:'KS MPL'`, `application-isGame`
- `<queries>` contains `com.mojang.minecraftpe`
- **`uses-permission` count: 0**
- Debug-signed `release/KS-MPL-v1.0.0.apk`; unsigned `release/KS-MPL-v1.0.0-release-unsigned.apk`.

Artifact hashes (this build):

| Artifact | SHA-256 |
|---|---|
| `release/KS-MPL-v1.0.0.apk` | `24a02efce67ebe614ce5386a0d6e7500562ce51fa0f71eaf3062f60c294058fe` |
| `release/KS-MPL-v1.0.0-release-unsigned.apk` | `ca8e507893b29a9c63fbd7bebb342b754b747e4f010c1d7e5e941e81929afc97` |

---

## 5. Emulator runtime verification (Android 15 / API 35)

A local **test-only stub** package `com.mojang.minecraftpe` (custom `Application`, theme, game resources, a native `.so`, exported `MAIN`/`LAUNCHER` `.MainActivity`) was built outside the repository — it is **not Minecraft** and is **not committed**. It exists solely to exercise detection, diagnostics, and the launch path.

### 5.1 Detection (supported APIs only)
`KSMplRuntime` log on launch:

```
Detected Minecraft runtime: installed=true version=null(0) splits=0 nativeLibs=1
nativeAbi=x86_64 deviceAbis=[x86_64, arm64-v8a]
launchActivity=com.mojang.minecraftpe.MainActivity
```

The manager resolved the package, label, base APK path + readability, split count, native-library directory + file list, the ABI **derived from the ABI-specific `nativeLibraryDir` path** (the package's `primaryCpuAbi` is a hidden field and is deliberately *not* read), device ABIs from `Build.SUPPORTED_ABIS`, and the launcher activity — all via `PackageManager`/public surface.

### 5.2 Diagnostics dialog
Tapping the status pill opens a scrollable report built entirely from the detection snapshot:

```
Package: com.mojang.minecraftpe
Label: Minecraft Test Stub
Version: (unknown) (code 0)
Base APK: /data/app/~~.../com.mojang.minecraftpe-.../base.apk
Base APK readable: yes
Split APKs: 0
Native library dir: /data/app/~~.../lib/x86_64
Native libraries: 1
  lib: libgametest.so
Native library ABI: x86_64
Device ABIs: x86_64, arm64-v8a
Data dir: /data/user/0/com.mojang.minecraftpe
Launcher activity: com.mojang.minecraftpe.MainActivity
Launchable: yes
```

Evidence: `docs/evidence/04-runtime-diagnostics.png`.

### 5.3 Reliable launch (game runs in its OWN process)
Tapping **Launch**:

```
KSMplRuntime:    Launched Minecraft via component ComponentInfo{com.mojang.minecraftpe/com.mojang.minecraftpe.MainActivity}
MinecraftRichStub: GameApplication.onCreate ...            (PID 7573 — the game's own process)
MinecraftRichStub: onCreate ... classLoader=dalvik.system.PathClassLoader native=NATIVE-HELLO
topResumedActivity=ActivityRecord{... com.mojang.minecraftpe/.MainActivity ...}
```

Key facts:
- The game started in **its own process** (PID 7573, distinct from KS MPL's PID 7390) — not re-hosted inside KS MPL.
- Its class loader is the normal **`PathClassLoader`** (no `DexClassLoader`), and its **native library loaded** (`NATIVE-HELLO`) — the full runtime environment is intact.
- No `RXI7JKRpFqNtBTS9`-style error, no `UnsatisfiedLinkError`, no crash.

Evidence: `docs/evidence/05-launch-stub-own-process.png`.

### 5.4 Not-installed handling
With the stub uninstalled, the status pill shows **MINECRAFT NOT INSTALLED** and the log records `Minecraft package not installed`. Tapping Launch opens the dialog (*Minecraft not installed* / OK / OPEN GOOGLE PLAY). Evidence: `docs/evidence/01-home-not-installed.png`, `docs/evidence/02-not-installed-dialog.png`. Ready-state home: `docs/evidence/03-home-ready-test-stub.png`.

---

## 6. Not verified / honest limitations

- **Real Minecraft Bedrock was not run.** The official game binary was not available on the emulator/runner, so verification used a labelled stub. The *mechanism* (detect → validate → hand launch to Android) is verified; the stub is not Mojang's runtime.
- **Why the launch path is nonetheless reliable for the real game:** it is the standard Android launch. Android starts the installed package in its own process with its complete native runtime, resources, and Play licensing — the same path every launcher's "play" action uses. The failure mode that broke the in-process experiment (re-hosting protected code in a foreign class loader) is structurally impossible here because KS MPL never loads the game's code.
- **In-process execution is not achievable** in a clean-room launcher: it requires bundling Mojang's classes and reimplementing a proprietary native bootstrap/preloader (as LeviLauncher does). KS MPL intentionally does not do this.
- **ABI** is derived from the native-library path because `ApplicationInfo.primaryCpuAbi` is hidden; a mismatch is surfaced as a warning, not a hard block (Android resolves native libs at install time).
- **Physical-device form factors** (foldables, notches, API 26–29 legacy insets) were not hardware-tested; the API 35 immersive path was exercised.
- **Open Google Play** action was present but not exercised against a signed-in Play Store flow.
- **Release APK** is unsigned (no release keystore committed). **Performance/memory profiling** not performed.

---

## 7. How to reproduce

```bash
./gradlew --no-daemon clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.ks.andriod.mcpe.launcher/.MainActivity
adb logcat -s KSMplRuntime:V          # detection + launch/failure diagnostics
```

To exercise the ready path without the real game, install a temporary debug-signed stub with package `com.mojang.minecraftpe`, a custom `Application`, a themed exported `MAIN`/`LAUNCHER` `.MainActivity`, game resources, and a native `.so` (see `.opencode/skills/mc-launch-emulator-test/references/stub-build.md`), then repeat §5. Remove it afterward (`adb uninstall com.mojang.minecraftpe`). The stub is never committed.