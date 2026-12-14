# OptimezRiff — v11.0 "SERPENT"

Pembaruan lanjutan dari NOVA dengan fokus pada pemilihan game yang lebih sederhana dan identitas visual ular.

## Perubahan utama
- **Pemilih game sistem Android** — tombol TAMBAH GAME DARI HP membuka pemilih aktivitas/aplikasi bawaan Android. Aplikasi yang dipilih langsung masuk ke daftar Game Space.
- **Daftar game lebih ringkas** — daftar hanya menampilkan game pilihan pengguna; saklar pada tiap baris digunakan untuk menghapus game dari daftar.
- **Pengelompokan otomatisasi** — pemulihan profil setelah restart dan Game Space otomatis disatukan dalam satu kartu OTOMATISASI, tetap dengan kontrol terpisah karena fungsinya berbeda.
- **Animasi ular** — seluruh pemakaian DragonOrb diganti SnakeOrb. Video ular tanpa audio diputar berulang pada halaman utama, saat optimasi, dan splash screen. Indikator progres dan skor tetap tersedia.
- **Aset video internal** — video dipotong menjadi rasio persegi dan disimpan di `res/raw/snake_loop.mp4` agar tidak membutuhkan koneksi internet atau file eksternal.
- **Versi aplikasi** — versionCode 17, versionName 11.0.

## Catatan kompatibilitas
Pemilih sistem menggunakan `Intent.ACTION_PICK_ACTIVITY`. Jika ROM Android tidak menyediakan pemilih tersebut, aplikasi membuka dialog alternatif berisi aplikasi yang bisa dijalankan. Hasil pemilihan dapat berbeda menurut versi Android dan antarmuka vendor.
