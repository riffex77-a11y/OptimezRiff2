# Optimez Riff 18.0

## Gaming Toolbox (ditulis ulang)
- **Pengingat istirahat bernotifikasi**: countdown kini memakai AlarmManager dan notifikasi sistem, sehingga tetap berbunyi saat aplikasi ditutup. Sisa waktu juga bertahan ketika aplikasi dibuka ulang. Pada Android 13+ izin notifikasi diperlukan; waktu bunyi dapat bergeser beberapa menit saat mode hemat daya.
- **Target main harian**: atur target (menit), catat sesi dari stopwatch, lihat bar progres dan riwayat 7 hari.
- **Stopwatch + LAP**: mulai/jeda/lanjut, lap dengan selisih, dan tombol catat sesi.
- **Preset timer** 15/30/45/60 menit.
- **Checklist pra-main** dengan 6 butir, tersimpan lokal.
- **Pemilih acak**: game acak dari library Game Space (bisa langsung dibuka), koin, D6, D20.
- **Kalkulator frame-time**: ms per frame untuk FPS bebas plus tabel 30/60/90/120/144.
- **Perencana baterai**: estimasi lama main dari baterai saat ini, sisa target, dan konsumsi per jam (baterai saat ini terisi otomatis).
- **Catatan gaming** kini tersimpan otomatis saat halaman ditutup.
- Tampilan toolbox memakai palet tema aplikasi sehingga ikut mode AMOLED.

## Perapian proyek
- Changelog dan README versi lama dipindahkan ke `docs/archive/`; root hanya berisi README.md dan CHANGELOG.md.
- Versi 18.0 / versionCode 24. Application ID dan format preferensi tidak berubah; data V17 tetap terbaca.

## Catatan
- Tidak ada overclock, bypass thermal, atau angka performa palsu.
- APK belum dikompilasi di lingkungan pembuatan (tidak ada Android SDK/Gradle). Jalankan `assembleDebug` dan uji di perangkat.
