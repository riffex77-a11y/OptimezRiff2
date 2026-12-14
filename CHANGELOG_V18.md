# Changelog V18.0 — ROG EXTREME

## Visual & 3D Engine
- Added `Rog3D.kt`: `Rog3DCard`, `RogCyberBackdrop`, and `CpuCoreMatrixView`.
- Upgraded `GameCarousel` to 3D Coverflow perspective (`rotationY`, depth scale, Z-elevation).
- Upgraded `SnakeOrb` with dual 3D-projected gyroscopic rings, volumetric spine highlight, and tap shockwave.
- Upgraded `WeekBars` to 3D isometric extruded bars.
- Upgraded `RogFrame`, `HandleView`, `EdgeTab`, `Chamfer`, `OptimizeButton`, `LevelRing`, `BadgeView`, `ic_launcher.xml`, and `ic_logo.xml`.
- Unified all 8 ROG accent themes in `Pal.accent(...)` across `MainActivity`, `GameSpaceService`, and all subpages.

## Features
- Wired live 6-module `FeatureRow` pipeline in `MainActivity` to `Optimizer.run`.
- Added 2x2 live telemetry grid (FPS, Temp, RAM, Storage) on SPACE tab.
- Added `Cpu.coresMhz()` and `Net.summary()` in `Extras.kt`.
- Added CPU Core Matrix, Thermal status, and Battery current (`mA`) in `Monitor.kt`.
- Added Crosshair Studio (5 styles, 5 colors, 3 sizes) in `Widgets.kt` & `GameToolsPage.kt`.
- Added Reflex & Touch Rate Lab, Network Ping & Jitter Lab, Handle/HUD Customizer, Lap Stopwatch, and Timer Presets in `GameToolsPage.kt`.
- Added Quick Hardware Arsenal and extended hardware specs in `SingularityCore.kt` & `SingularityPage.kt`.
- Added AFK Black-Screen Touch Lock, Cycle Hz tile, Side-Edge Tab support, and customizable HUD in `GameSpaceService.kt`.
- Added `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, and `VIBRATE` permissions in `AndroidManifest.xml`.
