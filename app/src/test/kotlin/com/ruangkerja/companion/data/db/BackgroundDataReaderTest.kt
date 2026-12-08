package com.ruangkerja.companion.data.db

import android.content.Context
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File

/**
 * [BARU, 4 Des — audit SOLID DIP, langkah 7] Menjaga dua hal pada [FileBackgroundDataReader]: nama berkasnya sama dengan
 * yang ditulis [LocalStorage] (jadi receiver alarm tidak diam-diam membaca berkas yang salah), dan aturan berkas
 * belum ada = daftar kosong, berkas rusak = pengecualian. Context di-mock seperti `LocalStorageTest`.
 *
 * CATATAN JUJUR: ditulis tanpa compiler; jalankan `./gradlew test` untuk memastikan.
 */
class BackgroundDataReaderTest {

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

    @Test
    fun `berkas belum ada menghasilkan daftar kosong`() {
        val reader = FileBackgroundDataReader(dir)
        assertTrue(reader.tasks().isEmpty())
        assertTrue(reader.draftSuggestions().isEmpty())
        assertTrue(reader.drafts().isEmpty())
    }

    @Test
    fun `data yang ditulis LocalStorage terbaca oleh pembaca`() = runTest {
        val storage = LocalStorage(context)
        val task = Task(title = "Tugas A", reminderEnabled = true)
        val draft = Draft(title = "Draf A", content = "Isi")
        val suggestion = DraftSuggestion(
            id = "s1", draftId = draft.id, draftTitleSnapshot = "Draf A",
            workspaceId = "w1", workspaceNameSnapshot = "Ruang", confidence = "HIGH", status = "PENDING"
        )
        storage.insertTask(task)
        storage.insertDraft(draft)
        storage.insertSuggestion(suggestion)

        val reader = FileBackgroundDataReader(dir)
        assertEquals(listOf(task.id), reader.tasks().map { it.id })
        assertEquals(listOf(draft.id), reader.drafts().map { it.id })
        assertEquals(listOf("s1"), reader.draftSuggestions().map { it.id })
        assertEquals("PENDING", reader.draftSuggestions().single().status)
    }

    @Test
    fun `berkas rusak melempar pengecualian`() {
        File(dir, "tasks.json").writeText("bukan json")
        assertThrows(Exception::class.java) { FileBackgroundDataReader(dir).tasks() }
    }
}
