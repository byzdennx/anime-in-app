# Anime-in v2 (Extended / Professional)

**Developer:** EpannXD  
**GitHub:** `byzdennx/anime-in-app`  
**Package / Application ID:** `com.epannxd.animein` (`minSdk = 24`, `targetSdk = 35`)

Anime-in adalah aplikasi streaming anime Android berbasis **Kotlin + Jetpack Compose** dengan arsitektur **MVVM + Clean Architecture**, empat tema runtime berkarakter, proteksi **AdGuard Engine** di layer jaringan, fitur sosial real-time berbasis **Firebase**, **Picture-in-Picture + Miniplayer**, **Gerbang Usia 17+**, serta **GitHub Releases Self-Updater** terverifikasi SHA-256.

---

## Arsitektur & Fitur Utama

### 1. Desain "Anti-AI-Slop" & 4 Tema Runtime
- **Vintage Glass**: Kertas krem hangat, tinta espresso, dan kaca buram cetak klasik.
- **Liquid Glass**: Refraksi cair modern dengan mesh teal-biru.
- **Comic Style**: Halftone cetak komik dan outline tegas.
- **Mono Ink**: Monokrom ala halaman manga (juga dipakai eksklusif pada Dashboard Admin).
- Copywriting berbahasa Indonesia manusiawi, tanpa emoji sebagai ikon, dan poster anime dengan rasio `2:3` seragam (`Size.ORIGINAL`, `FilterQuality.High`).

### 2. Multi-Source Streaming & AdGuard Engine
- **4 Sumber Publik**: Samehadaku, Kuronime, Mirainime, Otakudesu dengan **Auto-Fallback** otomatis saat server utama gagal.
- **Sumber 17+ Opsional (NekoPoi)**: Tersembunyi dan diblokir secara ketat oleh `AgeGate` & `AnimeRepositoryImpl` hingga pengguna terverifikasi `>= 17` tahun dan membukanya di Pengaturan.
- **AdGuard Engine**: Memblokir request iklan/tracker langsung di OkHttp interceptor lengkap dengan penghitung sesi.

### 3. Autentikasi & Fitur Sosial Firebase
- **Google Sign-In (Credential Manager API)**: Mendukung auto-login persisten dan **Mode Tamu** opsional untuk eksplorasi katalog.
- **Ruang Publik (`publicChat`)**: Chat teks real-time dengan reply, `@mention`, reaksi cepat, share kartu anime, rate-limit 2 detik, dan pelaporan moderasi.
- **Follow Mutual & DM (`follows` + `dmThreads`)**: Thread DM otomatis terbuka ketika dua pengguna saling follow, lengkap dengan indikator mengetik, status baca, dan mute per-thread maupun global.
- **Notifikasi & Changelog**: 4 channel notifikasi (`Episode Baru`, `Anime Baru`, `DM Masuk`, `Changelog & System`), pengecekan episode berkala via `WorkManager`, FCM, dan modal `"What's New"`.

### 4. Media, PiP, Miniplayer & Deep Links
- **Shared `PlaybackManager` + `MediaSession`**: Audio & video tetap lanjut saat layar diminimalkan ke `GlassMiniplayer`.
- **Picture-in-Picture**: Mendukung `setAutoEnterEnabled` (Android 12+) dan `onUserLeaveHint` (Android 8–11).
- **Deep Links**: `animein://watch/{source}/{slug}/{ep}`, `animein://anime/{source}/{slug}`, `animein://dm/{threadId}`, `animein://profile/{uid}`, `animein://chat`.

### 5. Keamanan & Privasi
- **Android Keystore AES-256-GCM**: Enkripsi tanggal lahir dan hash PIN 17+ (`SHA-256` bersalt) di DataStore.
- **Certificate Pinning**: Pinning Root CA pada `OkHttpClient`.
- **Anti-Screenshot Player**: Opsi `FLAG_SECURE` di Pengaturan untuk menyinkronkan flag keamanan window.
- **Sanitasi Chat & Profanity Filter**: Pembersihan karakter kontrol/HTML + `assets/profanity.txt`.
- **Firestore Zero-Trust Security Rules & Cloud Functions**: Validasi kepemilikan, klaim admin, mutual DM, serta audit log admin (`firestore.rules`, `firestore.test.js`, `functions/src/index.ts`).

### 6. GitHub Releases Updater & Otomasi Rilis
- Pemeriksaan rilis otomatis via `https://api.github.com/repos/byzdennx/anime-in-app/releases/latest` (cache 1 jam) dengan perbandingan SemVer.
- Mengunduh `.apk` dan `.sha256`, memverifikasi hash **SHA-256 secara ketat** sebelum membuka installer `FileProvider`.
- Skrip otomatisasi di root repo: `bump-version.sh`, `release.sh`, dan `.github/workflows/release.yml`.

---

## Struktur Modul Penting
- `app/src/main/java/com/epannxd/animein/domain/` — Model domain & kontrak `AnimeRepository`.
- `app/src/main/java/com/epannxd/animein/data/` — Retrofit API, Room DAO, DataStore terenkripsi, `AuthRepository`, `SocialRepository`, `SecurityHelper`, `GitHubUpdateManager`, `EpisodeCheckWorker`.
- `app/src/main/java/com/epannxd/animein/ui/` — Theme tokens, komponen kaca vintage, player + `PlaybackManager`, layar auth/sosial/admin/pengaturan, dan `AnimeInApp` navigation host.
- `firestore.rules` & `firestore.test.js` — Aturan keamanan zero-trust & unit test emulator Firestore.
- `functions/src/index.ts` — Cloud Functions (mutual follow DM, notifikasi FCM, verifikasi usia server, aksi admin).
