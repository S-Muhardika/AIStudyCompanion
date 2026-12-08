# Arsitektur Ruang Kerja Ringkas

Dokumen ini menjelaskan **keadaan kode saat ini** (per 2 Desember 2026, versi 2.2.94). Riwayat perubahan ada di [`CHANGELOG.md`](../CHANGELOG.md); alasan keputusan desain ada di [`KEPUTUSAN.md`](KEPUTUSAN.md); dua subsistem besar punya dokumen sendiri: [`ARSITEKTUR_EDITOR.md`](../app/src/main/kotlin/com/ruangkerja/companion/editor/ARSITEKTUR_EDITOR.md) dan [`MINDMAP.md`](../app/src/main/kotlin/com/ruangkerja/companion/util/MINDMAP.md).

## 1. Gambaran

Aplikasi Android (Kotlin, Jetpack Compose, Material 3) satu modul `app`, paket dasar `com.ruangkerja.companion`. Hierarki isi: **Ruang Kerja → Bab → Materi**, dengan Tugas, Jadwal, Draft, Flashcard, Mind Map, dan Diskusi AI di sekitarnya. Data utama disimpan **lokal** sebagai berkas JSON; sinkronisasi ke Supabase bersifat opsional (setelah login Google). AI dipanggil lewat satu edge function Supabase (`ai-proxy`) atau, bila pengguna mengaktifkan Fitur Lanjutan, langsung ke penyedia dengan key milik pengguna.

## 2. Lapisan dan aliran

```
UI (ui/screens, ui/components)
   │  state: StateFlow            aksi: lambda / kelas aksi kecil
   ▼
AppViewModel  — fasad tipis (±540 baris), merakit controller; objek konkret diambil dari AppContainer
   │
   ▼
Controller per domain (viewmodel/*Controller.kt)
   │                         │
   ▼                         ▼
AppRepository  ──►  LocalStorage (data/db)        AiEngine ──► AiBackend
   │                  JsonFileStore, mutex tulis        │         ├─ AiProxyClient (bawaan)
   ▼                                                    │         ├─ GeminiDirectBackend (key pengguna)
SyncManager ──► Supabase (opsional)                     │         └─ OpenAiCompatibleService (Groq/Cerebras/kustom)
                                                        ▼
                                         WebContentExtractor ◄─ JinaExtractor (impor URL)
```

Klien HTTP dan konfigurasi Json dipakai bersama: `network/HttpClients.kt` (satu klien dasar, empat turunan dengan batas waktu berbeda) dan `util/AppJson.kt`.

## 3. Paket

| Paket | Isi | Berkas / baris |
|---|---|---|
| (akar) | `MainActivity` (komposisi aplikasi), `AppNavRoutes` (rute NavHost), `AppNavigation` (tab dan bilah bawah), `AppRootDialogs` (dialog tingkat akar), `RkrApplication` dan `AppContainer` (composition root) | 6 / ±900 |
| `viewmodel` | `AppViewModel` (fasad) dan 17 controller domain | 18 / 2755 |
| `data` | `AppRepository` (satu pintu data, termasuk hapus bertingkat) dan antarmuka peran (`RepositoryRoles.kt`) | 2 / ±450 |
| `data/db` | `Entities`, `LocalStorage`, `JsonFileStore`, model Mind Map | 4 / 824 |
| `data/profile` | Profil pengguna: model dan aturan nama (`ProfileModels`), `ProfileStore` (Supabase `profiles`), `ProfileCache`, `AvatarLoader` | 4 / ±290 |
| `data/sync` | `SyncManager`, `SyncSteps` (satu langkah per entitas), `SyncMetaStore`, kontrak sinkron (`CloudSync`), model sinkron | 5 / ±700 |
| `network` | `AiEngine`, antarmuka peran AI, backend AI, `HttpClients`, Jina, kalender | 16 / ±1990 |
| `auth` | Login Supabase/Google, otorisasi Google Calendar | 2 / 302 |
| `editor` | Editor blok (`core`, `commands`, `controller`) | 4 / 561 (controller) |
| `rag` | Pemotongan teks dan pengambilan potongan | 1 / 149 |
| `ocr` | OCR foto dan ekstraksi teks PDF | 3 / 98 |
| `report` | Pembuat laporan PDF | 1 / 459 |
| `notification` | Receiver pengingat, saran draft, boot | 5 / 393 |
| `util` | Tanggal, Markdown, Mind Map (codec/parser/ops), pencocok draft, `AppJson` | 14 / 1561 |
| `ui/screens` | Layar, tab, dan bagian layar (termasuk `AkunScreen`) | 28 / ±7250 |
| `ui/components` | Komponen bersama, editor Compose, renderer Markdown, `ProfileAvatar` | 14 / ±3210 |
| `ui/theme` | Warna, tema, tipografi | 5 / 346 |
| `ui/assets` | Katalog aset RKR: ikon, ilustrasi Empty State (diwarnai ulang dari token tema), Content Preview | 5 / 289 |

## 4. Controller domain

`AppViewModel` hanya merakit dan mendelegasikan; logika tiap domain ada di controller sendiri.

| Controller | Domain |
|---|---|
| `WorkspaceController`, `ChapterController` | Ruang Kerja; daftar Bab (tambah, pindah, duplikat, massal) |
| `ChapterDetailController` | Bab yang dibuka, catatan, Ringkasan AI |
| `MaterialController` | Materi (CRUD, impor URL, aksi AI, reindex embedding RAG) |
| `EditorController`, `ChapterGenerationController` | Target editor; pembuatan Bab lewat AI |
| `DiskusiController` | Thread dan pesan Diskusi, streaming, checkpoint, RAG |
| `MindMapController`, `FlashcardController` | Mind Map; Flashcard |
| `TaskController`, `ScheduleController` | Tugas (kalender, pengingat); Jadwal rutin |
| `DraftSuggestionController` | Draft dan saran pemindahan ke Bab |
| `SearchController` | Pencarian lintas data |
| `PreferencesController` | Tema, aksen, bahasa, layout, notifikasi |
| `ExportController` | Ekspor, restore, laporan PDF |
| `AccountSyncController` | Login, sinkron cloud, deteksi akun berbeda |
| `ProfileController` | Nama tampilan (disimpan di server), foto, nama depan untuk sapaan dan Diskusi (K-34, K-35) |

`selectChapter()` dan `clearTransientState()` tetap di `AppViewModel` karena mengoordinasi beberapa domain.

## 5. Penyimpanan lokal

`LocalStorage` memegang state di memori (`StateFlow`) dan menulis ke `filesDir` lewat `JsonFileStore`:

- Berkas: `workspaces.json`, `chapters.json`, `materials.json`, `tasks.json`, `drafts.json`, `flashcards.json`, `schedule_entries.json`, `suggestions.json`, `chat_threads.json`, `chat_messages.json`, `chunks.json` (embedding RAG).
- Penulisan atomik: tulis ke `.tmp` lalu `rename()`; berkas yang gagal di-parse dipindah ke karantina, tidak ditimpa.
- Semua fungsi tulis `LocalStorage` berjalan di bawah satu `Mutex` (`mutate`); pembacaan tidak dikunci.
- Kegagalan menulis tidak melempar, tetapi dilaporkan lewat `JsonFileStore.failures` (diteruskan ke `AppViewModel.storageWriteFailures`; `MainActivity` menampilkan pesan, paling sering sekali tiap 15 detik). Memori tetap diperbarui (K-30).
- Hapus Bab dan hapus Ruang Kerja menulis data anak lebih dulu dan induk terakhir, dan berhenti di kegagalan pertama; menghapus ulang menuntaskan sisanya.
- Penulisan pesan Diskusi saat streaming dibatasi (paling cepat tiap 700 ms; pasti saat selesai, gagal, atau dibatalkan).
- Hanya lokal (tidak ikut sinkron): jadwal rutin, Diskusi, saran draft, potongan RAG, status `favorited`.

## 6. Sinkronisasi

`SyncManager` mendorong dan menarik enam tabel Supabase: `workspaces`, `chapters`, `materials`, `tasks`, `drafts`, `flashcard_sets`, dengan aturan *last-writer-wins* berbasis `updated_at` dan penanda hapus (tombstone). Sinkron berjalan setelah login dan atas permintaan pengguna; pengguna bisa memakai aplikasi sepenuhnya tanpa login (kecuali fitur AI bawaan, yang wajib login).

## 7. Jalur AI

- `AiEngine` memilih `AiBackend`: tanpa Fitur Lanjutan selalu `AiProxyClient` (edge function `ai-proxy`: kuota per akun, routing penyedia per fitur, fallback); dengan Fitur Lanjutan memakai key milik pengguna lewat `GeminiDirectBackend` atau `OpenAiCompatibleService`.
- Diskusi memakai streaming SSE pada jalur bawaan; jalur key pengguna dibungkus menjadi satu `Delta` dan satu `Done`.
- Impor URL memakai `WebContentExtractor` (implementasi `JinaExtractor`), lalu `MarkdownStructureCleaner`.
- Detail server: lihat [`audit/patch-ai-proxy-v58-thinking-29nov2026.md`](audit/patch-ai-proxy-v58-thinking-29nov2026.md) dan arsip [`riwayat/`](riwayat/).

## 8. Status prinsip SOLID

| Prinsip | Status | Catatan |
|---|---|---|
| S | Baik | `AppViewModel` 1632 → ±540 baris; 16 controller. Berkas UI besar sudah dipecah per tanggung jawab (v2.2.106 `NotebookEditor`; v2.2.108 `MainActivity` 750 → 255, `WorkspaceListScreen`, `TabMindMap`, `JadwalScreen`, `SettingsScreen`, `DraftEditor`, `CommonComponents`). Berkas Kotlin terbesar kini ±570 baris. Fungsi komposabel utama yang masih panjang (`WorkspaceListScreen`, `JadwalScreen`, `TabMindMap`, `RuangKerjaApp`) ditunda ke pekerjaan UI/UX. |
| O | Baik (v2.2.109) | Backend AI dapat ditambah lewat `AiBackend`; routing penyedia ada di server. Daftar data lokal memakai `CrudStore` generik; entitas sinkron didaftarkan sebagai `SyncStep` di `data/sync/SyncSteps.kt`. Entitas baru = satu deklarasi `CrudStore` di `LocalStorage`, satu elemen di `syncSteps()`, dan satu pasang `applyRemote...` di `SyncLocalStore`. |
| L | Tanpa pelanggaran yang diketahui | |
| I | Selesai untuk UI (v2.2.101) | Layar kecil dan tab Catatan, Ringkasan, Materi, Flashcard, Diskusi, Aktivitas, Favorit, Mind Map, layar Jadwal, daftar Bab (`WorkspaceDetailScreen`), dan layar Editor Materi sudah menerima state dan aksi, bukan `AppViewModel`. `SettingsScreen` kini menerima paket kecil per grup (`SettingsTampilan`, `SettingsNotifikasi`, `SettingsData`) dan `AiSettings`; halaman Akun (`AkunScreen`, v2.2.111) menerima `ProfilUi` dan `AkunUi`, dan tampilan ringkas profil (header Beranda, menu samping, sapaan) menerima `ProfilRingkas`. Beranda (`WorkspaceListScreen`) menerima tiga paket (`DaftarRuangKerjaUi`, `BerandaDashboardUi`, `BerandaDraftUi`). `ChapterDetailScreen` menerima `ChapterDetailUi` (Bab, Materi, dan satu paket per tab). Tidak ada lagi layar atau tab di `ui/` yang menerima `AppViewModel`; perakitan paket ada di `MainActivity` (composition root). |
| D | Langkah 4 selesai | Klien HTTP dan Json tunggal; klien disuntik lewat konstruktor; 12 controller bergantung pada antarmuka peran data (`data/RepositoryRoles.kt`) dan 6 controller AI pada antarmuka peran AI (`network/AiRoles.kt`); sinkron lewat `CloudSync`, `SyncLocalStore`, `SyncMetaStore`; sesi login lewat `AuthSession` (v2.2.102; `SyncManager`, `AccountSyncController`, `AiProxyClient`, `AiEngine` tidak lagi membaca `SupabaseAuthManager`), dan klien Postgrest disuntik ke `SyncManager` lewat fungsi. Composition root: `AppContainer` (malas) dimiliki `RkrApplication`, dan `AppViewModel` mengambil objek konkret dari sana (v2.2.105; sudah dikirim di v2.2.92 tetapi berkasnya belum terpasang di proyek). `AppRepository` bergantung pada antarmuka `LocalDataSource` (v2.2.103), bukan `LocalStorage`. `BootReceiver` dan `DraftSuggestionCheckReceiver` membaca data lewat `BackgroundDataReader` (v2.2.104), aturan keputusannya di `notification/ReceiverRules.kt`. Sisa DIP: keputusan soal `AppContainer` |

## 9. Pengujian

`app/src/test`: `ChunkRetrievalTest` (pemotongan teks), `LocalStorageTest` (tulis atomik, karantina berkas rusak, tulis paralel, tulis tanpa persist), `WriteFailureTest` (kegagalan tulis dilaporkan, hapus bertingkat berhenti dan dapat diulang), `NotifyThrottleTest`, `CrudStoreTest` (operasi CRUD generik, urutan tulis, kegagalan tulis), `SyncStepsTest` (urutan dan pemetaan langkah sinkron), `HttpClientsTest` (batas waktu dan berbagi pool), `ScheduleControllerTest` dan `FlashcardControllerTest` (controller diuji dengan penyimpanan dan AI palsu). Controller lain kini dapat diuji dengan cara yang sama; tes tambahan belum ditulis.

## 10. Hal yang diketahui belum rapi

Daftar lengkap dan urutan pengerjaan ada di [`audit/audit-solid-ulang-dan-lisensi-29nov2026.md`](audit/audit-solid-ulang-dan-lisensi-29nov2026.md) dan [`audit/dip-lapis-data-30nov2026.md`](audit/dip-lapis-data-30nov2026.md). Ringkasnya: `chunks.json` menyimpan embedding sebagai teks JSON dan ditulis ulang utuh; R8/minify belum aktif (K-33); belum ada hapus akun di dalam aplikasi (lihat [`audit/kesiapan-rilis-06des2026.md`](audit/kesiapan-rilis-06des2026.md)); berkas Mind Map tersebar di tiga paket.
