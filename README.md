# Input Mapper

Clean-room Android keyboard & mouse mapping application (Stage 7 foundation).

Inspired by the feature set of Nebula Mouse Pro / similar keymappers, implemented from scratch with original code. Uses only legitimate user-authorized mechanisms (Shizuku / wireless ADB in later stages). No proprietary assets or reverse-engineered source.

## Implemented so far

### Stage 1 — Foundation
- Native Kotlin Android project (MVVM, XML + Material 3)
- Bottom navigation: Home, Games, Editor, Keymaps, Devices, Settings
- Room database (games + keymaps)
- DataStore preferences
- Foreground service skeleton with notification
- GitHub Actions CI (test + lint + assembleDebug + artifact upload)


### Stage 7.1 — Root shell service & diagnostics

- Added a bound `RootShellService` that owns one authorized `su` shell while Settings is active.
- Added a synchronized shell session with a per-command timeout and automatic process cleanup.
- Exposed only predefined, read-only diagnostics: root identity, Android release, SDK level, device codename, SELinux mode, and `su` binary path.
- Added a diagnostics report to Settings; the shell is closed when the service is unbound or destroyed.
- No arbitrary shell-command input, file modification, or input injection is exposed by this stage.

### Stage 7 — Root activation (initial)
- Settings includes an explicit Root Access check.
- Tapping Activate / Check Root launches `su -c id`, allowing the installed root manager to display its authorization prompt.
- Reports granted, denied, or unavailable states; no root commands are run automatically at startup.
- The check is read-only and does not yet provide touch injection or a persistent root service.

### Stage 6 — Macro sequencer
- Create, edit, preview and delete saved macro sequences.
- Ordered actions: key tap, key down, key up and timed delay.
- Versioned macro JSON codec with step, key-code and delay validation.
- Room persistence with a non-destructive schema migration from database v1 to v2.
- Coroutine runner emits typed events to a pluggable sink; preview does not inject input into other apps.

### Stage 5 — Keymap import, export & validation
- Import `.json` keymaps using Android Storage Access Framework (no broad storage permission).
- Export each saved keymap as a portable, formatted JSON file.
- Validate format/version, zone count, unique IDs, zone bounds, key codes and sensitivity values before import/export.
- Confirm before deleting a saved keymap; imports create a new entry and do not overwrite existing profiles.

### Stage 4 — Look, analog & floating controls
- Pure look-zone delta scaling with per-axis sensitivity, dead-zone and clamping
- Pure analog-stick vector normalization, dead-zone and eight-way direction classification
- Draggable floating utility overlay with explicit overlay permission flow and close control
- Unit tests for look and analog calculations
- Overlay is visual only; no cross-app touch injection is implemented

### Stage 3 — Mapping editor
- Zone types (Key / Look / Analog / Macro / …)
- Visual canvas: move, resize, select
- Key assignment via hardware key capture
- Action modes: Hold / Tap / Toggle
- Undo/redo + save keymap JSON to Room

### Stage 2 — Input devices
- `DeviceMonitor`: discovers keyboards/mice via InputManager (add/remove callbacks)
- Filters virtual/touchscreen noise; prefers external OTG/BT peripherals
- `InputEventHub`: normalizes KeyEvent + mouse motion/button/scroll into a SharedFlow
- MainActivity dispatches key/generic motion into the hub (observe only, no consume)
- Devices screen: live list, refresh, session input stats
- Home dashboard shows live device summary

## Stages remaining

| Stage | Focus |
|-------|--------|
| 2 | Keyboard / mouse detection & input events |
| 3 | Visual mapping editor & zones |
| 4 | Look-zone math, analog-stick math & floating utility overlay (implemented) |
| 5 | Keymap import/export & validation (implemented) |
| 6 | Macro system (implemented) |
| 7 | Root activation (initial check delivered); Shizuku + ADB integration & diagnostics remain |
| 8 | Polish, tests, performance |

## Requirements

- Android Studio Ladybug+ or CI with JDK 17
- minSdk 26, targetSdk 35
- Gradle 8.9 / AGP 8.7.2

## Build

```bash
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Stage 4 limitations (honest)

The floating panel is a draggable visual overlay only. Look-zone and analog-stick math are implemented as tested pure logic, but are not yet connected to a cross-app runtime mapping/injection pipeline.

## Limitations (honest)

Android does **not** allow ordinary apps to inject arbitrary touch events into other apps. Real mapping requires elevated, user-authorized access (Shizuku service or wireless debugging / ADB). Stage 7 will implement the supported paths and surface clear diagnostics when they are unavailable. Root is optional and not required for the Shizuku/ADB path. Stage 7.1 adds a short-lived bound root shell for read-only diagnostics; privileged input injection is still not implemented.

## License

This is an original educational / personal project. Respect game Terms of Service and platform rules when using input automation.


## Stage 4.1 bug fixes

- Fixed eight-way analog-stick direction sector rounding (diagonal inputs now map to the correct diagonal direction).
- Updated the right-movement unit test to verify the intended dead-zone remapping behavior.
- Added assertions that diagonal output preserves the expected X/Y signs and remains capped.


## Stage 4.2 startup crash fix

- Limited the bottom navigation menu to five primary destinations (Home, Games, Editor, Keymaps, Devices).
- Moved Macros and Settings to the toolbar overflow menu to respect Material `BottomNavigationView`'s five-item maximum.
- Kept both destinations connected to the existing Navigation graph.


## Stage 5 format
- JSON format identifier: `input-mapper-keymap`; current schema version: `1`.
- Maximum import size: 1 MB; maximum zones per keymap: 200.
- Imports are validated before being added to Room. Existing keymaps are never overwritten by import.


## Stage 6 limitations (honest)
The macro editor, persistence, validation and sequencer are implemented. Preview only records the generated key-down/key-up events. No cross-app input is injected until the authorized Stage 7 Shizuku/ADB integration is implemented.

## Stage 8 — Root input injection backend (initial)
`RootInputInjector` adds typed, validated key-event, tap, and swipe operations through a user-authorized `su` process. It enforces coordinate/key/duration bounds and a command timeout. The backend is not yet connected to the mapping runtime, input event hub, or macro playback; those integrations remain subsequent work. Use only on devices and apps where you have permission to automate input.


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
