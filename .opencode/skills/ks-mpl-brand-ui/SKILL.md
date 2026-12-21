---
name: ks-mpl-brand-ui
description: KS MPL visual identity and layout rules (KS palette, code-drawn backdrop, landscape home screen, status pill, launch button, game container). Use when touching layouts, drawables, colors, or the home/runtime UI.
---

# KS MPL brand & UI

KS MPL is a landscape, game-style launcher with an original KS identity. Preserve it across changes.

## Palette (`res/values/colors.xml`, `ks_*` prefix)
- Background `ks_bg` `#06110E` (near-black green), icon background `ks_icon_background` `#071A15`.
- Text: primary `ks_text_primary` `#F2FBF7`, secondary `ks_text_secondary` `#A6BDB5`, tertiary `ks_text_tertiary` `#789188`.
- Accent `ks_accent` `#34D399` (emerald) for ready/positive states; `ks_amber` `#FBBF24` for warnings (not installed / loading / unavailable).
- Badge text `ks_badge_text` `#041711`, button text `ks_button_text` `#FFFFFF`.
- Dialog `ks_dialog_bg` `#10231E`, stroke `ks_dialog_stroke` `#2D4C43`.

## Home screen (`res/layout/activity_main.xml`)
Layered `FrameLayout` root, back-to-front:
1. `BackdropView` (`@+id/backdrop`) — original code-drawn voxel/isometric grid backdrop (`BackdropView.java`). No bitmap assets.
2. `content` (`@+id/content`, LinearLayout) — brand header (KS badge + `KS MPL` + tagline, status pill top-right), hero copy, footer (DEVELOPED BY / KS Warrior dev / version, bottom-right launch button).
3. `game_container` (`@+id/game_container`, FrameLayout, elevation 24dp, `visibility=gone`) — `MinecraftRuntimeHost` attaches the hosted game's decor view here.
4. `runtime_loading` (`@+id/runtime_loading`, FrameLayout, elevation 32dp, `visibility=gone`) — ProgressBar + "LOADING MINECRAFT IN-PROCESS" overlay shown while the runtime prepares.

`MainActivity` toggles these: `showHome()` (content visible), `showLoading()` (content + overlay), `showGame()` (game_container only).

## Status pill (`status_pill` / `status_dot` / `status_text`)
- Dot tinted via `statusDot.getBackground().mutate().setTint(...)`.
- Emerald for ready/running, amber for loading/not-installed/unavailable/unreadable.
- `accessibilityLiveRegion="polite"` on the status text.

## Launch button (`launch_button`)
- 62dp height, `minWidth` 252dp, bottom-right, `bg_launch_button` gradient + ripple, play vector `drawableStart`, elevation 8dp.
- Text `LAUNCH MINECRAFT`, `textAllCaps=false`, content description set.
- Disabled while loading/hosting.

## Rules
- Draw everything in code or vector XML; do not add bitmap/PNG assets or third-party fonts.
- Keep immersive fullscreen + cutout safe-area padding (see `MainActivity` `Api30Impl`/`Api28Impl`).
- Keep text/contrast accessible; don't reduce touch targets below ~48dp.
- All copy lives in `strings.xml`; don't hardcode user-facing strings in Java.