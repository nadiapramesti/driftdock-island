# Persiapan Play Store — Driftdock Island

Checklist dari nol sampai rilis. Urut dari atas.

## 0. Hal penting duluan
- **Akun developer pribadi baru wajib closed testing dulu:** minimal **12 penguji** ikut tes **14 hari berturut-turut** sebelum boleh rilis Production. Siapin 12 akun Gmail (temen, keluarga, grup WA Asteria Studio).
- Biaya daftar Play Console: US$25 sekali bayar.
- Package name **permanen**: `com.nadiapramesti.driftdockisland`.

## 1. Bikin upload key (sekali seumur hidup — SIMPAN BAIK-BAIK)
Di laptop Windows (cmd), butuh Java/JDK terpasang:

```cmd
keytool -genkeypair -v -keystore driftdock-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

Isi password (catat!). Lalu ubah ke base64:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("driftdock-upload.jks")) | Set-Clipboard
```

## 2. Pasang ke GitHub Secrets
Repo → **Settings → Secrets and variables → Actions → New repository secret**, bikin 4:

| Nama | Isi |
|---|---|
| `KEYSTORE_BASE64` | hasil base64 tadi (udah di clipboard) |
| `KEYSTORE_PASSWORD` | password keystore |
| `KEY_ALIAS` | `upload` |
| `KEY_PASSWORD` | password key (biasanya sama) |

Push apa aja / klik **Actions → Build APK & AAB → Run workflow**. Artifact `DriftdockIsland-AAB-…` sekarang udah ditandatangani & siap di-upload.
**Jangan pernah commit file `.jks`** (udah di-ignore).

## 3. Play Console
1. **Create app** → nama "Driftdock Island", App, Free.
2. Aktifkan **Play App Signing** (default) → upload AAB pertama di **Testing → Closed testing**.
3. Isi semua di **App content** (bagian di bawah).
4. Isi **Store listing** (bagian di bawah) + grafik.

## 4. App content — jawaban siap tempel

### Privacy policy
`https://github.com/nadiapramesti/driftdock-island/blob/main/docs/PRIVACY.md`

### Data safety
- Does your app collect or share any of the required user data types? → **No**
- Is all of the user data collected by your app encrypted in transit? → (tidak berlaku, tidak ada yang dikirim)
- Do you provide a way for users to request that their data is deleted? → Data hanya lokal; hapus dengan uninstall / hapus data aplikasi.

### Ads → **No ads**
### Target audience → 18+ (atau 13+), bukan untuk anak.
### Content rating → isi kuesioner: utilitas, tidak ada konten sensitif.

### Foreground service (FOREGROUND_SERVICE_SPECIAL_USE)
Play minta penjelasan + **link video** (upload ke YouTube unlisted / Google Drive publik, 30–60 detik: nyalain pulau → buka app lain → pil tetap tampil, tap → panel).

> **Description (EN):** Driftdock Island shows a small persistent status pill around the front camera that floats over other apps (similar to a "dynamic island"). The foreground service hosts this overlay window so it stays visible while the user uses other apps; it displays now-playing media, a live countdown timer, agenda reminders and quick status cues (volume, charging, connectivity). The user starts and stops it explicitly, and a persistent notification with a "Turn off" action is always shown. No other foreground service type fits an always-visible overlay UI.
>
> **Impact if deferred/interrupted:** the pill disappears from the screen and the core feature stops working.

### Notification listener (sensitive API, deklarasi di listing & prominent disclosure)
Sudah ada prominent disclosure di onboarding (langkah "Lagu yang diputar") sebelum user diarahkan ke setelan. Kalau reviewer nanya:

> Notification access is used to (1) discover active media sessions via MediaSessionManager.getActiveSessions() to show the current track and play/pause/skip controls, and (2) for optional, user-toggleable features: briefly show an incoming notification's app name and title in the overlay pill (message text only if the user opts in), light the screen edges, and display download progress. Notification data is processed in memory only while displayed; nothing is stored or transmitted, and the app has no internet permission.

### Display over other apps (SYSTEM_ALERT_WINDOW)
Tidak ada form khusus, tapi sebut di deskripsi bahwa fitur inti adalah overlay.

### Exact alarms (SCHEDULE_EXACT_ALARM)
Opsional & diminta user lewat setelan; tidak perlu form (yang butuh form itu `USE_EXACT_ALARM`, kita nggak pakai).

## 5. Store listing

**App name:** Driftdock Island

**Short description (ID, ≤80):**
Pil ala Dynamic Island di kamera: lagu, timer, agenda & status cepat.

**Short description (EN, ≤80):**
A dynamic-island pill around your camera: music, timers, agenda & status.

**Full description (ID):**
```
Driftdock Island ngubah lubang kamera HP kamu jadi pil hitam yang hidup — versi HP dari Driftdock buat Windows.

• Lagu yang diputar — judul, artis & cover dari Spotify, YouTube Music, YouTube, dan pemutar lain. Equalizer goyang di pil, tap buat prev/play/next & progress.
• Timer & pomodoro — timer cepat 5/10/15 menit, fokus 25 menit otomatis lanjut istirahat 5 menit. Hitung mundurnya tampil live di pil.
• Agenda — kalender lokal buat meeting, payout, renewal. Bisa diulang mingguan/bulanan/tahunan. Diingetin 10 menit sebelum & pas mulai.
• Status cepat — volume, charger, baterai lemah, internet putus/nyambung, mode dering.
• Cincin kamera — lingkaran tipis di sekeliling lensa: sisa timer, progress lagu, atau baterai.
• Notifikasi di pil + edge lighting — chat masuk muncul di pil, pinggir layar nyala.
• Animasi ngecas, progress download di pil, shortcut senter/kamera/getar, geser pil buat ganti lagu.
• Widget layar utama — lagu, timer & agenda.
• Pas sama kamera HP kamu — posisi & ukuran bisa digeser, warna aksen bisa diganti.
• Sembunyi otomatis pas game/video fullscreen.

Gestur: diam = pil kecil, ada kejadian = melebar sebentar, tap = panel, tahan = buka app-nya.

Privasi: tanpa akun, tanpa iklan, tanpa pelacakan, tanpa internet. Semua data cuma di HP kamu.

Izin "tampil di atas aplikasi lain" dipakai buat nampilin pil. Akses notifikasi cuma dipakai buat baca lagu yang lagi diputar.
```

**Full description (EN):**
```
Driftdock Island turns your front camera cutout into a living black pill — the phone edition of Driftdock for Windows.

• Now playing — title, artist and artwork from Spotify, YouTube Music, YouTube and other players, with a tiny equalizer. Tap for prev/play/next and progress.
• Timers & pomodoro — quick 5/10/15-minute timers, 25-minute focus that rolls into a 5-minute break. Live countdown right in the pill.
• Agenda — a simple local calendar for meetings, payouts and renewals, repeating weekly/monthly/yearly. Reminders 10 minutes before and at start.
• Quick status — volume, charging, low battery, connectivity, ringer mode.
• Fits your camera — nudge position and size, pick an accent colour.
• Hides automatically during fullscreen games and videos.

Privacy: no account, no ads, no tracking, no internet. Everything stays on your phone.
```

**Kategori:** Personalization (atau Tools) · **Tag:** Customization

## 6. Grafik yang perlu disiapin
- Icon 512×512 PNG (pakai `app-icon` Driftdock versi pulau).
- Feature graphic 1024×500.
- Minimal 2 screenshot HP (disarankan 4–8): onboarding, home, pil lagu, panel, timer, agenda, pengaturan.

## 7. Rilis
Closed testing 14 hari (12 penguji aktif) → **Apply for production** → isi pertanyaan soal pengujian → rilis.
