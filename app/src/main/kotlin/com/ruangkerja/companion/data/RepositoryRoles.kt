package com.ruangkerja.companion.data

import com.ruangkerja.companion.data.db.*
import kotlinx.coroutines.flow.Flow

// ─────────────────────────────────────────────────────────────────────────
// [BARU, 1 Des — audit SOLID, DIP langkah 2] Antarmuka peran (role interface) untuk lapisan data.
//
// Controller di `viewmodel/` tadinya bergantung pada kelas konkret `AppRepository` (±75 anggota),
// padahal tiap controller hanya memakai sebagian kecil. Sekarang tiap controller menerima hanya
// antarmuka peran yang dipakainya, sehingga (1) bergantung pada abstraksi, bukan implementasi, dan
// (2) dapat diuji dengan implementasi palsu (fake) tanpa `LocalStorage`/berkas JSON.
//
// `AppRepository` mengimplementasikan semuanya; perilakunya TIDAK berubah. Anggota khusus sinkron
// (`applyRemote*`, `all*Once` untuk push, `writeLocalBackup`, `wipeAllLocalDataForAccountSwitch`,
// `unlinkDanglingTaskWorkspaceRefs`) sengaja belum diberi antarmuka: `SyncManager` masih memakai
// `AppRepository` langsung (langkah berikutnya).
// ─────────────────────────────────────────────────────────────────────────

/** Kesiapan data lokal (pemuatan awal dan pemuatan penuh). */
interface DataReadiness {
    fun isReady(): Flow<Boolean>
    suspend fun awaitFullyReady()
}

interface WorkspaceStore {
    fun workspaces(): Flow<List<Workspace>>
    fun allWorkspacesOnce(): List<Workspace>
    suspend fun insertWorkspace(w: Workspace)
    suspend fun deleteWorkspace(id: String)
}

interface ChapterStore {
    fun chapters(wsId: String): Flow<List<Chapter>>
    fun allChaptersFlow(): Flow<List<Chapter>>
    fun allChaptersOnce(): List<Chapter>
    suspend fun chapter(id: String): Chapter?
    suspend fun chapterCount(wsId: String): Int
    suspend fun insertChapter(c: Chapter)
    suspend fun updateChapter(c: Chapter)
    suspend fun deleteChapter(id: String)
}

interface MaterialStore {
    fun materials(chId: String): Flow<List<Material>>
    suspend fun materialsOnce(chId: String): List<Material>
    fun allMaterialsFlow(): Flow<List<Material>>
    fun allMaterialsOnce(): List<Material>
    suspend fun insertMaterial(m: Material)
    suspend fun updateMaterial(m: Material)
    suspend fun deleteMaterial(id: String)
}

/** Potongan teks materi untuk RAG (lokal saja). */
interface ChunkStore {
    fun chunksForChapter(chId: String): List<MaterialChunk>
    suspend fun replaceChunksForMaterial(materialId: String, chunks: List<MaterialChunk>)
}

/** Thread dan pesan Diskusi (lokal saja). */
interface ChatStore {
    fun chatThreads(chId: String): Flow<List<ChatThread>>
    suspend fun chatThreadsOnce(chId: String): List<ChatThread>
    suspend fun insertChatThread(t: ChatThread)
    suspend fun touchChatThread(id: String, updatedAt: Long)
    suspend fun deleteChatThread(id: String)
    fun chatMessages(threadId: String): Flow<List<ChatMsg>>
    suspend fun chatMessagesOnce(threadId: String): List<ChatMsg>
    suspend fun insertChatMessage(m: ChatMsg)
    suspend fun updateChatMessage(m: ChatMsg, persist: Boolean = true)
}

interface ScheduleStore {
    fun scheduleEntries(): Flow<List<ScheduleEntry>>
    suspend fun insertScheduleEntry(s: ScheduleEntry)
    suspend fun updateScheduleEntry(s: ScheduleEntry)
    suspend fun deleteScheduleEntry(id: String)
}

interface TaskStore {
    fun tasks(): Flow<List<Task>>
    fun allTasksOnce(): List<Task>
    suspend fun insertTask(t: Task)
    suspend fun updateTask(t: Task)
    suspend fun deleteTask(id: String)
}

/** Draft beserta saran pemindahannya. */
interface DraftStore {
    fun drafts(): Flow<List<Draft>>
    suspend fun insertDraft(d: Draft)
    suspend fun updateDraft(d: Draft)
    suspend fun deleteDraft(id: String)
    suspend fun upsertDraft(d: Draft)
    fun suggestions(): Flow<List<DraftSuggestion>>
    suspend fun upsertSuggestion(s: DraftSuggestion)
    suspend fun deleteSuggestion(id: String)
}

interface FlashcardStore {
    fun flashcards(chId: String): List<FlashcardData>
    suspend fun saveFlashcards(chId: String, cards: List<FlashcardData>)
}
