# RKR — Audit Struktur Kode untuk SOLID (21 Nov 2026)

Audit menyeluruh atas seluruh source `app/src/main/kotlin/com/ruangkerja/companion/` (85 file), dipecah 4 lapisan dan diperiksa terpisah supaya tuntas. **Read-only — belum ada kode yang diubah.** Semua temuan di bawah ini dirujuk ke file:baris konkret, bukan dugaan.

> Catatan metodologi: "SOLID" di sini dibaca secara praktis untuk codebase Kotlin/Compose (bukan OOP inheritance-berat) — S/O/L/I/D diterjemahkan ke sinyal konkret: file/fungsi yang mengerjakan banyak hal tak-berkaitan (SRP), percabangan besar yang harus diedit tiap nambah varian baru (OCP), permukaan dependency yang kegemukan (ISP), ketiadaan abstraksi/interface yang bikin sesuatu susah diganti/diuji (DIP). LSP hampir tidak relevan (codebase ini minim inheritance dalam) — tidak dipaksakan dicari.

---

## Ringkasan eksekutif

**Temuan lintas-lapisan yang sama muncul di keempat audit independen:** hampir **nol interface/abstract class di seluruh `ui/`, `viewmodel/`, dan `data/`** (`grep -rn "^interface \|^abstract class "` cuma kena beberapa titik, semuanya di `network/`). Akibatnya:
- 17 dari 19 file layar (`ui/screens/*.kt`) menerima `vm: AppViewModel` mentah-mentah sebagai parameter — termasuk layar yang cuma pakai 1-3 fungsi dari total 106 fungsi/56 StateFlow yang dipunya `AppViewModel`. Nol layar yang bisa di-preview/diuji terpisah dari ViewModel penuh.
- `AppRepository` bergantung ke `LocalStorage` versi konkret, bukan kontrak — jadi `data/` punya masalah yang SAMA dengan `ui/`, cuma satu lapis lebih dalam.
- **Satu pengecualian yang justru jadi contoh yang BENAR**: `network/AiEngine.kt` sudah pakai `interface AiBackend` + `PromptedAiBackend` abstract template-method — nambah provider AI baru tinggal implement 1 interface, bukan edit rantai if/else. Ini pola yang layak ditiru persis ke lapisan lain, bukan nemu dari nol.

**Dua file paling berisiko/paling "gemuk":** `AppViewModel.kt` (1619 baris/106 fungsi, nyampur ~9 domain tak-berkaitan: auth, setting, draft-suggestion, workspace/chapter/materi CRUD, AI, mind map, task+kalender, jadwal) dan `LocalStorage.kt` (459 baris, 10 blok CRUD hampir identik per-entity, dari dulu sudah diketahui catch-all exception swallowing & nol write-mutex — lihat audit produksi 9 Nov, bukan temuan baru). Keduanya **sengaja ditunda** sejak Okt 2026 (item "bedah AppViewModel" cuma sempat dipetakan, belum dieksekusi) karena risikonya — sandbox ini nol compiler/emulator, jadi refactor besar di titik paling kritis ini TIDAK bisa diverifikasi sebelum sampai ke HP kamu.

**File yang sudah pernah dipecah tapi membengkak lagi:** `WorkspaceListScreen.kt` — dipecah 28 Sep jadi 518 baris, sekarang 1086 baris (23 fungsi top-level) lewat 2 ronde redesain Beranda berturut-turut yang nambahin konten tanpa pisah ulang.

**Yang SUDAH sehat, jangan disentuh/jangan dikira rusak:** `AiEngine.kt` (interface `AiBackend`, lihat di atas), `editor/commands/EditorCommand.kt` + `CommandDispatcher.kt` (SRP bersih, command-as-data vs command-execution), 5 file `util/MindMap*.kt` (dekomposisi bersih, satu job per file), `CommonComponents.kt` (476 baris tapi genuinely satu-fungsi-satu-tujuan).

---

## Lapisan 1 — Data & state (`data/`, `viewmodel/AppViewModel.kt`)

1. **[SRP, risiko BESAR]** `AppViewModel.kt` God object — 1619 baris/106 fungsi/56 StateFlow merentang ~9 domain tak-berkaitan (auth, setting app, ekosistem draft-suggestion ~15 fungsi, workspace/chapter/materi CRUD+RAG, orkestrasi AI, mind map, task+kalender+reminder, jadwal). Import-nya sendiri menyentuh hampir semua package app ini. Arah perbaikan: pecah jadi beberapa "controller" per-domain yang DIKOMPOSISI oleh `AppViewModel` (bukan diwarisi) — pola yang sama persis dengan `HistoryManager`/`BlockManager`/`CommandDispatcher` di package editor yang sudah terbukti jalan. **Sudah pernah diaudit Okt 2026, sengaja ditunda** — ini bukan temuan baru, tapi sekarang jadi prioritas utama kalau mau SOLID beneran.
2. **[DIP, risiko sedang]** Nol `interface`/`abstract class` di `data/`+`viewmodel/`. `AppRepository(private val db: LocalStorage, ...)` pegang kelas konkret, bukan kontrak — versi data-layer dari masalah yang sama di sisi UI. Arah: buat interface tipis buat `LocalStorage` (atau minimal `AppRepository`) SEBELUM memecah AppViewModel, biar controller baru di poin 1 bisa gantung ke abstraksi.
3. **[OCP, risiko BESAR]** `LocalStorage.kt` — 10 entity (Workspace/Chapter/Material/Task/ScheduleEntry/Draft/Suggestion/ChatThread/ChatMsg/Flashcard) masing-masing punya trio insert/update/delete yang nyaris identik (pola sama diulang 10x). `SyncManager.kt` sama: `tableAndIdColumnFor()` percabangan string-keyed + 12 fungsi push terpisah per-entity. Nambah entity ke-11 = copy-paste trio lagi, bukan extend sesuatu yang generik. Arah: `CrudStore<T>` generik dengan deskriptor kecil per-entity. **Ini file paling berisiko di seluruh app** (satu-satunya titik persistensi semua data) — kalau dikerjakan, WAJIB satu-entity-per-ronde dengan diff manual teliti, bukan rewrite sekaligus.
4. **[SRP, risiko kecil-sedang]** `LocalStorage.kt` nyampur I/O mentah (`writeAtomic`/`quarantineCorruptFile`) dengan business-rule (cascade-delete dll.) di kelas yang sama. Arah: keluarin jadi `JsonFileStore` kecil yang dikomposisi `LocalStorage`. **Ini langkah paling murah buat mulai** — mekanis, mempermudah poin 3 nanti.

## Lapisan 2 — Layar UI (`ui/screens/*`, `MainActivity.kt`)

1. **[ISP, besar tapi risiko kecil per-file]** 17/19 layar menerima `vm: AppViewModel` utuh. Pemakaian aktual per file bervariasi liar: `WorkspaceListScreen.kt` pakai 28 member, tapi `ChapterDetailScreen.kt`/`NotificationCenterScreen.kt`/`ProgressScreen.kt`/`SearchScreen.kt`/`TabCatatan.kt` cuma pakai 1-3 member dari total 106+56 yang tersedia. Arah: untuk layar ber-pemakaian-rendah, ganti jadi 2-4 parameter lambda/state spesifik (pola ini SUDAH setengah dipakai — `WorkspaceListScreen` sendiri juga nerima 8 callback terpisah di samping `vm`). Risiko kecil per-layar (mekanis), tapi nyapu semua 17 jadi medium karena call-site di `MainActivity.kt`/`ChapterDetailScreen.kt` ikut berubah.
2. **[DIP, besar/fondasional]** Nol interface di `ui/`+`viewmodel/` (akar dari poin 1). Arah: buat SATU interface percobaan dulu (mis. `interface HomeActions` khusus kebutuhan Beranda) di SATU layar sebagai pilot — jangan langsung disapu ke semua layar.
3. **[SRP, risiko kecil — paling actionable]** `WorkspaceListScreen.kt` (1086 baris) terbukti ngerjain 3 hal: (a) UI list/grid Ruang Kerja asli, (b) SELURUH dashboard Beranda (9 sub-composable: Greeting/Todo/Progres-ring/AksesCepat/Lanjutkan/MateriTerbaru/JadwalHariIni), (c) 2 composable (`JadwalEntryRow`, `ScheduleEntryDialog`) yang `internal` SEMATA biar `JadwalScreen.kt` bisa pinjam — komponen bersama nyasar di dalam file layar. Arah: pecah jadi `WorkspaceListScreen.kt` (job a) + `BerandaDashboard.kt` baru (job b) + pindahin 2 composable bersama itu ke `CommonComponents.kt` (job c) — PERSIS pola split 28 Sep yang sudah pernah sukses di file yang sama. **Risiko kecil, preseden sudah ada.**
4. **[OCP/SRP, kecil-sedang]** `MainActivity.kt` jadi tempat sampah akar-app: Scaffold+bottomBar+drawer+13 `composable(route)`+state 4 dialog app-root (draftMatch/chapterPicker/newChapterPrompt/draftEditTarget) semua di satu file. Arah: keluarin ekosistem dialog app-root itu jadi 1 composable (`AppRootDialogs(vm)`) dipanggil sekali dari `MainActivity` — state-nya sudah tersentralisasi, tinggal ekstraksi.
5. **Penamaan (bukan SOLID, tapi berkaitan):** layar Beranda masih bernama fungsi `WorkspaceListScreen` — nol `HomeScreen.kt` di manapun. Nama ini peninggalan sebelum file ini jadi dashboard Beranda. Ikut kebenerin otomatis kalau poin 3 dikerjakan (bagian dashboard dapat nama file sendiri).

## Lapisan 3 — Komponen UI & mesin editor (`ui/components/*`, `editor/*`)

1. **[DIP/OCP, risiko BESAR — sensitif]** `Block` sealed class (`editor/core/Block.kt`) cuma 3 varian (Text/Quote/Table) tanpa interface bersama. Akibat terukur: **23 `is Block.X` + 6 `when(block)`** tersebar di 4 file (`BlockManager.kt`, `CommandDispatcher.kt`, `Block.kt`, `NotebookEditor.kt`) — nambah varian ke-4 (mis. block gambar/kode) berarti nyentuh ~6 titik tanpa jaminan compiler "ada yang kelewat". Berkaitan: `Block.Text` (NativeTextState custom) dan `Block.Quote` (RichTextState pihak luar) punya API yang BEDA BENTUK buat konsep yang sama (ini akar kenapa butuh try-catch defensif yang baru ditambah sesi ini). Arah: `interface BlockContent` kecil (`toMarkdown()`, dll.) yang dibungkus di kedua engine. **RISIKO BESAR, DITANDAI SENSITIF** — subsistem ini punya riwayat regresi nyata (FIX13 dulu di-revert, FIX15 yang sekarang), dan crash blockquote sesi ini juga persis di area ini. Kalau dikerjakan, butuh ronde khusus + verifikasi manual ekstra-ketat, bukan "sambil lewat".
2. **[SRP, risiko sedang]** `NotebookEditor.kt` — fungsi composable utamanya (~315 baris) nyampur 5 hal: undo/redo, panggilan AI+error-toast, image-picker, derivasi status toolbar aktif (duplikasi 9 baris if/else NativeTextState-vs-RichTextState), dan wiring layout. Arah: keluarin logic AI-action+image-insert jadi fungsi/class biasa (non-Compose) yang nerima `BlockManager`+callback — pola yang sama kayak `HistoryManager`/`BlockManager` yang udah ada di package yang sama.
3. **Sudah sehat, jangan disentuh:** `EditorCommand.kt`+`CommandDispatcher.kt` (SRP bersih, memang didesain buat gampang diperluas), `CommonComponents.kt` (476 baris tapi bener-bener satu-fungsi-satu-tujuan, ukurannya doang yang besar).
4. Belum diperiksa sedalam yang lain (ukuran/kecurigaan rendah dari sekilas grep): `MindMapCanvas.kt`/`MindMapLayout.kt`, `NativeTextField.kt`, `TableEditor.kt`, `MarkdownRenderer.kt`, `ExportActions.kt`, `HistoryManager.kt` — kalau mau audit penuh suatu saat, ini sisanya.

## Lapisan 4 — Integrasi backend & util (`network/`, `auth/`, `notification/`, `ocr/`, `rag/`, `report/`, `util/`)

1. **[SRP, risiko sedang]** `GeminiService.kt` (723 baris, file terbesar di lapisan ini) nyampur 5 hal: rotasi key/model, transport HTTP edge-proxy, parsing SSE stream, transport HTTP langsung-ke-Gemini+embedding, DAN business-rule kecil (gating `thinkingLevel` per-model, mapping error). Arah: pisah transport dari business-logic kecilnya; rotasi key/model jadi state holder sendiri.
2. **[SRP, risiko sedang]** `ReportPdfBuilder.kt` (441 baris) nyampur parsing markdown + rendering PDF + I/O export file — DAN ini titik KETIGA di codebase yang punya logic "klasifikasi baris markdown" sendiri (dua lainnya: UI renderer, mesin editor — worth direkonsiliasi bareng, bukan dibenerin sendiri-sendiri).
3. **[DRY kecil, risiko kecil — gratis]** `ReportPdfBuilder.kt:397` re-implement strip-prefix blockquote sendiri (`line.trim().removePrefix(">").trim()`) padahal `stripQuotePrefix()` udah ada di keluarga file yang sama dengan `isQuoteLine()` (yang MEMANG sudah di-share dengan benar ke 3 file lain). Tinggal export & pakai yang sama.
4. **[SRP kecil]** `AiEngine.kt` nyampur orkestrasi panggilan AI dengan baca/tulis SharedPreferences buat setting BYOK. Arah: `AiSettingsStore` kecil dibungkus terpisah.
5. **Sudah sehat, contoh yang BENAR buat ditiru:** `AiEngine.kt`'s `interface AiBackend` + `PromptedAiBackend` (lihat Ringkasan Eksekutif), `AiPrompts.kt` (pure factory, nol campur konsep), 5 file `util/MindMap*.kt` (dekomposisi bersih), notification receiver yang baca JSON langsung dari disk (ini trade-off SENGAJA demi ringan, sudah terdokumentasi lama, BUKAN DIP smell baru), `embed()` yang bypass abstraksi `AiBackend` buat langsung ke Gemini (SENGAJA dikomentari, cuma Gemini yang dukung embedding — pengecualian yang wajar, bukan kelalaian).

---

## Rekomendasi urutan pengerjaan

Disusun dari yang paling murah+aman dulu ke yang paling mahal+berisiko, SELARAS dengan keempat sub-audit:

**Kelompok A — murah, aman, bisa langsung (masing-masing 1 ronde kecil, preseden sudah ada):**
1. Pecah ulang `WorkspaceListScreen.kt` → `WorkspaceListScreen.kt` + `BerandaDashboard.kt` + pindahin 2 composable bersama ke `CommonComponents.kt` (Lapisan 2 #3).
2. Keluarin `AppRootDialogs(vm)` dari `MainActivity.kt` (Lapisan 2 #4).
3. Keluarin `JsonFileStore` dari `LocalStorage.kt` — murni pemisahan I/O-vs-business-rule, belum menyentuh skema CRUD (Lapisan 1 #4).
4. Fix DRY `stripQuotePrefix` di `ReportPdfBuilder.kt` (Lapisan 4 #3) — literal 5 menit.
5. Keluarin `AiSettingsStore` dari `AiEngine.kt` (Lapisan 4 #4).

**Kelompok B — sedang, worth dikerjakan tapi butuh fokus 1 file per ronde:**
6. Pisah transport-vs-business-logic di `GeminiService.kt` (Lapisan 4 #1).
7. Keluarin logic AI-action+image-insert dari `NotebookEditor.kt` (Lapisan 3 #2).
8. ISP: ganti `vm: AppViewModel` jadi parameter sempit, MULAI dari layar ber-pemakaian-rendah dulu (ChapterDetailScreen/NotificationCenterScreen/ProgressScreen/SearchScreen/TabCatatan — Lapisan 2 #1) sebagai pilot sebelum nyapu semua 17 layar.
9. Buat interface tipis buat `LocalStorage`/`AppRepository` (Lapisan 1 #2) — nunggu/bareng poin 8 biar ada yang benar-benar makai abstraksinya.

**Kelompok C — besar & berisiko tinggi, JANGAN disapu sekaligus, harus di-pilot satu domain/entity dulu, dan dites beneran di device sebelum lanjut ke domain berikutnya (nol compiler di sandbox ini):**
10. Pecah `AppViewModel.kt` jadi controller per-domain — pilot di SATU domain dulu (mis. cuma ekosistem Draft-Suggestion, yang paling terisolasi) sebelum domain lain (Lapisan 1 #1).
11. Generic `CrudStore<T>` buat `LocalStorage.kt`/`SyncManager.kt` — pilot di SATU entity dulu, diff manual ketat (Lapisan 1 #3).
12. `interface BlockContent` buat mesin editor — **DITANDAI PALING SENSITIF** dari seluruh audit ini (riwayat regresi FIX13/FIX15, lokasi crash blockquote sesi ini) — kalau dikerjakan, ronde terpisah sendiri, verifikasi ekstra (Lapisan 3 #1).

**Catatan penting:** semua angka "risiko" di atas mempertimbangkan bahwa sandbox ini TIDAK punya Android SDK/Gradle/emulator — jadi makin besar refactor-nya, makin besar juga kemungkinan ada yang kelewat sampai kamu build sendiri di AndroidIDE. Kelompok C sebaiknya TIDAK dikirim sebagai satu zip besar sekaligus — per-domain/per-entity, kamu build+tes tiap ronde, baru lanjut ronde berikutnya (pola yang sama kayak audit-audit besar sebelumnya).
