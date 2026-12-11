# InputMapper — Stage 1 Foundation

Native Android Keyboard & Mouse Mapping foundation built with **Kotlin**, **XML layouts with Material 3**, **MVVM**, **Coroutines & Flow**, **Room**, **DataStore**, and a **Foreground Service**.

## Reference APK Status
No Nebula Mouse Pro (`1.2.7`) APK was provided in this session, so reference package metadata, resources, DEX bytecode, and native libraries are unconfirmed. All code in this project is an original clean-room implementation under `com.example.inputmapper`.

## Android Limitations
- Standard unprivileged Android apps cannot inject cross-app touch/key events (`INJECT_EVENTS` is restricted to system/privileged contexts).
- Root (`su`), Shizuku, and ADB options require user authorization and device/ROM/SELinux support (including when testing on devices such as a POCO F3 running Android 16 ARM64).

## Stage 1 Included
- Gradle Kotlin DSL build files (`settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties`, `gradlew`, `gradlew.bat`, `app/proguard-rules.pro`).
- `MainActivity`, `HomeViewModel`, XML layouts (`activity_main.xml`, `view_home.xml`, `view_stage_info.xml`, `view_settings.xml`), Room database (`AppDatabase`, `KeymapProfile`, `TrackedGame`, DAOs), `SettingsDataStore`, `MappingForegroundService`, unit test, and `.github/workflows/android-build.yml`.
