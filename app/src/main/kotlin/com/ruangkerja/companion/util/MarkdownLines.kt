package com.ruangkerja.companion.util

// ── Predikat baris markdown yang dipakai BERSAMA oleh parser editor (BlockManager.parseBlocks) dan pembuat
// laporan PDF (ReportPdfBuilder). [DIGABUNG, audit duplikasi 2 Okt] Dulu masing-masing menyalin sendiri
// (isTableRow/isTableRowMd, dst.) supaya report/ tidak bergantung ke editor/ — util/ adalah tempat netral untuk
// keduanya. Salinan PDF juga sempat sedikit beda aturan kutipan (trim vs trimStart, hanya terasa pada baris
// ">" yang diikuti tab), jadi catatan bisa dianggap kutipan di satu tempat tapi bukan di tempat lain; sekarang
// PDF mengikuti aturan editor. Draft memakai aturan tabel yang sengaja lebih longgar (lihat
// editor/ARSITEKTUR_EDITOR.md), makanya isDraftTableLine TIDAK ikut digabung. ──
internal fun isTableRow(line: String): Boolean = line.trim().let { it.startsWith("|") && it.length > 1 }

// [BARU, 30 Nov — audit dead code/efisiensi] SATU-SATUNYA tempat pola sel pemisah tabel ("---", ":--", "--:", ":-:");
// dulu ditulis di tiga tempat (di sini, TableEditor, MarkdownRenderer) dan dua di antaranya dibuat ulang tiap panggilan.
internal val TABLE_SEPARATOR_CELL = Regex("^:?-{2,}:?$")

// [BARU, 30 Nov — audit efisiensi] Satu "rentetan spasi/tab/baris baru" bersama untuk util/ (MindMapCategories,
// MindMapOps, MindMapParser); dulu `Regex("\\s+")` dibuat ulang di tiap panggilan.
internal val WHITESPACE_RUN = Regex("\\s+")

internal fun isTableSeparator(line: String): Boolean {
    val t = line.trim()
    if (!t.startsWith("|")) return false
    val cells = t.trim('|').split("|").map { it.trim() }
    return cells.isNotEmpty() && cells.all { it.isBlank() || TABLE_SEPARATOR_CELL.matches(it) }
}

internal fun isQuoteLine(line: String): Boolean = line.trimStart().let { it == ">" || it.startsWith("> ") }

// [BARU, 21 Nov — Kelompok A audit SOLID, perbaikan DRY ReportPdfBuilder] Buang prefix "> " dari
// baris kutipan, versi FULL-TRIM (buang SEMUA whitespace sebelum ">" dan SEMUA whitespace setelah
// ">", bukan cuma satu spasi) — persis perilaku yang SEBELUMNYA diketik ulang inline 2x di
// ReportPdfBuilder.parseMdLines() sebagai `line.trim().removePrefix(">").trim()` /
// `lines[j].trim().removePrefix(">").trim()`. SENGAJA dibuat fungsi BARU di sini (BUKAN
// nyambungin ReportPdfBuilder ke stripQuotePrefix() yang udah ada di editor/controller/
// BlockManager.kt) — audit awal ngira keduanya identik (sama-sama "buang prefix kutipan"), tapi
// pas dicek ulang teliti, BlockManager punya aturan SEDIKIT lebih sempit (trimStart() + cuma
// buang SATU spasi setelah ">", bukan trim() penuh) — buat baris semacam ">   teks" (banyak spasi
// setelah ">") atau baris mentah yang belum di-trim sama sekali, hasilnya BEDA (nyisa whitespace
// ekstra kalau pakai punya BlockManager). BlockManager.kt SENGAJA TIDAK disentuh sama sekali di
// ronde ini — itu file yang baru dapet hotfix defensif v2.2.47 soal crash Materi (lihat
// CHANGELOG), jadi bukan tempat yang aman buat iseng nyamain whitespace-handling walau kelihatan
// kecil. Fungsi ini HANYA dipakai ReportPdfBuilder — nol ubahan perilaku PDF yang dihasilkan,
// murni pindahin 2 baris reimplementasi identik jadi 1 fungsi bersama. [TIDAK DIUJI DI COMPILER]
// sama kayak seluruh ronde Kelompok A — lihat CHANGELOG.
internal fun stripQuotePrefix(line: String): String = line.trim().removePrefix(">").trim()
