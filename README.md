# TypeMaster (Stage 3)

Native Android typing-practice app built with Kotlin, Jetpack Compose, Material 3 and MVVM. Package: `com.ibng.typemaster`.

## Stage 3 additions
- Room database (`typemaster.db`) for local, offline persistence.
- Test history: saves title, language, mode, WPM, CPM, accuracy, correct/incorrect characters, duration, consistency, weak-key summary and completion timestamp.
- Statistics screen reachable from Home: total tests, personal-best WPM, average WPM/accuracy, today / last 7 days / last 30 days summaries.
- WPM and accuracy trend charts based on recent saved tests.
- Lesson progress: attempts, best WPM, best accuracy, last-practiced time and completion flag. A lesson is marked complete when an attempt reaches at least 80% accuracy.
- Individual history deletion and clear-history action.
- Existing Stage 1 + Stage 2 typing, lesson and keyboard features are retained.

## Data and privacy
- All history and lesson progress are stored locally on the device using Room.
- No login, backend, cloud sync or internet permission is added.
- Clearing test history does not clear lesson progress.
- Database schema is currently version 1. Back up important data before installing future builds that change the schema.

## Current limitations / later work
- JSON export/import and reset-all-progress are not included yet.
- Daily goal, streak, XP, levels, badges and typing challenges are not included yet.
- Settings screen, manual theme/font controls and sound controls are not included yet.
- Avro/Bijoy are not bundled as input engines; Bengali typing uses an installed Android IME.
- History is shown newest-first. The WPM/accuracy charts show the latest 12 saved sessions.

## Build
- JDK 17, Android SDK 35, Gradle 8.10.2.
- Run tests and debug APK: `gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug`.
- APK output: `app/build/outputs/apk/debug/app-debug.apk`.
- GitHub Actions workflow: `.github/workflows/android.yml`; it uploads the debug APK as `typemaster-debug-apk`.

## Lesson content
Lesson assets are in `app/src/main/assets/english/lessons.txt` and `app/src/main/assets/bengali/lessons.txt`. Bengali lesson text should be proof-read by a native speaker.

## Physical keyboard shortcuts
`Esc` pause/resume · `Ctrl+R` restart · `Ctrl+V` blocked during a test.
