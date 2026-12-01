# v2.2.84 dan v2.2.85 — pembersihan dead code, Regex, throttle tulis streaming (30 Nov 2026)

Tindak lanjut `audit-dead-code-efisiensi-30nov2026.md` (usulan nomor 1 dan 2, disetujui William: "ikut saran mu"). Belum dikompilasi/dijalankan (sandbox tanpa compiler); verifikasi yang dilakukan: kurung seimbang di semua file berubah, grep tidak ada referensi tersisa ke yang dihapus.

## v2.2.84 (versionCode 71)
- Dihapus: `DateUtils.isValidDeadline/formatDeadline`; 8 warna Color.kt; `AppIsDark`; 17 import tak terpakai (dari 19 temuan: 2 import `getValue/setValue` di NativeTextState sengaja DIPERTAHANKAN karena dipakai delegasi `by mutableStateOf`, hasil pemindaian berbasis token salah mendeteksinya); dependensi `datastore-preferences`; entri `appcompat/material/constraintlayout` di libs.versions.toml; resource sisa templat (layout/activity_main.xml, xml/interaction_service.xml, xml/recognition_service.xml) — dihapus di folder kerja, William perlu menghapus manual di proyeknya.
- Efisiensi, perilaku identik: Regex jadi konstanta di NativeFormatting, MarkdownLines (+ `TABLE_SEPARATOR_CELL` bersama, dipakai TableEditor dan MarkdownRenderer; `WHITESPACE_RUN` bersama untuk MindMapCategories/Ops/Parser), MarkdownStructureCleaner, ChunkRetrieval, ReportPdfBuilder (6 regex), DraftMatcher (regex kata utuh di-cache per kata kunci).
- Tidak diubah (disengaja): regex sekali-pakai di ExportController, JinaExtractor, TabMateri, NotebookEditor/DraftEditor (sudah di dalam `remember`/jarang), `headingRegex` di MarkdownStyleCodec (sekali per dokumen).

## v2.2.85 (versionCode 72, kumulatif dengan v2.2.84)
- `LocalStorage.updateChatMessage(m, persist = true)` dan `AppRepository.updateChatMessage(m, persist = true)`: persist=false hanya memperbarui memori.
- `DiskusiController.sendChat`: tiap potongan token memperbarui memori; disk ditulis paling cepat tiap `STREAM_PERSIST_INTERVAL_MS` = 700 ms (jam monotonik `System.nanoTime`) dan pasti pada Done/ServerError; setelah aliran habis tanpa event akhir ada flush; jalur CANCELLED dan FAILED tetap menulis (default persist=true).
- Tes baru di LocalStorageTest: persist=false tidak mengubah file; persist=true menulis; muat ulang = satu pesan (id tidak dobel).
- Risiko: proses mati di tengah jawaban kehilangan maks ±0,7 detik teks terakhir; sebelumnya nol. StateFlow tetap memancarkan tiap potongan (saring+urut semua pesan per emisi masih ada; tidak diubah).

## Belum dikerjakan (dari audit)
Penyimpanan embedding `chunks.json` (keputusan desain + migrasi), R8/minify, 4 OkHttpClient dan 11 Json (bersama DIP lapis data), ikon launcher `AiUsageDebugActivity`, kepatuhan rilis (layar lisensi OSS, Data Safety ML Kit, credentials alpha), `MaterialChunk.chunkIndex` (ditulis tak pernah dibaca).
