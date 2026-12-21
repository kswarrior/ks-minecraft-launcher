---
name: mc-launch-emulator-test
description: Build and use a local test-only "Minecraft" stub package (com.mojang.minecraftpe) to exercise KS MPL's in-process host on an emulator without the real game. Use when the real Minecraft APK is unavailable.
---

# Minecraft launch emulator test (local stub)

When the real Minecraft Bedrock binary is unavailable, verify KS MPL's in-process host against a **local test-only stub** that mimics a real game package. The stub is **never committed** and **never bundled**; keep it under `/tmp/opencode/`.

See `references/stub-build.md` for a complete, working stub (custom `Application`, theme, game resources, native `.so`, exported `MainActivity`) and the exact `aapt2`/`javac`/`d8`/`apksigner` build commands.

## What the stub must exercise
- Package/applicationId `com.mojang.minecraftpe`.
- A custom `Application` (e.g. `GameApplication`) that logs `onCreate` and resolves a game string resource.
- A custom theme + game-owned string/layout resources (so resource isolation from the host is proven).
- An exported `.MainActivity` with `MAIN`/`LAUNCHER`, a clickable button, and `onCreate/onStart/onResume/onPause/onStop/onDestroy/onBackPressed` logging.
- A tiny native library (`System.loadLibrary` in a static initializer) to prove native loading through the `DexClassLoader`.

## Build + install
```bash
# build the stub (see references/stub-build.md), then:
adb install -r /tmp/opencode/mcstub_rich/rich.apk
```

## Test against KS MPL
Follow `ks-mpl-android-verify` for the launch/back/relaunch/not-installed cases. Key expectations:
- Stub logs appear under the **KS MPL PID** (in-process), with `classLoader=dalvik.system.DexClassLoader` and `native=NATIVE-HELLO`.
- Relaunch logs `Reusing cached Minecraft runtime` with **0** `UnsatisfiedLinkError`.

## Cleanup
```bash
adb uninstall com.mojang.minecraftpe
```
Never leave the stub installed when finishing a verification run that should end in a clean state, and never commit it.