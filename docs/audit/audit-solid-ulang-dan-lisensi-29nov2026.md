# Audit ulang SOLID + daftar library dan lisensi (29 Nov 2026, source v2.2.82)

Metode: skrip metrik + grep atas 112 file Kotlin (16.074 baris kode non-komentar), baca gradle/libs.versions.toml dan app/build.gradle. Tidak ada kode diubah. Tidak ada compiler/emulator di sandbox, jadi ini audit struktur, bukan uji perilaku.

## Kesimpulan
Belum sepenuhnya sesuai SOLID. Lapisan ViewModel/backend sudah jauh lebih baik (S, O, L cukup baik); yang masih lemah adalah I (UI menerima AppViewModel utuh) dan D (hampir tanpa abstraksi dan semua kelas dibangun sendiri).

| Prinsip | Nilai | Ringkas |
|---|---|---|
| S (Single Responsibility) | Baik di ViewModel/backend, sedang di UI/data | AppViewModel 1619 baris → 542 (271 baris kode), 15 controller. Sisa: beberapa file UI besar dan LocalStorage. |
| O (Open/Closed) | Cukup | AiBackend dan WebContentExtractor sudah interface. Block (sealed) masih di-switch 29 kali di 5 file. |
| L (Liskov) | Baik | Tiga implementor AiBackend lewat PromptedAiBackend; tidak ada TODO()/NotImplementedError/UnsupportedOperation. |
| I (Interface Segregation) | Lemah | 18 file UI menerima `vm: AppViewModel` (152 anggota publik). |
| D (Dependency Inversion) | Lemah | Hanya 2 interface di seluruh app; 12 controller bergantung ke AppRepository/AiEngine konkret. |

## Temuan per prinsip

### S
- File terbesar (baris kode): TabMindMap 640, JadwalScreen 590, SettingsScreen 559 (13 composable), CommonComponents 489 (26 composable campuran: kumpulan komponen tak berkaitan), WorkspaceListScreen 480, NotebookEditor 465, DraftEditor 464.
- LocalStorage: 54 fungsi, pola CRUD yang sama berulang per entitas (Task/Suggestion/ScheduleEntry/Material/Draft/Chapter ×3, Workspace/ChatThread/ChatMessage ×2). Kandidat CrudStore generik.
- DraftEditor.kt punya model blok sendiri (`private sealed class DraftBlock`: Txt/Tbl) paralel dengan `editor/core/Block` (Text/Quote/Table): dua model blok untuk konsep yang mirip.
- AppViewModel kini fasad: 103 fungsi, tetapi hanya 4 yang berbadan logic (markStudiedToday, selectChapter, clearTransientState, resolveLastChapterCard); sisanya delegasi.
- MindMap* masih tersebar di util/, data/, ui/ (langkah 4 belum dikerjakan).

### O
- Baik: `AiBackend` (+`PromptedAiBackend`), `WebContentExtractor`. Menambah layanan = kelas baru.
- `AiEngine.backendFor` memakai `when (cfg.provider)` pada enum 4 nilai: tertutup tapi wajar.
- `Block` sealed: 29 `is Block.` di 5 file (BlockManager, CommandDispatcher, EditorAiImageActions, Block, NotebookEditor). Menambah jenis blok menyentuh 5 file. Area paling sensitif (riwayat regresi FIX13/FIX15), dikerjakan terakhir dan terpisah.

### L
- Tidak ditemukan pelanggaran. Catatan: kontrak `WebContentExtractor`/`AiBackend` hanya terdokumentasi, belum ada contract test.

### I
Anggota vm.* berbeda yang dipakai per file: WorkspaceListScreen 29, MainActivity 28, SettingsScreen 26, WorkspaceDetailScreen 17, TabMindMap 15, JadwalScreen 15, TabDiskusi 11, FavoritScreen 11, TabMateri 10, TabFlashcard 7, AktivitasScreen 6, TabRingkasan 3, ProgressScreen 3, DraftEditor 3, NotificationCenterScreen 2, ChapterDetailScreen 2, TabCatatan 1, SearchScreen 1.
Layar kecil (1-3 anggota) mudah disempitkan; yang besar sebaiknya menerima controller/state-holder per domain (sekarang sudah ada 15) alih-alih fasad.

### D
- Interface di seluruh app: `AiBackend`, `WebContentExtractor` (2).
- `AppViewModel` membangun sendiri `AppRepository(LocalStorage(app), syncMeta)` dan `AiEngine(app)`; tidak ada composition root/DI. `AppRepository` bergantung ke `LocalStorage` konkret.
- 24 `object` singleton dipanggil statis (GoogleCalendarAuth, SupabaseAuthManager, OcrHelper, PdfTextExtractor, NotificationHelper, ReportPdfBuilder, dll.).
- Empat `OkHttpClient.Builder` terpisah (AiHttpClient, GoogleCalendarService, OpenAiCompatibleService, JinaExtractor): tidak berbagi connection pool/konfigurasi.
- Dampak: hanya 2 file tes (ChunkRetrievalTest, LocalStorageTest); controller tidak bisa dites tanpa AppRepository/AiEngine asli.

## Urutan perbaikan yang disarankan (belum dikerjakan)
1. ISP untuk UI: mulai layar 1-3 anggota (SearchScreen, TabCatatan, ChapterDetailScreen, NotificationCenterScreen, TabRingkasan, ProgressScreen, DraftEditor), lalu layar besar menerima controller per domain. Risiko rendah.
2. DIP lapis data: interface repository per domain dan `LocalStorage` di balik interface; satu OkHttpClient bersama; composition root (AppContainer). Sedang.
3. CrudStore generik untuk LocalStorage/SyncManager (pilot 1 entitas). Sedang.
4. Pecah file UI besar: CommonComponents (per jenis komponen), SettingsScreen (per bagian), TabMindMap, JadwalScreen. Rendah-sedang.
5. Satukan DraftBlock dengan model blok editor atau dokumentasikan alasan terpisah.
6. Langkah 4 (paket mindmap/), lalu BlockContent/interface Block terakhir.

## Library dan lisensi
Daftar dari app/build.gradle (dependencies) dan libs.versions.toml. Status verifikasi: [V] dicek ke halaman resmi sesi ini; [P] dari pengetahuan saya (pos POM Google tidak bisa dibaca karena situsnya melarang akses otomatis), mohon dicek sebelum rilis publik.

| Library | Versi | Dipakai di | Lisensi |
|---|---|---|---|
| Compose BOM, ui, ui-graphics, material3, material-icons-extended | BOM 2026.03.00 | UI (27 file ikon) | Apache-2.0 [P] |
| androidx core-ktx, activity-compose, lifecycle (runtime/compose/viewmodel), navigation-compose | 1.17.0 / 1.10.1 / 2.8.7 / 2.8.9 | seluruh app | Apache-2.0 [P] |
| richeditor-compose (MohamedRejeb) | 1.0.0-rc14 | editor catatan (5 file) | Apache-2.0 [V] |
| kotlinx-serialization-json | 1.7.3 | 17 file | Apache-2.0 [P] |
| kotlinx-coroutines-android | 1.9.0 | seluruh app | Apache-2.0 [P] |
| OkHttp | 4.12.0 | 6 file (jaringan AI, Jina, kalender) | Apache-2.0 [P] |
| supabase-kt (bom, auth-kt, postgrest-kt) | 3.6.0 | auth + sinkron (2 file) | MIT [V] |
| ktor-client-okhttp | 3.0.3 | mesin HTTP untuk supabase-kt (tanpa import langsung) | Apache-2.0 [P] |
| ML Kit text-recognition | 16.0.1 | OCR (1 file) | Bukan open source: ML Kit Terms of Service + Google APIs ToS [V]. Data diproses di perangkat, tetapi SDK mengirim metrik pemakaian ke Google; developer wajib memberi tahu pengguna (isi Data Safety di Play Console). |
| play-services-auth | 21.2.0 | kalender/OAuth (1 file) | Google (Android SDK License / Play Services terms) [P] |
| androidx.credentials + credentials-play-services-auth | 1.7.0-alpha03 | login Google (2 file) | Apache-2.0 [P]; versi ALPHA di produksi |
| googleid | 1.1.1 | login Google (2 file) | belum bisa diverifikasi [P: kemungkinan Apache-2.0] |
| Debug saja: ui-tooling, ui-test-manifest | BOM | tidak ikut rilis | Apache-2.0 [P] |
| Tes saja: JUnit 4.13.2 (EPL-1.0), mockito-core 5.14.2 dan mockito-kotlin 5.4.0 (MIT), kotlinx-coroutines-test 1.9.0 (Apache-2.0) | | tidak ikut rilis | [P] |
| Plugin build: Android Gradle Plugin 8.13.2, Kotlin 2.3.21 | | | Apache-2.0 [P] |

Catatan:
- `androidx.datastore:datastore-preferences:1.1.2` dideklarasikan tetapi TIDAK ada import di kode (0 file): dependensi tidak terpakai, bisa dihapus (memperkecil APK).
- libs.versions.toml memuat appcompat, material, constraintlayout yang tidak dideklarasikan di dependencies dan tidak diimpor: entri mati.
- Tidak ada file font di res (tidak ada lisensi font terpisah); ikon aplikasi dan listing toko dibuat sendiri (store_listing/play_store_icon_512x512.png).
- Daftar transitif lengkap (mis. yang ditarik supabase-kt) butuh `./gradlew :app:dependencies` atau plugin laporan lisensi di mesin build; tidak bisa dijalankan di sandbox.
- Layanan eksternal (bukan library, masing-masing punya syarat layanan sendiri): Gemini API, Groq, OpenRouter, NVIDIA, Z.ai, Cohere, SiliconFlow, Cloudflare Workers AI, Aion Labs (lewat ai-proxy), Supabase (hosted), Jina Reader (r.jina.ai).

## Lisensi proyek sendiri
README menyatakan "Lisensi: belum tercatat"; tidak ada berkas LICENSE di root. Tanpa lisensi tertulis, kode secara bawaan berhak cipta penuh pengembangnya (all rights reserved). Aplikasi juga belum punya layar "Lisensi sumber terbuka" untuk memuat teks/atribusi library Apache-2.0/MIT (umumnya diwajibkan saat mendistribusikan biner). Opsi: plugin `oss-licenses-plugin` Google atau layar manual. Ini bukan nasihat hukum.
Catatan terkait: release build memakai `minifyEnabled false`.
