---
name: ks-mpl-android-verify
description: Runtime-verify KS MPL's in-process Minecraft hosting on an Android emulator/device (install, launch, in-process load, input passthrough, back teardown, relaunch reuse, not-installed dialog). Use when validating runtime behavior, not just the build.
---

# KS MPL Android runtime verification

Verifies the **in-process** launch path on a running Android device. The build-level checks live in `android-build-verify`; this skill covers on-device behavior.

## Prerequisites
- `adb` on PATH (`$ANDROID_HOME/platform-tools`).
- A running emulator/device (`adb devices`). Android 15 / API 35 is the reference target.
- A **local test stub** package `com.mojang.minecraftpe` (never the real game, never committed) when the real game is unavailable. See `mc-launch-emulator-test` for building the stub.

## Install + launch
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am force-stop com.ks.andriod.mcpe.launcher
adb shell am start -W -n com.ks.andriod.mcpe.launcher/.MainActivity
```
If the system immersive-mode notification ("Got it") covers the UI, tap it away before dumping the hierarchy.

## Watch the in-process host
```bash
adb logcat -s KSMplRuntime:V MinecraftRichStub:V AndroidRuntime:E
```

## Cases to verify (reference results in docs/verification.md §4)
1. **Ready state** — status pill `MINECRAFT READY` (emerald).
2. **In-process launch** — after tapping LAUNCH MINECRAFT:
   - `KSMplRuntime: Prepared Minecraft runtime: <base.apk>` then `Minecraft runtime attached in-process`.
   - Stub `GameApplication.onCreate` + `MainActivity.onCreate/onStart/onResume` run with `classLoader=dalvik.system.DexClassLoader` and `native=<...>` (native lib loaded).
   - `topResumedActivity` stays `com.ks.andriod.mcpe.launcher/.MainActivity` (game is hosted, not a separate activity).
   - Game UI renders inside the KS window (`uiautomator dump` shows the game's text/button).
3. **Input passthrough** — tapping the hosted game's button fires its handler (log + UI change).
4. **Back teardown** — Back logs `onBackPressed/onPause/onStop/onDestroy` and returns to KS home.
5. **Relaunch reuse** — second launch logs `Reusing cached Minecraft runtime for relaunch` and `grep -c UnsatisfiedLinkError` is **0**.
6. **Not installed** — uninstall the stub → status `MINECRAFT NOT INSTALLED` + dialog with OK / OPEN GOOGLE PLAY.

## Screenshots
```bash
adb exec-out screencap -p > docs/evidence/<nn>-<case>.png
```
Save under `docs/evidence/` and reference them from `docs/verification.md`.

## Helper
```bash
.opencode/skills/ks-mpl-android-verify/scripts/emulator-check.sh
```
runs the install + launch + log capture and prints the key lines.

## After verifying
Update `docs/verification.md` (results, evidence filenames, artifact hashes) and commit docs + evidence. Do **not** commit stubs or the real game.