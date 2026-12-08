package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.ChapterStore
import com.ruangkerja.companion.data.MaterialStore
import com.ruangkerja.companion.data.db.Chapter
import com.ruangkerja.companion.data.db.MindMapData
import com.ruangkerja.companion.data.db.MindMapNode
import com.ruangkerja.companion.network.AiMindMapService
import com.ruangkerja.companion.util.MindMapCodec
import com.ruangkerja.companion.util.MindMapOps
import com.ruangkerja.companion.util.MindMapParser
import com.ruangkerja.companion.util.MindMapSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP), domain ke-4 setelah DraftSuggestionController,
// TaskController, ScheduleController] Seluruh logic domain Mind Map — peta yang sedang terbuka
// (`mindMap`), status loading/error, jalur AI (buat dan lengkapi), jalur algoritma (dari ringkasan
// atau outline), edit manual berbasis id, dan penyimpanan ke Chapter.mindMapJson — DIPOTONG-TEMPEL
// apa adanya dari AppViewModel.kt (komentar & logic nol diubah). Perubahan mekanis saja:
// `viewModelScope` → parameter `scope`, `_chId.value` → `chapterId()` (lambda yang membaca bab
// aktif milik AppViewModel; controller tidak memegang `_chId` sendiri).
//
// Titik sambung dengan AppViewModel (hanya tiga, semuanya dipanggil dari selectChapter()/
// clearTransientState()): [load] mengisi peta dari JSON bab, [reset] mengosongkan peta (tanpa
// menyentuh status error, sama seperti dulu), [clearState] menghapus pesan error/status.
//
// AppViewModel TETAP jadi pintu depan: semua nama publik lama dipertahankan sebagai delegasi,
// jadi NOL layar/UI yang perlu diubah. Kelas ini `internal` & TANPA blok init.
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class MindMapController(
    private val chapterStore: ChapterStore,
    private val materialStore: MaterialStore,
    private val scope: CoroutineScope,
    private val mindMapService: AiMindMapService,
    private val chapterId: () -> String?
) {
    // [DITULIS ULANG sesuai spek Mind Map] Pohon BEBAS kedalaman dengan kategori bebas, urutan (ordered), label hubungan,
    // dan cross-link; edit berbasis ID node (bukan indeks cabang/anak). Logika pohon — edit, validasi, penggabungan
    // hasil AI — ada di util/MindMapOps & MindMapCodec; ViewModel hanya memegang state, memanggil AI, dan menyimpan.
    private val _mindMap = MutableStateFlow<MindMapData?>(null)
    val mindMap: StateFlow<MindMapData?> = _mindMap
    private val _mindMapLoading = MutableStateFlow(false)
    val mindMapLoading: StateFlow<Boolean> = _mindMapLoading
    private val _mindMapState = MutableStateFlow(AiState())
    val mindMapState: StateFlow<AiState> = _mindMapState

    private fun persistMindMap(data: MindMapData) {
        val chId = chapterId() ?: return
        val json = MindMapCodec.encode(data)
        scope.launch { chapterStore.chapter(chId)?.let { chapterStore.updateChapter(it.copy(mindMapJson = json)) } }
    }
    private fun updateMindMap(data: MindMapData) { _mindMap.value = data; persistMindMap(data) }

    /** Ubah peta yang sedang terbuka lewat fungsi murni MindMapOps; tidak melakukan apa-apa kalau belum ada peta. */
    private fun editMindMap(block: (MindMapData) -> MindMapData) { _mindMap.value?.let { updateMindMap(block(it)) } }

    /**
     * Jalur AI — menyusun struktur ADAPTIF (kedalaman & jumlah cabang mengikuti materi) sekaligus kategori, urutan,
     * label hubungan, dan cross-link. Balasan yang terpotong batas token tetap diselamatkan sebisanya
     * (MindMapCodec.repairTruncated). Butuh internet.
     */
    fun generateMindMap(ch: Chapter) = scope.launch {
        val summary = ch.summary ?: return@launch
        _mindMapLoading.value = true
        _mindMapState.value = AiState()
        try {
            // Ringkasan (kerangka) + materi sumber (rincian): peta bisa lebih rinci daripada ringkasannya sendiri.
            val source = MindMapSource.build(summary, materialStore.materialsOnce(ch.id).map { it.title to it.content })
            val parsed = MindMapCodec.decodeAi(mindMapService.mindMap(source))
            if (parsed != null) updateMindMap(parsed) else _mindMapState.value = AiState(error = "Format respons tidak valid. Coba lagi.")
        } catch (e: Exception) { _mindMapState.value = AiState(error = e.message) }
        finally { _mindMapLoading.value = false }
    }

    /**
     * Tombol "Lengkapi dengan AI" — dipakai kalau peta sudah ada (biasanya dari jalur algoritma atau hasil edit).
     * AI hanya melengkapi METADATA: kategori, urutan, hubungan, dan cross-link. Label & hierarki TETAP dari data lokal;
     * hasil digabung per id (MindMapOps.enrich) dan hanya mengisi yang masih kosong — hasil edit pengguna tidak ditimpa,
     * dan walau AI kebablasan mengubah label, petanya tidak akan rusak.
     */
    fun enrichMindMapWithAI(ch: Chapter) = scope.launch {
        val current = _mindMap.value ?: return@launch
        _mindMapLoading.value = true
        _mindMapState.value = AiState()
        try {
            val (tree, idByShort) = MindMapOps.toPromptTree(current)
            val meta = MindMapCodec.decodeEnrichment(mindMapService.enrichMindMap(tree, maxOf(3, idByShort.size / 5)))
            if (meta != null) {
                // Gabungkan ke peta TERBARU (pengguna mungkin mengedit selama AI bekerja); id yang sudah hilang diabaikan.
                updateMindMap(MindMapOps.enrich(_mindMap.value ?: current, meta, idByShort))
            } else {
                _mindMapState.value = AiState(error = "Hasil AI tidak dapat dibaca. Coba lagi.")
            }
        } catch (e: Exception) { _mindMapState.value = AiState(error = e.message ?: "Gagal melengkapi mind map.") }
        finally { _mindMapLoading.value = false }
    }

    /**
     * Jalur ALGORITMA — murni parsing struktural dari ringkasan bab (heading/bullet Markdown yang sudah ada di
     * ch.summary), TANPA AI dan TANPA internet. Hierarki dipertahankan sedalam teksnya; kategori hanya ditebak dari
     * awalan label dan tidak pernah dipaksa — pengguna bisa mengubahnya di mode edit atau memakai "Lengkapi dengan AI".
     */
    fun generateMindMapFromSummary(ch: Chapter) {
        val text = ch.summary
        if (text.isNullOrBlank()) { _mindMapState.value = AiState(error = "Belum ada ringkasan untuk diparsing."); return }
        val parsed = MindMapParser.parseOutline(text, fallbackRoot = ch.name, forceRoot = true)
        if (parsed != null) { _mindMapState.value = AiState(); updateMindMap(parsed) }
        else _mindMapState.value = AiState(error = "Ringkasan belum berstruktur (heading/bullet). Coba susun secara manual atau gunakan AI.")
    }

    /** Jalur ALGORITMA dari teks outline bebas yang diketik/ditempel user sendiri. */
    fun generateMindMapFromOutline(ch: Chapter, outline: String) {
        val parsed = MindMapParser.parseOutline(outline, fallbackRoot = ch.name)
        if (parsed != null) { _mindMapState.value = AiState(); updateMindMap(parsed) }
        else _mindMapState.value = AiState(error = "Teks tidak bisa diparsing jadi struktur. Periksa format outline-nya.")
    }

    /** Mulai mind map kosong untuk disusun manual sepenuhnya lewat mode edit. */
    fun startManualMindMap(ch: Chapter) {
        _mindMapState.value = AiState()
        updateMindMap(MindMapData(MindMapNode(label = ch.name)))
    }

    fun clearMindMap() {
        _mindMap.value = null
        _mindMapState.value = AiState()
        val chId = chapterId() ?: return
        scope.launch { chapterStore.chapter(chId)?.let { chapterStore.updateChapter(it.copy(mindMapJson = null)) } }
    }

    // ── Edit manual (berbasis id; root = node berinduk-kosong, tidak bisa dihapus) ──
    fun addMindMapNode(parentId: String, label: String, category: String = "") =
        editMindMap { MindMapOps.addChild(it, parentId, MindMapNode(label = label.trim(), category = category)) }

    fun updateMindMapNode(id: String, label: String, category: String, relation: String, ordered: Boolean, note: String) =
        editMindMap { MindMapOps.update(it, id, label.trim(), category, relation, ordered, note) }

    fun deleteMindMapNode(id: String) = editMindMap { MindMapOps.remove(it, id) }

    /** Geser node di antara saudaranya (−1 = naik, +1 = turun) — penting untuk urutan langkah. */
    fun moveMindMapNode(id: String, delta: Int) = editMindMap { MindMapOps.move(it, id, delta) }

    fun addMindMapLink(from: String, to: String, relation: String) = editMindMap { MindMapOps.addLink(it, from, to, relation) }

    fun deleteMindMapLink(from: String, to: String) = editMindMap { MindMapOps.removeLink(it, from, to) }

    // ── Titik sambung dengan AppViewModel (BARU, 29 Nov) ──
    /** Isi peta dari JSON tersimpan di bab (null = bab belum punya peta). Dipanggil dari selectChapter(). */
    fun load(json: String?) { _mindMap.value = json?.let { MindMapCodec.decode(it) } }
    /** Kosongkan peta saja (status error tidak disentuh). Dipanggil dari clearTransientState(). */
    fun reset() { _mindMap.value = null }
    /** Hapus status error/loading AI. Dipanggil dari selectChapter(). */
    fun clearState() { _mindMapState.value = AiState() }
}
