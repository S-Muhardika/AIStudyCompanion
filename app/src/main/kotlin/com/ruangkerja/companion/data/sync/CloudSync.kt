package com.ruangkerja.companion.data.sync

import com.ruangkerja.companion.data.db.Chapter
import com.ruangkerja.companion.data.db.Draft
import com.ruangkerja.companion.data.db.FlashcardData
import com.ruangkerja.companion.data.db.Material
import com.ruangkerja.companion.data.db.Task
import com.ruangkerja.companion.data.db.Workspace
import kotlinx.coroutines.flow.Flow
import java.io.File

// ─────────────────────────────────────────────────────────────────────────
// [BARU, 2 Des — audit SOLID, DIP langkah 3] Kontrak sinkronisasi cloud.
//
//  - `CloudSync`      : apa yang dibutuhkan pemakai sinkron (AccountSyncController): sinkron dan pindah akun.
//  - `SyncLocalStore` : apa yang dibutuhkan SyncManager dari data lokal (dibaca untuk push, ditulis saat pull).
//
// `SyncManager` mengimplementasikan `CloudSync` dan bergantung pada `SyncLocalStore` + `SyncMetaStore`;
// `AppRepository` mengimplementasikan `SyncLocalStore`. Perilaku tidak berubah. Yang BELUM diabstraksi:
// sisi jarak jauh (`SupabaseAuthManager` dan klien Postgrest dipakai langsung oleh SyncManager).
// ─────────────────────────────────────────────────────────────────────────

/** Hasil satu siklus sinkron. (Dulu bersarang di `SyncManager`.) */
sealed class SyncResult {
    data class Success(val syncedAt: Long) : SyncResult()
    data class Failure(val message: String) : SyncResult()
    // Akun yang sedang login BEDA dari akun yang terakhir disinkron di HP ini — push/pull TIDAK dijalankan.
    // `previousEmail` hanya untuk ditampilkan ke pengguna.
    data class AccountMismatch(val previousEmail: String?) : SyncResult()
}

interface CloudSync {
    suspend fun syncNow(): SyncResult
    suspend fun switchAccountAndPullFresh(filesDir: File): SyncResult

    /**
     * [BARU, 7 Des — v2.2.116, hapus akun] Menghapus AKUN di server beserta seluruh datanya (fungsi server
     * `delete_my_account`), lalu mereset catatan sinkron di perangkat dan keluar. Data lokal di HP TIDAK disentuh.
     * Gagal di server = tidak ada yang berubah (akun tetap masuk, catatan sinkron tetap).
     */
    suspend fun deleteAccount(): Result<Unit>
}

interface SyncLocalStore {
    suspend fun awaitFullyReady()

    // Dibaca untuk push.
    fun allWorkspacesOnce(): List<Workspace>
    fun allChaptersOnce(): List<Chapter>
    fun allMaterialsOnce(): List<Material>
    fun allTasksOnce(): List<Task>
    fun allFlashcardSetsOnce(): Map<String, List<FlashcardData>>
    fun drafts(): Flow<List<Draft>>

    // Ditulis saat pull (tanpa stempel updatedAt baru dan tanpa tombstone).
    suspend fun applyRemoteUpsertWorkspace(w: Workspace)
    suspend fun applyRemoteDeleteWorkspace(id: String)
    suspend fun applyRemoteUpsertChapter(c: Chapter)
    suspend fun applyRemoteDeleteChapter(id: String)
    suspend fun applyRemoteUpsertMaterial(m: Material)
    suspend fun applyRemoteDeleteMaterial(id: String)
    suspend fun applyRemoteUpsertTask(remote: Task)
    suspend fun applyRemoteDeleteTask(id: String)
    suspend fun applyRemoteUpsertDraft(remote: Draft)
    suspend fun applyRemoteDeleteDraft(id: String)
    suspend fun applyRemoteUpsertFlashcardSet(chId: String, cards: List<FlashcardData>, remoteUpdatedAt: Long)
    suspend fun unlinkDanglingTaskWorkspaceRefs()

    // Pindah akun.
    suspend fun writeLocalBackup(filesDir: File, previousAccountEmail: String?): File
    suspend fun wipeAllLocalDataForAccountSwitch()
}
