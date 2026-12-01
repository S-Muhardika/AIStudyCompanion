package com.ruangkerja.companion.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * Pengambil isi halaman web lewat Jina Reader (r.jina.ai) — implementasi [WebContentExtractor].
 *
 * [UBAH, 29 Nov — audit SOLID langkah 3] Dulu `object` yang dipanggil langsung dari MaterialController;
 * sekarang `class` di balik interface supaya layanan ekstraksi bisa diganti/ditambah. [apiKey] dipanggil
 * TIAP permintaan (bukan sekali di awal), jadi key yang baru disimpan di Pengaturan langsung terpakai.
 * null/kosong = permintaan anonim (batas laju Jina paling ketat).
 *
 * Perbaikan kualitas & keandalan (29 Nov):
 *  - API key opsional dikirim lewat header Authorization (Bearer) kalau tersedia.
 *  - Gagal sementara (HTTP 429/5xx, putus/timeout jaringan) dicoba ulang sampai 2 kali dengan jeda.
 *  - Response SELALU ditutup (dulu bocor di jalur error HTTP) dan tiap kegagalan jadi pesan Indonesia
 *    yang jelas (429 = sibuk, 402/403 = kuota/akses, offline, timeout), bukan "HTTP 429" atau pesan mentah.
 *  - Judul halaman (baris "Title:" di header Jina) sekarang ikut dikembalikan, dulu dibuang.
 *  - Header `X-Retain-Images: none`: gambar tidak ikut jadi teks materi (URL gambar cuma mengotori teks
 *    dan potongan RAG; materi di app ini berbasis teks). Hapus baris header-nya kalau mau gambar kembali.
 *  - Jina kadang membalas status 200 dengan peringatan "Target URL returned error ..." di header dan isi
 *    kosong; sekarang dikenali dan dijadikan pesan error, bukan "Konten terlalu pendek".
 */
class JinaExtractor(
    private val apiKey: () -> String? = { null },
    // [UBAH, 30 Nov — audit SOLID DIP] Klien HTTP disuntik lewat konstruktor (default: HttpClients.webReader, connect 20 s / read 40 s seperti dulu).
    private val client: OkHttpClient = HttpClients.webReader
) : WebContentExtractor {

    private companion object {
        const val JINA_BASE = "https://r.jina.ai/"
        const val MAX_ATTEMPTS = 3
        const val MAX_RETRY_WAIT_MS = 5000L
        // [FIX] SEBELUMNYA request ini pakai header "X-Return-Format: text". Ternyata (dikonfirmasi
        // dari README resmi jina-ai/reader) itu artinya "kasih document.body.innerText MENTAH,
        // LEWATIN proses readability sama sekali" — sama kayak "X-Return-Format: markdown" yang
        // eksplisit, DUA-DUANYA sengaja MEMATIKAN filtering. Itu sebabnya hasilnya "semua teks
        // dimasukkan, gak rapi": nav bar, iklan, footer, cookie banner — SEMUA halaman ke-dump rata
        // tanpa struktur, karena bukan Jina yang gagal milah, tapi diminta buat JANGAN milah.
        //
        // Mode DEFAULT Jina (header format TIDAK DIKIRIM SAMA SEKALI — termasuk X-Return-Format dan
        // penggantinya X-Respond-With, jangan ditambah) justru yang lewatin Readability.js ("reader
        // mode" browser) DULU sebelum dikonversi ke Markdown — ini yang bikin Jina Reader bisa milah
        // konten inti & buang navigasi otomatis. Bonus: hasilnya Markdown terstruktur (heading/bullet
        // asli), bukan teks rata — lebih cocok juga buat parser markdown lain di app ini.
        val HEADER_MARKERS = listOf("Markdown Content:", "Text Content:", "HTML Content:")
    }

    override suspend fun extract(url: String): ExtractedPage = withContext(Dispatchers.IO) {
        val targetUrl = url.trim().let { if (it.startsWith("http")) it else "https://$it" }
        // [FIX, 29 Okt — audit RENDAH #2] Request.Builder().url() bisa lempar
        // IllegalArgumentException kalau targetUrl hasil input user gak valid jadi URL (karakter
        // aneh, dst) — dibungkus biar pemanggil (lewat UI) selalu nerima Exception dengan pesan
        // konsisten, bukan exception platform mentah.
        val builder = try {
            Request.Builder().url("$JINA_BASE$targetUrl")
        } catch (_: IllegalArgumentException) {
            throw Exception("Tautan tidak valid — periksa kembali URL yang dimasukkan.")
        }
        builder.header("X-Retain-Images", "none")
        val key = apiKey()?.trim().orEmpty()
        if (key.isNotEmpty()) {
            try {
                builder.header("Authorization", "Bearer $key")
            } catch (_: IllegalArgumentException) {
                throw Exception("API key Jina mengandung karakter yang tidak valid. Periksa kembali di Pengaturan > Lanjutan.")
            }
        }
        val req = builder.build()

        val body = fetchWithRetry(req, hasKey = key.isNotEmpty())
        parse(body)
    }

    /** Jalankan [req]; ulangi untuk kegagalan sementara. Mengembalikan isi respons atau melempar pesan siap tampil. */
    private suspend fun fetchWithRetry(req: Request, hasKey: Boolean): String {
        var attempt = 0
        while (true) {
            attempt++
            val canRetry = attempt < MAX_ATTEMPTS
            var waitMs = 1000L * attempt
            try {
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        return resp.body?.string() ?: throw Exception("Konten kosong")
                    }
                    val code = resp.code
                    if (canRetry && (code == 429 || code in 500..599)) {
                        resp.header("Retry-After")?.trim()?.toLongOrNull()?.let { waitMs = (it * 1000L).coerceIn(500L, MAX_RETRY_WAIT_MS) }
                    } else {
                        throw Exception(httpErrorMessage(code, hasKey))
                    }
                }
            } catch (e: SocketTimeoutException) {
                if (!canRetry) throw Exception("Layanan pengambil konten terlalu lama merespons. Coba lagi sebentar lagi.")
            } catch (e: IOException) {
                if (!canRetry) throw Exception("Tidak dapat terhubung ke layanan pengambil konten. Periksa koneksi internet Anda.")
            }
            delay(waitMs)
        }
    }

    private fun httpErrorMessage(code: Int, hasKey: Boolean): String = when (code) {
        400, 422 -> "Halaman ini tidak dapat diproses oleh layanan pengambil konten (HTTP $code). Periksa kembali URL-nya."
        401 -> "API key Jina ditolak. Periksa kembali di Pengaturan > Lanjutan."
        402 -> "Kuota layanan pengambil konten habis. Coba lagi nanti" + if (hasKey) " atau periksa kuota API key Jina Anda." else " atau masukkan API key Jina di Pengaturan > Lanjutan."
        403 -> "Situs tujuan atau layanan pengambil konten menolak akses ke halaman ini (HTTP 403)."
        404 -> "Halaman tidak ditemukan (HTTP 404). Periksa kembali URL-nya."
        429 -> "Layanan pengambil konten sedang sibuk (terlalu banyak permintaan)." + if (hasKey) " Coba lagi sebentar lagi." else " Coba lagi sebentar lagi, atau masukkan API key Jina di Pengaturan > Lanjutan agar batasnya lebih longgar."
        in 500..599 -> "Layanan pengambil konten sedang bermasalah (HTTP $code). Coba lagi nanti."
        else -> "Gagal mengambil konten (HTTP $code)"
    }

    private fun parse(body: String): ExtractedPage {
        val lines = body.lines()

        // Jina SELALU nutup blok header (Title/URL Source/Published Time, dst — apa pun
        // fieldnya, urutan apa pun) dengan baris penanda "<Format> Content:" sebelum body
        // asli mulai. Cari penanda itu dan ambil semua SETELAHNYA — lebih tahan banting
        // daripada nebak satu-satu field header yang mungkin muncul, karena kalau Jina nambah
        // field baru di masa depan pun penanda ini yang tetap jadi acuan.
        val markerIdx = lines.indexOfFirst { line -> HEADER_MARKERS.any { line.trimStart().startsWith(it) } }
        val headerLines: List<String>
        val cleaned: String
        if (markerIdx >= 0) {
            headerLines = lines.take(markerIdx)
            val markerLine = lines[markerIdx].trimStart()
            val marker = HEADER_MARKERS.first { markerLine.startsWith(it) }
            val sameLineTail = markerLine.removePrefix(marker).trim()
            cleaned = (listOfNotNull(sameLineTail.ifEmpty { null }) + lines.drop(markerIdx + 1)).joinToString("\n").trim()
        } else {
            // Fallback kalau suatu saat penanda di atas gak ketemu (format berubah total) —
            // heuristik lama, tapi udah dibenerin biar match header asli ("URL Source:").
            val isHeaderLine = { line: String ->
                line.startsWith("Title:") || line.startsWith("URL Source:") || line.startsWith("Published") || line.startsWith("Description:") || line.startsWith("Warning:") || line.isBlank()
            }
            headerLines = lines.takeWhile(isHeaderLine)
            cleaned = lines.dropWhile(isHeaderLine).joinToString("\n").trim()
        }

        if (cleaned.length < 50) {
            val targetError = headerLines.firstOrNull { it.startsWith("Warning:") && it.contains("Target URL returned error") }
            if (targetError != null) {
                throw Exception("Situs tujuan tidak dapat diakses: ${targetError.removePrefix("Warning:").trim()}")
            }
            throw Exception("Konten terlalu pendek — pastikan URL bisa diakses publik.")
        }

        val title = headerLines.firstOrNull { it.startsWith("Title:") }
            ?.removePrefix("Title:")?.trim().orEmpty()
            .replace(Regex("\\s+"), " ").take(120)
        return ExtractedPage(title, cleaned)
    }
}
