package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.ChapterStore
import com.ruangkerja.companion.data.MaterialStore
import com.ruangkerja.companion.data.db.Chapter
import com.ruangkerja.companion.network.AiSummarizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP)] Logic Detail Bab — bab yang sedang dibuka (`_chId`,
// `chapter`), muat ulang, simpan catatan/ringkasan, dan ringkasan AI (`sumState`, `summarize`,
// `clearSumError`) — DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt (komentar & logic nol diubah).
// Perubahan mekanis: `viewModelScope` → parameter `scope`.
//
// SENGAJA tetap di AppViewModel: `selectChapter()` dan `clearTransientState()` — keduanya mengoordinasi
// lintas domain (Mind Map, Flashcard, Diskusi `_activeThreadId`, kartu "Lanjutkan", prefs, streak belajar).
// Controller ini hanya menyediakan dua langkah miliknya: [open] (bagian SINKRON: kosongkan bab lama, set id,
// reset status ringkasan) dan [load] (bagian async: baca bab dari repo dan isi `chapter`), plus
// [clearSummaryState] buat clearTransientState(). Urutan pemanggilannya di AppViewModel PERSIS urutan lama.
// Kelas ini `internal`, TANPA blok init.
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class ChapterDetailController(
    private val chapterStore: ChapterStore,
    private val materialStore: MaterialStore,
    private val scope: CoroutineScope,
    private val summarizer: AiSummarizer
) {
    private val _chId    = MutableStateFlow<String?>(null)
    val chapterId: StateFlow<String?> = _chId
    private val _chapter = MutableStateFlow<Chapter?>(null)
    val chapter: StateFlow<Chapter?> = _chapter

    /** Bagian SINKRON selectChapter(): lihat catatan panjang [FIX] di AppViewModel.selectChapter(). */
    fun open(id: String) {
        if (_chapter.value?.id != id) _chapter.value = null
        _chId.value = id
        _sumState.value = AiState()
    }

    /** Bagian async selectChapter(): baca bab dari repo, isi `chapter`, kembalikan hasilnya (bisa null). */
    suspend fun load(id: String): Chapter? {
        val ch = chapterStore.chapter(id)
        _chapter.value = ch
        return ch
    }

    fun clearSummaryState() { _sumState.value = AiState() }

    private fun refreshChapter() = scope.launch { _chId.value?.let { _chapter.value = chapterStore.chapter(it) } }

    fun saveNotes(ch: Chapter, notes: String) = scope.launch { chapterStore.updateChapter(ch.copy(notes = notes)); refreshChapter() }
    fun saveSummary(ch: Chapter, summary: String) = scope.launch { chapterStore.updateChapter(ch.copy(summary = summary)); refreshChapter() }

    private val _sumState = MutableStateFlow(AiState())
    val sumState: StateFlow<AiState> = _sumState

    fun summarize(ch: Chapter, extra: String = "") = scope.launch {
        _sumState.value = AiState(loading = true)
        try {
            val mats = materialStore.materialsOnce(ch.id)
            val text = (mats.map { it.content } + listOfNotNull(extra.ifBlank { null })).joinToString("\n\n")
            if (text.isBlank()) { _sumState.value = AiState(error = "Tambahkan materi dulu."); return@launch }
            saveSummary(ch, summarizer.summarize(text))
            _sumState.value = AiState()
        } catch (e: Exception) { _sumState.value = AiState(error = e.message) }
    }
    fun clearSumError() { _sumState.value = AiState() }
}
