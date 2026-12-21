# LeviLauncher v1.7.8 (Android) — REA Analysis, Evidence Report, and KS MPL Implementation Plan

**Date:** 2026-12-21  
**Target analyzed:** `LeviLauncher-v1.7.8-release.apk` (package `org.levimc.launcher`)  
**Deliverable:** original KS-branded Android launcher **KS MPL** (`com.ks.andriod.mcpe.launcher`) implementing the first agreed increment: a landscape launcher home with a real **Launch Minecraft** action in the bottom-right corner.

---

## 1. Scope, legality, and method

The APK was legally obtained and analyzed statically for interoperability and behavioral understanding. No LeviLauncher source code, compiled code, resources, fonts, images, branding, or native libraries were copied into KS MPL. Every file under `app/` is original platform-Android code written for KS MPL.

**Repository baseline.** At the start of the task the `ks-minecraft-launcher` repository had no application code: only `LICENSE`, `retest.log`, and `.github/workflows/blank.yml`. There was no existing Android architecture to extend, so the task required both the native project scaffold and the functional increment. That fact is documented here rather than presenting the scaffold as pre-existing.

### 1.1 Tools used

| Tool | Purpose / pin |
|---|---|
| **REA** (`rea-agents`, JADX MCP + Apktool providers) | Artifact graph, package/manifest parsing, class listings, class/method decompilation, resource and string extraction |
| **JADX headless MCP JAR** | REA decompiler backend, pinned at `/tmp/opencode/tools/jadx-headless-mcp-0.8.0-all.jar`, SHA-256 `4b9a01c23845c123c217840182d2b5f2c26a7ca20dec3d08810b310fc80a2372` |
| **Apktool 3.0.3** | REA resource provider and independent decoded tree (`AndroidManifest.xml`, `res/`, `assets/`, `lib/`, `unknown/META-INF/*.version`) |
| **Android build-tools 36.0.0** | `aapt2 dump badging/xmltree`, `apksigner`, plus `d8`/`zipalign` only for temporary local test stubs outside the repository |
| **Gradle 9.9.4 + Android Gradle Plugin 9.5.3** | Build/test/lint for KS MPL (wrapper committed) |
| **Android Emulator, Android 15 / API 35** | Runtime verification on a Pixel 5 AVD (1080×2340 @ 440 dpi, forced landscape) |

REA was run with `REA_JADX_HEAP_MIB=4096`, `REA_JADX_OPERATION_TIMEOUT_MS=600000`, and `REA_APKTOOL_COMMAND=/tmp/opencode/tools/apktool`.

### 1.2 Artifact identity and analysis coverage

- File name: `LeviLauncher-v1.7.8-release.apk`
- Size: **36,271,770 bytes** (~34.6 MiB)
- SHA-256: `d73f95e3bf06e6c97e508a1de4780f8776ee816af5610a7b40a13013aaa593d0`
- REA artifact inspection ID root hash matches the same SHA-256.
- REA package result: `package_name=org.levimc.launcher`, `version_name=1.7.8`, `version_code=61559223`, `min_sdk=28`, `target_sdk=35`, `class_count=8137`, `resource_count=1767`.
- REA's class listing contains **8,137** classes, of which **782** are in `org.levimc.launcher.*` (with obfuscated/renamed helper classes elsewhere).
- Evidence records reviewed: **35 class inspection records**, **39 method-body records** under `rea/methods/`, plus the standalone `createMinecraftLaunchIntent` method record, package/artifact/resource analyses, full class lists, and direct parsing of decoded resources.
- English strings: REA's `resources.json` reported a paginated first page (`returned_count=2000`, `total_count=2175`, `unparsed_count=2`). The decoded `apktool_res/res/values/strings.xml` was parsed directly and contains **2,177 unique `<string>` names**; the strings in this report come from that XML.
- Resource tree observed in decoded Apktool output: **270** layouts, **14** `drawable*` directories (507 drawable resources per REA resource summary), **2** `anim*` directories (51 anims reported), **117** `values*` directories (base `values` plus 116 qualified variants; REA normalized 87 locales — a difference in grouping/counting, not a contradiction), 18 asset files, and 17 native libraries (all under `arm64-v8a`).

### 1.3 Evidence quality and limitations

- **Direct evidence** = manifest attributes, resources/layouts/strings, class fields, method signatures, and decompiled method bodies obtained by REA/Apktool.
- **Inferred evidence** = dependency/feature attributions derived from class/resource references when no version metadata or method body was available. These are marked as inferred below.
- **Signature verification:** REA reported `signature_verification: not_performed`; this report makes no claim about the signer identity, only about the APK hash above.
- **Native boundary:** `MinecraftRuntimePreparer.nativeSetupRuntime` could not be decompiled to Java body content; several native libraries (`libpreloader.so`, `libinbuiltmods.so`, `libleviworld.so`, etc.) were not reverse-engineered at the instruction level. Runtime setup behavior attributed to them is inferred from Java call sites and strings.
- **No live-service testing:** Microsoft/Google sign-in, Play download, licensing, mod catalogs, and CurseForge/LeviMC interactions were not dynamically executed. The APK contains live SDK/billing/ads components; no attempt was made to bypass any license, authentication, or billing control.
- **No real Minecraft binary:** Minecraft Bedrock itself was not distributed or side-loaded into the repository. Runtime launch verification used a local, clearly labelled test stub package `com.mojang.minecraftpe` on the emulator (see `docs/verification.md`).

---

## 2. Artifact and manifest findings (direct evidence)

### 2.1 Core metadata

| Field | Value | Source |
|---|---|---|
| Package | `org.levimc.launcher` | `rea/package.json` (`normalized_result`), decoded manifest |
| Version name / code | `1.7.8` / `61559223` | same |
| minSdk / targetSdk / compileSdk | `28` / `35` / `36` | same; manifest `compileSdkVersionCodename="16"` |
| Application class | `org.levimc.launcher.core.minecraft.LauncherApplication` | decoded manifest |
| App flags | `android:isGame="true"`, `android:appCategory="game"`, `extractNativeLibs="true"`, `supportsRtl="true"` | decoded manifest |
| Theme | `@style/Base.Theme.FullScreen` | decoded manifest |
| Components | **57 total:** 37 activities, 12 services, 4 providers, 4 receivers | REA component table |
| Exported components | **7** total in merged manifest (2 exported Levi activities + exported library components) | REA component table |
| Permissions | **21** declared permissions (including signature self-permission) | REA/manifest |
| Required feature | OpenGL ES 2.0 (`glEsVersion=0x20000`, required) | decoded manifest |
| Optional features | touchscreen, microphone | decoded manifest |
| `queries` | `com.mojang.minecraftpe`, `com.discord` + RPC service, GMS, Play Store/vending + billing bind, HTTPS VIEW / custom tabs | decoded manifest |
| Native ABI | `arm64-v8a` only | decoded `lib/` (17 `.so` files) |

### 2.2 Launch/orientation and component surface

- **`SplashActivity`** (`org.levimc.launcher.ui.activities.SplashActivity`): exported, `screenOrientation="sensorLandscape"`, `MAIN`/`LAUNCHER`; the launcher entry point.
- **`MainActivity`** (`org.levimc.launcher.ui.activities.MainActivity`): **exported**, `sensorLandscape`, theme `MainActivityTheme`, no intent filter in its declaration.
- **`IntentHandler`** (`org.levimc.launcher.ui.activities.IntentHandler`): exported, `singleTask`, `sensorLandscape`, `alwaysRetainTaskState="true"`, and `meta-data android.app.lib_name="preloader"`. Filters accept:
  - `minecraft://` VIEW links (BROWSABLE/DEFAULT),
  - `content`/`file` archives with MIME types `application/zip`, `x-zip`, `x-zip-compressed`, `application/octet-stream`,
  - file names/extensions including `.zip`, `.levibackup`, `.levipack`, `.mcmod`, `.so`, `.mcworld`, `.mcpack`, `.mcaddon`, `.mctemplate` with several path-pattern depths.
- **`MinecraftForegroundService`**: non-exported, `foregroundServiceType="specialUse"`, property `android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE` value: *"Keeps the user-started Minecraft runtime at foreground-process priority while the game activity is backgrounded."*
- **`LauncherNewsMessagingService`**: non-exported Firebase messaging service (`com.google.firebase.MESSAGING_EVENT`).
- **Crash process**: `CrashActivity` runs in a separate `:crash` process (per manifest/REA).
- Other launcher activities (all `sensorLandscape`, mostly non-exported): `ContentManagementActivity`, `NewsActivity`, `ContentListActivity`, `WorldEditorActivity`, `OptionsEditorActivity`, `CustomFlatWorldActivity`, `AboutActivity`, `InstancesActivity`, `SettingsActivity`, `InstanceSettingsActivity`, `AccountsActivity`, `GameDownloadActivity`, `GoogleLoginActivity`, `MsftLoginActivity`, `ModsFullscreenActivity`, `ModDetailActivity`, `ModConfigActivity`, `CurseForgeActivity`, `PackagesActivity`, `PackageActivity`, `ContentDetailsActivity`, `QuickLaunchActivity`, plus `MinecraftLoadingActivity` / `MinecraftActivity`.

The exported `IntentHandler` and `MainActivity` are a real attack surface to consider in any reimplementation; the manifest also requests sensitive permissions (`SYSTEM_ALERT_WINDOW`, `REQUEST_INSTALL_PACKAGES`, `RECORD_AUDIO`, install-referrer/ads-ID/billing). KS MPL intentionally requests none of these.

### 2.3 Permissions grouped by purpose (direct manifest evidence)

| Group | Permissions |
|---|---|
| Network/connectivity | `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE` |
| Device/UI/runtime | `RECORD_AUDIO`, `VIBRATE`, `POST_NOTIFICATIONS`, `WAKE_LOCK`, `SYSTEM_ALERT_WINDOW` |
| Foreground execution | `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` |
| Install/billing/push/ads | `REQUEST_INSTALL_PACKAGES`, `com.android.vending.CHECK_LICENSE`, `com.android.vending.BILLING`, `com.google.android.c2dm.permission.RECEIVE`, `com.google.android.gms.permission.AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`, `ACCESS_ADSERVICES_AD_ID`, `BIND_GET_INSTALL_REFERRER_SERVICE` |
| App self-permission | `org.levimc.launcher.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (signature) |

### 2.4 Native libraries (decoded `lib/arm64-v8a/`)

`libHttpClient.Android.so`, `libPlayFabMultiplayer.so`, `libc++_shared.so`, `libconscrypt_jni.so`, `libcrashlytics-common.so`, `libcrashlytics-handler.so`, `libcrashlytics-trampoline.so`, `libcrashlytics.so`, `libdatastore_shared_counter.so`, `libdiscord_partner_sdk.so`, `libgxcore.so`, `libinbuiltmods.so`, `libleviworld.so`, `libmaesdk.so`, `libpreloader.so`, `libxcrash.so`, `libxcrash_dumper.so`.

Directly visible roles include HTTP/PlayFab/crypto/crash/Discord/DataStore runtimes plus Levi-specific `preloader`, `inbuiltmods`, and `leviworld`. Their internal behavior was not reversed.

---

## 3. Reconstructed architecture

### 3.1 Layers

1. **Application shell** — `LauncherApplication.onCreate`; `SplashActivity` warms storage/preloader then fades to `MainActivity`; `MainActivity` inflates `ActivityMainBinding`, sets up nav bar and feature sections, initializes managers and `MainViewModel`.
2. **Minecraft runtime orchestration** — `MinecraftLauncher` validates a selected `GameVersion`, targets `MinecraftLoadingActivity`, and `MinecraftRuntimePreparer` resolves version/account/library state into a prepared runtime. `MinecraftActivity` extends `com.mojang.minecraftpe.MainActivity` and consumes that runtime. `MinecraftForegroundService` keeps the process prioritized while backgrounded. `MinecraftLaunchSession` carries the prepared handoff inside the process.
3. **Version/package layer** — `VersionManager`, `GameVersion`, `GamePackageManager` (installed package + custom `base.apk.levi` directories/profiles, split APK resolution, native-library extraction/cache, ABI detection) and `MinecraftProcessRestarter`.
4. **Mod layer** — `ModManager`, `ModNativeLoader`, `Mod`, `FileHandler`; loads/configures mods, writes manifests, enforces package refusal, orders mods, and coordinates inbuilt mods implemented around `libinbuiltmods.so` / preloader.
5. **Content layer** — `ContentManager` exposes worlds, resource packs, behavior packs, skin packs, screenshots, servers and counts; editors/readers include `WorldManager`, `GameWorld`, `WorldMetadataReader`, `WorldOperations`, `ResourcePackManager`, `ScreenshotManager`, `ServerManager`, `OptionsEditor`, `FlatWorldGenerator`, `StructureExtractor`, and LevelDB/NBT/render utilities.
6. **Package/catalog layer** — `PackageService` owns package workspaces/operations (install/update/uninstall/recover/cache clean, rollback-aware logging), `InstallPlanner`, `InstalledPackages`, LeviMC catalog/DB, GitHub proxy/mirror handling, optional shell scripts, and compatibility handling for LeviLamina (`lip.toml` / `tooth.json` strings) and modpack import/export.
7. **Accounts/downloads** — `MsftAuthManager` + `XalExporter` for Microsoft/Xbox/XAL flows; `GameDownloadActivity` + `PlayClient` / `PlayAccountStore` / `PlayDevice` / `PlayStoreValidator` for Google Play sign-in and Minecraft package download flows; `AccountsActivity`, `MsftLoginActivity`, `GoogleLoginActivity`.
8. **News, updates, crash diagnostics** — `NewsActivity`, `NewsNotificationHelper`, `LauncherNewsMessagingService`, assets `launcher/news.json` + `launcher/changelog.json`, `GithubReleaseUpdater("LiteLDev", "LeviLauncher-Android", ...)`, `CrashReporter`, `CrashActivity` (`:crash`).
9. **UI/theme/i18n/settings** — `ThemeManager`, `ThemePalette`, wallpaper/snowfall effects, `UiSettings`, `FeatureSettings`, `SettingsStorage` (JSON in shared preferences), `LanguageManager`, 100+ qualified resource dirs, Material layouts/drawables/animations.

### 3.2 Dependency evidence

**Direct from `META-INF/*.version`** (versioned library metadata inside the APK): AndroidX Activity 1.12.2 (+ KTX), Annotation experimental, AppCompat 1.7.1 (+ resources), Arch core-runtime, Browser 1.9.0, CardView 1.0.0, Compose Runtime annotation 1.9.0, ConstraintLayout 2.2.1, CoordinatorLayout 1.1.0, Core/Core-ktx 1.16.0, Core-splashscreen 1.2.0, CursorAdapter, CustomView, DataBinding, DataStore (+ preferences/core), DocumentFile, DrawerLayout, DynamicAnimation, Emoji2, ExifInterface, Fragment (+ KTX), Graphics-shapes, Interpolator, Legacy-support-core-utils, Lifecycle extensions/runtime/viewmodel/livedata/service/process, Loader, LocalBroadcastManager, NavigationEvent, Preference (+ KTX), Print, PrivacySandbox Ads services, ProfileInstaller, RecyclerView, Room (+ KTX/runtime), SavedState (+ KTX), SlidingPaneLayout, Sqlite, Startup, Tracing, Transition, VectorDrawable, VersionedParcelable, ViewPager/ViewPager2, Window, Material Components, Kotlinx Coroutines (core/android/play-services).

**Inferred from classes/resources/strings** (no complete version table for these): OkHttp + Gson (package/networking classes), net.raphimc.minecraftauth BedrockAuthManager (Microsoft/Xbox auth), XAL/MSAL browser login components, Firebase Messaging/Analytics, Google Play services games/billing, Discord Social SDK, Crashlytics/xCrash, Conscrypt/BouncyCastle crypto, CurseForge client/API, LeviMC package catalog and LeviLamina loader metadata.

The dependency footprint explains much of the APK size and why a faithful reimplementation must make deliberate privacy/security choices instead of cloning every SDK.

---

## 4. The launch pipeline — step-by-step evidence

This is the core behavior KS MPL's first increment targets. The table below combines direct REA class/method evidence with clearly marked inference at the native boundary.

| Step | What LeviLauncher does | Evidence |
|---|---|---|
| 1 | Launcher process starts in `LauncherApplication`; `SplashActivity` inflates `activity_splash` (gradient, leaf logo, loading bar, version), runs a background `"launcher-storage-warmup"` thread, refreshes preloader signature rules, waits for pre-draw, then fades to `MainActivity`. | `LauncherApplication.onCreate`, `SplashActivity.onCreate`, `navigateToMain`; layout/strings |
| 2 | `MainActivity.onCreate` sets up nav, managers, `MainViewModel`, `MinecraftLauncher`, `ApkImportManager`, mod/content/version managers. `setupNavBar` wires only `nav_tab_launch` click listener. | `MainActivity.onCreate`, `setupNavBar`, `initializeLauncher` |
| 3 | Launch intent creation: `createMinecraftLaunchIntent` reads incoming `MINECRAFT_URI` extra and intent data; `minecraft://` becomes `ACTION_VIEW` with that data; URI extras `MINECRAFT_URI` / `MINECRAFT_URI_ACTION` are propagated. | standalone `createMinecraftLaunchIntent` method record; `handleMinecraftUriLaunch` |
| 4 | `performActualLaunch` disables the button, creates a `LaunchTrace`, verifies a selected `GameVersion`; if null shows `dialog_title_no_version` / `dialog_message_no_version`. It calls `createMinecraftLaunchIntent`, attaches trace extras, calls `minecraftLauncher.launch(intent, selectedVersion, callback)`, and maps exceptions to `dialog_title_launch_failed` / `dialog_message_launch_failed`. | `MainActivity.performActualLaunch` |
| 5 | `MinecraftLauncher.launch` rejects null version, parses version code and rejects versions older than **1.21.80**, rejects `gameVersion.needsRepair`, then posts to launch `MinecraftLoadingActivity`; callback/error path handles failure. | `MinecraftLauncher.launch` (two overload records) |
| 6 | `MinecraftLauncher.launchMinecraftActivity` copies the intent, adds `DISABLE_SPLASH_SCREEN` on pre-API-31, fills storage extras via `fillIntentWithStoragePaths` (`MC_PATH`, `IS_INSTALLED`, `VERSION_ISOLATION`, profile/files/external files/data/cache paths), and targets `MinecraftLoadingActivity` with `EXTRA_GAME_VERSION`, `MODS_ENABLED`, `MINECRAFT_VERSION`, `MINECRAFT_VERSION_DIR`, `LAUNCH_VERTICALLY`, `EXTRA_MOD_MENU_ENABLED`, `VERSION_ISOLATION`; removes `LAUNCH_WITH_URI`; calls `LauncherBackgroundController.suspendForMinecraft()`; starts with a fade. | `MinecraftLauncher.launchMinecraftActivity`, `fillIntentWithStoragePaths`, string names in constants |
| 7 | `MinecraftLoadingActivity.onCreate` makes the UI fullscreen, binds logo/progress/status/detail/log/return views, clears `MinecraftLaunchSession`, logs `"Preparing launch"` / `"Preparing game files"`, waits for first draw and runs preparation on an executor; `transitionToGame(intent)` guards duplicate entry, starts the game activity with a fade, and finishes. | `MinecraftLoadingActivity.onCreate`, `startPreparing`, `transitionToGame` |
| 8 | `MinecraftRuntimePreparer.prepare` resolves the `GameVersion` (parcelable/extras), logs directory/version, optionally prepares launcher-managed Microsoft auth (`MsftAuthManager.prepareAccountForLaunch`, with offline cached/offline signed-out notices), creates `GamePackageManager`, calls `prepareMinecraftIntent` (sets `MC_SRC`, split sources, profile/version dir, `LAUNCH_VERTICALLY`, `VERSION_ISOLATION`), checks the package workspace, sets `ModManager.setCurrentVersion`, orders package mods, links native libs (`"minecraftpe"` resolution, `libminecraftpe.so`), and returns the prepared runtime. | `MinecraftRuntimePreparer.prepare`, `resolveGameVersion`, `prepareMinecraftIntent`, `loadMinecraftLibraries`, `loadNativeMods`; `nativeSetupRuntime` **body unavailable** |
| 9 | `GamePackageManager` presents Minecraft as an overridable `ApplicationInfo` (`sourceDir`/`publicSourceDir` from installed package or custom `base.apk.levi`, `nativeLibraryDir`, `dataDir`, split APK list); extracts/caches libraries from native dir/APKs with `.extraction_manifest` (`extractor=3`), validates `NativeImageGuard`, resolves library paths, detects device ABI, detects game package, exposes resources/security provider hooks. | `GamePackageManager` class fields/methods, `extractLibraries`, `resolveLibraryPath`, `getDeviceAbi`; `MinecraftVersion`/`GameVersion` |
| 10 | `VersionManager.loadAllVersions` clears lists, scans installed `com.mojang.minecraftpe` via `PackageManager.getPackageInfo`, loads metadata/profile dirs, builds installed `GameVersion`s, infers ABI from native lib dir, tracks isolation/vertical flags; scans launcher storage directories containing `base.apk.levi` as custom versions using metadata under profile dirs. | `VersionManager.loadAllVersions`, `getGameVersion`; `GameVersion` fields |
| 11 | `MinecraftActivity.onCreate` extends `com.mojang.minecraftpe.MainActivity`; consumes prepared runtime from `MinecraftLaunchSession` (or prepares it), sets `gameManager`, configures Firebase, enables loaded mods (`ModManager.enableLoadedMods`), advertises foreground-service flag, calls `super.onCreate`, starts `MinecraftForegroundService`, honors `LAUNCH_VERTICALLY` to request portrait, starts preloader input/inbuilt-mod services, and handles launch failures by returning to launcher. | `MinecraftActivity.onCreate`, `onResume`, `startInbuiltModServices`; `MinecraftForegroundService.onStartCommand` |
| 12 | `MinecraftActivity` overrides input/control dispatch (generic motion, touch, key events; Pojav control sends), add/remove mod services, mod menu request, normal-exit cleanup and process restart, and storage path methods (`getFilesDir`, `getDataDir`, etc.). | `MinecraftActivity` method bodies/fields |
| 13 | `MinecraftForegroundService.onStartCommand` checks `FeatureSettings.isForegroundServiceEnabled()`, acquires background locks, builds its notification, and calls `startForeground(19779, ..., FOREGROUND_SERVICE_TYPE_SPECIAL_USE)` on API 34+. | `MinecraftForegroundService.onStartCommand`; manifest subtype property |

**What this means for KS MPL.** LeviLauncher does not simply fire a package launch intent: it owns an elaborate runtime host that substitutes APK/version directories, extracts native libraries, injects mods, and subclasses the Mojang activity. Reproducing *that* layer would require redistributing or modifying Mojang/native components and is outside both this increment and clean-room legality. KS MPL therefore adopts the **architectural idea** — load the installed runtime in-process — but implements it as a clean-room host that never copies, subclasses-at-compile-time, or redistributes Mojang code: at launch it `DexClassLoader`-loads the *installed* `com.mojang.minecraftpe` APK, creates the game's own `Application`/`MainActivity` through the public `Instrumentation` API against a game-scoped `Context`, and drives their lifecycle inside the KS MPL window (§6.4). Native libraries come from the installed package's native-library directory (with an app-private extraction fallback); no Mojang binary is bundled. LeviLauncher's version-isolation, mod injection, preloader, and auth layers remain explicit non-goals.

**Launch trace limitation.** `MinecraftRuntimePreparer.nativeSetupRuntime` has no available JADX body (`not_available`); the exact JNI symbol linking, security-provider patching, and preloader handoff remain inferred from neighboring Java code and native library names. Signature verification and runtime integrity checks inside Minecraft/LeviLauncher were not evaluated.

---

## 5. Feature inventory (evidence-backed)

### 5.1 Home and launch

- `activity_main.xml` root is custom `HomeDashboardLayout` with Material cards: header (`Minecraft` / `Bedrock Edition`, selected instance/version, `launch_button`, launch options menu), mods card, content-management card (worlds/resource packs/skin packs counts), misc card (LeviMC and CurseForge rows), and a tip footer.
- Strings expose launch options/menu, quick launch, vertical launch, version isolation, EULA, error/no-version strings, launch settings.
- Launch button triggers the pipeline in §4; optional shortcut/URI intents (`handleInstanceShortcutLaunch`, `handleMinecraftUriLaunch`).

### 5.2 Instances and versions

- Multiple installed/custom versions via `VersionManager`/`GameVersion`; directories with `base.apk.levi`; profile metadata; version isolation and vertical-launch flags; ABI inference; repair detection (`needsRepair`), native-library repair strings, rename/delete/repair, shortcut creation (`InstanceShortcutManager`), backup/import/export (`.levibackup`, `.levipack`).
- `MinecraftVersion` and version metadata stores in DataStore/shared preferences.

### 5.3 Worlds, packs, servers, screenshots

- `ContentManager` LiveData and activity/layout family for worlds/resource/behavior/skin packs/screenshots/servers.
- World editing: metadata reader, NBT/LevelDB operations, options editor, flat-world generator, structure extractor, world render utilities; `ResourcePackManager`, `ScreenshotManager`, `ServerManager`.
- Content import/support through `IntentHandler` extension filters (`.mcworld`, `.mcpack`, `.mcaddon`, `.mctemplate`).

### 5.4 Mods and inbuilt mod services

- `ModManager` manages enabled maps, config load/save, reload, enable/disable, native loading, package refusal, mod ordering, manifests, allocation of mod directories, and a file observer.
- `ModNativeLoader` plus `libinbuiltmods.so`/preloader host inbuilt mods. Strings and classes reference AutoSprint, FPS unlocker/display, CPS display, Gyro, Hotbar Slot, More Buttons, Pojav Controls, Snaplook, Virtual Cursor, Zoom, Hide HUD, Quick Drop, Chick Pet, camera/perspective; `ModsFullscreenActivity`, `ModDetailActivity`, `ModConfigActivity`.
- Pojav-style control profiles: JSON-ish profiles, joystick/buttons/background/blur/opacity/orientation/pass-through properties, import/export strings.

### 5.5 Package manager / LeviMC / LeviLamina

- `PackageService` singleton with workspace engine and task logs (download, extract, place, resolve, scripts, etc.); install/update/downgrade/uninstall/recover/cache clean; rollback on task cancel; `InstallPlanner`, `InstalledPackages`.
- Package catalog browsing and resource sharing (`PackagesActivity`, `PackageActivity`, strings `pkg_*`); mirrors/GitHub proxy settings; optional shell-script hooks toggle; LeviMC catalog refresh/cache.
- LeviLamina compatibility via `lip.toml` / `tooth.json` metadata, platform/variant resolution (`android-arm64`, client variant), modpack export/import that sets up a new instance with specific game + LeviLamina versions.
- `CurseForgeActivity`/`CurseForge` support (`CurseForge` API likely inferred).

### 5.6 Accounts, Play download, billing, licensing

- **Microsoft:** `MsftAuthManager` fields (`DEFAULT_CLIENT_ID`, `DEFAULT_SCOPE`, `GAME_VERSION`, retry constants) and methods `buildAuthorizeUrl`, `loginWithCode`, `refreshMsaToken`, `refreshXalCredentials`, `refreshToken`, `saveAccount`, `createHttpClient`, `describeError`; uses `net.raphimc.minecraftauth.bedrock.BedrockAuthManager`; `MsftLoginActivity`, `AccountsActivity`, `XalExporter`, strings about embedded/device-code sign-in and offline launch notices. Launcher-managed login can be disabled via `FeatureSettings.launcherManagedMcLoginEnabled`.
- **Google Play download:** `GameDownloadActivity` (68 fields, 123 methods per class inspection) with `PlayClient` (`ensureSession`, `mintAuthToken`, `checkin`, `uploadDeviceConfig`, `purchase`, `setTestingProgram`, `signIn`, `signOut`, `signedInEmail`, `isSignedIn`, `execute`, `describeError`), `PlayAccountStore`, `PlayDevice`, `PlayStoreValidator`, `GoogleLoginActivity`, `versions.arm64-v8a.json.min` asset; strings require Google Play sign-in, version codes, beta channel, ARM64 1.21.80+.
- Billing/licensing permissions and activities plus Firebase/ads SDKs are present.

**Compliance note.** KS MPL will not clone credential harvesting, token extraction, device spoofing, license checks, or game APK download/re-distribution. Any future account/download feature would use documented official OAuth/Play flows only where permitted, with user consent and no hidden collection.

### 5.7 News, updates, crash diagnostics, telemetry

- `NewsActivity`, `NewsNotificationHelper`, FCM service, `launcher/news.json`, `launcher/changelog.json` ("LeviLauncher v1.7.8", rollback/fix notes for content import issues).
- `GithubReleaseUpdater` targets repository `LiteLDev/LeviLauncher-Android`; update check runs in `MainActivity.onCreate` unless instance shortcut.
- `CrashReporter` + `CrashActivity` in `:crash` process; settings toggle `crashUploadEnabled`; logcat overlay feature; xCrash/Crashlytics native libs.
- `FeatureSettings` fields/keys include `crashUploadEnabled`, `discordRichPresenceEnabled`, `foregroundServiceEnabled`, `launcherManagedMcLoginEnabled`, `logcatOverlayEnabled`, `lowerTouchLatencyEnabled`, `pkgMirrorMode`, `pkgRunScripts`, `versionIsolationEnabled`.
- `DiscordPresence`/`libdiscord_partner_sdk.so`; `queries` for Discord RPC.

### 5.8 UI, personalization, localization, intents

- Fullscreen landscape theme across activities; `ThemeManager` / `ThemePalette` / `UiSettings` / `SettingsStorage` (Gson JSON in shared prefs) for themes, colors, wallpaper (image/GIF/folder rotation), blur/brightness/opacity, snow/sunrise/sunset effect strings.
- 2,177 English strings and extensive locale/resource qualifiers; EULA strings state the launcher is unofficial, users must own a licensed Minecraft copy, no piracy/cheating, mods at own risk, and no Mojang/Microsoft affiliation.
- `IntentHandler` archive/URI import and `QuickLaunchActivity` handling of Minecraft URI actions (commands, connect server, Realm invite, Marketplace/Minecoins/profile/store, etc.), plus custom URI.

---

## 6. Reimplementation strategy and step-by-step plan

### 6.1 Design principles

1. **Preserve KS identity and original implementation.** No LeviLauncher code/assets/fonts/icons/strings copied; use original KS palette, typography (platform sans-serif), code-drawn artwork, and wording.
2. **Real behavior over imitation.** The current screen only claims what it does: detect the actual game package and launch it. Status messages reflect actual `PackageManager` resolution.
3. **Minimum privilege.** No permissions, no network stack, no third-party runtime libraries, no analytics, no ads, no background services in this increment.
4. **Honesty at every failure edge.** Not installed → explanatory dialog + optional Play Store listing; installed but not launchable → unavailable status and failure dialog; `SecurityException`/`ActivityNotFoundException` → caught and shown, never crash.
5. **Game-style landscape ergonomics.** `sensorLandscape`, immersive fullscreen, display-cutout/safe-area padding via platform `WindowInsets`, accessible touch target and content descriptions.
6. **Verifiable increments.** Pure launch-decision logic is unit-tested; build/tests/lint and emulator scenarios are recorded in `docs/verification.md`.

### 6.2 Phase 0 — Repository scaffold (done)

- Added Gradle wrapper (9.9.4), AGP 9.5.3, root project `KS-MPL`, `:app` module.
- `applicationId`/namespace `com.ks.andriod.mcpe.launcher`; `compileSdk 36`, `buildTools 36.0.0`, `minSdk 26`, `targetSdk 35`, version `1.0.0` (code 1); Java 17 source/target; JUnit 4.13.2 test-only dependency.
- Confirmed the repository originally had no Android source; recorded that rather than faking an existing architecture.

### 6.3 Phase 1 — KS MPL home screen (done)

- Manifest: `android:isGame="true"`, `appCategory="game"`, `MainActivity` exported with `MAIN`/`LAUNCHER`, `screenOrientation="sensorLandscape"`, `configChanges` for orientation/size/density/font, `launchMode="singleTask"`, `<queries><package android:name="com.mojang.minecraftpe"/>` for Android 11+ visibility, no permissions.
- Brand: app name `KS MPL`; tagline; `KS` gradient badge; code-drawn voxel/isometric `BackdropView` in KS dark emerald/cyan palette; adaptive launcher icon + monochrome layer with original voxel-cube mark.
- Layout: top-left brand, top-right real status pill (`MINECRAFT READY` / `NOT INSTALLED` / `UNAVAILABLE`), center-left hero copy, bottom-left **DEVELOPED BY / KS Warrior dev** + version, bottom-right **LAUNCH MINECRAFT** button with play vector, ripple/gradient background, 62dp height and 252dp minimum width.
- Window: transparent system bars, edge-to-edge, cutout short-edges mode, immersive fullscreen using `WindowInsetsController` on API 30+ and legacy flags below; safe padding derived from system bars + cutout (`WindowInsets` on API 30+, legacy/cutout fallback on API 26–29). Note: `window.getDecorView()` is forced before `getInsetsController()` on API 30+ to avoid an Android 15 `PhoneWindow` NPE found during emulator verification.

### 6.4 Phase 2 — In-process runtime host (done)

KS MPL loads the installed Minecraft runtime **inside its own process** instead of dispatching an external launch intent.

- **Decision logic** — `LaunchStrategy.decide(minecraftInstalled, mainActivityDeclared, baseApkReadable)` returns `HOST_IN_PROCESS`, `NOT_INSTALLED`, `MAIN_ACTIVITY_MISSING`, or `RUNTIME_UNREADABLE` (unit-tested, §6.5). `MainActivity.resolveRuntimeAction()` reads the real `PackageManager` state via `MinecraftRuntimeHost.getApplicationInfo`/`getActivityInfo` (API 33+ flag variants in a nested `Api33Impl`) and checks that the base APK path is readable.
- **Runtime preparation** (`MinecraftRuntimeHost.prepareRuntime`, off the main thread):
  1. Resolves the installed `com.mojang.minecraftpe` `ApplicationInfo`/`ActivityInfo` and validates the APK path.
  2. Collects base + split APK paths (`RuntimePaths.collectApkPaths`/`joinDexPaths`).
  3. Resolves the native-library search path: the installed `nativeLibraryDir` when it contains `.so` files, otherwise an **app-private extraction** of `lib/<abi>/*.so` from the installed APKs into `codeCacheDir` (fingerprint-cached, ABI-validated, path-traversal-safe).
  4. Builds a `DexClassLoader` over the installed APKs and resolves the game's `MainActivity` and `Application` classes.
  5. Obtains the game's own `Resources` via `PackageManager.getResourcesForApplication(appInfo)`.
- **Process-wide cache** — the `DexClassLoader`, game `Resources`, game-scoped `Context`, and game `Application` are cached for the lifetime of the KS MPL process, keyed by the installed APK identity (source + native dir + per-APK length/mtime). Relaunches reuse them, which avoids the `UnsatisfiedLinkError` that Android raises when a second `DexClassLoader` re-opens an already-loaded native library. The game `Application` is created and `onCreate()`-ed exactly once per process.
- **Hosting** (`MinecraftRuntimeHost.attachRuntime`, main thread):
  1. Creates the game `Application` with `Instrumentation.newApplication(...)` against a `HostedGameContext` (package identity/resources/assets/class loader are the game's; system services and app-private storage remain KS MPL's).
  2. Instantiates the game `MainActivity` with the public 10-arg `Instrumentation.newActivity(...)`, passing the KS MPL decor **window token**, then applies the game's `ActivityInfo` theme.
  3. Drives `callActivityOnCreate/Start/Resume` and attaches the game's decor view inside a KS MPL `FrameLayout` (`game_container`).
- **Lifecycle forwarding** — KS MPL's `onStart/onResume/onPause/onStop/onWindowFocusChanged/onConfigurationChanged` are forwarded to the hosted activity; Back is forwarded via `onBackPressed()` with a finish-watcher that releases the runtime and restores the home UI when the game finishes.
- **Honest failure handling** — not installed → dialog + optional Play Store; unreadable APK / missing `MainActivity` / any hosting exception → themed `AlertDialog` with the root-cause detail; no crashes, no fake splash.
- **Public-API-only** — every platform method used is public SDK (`Instrumentation.newActivity`, `callActivityOn*`, `Instrumentation.newApplication`, `PackageManager.getResourcesForApplication`), confirmed present in `android.jar` and not hidden-API-blocked (§docs/verification.md). No Mojang code is bundled, copied, or subclassed at compile time; the APK is read from the user's installed package at runtime.

### 6.5 Phase 3 — Verification (done; details in `docs/verification.md`)

- Clean Gradle build: debug + unsigned release, **10/10 JUnit tests**, Lint **0 errors / 9 warnings** (all accepted/documented).
- `aapt2` checked package, version, min/target SDK, label, `isGame`, landscape flag, exported launcher activity, package query, and **0 declared permissions**.
- Android 15 emulator, against a local test stub package `com.mojang.minecraftpe` (custom `Application`, theme, game resources, native `.so`, exported `.MainActivity`) built outside the repo:
  - **In-process launch verified**: the stub's `GameApplication.onCreate`, `MainActivity.onCreate/onStart/onResume`, and `System.loadLibrary` all ran inside the **KS MPL process** (single PID) with the top activity remaining `com.ks.andriod.mcpe.launcher/.MainActivity`; the game UI rendered inside the KS MPL window.
  - **Input passthrough**: tapping the hosted game's button fired its click handler.
  - **Back + teardown**: Back forwarded `onPause/onStop/onDestroy` and restored the KS home.
  - **Relaunch**: reused the cached class loader/`Application` with **zero `UnsatisfiedLinkError`**.
  - **Not-installed**: correct status + dialog + Play Store action.
- Real Minecraft Bedrock was not available on the emulator; documentation states this limitation and does not claim the Mojang runtime itself was tested — only the hosting mechanism.

### 6.6 Phase 4 — Future increments (planned, not yet implemented)

| Order | Feature | Concrete implementation approach for KS MPL | Acceptance / test |
|---|---|---|---|
| 4.1 | **Settings + instance selector** | Add a second screen/dialog reachable from a small settings affordance (keep launch button primary). Persist selected app version/launch flags in `SharedPreferences`; optionally launch via `getLaunchIntentForPackage` only. | Rotation/shortcut/state restore; unit tests for validation; UI test on emulator |
| 4.2 | **Minecraft URI / quick launch** | Add exported `IntentHandler` with explicit allowlisted `minecraft://` actions and extras mapping to `ACTION_VIEW` on Minecraft; validate URIs strictly; handle content/file extension filters only after size/type checks. | Intent filter tests via `adb am start -a VIEW -d minecraft://...`; reject malformed/foreign inputs |
| 4.3 | **Content management** | Read-only world list via SAF/`DocumentsContract` or app-accessible storage; parse `levelname.txt`/`level.dat` metadata cleanly; backup/import `.mcworld` with user-chosen SAF documents. No broad storage permissions. | Unit tests for metadata parser; SAF instrumentation tests |
| 4.4 | **Resource pack / behavior pack manager** | Scan user-selected directories; parse `manifest.json` UUID/version; enable/disable by moving within user-approved trees; export error reports. | Manifest parser tests; round-trip import on emulator |
| 4.5 | **Independent mod/package format** | Only after legal/security review: define KS's own package manifest and safe install/rollback engine (no LeviLamina binary distribution, no shell hooks by default). Keep code signing, path traversal protection, atomic staging. | Security tests (zip-slip, symlinks, oversized entries), rollback tests |
| 4.6 | **Accounts / game download (optional)** | Only official documented Microsoft OAuth/Play flows if app policy permits; store tokens in Android Keystore; no device spoofing, token extraction, or license bypass. Otherwise link users to official stores. | Mock OAuth tests; no secrets in logs; Play policy review |
| 4.7 | **Localization & theme polish** | Add `values-*` translations for KS strings, optional KS palette themes/wallpapers under app-private storage, respecting reduced-motion and contrast. | Pseudo-localization/layout screenshots; accessibility checks |
| 4.8 | **Diagnostics / updates** | Optional local-only log export and user-triggered update check from KS repo; no automatic telemetry. Crash handler contract must not capture personal data. | Unit tests for redaction; opt-in flow test |
| 4.9 | **Real-Minecraft runtime hardening** | Validate the in-process host against the actual Bedrock binary: multi-ABI/`extractNativeLibs=false` native loading, split-APK resources, Play licensing/signature checks, `GameActivity`/AndroidX lifecycle expectations, and game-internal `startActivity` calls. Add documented launch extras only where the game defines them; never bypass licensing. If Mojang changes package visibility or blocks in-process loading, adapt with documented APIs and an honest fallback. | Regression on API 26/30/33/35 emulators and a real device with the licensed game installed |

**Explicit non-goals for now:** cloning LeviLauncher's proprietary runtime injection, modified `MinecraftActivity`, native preloader/inbuilt mods, Google Play account token minting, license checks, ads, or bundled Minecraft downloads.

---

## 7. Evidence index (local working artifacts, intentionally outside git)

The target APK and extracted third-party content are **not committed** to this repository. Evidence was retained under `/tmp/opencode/levilauncher/` during verification:

| Path | Content |
|---|---|
| `LeviLauncher-v1.7.8-release.apk` | Original legally obtained target, 35 MiB, SHA-256 above |
| `apktool_res/AndroidManifest.xml` | Decoded manifest with queries, permissions, components, filters |
| `apktool_res/res/values/strings.xml` | 2,177 English string entries; other `res/` layouts/drawables/anims/values |
| `apktool_res/assets/` | `launcher/changelog.json`, `launcher/news.json`, `play/versions.arm64-v8a.json.min`, `preloader/preloader_signature_rules_source.json`, `worldtools/...`, licenses |
| `apktool_res/lib/arm64-v8a/` | 17 native libraries |
| `apktool_res/unknown/META-INF/*.version` | AndroidX/Material/Kotlin dependency version records |
| `rea/artifact.json` | REA artifact graph inspection (`ai_ea44056a...`, rooted at APK hash) |
| `rea/package.json` | Normalized package/manifest/components/permissions (`class_count=8137`, `resource_count=1767`) |
| `rea/resources.json` | Resource analysis (Apktool provider, 3.0.3), paginated string table |
| `rea/classes_all.txt`, `rea/levi_classes.txt` | 8,137 total classes; 782 `org.levimc.launcher.*` classes |
| `rea/classes/*.json` | 35 class inspections (fields, signatures, inner classes) |
| `rea/methods/*.json`, `rea/method_MainActivity_createMinecraftLaunchIntent.json` | Decompiled method evidence for launch, loading, runtime prep, package manager, mods, accounts, play client, services |
| `docs/evidence/*.png` | KS MPL emulator screenshots (home, dialog, ready state, launched test stub) |

### 7.1 Directly verified vs. inferred quick map

- **Direct:** package/version/SDK identity, manifest flags/components/permissions/queries, resource/string counts, launch pipeline Java flow through `MinecraftRuntimePreparer`, `GamePackageManager` methods, `VersionManager` installed/custom scan, `MinecraftActivity` extension of Mojang activity, `MinecraftForegroundService` start, feature settings keys, class/method inventories for content/mod/package/account/download/news/theme.
- **Inferred from references/resources:** exact third-party library versions without `.version` metadata (OkHttp/Gson/Firebase/Play Games/XAL/minecraftauth/Discord/LeviLamina tools), CurseForge API usage, meaning of native libraries beyond names/call sites, native runtime linking/preloader behavior, full UI navigation behavior not exercised dynamically.
- **Unknown / not performed:** signature identity verification, instruction-level native analysis, decryption of encrypted assets if any, live network/auth/licensing behavior, performance profiling, dynamic behavior of LeviLauncher on a real device with Minecraft installed.

---

## 8. Bottom line

LeviLauncher v1.7.8 is a large (8,137-class, 35 MiB, ARM64-only) full-featured launcher and runtime host, not merely a shortcut app. Its most important architectural trait is that it subclasses and prepares Minecraft's runtime with version-isolated APK directories, native library extraction, mod loading, auth managers, Google Play download flows, and a foreground service. Those areas carry substantial legal, platform-policy, and security constraints.

KS MPL's delivered increment is deliberately smaller and fully real: an original KS-branded landscape fullscreen home with the exact requested package/app name/owner credit and a bottom-right **Launch Minecraft** button that **loads the installed `com.mojang.minecraftpe` runtime inside KS MPL's own process** — `DexClassLoader`-loading the installed APK, creating the game's `Application`/`MainActivity` through the public `Instrumentation` API, and rendering them in the KS MPL window — rather than firing an external launch intent. It honestly reports missing/unreadable states, caches the runtime per process to avoid native-library double-loading, requests no permissions, bundles no Mojang code, and is covered by unit-tested decision logic plus Android 15 emulator verification of the hosting mechanism. The phased plan above provides a concrete path to expand functionality without copying proprietary code or weakening user security. Real-Minecraft runtime behavior remains unverified until tested against the actual game binary.
