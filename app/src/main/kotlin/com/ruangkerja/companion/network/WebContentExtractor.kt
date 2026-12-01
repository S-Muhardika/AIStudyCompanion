package com.ruangkerja.companion.network

/**
 * Hasil ekstraksi satu halaman web: [title] (boleh kosong kalau sumbernya tidak memberi judul) dan
 * [content] (teks Markdown isi halaman, sebelum dirapikan MarkdownStructureCleaner).
 */
data class ExtractedPage(val title: String, val content: String)

/**
 * [BARU, 29 Nov — audit SOLID langkah 3 (DIP/OCP)] Kontrak pengambil isi halaman web buat fitur "Impor dari URL".
 * Pemakai (MaterialController.importFromUrl) bergantung ke interface ini, BUKAN ke layanan tertentu —
 * ganti/tambah layanan ekstraksi (mis. Jina Reader sekarang, layanan lain atau jalur lewat server nanti)
 * cukup bikin kelas baru yang mengimplementasikan interface ini, tanpa menyentuh pemakainya.
 *
 * Kontrak: lempar [Exception] dengan pesan siap tampil (bahasa Indonesia baku) kalau gagal; jangan
 * mengembalikan konten kosong/terlalu pendek sebagai "sukses".
 */
interface WebContentExtractor {
    suspend fun extract(url: String): ExtractedPage
}
