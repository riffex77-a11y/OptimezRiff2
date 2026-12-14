# Optimez Riff 18.0 — ROG EXTREME

## ROG visual refresh
- Refined the shared card treatment with layered gradients, subtle depth, elevation, and red-accent borders.
- Added tactile feedback to navigation and strengthened the selected navigation indicator.
- Updated the top-level branding to ROG EXTREME / Game Space.

## Build fixes
- Replaced the invalid `singleLine` assignment on the timer EditText with `isSingleLine`.
- Routed navigation haptic feedback through the clicked View instance.

## Compatibility
- Application ID remains `com.optimez.riff`.
- minSdk 24, compileSdk 34, targetSdk 34.
- Version 18.0 / versionCode 24.

## Validation
- Corrected both Kotlin compiler errors reported by the V18 CI build log.
- Source-level checks completed. A fresh Gradle build still needs to run in an Android SDK/Gradle environment.
