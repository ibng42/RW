# Feature Analysis & Roadmap

## Reference (Nebula Mouse Pro style)

Public information indicates:

- Keyboard + mouse → touch mapping for games
- No root required; activation via **Shizuku** or **wireless debugging / ADB**
- Overlay floating controls
- Per-game layouts / profiles
- Mouse sensitivity, look zones, virtual sticks
- Claims ordinary system-level touch injection after authorized ADB/Shizuku grant

**No APK was provided in this session**, so no DEX/string/native analysis was possible. Implementation is clean-room from the feature list in the project brief and public product descriptions of similar tools (Nebula, Alpha Mouse Pro, Panda Mouse Pro, GG Mouse Pro).

## Android limitations (important)

1. **Ordinary apps cannot inject touches into other apps.**  
   `Instrumentation`, accessibility services (restricted), and private APIs are blocked or policy-limited. Legitimate paths:
   - **Shizuku** (user starts a privileged shell service)
   - **Wireless debugging / ADB** (user pairs device; app uses shell permissions)
   - Root (optional; not the primary path)

2. Overlay (`SYSTEM_ALERT_WINDOW`) is required for floating panels and is a separate user grant.

3. Game ToS may prohibit external input tools; the app must not claim compatibility guarantees.

4. Performance and latency depend on device, connection type, and how events are injected.

## Stage 1 delivered

- Project structure, Gradle, Material 3 UI, bottom nav
- Room (Game + Keymap), DataStore
- Foreground service skeleton + notification
- Home / Games / Editor / Keymaps / Devices / Settings screens
- GitHub Actions workflow producing debug APK artifact
- Unit test stub

## Stage 2 delivered

- DeviceMonitor (InputManager listener, keyboard/mouse classification)
- InputEventHub (key / mouse button / relative move / scroll)
- Live Devices UI + session counters
- Home card reflects connected peripherals
- MainActivity event dispatch (observation only)

## Next stages (planned)

- **2** InputDevice detection (keyboard/mouse), event pipeline
- **3** Zone model + visual editor (Key / Look / Analog / Macro / Passthrough)
- **4** Look zone math, virtual joystick, floating overlay window
- **5** Versioned JSON keymap schema, import/export
- **6** Macro sequencer (delivered)
- **7** Shizuku binding + ADB diagnostics + authorized injection path
- **8** Hardening, real metrics where available, polish

## Keymap JSON (planned schema v1)

```json
{
  "version": 1,
  "name": "Example",
  "packageName": "com.game.example",
  "zones": [
    {
      "type": "key",
      "id": "uuid",
      "x": 0.1, "y": 0.8, "w": 0.08, "h": 0.08,
      "keys": ["W"],
      "mode": "hold"
    }
  ],
  "mouse": {
    "sensitivityX": 1.0,
    "sensitivityY": 1.0,
    "lookZoneId": "uuid"
  }
}
```

Coordinates normalized 0–1 relative to screen.

## Stage 3 delivered

- Zone models: KEY, LOOK, ANALOG, FREE_LOOK, MACRO, PASSTHROUGH
- KeymapDocument + KeymapJson (versioned JSON, validate, round-trip)
- MappingCanvasView: grid, drag move, resize handle, selection, color by type
- Editor UI: add zones, assign key (hardware capture), modes Hold/Tap/Toggle, enable, undo/redo, save to Room
- Unit test KeymapJsonTest


## Stage 4 delivered
- `LookZoneMath`: per-axis sensitivity, dead-zone suppression, finite-value handling and output clamping
- `AnalogStickMath`: normalized vector, dead-zone, magnitude cap and eight-way direction
- `FloatingControlsService`: draggable application-overlay utility panel with close action
- Settings → Overlay opens the Android overlay permission screen when needed, then starts the panel
- Unit tests for look and analog math

## Stage 4 boundaries
- Overlay is a visual utility panel, not a touch injector.
- Math components are reusable runtime primitives but are not yet wired to cross-app input injection.
- Actual touch injection, Shizuku/ADB authorization and game-level mapping remain later-stage work.


## Stage 4.1 fixes
- [x] Correct eight-direction sector selection at 45-degree boundaries.
- [x] Align right-movement test with dead-zone remapping formula.
- [x] Assert diagonal vector orientation and magnitude cap.


## Stage 4.2 UI stability fix
- [x] Keep BottomNavigationView at its supported five-item maximum.
- [x] Move Macros and Settings into the toolbar overflow menu.
- [x] Preserve navigation destinations and existing feature screens.


## Stage 6 delivered — Macro sequencer
- Macro action model: key tap, key down, key up and delay.
- Versioned JSON codec with validation (1–100 steps, Android key-code bounds, per-delay and total-delay limits).
- Macro definitions persisted in a dedicated Room table; database migration 1→2 preserves existing games and keymaps.
- Macro list UI with create, edit, preview and delete confirmation.
- Coroutine-based sequencer supports cancellation through coroutine cancellation and emits typed key events to a caller-provided sink.
- Preview mode shows the ordered events without sending input to other apps.

## Stage 6 boundaries
- Actual cross-app key/touch delivery is not implemented. The sequencer is intentionally decoupled from privileged input delivery; Stage 7 will connect an authorized Shizuku/ADB path.
- Macro steps are limited to keyboard events and delays; loops, conditions and touch gestures are not part of this stage.


## Stage 7 — Root activation (initial)
- Settings provides an explicit Activate / Check Root action.
- The app invokes only `su -c id` to ask the root manager for authorization and verify UID 0.
- UI distinguishes granted, denied, and unavailable states.
- No root command runs automatically at startup; this is a permission diagnostic, not yet an input-injection backend.


## Stage 7.1 — Root shell service & diagnostics

- Bound root shell session owned by `RootShellService`.
- Shell lifetime is limited to active Settings clients; unbinding closes the process.
- Synchronized execution, unique output markers, timeout handling, and cleanup on failure.
- Read-only allow-list diagnostics: `id`, Android release/SDK/device properties, `getenforce`, and `command -v su`.
- Settings displays the diagnostic report and errors.
- No arbitrary command entry or privileged input injection.

## Stage 8 — Root input injection engine (initial backend)
- Added `RootInputInjector` with fixed Android `input` operations: key event, tap, and swipe.
- Uses an explicitly authorized `su -c` process; no root action runs automatically.
- Numeric arguments are validated before command creation; key codes, screen coordinates, and swipe duration are bounded.
- Process timeout, non-zero exit status, interruption, and process cleanup are handled.
- `RootShellService` exposes typed injection methods for callers running off the main thread.
- Added unit tests for command construction and invalid key/coordinate/duration rejection.

## Stage 8 boundaries
- This is a low-level injection backend only. It is not yet connected to `InputEventHub`, mapping zones, macro playback, or the editor runtime.
- Android display dimensions must be supplied by the caller; coordinates are physical display pixels.
- Build and device-level root injection must be verified in CI/on a rooted device before relying on it.
