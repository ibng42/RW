# InputMapper

**Version:** 1.0.0 (Stage 9.0)  
**Application ID:** `com.example.inputmapper`  
**Minimum Android:** Android 8.0 (API 26)  
**Target SDK:** 35

Clean-room Android keyboard & mouse mapping application with staged mapping, macro, profile, and backup features.

Inspired by the feature set of Nebula Mouse Pro / similar keymappers, implemented from scratch with original code. Uses user-authorized Android accessibility and root mechanisms where available. No proprietary assets or reverse-engineered source.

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

## Project status

The planned implementation stages through Stage 9.0 are integrated. Stage 9.0 is the final integration and release-build checkpoint, not a claim of universal device/game compatibility. Device-specific verification and owner signing are still required before public distribution.

## Requirements

- Android Studio Ladybug+ or CI with JDK 17
- minSdk 26, targetSdk 35
- Gradle 8.9 / AGP 8.7.2

## Build

```bash
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug assembleRelease
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`  
Unsigned release APK: `app/build/outputs/apk/release/app-release-unsigned.apk`  

## Stage 4 limitations (honest)

The floating panel is a draggable visual overlay. Look-zone and analog-stick math are connected to the mapping runtime, but look movement is a bounded discrete-swipe approximation rather than a continuous low-level touch stream.

## Limitations (honest)

Android restricts cross-app input injection. InputMapper uses user-authorized accessibility event observation and an explicitly authorized root backend where available. Root is optional for the app UI, but privileged tap/swipe operations require root authorization. Android/OEM policies can limit event delivery.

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


## Stage 8.4 — Mouse-to-look runtime integration
Relative mouse motion can now be routed to an enabled LOOK/FREE_LOOK zone. Per-axis document and zone sensitivity are applied, and each generated short swipe is clamped to the zone bounds before being sent through the authorized root input backend. This is a discrete-swipe approximation, not a persistent touch stream; verify behavior on the target Android device. See `FEATURES.md` for the stage boundaries.


## Stage 8.7 — Macro playback
MACRO zones can be assigned an enabled saved macro in the editor. Pressing the zone's bound hardware key runs its validated sequence through the root input backend, including delays. Playback is cancelled when the mapping service stops. See `FEATURES.md` for limitations around held key synthesis and device validation.


## Stage 8.8 — Macro key-state lifecycle hardening
- Balanced logical key-down/key-up transitions, duplicate transition suppression, and automatic release of outstanding keys on completion/cancellation.
- Separate runtime callbacks for macro key-down and key-up.
- Version `1.0.0-stage8.8` (versionCode 17).
- Note: real synthesized held-key injection is not included yet.

### Stage 8.9 macro playback note
Macro key taps reuse a lifecycle-owned persistent root shell. The backend validates Android key codes and only constructs the fixed `input keyevent <code>` command. This is tap injection, not true held-key injection; separate persistent KEY_DOWN/KEY_UP remains a future backend requirement.


## Stage 8.11 — Complete Mapping Runtime

- Added mouse-button bindings to KEY zones (left, right, middle, back, forward).
- Added SCROLL zones that translate wheel movement into bounded swipes.
- Added joystick/gamepad X/Y motion events and analog-zone touch tracking with dead-zone handling.
- Extended keymap JSON with backward-compatible `mouseButtons` data.
- Added runtime and serialization tests for mouse buttons, scroll, and analog stick input.

Note: joystick motion delivery through Android AccessibilityService is device/OS dependent. This stage does not claim universal gamepad capture or true low-level held-key injection.

## Stage 8.12 — Game profiles and foreground detection

- The Games screen can browse installed launchable apps, add/remove them, and filter the saved list.
- Each game can select a compatible app-specific or global keymap, or create a new app-specific profile directly from its options.
- The accessibility service observes window-state package changes. For games already registered in InputMapper, it updates `lastUsedAt` and resolves the assigned keymap (falling back to the default global keymap) into `ActiveGameProfile.state`.
- Foreground detection requires the user to enable the InputMapper accessibility service. Android/device policies can limit event delivery.
- This stage provides profile selection and foreground profile resolution. It does **not yet hot-swap the live mapping runtime**; that runtime integration is a follow-up stage. Existing keymaps and database schema remain unchanged.


## Stage 8.13 — Live Profile Switching

- The foreground mapping service now starts with the selected/default global keymap even when no keymap JSON is passed in its start intent.
- The accessibility service reports registered game foreground changes and clears the active-game state when leaving a tracked game or returning to InputMapper.
- The foreground service observes active-game profile state and hot-swaps the mapping document without restarting the input event stream.
- A profile switch releases active runtime state and cancels pending repeat, long-press, macro, and look-touch work before applying the new document.
- If a game has no assigned profile, the default global keymap is used.
- Foreground detection still depends on the user enabling the accessibility service and on Android delivering window-state events; it is not guaranteed by every OEM/game.

## Stage 8.14 — Core & Advanced Features

- Physical key and mouse-button state is tracked per Android input device, so identical key codes on separate devices do not collide.
- A mapped hold/long-press/repeat zone is activated once while any bound physical source remains held and is released only after the final source releases it.
- Android device-removal notifications clear that device's held keys/buttons and release affected mappings, preventing stuck logical touches after unplugging a peripheral.
- Key zones support modifier combinations through `requiredMetaState` (Android `KeyEvent.META_*` flags). The editor captures the modifier state along with the assigned key; legacy keymaps default to no required modifiers.
- Existing macro key-down/key-up/delay sequences retain guaranteed key-up cleanup on completion or cancellation.

Modifier combinations are stored in portable keymap JSON. The current editor captures a combination by holding the modifier(s) while pressing the assigned key.


## Stage 9.0 — Final integration and release checkpoint

- Project version finalized as `1.0.0` (`versionCode` 25).
- CI runs unit tests, lint, debug APK and release APK build tasks.
- Successful CI uploads debug APK and unsigned release APK artifacts.
- Release and installation notes are documented in `RELEASE.md`; changes are tracked in `CHANGELOG.md`.
- CI does not contain signing credentials. Release outputs must be signed by the project owner before distribution.

## Current release limitations

InputMapper is an advanced prototype with mapping, profile, macro, backup, and authorized root/accessibility components. Android/OEM event delivery varies. The current root `input keyevent` backend is tap-style and does not provide true persistent held-key injection; look movement uses bounded discrete swipes rather than a continuous touch stream. Compatibility with every game/device is not guaranteed. See `RELEASE.md` and `FEATURES.md` before use or distribution.

## Release build

```bash
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug assembleRelease
```
