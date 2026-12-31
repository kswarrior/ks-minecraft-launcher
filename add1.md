# add1.md — Account dropdown & Minecraft auto-login

## Request
- Add an account dropdown button next to the settings button at the top left of Home.
- The dropdown lists all saved accounts.
- The dropdown header has `+ Add` at the top right to add more accounts.
- Each account row shows an account logo and the username.
- The selected account should be used to auto-login Minecraft after launch.

## Current findings
- KS MCL already has LeviLauncher's XAL login takeover hooks in:
  - `android/minecraft-compat/src/main/java/com/microsoft/xal/androidjava/Storage.java`
  - `android/minecraft-compat/src/main/java/com/microsoft/xal/crypto/Ecdsa.java`
- Those hooks only activate when `feature_settings` / `settings_json` has `launcherManagedMcLoginEnabled: true`.
- Upstream LeviLauncher-Android has the full implementation in:
  - `core/auth/MsftAccountStore.java`
  - `core/auth/MsftAuthManager.java`
  - `core/auth/storage/XalExporter.java`
  - `ui/activities/MsftLoginActivity.java`
- Upstream auth depends on `com.github.RaphiMC:MinecraftAuth` (JitPack), `net.lenni0451.commons:httpclient`, `net.lenni0451.commons:gson`, and `com.google.code.gson:gson`.
- Existing Slint UI has Home with settings SVG button at top left; no accounts UI yet.
- Existing launch flow is Rust `on_launch_requested` -> `KsHost.startGame(...)` -> `GameHostActivity` -> Minecraft `MainActivity`.

## Plan
1. Add account storage/auth classes to the Android app and required dependencies.
2. Export the selected account's XAL credentials before launch and enable launcher-managed login.
3. Add account list/select/add/login bridge methods to `KsHost`.
4. Add Slint account dropdown UI, `+ Add` login trigger, and account logos.
5. Add an Android login activity for adding Microsoft accounts.
6. Verify build (`cargo check` + Android Java/Gradle compile) and report changes.
