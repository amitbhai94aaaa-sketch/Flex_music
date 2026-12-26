# FLEX MUSIC master source (26 Dec 2026)

Base: FLEX_MUSIC_Smooth_Source (newest; contains every file path of the other archives).

## Changed
- Dynamic Island rebuilt: artwork, equalizer, expanded player (seek, shuffle, previous,
  play/pause, next, repeat, open player), about 410 ms open, swipe gestures, auto close.
  It is in-app only (not a system overlay).
- Settings > Appearance: Dynamic Island on/off, Island Liquid Glass on/off.
- Three logos: launcher icons (Default purple, White, Black), splash, header.
- Android 15+: asks the system not to lower the refresh rate.

## Fixed
- MainActivity used AppIcon without importing it (compile error).
- MainActivity collected the full player state, recomposing on every progress tick.
- Appearance settings toggles had duplicate `when` branch numbers and did not show.
- A `<bitmap>` XML was loaded with painterResource (crash at launch).
- Logo was tinted to a flat square in the header; notification icon was full colour.
- Saved launcher icon was reset to Default on every app start.

## Update 2
- Island now lives over the camera and appears only while the app is in the background
  (needs Accessibility > FLEX MUSIC Island). Swipe sideways to hide, swipe the same spot to restore.
- Home no longer replaces the whole feed with an endless spinner when quick picks are empty.
- Full player: cover colour continues behind the controls.

## Not verified
No Android SDK was available, so there is no compile, APK or device test.
Parsing with kotlinc 2.0.21 found no syntax errors; type checking needs the Android libraries.
Build: `./gradlew :app:assembleDebug`, or the GitHub Actions "build" workflow.
Package name stays com.lastwave.app. LICENSE and attribution are unchanged.
