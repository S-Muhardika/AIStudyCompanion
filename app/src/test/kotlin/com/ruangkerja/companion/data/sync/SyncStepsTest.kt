package com.ruangkerja.companion.data.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock

/**
 * [BARU, 5 Des — audit SOLID OCP] Daftar langkah sinkron tidak boleh berubah diam-diam: urutannya mengikuti foreign
 * key di supabase/schema.sql, dan tiap entitas tombstone harus punya tepat satu langkah (bila tidak, tombstone entitas
 * itu dilewati tanpa kabar). Hanya deskriptor yang diuji; push dan pull butuh klien Supabase dan tidak bisa diuji unit.
 */
class SyncStepsTest {

    private val steps = syncSteps(mock<SyncLocalStore>(), mock<SyncMetaStore>())

    @Test
    fun `urutan langkah mengikuti foreign key`() {
        assertEquals(
            listOf(
                SyncEntity.WORKSPACE, SyncEntity.CHAPTER, SyncEntity.MATERIAL,
                SyncEntity.FLASHCARD_SET, SyncEntity.TASK, SyncEntity.DRAFT
            ),
            steps.map { it.entity }
        )
    }

    @Test
    fun `nama tabel dan kolom id sama dengan pemetaan tombstone lama`() {
        val byEntity = steps.associateBy { it.entity }
        assertEquals("workspaces" to "id", byEntity.getValue(SyncEntity.WORKSPACE).let { it.table to it.idColumn })
        assertEquals("chapters" to "id", byEntity.getValue(SyncEntity.CHAPTER).let { it.table to it.idColumn })
        assertEquals("materials" to "id", byEntity.getValue(SyncEntity.MATERIAL).let { it.table to it.idColumn })
        assertEquals("tasks" to "id", byEntity.getValue(SyncEntity.TASK).let { it.table to it.idColumn })
        assertEquals("drafts" to "id", byEntity.getValue(SyncEntity.DRAFT).let { it.table to it.idColumn })
        assertEquals("flashcard_sets" to "chapter_id", byEntity.getValue(SyncEntity.FLASHCARD_SET).let { it.table to it.idColumn })
    }

    @Test
    fun `tiap entitas punya tepat satu langkah`() {
        assertEquals(steps.size, steps.map { it.entity }.toSet().size)
        assertTrue(steps.map { it.table }.toSet().size == steps.size)
    }
}
