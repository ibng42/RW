# TYPEMASTER Android Starter

Kotlin + Jetpack Compose starter project with a GitHub Actions workflow that builds a debug APK.

## Project details

- Android native app
- Kotlin and Jetpack Compose
- Minimum Android: 8.0 (API 26)
- Offline-first starter
- Portrait and landscape orientation allowed
- GitHub Actions APK build workflow

## Build APK with GitHub Actions

1. Extract this ZIP.
2. Create a new GitHub repository.
3. Upload/push the contents of this folder to the repository root.
4. Open the repository's **Actions** tab.
5. The `Build TYPEMASTER APK` workflow runs automatically after a push.
6. Open the completed workflow run.
7. Under **Artifacts**, download `TYPEMASTER-debug-apk`.
8. Extract the artifact ZIP to get `app-debug.apk`.

You can also start a build manually from **Actions → Build TYPEMASTER APK → Run workflow**.

## Build locally

Open the project in Android Studio, allow Gradle sync, then run the `app` configuration.

Or, with Gradle 8.11.1 and JDK 17 installed:

```bash
gradle :app:assembleDebug
```

APK output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Important

This is a **buildable starter scaffold**, not the completed TYPEMASTER app. It currently contains a basic Compose shell and the GitHub Actions workflow. The 89 selected features (typing engine, Bengali/Avro/Bijoy handling, lessons, statistics, local database, backup, etc.) still need to be implemented in later development phases.

The workflow builds an unsigned debug APK for testing. A signed release APK requires a separate signing configuration and protected GitHub repository secrets.
