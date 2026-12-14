# Optimez Riff 18.0 — ROG EXTREME Edition

V18 is a comprehensive 3D visual & functional overhaul of Optimez Riff with a cohesive **ROG Extreme** cyber-mechanical design system across every screen, widget, and floating overlay.

## Major V18 Upgrades
- **3D ROG Visual Engine (`Rog3D.kt`, `Ui.kt`, `Visuals.kt`, `RogViews.kt`, `Snake.kt`)**:
  - Live 3D perspective cyber-grid & floating energy particle backdrop (`RogCyberBackdrop`).
  - Interactive 3D beveled chamfered chassis cards (`Rog3DCard`) with touch-tilt perspective and metallic specular sweep.
  - True 3D perspective Coverflow `GameCarousel` with Y-axis depth rotation and favorite badges.
  - Upgraded 3D Gyroscopic Ouroboros Reactor (`SnakeOrb`) with dual 3D-projected orbiting rings, volumetric spine highlight, and interactive shockwave pulse.
  - 3D isometric extruded bars for 7-day playtime (`WeekBars`) and live **CPU Per-Core Clock Matrix** (`CpuCoreMatrixView`).
  - Redesigned ROG Extreme beveled app icon & logo (`ic_launcher.xml`, `ic_logo.xml`).
- **Live 6-Step Optimization Pipeline & 2x2 Home Telemetry**:
  - Wired `FeatureRow` pipeline checklist directly to `Optimizer.run` steps (`Junk Cleaner`, `Log Buffer`, `Animation Scale`, `Background Trim`, `Game Mode`, `Hz & Touch`).
  - Added live FPS, Battery Temp, Free RAM, and Storage `InfoTile`s on the main SPACE page.
- **Expanded ROG Armory Toolbox (`GameToolsPage.kt`)**:
  - **Crosshair Studio**: 5 tactical reticle styles, 5 colors, 3 sizes with live preview synced to the in-game `Cross` overlay.
  - **Reflex & Touch Sensor Lab**: real millisecond reaction timer (`System.nanoTime()`) + interactive multi-touch & input polling rate (`Hz`) pad.
  - **Network Ping & Jitter Lab**: 8x real TCP socket probes to selectable DNS hosts (`1.1.1.1`, `8.8.8.8`, `9.9.9.9`) with min/avg/max/jitter/drop readout + Wi-Fi RSSI/link speed.
  - **Overlay & HUD Customizer**: switch between Bottom Pill and Side Edge Tab handle modes and toggle individual HUD telemetry fields.
  - **Stopwatch with Lap Splits**, **Countdown Break Reminder with quick presets + vibration/tone alert**, and **Gaming Notes**.
- **Upgraded Monitor, Arena, & Device Intelligence**:
  - Added real per-core CPU frequency matrix, Android Thermal Framework status (`PowerManager.currentThermalStatus`), and battery current (`mA`) readout.
  - Expanded ROG Arena to 10 achievement badges and full 16-session log viewer.
  - Upgraded `GameSpaceService` floating overlay with unified 8-theme accent sync, selectable side-edge or bottom-pill handle, customizable HUD, **AFK Black-Screen Touch Lock**, **Cycle Hz** tile, and 4 screen filter modes.

## Compatibility
- Application ID: `com.optimez.riff`
- `minSdk = 24`, `compileSdk = 34`, `targetSdk = 34`
- JDK 17 / Android Gradle Plugin 8.5.2 / Kotlin 1.9.24
- `versionCode = 24`, `versionName = "18.0-ROG-EXTREME"`
