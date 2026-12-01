# Audit dead code dan efisiensi seluruh kode RKR (30 Nov 2026, setelah v2.2.83)

Cakupan: 112 file Kotlin (21.066 baris main), manifest, resource, build.gradle, libs.versions.toml. Nol kode diubah kecuali LICENSE/README/CHANGELOG (lihat bagian akhir).

Batasan metode: tidak ada compiler/profiler di sandbox. Dead code dicari dengan skrip pencari referensi berbasis nama (dua metode berbeda, hasilnya sama untuk fungsi) lalu dicek manual. Temuan efisiensi berasal dari membaca kode, BUKAN pengukuran. Skrip graf "dead transitif" saya coba dan buang karena memberi banyak positif palsu; tidak ada klaim yang bersandar padanya. Saran: jalankan `./gradlew lint` sebagai pembanding (melaporkan resource dan kode tak terpakai).

## A. Dead code (aman dihapus, sudah diverifikasi nol pemanggil)

| Lokasi | Isi | Bukti |
|---|---|---|
| util/DateUtils.kt | `isValidDeadline`, `formatDeadline` | nol pemanggil di main dan test |
| ui/theme/Color.kt | `DarkBgMuted`, `LightBgAccent`, `DangerSoft`, `DangerSoftDk`, `SuccessSoft`, `SuccessDark`, `WarnSoft`, `WarnDark` | masing-masing hanya muncul 1x (deklarasinya) |
| ui/theme/Theme.kt:100 | `AppIsDark` | nol pemakai |
| 6 file | 19 import tidak terpakai: NativeTextState (2), FavoritScreen (4: Chapter, Material, Task, Workspace), TabMateri (8), GeminiDirectBackend (Context), AppViewModel (3: DRAFT_DORMANT_MS, generateChapterName, findMatchingWorkspace; sisa pemecahan controller), ChapterController (StateFlow) | pencarian token per file |
| res/layout/activity_main.xml | sisa templat lama (EditText "Bilang sesuatu ke William...") | tidak ada `R.layout`/`setContentView`; UI memakai Compose |
| res/xml/interaction_service.xml, recognition_service.xml | sisa templat asisten suara | tidak dirujuk manifest maupun kode |
| app/build.gradle | `androidx.datastore:datastore-preferences:1.1.2` | nol `import datastore` di seluruh kode |
| gradle/libs.versions.toml | entri `appcompat`, `material`, `constraintlayout` (versi + library) | build.gradle hanya memakai `libs.androidx.core.ktx`; tema memakai `android:Theme.Material.Light` |

Catatan:
- `backedUpAt` (AppRepository) dan `exportedAt` (ExportController, 3x) tampak tak terbaca tetapi adalah metadata yang ditulis ke berkas cadangan/ekspor: BUKAN dead code.
- `MaterialChunk.chunkIndex`: ditulis, tidak pernah dibaca. Ia field tersimpan di chunks.json; hapus hanya kalau mau migrasi, tidak mendesak.
- Stub kosong (GeminiService.kt, TaskScreen.kt, ChapterNamer.kt, CalendarService.kt) sudah tidak ada: bersih.
- Duplikasi logika: deteksi baris pemisah tabel ada di tiga tempat (util/MarkdownLines.isTableSeparator, ui/components/TableEditor.kt:39, MarkdownRenderer memakai konstanta `TABLE_SEPARATOR_CELL`). Cukup satu. Blok duplikat lain (AddTaskSheet/JadwalScreen/WorkspaceListScreen, SettingsScreen) kecil, 4 jendela 9 baris.
- Bukan dead tetapi perlu keputusan: `AiUsageDebugActivity` terdaftar sebagai LAUNCHER yang exported (sengaja sejak 5 Nov). Pada rilis open source/Play, pengguna akan melihat ikon kedua "Cek Limit AI". Pertimbangkan memindahkannya ke build debug.
- Penghapusan berkas (layout/xml) tidak bisa lewat zip penimpa; harus manual oleh William, seperti GeminiService.kt dulu.

## B. Efisiensi (urut dampak)

1. **TINGGI: streaming menulis seluruh `chat_messages.json` pada SETIAP potongan token.** DiskusiController.sendChat memanggil `repo.updateChatMessage(current)` untuk tiap event Delta; fungsi itu menyerialisasi dan menulis ulang SELURUH daftar pesan semua thread, lalu StateFlow memicu saring+urut ulang semua pesan (`chatMessagesFlow`). Jawaban panjang = ratusan tulis disk, makin berat seiring histori Diskusi bertambah. Sejak v2.2.83 tulisan ini juga antre di kunci tulis, jadi pengeditan lain ikut menunggu. Usul: perbarui state di memori tiap Delta, tulis ke disk paling cepat tiap ~700 ms dan pasti saat status berubah (COMPLETED/FAILED/CANCELLED). Maksud checkpoint (bertahan kalau proses mati) tetap terjaga. Risiko rendah-sedang, perlu tes streaming.
2. **TINGGI (skala): `chunks.json` menyimpan 768 angka desimal per chunk sebagai teks JSON dan ditulis ulang utuh tiap materi disimpan/dihapus.** Perkiraan (belum diukur): beberapa KB per chunk; 1.000 chunk = beberapa MB ditulis ulang tiap simpan dan di-parse saat startup (heavyJob). Usul: file per materi, atau simpan embedding sebagai biner/Base64 FloatArray (kira-kira setengah ukuran dan parse lebih cepat). Butuh migrasi data: keputusan desain, bukan perbaikan kecil.
3. **SEDANG: R8/minify mati** (`minifyEnabled false`) sementara memakai `material-icons-extended` dan ML Kit. APK lebih besar dari perlu. Menyalakannya butuh aturan keep untuk kotlinx.serialization/Supabase dan tes penuh. Langkah terpisah.
4. **RENDAH: `Regex(...)` dibuat ulang di tiap panggilan** pada jalur yang sering: editor (NativeFormatting 3 tempat, jalan saat mengetik), `isTableSeparator` per baris, TableEditor per sel, ReportPdfBuilder 5 regex per teks, DraftMatcher per kata kunci per Ruang Kerja, MindMapParser/Categories. Angkat jadi konstanta. Murah dan aman, dampak kecil tapi nyata di editor.
5. **RENDAH: 4 `OkHttpClient` terpisah** (AiHttpClient, GoogleCalendarService, OpenAiCompatibleService, JinaExtractor) dan 11 instance `Json`, padahal `AppJson` sudah ada. Satukan bersama langkah DIP lapis data (kolam koneksi dan thread bersama).
6. Compose: semua `items(...)` sudah memakai `key`; tidak ditemukan masalah mencolok. Pemakaian `.filter/.sortedBy` di UI tanpa `remember` ada ±24 tempat (heuristik, belum diperiksa satu-satu).
7. RAG: `topKSimilar` mengurutkan semua chunk satu bab dengan `List<Float>` (boxing). Pada skala materi pribadi tidak perlu diubah.

## C. Yang dikerjakan di sesi ini
- LICENSE (MIT, hak cipta 2026 S-Muhardika, sesuai keputusan William: proyek open source, satu orang pemilik) + README baris Lisensi + CHANGELOG. Zip: companion-v2.2.83-20261130.zip (3 file, tanpa perubahan kode, versionCode tetap 70).

## D. Usulan urutan perbaikan
1. Pembersihan dead code + hoist Regex (aman, satu zip). Penghapusan berkas resource manual.
2. Throttle tulis streaming (B1).
3. Kepatuhan rilis: layar lisensi OSS, Data Safety ML Kit, `androidx.credentials` alpha, ikon debug.
4. Desain ulang penyimpanan chunk (B2), R8 (B3).
5. Lanjut daftar SOLID (DIP lapis data, ISP UI).
