# Unduhin

Unduh video atau musik dari YouTube, Shorts, TikTok, Reels, dan situs lain yang didukung yt-dlp. Semua berjalan di HP kamu: yt-dlp dan ffmpeg ada di dalam aplikasi, tanpa server.

Hanya untuk Android arm64 (Android 8.0+). Gunakan hanya untuk konten yang memang boleh kamu unduh. Kamu bertanggung jawab atas pemakaiannya.

## Pasang

1. Unduh APK terbaru dari halaman [Releases](../../releases).
2. Buka berkasnya. Bila Android menolak, izinkan "Pasang dari sumber ini" untuk aplikasi yang kamu pakai membukanya.
3. Perbarui: pasang APK yang lebih baru di atasnya. Datanya tetap ada.

Bila unduhan tiba-tiba gagal, buka Pengaturan lalu tekan "Cek pembaruan". Itu memperbarui yt-dlp tanpa perlu APK baru.

## Build

```sh
./scripts/fetch-engine.sh        # ambil python/ffmpeg arm64 dan yt-dlp resmi terbaru
./gradlew testDebugUnitTest assembleDebug
```

APK baru membundel yt-dlp stabil terbaru yang tersedia saat proses build. Pengguna baru langsung mendapat versi tersebut; pembaruan runtime tetap tersedia untuk versi yang dirilis setelah APK dibuat.

Butuh JDK 21 dan Android SDK (platform 37.2).

## Rilis

Versi aplikasi tidak pernah diedit di kode. Tag git adalah satu-satunya sumber:

```sh
./scripts/release.sh 0.1.0       # validasi, buat tag v0.1.0, push → CI jalan
```

CI membangun, menjalankan test, menandatangani, memeriksa bahwa versi APK sama dengan tag, lalu mengunggah ke Releases.

- `versionName` = isi tag tanpa `v` (`0.1.0`).
- `versionCode` = `MAJOR*10000 + MINOR*100 + PATCH` (`0.1.0` → `100`, `1.2.3` → `10203`). Selalu naik selama versi semantik naik, dan MINOR/PATCH harus di bawah 100.
- Build lokal tanpa `-PversionName` bernama `0.0.0-dev` dengan kode `1`. Android menolak memasangnya di atas rilis asli, jadi copot dulu rilis bila ingin mencoba build lokal.
- Tag yang bukan `vX.Y.Z` tidak memicu CI.

Isi secret repo: `KEYSTORE_BASE64`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`. Simpan cadangan keystore di luar repo: tanpa key yang sama, pengguna tidak bisa memperbarui aplikasi.
