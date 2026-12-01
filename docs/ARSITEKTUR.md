# Arsitektur Ruang Kerja Ringkas

Dokumen ini menjelaskan **keadaan kode saat ini** (per 1 Desember 2026, versi 2.2.89). Riwayat perubahan ada di [`CHANGELOG.md`](../CHANGELOG.md); alasan keputusan desain ada di [`KEPUTUSAN.md`](KEPUTUSAN.md); dua subsistem besar punya dokumen sendiri: [`ARSITEKTUR_EDITOR.md`](../app/src/main/kotlin/com/ruangkerja/companion/editor/ARSITEKTUR_EDITOR.md) dan [`MINDMAP.md`](../app/src/main/kotlin/com/ruangkerja/companion/util/MINDMAP.md).

## 1. Gambaran

Aplikasi Android (Kotlin, Jetpack Compose, Material 3) satu modul `app`, paket dasar `com.ruangkerja.companion`. Hierarki isi: **Ruang Kerja → Bab → Materi**, dengan Tugas, Jadwal, Draft, Flashcard, Mind Map, dan Diskusi AI di sekitarnya. Data utama disimpan **lokal** sebagai berkas JSON; sinkronisasi ke Supabase bersifat opsional (setelah login Google). AI dipanggil lewat satu edge function Supabase (`ai-proxy`) atau, bila pengguna mengaktifkan Fitur Lanjutan, langsung ke penyedia dengan key milik pengguna.

## 2. Lapisan dan aliran

```
UI (ui/screens, ui/components)
   │  state: StateFlow            aksi: lambda / kelas aksi kecil
   ▼
AppViewModel  — fasad tipis (±540 baris), merakit controller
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

Klien HTTP dan konfigurasi Json dipakai bersama: `network/HttpClients.kt` (satu klien dasar, tiga turunan dengan batas waktu berbeda) dan `util/AppJson.kt`.

## 3. Paket

| Paket | Isi | Berkas / baris |
|---|---|---|
| (akar) | `MainActivity` (navigasi, dialog tingkat akar, komposisi aplikasi) | 1 / 553 |
| `viewmodel` | `AppViewModel` (fasad) dan 16 controller domain | 17 / 2529 |
| `data` | `AppRepository` (satu pintu data, termasuk hapus bertingkat) | 1 / 348 |
| `data/db` | `Entities`, `LocalStorage`, `JsonFileStore`, model Mind Map | 4 / 824 |
| `data/sync` | `SyncManager`, `SyncMetaStore`, model sinkron | 3 / 600 |
| `network` | `AiEngine` dan backend AI, `HttpClients`, Jina, kalender | 15 / 1934 |
| `auth` | Login Supabase/Google, otorisasi Google Calendar | 2 / 302 |
| `editor` | Editor blok (`core`, `commands`, `controller`) | 4 / 561 (controller) |
| `rag` | Pemotongan teks dan pengambilan potongan | 1 / 149 |
| `ocr` | OCR foto dan ekstraksi teks PDF | 3 / 98 |
| `report` | Pembuat laporan PDF | 1 / 459 |
| `notification` | Receiver pengingat, saran draft, boot | 5 / 393 |
| `util` | Tanggal, Markdown, Mind Map (codec/parser/ops), pencocok draft, `AppJson` | 14 / 1561 |
| `ui/screens` | 19 layar dan tab | 19 / 6565 |
| `ui/components` | Komponen bersama, editor Compose, renderer Markdown | 10 / 3034 |
| `ui/theme` | Warna, tema, tipografi | 5 / 346 |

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

`selectChapter()` dan `clearTransientState()` tetap di `AppViewModel` karena mengoordinasi beberapa domain.

## 5. Penyimpanan lokal

`LocalStorage` memegang state di memori (`StateFlow`) dan menulis ke `filesDir` lewat `JsonFileStore`:

- Berkas: `workspaces.json`, `chapters.json`, `materials.json`, `tasks.json`, `drafts.json`, `flashcards.json`, `schedule_entries.json`, `suggestions.json`, `chat_threads.json`, `chat_messages.json`, `chunks.json` (embedding RAG).
- Penulisan atomik: tulis ke `.tmp` lalu `rename()`; berkas yang gagal di-parse dipindah ke karantina, tidak ditimpa.
- Semua fungsi tulis `LocalStorage` berjalan di bawah satu `Mutex` (`mutate`); pembacaan tidak dikunci.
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
| S | Baik | `AppViewModel` 1632 → ±540 baris; 16 controller. Sisa: berkas UI besar (`NotebookEditor`, `WorkspaceListScreen`, `TabMindMap`, `JadwalScreen`, `DraftEditor`, `SettingsScreen` masing-masing sekitar 600–720 baris). |
| O | Cukup | Backend AI dapat ditambah lewat `AiBackend`; routing penyedia ada di server. |
| L | Tanpa pelanggaran yang diketahui | |
| I | Setengah jalan | Layar kecil dan tab Catatan, Ringkasan, Flashcard, Diskusi, Aktivitas, Favorit sudah menerima state dan aksi, bukan `AppViewModel`. Masih menerima `vm`: `WorkspaceListScreen`, `SettingsScreen`, `WorkspaceDetailScreen`, `JadwalScreen`, `TabMindMap`, `TabMateri`, `ChapterDetailScreen`. |
| D | Langkah 1 selesai | Klien HTTP dan Json tunggal serta klien disuntik lewat konstruktor. Belum: antarmuka peran untuk `AppRepository`, `LocalStorage` di balik antarmuka, composition root. Interface yang ada: `AiBackend`, `WebContentExtractor`. |

## 9. Pengujian

`app/src/test`: `ChunkRetrievalTest` (pemotongan teks), `LocalStorageTest` (tulis atomik, karantina berkas rusak, tulis paralel, tulis tanpa persist), `HttpClientsTest` (batas waktu dan berbagi pool). Controller belum punya tes karena masih bergantung pada kelas konkret; itu tujuan langkah DIP berikutnya.

## 10. Hal yang diketahui belum rapi

Daftar lengkap dan urutan pengerjaan ada di [`audit/audit-solid-ulang-dan-lisensi-29nov2026.md`](audit/audit-solid-ulang-dan-lisensi-29nov2026.md) dan [`audit/dip-lapis-data-30nov2026.md`](audit/dip-lapis-data-30nov2026.md). Ringkasnya: `save()` menelan galat tulis; hapus bertingkat tidak atomik; `chunks.json` menyimpan embedding sebagai teks JSON dan ditulis ulang utuh; R8/minify belum aktif; `Block` dan `DraftBlock` duplikat; berkas Mind Map tersebar di tiga paket.
