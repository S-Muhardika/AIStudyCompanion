# Audit domain Bab (daftar) di AppViewModel (29 Nov 2026)

Domain kesebelas yang dipecah dari `AppViewModel`; dikirim sebagai companion-v2.2.79-20261129. Urutan dipilih Claude (William 29 Nov 10:36: "ikut saran mu aja"). `AppViewModel` 911 → 864 baris.

## Isi domain
Bagian "Chapters": `_wsId` + `selectWorkspace`, `chapters` (flatMapLatest dari `_wsId`), `addChapter`, `deleteChapter`, `insertChaptersBulk` (suspend), `addChaptersBulk`, `updateChapterInfo`, `moveChapter`, `copyChapterDeep` (suspend), `duplicateChapter`.

## Temuan
1. `_wsId` hanya dipakai di blok ini, jadi ikut pindah utuh. Urutan `_wsId` sebelum `chapters` dipertahankan (pelajaran init-order v2.2.63).
2. `copyChapterDeep` dan `insertChaptersBulk` dipakai controller lain (`WorkspaceController.duplicateWorkspace`, `ChapterGenerationController`). Di v2.2.78 diberikan lewat lambda; sekarang kedua controller itu memegang `ChapterController` dan memanggil langsung. Lambda dihapus. Ketergantungan satu arah: Ruang Kerja dan Pembuatan Bab AI → Bab; Bab tidak bergantung ke keduanya.
3. `@OptIn(ExperimentalCoroutinesApi::class)` di `AppViewModel` tetap diperlukan (`materials` di Chapter detail juga memakai flatMapLatest), dan controller baru membawa OptIn sendiri.
4. Tidak ada UI yang berubah: semua nama publik dipertahankan sebagai delegasi.

## Hasil dan verifikasi
- `viewmodel/ChapterController.kt` (98 baris, `internal`, tanpa `init`). `WorkspaceController`/`ChapterGenerationController` diubah konstruktornya.
- Pemeriksaan frontend compiler Kotlin atas seluruh source: tidak ada error sintaks atau deklarasi ganda yang baru; sisa error adalah noise library. Catatan: pemeriksaan ini terbukti tidak menangkap semua jenis error (kasus argumen bernama pada tipe fungsi di v2.2.78), jadi hanya bukti parsial. Belum dikompilasi dengan Android SDK dan belum dites di perangkat.

## Sisa AppViewModel (864 baris)
Detail Bab + Ringkasan AI (±171, memegang `_chId`/`_chapter`/`materials`, dipakai Mind Map dan Flashcard lewat lambda), Ekosistem Draft sisa (±51), Diskusi (±214), Lanjutkan, Favorit, `init`, dan pengait inti. Usulan urutan: Ekosistem Draft → Detail Bab + Ringkasan → Diskusi.
