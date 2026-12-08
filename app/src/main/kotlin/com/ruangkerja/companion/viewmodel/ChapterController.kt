package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.ChapterStore
import com.ruangkerja.companion.data.FlashcardStore
import com.ruangkerja.companion.data.MaterialStore
import com.ruangkerja.companion.data.db.Chapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP)] Logic daftar Bab dalam satu Ruang Kerja — Ruang Kerja yang
// sedang dipilih (`selectWorkspace`), daftar `chapters`, tambah, hapus, ubah info, pindah ke Ruang Kerja
// lain, duplikat, tambah massal, serta dua fungsi `suspend` yang dipakai controller lain (`insertChaptersBulk`
// → ChapterGenerationController; `copyChapterDeep` → WorkspaceController) — DIPOTONG-TEMPEL apa adanya dari
// AppViewModel.kt (komentar & logic nol diubah). Perubahan mekanis: `viewModelScope` → parameter `scope`;
// `insertChaptersBulk` dan `copyChapterDeep` dari `private` jadi publik di dalam kelas `internal` ini
// (sebelumnya diberikan ke controller lain lewat lambda).
//
// `@OptIn(ExperimentalCoroutinesApi)` dibawa pindah karena `chapters` memakai flatMapLatest. Urutan
// `_wsId` sebelum `chapters` dipertahankan (init-order, lihat v2.2.63). `_wsId` hanya dipakai di sini.
// SENGAJA tetap di AppViewModel: `buildChapterExportFile` (sudah di ExportController). Chapter detail kini
// di ChapterDetailController/MaterialController (29 Nov, v2.2.80); `selectChapter` jadi koordinator di AppViewModel.
// Kelas ini `internal`, TANPA blok init.
// ════════════════════════════════════════════════════════════════════════════════════════════
@OptIn(ExperimentalCoroutinesApi::class)
internal class ChapterController(
    private val chapterStore: ChapterStore,
    private val materialStore: MaterialStore,
    private val flashcardStore: FlashcardStore,
    private val scope: CoroutineScope
) {
    private val _wsId = MutableStateFlow<String?>(null)
    fun selectWorkspace(id: String) { _wsId.value = id }

    val chapters = _wsId.flatMapLatest { if (it != null) chapterStore.chapters(it) else flowOf(emptyList()) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addChapter(wsId: String, name: String, desc: String = "") = scope.launch {
        val idx = chapterStore.chapterCount(wsId)
        chapterStore.insertChapter(Chapter(workspaceId = wsId, name = name, description = desc, orderIndex = idx))
    }
    fun deleteChapter(id: String) = scope.launch { chapterStore.deleteChapter(id) }

    /** Inti insert banyak bab sekaligus, orderIndex dihitung SEKALI di awal lalu naik manual
     *  per item — bukan query ulang tiap insert. `suspend` biasa (bukan scope.launch)
     *  supaya bisa langsung di-`await` dari dalam coroutine lain (generateChaptersFromTopic/Text)
     *  tanpa jadi child coroutine terpisah yang nggak ke-tunggu. */
    suspend fun insertChaptersBulk(wsId: String, items: List<Pair<String, String>>) {
        var idx = chapterStore.chapterCount(wsId)
        items.forEach { (name, desc) ->
            if (name.isNotBlank()) {
                chapterStore.insertChapter(Chapter(workspaceId = wsId, name = name.trim(), description = desc.trim(), orderIndex = idx))
                idx++
            }
        }
    }
    /** Entry point buat UI — dipakai jalur manual (tempel daftar / nomor otomatis) yang
     *  nggak lewat AI, jadi nggak butuh loading state khusus kayak dua fungsi generate di bawah. */
    fun addChaptersBulk(wsId: String, items: List<Pair<String, String>>) = scope.launch {
        insertChaptersBulk(wsId, items)
    }

    /** Update generik buat Edit (nama/deskripsi) — pemanggil kirim Chapter hasil `.copy()` biar
     *  field lain (summary/notes/mindMapJson/orderIndex) nggak ikut ketiban default kosong. */
    fun updateChapterInfo(c: Chapter) = scope.launch { chapterStore.updateChapter(c) }

    fun moveChapter(ch: Chapter, targetWsId: String) = scope.launch {
        chapterStore.updateChapter(ch.copy(workspaceId = targetWsId, orderIndex = chapterStore.chapterCount(targetWsId)))
    }

    /** Deep-copy satu bab (bab + semua materi + flashcard) ke workspace tujuan — dipakai baik
     *  buat Duplikat bab tunggal (target = workspace yang sama) maupun buat duplicateWorkspace
     *  (dipanggil berkali-kali, sekali per bab, ke workspace baru). */
    suspend fun copyChapterDeep(src: Chapter, targetWsId: String, targetOrderIndex: Int, renameSuffix: Boolean): Chapter {
        val newId = java.util.UUID.randomUUID().toString()
        val copy = src.copy(
            id = newId, workspaceId = targetWsId, orderIndex = targetOrderIndex,
            name = if (renameSuffix) "${src.name} (Salinan)" else src.name,
            favorited = false, // [27 Nov] salinan bukan favorit
            createdAt = System.currentTimeMillis()
        )
        chapterStore.insertChapter(copy)
        materialStore.materialsOnce(src.id).forEach { m ->
            materialStore.insertMaterial(m.copy(id = java.util.UUID.randomUUID().toString(), chapterId = newId, favorited = false, createdAt = System.currentTimeMillis()))
        }
        val cards = flashcardStore.flashcards(src.id)
        if (cards.isNotEmpty()) flashcardStore.saveFlashcards(newId, cards.map { it.copy(id = java.util.UUID.randomUUID().toString()) })
        return copy
    }

    fun duplicateChapter(ch: Chapter) = scope.launch {
        copyChapterDeep(ch, ch.workspaceId, chapterStore.chapterCount(ch.workspaceId), renameSuffix = true)
    }
}
