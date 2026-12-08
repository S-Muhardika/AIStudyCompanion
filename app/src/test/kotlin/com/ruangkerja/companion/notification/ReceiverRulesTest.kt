package com.ruangkerja.companion.notification

import com.ruangkerja.companion.data.db.Draft
import com.ruangkerja.companion.data.db.DraftSuggestion
import com.ruangkerja.companion.data.db.Task
import com.ruangkerja.companion.util.DRAFT_DORMANT_MS
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [BARU, 4 Des — audit SOLID DIP, langkah 7] Mengunci aturan keputusan receiver alarm (ReceiverRules.kt) tanpa Android.
 * Aturan "saran layak diberi notifikasi" punya riwayat perbaikan (masukan 17 Okt: jangan menagih draf yang baru disimpan
 * atau sedang ditunda), jadi tiap cabangnya diuji.
 *
 * CATATAN JUJUR: ditulis tanpa compiler; jalankan `./gradlew test` untuk memastikan.
 */
class ReceiverRulesTest {

    private val now = 100L * 24 * 60 * 60 * 1000L

    private fun suggestion(id: String, draftId: String, status: String = "PENDING") = DraftSuggestion(
        id = id, draftId = draftId, draftTitleSnapshot = "J", workspaceId = "w", workspaceNameSnapshot = "W",
        confidence = "HIGH", status = status
    )

    private fun draft(id: String, updatedAt: Long, snoozedUntil: Long = 0L) =
        Draft(id = id, title = "J", content = "C", createdAt = updatedAt, updatedAt = updatedAt, snoozedMatchUntil = snoozedUntil)

    @Test
    fun `tasksToRearm hanya tugas dengan pengingat aktif dan belum selesai`() {
        val aktif = Task(id = "a", title = "A", reminderEnabled = true, status = 0)
        val berjalan = Task(id = "b", title = "B", reminderEnabled = true, status = 1)
        val selesai = Task(id = "c", title = "C", reminderEnabled = true, status = 2)
        val tanpaPengingat = Task(id = "d", title = "D", reminderEnabled = false, status = 0)
        val hasil = tasksToRearm(listOf(aktif, berjalan, selesai, tanpaPengingat))
        assertEquals(listOf("a", "b"), hasil.map { it.id })
    }

    @Test
    fun `unresolvedSuggestions hanya PENDING SEEN dan SNOOZED`() {
        val semua = listOf("PENDING", "SEEN", "SNOOZED", "ACCEPTED", "DISMISSED", "RESOLVED")
            .mapIndexed { i, status -> suggestion("s$i", "d$i", status) }
        assertEquals(listOf("PENDING", "SEEN", "SNOOZED"), unresolvedSuggestions(semua).map { it.status })
    }

    @Test
    fun `saran dengan draf yang sudah didiamkan lama dihitung layak`() {
        val hasil = countEligibleSuggestions(
            listOf(suggestion("s1", "d1")), listOf(draft("d1", updatedAt = now - DRAFT_DORMANT_MS - 1)), now
        )
        assertEquals(1, hasil)
    }

    @Test
    fun `batas tepat DRAFT_DORMANT_MS masih dihitung layak`() {
        val hasil = countEligibleSuggestions(
            listOf(suggestion("s1", "d1")), listOf(draft("d1", updatedAt = now - DRAFT_DORMANT_MS)), now
        )
        assertEquals(1, hasil)
    }

    @Test
    fun `draf yang baru disimpan tidak dihitung`() {
        val hasil = countEligibleSuggestions(
            listOf(suggestion("s1", "d1")), listOf(draft("d1", updatedAt = now - 1000L)), now
        )
        assertEquals(0, hasil)
    }

    @Test
    fun `draf yang sedang ditunda tidak dihitung, setelah tunda habis dihitung lagi`() {
        val lama = now - DRAFT_DORMANT_MS - 1
        val sedangDitunda = countEligibleSuggestions(
            listOf(suggestion("s1", "d1")), listOf(draft("d1", lama, snoozedUntil = now + 1000L)), now
        )
        val tundaHabis = countEligibleSuggestions(
            listOf(suggestion("s1", "d1")), listOf(draft("d1", lama, snoozedUntil = now - 1L)), now
        )
        assertEquals(0, sedangDitunda)
        assertEquals(1, tundaHabis)
    }

    @Test
    fun `saran tanpa draf sumbernya tidak dihitung`() {
        val hasil = countEligibleSuggestions(listOf(suggestion("s1", "hilang")), emptyList(), now)
        assertEquals(0, hasil)
    }
}
