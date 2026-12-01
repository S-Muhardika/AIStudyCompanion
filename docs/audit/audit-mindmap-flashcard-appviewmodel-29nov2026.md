# Audit domain Mind Map dan Flashcard di AppViewModel (29 Nov 2026)

Domain keempat dan kelima yang dipecah dari `AppViewModel` (setelah `DraftSuggestionController` v2.2.63, `TaskController` v2.2.70, `ScheduleController` v2.2.72). Dikirim sebagai companion-v2.2.73 (Mind Map) dan v2.2.74 (Flashcard, kumulatif).

## Kenapa dua domain ini
Peta bagian `AppViewModel` setelah v2.2.72 (1293 baris): Akun dan Sinkronisasi (±90), Tema/Layout/Search/Notifikasi (±150), Ekspor (±84), Workspaces dan Bab (±100), Draft (±75, sebagian sudah di controller), Chapter detail (±149), Diskusi (±214), Mind Map (±111), Flashcard (±40), Pembuatan Bab AI (±30), Lanjutkan dan Favorit (±50). Mind Map dan Flashcard dipilih karena paling terisolasi: logic-nya sudah dipisah ke `util/MindMap*` (tinggal state, panggilan AI, dan simpan), dan hanya dipakai dua layar (`TabMindMap.kt`, `TabFlashcard.kt`).

## Temuan
1. Satu-satunya ketergantungan keluar adalah id bab aktif (`_chId`), dibaca di tiga tempat (simpan peta, hapus peta, simpan kartu). Diganti lambda `chapterId()` yang diberikan AppViewModel; controller tidak memegang `_chId`.
2. Keterikatan balik hanya di tiga tempat dalam `AppViewModel`, semuanya alur "ganti bab": `selectChapter()` (hapus status error, isi dari database) dan `clearTransientState()` (kosongkan). Dibuat titik sambung eksplisit: `load`, `reset`, `clearState`/`clearFlashcardsError`. Perilaku asli dipertahankan: `reset` tidak menyentuh status error, persis seperti dulu.
3. `selectChapter()` mengisi peta dan kartu dari dalam satu coroutine; kegagalan `repo.flashcards()` tetap berada di coroutine yang sama seperti sebelumnya, jadi urutan dan penanganan error tidak berubah. Karena itu `FlashcardController.load` bertipe `suspend`.
4. `AppJson` (`private` di `AppViewModel.kt`) dipakai ekspor dan Flashcard; dijadikan `internal` supaya tidak diduplikasi. `FlashcardJson` hanya dipakai Flashcard, ikut pindah.
5. Urutan inisialisasi: kedua controller dideklarasikan tepat setelah `_chId`/`_chapter` (dibutuhkan lambda) dan sebelum properti delegasi di bagian Mind Map dan Flashcard. Controller tanpa `init`.

## Hasil
- `viewmodel/MindMapController.kt` (±157 baris) dan `viewmodel/FlashcardController.kt` (±87 baris). `AppViewModel`: 1293 → 1206 (Mind Map) → 1180 (Flashcard).
- Nama publik `AppViewModel` tidak berubah (delegasi, termasuk nilai default parameter `addMindMapNode(category = "")`). UI nol berubah.
- Verifikasi: pemeriksaan frontend compiler Kotlin atas seluruh source (tanpa Android SDK): tidak ada error sintaks, deklarasi ganda, atau simbol proyek yang tidak ditemukan; sisa error hanya noise library yang tidak ada di sandbox. Belum dikompilasi dengan Android SDK dan belum dites di perangkat.

## Sisa domain AppViewModel (kandidat berikutnya)
Diskusi (±214, terbesar tapi paling berisiko: streaming dan checkpoint), Chapter detail dan Chapters (±230), Ekspor (±84), Akun dan Sinkronisasi (±90), Tema/Layout/Notifikasi (±150, murni preferensi), Lanjutkan dan Favorit (±50). Usulan urutan: preferensi (Tema/Layout/Notifikasi) → Ekspor → Lanjutkan+Favorit → Diskusi terakhir.
