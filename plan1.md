# Plan 1 — Power Plugins, Texture Inspection & Extension API

## Goal
Make KS MCL plugins powerful enough to inspect Minecraft textures/assets, register new functions and Mode Menu buttons at runtime, and run flexible automation without rebuilding the launcher. The design takes inspiration from LeviLauncher's Android extension model while staying safe inside KS MCL's own plugin runtime.

## Research Notes (LeviLauncher & Preloader)
- LeviLauncher Android loads native mods compiled for `arm64-v8a` (`.so` / `.levipack` / `.mcmod`) through `preloader-android`.
- Native mods use public headers such as `<pl/Mod.hpp>`, `<pl/ModMenu.hpp>`, `<pl/memory/Hook.hpp>`, `<pl/memory/Patch.hpp>`, `<pl/memory/Signature.hpp>`, `<pl/Input.hpp>`, and `<pl/Config.hpp>`.
- Lifecycle is `load()` -> `enable()` -> `disable()` -> `unload()`, registered with `PL_REGISTER_MOD`.
- Mods expose metadata like `id`, `name`, `author`, `version`, `getModDir()`, `getDataDir()`, `getConfigDir()`, and `getResourceDir()`.
- Mod Menu supports runtime modules, config entries, floating HUD buttons, and overlay draw commands; buttons can be Click/Hold/Toggle and icons can be PNG/WebP/SVG.
- LeviLauncher's package flow supports `.levipack`/`.mcmod`/zip packages and `manifest.json`.
- References:
  - https://levilaunchroid.levimc.org/guide/developer
  - https://levilaunchroid.levimc.org/api/mod
  - https://levilaunchroid.levimc.org/api/mod-menu
  - https://github.com/LiteLDev/preloader-android

KS MCL cannot drop arbitrary native `.so` code directly into the host without a full preloader/hook layer, so this plan implements the equivalent high-value capabilities in the existing JSON + JavaScript plugin runtime first, and documents native preloader support as a future step.

---

## Part 1 — Research, Architecture & Documentation
**Status:** COMPLETE

Tasks:
- Record LeviLauncher/preloader findings in `plan1.md`.
- Define extension concepts for KS MCL: global scripts, handlers, dynamic features/functions, texture inspection, assets, actions.
- Keep existing plugin JSON format and UI backwards compatible.

Completion notes:
- COMPLETE: Researched LeviLauncher Android native mod/preloader lifecycle, Mod Menu/Button/Overlay APIs, package formats, and documented the architecture/next steps in `plan1.md`.
- COMPLETE: Defined KS MCL extension concepts (global scripts, feature handlers, dynamic functions, texture inspection, JSON actions) while preserving the existing plugin JSON format.

---

## Part 2 — Runtime Functions & Dynamic Mode Menu Features
**Status:** COMPLETE

Tasks:
- Execute plugin global scripts when the Mode Menu overlay is attached.
- Add `handler` / JS function callbacks for features.
- Add `ks.addFeature(json)` / `ks.removeFeature(id)` / `ks.listFeatures()` so plugins can add buttons and switches at runtime.
- Add custom action handler support (`{ "type": "handler", "name": "fn", ... }`).
- Support feature lifecycle events: `load`, `click`, `on`, `off`, `eval`.
- Ensure dynamic features appear in the correct sidebar, scroll correctly, and keep state/labels updated.
- Keep built-in buttons and static plugin features working.

Completion notes:
- COMPLETE: Plugin global scripts now preload when Mode Menu overlay attaches (`preloadPluginScripts`), enabling `window.onFeature` and runtime feature/function registration.
- COMPLETE: Added feature `handler`/`function`/`callback` bindings and custom action handler support (`handler`, `function`, `callback` actions).
- COMPLETE: Added `ks.addFeature(json)` / `ks.addFunction(json)` / `ks.removeFeature(id)` / `ks.listFeatures()` bridge APIs with dynamic Mode Menu sidebar insertion and removal.
- COMPLETE: Added `add_feature`/`add_function` JSON actions for non-JS plugins.
- COMPLETE: Preserved sidebar scrolling, toggle state/labels, built-in buttons, and static plugin features. Java release compile succeeded.

---

## Part 3 — Texture & Resource Pack Inspection Engine
**Status:** COMPLETE

Tasks:
- Scan Minecraft version content roots for resource packs, behavior packs, skin packs, worlds, and game files.
- List packs with manifest status, texture counts, sizes, and metadata.
- Inspect individual textures: path, format, dimensions, bit depth/color type, alpha, file size, SHA-256, PNG chunk/CRC validity, decode validity.
- Produce pack reports: total/valid/invalid textures, invalid file reasons, resolution summary, manifest issues.
- Support filters by pack name, folder/id, UUID, and optional texture path/glob.
- Expose inspection APIs to JavaScript through `ks`:
  - `ks.listPacks(kind)`
  - `ks.listTextures(pack, filter)`
  - `ks.checkTexture(pack, path)`
  - `ks.textureReport(pack)`
  - `ks.listGameFiles(glob)`
- Expose JSON actions so non-script plugins can run texture checks:
  - `check_texture`, `list_textures`, `texture_report`, `list_packs`, `list_game_files`.
- Return structured JSON and optionally show concise toast results.

Completion notes:
- COMPLETE: Added content root scanning for resource packs, development resource packs, behavior packs, skin packs, worlds, and game files under both `game_files` and external storage roots.
- COMPLETE: Added pack metadata inspection (manifest presence/validity, UUID, version, icon, texture count) via `readPackManifestInfo` and `listPacksJson`.
- COMPLETE: Added texture inspection (`inspectTextureFile`, `inspectPngBytes`) with PNG signature/chunk/CRC validation, dimensions, bit depth, color type, alpha/tRNS detection, chunk count, format detection (PNG/JPEG/WEBP/BMP/TGA), file size, SHA-256, and error reasons.
- COMPLETE: Added pack texture reports with totals, valid/invalid counts, invalid details, format and resolution summaries, and truncation limits.
- COMPLETE: Exposed JS bridge APIs: `ks.listPacks(kind)`, `ks.listResourcePacks()`, `ks.listBehaviorPacks()`, `ks.listTextures(pack, filter)`, `ks.checkTexture(pack, path)`, `ks.textureCheck`, `ks.textureReport(pack)`, `ks.scanTextures`, `ks.listGameFiles(filter)`, `ks.getGamePaths()`.
- COMPLETE: Added JSON actions: `check_texture`/`inspect_texture`, `texture_report`/`scan_textures`, `list_textures`, `list_packs`, `list_game_files` with background scanning and Toast summaries.
- COMPLETE: Java release compile succeeded after adding `List` and `CRC32` imports.

---

## Part 4 — Plugin Packages, Validation & Import Upgrade
**Status:** PARTIAL — KS JSON plugins inside ZIP packages work; real LeviLauncher native `.levipack` / `.mcmod` mods (`.so` + `preload-native`) are detected and rejected with a clear message because there is no preloader/native mod loader yet.

Tasks:
- Keep direct `.json` plugin imports.
- Add `.zip` / `.levipack` / `.mcmod` package import support by extracting `plugin.json` (fallback `manifest.json` / JSON entry) from the package.
- Improve Rust plugin validation for scripts, handlers, actions, texture fields, and size limits.
- Preserve all custom fields/actions/scripts through import, enable/disable, and reload.
- Return clear import errors for invalid or unsupported packages.

Completion notes:
- COMPLETE: Direct `.json` plugins remain supported.
- COMPLETE: Added `.zip` / `.levipack` / `.mcmod` container extraction in `KsHost.extractPluginJsonFromPackage`: selects `plugin.json`, then `manifest.json`, then fallback JSON, caps package at 64 MB and extracted JSON at 256 KB, and rejects empty archives.
- COMPLETE: Added detection for LeviLauncher `type: "preload-native"` manifests (or `.so` entry without `features`); these are rejected with a clear message instead of being mis-parsed. Real `.levipack` native mods are not executable until a preloader-compatible native `.so` loader is implemented.
- NOTE: Only KS MCL JSON plugins packaged inside `.zip`/`.levipack`/`.mcmod` containers are supported today. A true LeviLauncher `.levipack` contains `manifest.json` (`preload-native`), a native `lib*.so`, and `config/`; loading it requires the native preloader layer listed under Next Steps.
- COMPLETE: Updated plugin picker message to mention JSON, `.zip`, `.levipack`, and `.mcmod` files.
- COMPLETE: Improved Rust plugin validation for scripts/handlers/action code and added test coverage for handler preservation and oversized script rejection.
- COMPLETE: Existing full raw JSON preservation through install/toggle/load remains intact.

---

## Part 5 — Build, Verification & Release APK
**Status:** COMPLETE

Tasks:
- Compile Rust and Java changes.
- Rebuild release APK with Gradle using JDK 21.
- Copy APK to `release/KS-MCL-1.0.0-release.apk`.
- Verify APK Signature Scheme v2.
- Verify new classes/strings/APIs are embedded in the APK.
- Update `plan1.md` with results and remaining next steps.

Completion notes:
- COMPLETE: Rust Android build succeeded inside Gradle ; Java release compile succeeded.
- COMPLETE: Rebuilt release APK and copied to `release/KS-MCL-1.0.0-release.apk`.
- COMPLETE: APK Signature Scheme v2 verification passed (`Verified using v2 scheme: true`).
- COMPLETE: Verified dex contains `PluginJsBridge`, dynamic feature APIs (`addFeature`, `addFunction`, `removeFeature`, `listFeatures`), texture APIs (`listPacks`, `listTextures`, `checkTexture`, `textureReport`, `listGameFiles`), plugin engine actions, and package extraction helper.
- NOTE: Runtime testing against an Android device with Minecraft `libminecraftpe.so` is still required to validate in-game Fullbright, Mode Menu UI, WebView scripts, and pack paths on real storage.

---

## Next Steps (After Plan 1)
- Add a native preloader-compatible `.so` loader and `pl::` style lifecycle (requires deeper hook/symbol infrastructure).
- Add memory signature scanner / patch manager shared with plugins.
- Add HUD draw commands / floating buttons / keybinds inspired by LeviLauncher's Mod Menu.
- Add plugin package resources/icons and versioned dependency declarations.
- Add launcher-side plugin validator/test runner and sample plugin gallery.
