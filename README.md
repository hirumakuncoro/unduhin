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
./scripts/fetch-engine.sh        # ambil python/ffmpeg/yt-dlp arm64 (tidak di-commit)
./gradlew testDebugUnitTest assembleDebug
```

Butuh JDK 21 dan Android SDK (platform 37.2).

## Rilis

Push tag `v*`. GitHub Actions membangun, menandatangani, dan mengunggah APK. Isi secret repo: `KEYSTORE_BASE64`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`. Simpan cadangan keystore di luar repo: tanpa key yang sama, pengguna tidak bisa memperbarui aplikasi.
