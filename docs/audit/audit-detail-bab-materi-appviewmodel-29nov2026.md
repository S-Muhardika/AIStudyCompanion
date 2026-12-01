# Audit domain Detail Bab, Materi, dan Ringkasan AI di AppViewModel (29 Nov 2026)

Domain kedua belas yang dipecah dari `AppViewModel`; dikirim sebagai companion-v2.2.80-20261129. Urutan sesuai usulan Claude (William 29 Nov 13:42: "Lanjutkan sesuai usulan mu"). `AppViewModel` 864 → 778 baris.

## Keputusan: Ekosistem Draft tidak dipecah
Semua isinya sudah delegasi satu baris ke `DraftSuggestionController` sejak pilot v2.2.63. Yang tersisa hanya `isReady`, `drafts`, `suggestionHistory`, `deleteDraft`, `upsertDraft` (4–5 baris), jadi tidak dibuatkan rilis sendiri.

## Isi domain dan pembagian
Blok "Chapter detail" + "Editor Materi (sebagian)" + "AI: Ringkasan" sebenarnya tiga tanggung jawab, jadi dipecah jadi dua controller:
- `ChapterDetailController` (70 baris): `_chId`/`chapterId`, `_chapter`/`chapter`, `open` + `load` (dua bagian `selectChapter`), `clearSummaryState`, `refreshChapter` (privat), `saveNotes`, `saveSummary`, `sumState`, `summarize`, `clearSumError`.
- `MaterialController` (127 baris): `materials` (flatMapLatest dari `chapterId`), `runTextAction`, `addMaterial`, `importFromUrl`, `updateMaterial`, `reindexMaterial` (privat), `deleteMaterial`, `togglePinMaterial`, konstanta `EXPECTED_EMBEDDING_DIMENSIONS`. Menerima `StateFlow` bab aktif lewat konstruktor, jadi tidak tahu soal `ChapterDetailController`.

## Temuan
1. `selectChapter()` dan `clearTransientState()` menyentuh lima domain (Mind Map, Flashcard, Diskusi `_activeThreadId`, kartu "Lanjutkan" `_lastChapterCard`, prefs + `markStudiedToday`). Dipaksa masuk satu controller akan menghasilkan ketergantungan melingkar atau lambda berantai, jadi keduanya SENGAJA tetap di `AppViewModel` sebagai koordinator. Controller hanya memberi `open(id)` (bagian sinkron) dan `load(id)` (bagian async). Urutan langkah di `selectChapter` sama persis dengan sebelumnya.
2. `_chId` dipakai `chatThreads` (Diskusi) dan lambda Mind Map/Flashcard. Dipertahankan sebagai alias read-only `private val _chId: StateFlow<String?> = chapterDetail.chapterId`, sehingga Diskusi dan dua controller lama tidak disentuh. Alias wajib dideklarasikan setelah `chapterDetail` (init-order, v2.2.63).
3. `saveNotes`/`saveSummary` yang di v2.2.78 sengaja ditinggal di `AppViewModel` (karena memakai `refreshChapter`) kini ikut pindah bersama `refreshChapter`.
4. `@OptIn(ExperimentalCoroutinesApi)` di `AppViewModel` tetap perlu (`chatThreads`/`chat` memakai flatMapLatest); `MaterialController` membawa OptIn sendiri.
5. Tidak ada UI yang berubah. Diff nama `fun`/`val` antara `AppViewModel` v2.2.79 dan v2.2.80: yang hilang hanya `refreshChapter`, `reindexMaterial`, dan konstanta/variabel lokal yang ikut pindah; semua nama publik tetap.

## Verifikasi
- Pemotongan dilakukan lewat skrip dengan assert posisi baris dan jumlah `viewModelScope` (7 di blok materi, satu di antaranya hanya komentar; 4 di blok detail); isi fungsi dan komentar tidak diketik ulang.
- Kurung `{}` dan `()` seimbang di tiga file. Tidak ada argumen bernama pada parameter bertipe fungsi di kode baru (pelajaran v2.2.78).
- BELUM dikompilasi dengan Android SDK dan belum dites di perangkat; pemeriksaan sandbox hanya bukti parsial.

## Sisa AppViewModel (778 baris)
Diskusi (±214, dipecah terakhir dengan audit sendiri), Lanjutkan, Favorit (keduanya sengaja tidak dipecah), data draft kecil, koordinator `selectChapter`/`clearTransientState`, dan `init`.
