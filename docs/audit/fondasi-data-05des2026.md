# Fondasi data: kegagalan tulis dan hapus bertingkat (5 Des 2026)

Dasar: butir "Sisa risiko" di `audit-lapis-data-write-lock-29nov2026.md` (`save()` menelan galat; hapus bertingkat tidak atomik). William: fondasi aplikasi harus aman dan strukturnya rapi sebelum perbaikan UI/UX.

## Temuan (hasil baca `JsonFileStore.kt` dan `LocalStorage.kt`)
1. `JsonFileStore.save()` menangkap semua `Exception` dan tidak berbuat apa-apa. Seluruh fungsi tulis `LocalStorage` memakai urutan "tulis berkas, lalu ubah memori", dan hasil tulis tidak diperiksa, sehingga disk penuh atau galat I/O membuat memori dan disk berselisih tanpa jejak. Pengguna baru tahu setelah data hilang saat aplikasi dibuka ulang.
2. `flashcards.json` ditulis lewat `writeAtomic` langsung, tanpa penangkap galat (empat tempat). Galat tulis di sana dilempar ke pemanggil; pada coroutine peluncur tanpa penangan, itu menghentikan aplikasi.
3. Hapus Bab menulis enam berkas dan hapus Ruang Kerja delapan berkas, berurutan. Urutan lama menulis berkas induk (`chapters.json`, `workspaces.json`) di tengah rangkaian, sebelum chunk, flashcard, dan percakapan. Kegagalan sesudah induk tertulis meninggalkan data yatim yang tidak terlihat di layar tetapi tetap ada di disk, dan flashcard yatim pernah membuat sinkron menabrak foreign key.

## Keputusan
- Kegagalan tulis dilaporkan, bukan dilempar. `JsonFileStore.saveChecked` dan `saveValueChecked` mengembalikan true/false dan memancarkan `WriteFailure` ke `failures`; `save` lama tetap ada dan memanggil `saveChecked`, jadi 28 fungsi tulis yang lain tidak berubah.
- Memori tetap diperbarui walau berkas gagal ditulis (K-30). Menolak perubahan akan membuat suntingan lenyap di layar; dengan pesan, pengguna tahu harus mengosongkan penyimpanan.
- Hapus bertingkat: rangkaian `commit(...) && commit(...)` menulis berkas dulu, baru mengubah memori untuk langkah itu, dan berhenti di kegagalan pertama. Urutan: chunk, pesan, thread, flashcard, materi, (tugas), Bab, (Ruang Kerja). Memori dan disk tidak pernah berselisih di tengah rangkaian, dan menghapus ulang menuntaskan sisanya.
- Transaksi sungguhan (satu berkas basis data) tidak dipakai: itu perubahan format penyimpanan seluruh aplikasi dan migrasinya berisiko jauh lebih besar dari manfaatnya.
- Pemindai yatim saat startup SENGAJA tidak dibuat. Berkas induk yang rusak dikarantina lalu dibaca sebagai daftar kosong, sehingga pemindai akan menyimpulkan seluruh Bab dan Materi sebagai yatim dan menghapusnya: satu berkas kecil yang rusak akan menghapus semua data. Urutan tulis yang aman membuat pemindai tidak diperlukan.

## Perubahan
- `JsonFileStore.kt`: `WriteFailure`, `failures`, `reportFailure`, `saveChecked`, `saveValueChecked`; `save` memanggil `saveChecked`.
- `LocalStorage.kt`: `writeFailures`, pembantu `commit` dan `commitValue`, `deleteChapter` dan `deleteWorkspace` ditulis ulang urutannya, empat penulisan `flashcards.json` lewat `saveValueChecked`.
- `LocalDataSource.kt` (anggota ke-54), `AppRepository.writeFailures`, `AppViewModel.storageWriteFailures`.
- `MainActivity.kt`: pesan lewat `Toast`, dibatasi `util/NotifyThrottle.kt` (15 detik).
- Tes: `WriteFailureTest` (kegagalan disimulasikan dengan membuat direktori bernama `<berkas>.tmp`, sehingga penulisan sementara gagal tanpa bergantung pada izin berkas) dan `NotifyThrottleTest`.

## Verifikasi
Kurung biasa dan kurawal seimbang pada sembilan berkas; semua pemanggil `fileStore.save(` tetap Unit; tidak ada implementasi `LocalDataSource` lain yang perlu anggota baru (hanya `LocalStorage`). Belum dikompilasi dan tes belum dijalankan.

## Yang sengaja belum
- `chunks.json` (embedding sebagai teks JSON, ditulis ulang utuh): butuh format baru dan migrasi data pengguna; berisiko tinggi dan dampaknya performa, bukan keamanan data. Ditunda.
- Penulisan di luar `LocalStorage` (`SyncMetaStore`, ekspor) belum diperiksa untuk pola yang sama.
