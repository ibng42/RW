# Changelog

## Stage 9.1 - HUD style (Settings + Overlay)
- Settings screen restyled: dark HUD cards (panel #0F1515, accent #21F1A8), same view IDs.
- New right-side overlay drawer (Mouse + Crosshair tabs) opened from the floating pill gear button.
- App-wide dark HUD theme (values-night/themes.xml removed; one dark theme), flat 8dp cards, accent bottom nav.
- Crosshair overlay now draws on screen (CrosshairOverlay) and follows the drawer settings live.
- Build: AAB removed (APK only). R8 shrinking on debug and release so the APK has 1-2 dex files; CI prints the dex count.
- New resources: colors_hud, styles_hud, hud_* drawables, strings_hud (en + id).


## 1.0.0 — Stage 9.0

- Final project integration checkpoint and release version metadata.
- CI now runs unit tests, lint, debug APK assembly, release APK assembly, and Android App Bundle assembly.
- CI uploads the debug APK plus unsigned release APK artifacts.
- Added release and installation documentation, including known Android/OEM limitations.
- No signing credentials are stored in the repository; release artifacts from CI are unsigned and must be signed by the owner before distribution.

## 1.0.0-stage8.15

- Versioned all-keymap backup and atomic restore.
- Validation of backup metadata and keymap documents before database replacement.
