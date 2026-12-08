# Ruang Kerja Ringkas

**AI Study Companion** — aplikasi Android untuk mengelola materi belajar, catatan, tugas, flashcard, mind map, dan diskusi dengan AI. Dibangun dengan Kotlin dan Jetpack Compose, dan sejak awal dikerjakan sepenuhnya dari ponsel Android (AndroidIDE/ACS + Termux), tanpa emulator.

- Package: `com.ruangkerja.companion`
- Pengembang: Satrio Muhardika
- Status: dalam pengembangan aktif (proyek portofolio)
- Lisensi: [MIT](LICENSE) — hak cipta © 2026 S-Muhardika. Library pihak ketiga tunduk pada lisensinya masing-masing (Apache-2.0, MIT, EPL-1.0; ML Kit memakai ketentuan layanan Google).

> **Tentang dokumen ini.** README ini disusun pada 24 November 2026 dari dua jenis sumber: (1) tujuh sesi kerja yang dibaca langsung dari laporan sesi mentah, dan (2) catatan proyek yang dibawa antarsesi. **Tidak ada source code, `build.gradle`, atau skema database yang diperiksa langsung.** Karena itu setiap status di bawah diberi label sumber dan tingkat verifikasi (lihat legenda). Bagian yang tidak diketahui ditulis sebagai tidak diketahui, bukan ditebak.

### Legenda status

| Label | Arti |
|---|---|
| **[TERKONFIRMASI]** | Ada bukti di laporan sesi: konfirmasi eksplisit pengguna, screenshot, atau log build asli |
| **[BELUM TERVERIFIKASI]** | Sudah diimplementasikan, tetapi belum ada konfirmasi build atau perangkat di sumber yang tersedia |
| **[CATATAN]** | Hanya berasal dari catatan proyek, tidak bisa ditelusuri ke laporan sesi mentah; kepercayaan lebih rendah |
| **[RENCANA]** | Belum dikerjakan |
| **[DIBUANG]** | Sengaja ditolak atau dihapus |

---

## 1. Ringkasan

Ruang Kerja Ringkas membantu seorang pelajar mengumpulkan materi (ketik, tempel, foto/OCR, PDF, URL), merapikannya dalam hierarki **Ruang Kerja → Bab → Materi**, lalu memanfaatkan AI untuk meringkas, membuat mind map dan flashcard, serta berdiskusi tentang isi materi sendiri.

Pilar fitur: materi, catatan, tugas, flashcard, mind map, dan diskusi AI.

## 2. Filosofi desain

1. **Local-first.** Fitur belajar inti selalu berfungsi tanpa internet. Fitur AI turun dengan mulus saat offline; fitur yang memang tidak bisa offline (misalnya Diskusi) boleh online-only.
2. **AI sebagai infrastruktur, bukan karakter.** Tidak ada persona, tidak ada sapaan otomatis, semua pemanggilan AI dimulai pengguna, dan tombol AI bergaya sekunder (outline).
3. **Mandiri dan hemat biaya.** Lebih memilih solusi gratis, modular, dan terkendali penuh. Contohnya penyimpanan JSON lokal, rantai fallback antarprovider AI, dan `AlarmManager` alih-alih FCM.
4. **Antarmuka tenang.** Palet netral hangat (Stone), mode terang/gelap, 6 warna aksen, tanpa emoji, ikon Material.
5. **Verifikasi nyata di atas kenyamanan.** Sandbox pengembangan tidak punya kompiler, sehingga hanya log build Gradle dan konfirmasi di perangkat yang dianggap bukti.

## 3. Fitur

### Inti (stabil)
- Ruang Kerja dan Bab (CRUD), tampilan grid/list, pencarian universal **[CATATAN]**
- Detail Bab dengan enam tab: Materi, Catatan, Ringkasan, Mind Map, Flashcard, Diskusi; tab dapat digeser (swipe), kecuali Mind Map karena konflik gestur (diimplementasikan di sesi 4; konfirmasi perangkat tidak tercatat khusus)
- Impor materi: ketik/tempel, foto/galeri (OCR ML Kit), PDF (PdfRenderer), URL (via Jina Reader) **[TERKONFIRMASI sesi 1: CRUD, OCR, impor URL, dan panggilan Gemini berjalan di perangkat]**
- Menu titik-tiga pada kartu; 14 aksi (pin, salin, bagikan, ekspor, duplikat, pindah, ganti nama, dll.) **[BELUM TERVERIFIKASI satu per satu]**
- Dashboard progres, manajer tugas, pengaturan (Jam Tenang, Pengingat Harian, Ekspor Data)
- Pengingat dan kalender: `AlarmManager` + `BroadcastReceiver` ("Ingatkan Aku") dan sinkron ke `CalendarContract` ("Sinkron ke Kalender"), dua sistem terpisah dengan sengaja. Izin notifikasi **[TERKONFIRMASI]**; keandalan pengingat kalender **[BELUM TERVERIFIKASI / tidak konklusif]**

### Editor catatan (`NotebookEditor`)
- Editor WYSIWYG: heading H1/H2, bold, italic, underline, strikethrough, kode, daftar, tabel inline, **Kotak Contoh** (blockquote), perintah garis miring `/`, undo/redo, simpan otomatis
- Markdown hanya format serialisasi; buffer edit berupa teks biasa dengan `Span` Android asli **[BELUM TERVERIFIKASI penuh]**
- Tabel disisipkan di posisi kursor **[TERKONFIRMASI sesi 6]**; Kotak Contoh lihat bagian 11
- Perataan teks kiri/tengah/kanan **[DIBUANG]** karena Markdown tidak punya sintaksnya
- Tombol AI di toolbar: Tulis Ulang, Perluas, Persingkat, Perbaiki, Ubah Nada, Lanjutkan

### AI
- Ringkasan, pembuatan Mind Map (AI maupun parser offline `MindMapParser`), Flashcard, pembuatan bab dari topik/teks, Diskusi (tanya jawab)
- **Diskusi dengan RAG lokal**: materi dipecah menjadi potongan (~900 karakter), di-embed dengan Gemini `gemini-embedding-001` (768 dimensi), diambil 5 potongan terdekat (cosine, brute-force), dan selalu fallback ke ringkasan bab bila RAG gagal **[BELUM TERVERIFIKASI: tidak pernah di-build atau dijalankan di sumber yang tersedia]**

### Lainnya
- **Draft**: catatan cepat tanpa Ruang Kerja, lewat side drawer di Beranda; FAB berisi "Buat Draft" / "Buat Ruang Kerja". Fungsi dasar **[TERKONFIRMASI]**, polesan akhir v83 **[BELUM TERVERIFIKASI]**
- **Laporan PDF**: isi lengkap tiap materi dengan penomoran bertingkat (1 / 1.1 / 1.1.1), tabel dan kotak kutipan dirender benar, disimpan ke `Documents/Ruang Kerja/` lewat MediaStore **[TERKONFIRMASI sesi 6]**
- **Mind Map**: `SubcomposeLayout` + kurva Bezier, warna per kategori informasi; rendering `SubcomposeLayout` **[TERKONFIRMASI sesi 2]**
- Ekspor data JSON; sinkronisasi Supabase (lihat bagian 7)

## 4. Teknologi

| Area | Pilihan |
|---|---|
| Bahasa / UI | Kotlin 2.3.21, Jetpack Compose (BOM 2026.03.00), Material3 |
| Build | AGP 8.13.2, Gradle 9.0, `compileSdk 36`, `minSdk 26`, Groovy DSL |
| Navigasi | Satu Activity + Navigation Compose |
| State | Satu `AppViewModel` + `StateFlow` (penyimpangan sadar dari pola multi-ViewModel) |
| Penyimpanan | `LocalStorage.kt`: satu file JSON per entitas (`kotlinx.serialization`), bukan Room |
| Jaringan AI | OkHttp manual, endpoint kompatibel OpenAI untuk sebagian besar provider |
| OCR | ML Kit on-device |
| Editor | Native `EditText` + `Spannable` untuk `Block.Text`; `richeditor-compose` 1.0.0-rc14 untuk `Block.Quote`; komposable kustom untuk tabel |
| Backend | Supabase (Auth, Edge Function `ai-proxy`, sinkronisasi) |

Toolchain: AndroidIDE/ACS (`com.tom.rv2ide`) + Termux di Oppo A60 (ARM64). Siklus build sekitar 16 menit.

## 5. Arsitektur

### 5.1 Lapisan aplikasi
MVVM berlapis dengan Repository (`AppRepository` membungkus `LocalStorage`), satu `AppViewModel`, dan pola Facade (`AiEngine`), Strategy (`AiBackend`), serta Fallback Chain. Entitas utama: Workspace, Chapter, Material, Task, Draft, Flashcard, MaterialChunk. Semuanya disimpan sebagai JSON; hapus bertingkat mengikuti Workspace → Chapter → Material.

### 5.2 Penyimpanan
JSON per entitas, dibaca paralel saat inisialisasi dengan flag `isReady`. Keputusan permanen: **Room/KSP tidak bisa dipakai** karena `sqlite-jdbc` tidak punya binary native untuk Linux aarch64 (gagal dua kali, penyebab sama).

### 5.3 Editor: lima generasi
```
Gen 1  BasicTextField + VisualTransformation (markdown disembunyikan lewat gaya)
Gen 2  Block sealed class (Text/Table), tabel inline permanen
Gen 3  richeditor-compose untuk teks (hibrida: tabel tetap komposable kustom), Block.Quote lahir
Gen 3.5 Pemecahan modul: editor/core, editor/controller, editor/commands (Fase 1–3)
Gen 4  Block.Text pindah ke EditText native + Spannable (performa drag/seleksi)
Gen 5  Markdown hanya serialisasi; gaya inline = Span asli (MarkdownStyleCodec)
```
Keputusan penting: fork `compose-rich-editor` **ditolak** (`RichTextState.kt` ±30% dari seluruh library dengan kursor, seleksi, heading, dan trigger dalam satu kelas). Editor adalah destinasi navigasi biasa, bukan `Dialog`, karena `Dialog` (`windowIsFloating=true`) menangani inset keyboard secara berbeda dan tiga tambalan gagal memperbaikinya.

Konsekuensi yang diketahui: ada **dua mesin edit paralel** (`Block.Text` native, `Block.Quote` `RichTextState`), sehingga tiap fitur toolbar diimplementasikan dua kali.

### 5.4 Rantai AI

**Sisi aplikasi (BYOK dan klien):** `AiEngine` dengan fallback otomatis Gemini → Groq → Cerebras, rotasi banyak kunci (dipisah koma di `local.properties`), plus provider "Custom" (endpoint kompatibel OpenAI apa pun). OpenRouter **hanya jalur manual/BYOK** supaya tidak menguras kuota berbayar secara diam-diam. Cloudflare Workers AI masuk rantai gratis (butuh `CLOUDFLARE_API_KEY` dan `CLOUDFLARE_ACCOUNT_ID`). Ada pemeriksaan offline cepat (`NetworkStatus.kt`) sebelum memanggil AI.

**Sisi server (`supabase/functions/ai-proxy/index.ts`) [CATATAN, tidak ada di laporan sesi mentah]:**
- Jalur kunci-developer dipindah dari APK ke Supabase Edge Function; kunci asli hanya di Supabase secrets
- 10 provider dalam `BASE_ORDER`: Gemini, Groq, OpenRouter, SambaNova, NVIDIA, Z.ai, Cohere, SiliconFlow, Cloudflare, Aion Labs (menggantikan Cerebras sejak 4 November)
- Routing per fitur (`FEATURE_PRIORITY`) untuk 8 fitur AI
- Login wajib (JWT Supabase Auth) untuk semua aksi sejak 27 Oktober; `user_id` selalu dari hasil verifikasi token
- Kuota tiga lapis: per perangkat (60/hari, fail-open), per provider (fail-open), per akun (60/hari, **fail-closed**, RPC atomik)
- Batas waktu total 25 detik per permintaan, 12 detik per percobaan provider
- Jalur BYOK tidak melewati proxy dan tidak butuh login

### 5.5 Sinkronisasi
`data/sync/` (Last-Write-Wins, watermark + tombstone soft delete). **[BELUM TERVERIFIKASI]**: belum pernah diuji terhadap backend Supabase nyata di sumber yang tersedia.

### 5.6 Peta berkas yang disebut di laporan (tidak lengkap)
Daftar ini dikumpulkan dari laporan sesi, **bukan** dari pohon direktori sebenarnya.

- `app/src/main/kotlin/` (akar sumber; bukan `java/`)
- `viewmodel/AppViewModel.kt`, `MainActivity.kt`
- `data/db/LocalStorage.kt`, `data/sync/`
- `network/AiProxyClient.kt` (edge function ai-proxy), `GeminiDirectBackend.kt` (Gemini langsung/BYOK), `AiHttpClient.kt`, `JinaExtractor.kt`, `NetworkStatus.kt`
- `rag/ChunkRetrieval.kt`, `report/ReportPdfBuilder.kt`, `AiPrompts.kt`
- `editor/core/Block.kt`; `editor/controller/` (`BlockManager`, `CommandDispatcher`, `HistoryManager`); `editor/commands/EditorCommand.kt`
- `ui/components/` (`NotebookEditor`, `MarkdownRenderer`, `CommonComponents`, `NativeTextField` dkk.), `ui/screens/` (`WorkspaceListScreen`, `ChapterDetailScreen`, tab per fitur, `SearchScreen`, Settings)
- `supabase/functions/ai-proxy/index.ts`

## 6. Cara membangun

> Disusun dari catatan, bukan dari berkas build asli. Cocokkan dengan `build.gradle` dan `local.properties` yang sebenarnya.

1. Buka proyek di AndroidIDE/ACS (atau lingkungan Gradle lain).
2. Buat `local.properties` (di-gitignore; **jangan** pakai `gradle.properties` untuk rahasia). Kunci provider ditulis dipisah koma untuk rotasi. Nama variabel yang tercatat pasti hanya `CLOUDFLARE_API_KEY` dan `CLOUDFLARE_ACCOUNT_ID`; sisanya tidak tercatat di sumber. Sejak migrasi ke `ai-proxy`, sebagian kunci seharusnya tidak lagi perlu ada di APK.
3. Bangun dengan `bash gradlew assembleDebug` (**bukan** `./gradlew`: ada masalah izin eksekusi di penyimpanan bersama).
4. Untuk jalur server: deploy Edge Function `ai-proxy`, isi secret provider di Supabase, dan siapkan RPC `increment_ai_usage_account` / `decrement_ai_usage_account`.

## 7. Riwayat pengembangan, dari awal sampai akhir

Urutan di bawah memakai **tanggal kerja sebenarnya**, bukan nama berkas laporan. Tiga laporan ditulis berminggu-minggu setelah pekerjaannya (satu hampir dua bulan), jadi nama berkas menyesatkan. Urutan dipastikan lewat nomor versi `vNN` dan cap waktu screenshot.

**Sebelum sesi paling awal: tidak diketahui.** Laporan sesi 1 sendiri menyebut aplikasi yang jauh lebih matang (Supabase Auth, Google Sign-In, sinkronisasi) yang tidak cocok dengan apa pun yang terlihat dibangun di transkripnya. Penjelasan paling masuk akal: ada sesi sebelumnya yang tidak tersedia.

| Sesi | Kerja (perkiraan) | Versi | Peristiwa utama |
|---|---|---|---|
| 1 | ~15–30 Jun | zip informal | Tiga garis keturunan proyek dicoba, dua ditinggalkan. Impor ZIP ke ACS ternyata tidak jalan. Room → JSON (ARM64). minSdk 26. Rantai fallback Gemini. Filosofi "AI sebagai infrastruktur". Redesain Stone. Enam bug ditemukan lewat code review |
| 2 | 1–9 Jul | v3–v12 informal | Mind Map ditulis ulang ke `SubcomposeLayout` (terkonfirmasi). `NotebookEditor` pertama (Gen 1). Tabel modal ditolak. Rencana model dokumen tersegmentasi (tidak sempat dikerjakan karena reset sandbox) |
| 3 | ~11–14 Jul | v1–v18 (penomoran direset) | Sistem pengingat/kalender. Editor Gen 2. Perbaikan padding header ganda. **Insiden kehilangan data** akibat saran uninstall |
| 4 | ~18–26 Jul | v22–v43 | Keyboard menutupi teks editor selesai dengan memindahkan editor dari `Dialog` ke destinasi navigasi. 14 aksi menu diimplementasikan. Pager tab. Aksen Terracotta. Build v41 bersih terkonfirmasi |
| 5 | ~28 Jul–2 Agu | v43–v65 | Adopsi `richeditor-compose` (Gen 3), Kotak Contoh lahir, undo/redo kustom, `HeadingStyle` gagal karena dokumentasi mengacu rilis lebih baru dari versi terpasang, laporan PDF awal, naik versi toolchain |
| 6 | ~7–11 Agu | v65–v83 | `HeadingStyle` diverifikasi benar lewat source di tag terpasang. Fork ditolak. Modul editor dipecah (Fase 1–3). Perbaikan posisi sisip tabel. Laporan PDF ditulis ulang. Fitur Draft dan drawer |
| 7 | ~12–22 Agu | v83–v98 | Dua penulisan ulang besar editor (Gen 4 dan 5) berdasarkan bukti video. RAG lokal. Riset OpenRouter/Cloudflare terputus oleh permintaan laporan |

**Setelah sesi 7 [CATATAN, di luar laporan sesi mentah]:** penyelesaian OpenRouter dan Cloudflare Workers AI; `NetworkStatus.kt`; fase 1 roadmap v2.0.1; migrasi jalur kunci-developer ke `ai-proxy` dengan login wajib (27 Okt); Cerebras diganti Aion Labs (4 Nov); per 8 Nov `ai-proxy` masih sering error di pemakaian nyata dan penyebabnya belum dikonfirmasi. Poe dievaluasi sebagai provider tambahan dan ditolak (batas per model, perlu langganan, tidak cocok dengan arsitektur AI engine).

## 8. Keputusan arsitektur utama

| Keputusan | Alasan singkat |
|---|---|
| JSON lokal, bukan Room | Room/KSP tidak bisa dibangun di ARM64 on-device |
| `CalendarContract`, bukan OAuth2 Google Calendar | Tanpa PC; OAuth2 terlalu banyak gesekan |
| `AlarmManager` + receiver, bukan WorkManager/FCM | Sejalan dengan prinsip mandiri tanpa dependensi eksternal |
| Dua sistem pengingat terpisah | Keandalan Calendar Provider bergantung pada aplikasi kalender pihak lain |
| Editor sebagai destinasi navigasi | `Dialog` menangani inset keyboard secara berbeda |
| Arsitektur editor hibrida | Teks dirender kontinu; tabel tetap komposable kustom |
| Tidak mem-fork `compose-rich-editor` | Terlalu terkopel; kehilangan pembaruan upstream |
| Naik bertahap: perbaikan kecil dulu, tulis ulang besar hanya dengan bukti | Preferensi pengembang; bukti video mengubah "terasa lambat" menjadi akar masalah |
| Markdown hanya format serialisasi | Pengembang tidak ingin terasa "menulis kode markdown" |
| RAG lokal-primer; pgvector Supabase opsional | Materi pribadi berskala kecil; tidak perlu vector DB |
| OpenRouter hanya manual di sisi klien | Hindari menguras kuota berbayar diam-diam |

Catatan keputusan yang lebih lengkap ada di [`docs/KEPUTUSAN.md`](docs/KEPUTUSAN.md).

## 9. Aturan dan batasan teknis

- Tidak ada statement sebelum blok `plugins { }` (Gradle 9.x).
- `themes.xml`: parent `android:Theme.Material.Light.NoActionBar`.
- Hindari `tabIndicatorOffset`; gambar indikator manual dengan `Box` + `TabPosition`.
- `Modifier.padding()` tidak boleh mencampur `horizontal`/`vertical` dengan `start`/`top`/`end`/`bottom` dalam satu panggilan.
- Memanggil `.border()` standar di file yang tidak mengimpornya memicu bayangan fungsi `private` di `CommonComponents.kt`; impor `androidx.compose.foundation.border` secara eksplisit.
- `Canvas`/`DrawScope` tidak bisa membaca getter `@Composable`; angkat nilai tema ke `val` biasa sebelum blok `Canvas`.
- Hindari `derivedStateOf` melintasi batas state library pihak ketiga; gunakan polling.
- Verifikasi API library dengan mengunduh source di **tag versi yang terpasang** lalu `grep`, bukan dari dokumentasi atau pencarian web (keduanya menampilkan rilis terbaru).
- Audit statis tanpa kompiler terbukti melewatkan error nyata; log build Gradle adalah satu-satunya verifikasi yang dipercaya.
- Layar baru di NavHost harus memakai pola `Scaffold` + `topBar`; komposable dalam `Dialog` butuh `navigationBarsPadding()` sendiri. Tidak ada lint yang menegakkan ini.
- **Jangan pernah menyarankan uninstall untuk pemecahan masalah.** Android menghapus `context.filesDir` permanen, dan seluruh data pengguna ikut hilang. Arahkan ke Ekspor Data dan minta persetujuan eksplisit.
- Rahasia hanya di `local.properties`; jangan masuk kode, log, atau arsip yang dibagikan.

## 10. Konvensi kerja

- Kode dikirim sebagai **ZIP kumulatif** `ruangkerja_vNN.zip`: setiap versi menggantikan yang lama sepenuhnya, tanpa merge manual. Penomoran sempat direset satu kali (v12 awal Juli → v1 pertengahan Juli).
- Setelah membuat zip baru, berkas harus benar-benar dilampirkan; ini pernah terlewat di v83.
- Akhir sesi menghasilkan laporan teknik terstruktur dengan label FACT / INFERENCE / UNKNOWN.
- Tanggal pada nama laporan tidak dapat dipercaya sebagai urutan kerja.

## 11. Masalah terbuka dan utang teknis

**Prioritas tertinggi**
1. **Posisi sisip Kotak Contoh.** Dua catatan proyek saling bertentangan: satu menyebut sudah beres di v78, yang lebih baru menyebut masih terbuka dengan dua percobaan gagal. Dugaan (belum terbukti): perbaikan v78 bergantung pada `removeTextRange()` milik `RichTextState`, yang tidak lagi berlaku untuk `Block.Text` sejak migrasi ke `EditText` native. Perlu diuji langsung.
2. **`ai-proxy` sering error** di pemakaian nyata (per 8 Nov), akar masalah belum ditemukan.
3. **RAG tanpa verifikasi.** Tidak pernah di-build atau dijalankan di sumber yang tersedia. Risiko: encoding `List<Float>` besar dan panggilan `embed()` yang saling tumpang tindih tanpa debounce (dugaan, belum terbukti).

**Terbuka lama**
- Race condition cold-start `LocalStorage` (tulis sebelum pemuatan selesai bisa menimpa dengan data kosong); diketahui sejak sesi 3, belum disentuh.
- Race condition penyimpanan Mind Map saat edit cepat; status sama.
- `LocalStorage` menulis ulang seluruh file setiap mutasi (sengaja ditunda sejak sesi 2).
- Sinkronisasi Supabase belum diuji ke backend nyata; sudah begitu sejak sebelum sesi 1.
- Fallback `GeminiDirectBackend` tidak pernah kembali ke model/kunci yang lebih baik setelah batas laju pulih.
- "Bar hitam" di bawah Beranda menutupi kartu terbawah; pertanyaan diagnostik (apakah ikut bergerak saat di-scroll?) belum dijawab.
- Pola "rekonstruksi dari parameter" pada fungsi update (`updateMaterial` pernah mereset `pinned`) belum dirombak secara struktural.
- Aturan lama era `RichTextState` yang tidak ditinjau ulang setelah ganti mesin (sudah memicu dua bug; belum ada audit sistematis).
- Kode mati: tambahan Cascade Phase 1 (`BlockId`, `BlockType`, lima perintah) tanpa pemicu UI; jalur PDF lama (cache + `FileProvider`); `cappedStatusBarTopPadding()`.
- Duplikasi parser markdown di editor, renderer, dan pembuat PDF (sudah memicu satu drift).
- Slash command `/` hilang untuk `Block.Text` sejak migrasi native (pemotongan lingkup sengaja).

## 12. Rencana ke depan

**Roadmap v2.0.1** (fase 1 infrastruktur sebagian jalan; fase 2–9 belum):
impor materi dari URL (Firecrawl, Microlink, GNews/Currents, Crossref), impor OCR/PDF terstruktur lewat Gemini, ringkasan dua kecepatan, pembuatan Mind Map/Flashcard otomatis, Diskusi dengan RAG, penjadwalan spaced repetition (SM-2), pencarian semantik, ekspor "cheat sheet" PDF, dan infrastruktur multi-provider dengan auto-fallback.

**Jalur AI ketiga (rencana terdokumentasi; status implementasi tidak jelas dari catatan):** Sign in with ChatGPT (`RKR_SIWC_OpenSource_Implementation_Plan.md`), dengan Hugging Face OAuth + Inference Providers sebagai alternatif (`AI_PROVIDER_ALTERNATIVES_PLAN.md`), dan Puter sebagai kandidat tambahan.

**Ditunda dengan sadar:** ekosistem Draft (saran proaktif setelah draft menganggur sekitar seminggu); `@mention`/`#hashtag`; warna cabang Mind Map kustom per status; DOCX Study Report Generator; Fase 5 editor (renderer per tipe blok, blok Gambar/Checklist/Persamaan); penyuntingan tabel WYSIWYG inline sejati lewat model dokumen tersegmentasi (catatan: tabel inline sudah ada sejak Gen 2, jadi sisa pekerjaan ini perlu dikonfirmasi ulang); pembuatan checklist di editor (hilang sejak adopsi `richeditor-compose` di sesi 5, padahal penampil dan AI masih bisa menampilkan/menghasilkan checklist).

## 13. Dokumentasi terkait

- [`CHANGELOG.md`](CHANGELOG.md): riwayat perubahan per versi (Keep a Changelog 1.1.0).
- [`docs/ARSITEKTUR.md`](docs/ARSITEKTUR.md): keadaan arsitektur saat ini (lapisan, paket, controller, penyimpanan, sinkronisasi, jalur AI, status SOLID).
- [`docs/KEPUTUSAN.md`](docs/KEPUTUSAN.md): catatan keputusan arsitektur beserta alasannya.
- [`docs/PANDUAN_PASANG_DAN_TES.md`](docs/PANDUAN_PASANG_DAN_TES.md): cara memasang dan menguji tiap versi.
- [`docs/PLAY_DATA_SAFETY.md`](docs/PLAY_DATA_SAFETY.md): bahan jawaban formulir Data Safety Play Console.
- [`docs/audit/`](docs/audit/): laporan audit dan perbaikan (November 2026); lihat indeksnya di [`docs/audit/README.md`](docs/audit/README.md).
- [`docs/riwayat/`](docs/riwayat/): arsip narasi lama changelog (versi 2.2.16 sampai 2.2.64), apa adanya.
- [`ARSITEKTUR_EDITOR.md`](app/src/main/kotlin/com/ruangkerja/companion/editor/ARSITEKTUR_EDITOR.md) dan [`MINDMAP.md`](app/src/main/kotlin/com/ruangkerja/companion/util/MINDMAP.md): dokumen dua subsistem besar.

## 14. Keterbatasan README ini

- Bagian 13 diperbarui pada 1 Desember 2026. Bagian lain belum diperiksa ulang terhadap kode terkini; untuk keadaan arsitektur yang terkini, rujuk `docs/ARSITEKTUR.md`. Pada penyusunan awal tanpa akses ke source code, setiap "status saat ini" hanyalah status terakhir yang tercatat, bukan hasil pengecekan ke aplikasi hari ini.
- Sebelum sesi 1, antara v19–v21, dan setelah sesi 7 tidak ada laporan mentah; bagian itu hanya bersumber dari catatan.
- Beberapa catatan saling berbeda (posisi OpenRouter di klien vs proxy, Cerebras vs Aion Labs, status Kotak Contoh). Ketiganya kemungkinan perbedaan lapisan atau waktu, tetapi belum dikonfirmasi.
- Koreksi atas rekonstruksi sebelumnya (dokumen rekonstruksi itu tidak disertakan di repositori): sebuah dokumen menulis sesi 2 sebagai "belum ada penomoran versi". Yang benar, sesi 2 memakai penomoran informal v3–v12, lalu direset ke v1 di sesi 3.
