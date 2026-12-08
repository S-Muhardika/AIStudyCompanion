package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.ScheduleStore
import com.ruangkerja.companion.data.db.ScheduleEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// [BARU, 1 Des — DIP langkah 2] Bukti bahwa controller kini dapat diuji tanpa LocalStorage/berkas:
// ScheduleController hanya bergantung pada antarmuka ScheduleStore, jadi cukup diberi implementasi palsu.
class ScheduleControllerTest {

    private class FakeScheduleStore : ScheduleStore {
        val items = MutableStateFlow<List<ScheduleEntry>>(emptyList())
        override fun scheduleEntries(): Flow<List<ScheduleEntry>> = items
        override suspend fun insertScheduleEntry(s: ScheduleEntry) { items.value = items.value + s }
        override suspend fun updateScheduleEntry(s: ScheduleEntry) {
            items.value = items.value.map { if (it.id == s.id) s else it }
        }
        override suspend fun deleteScheduleEntry(id: String) { items.value = items.value.filter { it.id != id } }
    }

    private fun controller(store: ScheduleStore) =
        ScheduleController(store, CoroutineScope(Dispatchers.Unconfined))

    @Test
    fun `tambah jadwal memangkas teks dan menyimpannya`() = runBlocking {
        val store = FakeScheduleStore()
        controller(store).addScheduleEntry("  Kalkulus ", " 08:00 ", " 09:40 ", " R.201 ", setOf(1, 3)).join()
        val saved = store.items.value.single()
        assertEquals("Kalkulus", saved.title)
        assertEquals("08:00", saved.startTime)
        assertEquals("09:40", saved.endTime)
        assertEquals("R.201", saved.location)
        assertEquals(setOf(1, 3), saved.daysOfWeek)
    }

    @Test
    fun `tambah jadwal ditolak bila judul kosong atau hari kosong`() = runBlocking {
        val store = FakeScheduleStore()
        val c = controller(store)
        c.addScheduleEntry("   ", "08:00", "", "", setOf(1)).join()
        c.addScheduleEntry("Kalkulus", "08:00", "", "", emptySet()).join()
        assertTrue(store.items.value.isEmpty())
    }

    @Test
    fun `ubah dan hapus jadwal diteruskan ke penyimpanan`() = runBlocking {
        val store = FakeScheduleStore()
        val c = controller(store)
        c.addScheduleEntry("Fisika", "10:00", "", "", setOf(2)).join()
        val asli = store.items.value.single()
        c.updateScheduleEntry(asli.copy(title = "Fisika Dasar")).join()
        assertEquals("Fisika Dasar", store.items.value.single().title)
        c.deleteScheduleEntry(asli.id).join()
        assertTrue(store.items.value.isEmpty())
    }
}
