# Panduan Pasang dan Tes per Versi

File ini menampung instruksi yang BUKAN riwayat perubahan: urutan pasang, langkah migrasi,
dan daftar tes di perangkat. Riwayat perubahan tetap ringkas di `CHANGELOG.md` (root project).
Versi terbaru di atas.

## v2.2.81 — Pecah domain Diskusi (belum dites)

Pasang: timpa file dari zip lalu build (satu file baru: `viewmodel/DiskusiController.kt`; `AppViewModel.kt` ikut berubah). Tidak ada migrasi dan tidak ada file yang perlu dihapus.

Tes (perilaku seharusnya sama persis):
1. Buka Bab A yang sudah punya riwayat Diskusi: percakapan TERAKHIR terbuka otomatis. Pindah ke Bab B: riwayat Bab A tidak sempat muncul sekilas. Bab tanpa percakapan: tampilan kosong.
2. Kirim pesan pertama di bab tanpa percakapan: thread baru muncul di riwayat dengan judul dari pesan itu, jawaban mengalir bertahap (streaming), lalu selesai.
3. Tombol stop saat jawaban mengalir: jawaban berhenti, teks yang sudah masuk tetap ada (bukan pesan "Error"). Kirim pesan berikutnya: pesan yang dibatalkan tidak ikut terbaca AI.
4. "Percakapan baru", pilih percakapan lama dari riwayat, dan hapus percakapan (yang sedang dibuka maupun bukan) bekerja.
5. Salam singkat ("Hai", "Terima kasih") dijawab tanpa menunggu pencarian materi; pertanyaan tentang isi materi tetap dijawab berdasarkan materi. Pemilih level thinking tetap kepilih setelah app dibuka ulang.

## v2.2.80 — Pecah Detail Bab, Materi, dan Ringkasan AI (belum dites)

Pasang: timpa file dari zip lalu build (dua file baru: `viewmodel/ChapterDetailController.kt` dan `viewmodel/MaterialController.kt`; `AppViewModel.kt` dan `ChapterController.kt` (komentar saja) ikut berubah). Tidak ada migrasi dan tidak ada file yang harus dihapus.

Tes (perilaku seharusnya sama persis):
1. Buka Bab A lalu Bab B: Bab B tidak sempat menampilkan isi Bab A sekilas. Buka lagi Bab A: Mind Map, Flashcard, dan riwayat Diskusi terakhir ikut berganti.
2. Tambah materi baru, lalu ubah: tersimpan. Di Diskusi, pertanyaan tentang isi materi itu dijawab berdasarkan materi (RAG terindeks).
3. Impor materi dari URL: masuk sebagai materi baru dengan struktur rapi. Pin dan hapus materi bekerja.
4. Di editor materi, aksi AI di teks terpilih (rapikan/ringkas dst.) tetap mengganti teks; kalau gagal muncul Toast pesan error.
5. Tombol Ringkas dengan AI di tab Ringkasan: loading muncul, hasil tersimpan; bab tanpa materi menampilkan "Tambahkan materi dulu."; simpan catatan/ringkasan manual langsung tampil di layar.

## v2.2.79 — Pecah domain Bab (daftar) (belum dites)

Pasang: timpa file dari zip lalu build (satu file baru: `viewmodel/ChapterController.kt`; `WorkspaceController.kt` dan `ChapterGenerationController.kt` ikut berubah). Tidak ada migrasi dan tidak ada file yang perlu dihapus.

Tes (perilaku seharusnya sama persis):
1. Buka sebuah Ruang Kerja: daftar Bab muncul sesuai urutan. Tambah Bab satu per satu (nama saja, dan dengan deskripsi).
2. Tambah Bab massal (tempel daftar, dan nomor otomatis): semua Bab masuk di akhir daftar, baris kosong dilewati.
3. Ubah nama/deskripsi Bab, lalu pindahkan Bab ke Ruang Kerja lain: muncul di Ruang Kerja tujuan, hilang dari asal.
4. Duplikat Bab: salinan "(Salinan)" muncul dengan materi dan flashcard yang sama, tidak jadi favorit. Hapus Bab: hilang.
5. Duplikat Ruang Kerja (memakai fungsi salin yang sama): isi Bab, materi, flashcard ikut tersalin. Pembuatan Bab dengan AI masih menambahkan Bab di akhir daftar.

## v2.2.78 — Pecah empat domain kecil (build sukses rev2; tes perilaku belum dilaporkan)

Pasang: timpa file dari zip lalu build (empat file baru di `viewmodel/`: `SearchController.kt`, `WorkspaceController.kt`, `EditorController.kt`, `ChapterGenerationController.kt`; dua file layar ikut berubah: `SearchScreen.kt`, `TabMateri.kt`). Tidak ada migrasi dan tidak ada file yang perlu dihapus.

Tes (perilaku seharusnya sama persis):
1. Pencarian: ketik 2 huruf atau lebih; hasil Ruang Kerja, Bab, dan Materi muncul dan bisa dibuka (hasil Materi membuka Bab-nya).
2. Ruang Kerja: tambah, ubah nama/warna, pin, hapus. "Duplikat": salinan muncul dengan akhiran "(Salinan)", berisi semua bab, materi, dan flashcard, serta tidak ikut jadi favorit.
3. Editor Materi: buka materi baru dan materi lama dari tab Materi; editor terbuka dengan isi yang benar, simpan lalu kembali: perubahan tersimpan.
4. Pembuatan Bab AI: dari topik (Ruang Kerja > buat bab dengan AI) dan dari pindaian teks: indikator loading tampil, bab muncul di akhir daftar. Mode pesawat: muncul pesan error.
5. Duplikat satu Bab (bukan Ruang Kerja) masih berjalan, karena memakai fungsi salin yang sama.

## v2.2.77 — Pecah domain Akun & Sinkronisasi (build sukses; tes perilaku belum dilaporkan)

Pasang: timpa file dari zip lalu build (satu file baru: `viewmodel/AccountSyncController.kt`). Tidak ada migrasi dan tidak ada file yang perlu dihapus.

Tes (Pengaturan > Akun; perilaku seharusnya sama persis; perlu koneksi internet):
1. Masuk dengan Google: indikator loading tampil, lalu status login berubah, dan sinkron otomatis berjalan (waktu "terakhir sinkron" terisi).
2. Tombol "Sinkron Sekarang": berjalan, waktu terakhir sinkron diperbarui. Matikan internet lalu coba: muncul pesan error, bukan crash.
3. Keluar: status kembali ke belum login.
4. Kalau punya dua akun: masuk dengan akun BERBEDA dari yang terakhir disinkron: muncul peringatan dan tombol "Pindah ke Akun Ini"; sinkron tidak berjalan otomatis sebelum dikonfirmasi. Setelah "Pindah ke Akun Ini": data akun baru tampil.

## v2.2.76 — Pecah domain Ekspor/Backup (belum dites)

Pasang: timpa file dari zip lalu build (satu file baru: `viewmodel/ExportController.kt`). Tidak ada migrasi dan tidak ada file yang perlu dihapus. Format file ekspor tidak berubah.

Tes (perilaku seharusnya sama persis):
1. Pengaturan > Ekspor Data: file .zip terbentuk dan bisa dibagikan. Lalu "Pulihkan dari file" dengan zip itu: muncul konfirmasi, data kembali, dan jumlah Ruang Kerja yang dilaporkan benar.
2. Menu Ruang Kerja > Ekspor: file .json terbentuk dan bisa dibagikan.
3. Menu Ruang Kerja > Laporan Belajar (PDF): PDF tersimpan di Documents/Ruang Kerja dan bisa dibuka.
4. Menu Bab > Ekspor: file .json terbentuk dan bisa dibagikan.
5. Pulihkan dari file yang BUKAN hasil ekspor (mis. zip lain): muncul pesan error, bukan crash.

## v2.2.75 — Pecah domain Preferensi (build sukses; tes perilaku ditunda William)

Pasang: timpa file dari zip lalu build (satu file baru: `viewmodel/PreferencesController.kt`). Tidak ada migrasi dan tidak ada file yang perlu dihapus. Pengaturan lama pengguna tetap terbaca (nama key tidak berubah), jadi TIDAK perlu hapus data aplikasi.

Tes (di Pengaturan; perilaku seharusnya sama persis):
1. Ganti tema terang/gelap dan aksen warna: berubah langsung. Tutup app sepenuhnya lalu buka lagi: pilihan masih sama.
2. Ganti bahasa: berubah dan tetap setelah app dibuka ulang.
3. Beranda: ganti tampilan grid/daftar. Setelah app dibuka ulang, pilihan tetap.
4. Hidupkan "Pengingat Harian": alarm terjadwal (notifikasi muncul sesuai jadwal; kalau perlu tes cepat, pakai cara yang biasa kamu pakai). Matikan: tidak ada notifikasi lagi.
5. Hidupkan lalu matikan "Notifikasi Saran Draft" dan "Jam Tenang": saklar mengikuti dan tetap setelah app dibuka ulang.

## v2.2.74 — Pecah domain Flashcard (build sukses; tes perilaku belum dilaporkan)

Pasang: timpa file dari zip lalu build (dua file baru: `FlashcardController.kt` dan `MindMapController.kt`; zip ini sudah mencakup v2.2.73). Tidak ada migrasi dan tidak ada file yang perlu dihapus.

Tes (perilaku seharusnya sama persis; semua di tab Flashcard sebuah Bab):
1. Bab dengan ringkasan: "Buat dengan AI". Kartu muncul dan ditambahkan di bawah kartu yang sudah ada.
2. Tambah kartu manual (depan dan belakang), lalu hapus satu kartu.
3. Tutup app sepenuhnya lalu buka Bab yang sama: kartu masih ada. Pindah ke Bab lain: kartu Bab itu yang tampil, bukan kartu Bab sebelumnya.
4. Mode pesawat lalu "Buat dengan AI": muncul pesan error di tab Flashcard. Buka Bab lain lalu kembali: pesan error hilang.

## v2.2.73 — Pecah domain Mind Map (belum dites)

Pasang: timpa file dari zip lalu build (ada satu file baru: `viewmodel/MindMapController.kt`). Tidak ada migrasi dan tidak ada file yang perlu dihapus.

Tes (perilaku seharusnya sama persis; semua di tab Mind Map sebuah Bab):
1. Bab yang sudah punya ringkasan: "Buat dengan AI". Peta muncul; indikator loading tampil lalu hilang.
2. "Dari ringkasan" (tanpa AI), lalu "Lengkapi dengan AI": kategori/hubungan terisi, label dan hierarki tidak berubah.
3. Edit manual: tambah node, ubah label/kategori, geser naik/turun, tambah dan hapus tautan, hapus node.
4. Tutup app sepenuhnya lalu buka Bab yang sama: peta masih ada (tersimpan). Pindah ke Bab lain: peta Bab itu yang tampil, bukan peta Bab sebelumnya.
5. "Hapus peta": peta hilang dan tidak muncul lagi setelah app dibuka ulang.
6. Mode pesawat lalu "Buat dengan AI": muncul pesan error, bukan crash.

## v2.2.72 — Pecah domain Jadwal (belum dites)

Pasang: timpa file dari zip lalu build (ada satu file baru: `viewmodel/ScheduleController.kt`). Tidak ada migrasi dan tidak ada file yang perlu dihapus.

Tes (perilaku seharusnya sama persis):
1. Layar Jadwal: tambah jadwal rutin (judul, jam, lokasi, pilih hari): muncul di hari yang dipilih dan di kartu "Jadwal Hari Ini" Beranda (kalau hari ini termasuk).
2. Coba simpan tanpa judul, atau tanpa memilih hari: tidak ada yang tersimpan.
3. Ubah jadwal (jam atau hari): perubahan tampil di Jadwal dan Beranda.
4. Hapus jadwal: hilang dari keduanya.
5. Tutup app sepenuhnya lalu buka lagi: jadwal masih ada (lokal).

## v2.2.71 — Saklar Fitur Lanjutan mati = selalu AI bawaan RKR (belum dites)

Pasang: timpa file dari zip lalu build. Tidak ada migrasi dan tidak ada file yang perlu dihapus.

Tes (di Pengaturan > Fitur Lanjutan; key Gemini terisi di form):
1. Saklar MATI, key tetap terisi: kirim pesan di Diskusi. Balasan mengalir bertahap (streaming = tanda lewat ai-proxy; lewat Gemini langsung balasan datang sekaligus). Ringkas satu Materi: berhasil.
2. Saklar MATI, logout, pakai fitur AI: muncul pesan "butuh masuk (login)". Sebelumnya, dengan key lama tersimpan, AI tetap jalan tanpa login.
3. Saklar HIDUP dengan key Gemini valid: Diskusi datang sekaligus (tanpa streaming), fitur AI lain berhasil tanpa login.
4. Matikan saklar lalu hidupkan lagi: form masih berisi key tadi (key tidak terhapus).
5. Materi baru yang di-embed lalu ditanya di Diskusi (saklar mati): jawaban masih memakai konteks materi.

## v2.2.70 — Pecah domain Tugas (build sukses; tes perilaku belum dilaporkan)

Pasang: timpa file dari zip lalu build. Tidak ada migrasi dan tidak ada file yang perlu dihapus.

Tes (perilaku seharusnya sama persis, semua lewat layar Jadwal kecuali dicatat):
1. Buat tugas baru dengan deadline: muncul di daftar Jadwal dan di kartu Tugas Beranda.
2. Ketuk centang tugas tiga kali: status berganti belum → proses → selesai → belum. Dari Beranda juga bisa.
3. Aktifkan "Ingatkan Aku" pada tugas berdeadline: pengingat terjadwal. Tandai selesai: pengingat dibatalkan.
4. Aktifkan "Sinkron ke Kalender" (login Google: ke Google Calendar; tanpa login: ke kalender HP). Matikan lagi: event hilang.
5. Aktifkan sinkron atau pengingat pada tugas TANPA deadline: muncul pesan "Tugas ini belum punya deadline."
6. Hapus tugas yang tersinkron: tugas hilang dan event kalendernya ikut terhapus.
7. Tandai tugas Favorit dari menu, buka tab Favorit: tugas ada di sana.

## v2.2.69 — Pecah GeminiService (build sukses; tes perilaku belum dilaporkan)

Pasang: timpa file dari zip lalu build. Tidak ada migrasi.

Setelah build sukses, hapus satu file kosong (isinya hanya komentar, tidak ada yang memanggil):
1. `app/src/main/kotlin/com/ruangkerja/companion/network/GeminiService.kt`

Tes (perilaku seharusnya sama persis; yang dicek jalur yang lewat kode baru):
1. Login, buka Diskusi, kirim pesan: balasan mengalir bertahap (streaming lewat ai-proxy). Tekan Stop di tengah jawaban: berhenti.
2. Ringkas satu Materi, buat Mind Map, dan buat Kartu: ketiganya berhasil (jalur ai-proxy non-streaming).
3. Buka Materi yang sudah di-embed dan tanya di Diskusi: jawaban masih memakai konteks materi (embedding lewat ai-proxy).
4. Logout lalu pakai fitur AI: muncul pesan "butuh masuk (login)", bukan crash.
5. Layar debug statistik AI (AiUsageDebugActivity): angka provider/perangkat/akun tampil.
6. Hanya kalau punya key sendiri: Pengaturan > Lanjutan, isi key Gemini, ulangi langkah 1 dan 2. Balasan Diskusi datang sekaligus (tanpa streaming), dan fitur lain berhasil tanpa login.

## v2.2.68 — Rename file (sudah dites William: build sukses)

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
