# OCP: CrudStore dan daftar langkah sinkron (5 Des 2026)

Dasar: `audit-solid-ulang-dan-lisensi-29nov2026.md` (O "cukup") dan rencana K-22. ISP, DIP, dan SRP sudah selesai; ini langkah OCP terakhir. Perilaku tidak berubah.

## Masalah
- `LocalStorage` (476 baris) menulis pola yang sama untuk tiap entitas: baca daftar dari `StateFlow`, hitung daftar baru, tulis berkas, isi `StateFlow`. Ada ±35 salinan (tambah, ganti, hapus untuk 10 daftar). Menambah entitas berarti menyalin ±15 baris, dan kesalahan kecil di satu salinan (mis. lupa menghapus duplikat id) tidak terlihat.
- `SyncManager` (294 baris) punya `pushX` dan `pullX` per entitas (11 fungsi hampir identik), dua daftar panggilan di `syncNow()`, dan `tableAndIdColumnFor` untuk tombstone. Menambah entitas berarti mengubah empat tempat.

## Hasil
### `CrudStore<T>` (`data/db/CrudStore.kt`, 81 baris)
Operasi: `insertReplacing`, `append`, `replace`, `update(id, transform)`, `upsert(item, persist)`, `remove`, `replaceAll`, `clear`. Tiap operasi sama dengan salinan lama yang digantikannya:

| Entitas | Tambah | Ubah | Hapus |
|---|---|---|---|
| Ruang Kerja, Bab, utas Diskusi | `insertReplacing` (buang id sama) | `replace` / `update` | `remove` |
| Materi | `append` | `upsert` (tambah bila belum ada) | `remove` + `replaceAll` chunk |
| Tugas, Jadwal, Draf, Saran | `append` | `replace` | `remove` |
| Pesan Diskusi | `append` | `upsert(persist)` | lewat hapus utas |
| Chunk | `replaceAll` | | |

`CrudStore` tidak memegang kunci dan tidak menunggu pemuatan awal: `LocalStorage` tetap membungkus tiap panggilan dengan `mutate { ready(); ... }`, jadi kunci tulis (v2.2.83) dan gerbang pemuatan tidak berubah. Penulis berkas disuntik sebagai lambda (`fileStore.saveChecked`), sehingga kegagalan tulis tetap dilaporkan lewat `JsonFileStore.failures` dan tetap tidak membatalkan pembaruan memori (K-30).

### `SyncStep` (`data/sync/SyncSteps.kt`, 163 baris)
Antarmuka `SyncStep` (entitas, tabel, kolom id, `push`, `pull`). `standardSyncStep<L, R>` membangun langkah untuk lima entitas berbentuk standar; `FlashcardSyncStep` menampung flashcard (tanpa `updatedAt`, dilacak lewat `SyncMeta`). `syncSteps()` mengembalikan daftar dengan urutan lama (Ruang Kerja, Bab, Materi, flashcard, Tugas, Draf). `SyncManager` (294 → 171 baris) mengulang daftar itu untuk push dan pull, dan memakainya untuk memetakan tombstone.

## Yang sengaja tidak digeneralkan
- `deleteChapter` dan `deleteWorkspace`: urutan anak-dulu-induk-terakhir dengan berhenti di kegagalan pertama adalah aturan bisnis (K-30), tetap memakai `commit`/`commitValue`.
- `flashcards.json` (peta per Bab, bukan daftar) dan `chunks.json` (redesain ditunda).
- `SyncLocalStore.applyRemote...` tetap satu pasang per entitas di antarmuka; menggeneralkannya mengubah kontrak `AppRepository` dan tidak memberi manfaat setara.

## Verifikasi
- Kurung biasa dan kurawal seimbang di semua berkas yang disentuh; tidak ada lagi `fileStore.save(` di `LocalStorage` selain komentar.
- Tiap fungsi CRUD dibandingkan satu per satu dengan versi sebelumnya (urutan tulis dan memori, aturan duplikat id, `persist = false`, urutan `wipeAllLocalData`).
- Tes baru: `CrudStoreTest` (11) dan `SyncStepsTest` (3). `LocalStorageTest` dan `WriteFailureTest` yang sudah ada menjaga perilaku `LocalStorage` setelah perubahan.
- Belum dikompilasi. Titik paling berisiko: `standardSyncStep` (fungsi inline dengan tipe reified `R` di dalam objek anonim) memakai `upsert` dan `decodeList` Postgrest persis seperti kode lama, tetapi belum pernah dikompilasi dan kode sinkron tidak dapat diuji tanpa akun; PANDUAN memuat tes sinkron manual.
