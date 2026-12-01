# Audit empat domain kecil di AppViewModel (29 Nov 2026)

Pencarian, Ruang Kerja, Editor Materi, dan Pembuatan Bab AI dipecah sekaligus (permintaan William 29 Nov 10:26) sebagai companion-v2.2.78-20261129. `AppViewModel` 948 → 911 baris. Dikerjakan dalam satu zip karena masing-masing kecil dan tidak saling bergantung; kelemahannya, kalau build gagal, penyebabnya harus dicari di antara empat file.

## Temuan per domain
1. **Pencarian** (`SearchController`): satu fungsi `search` ditambah `SearchResult`. `SearchResult` tadinya nested (`AppViewModel.SearchResult`) dan dipakai `SearchScreen.kt` di dua tempat; dijadikan top-level di paket `viewmodel` supaya controller tidak bergantung ke `AppViewModel`. `SearchScreen.kt` ikut berubah (dua referensi dan satu import).
2. **Ruang Kerja** (`WorkspaceController`): `workspaces`, tambah, ubah, hapus, pin, duplikat. Kode-nya tersebar: `addWorkspace` di blok Workspaces, empat fungsi lain di tengah blok Ekosistem Draft. `duplicateWorkspace` memanggil `copyChapterDeep` milik blok Chapters (juga dipakai `duplicateChapter`), jadi diberikan lewat lambda. Tidak ikut pindah: `isReady`, `drafts`, `suggestionHistory`, `deleteDraft`, `upsertDraft` (domain Draft, kebetulan di blok yang sama).
3. **Editor Materi** (`EditorController`): hanya state "target editor" (`editorTarget`, `openEditor`, `closeEditor`) dan class `EditorTarget` (kini top-level; UI hanya merujuknya di komentar KDoc, yang diperbarui). `saveNotes`/`saveSummary` tetap di `AppViewModel` karena memanggil `refreshChapter()` milik bagian Chapter detail. Domain ini hampir tanpa logic; manfaatnya sekadar kerapian.
4. **Pembuatan Bab AI** (`ChapterGenerationController`): loading/error, parse JSON hasil AI, dan penyisipan. Memakai `insertChaptersBulk` milik blok Chapters (juga dipakai `addChaptersBulk` manual) lewat lambda. `ChapterJson` dan import `extractJsonSpan`/`decodeFromString`/`Serializable` ikut pindah (tidak lagi dipakai `AppViewModel`).

## Ketergantungan sementara
Dua lambda (`copyChapterDeep`, `insertChaptersBulk`) menunjuk fungsi privat bagian "Chapters". Ketika domain Bab dipecah, lambda itu diganti fungsi milik controller Bab.

## Hasil dan verifikasi
- Empat file controller baru (30, 28, 58, 47 baris) dan perubahan di `AppViewModel`, `SearchScreen.kt`, `TabMateri.kt`.
- Pemeriksaan frontend compiler Kotlin atas seluruh source (tanpa Android SDK): tidak ada error sintaks, deklarasi ganda, atau simbol proyek yang tidak ditemukan; sisa error hanya noise library. Belum dikompilasi dengan Android SDK dan belum dites di perangkat.

## Sisa AppViewModel (911 baris)
Diskusi (±214), Detail Bab (±155), Bab daftar (±66, memegang `copyChapterDeep`/`insertChaptersBulk`), Ekosistem Draft sisa (±51), Ringkasan AI (±16), Lanjutkan, Favorit, `init`, dan pengait inti. Usulan urutan: Bab daftar (lalu lambda di atas diganti) → Ekosistem Draft → Detail Bab + Ringkasan → Diskusi.
