package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.ChunkStore
import com.ruangkerja.companion.data.MaterialStore
import com.ruangkerja.companion.data.db.Material
import com.ruangkerja.companion.data.db.MaterialChunk
import com.ruangkerja.companion.network.AiEmbedder
import com.ruangkerja.companion.network.AiTextActions
import com.ruangkerja.companion.network.WebContentExtractor
import com.ruangkerja.companion.rag.chunkText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// [BARU, 11 Nov — "PLANNING IMPLEMENTASI RKR: PERBAIKAN RAG, CHUNKING, DAN AUTOMATIC EMBEDDING"
// §3B] Dipakai reindexMaterial() buat validasi embedding sebelum index lama diganti. 768 sama
// persis kayak outputDimensionality yang diminta GeminiDirectBackend.embed() (jalur BYOK) dan ai-proxy
// embedGemini() (jalur shared-key) — lihat network/GeminiService.kt — BUKAN angka tebakan.
private const val EXPECTED_EMBEDDING_DIMENSIONS = 768

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP)] Logic Materi — daftar materi bab aktif (`materials`), aksi
// AI di teks terpilih (`runTextAction`), tambah, impor dari URL, ubah, hapus, pin, dan pengindeksan ulang
// embedding buat RAG (`reindexMaterial`) — DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt (komentar & logic
// nol diubah). Perubahan mekanis: `viewModelScope` → parameter `scope`; `_chId` → parameter `chapterId`
// (StateFlow bab aktif milik ChapterDetailController, dioper lewat konstruktor); konstanta
// EXPECTED_EMBEDDING_DIMENSIONS ikut pindah (hanya dipakai reindexMaterial).
//
// `@OptIn(ExperimentalCoroutinesApi)` dibawa pindah karena `materials` memakai flatMapLatest. Kelas ini
// `internal`, TANPA blok init. AppViewModel tetap pintu depan dengan nama publik yang sama.
// ════════════════════════════════════════════════════════════════════════════════════════════
@OptIn(ExperimentalCoroutinesApi::class)
internal class MaterialController(
    private val materialStore: MaterialStore,
    private val chunkStore: ChunkStore,
    private val scope: CoroutineScope,
    private val embedder: AiEmbedder,
    private val textActions: AiTextActions,
    // [BARU, 29 Nov — audit SOLID langkah 3] Pengambil isi halaman web di balik interface (sekarang Jina Reader).
    private val extractor: WebContentExtractor,
    chapterId: StateFlow<String?>
) {
    val materials = chapterId.flatMapLatest { if (it != null) materialStore.materials(it) else flowOf(emptyList()) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Dipakai NotebookEditor buat aksi AI di teks terpilih. Suspend biasa (bukan viewModelScope.launch)
     *  karena pemanggilnya perlu menunggu hasilnya buat langsung diselipkan ke teks. */
    // [FIX] Dulu exception ditelan jadi null, dan NotebookEditor cuma diam kalau hasilnya null —
    // aksi AI yang gagal tampak "tidak terjadi apa-apa", mustahil dibedakan koneksi vs API. Sekarang
    // kegagalan dilempar apa adanya (AiException dengan pesan siap tampil); NotebookEditor yang
    // menangkap dan menampilkannya lewat Toast.
    suspend fun runTextAction(action: String, text: String): String? = textActions.textAction(action, text).trim()

    // [FIX] Dulu materi baru CUMA di-insert, gak pernah manggil reindexMaterial() — beda dari
    // updateMaterial() di bawah yang sudah benar. Efeknya: materi yang baru dibuat gak pernah
    // punya chunk/embedding buat RAG (Diskusi grounded) sampai materinya di-edit ulang minimal
    // sekali. Sekarang disamain: insert dulu, baru reindex pakai id yang baru di-generate.
    fun addMaterial(chId: String, content: String, title: String = "") = scope.launch {
        val material = Material(chapterId = chId, title = title, content = content)
        materialStore.insertMaterial(material)
        reindexMaterial(material.id, chId, content)
    }

    /**
     * [DIUBAH] Impor materi dari URL: ekstrak via Jina Reader, lalu rapikan struktur pakai
     * MarkdownStructureCleaner — MURNI algoritma teks (regex/heuristik), NOL panggilan AI, NOL
     * token, instan. Ini gantiin langkah AI "structureCleanup" yang sebelumnya otomatis jalan
     * tiap impor — untuk KASUS UMUM (rapiin nomor/sub-nomor, buang blok navigasi/link-list yang
     * ikut ke-scrape) heuristik ini udah cukup, dan jauh lebih murah + gak beresiko kepotong di
     * dokumen panjang kayak yang sempat kejadian.
     *
     * Yang TIDAK dicakup heuristik ini: mengubah teks yang kehilangan struktur tabelnya balik
     * jadi tabel Markdown (butuh pemahaman semantik). Action AI "structureCleanup" (AiPrompts.kt)
     * masih ada di kode buat itu — TINGGAL dipanggil manual lewat textActions.textAction("structureCleanup",
     * text) kalau nanti mau disediakan sebagai tombol opsional di editor, tapi SENGAJA TIDAK
     * otomatis lagi di sini.
     */
    suspend fun importFromUrl(chId: String, url: String) {
        val page = extractor.extract(url)
        val cleaned = com.ruangkerja.companion.util.MarkdownStructureCleaner.clean(page.content, sourceUrl = url)
        // [BARU, 29 Nov] Kalau setelah dirapikan tidak ada isi tersisa (halaman cuma berisi navigasi/tautan),
        // gagal dengan pesan jelas — dulu materi kosong tetap tersimpan diam-diam.
        if (cleaned.isBlank()) throw Exception("Isi halaman tidak dapat diambil (hanya berisi navigasi atau tautan).")
        // [BARU, 29 Nov] Judul halaman dari sumber ikut jadi judul materi (dulu selalu kosong).
        addMaterial(chId, cleaned, page.title)
    }
    fun updateMaterial(id: String, chId: String, content: String, createdAt: Long, title: String = "") = scope.launch {
        val existing = materialStore.materialsOnce(chId).find { it.id == id }
        val pinned = existing?.pinned ?: false
        // [FIX, 27 Nov] favorited dibawa juga — Material dibuat dari nol di sini, tanpa ini materi
        // favorit kehilangan tandanya tiap diedit.
        materialStore.updateMaterial(Material(id = id, chapterId = chId, title = title, content = content, pinned = pinned, favorited = existing?.favorited ?: false, createdAt = createdAt))
        reindexMaterial(id, chId, content)
    }

    // [BARU] Bikin ulang embedding materi buat RAG (Diskusi grounded) — dipanggil abis materi
    // disimpan, TAPI di coroutine TERPISAH (bukan nunggu di dalam updateMaterial di atas) biar
    // simpen catatan gak pernah nunggu panggilan jaringan/AI. Best-effort SEPENUHNYA: gagal
    // (offline/rate-limit/dst) ya didiamkan — chunk lama (kalau ada) TETAP ada, RAG buat materi
    // ini cuma belum ke-update sampe kesempatan berikutnya (materi ini diedit lagi). Ini bagian
    // dari keputusan "hybrid": lokal PRIMARY & app fungsi penuh tanpa RAG, RAG murni enhancement.
    private fun reindexMaterial(materialId: String, chapterId: String, content: String) = scope.launch {
        try {
            val pieces = chunkText(content)
            if (pieces.isEmpty()) { chunkStore.replaceChunksForMaterial(materialId, emptyList()); return@launch }
            val vectors = embedder.embed(pieces, "RETRIEVAL_DOCUMENT")
            // [KOREKSI, 11 Nov — "PLANNING IMPLEMENTASI RKR: PERBAIKAN RAG, CHUNKING, DAN
            // AUTOMATIC EMBEDDING" §3B] DULU embedding yang hilang/rusak cuma DIFILTER
            // (vectors.getOrElse(idx){emptyList()} lalu .filter{isNotEmpty()}) — jadi kegagalan
            // SEBAGIAN (mis. 8 dari 10 potongan berhasil di-embed, AiProxyClient.embed
            // cuma ngecek embeddings.isNotEmpty(), BUKAN jumlahnya cocok vs texts.size — lihat
            // network/GeminiService.kt) tetap lolos dan MENGGANTI index lama yang lengkap dengan
            // yang baru tapi bolong. Index RAG materi ini jadi "setengah jadi" permanen sampai
            // materi diedit ulang & kebetulan embed-nya sukses penuh. Sekarang: index lama SAMA
            // SEKALI TIDAK DISENTUH (chunkStore.replaceChunksForMaterial TIDAK dipanggil) kalau validasi
            // di bawah gagal di titik mana pun — exception yang sama (catch di bawah) atau
            // return@launch diam-diam PERSIS kayak kegagalan jaringan biasa, konsisten sama
            // prinsip "RAG murni enhancement, kegagalannya gak pernah bikin materi/Diskusi rusak".
            if (vectors.size != pieces.size) return@launch
            val chunks = pieces.mapIndexed { idx, txt ->
                MaterialChunk(materialId = materialId, chapterId = chapterId, chunkIndex = idx, text = txt, embedding = vectors[idx])
            }
            val allValid = chunks.all { c ->
                c.embedding.size == EXPECTED_EMBEDDING_DIMENSIONS && c.embedding.all { it.isFinite() }
            }
            if (!allValid) return@launch
            chunkStore.replaceChunksForMaterial(materialId, chunks)
        } catch (_: Exception) { /* offline/rate-limit/dst — didiamkan, lihat komentar di atas */ }
    }
    fun deleteMaterial(id: String) = scope.launch { materialStore.deleteMaterial(id) }
    fun togglePinMaterial(m: Material) = scope.launch { materialStore.updateMaterial(m.copy(pinned = !m.pinned)) }
}
