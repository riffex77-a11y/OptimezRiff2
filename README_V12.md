# OptimezRiff v12.0 TITAN

## Isi paket
- Source Android Kotlin dan konfigurasi Gradle.
- Fitur Ouroboros/ular dan Game Space dari v11 tetap dipertahankan.
- Laporan diagnostik yang bisa dibagikan melalui Android Sharesheet.
- Reset preferensi tampilan aplikasi dengan konfirmasi.

## Build APK
1. Buka folder proyek ini di Android Studio.
2. Pastikan Android SDK 34 dan JDK 17 tersedia.
3. Sinkronkan Gradle, lalu pilih **Build > Build APK(s)**.
4. APK debug biasanya berada di `app/build/outputs/apk/debug/app-debug.apk`.

Alternatif: gunakan workflow GitHub Actions yang sudah ada di `.github/workflows/build.yml`.

## Catatan
Paket ini adalah source code, bukan APK. Build dan uji pada perangkat Android diperlukan sebelum dipakai sehari-hari. Fitur optimasi sistem yang memerlukan Shizuku tetap mengikuti izin dan dukungan ROM perangkat.
