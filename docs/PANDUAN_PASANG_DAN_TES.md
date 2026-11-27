# Panduan Pasang dan Tes per Versi

File ini menampung instruksi yang BUKAN riwayat perubahan: urutan pasang, langkah migrasi,
dan daftar tes di perangkat. Riwayat perubahan tetap ringkas di `CHANGELOG.md` (root project).
Versi terbaru di atas.

## v2.2.68 — Rename file (belum dites)

Pasang: timpa file dari zip lalu build. Tidak ada migrasi.

Setelah build sukses, hapus tiga file kosong dari project (isinya hanya komentar, tidak ada yang memanggil):
1. `app/src/main/kotlin/com/ruangkerja/companion/network/CalendarService.kt`
2. `app/src/main/kotlin/com/ruangkerja/companion/util/ChapterNamer.kt`
3. `app/src/main/kotlin/com/ruangkerja/companion/ui/screens/TaskScreen.kt`

Tes: karena tidak ada perubahan perilaku, cukup pastikan build sukses dan tiga alur ini masih jalan: tambah Tugas dengan "Sinkron ke Kalender" (kalender perangkat), pindahkan draft ke Ruang Kerja (nama Bab usulan muncul), dan judul draft di drawer tampil seperti biasa.

## v2.2.67 — Favorit (sudah dites William: jalan)

Pasang: tidak ada migrasi database. Timpa file dari zip, build, pasang.

Tes di perangkat:
1. Beranda → menu titik tiga kartu Ruang Kerja → "Tambah ke Favorit" → buka Beranda → Favorit: Ruang Kerja itu muncul.
2. Ulangi untuk Bab (menu kartu bab), Tugas (menu baris tugas di Jadwal), Draft (menu titik tiga di drawer).
3. Materi: tahan lama satu atau beberapa materi → ikon hati di bilah atas → muncul di Favorit.
4. Sinkron, lalu cek Favorit lagi: tandanya harus tetap ada (Ruang Kerja, Bab, Materi, Tugas, Draft).
5. Edit isi draft favorit lalu simpan, edit materi favorit lalu simpan: tandanya harus tetap ada.
6. Duplikat Ruang Kerja/Bab favorit: salinannya tidak ikut favorit.
7. Di layar Favorit, ikon hati melepas favorit seperti biasa.

Catatan: status favorit hanya tersimpan di perangkat ini, tidak ikut sinkron antar-perangkat.

## v2.2.66 — Pindai draft lama (sudah dites William: aman)

Pasang: tidak ada migrasi. Efek yang diharapkan: draft lama yang cocok nama Ruang Kerja muncul sebagai saran di Notifikasi; pop-up maksimal satu per app dibuka.

## v2.2.65 — Judul draft ikut sinkron (sudah dites William: aman)

Pasang: migrasi `supabase/migrations/20261127_drafts_title.sql` harus jalan SEBELUM app dipasang (sudah dijalankan ke Supabase RKR pada 27 Nov 2026). Tanpa kolom `title`, sinkron gagal; tidak ada data yang rusak dan aman diulang.
