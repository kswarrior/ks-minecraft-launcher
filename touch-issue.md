# Touch / in-game mouse issue — working notes and handoff

## User goal

Fix in-game touch controls in KS MCL (Android Minecraft Bedrock host):

- Custom overlay joystick moves the player (W/A/S/D).
- A second finger dragged on the game screen rotates the camera / looks around.
- Taps/clicks must send real left/right mouse click actions (not every touch becoming an attack).
- Dragging must rotate the camera, NOT be interpreted only as attack/mouse-button-down.
- Inventory and menus must keep working, including click and drag in inventory.
- Native Bedrock touch controls/joystick must stay hidden/inactive.
- Keyboard/mouse input mode must remain active.
- Custom overlay controls and Mode Menu must keep working.
- Mode Menu direction/UI work already done:
  - No Android system `AlertDialog`/dropdowns for Mode Menu.
  - Mode Menu pages/dialogs/top bar share Dark/Transparent/Theme-shade styling + blur.
  - Inputs: transparent background, bottom border only, radius 0.

Original report:

> “Inventory and other works but in game not i able to use everything, but move able to move screen by the way you understand which I say not able to move in game we use two fingers one for joystick that is working another in screen to looks around, that not working at all I see when I try to looks and click drag than not move just player attack meaning mouse action so now i want in game when I click mouse action not happening just such as richt left click not ok and drage is working”.

Interpretation followed in this work:

- Finger 1 on custom joystick = movement.
- Finger 2 dragging empty game area = camera look / relative mouse movement.
- Short tap on empty game area = real mouse click (left/primary; custom buttons provide right/middle/etc.).
- Long press/hold = primary mouse down until release (optional hold-to-attack behaviour, like reference).
- Dragging before hold threshold = look only, no primary button down.
- Inventory/menu drag = absolute mouse button drag so item moving continues working.

## Current implementation status (after touch fix)

Implemented in `GameHostActivity.java`:

- Added dedicated `syntheticTouchHandler` + `syntheticTouchHoldRunnable` (separate from `controlClickHandler`).
- Added `GAMEPLAY_TOUCH_HOLD_MS = 350L`.
- Added hold state fields: `syntheticTouchHoldArmed`, `syntheticTouchHoldTriggered`.
- `nativeCursorLocked` is now `volatile`.
- Added `isHudScreenActive()` using `MC_GetActiveScreen()` (safe try/catch; recognizes `hud`, `hud_screen`, `hudscreen*` names) and `isGameplayInputMode() = isGameplayPointerLocked() || isHudScreenActive()`.
  - NOTE: exact native screen string is still unverified on device; if it is not HUD-like, pointer lock remains the primary signal.
- `sendSyntheticMouseButtonDown(...)` default and `sendControlMouseScroll(...)` now use `isGameplayInputMode()`.
- `beginGameMouseTouch()`:
  - gameplay: does NOT press primary on down; schedules 350 ms hold runnable.
  - non-gameplay/inventory: still presses absolute primary immediately to preserve item drag.
- `triggerSyntheticTouchHold()`: if still down, not moved, and gameplay, sends relative primary down and marks `syntheticTouchPrimaryDown`.
- Drag beyond slop in gameplay cancels hold and sends relative look moves with NO primary button before hold threshold.
- Hold firing then dragging sends relative look move with primary held (like real mouse hold+look).
- `finishGameMouseTouch(...)`:
  - gameplay quick tap (no move, no hold, not cancelled): emits full relative primary down+up click.
  - gameplay hold: release sends primary up.
  - drag without hold: no click.
  - non-gameplay: absolute up/release.
- Multi-pointer up now iterates all pointers to select remaining pointer, finishes old gesture, then begins new gesture on remaining pointer instead of hard-coded index 0/1.
- `ACTION_CANCEL` finishes without click and releases held buttons.

Build/verification done after edit:

- `JAVA_HOME=/usr/lib/jvm/temurin-17-jdk-amd64 ./gradlew :app:compileReleaseJavaWithJavac -x cargoBuild` -> BUILD SUCCESSFUL.
- `JAVA_HOME=/usr/lib/jvm/temurin-17-jdk-amd64 ./gradlew :app:assembleRelease -x cargoBuild` -> BUILD SUCCESSFUL.
- Important build note: default `JAVA_HOME` in this environment is Temurin 25, and Gradle 8.13 fails with cryptic `25.0.5.1`; use Temurin 17 (`JAVA_HOME=/usr/lib/jvm/temurin-17-jdk-amd64`) for Gradle.
- Rust `cargoBuild` fails in this environment because target toolchain/`core` for `aarch64-linux-android` is unavailable; `-x cargoBuild` works. If `target/aarch64-linux-android/release/libks_mcl.so` is missing, extract existing `lib/arm64-v8a/libks_mcl.so` from previous `release/KS-MCL-1.0.0-release.apk` into that path before assembling, otherwise APK will be missing `libks_mcl.so`. This was done and confirmed in final APK.
- Release APK rebuilt and copied to `release/KS-MCL-1.0.0-release.apk`.
- New release SHA-256: `8a520403d6734a26aeac215ed8ef8f02229884a07e400988edc4ccc1e094351c`.
- Still requires on-device testing with real Minecraft APK; no device/runtime available here.

## Follow-up multi-touch fix (joystick-first look finger)

Reported after touch fix: if joystick is touched first and then a second finger tries to look, look fails; if look finger starts first and then joystick is used, both work.

Root cause (confirmed from AOSP `ViewGroup.dispatchTouchEvent`):

- `gameTouchCatcher` was a sibling behind `controlOverlayLayer` inside the overlay root.
- `controlOverlayLayer` is full-screen and contains the custom joystick/buttons.
- When finger 1 touched the joystick, the root touch target for the whole `controlOverlayLayer` branch became active.
- When finger 2 touched empty screen, Android saw the root already had a touch target for child `controlOverlayLayer` (`getTouchTarget(child) != null`) and assigned the new pointer to that same child branch without trying the sibling `gameTouchCatcher`.
- Inside `controlOverlayLayer`, pointer 2 had no child hit (joystick elsewhere), so Android assigned it to the least-recently-added existing target — the joystick — and `gameTouchCatcher` never received it.
- When look touched first, `gameTouchCatcher` got pointer 1; then joystick was a separate child target and both worked.

Fix applied:

- Removed `gameTouchCatcher` as a root sibling.
- Added `createGameTouchCatcher()` helper.
- `renderControlOverlay()` now clears `controlOverlayLayer`, re-adds a full-screen `gameTouchCatcher` as the FIRST child of `controlOverlayLayer`, then adds custom controls on top.
- Now Android splits pointers between joystick/buttons and `gameTouchCatcher` inside the same `ViewGroup`, in either touch order.
- `controlOverlayLayer` also has `OnTouchListener -> handleGameMouseTouch` as a fallback.
- Verified compile: `:app:compileReleaseJavaWithJavac -x cargoBuild` passed.
- Rebuilt `release/KS-MCL-1.0.0-release.apk`; current SHA-256:
  `e12b1e505ebbace30654414c8d4ef042aa8ce596db178066c8016d93fd35ce98`
- Need on-device test specifically both orders: (1) joystick first then second-finger look, (2) look first then joystick.

## Environment / repo facts

- Repo root: `/home/runner/work/ks-minecraft-launcher/ks-minecraft-launcher`
- Branch/HEAD when notes written: `514afa9 Auto sync changes`
- Working tree was clean at start of this session.
- Main game host file:
  - `android/app/src/main/java/com/ks/android/minecrft/launcher/GameHostActivity.java`
- Minecraft Java compat shim:
  - `android/minecraft-compat/src/main/java/com/mojang/minecraftpe/MainActivity.java`
  - `android/minecraft-compat/src/main/java/com/mojang/minecraftpe/HardwareInformation.java`
- Launcher UI: `ui/app.slint`
- Release APK: `release/KS-MCL-1.0.0-release.apk`
- Release SHA-256 last observed before this notes file: `2e88240c676e025f4cccfe0900b0653cbe136ec97ecf9dafbf5697702e4389c4`
- Build commands that previously worked:
  - `cd android && ./gradlew :app:compileReleaseJavaWithJavac`
  - `cd android && ./gradlew :app:assembleRelease -x cargoBuild`
- Native host cargo check fails in this environment because system fontconfig is missing; Android Gradle release build worked.
- No Android device/emulator and no licensed/imported Minecraft base APK + `libminecraftpe.so` available here, so interactive in-game verification is impossible locally.

## What already exists in `GameHostActivity`

### Native touch blocking / conversion

- `GameHostActivity` extends `com.mojang.minecraftpe.MainActivity`, which extends AndroidX `GameActivity`.
- `GameActivity` has an `InputEnabledSurfaceView`; its touch, generic-motion and captured-pointer listeners all forward into `processMotionEvent(MotionEvent)`, which calls native `onTouchEventNative(...)`.
- `GameHostActivity.processMotionEvent()` (near line ~5316) drops raw touch/stylus events:
  - `isTouchInputEvent(event)` returns true for touchscreen/stylus/finger events.
  - Synthetic mouse events have `TOOL_TYPE_MOUSE` / `SOURCE_MOUSE` / `SOURCE_MOUSE_RELATIVE` and pass through.
- Overlay root is attached directly to `decorView`, full MATCH_PARENT, clickable, with `OnTouchListener -> handleGameMouseTouch(event)`.
- A dedicated full-screen `gameTouchCatcher` child (below menu scrim and `controlOverlayLayer`) also has `OnTouchListener -> handleGameMouseTouch(event)`.
  - Intended to split multi-touch: joystick/custom buttons consume their own touches, catch view handles the look finger.
- `controlOverlayLayer` is a full-screen FrameLayout added after `gameTouchCatcher`; custom controls are children of it. Non-button clicks fall through to `gameTouchCatcher`.

### Synthetic mouse helpers (around lines ~5050–5300)

- `isGameplayPointerLocked()`:
  - true if `nativeCursorLocked` OR decor view `hasPointerCapture()`.
- `nativeCursorLocked` is maintained by `GameHostActivity` overrides:
  - `lockCursor()` sets `nativeCursorLocked = true`, calls `super.lockCursor()`.
  - `unlockCursor()` sets `nativeCursorLocked = false`, calls `super.unlockCursor()`.
- `MainActivity.lockCursor()` does:
  - `rootView = findViewById(android.R.id.content).getRootView()` (= DecorView)
  - `mCursorLocked = true`
  - `rootView.requestPointerCapture()`
- `MainActivity.unlockCursor()` releases pointer capture.
- `MainActivity.onWindowFocusChanged()` re-locks if `mCursorLocked`.
- `forceKeyboardMouseInputMode()` (near line ~5287):
  - If running and not pointer locked, dispatches synthetic hover moves near screen center + 1 px offset.
  - Called on startup delayed (600 ms, 2000 ms), onResume, onWindowFocusChanged, Mode Menu close.
  - Current version skips if `isGameplayPointerLocked()`.
- Synthetic mouse event builders:
  - `obtainMouseEventAt(...)`
  - `dispatchSyntheticMouseEvent(...)`
  - `dispatchSyntheticMouseHover(...)`
  - `sendSyntheticMouseButtonDown(button, x, y)` chooses relative flag via `isGameplayPointerLocked()`
  - `sendSyntheticMouseButtonDown(button, x, y, relative)`
    - emits hover first if absolute, then `ACTION_DOWN` + `ACTION_BUTTON_PRESS`
  - `sendSyntheticMouseButtonMove(x, y, dx, dy)`
  - `sendSyntheticRelativeMouseMove(dx, dy)`
    - emits `ACTION_MOVE` with `SOURCE_MOUSE_RELATIVE`; for relative source `obtainMouseEventAt` sets x=dx, y=dy and AXIS_RELATIVE_X/Y=dx/dy
  - `sendSyntheticMouseButtonUp(button, x, y)`
    - emits `ACTION_BUTTON_RELEASE`, then `ACTION_UP` when no buttons remain
  - Tracks button counts in `syntheticMouseButtonCounts` and `syntheticMouseButtonsDown`.
- Reference: AOSP `CursorInputMapper.cpp` confirms captured pointer (`SOURCE_MOUSE_RELATIVE`) events put delta into AXIS_X/AXIS_Y and AXIS_RELATIVE_X/Y, with downTime 0 until button down. Current synthetic relative event matches this shape.

### Current touch gesture code (lines ~5336–5490)

Fields near line ~247:

```java
private int syntheticTouchPointerId = -1;
private float syntheticTouchDownX;
private float syntheticTouchDownY;
private float syntheticTouchLastX;
private float syntheticTouchLastY;
private float syntheticTouchAccumX;
private float syntheticTouchAccumY;
private float syntheticTouchLookRemainderX;
private float syntheticTouchLookRemainderY;
private boolean syntheticTouchMoved;
private boolean syntheticTouchGameplay;
private boolean syntheticTouchPrimaryDown;
private boolean nativeCursorLocked;
```

Current methods:

- `releaseSyntheticTouchMouse()`: sends primary up if `syntheticTouchPrimaryDown`, resets pointer id + all gesture state.
- `queueSyntheticLookMove(dx, dy)`: accumulates fractional deltas, truncates to int and calls `sendSyntheticRelativeMouseMove`.
- `beginGameMouseTouch(MotionEvent event, int index)`:
  - `syntheticTouchGameplay = isGameplayPointerLocked()`
  - If NOT gameplay/pointer-locked: immediately sets `syntheticTouchPrimaryDown = true` and sends absolute primary down at touch position.
  - If gameplay/pointer-locked: does NOT press any button on down.
- `handleGameMouseTouch(MotionEvent event)`:
  - Ignores/consumes while `controlEditorActive || modeMenuOpen` (also releases synthetic touch).
  - `ACTION_DOWN` / `ACTION_POINTER_DOWN`: begins gesture if no pointer tracked.
  - `ACTION_MOVE`:
    - gameplay: accumulates until touch slop; once exceeded, marks moved and sends relative look deltas (no button), then continues relative look moves.
    - non-gameplay: sends absolute mouse button move with primary held.
  - `ACTION_UP` / `ACTION_POINTER_UP`:
    - if tracked pointer lifted and other pointers exist, switches tracked pointer id to another pointer (index 0/1 heuristic).
    - gameplay: if never moved, emits quick relative primary down+up (tap click); then release.
    - non-gameplay: releases absolute primary.
  - `ACTION_CANCEL`: releases.
- Current use of `isGameplayPointerLocked()` is the critical split:
  - If it reports false while actually in-game, `beginGameMouseTouch()` immediately presses primary, so every drag attacks instead of looking. This exactly matches the user report.
  - Possibilities: Bedrock may not call Java `lockCursor()` in all gameplay modes/versions, or pointer capture may not be active/hasPointerCapture false even though in game.
- Current gameplay tap emits primary click only on ACTION_UP; drag before slop cancellation currently does relative look with no button. But there is no hold timer and no explicit tap-vs-drag state machine beyond slop.

### Custom controls / joystick

- Default controls are persisted as presets (`ControlPreset`, `ControlItem`).
- Joystick type `"joystick"`:
  - `createControlTouchListener` calls `handleJoystickTouch` -> `updateJoystickDirection`.
  - Maps joystick vector to held W/A/S/D keys via `setControlKeyHeld`.
  - `setControlKeyHeld` -> `sendControlKey` -> dispatches full Android `KeyEvent` through `dispatchKeyEvent`, which reaches Minecraft's `nativeKeyHandler`/GameActivity path.
  - Joystick consumes its own touch; split-motion should let a second finger go to `gameTouchCatcher`.
- Custom mouse buttons:
  - `CONTROL_MOUSE_LEFT=-1`, `RIGHT=-2`, `MIDDLE=-3`, `BACK=-4`, `FORWARD=-5`, plus scroll up/down.
  - `sendControlMouseInput` -> `sendSyntheticMouseButtonDown/Up` using `syntheticMouseX/Y` and `isGameplayPointerLocked()` for relative choice.
  - `sendControlMouseScroll` similarly chooses relative vs absolute.
- Control button actions: hold/click/double/single modes; `controlClickHandler` used for pulses.
  - NOTE: if adding a gesture hold timer, do NOT share `controlClickHandler` because `releaseAllControlKeys()` calls `removeCallbacksAndMessages(null)`. Use a separate Handler/runnable.

### Lifecycle safety

- `releaseSyntheticTouchMouse()` called:
  - `setModeMenuOpen(true)` / control editor open
  - `onPause()`
  - mode menu/control setup paths
- `onResume` and `onWindowFocusChanged` delay `forceKeyboardMouseInputMode`.
- `MainActivity.hasHardwareKeyboard()` returns `true`; `wasKeyboardPrimaryAtLaunch()` returns `true`; this was intentionally done so Bedrock hides native touch controls and uses keyboard/mouse mode.
- `MainActivity` also has:
  - `MC_GetActiveScreen()` returning `nativeGetActiveScreen()` unless test infra disabled.
  - No known confirmed format of `nativeGetActiveScreen()`; possible values like `hud_screen` are unverified in this environment. Use cautiously if adding a gameplay-screen fallback.

## Reference implementation inspected (LeviLauncher)

Located under `/tmp/levi` (may or may not persist across sessions; clone if needed):

- `pojav_controls/src/main/java/org/levimc/pojavcontrols/PointerGesture.java`
  - GAME mode:
    - touch down starts 350 ms hold timer, no immediate primary press.
    - moving beyond touch slop cancels hold and sends look deltas; moving after hold still sends look deltas.
    - hold timer fires primary button down until release.
    - release without move/press within 350 ms sends quick click (`SECONDARY` in game in Levi; MENU/PRIMARY etc. elsewhere).
- `PojavControlOverlay.java`: full-screen runtime surface + pointer gesture; virtual cursor modes.
- Levi uses native Bedrock injection via `libinbuiltmods.so` (`nativeSendLookDelta`, `nativeSendMouseButton`, `nativeSendPointer`) rather than synthetic MotionEvents for gameplay, but its gesture-state-machine is the intended UX reference.
- Preloader game state hooks (`isHudScreenOpen`, `isPauseMenuOpen`, `isShowingMenu`) use Bedrock signatures; not directly available in this repo currently.

## Planned implementation (next steps)

1. Replace the current `handleGameMouseTouch` / `beginGameMouseTouch` logic with a clean gesture state machine, using a dedicated Handler:
   - Constants: hold delay ~350 ms; touch slop from `ViewConfiguration.getScaledTouchSlop()`.
   - New fields: hold runnable/handler, hold armed/triggered flags, down timestamp, etc.
   - Gameplay path (need reliable gameplay detection; see below):
     - ACTION_DOWN: record pointer, no mouse press; schedule hold runnable.
     - ACTION_MOVE beyond slop: cancel hold, mark moved, emit relative look deltas (no primary button unless hold already fired).
     - Hold fires while still down and not moved: send relative primary down; mark primary down.
     - ACTION_UP:
       - cancel hold.
       - if primary down from hold -> send primary up.
       - else if not moved -> emit quick relative primary click (`down` + `up`).
       - if moved and no hold -> no click, just finish look drag.
     - ACTION_CANCEL: cancel hold + release any held primary.
     - Multi-pointer: if tracked pointer lifts while others remain, release current gesture cleanly and begin tracking a remaining pointer (iterate pointers instead of hard-coded index 0/1).
   - Inventory/UI path (non-gameplay):
     - Keep immediate absolute primary down on ACTION_DOWN and absolute drag moves so inventory drag works.
     - Release on ACTION_UP/CANCEL.
2. Improve gameplay detection beyond `isGameplayPointerLocked()` if possible:
   - Primary signal remains `nativeCursorLocked || decor.hasPointerCapture()`.
   - Consider safe fallback using `MC_GetActiveScreen()` if returned string is a HUD name (e.g. contains `hud`); wrap in try/catch and do not break if empty/unknown/throws.
   - Use same gameplay detection for custom controls' relative mouse dispatch if appropriate.
3. Ensure synthetic relative look moves are accepted even when pointer capture isn't active:
   - Current relative event shape matches AOSP captured-pointer event: ACTION_MOVE, SOURCE_MOUSE_RELATIVE, AXIS_X/Y=dx/dy + AXIS_RELATIVE_X/Y=dx/dy, downTime 0 when no button.
   - Verify `isTouchInputEvent()` treats SOURCE_MOUSE_RELATIVE (131076) as non-touch (toolType MOUSE shortcut handles it; note SOURCE_MOUSE_RELATIVE does NOT contain SOURCE_MOUSE bits 8194).
4. Verify multi-touch:
   - Finger on joystick/custom control must not become the tracked look pointer.
   - Second finger on `gameTouchCatcher` starts its own touch stream (pointer id preserved) and must look while joystick keys continue held.
   - Ensure `ACTION_POINTER_UP`/`ACTION_UP` handling does not leave synthetic mouse buttons stuck.
5. Verify raw touch remains blocked in `processMotionEvent()` and native Bedrock controls stay hidden.
6. Build release:
   - `cd android && ./gradlew :app:compileReleaseJavaWithJavac`
   - `cd android && ./gradlew :app:assembleRelease -x cargoBuild`
   - Rebuild/copy release APK `release/KS-MCL-1.0.0-release.apk` if needed and record new SHA-256.
7. Report fix clearly, and explicitly note that on-device verification with Minecraft is still required because this environment cannot run Bedrock/native input.

## Important caveats / debugging notes

- No source changes were made before this notes file (working tree only contains this new markdown file).
- `touch-issue.md` should be read first in future sessions instead of re-exploring the whole giant `GameHostActivity.java`.
- `GameHostActivity.java` is very large (~8000+ lines). Use targeted `grep`/`sed` around the line ranges listed above.
- `handleGameMouseTouch` currently sits around lines 5383–5487; synthetic mouse helpers ~5050–5335; overlay attachment ~6550–6600; lifecycle overrides ~7500–7540.
- User is cost/context sensitive: avoid re-reading entire files; read `touch-issue.md` and targeted snippets.
