# Audit penamaan file dan folder — 27 Nov 2026

Permintaan William: cek struktur file dan folder, cari nama yang merujuk merek internet, dan nilai apakah nama itu sesuai fungsi isinya (persiapan penerapan SOLID). Basis: zip AIStudyCompanion v2.2.64 + perubahan v2.2.65–v2.2.67 (95 file Kotlin).

**Status (28 Nov):** langkah 1 selesai (v2.2.68, build sukses). Langkah 2 selesai dibangun (v2.2.69-rev2, build sukses; rev1 gagal karena kurung DTO terpotong); tes perilaku di perangkat belum dilaporkan (audit detail: `claude/audit-langkah2-pecah-geminiservice-28nov2026.md`). Langkah 3–4 belum.

## Nama bermerek yang ditemukan

| File | Merek | Isi sebenarnya | Verdict |
|---|---|---|---|
| `network/GeminiService.kt` (735 baris) | Gemini | (a) panggilan langsung ke Gemini (jalur BYOK), (b) SELURUH klien edge function `ai-proxy`: DTO, `edgePost`, `callEdgeProxy`, streaming SSE (`chatStream`, `callEdgeProxyStream`, `parseSseEvent`), `embedViaEdgeProxy`, `fetchUsageStats`, `deviceId` | NAMA MENYESATKAN. Jalur default aplikasi (semua provider lewat proxy, 10 provider) berjalan lewat file bernama Gemini. Dua tanggung jawab dalam satu kelas (pelanggaran SRP). **Dipecah di v2.2.69** menjadi `AiProxyClient.kt` + `GeminiDirectBackend.kt`. File lama tinggal stub komentar (hapus manual). |
| `network/GeminiKeyModelRotation.kt` (71) | Gemini | rotasi kunci dan model khusus Gemini | SESUAI |
| `network/OpenAiCompatibleService.kt` (144) | OpenAI (sebagai protokol) | adaptor generik untuk endpoint yang kompatibel OpenAI (Groq, Cerebras, custom) | SESUAI. "OpenAI-compatible" menyebut protokol, bukan ketergantungan pada satu vendor. |
| `network/JinaExtractor.kt` (67) | Jina | mengambil teks halaman web lewat layanan Jina Reader | NAMA SESUAI tapi terikat vendor. Dipakai langsung oleh `AppViewModel` (bergantung pada kelas konkret). Opsional: `WebPageExtractor` di belakang interface. |
| `network/GoogleCalendarService.kt` (117) | Google | klien REST Google Calendar | SESUAI |
| `auth/GoogleCalendarAuth.kt` (106) | Google | otorisasi scope Calendar | SESUAI |
| `auth/SupabaseAuthManager.kt` (196) | Supabase | login Google lewat Credential Manager lalu sesi Supabase, `signOut`, `currentUser` | SESUAI |
| `network/AiEngine.kt` | — | enum `AiProvider` (Gemini/Groq/Cerebras/Custom) adalah pilihan BYOK, sah. Namun komentar KDoc di atas `AiEngine` masih menyebut "Gemini→Groq→Cerebras" padahal proxy kini 10 provider | KOMENTAR USANG (diperbarui di v2.2.68) |

## Nama yang tidak bermerek tapi tidak sesuai isi

1. `ui/screens/TaskScreen.kt` — file stub 11 baris, isinya dikosongkan dan tidak ada pemanggil (rute "tasks" sudah dihapus di `MainActivity`). Nama menjanjikan layar Tugas, isinya tidak ada. Hapus. (v2.2.68: William hapus manual)
2. `util/ChapterNamer.kt` — berisi `generateChapterName(draft)` dan `draftDisplayTitle(...)`. Fungsi kedua tentang judul tampilan draft, bukan penamaan bab. → `DraftNaming.kt` (v2.2.68).
3. `network/CalendarService.kt` — mengelola kalender DI PERANGKAT (CalendarContract), tetapi namanya generik dan berdampingan dengan `GoogleCalendarService`. → `DeviceCalendarService.kt` (v2.2.68).
4. `util/` — 13 file, 6 di antaranya `MindMap*` (Categories, Codec, Ops, Parser, Source) ditambah `data/db/MindMap.kt` dan `ui/components/MindMapCanvas/Layout`. Satu subsistem tersebar di tiga folder. Usul: paket `mindmap/` (perubahan paket menyentuh banyak import, risiko tinggi tanpa kompiler, kerjakan paling akhir).
5. Konvensi bahasa campur: `Beranda`, `Jadwal`, `Favorit`, `Aktivitas` (Indonesia) berdampingan dengan `Progress`, `Search`, `Settings`, `Notification` (Inggris). Tidak urgent; putuskan satu aturan sebelum penamaan berikutnya.

## Kebersihan proyek

- `app/build`, `.gradle`, `.kotlin`, `.acside`, `.ttxfolder`, `local.properties` ada di zip yang diunggah. Semuanya sudah di `.gitignore`, jadi aman untuk git, tetapi jangan membagikan zip itu secara publik: `local.properties` berisi `SUPABASE_ANON_KEY` dan `GOOGLE_WEB_CLIENT_ID`.
- Dokumen arsitektur sudah ada di tempat yang tepat (`editor/ARSITEKTUR_EDITOR.md`, `util/MINDMAP.md`). Panduan pasang/tes kini di `docs/PANDUAN_PASANG_DAN_TES.md`; migrasi SQL di `supabase/migrations/`.

## Urutan perbaikan (satu zip per langkah)

1. SELESAI (v2.2.68): hapus `TaskScreen.kt`; rename `CalendarService` → `DeviceCalendarService`; rename `ChapterNamer` → `DraftNaming`; perbarui KDoc `AiEngine`.
2. SELESAI dibangun (v2.2.69-rev2): pecah `GeminiService.kt` menjadi `AiProxyClient.kt` dan `GeminiDirectBackend.kt` (+ `AiHttpClient.kt`).
3. `JinaExtractor` di belakang interface (opsional).
4. Pindahkan subsistem MindMap ke paket `mindmap/` (terakhir).

Pemecahan `AppViewModel` per domain (domain berikutnya: Tugas) setelah langkah 1–2, supaya nama baru tidak diubah dua kali.
