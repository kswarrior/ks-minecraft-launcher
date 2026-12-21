---
name: ks-mpl-conventions
description: Project-wide conventions for the KS MPL Android launcher (package id, branding, no-permission policy, code style, runtime-manager rules). Use when editing any file in this repo.
---

# KS MPL conventions

KS MPL (`com.ks.andriod.mcpe.launcher`) is an original, clean-room Android launcher that **manages the installed Minecraft Bedrock runtime (detection, version, splits, native libs, ABI, storage, diagnostics) and launches it reliably** through Android's launcher mechanism. Keep every change consistent with these rules.

## Identity (never change without an explicit request)
- Application ID / namespace: `com.ks.andriod.mcpe.launcher` (the `andriod` spelling is intentional — it was requested verbatim).
- App name / label: `KS MPL`.
- Owner / developer credit shown in-app: `KS Warrior dev`.
- Orientation: landscape (`sensorLandscape`), immersive fullscreen with display-cutout safe areas.
- The single primary action is the bottom-right **LAUNCH MINECRAFT** button.

## Hard constraints
- **No Android permissions.** The packaged manifest must keep `uses-permission` count at 0. Do not add runtime permissions.
- **No runtime library dependencies.** Pure Java + platform Android views only. No AndroidX/Material/Kotlin additions unless explicitly requested.
- **No network, no analytics, no ads, no bundled telemetry.**
- **Never bundle, copy, download, load, re-host, or redistribute Mojang/Minecraft code or assets.** The game is inspected through `PackageManager` and started through Android's launcher; KS MPL must never `DexClassLoader`-load, subclass, or execute the game's code in its own process (that fails against the protected runtime and would require redistributing Mojang code). See `docs/verification.md` §1.
- **Do not commit** LeviLauncher code/assets, Minecraft APKs, emulator test stubs, or `/tmp/opencode` artifacts. Temporary stubs live outside the repo.
- Use only **public SDK** platform APIs for runtime management and launching (see `ks-mpl-android-verify`). No hidden/reflection APIs (e.g. do not read hidden fields like `ApplicationInfo.primaryCpuAbi`).

## Code style
- Java 17 source/target, 4-space indent, `final` classes/methods where practical.
- Package-private helpers stay in `com.ks.andriod.mcpe.launcher`.
- API-gated code goes in nested `@TargetApi(N) ApiNImpl` classes with explicit `Build.VERSION.SDK_INT` guards at call sites (do not add AndroidX `@RequiresApi`).
- Pure decision logic (launch strategy, path normalization) must stay in separate classes with JVM unit tests under `app/src/test/`.
- Keep user-facing strings in `res/values/strings.xml`; keep KS colors in `res/values/colors.xml` (`ks_*` prefix).
- Errors must be honest: catch failures and show a readable `AlertDialog`; never crash, never show a fake splash or simulated game UI.

## Verification is mandatory
After any change run `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug` and keep Lint at 0 errors. Record results in `docs/verification.md`.