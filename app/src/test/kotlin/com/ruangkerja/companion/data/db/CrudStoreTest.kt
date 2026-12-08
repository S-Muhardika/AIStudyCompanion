package com.ruangkerja.companion.data.db

import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * [BARU, 5 Des — audit SOLID OCP] Perilaku CrudStore: tiap operasi harus sama dengan kode salin-tempel lama di
 * LocalStorage (hapus duplikat id hanya pada insertReplacing, upsert menambah bila belum ada, berkas ditulis lebih dulu
 * lalu memori, kegagalan tulis tidak membatalkan pembaruan memori). Penulis berkas diganti catatan sederhana.
 */
class CrudStoreTest {

    private lateinit var state: MutableStateFlow<List<Workspace>>
    private val writes = mutableListOf<List<Workspace>>()
    private val stateSeenAtWrite = mutableListOf<List<Workspace>>()
    private var writeResult = true
    private lateinit var store: CrudStore<Workspace>

    private fun ws(id: String, name: String = id) = Workspace(id = id, name = name)

    @Before
    fun setUp() {
        state = MutableStateFlow(listOf(ws("a", "Lama A"), ws("b", "Lama B")))
        writes.clear(); stateSeenAtWrite.clear(); writeResult = true
        store = CrudStore(state, { it.id }) { list ->
            stateSeenAtWrite += state.value
            writes += list
            writeResult
        }
    }

    @Test
    fun `insertReplacing membuang id yang sama lalu menambah di akhir`() {
        store.insertReplacing(ws("a", "Baru A"))
        assertEquals(listOf("b", "a"), state.value.map { it.id })
        assertEquals("Baru A", state.value.last().name)
    }

    @Test
    fun `append menambah di akhir tanpa memeriksa id`() {
        store.append(ws("a", "Dobel"))
        assertEquals(listOf("a", "b", "a"), state.value.map { it.id })
    }

    @Test
    fun `replace mengganti hanya id yang cocok dan tidak menambah bila tidak ada`() {
        store.replace(ws("b", "Baru B"))
        assertEquals(listOf("Lama A", "Baru B"), state.value.map { it.name })
        store.replace(ws("zzz"))
        assertEquals(2, state.value.size)
    }

    @Test
    fun `update menerapkan transform hanya pada id yang cocok`() {
        store.update("a") { it.copy(name = "Diubah") }
        assertEquals(listOf("Diubah", "Lama B"), state.value.map { it.name })
    }

    @Test
    fun `upsert mengganti bila ada dan menambah bila belum ada`() {
        store.upsert(ws("a", "Baru A"))
        assertEquals(listOf("Baru A", "Lama B"), state.value.map { it.name })
        store.upsert(ws("c"))
        assertEquals(listOf("a", "b", "c"), state.value.map { it.id })
    }

    @Test
    fun `upsert dengan persist false hanya mengubah memori`() {
        store.upsert(ws("a", "Streaming"), persist = false)
        assertTrue("berkas tidak boleh ditulis", writes.isEmpty())
        assertEquals("Streaming", state.value.first().name)
    }

    @Test
    fun `remove membuang id yang cocok`() {
        store.remove("a")
        assertEquals(listOf("b"), state.value.map { it.id })
    }

    @Test
    fun `replaceAll mengganti seluruh isi`() {
        store.replaceAll(listOf(ws("x")))
        assertEquals(listOf("x"), state.value.map { it.id })
        assertEquals(listOf(listOf("x")), writes.map { l -> l.map { it.id } })
    }

    @Test
    fun `berkas ditulis lebih dulu, memori sesudahnya`() {
        store.append(ws("c"))
        assertEquals("saat menulis, memori masih daftar lama", listOf("a", "b"), stateSeenAtWrite.single().map { it.id })
        assertEquals(listOf("a", "b", "c"), writes.single().map { it.id })
        assertEquals(listOf("a", "b", "c"), state.value.map { it.id })
    }

    @Test
    fun `kegagalan menulis tidak membatalkan pembaruan memori`() {
        writeResult = false
        store.remove("a")
        assertEquals(listOf("b"), state.value.map { it.id })
    }

    @Test
    fun `clear mengosongkan memori lebih dulu lalu menulis daftar kosong`() {
        store.clear()
        assertTrue(state.value.isEmpty())
        assertTrue(writes.single().isEmpty())
        assertTrue("saat menulis, memori sudah kosong", stateSeenAtWrite.single().isEmpty())
    }
}
