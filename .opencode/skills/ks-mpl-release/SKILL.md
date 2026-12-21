---
name: ks-mpl-release
description: Produce and refresh KS MPL release artifacts (debug-signed + unsigned release APKs) under release/, with hashes and manifest checks. Use when cutting a build or updating the release/ folder.
---

# KS MPL release

Produces the two committed artifacts in `release/`:
- `KS-MPL-v1.0.0.apk` — debug-signed, installable.
- `KS-MPL-v1.0.0-release-unsigned.apk` — unsigned release build (sign with your own key before distribution).

Version is defined in `app/build.gradle.kts` (`versionName = "1.0.0"`, `versionCode = 1`). Bump both together if the user asks for a new version, and rename the artifacts accordingly.

## Steps
```bash
# 1. Build (tests + lint must pass first — see android-build-verify)
./gradlew --no-daemon :app:assembleDebug :app:assembleRelease

# 2. Copy to release/
cp app/build/outputs/apk/debug/app-debug.apk            release/KS-MPL-v1.0.0.apk
cp app/build/outputs/apk/release/app-release-unsigned.apk release/KS-MPL-v1.0.0-release-unsigned.apk

# 3. Hash + sanity-check
sha256sum release/*.apk
$ANDROID_HOME/build-tools/36.0.0/aapt2 dump badging release/KS-MPL-v1.0.0.apk
```

Or run `.opencode/skills/ks-mpl-release/scripts/make-release.sh`.

## Checklist
- [ ] `:app:testDebugUnitTest` and `:app:lintDebug` pass (0 lint errors) before building release.
- [ ] `release/` APK hashes match the freshly built Gradle outputs.
- [ ] Badging: package `com.ks.andriod.mcpe.launcher`, label `KS MPL`, `application-isGame`, minSdk 26 / targetSdk 35, **0 `uses-permission`**.
- [ ] Update `docs/verification.md` §3 with the new SHA-256 values.
- [ ] Commit `release/` + docs. Never commit Minecraft APKs or test stubs.

## Notes
- The release APK is intentionally **unsigned**; do not create or commit a release keystore.
- `.gitignore` allows `release/*.apk` via `!release/` + `!release/*.apk` while ignoring other `*.apk`.