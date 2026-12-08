package com.ruangkerja.companion.data.db

import android.content.Context
import com.ruangkerja.companion.util.AppJson
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File

/**
 * [BARU, 5 Des — audit fondasi data] Kegagalan menulis berkas dan penghapusan bertingkat yang berhenti di
 * kegagalan pertama. Kegagalan tulis disimulasikan dengan membuat DIREKTORI bernama "<berkas>.tmp": penulisan
 * sementara (writeAtomic) lalu gagal dengan galat I/O, tanpa bergantung pada izin berkas (berlaku juga bila tes
 * dijalankan sebagai root). Context di-mock seperti LocalStorageTest.
 */
class WriteFailureTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var dir: File

    @Before
    fun setUp() {
        dir = tempFolder.newFolder("filesDir")
        context = mock()
        whenever(context.filesDir).thenReturn(dir)
    }

    private fun blockWrites(filename: String) { assertTrue(File(dir, "$filename.tmp").mkdir()) }
    private fun unblockWrites(filename: String) { assertTrue(File(dir, "$filename.tmp").delete()) }

    @Test
    fun `saveChecked yang gagal dilaporkan, tidak melempar, dan berkas lama tetap utuh`() = runTest {
        val store = JsonFileStore(dir, AppJson)
        assertTrue(store.saveChecked("a.json", listOf(Workspace(id = "w1", name = "Satu"))))

        val got = mutableListOf<WriteFailure>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { store.failures.collect { got.add(it) } }
        blockWrites("a.json")

        assertFalse(store.saveChecked("a.json", listOf(Workspace(id = "w2", name = "Dua"))))
        assertEquals(1, got.size)
        assertEquals("a.json", got[0].filename)
        assertTrue("berkas lama tidak boleh rusak", File(dir, "a.json").readText().contains("Satu"))
        assertFalse(File(dir, "a.json").readText().contains("Dua"))
        job.cancel()
    }

    @Test
    fun `simpan flashcard yang gagal tidak melempar dan dilaporkan`() = runTest {
        val storage = LocalStorage(context)
        val got = mutableListOf<WriteFailure>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { storage.writeFailures.collect { got.add(it) } }
        blockWrites("flashcards.json")

        storage.saveFlashcards("c1", listOf(FlashcardData(front = "Q", back = "A")))

        assertEquals(1, got.size)
        assertEquals("flashcards.json", got[0].filename)
        job.cancel()
    }

    @Test
    fun `hapus Bab berhenti saat berkas Bab gagal ditulis, lalu tuntas setelah dicoba ulang`() = runTest {
        val storage = LocalStorage(context)
        storage.insertChapter(Chapter(id = "c1", workspaceId = "w1", name = "Bab 1"))
        storage.insertMaterial(Material(id = "m1", chapterId = "c1", content = "isi"))
        blockWrites("chapters.json")

        storage.deleteChapter("c1")

        // Anak (materi) sudah terhapus, induk (Bab) sengaja terakhir dan masih utuh di memori dan di disk.
        assertTrue(storage.materialsOnce("c1").isEmpty())
        assertNotNull(storage.chapter("c1"))
        assertTrue(File(dir, "chapters.json").readText().contains("c1"))

        unblockWrites("chapters.json")
        storage.deleteChapter("c1")

        assertNull(storage.chapter("c1"))
        assertFalse(File(dir, "chapters.json").readText().contains("c1"))
    }

    @Test
    fun `hapus Ruang Kerja berhenti saat berkas Ruang Kerja gagal ditulis, lalu tuntas setelah dicoba ulang`() = runTest {
        val storage = LocalStorage(context)
        storage.insertWorkspace(Workspace(id = "w1", name = "Ruang 1"))
        storage.insertChapter(Chapter(id = "c1", workspaceId = "w1", name = "Bab 1"))
        blockWrites("workspaces.json")

        storage.deleteWorkspace("w1")

        assertEquals("Bab (anak) sudah terhapus", 0, storage.chapterCount("w1"))
        assertEquals("Ruang Kerja (induk) tetap ada", listOf("w1"), storage.allWorkspacesOnce().map { it.id })

        unblockWrites("workspaces.json")
        storage.deleteWorkspace("w1")

        assertTrue(storage.allWorkspacesOnce().isEmpty())
        assertFalse(File(dir, "workspaces.json").readText().contains("w1"))
    }
}
