package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.ChapterStore
import com.ruangkerja.companion.data.MaterialStore
import com.ruangkerja.companion.data.WorkspaceStore

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP)] Logic pencarian universal (Ruang Kerja, Bab, Materi
// sekaligus) DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt (komentar & logic nol diubah).
// `SearchResult` tadinya nested di AppViewModel (`AppViewModel.SearchResult`); kini top-level di paket
// ini supaya controller tidak bergantung ke AppViewModel. Pemakainya (SearchScreen.kt) ikut disesuaikan.
// Kelas ini `internal`, tanpa state, tanpa blok init.
// ════════════════════════════════════════════════════════════════════════════════════════════
data class SearchResult(val id: String, val type: String, val title: String, val subtitle: String)

internal class SearchController(
    private val workspaceStore: WorkspaceStore,
    private val chapterStore: ChapterStore,
    private val materialStore: MaterialStore
) {

    fun search(query: String): List<SearchResult> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val ws = workspaceStore.allWorkspacesOnce().filter { it.name.contains(q, true) || it.description.contains(q, true) }
            .map { SearchResult(it.id, "workspace", it.name, it.description.ifBlank { "Ruang Kerja" }) }
        val chs = chapterStore.allChaptersOnce().filter { it.name.contains(q, true) || it.description.contains(q, true) }
            .map { SearchResult(it.id, "chapter", it.name, it.description.ifBlank { "Bab" }) }
        // Hasil materi diarahkan ke ID BAB-nya (bukan ID materi), soalnya materi nggak punya
        // layar sendiri — bukanya lewat tab Materi di ChapterDetailScreen.
        val mats = materialStore.allMaterialsOnce().filter { it.title.contains(q, true) || it.content.contains(q, true) }
            .map { SearchResult(it.chapterId, "material", it.title.ifBlank { "Materi tanpa judul" }, "Materi di sebuah bab") }
        return ws + chs + mats
    }
}
