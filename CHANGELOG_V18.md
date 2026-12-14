# Optimez Riff 18.0 — ROG Gaming Ecosystem

## ROG visual overhaul
- Reworked the shared dark palette toward a black / deep-red ROG-inspired identity.
- Updated bottom navigation to eight focused destinations: SPACE, MON, PERF, NET, SESI, TOOLS, DEVICE, SET.
- Existing Game Space, monitor, session history, Toolbox, device page, Shizuku integration, and settings are retained.

## Performance Engine
- Added X-TREME, BALANCED, ENDURANCE, and COOLING entry points.
- These modes use the existing permission-aware profile mechanism: TURBO, SEIMBANG, and HEMAT.
- COOLING intentionally maps to the conservative HEMAT profile; it does not claim to cool hardware or override thermal controls.
- Shows recorded playtime and session-based Game DNA summaries from local app data.

## Network Center
- Added five TCP connection tests to 1.1.1.1:53, median latency, failed attempts, and observed range.
- Clearly labels measurements as TCP connection latency, not ICMP ping or game-server latency.

## Compatibility & safety
- Application ID remains `com.optimez.riff`; minSdk 24, compileSdk 34, targetSdk 34.
- Version 18.0 / versionCode 24.
- No overclocking, thermal bypass, fabricated FPS, or forced third-party app killing added.

## Validation
- Source/navigation consistency, XML, version metadata, and archive integrity checked.
- APK compilation and physical-device testing still required; this environment has no Android SDK or Gradle executable/wrapper.
