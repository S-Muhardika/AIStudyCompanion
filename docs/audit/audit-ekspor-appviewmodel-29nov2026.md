# Audit domain Ekspor/Backup di AppViewModel (29 Nov 2026)

Domain ketujuh yang dipecah dari `AppViewModel` (urutan nomor 2 dari usulan di `audit-mindmap-flashcard-appviewmodel-29nov2026.md`). Dikirim sebagai companion-v2.2.76-20261129.

## Isi domain
Lima fungsi `suspend` dan tiga data class bundel (`ExportBundle`, `WorkspaceExportBundle`, `ChapterExportBundle`), tadinya tersebar di empat bagian `AppViewModel.kt` (bagian "Ekspor Data", "Workspaces", "Laporan Belajar (PDF)", "Chapters"):
- `buildExportFile` dan `restoreFromFile`: ekspor semua data ke .zip (satu entry `data.json`) dan restore dari .zip itu.
- `buildWorkspaceExportFile`: satu Ruang Kerja ke .json.
- `buildWorkspaceReportPdf`: laporan belajar satu Ruang Kerja ke PDF (lewat `ReportPdfBuilder`, simpan ke Documents lewat MediaStore).
- `buildChapterExportFile`: satu Bab ke .json.

## Temuan
1. Terisolasi penuh: semuanya hanya memakai `repo`, `Application` (untuk `cacheDir`, `contentResolver`, dan PDF), dan `AppJson`; tanpa state. Pemakai di luar hanya `SettingsScreen`, `WorkspaceDetailScreen`, `WorkspaceListScreen`. Nama publik dipertahankan sebagai delegasi.
2. Kode ganda kecil (blok pembuat folder `exports`, nama file aman, tulis JSON) di tiga fungsi; sengaja TIDAK digabung di langkah ini (pemecahan murni mekanis).
3. **Cakupan data ekspor tidak konsisten (TIDAK diubah, perlu keputusan).** Ekspor semua data hanya memuat Ruang Kerja, Bab, Materi, dan Tugas. Tidak ikut: Flashcard, Draft, Jadwal rutin (ScheduleEntry), dan riwayat Diskusi. Ekspor satu Ruang Kerja/Bab memuat Flashcard tetapi tidak Draft/Jadwal/Diskusi. (Peta Mind Map ikut karena tersimpan di dalam data Bab.)
4. **Restore hanya untuk format ekspor semua data.** Tidak ada jalur impor untuk file ekspor satu Ruang Kerja atau satu Bab (itu praktis hanya untuk dibaca atau dibagikan). Restore dari zip juga tidak memulihkan Flashcard karena memang tidak ada di dalamnya.
5. Restore memakai `insertXxx` yang upsert berdasarkan id (sudah dijelaskan di komentar fungsi dan konfirmasi di UI): data lokal dengan id sama tertimpa.
6. Catatan kontrak: fungsi tetap `suspend` dan berpindah ke `Dispatchers.IO` sendiri; format file tidak berubah, jadi zip hasil ekspor versi lama tetap bisa di-restore.

## Hasil
- `viewmodel/ExportController.kt` (±161 baris, `internal`, tanpa state, tanpa `init`). `AppViewModel`: 1134 → 1020.
- Verifikasi: pemeriksaan frontend compiler Kotlin atas seluruh source (tanpa Android SDK): tidak ada error sintaks, deklarasi ganda, atau simbol proyek yang tidak ditemukan; sisa error hanya noise library. Belum dikompilasi dengan Android SDK dan belum dites di perangkat.

## Keputusan terbuka untuk William
Apakah ekspor semua data sebaiknya diperluas (Flashcard, Draft, Jadwal, riwayat Diskusi) dan restore ikut memulihkannya? Ini perubahan perilaku dan format file, jadi dikerjakan terpisah dari pemecahan ini, bila diminta.

## Sisa urutan
Lanjutkan+Favorit (±50) → Diskusi (±214, terakhir). Kandidat lain: Chapter detail dan Chapters (±230), Akun dan Sinkronisasi (±90).
