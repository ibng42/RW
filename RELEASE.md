# InputMapper 1.0.0 — Release and installation notes

## Build requirements

- JDK 17
- Android SDK Platform 35 and Build Tools 35.0.0
- Gradle wrapper (Gradle 8.9)

## CI verification

The Android CI workflow runs:

```bash
./gradlew --no-daemon testDebugUnitTest lintDebug assembleDebug assembleRelease bundleRelease
```

Artifacts uploaded by a successful workflow:

- `app-debug.apk` — debug build for local testing.
- `app-release-unsigned.apk` — unsigned release APK.
- `app-release.aab` — unsigned Android App Bundle.

The release APK/AAB are deliberately not signed in CI. Do not distribute an unsigned package as a production release. Configure a protected signing workflow with owner-controlled secrets or sign locally before distribution. Never commit keystores or passwords.

## Install for local testing

1. Download `app-debug.apk` from the successful GitHub Actions artifact.
2. Install it on an Android device running Android 8.0 (API 26) or newer.
3. Open InputMapper and grant only the permissions needed for the features being tested.
4. If using system-wide hardware input observation, enable InputMapper explicitly in Android Settings → Accessibility.
5. Root access is optional for ordinary app use; privileged input operations require an explicitly authorized root manager prompt.

## Important feature boundaries

- Accessibility key and mouse event delivery is Android/OEM dependent; mouse/gamepad delivery is not guaranteed on every device.
- Root `input keyevent` operations are tap-style. They do not synthesize a persistent held-key down/up lifecycle.
- Look movement is implemented as bounded discrete swipes, not a continuous low-level touch stream.
- The app does not bypass game protections or guarantee compatibility with any particular game.
- Test mappings only on devices, apps, and accounts where automation is permitted.

## Before public distribution

- Verify on each target Android version and OEM device.
- Review the lint report and resolve any release-blocking findings.
- Test backup/restore using a copy of the app's data first.
- Sign APK/AAB with an owner-controlled release key.
- Review privacy, accessibility-service disclosure, store policy, and each target app's terms.
