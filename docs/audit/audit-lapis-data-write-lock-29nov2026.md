# Audit & perbaikan lapis data — kunci tulis LocalStorage (v2.2.83, 29 Nov 2026)

Status: kode ditulis, BELUM dikompilasi/diuji di Android (sandbox tanpa compiler). Zip: companion-v2.2.83-20261129.zip (versionCode 70).

## Mengapa ini risiko terbesar
RKR menyimpan semua data pengguna (Ruang Kerja, Bab, Materi, Diskusi, Tugas, Jadwal, Draft, Flashcard) sebagai file JSON lewat `LocalStorage` + `JsonFileStore`. Tiga kelemahan di lapis ini bisa menghilangkan data pengguna tanpa pesan apa pun, berbeda dari kelemahan SOLID lain yang hanya membuat kode sulit dirawat.

| # | Temuan | Dampak | Status |
|---|---|---|---|
| 1 | Tidak ada kunci tulis di `LocalStorage`: fungsi tulis berjalan paralel di `Dispatchers.IO`, tiap fungsi membaca state, mengubah, lalu menulis file | Dua penulisan yang tumpang tindih (mis. streaming Diskusi menyimpan pesan sementara pengguna mengedit materi) bisa saling menimpa; salah satu perubahan hilang. File `.tmp` yang sama juga dipakai bersama | DIPERBAIKI di v2.2.83 |
| 2 | `JsonFileStore.save()` menelan semua Exception (`catch (_: Exception) {}`) | Disk penuh / gagal tulis tidak diketahui pengguna; data di memori terlihat ada, hilang setelah app ditutup | BELUM — butuh keputusan tampilan peringatan |
| 3 | Hapus bertingkat (Ruang Kerja → Bab → Materi → ...) tidak atomik: tiap tahap menulis file sendiri | App mati di tengah hapus menyisakan data yatim | BELUM |

## Perubahan v2.2.83
- `LocalStorage.kt`: tambah `private val writeLock = Mutex()` dan helper `private suspend fun <T> mutate(block: suspend () -> T): T = withContext(Dispatchers.IO) { writeLock.withLock { block() } }`.
- 28 fungsi tulis diganti dari `= withContext(Dispatchers.IO) {` menjadi `= mutate {`: insert/update/delete untuk Workspace, Chapter, Material, ChatThread, ChatMessage, Task, ScheduleEntry, Draft, Suggestion; plus `replaceChunksForMaterial`, `touchChatThread`, `saveFlashcards`, `wipeAllLocalData`.
- Diperiksa: tidak ada fungsi `mutate` yang memanggil fungsi `mutate` lain (Mutex Kotlin tidak reentrant, akan buntu), tidak ada `return@withContext` tersisa, kurung seimbang.
- Pembacaan tidak dikunci (StateFlow sudah aman dibaca).
- Tes baru `LocalStorageTest`: 60 `insertWorkspace` serentak lewat `Dispatchers.Default` + `async/awaitAll`; assert 60 di memori, 60 setelah memuat ulang `LocalStorage` baru, dan tidak ada `workspaces.json.tmp` tersisa. Belum dijalankan.

## Cara tes (untuk William)
1. Pakai app biasa; tutup paksa lalu buka; data harus utuh.
2. Kirim pesan Diskusi, saat jawaban mengalir ubah materi/tambah Tugas; semuanya tersimpan.
3. Opsional: `./gradlew test` — tes baru harus lulus.

## Sisa urutan risiko
2. Kepatuhan rilis: berkas LICENSE + layar lisensi OSS, pengungkapan Data Safety untuk ML Kit, `androidx.credentials` 1.7.0-alpha03, buang `datastore-preferences` yang tak terpakai, `minifyEnabled false`.
3. DIP lapis data: interface di atas AppRepository/LocalStorage, satu OkHttpClient bersama, composition root.
4. ISP UI: persempit parameter `vm: AppViewModel` mulai dari layar kecil.
5. Pecah file UI besar.
6. Penyatuan Block/DraftBlock, paket mindmap/.
Tambahan: surfacing kegagalan `save()` (butuh keputusan UI), atomisitas hapus bertingkat.
