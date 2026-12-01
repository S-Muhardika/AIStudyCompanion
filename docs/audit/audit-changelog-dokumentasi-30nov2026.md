# Audit CHANGELOG.md dan dokumentasi (30 Nov 2026)

Permintaan William: cek apakah `CHANGELOG.md` sesuai standar penulisan changelog dan dokumentasi; apakah dokumentasi file tersendiri dan terhubung ke changelog. Hanya audit; tidak ada berkas yang diubah. Standar acuan: Keep a Changelog 1.1.0 dan Semantic Versioning 2.0.0.

## Ukuran
1701 baris, ±195 KB, 77 bagian (75 berversi, 1 server `.sql`, 1 tanpa versi).

## Sudah sesuai
- File terpisah di akar proyek; terbaru di atas; satu bagian per versi dengan tanggal; awalan jenis perubahan (BARU/UBAH/FIX/HAPUS ≈ Added/Changed/Fixed/Removed); versi MAJOR.MINOR.PATCH.
- Instruksi pasang dan tes dipisah ke `docs/PANDUAN_PASANG_DAN_TES.md`.
- Entri v2.2.83 ke atas sudah ringkas (1–3 butir).

## Belum sesuai
1. Tidak ada bagian `[Unreleased]`.
2. Tanggal bukan ISO 8601; judul campur tanggal, nama paket, label status (`## [2.2.89] - 2026-11-30` adalah bentuk standar).
3. Tidak dikelompokkan Added/Changed/Deprecated/Removed/Fixed/Security; 26 dari 77 bagian tanpa butir sama sekali (prosa bebas).
4. Nomor versi ganda: v2.2.83 ×2, v2.2.58 ×2 (satu `-FIX`), v2.2.22 ×2; akhiran "(2)", "(lengkap)", "(koreksi)", "(lanjutan)"; nomor 55 dan 56 tidak ada.
5. Isi bercampur laporan sesi/log debug: median 2,2 ribu karakter per bagian; 23 bagian >3000 karakter (±111 KB); terbesar 11 KB (v2.2.33). Header file sendiri menyebut "ringkasan satu-dua baris".
6. Label status proses di judul ("build sukses, dites William", "BELUM DIKONFIRMASI BUILD") bukan bagian standar; keputusan William memakainya selama pengembangan. Untuk rilis publik, status build/tes lebih tepat di PANDUAN/CI.
7. Tidak ada tautan versi/compare di bawah; belum ada tag git per versi.
8. Header tidak menyatakan mengikuti Keep a Changelog/SemVer; patch naik tiap langkah internal (2.2.89).
9. Bahasa: 43 bagian memakai ragam santai (gak/kayak/udah); 45 bagian menyebut nama "William".
10. Satu entri berkas server (`migration_ai_usage_daily.sql`) di changelog APK.

## Dokumentasi vs changelog
Terpisah. CHANGELOG = apa yang berubah di versi mana. Dokumentasi = keadaan sistem saat ini dan cara memakainya (README, ARSITEKTUR, keputusan desain/ADR, panduan build-tes, kontribusi, keamanan). Terhubung lewat rujukan silang.
Kondisi repo: README.md, LICENSE, CHANGELOG.md, docs/PANDUAN_PASANG_DAN_TES.md, dan dua md di source (`editor/ARSITEKTUR_EDITOR.md`, `util/MINDMAP.md`).
Tautan buntu: CHANGELOG merujuk 17 laporan `claude/*.md` yang hanya ada di Claude Project, bukan repo; README §13 menunjuk `docs/consolidated/`, `docs/sessions/`, `BUGS.md`, `ARCHITECTURE.md`, `DOKUMENTASI_PROYEK.md` yang tidak ada di repo; README disusun 24 Nov tanpa akses source (bisa usang).

## Usulan (belum dikerjakan, menunggu persetujuan)
A. Header + format Keep a Changelog + bagian `[Unreleased]`; entri v2.2.83+ dikonversi.
B. Narasi lama dipindah utuh ke `docs/riwayat/` (tidak dibuang); di CHANGELOG tiap versi lama diringkas 1–4 butir dengan tautan ke arsip.
C. `docs/` terstruktur: ARSITEKTUR.md (dari audit SOLID/peta controller), KEPUTUSAN.md (ADR dari laporan), laporan audit penting disalin dari project ke repo; README §13 diperbaiki.
