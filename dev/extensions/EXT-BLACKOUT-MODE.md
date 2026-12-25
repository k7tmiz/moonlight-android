# EXT-BLACKOUT-MODE

- Change type: extension development
- Status: experimental
- Added: 2026-12-25
- Purpose: blackout streaming mode where the streamed video is hidden behind a pure-black background while the existing custom virtual key/joystick layouts stay visible on top of it and keep sending keyboard, mouse and joystick input to the host PC, whose display stays lit and shows the game.
- Added files:
  - `app/src/main/java/com/limelight/extensions/blackout/BlackoutModeController.java`
  - `app/src/main/java/com/limelight/extensions/blackout/BlackoutGestureStateMachine.java`
  - `app/src/main/java/com/limelight/extensions/blackout/BlackoutLayerPlacement.java`
  - `app/src/test/java/com/limelight/extensions/blackout/BlackoutGestureStateMachineTest.java`
  - `app/src/test/java/com/limelight/extensions/blackout/BlackoutLayerPlacementTest.java`
  - `app/src/main/res/drawable/ic_axi_blackout.xml`
- Modified files:
  - `app/src/main/java/com/limelight/Game.java`
  - `app/src/main/java/com/limelight/ui/gamemenu/GameMenuFragment.java`
  - `app/src/main/java/com/limelight/binding/input/virtual_controller/keyboard/KeyBoardController.java`
  - `app/src/main/java/com/limelight/binding/input/virtual_controller/keyboard/KeyBoardLayoutController.java`
  - `app/src/main/res/layout/dialog_game_menu.xml`
  - `.github/workflows/android-build.yml` (unit test step)
- Entry point: in-stream game menu → 「黑屏模式」.
- Visual behavior: the black layer is a dedicated `SurfaceView` with `setZOrderMediaOverlay(true)` inserted into the
  activity content view directly before the lowest custom control layer (virtual key/joystick elements and the
  full-keyboard view). Its surface layer sits above the video SurfaceView surfaces (system direct / GLES FSR /
  Vulkan) but still behind the window; the surface is filled solid black through `SurfaceHolder.lockCanvas()` on
  `surfaceCreated`/`surfaceChanged`. Because the window layer keeps its normal transparent punch-hole, the video
  keeps decoding/compositing normally behind the black surface instead of freezing on its last frame (the previous
  plain opaque View made the window opaque over the video and could freeze it). The control layers are drawn after
  the black SurfaceView so they stay visible and interactive on top. The three-finger peek makes the black
  `SurfaceView` invisible for 3 seconds (exposing the still-running video) and shows it again afterwards (its
  surface is repainted black on creation). Non-control overlays are hidden explicitly while blackout is active:
  performance overlay, connection notification, floating ball, virtual mouse (input suppressed) and video zoom
  (input suppressed → GONE). Window brightness is left untouched so the key layout stays readable.
- Input behavior: empty black space keeps the normal streaming touch / mouse-mode behavior, so dragging there moves
  the mouse (camera look) as configured (touchpad mode, direct/absolute mouse, native multi-touch, etc.). Custom
  virtual keys and joysticks still take priority. Before the black layer is mounted, the virtual gamepad/keyboard
  controllers are switched back from any edit mode (move/resize/disable panels) to `Active`, so their toolbars cannot
  stay above the black layer and keys send input instead of dragging. Three-finger peek/exit hijacking still only
  engages on empty black space; the game menu cannot be opened and in-app “AXIX” macro shortcuts that would toggle
  hidden UI are swallowed while blackout is active. Leaving the stream state (connection failure/termination)
  automatically exits blackout so failure UI becomes visible again.
- Hidden gestures (only engaged when the gesture starts on empty black space and no pointer lands on a
  custom control view or the full-keyboard view, so stick + multi-button play never triggers or cancels them):
  - Three-finger tap (≤ 500 ms): video peek for 3 seconds. The black layer is hidden so the live video can be
    checked while the key layout stays visible; a second three-finger tap extends the peek.
  - Three-finger long press (1.2 s): exit blackout mode.
  - Back / Escape: exit blackout mode.
  - When the third finger lands on empty space, all events of that gesture are swallowed and in-flight touches
    on the controls underneath are cancelled, so the peek/exit gesture cannot leave keys or sticks stuck down.
- Hit feedback: follows the existing 「按键震动」 toggle (`PreferenceConfiguration.enableKeyboardVibrate`,
  default off). When it is on, a blind tap landing on a `keyBoardVirtualControllerElement` (button, pad or
  joystick) or inside the visible full-keyboard view vibrates briefly (15 ms) and the per-event 10 ms vibrations
  inside `KeyBoardController` are skipped while blackout is active, so each hit gives exactly one vibration;
  when the toggle is off nothing vibrates.
- Lifecycle behavior: leaving the stream state (connection failure/termination) automatically exits blackout on the
  UI thread so failure/reconnect UI becomes visible again. While blackout is active, `onStop` does not call
  `hide()` on the three on-screen controllers: a stopped window hides them anyway, and `hide()` resets controller
  state that nothing restores on return (which would leave a black screen with no keys after visiting the
  background). Entering picture-in-picture while blacked out exits blackout first (the PiP branch hides/reset
  the controllers and is a video-watching mode). Normal (non-blackout) background handling is unchanged.
- Pure logic and tests: the touch-gesture decision logic is isolated in `BlackoutGestureStateMachine` and the
  black-layer insertion index in `BlackoutLayerPlacement`; both are Android-free and covered by JUnit tests
  (`BlackoutGestureStateMachineTest`, `BlackoutLayerPlacementTest`). The workflow runs
  `:app:testNonRootDebugUnitTest` before packaging.
- Upstream isolation: the controller owns the black layer, peek video layer, gesture glue and hit
  feedback. `Game` only forwards touch dispatch and control hit-testing/layer detection, hides/restores
  non-control overlays, suppresses stream/virtual mouse/zoom input and exposes the toggle state;
  `GameMenuFragment` only adds the menu button handler; `KeyBoardController` only swallows in-app macro
  shortcuts and per-event 10 ms vibrations while blackout is active; `KeyBoardLayoutController` only exposes
  its `keyboardView` for control hit-testing and layer detection.
