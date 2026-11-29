# Changelog RKR

Log perubahan kode per tanggal. Dibikin mulai audit 11 Okt 2026 — histori SEBELUM tanggal ini
TIDAK direkonstruksi di sini, tetap ada apa adanya di komentar inline masing-masing file
(`[FIX, tanggal]`, `[BARU]`, `[UBAH]`, dst.) dan di `app/src/main/kotlin/com/ruangkerja/companion/editor/ARSITEKTUR_EDITOR.md`
/ `.../util/MINDMAP.md` buat dua subsistem itu. File ini pelengkap, bukan pengganti, komentar
inline — komentar di titik perubahan tetap ditulis seperti biasa (alasan detail ada di sana); di
sini cuma ringkasan satu-dua baris per perubahan biar ada satu tempat buat liat histori sekilas.

Posisi file ini: ROOT project (sejajar `build.gradle`/`settings.gradle`), bukan di dalam source
`app/src/main/kotlin/...` — pindah ke sini 13 Okt setelah ketauan struktur root sebenarnya
(pengiriman 11 Okt sempat naruhnya salah tempat, di dalam folder source).

## 29 November 2026 — companion-v2.2.81-20261129 (PECAH: domain Diskusi keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- UBAH: seluruh Diskusi (daftar percakapan bab aktif `chatThreads`, `activeThreadId`, `chat`, `chatLoading`, level thinking, `selectChatThread`/`newChatThread`/`deleteChatThread`, `sendChat` dengan streaming + checkpoint, `cancelChat`, dan retrieval RAG `buildRagContext`) pindah ke `viewmodel/DiskusiController.kt`, beserta `isSimpleChatTurn` dan `SIMPLE_CHAT_PATTERNS`. Nama publik di `AppViewModel` tetap sebagai delegasi, jadi UI tidak berubah. `AppViewModel` menyusut 778 → 536 baris.
- `selectChapter()` dan `clearTransientState()` tetap di `AppViewModel` sebagai koordinator; penulisan `_activeThreadId` di keduanya diganti `diskusiController.openLatestThread(id)` dan `diskusiController.resetActiveThread()` (isi dan urutan sama persis). `@OptIn(ExperimentalCoroutinesApi)` dihapus dari `AppViewModel` karena `flatMapLatest` terakhirnya ikut pindah.
- Domain keduabelas dan terakhir yang punya logic sendiri. Sisa di `AppViewModel`: Lanjutkan, Favorit, dan data draft kecil (sengaja tidak dipecah). Sumber: `claude/audit-diskusi-appviewmodel-29nov2026.md`.

## 29 November 2026 — companion-v2.2.80-20261129 (PECAH: Detail Bab, Materi, dan Ringkasan AI keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- UBAH: bab yang sedang dibuka (`chapter`), muat ulang, `saveNotes`/`saveSummary`, dan Ringkasan AI (`sumState`, `summarize`, `clearSumError`) pindah ke `viewmodel/ChapterDetailController.kt`. Daftar materi, aksi AI di editor, tambah/impor URL/ubah/hapus/pin materi, dan reindex embedding RAG pindah ke `viewmodel/MaterialController.kt` (konstanta `EXPECTED_EMBEDDING_DIMENSIONS` ikut). Nama publik di `AppViewModel` tetap, jadi UI tidak berubah.
- `selectChapter()` dan `clearTransientState()` sengaja tetap di `AppViewModel` sebagai koordinator lintas domain (Mind Map, Flashcard, Diskusi, kartu "Lanjutkan", prefs, streak); urutan langkahnya sama persis dengan sebelumnya. `_chId` jadi alias read-only ke `chapterDetail.chapterId` supaya bagian Diskusi tidak disentuh.
- Domain kesebelas. Sisa di `AppViewModel`: Diskusi (terakhir), Lanjutkan, Favorit, dan data draft kecil. Sumber: `claude/audit-detail-bab-materi-appviewmodel-29nov2026.md`.

## 29 November 2026 — companion-v2.2.79-20261129 (PECAH: domain Bab (daftar) keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- UBAH: logic daftar Bab (pilih Ruang Kerja, `chapters`, tambah, hapus, ubah info, pindah, duplikat, tambah massal) beserta `insertChaptersBulk` dan `copyChapterDeep` pindah dari `AppViewModel.kt` ke `viewmodel/ChapterController.kt`. `AppViewModel` menyusut 911 → 864 baris; nama publik tetap sebagai delegasi, UI tidak berubah.
- `WorkspaceController` dan `ChapterGenerationController` sekarang memakai `ChapterController` langsung; dua lambda sementara dari v2.2.78 dihapus. `@OptIn(ExperimentalCoroutinesApi)` ikut ke controller baru (`chapters` memakai flatMapLatest).
- Sumber: `claude/audit-bab-daftar-appviewmodel-29nov2026.md`.

## 29 November 2026 — companion-v2.2.78-rev2-20261129 (PECAH: empat domain kecil keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- rev2: perbaikan build — `WorkspaceController` memanggil lambda `copyChapter` dengan argumen bernama (`renameSuffix = false`), tidak boleh untuk tipe fungsi; diganti argumen posisi.
- UBAH: empat domain dipindah dari `AppViewModel.kt` ke controller sendiri: Pencarian (`SearchController`), Ruang Kerja (`WorkspaceController`), Editor Materi (`EditorController`), Pembuatan Bab AI (`ChapterGenerationController`). `AppViewModel` menyusut 948 → 911 baris; nama publik tetap sebagai delegasi.
- `SearchResult` dan `EditorTarget` kini top-level di paket `viewmodel` (dulu nested di `AppViewModel`); `SearchScreen.kt` disesuaikan, `TabMateri.kt` hanya komentar. Fungsi privat bagian "Chapters" yang belum dipecah (`copyChapterDeep`, `insertChaptersBulk`) diberikan ke controller lewat lambda; diganti saat domain Bab dipecah.
- Yang sengaja tetap di `AppViewModel`: `isReady`, `drafts`, `suggestionHistory`, `deleteDraft`, `upsertDraft`, `saveNotes`, `saveSummary`. Sumber: `claude/audit-empat-domain-kecil-appviewmodel-29nov2026.md`.

## 29 November 2026 — companion-v2.2.77-20261129 (PECAH: domain Akun & Sinkronisasi keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- UBAH: login Google, keluar, status login, sinkron cloud (manual dan otomatis setelah login), serta deteksi/penyelesaian akun berbeda pindah dari `AppViewModel.kt` ke `viewmodel/AccountSyncController.kt`. `AppViewModel` menyusut 1020 → 948 baris; nama publik tetap sebagai delegasi, UI tidak berubah.
- Perubahan mekanis (`viewModelScope` → `scope`, `getApplication<Application>()` → `app`). `SyncManager` (hanya dipakai domain ini) sekarang dibuat saat controller dibuat. Komentar panjang soal race condition login→sync ikut pindah utuh.
- Domain kedelapan. Lanjutkan dan Favorit sengaja TIDAK dipecah (lihat `claude/audit-akun-sinkron-appviewmodel-29nov2026.md`).

## 29 November 2026 — companion-v2.2.76-20261129 (PECAH: domain Ekspor/Backup keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- UBAH: kelima fungsi ekspor/restore/laporan (`buildExportFile`, `restoreFromFile`, `buildWorkspaceExportFile`, `buildWorkspaceReportPdf`, `buildChapterExportFile`) beserta tiga data class bundel-nya pindah dari `AppViewModel.kt` ke `viewmodel/ExportController.kt`. Tadinya tersebar di empat bagian file; sekarang satu tempat. `AppViewModel` menyusut 1134 → 1020 baris; nama publik tetap sebagai delegasi, UI tidak berubah.
- Perubahan mekanis (`getApplication<Application>()` → parameter `app`). Format file ekspor TIDAK berubah, jadi file hasil ekspor versi lama tetap bisa di-restore. Tiga import yang tidak lagi dipakai di `AppViewModel` dihapus.
- Domain ketujuh. Sumber: `claude/audit-ekspor-appviewmodel-29nov2026.md` (memuat temuan cakupan data ekspor yang BELUM diubah).

## 29 November 2026 — companion-v2.2.75-20261129 (PECAH: domain Preferensi keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- UBAH: preferensi tampilan dan notifikasi (tema terang/gelap, aksen warna, bahasa, layout grid/daftar, saklar jam tenang, pengingat harian, notifikasi saran draft) pindah dari `AppViewModel.kt` ke `viewmodel/PreferencesController.kt`. `AppViewModel` menyusut 1180 → 1134 baris; nama publik tetap sebagai delegasi, UI tidak berubah.
- Perubahan mekanis (`getApplication<Application>()` → parameter `app`). Nama key SharedPreferences dan nilai default tidak berubah, jadi pengaturan pengguna yang sudah tersimpan tetap terbaca. Import `NotificationHelper` yang tidak lagi dipakai di `AppViewModel` dihapus.
- `markStudiedToday()` dan `search()` sengaja tetap di `AppViewModel` (bukan preferensi). Domain keenam. Sumber: `claude/audit-preferensi-appviewmodel-29nov2026.md`.

## 29 November 2026 — companion-v2.2.74-20261129 (PECAH: domain Flashcard keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- UBAH: seluruh logic Flashcard (daftar kartu bab terbuka, loading/error, tambah, hapus, buat lewat AI, simpan) pindah dari `AppViewModel.kt` ke `viewmodel/FlashcardController.kt`. `AppViewModel` menyusut 1206 → 1180 baris; nama publik tetap sebagai delegasi, UI tidak berubah.
- Perubahan mekanis (`viewModelScope` → `scope`, `_chId.value` → lambda `chapterId()`). `FlashcardJson` ikut pindah; `AppJson` di `AppViewModel.kt` jadi `internal` supaya bisa dipakai controller ini. Import `AiException` yang tidak lagi dipakai di `AppViewModel` dihapus.
- Domain kelima. File zip ini KUMULATIF dengan v2.2.73 (berisi `MindMapController.kt` juga): boleh langsung pasang v2.2.74 tanpa v2.2.73. Sumber: `claude/audit-mindmap-flashcard-appviewmodel-29nov2026.md`.

## 29 November 2026 — companion-v2.2.73-20261129 (PECAH: domain Mind Map keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- UBAH: seluruh logic Mind Map (peta terbuka, loading/error, buat dan lengkapi lewat AI, buat dari ringkasan/outline, peta manual, edit node dan tautan, simpan ke bab) pindah dari `AppViewModel.kt` ke `viewmodel/MindMapController.kt`. `AppViewModel` menyusut 1293 → 1206 baris; nama publik tetap sebagai delegasi, UI tidak berubah.
- Perubahan mekanis (`viewModelScope` → `scope`, `_chId.value` → lambda `chapterId()`). Tiga titik sambung baru (`load`, `reset`, `clearState`) menggantikan akses langsung `_mindMap` dari `selectChapter()`/`clearTransientState()`. Empat import `MindMap*` yang tidak lagi dipakai di `AppViewModel` dihapus.
- Domain keempat setelah `DraftSuggestionController`, `TaskController`, `ScheduleController`. Sumber: `claude/audit-mindmap-flashcard-appviewmodel-29nov2026.md`.

## 29 November 2026 — companion-v2.2.72-20261129 (PECAH: domain Jadwal keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- UBAH: logic Jadwal (`scheduleEntries`, tambah, ubah, hapus jadwal rutin) pindah dari `AppViewModel.kt` ke `viewmodel/ScheduleController.kt`; nama publik di `AppViewModel` tetap sebagai delegasi satu-baris, UI tidak berubah.
- Perubahan mekanis saja (`viewModelScope` → parameter `scope`). Domain ketiga setelah `DraftSuggestionController` dan `TaskController`. Domain ini kecil (±14 baris), jadi `AppViewModel` praktis tidak menyusut; manfaatnya batas domain yang jelas.

## 29 November 2026 — companion-v2.2.71-20261129 (FIX: saklar Fitur Lanjutan mati tetap memakai key pribadi, TIDAK DIUJI DI COMPILER ANDROID)
- FIX: kalau saklar Fitur Lanjutan MATI, semua AI (termasuk Diskusi streaming dan embedding) kini selalu lewat ai-proxy RKR, walaupun kolom API key masih terisi. Sebelumnya pref lama `gemini_api_key` membuat app tetap langsung ke Gemini.
- UBAH: `AiEngine` tidak lagi punya jalur `legacyGemini`; `GeminiDirectBackend(apiKey)` dan `GeminiKeyModelRotation(rawKeys)` menerima key lewat konstruktor, tidak membaca SharedPreferences, `hasKey` dihapus. Embedding langsung ke Gemini hanya kalau saklar aktif dan providernya Gemini.
- Key lama (`gemini_api_key`) tetap dimigrasi oleh `AiSettingsStore`; beberapa key dipisah koma tetap dirotasi. Key tidak dihapus saat saklar dimatikan.

## 28 November 2026 — companion-v2.2.70-20261128 (PECAH: domain Tugas keluar dari AppViewModel, TIDAK DIUJI DI COMPILER ANDROID)
- UBAH: seluruh logic Tugas (daftar `tasks`, `taskError`, tambah, ubah status, hapus, sinkron kalender Google/on-device, pengingat notifikasi, Favorit tugas) pindah dari `AppViewModel.kt` ke `viewmodel/TaskController.kt`, dipotong-tempel apa adanya. `AppViewModel` tinggal delegasi satu-baris dengan nama publik yang sama, jadi tidak ada layar yang diubah. `AppViewModel.kt` 1411 → 1293 baris.
- Perubahan mekanis saja: `viewModelScope` → parameter `scope`, `getApplication<Application>()` → parameter `app`. Dua import kalender yang tidak lagi dipakai di `AppViewModel` dihapus.
- Domain kedua setelah `DraftSuggestionController` (audit SOLID Kelompok C #10). Sumber: `claude/audit-tugas-appviewmodel-28nov2026.md`.

## 28 November 2026 — companion-v2.2.69-20261128 (PECAH: langkah 2 audit penamaan, TIDAK DIUJI DI COMPILER)
- UBAH: `network/GeminiService.kt` dipecah jadi `AiProxyClient.kt` (edge function `ai-proxy`: DTO, HTTP, SSE streaming, embed, statistik pemakaian, deviceId) dan `GeminiDirectBackend.kt` (Gemini langsung dengan key milik user: DTO Gemini, rotasi key/model, thinkingConfig, mapping error). Nama DTO/field JSON dan kunci pref `ai_device_id` tidak berubah.
- UBAH: pilihan "pakai ai-proxy atau Gemini langsung" pindah dari dalam `GeminiService` ke `AiEngine.defaultBackend()`; aturannya sama (ada key BYOK/pref lama → langsung, kosong → ai-proxy).
- BARU: `network/AiHttpClient.kt` — satu klien OkHttp bersama (timeout sama: 30/75/90 detik). Dulu tiap panggilan BYOK membuat klien baru.
- UBAH: pembuatan request ke ai-proxy (cek konfigurasi, cek login, header) dipusatkan di `AiProxyClient.buildRequest()`; sebelumnya disalin dua kali (`edgePost` dan stream). `AiUsageDebugActivity` memakai `AiProxyClient`.
- Satu perbedaan kecil yang disengaja: `GeminiDirectBackend` tanpa key melempar `AiException(CONFIG)` alih-alih diam-diam lari ke ai-proxy; lewat `AiEngine` jalur itu tidak pernah terpanggil.
- `GeminiService.kt` dikosongkan, bukan dihapus (hapus manual). Komentar yang menyebut `GeminiService` ikut disesuaikan. Sumber: `claude/audit-langkah2-pecah-geminiservice-28nov2026.md`.

## 27 November 2026 — companion-v2.2.68-20261127 (RENAME: langkah 1 audit penamaan, TIDAK DIUJI DI COMPILER)
- UBAH: `network/CalendarService.kt` → `network/DeviceCalendarService.kt` (`object CalendarService` → `DeviceCalendarService`; hanya mengurus kalender di perangkat, beda dari `GoogleCalendarService`). Pemanggil di `AppViewModel` ikut diubah (satu import, empat pemakaian).
- UBAH: `util/ChapterNamer.kt` → `util/DraftNaming.kt` (isinya nama Bab usulan dan judul tampilan draft; nama fungsi tidak berubah, jadi pemanggil tidak perlu diubah).
- UBAH: KDoc `AiEngine` tidak lagi menyebut chain "Gemini→Groq→Cerebras" (usang sejak ai-proxy diperluas); komentar yang menyebut nama lama ikut disesuaikan.
- File lama (`CalendarService.kt`, `ChapterNamer.kt`) dikosongkan, bukan dihapus, supaya zip menimpa file yang sama tanpa deklarasi ganda. `ui/screens/TaskScreen.kt` sudah kosong sejak v2.2.61. Ketiganya aman dihapus manual setelah build sukses (langkah di `docs/PANDUAN_PASANG_DAN_TES.md`).
- Tidak ada perubahan perilaku. Sumber: `claude/audit-penamaan-struktur-27nov2026.md`.

## 27 November 2026 — companion-v2.2.67-20261127 (FIX: Favorit tidak bisa ditandai dari mana pun, TIDAK DIUJI DI COMPILER)
- BARU: aksi "Tambah ke Favorit" / "Hapus dari Favorit" di menu opsi Ruang Kerja, Bab, Tugas, dan Draft (drawer), serta ikon Favorit di bilah aksi pilih-banyak Materi. Sebelumnya `toggleFavorite*` hanya dipanggil dari layar Favorit (untuk melepas), jadi layar itu selalu kosong.
- FIX: tanda favorit hilang diam-diam di tiga tempat: (1) sinkron — `applyRemoteUpsertWorkspace/Chapter/Material/Task` menimpa dengan versi server tanpa `favorited` (Draft sudah ditangani di v2.2.65); (2) `DraftEditor` membuat `Draft` dari nol di dua tempat tanpa `favorited`; (3) `AppViewModel.updateMaterial` membuat `Material` dari nol tanpa `favorited`. Ketiganya sekarang membawa/mempertahankan nilai lokal.
- UBAH: duplikat Ruang Kerja/Bab/Materi tidak lagi mewarisi status favorit.
- `favorited` tetap lokal-saja (tidak ada kolom di server, tidak ikut sinkron antar-perangkat).
- File: `MainActivity.kt`, `AppRepository.kt`, `AppViewModel.kt`, `DraftEditor.kt`, `HomeDrawer.kt`, `JadwalScreen.kt`, `TabMateri.kt`, `TaskManageRow.kt`, `WorkspaceDetailScreen.kt`, `WorkspaceListScreen.kt`. Langkah tes: `docs/PANDUAN_PASANG_DAN_TES.md`.

## 27 November 2026 — companion-v2.2.66-20261127 (build sukses, dites William)
- BARU: `DraftSuggestionController.scanLegacyDrafts()` — draft yang belum punya entri saran apa pun dipindai tiap app dibuka (hanya mencatat PENDING; kapan muncul tetap diatur `DRAFT_DORMANT_MS`). Sebelumnya saran hanya dibuat saat editor draft ditutup, jadi draft lama tidak pernah dapat saran.
- FIX: `checkDormantMatches()` bisa membaca `suggestions.json` kosong karena dimuat di `heavyJob` yang tidak menahan `isReady`; kini menunggu `awaitFullyReady()`.
- UBAH: urutan `init{}` AppViewModel: kartu "Lanjutkan" → pindai draft lama → cek draft dormant.
- File: `DraftSuggestionController.kt`, `AppViewModel.kt`, `build.gradle`.

## 27 November 2026 — companion-v2.2.65-20261127 (build sukses, dites William)
- FIX: judul draft hilang setelah tiap sinkron. Penyebab: tabel `drafts` tidak punya kolom `title`, `RemoteDraft` tidak punya field `title`, dan `applyRemoteUpsertDraft` menimpa seluruh draft lokal dengan versi server.
- Kini: kolom `drafts.title` (migrasi `supabase/migrations/20261127_drafts_title.sql`, sudah dijalankan ke Supabase 27 Nov), `RemoteDraft.title` tanpa default Kotlin (kolom NOT NULL), dan `applyRemoteUpsertDraft` menggabungkan: judul/isi/waktu dari server, snooze/abaikan/favorit dipertahankan dari lokal.
- Tanpa backfill: judul lama naik ke server saat draft diedit lagi (trigger LWW menolak `updated_at` yang sama). Judul yang sudah hilang sebelumnya tidak bisa dipulihkan.
- File: `SyncModels.kt`, `AppRepository.kt`, `build.gradle`, migrasi SQL.

## 27 November 2026 — companion-v2.2.64-20261127 (PILOT audit SOLID Kelompok C #10: ekosistem Draft-Suggestion dipecah dari AppViewModel, TIDAK DIUJI DI COMPILER)

**Konteks:** William nanya "AppViewModel kewalahan? perlu dibuat modular? udah SOLID belum?" (27 Nov) setelah crash init-order v2.2.63; jawaban: belum SOLID penuh (AppViewModel 1632 baris/122 fungsi, 17 layar masih menerima `vm` utuh, interface cuma di `network/`). William: "Lanjutkan" → mulai pilot Kelompok C #10 sesuai laporan audit 21 Nov (pecah per-domain, satu domain dulu, yang paling terisolasi = Draft-Suggestion).

**Diubah (3 file + 1 file baru):**
1. `viewmodel/DraftSuggestionController.kt` (BARU, 308 baris, `internal class`) — seluruh ekosistem draft DIPOTONG-TEMPEL apa adanya dari `AppViewModel.kt` (komentar sejarah ikut): state `draftMatch`/`chapterPicker`/`manualMoveWorkspacePicker`/`newChapterPrompt`, pindah manual, dialog nama Bab baru, semua transisi status `DraftSuggestion` (PENDING/SEEN/SNOOZED/DISMISSED/ACCEPTED), `checkDraftMatch`, `checkDormantMatches`, `saveDraftAndCheckMatch`, `reopenSuggestion`, snooze/dismiss/pindah. Satu-satunya perubahan isi: `viewModelScope.launch` → `scope.launch` (parameter `scope` diisi `viewModelScope`, umur sama) dan `checkDormantMatches()` private → publik di dalam kelas internal. **Tanpa blok `init`** — tidak ada coroutine di konstruktor, jadi kelas bug v2.2.63 tidak bisa terulang di sini.
2. `viewmodel/AppViewModel.kt` 1632 → 1393 baris — blok itu diganti 4 `val` + 14 fungsi delegasi satu-baris dengan NAMA PUBLIK YANG SAMA PERSIS (`draftMatch`, `moveDraftToWorkspace`, dst), jadi NOL layar/UI/`MainActivity.kt` yang berubah. `private val draftSuggestions = DraftSuggestionController(repo, viewModelScope)` dideklarasikan di atas semua properti yang memakainya; `init{}` (di akhir kelas) sekarang memanggil `draftSuggestions.checkDormantMatches()`. `NewChapterPrompt` tetap top-level di file ini (dipakai UI).
3. `app/build.gradle` — versionCode 51, versionName 2.2.64.

**Diperiksa:** (a) semua 18 anggota publik lama masih ada dengan tanda tangan sama; (b) tidak ada referensi tersisa ke `_draftMatch`/`_chapterPicker`/`_newChapterPrompt`/`_manualMoveWorkspacePicker`/`upsertSuggestionStatus`/`finishMoveDraft` di `AppViewModel.kt` selain komentar; (c) kode controller tidak menyentuh anggota AppViewModel lain (tidak ada `getApplication`/`prefs`/`syncManager`/`ai`); (d) semua tipe/fungsi yang dipakai (`DraftMatch`, `MatchConfidence`, `findMatchingWorkspace`, `generateChapterName`, `DRAFT_DORMANT_MS`, entity `data.db.*`) PUBLIK; (e) `kt_balance_check.py` OK; (f) skrip baru `kt_init_order_check.py` (heuristik "properti dideklarasikan setelah init{}") — 0 peringatan, dan `init{}` hanya ada SATU di seluruh project.

**Risiko / belum teruji:** belum dikompilasi. Kelas risiko yang paling mungkin (pola 4 bug compiler sebelumnya): visibilitas — di sini `internal class` dipakai sebagai tipe properti `private` di kelas publik (diperbolehkan Kotlin) dan semua `val` publik AppViewModel hanya mengekspos tipe publik. Risiko perilaku: urutan inisialisasi (sudah dijaga, lihat di atas) dan umur `scope` (sama dengan viewModelScope). **Kalau build gagal, kirim lognya.** Domain lain (Tasks, Jadwal, AI, Mind Map, dst) SENGAJA belum disentuh — satu domain per ronde, dites di device dulu.

**Yang perlu dites William di device:** (1) simpan draft yang kata kuncinya cocok nama Ruang Kerja → saran muncul di Notifikasi; (2) pop-up saran draft: Lihat / Pindahkan / Nanti / Abaikan; (3) Pindahkan ke workspace berisi >1 bab → pemilih bab, "Bab baru" → dialog nama; (4) pindah manual dari drawer draft; (5) tap riwayat di Notification Center membuka pop-up lagi.

## 27 November 2026 — companion-v2.2.63-20261127 (FIX ROOT CAUSE: force-close saat startup — TERBUKTI lewat stack trace, TIDAK DIUJI DI COMPILER)

**Bukti:** pencatat diagnostik v2.2.62 menghasilkan `rkr-diagnostik-*.txt` (William kirim 10 file, semuanya trace yang sama, 5 kali percobaan buka app dalam ~40 detik):
`NullPointerException: Attempt to invoke interface method 'MutableStateFlow.setValue(Object)' on a null object reference` di `AppViewModel$resolveLastChapterCard$1.invokeSuspend (AppViewModel.kt:1594)`, dipanggil dari `AppViewModel.<init> (AppViewModel.kt:480)`.

**Akar masalah — urutan inisialisasi Kotlin, bukan data:** blok `init { viewModelScope.launch { ... } }` ada di baris ~479, sedangkan `_lastChapterCard` (MutableStateFlow) dideklarasikan di baris ~1576. Kotlin menjalankan `init{}` dan inisialisasi properti BERURUTAN dari atas ke bawah, jadi saat `init{}` jalan, `_lastChapterCard` masih NULL. `viewModelScope` memakai `Dispatchers.Main.immediate`: kalau `repo.isReady()` SUDAH true saat ViewModel dibuat, `first { it }` tidak suspend, dan seluruh coroutine (termasuk `resolveLastChapterCard`) jalan LANGSUNG di dalam konstruktor — sebelum `_lastChapterCard` ada. NPE pertama (baris 1592, di dalam `try`) ketangkap `catch (e: Exception)`, lalu `catch` itu sendiri menulis `_lastChapterCard.value = null` (baris 1594) → NPE kedua, tidak ketangkap → app mati.
**Kenapa kadang jalan, kadang tidak:** tergantung balapan waktu — kalau data lokal belum selesai terbaca saat ViewModel dibuat, `first { it }` suspend dan coroutine baru lanjut SETELAH konstruktor selesai (semua properti sudah ada) → aman. Kalau data sudah siap lebih dulu → crash. Ini cocok dengan pola lama "bisa lewat Run AndroidIDE tapi tidak dari ikon", dan kemungkinan juga insiden lama serupa (v2.2.42/v2.2.46, FC-saat-ada-draft) — itu DUGAAN, tidak terbukti; hanya yang ada di trace ini yang terbukti. Perubahan v2.2.60 tidak menyentuh kode ini; ia hanya mengubah waktu/beban startup sehingga balapan kalah.

**Dugaan saya di v2.2.62 SALAH:** "state navigasi tersimpan menunjuk rute `tasks` yang dihapus" — trace menunjukkan bukan itu. `super.onCreate(null)` DIKEMBALIKAN ke `super.onCreate(savedInstanceState)` di `MainActivity.kt` (tidak ada alasan lagi menghilangkan pemulihan state).

**Diubah:**
1. `viewmodel/AppViewModel.kt` — blok `init{}` (cek draft dormant + pulihkan kartu "Lanjutkan") DIPINDAH ke PALING BAWAH kelas, sehingga semua properti sudah terinisialisasi sebelum coroutine-nya jalan. Isi blok TIDAK diubah sama sekali (dipotong-tempel). Di lokasi lamanya ditinggalkan komentar penunjuk. Sudah dicek: hanya ada SATU blok `init{}` di file ini.
2. `MainActivity.kt` — `super.onCreate(savedInstanceState)` dikembalikan (lihat di atas). `StartupDiagnostics` TETAP dipakai (tidak diubah) — berguna kalau ada crash lain.
3. `app/build.gradle` — versionCode 50, versionName 2.2.63.

**Risiko / belum teruji:** belum dikompilasi. Pemindahan blok murni urutan — risiko kompilasi rendah, tapi kalau ada properti yang BERGANTUNG pada efek samping `init{}` lama (tidak ditemukan: blok itu hanya meluncurkan coroutine), perilakunya bisa berubah. Pelajaran: `init{}` yang meluncurkan coroutine harus di bawah semua properti; ada kemungkinan pola yang sama di ViewModel/kelas lain — belum diaudit di ronde ini.

## 26 November 2026 — companion-v2.2.62-20261126 (MITIGASI + DIAGNOSTIK: app v2.2.60 nyangkut di splash lalu keluar sendiri, BELUM root-cause-confirmed, TIDAK DIUJI DI COMPILER)

**Laporan William (18:00):** setelah build v2.2.60 sukses, app tidak bisa dibuka — nyangkut sebentar di splash lalu "ditendang" keluar, tanpa pesan error. Logcat AndroidIDE tidak bisa dinyalakan, jadi TIDAK ADA stack trace. Tidak saya minta lagi.

**Yang diperiksa lewat baca kode:** selisih startup v2.2.59 → v2.2.60 sangat kecil (`MainActivity.kt`: rute `tasks` dihapus + lambda `openTasksInJadwal`; `BerandaDashboard.kt`: ukuran kartu Lanjutkan). Tidak ada kerja berat di main thread atau jalur yang jelas crash. **Dugaan terkuat (BELUM terbukti):** state tumpukan halaman Navigation yang tersimpan sistem masih menyimpan rute `tasks` yang kini tidak ada → "Restoring the Navigation back stack failed" saat dibuka dari ikon/recents. Pola ini cocok dengan insiden lama (v2.2.46: gagal dari ikon, tapi lewat tombol Run AndroidIDE bisa). Dugaan kedua: data draft/isi besar. Dua-duanya TIDAK bisa dipastikan tanpa log.

**Diubah (2 file + 1 file baru):**
1. `MainActivity.kt` — `super.onCreate(null)`: state lama tidak dipulihkan, jadi rute usang tidak bisa bikin crash restore. Efek samping: kalau proses dimatikan Android saat di background, app kembali ke Beranda (bukan halaman terakhir).
2. `util/StartupDiagnostics.kt` (BARU) + 2 pemanggil di `MainActivity.kt` — kalau crash atau main thread macet >6 detik sebelum komposisi pertama, ditulis file `rkr-diagnostik-*.txt` di folder Unduh (Android 10+; berisi stack trace + jejak startup). Hanya MENCATAT, app tetap crash seperti biasa. Semua dibungkus try/catch. Ini keputusan baru: usulan crash logger sebelumnya (soal FC-draft) ditolak William, tapi ini situasi berbeda — app tidak bisa dibuka dan logcat tidak ada.
3. `build.gradle` — versionCode 49, versionName 2.2.62. Berisi juga halaman Aktivitas v2.2.61 (belum dikonfirmasi build).

**Jujur soal risiko:** (a) `super.onCreate(null)` tidak menolong kalau penyebabnya bukan state tersimpan; (b) pencatat tidak menangkap crash yang terjadi SEBELUM `MainActivity.onCreate` (mis. di inisialisasi Application/provider) dan, kalau prosesnya dibunuh sistem tanpa exception, hanya jaga-main-thread yang bisa menangkap; (c) kode baru belum dikompilasi — risiko: pemanggilan MediaStore.Downloads (API 29, sudah dijaga cek versi).

## 26 November 2026 — companion-v2.2.61-20261126 (BARU: halaman Aktivitas dibangun sesuai rancangan, TIDAK DIUJI DI COMPILER)

Permintaan William: "Buat halaman aktivitas jadi layak gini, yang sekarang masih kosong" (+ screenshot rancangan).
Sekaligus: usulan crash logger untuk FC-saat-ada-draft DITOLAK William ("Kayaknya nggak perlu sih") — tidak ada
kode FC yang diubah, urusan itu ditutup kecuali William mengangkatnya lagi.

- `ui/screens/AktivitasScreen.kt` — DITULIS ULANG (dulu placeholder kosong): header "Aktivitas / Riwayat aktivitasmu
  di RKR.", 4 kartu statistik (Materi, Catatan, Ringkasan, Tugas Selesai — ketuk kartu = pasang filter), chip filter
  (Semua/Materi/Catatan/Ringkasan/Tugas), linimasa per hari (Hari Ini / Kemarin / tanggal) dengan ikon lingkaran
  berwarna + garis penghubung vertikal, kartu berisi judul + subjudul + jam + chevron, footer "Menampilkan aktivitas
  7 hari terakhir", dan keadaan kosong (belum ada aktivitas sama sekali / kosong untuk filter tertentu).
  Ketuk baris: materi/catatan bab/ringkasan → buka bab; catatan cepat → buka editor draft; tugas → tab Jadwal chip "Tugas".
- `MainActivity.kt` — rute `activity` sekarang `AktivitasScreen(vm, onOpenChapter, onOpenTasks)` (memakai
  `openTasksInJadwal` yang sudah ada); komentar TABS diperbarui. Tidak ada rute/skema lain yang berubah.
- `app/build.gradle` — versionCode 48, versionName 2.2.61.

PENTING — ASAL DATA (jujur): app TIDAK punya log aktivitas. Linimasa DITURUNKAN dari `createdAt`/`updatedAt` data yang
sudah ada; skema & penyimpanan TIDAK diubah. Akibatnya riwayat ini perkiraan, bukan catatan kejadian sebenarnya:
1. Satu baris per item: materi/catatan cepat yang dibuat dalam 7 hari tampil sekali ("Menambahkan/Membuat"); edit
   sesudahnya tidak jadi baris baru. Yang dibuat lebih lama tapi diubah dalam 7 hari tampil sebagai "Memperbarui".
2. "Diubah" = updatedAt > createdAt + 60 detik. updatedAt juga bergeser karena tandai favorit atau sinkron dari
   perangkat lain, jadi sesekali ada baris "Memperbarui" yang bukan edit isi.
3. Bab menyimpan catatan DAN ringkasan dengan satu updatedAt → tidak bisa dibedakan. Hanya catatan terisi → "Catatan";
   hanya ringkasan terisi → "Ringkasan"; keduanya terisi → jenis "Lainnya" (hanya di filter Semua, tidak dihitung di
   kartu statistik); keduanya kosong → tidak ditampilkan. Membuat peta pikiran juga menyentuh updatedAt bab, jadi bisa
   tercatat sebagai "Memperbarui ringkasan".
4. "Menyelesaikan tugas" memakai updatedAt tugas berstatus Selesai (tidak ada stempel waktu selesai). Mengubah tugas
   itu belakangan (mis. sinkron kalender) menggeser waktunya.
5. Angka kartu statistik = jumlah baris jenis itu dalam 7 hari terakhir, bukan total seumur hidup. Zona waktu = zona perangkat.
Kalau William ingin riwayat yang akurat (siapa/kapan persisnya), itu perlu log aktivitas sungguhan (tabel baru +
pencatatan di tiap aksi) — perubahan terpisah, sengaja TIDAK dikerjakan di ronde ini.

Deviasi dari rancangan / hal yang belum pasti: teks subjudul tiap baris (mis. "Menambahkan materi · Bab · Ruang Kerja")
dan warna ikon per jenis (aksen tema, kuning, ungu, hijau) adalah pilihan saya karena detail rancangan tidak bisa saya
cocokkan piksel demi piksel. Kode BELUM dikompilasi — risiko utama: nama ikon/impor dan pengukuran IntrinsicSize di
LazyColumn; kalau Gradle error, tempel lognya.

## 26 November 2026 — companion-v2.2.60-20261126 (UBAH: halaman Tugas pindah penuh ke Jadwal + kartu Lanjutkan dikecilkan, TIDAK DIUJI DI COMPILER)

**Konfirmasi William (26 Nov 12:50):** v2.2.59 BUILD SUKSES dan garis hitam di atas bottom nav sudah
hilang — diagnosis inset ganda terbukti benar di device. (Entri v2.2.59 di bawah tetap berlaku.)

**Permintaan William (3 hal):**
1. *"Card Todo list di beranda mengarah ke halaman ini [Tugas & Jadwal], ini harusnya ada tab jadwal kan?
   ... aku mau semua logic dari halaman yang di screenshot itu dipindah"* + *"di halaman jadwal utama bikin
   Fab nya bisa bikin Todo list atau jadwal, dikasih pilihan kayak di beranda"*.
2. *"Di beranda kecilkan card lanjutkan materi, itu sekarang terlalu besar dibandingkan yang lain."*
3. Pertanyaan: apakah CHANGELOG sudah diupdate, termasuk soal draft — lihat bagian "Draft" di bawah.

**1. Tugas pindah ke Jadwal.** Ini MENGGANTIKAN keputusan 25 Nov ("TaskScreen.kt tetap terpisah").
- `ui/screens/JadwalScreen.kt`: FAB buka menu 2-pilihan **Jadwal / Todo List** (`JadwalCreateMenuSheet`,
  gaya sama seperti menu FAB Beranda). "Todo List" → `AddTaskSheet`. Chip **"Tugas"** sekarang membuka
  manajer tugas PENUH (semua tugas, bukan per-tanggal): filter status Semua/Belum/Dikerjakan/Selesai,
  centang, pil prioritas+status, tenggat, menu titik-tiga (sinkron Google Calendar/kalender HP,
  pengingat, hapus), empty-state. Mode "Semua" (per-tanggal) memakai baris yang sama. Plumbing izin
  kalender/notifikasi + OAuth Google Calendar disalin dari TaskScreen.kt tanpa perubahan logic.
  `JadwalLaunchRequest` (object kecil) dipakai Beranda/Favorit supaya Jadwal langsung terbuka di chip "Tugas".
- BARU `ui/components/TaskManageRow.kt`: `TaskRow` lama (private di TaskScreen.kt) dipindah apa adanya jadi
  composable publik + helper `taskStatusLabel`; satu-satunya tambahan: parameter `showDivider`.
- BARU `ui/components/AddTaskSheet.kt` (ekstraksi form "Tugas Baru", disiapkan 25 Nov, BARU DIKIRIM sekarang).
  Duplikasi plumbing izin/OAuth antara AddTaskSheet.kt dan JadwalScreen.kt SENGAJA (jalur OAuth yang sudah
  jalan tidak disatukan/diutak-atik).
- `MainActivity.kt`: rute `composable("tasks")` dihapus; Akses Cepat "Todo List" & item Favorit memakai
  `openTasksInJadwal` (skema tab yang sama dengan NavigationBarItem: launchSingleTop + popUpTo(home){saveState}
  + restoreState).
- `ui/screens/TaskScreen.kt`: DIKOSONGKAN (hanya komentar). **Aman dihapus dari project** — dibiarkan kosong
  supaya zip tetap menimpa file yang sama dan tidak menyisakan versi lama yang masih bisa dikompilasi.
- Dicek grep: tidak ada lagi pemanggil `TaskScreen(` maupun `navigate("tasks")`.
- **Perubahan perilaku yang perlu diketahui:** di kartu "Todo List" per-tanggal, mengetuk baris tidak lagi
  mencentang — centang lewat ikon bulat di kiri (sama seperti di halaman Tugas lama). Daftar "Semua tugas"
  memakai urutan data apa adanya (sama seperti halaman lama).

**2. Kartu "Lanjutkan" (`BerandaDashboard.kt`, `LanjutkanCard`):** padding 16dp → 12dp horizontal / 10dp
vertikal, judul 16→14sp, nama ruang kerja 12→11sp, bar progres 6→4dp, jarak antar baris dirapatkan.
Isi & logic nol diubah. Ukuran tebakan proporsional (belum diukur di device).

**3. Draft / FC (penyelidikan lewat baca kode, 26 Nov — TIDAK ada kode FC yang diubah):** William melaporkan
RKR FC saat dibuka setelah log Gradle ditempel ke sebuah draft, dan aman setelah draft dihapus. Yang diperiksa:
drawer draft (`HomeDrawer.kt`/`draftDisplayTitle`), editor draft (parser blok, VisualTransformation, autosave),
`DraftMatcher`/`checkDraftMatch`/`checkDormantMatches`, Notification Center, 3 receiver notifikasi,
`JsonFileStore` (load/save sudah di-try/catch), `SyncManager.syncNow` (di-catch). **Tidak ditemukan jalur yang
jelas crash karena isi log, dan tidak ada hal mencurigakan pada isi draft itu sendiri.** Dua kelemahan laten
ditemukan tapi BELUM terbukti jadi penyebab dan sengaja TIDAK ditambal tanpa bukti: (a) `AppRepository.upsertDraft`
check-then-insert tidak atomik (bisa menghasilkan id draft ganda → `LazyColumn(key=id)` di drawer crash);
(b) `checkDormantMatches()` di `init` AppViewModel tanpa try/catch (hanya jalan untuk draft yang didiamkan ≥7 hari,
jadi tidak cocok dengan kejadian "beberapa jam"). Aplikasi belum punya crash logger — usulan ronde berikutnya.

**CATATAN JUJUR:** `kt_balance_check.py` OK untuk 7 file yang disentuh, tapi tidak ada compiler/device di sini
dan ronde ini lebih besar dari biasanya (2 file baru + ekstraksi `AddTaskSheet.kt` yang belum pernah dikompilasi).
Kalau build gagal, kirim log-nya — kelas error yang paling mungkin: visibilitas/scope (lihat pola v2.2.49/51/58).

---

## 26 November 2026 — companion-v2.2.59-20261126 (FIX "ruang hitam" di atas bottom nav — AKAR MASALAH SEBENARNYA, TIDAK DIUJI DI COMPILER)

**Laporan William** (ketiga kalinya sejak 23 Nov, 25 Nov 18:31): v2.2.56/57/58-FIX sukses build, tapi
*"yang kau ubah cuma membesarkan ukuran layarnya, nggak ada efek ke yang hitam itu"* — dan
*"menurutku ini karena menu bottom sama layer screen utama beda file dan nggak cocok jadi nggak pas,
di halaman Jadwal juga sama"*. **Pengamatan William itu benar** — penyebabnya memang di pertemuan
bottom nav (MainActivity.kt) dengan layar di atasnya, BUKAN di isi/tinggi konten Beranda.

**Root cause (dikonfirmasi lewat dokumentasi resmi, belum lewat device):** Scaffold LUAR di
`MainActivity.kt` sudah menyisihkan tempat untuk `NavigationBar` (termasuk inset navigation bar
sistem) lewat `padding`, tapi padding itu tidak ditandai "sudah dikonsumsi" ke anak-anaknya. Tiap
layar tab (Beranda/Aktivitas/Jadwal) punya Scaffold SENDIRI tanpa `bottomBar`, dan default
`contentWindowInsets`-nya = `WindowInsets.systemBars` → ia menambahkan padding bawah setinggi inset
nav-bar sistem LAGI. Inset yang sama terhitung DUA KALI → strip kosong (warna `AppBg`, tampak "hitam"
di samping bar yang lebih terang) tepat di atas bottom nav; FAB ikut terangkat sebesar strip itu.
Sumber: developer.android.com/develop/ui/compose/system/material-insets ("Scaffold does not apply the
insets to content"; contoh `Modifier.consumeWindowInsets(innerPadding)`).

**Fix (1 baris efektif) — `MainActivity.kt`:** `NavHost(modifier = Modifier.padding(padding)
.consumeWindowInsets(padding).background(AppBg))`. Di rute non-tab (tanpa NavigationBar) `padding`
bawah = 0 → nol yang dikonsumsi → perilaku sama seperti sebelumnya. Dialog/overlay (DraftEditorOverlay,
SearchOverlay, AppDialog) berjendela terpisah dengan inset sendiri → tidak terpengaruh.

**Revert — `ui/screens/WorkspaceListScreen.kt`:** dua percobaan sebelumnya DIBANGUN DI ATAS DIAGNOSIS
YANG SALAH (saya sebut penyebabnya "isi Beranda terlalu pendek + FAB tetap di pojok"), jadi
dikembalikan ke kondisi sebelum v2.2.56:
- `contentPadding` bawah 76dp → **96dp** lagi (3 tempat: cabang kosong, grid, list) — v2.2.56.
- Logika "FAB inline" dibuang seluruhnya: `gridState`/`listListState`/`gridFits`/`listFits`/
  `fabFitsInline`, `InlineAddFab`, item "+" inline di grid & list, pembungkus `if (!fabFitsInline)`,
  import `rememberLazyGridState` — v2.2.58 / 58-FIX. FAB balik selalu ngambang di pojok kanan-bawah.
Digrep: nol referensi tersisa selain satu baris komentar penjelasan.

**Yang TIDAK diubah:** Aktivitas/Jadwal/Tugas/Favorit — semuanya otomatis ikut terbantu karena fix ada
di titik pertemuan NavHost, bukan di tiap layar. v2.2.56 (chip Minggu) & v2.2.57 (back-stack
`nav.navigate("schedule")`) TIDAK disentuh.

**CATATAN JUJUR:** `kt_balance_check.py` OK untuk `MainActivity.kt` & `WorkspaceListScreen.kt`, tapi
tidak ada compiler/device di sini. Diagnosis ini lebih kuat dari dua percobaan sebelumnya (ada sumber
resmi + menjelaskan KENAPA ubah padding/FAB tidak berefek), tetapi tetap BELUM terbukti di HP kamu.
Kalau strip masih ada setelah build ini, jangan tebak lagi: minta screenshot + info apakah strip ada
di semua tab atau hanya sebagian, supaya penyebab kedua (kalau ada) bisa dipisah.

**Terpisah (belum dikerjakan):** FC saat membuka RKR kalau draft berisi log Gradle — belum ketemu
penyebab pasti lewat baca kode, lihat balasan chat. Tidak ada kode FC yang diubah di ronde ini.

---

## 25 November 2026 — companion-v2.2.58-20261125-FIX (FIX compiler SUNGGUHAN: "Unresolved reference 'fabFitsInline'")

**Laporan William** (build log Gradle asli, `:app:compileDebugKotlin`): v2.2.56 & v2.2.57 BUILD SUKSES. v2.2.58 (fix FAB inline di bawah) GAGAL — 2 error di `WorkspaceListScreen.kt:430`:
```
Condition type mismatch: inferred type is 'WideNavigationRailValue' but 'Boolean' was expected.
Unresolved reference 'fabFitsInline'.
```

**Root cause (dikonfirmasi, bukan dugaan):** `gridState`/`listListState`/`gridFits`/`listFits`/`fabFitsInline` ditulis di DALAM `Column(Modifier.fillMaxSize()) { ... }`. Tapi baris `if (!fabFitsInline) { ... }` yang membungkus FAB ngambang ada DI LUAR `Column` itu (sibling level, langsung di dalam `Box` pembungkus layar) — begitu `Column`-nya selesai/ditutup, `fabFitsInline` ikut keluar lingkup (scope) Kotlin, jadi genuinely tidak dikenal di titik pemakaiannya. Pesan error pertama ("inferred type WideNavigationRailValue") cuma efek samping dari kompiler mencoba memulihkan diri dari referensi yang gagal — bukan konflik nyata dengan tipe itu (tidak disentuh sama sekali di ronde ini).

**Fix:** blok deklarasi dipindah ke level `Box` luar, SEBELUM `Column` dibuka — jadi kelihatan oleh KEDUA pemakai (isi `Column` yang menentukan grid/list/padding, DAN FAB ngambang di luar `Column`). Nol logic diubah, cuma lokasi baris.

**Diverifikasi tambahan ronde ini:** `kt_balance_check.py` OK, digrep seluruh file pastikan `fabFitsInline`/`gridFits`/`listFits`/`gridState`/`listListState` masing-masing cuma dideklarasikan SEKALI (nol duplikasi tersisa dari pemindahan).

---

## 25 November 2026 — companion-v2.2.58-20261125 (UBAH: tombol "+" Beranda gak lagi ngambang sendirian kalau isi layar pendek, TIDAK DIUJI DI COMPILER)

**Pertanyaan William** (balasan soal ruang kosong Beranda yang ronde kemarin cuma dikecilin
sebagian, bukan dihilangkan total): *"Emangnya nggak bisa kalau Fab nya di buat lebih tinggi?"*

**Kenapa bukan sekadar "digeser naik permanen":** sudah dicek dulu — kalau tombol "+" nya SELALU
digeser naik (misal nempel pas di bawah kartu terakhir, permanen, gak peduli isi Beranda panjang
atau pendek), itu AMAN kalau isinya pendek, tapi begitu daftar Ruang Kerja kamu nambah banyak
(isi Beranda jadi panjang, perlu discroll), tombol yang digeser naik itu malah nongol DI TENGAH
layar nutupin kartu, bukan di ujung bawah lagi — lebih parah dari sekarang. Jadi gak ada versi
"statis" yang bener buat 2 kondisi (pendek & panjang) sekaligus — dicek juga dokumentasi resmi
Android ([Scaffold](https://developer.android.com/develop/ui/compose/components/scaffold)):
FAB didokumentasikan nempel di pojok layar, gak ada mekanisme bawaan "ikut nempel di bawah
konten kalau kontennya pendek".

**Yang dikerjakan (KONDISIONAL, bukan statis) — `ui/screens/WorkspaceListScreen.kt`:**
Ditambah pengukuran "apa isi Beranda muat di layar tanpa discroll" (pakai `LazyGridState`/
`LazyListState.canScrollForward`/`canScrollBackward` punya Compose, dokumentasi resminya
dicek dulu) buat tiap mode (grid & list):
- **Kalau isinya PANJANG** (perlu discroll) → tombol "+" PERSIS SAMA kayak sekarang, ngambang
  di pojok kanan-bawah layar, gak berubah apa-apa.
- **Kalau isinya PENDEK** (udah muat semua tanpa scroll) → tombol "+" dipindah jadi baris biasa
  tepat di bawah kartu/baris terakhir (bukan ngambang lagi) — rasanya jadi "nempel abis konten",
  itu yang dimaksud "lebih tinggi" tadi, cuma caranya ikut ngukur konten, bukan angka tetap.
  Styling tombolnya (warna/bentuk/ukuran ikon) disamain persis sama versi ngambang, cuma
  posisinya beda.

Cabang Beranda yang Ruang Kerjanya masih kosong SENGAJA dibiarkan apa adanya (dia udah punya
tombol "Buat Ruang Kerja" sendiri, nambah "+" lagi di situ malah dobel/bingung).

**CATATAN JUJUR (resiko, sudah didiskusikan sebelum dikerjakan):** dokumentasi resmi
`canScrollForward`/`canScrollBackward` bilang keduanya DEFAULT `false` sebelum Compose sempat
ngukur layout (bukan berarti "beneran muat"). Sudah ditambah penjaga (nunggu ada hasil
pengukuran dulu sebelum nganggep "muat") buat ngurangin resikonya, TAPI app ini sendiri PERNAH
kena bug sejenis persis (FIX 15 Okt — FAB "loncat" sesaat pas app baru dibuka, karena status
rute belum settle di frame pertama). Penjaga di ronde ini ngurangin besar resikonya, bukan
jaminan nol "kedip" satu frame di semua device — gak ada compiler/device buat mastiin sebelum
sampai ke kamu. Kalau kelihatan ada tombol "+" yang sempat lompat/kedip sesaat pas halaman
Beranda baru kebuka, kabarin — itu persis resiko yang dicatat di sini.

## 25 November 2026 — companion-v2.2.57-20261125 (FIX nyata: bottom nav "nggak bisa" dipencet abis buka Jadwal dari kartu Kalender di Beranda, TIDAK DIUJI DI COMPILER)

**Laporan William**: abis buka tab Jadwal lewat kartu "Kalender" di Akses Cepat Beranda, nge-tap
"Beranda" atau menu lain di bottom nav nggak ngefek.

**Root cause (audit `MainActivity.kt`):** "schedule" adalah salah satu dari 3 rute TAB bottom-nav
(`home`/`activity`/`schedule`, lihat `TABS`). Satu-satunya cara AMAN pindah ke/antar rute tab di
Navigation Compose adalah selalu lewat kombinasi `launchSingleTop + popUpTo(start){saveState} +
restoreState` — persis yang dipakai `NavigationBarItem` di bottom nav, dan persis rekomendasi
resmi Android ([Navigating to each destination](https://developer.android.com/guide/navigation/navigation-ui),
pola untuk `BottomNavigationView`/`NavigationBar`). Kartu "Kalender" di Beranda (`onOpenSchedule`)
ternyata cuma manggil `nav.navigate("schedule")` POLOS — push instance "schedule" BARU ke back
stack TANPA skema yang sama, jadi ada 2 "jalur" tidak konsisten menuju rute tab yang sama di back
stack sekaligus. **Fix:** disamain persis kayak nge-tap tab "Jadwal" sendiri (tambah
`launchSingleTop + popUpTo("home"){saveState=true} + restoreState=true`) — cuma 1 baris berubah
di `MainActivity.kt`.

**CATATAN JUJUR:** ini satu-satunya inkonsistensi nyata yang ketemu dari audit kode navigasi (digrep
seluruh project — cuma 1 titik `nav.navigate("schedule")` polos, sudah diperbaiki). `JadwalScreen.kt`
(v2.2.55) sendiri sudah dibaca ulang lengkap, nggak ketemu logic yang beda tergantung dari mana layar
itu dibuka. Kalau setelah fix ini bottom nav masih kerasa macet di alur yang sama, kemungkinan ada
sebab lain yang butuh detail lebih spesifik (pesan error/force-close, atau persis kapan macetnya).



**Laporan William** (screenshot Beranda + dialog "Jadwal Baru"): (1) ruang kosong di bawah daftar
Beranda, di atas menu bottom, kelihatan makin besar & "nggak enak dilihat"; (2) kartu/dialog buat
bikin jadwal baru ("Jadwal Baru") perlu dibenerin.

1. **FIX BENERAN (bug, bukan kosmetik) — `ui/components/CommonComponents.kt`, `ScheduleEntryDialog`,
   baris "Hari":** chip hari Senin–Minggu dulu ditaruh dalam `Row` polos tanpa scroll/wrap. Dialog
   bawaan Compose (`Dialog(...)`) lebarnya DIBATASI sendiri oleh sistem (nggak selebar layar penuh),
   dan total lebar 7 chip lebih lebar dari itu — chip ke-7 ("Min"/Minggu) jadi KEPOTONG DI LUAR
   jendela dialog, bukan cuma ketutup tapi beneran nggak bisa dijangkau/dipencet sama sekali. Jadi
   selama ini **Minggu nggak pernah bisa dipilih** sebagai hari jadwal berulang lewat dialog ini —
   bug asli, baru ketahuan dari laporan screenshot kali ini. **Diganti** `Row` → `FlowRow` (dari
   `androidx.compose.foundation.layout`, sudah stabil/non-experimental, sudah tercakup wildcard
   import file ini — BUKAN API baru yang berisiko, cuma belum pernah dipakai di file manapun di
   proyek ini sebelumnya, jadi tetap dicatat sebagai hal baru). `FlowRow` otomatis lanjut ke baris
   ke-2 kalau 7 chip nggak muat dalam satu baris — semua hari SELALU kelihatan & bisa dipencet,
   berapa pun lebar layar/dialognya, tanpa perlu gesture geser yang nggak ada indikatornya. Logic
   tiap chip (warna terpilih, toggle klik) **nol diubah**.

2. **Perbaikan kecil (bukan fix total, lihat alasan jujur di bawah) — `ui/screens/WorkspaceListScreen.kt`,
   3 `contentPadding` (cabang kosong/grid/list):** dikecilin dari `96.dp` → `76.dp` (pas di atas
   area tombol "+" ngambang, 56dp tinggi + 20dp jarak bawah = 76dp — masih aman nggak ketutup).
   **CATATAN JUJUR:** ruang kosong besar yang dilaporkan BUKAN murni dari angka padding ini — itu
   gabungan dari isi Beranda (Progres/Todo/Akses Cepat/Materi Terbaru/Jadwal Hari Ini + daftar Ruang
   Kerja) yang belum cukup tinggi buat mengisi satu layar penuh, jadi sisanya ya warna latar polos.
   Ini perilaku NORMAL Compose buat daftar yang bisa discroll tapi isinya pendek — bukan kebocoran
   layout — dan jadi LEBIH KELIHATAN sejak kartu-kartu dikecilin di ronde 23 Nov (permintaan William
   sendiri). Perbaikan di ronde ini cuma motong ~20dp dari ruang kosongnya (penurunan nyata tapi
   kecil), BUKAN menghilangkan semuanya. Perbaikan total (tombol "+" ikut nempel di bawah konten
   kalau kontennya pendek, bukan selalu diam di pojok layar) butuh logic baru ngukur tinggi konten
   vs. tinggi layar (`LazyListState`/`LazyGridState`) — sengaja BELUM dikerjakan ronde ini karena
   resikonya lebih tinggi untuk perbaikan yang sifatnya kosmetik, dan belum ada compiler buat
   mastiin logic itu benar. Ditawarkan ke William sebagai ronde terpisah kalau masih mau dikejar.



**Lanjutan setelah William konfirmasi companion-v2.2.54 (ISP pilot ProgressScreen.kt) berhasil build.** William kirim screenshot referensi desain Jadwal baru ("Halaman jadwal di buat kayak gini bisa kan?") — kalender grid bulan (Minggu di kolom pertama) dengan titik penanda per-tanggal, tab filter "Semua/Agenda/Tugas", detail per-tanggal terpilih ("Agenda" + "Todo List"), dan "Agenda Mendatang". Ini di LUAR audit SOLID (sama seperti ronde v2.2.53 kemarin), jadi Kelompok B item #9 + 4 layar ISP sisa TETAP di-pause.

**Versi SEBELUMNYA (18 Nov):** `JadwalScreen.kt` cuma daftar flat `ScheduleEntry` dikelompokkan per NAMA HARI (Senin..Minggu) — lepas dari kalender/tanggal beneran. **Versi BARU:** kalender bulan sungguhan (navigasi ‹ bulan › dengan `java.time.YearMonth`) + tanggal bisa diketuk buat lihat detail "Agenda"+"Todo List" di tanggal itu, plus daftar "Agenda Mendatang" (14 hari ke depan).

**Keputusan skema (PENTING, dibaca dulu sebelum sentuh file ini lagi):** `ScheduleEntry` TIDAK diberi field tanggal spesifik baru — TETAP `daysOfWeek: Set<Int>` berulang-mingguan (`Entities.kt` nol diubah). Jadi "Agenda" di kalender = `ScheduleEntry` yang `daysOfWeek`-nya cocok sama day-of-week tanggal yang dipilih (diproyeksikan ke kalender beneran, bukan data tanggal-spesifik), sedangkan "Tugas"/Todo List = `Task.deadline` (field yang MEMANG sudah tanggal spesifik "yyyy-MM-dd") yang persis sama dengan tanggal itu. Titik penanda di grid: **hijau (`Success`)** = ada Agenda di tanggal itu, **kuning/amber (`Warn`)** = ada Tugas bertenggat di tanggal itu — BUKAN biru seperti di gambar referensi, sengaja pakai 2 warna semantik yang SUDAH ADA di token tema (`Success`/`Warn`, lihat `ui/theme/Color.kt`) daripada menulis warna baru yang belum ada pasangan light/dark-nya.

**3 pemangkasan sengaja dari gambar referensi (demi 1 file per ronde & minim risiko, semuanya bisa jadi ronde lanjutan kalau diminta):**
1. Header global "RKR + ikon cari/notifikasi/profil" di gambar referensi TIDAK diduplikasi — tetap pakai `AppHeader` standar (judul "Jadwal" + subjudul) yang sudah dipakai semua layar lain, biar ronde ini **cuma menyentuh 1 file** (nol perubahan `MainActivity.kt` — call site `JadwalScreen(vm)` persis sama).
2. Tombol "+" TETAP cuma buka `ScheduleEntryDialog` (tambah Agenda) seperti sebelumnya — belum ada jalur "tambah Tugas langsung dari layar ini" (dialog tambah Tugas penuh dengan sinkron-kalender/pengingat/pilih-Ruang-Kerja tetap di tab Tugas/`TaskScreen.kt`).
3. Baris Tugas di "Agenda Mendatang" sengaja TIDAK bisa diketuk (belum ada layar edit Tugas yang bisa dibuka dari sini) — baris Agenda tetap bisa diketuk buat ubah (reuse `ScheduleEntryDialog`, konsisten dengan kartu "Agenda" biasa).

**Komponen yang di-REUSE apa adanya (nol diubah):** `JadwalEntryRow`, `scheduleEntryMinutes`, `ScheduleEntryDialog` (semua di `CommonComponents.kt`) — pola tambah/ubah/hapus Agenda 100% sama persis seperti sebelumnya.

**Verifikasi ekstra soal nama ikon** (setelah 2 kali kena bug compile beda jenis, visibilitas, bukan nama ikon — tapi tetap dicek telaten): `Icons.Default.TaskAlt`/`Icons.Default.CalendarToday`/`Icons.Outlined.RadioButtonUnchecked`/`Icons.Filled.CheckCircle` semuanya SUDAH terbukti dipakai di file lain project ini (`ProgressScreen.kt`/`BerandaDashboard.kt`/`TaskScreen.kt`) — risiko nama-ikon-salah minimal. `Icons.Default.ChevronLeft` BELUM pernah dipakai di proyek ini sebelumnya (pasangan `ChevronRight` yang sudah terbukti), dianggap aman (ikon dasar Material, bukan dari paket extended). Satu ikon yang TADINYA mau dipakai (`EventAvailable`, belum pernah dipakai di mana pun di proyek ini) SENGAJA DIGANTI ke `Icons.Default.CalendarToday` (sudah terbukti) buat menghilangkan risiko nama-ikon-tidak-ada sepenuhnya di satu titik yang sebenarnya tidak krusial (ikon "tidak ada" di kartu Agenda Mendatang kosong).

**Verifikasi:** script pengecekan kurung/brace tokenizer-aware lolos bersih; dicek eksplisit AppViewModel/ScheduleEntry/Task semuanya tipe publik (nol modifier `internal`), jadi nol risiko kelas bug "public expose internal type" seperti 2 bug compile sebelumnya. **TETAP tidak ada compiler/emulator beneran** — status TIDAK DIUJI DI COMPILER, dan ini perubahan PALING BESAR satu-file dari seluruh engagement ini (kalender bulan dari nol) jadi layak diperhatikan ekstra kalau build gagal.

**File yang berubah:** `ui/screens/JadwalScreen.kt` SAJA (ditulis ulang total).

versionCode/versionName → 41/"2.2.55".

## 23 November 2026 — companion-v2.2.54-20261123 (Kelompok B audit SOLID, item #8 — ISP pilot: `ProgressScreen.kt` nerima parameter sempit bukan `vm` utuh, TIDAK DIUJI DI COMPILER)

**Lanjutan setelah William konfirmasi companion-v2.2.53 (scroll fix + 4 kartu Beranda) berhasil build, minta lanjut Kelompok B.** Item #8 di laporan audit (Lapisan 2 #1): 17 dari 19 layar nerima `vm: AppViewModel` mentah-mentah walau pemakaiannya variatif — 5 layar disebut eksplisit sebagai kandidat "ber-pemakaian-rendah" buat PILOT: `ChapterDetailScreen.kt`/`NotificationCenterScreen.kt`/`ProgressScreen.kt`/`SearchScreen.kt`/`TabCatatan.kt`. Arah audit: "ganti jadi 2-4 parameter lambda/state spesifik, MULAI dari layar ber-pemakaian-rendah dulu sebagai pilot — JANGAN langsung disapu ke semua 17 layar."

**Kenapa `ProgressScreen.kt` yang dipilih duluan dari 5 kandidat itu:** dicek satu-satu, ini yang paling sederhana — badan fungsinya cuma baca 2 `StateFlow` (`vm.workspaces`, `vm.tasks`) lewat `collectAsStateWithLifecycle()`, NOL pemanggilan fungsi `vm.xxx()` apa pun, dan cuma **satu** call site di seluruh project (`MainActivity.kt`, `composable("progress")`) — risiko paling kecil buat jadi pola pertama sebelum 4 layar lain.

**Yang dikerjakan:** `fun ProgressScreen(vm: AppViewModel)` → `fun ProgressScreen(workspacesFlow: StateFlow<List<Workspace>>, tasksFlow: StateFlow<List<Task>>)`. Nama parameter SENGAJA beda dari nama `val` lokal (`workspaces`/`tasks`) di baris bawahnya — biar nggak ada shadowing parameter-oleh-val-lokal bernama sama (valid di Kotlin, tapi belum ada preseden pola ini di file lain project, jadi dihindari biar gampang dibaca). Isi/logic badan fungsi SELEBIHNYA nol berubah. Call site `MainActivity.kt` ikut diubah: `ProgressScreen(vm)` → `ProgressScreen(vm.workspaces, vm.tasks)`.

**Kenapa ini AMAN dari kelas bug yang sama seperti 2 kemarin (JsonFileStore.kt, EditorAiImageActions.kt):** dicek eksplisit — `AppViewModel` (class-nya), `Workspace`, `Task` (keduanya `data class` di `Entities.kt`) semuanya PUBLIC (default, nol modifier `internal`), dan `StateFlow`/`List` juga tipe publik dari library — jadi nol risiko "`public` menyebut tipe `internal`" kayak 2 bug sebelumnya. Signature baru ini murni public-ke-public, nggak ada visibility yang di-"turunkan" sama sekali.

**Yang SENGAJA TIDAK disentuh ronde ini:** 4 layar kandidat lain (`ChapterDetailScreen.kt`/`NotificationCenterScreen.kt`/`SearchScreen.kt`/`TabCatatan.kt`) — nunggu konfirmasi build pilot ini dulu, baru lanjut satu-satu. Item #9 (interface tipis `LocalStorage`/`AppRepository`) BELUM dikerjakan sama sekali — laporan audit sendiri bilang ini "nunggu/bareng poin #8", sengaja dipisah ronde biar satu hal per ronde.

**Verifikasi:** script pengecekan kurung/brace tokenizer-aware lolos bersih di kedua file; grep konfirmasi nol sisa pemanggilan `ProgressScreen(vm)` lama di seluruh project (cuma 1 call site, sudah diubah). **TETAP tidak ada compiler/emulator beneran** — status TIDAK DIUJI DI COMPILER.

**File yang berubah:** `ui/screens/ProgressScreen.kt`, `MainActivity.kt`.

versionCode/versionName → 40/"2.2.54".

## 23 November 2026 — companion-v2.2.53-20261123 (UX: scroll daftar Ruang Kerja dipercepat/dihaluskan + 4 kartu Beranda dikecilin, TIDAK DIUJI DI COMPILER)

**Laporan langsung William (bukan bagian audit SOLID, dua permintaan terpisah):**

**1) Scroll daftar Ruang Kerja (mode List) "berhenti-berhenti"/nggak smooth, nggak bisa scroll panjang.** Root cause: tiap baris dibungkus `EntranceItem(idx)` (fade+slide-in dengan delay sampai 192ms + animasi 240ms, lihat `CommonComponents.kt`) yang pakai `remember` LOKAL ke composable item itu sendiri — begitu item ke-scroll KELUAR layar lalu balik lagi ke viewport, lazy list membuang & membuat ulang composable-nya, jadi animasinya PUTAR ULANG dari awal setiap kali. Itu yang kerasa sebagai "berhenti terus". **Fix:** `EntranceItem` dihapus dari daftar Ruang Kerja mode List (`WorkspaceListScreen.kt`) — kartu langsung tampil tanpa delay/animasi, DISAMAKAN dengan mode Grid yang dari awal memang sudah begitu (dan nggak pernah ada laporan lag di mode Grid). `EntranceItem` sendiri TIDAK dihapus dari `CommonComponents.kt` — masih dipakai `TaskScreen.kt`/`WorkspaceDetailScreen.kt`, SENGAJA tidak disentuh (bukan bagian laporan ini).

**2) 4 kartu di Beranda dirasa kegedean, minta dikecilin — semuanya (William pilih semua pas ditanya):** kartu Progres (ring), 4 kotak Akses Cepat, kartu Ruang Kerja mode Grid, baris Ruang Kerja mode List. **Fix:** padding/ukuran ikon/ukuran font dikecilin proporsional di 4 tempat (`ProgressScreen.kt` — `CompletionRing` dapat parameter baru `size`/`stroke`/`fontSize`, SEMUA default ke nilai LAMA jadi tab Progres sendiri nol berubah; `BerandaDashboard.kt` — `ProgresRingRow` manggil `CompletionRing` dengan nilai lebih kecil + `AksesCepatItem`; `WorkspaceListScreen.kt` — `WorkspaceCardGrid` + `WorkspaceCard`). **CATATAN JUJUR:** angka-angka pengecilan ini tebakan terbaik yang proporsional, BUKAN diukur dari device beneran (sandbox ini nggak punya preview/emulator) — kalau hasilnya masih kurang kecil atau malah kebablasan, gampang disetel lagi, tinggal bilang bagian mana.

**Verifikasi:** script pengecekan kurung/brace tokenizer-aware lolos bersih di ke-4 file. **TETAP tidak ada compiler/emulator beneran** — status TIDAK DIUJI DI COMPILER.

**File yang berubah:** `ui/screens/ProgressScreen.kt`, `ui/screens/BerandaDashboard.kt`, `ui/screens/WorkspaceListScreen.kt`.

versionCode/versionName → 39/"2.2.53".

## 23 November 2026 — companion-v2.2.52-20261123 (FIX: gagal compile `EditorAiImageActions.kt` dari v2.2.51 — ROOT-CAUSE-CONFIRMED oleh build log asli William)

**William build companion-v2.2.51-20261123 di AndroidIDE dan kirim log Gradle asli lagi** — `:app:compileDebugKotlin FAILED`, 4 error, semuanya di file baru `editor/controller/EditorAiImageActions.kt`:
```
'public' function exposes its 'internal' return type argument 'Block'.
'public' function exposes its 'internal' parameter type 'BlockManager'.
'public' function exposes its 'internal' parameter type 'Block'.
'public' function exposes its 'internal' parameter type 'BlockManager'.
```

**Root cause:** ketiga fungsi baru (`focusedBlockSourceText`, `writeAiResultToBlock`, `appendImageMarkdownToFocusedBlock`) dideklarasikan `fun` polos (= public secara default), tapi menyebut `Block` (`internal sealed class`, editor/core/Block.kt) dan `BlockManager` (`internal class`, file yang sama) di parameter/return type-nya. Kotlin melarang deklarasi `public` menyebutkan tipe yang visibility-nya lebih tertutup (`internal`) di signature-nya — **kelas kesalahan yang SAMA** (level visibility ketinggalan pas kode dipindah ke permukaan/file baru) **dengan fix `JsonFileStore.kt` 22 Nov kemarin, tapi aturan Kotlin yang BEDA** (itu soal fungsi `inline` mengakses properti `private`; ini soal deklarasi `public` menyebut tipe `internal`). Pola yang sama juga berarti: setiap kali kode dipindah dari closure/method privat-dalam-kelas ke top-level function atau kelas baru, visibility-nya HARUS ikut diperiksa ulang secara eksplisit — bukan cuma disalin modifier lama (yang kemarin `private`, sekarang malah hilang jadi default-public) tanpa mengecek tipe-tipe yang disentuhnya.

**Fix (1 file, `EditorAiImageActions.kt`):** ketiga fungsi jadi `internal fun` (bukan `fun` polos) — `internal` cukup (dipanggil cuma dari `NotebookEditor.kt` dalam modul `app` yang sama; `internal` di Kotlin berlaku SE-MODUL bukan se-package, jadi package `ui.components` tetap bisa memanggil fungsi `internal` dari package `editor.controller`), dan levelnya sekarang konsisten dengan `Block`/`BlockManager` yang disentuhnya.

**Verifikasi:** script pengecekan kurung/brace tokenizer-aware lolos bersih; grep seluruh project konfirmasi nol deklarasi `fun` publik lain yang menyebut `Block`/`BlockManager` di signature-nya (pola yang sama tidak terulang di tempat lain). **BELUM diverifikasi oleh William lewat build ulang.**

**File yang berubah:** `editor/controller/EditorAiImageActions.kt` saja.

versionCode/versionName → 38/"2.2.52".

## 23 November 2026 — companion-v2.2.51-20261123 (Kelompok B audit SOLID, item #2 — ekstrak logic AI-action+image-insert dari NotebookEditor.kt, TIDAK DIUJI DI COMPILER)

**Lanjutan setelah William konfirmasi companion-v2.2.50 (split rotasi key/model GeminiService.kt) berhasil build.** Item #2 Kelompok B (Lapisan 3 #2 di laporan audit): `NotebookEditor.kt` (724 baris) — fungsi composable utamanya nyampur 5 hal (undo/redo, panggilan AI+error-toast, image-picker, derivasi status toolbar aktif, wiring layout). Arah audit: "keluarin logic AI-action+image-insert jadi fungsi/class biasa (non-Compose) yang nerima BlockManager+callback — pola sama kayak HistoryManager/BlockManager yang udah ada di package editor."

**Yang dikerjakan:** logic baca-teks-blok-yang-fokus (dualitas `Block.Text.nativeState.text` vs `Block.Quote.state.toMarkdown()`) + tulis-balik hasil (AI atau markdown gambar) ke blok itu — dulu inline di closure `applyAIAction()`/`imagePicker` (NotebookEditor.kt) — pindah ke **3 fungsi top-level baru** di file baru **`editor/controller/EditorAiImageActions.kt`**: `focusedBlockSourceText()`, `writeAiResultToBlock()`, `appendImageMarkdownToFocusedBlock()`. `NotebookEditor.kt` sekarang tinggal wiring Compose (state `aiLoading`, Toast, `scope.launch`) yang manggil fungsi-fungsi itu. **Satu hal yang dijaga ketat, bukan sekadar copy-paste:** pola asli "ambil blok fokus SEKALI SAJA sebelum suspend (nunggu AI balas), pakai referensi `Block` yang SAMA buat nulis hasilnya setelah suspend selesai" — supaya hasil AI tetap nempel ke blok yang BENAR biarpun user sempat pindah fokus ke blok lain selagi nunggu AI — dipertahankan persis (fungsi `focusedBlockSourceText()` mengembalikan `Pair<Block, String>`, bukan dicari ulang lewat `blockManager.focusedBlock()` yang kedua kalinya).

**Yang SENGAJA TIDAK disentuh ronde ini:** "derivasi status toolbar aktif" (duplikasi if/else NativeTextState-vs-RichTextState di badan `NotebookEditor()`, dekat baris `richActive`/`nativeActive`) — ini baca status FORMAT per-karakter yang harus reaktif tiap frame drag seleksi, beda sifat dari baca/tulis isi-blok yang cuma sekali jalan per aksi di atas, dan file ini sendiri sudah punya catatan panjang soal betapa sensitifnya bagian itu ke masalah performa (lihat komentar `EditorBlockList` soal kenapa dipisah v84) — tidak ikut dikerjakan item #2 ini, tetap di-skip sesuai cakupan audit (undo/redo & wiring layout juga tidak disentuh, itu bukan bagian dari "AI-action+image-insert").

**Verifikasi:** script pengecekan kurung/brace tokenizer-aware lolos bersih di kedua file; grep konfirmasi nol sisa logic duplikat (`nativeState.setMarkdown`/`state.setMarkdown`/pemanggilan `focusedBlock()` kedua di `NotebookEditor.kt` sekarang cuma tersisa SATU, buat toolbar status yang memang sengaja tidak dipindah). **TETAP tidak ada compiler/emulator beneran** — status TIDAK DIUJI DI COMPILER.

**File yang berubah:** `ui/components/NotebookEditor.kt`, `editor/controller/EditorAiImageActions.kt` (baru).

versionCode/versionName → 37/"2.2.51".

## 22 November 2026 — companion-v2.2.50-20261122 (Kelompok B audit SOLID, item #1 — pisah rotasi key/model dari GeminiService.kt, TIDAK DIUJI DI COMPILER)

**Lanjutan setelah William konfirmasi companion-v2.2.49 (fix JsonFileStore.kt) berhasil build** — Kelompok A resmi SELESAI & stabil di device. Mulai Kelompok B (lihat project doc `claude/audit-solid-21nov2026.md`), yang direkomendasikan dikerjakan **1 file per ronde**, bukan disapu sekaligus kayak Kelompok A (item-itemnya lebih besar/berisiko).

**Item #6 audit (split `GeminiService.kt`, 723 baris, nyampur 5 hal) dikerjakan SEBAGIAN ronde ini — sengaja, bukan kelupaan:** arah audit-nya ada dua — (a) "rotasi key/model jadi state holder sendiri", (b) "pisah transport dari business-logic kecilnya". **Cuma (a) yang dikerjakan ronde ini.** (b) ditunda jadi ronde terpisah karena fungsi error-mapping (`edgeFailure()`/`geminiError()`) dipakai silang oleh jalur edge-proxy DAN jalur langsung-ke-Gemini — pemisahannya lebih berisiko, butuh fokus sendiri, konsisten dengan rekomendasi audit sendiri soal "1 file per ronde" buat Kelompok B.

**Yang dikerjakan:** properti/fungsi rotasi key BYOK (`allKeys`, `keyIdx`, `currentKey()`, `rotateKey()`) + rotasi model Gemini (`MODELS`, `modelIdx`, `currentModel()`, `rotateModel()`) — dulu `private` langsung di `GeminiService` — pindah ke kelas baru **`network/GeminiKeyModelRotation.kt`**. `GeminiService` tetap punya properti/fungsi dengan nama PERSIS SAMA, tinggal didelegasikan ke satu instance (`rotation`) — badan `call()`/`embed()`/`chatStream()` **tidak perlu diubah**, kecuali **satu titik**: `modelIdx = 0` di dalam `call()` diganti jadi `resetModel()` (fungsi baru), karena `modelIdx` di `GeminiKeyModelRotation` sekarang `val` dengan setter privat (bukan `var` bebas-assign) — perbaikan encapsulation kecil yang nempel gratis, nol ubahan perilaku (hasil akhirnya identik, cuma titik mana yang boleh mengubah state-nya yang sekarang lebih terkontrol). Constructor `GeminiService(context, overrideKey)` TIDAK berubah — 3 titik pemanggilan (`AiEngine.kt` ×2, `AiUsageDebugActivity.kt` ×1) nol perubahan.

**Verifikasi:** script pengecekan kurung/brace tokenizer-aware lolos bersih di kedua file; grep konfirmasi nol sisa assignment `modelIdx = 0` langsung di kode aktif (cuma di komentar), dan nol file lain yang nyentuh internal `GeminiKeyModelRotation` selain `GeminiService.kt` sendiri. **TETAP tidak ada compiler/emulator beneran** — status TIDAK DIUJI DI COMPILER, sama kayak Kelompok A sebelum dikonfirmasi William.

**File yang berubah:** `network/GeminiService.kt`, `network/GeminiKeyModelRotation.kt` (baru).

versionCode/versionName → 36/"2.2.50".

## 22 November 2026 — companion-v2.2.49-20261122 (FIX: gagal compile `JsonFileStore.kt` dari v2.2.48 — ROOT-CAUSE-CONFIRMED oleh build log asli William)

**Beda penting dari hampir semua entri lain di changelog ini: ini BUKAN dugaan atau mitigasi defensif — William benar-benar nge-build `companion-v2.2.48-20261122` di AndroidIDE dan ngirim log build Gradle aslinya (`:app:assembleDebug`), dan log itu nunjukin error compile beneran, bukan simulasi/baca manual.** Ini pertama kalinya di seluruh histori project ini ada sinyal compiler sungguhan (bukan cuma script pengecekan kurung/brace saya).

**Errornya:** `:app:compileDebugKotlin FAILED`, 8 error identik — "Public-API inline function cannot access non-public-API property" — semuanya nunjuk ke `data/db/JsonFileStore.kt` (file baru dari refactor Kelompok A kemarin), baris 46/49/57(×2)/61/62/64/67.

**Root cause:** `JsonFileStore` kemarin ditulis sebagai `class JsonFileStore(private val dir: File, private val json: Json)` dengan method `load`/`save`/`loadMap` sebagai `inline fun <reified T>` TANPA modifier visibility (= public secara default, perlu buat `reified T` + supaya bisa dipanggil dari `LocalStorage.kt`). Kotlin MELARANG kombinasi ini: fungsi `inline` yang levelnya public/internal gak boleh menyentuh properti `private` di kelasnya sendiri, karena badan fungsi inline itu di-copy-paste ke titik pemanggilnya saat compile — kalau propertinya `private`, kode yang di-generate di `LocalStorage.kt` (di luar kelas ini) jadi coba akses sesuatu yang seharusnya gak boleh "dilihat" dari situ, dan compiler nolak. Ini KELOLOSAN saya kemarin: versi ASLI (sebelum dipecah) aman karena fungsi-fungsi ini DAN propertinya SAMA-SAMA `private` dalam satu kelas yang sama (`LocalStorage`) dan gak pernah dipanggil dari luar — begitu dipecah ke kelas `JsonFileStore` yang WAJIB dipanggil dari luar, level visibility fungsi & propertinya harus naik BARENGAN, dan saya cuma menaikkan levelnya fungsi, lupa propertinya.

**Fix (1 file, `JsonFileStore.kt`):** `private val dir`/`private val json` di constructor → `internal val dir`/`internal val json`; ke-5 method (`writeAtomic`, `quarantineCorruptFile`, `load`, `save`, `loadMap`) → `internal fun`/`internal inline fun`. `internal` dipilih (bukan `@PublishedApi internal` yang jadi opsi lain buat kasus kayak gini) karena lebih simpel dan cukup di sini — seluruh isi kelas ini memang cuma dipakai `LocalStorage.kt` dalam modul yang sama, bukan API publik app, jadi `internal` di kedua sisi (fungsi & properti) legal dan pas.

**Verifikasi:** grep ulang pastiin nggak ada sisa `private val dir`/`private val json` di kode aktif (cuma nongol di komentar penjelasan baru di file itu), plus script pengecekan kurung/brace tokenizer-aware lolos bersih. **BELUM diverifikasi oleh William lewat build ulang** — ini perbaikan langsung dari laporan error compiler ASLI-nya, jadi tingkat keyakinannya jauh lebih tinggi dari entri lain di changelog ini, tapi tetap perlu dikonfirmasi build-nya sukses di device.

**File yang berubah:** `data/db/JsonFileStore.kt` saja (fix murni visibility modifier + komentar, nol ubahan logic/perilaku lain).

versionCode/versionName → 35/"2.2.49".

## 21-22 November 2026 — companion-v2.2.48-20261122 (Kelompok A audit SOLID — pecah file/kelas gemuk, nol ubahan perilaku, TIDAK DIUJI DI COMPILER)

**Lanjutan dari audit SOLID menyeluruh (85 file) yang dikirim 21 Nov** (lihat project doc `claude/audit-solid-21nov2026.md` + catatan memori `audit-solid-21nov.md`) — William milih **"Kelompok A dulu di fix"**, yaitu 5 item tier termurah/teraman dari rencana rollout 3-tingkat (A/B/C) di laporan itu. Kelompok B (split GeminiService.kt, ekstraksi aksi-AI NotebookEditor.kt, dst.) dan Kelompok C (pecah AppViewModel.kt, `CrudStore<T>` generik, interface `BlockContent` buat editor) **BELUM dikerjakan** — nunggu Kelompok A ini dikonfirmasi jalan normal dulu di device sebelum lanjut.

**Prinsip ronde ini: SEMUA perubahan murni STRUKTUR (pecah file/kelas gemuk jadi lebih kecil & fokus satu tanggung jawab), BUKAN ubah perilaku apa pun.** Tiap fungsi/composable yang dipindah DISALIN ISI-NYA APA ADANYA — satu-satunya yang berubah biasanya cuma visibility (`private`→`internal`) atau cara manggilnya (jadi lewat instance kelas baru, misal `fileStore.save(...)` gantiin `save(...)`).

**5 refactor yang dikerjakan:**

1. **`WorkspaceListScreen.kt` (1086→679 baris) pecah jadi dua file.** Semua composable dasbor Beranda (`BerandaDashboard`, `GreetingHeader`, `TodoHariIniSection`/`Row`, `ProgresRingRow`, `AksesCepatRow`/`Item`, `LanjutkanCard`, `MateriTerbaruSection`/`RowItem`, `JadwalHariIniSection`/`TimelineRow`, data class `MateriTerbaruRow`) pindah ke file baru **`BerandaDashboard.kt`** (package sama, `ui.screens`). `JadwalEntryRow`, `scheduleEntryMinutes`, dan `ScheduleEntryDialog` (dulu nebeng di bawah `WorkspaceListScreen.kt`, dipakai bareng `JadwalScreen.kt`) pindah ke **`ui/components/CommonComponents.kt`** — tempat yang lebih pas karena genuinely dipakai bersama 2 layar. `WorkspaceKamuHeader` (toggle Grid/List) SENGAJA TETAP tinggal di `WorkspaceListScreen.kt` karena dipanggil langsung dari badan layar itu sendiri, bukan dari dalam dasbor. `JadwalScreen.kt` sendiri **tidak perlu diubah sama sekali** (sudah `import ui.components.*`, jadi otomatis kebaca).
2. **`MainActivity.kt`** — blok render dialog level-root (draftEditTarget/draftMatch/chapterPicker/newChapterPrompt, ~125 baris) diekstrak jadi composable terpisah `AppRootDialogs(vm)` di file yang sama. `RuangKerjaApp` sekarang murni ngatur drawer+NavHost+bottom-nav.
3. **`LocalStorage.kt` → kelas baru `JsonFileStore`** (file baru `data/db/JsonFileStore.kt`). Helper I/O mentah (`writeAtomic`, `quarantineCorruptFile`, `load`, `save`, `loadMap`) pindah ke sana; `LocalStorage` sekarang cuma fokus aturan bisnis per-entity. **Satu hal yang BUKAN sekadar copy-paste:** karena `coreJob`/`heavyJob` (keduanya `ioScope.async {...}`, langsung jalan saat properti diinisialisasi) manggil `fileStore.load(...)`, properti `fileStore` WAJIB dideklarasikan SEBELUM `ioScope`/`coreJob`/`heavyJob` di urutan teks file (properti Kotlin diinisialisasi berurutan) — kalau tidak, ada risiko race construction (coroutine sempat jalan sebelum `fileStore` siap). Sudah ditaruh di urutan yang benar (lihat komentar `[PENTING]` di file itu). Trio CRUD per-entity **tidak disentuh** (itu scope Kelompok C).
4. **`ReportPdfBuilder.kt` — DRY fix kutipan blockquote.** Dua baris yang sebelumnya diketik ulang inline (`line.trim().removePrefix(">").trim()` dkk) sekarang manggil fungsi bersama baru `stripQuotePrefix()` di `util/MarkdownLines.kt`. **Catatan penting:** ini **BUKAN** reuse dari `stripQuotePrefix` yang udah ada di `editor/controller/BlockManager.kt` — pas dicek ulang teliti, punya `BlockManager` ternyata sedikit beda aturan whitespace-nya (cuma buang satu spasi setelah `>`, bukan trim penuh), dan `BlockManager.kt` itu file yang baru dapet hotfix sensitif soal crash Materi (v2.2.47) — jadi SENGAJA dibuat fungsi baru terpisah di `util/`, bukan disatuin, biar nggak ikut ubah perilaku parsing editor yang baru aja distabilkan.
5. **`AiEngine.kt` → kelas baru `AiSettingsStore`** (file baru `network/AiSettingsStore.kt`). Logic SharedPreferences BYOK (`advancedEnabled`, `savedCustomConfig`, `saveCustomConfig`, `clearCustomConfig`, `chatThinkingLevel`) pindah ke sana. `AiEngine` tetap ekspos properti/fungsi publik dengan nama & signature PERSIS SAMA (cuma didelegasikan ke `settingsStore`) — jadi `SettingsScreen.kt`/`AppViewModel.kt` (yang manggil lewat `vm.ai.xxx`) **tidak perlu diubah sama sekali**.

**Verifikasi (TETAP tanpa compiler/emulator, sandbox ini nggak punya Android SDK/Gradle):** dibaca manual tiap file yang disentuh, DAN kali ini pengecekan kurung/brace pakai script Python yang lebih teliti dari ronde-ronde sebelumnya — bukan cuma hitung jumlah karakter `(`/`)`/`{`/`}`/`[`/`]` mentah (gampang salah-alarm di file sepadat ini yang banyak komentar prosa panjang berbahasa Indonesia pakai tanda kurung bebas), tapi scanner yang paham komentar `//`/`/* */` dan string literal, jadi nge-cek kurung di KODE-nya doang. Semua 10 file yang disentuh/baru lolos bersih. Tetap **tidak ada jaminan compile beneran** — baru kebukti kalau William build di AndroidIDE.

**File yang berubah:** `WorkspaceListScreen.kt`, `BerandaDashboard.kt` (baru), `ui/components/CommonComponents.kt`, `MainActivity.kt`, `data/db/LocalStorage.kt`, `data/db/JsonFileStore.kt` (baru), `util/MarkdownLines.kt`, `report/ReportPdfBuilder.kt`, `network/AiEngine.kt`, `network/AiSettingsStore.kt` (baru).

versionCode/versionName → 34/"2.2.48".

## 20 November 2026 — companion-v2.2.47-20261120 (MITIGASI DEFENSIF materi tertentu force-close pas dibuka — BELUM root-cause-confirmed)

**Laporan BARU dari William, terpisah dari investigasi icon-launch-crash v2.2.46 di atas:** (1) setelah uninstall+install ulang, app sempat normal lagi; (2) TAPI buka salah satu Materi spesifik bikin force-close ("materinya nggak bisa dibuka") — dugaan awal William: "pengelola data lokal nya yang ngasih data dengan batch besar." Materi itu sudah diekspor+dihapus dari cloud & lokal, tapi masih "FC kadang" setelahnya.

**Materi yang crash itu di-share ke saya (file export `.md`-nya) — 1 artikel berita ~2.950 karakter, isinya: judul `#`, 3 baris metadata **bold**, subjudul `##`, beberapa paragraf, **satu baris kutipan blockquote (`> "..."`)**, dan baris tag **bold** di akhir. Diaudit alurnya dari nol, BUKAN langsung nebak "data batch":**

1. Materi dibuka lewat `TabMateri.kt` → `vm.openEditor(...)` → `NotebookEditorScreen` → `NotebookEditor(initialContent = mat.content, ...)` → `parseBlocks(initialContent)` (`BlockManager.kt`). **Bukan soal volume/batch data** — ini satu Materi ~3KB, bukan daftar besar, dan fungsi `allChaptersOnce`/`allMaterialsOnce` (v2.2.44, sempat dicurigai di v2.2.46) cuma dibaca pas Beranda, bukan pas buka Materi — jalurnya beda sama sekali.
2. Isi persis Materi itu disimulasikan (ditulis ulang logicnya di Python, dijalankan terhadap isi file export asli — bukan nebak manual) lewat parser markdown milik kita sendiri (`MarkdownStyleCodec.kt`/`NativeTextState.kt`, yang nangani heading # ## + bold **teks**): **AMAN, nol exception, semua rentang heading/bold valid.** Jalur ini BUKAN penyebabnya.
3. Satu titik yang TIDAK bisa diverifikasi dengan cara sama: baris blockquote (`> "Jensen melakukan..."`) itu diproses lewat `Block.Quote` → `RichTextState().setMarkdown(...)` — API dari **library pihak luar** (`com.mohamedrejeb.richeditor:richeditor-compose:1.0.0-rc14`), source-nya nggak ada di project ini buat diaudit baris-per-baris kayak kode sendiri. Petunjuk tidak langsung yang mengarah ke sini (lihat catatan lama di `Block.kt`): fitur "Kotak Contoh" (blockquote) SELAMA INI cuma pernah kebagian isi pendek & terkontrol dari toolbar (`insertQuoteAtCursor()` selalu mulai dari placeholder "Contoh: ") — **blockquote panjang & bebas hasil impor URL (kayak kutipan Musk di artikel ini) adalah jalur yang belum pernah "teruji" lewat API ini sebelumnya.**

**INI BUKAN PERBAIKAN ROOT-CAUSE-CONFIRMED — belum ada stack trace crash asli dari device (masih sama seperti v2.2.46, Log App/LogWire belum berhasil diaktifkan).** Tapi ini satu-satunya titik di seluruh alur buka-Materi yang (a) memproses teks BEBAS dari materinya sendiri DAN (b) lewat kode pihak luar yang nggak bisa diperiksa — jadi kandidat paling masuk akal yang tersisa setelah semua jalur milik sendiri dibuktikan aman.

**Diperbaiki (1 file, `BlockManager.kt`, fungsi `parseBlocks()`):** pembuatan `Block.Quote` dibungkus try-catch. Kalau `RichTextState.setMarkdown()` throw APAPUN, baris blockquote itu jatuh jadi `Block.Text` biasa (prefix `"> "` ikut terbawa apa adanya per baris — **data tetap utuh**, cuma kehilangan tampilan kotak kutipannya) — **daripada bikin seluruh app force-close pas Materi itu dibuka.** Konsisten & aman dipakai ulang: kalau materinya disimpan lagi lalu dibuka lagi, hasilnya tetap sama (bukan crash-loop).

**Pertanyaan balik buat William (penting, nentuin apa masih ada masalah lain):**
1. "Masih FC kadang" setelah hapus Materi itu — itu force-close pas BUKA MATERI LAIN (ada Materi lain yang juga punya kutipan/blockquote panjang hasil impor?), atau force-close pas BUKA APLIKASI dari ICON (issue v2.2.46 yang terpisah, belum tentu beres)? Dua hal ini kemungkinan BUKAN bug yang sama.
2. Kalau nemu lagi Materi yang force-close pas dibuka, tolong jangan dihapus dulu — export aja (tombol share pas mode pilih) terus kirim ke sini, biar bisa dicek beneran dulu baris mana yang bikin crash, bukan nebak lagi.
3. Pertanyaan v2.2.46 yang belum terjawab TETAP ditunggu: isi error "Hasil Build" jam 18:40:54, dan progress toggle "Enable LogWire"/tab "Log App".

versionCode/versionName → 33/"2.2.47". Verifikasi masih statis (simulasi Python terhadap isi Materi asli + baca ulang manual + brace/paren-balance) — sandbox tetap nggak punya Android SDK/Gradle/emulator/richeditor-compose source buat tes beneran.

## 20 November 2026 — companion-v2.2.46-20261120 (MITIGASI DEFENSIF app nggak bisa dibuka — BELUM root-cause-confirmed)

**Lanjutan laporan William setelah pasang v2.2.45: app nggak bisa dibuka dari ICON (nyangkut lama di splash screen lalu force-close TANPA pesan error sama sekali — "kayak ngumpulin data besar dalam satu waktu dan force close karena kelebihan beban"), TAPI sukses dibuka lewat tombol Run di AndroidIDE (nggak ada splash, layar gelap sebentar, lebih cepat).**

**INI BUKAN PERBAIKAN ROOT-CAUSE-CONFIRMED.** Log yang dikirim William (19 Nov, tab "Log IDE") sudah dicek — isinya cuma log operasional Gradle/editor AndroidIDE sendiri (project init, build, buka file), SAMA SEKALI tidak ada stack trace/exception dari aplikasinya sendiri. Dari log itu ketemu 1 temuan terpisah yang masih perlu diklarifikasi: William sempat mengedit `AndroidManifest.xml` sendiri (18:02) lalu ada SATU build `:app:assembleDebug` yang GAGAL (`Failed to run`, 18:40:54) — belum jelas apakah edit itu penyebabnya atau tidak terkait. Belum dapat log yang benar (tab "Log App", perlu toggle "Enable LogWire" terpisah dari toggle "IDE logs" yang sudah dicoba) buat lihat stack trace force-close-nya langsung.

**Yang dikerjakan (1 file, `WorkspaceListScreen.kt`) — mitigasi berdasarkan dugaan yang masuk akal, BUKAN tebakan acak:** komputasi `materiTerbaru` (section "Materi Terbaru", fitur BARU v2.2.44 — nyortir SEMUA `allMaterials` LINTAS-WORKSPACE, beda dari `materials` biasa yang ke-scope 1 workspace) tadinya dihitung LANGSUNG di body `@Composable` lewat `remember{}` — jalan di MAIN THREAD, tiap Beranda pertama kali dirender. Kalau data materi William sudah menumpuk banyak (sudah dipakai berbulan-bulan), ini kerjaan yang lumayan berat — cocok dengan deskripsi gejala "ngumpulin data besar sekaligus", dan cocok juga dengan kenapa lewat Run AndroidIDE (kemungkinan device lebih longgar resource-nya saat itu) bisa lolos sedangkan lewat cold-start dari icon (bersaing resource sama app lain yang sedang jalan) tidak. Dipindah ke `LaunchedEffect` + `Dispatchers.Default` (coroutine background, bukan main thread) — hasil akhirnya identik, cuma telat sepersekian detik ditampilkan, TIDAK ADA risiko regresi dari perubahan ini walau ternyata ini bukan akar masalah sebenarnya.

**TOLONG, sebelum ronde berikutnya:**
1. Apa yang diubah di `AndroidManifest.xml` (18:02)? Ada hubungannya dengan investigasi ini atau coba-coba hal lain?
2. Build `:app:assembleDebug` yang gagal (18:40:54) itu — pesan error compile-nya apa (cek tab "Hasil Build")?
3. Kalau sempat, nyalain toggle "Enable LogWire" (terpisah dari "IDE logs switch" yang kemarin), reproduksi force-close dari icon lagi, kirim isi tab **"Log App"** (bukan "Log IDE") — itu yang beneran punya stack trace aplikasinya.

versionCode/versionName → 32/"2.2.46". Verifikasi masih statis.

## 19 November 2026 — companion-v2.2.45-20261119 (HOTFIX nav bawah nutupin layar)

**HOTFIX — William lapor setelah pasang v2.2.44: "Layar utama nutupin bottom menu beranda."** Akar masalah ketemu & dikonfirmASI tanpa perlu nebak-nebak device, karena penyebabnya sudah ditulis sendiri sebagai risiko belum teruji di CHANGELOG v2.2.44 poin 5: `Modifier.height(64.dp)` yang ditempel ke `NavigationBar` (`MainActivity.kt`) buat "bikin jadi sedikit lebih kecil".

**Kenapa itu penyebabnya:** `NavigationBar` bawaan Material3 nge-reserve ruang buat system navigation/gesture bar lewat `windowInsetsPadding()` DI DALAM `Row`-nya sendiri, sebelum konten ikon+label — jadi tinggi TOTAL yang dia butuhin sebenarnya = tinggi konten (ikon+label, minimal 80dp hardcoded di Material3, tidak ada parameter publik buat override) DITAMBAH tinggi inset system bar (beda-beda per device/mode navigasi, bisa >64dp sendirian di navigasi 3-tombol). `Modifier.height(64.dp)` yang ditempel ke `Surface` terluarnya numpuk konten+inset itu jadi dipaksa muat di satu angka tetap 64dp — di device yang insetnya saja sudah lebih dari 64dp, ruang yang tersisa buat ikon+label habis kesedot inset, sementara `Scaffold` induk (`RuangKerjaApp`) sudah kadung mengukur "tinggi NavigationBar" = 64dp itu buat menentukan padding bawah `NavHost` — mismatch ini yang kebaca sebagai konten Beranda "nutupin" bottom bar.

**Diperbaiki (1 file, `MainActivity.kt`):** `Modifier.height(64.dp)` dibuang, `NavigationBar` balik ke tinggi otomatis Material3 (sudah terbukti aman di seluruh histori proyek ini — nol laporan masalah serupa sebelum baris itu ditambahkan 18 Nov). Ikon 20dp & label 11sp (dua perubahan "sedikit lebih kecil" yang lain dari v2.2.44) TETAP DIBIARIN — keduanya murni ukuran konten di dalam Row, tidak menyentuh perhitungan inset, jadi bukan sumber masalah ini.

**Konsekuensi:** bottom nav balik sedikit lebih tinggi dari target 64dp semula (kembali ke ~80dp + inset bawaan Material3). Material3 tidak punya cara resmi untuk mengecilkan `NavigationBar` di bawah 80dp tanpa membangun bottom bar sendiri dari nol (bukan `NavigationBar` bawaan) — kalau "sedikit lebih kecil" masih jadi prioritas setelah hotfix ini terkonfirmasi beres, itu ronde terpisah, bukan nambal angka `.height()` lagi.

**Verifikasi masih statis** (brace/paren-balance + baca ulang manual blok yang diubah) — sandbox ini tetap tidak punya Android SDK/Gradle/emulator/device fisik. Mohon konfirmasi setelah dipasang: (1) bottom nav Beranda/Aktivitas/Jadwal sudah tidak ketutup/ketimpa konten lagi, (2) label 3 tab (terutama "Aktivitas") tidak kepotong di tinggi barunya.

## 19 November 2026 — companion-v2.2.44-20261119 (Redesain nav + Beranda tahap 2, fitur Favorit)

**Redesain lanjutan — bukan hotfix. Setelah v2.2.43 dikonfirmasi BERHASIL benerin force-close v2.2.42, William minta UI RKR dipoles pakai skill desain UI/UX ("UI RKR tuh sedikit kuno"), dikasih 2 gambar referensi, lalu lewat beberapa ronde tanya-jawab dipastikan Gambar 2 (yang lebih baru) jadi arah final — BUKAN Gambar 1 yang jadi dasar redesain Beranda v2.2.42/43. Scope: seluruh app bertahap, mulai dari nav bawah + Beranda, langsung ke kode (tanpa mockup/preview dulu).**

**Yang DIKERJAKAN — 4 file BARU, 5 file diubah:**

1. **`MainActivity.kt` — nav bawah 3 tab.** Dulu home/tasks/progress (Beranda/Tugas/Progres), sekarang home/activity/schedule (Beranda/Aktivitas/Jadwal), sesuai instruksi eksplisit: *"Nav bar kan? Bikin 3 aja, beranda, aktivitas, kalender atau jadwal. Dan buat jadi sedikit lebih kecil."* Rute `"tasks"`/`"progress"` **TIDAK dihapus** dari `NavHost` — tetap hidup apa adanya, cuma lepas dari `TABS`/bottom-nav (`"tasks"` masih dituju dari Akses Cepat "Todo List" baru di Beranda; `"progress"` sekarang **tidak ada pintu masuk UI sama sekali** — lihat bagian TIDAK dikerjakan). Rute `"favorit"` baru ditambah (bukan tab, layar "push" biasa kayak `workspace/{id}`). `NavigationBar` diperkecil: tinggi 80dp→64dp, ikon 24dp→20dp, label 12sp→11sp (nilai arbitrer saya sendiri buat "sedikit lebih kecil" — gampang di-tweak kalau kurang/kelewat kecil di device asli).
2. **`ui/screens/AktivitasScreen.kt` (file BARU).** Placeholder KOSONG sesuai jawaban eksplisit William: *"Aktivitas itu sebenarnya progres cuma kan bar progres udah di beranda, bisa bikin jadi halaman kosong aja dulu, lupa aku."* Isinya cuma ikon+teks "masih kosong" — nol dependensi data, nol asumsi soal bakal dipakai buat apa nanti.
3. **`ui/screens/JadwalScreen.kt` (file BARU) — layar Kalender/Jadwal PENUH.** Promosi `ScheduleEntry` dari sekadar "Jadwal Hari Ini" di Beranda jadi layar tab tersendiri: SEMUA jadwal berulang mingguan, dikelompokkan per hari (Senin..Minggu, hari ini ditandai). Tambah/ubah/hapus REUSE `ScheduleEntryDialog` dari `WorkspaceListScreen.kt` **apa adanya** (baru diubah `private`→`internal` di sana, begitu juga `JadwalEntryRow`/`scheduleEntryMinutes`) — nol logic/validasi baru, biar perilaku simpan/hapus jadwal dari sini 100% konsisten sama dari Beranda, bukan 2 implementasi kebetulan mirip yang bisa menyimpang.
4. **Fitur "Favorit" (BARU, lintas SEMUA jenis data)** — sesuai instruksi eksplisit: *"Yang bisa di masukkan ke favorit itu semua, tapi nanti di dalam favorit ada kategori nya sendiri, dan itu di tandai dengan icon heart, atau hati(love)."*
   - **`data/db/Entities.kt`** — field BARU `favorited: Boolean = false` di 5 entity: `Workspace`, `Chapter`, `Material`, `Task`, `Draft`. **SENGAJA terpisah** dari field `pinned` yang sudah ada di `Workspace`/`Material` (beda makna/pemakaian — `pinned` ngatur urutan tampil, `favorited` nandain buat muncul di layar Favorit — nyentuh yang satu nggak ganggu yang lain). Default `false`, data lama otomatis kebaca `false` (kotlinx.serialization, field baru dengan default aman dari JSON lama tanpa key ini).
   - **`data/db/LocalStorage.kt`** — `allMaterialsFlow()`/`allChaptersFlow()` BARU (versi GLOBAL lintas-workspace, dipakai juga buat "Materi Terbaru" di Beranda, poin 5).
   - **`data/AppRepository.kt`** — wrapper tipis buat 2 flow di atas.
   - **`viewmodel/AppViewModel.kt`** — `allChapters`/`allMaterials` StateFlow BARU (beda dari `chapters`/`materials` yang sudah ada, yang ke-*scope* ke Bab/Ruang-Kerja yang lagi dibuka) + 5 fungsi `toggleFavoriteWorkspace/Chapter/Material/Task/Draft()`.
   - **`ui/screens/FavoritScreen.kt` (file BARU)** — layar Favorit, dikategorikan per jenis (Ruang Kerja/Bab/Materi/Tugas/Draft), ikon hati (merah kalau favorit, reuse `Danger` dari theme) buat toggle. Navigasi per jenis (lihat BELUM DIUJI — asumsi pemetaan tujuan).
5. **`ui/screens/WorkspaceListScreen.kt` (Beranda) — rebuild total sesuai Gambar 2:**
   - **Header BARU** — ikon buku + wordmark "RKR", Cari, lonceng Notifikasi, Profil (4 ikon, dari 5 sebelumnya: Menu/salam-judul/Cari/Grid-List/Pengaturan). **Menu & Grid-List TIDAK dihapus dari app, cuma pindah tempat** — Menu (buka drawer, isinya daftar Draft) sekarang lewat Akses Cepat "Draft" baru; Grid-List pindah jadi tombol kecil di sebelah label "Workspace Kamu". Ikon "Profil" murni pengganti visual ikon Pengaturan lama (`onSettings` yang sama persis) — app ini TIDAK punya layar Profil tersendiri (`AuthUser` cuma `id`/`email`/`accessToken`, nggak ada nama tampilan). Bonus: `onNotifications` yang SUDAH terpasang sejak lama dari `MainActivity.kt` tapi belum pernah benar-benar dipanggil di badan layar ini, SEKARANG baru benar-benar dipakai (lonceng notifikasi).
   - **Salam + tagline** (BARU, pindah dari header) — netral, TANPA nama personal (sesuai keterbatasan `AuthUser` di atas).
   - **Progres** — TETAP, nol ubahan (ring `CompletionRing` + hitung selesai/aktif).
   - **"Todo Hari Ini"** (BARU) — checklist Task tenggat-hari-ini yang SEKARANG **interaktif** (tap buat nyentang, reuse `vm.toggleTask`, pola identik `TaskScreen.kt`). Sebelumnya tugas hari-ini cuma ditampilkan statis, digabung tampilannya ke "Jadwal Hari Ini" — sekarang dipisah jadi section sendiri.
   - **Akses Cepat** — diganti total dari Workspace/AI (2 item) jadi **Draft/Favorit/Kalender/Todo List** (4 item), persis instruksi William. "AI" **SEKARANG TIDAK ADA pintu masuk global sama sekali** (bukan dari tab, Akses Cepat, atau kartu Beranda) — murni lewat tab Diskusi di dalam sebuah Bab, sesuai instruksi eksplisit: *"Cuma lewat dalam sebuah Bab (buka Bab → tab Diskusi)."*
   - **"Lanjutkan"** — TETAP, nol ubahan (kartu bab terakhir dibuka).
   - **"Materi Terbaru"** (BARU) — materi LINTAS semua workspace, diurut terbaru diubah, dibatasi 5. Section ini **sembunyi total** kalau belum ada materi sama sekali (keputusan desain saya sendiri, belum dikonfirmasi William).
   - **"Workspace Kamu"** — label section BARU di atas daftar Ruang Kerja yang sudah ada (daftarnya sendiri **nol ubahan** — `WorkspaceCard`/`WorkspaceCardGrid`/empty-state/urutan `pinned` semua apa adanya), satu-satunya pengganti akses Workspace yang dulu di Akses Cepat. Toggle Grid/List pindah ke sebelah label ini.
   - **"Jadwal Hari Ini"** — gaya **TIMELINE** (titik+garis vertikal penghubung antar baris jam, ganti kartu-dalam-kartu). **Sekarang murni `ScheduleEntry`** — Task tenggat-hari-ini yang dulu digabung tampilannya ke sini sudah pindah ke "Todo Hari Ini" di atas (`JadwalTaskRow` lama DIHAPUS, bukan dibiarkan jadi kode mati).

**TIDAK dikerjakan di ronde ini:**
- Rute `"progress"` (tab Progres lama) jadi **tidak punya pintu masuk UI sama sekali** setelah lepas dari bottom-nav — ring Progres TETAP ada (poin Beranda di atas), tapi grep saya di `WorkspaceListScreen.kt` tidak menemukan satu pun `nav.navigate("progress")`, jadi ring itu kemungkinan besar memang bukan tombol-navigasi sebelumnya juga. Rute & `ProgressScreen.kt` sendiri TIDAK disentuh sama sekali, cuma jadi "nganggur" buat sementara. **Mohon konfirmasi apakah ini memang dikehendaki** — kalau William mau ada jalan masuk ke layar Progres detail, tinggal bilang mau ditaruh di mana.
- Layar lain (`TaskScreen.kt`, `ProgressScreen.kt`, `ChapterDetailScreen.kt`, dst.) **TIDAK disentuh isinya sama sekali** — redesain ronde ini scope-nya nav bawah + Beranda + Favorit + Jadwal penuh + Aktivitas placeholder saja, sesuai "seluruh app, bertahap" (satu bagian per ronde).
- `TimePickerDialog` native, integrasi kalender HP/Google Calendar, sinkronisasi `ScheduleEntry` ke cloud — semua masih seperti v2.2.42/43 (scope sengaja dijaga kecil, belum diminta).
- Drag-reorder atau kustomisasi urutan "Materi Terbaru"/"Workspace Kamu" — keduanya murni otomatis (terbaru-diubah / urutan `pinned` yang sudah ada).

**BELUM DIUJI BENERAN — sama seperti selalu, sandbox ini tidak ada Android SDK/Gradle/emulator/device fisik.** Brace/paren-balance script lulus di SEMUA 9 file Kotlin yang disentuh (`MainActivity.kt`, `WorkspaceListScreen.kt`, `AktivitasScreen.kt`, `JadwalScreen.kt`, `FavoritScreen.kt`, `Entities.kt`, `LocalStorage.kt`, `AppRepository.kt`, `AppViewModel.kt`, `Strings.kt`), dan saya baca ulang manual tiap blok yang diubah. **Beberapa hal JUJUR masih asumsi saya sendiri, mohon jadi prioritas pas William coba build:**
1. **3 nama ikon baru belum pernah saya pakai sebelumnya di codebase ini**: `Icons.Outlined.MenuBook`, `Icons.Outlined.NotificationsNone`, `Icons.Outlined.AccountCircle` (header baru), `Icons.Outlined.History` (tab Aktivitas), `Icons.Default.CalendarToday` (tab Jadwal) — nama standar Material Icons, wildcard import `icons.filled.*`/`icons.outlined.*` sudah ada di semua file terkait, tapi belum ada compiler buat benar-benar memverifikasi nama-nama ini valid.
2. **Connector garis vertikal "Jadwal Hari Ini" gaya timeline** (`JadwalTimelineRow`) pakai idiom Compose `Modifier.height(IntrinsicSize.Min)` + `weight(1f)` buat nyambungin titik antar baris — idiom yang sudah terbukti umum dipakai buat timeline di Compose, tapi belum pernah saya render beneran di sandbox ini. Kalau visualnya aneh/kepotong, connector-nya yang paling mungkin jadi sumbernya.
3. **Pemetaan 4 tombol Akses Cepat baru (Draft/Favorit/Kalender/Todo List) ke tujuan konkretnya ADALAH ASUMSI SAYA SENDIRI** — belum dikonfirmasi eksplisit satu-satu oleh William: Draft→buka drawer (isinya daftar Draft, sama kayak Menu header lama), Favorit→layar Favorit baru, Kalender→layar Jadwal/Kalender penuh baru (BUKAN cuma scroll ke Jadwal Hari Ini di Beranda), Todo List→layar Tugas (SEMUA tugas, beda dari checklist "Todo Hari Ini" yang cuma tenggat hari ini).
4. **Navigasi dari layar Favorit buat Materi & Tugas** diarahkan ke Bab induk / layar Tugas (bukan ke item spesifiknya) karena codebase ini memang tidak punya rute detail per-Materi atau per-Tugas — keterbatasan ini saya tulis apa adanya di komentar `FavoritScreen.kt`, bukan disembunyikan.
5. **Tinggi `NavigationBar` 64dp** buat "sedikit lebih kecil" itu angka saya sendiri, belum ada cara saya verifikasi label 3 tab baru (terutama "Aktivitas", paling panjang) tidak kepotong di tinggi segitu.
6. **Ukuran `app/build.gradle` dkk tidak disentuh** di luar `versionCode`/`versionName` — murni bump rutin seperti biasa.

## 17 November 2026 — companion-v2.2.43-20261117 (HOTFIX force-close v2.2.42)

**HOTFIX darurat — William lapor app force-close total setelah pasang v2.2.42: build sukses, APK kesinstal, tapi app nyangkut di splash screen lalu "ditendang keluar" TANPA pesan error/toast/pop-up apa pun, dan logcat di AndroidIDE-nya tidak berfungsi jadi tidak ada stack trace yang bisa diambil. Saya TIDAK punya bukti log sama sekali soal baris mana persisnya yang gagal — delivery ini adalah patch defensif berbasis analisis, BUKAN perbaikan akar masalah yang terkonfirmasi.**

**Kenapa strateginya defensif (bukan "satu baris ini penyebabnya, sudah diperbaiki"):** tanpa logcat, saya tidak bisa tahu PERSIS baris mana yang throw. Yang saya tahu: (1) gejala "nyangkut splash lalu ditendang" + build sukses + instal sukses sangat konsisten dengan exception yang terlempar di tengah proses startup/composition pertama Beranda (layar pembuka app) — titik di mana SEMUA kode baru saya di v2.2.42 pasti jalan; (2) banyak HP Android (terutama custom ROM seperti MIUI/ColorOS yang umum dipakai di Indonesia) menonaktifkan dialog sistem "Aplikasi berhenti" secara default, jadi "tidak ada pesan apa pun, langsung ke-kick" itu SESUAI dengan crash biasa yang disupresi device, bukan sesuatu yang eksotis. Daripada menebak satu baris lalu ternyata salah dan William harus coba lagi dari nol, SEMUA jalur kode baru yang jalan TANPA SYARAT setiap Beranda dirender/app baru nyala dibungkus try/catch dengan fallback aman — kalau pun tebakan saya soal baris penyebabnya salah, app seharusnya tetap TIDAK crash (paling buruk: fitur baru diam-diam tidak muncul, bukan seluruh app mati).

**Yang DIKERJAKAN (semua di 3 file yang sama dari v2.2.42, TIDAK ada file baru):**
1. **`ui/screens/WorkspaceListScreen.kt`** — `todayDow`/`todayStr` (dipakai filter "Jadwal Hari Ini") dibungkus try/catch, fallback `0`/`""`. **Ini kandidat PALING DICURIGAI**: `DateUtils.currentZoned().dayOfWeek.value` baris BARU yang belum pernah dipakai di mana pun di codebase ini sebelumnya, jalan TANPA SYARAT di setiap render Beranda (layar pembuka app), dan saya tidak punya salinan `util/DateUtils.kt` buat memastikan perilakunya di runtime (build sukses cuma membuktikan tipe/propertinya ADA, bukan bahwa ia tidak pernah throw).
2. **`data/db/LocalStorage.kt`** — `_scheduleEntries.value = scheduleDef.await()` di `coreJob` dibungkus try/catch. **Catatan jujur:** saya baca ulang implementasi `load<T>()` yang sebenarnya dan ini SECARA LOGIKA TIDAK MUNGKIN throw untuk file yang belum ada (`schedule_entries.json` baru — pasti belum ada di HP manapun sebelum update ini) karena ada early-return `emptyList()` SEBELUM percobaan deserialisasi apa pun. Dibungkus tetap, sebagai jaring pengaman tambahan yang hampir pasti tidak perlu, bukan karena saya curiga ini penyebabnya.
3. **`viewmodel/AppViewModel.kt`** — 3 titik dibungkus try/catch: (a) `init{}` — pemanggilan `resolveLastChapterCard(prefs.getString("last_chapter_id", null))`; (b) isi fungsi `resolveLastChapterCard()` sendiri (`repo.chapter()`, `repo.allWorkspacesOnce()`); (c) baris serupa di akhir `selectChapter()`. **Kandidat kedua yang DICURIGAI, mungkin SAMA KUATNYA dengan #1 di atas**: `resolveLastChapterCard()` dipanggil dari `init{}` SETIAP app baru nyala, dan untuk user yang sudah pernah pakai app ini sebelumnya (seperti William — `last_chapter_id` di SharedPreferences-nya kemungkinan besar SUDAH TERISI dari pemakaian lama sebelum update ini), fungsi ini langsung jalan penuh di awal startup, bukan cuma kondisi kosong/baru-install. Kalau `repo.chapter()`/`repo.allWorkspacesOnce()` gagal karena alasan apa pun di data William yang sebenarnya, ini jadi kandidat yang sama relevannya dengan DateUtils.

**TIDAK dikerjakan di hotfix ini:**
- TIDAK menyentuh ulang `ScheduleEntry`/`Entities.kt`/`AppRepository.kt`/`ProgressScreen.kt` — tidak ada perubahan baru di 4 file ini dari v2.2.42, dan analisis saya tidak menemukan jalur berisiko di sana (lihat entri 17 Nov sebelumnya buat detail apa yang berubah di file-file itu).
- TIDAK membongkar/menulis ulang fitur Jadwal Hari Ini/Beranda — scope hotfix ini MURNI defensif (try/catch), nol perubahan logika/tampilan.
- TIDAK ada opsi rollback otomatis ke v2.2.41 disiapkan di delivery ini — kalau hotfix ini TETAP force-close, opsi paling aman berikutnya adalah minta saya siapkan build v2.2.41 (SEBELUM redesain Beranda) buat William pasang ulang sambil kita cari cara dapat logcat yang beneran (misal lewat Termux + ADB wireless, karena logcat bawaan AndroidIDE-nya bermasalah) — bukan tebak-tebakan lagi.

**BELUM DIUJI BENERAN — sama seperti selalu, sandbox ini tidak ada Android SDK/Gradle/emulator/device fisik.** Balance-check brace/paren lulus di 3 file yang diubah (`AppViewModel.kt`, `LocalStorage.kt`, `WorkspaceListScreen.kt`), dan saya baca ulang manual tiap blok try/catch yang ditambah buat pastikan strukturnya benar (tidak cuma lolos hitung kurung). **INI TETAP BUKAN JAMINAN app ini akan kebuka normal di HP William** — kalau call stack sebenarnya BUKAN salah satu dari jalur yang saya bungkus di atas (misalnya crash terjadi di kode LAMA yang tidak saya sentuh sama sekali, atau di luar Kotlin — native crash, out-of-memory, dsb.), hotfix ini tidak akan menyelesaikan apa-apa, dan kita butuh logcat beneran buat lanjut.

## 17 November 2026 — companion-v2.2.42-20261117

**Redesain Beranda + fitur BARU "Jadwal Hari Ini" — bukan cuma poles kosmetik. Progres ring, Akses Cepat (Workspace/AI), kartu "Lanjutkan" (bab terakhir dibuka), dan jadwal berulang mingguan (ScheduleEntry, entity baru, lokal-only) sekarang beneran ada, bukan cuma ngikutin gambar.**

Lanjutan dari permintaan "poles UI" 16 Nov kemarin — begitu mulai kerjain Beranda, ketauan blocker nyata (bukan ditunda sengaja): file `HomeDrawer.kt` yang saya kira Beranda ternyata cuma drawer menu, dan bahkan tebakan kedua (`WorkspaceListScreen.kt` versi lama saya) juga salah — Beranda yang SEBENARNYA sekarang cuma daftar Workspace polos, TIDAK PERNAH ada Todo/Jadwal/Akses-Cepat sama sekali, di kedua gambar referensi maupun di source aslinya. William konfirmasi: fitur-fitur itu memang belum ada, minta dibikinkan BENERAN. Scope final dikonfirmasi 2 ronde tanya-jawab terpisah: (1) Jadwal jadi fitur BARU yang terhubung tapi tetap terpisah dari Task; (2) Akses Cepat cuma Workspace+AI (Kalender dibuang — "kesalahan desain" kata William, Catatan sudah ada di dalam Bab/Workspace, bukan fitur terpisah); (3) semua teks "belajar" diganti netral — RKR ditegaskan BUKAN aplikasi belajar.

**Yang DIKERJAKAN:**
1. **`data/db/Entities.kt` — `ScheduleEntry` (entity BARU).** Jadwal berulang MINGGUAN (bukan tanggal spesifik) — `title`, `startTime`/`endTime` ("HH:mm", teks bebas), `location`, `daysOfWeek: Set<Int>` (konvensi `java.time.DayOfWeek.value`, 1=Senin..7=Minggu). **Lokal-only, SENGAJA tidak ikut `SyncManager`** — pola persis `ChatThread`/`MaterialChunk` yang sudah ada (tidak disinkron ke Supabase/device lain). Kalau nanti mau disinkron, itu perubahan skema terpisah yang sengaja TIDAK disentuh putaran ini tanpa diskusi dulu.
2. **`data/db/LocalStorage.kt`** — `_scheduleEntries` StateFlow ikut `coreJob` (bukan `heavyJob` — ini data "inti" Beranda, harus siap begitu app kebuka, bukan nunggu lazy-load kayak histori chat). CRUD (`scheduleEntriesFlow`/`insertScheduleEntry`/`updateScheduleEntry`/`deleteScheduleEntry`) pola identik `Task`. Ditambahkan ke `wipeAllLocalData()` — WAJIB, kalau kelewat data jadwal bisa nyangkut lintas akun di HP yang sama (persis kelas bug yang jadi alasan fungsi itu ada).
3. **`data/AppRepository.kt`** — wrapper tipis `scheduleEntries()`/`insertScheduleEntry`/`updateScheduleEntry`/`deleteScheduleEntry`, pola `ChatThread` (tanpa `syncMeta`, lokal murni).
4. **`viewmodel/AppViewModel.kt`**: (a) `scheduleEntries` StateFlow + 3 fungsi CRUD, sama simpel kayak Task tapi TANPA integrasi kalender/notifikasi (scope sengaja dibatasi). (b) **"Terakhir dibuka" (`last_chapter_id`, SharedPreferences)** — dicatat di SATU titik: `selectChapter()` (satu-satunya tempat user "membuka" bab), pola persis `last_active_date`/`markStudiedToday()` yang sudah ada. Dipulihkan lagi pas app baru nyala (`init{}`) lewat `resolveLastChapterCard()`. Dipakai kartu "Lanjutkan" & akses cepat "AI" di Beranda.
5. **`ui/screens/ProgressScreen.kt`** — **SATU kata diubah**: `CompletionRing` dari `private` jadi `internal`, isinya TIDAK disentuh sama sekali. Biar Beranda pakai cincin progres yang SAMA PERSIS, bukan implementasi Canvas kedua yang kebetulan mirip tapi diam-diam bisa beda kalau salah satu diubah nanti.
6. **`ui/screens/WorkspaceListScreen.kt` (Beranda sebenarnya) — redesain utama:**
   - **Progres** — ring `CompletionRing` (poin 5) + hitung selesai/aktif, reuse logic persis tab Progres.
   - **Akses Cepat** — "Workspace" buka overlay pencarian yang sudah ada (cara tercepat "akses cepat" ke satu Ruang Kerja tertentu, bukan scroll ke bawah — kita SUDAH di layar Workspace); "AI" lanjut ke LAYAR bab terakhir dibuka (mendarat di tab default bab itu, **bukan dipaksa ke tab Diskusi spesifik** — lihat catatan jujur di bawah), nonaktif kalau belum pernah buka bab apa pun.
   - **"Lanjutkan"** — kartu bab terakhir dibuka. Bar progresnya JUJUR: rasio tugas selesai di RUANG KERJA bab itu berada (bukan progres per-bab — itu memang tidak ada datanya sama sekali di model data), label teks eksplisit bilang "...di ruang kerja ini" biar tidak kesan presisi yang sebenarnya tidak ada.
   - **"Jadwal Hari Ini"** — daftar GABUNGAN: `ScheduleEntry` hari ini (dicocokkan `daysOfWeek`, diurutkan jam) + `Task` yang deadline-nya hari ini (status belum selesai). Dua model data TETAP terpisah (Task tidak diubah sama sekali) — cuma TAMPILANNYA digabung, sesuai "terhubung tapi terpisah". Tombol "+" & tap baris buka dialog tambah/ubah (nama, jam mulai/selesai, lokasi, hari — chip Sen-Min). Jam SENGAJA teks bebas, BUKAN `TimePickerDialog` Material3 (keputusan sadar jaga risiko kecil, lihat BELUM DIUJI).
   - Dasbor di atas ditaruh di DALAM `LazyColumn`/`LazyVerticalGrid` yang sudah ada (item pertama, pakai `GridItemSpan(maxLineSpan)` di mode grid) — ikut ke-scroll bareng daftar Workspace, TETAP tampil walau belum ada Ruang Kerja sama sekali (empty-state sekarang `LazyColumn` juga, bukan `Box` statis).
   - Teks "progres belajar"/"materi belajar" di empty-state & menu "+" diganti netral.

**TIDAK dikerjakan di delivery ini (sesuai scope dikonfirmasi):**
- Kalender & Catatan di desain referensi — SENGAJA tidak diikutin (konfirmasi eksplisit William).
- Sinkronisasi `ScheduleEntry` ke Supabase/device lain — lokal-only murni, sama seperti histori Diskusi.
- Integrasi kalender HP/Google Calendar & notifikasi pengingat buat `ScheduleEntry` — Task sudah punya ini, `ScheduleEntry` sengaja belum (scope dijaga kecil).
- `TimePickerDialog` native buat jam mulai/selesai — masih teks bebas placeholder "08:00". Follow-up masuk akal buat ronde berikutnya kalau William mau.
- Rename "Progres Belajar" di judul tab Progres sendiri (`ProgressScreen.kt`) — instruksi "RKR bukan aplikasi belajar" muncul di konteks Beranda, jadi saya BATASI perubahan teks ke Beranda + satu baris empty-state yang jelas-jelas di Beranda juga. Kalau William mau judul tab Progres ikut diganti, itu tinggal bilang.
- Akses cepat "AI" & kartu "Lanjutkan" mendarat di tab DEFAULT layar bab (bukan dipaksa buka tab Diskusi) — saya sengaja TIDAK sentuh `ChapterDetailScreen.kt` (tidak punya salinan terkini file itu sama sekali, beda dari 3 file yang William kirim), daripada nebak API pemilihan-tab-nya dan berisiko salah. Kalau mau dipaksa ke Diskusi, saya perlu lihat file itu dulu.

**BELUM DIUJI BENERAN** — sandbox ini tidak ada Android SDK/Gradle/emulator, sama seperti 2 pengiriman sebelumnya. 6 file di atas diverifikasi SATU-SATU: brace/paren-balance script lulus semua, dan dibaca ulang baris-per-baris buat cek pola CRUD/StateFlow/import konsisten sama file asli yang William kirim (bukan ditulis dari ingatan/tebakan struktur lama). **Tiga asumsi yang JUJUR belum bisa saya pastikan tanpa compiler asli, mohon jadi prioritas pas William coba build:**
1. **`DateUtils.currentZoned().dayOfWeek.value`** (dipakai nentuin jadwal hari apa) — saya tidak punya salinan `util/DateUtils.kt`, cuma tahu dari pemakaian `.hour` yang sudah ada di `WorkspaceListScreen.kt` kalau fungsi ini kemungkinan besar balikin `java.time.ZonedDateTime` (yang punya `.dayOfWeek.value` standar). Kalau ternyata BUKAN tipe itu, baris ini GAGAL COMPILE, bukan cuma salah tampil — ini risiko paling nyata di pengiriman ini.
2. **Pencocokan "tugas deadline hari ini"** — dicocokkan `task.deadline == DateUtils.todayDateString()` (string sama persis, BUKAN parsing tanggal manual). Kalau format `Task.deadline` ternyata beda dari `todayDateString()`, daftarnya cuma tampil KOSONG (gagal aman, bukan salah data/crash) — tapi berarti fitur ini belum beneran kelihatan sampai formatnya dicocokkan.
3. **Ikon `Icons.Outlined.Forum`/`Icons.Outlined.AccessTime`** — dua ikon baru yang belum pernah dipakai di manapun di codebase ini sebelumnya (beda dari ikon lain yang saya reuse dari file yang sudah terbukti jalan). Material Icons Extended kemungkinan besar sudah jadi dependency (banyak ikon "jarang" lain sudah dipakai: `PictureAsPdf`, `IosShare`, dst.), tapi dua nama ini spesifik belum pernah dicoba.

Belum ada perubahan apa pun ke `MainActivity.kt` — akses cepat "AI"/"Lanjutkan" reuse callback `onOpenChapter` yang SUDAH ADA (sama kayak cara buka bab dari tempat lain), jadi tidak perlu nambah rute/parameter baru sama sekali.

## 16 November 2026 — companion-v2.2.41-20261116

**Animasi halus buat streaming Diskusi — teks gak lagi "tiba-tiba banyak", dan layar ikut turun selama AI masih nulis. Murni lapisan UI (`TabDiskusi.kt`), TIDAK ada perubahan ke kontrak/logic streaming v2.2.40 kemarin.**

Permintaan William: poles UI + "animasi dinamis" buat Diskusi, plus (terpisah) poles Beranda pakai referensi desain yang dikirim. **Beranda BELUM dikerjakan putaran ini** — lihat catatan di bawah, ini bukan lupa, tapi blocker nyata yang ketauan pas mulai: file `HomeDrawer.kt` yang saya kira Beranda ternyata cuma drawer menu (hamburger), bukan tab Beranda — dan tab Beranda yang sebenarnya (rute `"home"`, kemungkinan besar `WorkspaceListScreen.kt` yang isinya sudah jauh berkembang dari salinan saya yang terakhir, Okt) sama sekali tidak ada versi akuratnya di saya. Daripada menebak dan berisiko menimpa pekerjaan yang lebih baru, ini saya tahan dulu — mohon William kirim file Beranda yang sekarang.

**Yang DIKERJAKAN (Diskusi, `ui/screens/TabDiskusi.kt`):**
1. **`rememberRevealedText()` (baru, private, di dalam file ini saja)** — reveal teks assistant secara animasi pakai `Animatable<Float>`, bukan langsung tampilin `msg.text` penuh tiap recomposition. Kenapa perlu: provider yang beneran native-streaming (Gemini/Cloudflare/SiliconFlow/OpenRouter) sudah kirim delta kecil2 dari sononya, TAPI provider fallback yang buffered (groq/nvidia/zai/cohere/aionlabs — lihat §3.1 audit streaming 14 Nov) kirim SATU delta besar isi jawaban lengkap sekaligus — kalau ditampilkan apa adanya, persis keluhan "tiba-tiba banyak". Animasi dihitung dari PANJANG teks yang berubah (±12ms/karakter, dibatasi 80ms–1200ms biar delta raksasa tetap kebaca cepat, gak bikin nunggu lama), target yang terus bergerak (delta baru nyusul sebelum animasi lama kelar) otomatis "dikejar" ulang oleh `Animatable` tanpa logic cancel/restart manual. Reset checkpoint (teks mengecil, lihat `AppViewModel.sendChat`) di-snap langsung, bukan dianimasikan mundur (bakal aneh dilihat). **`msg.text` di StateFlow/penyimpanan sama sekali tidak disentuh** — ini murni versi yang DITAMPILKAN; begitu status bukan STREAMING lagi, fungsi ini dilewati total, riwayat lama tampil instan tanpa biaya animasi.
2. **`Modifier.animateContentSize()` di bubble pesan** — tinggi bubble yang sedang tumbuh (pas streaming) sekarang ikut dianimasikan, gak loncat kotak tiap delta masuk.
3. **Auto-scroll lanjutan selama streaming** — efek `LaunchedEffect(msgs.size)` yang sudah ada SEBELUMNYA cuma jalan pas jumlah pesan berubah (placeholder baru dibuat), bukan pas placeholder itu TUMBUH (teksnya makin panjang tanpa `msgs.size` berubah) — jadi list berhenti ikut turun begitu placeholder streaming sudah ada. Efek baru, keyed ke panjang teks pesan yang sedang STREAMING, menutup ini. **Sengaja cuma jalan kalau user lagi dekat posisi paling bawah** (`isNearBottom`, dicek dari `listState.layoutInfo`) — kalau user scroll ke atas baca riwayat lama di tengah streaming, tidak dipaksa balik ke bawah tiap delta masuk (pola umum aplikasi chat, biar gak ganggu).

**BELUM DIUJI BENERAN** — sama seperti v2.2.40, sandbox ini tidak punya Android SDK/Gradle/emulator. 1 file ini (`TabDiskusi.kt`) diverifikasi statis saja (brace-balance script lulus, dibaca ulang baris-per-baris). Dua hal yang jujurnya butuh mata beneran di device buat dinilai (bukan sesuatu yang bisa dipastikan dari baca kode): (a) apakah kecepatan reveal (~12ms/karakter) terasa pas — bisa jadi kecepetan/kelambatan di device asli, gampang diubah angkanya kalau perlu; (b) perilaku auto-scroll pas provider ganti-ganti (Reset event) — teks sempat mengecil lalu tumbuh lagi, belum ada cara nyata buat lihat ini "beneran kerasa mulus" tanpa device + provider yang sengaja digagalin.

## 15 November 2026 — companion-v2.2.40-20261115

**Streaming native buat Diskusi (TAHAP 2 dari rencana "STREAMING DISKUSI + CHECKPOINT ANTAR-PROVIDER") — teks jawaban AI sekarang muncul kata-per-kata, bukan nunggu lengkap baru tampil sekaligus. Tombol stop beneran motong koneksi, bukan cuma sembunyiin UI.**

Lanjutan dari dokumen planning 1029-baris William (14 Nov) — TAHAP 1 (audit klaim dokumen ke source live `ai-proxy` v52 + source Android v2.2.39 asli, bukan asumsi) sudah dilaporkan terpisah di `claude/audit-rencana-streaming-checkpoint-14nov2026.md`. Dua pertanyaan scope dikonfirmasi William sebelum ngerjain: (1) cakupan **jalur default/shared-key aja dulu** — BYOK (API key sendiri) TIDAK disentuh putaran ini; (2) baseline kerja **persis zip v2.2.39 yang terakhir dikirim**, belum ada perubahan manual dari William.

1. **Kontrak event baru, `network/ChatStreamEvent.kt` (BARU).** Sealed class 6 varian (`Status`/`Delta`/`Reset`/`Done`/`ServerError`/`Heartbeat`) — representasi Kotlin yang sudah di-parse dari event SSE mentah (`status`/`delta`/`reset`/`done`/`error`/`ping`, sesuai yang dikonfirmasi ada di `streaming/handler.ts` server), biar kode di atasnya (ViewModel) gak perlu pegang JSON mentah.
2. **`GeminiService.kt` — jalur SSE beneran, `chatStream()`/`callEdgeProxyStream()`.** Sebelumnya SEMUA pemanggilan ke `ai-proxy` (`edgePost()`/`call()`) murni `.execute()` blocking, nunggu response LENGKAP baru balik — dan Call OkHttp-nya tidak pernah disimpan, jadi gak ada cara motongnya dari luar. Sekarang pakai `callbackFlow` + simpan `Call` yang lagi jalan + baca `response.body?.source()` baris-per-baris (SSE manual, BUKAN pakai library `okhttp-sse` — sengaja, biar gak nambah dependency baru yang belum pernah diuji di proyek ini) + `awaitClose { call.cancel() }` — ini yang bikin tombol stop beneran bisa motong koneksi jaringan, bukan cuma berhenti dengerin di sisi app. BYOK (`backendFor(cfg)`) TIDAK disentuh — tetap jalur lama sepenuhnya.
3. **`AiEngine.kt` — `chatStream()` nyatuin dua jalur di balik satu interface `Flow<ChatStreamEvent>`.** Default → beneran streaming dari `GeminiService.chatStream()`. BYOK → tetap manggil `backendFor(cfg).chat()` yang lama (non-streaming, nunggu lengkap), hasilnya "dibungkus" jadi 1 `Delta` + 1 `Done` biar ViewModel di atasnya gak perlu tau bedanya — BYOK kelihatan dari luar kayak streaming yang "selesai sekaligus di awal", bukan beneran token-per-token (jujur: ini SIMULASI tampilan, bukan streaming asli, buat jalur BYOK).
4. **`ChatMsg.status` (field baru, default `"COMPLETED"`)** — `STREAMING`/`COMPLETED`/`FAILED`/`CANCELLED`. Default value jaga kompatibilitas mundur ke `chat_messages.json` lama (pesan lama otomatis kebaca `COMPLETED`, gak perlu migrasi). **Pakai field ini buat nutup bug laten yang baru ketauan**: riwayat yang dikirim balik ke AI sekarang DIFILTER `role=="user" || status=="COMPLETED"` — sebelumnya (v2.2.39 ke bawah) pesan assistant APAPUN ikut keriwayat termasuk yang isinya "Error: ..." dari kegagalan sebelumnya, ikut dibaca AI seolah itu jawaban valid.
5. **`LocalStorage.updateChatMessage()` + `AppRepository.updateChatMessage()` (BARU)** — upsert (update kalau ID sudah ada, append kalau belum), beda dari `insertChatMessage` yang lama (murni append). Dibutuhkan karena 1 pesan assistant yang lagi di-stream berubah berkali-kali (nambah teks tiap delta) sebelum akhirnya "selesai".
6. **`AppViewModel.sendChat()` — ditulis ulang total.** Nyimpen `Job` (`chatJob`, baru) + `cancelChat()` (baru, dipanggil tombol stop) → `chatJob?.cancel()`. Placeholder pesan assistant kosong (`status=STREAMING`) dibikin SEKALI di awal, lalu di-`update` tiap event `Delta` masuk (bukan insert baru tiap delta). `Reset` (server minta mulai ulang dari provider lain — TAHAP 3 belum ada, jadi `keepText` masih selalu `null`/`strategy=restart_from_beginning`) ngosongin teks yang udah numpuk. `Done` → status `COMPLETED`. Error dari provider (event `ServerError`) → status `FAILED`. **Penanganan cancel vs error dipisah eksplisit** (`CancellationException` beda catch block dari `Exception` biasa) — kalau disatukan, user nge-tap stop bakal kesimpen seolah itu error beneran. Tulisan pembersihan pas cancel dibungkus `withContext(NonCancellable){...}` (kalau tidak, tulisan itu sendiri langsung kena cancel juga sebelum sempat kesimpen).
7. **`TabDiskusi.kt` — UI.** Spinner kecil nempel di bubble pesan yang statusnya `STREAMING` (ganti spinner mengambang generik yang lama, yang sekarang cuma muncul kalau belum ada bubble streaming sama sekali). Tombol kirim berubah jadi tombol stop (`Icons.Filled.Stop`) selama AI lagi jawab.
8. **TIDAK dikerjakan di delivery ini** (sesuai TAHAP 2 scope): checkpoint/continuation beneran di server (TAHAP 3 — `ai-proxy` SAAT INI masih restart dari awal total tiap provider gagal, SAMA SEKALI belum ada logic simpan-sebagian/lanjutkan; event `reset` dari server juga masih hardcoded `strategy:"restart_from_beginning"`, belum punya field `keepText`), deteksi duplikat-prefix provider pengganti, dan testing TAHAP 4 (24 skenario backend + 27 skenario Android dari dokumen asli).

**BELUM DIUJI BENERAN — PENTING, baca sebelum pakai:** sandbox sesi ini TETAP tidak punya akses Android SDK/Gradle/emulator (sama seperti seluruh pengiriman sebelumnya), jadi 8 file Kotlin di atas HANYA diverifikasi secara statis: (a) script Python custom ngecek keseimbangan brace/paren/bracket di semua file, (b) dibaca ulang baris-per-baris dari disk (bukan dari ingatan) buat nangkep kesalahan logic, (c) penalaran manual soal perilaku `callbackFlow`/`Flow`/coroutine scope/OkHttp `Call` dicocokkan ke definisi enum/class asli yang ada di source, BUKAN diasumsikan. **Satu bug nyata ketemu & diperbaiki pas verifikasi** (lihat poin 4 di atas — cabang error "assistant belum sempat dibuat" sempat lupa set `status=FAILED` eksplisit, yang kalau lolos bakal bikin pesan error ikut kefilter sebagai `COMPLETED` dan balik lagi ke masalah yang sama yang lagi diperbaiki). **WAJIB**: `./gradlew :app:assembleDebug` dulu, lalu coba beneran di device/emulator — kirim 1 pesan chat (liat teksnya muncul nyicil, bukan sekaligus), terus coba tap tombol stop di tengah jawaban (liat beneran berhenti, bukan cuma UI diem tapi koneksi jalan terus di background). Belum ada satupun dari ini yang diuji real — semua di atas hasil pembacaan source + penalaran, bukan hasil run.

## 13 November 2026 — companion-v2.2.39-20261113

Redesain sistem + UI Diskusi — permintaan William: "ubah sistem sama UI diskusi, bisa pilih
level thinking, ada history message, sama kayak ai chat pada umumnya." Scope diklarifikasi lewat
3 pertanyaan sebelum dikerjakan: histori → **banyak thread bisa di-switch (kayak ChatGPT)**,
bukan cuma 1 percakapan permanen; level thinking → **reasoning effort 1 model (Gemini)**, bukan
pemilihan model/provider lain; server → **TIDAK disentuh**, cukup dilaporkan apa yang dibutuhkan.

1. **Histori multi-thread, persisten.** Diskusi dulu 1 percakapan per bab, murni di memori
   (`AppViewModel._chat`), ke-reset total tiap ganti bab/tutup app. Sekarang: entity baru
   `ChatThread` (judul otomatis dari pesan pertama) + `ChatMsg` diperluas (id/threadId/
   createdAt) — persisten via `LocalStorage` (`chat_threads.json`/`chat_messages.json`, pola
   sama seperti chunk RAG: lokal-only, SENGAJA tidak ikut `SyncManager`). Buka bab otomatis
   melanjutkan thread yang TERAKHIR dipakai (bukan selalu kosong). Thread baru baru benar-benar
   dibuat pas pesan pertama dikirim (lazy), bukan langsung pas tap "+ Percakapan baru" — biar
   gak numpuk thread kosong. Cascade delete (hapus bab/workspace) dan wipe-saat-ganti-akun ikut
   diperbarui supaya thread+pesan Diskusi tidak jadi yatim/bocor ke akun lain.
2. **Pilih level thinking Gemini (Default/Rendah/Sedang/Tinggi).** Tersimpan di SharedPreferences
   (`AiEngine.chatThinkingLevel`, lintas-sesi). Dialirkan ke `GeminiService` via
   `AiBackend.chat()`/`PromptedAiBackend.complete()` (parameter trailing opsional — 7 fitur AI
   lain sama sekali tidak berubah pemanggilannya). **HANYA berlaku ke model Gemini generasi 3+**
   (`thinkingConfig.thinkingLevel`) — dikonfirmasi langsung ke dokumentasi resmi
   `generateContent` (field ini eksplisit error kalau dikirim ke model Gemini 2.5), dan
   `GeminiService.MODELS`/ai-proxy `GEMINI_MODELS` mencampur generasi 2.5 & 3.x sebagai
   fallback satu sama lain — jadi SENGAJA dikosongkan tiap giliran fallback jatuh ke model 2.5,
   bukan dipaksa kirim & bikin request itu pasti error.
   - **Jalur BYOK (API key Gemini sendiri, Pengaturan > Lanjutan): LANGSUNG BERFUNGSI** —
     panggilan REST ke Gemini dari app ini sendiri yang membangun `thinkingConfig`.
   - **Jalur bawaan (lewat edge function `ai-proxy`, mayoritas pengguna): BELUM berfungsi.**
     Field `thinkingLevel` SUDAH dikirim ke server (`EdgeChatReq`), tapi `ai-proxy/index.ts`
     saat ini TIDAK membaca/meneruskannya ke Gemini sama sekali (dicek langsung ke source
     server yang live, bukan asumsi) — server SENGAJA TIDAK diubah sesuai permintaan eksplisit
     William ("jangan ubah kode server, beri tahu saja apa yang dibutuhkan"). Spek patch yang
     persis dibutuhkan (signature `callGemini`/`createProviderCalls`, dan catatan PENTING soal
     `generationConfig` yang harus dipindah ke DALAM loop model, bukan dibangun sekali di luar
     loop seperti sekarang) ditulis di `claude/keputusan-implementasi-ai-proxy-04nov2026.md` §16.
   - UI (chip "Thinking: …" di header Diskusi) tetap SELALU tampil apa adanya di kedua jalur —
     bukan disembunyikan pas mode bawaan aktif — disertai catatan kecil jujur soal cakupan ini
     di dropdown-nya (yang harus dihapus begitu server sudah diupdate).
3. **UI Diskusi**: baris header baru — kiri: dropdown riwayat thread (buka/pilih/hapus,
   + "Percakapan baru"), kanan: chip level thinking. `LazyColumn` pesan sekarang pakai
   `key = { it.id }` (sebelumnya tanpa key sama sekali).
4. **TIDAK dikerjakan di delivery ini** (sesuai scope yang dikonfirmasi): rename thread manual,
   model-picker (provider/model lain selain Gemini), patch server `ai-proxy`.

(server, bukan APK — TIDAK ada perubahan kode server; spek patch tertulis, belum diterapkan)

## 12 November 2026 — companion-v2.2.38-20261112 (2)

**Tahap 1 "REKOMENDASI FINAL ARSITEKTUR": tutup 4 titik yang nampilin Markdown mentah + 2 gap di renderer custom yang sudah ada.**

Audit jalur rendering materi (dipicu dokumen arsitektur 12 Nov) — RKR sudah punya renderer Markdown sendiri (`MarkdownText()` di `ui/components/MarkdownRenderer.kt`, dipakai di bubble chat Diskusi & Ringkasan bab), tapi 4 tempat lain masih nampilin konten mentah lewat `Text()` polos tanpa lewat renderer sama sekali:

- **`TabMateri.kt` — `materialDisplayTitle()`:** sebelumnya cuma strip `#`/`##`/`###` di depan + `**` kalau kebetulan nutup satu baris penuh — bold di tengah baris/list marker/dkk tetap lolos mentah. Sekarang pakai `markdownToPlainPreview()` (baru, `util/MarkdownPreview.kt`) yang nutup semua kasus itu.
- **`TabMateri.kt` — preview konten di kartu list materi:** sebelumnya `mat.content` ditampilin mentah (cuma newline→spasi). Sekarang lewat `markdownToPlainPreview()` juga sebelum `.take(90)`.
- **`TabFlashcard.kt` — front/back flashcard:** bisa berisi hasil "Bantu AI" (`generateFlashcards`). Sekarang lewat `MarkdownInlineText()` (baru, di file renderer yang sama) — render bold/italic/strikethrough/kode, bukan tampil mentah.
- **`TabMindMap.kt` — catatan node:** bisa berisi hasil "Buat/Lengkapi dengan AI". Sama, sekarang lewat `MarkdownInlineText()`.

`MarkdownInlineText()` dan `markdownToPlainPreview()` beda tujuan: yang pertama buat field teks pendek yang masih butuh styling (flashcard/mind map, pakai ulang `mdInline()` yang sudah ada), yang kedua buat preview/judul SATU BARIS yang cuma butuh String polos bersih (kartu materi). Dua-duanya SENGAJA tidak menangani struktur blok (heading/tabel/code-block/gambar) — bukan lupa, field-field ini memang tidak diharapkan punya struktur dokumen.

**2 gap ditambahin ke `mdInline()`/`MarkdownText()` (berlaku juga buat Diskusi & Ringkasan, bukan cuma 4 titik di atas):** link `[teks](url)` sebelumnya tidak ditangani sama sekali (tampil mentah persis) — sekarang teksnya ditampilkan bergaris-bawah + warna aksen (SENGAJA belum bisa diketuk buka URL, di luar scope perbaikan ini). Horizontal divider (`---`/`***`/`___`) sebelumnya jatuh ke paragraf biasa — sekarang dirender `HorizontalDivider`.

**Keputusan arsitektur (persetujuan William):** pertahankan & perluas renderer custom yang sudah ada, BUKAN ganti ke library `com.mikepenz:multiplatform-markdown-renderer` yang direkomendasikan dokumen arsitektur (proyek ini kompatibel — pure Android, ada modul `-m3`/`-coil3` — tapi dependency baru belum terbukti teruji di Kotlin 2.3.21 proyek ini; renderer custom sudah battle-tested). Opsi library tetap terbuka buat dipertimbangkan terpisah nanti.

**BELUM DIUJI** — sandbox sesi ini masih sama sekali tidak bisa jalanin `./gradlew` (lihat alasan di entri v2.2.37 di bawah). Kelima file (1 baru, 4 diubah) ditulis & ditelusuri manual tanpa compiler, dicek brace/paren/bracket balance via script — WAJIB `./gradlew :app:assembleDebug` dulu di AndroidIDE, terutama cek `mdInline()` (fungsi yang paling sering kepanggil, sekarang nambah 1 branch baru) dan `MarkdownInlineText()`/`markdownToPlainPreview()` (API baru, dipanggil dari 4 lokasi).

**[KOREKSI, 12 Nov — hasil `assembleDebug` William]** Build beneran dijalanin, 2 error compile di `MarkdownRenderer.kt` (baris `mdInline()`): branch link baru pakai `color = AppAccent`, padahal `AppAccent` itu `@Composable get()` (baca `MaterialTheme.colorScheme.primary`) — gak bisa dibaca dari `mdInline()` yang sengaja BUKAN `@Composable` (persis kenapa branch bold/italic/strikethrough/underline/code dari awal cuma pakai warna hardcode atau gak ada warna sama sekali). Diperbaiki: warna dibuang dari span link, sisa `textDecoration = TextDecoration.Underline` doang (garis-bawah aja udah cukup nunjukkin "ini link", konsisten sama pola underline/strikethrough yang juga gak pakai warna). `versionCode`/`versionName` TETAP 24/2.2.38 (bukan bump baru — ini nyelesaiin v2.2.38 yang sama, bukan kerjaan baru). Sisa 4 file lain gak disentuh sama sekali. Masih WAJIB di-build ulang buat mastiin bersih sekarang.

Item lain di Tahap 1 (dari 5 langkah di dokumen arsitektur) masih terbuka: integrasi renderer AST pihak ketiga (ditunda, lihat keputusan di atas), dan pengujian visual heading/tabel/list/code-block/gambar (butuh device asli).

## 12 November 2026 — companion-v2.2.37-20261112

**Perbaikan chunking RAG (paragraf panjang kepotong jadi 1 chunk raksasa) + validasi embedding sebelum simpan + skip RAG buat basa-basi.**

Ngerjain "PLANNING IMPLEMENTASI RKR: PERBAIKAN RAG, CHUNKING, DAN AUTOMATIC EMBEDDING" dari William — 3 perubahan, semuanya di klien Android (sesuai arahan eksplisit buat gak nyentuh Supabase/ai-proxy putaran ini):

- **`ChunkRetrieval.kt` — `chunkText()` sekarang mecah paragraf yang sendirian > 900 karakter.** Sebelumnya: chunking cuma mecah per-baris-kosong lalu gabung-sampe-pas, TANPA pernah ngecek apakah 1 paragraf sendirian udah lebih gede dari target — paragraf 5.000 karakter tanpa baris kosong di tengah bisa lolos jadi 1 chunk raksasa, bikin embedding-nya "rata-rata" kebanyakan topik sekaligus (similarity search jadi kurang presisi). Sekarang: `splitOversizedParagraph()` + `findBreakPoint()` (prioritas titik potong: baris kosong > baris baru > akhir kalimat > spasi, baru jatuh ke potong-per-karakter kalau beneran gak ada titik potong layak) motong paragraf kepanjangan DULU sebelum ikut logika gabung yang lama — invariant "setiap chunk <= 900 karakter" sekarang selalu kejaga. `safeCharCut()` jaga surrogate pair emoji/Unicode astral biar gak kepotong di tengah jadi karakter korup. `cosineSimilarity()`/`topKSimilar()` TIDAK disentuh sama sekali.
- **`ChunkRetrievalTest.kt` — BARU, 10 unit test** persis sesuai 10 skenario di dokumen planning (kosong, 1 paragraf pendek, gabung paragraf pendek, paragraf panjang kepecah, gak ada chunk > 900, gak ada kata hilang, urutan kepertahanin, teks spasi doang, Unicode/emoji, 1 kata raksasa tanpa spasi). Cek "kata hilang" pakai tokenisasi + exact-match set, bukan `.contains()` mentah (`.contains()` bisa salah lolos — "kata1" itu substring dari "kata10").
- **`AppViewModel.kt` — validasi embedding sebelum disimpan + skip RAG buat obrolan basa-basi.** `reindexMaterial()`: sekarang nolak nyimpen kalau jumlah vector embedding yang balik gak sama dengan jumlah chunk, atau ada embedding yang dimensinya bukan 768, atau ada nilai non-finite (NaN/Infinity) — sebelumnya hasil yang cacat bisa aja ikut kesimpen tanpa ketahuan. `sendChat()`: pertanyaan "basa-basi" (salam, makasih, konfirmasi pendek, pertanyaan identitas — daftar tertutup di `SIMPLE_CHAT_PATTERNS`) sekarang skip retrieval RAG sama sekali (`isSimpleChatTurn()`, baru, `internal` biar gampang dicek kalau perlu) — sebelumnya tiap giliran chat selalu manggil `buildRagContext()` walau pertanyaannya cuma "halo"/"makasih", buang-buang panggilan embedding.

**BELUM DIUJI — PENTING:** sandbox sesi ini gak bisa jalanin `./gradlew` sama sekali (dicoba 2 cara: wrapper minta Gradle 9.0.0 yang gak ke-cache dan network ke-block 403; fallback ke Gradle 8.14.3 bawaan sandbox juga gagal karena Android Gradle Plugin 8.13.2 gak ketemu di repo manapun, semua butuh network yang diblokir). Ketiga file di atas ditulis & ditelusuri manual tanpa compiler sama sekali, sama kayak putaran audit-audit sebelumnya — WAJIB dijalanin `./gradlew :app:testDebugUnitTest` dulu di AndroidIDE sebelum dipercaya beneran lulus.

`versionCode`/`versionName` dibump (22→23, 2.2.36→2.2.37) walau belum tervalidasi build — konsisten sama konvensi satu versi per pengiriman di proyek ini (lihat entri 29 Okt v2.2.35 di bawah, test-only tapi tetap dibump).

## 4-5 November 2026 — companion-v2.2.36-20261105

**Routing ai-proxy diubah total dari 1 rantai fallback generik jadi provider utama+cadangan PER
FITUR ("bagi rata fungsinya") + Cerebras diganti Aion Labs + beberapa koreksi & fitur debug.**

Lanjutan dari riset `docs/AI_MODEL_RESEARCH.md` (10 provider) — diskusi interaktif dengan William
berujung ke desain ulang arsitektur, diimplementasikan atas instruksi eksplisit William ("coba
kita buat dulu sesuai keputusan ini... kalau ada yang kurang pas akan ku katakan"), lalu
dikoreksi lagi (5 Nov) setelah William review. **Ringkasan lengkap + tabel final ada di dokumen
project terpisah ("keputusan-implementasi-ai-proxy-04nov2026"), ini versi ringkas buat histori.**

**1. Routing per-fitur (`ai-proxy/index.ts`)**
- `FEATURE_PRIORITY` (provider utama+cadangan per 1 dari 8 fitur) + `BASE_ORDER` (fallback dalam,
  sama buat semua fitur) + `PROVIDER_CALLS`, gantikan array `providers[]` hardcoded + flag
  `forMindmap` yang lama.
- `mindmap` → OpenRouter (`qwen/qwen-2.5-72b-instruct:free`, model di-pin, dulu router otomatis
  `openrouter/free`) + SambaNova cadangan — **keputusan eksplisit William**, keduanya limit per
  REQUEST bukan per token, cocok buat mindmap yang token-nya paling gede.
- `chat` (Diskusi) → Gemini + Groq cadangan — **keputusan eksplisit William**. (Rencana lanjutan:
  user pilih tingkat *thinking* sebelum kirim pesan — UI BELUM dibuat, baru routing provider.)
- 6 pasangan sisanya (`enrichMindMap`→Cohere+Cloudflare, `summarize`→SiliconFlow+Cloudflare,
  `textAction`→Cloudflare+SiliconFlow, `flashcards`→Cohere+SiliconFlow,
  `chaptersFromTopic`→AionLabs+Cohere, `chaptersFromText`→Groq+AionLabs) — **asumsi Claude**,
  bukan hasil diskusi eksplisit, dirancang dari kategori tugas + kapasitas provider di laporan
  riset. Paling perlu direview.
- Z.ai & NVIDIA **dikeluarkan dari routing** (tidak dipakai fitur manapun) — **status belum
  final**, lihat poin 4 di bawah.

**2. Provider baru: Aion Labs (ganti Cerebras)**
- William tidak bisa menambah metode pembayaran di akun Cerebras-nya (disyaratkan walau buat
  trial gratis) — dialihkan ke Aion Labs, provider terpisah (BUKAN Cerebras ganti nama).
  `AIONLABS_API_KEY` secret BARU, **belum ada di Supabase sama sekali** — wajib ditambah sebelum
  provider ini berfungsi (fail-open ke cadangan selama belum ada).
- `AIONLABS_MODELS = ["aion-3.5-mini", "aion-3.0-mini"]` — ⚠️ **BELUM DIUJI**, format ID
  "telanjang" (tanpa prefix `aion-labs/`) cuma inferensi dari pola provider lain di file ini,
  belum dikonfirmasi dari dokumentasi resmi Aion Labs. Kalau `chaptersFromTopic`/
  `chaptersFromText` sering gagal 400, ini kemungkinan besar penyebabnya.
- Budget harian Aion Labs TOKEN-based (20.000 token/hari TOTAL), bukan request-based seperti
  provider lain — dikonversi kasar jadi `aionlabs: 7` di `PROVIDER_DAILY_BUDGET`.

**3. Model Gemini — direvisi 5 Nov**
- `GEMINI_MODELS` final: `["gemini-3.8-flash", "gemini-3.6-flash", "gemini-3.5-flash-lite",
  "gemini-2.5-flash-lite"]`. Awalnya (4 Nov) `gemini-3.8-flash` SENGAJA tidak dipasang (laporan
  riset cuma menyebutnya sekilas) — William tanya balik, riset ulang (datalearner.com +
  inside.com.tw) mengonfirmasi model ini nyata, resmi (rilis 2 Sep 2026), dan BENERAN lebih
  unggul dari 3.6-flash di 21/25 benchmark publik dengan harga identik. Dinaikkan ke prioritas 1.
  ⚠️ ID model `gemini-3.8-flash`/`gemini-3.6-flash` sendiri masih inferensi pola penamaan, belum
  100% dikonfirmasi dokumentasi resmi — kalau salah, otomatis lanjut ke model lain di list.
- `gemini-3.5-flash-lite` ditambahkan juga (GA resmi, sudah dipakai di jalur BYOK/
  `GeminiService.kt` — menutup selisih yang sempat tercatat antara BYOK & server).

**4. BELUM diimplementasikan — Z.ai "gpt-oss-120b"**
- William sempat minta Z.ai dipasang balik pakai model GPT-OSS-120B. Dicek ke 2 halaman
  dokumentasi resmi Z.ai (release notes + devpack overview) — katalog mereka CUMA model GLM
  (5.3, 5.3-Flash, dst), **tidak ditemukan** gpt-oss di manapun. Kemungkinan sumber kebingungan:
  array lama `CEREBRAS_MODELS = ["gpt-oss-120b", "zai-glm-4.7"]` — dua model itu berdampingan di
  Cerebras, bukan bukti Z.ai host gpt-oss. **Menunggu konfirmasi/arahan William** sebelum
  diimplementasikan apapun.

**5. Token mind map 6000→8000 (`AiEngine.kt`)**
- `MINDMAP_MAX_TOKENS` dinaikkan ke batas maksimum sistem (`MAX_ALLOWED_TOKENS`) — permintaan
  William, mind map paling sering kepotong. Dikonfirmasi (5 Nov) berlaku ke SEMUA provider yang
  dicoba request mindmap, termasuk kalau sampai jatuh ke fallback-dalam, bukan cuma OpenRouter/
  SambaNova — edge case token-tight provider (Aion Labs/Groq) kena 8000 juga kalau sampai situ,
  dibiarkan dulu (kejadian cuma kalau 2 provider utama gagal bareng).
- **Permintaan terpisah William ("hapus limit token khusus OpenRouter") DITOLAK**: dicek ke
  openrouter.ai, model yang dipin (`qwen/qwen-2.5-72b-instruct:free`) max output-nya sendiri
  cuma "up to 8K tokens" — persis di batas yang sudah ada, jadi menghapus/menaikkan limit RKR
  sendiri gak akan menghasilkan output lebih panjang (model-nya sendiri yang mentok), cuma
  membuka kembali celah yang ditutup perbaikan keamanan 30 Okt tanpa manfaat nyata.

**6. Debug provider & model — `AiUsageDebugActivity.kt` + `GeminiService.kt`**
- Permintaan William: bisa cek status provider/model dari app, karena belum semua provider
  dipasangi key. `usageStats()` (action="stats") diubah dari "cuma tampilin provider yang sudah
  pernah kepanggil" jadi "tampilin SEMUA provider yang dikenal sistem", ditambah per-provider:
  `configured` (key sudah/belum di-set di Supabase — dibaca server-side, TIDAK PERNAH expose isi
  key), `models` (model yang lagi dipasang), `activeInRouting` (masih dipakai fitur manapun).
  `ProviderUsage` (Kotlin) dapat 3 field baru itu; tiap provider di layar "Cek Limit AI" sekarang
  jadi kartu sendiri dengan indikator ●/○ + nama model + label buat yang tidak aktif di routing.

**7. Bug ketemu & diperbaiki: `AiUsageDebugActivity` TIDAK PERNAH terdaftar di manifest**
- William tanya "layar Cek Limit AI ada dimana, kok nggak ketemu" — dicek `AndroidManifest.xml`,
  ternyata cuma `.MainActivity` yang terdaftar sebagai `<activity>` dari awal. Jadi layar debug
  ini SEJAK 26 Okt tidak mungkin pernah muncul/bisa dibuka di HP manapun, APK manapun — bukan
  soal versi yang di-install. **Diperbaiki**: tambah `<activity android:name=".debug.
  AiUsageDebugActivity" android:label="Cek Limit AI" android:exported="true">` + intent-filter
  MAIN/LAUNCHER (persis pola MainActivity) di `AndroidManifest.xml`. Pakai ikon app yang sama,
  belum ada ikon debug terpisah — kebeda dari app utama lewat label di app drawer.

**File yang diubah:**
- `supabase/functions/ai-proxy/index.ts` (server, paste manual ke Supabase Dashboard atau
  `supabase functions deploy ai-proxy` kalau kerja dari CLI lokal — **BUKAN** bagian dari zip
  Android ini, dikirim terpisah)
- `app/src/main/kotlin/com/ruangkerja/companion/network/AiEngine.kt`
- `app/src/main/kotlin/com/ruangkerja/companion/network/GeminiService.kt`
- `app/src/main/kotlin/com/ruangkerja/companion/debug/AiUsageDebugActivity.kt`
- `app/src/main/AndroidManifest.xml`
- `app/build.gradle` (versionCode 21→22, versionName 2.2.35→2.2.36)

**Cara pasang:** timpa 4 file Kotlin/XML di atas ke lokasi yang sama di project, tempel
`index.ts` ke Supabase Dashboard (Edge Functions → ai-proxy → Code), tambah secret
`AIONLABS_API_KEY` (daftar dulu ke Aion Labs buat dapat key-nya), `supabase functions deploy
ai-proxy`, baru build & install APK baru.

**BELUM DIUJI sama sekali** (gak ada API key/Android SDK di sandbox) — semua di atas lolos
`tsc --noEmit` (TypeScript) dan review manual (Kotlin/XML), tapi panggilan API sungguhan ke Aion
Labs & 2 model Gemini baru, plus launcher activity baru, WAJIB dicek langsung setelah deploy +
install. Titik paling mungkin gagal: format ID model Aion Labs (poin 2).

**Sisa kerja William:** jawab soal Z.ai (poin 4), tambah `AIONLABS_API_KEY`, deploy ai-proxy,
install APK baru, tes terutama Aion Labs + 2 model Gemini baru + layar "Cek Limit AI".

## 30 Oktober 2026 — migration_ai_usage_daily.sql (server, bukan APK) (2)

**Tabel `ai_usage_daily` ternyata tidak ada di database live William — disusun ulang.**

Lanjutan verifikasi RLS di entri di bawah (yang sama hari ini): sambil ngecek RLS tabel
`ai_usage_*`, ketauan tabel `ai_usage_daily` (beda dari `ai_usage_account_daily` yang memang ada)
**tidak ada sama sekali** di project Supabase William — dikonfirmasi lewat
`select to_regclass('public.ai_usage_daily');` → hasilnya `null`.

**Dampak nyata (bukan cuma "tabel kosong"):** 3 dari 4 fungsi yang baca/tulis tabel ini di
`ai-proxy/index.ts` (`deviceUsageToday`, `providerUsageToday`, `trackUsage`) sengaja FAIL OPEN
by design kalau query ke tabel gagal — jadi tanpa tabel ini, `DAILY_DEVICE_CAP` dan **semua**
`PROVIDER_DAILY_BUDGET` (yang diminta eksplisit biar "jangan mepet sama limit dari key yang ada")
kemungkinan besar diam-diam gak pernah aktif sejak tabel ini pertama kali disebut dibuat (26 Okt).
Kuota UTAMA per-akun (`ai_usage_account_daily`, fail-closed) **tetap aktif** — jadi BUKAN "AI
tanpa batas total", tapi 2 lapisan pelindung tambahan kemungkinan gak pernah jalan dari awal.

**Perbaikan:** `supabase/migrations/migration_ai_usage_daily.sql` (file baru) — disusun ULANG dari
kontrak kolom yang kebaca jelas di `ai-proxy/index.ts` sendiri (`day`/`device_id`/`provider`/
`count`, granularitas 1 baris per kombinasi itu), bukan dari file migrasi asli yang sudah hilang:
- Tabel + PK komposit `(day, device_id, provider)`.
- RLS aktif tanpa policy tambahan — pola identik `ai_usage_account_daily` yang sudah
  terverifikasi benar hari ini juga.
- Fungsi `increment_ai_usage(p_device_id, p_provider)` — upsert **satu statement**
  (`INSERT ... ON CONFLICT ... DO UPDATE`), race-safe dari awal (belajar dari bug hitung-dobel
  yang pernah kejadian di `increment_ai_usage_account()` 27 Okt gara-gara pola 2-langkah).
- Execute permission dikunci ke `service_role` saja (default Postgres kalau gak di-revoke:
  kebuka ke semua role).

**Cara jalanin:** paste isi file ke Supabase Dashboard → SQL Editor → Run (bukan
`supabase functions deploy`, ini DDL murni bukan edge function).

**BELUM DIUJI:** ditulis & ditelusuri manual, belum pernah dijalankan ke Postgres sungguhan.
WAJIB dicek: tabel muncul di Table Editor, gak ada error pas run.

Detail lengkap: laporan audit project "Ruang Kerja Ringkas Tahap 2", §9 (temuan B5) + §13.

## 30 Oktober 2026 — ai-proxy/index.ts (server, bukan APK — tidak ada bump versionCode)

**Audit penuh `ai-proxy/index.ts` (Tahap 8/9 — akhirnya tersedia) + 1 temuan RENDAH diperbaiki.**

William kirim source `ai-proxy/index.ts` (739 baris) yang dari awal audit ini dimulai belum
pernah ada di zip manapun (file ini cuma hidup di Supabase Dashboard, bukan di repo Android).
Dibaca penuh, ditelusuri manual — **dikonfirmasi aman**: `user_id` selalu dari token
terverifikasi server (gak pernah dari body request), gerbang login fail-closed di semua action,
service-role key gak pernah bocor ke respons, dan `AiUsageDebugActivity` dikonfirmasi gak pernah
baca tabel `ai_usage_*` langsung (selalu lewat `action="stats"` yang sama-sama digembok login).

**[RENDAH] `maxTokens` dari client gak ada batas atas** — APK asli selalu kirim nilai wajar
(1500-6000), tapi endpoint bisa dipanggil langsung (APK dimodif / script luar pegang token+anon
key) dengan nilai berapa pun, sementara semua kuota yang ada ngitung per REQUEST bukan per
token. Butuh akun login sah + klien non-standar buat dieksploitasi (bukan cuma modal anon key),
makanya RENDAH bukan lebih tinggi. **Diperbaiki:** `maxTokens` sekarang diklem ke `[1, 8000]`
(8000 = di atas budget tertinggi yang dipakai fitur manapun sekarang, mind map=6000 + jarak
aman) — nilai wajar dari APK asli lewat tanpa berubah.

**Cara deploy BEDA dari Android — bukan rebuild APK:**
```
supabase functions deploy ai-proxy
```

**BELUM DIUJI:** sandbox sesi ini gak ada `deno` terinstal (beda dari audit 27 Okt yang sempat
jalanin `tsc --strict`), jadi perbaikan ini gak lewat pengecekan tipe/syntax otomatis apa pun —
murni review manual. Setelah deploy, WAJIB dicoba minimal 1 request chat/mindmap biasa buat
mastiin fitur asli gak kesenggol.

Detail lengkap + temuan "dikonfirmasi aman" lainnya: laporan audit project "Ruang Kerja Ringkas
Tahap 2", §9.

**Masih tertahan:** verifikasi RLS Supabase yang sesungguhnya (tabel `ai_usage_*` DAN tabel
sinkron workspaces/chapters/dkk yang dipakai `SyncManager` — yang terakhir ini gap LEBIH besar).
Cara tercepat kirim: jalankan 1 query di Supabase SQL Editor, lihat laporan audit §16 buat query
persisnya.

## 29 Oktober 2026 — companion-v2.2.35-20261029 (2)

**Unit test pertama di proyek ini (LocalStorageTest.kt) + setup test dependency.**

Setelah v2.2.34 (di bawah) dikonfirmasi build & jalan baik, lanjut ke salah satu gap TINGKAT
SEDANG dari laporan audit: nol unit test coverage sama sekali. Putaran pertama fokus ke
`LocalStorage` dulu — lapisan paling berisiko (satu-satunya jalur persistensi data user) dan yang
baru aja diubah di v2.2.34 (fix atomic write + quarantine file korup, temuan B1). 3 test:
roundtrip insert→restart→baca-lagi, atomic write gak nyisain file `.tmp`, dan file korup
beneran di-quarantine bukan ditimpa diam-diam.

Dependency baru (`testImplementation`, JVM-only, jalan lewat `./gradlew test` tanpa device/
emulator): JUnit4, Mockito + mockito-kotlin (buat mock `Context` — cuma `filesDir` yang perlu
di-stub, jadi Robolectric kelewat berat buat ini), `kotlinx-coroutines-test` (disamain versi sama
`kotlinx-coroutines-android` yang udah ada, 1.9.0). `versionCode`/`versionName` dibump lagi
(20→21, 2.2.34→2.2.35) walau ini test-only (gak ikut ke APK rilis) — biar konsisten sama
konvensi satu versi per pengiriman di proyek ini.

**BELUM DIUJI:** test ini sendiri belum pernah dijalankan (`./gradlew test`) — ditulis & ditelusuri
manual tanpa compiler, sama kayak semua kode lain dari sandbox audit ini. WAJIB dijalanin di
AndroidIDE buat mastiin beneran lulus.

## 29 Oktober 2026 — companion-v2.2.34-20261029

**Audit teknis menyeluruh (laporan lengkap ada di project "Ruang Kerja Ringkas Tahap 2") + perbaikan temuan TINGGI/SEDANG/RENDAH:**

Audit statis + manual dari sandbox (tanpa akses build/device — lihat laporan buat detail keterbatasan lingkungan) nemuin beberapa masalah nyata, langsung diperbaiki berurutan dari risiko tertinggi:

- **[TINGGI] `LocalStorage.kt`** — tulis file JSON SEBELUMNYA langsung (`writeText()` ke file asli); proses yang mati persis di tengah nulis bisa nyisain file korup/kepotong, dan `load()` yang gagal parse diam-diam nganggep datanya kosong (risiko kehilangan data beneran). Sekarang: tulis ke file `.tmp` dulu baru `rename()` (atomik di level OS — `writeAtomic()`), dan file yang gagal di-parse di-quarantine (`quarantineCorruptFile()`, di-rename ke `.corrupt-<timestamp>`, bukan ditimpa/ilang) sebelum dianggap kosong.
- **[TINGGI] `allowBackup`** — `backup_rules.xml`/`data_extraction_rules.xml` SEBELUMNYA ada tapi isinya template kosong & gak dihubungkan ke manifest, jadi Android Auto Backup default FULL yang jalan (termasuk SharedPreferences `app_prefs` yang nyimpen kunci BYOK — `ai_custom_key`, `gemini_api_key`, dkk). Sekarang dua file itu diisi exclude `app_prefs.xml` dan dihubungkan lewat `android:fullBackupContent`/`android:dataExtractionRules` di manifest. Lokasi sesi login Supabase BELUM terverifikasi ikut aman atau nggak (lihat komentar di `data_extraction_rules.xml`).
- **[SEDANG] `AppRepository.deleteWorkspace()`** — gak ikut bersihin `DraftSuggestion` yang `workspaceId`-nya nunjuk ke workspace itu (pola sama kayak bug `deleteDraft()` yang udah diperbaiki 16 Okt), bikin entri saran nyangkut di Notification Center selamanya. Sekarang dibersihin juga sebelum `db.deleteWorkspace()`, mirip persis pola `deleteDraft()`.
- **[SEDANG] `SyncManager.pushTombstones()`** — ditambahin filter `eq("user_id", userId)` sebagai lapisan pertahanan TAMBAHAN di atas RLS (bukan pengganti — RLS-nya sendiri masih belum bisa diverifikasi tanpa `schema.sql`, lihat laporan audit).
- **[RENDAH] `PdfTextExtractor`** — dimensi bitmap per halaman PDF sekarang di-clamp (`MAX_DIMENSION_PX = 3000`) sebelum upscale 2x, cegah OOM lokal pada PDF berdimensi ekstrem.
- **[RENDAH] `JinaExtractor.extract()`** — URL yang bikin `Request.Builder()` gagal (bukan cuma kegagalan HTTP) sekarang ketangkep jadi pesan error yang konsisten ("Tautan tidak valid..."), bukan exception mentah yang mungkin gak ketangkep di UI.
- **[Housekeeping]** `BuildConfig.GEMINI_API_KEY`/`GROQ_API_KEY`/`CEREBRAS_API_KEY` (sisa sebelum migrasi ke `ai-proxy`, nol referensi aktif — dicek grep) dihapus dari `build.gradle`.

**BELUM DIUJI (jujur — belum sempat divalidasi dari sandbox audit, WAJIB dicoba di AndroidIDE sebelum dipercaya):** build/compile v2.2.34 ini sama sekali, dan semua perilaku runtime dari perubahan di atas. Lihat laporan audit project buat detail lengkap tiap temuan, alasan, dan cara ngetesnya.

## 27 Oktober 2026 — companion-v2.2.33-20261027 (2)

**Fitur AI bawaan (jalur ai-proxy) SEKARANG WAJIB LOGIN — autentikasi + kuota per akun:**

Latar belakang: William kirim dua permintaan yang nyambung. Pertama, di chat: "Kita bikin limit
untuk RKR jangan mepet sama limit dari key yang ada kita tetapkan sendiri jangan ikut limit dari
provider" (sudah dikerjakan di `v2.2.32` di atas — `PROVIDER_DAILY_BUDGET`). Bareng itu William
kirim **dokumen planning terpisah** ("AUTENTIKASI, VERIFIKASI ACCESS TOKEN, DAN PEMBATASAN
PENGGUNAAN AI RKR") yang jauh lebih jauh: Supabase Auth login WAJIB buat SEMUA akses AI bawaan,
kuota dicatat per akun (bukan per device), verifikasi token di server, fail-closed kalau
verifikasi/kuota gagal dicek, dan larangan eksplisit menjadikan `device_id` sebagai identitas
utama.

**Konflik yang ditemukan & cara diselesaikan:** dokumen itu bentrok langsung sama prinsip yang
sudah tertulis eksplisit di `SupabaseAuthManager.kt` sejak awal: *"Login ini SEPENUHNYA opsional
— RuangKerja Ringkas tetap 100% jalan tanpa login. Jangan pernah gate fitur belajar inti
(materi/tugas/AI) di belakang status login ini."* Daripada diam-diam nurutin dokumen baru (ngelanggar
prinsip lama tanpa bilang) atau diam-diam nurutin prinsip lama (ngabaikan dokumen baru), konflik
ini ditanya eksplisit ke William lewat 3 opsi (hybrid anonim+boost-buat-yang-login / wajib login
semua sesuai dokumen / tunda dulu). **William pilih: wajib login semua.** Itu yang dikerjakan di
rilis ini.

**PENTING — batas scope, biar jelas apa yang BERUBAH dan apa yang TIDAK:** yang wajib login
HANYA jalur AI gratis bawaan (lewat `ai-proxy`, dibiayai key pribadi William yang dibagi ke semua
user). **TIDAK berubah:** materi/tugas/kalender/sinkronisasi (tetap 100% opsional, prinsip lama di
atas TETAP berlaku buat fitur-fitur itu), dan jalur **BYOK** (API key sendiri di Pengaturan >
Lanjutan) — itu manggil Gemini langsung dari Kotlin, nggak pernah lewat `ai-proxy`, jadi nggak
pernah butuh login juga.

**Desain kuota — TIGA lapisan sekarang (dulu dua):**
1. **Per akun (BARU, lapisan UTAMA)** — `DAILY_ACCOUNT_CAP = 60`/hari, dicek+dinaikkan ATOMIK
   lewat satu fungsi SQL (`increment_ai_usage_account`, tabel baru `ai_usage_account_daily`) biar
   race-safe (dua request barengan gak bisa dua-duanya lolos padahal gabungannya udah lewat cap —
   ini eksplisit diminta dokumen planning). **FAIL CLOSED**: gagal verifikasi login ATAU gagal cek
   kuota akun → request DITOLAK (503), bukan diloloskan.
2. **Per provider, global (sudah ada dari `v2.2.32`)** — `PROVIDER_DAILY_BUDGET`, TIDAK diubah,
   TETAP fail-open (hiccup DB kecil gak langsung matiin AI buat semua orang — ini lapisan
   tambahan yang sudah ada sebelum dokumen planning ini, bukan bagian yang diminta diubah).
3. **Per device (sudah ada dari `v2.2.31`)** — `DAILY_DEVICE_CAP`, TIDAK diubah, TETAP fail-open,
   sekarang TURUN jadi sinyal TAMBAHAN doang (bukan dihapus — sesuai batasan dokumen: "Device_id
   hanya boleh menjadi lapisan tambahan", bukan identitas utama).

Kenapa fail-closed cuma buat lapisan baru (akun) dan TETAP fail-open buat 2 lapisan lama (device +
provider): dua yang lama itu preseden terpisah yang udah ada sebelum dokumen ini — diubah jadi
fail-closed malah membuka risiko lama balik (1 hiccup DB = semua orang kehilangan akses AI). Tapi
verifikasi identitas + kuota akun ini GERBANG UTAMA yang diminta eksplisit (dokumen Section 6:
"Jika database kuota tidak tersedia... jangan membiarkan request AI berjalan tanpa batas") — kalau
gerbang utama ikut fail-open, seluruh fitur ini gak ada gunanya.

**Bug yang kena tangkep & diperbaiki SEBELUM dikirim** (dicatat biar jujur, bukan disembunyikan):
waktu nulis fungsi SQL `increment_ai_usage_account`, awalnya baris pertama tiap hari (INSERT
dengan count awal = 1, lalu langsung di-UPDATE +1 lagi) ketauan bakal KEHITUNG DUA KALI (count
jadi 2 padahal baru 1 pemakaian beneran). Ketauan lewat trace manual sebelum dikirim, diperbaiki
(count awal INSERT jadi 0, bukan 1) — detail lengkapnya ada di komentar `migration_ai_usage_account.sql`.

**File yang berubah:**

1. **`supabase/functions/ai-proxy/index.ts`** (dikirim terpisah) — `verifyRequestUser()` baru
   (gerbang wajib, jalan buat SEMUA action termasuk `"stats"`, sebelum logika lain apa pun):
   ambil token dari header `Authorization: Bearer <token>`, verifikasi lewat
   `supabaseAdmin.auth.getUser(token)` (kontak server Auth Supabase, bukan decode lokal — otomatis
   nolak token basi/salah-proyek/kedaluwarsa/palsu), `user_id` SELALU dari hasil verifikasi ini,
   TIDAK PERNAH dari body request. `checkAndIncrementAccountUsage()` + `refundAccountUsage()` baru
   (lapisan akun, atomik, fail-closed, refund best-effort kalau semua provider gagal setelah kuota
   kepotong). Deploy SEKARANG **TANPA** `--no-verify-jwt` (beda dari sebelumnya — lihat instruksi
   di bawah).
2. **`migration_ai_usage_account.sql`** (BARU, dikirim terpisah) — tabel `ai_usage_account_daily`
   (day, user_id → `auth.users`, count; RLS nyala tanpa policy = cuma service-role yang bisa
   akses), fungsi `increment_ai_usage_account` (atomik, dijelaskan di atas) dan
   `decrement_ai_usage_account` (refund). **TERPISAH** dari `migration_ai_usage_daily.sql` (26
   Okt) — itu TETAP ada & TETAP dipakai apa adanya, migrasi ini TAMBAHAN bukan pengganti.
3. **`auth/SupabaseAuthManager.kt`** — `AuthUser` dapat field baru `accessToken: String` (token
   sesi SAAT INI, diturunkan dari `sessionStatus` yang sama kayak field lain di situ — BUKAN
   accessor sinkron baru, sengaja, biar gak kena race yang sama yang pernah bikin bug auto-logout
   dulu, lihat komentar di file-nya). Komentar kelas di-update: prinsip "login opsional" TETAP
   berlaku buat fitur lain, dengan SATU pengecualian eksplisit (AI bawaan) yang dijelaskan alasannya.
4. **`network/GeminiService.kt`** — `edgePost()`: Authorization sekarang SELALU token sesi user
   (bukan anon/publishable key lagi — dulu nyaris gak pernah kekirim karena anon key baru bukan
   JWT). Gak ada sesi aktif → `AiException(AiFailure.LOGIN_REQUIRED, ...)` SEBELUM request
   dikirim (gagal cepat, pesannya nyebut cara login ATAU opsi BYOK). `edgeFailure()`'s 401/403:
   pesan dari server dipakai langsung (lebih jelas dari dulu). `AiUsageStatsResp` dapat field
   `account: AccountUsage?` baru.
5. **`network/AiErrors.kt`** — `AiFailure` dapat nilai baru `LOGIN_REQUIRED` (dipisah dari `AUTH`
   yang lama — beda kasus: ini ketauan di KLIEN sebelum request dikirim, `AUTH` ketauan SETELAH
   server nolak).
6. **`debug/AiUsageDebugActivity.kt`** — layar statistik sekarang nampilin kartu "Akun ini" (lapisan
   utama, di atas) + kartu "Perangkat ini (sinyal tambahan)" (di bawah, teks dikecilin) — dulu cuma
   ada device doang.
7. **`viewmodel/AppViewModel.kt`**, **`ui/screens/SettingsScreen.kt`** — komentar & teks UI
   di-update biar konsisten sama prinsip baru ini (desc tombol login sekarang nyebut AI, bukan
   cuma sync).

**Tambahan verifikasi:** `index.ts` berhasil di-type-check pakai `tsc --strict` (plus
`noUnusedLocals`/`noUnusedParameters`/`noImplicitReturns`/`noFallthroughCasesInSwitch`) dengan
stub tipe buat `Deno`/`npm:@supabase/supabase-js` — bersih, 0 error. Ini nangkep typo nama
variabel/fungsi, ketidakcocokan tipe, dan jalur kode yang gak lengkap return-nya — tapi TETAP
BUKAN pengganti pengujian live: `tsc` gak tau apakah `auth.getUser()` beneran berperilaku seperti
yang diasumsikan terhadap Supabase Auth server sungguhan, atau apakah nama kolom di RPC call cocok
PERSIS sama migration SQL-nya di database beneran (itu kenapa poin C/D/E/K di bawah tetap butuh
live test, bukan ketutup oleh type-check ini).

**Yang SUDAH diverifikasi lewat tinjauan kode (bukan cuma diasumsikan benar)** — mengacu ke 13 poin
pengujian wajib (A–M) di dokumen planning:
- **F** (ganti `user_id` di body gak ngubah identitas) — strukturnya MEMANG gak ada jalur baca
  `user_id` dari body sama sekali, di mana pun.
- **H** (satu akun gak bisa ganggu kuota akun lain) — tiap query/write kuota akun difilter
  `user_id` hasil verifikasi SAAT ITU doang, gak ada jalur baca/tulis baris akun lain.
- **I** (request bersamaan gak lewatin batas) — dijamin atomik (row-lock) oleh desain fungsi SQL
  `increment_ai_usage_account`, bukan dua-query terpisah yang rawan race.
- **L** (semua fitur tetap kirim nama fitur yang benar) — logika `feature`/`forMindmap` sama
  sekali gak disentuh perubahan ini.
- **M** (BYOK gak rusak) — `call()`/`embed()` BYOK branch gak disentuh, gak pernah manggil
  `edgePost()` sama sekali.

**Yang BUTUH pengujian LIVE William** (gak bisa disimulasikan dari sandbox ini — gak ada akses ke
project Supabase atau device Android beneran):
- **A, B** — kemungkinan besar benar (kode jelas nolak di depan kalau Authorization kosong), tapi
  paling murah dites: `curl` ke endpoint `ai-proxy` TANPA header Authorization (cuma `apikey`),
  harus balas 401.
- **C, D** (token palsu/kedaluwarsa) — ini yang PALING butuh live test, karena verifikasinya kontak
  server Auth Supabase beneran (gak bisa disimulasikan tanpa project aktif).
- **E, G, K** — jalur sukses penuh + kena cap + login Google beneran, perlu device + akun asli.
- **J** — paling murah dites dengan SENGAJA salah nama tabel/secret sebentar, cek request AI
  ditolak (bukan lolos tanpa batas), baru dibenerin lagi.

**Satu ketidakpastian teknis yang jujur perlu disebut:** field `session.accessToken` yang dipakai
di `SupabaseAuthManager.kt` (buat ambil JWT sesi user) dicocokkan ke dokumentasi resmi supabase-kt
(contoh kode `importSession(UserSession(accessToken = "token", ...))`) dan ke pola `.session.user`
yang SUDAH kebukti jalan di file yang sama — tapi BUKAN dicek langsung ke source code `UserSession`
di GitHub supabase-kt (gak ketemu link source-nya lewat pencarian). Kalau nama field ini ternyata
salah, Android Studio bakal langsung kasih error compile "unresolved reference: accessToken" —
gagalnya LANGSUNG KETAUAN pas build (bukan nyelip jadi bug diam-diam di runtime), dan perbaikannya
cuma ganti satu nama field itu. Disebut di sini biar kalau build gagal persis di titik itu, udah
tau penyebabnya dari awal.

**Langkah deploy — URUTAN PENTING (dokumen planning eksplisit: "Jangan langsung melakukan deploy
sebelum perubahan kode, migrasi database, dan pengujian diverifikasi"):**
1. Baca dulu `index.ts` & `migration_ai_usage_account.sql` yang dikirim terpisah — terutama
   komentar "AUTENTIKASI WAJIB" di awal `index.ts`.
2. Jalankan `migration_ai_usage_account.sql` di Supabase SQL Editor (aman diulang, idempotent).
3. Deploy ulang `index.ts`: **`supabase functions deploy ai-proxy`** — PERHATIKAN, TANPA flag
   `--no-verify-jwt` lagi (beda dari semua rilis sebelumnya).
4. **Sebelum install APK baru**, coba dulu tes A/B di atas (curl tanpa Authorization) ke endpoint
   yang baru di-deploy — harus 401. Kalau masih lolos, JANGAN lanjut, ada yang salah.
5. Install APK baru (version code 19 kalau APK device masih di bawah itu), login dengan Google,
   baru coba fitur AI apa pun (chat/mindmap/dst) — harus jalan normal. Coba juga tanpa login dulu
   (logout kalau perlu) — fitur AI harus nolak dengan pesan jelas minta login.
6. BYOK: isi API key sendiri di Pengaturan > Lanjutan TANPA login — fitur AI harus tetap jalan
   (jalur ini gak boleh ikut ke-gate).

## 27 Oktober 2026 — companion-v2.2.32-20261027

**Budget harian GLOBAL per-provider — "jangan mepet sama limit dari key yang ada, kita tetapkan sendiri":**

William minta batas RKR sendiri yang punya jarak aman dari limit asli provider, bukan ikut
mepet ke limit provider. Riset dulu (sub-agent) sebelum pasang angka — 2 temuan penting yang
mengubah rencana awal:

1. **Limit provider itu PER AKUN, bukan per API key** — dicek eksplisit di dokumentasi Gemini,
   Groq, Cerebras, OpenRouter, SiliconFlow: SEMUANYA bilang limit berlaku per akun/organisasi.
   Artinya kalau kamu punya 3 key dari AKUN YANG SAMA, kapasitasnya TETAP SAMA kayak 1 key —
   rotasi key cuma nolong kalau key-nya dari akun/signup yang BEDA. Karena ai-proxy nggak bisa
   tau dari kode itu akun yang sama atau beda, budget baru di bawah ini SENGAJA angka flat per
   provider (bukan dikali jumlah key kayak rencana awal).
2. **Cuma 2 dari 11 "provider" (termasuk gemini-embed) yang punya angka harian RESMI** — Groq
   (1000 RPD per-org) dan OpenRouter (50 RPD per-akun, sudah dipakai dari awal). Sisanya (Gemini,
   Cerebras, Cloudflare, NVIDIA, Z.ai, Cohere, SiliconFlow, SambaNova) nggak punya angka harian
   resmi buat model yang dipakai RKR — beberapa provider literally nggak publish angka tier
   gratisnya di manapun. **Catatan tambahan yang ketemu:** model `zai-glm-4.7` di Cerebras
   sepertinya nggak ada di tabel tier gratis resmi mereka — kemungkinan bukan gratis, perlu
   dicek ulang kalau sering gagal.

**File yang berubah:**

1. **`supabase/functions/ai-proxy/index.ts`** (dikirim terpisah) — `PROVIDER_DAILY_BUDGET`
   (constant baru): tiap provider dikasih budget harian sendiri, ditandai `[RESMI]` (≈70% dari
   angka resmi provider, "jarak aman 30%") atau `[GUESS]` (pagar pengaman kasar kita sendiri,
   buat provider yang nggak punya angka resmi — persis semangat "anggaran yang tersedia" yang
   diminta William). Dicek di dalam loop provider SEBELUM provider itu dicoba (skip ke fallback
   berikutnya kalau budgetnya abis, bukan tolak seluruh request) — beda dari `DAILY_DEVICE_CAP`
   yang nolak di depan sebelum coba provider manapun. Action `"stats"` sekarang ikut nampilin
   budget di samping jumlah pemakaian tiap provider.
2. **`network/GeminiService.kt`** — `ProviderUsage` DTO dapat field baru `budget: Int?`.
3. **`debug/AiUsageDebugActivity.kt`** — layar statistik sekarang nampilin "X / budget" per
   provider (bukan cuma angka mentah tanpa konteks).

Semua angka `[GUESS]`/`[RESMI]` gampang diubah langsung di `index.ts` — naikin kalau ternyata
kekecilan dari pemakaian wajar, turunin kalau provider itu sering gagal duluan sebelum budget RKR
sendiri kena.

## 26 Oktober 2026 — companion-v2.2.31-20261026 (2)

**Debug "Cek Limit AI" + batas pemakaian harian per device, biar endpoint nggak bisa dihabisin dari luar app:**

Latar belakang: William minta (1) fitur debug buat cek sisa limit tiap API, dan (2) proteksi
kalau APK didecompile terus endpoint `ai-proxy` dipakai dari luar app (nanya apa bisa
"dienkripsi"). Riset dulu (2 sub-agent, 26 Okt) sebelum nulis kode apapun — hasilnya ngubah
pendekatan dari yang kebayang awalnya:
- **8 dari 10 provider SAMA SEKALI gak expose cara cek sisa kuota lewat API** (Gemini, Cerebras,
  Cloudflare, NVIDIA, Z.ai, Cohere, SambaNova) — cuma lewat dashboard login manual. Groq punya
  response header tapi cuma kebaca lewat request chat ASLI (bukan "intip" gratis). SiliconFlow
  punya endpoint tapi itu SALDO UANG bukan jumlah request. Jadi **nggak mungkin** bikin "sisa
  limit" yang akurat buat semua provider — solusinya ai-proxy nyatet SENDIRI pemakaiannya.
- **"Enkripsi" endpoint/anon key TIDAK bisa nahan orang yang niat bongkar APK** — batasan
  fundamental (kunci buat "buka"-nya ikut keikut di APK juga), BUKAN soal kurang canggih
  implementasinya. Google Play Integrity API (mekanisme resmi Android) juga diriset — tapi
  verdict "app asli"-nya cuma valid kalau distribusi lewat Play Store, sedangkan RKR dikirim
  sebagai APK langsung, jadi BELUM kepake sekarang.
- Solusi yang REALISTIS dibangun: **device ID acak per-instalasi + batas pemakaian harian
  dihitung di server** — JUJUR ini deterrent/penghalang, BUKAN tembok sempurna, tapi nutup kasus
  paling umum (orang nyalin URL+anon key terus mukul endpoint langsung dari luar app).

**File yang berubah:**

1. **`network/GeminiService.kt`** — `deviceId()` baru (UUID acak dibikin sekali, disimpan di
   SharedPreferences `app_prefs`, reset kalau app di-uninstall). Dikirim di field `deviceId` baru
   pada `EdgeChatReq`/`EdgeEmbedReq` (sama-sama TANPA default, alasan sama kayak field `action`/
   `feature` sebelumnya). DTO baru `AiUsageReq`/`ProviderUsage`/`DeviceUsage`/`AiUsageStatsResp` +
   method baru `fetchUsageStats()` (debug-only, numpang `edgePost()`/`edgeMessage()` yang sudah
   ada). Juga perbaikan kecil: pesan error HTTP 429 sekarang pakai pesan dari server kalau ada
   (sebelumnya selalu teks generik "coba lagi beberapa menit" — sekarang bisa nampilin "coba lagi
   besok" buat kasus batas harian).
2. **`debug/AiUsageDebugActivity.kt` (BARU)** — activity terpisah, ikon launcher sendiri ("Cek
   Limit AI"), pola yang sama kayak `debug/PoeAuthTestActivity.kt` dulu (sudah dihapus 25 Okt).
   Nampilin: pemakaian+batas device ini hari ini, dan jumlah panggilan BERHASIL per provider hari
   ini (gabungan semua device) — BUKAN "sisa limit" (lihat alasan di atas).
3. **`AndroidManifest.xml`** — registrasi activity di atas.
4. **`supabase/functions/ai-proxy/index.ts`** (dikirim terpisah, bukan di zip ini) — tabel baru
   `ai_usage_daily` (lihat migrasi SQL, juga dikirim terpisah): dicatat tiap kali provider
   berhasil jawab, dicek sebelum nyoba provider manapun (device yang lewat `DAILY_DEVICE_CAP = 60`
   ditolak 429 duluan, hemat kuota provider juga). **FAIL OPEN** kalau tabelnya belum ada (migrasi
   SQL belum dijalankan) — AI tetap jalan tanpa batas sampai migrasinya kejalanin, urutan deploy
   bebas. Action baru `"stats"` buat baca statistiknya.

**PENTING buat kamu — 3 langkah di luar akses Claude:**
1. Jalankan `migration_ai_usage_daily.sql` (dikirim terpisah) di Supabase Dashboard > SQL Editor.
2. Ganti isi `ai-proxy/index.ts` yang sama di Dashboard, lalu `supabase functions deploy ai-proxy --no-verify-jwt` ulang.
3. Install APK v2.2.31 ini (zip cuma berisi file yang berubah — 3 file di atas + `build.gradle` +
   `CHANGELOG.md` ini, TIDAK ada folder `debug/` baru di zip karena itu 1 file baru, bukan
   perubahan — filenya ADA di zip, cuma foldernya belum ada di project kamu kalau belum pernah ada
   `debug/` sebelumnya, pastikan ke-extract ke tempat yang benar).

Angka `DAILY_DEVICE_CAP = 60` (gabungan semua fitur per device per hari) itu TEBAKAN WAJAR, bukan
hasil pengukuran — gampang diubah di `index.ts` kalau user asli kena batas padahal pemakaian wajar.

## 26 Oktober 2026 — companion-v2.2.30-20261026

**`ai-proxy`: deteksi fitur mind map dipindah dari tebakan `maxTokens` ke field `feature` eksplisit:**

1. **`network/AiEngine.kt`** — `PromptedAiBackend.complete()` (abstract) dapat parameter baru
   `feature: String`, SENGAJA tanpa nilai default (biar semua 8 pemanggil di bawahnya WAJIB
   diisi, bukan kelupaan). Kedelapan override (`summarize`, `chat`, `mindMap`, `enrichMindMap`,
   `textAction`, `flashcards`, `chaptersFromTopic`, `chaptersFromText`) masing-masing ngirim nama
   method-nya sendiri persis sebagai string (`"summarize"`, `"chat"`, `"mindmap"`, dst — `mindMap`
   Kotlin jadi `"mindmap"` huruf kecil semua biar konsisten sama pengecekan string di edge function).
2. **`network/GeminiService.kt`** — `EdgeChatReq` (DTO yang dikirim ke edge function) dapat field
   baru `feature: String`, juga TANPA default (kalau dikasih default, kotlinx.serialization
   `encodeDefaults=false` bakal diam-diam gak ngirim field ini pas isinya kebetulan sama kayak
   default — sama persis kasus field `action` yang pernah ketemu bug ini sebelumnya). `feature`
   dialirkan dari `complete()` → `call()` → `callEdgeProxy()`, termasuk di DUA pemanggilan retry
   rekursif `call()` (retry 429 & retry rotasi model 404/503) — kalau cuma salah satu yang
   diupdate, info fitur bisa hilang pas lagi retry.
3. **`network/OpenAiCompatibleService.kt`** — `complete()` override dapat parameter `feature`
   juga (wajib, biar cocok sama tanda tangan abstract-nya), tapi SENGAJA tidak dipakai di badan
   fungsinya — jalur BYOK manggil provider asli langsung pakai key user sendiri, bukan lewat
   `ai-proxy`, jadi info fitur ini gak relevan buat jalur ini.
4. **`supabase/functions/ai-proxy/index.ts`** (dikirim terpisah, bukan di zip ini — edge function
   bukan bagian dari project Android) — sekarang baca `payload.feature` langsung buat nentuin
   `forMindmap`, GANTI cara lama yang nebak dari `maxTokens >= 5000`. APK versi lama yang belum
   kirim field ini otomatis `feature=undefined` → `forMindmap=false` → tetap jalan normal kayak
   sebelum ada optimisasi OpenRouter-buat-mindmap ini (gak crash, cuma gak kebagian prioritas
   OpenRouter) — urutan deploy APK vs edge function BEBAS, dua-duanya aman.

**PENTING buat kamu:** zip ini cuma berisi 3 file Kotlin yang berubah + `build.gradle` +
`CHANGELOG.md` ini — TIDAK ada perubahan `AndroidManifest.xml` kali ini. `index.ts` edge
function dikirim terpisah (bukan bagian zip Android), ganti isi file yang sama di Supabase
Dashboard kamu, lalu `supabase functions deploy ai-proxy --no-verify-jwt` ulang biar perubahan
field `feature` ini aktif di server.

## 25 Oktober 2026 — companion-v2.2.29-20261025

**Rencana integrasi Poe (OAuth per-user) dibatalkan — kode uji Tahap 1 dicabut:**

1. **`debug/PoeAuthTestActivity.kt` (DIHAPUS)** — bersama package `debug/`-nya (sekarang kosong,
   dihapus juga). Ini activity uji OAuth+PKCE Poe dari companion-v2.2.28-20261024, tidak pernah
   menyentuh `AiEngine.kt`/fitur AI RKR yang sebenarnya. Dicabut karena rencana Poe (dan rencana
   penerusnya, Sign in with ChatGPT) sudah dibatalkan — arah baru: tambah provider lewat key
   bersama di edge function `ai-proxy` (lihat entri berikutnya saat sudah ada implementasinya).
2. **`AndroidManifest.xml`** — entry `<activity>` + komentarnya untuk activity di atas ikut dicabut.
   Tidak ada permission yang perlu dicabut (INTERNET tetap dipakai fitur lain).
3. **PENTING buat kamu:** zip pengiriman ini CUMA berisi file yang berubah (manifest, build.gradle,
   CHANGELOG ini) — zip gak bisa "mengirim" penghapusan file. Hapus manual folder
   `app/src/main/kotlin/com/ruangkerja/companion/debug/` (beserta isinya) di project kamu sebelum
   build ulang, kalau tidak manifest akan mengacu ke class yang sudah tidak ada di zip ini (tidak
   masalah kalau foldernya masih ada di project kamu saat ini — tetap harus dihapus manual).

## 24 Oktober 2026 — companion-v2.2.28-20261024

**Tahap 1 (Validasi Penghalang) dari integrasi Poe — kode uji OAuth terpisah, BELUM menyentuh fitur AI RKR:**

1. **`debug/PoeAuthTestActivity.kt` (BARU)** — activity terpisah dengan ikon launcher sendiri
   ("Tes OAuth Poe"), satu-satunya tujuan: memastikan alur OAuth 2.0 + PKCE Poe bisa diselesaikan
   dari Android sampai dapat `api_key`, sebelum provider Poe sungguhan ditulis ke `AiEngine.kt` di
   Tahap 2. Pakai redirect URI loopback (`http://localhost:<port>/callback`, server HTTP lokal
   sementara lewat `ServerSocket` biasa) karena dokumentasi resmi Poe bilang URI `localhost` "work
   automatically" tanpa perlu didaftarkan — bukan custom URI scheme (`rkr://...`), yang sama sekali
   tidak disebut dokumentasi mereka. Tidak ada dependency baru (pakai `Intent.ACTION_VIEW` ke
   browser default, bukan Custom Tabs/`androidx.browser`; token exchange pakai OkHttp yang sudah
   ada). Client ID diisi manual di layar (tersimpan di `SharedPreferences` terpisah
   `poe_oauth_test`, BUKAN prefs BYOK yang ada), bukan lewat `local.properties`, biar gampang
   dicoba ulang tanpa rebuild. Lihat komentar lengkap di file ini untuk cara pakai.
2. **`AndroidManifest.xml`** — satu `<activity>` baru buat activity di atas. Tidak ada permission
   baru (INTERNET sudah ada).
3. **PENTING:** package `debug/` ini + entrinya di manifest WAJIB dihapus sebelum rilis publik —
   token hasil tes sengaja cuma ditampilkan sekilas di layar (awal karakter saja), tidak disimpan
   permanen atau dienkripsi, karena ini murni alat verifikasi redirect URI, bukan fitur.

## 21 Oktober 2026 — companion-v2.2.27-20261021

**Masukan William atas popup "Saran Ruang Kerja" hasil redesign ronde 4/4, + 1 pertanyaan soal warna dark mode:**

1. **Tombol "Batal" diperbaiki** — di redesign ronde 4/4 sebelumnya, "Batal" SALAH diam-diam
   memanggil `dismissDraftMatch()` (nandain status "Diabaikan" permanen di Notification Center),
   padahal maksudnya cuma cancel/tutup pop-up biasa. William konfirmasi ini salah. Sekarang
   "Batal" memanggil `clearDraftMatchPopup()` — sama persis seperti tombol X/tap-di-luar dialog,
   tidak mengubah status apa pun.
2. **Tombol "Abaikan" dikembalikan** — di redesign ronde 4/4, aksi `dismissDraftMatch()` ikut
   melebur ke tombol "Batal" di atas, jadi tombol "Abaikan" sendiri hilang dari tampilan (ini yang
   ditanyakan William: "tombol abaikan nya kemana?"). Sekarang "Batal" dan "Abaikan" jadi 2 tombol
   teks terpisah, sejajar, di bawah garis pemisah yang sama.
3. **Baris "Ingatkan nanti" disederhanakan** — ikon kotak centang (`CheckBoxOutlineBlank`) di
   sebelah kiri dihapus; baris kustom (border + `clickable` manual) diganti pemanggilan `GhostBtn`
   biasa (komponen yang sama dengan tombol "Lihat"), ikon lonceng tetap ada di kiri teks. Aksinya
   (`snoozeDraftMatch()`) tidak berubah.
4. **Warna latar dark mode dinetralkan** — William menanyakan kenapa warna latar dark mode kerasa
   "warm" alih-alih hitam/abu-abu biasa. Sebelumnya memang sengaja pakai palet "Stone" (abu-abu
   condong hangat) untuk menghindari kesan "hitam pekat" yang tidak nyaman di layar AMOLED untuk
   sesi belajar lama. William pilih opsi netralkan rona hangatnya TANPA mengubah tingkat gelap/
   kontrasnya (dihitung dari rata-rata R/G/B tiap warna lama, jadi R=G=B di tingkat keterangan yang
   sama persis). Diubah di `ui/theme/Color.kt` (`DarkBg`, `DarkBgCard`, `DarkBgMuted`,
   `DarkBgAccent`, `DarkBorder` — `DarkText`/`DarkTextMuted` SENGAJA tidak disentuh, itu warna teks
   bukan "aksen background"), `ui/theme/Theme.kt` (`onPrimary`/`onError` di `darkColorScheme`, dulu
   hardcode warna stone yang sama), dan `res/values/themes.xml` (warna window/status/navigation bar
   SEBELUM Compose sempat render, biar tidak ada kedipan warm→netral saat app baru dibuka). Mode
   terang (light mode) dan warna aksen (`AccentChoice` — Indigo/Teal/Blue/Violet/Emerald/
   Terracotta) TIDAK disentuh, keduanya di luar yang ditanyakan.

## 19 Oktober 2026 — companion-v2.2.26-20261019

**4 perbaikan/penambahan di luar 4 ronde "ekosistem draft" yang sudah disepakati — masukan baru William setelah ronde 4/4 selesai:**

1. **Bahasa baku di seluruh teks UI** — William menunjuk `"Gak ada saran..."` di halaman Notifikasi
   sebagai contoh, tapi aturan yang diminta berlaku untuk SELURUH proyek: bahasa informal (gak/nggak/
   kamu/buat-sebagai-"untuk"/dulu-sebagai-"terlebih dahulu"/biar/dst.) hanya boleh dipakai di chat
   dengan Claude, BUKAN di teks yang dilihat pengguna aplikasi. Diaudit ulang seluruh `app/src/main/
   kotlin/**/*.kt` (bukan cuma file yang disentuh ronde 1-4) — ditemukan pelanggaran di 11 file,
   termasuk beberapa yang SUDAH ADA sebelum proyek ini dimulai: `NotificationCenterScreen.kt`,
   `notification/DailyReminderReceiver.kt`, `SearchScreen.kt`, `TaskScreen.kt`, `WorkspaceListScreen.
   kt`, `TabMateri.kt`, `TabFlashcard.kt`, `TabMindMap.kt`, `TabRingkasan.kt`,
   `WorkspaceDetailScreen.kt`, `viewmodel/AppViewModel.kt` (1 pesan error). Komentar kode (`//`, `/**
   */`) TIDAK disentuh — itu memang sengaja boleh informal, beda dari teks UI.
2. **Swipe antar-tab di halaman Notifikasi** (`NotificationCenterScreen.kt`) — tab status (Belum
   Direspon/Nanti/Dilihat/Diabaikan/Dipindahkan) sekarang bisa digeser, bukan cuma ditekan, pola
   `HorizontalPager` + `ScrollableTabRow` yang sama persis dengan halaman Bab (`ChapterDetailScreen.
   kt`). State tab lokal (`selectedTab`) diganti `pagerState.currentPage` sebagai sumber kebenaran
   tunggal, konten tiap tab (filter+grouping) dipindah ke dalam isi `HorizontalPager` per halaman.
3. **Cuplikan isi untuk draft tanpa judul** — helper baru `draftDisplayTitle()` (`util/ChapterNamer.
   kt`, 2 overload: `(Draft)` dan `(title, content)`) diekstrak dari logic yang sebelumnya cuma ada
   di `HomeDrawerRow`. Dipakai di 4 tempat sekarang: drawer (`HomeDrawer.kt`, diretrofit), popup saran
   & dialog "Nama Bab Baru" (keduanya pindah ke `MainActivity.kt`, lihat poin 4), dan
   `SuggestionRow` di `NotificationCenterScreen.kt` (snapshot, bukan `Draft` hidup — field baru
   `draftContentSnapshot: String = ""` ditambahkan ke `DraftSuggestion` di `Entities.kt`, default
   kosong biar data lama tetap kebaca, diisi di `upsertSuggestionStatus()`/`AppViewModel.kt`).
4. **Popup saran tetap di halaman Notifikasi, tidak usah pindah ke Beranda** — akar masalah: popup
   `draftMatch` + lanjutannya (`chapterPicker`, `newChapterPrompt`) dan overlay `draftEditTarget`
   dulu CUMA dirender di dalam `WorkspaceListScreen.kt` (Beranda); dipicu dari halaman lain
   (`NotificationCenterScreen`), popup itu tidak pernah muncul karena `NavHost` cuma meng-compose
   satu rute aktif. Keempatnya dipindah ke level `RuangKerjaApp`/`MainActivity.kt` (sejajar
   `ModalNavigationDrawer`, di luar `NavHost`) — sekarang selalu ter-compose di rute manapun.
   `SuggestionRow`'s `onClick` di `NotificationCenterScreen.kt` tidak lagi memanggil `onBack()`
   setelah `reopenSuggestion()` (baris itu sendiri yang dulu memaksa pindah ke Beranda supaya
   popup kelihatan — sekarang sudah tidak perlu).

## 19 Oktober 2026 (ronde 4/4) — companion-v2.2.25-20261019

**Ekosistem draft, ronde 4/4 (TERAKHIR dari 4 ronde yang disepakati 17 Okt): redesign popup "Saran Ruang Kerja"**
- William konfirmasi companion-v2.2.24-20261018.zip aman di-build, kasih SATU screenshot referensi
  (mockup dari popup draft yang sama, teks "ada kaitan dengan" dari ronde 2 kebawa — bukan dialog
  lain) buat acuan desain ulang popup ini, lalu minta lanjut.
- Isi & SEMUA 4 aksi yang udah ada (Lihat/Pindahkan/snooze/dismiss) TETAP SAMA PERSIS — murni
  reskin visual, BUKAN fitur baru. Pemetaan dari layout lama ke referensi:
  - Badge ikon dokumen (`Icons.Outlined.Description`, ikon yang sama yang udah dipakai buat
    "Draft" di menu FAB) di atas judul dialog.
  - "Lihat"/"Pindahkan" tetap 2 tombol sejajar; "Pindahkan" nambah ikon panah di KANAN teks.
  - "Nanti" (dulu `GhostBtn` berdiri sendiri) jadi satu baris bergaris + ikon centang-kosong di
    kiri + ikon lonceng di kanan ("Ingatkan nanti") — aksinya SAMA PERSIS (`snoozeDraftMatch()`),
    seluruh baris itu sendiri jadi area tap-nya, cuma gaya tombolnya yang beda.
  - "Abaikan" (dulu `GhostBtn` berdiri sendiri) jadi teks polos "Batal" di bawah garis pemisah.
    **[ASUMSI, perlu dikonfirmasi William]**: aksinya DIPERTAHANKAN sama kayak "Abaikan" lama
    (`dismissDraftMatch()` — nandain status DISMISSED permanen), BUKAN sekadar tutup-dialog-tanpa-
    aksi, soalnya cuma INI satu-satunya tombol di seluruh app yang manggil fungsi itu — kalau
    diganti jadi tutup-doang, kategori "Diabaikan" di Notification Center gak akan pernah keisi
    lagi. Gampang ditukar ke `clearDraftMatchPopup()` aja kalau ternyata maksud "Batal" di
    referensi itu emang cuma Batal/Cancel biasa.
- `ui/components/CommonComponents.kt` — 2 perluasan BACKWARD-COMPATIBLE ke komponen yang dipakai
  luas di app ini (dicek semua titik pemanggil, 1:1 aman):
  1. `PrimaryBtn` — parameter baru `trailingIcon: Boolean = false` (default = PERSIS perilaku
     lama, ikon di kiri teks kalau `icon` diisi). Ditaruh di AKHIR daftar parameter.
  2. `AppDialog` — parameter baru `icon: ImageVector? = null` (default = PERSIS perilaku lama,
     tanpa badge), nampilin `IconBox` (komponen yang udah ada) di atas judul kalau diisi. Ditaruh
     SEBELUM `content` tapi tetap aman: dicek seluruh 18 titik pemanggilan `AppDialog` di app
     ini, semuanya cuma lewatin 2 argumen posisi (title, onDismiss) + trailing lambda, gak ada
     yang lewatin argumen posisi ke-3 — jadi `icon` otomatis default null, trailing lambda tetap
     ke-bind ke `content` (parameter terakhir) seperti biasa.
- `ui/screens/WorkspaceListScreen.kt` — dialog `draftMatch` (popup "Saran Ruang Kerja") ditulis
  ulang total pakai 2 komponen di atas + elemen baru (baris centang+lonceng, teks "Batal"
  standalone pakai `Box` + `clickable`, bukan `TextButton` Material — ngikutin idiom app ini yang
  lain, mis. `HomeDrawerContent`). Ikon panah (`Icons.Default.ArrowForward`, BUKAN varian
  `AutoMirrored` — dihindarin sesuai catatan kehati-hatian ronde 3 soal resiko mismatch namespace)
  dan ikon centang/lonceng (`Icons.Outlined.CheckBoxOutlineBlank`/`Icons.Outlined.Notifications`)
  semuanya dari `material-icons-extended` yang udah jadi dependency, nggak nambah library baru.
- versionCode/versionName → `11`/`"2.2.25"`.
- Ini menutup SEMUA 4 ronde dari urutan yang disepakati 17 Okt. Verifikasi masih statis (dibaca
  ulang + dicek 18 titik pemanggil `AppDialog` satu-satu buat mastiin perluasan parameternya aman),
  belum compile on-device.

## 18 Oktober 2026 (ronde 3/4) — companion-v2.2.24-20261018

**Ekosistem draft, ronde 3/4: pemindahan manual + nama Bab baru gak hardcode lagi**
- `util/ChapterNamer.kt` (BARU) — `generateChapterName(draft)`: heuristik NON-AI (konsisten sama
  filosofi `DraftMatcher` "gratis & instan > akurat"; William sendiri milih opsi non-AI). Draft
  berjudul → judul itu sendiri. Draft tanpa judul → baris pertama isinya + prefix ACAK dari
  beberapa pilihan (bukan satu kata tetap). Draft kosong total → nama bertanggal. Hasilnya di sini
  CUMA SARAN awal, bukan final.
- `viewmodel/AppViewModel.kt`:
  1. State/fungsi pemindahan MANUAL baru: `startManualMove`/`cancelManualMove`/
     `pickWorkspaceForManualMove` — user bisa milih SENDIRI Ruang Kerja tujuan draft kapan aja
     (gak nunggu auto-match), lalu funnel ke `_chapterPicker` yang SAMA persis kayak alur
     auto-match (reuse penuh, gak ada dialog/logic Bab terpisah).
  2. State/fungsi baru `_newChapterPrompt`/`promptNewChapterName`/`confirmNewChapterName`/
     `cancelNewChapterPrompt` — `moveDraftToWorkspace()` (kasus workspace masih 0 bab) dan
     `moveDraftToNewChapter()` DULU langsung bikin Bab nama hardcode "Catatan Cepat". SEKARANG
     dua-duanya mampir ke `promptNewChapterName()` dulu — nyodorin saran dari `generateChapterName`
     tapi NUNGGU user konfirmasi/edit nama lewat dialog baru sebelum Bab-nya beneran dibikin.
  3. `NewChapterPrompt` — data class BARU, sengaja top-level (bukan nested di `AppViewModel`)
     karena perlu diakses dari `WorkspaceListScreen.kt`; StateFlow publik gak boleh "bocorin" tipe
     private (ini kesalahan desain yang sempat kebuat lalu dibenerin sebelum sempat di-build).
  4. [FIX self-audit] `@OptIn(ExperimentalCoroutinesApi::class)` yang tadinya nempel langsung di
     atas `class AppViewModel` (dipakai `flatMapLatest` di dua tempat) sempat ke-geser nangkring
     di atas `NewChapterPrompt` pas data class itu disisipkan di antaranya — ketauan & dibenerin
     sebelum sempat ke-build, bukan dari error compile.
- `ui/screens/WorkspaceListScreen.kt` — tombol "+ Buat Bab Baru: Catatan Cepat" di dialog pilih Bab
  diganti "+ Buat Bab Baru" (nama hardcode-nya emang udah gak ada lagi). Dua dialog baru: pilih
  Ruang Kerja tujuan (pemindahan manual) & konfirmasi/edit nama Bab baru (prefilled dari saran
  heuristik, pola input sama kayak dialog ubah-nama Ruang Kerja yang udah ada).
- `ui/screens/HomeDrawer.kt` — tiap baris draft di drawer sekarang punya aksi "Pindahkan" baru di
  menu titik tiga (sebelum "Hapus", soalnya non-destruktif) — ini entry point pemindahan manual.
  Ikon `Icons.Default.Folder` dipilih (bukan ikon panah/"move") buat jaga-jaga dari resiko
  mismatch namespace `AutoMirrored` kayak yang sempat bikin build gagal ronde sebelumnya.
- `MainActivity.kt` — sambungin aksi "Pindahkan" drawer ke `vm.startManualMove(d)`.
- versionCode/versionName → `10`/`"2.2.24"`.
- Verifikasi masih statis (dibaca ulang tiap file abis edit, dicek konsistensi lintas-file) — belum
  ada compile/uji on-device buat ronde ini.

## 18 Oktober 2026 (ronde 2/4) — companion-v2.2.23-20261018

**Ekosistem draft, ronde 2/4: teks saran gak hedging lagi + kategori status di Notification Center**
- `ui/screens/WorkspaceListScreen.kt` — teks popup saran: "kemungkinan besar berkaitan dengan"
  (HIGH) / "mungkin berkaitan dengan" (MEDIUM) diganti "cocok dengan" / "ada kaitan dengan".
  Masukan William: "jangan 'kemungkinan cocok', rasanya plin-plan" — kata kunci yang nyantol itu
  FAKTA (hasil regex), yang gak pasti cuma relevan-nggaknya buat user, bukan ketemunya.
- `ui/screens/NotificationCenterScreen.kt` — dua perubahan:
  1. `SuggestionRow` — teks saran (kasus DISMISSED/SNOOZED/default) ikut diganti sama kayak di
     atas, sekarang pakai `s.confidence` (field yang udah ada, sebelumnya gak dipakai teksnya)
     buat milih "cocok dengan" vs "ada kaitan dengan".
  2. Layar ini sekarang punya TAB status di atas (Belum Direspon/Nanti/Dilihat/Diabaikan/
     Dipindahkan — urut dari paling perlu aksi ke paling "kelar"), masing-masing nunjukkin
     jumlah. Di DALAM tab yang dipilih, tetap dikelompokkan per tanggal kayak sebelumnya
     (`groupSuggestionsByDay` gak diubah sama sekali — cuma dipanggil di list yang udah
     difilter). Default buka di tab "Belum Direspon". Pesan kosong dibedain: kosong total
     (belum pernah ada saran) vs kosong di tab yang lagi dipilih doang.
- versionCode/versionName → `9`/`"2.2.23"`.
- Verifikasi masih statis — dibaca ulang full-file abis edit buat jaga-jaga setelah build ronde
  sebelumnya sempat gagal gara-gara gap file, tapi tetap belum ada compile/uji on-device.

## 18 Oktober 2026 (lengkap) — companion-v2.2.22-20261018

**Build pertama gagal — bukan bug kode baru, file dari ronde v2.2.20/v2.2.21 kayaknya belum
semua ketaruh di project William**
- Error compile yang dilaporkan: `DraftMatcher.kt:62` & `AppViewModel.kt:498` — dua-duanya
  "Unresolved reference / No parameter with name 'dismissedMatchWorkspaceIds'". Field ini
  dideklarasikan di `Entities.kt` (ditambahin 16 Okt, v2.2.20) — errornya CUMA mungkin muncul
  kalau `Entities.kt` di project William gak punya field ini, padahal dua file yang error (plus
  `DraftEditor.kt`/`LocalStorage.kt`) semuanya udah lama (sejak v2.2.20/21) ngandelin field itu
  ada. Jadi bukan regresi dari kode ronde 1 (v2.2.22) kemarin — kemungkinan besar `Entities.kt`
  (dan mungkin file lain di ronde v2.2.20/21) belum sempat ke-apply ke project sebelum ronde ini
  ditumpuk di atasnya (pola sama kayak gap version 12-13 Okt).
- Gak nebak lebih jauh soal sebabnya (gak ada akses ke device) — solusinya: kirim ULANG satu zip
  LENGKAP semua file yang ngandelin/nyentuh `dismissedMatchWorkspaceIds` dari v2.2.20 s.d. ronde
  ini sekaligus (`Entities.kt`, `AppRepository.kt`, `DraftEditor.kt`, `LocalStorage.kt`,
  `DraftMatcher.kt`, `AppViewModel.kt`, `DraftSuggestionCheckReceiver.kt`), biar apa pun yang
  kelewat sebelumnya ketutup sekarang — nimpa file yang udah benar itu aman (isinya sama).
- versionCode/versionName TETAP `8`/`"2.2.22"` — ini bukan kerjaan baru, cuma nyelesaiin
  pengiriman v2.2.22 yang kemarin ternyata belum lengkap ke-apply.

## 17 Oktober 2026 — companion-v2.2.22-20261017

**Ekosistem draft, ronde 1/4: tunda pop-up & notifikasi sampai draft "didiemin" ~seminggu**
- William klarifikasi "sistem deteksinya agak aneh" jadi 6 poin konkret (dicatat lengkap di
  memory project). Disepakati dicicil 4 ronde; ini ronde pertama: cuma soal TIMING, belum
  nyentuh teks/kategori Notification Center, pindah manual, atau desain pop-up (ronde 2-4).
- `util/DraftMatcher.kt` — tambah `DRAFT_DORMANT_MS` (konstanta 7 hari, dipakai BERSAMA oleh
  dua titik di bawah biar gak ada risiko dua sisi diam-diam beda nilai).
- `viewmodel/AppViewModel.kt` — `checkDraftMatch()` (dipanggil tiap draft ditutup) sekarang
  CUMA nyatet match jadi status PENDING, gak peduli HIGH/MEDIUM — pop-up instan buat HIGH
  dihapus total. Pop-up beneran baru nongol lewat `checkDormantMatches()` (fungsi baru, jalan
  SEKALI tiap app dibuka lewat `init{}` baru, nunggu `repo.isReady()` dulu): nyari suggestion
  PENDING yang draft-nya udah `updatedAt` >=7 hari DAN gak lagi di-snooze, baru TRANSISI ke SEEN
  + tampilin pop-up (satu per app-open, pola sama kayak pop-up modal lain — satu dalam satu
  waktu). "Didiemin" diukur dari `Draft.updatedAt` yang udah ada, BUKAN field timestamp baru —
  draft yang masih aktif diedit otomatis nunda terus karena `updatedAt`-nya ikut maju.
- `notification/DraftSuggestionCheckReceiver.kt` — temuan tambahan pas ngecek ini: notif
  Android harian (jam 19:00) ternyata SAMA SEKALI gak peka umur draft, nagih dari hari pertama
  bahkan untuk MEDIUM yang pop-up-nya sendiri gak pernah muncul — dan pencet "Nanti" gak
  ngaruh ke notif ini sama sekali (cuma ngecek status, bukan `snoozedMatchUntil`). Diperbaiki
  sekalian: receiver ini sekarang ikut baca `drafts.json` (masih langsung dari disk, filosofi
  ringan tetap dipegang) buat cross-check umur & status snooze pakai `DRAFT_DORMANT_MS` yang
  sama dengan di atas.
- versionCode/versionName → `8`/`"2.2.22"`.
- Verifikasi masih statis (baca kode), belum ada compile/uji on-device.

## 16 Oktober 2026 (koreksi) — companion-v2.2.21-20261016

**Migrasi otomatis dismissedMatchWorkspaceId → dismissedMatchWorkspaceIds**
- William menyoroti entri v2.2.20 di bawah: "efek samping" (satu saran lama BISA nongol sekali
  lagi abis update, baru permanen ke-dismiss abis di-"Abaikan" ulang) itu tambal, bukan beresan
  tuntas — benar, dan migrasi otomatisnya genuinely gampang, cuma belum sempat dikerjain ronde
  sebelumnya.
- `data/db/LocalStorage.kt` — `coreJob` (satu-satunya titik `drafts.json` dibaca dari disk pas app
  kebuka) sekarang langsung GABUNGIN isi `dismissedMatchWorkspaceId` (field lama) ke
  `dismissedMatchWorkspaceIds` (field baru) begitu ke-load, lalu ngosongin field lama (null) di
  memori. Jalan tiap kali app dibuka (bukan migrasi sekali-terus-berharap-kesave), jadi draft yang
  gak pernah disentuh lagi pun tetap ke-migrasi tiap load. Hasilnya: dismissal lama GAK PERNAH
  ilang (digabung, bukan dibuang) DAN gak ada lagi skenario "bisa nongol sekali lagi" — state yang
  dipakai DraftMatcher/UI selalu udah termigrasi sejak app kebuka, titik.
- `data/db/Entities.kt` — komentar field lama diperbarui: dia bukan dibiarin nganggur permanen,
  tapi aktif dipakai LocalStorage.kt sebagai jembatan baca migrasi satu-arah (baca sekali, kosongin,
  gak pernah dibaca app logic lain). Satu-satunya sisa: draft yang gak pernah disave ulang abis
  migrasi bakal tetap nyimpen key lama itu di `drafts.json` DI DISK (bukan di memori/perilaku) —
  harmless, gak pernah kebaca/kepake lagi dari titik manapun.
- `app/build.gradle` — versionCode/versionName → `7`/`"2.2.21"`.

## 16 Oktober 2026 (lanjutan) — companion-v2.2.20-20261016

**Audit sistem notifikasi — fix temuan #2**
- `data/AppRepository.kt` — `deleteDraft()` sekarang cascade-delete semua `DraftSuggestion` yang
  `draftId`-nya cocok SEBELUM hapus draftnya. Dulu gak ada sama sekali — `deleteSuggestion()`
  fungsinya udah ada dari awal tapi gak pernah kepanggil dari manapun (kebuat, lupa disambungin).
  Akibatnya entri basi nyangkut status SEEN/PENDING/SNOOZED selamanya begitu draft sumbernya hilang
  (baik hapus manual maupun abis "Pindahkan", dua-duanya lewat fungsi ini), nge-inflate badge
  Notification Center & notifikasi harian ~19:00 tanpa cara ngilanginnya dari UI. Satu draft bisa
  punya lebih dari satu entri suggestion (kalau pernah cocok ke beberapa workspace beda di waktu
  beda) jadi semua yang draftId-nya cocok dibersihin, bukan cuma satu.
- `data/db/Entities.kt` — field `Draft.dismissedMatchWorkspaceId` (tunggal, `String?`) diganti
  `dismissedMatchWorkspaceIds` (`Set<String>`). Field lama DIBIARIN ADA (gak dihapus/ganti nama)
  biar `drafts.json` lama tetap kebaca aman, cuma gak dipakai logic lagi. Alasan: field tunggal
  bikin draft yang di-"Abaikan" ke workspace A lalu belakangan ke workspace B (konten draftnya
  berubah, match baru) NIMPA dismissal A — penolakan ke A kelupaan, bisa disaranin lagi padahal
  user udah bilang nggak. Efek samping yang disadari: dismissal LAMA di field lama gak otomatis
  "pindah" ke field baru, jadi ada kemungkinan satu suggestion yang kebetulan lagi nyimpen dismissal
  lama nongol sekali lagi abis update — begitu di-"Abaikan" ulang, permanen kesimpen di field baru.
- `util/DraftMatcher.kt` — filter kecocokan ikut pindah ke field baru (`!in` Set, bukan `!=` String).
- `viewmodel/AppViewModel.kt` (`dismissDraftMatch`) — nulis ke field baru dengan NAMBAH ke Set
  (`draft.dismissedMatchWorkspaceIds + match.workspace.id`), bukan nimpa.
- `ui/screens/DraftEditor.kt` — DUA tempat yang konstruksi `Draft(...)` baru dari draft lama
  (`commitAndClose` & autosave debounced) ikut dibawain field baru dari `initial`, persis kayak
  `dismissedMatchWorkspaceId`/`snoozedMatchUntil` yang udah lebih dulu butuh perlakuan ini — kalau
  kelewat, field barunya ke-reset ke kosong TIAP draft disimpan ulang (bukan cuma sekali pas migrasi).
- `app/build.gradle` — versionCode/versionName → `6`/`"2.2.20"`.

## 16 Oktober 2026 — companion-v2.2.19-20261016

**Audit sistem notifikasi (permintaan William) — fix temuan #1**
- `BootReceiver.kt` — ketemu lewat audit: receiver ini (nyalain ulang alarm AlarmManager abis HP
  reboot, soalnya semua alarm kehapus tiap restart) cuma re-arm `scheduleDailyCheck` (Pengingat
  Harian). `scheduleSuggestionCheck` (notifikasi Android buat saran draft→workspace, ekosistem
  draft Fase 3) KELEWAT, padahal polanya persis sama (komentar `AppViewModel.setDraftSuggestionNotifEnabled`
  sendiri bilang "pola sama persis kayak dailyReminderEnabled"). Akibatnya: toggle "Saran Draft"
  yang aktif bakal berhenti notif SELAMANYA abis HP di-restart, sampai togglenya dimatiin-nyalain
  manual. Diperbaiki: ditambah blok re-arm `scheduleSuggestionCheck` (gated `draft_suggestion_notif_enabled`,
  sama persis strukturnya kayak blok daily yang udah ada di atasnya).
- `app/build.gradle` — versionCode/versionName dinaikin ke `5`/`"2.2.19"`. Sekalian komentar
  histori version bump yang numpuk di `defaultConfig` (13 & 15 Okt) dipindah/diringkas jadi satu
  pointer ke file ini, biar gak nambah panjang tiap rilis — histori lengkapnya tetap ada, di sini.
- Temuan #2 audit notifikasi (entri `DraftSuggestion` basi gak pernah dibersihkan) BELUM disentuh
  — nunggu giliran, William minta mulai dari #1 dulu.

## 15 Oktober 2026 — companion-v2.2.18-20261015

**Fix bug FAB "+" Beranda "loncat" pas app baru dibuka**
- `MainActivity.kt` — William lapor: pas Beranda baru kebuka, 3 menu bottom nav bar sempet nggak
  langsung muncul, tombol "+" (FAB) kelihatan lebih turun terus TIBA-TIBA naik — klik ke tombol itu
  jadi sering gak kena/kerasa gak responsif. Akar masalah: `currentBackStackEntryAsState()` masih
  null di FRAME PERTAMA (NavHost baru nempelin graph & pindah ke startDestination belakangan di
  composition pass yang sama, state-nya baru ke-update di recomposition berikutnya) — `currentRoute`
  jadi null sesaat → `isHome` false → `NavigationBar` (bottom nav) SAMA SEKALI gak dirender di frame
  itu → tinggi yang kesedia buat NavHost (lewat padding Scaffold) sementara lebih tinggi dari
  harusnya → FAB (nempatin diri lewat `Alignment.BottomEnd`, ngisi tinggi NavHost itu) kerender
  lebih turun, lalu "loncat" naik begitu NavigationBar nongol di frame berikutnya & Scaffold ngitung
  ulang padding-nya — pas-pasan sama momen diklik. Diperbaiki: `currentRoute` sekarang fallback ke
  `"home"` (persis startDestination NavHost, satu-satunya rute yang mungkin aktif sebelum graph-nya
  nempel) alih-alih `null`, jadi bottom bar & FAB langsung di posisi final dari frame pertama, gak
  ada lagi loncatan. Verifikasi masih statis (baca & telusur kode) — belum ke-compile+jalan beneran
  di sandbox ini, tunggu konfirmasi build dari device.

## 13 Oktober 2026 — companion-v2.2.17-20261013

**Nutup gap version**
- `app/build.gradle` — `versionCode`/`versionName` ketauan ketinggalan jauh (`2`/`"2.1.2"`) dari
  urutan zip pengiriman (udah sampe v2.2.16) — tanda `WorkspaceListScreen.kt` hasil Prioritas 1
  (12 Okt) belum sempat disalin balik ke project asli sebelum di-build & di-zip ulang. Dinaikin
  ke `3`/`"2.2.17"` biar nerusin urutan. versionCode SEKEDAR +1 dari yang kebaca di sini — BUKAN
  dicocokkan ke angka asli di device, cek manual kalau ternyata udah lebih tinggi.
- `ui/screens/WorkspaceListScreen.kt` — fix Prioritas 1 (11 Okt, lihat entri di bawah) diterapkan
  ULANG di sini, di tree root yang benar. Dicek dulu: file lain yang disentuh audit 10-11 Okt
  (`Entities.kt`, `AppViewModel.kt`, `TabMateri.kt`, `MarkdownStructureCleaner.kt`, `AiEngine.kt`)
  SEMUANYA udah versi terbaru di tree ini — cuma file ini doang yang ketinggalan, bukan seluruh
  project.

**Dependency — centralisasi versi Kotlin**
- `gradle/libs.versions.toml` + `app/build.gradle` — plugin Compose & serialization compiler
  (`org.jetbrains.kotlin.plugin.compose`/`.serialization`) dulu hardcode versi string `'2.3.21'`
  sendiri-sendiri di `app/build.gradle`, terpisah dari `kotlin-android` yang ambil dari
  `version.ref "kotlin"` di version catalog walau nilainya sama persis. Drift risk kalau salah
  satu diupdate lupa yang lain (pola sama kayak token-budget `AiEngine.kt`). Sekarang dua-duanya
  juga lewat `alias(libs.plugins.kotlin.compose/.serialization)`, satu sumber kebenaran.

## 11 Oktober 2026 — companion-v2.2.16-20261011

**Prioritas 1 (standardisasi waktu) — SELESAI**
- `ui/screens/WorkspaceListScreen.kt` — `Calendar.getInstance()` (ikut timezone device) diganti
  `DateUtils.currentZoned()` (userZoneId terpusat, Asia/Jakarta) buat nentuin jam salam Beranda.
  Pelanggaran prinsip Date & Time Standardization yang kelewat pas migrasi 9 file 26-27 Sep (baris
  ini baru ada di file ini belakangan, abis split 28 Sep). Import `java.util.*` yang jadi gak
  kepake ikut dibuang. Perilaku berubah dikit DENGAN SENGAJA: salam sekarang tetap ngikutin WIB
  walau timezone device beda — sesuai keputusan "zona waktu aplikasi" di dokumen prioritas audit.

**Prioritas 2 (FIX15) — diverifikasi statis**
- Gak ada file yang diubah. Ditelusuri ulang logic round-trip parse → live-edit sync (dua arah) →
  toggle toolbar → serialize di `NativeTextField.kt`, `NativeTextState.kt`, `NativeLiveStyle.kt`,
  `MarkdownStyleCodec.kt`, `NativeFormatting.kt`, `CommandDispatcher.kt`, dan bagian toolbar
  `NotebookEditor.kt` — gak ketemu kejanggalan referensi/logic.

**Prioritas 3 (GoogleCalendarAuth) — status gak berubah**
- Gak ada file yang diubah. `AuthorizationRequest.builder()` (huruf kecil) masih belum pernah
  kebukti compile beneran atau nggak.

**Prioritas 4 (audit config Android) — SELESAI (13 Okt, lihat `technical-principles.md`)**
- Permission (`READ_CALENDAR`/`WRITE_CALENDAR`/dst.) cocok persis kebutuhan kode, gak ada yang
  nganggur/kurang. `FileProvider`/`file_paths.xml` valid, cocok sama path yang dipakai kode.
  `minifyEnabled false` di release (sengaja/default, gak diubah). `play-services-auth:21.2.0`
  sudah ada (setup eksternal Google Calendar selesai).

**Prioritas 5 (bersih-bersih struktur) — SELESAI**
- Dihapus 3 folder kosong nyasar di root project: `{data`, `{data/db,network,viewmodel,ui`,
  `{data/db,network,viewmodel,ui/{screens,components,theme}}` — sisa `mkdir` brace-expansion yang
  kebuka literal (bukan ke-expand), dikonfirmasi kosong (0 file) sebelum dihapus.
