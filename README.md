# Optimez Riff 18.0 — Game Space

Aplikasi gaming hub Android: Game Space per game, floating control center, monitor langsung, riwayat sesi, device intelligence, backup/restore, dan Gaming Toolbox.

## Navigasi
SPACE · MONITOR · SESI · TOOLS · DEVICE · SETELAN

## Gaming Toolbox (V18)
Stopwatch + lap, target main harian dengan riwayat 7 hari, pengingat istirahat bernotifikasi (tetap berbunyi saat app ditutup), checklist pra-main, pemilih game/koin/dadu, kalkulator frame-time, perencana baterai, dan catatan.

## Kompatibilitas
- Application ID `com.optimez.riff`; minSdk 24, compileSdk 34, targetSdk 34
- JDK 17 / AGP 8.5.2 / Kotlin 1.9.24

## Build
Buka di Android Studio lalu jalankan `assembleDebug`, atau gunakan workflow GitHub Actions di `.github/workflows/build.yml`.

## Batasan
- FPS hanya tampil bila pembaca SurfaceFlinger/Shizuku mendapat data valid.
- Notifikasi istirahat memakai alarm tidak-tepat; bisa tertunda beberapa menit oleh Doze.
- Riwayat versi lama: `docs/archive/`.
