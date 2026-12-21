---
name: android-build-verify
description: Build, unit-test, lint, and inspect the KS MPL Android APK. Use after any code/resource change to confirm the project compiles, tests pass, lint has 0 errors, and the packaged manifest is correct.
---

# Android build verification

Run from the repo root. Requirements: JDK 17+, Android SDK with platform 36 + build-tools 36.0.0 (`ANDROID_HOME=/usr/local/lib/android/sdk`), committed Gradle wrapper (9.9.4 / AGP 9.5.3).

## Standard check

```bash
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug
```

Or use the helper:

```bash
.opencode/skills/android-build-verify/scripts/verify.sh
```

## Pass criteria
- `BUILD SUCCESSFUL`.
- Unit tests: currently **10/10** (`LaunchStrategyTest` 6, `RuntimePathsTest` 4). Keep them green; add tests for new pure logic.
- Lint: **0 errors**. Warnings are acceptable only if already documented in `docs/verification.md` §2.2; new warnings must be justified or fixed.
- Test results XML: `app/build/test-results/testDebugUnitTest/*.xml` (`failures="0" errors="0"`).
- Lint reports: `app/build/reports/lint-results-debug.{txt,html,xml}`.

## APK inspection (aapt2)

```bash
AAPT2=$ANDROID_HOME/build-tools/36.0.0/aapt2
$AAPT2 dump badging app/build/outputs/apk/debug/app-debug.apk
$AAPT2 dump xmltree app/build/outputs/apk/debug/app-debug.apk --file AndroidManifest.xml
```

Confirm:
- `package: name='com.ks.andriod.mcpe.launcher'`, `application-label:'KS MPL'`, `application-isGame`.
- `minSdkVersion:'26'`, `targetSdkVersion:'35'`.
- `launchable-activity: ...MainActivity`.
- `<queries>` contains `com.mojang.minecraftpe`.
- **`uses-permission` count == 0.**

## After a successful build
- Copy artifacts to `release/` and refresh hashes (see `ks-mpl-release`).
- Update `docs/verification.md` with new test counts, lint counts, and artifact SHA-256.