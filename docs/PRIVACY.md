# Kebijakan Privasi — Driftdock Island

_Terakhir diperbarui: 28 November 2026_

Driftdock Island ("aplikasi") dibuat oleh Nadia Pramesti. Kebijakan ini menjelaskan data apa yang diakses aplikasi dan apa yang dilakukan dengannya.

## Ringkasnya
- **Tidak ada akun, tidak ada iklan, tidak ada analitik, tidak ada pelacakan.**
- **Tidak ada data yang dikirim ke server mana pun.** Aplikasi tidak meminta izin internet.
- Semua pengaturan, timer, dan agenda disimpan **hanya di perangkat Anda** dan terhapus saat aplikasi di-uninstall.

## Izin yang digunakan dan alasannya

| Izin | Untuk apa |
|---|---|
| Tampil di atas aplikasi lain (`SYSTEM_ALERT_WINDOW`) | Menampilkan pil status di sekitar kamera depan, di atas aplikasi lain. Aplikasi tidak dapat membaca isi layar atau ketikan Anda. |
| Akses notifikasi (`NotificationListenerService`) | Hanya untuk membaca sesi media yang sedang aktif (judul lagu, artis, cover, status putar) dan mengontrol putar/jeda/lagu berikutnya. Isi notifikasi lain **tidak dibaca, disimpan, maupun dikirim**. |
| Kirim notifikasi (`POST_NOTIFICATIONS`) | Notifikasi senyap "Pulau aktif" yang wajib untuk layanan latar depan, serta pengingat timer dan agenda. |
| Layanan latar depan (`FOREGROUND_SERVICE_SPECIAL_USE`) | Menjaga pil tetap tampil selama Anda mengaktifkannya. |
| Mulai saat booting (`RECEIVE_BOOT_COMPLETED`) | Menyalakan pil lagi setelah HP restart, jika Anda mengaktifkan opsi itu. |
| Alarm tepat waktu (`SCHEDULE_EXACT_ALARM`, opsional) | Agar timer dan pengingat agenda berbunyi tepat waktu saat layar mati. |
| Getar (`VIBRATE`) | Getaran saat timer selesai / agenda dimulai. |
| Status jaringan (`ACCESS_NETWORK_STATE`) | Menampilkan pemberitahuan singkat saat internet terputus/tersambung. Aplikasi tidak menggunakan internet. |

## Data yang disimpan di perangkat
- Pengaturan tampilan (posisi, ukuran, warna aksen, fitur aktif).
- Timer yang sedang berjalan.
- Agenda yang Anda buat (judul, jenis, tanggal, jam, pengulangan).

Data ini tidak dicadangkan ke cloud oleh aplikasi (`allowBackup` dinonaktifkan) dan tidak dibagikan ke pihak ketiga.

## Anak-anak
Aplikasi tidak ditujukan khusus untuk anak-anak dan tidak mengumpulkan data pribadi dari siapa pun.

## Perubahan
Jika kebijakan ini berubah, versi terbaru akan dipublikasikan di halaman ini.

## Kontak
Nadia Pramesti — nadiapramesti789@gmail.com

---

# Privacy Policy — Driftdock Island (English)

Driftdock Island does **not** collect, store on any server, or share any personal data. There are no accounts, ads, analytics or trackers, and the app does not request internet access.

- **Display over other apps** is used only to draw the status pill around the front camera.
- **Notification access** is used only to read the currently active media session (track title, artist, artwork, playback state) and to send play/pause/skip commands. Other notification content is never read, stored or transmitted.
- **Notifications, foreground service, boot, exact alarms, vibration, network state** are used to keep the pill running, restart it after reboot, ring timers and agenda reminders on time, and show a short "offline/online" cue.
- Settings, timers and agenda entries stay on the device and are deleted when the app is uninstalled.

Contact: nadiapramesti789@gmail.com
