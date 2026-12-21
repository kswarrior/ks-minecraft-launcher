---
name: ks-mpl-android-verify
description: Runtime-verify KS MPL's Minecraft runtime manager and launch path on an Android emulator/device (install, detection, diagnostics dialog, reliable own-process launch, not-installed dialog). Use when validating runtime behavior, not just the build.
---

# KS MPL Android runtime verification

Verifies the **KS Native Runtime Manager + reliable launch** on a running Android device. The build-level checks live in `android-build-verify`; this skill covers on-device behavior.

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

## Watch the runtime manager
```bash
adb logcat -s KSMplRuntime:V AndroidRuntime:E
```

## Cases to verify (reference results in docs/verification.md §5)
1. **Ready state** — status pill `MINECRAFT READY` (emerald).
2. **Detection** — `KSMplRuntime: Detected Minecraft runtime: installed=true ...` reports version, splits, native libs, path-derived ABI vs device ABIs, and the launcher activity (all via supported `PackageManager` APIs).
3. **Diagnostics** — tap the status pill → scrollable dialog shows the full runtime report (package, label, version, base APK + readability, splits, native-lib dir + `.so` list, native ABI, device ABIs, data dir, launcher activity, warnings).
4. **Reliable launch** — after tapping LAUNCH MINECRAFT:
   - `KSMplRuntime: Launched Minecraft via component ComponentInfo{com.mojang.minecraftpe/...}`.
   - The game runs in **its own process** (a PID different from KS MPL's): `adb shell pidof com.mojang.minecraftpe` returns a separate PID.
   - `topResumedActivity` becomes `com.mojang.minecraftpe/.MainActivity`.
   - Stub log shows `classLoader=dalvik.system.PathClassLoader` and `native=<...>` (its native runtime loads normally).
   - No `RXI7JKRpFqNtBTS9`-style error, no `UnsatisfiedLinkError`, `grep -c FATAL` is **0**.
5. **Not installed** — uninstall the stub → status `MINECRAFT NOT INSTALLED` + `KSMplRuntime: Minecraft package not installed`; tapping Launch shows the dialog with OK / OPEN GOOGLE PLAY.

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