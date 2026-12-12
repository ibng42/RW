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


## Stage 8.1 — Mapping runtime bridge
- Added `MappingRuntimeEngine` to translate mapped physical key-down events into normalized zone-center taps.
- Added repeat suppression until key-up, disabled-zone filtering, screen-bound coordinate conversion, and TAP / DOUBLE_TAP handling.
- Added `MappingRuntimeController` to collect `InputEventHub` events and dispatch validated taps through the root injector.
- `InputMapperService` can now receive a keymap JSON plus screen width/height extras to start the runtime; stopping the service cancels the controller.
- HOLD, TOGGLE, LONG_PRESS, and REPEAT are intentionally not simulated as taps; persistent touch-down/up injection is a later capability.
- Current event source remains the app's `InputEventHub`; Android does not deliver arbitrary game-window hardware events to the activity while another app is foreground. System-wide input capture is not included in this stage.


## Stage 8.2 — System-wide hardware keyboard capture

- Added `GlobalKeyCaptureService`, an Android AccessibilityService requesting key-event filtering.
- The user must explicitly enable InputMapper under Android Settings → Accessibility → Installed/Downloaded apps.
- Key-down and key-up events are forwarded to `InputEventHub` across apps.
- The service always returns `false`: it observes events and does not block normal keyboard input.
- Accessibility window-content retrieval is disabled.
- MainActivity no longer republishes local key events, avoiding duplicate key events when the accessibility service is active.
- This stage captures hardware keyboard events only. System-wide mouse motion/button capture is not implemented; generic mouse events remain app-window scoped.
- Accessibility service enablement and actual device behavior must be verified on a physical Android device.


## Stage 8.3 — Accessibility mouse-motion bridge
- Enabled the Android accessibility `flagSendMotionEvents` opt-in alongside hardware key filtering.
- Added the Android 14+ `onMotionEvent` callback and forwards only events whose source identifies a mouse or relative mouse.
- Reuses `InputEventHub` mouse normalization for buttons, scroll, and supported relative movement.
- Motion events are observed only; the service does not consume or inject them.
- Added source-filter unit tests and bumped app version to 1.0.0-stage8.3 (versionCode 12).
- Important: Android/device policy may not deliver mouse events to AccessibilityService on every device. This is a best-effort bridge, not a guaranteed universal mouse hook; test on the target device.


## Stage 8.4 — Mouse-to-look runtime integration
- `MappingRuntimeEngine` now consumes relative `MouseMove` events and resolves the configured enabled LOOK/FREE_LOOK zone (`lookZoneId`, or the first enabled look zone when unset).
- Added `LookZoneMath.toSwipe` to combine document and zone per-axis sensitivity, convert relative deltas into a bounded zone-local swipe, reject invalid/zero movement, and clamp coordinates to the selected zone and physical display.
- `MappingRuntimeController` dispatches look actions through a typed swipe callback; the foreground service connects that callback to the validated root input injector.
- Look swipes use a short 24 ms gesture. This is a discrete swipe approximation, not a persistent touch stream; camera behavior and motion-event availability must be tested on the target device.
- Added unit tests for zone conversion, clamping, invalid inputs, engine routing and disabled-zone behavior.
- App version updated to `1.0.0-stage8.4` (versionCode 13).

## Stage 8.4 boundaries
- The current `input swipe` backend creates separate gestures for individual motion samples; it cannot guarantee a continuous held pointer or smooth camera rotation in every game.
- The bridge remains best-effort because Android may not deliver global mouse motion to AccessibilityService on all devices.
- A persistent touch-down/move/up backend and device-level latency/tuning validation remain future work.


## Stage 8.5 — Persistent touch lifecycle
- Added typed root `motionevent` operations for DOWN, MOVE, UP and CANCEL with screen-coordinate validation.
- Look runtime now opens a touch session at the selected look-zone center, applies relative mouse deltas with per-axis sensitivity, and clamps the pointer inside the zone.
- Consecutive mouse samples reuse the active logical pointer; a 140 ms idle timeout releases the touch, and stopping/resetting the runtime releases any active look touch.
- Added unit tests for touch command validation, pointer continuity, release behavior and zone clamping.
- App version updated to `1.0.0-stage8.5` (versionCode 14).

## Stage 8.5 boundaries
- The implementation uses Android's `input motionevent` shell command, available in current Android platform sources; actual behavior must be verified on the target ROM/device.
- Each action is currently issued as a separate root command process. Although the runtime maintains a DOWN/MOVE/UP lifecycle, Android may not preserve one physical gesture stream across separate shell invocations on every build. A long-lived injector process and device-level validation remain follow-up work.
- Global mouse motion remains dependent on the device's AccessibilityService behavior from Stage 8.3.


## Stage 8.6 — Full mapping runtime
- Editor now exposes all six key action modes: TAP, DOUBLE_TAP, HOLD, TOGGLE, LONG_PRESS and REPEAT.
- Added runtime behavior for TAP and DOUBLE_TAP, plus HOLD (touch down until physical key-up), TOGGLE (persistent touch down/up on alternating presses), LONG_PRESS (touch down after a 450 ms hold and release on key-up), and REPEAT (tap immediately then every 120 ms while held).
- Multiple enabled KEY zones bound to the same physical key are all dispatched. Repeated physical key-down events are suppressed until key-up.
- Scheduled long-press/repeat work is cancelled on key-up and runtime stop; active long-press, hold and toggle touches are released during reset.
- Added engine tests for each action mode and multi-zone key mapping.
- App version updated to `1.0.0-stage8.6` (versionCode 15).

## Stage 8.6 boundaries
- Touch actions still use the Stage 8.5 root `input motionevent` path, which launches a separate process per action; true continuous multi-pointer injection is not guaranteed.
- LONG_PRESS and HOLD are touch-zone actions, not synthesized hardware keyboard key-down/key-up events. REPEAT is repeated taps. Device-level timing and gesture behavior require testing on the target ROM.
- Macro zone execution and macro playback remain Stage 8.7 work.


## Stage 8.7 — Macro-zone playback integration
- MACRO zones now respond to their assigned physical key codes and emit a typed macro-run action.
- Added an editor assignment control for selecting an enabled saved macro on a MACRO zone.
- The foreground mapping service loads enabled macro definitions from Room and supplies them to the runtime.
- Macro playback runs in a lifecycle-owned coroutine, executes validated steps in order, applies DELAY steps, and dispatches key taps through the authorized root injector. Re-triggering the same zone replaces its active playback; stopping the mapping service cancels all macro jobs.
- Added tests for macro-zone routing and runtime playback ordering. App version updated to `1.0.0-stage8.7` (versionCode 16).

## Stage 8.7 boundaries
- The current `input keyevent` backend emits a complete key event pair. Consequently, macro KEY_TAP and paired KEY_DOWN/KEY_UP steps are delivered as taps; a standalone held KEY_DOWN is not maintained as a physical hold. True synthesized key-down/key-up support requires a lower-level persistent input backend.
- Macro assignments are stored as the Room macro numeric ID encoded as text in `macroId`; deleted or disabled macros are reported as runtime errors.
- Actual cross-app delivery, timing, and root behavior must be verified on the target device.


## Stage 8.8 — Macro key-state lifecycle hardening
- MacroRunner now tracks logically pressed key codes and ignores duplicate KEY_DOWN / unmatched KEY_UP transitions.
- KEY_TAP emits a balanced down/up pair; outstanding keys are released in reverse press order when playback completes, fails, or is cancelled.
- MappingRuntimeController exposes distinct macro key-down and key-up callbacks while retaining the Stage 8.7 key-up callback compatibility path.
- Added tests for balanced taps, duplicate transitions, cancellation cleanup, and separate runtime callback routing. App version updated to `1.0.0-stage8.8` (versionCode 17).

## Stage 8.8 boundaries
- This stage hardens the logical macro event lifecycle; it does not add a low-level Android key injection backend. The current service still maps key-up to `input keyevent`, so KEY_DOWN is not a real held hardware key and true cross-app held-key synthesis remains future work.
- Root command behavior and cancellation cleanup must be verified on the target ROM/device.

## Stage 8.9 — Persistent macro key-tap backend
- Added validated Android key-tap execution through the existing persistent authorized root shell.
- Macro playback now reuses one root shell session instead of launching a new `su` process for every tap.
- The foreground mapping service closes the macro shell session when runtime stops or the service is destroyed.
- Key codes are range-validated before command construction; arbitrary shell text is never accepted.
- Limitation: Android `input keyevent` emits a tap lifecycle. It does not provide separately controllable persistent KEY_DOWN/KEY_UP events. True held-key injection is not claimed or enabled in this stage.


## Stage 8.10 — Macro editor and portability
- Macro editor now supports moving steps up/down and removing individual steps before saving.
- Added per-macro JSON export through Android share sheet.
- Added bulk JSON export to a user-selected document and import of either one macro object or a bundle array through Android Storage Access Framework.
- Imported data is size-limited and validated by the versioned codec before persistence; malformed entries reject the import.
- Added codec bundle round-trip coverage and macro cleanup-on-failure coverage. App version updated to `1.0.0-stage8.10` (versionCode 19).

## Stage 8.10 boundaries
- The existing root shell uses `input keyevent`, which emits tap-style key events; it does not provide independently held key-down/key-up injection. This remains explicitly unsupported until a tested low-level backend (for example, a controlled uinput implementation with device compatibility and cleanup validation) is available.
- Import/export uses Android's document picker and does not require broad storage permission. Bulk import currently accepts at most 100 macros per bundle.


### Stage 8.13 — Live Profile Switching
- Live per-game keymap switching in the foreground mapping service.
- Default global keymap fallback when no game-specific profile is assigned.
- Runtime reset and cancellation of pending actions when switching profiles.
- Accessibility window-state changes clear stale game selection when leaving a tracked game.

## Stage 8.14
- Per-device keyboard and mouse-button state tracking
- Shared-zone hold reference handling across physical devices
- Automatic held-input cleanup on input-device removal
- Modifier-aware key bindings via Android META flags
- Backward-compatible keymap JSON defaults for modifier flags


## Stage 8.15 — Management, Root & Optimization

- Added a versioned `input-mapper-backup` JSON format for backing up every saved keymap in one file.
- Backup includes profile name, target package, default-profile flag, and the canonical validated keymap document.
- Restore validates the complete backup and every contained keymap before modifying the database; invalid backups leave existing data untouched.
- Restore replaces the current keymap collection atomically in a Room transaction and assigns fresh local database IDs.
- Keymaps screen provides Backup all and Restore backup actions; the Settings backup card opens Keymaps. Existing per-keymap import/export remains available.
- Added codec tests for round-trip metadata, unsupported formats/versions, and invalid entries.
- Version `1.0.0-stage8.15` (versionCode 24).

Stage 8.15 scope note: this stage strengthens profile management and backup safety. Existing root authorization remains explicit and diagnostics remain allow-listed; no automatic root commands or arbitrary shell interface were added. Device-specific root stability and performance still require physical-device verification.
