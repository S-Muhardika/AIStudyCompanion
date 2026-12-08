# Persiapan verifikasi OAuth Google (scope Kalender)

Disusun 7 Desember 2026 (v2.2.117). Ini bahan kerja untuk pemilik proyek; pengajuan verifikasi dilakukan di Google Cloud Console dan tidak dapat dikerjakan dari kode. Hal yang tidak dapat dipastikan dari sini ditandai **[cek]**.

## 1. Apa yang perlu diverifikasi
- Masuk dengan Google memakai scope dasar (email, profil, OpenID). Scope dasar **tidak** perlu verifikasi.
- Fitur sinkron Tugas ke Google Kalender meminta `https://www.googleapis.com/auth/calendar.events`. Scope ini tergolong **sensitif**, jadi aplikasi yang dipakai publik harus lolos verifikasi Google.
- Selama layar persetujuan berstatus *Testing*, hanya pengguna uji (maksimal 100) yang dapat memberi izin Kalender, dan otorisasinya kedaluwarsa tiap 7 hari **[cek]**. Itu cukup untuk pengujian pribadi, tidak untuk rilis publik.

## 2. Pilihan jalan
| Pilihan | Akibat |
|---|---|
| A. Ajukan verifikasi `calendar.events` | Fitur Kalender Google tersedia untuk semua pengguna. Butuh halaman privasi di domain yang terverifikasi, video demo, dan waktu tunggu tinjauan (hari sampai minggu). |
| B. Rilis publik dulu tanpa Kalender Google | Sembunyikan tombol sinkron Kalender Google; Kalender perangkat (izin Android) tetap jalan dan tidak perlu verifikasi. Ajukan verifikasi menyusul. Perlu perubahan kecil di aplikasi (belum dikerjakan). |

## 3. Isian layar persetujuan (OAuth consent screen)
- Nama aplikasi: Ruang Kerja Ringkas
- Email dukungan pengguna dan kontak pengembang: satriomuhardika211@gmail.com
- Halaman beranda aplikasi: `https://s-muhardika.github.io/AIStudyCompanion/`
- Kebijakan privasi: `https://s-muhardika.github.io/AIStudyCompanion/privasi.html`
- Domain resmi (authorized domains): **[cek]** `github.io` adalah akhiran publik, dan Google dapat menolaknya sebagai domain resmi atau meminta bukti kepemilikan domain. Jalan yang paling aman bila ditolak: beli domain sendiri (mis. `ruangkerja.my.id`), arahkan ke GitHub Pages (CNAME), verifikasi di Google Search Console, lalu ganti alamat di `LegalLinks.kt`, Play Console, dan dokumen ini.
- Scope: `.../auth/calendar.events` (bersama scope dasar).

## 4. Penjelasan penggunaan scope (isi di formulir verifikasi, bahasa Inggris)
> Ruang Kerja Ringkas is a study-planning app. When a user adds a task with a deadline and explicitly turns on "sync to Google Calendar", the app creates one event for that task in the user's primary calendar (starting at 09:00 on the deadline date), and deletes that event if the user deletes the task or removes its calendar sync. The `calendar.events` scope is the narrowest scope that allows creating and deleting events; the app does not read, list, or modify any other events, and does not request access to calendars themselves. The access token is obtained on the device through Google Play services at the moment the user triggers the action and is never sent to or stored on our servers. Event data (title, description, date) comes only from the task the user chose to sync.

Catatan jujur untuk pemeriksa internal: kode memakai `POST .../events` dan `DELETE .../events/{id}` (lihat `GoogleCalendarService.kt`). Tidak ada pembacaan daftar event.

## 5. Video demo (diminta Google; unggah ke YouTube sebagai *unlisted*)
Rekam layar di HP, satu video tanpa potongan, berisi:
1. Layar persetujuan OAuth muncul memperlihatkan nama aplikasi dan scope yang diminta (ID klien OAuth terlihat bila memungkinkan).
2. Pengguna menyetujui.
3. Membuat Tugas dengan tenggat dan menyalakan sinkron Kalender; membuka Google Kalender dan menunjukkan event yang terbentuk.
4. Menghapus Tugas; menunjukkan event hilang.
5. Membuka Pengaturan > Data & Privasi > Kebijakan Privasi.
Narasi atau teks dalam bahasa Inggris.

## 6. Daftar periksa sebelum mengajukan
- [ ] GitHub Pages aktif (Settings > Pages > Source: branch `main`, folder `/docs`) dan kedua halaman terbuka tanpa login.
- [ ] Alamat di layar persetujuan sama persis dengan alamat di Play Console dan di `LegalLinks.kt`.
- [ ] Kebijakan privasi memuat pernyataan Limited Use (sudah ada di bagian *English summary* halaman privasi).
- [ ] Layar persetujuan diubah dari *Testing* ke *In production* saat mengajukan.
- [ ] Video demo siap dan tautannya disalin ke formulir.
