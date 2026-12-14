# Optimez Riff V18.0 — ROG Gaming Ecosystem

V18 is a full ROG-inspired interface and feature expansion built on V17.

## Main changes
- Black / deep-red ROG-inspired shared palette.
- Eight navigation destinations: SPACE, MON, PERF, NET, SESI, TOOLS, DEVICE, SET.
- Performance Engine with X-TREME, BALANCED, ENDURANCE, and COOLING selections, wired to the existing permission-aware performance profiles.
- Game DNA summary based on locally stored playtime and session history.
- Network Center with five TCP connection measurements, median, failed attempts, and observed range.
- Preserves existing Game Space library, search/favorites, per-game profiles, floating overlay, monitor, sessions, toolbox, device intelligence, Shizuku integration, settings, and backup/restore.

## Accuracy and safety
- COOLING selects a conservative existing profile; it does not physically cool the device or bypass thermal management.
- Network measurements are TCP connection times to 1.1.1.1:53, not ICMP or game-server ping.
- System refresh/touch changes remain subject to Android permissions and device support.
- No overclocking, thermal protection bypass, or fabricated FPS metrics.

## Compatibility
- Application ID: `com.optimez.riff`
- minSdk 24, compileSdk 34, targetSdk 34
- Version 18.0 / versionCode 24
- JDK 17 / Android Gradle Plugin 8.5.2 / Kotlin 1.9.24

## Build
Open in Android Studio and run `assembleDebug`. APK build and physical-device testing have not been completed in this environment because Android SDK and Gradle are unavailable.
