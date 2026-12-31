# add1.md — Account dropdown & Minecraft auto-login

> Living document: update this file as implementation, verification, and remaining work change.

## Request
- Add an account dropdown button next to the settings button at the top left of Home.
- The dropdown lists all saved accounts.
- The dropdown header has `+ Add` at the top right to add more accounts.
- Each account row shows an account logo and the username.
- The selected account must be used to auto-login Minecraft when launching.

## Current status
- **Implemented**:
  - Slint account dropdown UI on Home.
  - Account list, account selection, and `+ Add` flow.
  - Microsoft device-code login activity.
  - Android account storage / XBOXLIVE / XAL export integration adapted from upstream LeviLauncher.
  - Launcher-managed Minecraft login enabled automatically.
  - Selected account credentials prepared before `GameHostActivity` / Minecraft starts.
- **Verified**:
  - `cargo check --release --target aarch64-linux-android` passes.
  - `./gradlew :app:compileReleaseJavaWithJavac` passes.
  - `./gradlew :app:assembleRelease` passes.
  - Built APK: `android/app/build/outputs/apk/release/app-release.apk`.
- **Fixed (runtime crash report)**:
  - `Microsoft sign-in could not be opened. Attempt to invoke virtual method 'android.view.WindowInsetsController com.android.internal.policy.DecorView.getWindowInsetsController()' on a null object reference`
  - Cause: `AccountLoginActivity.onCreate` called `SystemUi.hideSystemBars(this)` before `setContentView()`. On API 30+ `PhoneWindow.getInsetsController()` dereferences `mDecor`, which is still null before the decor view exists, so the call threw and the fallback error screen was shown.
  - Fix (matches LeviLauncher `BaseActivity.hideSystemUI()`): obtain `View decorView = window.getDecorView()` first and call `decorView.getWindowInsetsController()` directly instead of `window.getInsetsController()`, which dereferences `PhoneWindow.mDecor`; null-check the controller and catch system UI failures. `AccountLoginActivity.onCreate` builds the UI before hiding system bars. `SlintAndroidJavaHelper.set_light_system_bars` uses the same decor-based null-safe lookup. Added `LoginTheme` in `values-v35/themes.xml` with `windowOptOutEdgeToEdgeEnforcement` for Android 15+.
  - Reference checked: cloned `https://github.com/LiteLDev/LeviLauncher-Android`; its `BaseActivity.hideSystemUI()` and `MsftLoginActivity` use the decor-view insets controller API with a null check.
- **Not yet verified at runtime**:
  - No ARM Android device / Minecraft APK available in this environment, so an end-to-end Microsoft sign-in and in-game auto-login still needs a manual device test.

## How the feature works
1. **Account dropdown**
   - Home top-left now has the settings button and an account button beside it.
   - The account button displays the active account's username, or `Account` when none is saved.
   - Tapping it only toggles the dropdown state locally in the UI callback (does not perform a JNI refresh while handling the tap).
   - It opens a black dropdown panel with:
     - header `Accounts`,
     - top-right `+ Add` button,
     - vertically scrollable saved-account rows,
     - each row: account silhouette logo + Minecraft username.
   - The active row has a theme-colored border and `#333333` fill.
   - Tapping a row selects that account and closes the dropdown.
   - Tapping outside closes the dropdown.

2. **Adding an account (`+ Add`)**
   - Calls Rust callback `add-account-requested` → `platform::host_open_account_login()`.
   - `KsHost.openAccountLogin` posts `startActivity` onto the Android main looper and catches launch errors instead of letting a JNI-thread activity launch crash the app.
   - `AccountLoginActivity` is now a plain `android.app.Activity` with its own `LoginTheme` (no AppCompat theme dependency), full `onCreate` fallback error screen, and deprecated `onBackPressed` handling to reduce launch crash risk.
   - Opens `AccountLoginActivity`, which displays Microsoft sign-in **inside the app frame** using an embedded WebView:
     - black app frame with top bar and back control,
     - Microsoft authorization page loaded in a bordered WebView,
     - OAuth redirect intercepted in-app, authorization code exchanged with `MsftAuthManager.loginWithCode`,
     - account saved/activated, Rust notified via event kind `5`, dropdown refreshed and reopened,
     - load/auth errors shown in-frame with a `Retry` control.
   - `AccountLoginActivity` uses the same black/white palette and `5px` corner radius.
   - If the login screen cannot be launched, event kind `6` reports the error to Rust so the launcher shows a message instead of crashing.

3. **Account selection**
   - Selecting a row calls Rust `account-selected(idx)` → `platform::host_select_account(id)`.
   - Android `KsHost.selectAccount` calls `MsftAccountStore.selectSavedAccount(...)`, which updates the active account in `xal/Xal.Accounts.json` and prepares cached XAL credentials for the selected account.
   - `MsftAuthManager.ensureLauncherManagedLoginEnabled(...)` writes `launcherManagedMcLoginEnabled: true` into SharedPreferences `feature_settings` key `settings_json`.

4. **Launch auto-login**
   - On `launch-requested`, Rust calls `platform::host_prepare_account()` before starting the game.
   - `KsHost.prepareAccountForLaunch` calls `MsftAuthManager.prepareAccountForLaunch(context)`.
   - For an active account:
     - refreshes MSA/Xbox/Minecraft/XAL tokens when online,
     - exports selected account credentials to `files/xal/<base64url-user-id>/`,
     - falls back to cached credentials if offline.
   - If no account is selected, launch continues normally (`NO_ACCOUNT` is not treated as an error).
   - If preparing a selected account fails, the launch is stopped and the error is shown on Home.

## Files added / changed
### Slint UI
- `ui/app.slint`
  - Added `AccountItem` struct.
  - Added properties: `accounts`, `accounts-open`, `active-account-name`.
  - Added callbacks: `accounts-requested`, `accounts-refresh-requested`, `account-selected`, `add-account-requested`.
  - Added Home account button beside settings button.
  - Added account dropdown overlay, backdrop close area, `+ Add` header button, and scrollable account rows.
- `ui/account_logo.png` — Minecraft account logo (same icon LeviLauncher uses for account rows) for the Home account button and dropdown rows.
- `ui/account.svg`, `ui/account_light.svg` — legacy account silhouette assets (no longer referenced by the UI).
- `ui/plus.svg` — plus icon for `+ Add`.
- Account logo layout: the Home account button and each dropdown row render `logo | username` (logo image, thin vertical separator, then account name).

### Rust bridge / state
- `Cargo.toml` — added `serde_json = "1"` (already in lockfile cache; used to parse account JSON).
- `src/lib.rs`
  - `refresh_accounts(&AppWindow)` reads JSON from Android, updates account list and active username.
  - Wired `on_accounts_requested`, `on_accounts_refresh_requested`, `on_account_selected`, `on_add_account_requested`.
  - Closes dropdown on selection and before launching/opening other screens.
  - Refreshes accounts when returning to the launcher (event kind `4`) and after adding an account (event kind `5`).
  - Calls `platform::host_prepare_account()` before launch.
- `src/platform.rs`
  - Added JNI wrappers:
    - `host_list_accounts_json()`
    - `host_select_account(account_id)`
    - `host_open_account_login()`
    - `host_prepare_account()`

### Android auth / bridge
- `android/app/src/main/java/org/levimc/launcher/core/auth/MsftAccountStore.java`
  - Adapted from upstream LeviLauncher: saves/loads `xal/Xal.Accounts.json`, active account, selection.
- `android/app/src/main/java/org/levimc/launcher/core/auth/MsftAuthManager.java`
  - Adapted from upstream LeviLauncher: Microsoft/Xbox/Bedrock auth, token refresh, launch preparation.
  - Removed dependency on upstream `BuildConfig.VERSION_NAME` and `R.string.*` resources by using literal error strings and `KS-MCL/1.0.0 Android` HTTP user agent.
  - Added `ensureLauncherManagedLoginEnabled(...)`.
- `android/app/src/main/java/org/levimc/launcher/core/auth/storage/XalExporter.java`
  - Adapted from upstream LeviLauncher: exports/imports Minecraft XAL credential files and crypto prefs.
- `android/app/src/main/java/com/ks/android/minecrft/launcher/AccountLoginActivity.java`
  - New device-code Microsoft login screen with `Open Microsoft Login`, `Copy Code`, `Cancel`, retry handling, and immersive fullscreen.
- `android/app/src/main/java/com/ks/android/minecrft/launcher/KsHost.java`
  - Added `listAccountsJson`, `selectAccount`, `openAccountLogin`, `prepareAccountForLaunch`.
- `android/app/src/main/AndroidManifest.xml`
  - Registered `AccountLoginActivity` (not exported, landscape, `AppTheme`).

### Build dependencies
- `android/settings.gradle.kts`
  - Added `https://jitpack.io` repository.
- `android/app/build.gradle.kts`
  - Added:
    - `com.google.code.gson:gson:2.15.0`
    - `net.lenni0451.commons:httpclient:1.9.2`
    - `net.lenni0451.commons:gson:1.9.2`
    - `com.github.RaphiMC:MinecraftAuth:main-SNAPSHOT`

## Existing integration points used
- The KS MCL Minecraft compatibility layer already had LeviLauncher's launcher-managed login takeover hooks:
  - `android/minecraft-compat/src/main/java/com/microsoft/xal/androidjava/Storage.java`
  - `android/minecraft-compat/src/main/java/com/microsoft/xal/crypto/Ecdsa.java`
- These hooks read SharedPreferences `feature_settings` → `settings_json` → `launcherManagedMcLoginEnabled`.
- That flag is now enabled automatically when an account is selected or added, and before launch preparation.
- XAL files are stored under app `files/xal/`, with active account credentials under `<files>/xal/<base64url(msUserId)>/`.
- Device crypto preferences use SharedPreferences `org.levimc.xal.crypto`.

## Build / verification steps
1. Rust check:
   ```bash
   cargo check --release --target aarch64-linux-android
   ```
   Result: passed.

2. Java compile (must use JDK 17 in this environment; system JDK 25 breaks Gradle/Kotlin parser with `IllegalArgumentException: 25.0.5.1`):
   ```bash
   cd android
   JAVA_HOME=/usr/lib/jvm/temurin-17-jdk-amd64 ./gradlew :app:compileReleaseJavaWithJavac
   ```
   Result: passed.

3. Full release APK build:
   ```bash
   cd android
   JAVA_HOME=/usr/lib/jvm/temurin-17-jdk-amd64 ./gradlew :app:assembleRelease
   ```
   Result: passed.
   APK output: `android/app/build/outputs/apk/release/app-release.apk`.
   Release folder copy: `release/KS-MCL-1.0.0-release.apk`.

## Remaining manual test checklist
- Install release APK on ARM64 Android device.
- Open Home → account button appears beside settings button.
- Tap account button → dropdown opens with `Accounts` and top-right `+ Add`.
- Tap `+ Add` → device code appears; open Microsoft login page; complete sign-in.
- Verify account appears in dropdown with logo + Minecraft username.
- Add a second account and switch between them; verify active styling and that selection persists after app restart.
- Launch Minecraft with selected account and confirm auto-login uses that account.
- Test offline launch with cached credentials.
- Test closing dropdown by tapping outside and opening Version/Settings pages.
