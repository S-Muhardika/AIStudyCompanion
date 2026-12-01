# DIP lapis data (30 Nov 2026)

Dasar: `perbaikan-solid-isp-30nov2026.md` dan `audit-solid-ulang-dan-lisensi-29nov2026.md`. William: "Fix dip lapis data" (setelah build v2.2.84–.88 sukses dan keputusan "arsitektur dulu").

## Kondisi awal (hasil baca kode)
- 4 `OkHttpClient` terpisah (AiHttpClient.shared untuk ai-proxy dan Gemini; OpenAiCompatibleService, GoogleCalendarService, JinaExtractor membuat sendiri), tiap klien punya connection pool dan dispatcher sendiri.
- 11 instance `Json { ignoreUnknownKeys = true }` (LocalStorage, SyncMetaStore, 3 klien jaringan, MindMapCodec, 2 receiver, AppViewModel.AppJson) plus satu `Json { prettyPrint = true }` di AppRepository.
- `AppRepository` (348 baris, kelas konkret) dipakai 13 controller; `LocalStorage` (451 baris) hanya dipakai AppRepository. `AppViewModel` membuat semuanya sendiri (tidak ada Application class / composition root).
- Interface baru hanya `AiBackend` dan `WebContentExtractor`.

## Langkah 1 — v2.2.89 (versionCode 76): satu klien HTTP dan satu Json
- `network/HttpClients.kt`: satu klien dasar, tiga turunan lewat `newBuilder()` (pool dan dispatcher dibagi). `ai` 30/75/90 s, `calendar` 30/30 s, `webReader` 20/40 s; callTimeout 0 di dua yang terakhir = sama dengan perilaku lama.
- `AiProxyClient`, `GeminiDirectBackend`, `OpenAiCompatibleService`, `JinaExtractor` menerima `OkHttpClient` di konstruktor (default klien bersama). `GoogleCalendarService` adalah `object`, memakai `HttpClients.calendar` langsung.
- `util/AppJson.kt`: `AppJson` dan `AppJsonPretty` menggantikan semua instance Json; `AppJson` lama di `AppViewModel.kt` dihapus (3 controller mengimpor dari util).
- `AiHttpClient.kt` dikosongkan (William hapus manual). Tes baru `HttpClientsTest` (4 tes).

## Rencana langkah berikutnya
2. Antarmuka peran untuk repository (mis. WorkspaceStore/ChapterStore/MaterialStore/ChatStore/TaskStore/ScheduleStore/DraftStore/FlashcardStore/SyncStore); `AppRepository` mengimplementasikan semuanya; tiap controller bergantung ke antarmuka perannya saja (DIP + ISP). Tipe kembalian eksplisit di antarmuka.
3. Composition root (`AppContainer`) yang membuat LocalStorage, repository, AiEngine, klien HTTP; `AppViewModel` menerimanya. Opsional: antarmuka sumber data di bawah AppRepository supaya logika hapus bertingkat bisa dites dengan data palsu.
