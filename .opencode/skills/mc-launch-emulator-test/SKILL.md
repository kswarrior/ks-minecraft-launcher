---
name: mc-launch-emulator-test
description: Build and use a local test-only "Minecraft" stub package (com.mojang.minecraftpe) to exercise KS MPL's runtime detection, diagnostics, and reliable launch on an emulator without the real game. Use when the real Minecraft APK is unavailable.
---

# Minecraft launch emulator test (local stub)

When the real Minecraft Bedrock binary is unavailable, verify KS MPL's **runtime manager + launch path** against a **local test-only stub** that mimics a real game package. The stub is **never committed** and **never bundled**; keep it under `/tmp/opencode/`.

See `references/stub-build.md` for a complete, working stub (custom `Application`, theme, game resources, native `.so`, exported `MainActivity`) and the exact `aapt2`/`javac`/`d8`/`apksigner` build commands.

## What the stub must exercise
- Package/applicationId `com.mojang.minecraftpe`.
- A custom `Application` (e.g. `GameApplication`) that logs `onCreate` and resolves a game string resource.
- A custom theme + game-owned string/layout resources.
- An exported `.MainActivity` with `MAIN`/`LAUNCHER`, a clickable button, and lifecycle logging.
- A tiny native library (`System.loadLibrary` in a static initializer) so the stub proves the game's native runtime loads **in its own process** when launched normally.

## Build + install
```bash
# build the stub (see references/stub-build.md), then:
adb install -r /tmp/opencode/mcstub_rich/rich.apk
```

## Test against KS MPL
Follow `ks-mpl-android-verify` for the detection/diagnostics/launch/not-installed cases. Key expectations:
- KS MPL's `KSMplRuntime` log reports the stub's version, splits, native libs, path-derived ABI, and launcher activity.
- Tapping the status pill shows the diagnostics dialog with the stub's real package data.
- Tapping **Launch** starts the stub **in its own process** (a PID different from KS MPL's) with its normal `PathClassLoader` and `native=NATIVE-HELLO`; `topResumedActivity` becomes `com.mojang.minecraftpe/.MainActivity`.
- No `RXI7JKRpFqNtBTS9`-style error, no `UnsatisfiedLinkError`, no crash.

## Cleanup
```bash
adb uninstall com.mojang.minecraftpe
```
Never leave the stub installed when finishing a verification run that should end in a clean state, and never commit it.