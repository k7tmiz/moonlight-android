# EXT-BLACKOUT-MODE

- Change type: extension development
- Status: experimental
- Added: 2026-12-25
- Purpose: blind-control streaming mode where the phone screen is pure black while the existing custom virtual key/joystick layouts keep sending keyboard, mouse and joystick input to the host PC, whose display stays lit and shows the game.
- Added files:
  - `app/src/main/java/com/limelight/extensions/blackout/BlackoutModeController.java`
  - `app/src/main/res/drawable/ic_axi_blackout.xml`
- Modified files:
  - `app/src/main/java/com/limelight/Game.java`
  - `app/src/main/java/com/limelight/ui/gamemenu/GameMenuFragment.java`
  - `app/src/main/res/layout/dialog_game_menu.xml`
- Entry point: in-stream game menu → 「黑屏模式」.
- Visual behavior: an opaque black, non-clickable view is mounted as the topmost child of the decor view,
  covering the streamed video, performance overlays, custom key layouts, virtual mouse and floating widgets.
  The window brightness is dimmed to its minimum while blacked out and restored afterwards.
- Input behavior: finger touches on the stream/background surfaces are ignored so blind taps do not become
  touchpad clicks; custom virtual keys and joysticks remain interactive because the overlay does not consume
  touches. Virtual mouse and video-zoom input are suppressed while blackout mode is active, and the game menu
  cannot be opened from hidden UI.
- Hidden gestures:
  - Three-finger tap (≤ 500 ms): peek for 3 seconds. The overlay is hidden and brightness restored so the live
    video and the key/joystick layout can be checked; a second three-finger tap extends the peek.
  - Three-finger long press (1.2 s): exit blackout mode.
  - Back / Escape: exit blackout mode.
  - When the third finger lands, all events of that gesture are swallowed and in-flight touches on the controls
    underneath are cancelled, so the peek/exit gesture cannot leave keys or sticks stuck down.
- Hit feedback: when a blind tap lands on a `keyBoardVirtualControllerElement` (button, pad or joystick), the
  device vibrates briefly so the user can confirm the press hit the intended control.
- Upstream isolation: the controller owns the overlay view, window brightness, gesture state machine and hit
  feedback. `Game` only forwards touch dispatch, exposes the toggle/suppression state and cancels in-flight
  touches; `GameMenuFragment` only adds the menu button handler.
