package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.FlashcardStore
import com.ruangkerja.companion.data.db.Chapter
import com.ruangkerja.companion.data.db.Flashcard
import com.ruangkerja.companion.data.db.FlashcardData
import com.ruangkerja.companion.network.AiFlashcardGenerator
import com.ruangkerja.companion.network.AiException
import com.ruangkerja.companion.util.extractJsonSpan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import com.ruangkerja.companion.util.AppJson

@Serializable private data class FlashcardJson(val front: String, val back: String)

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP), domain ke-5 setelah DraftSuggestionController,
// TaskController, ScheduleController, MindMapController] Seluruh logic domain Flashcard — daftar kartu
// bab yang terbuka (`flashcards`), loading/error, tambah, hapus, buat lewat AI, dan penyimpanan —
// DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt (komentar & logic nol diubah). Perubahan mekanis saja:
// `viewModelScope` → parameter `scope`, `_chId.value` → lambda `chapterId()`. `FlashcardJson` ikut
// pindah (hanya dipakai di sini); `AppJson` tetap di AppViewModel.kt (dipakai juga oleh ekspor) dan
// kini `internal`.
//
// Titik sambung dengan AppViewModel: [load] mengisi kartu dari database saat bab dibuka (dipanggil
// dari dalam coroutine selectChapter(), sehingga `suspend`), [reset] mengosongkan kartu
// (clearTransientState()), dan [clearFlashcardsError] yang memang sudah publik sejak dulu (juga
// dipanggil selectChapter()).
//
// AppViewModel TETAP jadi pintu depan: semua nama publik lama dipertahankan sebagai delegasi,
// jadi NOL layar/UI yang perlu diubah. Kelas ini `internal` & TANPA blok init.
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class FlashcardController(
    private val flashcardStore: FlashcardStore,
    private val scope: CoroutineScope,
    private val flashcardGenerator: AiFlashcardGenerator,
    private val chapterId: () -> String?
) {
    private val _cards = MutableStateFlow<List<Flashcard>>(emptyList())
    val flashcards: StateFlow<List<Flashcard>> = _cards
    private val _cardsLoading = MutableStateFlow(false)
    val flashcardsLoading: StateFlow<Boolean> = _cardsLoading
    private val _cardsState = MutableStateFlow(AiState())
    val flashcardsState: StateFlow<AiState> = _cardsState

    private fun persistFlashcards() {
        val chId = chapterId() ?: return
        val data = _cards.value.map { FlashcardData(it.id, it.front, it.back) }
        scope.launch { flashcardStore.saveFlashcards(chId, data) }
    }
    fun addFlashcard(front: String, back: String) { _cards.value = _cards.value + Flashcard(front = front, back = back); persistFlashcards() }
    fun deleteFlashcard(id: String) { _cards.value = _cards.value.filter { it.id != id }; persistFlashcards() }

    fun generateFlashcards(ch: Chapter) = scope.launch {
        val ctx = ch.summary ?: return@launch
        _cardsLoading.value = true
        _cardsState.value = AiState()
        try {
            val raw = flashcardGenerator.flashcards(ctx)
            val clean = extractJsonSpan(raw, '[', ']')
            val arr = AppJson.decodeFromString<List<FlashcardJson>>(clean)
            if (arr.isEmpty()) {
                _cardsState.value = AiState(error = "AI tidak menghasilkan flashcard apa pun. Coba lagi.")
            } else {
                _cards.value = _cards.value + arr.map { Flashcard(front = it.front, back = it.back) }
                persistFlashcards()
            }
        } catch (e: Exception) {
            // [FIX] Dulu error ini disimpan ke _cardsState tapi TabFlashcard tidak pernah membacanya,
            // jadi kegagalan AI di tab ini tidak tampil sama sekali. Pesan mentah parser JSON juga
            // tidak layak tampil ke pengguna — diganti kalimat baku; AiException sudah siap tampil.
            _cardsState.value = AiState(error = if (e is AiException) e.message else "Respons AI tidak dapat dibaca. Coba lagi.")
        }
        finally { _cardsLoading.value = false }
    }
    fun clearFlashcardsError() { _cardsState.value = AiState() }

    // ── Titik sambung dengan AppViewModel (BARU, 29 Nov) ──
    /** Isi kartu dari database untuk bab [id]. Dipanggil dari selectChapter() (di dalam coroutine). */
    suspend fun load(id: String) { _cards.value = flashcardStore.flashcards(id).map { Flashcard(it.id, it.front, it.back) } }
    /** Kosongkan kartu saja (status error tidak disentuh). Dipanggil dari clearTransientState(). */
    fun reset() { _cards.value = emptyList() }
}
