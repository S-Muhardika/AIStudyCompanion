package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.network.AiEngine
import com.ruangkerja.companion.util.extractJsonSpan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import com.ruangkerja.companion.util.AppJson

@Serializable private data class ChapterJson(val title: String, val description: String = "")

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP)] Pembuatan Bab dengan AI (dari topik atau teks hasil
// pindai): status loading/error, parse JSON hasil AI, dan penyisipan bab — DIPOTONG-TEMPEL apa adanya dari
// AppViewModel.kt (komentar & logic nol diubah). Perubahan mekanis: `viewModelScope` → parameter `scope`,
// `insertChaptersBulk(...)` dipanggil lewat `ChapterController` (v2.2.78 memakai lambda; diganti 29 Nov
// saat domain Bab dipecah). `ChapterJson` ikut pindah
// (hanya dipakai di sini).
// Kelas ini `internal`, TANPA blok init.
// [BELUM DIUJI DI COMPILER ANDROID — lihat CHANGELOG v2.2.78]
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class ChapterGenerationController(
    private val ai: AiEngine,
    private val scope: CoroutineScope,
    private val chapters: ChapterController
) {
    private val _chapterGenLoading = MutableStateFlow(false)
    val chapterGenLoading: StateFlow<Boolean> = _chapterGenLoading
    private val _chapterGenState = MutableStateFlow(AiState())
    val chapterGenState: StateFlow<AiState> = _chapterGenState

    private fun parseChapterJsonArray(raw: String): List<ChapterJson> {
        val clean = extractJsonSpan(raw, '[', ']')
        return AppJson.decodeFromString<List<ChapterJson>>(clean)
    }

    // [DIGABUNG, audit duplikasi 2 Okt] Dulu dua fungsi ini kerangkanya identik (loading, parse JSON, cek kosong,
    // sisipkan bab, tangani error); beda cuma panggilan AI-nya dan pesan "kosong". Pesan "kosong" untuk hasil
    // pindai juga diganti kalimat baku (aturan: teks aplikasi tidak boleh informal).
    private fun generateChapters(wsId: String, emptyMessage: String, onDone: () -> Unit, request: suspend () -> String) = scope.launch {
        _chapterGenLoading.value = true
        _chapterGenState.value = AiState()
        try {
            val arr = parseChapterJsonArray(request())
            if (arr.isEmpty()) _chapterGenState.value = AiState(error = emptyMessage)
            else chapters.insertChaptersBulk(wsId, arr.map { it.title to it.description })
        } catch (e: Exception) { _chapterGenState.value = AiState(error = e.message ?: "Gagal membuat bab.") }
        finally { _chapterGenLoading.value = false; onDone() }
    }

    fun generateChaptersFromTopic(wsId: String, topic: String, count: Int?, onDone: () -> Unit = {}) =
        generateChapters(wsId, "AI tidak menghasilkan bab apa pun. Coba lagi.", onDone) { ai.chaptersFromTopic(topic, count) }

    fun generateChaptersFromText(wsId: String, text: String, onDone: () -> Unit = {}) =
        generateChapters(wsId, "Tidak ada bab yang terdeteksi dari hasil pemindaian ini.", onDone) { ai.chaptersFromText(text) }
}
