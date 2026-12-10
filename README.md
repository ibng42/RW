# TypeMaster (Stage 4)

Native Android typing-practice app built with Kotlin, Jetpack Compose, Material 3, MVVM, Room and DataStore. Package: `com.ibng.typemaster`.

## Stage 4 additions
- Settings screen with System / Light / Dark theme selection.
- Persisted typing font scale, typing area width, timer visibility, on-screen keyboard visibility, keyboard-sound preference and daily test goal using DataStore.
- JSON backup export and import for Room test sessions and lesson progress. Import validates the TypeMaster backup marker/version and replaces the current records transactionally.
- Reset All Progress clears test history, lesson progress and saved app preferences after confirmation.
- Daily goal progress based on the number of completed saved tests.
- Daily streak based on local calendar days with at least one completed saved test.
- XP and level summary derived from saved correct characters and accuracy.
- Achievement badges for first test, 10/100 tests, 30 WPM, 98% accuracy and 7-day streak.
- Daily challenge (date-based target of 1–3 completed tests).
- Self speed comparison: average WPM against personal-best WPM.

## Existing features retained
- Stage 1 typing engine, timer modes, WPM/CPM/accuracy, result screen and English/Bengali input.
- Stage 2 lessons, virtual keyboard and finger-zone guidance.
- Stage 3 Room history, lesson progress and statistics charts.

## Data and privacy
- All test history and lesson progress are stored locally on the device.
- Settings are stored locally using Preferences DataStore.
- No login, backend, cloud sync or new internet permission is added.
- JSON import replaces existing test history and lesson progress; export currently includes those Room records, not DataStore preferences.
- Reset All Progress deletes all Room history/progress and resets DataStore preferences.

## Known limitations
- The keyboard sound setting is persisted, but audible key playback is not yet connected to the typing engine.
- Font family selection and a custom font picker are not included; font size is adjustable.
- Speed comparison is against the user's own average and personal best, not other users.
- XP, levels, streaks and badges are derived from saved test history; deleting history can reduce these values.
- Avro/Bijoy are not bundled as input engines; Bengali typing uses an installed Android IME.

## Build
- JDK 17, Android SDK 35, Gradle 8.10.2.
- Run tests and debug APK: `gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug`.
- APK output: `app/build/outputs/apk/debug/app-debug.apk`.
- GitHub Actions workflow: `.github/workflows/android.yml`; it uploads the debug APK as `typemaster-debug-apk`.

## Lesson content
Lesson assets are in `app/src/main/assets/english/lessons.txt` and `app/src/main/assets/bengali/lessons.txt`. Bengali lesson text should be proof-read by a native speaker.
