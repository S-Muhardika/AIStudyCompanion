package com.ruangkerja.companion.data.sync

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.flow.first
import com.ruangkerja.companion.data.db.Chapter
import com.ruangkerja.companion.data.db.Draft
import com.ruangkerja.companion.data.db.Material
import com.ruangkerja.companion.data.db.Task
import com.ruangkerja.companion.data.db.Workspace

// ─────────────────────────────────────────────────────────────────────────
// [BARU, 5 Des — audit SOLID OCP] Daftar langkah sinkron per entitas.
//
// Dulu SyncManager punya satu fungsi push dan satu fungsi pull per entitas (11 fungsi hampir identik) ditambah
// `tableAndIdColumnFor`, dan `syncNow()` memanggil semuanya satu per satu. Menambah entitas berarti mengubah empat
// tempat di SyncManager. Kini tiap entitas adalah satu [SyncStep] di [syncSteps]; `SyncManager` hanya mengulang
// daftar itu, jadi entitas baru cukup menambah satu elemen daftar (dan satu `applyRemote...` di SyncLocalStore).
//
// Isi push/pull disalin apa adanya dari SyncManager lama, termasuk catatan di tiap bagian. URUTAN daftar sama dengan
// urutan lama dan MENGIKUTI foreign key di supabase/schema.sql: Ruang Kerja, Bab, Materi, flashcard (butuh Bab-nya
// sudah ada di server), Tugas, Draf.
// ─────────────────────────────────────────────────────────────────────────

/** Satu entitas yang disinkronkan: tabel Postgres-nya, kolom id untuk tombstone, serta push dan pull-nya. */
internal interface SyncStep {
    /** Penanda tombstone ([SyncEntity]). */
    val entity: String
    val table: String
    /** Kolom kunci tabel; dipakai saat menulis tombstone. */
    val idColumn: String
    suspend fun push(client: SupabaseClient, userId: String, watermark: Long, meta: SyncMeta)
    suspend fun pull(client: SupabaseClient, watermark: Long)
}

/**
 * Bentuk standar (semua entitas selain flashcard).
 *
 * PUSH: ambil semua baris lokal, saring yang updatedAt > watermark (berarti "berubah sejak sync terakhir"), upsert ke
 * Supabase. Kalau kosong, skip request sama sekali (hemat 1 round-trip).
 *
 * PULL: ambil baris remote dengan updated_at > watermark (RLS server otomatis membatasi ke baris milik user yang
 * login, TANPA perlu filter user_id manual di sini). Baris ber-deleted_at -> hapus BENERAN di lokal ([applyDelete]).
 * Baris normal -> terapkan ke lokal ([applyUpsert]). SEMUA lewat applyRemoteXxx, BUKAN insertX/updateX/deleteX biasa
 * — lihat catatan panjang soal ini di AppRepository.kt.
 */
internal inline fun <L : Any, reified R : Any> standardSyncStep(
    entityName: String,
    tableName: String,
    noinline readLocal: suspend () -> List<L>,
    noinline updatedAtOf: (L) -> Long,
    noinline toRemote: (L, String) -> R,
    noinline remoteId: (R) -> String,
    noinline remoteDeletedAt: (R) -> Long?,
    noinline toLocal: (R) -> L,
    noinline applyUpsert: suspend (L) -> Unit,
    noinline applyDelete: suspend (String) -> Unit
): SyncStep = object : SyncStep {
    override val entity: String = entityName
    override val table: String = tableName
    override val idColumn: String = "id"

    override suspend fun push(client: SupabaseClient, userId: String, watermark: Long, meta: SyncMeta) {
        val dirty = readLocal().filter { updatedAtOf(it) > watermark }
        if (dirty.isNotEmpty()) client.from(tableName).upsert(dirty.map { toRemote(it, userId) })
    }

    override suspend fun pull(client: SupabaseClient, watermark: Long) {
        val remote = client.from(tableName).select { filter { gt("updated_at", watermark) } }.decodeList<R>()
        for (r in remote) {
            if (remoteDeletedAt(r) != null) applyDelete(remoteId(r)) else applyUpsert(toLocal(r))
        }
    }
}

/**
 * Flashcard — beda pola dari yang lain: FlashcardData/LocalStorage nggak punya field updatedAt sama sekali, jadi
 * "kapan terakhir berubah" dilacak MANUAL lewat SyncMeta.flashcardSetUpdatedAt (lihat AppRepository.saveFlashcards).
 * Chapter yang punya flashcard tapi BELUM PERNAH tercatat di situ (data lama dari SEBELUM fitur sync ini ada) tetap
 * ikut di-push pas sinkronisasi PERTAMA — treated sebagai "pasti perlu di-push", bukan di-skip diam-diam.
 */
internal class FlashcardSyncStep(
    private val repo: SyncLocalStore,
    private val syncMeta: SyncMetaStore
) : SyncStep {
    override val entity: String = SyncEntity.FLASHCARD_SET
    override val table: String = "flashcard_sets"
    override val idColumn: String = "chapter_id" // PK-nya chapter_id, bukan id

    override suspend fun push(client: SupabaseClient, userId: String, watermark: Long, meta: SyncMeta) {
        val allSets = repo.allFlashcardSetsOnce()
        if (allSets.isEmpty()) return
        // [FIX] chapterId yang udah gak ada lagi di repo.allChaptersOnce() = flashcard "yatim" —
        // LocalStorage.deleteChapter()/deleteWorkspace() (versi SEBELUM diperbaiki) gak nyentuh
        // _flashcardMap sama sekali pas chapter-nya dihapus, jadi entrinya nyangkut nunjuk ke
        // chapter_id yang udah nggak eksis di mana pun. Kalau ini ikut dipush, foreign key
        // flashcard_sets_chapter_id_fkey NOLAK (chapter_id-nya emang beneran nggak ada, di lokal
        // maupun di server) — makanya di-skip di sini, bukan cuma dicek watermark-nya doang.
        val validChapterIds = repo.allChaptersOnce().map { it.id }.toSet()
        val toPush = mutableListOf<RemoteFlashcardSet>()
        for ((chapterId, cards) in allSets) {
            if (chapterId !in validChapterIds) continue // yatim, chapter-nya udah nggak ada -> percuma dipush
            val known = meta.flashcardSetUpdatedAt[chapterId]
            if (known != null && known <= watermark) continue // udah disinkron, gak ada perubahan baru
            val stamp = known ?: System.currentTimeMillis()
            toPush += RemoteFlashcardSet(chapterId = chapterId, userId = userId, cards = cards, updatedAt = stamp)
            if (known == null) syncMeta.touchFlashcardSet(chapterId, stamp) // mulai tracking dari sekarang
        }
        if (toPush.isNotEmpty()) client.from("flashcard_sets").upsert(toPush)
    }

    override suspend fun pull(client: SupabaseClient, watermark: Long) {
        val remote = client.from("flashcard_sets").select { filter { gt("updated_at", watermark) } }.decodeList<RemoteFlashcardSet>()
        for (r in remote) {
            // Nggak ada "hapus satu flashcard set" tersendiri di LocalStorage — chapter yang jadi
            // induknya juga bakal ke-pull sebagai deleted lewat pull Bab (device asal
            // yang hapus SUDAH nyatet tombstone buat KEDUANYA, lihat AppRepository.deleteChapter).
            // Di sini cukup kosongkan isinya biar konsisten, bukan ninggalin data basi.
            val cards = if (r.deletedAt != null) emptyList() else r.cards
            repo.applyRemoteUpsertFlashcardSet(r.chapterId, cards, r.updatedAt)
        }
    }
}

/** Daftar langkah sinkron, dalam urutan push dan pull. Menambah entitas = menambah satu elemen di sini. */
internal fun syncSteps(repo: SyncLocalStore, syncMeta: SyncMetaStore): List<SyncStep> = listOf(
    standardSyncStep<Workspace, RemoteWorkspace>(
        entityName = SyncEntity.WORKSPACE, tableName = "workspaces",
        readLocal = { repo.allWorkspacesOnce() }, updatedAtOf = { it.updatedAt },
        toRemote = { l, userId -> l.toRemote(userId) }, remoteId = { it.id }, remoteDeletedAt = { it.deletedAt },
        toLocal = { it.toLocal() }, applyUpsert = { repo.applyRemoteUpsertWorkspace(it) },
        applyDelete = { repo.applyRemoteDeleteWorkspace(it) }
    ),
    standardSyncStep<Chapter, RemoteChapter>(
        entityName = SyncEntity.CHAPTER, tableName = "chapters",
        readLocal = { repo.allChaptersOnce() }, updatedAtOf = { it.updatedAt },
        toRemote = { l, userId -> l.toRemote(userId) }, remoteId = { it.id }, remoteDeletedAt = { it.deletedAt },
        toLocal = { it.toLocal() }, applyUpsert = { repo.applyRemoteUpsertChapter(it) },
        applyDelete = { repo.applyRemoteDeleteChapter(it) }
    ),
    standardSyncStep<Material, RemoteMaterial>(
        entityName = SyncEntity.MATERIAL, tableName = "materials",
        readLocal = { repo.allMaterialsOnce() }, updatedAtOf = { it.updatedAt },
        toRemote = { l, userId -> l.toRemote(userId) }, remoteId = { it.id }, remoteDeletedAt = { it.deletedAt },
        toLocal = { it.toLocal() }, applyUpsert = { repo.applyRemoteUpsertMaterial(it) },
        applyDelete = { repo.applyRemoteDeleteMaterial(it) }
    ),
    FlashcardSyncStep(repo, syncMeta),
    standardSyncStep<Task, RemoteTask>(
        entityName = SyncEntity.TASK, tableName = "tasks",
        readLocal = { repo.allTasksOnce() }, updatedAtOf = { it.updatedAt },
        toRemote = { l, userId -> l.toRemote(userId) }, remoteId = { it.id }, remoteDeletedAt = { it.deletedAt },
        toLocal = { it.toLocal() }, applyUpsert = { repo.applyRemoteUpsertTask(it) },
        applyDelete = { repo.applyRemoteDeleteTask(it) }
    ),
    standardSyncStep<Draft, RemoteDraft>(
        entityName = SyncEntity.DRAFT, tableName = "drafts",
        readLocal = { repo.drafts().first() }, updatedAtOf = { it.updatedAt },
        toRemote = { l, userId -> l.toRemote(userId) }, remoteId = { it.id }, remoteDeletedAt = { it.deletedAt },
        toLocal = { it.toLocal() }, applyUpsert = { repo.applyRemoteUpsertDraft(it) },
        applyDelete = { repo.applyRemoteDeleteDraft(it) }
    )
)
