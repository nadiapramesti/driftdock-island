# Kebijakan Privasi — Driftdock Island

_Terakhir diperbarui: 29 November 2026_

Driftdock Island ("aplikasi") dibuat oleh Nadia Pramesti. Kebijakan ini menjelaskan data apa yang diakses aplikasi dan apa yang dilakukan dengannya.

## Ringkasnya
- **Tidak ada akun, tidak ada iklan, tidak ada analitik, tidak ada pelacakan.**
- **Tidak ada data yang dikirim ke server mana pun.** Aplikasi tidak meminta izin internet.
- Semua pengaturan, timer, dan agenda disimpan **hanya di perangkat Anda** dan terhapus saat aplikasi di-uninstall.

## Izin yang digunakan dan alasannya

| Izin | Untuk apa |
|---|---|
| Tampil di atas aplikasi lain (`SYSTEM_ALERT_WINDOW`) | Menampilkan pil status di sekitar kamera depan, di atas aplikasi lain. Aplikasi tidak dapat membaca isi layar atau ketikan Anda. |
| Akses notifikasi (`NotificationListenerService`) | (1) Membaca sesi media yang aktif (judul lagu, artis, cover, status putar) dan mengontrol putar/jeda/lagu berikutnya. (2) Fitur opsional **Notifikasi di pil**: menampilkan sebentar nama aplikasi dan judul notifikasi (misalnya nama pengirim chat); isi pesan hanya ditampilkan jika Anda menyalakan "Tampilkan isi pesan". (3) **Edge lighting**: menyalakan pinggir layar saat notifikasi masuk. (4) **Progress download**: membaca persentase progres dari notifikasi unduhan. (5) **Telepon di pil**: menampilkan nama penelepon dari notifikasi panggilan dan meneruskan tombol angkat/tolak milik aplikasi telepon. (6) **Live ojol & navigasi**: menampilkan status dari notifikasi berjalan aplikasi transportasi, pengiriman, dan peta. (7) **Balas chat**: mengirim balasan yang Anda ketik lewat tombol "Balas" milik notifikasi itu sendiri. Semua ini hanya diproses di memori selama beberapa detik untuk ditampilkan, **tidak disimpan dan tidak dikirim** ke mana pun. Setiap fitur bisa dimatikan di Pengaturan. |
| Kirim notifikasi (`POST_NOTIFICATIONS`) | Notifikasi senyap "Pulau aktif" yang wajib untuk layanan latar depan, serta pengingat timer dan agenda. |
| Layanan latar depan (`FOREGROUND_SERVICE_SPECIAL_USE`) | Menjaga pil tetap tampil selama Anda mengaktifkannya. |
| Mulai saat booting (`RECEIVE_BOOT_COMPLETED`) | Menyalakan pil lagi setelah HP restart, jika Anda mengaktifkan opsi itu. |
| Alarm tepat waktu (`SCHEDULE_EXACT_ALARM`, opsional) | Agar timer dan pengingat agenda berbunyi tepat waktu saat layar mati. |
| Bluetooth (`BLUETOOTH_CONNECT`, opsional) | Menampilkan nama earbuds/headset yang baru tersambung (dan baterainya bila dilaporkan perangkat). Aplikasi tidak memindai atau menyambungkan perangkat. |
| Ubah setelan sistem (`WRITE_SETTINGS`, opsional) | Slider kecerahan di panel pil. |
| Senter (mode torch kamera) | Tombol senter di panel pil. Aplikasi tidak memakai kamera untuk mengambil gambar dan tidak meminta izin kamera. |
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
- **Notification access** is used to read the active media session (title, artist, artwork, playback state) and send play/pause/skip; and, for optional features the user can turn off, to briefly show an incoming notification's app and title in the pill (message text only if the user enables it), light up the screen edges, and show download progress. Notification content is processed in memory only while on screen and is never stored or transmitted.
- **Notifications, foreground service, boot, exact alarms, vibration, network state** are used to keep the pill running, restart it after reboot, ring timers and agenda reminders on time, and show a short "offline/online" cue.
- Settings, timers and agenda entries stay on the device and are deleted when the app is uninstalled.

Contact: nadiapramesti789@gmail.com
