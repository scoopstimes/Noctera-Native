# LYYT'ZY Music — Android (Kotlin + Jetpack Compose)

Hasil port dari versi web `lyytzy-music` (HTML/CSS/JS) ke aplikasi Android native.

**Lisensi: GPL-3.0** (lihat `LICENSE`). Proyek ini memakai [innertubex](https://github.com/MetrolistGroup/innertubex) (GPL-3.0) dan merujuk pada cara kerja [Metrolist](https://github.com/MetrolistGroup/Metrolist) (GPL-3.0); karena itu seluruh app wajib dirilis dengan lisensi yang sama beserta source-nya.

## Build APK

**Android Studio (paling mudah):** File → Open folder ini → tunggu Gradle sync →
Build → Build APK(s). Hasil: `app/build/outputs/apk/debug/app-debug.apk`.
(Studio akan membuat Gradle wrapper otomatis.)

**Tanpa Android Studio:** push folder ini ke GitHub, workflow `.github/workflows/build-apk.yml`
membangun APK dan menyimpannya di tab Actions → Artifacts.

**CLI** (JDK 17+ + Android SDK + Gradle 9.8.2): `gradle :app:assembleDebug`

## Peta dari web ke Kotlin

| Web | Android |
|---|---|
| `js/api.js` (katalog + stream) | `data/Api.kt` (fasad), `data/YtMusic.kt` (InnerTube via innertubex), `data/PipedApi.kt` (cadangan), `data/Item.kt` |
| `js/library.js` (localStorage) | `data/Library.kt` (SharedPreferences, skema JSON sama) |
| `js/player.js` (antrean, shuffle, repeat) | `player/Player.kt` (Media3 ExoPlayer), `player/QueuePlayer.kt` |
| lirik LRCLIB | `data/Lyrics.kt`, `ui/PlayerUi.kt` (LyricsSheet) |
| keep-alive AudioContext + MediaSession | `player/PlaybackService.kt` (Media3 MediaSessionService: notifikasi, layar kunci, background) |
| `js/app.js` halaman & menu | `ui/Screens.kt`, `ui/Detail.kt`, `ui/SearchScreen.kt`, `ui/App.kt` |
| `components.js` | `ui/Components.kt` |
| CSS monokrom gelap | `ui/Theme.kt` |

## Profil & Pengaturan

- **Profil** (`ui/ProfileScreen.kt`): foto dengan cincin berputar, status sinkron, statistik (favorit, playlist, riwayat), dan pintasan akun.
- **Pengaturan** (`ui/SettingsScreen.kt`, rute `settings` dan `settings/{akun|pemutaran|tampilan|data|tentang}`): akun & keamanan (ganti foto, ubah password, keluar), pemutaran (telepon, headset, kualitas audio, waktu tidur), tampilan & animasi (kurangi gerakan, cover berputar, getaran), sinkronisasi & data, tentang.
- Preferensi perangkat disimpan di `data/Settings.kt`; komponen UI bersama ada di `ui/SettingsKit.kt`.

## Struktur untuk pengembangan fitur

- State global di singleton `Player` / `Library` (StateFlow) → mudah dipindah ke ViewModel/Hilt/Room kelak.
- `Actions` (CompositionLocal) menyatukan navigasi, putar, menu, dialog, toast.
- Tambah layar: buat composable di `ui/`, daftarkan `composable("rute")` di `App.kt`.
- Instans Piped sendiri: set `Api.customBase = "https://..."` (mis. di `MainActivity.onCreate`).

## Catatan / keterbatasan

- Belum pernah dikompilasi di lingkungan penulis (tanpa Android SDK). Kalau ada error compile atau versi
  dependency yang tidak ketemu, kirim lognya.
- Pemutaran memakai Media3 ExoPlayer. Katalog dan URL audio diambil lewat **innertubex** (InnerTube: pemilihan klien
  otomatis, dekripsi cipher). Bila gagal, otomatis jatuh ke server Piped publik.
- Aliran SABR dimatikan (hanya direct/HLS) dan belum ada PoToken; sebagian lagu mungkin gagal diputar.
  Metrolist memakai PoToken lewat WebView BotGuard + SABR — bisa ditambahkan nanti (`TokenProvider`).
- Hasil pencarian: Lagu/Album/Artis/Playlist dari YouTube Music. Halaman artis baru menampilkan lagu populer (belum album).
- Pemakaian stream langsung berada di luar ketentuan layanan YouTube; tanggung jawab ada pada pengguna/pengembang.
- Toolchain mengikuti Metrolist (Gradle 9.8.2, AGP 9.5.1, Kotlin 2.4.21, JDK 17+) karena innertubex dikompilasi dengan itu.
- Slider volume internal dihapus; pakai tombol volume HP.
- Server Piped publik sering mati; app merotasi 4 server. Untuk stabil, host instans sendiri.
- Font Outfit belum disertakan (pakai font sistem). APK release ditandatangani debug key — buat keystore sendiri untuk rilis.

## Font

Antarmuka memakai font **Outfit** (SIL Open Font License 1.1, lihat `OFL-Outfit.txt`), disertakan di `app/src/main/res/font/outfit.ttf`.
