package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.ChapterStore
import com.ruangkerja.companion.data.WorkspaceStore
import com.ruangkerja.companion.data.db.Workspace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP)] Logic Ruang Kerja — daftar (`workspaces`), tambah, ubah,
// hapus, pin, duplikat — DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt (komentar & logic nol diubah).
// Perubahan mekanis: `viewModelScope` → parameter `scope`; `copyChapterDeep(...)` dipanggil lewat
// `ChapterController` (v2.2.78 memakai lambda; diganti 29 Nov saat domain Bab dipecah).
//
// SENGAJA TIDAK ikut pindah dan tetap di AppViewModel: `isReady`, `drafts`, `suggestionHistory`,
// `deleteDraft`, `upsertDraft` (domain Draft, kebetulan berada di blok yang sama), serta
// `toggleFavoriteWorkspace` (Favorit) dan `selectWorkspace` (bagian Chapters).
// Kelas ini `internal`, TANPA blok init.
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class WorkspaceController(
    private val workspaceStore: WorkspaceStore,
    private val chapterStore: ChapterStore,
    private val scope: CoroutineScope,
    private val chapters: ChapterController
) {
    val workspaces: StateFlow<List<Workspace>> = workspaceStore.workspaces().stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addWorkspace(name: String, desc: String) = scope.launch {
        workspaceStore.insertWorkspace(Workspace(name = name, description = desc))
    }
    fun deleteWorkspace(id: String) = scope.launch { workspaceStore.deleteWorkspace(id) }
    /** `insertWorkspace` di LocalStorage sifatnya upsert (replace by id), jadi update generik
     *  (ubah nama/warna) cukup lewat ini — nggak perlu method updateWorkspace terpisah. */
    fun updateWorkspace(w: Workspace) = scope.launch { workspaceStore.insertWorkspace(w) }
    fun toggleWorkspacePin(w: Workspace) = scope.launch { workspaceStore.insertWorkspace(w.copy(pinned = !w.pinned)) }

    fun duplicateWorkspace(ws: Workspace) = scope.launch {
        val newWsId = java.util.UUID.randomUUID().toString()
        workspaceStore.insertWorkspace(ws.copy(id = newWsId, name = "${ws.name} (Salinan)", pinned = false, favorited = false, createdAt = System.currentTimeMillis()))
        val srcChapters = chapterStore.allChaptersOnce().filter { it.workspaceId == ws.id }.sortedBy { it.orderIndex }
        srcChapters.forEachIndexed { idx, ch -> chapters.copyChapterDeep(ch, newWsId, idx, renameSuffix = false) }
    }
}
