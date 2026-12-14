# Optimez Riff 16.0 — Game Space Evolution

V16 builds on the V15 Game Space-focused codebase. It keeps the existing application identity and preference storage, and adds practical game-library controls.

## New in V16
- Search the selected game library by app name or package name.
- Mark and unmark favorite games; favorites are persisted locally.
- Filter the library to favorites only.
- Favorites are sorted to the top of the library list.
- Removing a game also removes its favorite marker.

## Preserved
- Application ID: `com.optimez.riff`.
- `minSdk 24`, `compileSdk 34`, `targetSdk 34`.
- Existing Game Space, monitoring, profile, device, and settings screens.
- Existing local preferences and game selections.

## Build and verification
Open in Android Studio with JDK 17 and Android SDK 34, then run `gradle assembleDebug`. The current environment does not provide the Android Gradle build toolchain, so this archive has been checked for ZIP integrity, XML well-formedness, and source-level consistency only. It has not been compiled into an APK or tested on a physical device.
