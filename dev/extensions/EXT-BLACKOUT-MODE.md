# EXT-BLACKOUT-MODE

- Change type: extension development
- Status: experimental
- Added: 2026-12-25
- Purpose: blackout streaming mode where the streamed video is hidden behind a pure-black background while the existing custom virtual key/joystick layouts stay visible on top of it and keep sending keyboard, mouse and joystick input to the host PC, whose display stays lit and shows the game.
- Added files:
  - `app/src/main/java/com/limelight/extensions/blackout/BlackoutModeController.java`
  - `app/src/main/res/drawable/ic_axi_blackout.xml`
- Modified files:
  - `app/src/main/java/com/limelight/Game.java`
  - `app/src/main/java/com/limelight/ui/gamemenu/GameMenuFragment.java`
  - `app/src/main/java/com/limelight/binding/input/virtual_controller/keyboard/KeyBoardController.java`
  - `app/src/main/res/layout/dialog_game_menu.xml`
- Entry point: in-stream game menu → 「黑屏模式」.
- Visual behavior: an opaque black, non-clickable view is inserted as the bottom-most child of the activity
  content view. It covers the SurfaceView video surfaces (which render behind the window) and every
  non-control layer, while the custom virtual key/joystick element views (later siblings) remain visible and
  interactive on top of the black frame. Non-control overlays are hidden explicitly while blackout is active:
  performance overlay, connection notification, floating ball, virtual mouse (input suppressed) and video zoom
  (input suppressed → GONE). Window brightness is left untouched so the key layout stays readable.
- Input behavior: finger touches on the stream/background surfaces are ignored so taps on empty black space do
  not become touchpad clicks; custom virtual keys and joysticks remain interactive. The game menu cannot be
  opened and in-app “AXIX” macro shortcuts that would toggle hidden UI are swallowed while blackout is active.
  Leaving the stream state (connection failure/termination) automatically exits blackout so failure UI becomes
  visible again.
- Hidden gestures:
  - Three-finger tap (≤ 500 ms): video peek for 3 seconds. The black layer is hidden so the live video can be
    checked while the key layout stays visible; a second three-finger tap extends the peek.
  - Three-finger long press (1.2 s): exit blackout mode.
  - Back / Escape: exit blackout mode.
  - When the third finger lands, all events of that gesture are swallowed and in-flight touches on the controls
    underneath are cancelled, so the peek/exit gesture cannot leave keys or sticks stuck down.
- Hit feedback: when a blind tap lands on a `keyBoardVirtualControllerElement` (button, pad or joystick), the
  device vibrates briefly so the user can confirm the press hit the intended control.
- Upstream isolation: the controller owns the black layer, peek video layer, gesture state machine and hit
  feedback. `Game` only forwards touch dispatch, hides/restores non-control overlays, suppresses stream/virtual
  mouse/zoom input and exposes the toggle state; `GameMenuFragment` only adds the menu button handler;
  `KeyBoardController` only swallows in-app macro shortcuts during blackout.
