# Issue 1: Minecraft stuck on "Connecting..." after login

## Symptom
- After launching Minecraft through KS MCL, clicking any menu button shows "Connecting..." and opens Microsoft/Xbox login.
- Login completes and the username is displayed, but trying to play still shows "Connecting..." forever.
- LeviLauncher-Android works on the same setup.

## Root cause
- Minecraft 1.26.30+ online/Realms flows require the Google Play Games v2 classes in the host app.
- KS MCL declared the upstream `com.google.android.gms.games.APP_ID` metadata but did not depend on `com.google.android.gms:play-services-games-v2`, so its APK had none of the `com.google.android.gms.games.*` classes (232 classes present in LeviLauncher v1.7.8 were missing).
- Upstream LeviLauncher hit the same failure and fixed it in commit `e698ee5` ("fix: fixed Realms not working in 1.26.30.5") by adding `com.google.android.gms:play-services-games-v2:21.0.0`; the dependency remains in current upstream HEAD `b2be0e4` (also carried by `bcecd34`).
- KS MCL also lacked the upstream `<queries>` entries for `VIEW https` + `BROWSABLE` and `CustomTabsService`, which affect browser/Custom Tabs resolution for the XAL login flow.

## Fix applied
- `android/app/build.gradle.kts`
  - Added `implementation("com.google.android.gms:play-services-games-v2:21.0.0")`, matching upstream LeviLauncher-Android.
- `android/app/src/main/AndroidManifest.xml`
  - Added `<queries>` parity with upstream:
    - `android.intent.action.VIEW` + `android.intent.category.BROWSABLE` + `https` scheme.
    - `android.support.customtabs.action.CustomTabsService`.

## Verification
- Release build succeeded with JDK 21, Gradle 8.13, Android SDK 36, NDK `30.0.16248370`, and Rust target `aarch64-linux-android`:
  - `./gradlew :app:assembleRelease --no-daemon`
- Rebuilt APK copied to `release/KS-MCL-1.0.0-release.apk`:
  - Size: 39,743,964 bytes.
  - SHA-256: `9bb9f47e163af8585aaf78d88a22ee8d982a0157da1ecef37c7e224bed085b64`.
- APK signing verified with `apksigner verify --verbose --print-certs`:
  - Verified using APK Signature Scheme v2: true.
  - Number of signers: 1.
  - Certificate DN: `CN=KS MCL, OU=KS MCL, O=KS MCL, L=Unknown, ST=Unknown, C=IN`.
  - Certificate SHA-256: `2016f64a9ce35ae923e6ad4d18d00adfcb48dbcb61580b5ecf510381b088caf6`.
- DEX check confirms the rebuilt APK now contains all 232 `com.google.android.gms.games.*` classes present in LeviLauncher v1.7.8 (including `GamesClient`, `GamesSignInClient`, `AchievementsClient`, `LeaderboardsClient`, and `Games$GetServerAuthCodeResult`).
- Merged manifest check confirms the new `<queries>` entries and existing `com.google.android.gms.games.APP_ID` metadata are present.

## Final verification pass (2026-12-31)
- Confirmed current `HEAD` source still contains both fixes:
  - `android/app/build.gradle.kts` declares `com.google.android.gms:play-services-games-v2:21.0.0`.
  - `android/app/src/main/AndroidManifest.xml` declares the `VIEW` + `BROWSABLE` + `https` query and the `CustomTabsService` query.
- Re-verified `release/KS-MCL-1.0.0-release.apk` directly:
  - Size: 39,743,964 bytes; SHA-256 still `9bb9f47e163af8585aaf78d88a22ee8d982a0157da1ecef37c7e224bed085b64`.
  - `apksigner verify --verbose --print-certs`: v2 signature valid, 1 signer, certificate SHA-256 `2016f64a9ce35ae923e6ad4d18d00adfcb48dbcb61580b5ecf510381b088caf6`.
  - `aapt2 dump xmltree`: confirmed both new `<queries>` entries and `com.google.android.gms.games.APP_ID` metadata in the packaged manifest.
  - DEX scan: 232 unique `Lcom/google/android/gms/games/...;` descriptors, including `GamesClient`, `GamesSignInClient`, `AchievementsClient`, and `LeaderboardsClient`.
- Confirmed the only commits after the APK rebuild (`c728647`) touch `issue1.md` and `.github/workflows/android.yml`; no app source, manifest, or dependency files changed after the verified APK was built.
- Independently checked upstream LeviLauncher-Android commit `e698ee5` metadata: it adds exactly `com.google.android.gms:play-services-games-v2:21.0.0`, and upstream HEAD `b2be0e4` still carries the same version plus the same two `<queries>` entries. No additional code change is required for this issue.

## Previously audited facts retained
- KS MCL package: `com.ks.android.minecrft.launcher`; Minecraft package: `com.mojang.minecraftpe`; ABI `arm64-v8a`; minSdk 28, compileSdk 36, targetSdk 35.
- Merged KS manifest includes `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, network security config, XAL activities, and cleartext traffic.
- KS `minecraft-compat` Java sources and manifest match upstream LeviLauncher `minecraft` module except the minor `WorldRecovery.java` annotation difference.
- Bundled runtime libraries and load order match upstream:
  - `libgxcore.so` is the upstream patched binary with 3 launcher-package identity branches NOPed by `tools/patch_gxcore.py`.
  - `libPlayFabMultiplayer.so` matches upstream and needs `libHttpClient.Android.so` loaded first.
  - `libHttpClient.Android.so`, `libPlayFabMultiplayer.so`, `libmaesdk.so`, and `libMediaDecoders_Android.so` load paths and version gates match upstream.
- Upstream reference: `https://github.com/LiteLDev/LeviLauncher-Android` at commit `b2be0e4`; v1.7.8 release APK used for manifest/DEX comparison.
- No runtime ARM device or Minecraft APK is available in this environment, so in-game post-login connection could not be executed locally; the fix is ported directly from the upstream commit that resolved the same Realms/online connectivity failure.

## Remaining limitations
- Actual end-to-end online login/Realms connection still needs verification on an arm64 Android device with a legally owned Minecraft APK.
- KS MCL intentionally does not include LeviLauncher's optional launcher-managed Microsoft account preparation (`launcherManagedMcLoginEnabled` is false by default upstream as well), preloader/mod loader, or Discord Rich Presence.
