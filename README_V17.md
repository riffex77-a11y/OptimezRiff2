# Optimez Riff 17.0 — Game Space Plus

V17 continues the Game Space-first redesign while preserving the existing package identity and saved preferences.

## V17 changes
- Reorganized bottom navigation into SPACE, MONITOR, SESI, TOOLS, DEVICE, and SETELAN.
- Added a Gaming Toolbox page with a working session stopwatch, an in-app countdown/break reminder, and locally saved gaming notes.
- Kept the existing Game Space game library, search/favorites, per-game profiles, floating Game Space service, live monitor, session history, device intelligence, and backup/restore.
- Updated app version to 17.0 / versionCode 23.

## Important limitations
- The countdown updates while the app process is alive and is not an alarm service; it cannot guarantee a sound/notification after force-stop or process termination.
- FPS is shown only when the existing SurfaceFlinger/Shizuku reader obtains valid frame data; otherwise it remains unavailable.
- No CPU/GPU overclocking, thermal protection bypass, or fabricated performance metrics were added.

## Compatibility
- Application ID: `com.optimez.riff`
- minSdk 24, compileSdk 34, targetSdk 34
- JDK 17 / Android Gradle Plugin 8.5.2 / Kotlin 1.9.24

## Build and verification
Open the project in Android Studio and run `assembleDebug`. This working environment has no Android SDK or Gradle executable/wrapper, so an APK could not be built here. ZIP integrity, XML parsing, version metadata, navigation wiring, and source-level checks are verified separately; physical-device behavior still needs testing.
