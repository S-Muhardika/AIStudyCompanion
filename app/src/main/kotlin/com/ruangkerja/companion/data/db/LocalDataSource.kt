package com.ruangkerja.companion.data.db

import kotlinx.coroutines.flow.Flow

/**
 * [BARU, 4 Des — audit SOLID DIP, langkah 6] Yang dibutuhkan `AppRepository` dari penyimpanan lokal: seluruh operasi baca,
 * tulis, dan hapus data per entity. `AppRepository` bergantung pada antarmuka ini, bukan pada kelas [LocalStorage]
 * (penyimpanan berkas JSON), sehingga aturan di repository (cap `updatedAt`, tombstone sinkron, `applyRemote*`) dapat
 * diuji dengan penyimpanan palsu di memori dan penyimpanan berkas bisa diganti tanpa menyentuh repository.
 *
 * Satu antarmuka, bukan satu per entity: `AppRepository` satu-satunya pemakai dan memang memakai semua anggotanya
 * (54 anggota, sudah dicocokkan satu per satu dengan `LocalStorage`). Peran per pemakai sudah ada di `data/RepositoryRoles.kt`. Perilaku tiap
 * anggota (urutan, gerbang `ready()`, penghapusan bertingkat) didokumentasikan di [LocalStorage].
 */
interface LocalDataSource {
    /** `true` setelah data "inti" (Ruang Kerja, Bab, Materi, Tugas, Draf, Jadwal) selesai dimuat. */
    val isReady: Flow<Boolean>

    /** Kegagalan menulis ke penyimpanan perangkat (disk penuh dan sejenisnya); lihat JsonFileStore.failures. */
    val writeFailures: Flow<WriteFailure>

    /** Menunggu SEMUA data selesai dimuat, termasuk flashcard, chunk, saran draf, dan Diskusi. */
    suspend fun awaitFullyLoaded()

    // Snapshot seluruh data lintas Ruang Kerja (Ekspor dan Sinkronisasi)
    fun allWorkspacesOnce(): List<Workspace>
    fun allChaptersOnce(): List<Chapter>
    fun allMaterialsOnce(): List<Material>
    fun allTasksOnce(): List<Task>
    fun allFlashcardSetsOnce(): Map<String, List<FlashcardData>>

    // Workspace
    fun workspacesFlow(): Flow<List<Workspace>>
    suspend fun insertWorkspace(w: Workspace)
    suspend fun deleteWorkspace(id: String)

    // Chapter
    fun allChaptersFlow(): Flow<List<Chapter>>
    fun chaptersFlow(wsId: String): Flow<List<Chapter>>
    suspend fun chapter(id: String): Chapter?
    suspend fun insertChapter(c: Chapter)
    suspend fun updateChapter(c: Chapter)
    suspend fun deleteChapter(id: String)
    suspend fun chapterCount(wsId: String): Int

    // Material
    fun allMaterialsFlow(): Flow<List<Material>>
    fun materialsFlow(chId: String): Flow<List<Material>>
    suspend fun materialsOnce(chId: String): List<Material>
    suspend fun insertMaterial(m: Material)
    suspend fun updateMaterial(m: Material)
    suspend fun deleteMaterial(id: String)

    // Chunk
    fun chunksForChapter(chId: String): List<MaterialChunk>
    suspend fun replaceChunksForMaterial(materialId: String, newChunks: List<MaterialChunk>)

    // Diskusi
    fun chatThreadsFlow(chId: String): Flow<List<ChatThread>>
    suspend fun chatThreadsOnce(chId: String): List<ChatThread>
    suspend fun insertChatThread(t: ChatThread)
    suspend fun touchChatThread(id: String, updatedAt: Long)
    suspend fun deleteChatThread(id: String)
    fun chatMessagesFlow(threadId: String): Flow<List<ChatMsg>>
    suspend fun chatMessagesOnce(threadId: String): List<ChatMsg>
    suspend fun insertChatMessage(m: ChatMsg)
    suspend fun updateChatMessage(m: ChatMsg, persist: Boolean = true)

    // Task
    fun tasksFlow(): Flow<List<Task>>
    suspend fun insertTask(t: Task)
    suspend fun updateTask(t: Task)
    suspend fun deleteTask(id: String)

    // ScheduleEntry
    fun scheduleEntriesFlow(): Flow<List<ScheduleEntry>>
    suspend fun insertScheduleEntry(s: ScheduleEntry)
    suspend fun updateScheduleEntry(s: ScheduleEntry)
    suspend fun deleteScheduleEntry(id: String)

    // Draft
    fun draftsFlow(): Flow<List<Draft>>
    suspend fun insertDraft(d: Draft)
    suspend fun updateDraft(d: Draft)
    suspend fun deleteDraft(id: String)

    // DraftSuggestion
    fun suggestionsFlow(): Flow<List<DraftSuggestion>>
    suspend fun insertSuggestion(s: DraftSuggestion)
    suspend fun updateSuggestion(s: DraftSuggestion)
    suspend fun deleteSuggestion(id: String)

    // Flashcard
    fun flashcardsOnce(chId: String): List<FlashcardData>
    suspend fun saveFlashcards(chId: String, cards: List<FlashcardData>)

    /** Membersihkan SEMUA data lokal (hanya untuk pindah akun); tidak mencatat tombstone. */
    suspend fun wipeAllLocalData()
}
