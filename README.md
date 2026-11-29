# Driftdock Island

Versi HP dari [Driftdock](https://github.com/nadiapramesti/driftdock): pil hitam ala Dynamic Island yang nempel di sekitar kamera depan Android dan tampil di atas semua app.

- **Diam** → pil kecil ngelilingin kamera
- **Ada kejadian** → pil melebar sebentar
- **Tap** → melebar jadi panel
- **Tahan** → buka app-nya

Kotlin + Jetpack Compose · minSdk 26 · tanpa akun, tanpa tracking, semua data lokal · tanpa AccessibilityService.

## Download APK

**Paling gampang (bisa dari HP):** buka https://github.com/nadiapramesti/driftdock-island/releases/latest → download **DriftdockIsland.apk** → pasang.

Tiap push ke `main` otomatis di-build oleh GitHub Actions dan jadi Release baru. Alternatif (butuh login, dari laptop):

1. Buka tab **Actions** → klik run paling atas yang centang hijau.
2. Scroll ke **Artifacts** → download `DriftdockIsland-APK-…` (zip) → ekstrak → pasang `.apk`-nya di HP.
3. `DriftdockIsland-AAB-…` itu buat upload ke Play Console (perlu upload key, lihat `docs/PLAY_STORE.md`).

APK debug ditandatangani pakai `app/debug.keystore` yang sama tiap build, jadi update tinggal pasang di atas versi lama.

## Fitur tambahan

- Cincin kamera (timer / lagu / baterai) · shortcut senter, kamera, getar di panel · geser pil buat ganti lagu
- Animasi ngecas · edge lighting · notifikasi di pil (tap buat buka) · progress download
- Widget layar utama (lagu, timer, agenda)
- Warna ikut cover lagu · slider volume & kecerahan · stopwatch · istirahat mata 20-20-20
- Telepon masuk di pil (angkat/tolak) · live ojol & navigasi · earbuds tersambung · balas chat dari pil

## Roadmap

1. ✅ Overlay pil + posisi kamera + onboarding izin
2. ✅ Lagu yang diputar
3. ✅ Timer & pomodoro
4. ✅ Status cepat
5. ✅ Agenda
6. ✅ Pengaturan + persiapan Play Store (lihat `docs/PLAY_STORE.md`)

---
Dibuat oleh Nadia Pramesti, dibantu Claude (Anthropic) sebagai pair-programmer.
