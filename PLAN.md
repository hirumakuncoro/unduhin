# Unduhin — Rencana Eksekusi

Downloader video/musik (YouTube, Shorts, TikTok, Reels, dll.) untuk Android. Semua kerja dijalankan di HP user: **yt-dlp + ffmpeg dibundel di dalam app**, tanpa server.

## 1. Keputusan yang sudah dikunci

| Hal | Keputusan |
|---|---|
| Nama | **Unduhin**. Package: `id.unduhin.app` |
| Stack | Kotlin murni + Jetpack Compose. Tanpa Tauri, React, atau Rust. |
| Backend | Tanpa server/VPS. Engine jalan lokal di HP. |
| Engine | yt-dlp (Python) + ffmpeg, dibundel sendiri. Tanpa library wrapper. |
| Update yt-dlp | Saat runtime, dari GitHub Releases yt-dlp. Tidak perlu rilis app baru. |
| Distribusi | GitHub Releases (APK) + F-Droid/IzzyOnDroid. Play Store tidak dikejar. |

Catatan:
- Rust ditunda. Pekerjaan berat (download, remux) dilakukan proses yt-dlp/ffmpeg, bukan Kotlin, jadi Rust tidak memberi untung nyata.
- Play Store hampir pasti menolak downloader YouTube. Itu alasan distribusi lewat GitHub/F-Droid.

## 2. Risiko terbesar: buktikan dulu (Fase 0)

yt-dlp itu **Python**. Android tidak punya Python, jadi app harus membawa interpreter Python sendiri. Dua hal sulit:
1. **Android 10+ melarang eksekusi file dari folder data app yang writable.** Binary (python, ffmpeg) harus dikemas sebagai `.so` di `jniLibs/<abi>/` dan dijalankan dari `nativeLibraryDir`. Set `android:extractNativeLibs="true"` (atau `useLegacyPackaging = true` di Gradle).
2. **Dari mana dapat binary python dan ffmpeg untuk arm64?** Opsi: ambil build jadi dari rilis repo `youtubedl-android` (yausername), atau cross-compile sendiri. Repo itu boleh dibaca sebagai referensi cara mengemasnya, walau kodenya tidak dipakai. Cross-compile sendiri memakan waktu berhari-hari, jadi ambil build jadi dulu.

**Jangan bangun UI sebelum Fase 0 lulus.** Kalau Fase 0 gagal, seluruh rencana berubah.

## 3. Arsitektur (KISS)

Satu module `app/`. Tanpa Hilt, tanpa multi-module.

```
app/src/main/
├─ jniLibs/arm64-v8a/        libpython.so, libffmpeg.so (+ lib pendukung)
├─ assets/                   stdlib python (zip) + yt-dlp bawaan (fallback)
└─ java/id/unduhin/
   ├─ engine/
   │   ├─ Engine.kt          setup env, jalankan proses, parse output
   │   ├─ Updater.kt         cek & unduh yt-dlp terbaru
   │   └─ Models.kt          VideoInfo, Format, Progress
   ├─ data/                  Room (riwayat), DataStore (setting), MediaStoreSaver
   ├─ work/DownloadService   foreground service + antrean
   └─ ui/                    Compose: Home, Detail, Queue, History, Settings
```

Alur satu unduhan:
1. User paste link atau pakai Share dari app lain (`ACTION_SEND text/plain`).
2. `yt-dlp --dump-json --no-playlist <url>` → judul, thumbnail, durasi, daftar format.
3. User pilih: Video (kualitas) atau Audio (mp3/m4a/opus).
4. `DownloadService` menjalankan yt-dlp dengan `--newline --progress-template`, ffmpeg dipakai lewat `--ffmpeg-location`. Output ditulis ke folder cache.
5. File selesai → dipindah ke **MediaStore** (`Downloads/Unduhin`, atau `Music/` untuk audio) → muncul di galeri/player.
6. Simpan baris di Room (riwayat).

Detail engine:
- Jalankan lewat `ProcessBuilder`: `libpython.so -I yt-dlp.zip <args>`. Set `PYTHONHOME`, `LD_LIBRARY_PATH`, `TMPDIR`.
- Stdout dibaca per baris untuk progress. Batalkan dengan `process.destroy()`.
- yt-dlp disalin ke `filesDir/ytdlp/yt-dlp` saat pertama jalan. Itu file Python (data, bukan native), jadi boleh ditimpa saat update.

## 4. Fase eksekusi

### Fase 0 — Spike (1–3 hari). Gate wajib.
- [ ] Buat project Android kosong (Compose, minSdk 26, targetSdk terbaru, arm64-v8a saja dulu).
- [ ] Taruh python + ffmpeg arm64 ke `jniLibs`, aktifkan `extractNativeLibs`.
- [ ] Tombol tunggal yang menjalankan `python yt-dlp --version` dan menampilkan outputnya.
- [ ] Jalankan `yt-dlp -f bestaudio -x --audio-format mp3 <url>` di **HP fisik** (bukan emulator x86).
- **Lulus bila:** file mp3 jadi di cache app dan bisa diputar. Catat ukuran APK.

### Fase 1 — Engine (3–5 hari)
- [ ] `Engine.getInfo(url)` mengembalikan `VideoInfo` (parse JSON).
- [ ] `Engine.download(url, format, onProgress)` memakai `Flow<Progress>` (persen, kecepatan, ETA).
- [ ] Pembatalan, timeout, dan error mapping (link invalid, geo-block, perlu login, tidak ada koneksi).
- [ ] Test: unit test parser progress dan JSON dengan sampel output. Test instrumented satu unduhan pendek.
- **Lulus bila:** semua jalan lewat kode Kotlin, tanpa UI.

### Fase 2 — Penyimpanan & layanan (3–4 hari)
- [ ] `MediaStoreSaver`: pindah hasil ke MediaStore (scoped storage, tanpa izin storage di Android 10+).
- [ ] `DownloadService` foreground + notifikasi progress + tombol Batal. Minta izin `POST_NOTIFICATIONS` (Android 13+).
- [ ] Antrean: maksimal 2 unduhan paralel (setting bisa diubah).
- [ ] Room: tabel `download` (url, judul, path, status, waktu).
- **Lulus bila:** app di-background atau layar mati, unduhan tetap jalan dan file muncul di galeri.

### Fase 3 — UI (5–7 hari)
- [ ] **Home**: kolom paste link + tombol tempel dari clipboard. Daftar unduhan aktif di bawahnya.
- [ ] **Share target**: terima link dari YouTube/TikTok/IG, langsung buka Detail.
- [ ] **Detail**: thumbnail, judul, toggle Video/Audio, pilih kualitas/format, tombol Unduh.
- [ ] **Riwayat**: daftar, buka file, bagikan, hapus.
- [ ] **Pengaturan**: folder simpan, kualitas default, format audio default, tema, versi yt-dlp + tombol "Perbarui".
- [ ] Material 3, dynamic color, mode gelap. Semua teks dalam Bahasa Indonesia (siapkan `strings.xml` supaya mudah ditambah bahasa).
- **Lulus bila:** alur paste → pilih → unduh → buka file selesai tanpa membuka terminal.

### Fase 4 — Updater yt-dlp (2–3 hari)
Ini fitur penting. Situs sering berubah, jadi yt-dlp yang lama cepat rusak.
- [ ] Cek `https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest` saat app dibuka (maksimal sekali per 24 jam) dan lewat tombol manual.
- [ ] Unduh `yt-dlp` ke file sementara → **verifikasi SHA-256** dari `SHA2-256SUMS` rilis yang sama → ganti atomik (`rename`).
- [ ] Simpan versi aktif. Bila `--version` gagal setelah update, rollback ke versi bawaan di assets.
- [ ] Auto-update opsional (default: tanya dulu).
- Perhatian: update hanya mengganti skrip Python. Update python/ffmpeg butuh rilis app baru, jadi jarang terjadi.

### Fase 5 — Fitur "bukan cuma unduh" (opsional, urut prioritas)
Kerjakan satu per satu setelah v1 stabil. Jangan dikerjakan bersamaan dengan Fase 0–4.
1. [ ] Playlist: pilih item mana saja yang diunduh.
2. [ ] Metadata dan cover art ke file audio (`--embed-metadata --embed-thumbnail`).
3. [ ] Potong bagian (`--download-sections`).
4. [ ] Konversi file lokal (ffmpeg): video → mp3, kompres.
5. [ ] Subtitle.
6. [ ] Cookie login untuk konten yang butuh akun (lewat WebView, disimpan lokal).

### Fase 6 — Rilis (2–3 hari)
- [ ] Release build: R8 aktif, **ABI split** (arm64 saja dulu, arm32 bila ada permintaan), signing key disimpan aman (backup di luar repo!).
- [ ] GitHub Actions: build, sign, lalu upload APK ke Releases saat tag `v*`.
- [ ] README: cara install di Android (aktifkan "install dari sumber ini"), cara update, disclaimer legal.
- [ ] Update in-app untuk app itu sendiri: cukup tombol "Cek rilis baru" yang membuka halaman GitHub Releases. Obtainium juga bisa dipakai user.
- [ ] Ajukan ke IzzyOnDroid dulu (lebih cepat). F-Droid utama menyusul, karena mereka membangun dari source dan mungkin meminta build python/ffmpeg direproduksi.
- [ ] **Developer verification Google**: Google akan mewajibkan verifikasi developer untuk sideload (mulai bertahap sekitar 2026). Cek kebijakan terbarunya, dan apakah ada jalur gratis untuk hobbyist. Daftar bila diperlukan.

## 5. Estimasi ukuran dan waktu

- APK arm64 kira-kira **50–80 MB** (python ± 15–25 MB, ffmpeg ± 25–35 MB). Ini perkiraan, angka pasti keluar di Fase 0.
- Total sampai v1 (Fase 0–4 + 6): sekitar **3–4 minggu** paruh waktu.
- Pemeliharaan rutin: tetap sehat selama updater yt-dlp jalan. Rilis app baru hanya untuk bug, ganti versi python/ffmpeg, atau perubahan Android.

## 6. Risiko dan mitigasi

| Risiko | Mitigasi |
|---|---|
| Python/ffmpeg tidak bisa jalan di Android versi tertentu | Fase 0 di HP fisik. Uji Android 10, 13, dan 14+. |
| Android membunuh proses saat background | Foreground service + notifikasi. Arahkan user untuk mematikan optimasi baterai bila perlu. |
| YouTube memblokir/ubah sistem sehingga yt-dlp rusak | Updater (Fase 4). Tampilkan pesan jelas: "Perbarui yt-dlp". |
| Sebagian YouTube butuh JS runtime/PO token | Pantau catatan rilis yt-dlp. Mungkin perlu bundel runtime JS tambahan, yang akan menambah ukuran. Cek di Fase 0. |
| Pelanggaran ToS/hak cipta | Disclaimer di README dan di app. Dokumentasikan bahwa user bertanggung jawab atas pemakaiannya. Hanya untuk konten yang boleh diunduh. |
| Kehilangan signing key | Backup key di dua tempat. Tanpa key yang sama, user tidak bisa update app. |

## 7. Langkah pertama hari ini

1. `File > New Project` di Android Studio: Empty Activity (Compose), nama `Unduhin`, package `id.unduhin.app`.
2. Cari dan unduh build python + ffmpeg arm64 (lihat rilis `youtubedl-android`). Taruh di `jniLibs/arm64-v8a/`.
3. Kerjakan checklist Fase 0 sampai lulus. Setelah itu kabari hasilnya (ukuran APK, error yang muncul), lalu lanjut ke Fase 1.
