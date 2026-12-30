# Issue 1: Minecraft stuck on "Connecting..." after login

## Symptom
- After launching Minecraft through KS MCL, clicking any menu button shows "Connecting..." and opens Microsoft/Xbox login.
- Login completes and the username is displayed, but trying to play still shows "Connecting..." forever.
- LeviLauncher-Android works on the same setup.

## Confirmed facts / findings so far
- KS MCL package: `com.ks.android.minecrft.launcher`; Minecraft package: `com.mojang.minecraftpe`; ABI `arm64-v8a`; minSdk 28, compileSdk 36, targetSdk 35.
- Merged KS manifest does include `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, network security config, XAL activities, and cleartext traffic.
- KS `minecraft-compat` Java sources and manifest are essentially identical to upstream LeviLauncher `minecraft` module (only `WorldRecovery.java` differs slightly by a `@JvmStatic` import/annotation).
- Upstream reference repo: `https://github.com/LiteLDev/LeviLauncher-Android` at commit `b2be0e4` (latest at investigation time, tags up to v1.7.8).
- KS bundles `libgxcore.so` (upstream binary patched with 3 NOPs by `tools/patch_gxcore.py`), `libPlayFabMultiplayer.so` (same hash as upstream), `libHttpClient.Android.so`, and `libdiscord_partner_sdk.so`.
- Upstream `app/src/main/jniLibs` contains only `libgxcore.so`, `libPlayFabMultiplayer.so`, `libinbuiltmods.so`, but upstream builds `libHttpClient.Android.so` via CMake from submodule commit `f8ae1d9cf931d9d55542865eee395adca5bdbe41` and packages it into the APK.
- Upstream `GamePackageManager` extracts `libHttpClient.Android.so` from the Minecraft APK as an optional lib, requires it for Minecraft >= 1.21.130 (beta threshold 1.21.130.20), and loads it from the extracted version cache directory (not from app jniLibs).
- `libPlayFabMultiplayer.so` has `DT_NEEDED: libHttpClient.Android.so`; load order must have `libHttpClient` loaded first.
- KS `NativeRuntimeSupport` version gates currently match upstream:
  - uses native library bundle: >= 1.21.110 (beta 1.21.110.22)
  - requires HttpClient/PlayFab: >= 1.21.130 (beta 1.21.130.20)
  - uses bundled media decoder: >= 1.27.0
  - needs MallocRedirect: >= 1.26.70
- KS `GameHostActivity` mirrors upstream library load order closely:
  - >= 1.26.70: `NativeBridgeHelper.loadMinecraftRuntime(libminecraftpe, telemetry)` -> `libHttpClient` -> bundled PlayFab -> bundled maesdk -> fmod/media/MallocRedirect/minecraftpe/gxcore bootstrap
  - 1.21.110..1.26.x: c++_shared -> HttpClient -> fmod/media/minecraftpe/PlayFab/gxcore bootstrap
- KS `NativeImageGuard` is copied from upstream (token bumped to `img_v6`); KS `publishStagedImage` uses same in-place `rewriteImage(path, path)` as upstream and writes clean markers.
- Upstream merged manifest has extra `<queries>`: `com.discord`, Discord RPC intent, `VIEW https` with `BROWSABLE`, and `android.support.customtabs.action.CustomTabsService`. KS merged manifest has `VIEW https` (no explicit BROWSABLE in that query) and billing queries, but lacks CustomTabsService query. Login itself works, so browser selection is not fully blocked.
- KS `GameHostActivity` runs in the main process extending vendored `com.mojang.minecraftpe.MainActivity`, redirects files/data/cache/external/obb/assets, sets XAL telemetry provider, configures Firebase extras, installs Conscrypt.
- Upstream `MinecraftActivity` does essentially the same Android library/storage/auth setup, plus preloader (`libpreloader.so` via GameActivity metadata) and mod hooks.
- `XalInitTelemetry.java` is identical to upstream: loads `libmaesdk.so` through provider path passed by host, then constructs `new HttpClient(context)`.
- KS `KsApplication` only stores app context; no storage redirection (same as upstream `LauncherApplication` except launcher services/init).
- `XalInitTelemetry`, `com.microsoft.xal.*`, `com.microsoft.applications.*`, `com.xbox`, `com.microsoft.playfab` compat Java sources were compared and match upstream.
- Upstream `MinecraftRuntimePreparer` calls `NativeBridgeHelper.loadMinecraftRuntime` during preparation before preloader and library bundle load; `PreloaderInput.prepareRuntime()` afterwards. KS calls `loadMinecraftRuntime` inside `GameHostActivity.loadMinecraftLibraries`; no preloader.
- `libgxcore.so` appends ZIP runtime entries `lib/libmaesdk.so` and `lib/libMediaDecoders_Android.so`; KS extracts them to `code_cache/gxcore-runtime` using `GxCoreLibraryBundle`.
- KS import (`KsHost.publishImport`) extracts only `NativeRuntimeSupport.extractableLibraries` and requires `cacheRequiredLibraries`; it does NOT extract `libpairipcore.so`. Upstream recent code also does not appear to extract PairIP core for normal launch.
- Known upstream history checked: `0dd60a1` fixed 1.21.130 login by loading `libmaesdk.so` in `XalInitTelemetry`, `35e54f4` added missing PlayFab Java files, `4e409c8` added missing HttpClient lib, `e9777f9` refreshes Microsoft/Xbox credentials before launch, `66e4a19` added 1.27.0.22 beta / GxCoreLibraryBundle support.
- Cannot reproduce Minecraft at runtime locally (no ARM device/Minecraft APK); validation must be source/binary comparison plus build checks.

## What is complete
- Release APK rebuilt and copied to `release/KS-MCL-1.0.0-release.apk` before this round of changes; signature verified valid v2 with 1 signer.
- Source/manifests/native-library parity audit completed for most runtime pieces.
- No source fix has been applied yet for the actual post-login "Connecting" failure.
- Investigation notes are now recorded in this file.

## Current hypotheses (not yet proven)
1. A subtle mismatch in XAL/Minecraft authentication token storage or XAL browser return path after login (username shows, but native Xbox Live/PlayFab session is not fully established).
2. Missing manifest `<queries>` for CustomTabs/browser visibility affecting post-login/network flows (less likely because login browser works).
3. Bundled/patched `libgxcore.so` or `libHttpClient.Android.so` behavior differs from upstream runtime in a way that breaks native networking after login.
4. Missing upstream preloader/runtime preparation behavior or a platform/build config difference (e.g. NDK/CMake flags, 16KB alignment, JNI initialization) affecting native networking/PlayFab.
5. A storage/auth path difference for per-version isolated game data or XAL token persistence compared with LeviLauncher.

## Next steps
1. Inspect XAL login return path in `IntentHandler`, `BrowserLaunchActivity`, `Interop`, `Storage`, `XalExporter` and compare with upstream commit `e9777f9` behavior; verify KS stores/reads XAL tokens at paths Minecraft expects for the selected per-version profile.
2. Inspect upstream `MsftAuthManager` / `XalExporter` / `Storage` and decide whether KS needs equivalent pre-launch credential preparation or XAL token export/storage path parity.
3. Diff KS `Platform`/`MainActivity` login/network-related methods against upstream `minecraft` module and upstream Java sources line-by-line for anything not yet checked.
4. Compare bundled `libHttpClient.Android.so` build flags/symbols with upstream CMake build (`f8ae1d9`) and check if loading it from extracted Minecraft APK is failing silently or if bundle extraction has an issue.
5. Review `libgxcore.so` patch sites in disassembly with more context to ensure patched branches only affect package identity check and not auth/network behavior.
6. Add missing manifest `<queries>` for `VIEW https` + `BROWSABLE` and `CustomTabsService` (and Discord queries if harmless) to match upstream.
7. Implement the identified fix, rebuild release APK into `release/KS-MCL-1.0.0-release.apk`, verify signature, and update this file with final results.
