# OptimezRiff 14.0 SINGULARITY

V14 begins the Hybrid Intelligence architecture while preserving the existing V13 package and feature set.

## Architecture
- Standard Android path: read-only telemetry and local recommendations without root.
- Optional advanced path: Shizuku capability detection; privileged actions are not silently executed.
- Existing application ID: `com.optimez.riff`.
- Existing `minSdk 24`, `compileSdk 34`, and `targetSdk 34` are retained for this foundation increment. Android thermal framework readings are conditional on API 29+.

## First V14 modules
- Singularity Core: memory, battery level/temperature, Android thermal status when available, free storage, API level, and Shizuku availability.
- Device tier classification based on reported physical memory.
- Smart recommendations with explicit telemetry reasons.
- Ouroboros 3.0 initial policy that recommends a profile label; it does not autonomously alter system settings.
- Singularity dashboard tab with five-second sampling while visible and local telemetry history.

## Build
1. Open in Android Studio with JDK 17 and Android SDK 34.
2. Sync Gradle.
3. Run `gradle assembleDebug` or use Build > Build APK(s).
4. Test on Android 7+ devices; specifically verify thermal status on Android 10+ and standard mode without Shizuku.

APK output (after a successful build): `app/build/outputs/apk/debug/app-debug.apk`.

**Build status:** source implementation only; no APK build or device test has been completed in this environment.
