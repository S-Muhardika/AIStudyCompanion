package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.FlashcardStore
import com.ruangkerja.companion.data.db.Chapter
import com.ruangkerja.companion.data.db.FlashcardData
import com.ruangkerja.companion.network.AiException
import com.ruangkerja.companion.network.AiFailure
import com.ruangkerja.companion.network.AiFlashcardGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

// [BARU, 2 Des — DIP langkah 3] FlashcardController diuji dengan penyimpanan dan penghasil flashcard palsu:
// tanpa LocalStorage, tanpa jaringan, tanpa Context.
class FlashcardControllerTest {

    private class FakeFlashcardStore : FlashcardStore {
        val saved = mutableMapOf<String, List<FlashcardData>>()
        override fun flashcards(chId: String): List<FlashcardData> = saved[chId] ?: emptyList()
        override suspend fun saveFlashcards(chId: String, cards: List<FlashcardData>) { saved[chId] = cards }
    }

    private class FakeGenerator(private val result: () -> String) : AiFlashcardGenerator {
        var calls = 0
        override suspend fun flashcards(text: String): String { calls++; return result() }
    }

    private fun controller(store: FlashcardStore, generator: AiFlashcardGenerator, chapterId: String? = "bab-1") =
        FlashcardController(store, CoroutineScope(Dispatchers.Unconfined), generator) { chapterId }

    private val bab = Chapter(workspaceId = "ws-1", name = "Bab 1", summary = "Ringkasan bab")

    @Test
    fun `buat flashcard menambah kartu dan menyimpannya`() = runBlocking {
        val store = FakeFlashcardStore()
        val c = controller(store, FakeGenerator { """[{"front":"Apa itu X?","back":"Y"}]""" })
        c.generateFlashcards(bab).join()
        assertEquals(1, c.flashcards.value.size)
        assertEquals("Apa itu X?", c.flashcards.value.single().front)
        assertEquals(1, store.saved["bab-1"]?.size)
        assertFalse(c.flashcardsLoading.value)
        assertNull(c.flashcardsState.value.error)
    }

    @Test
    fun `bab tanpa ringkasan tidak memanggil AI`() = runBlocking {
        val generator = FakeGenerator { "[]" }
        val c = controller(FakeFlashcardStore(), generator)
        c.generateFlashcards(bab.copy(summary = null)).join()
        assertEquals(0, generator.calls)
        assertEquals(0, c.flashcards.value.size)
    }

    @Test
    fun `galat AI ditampilkan apa adanya`() = runBlocking {
        val c = controller(FakeFlashcardStore(), FakeGenerator { throw AiException(AiFailure.QUOTA, "Kuota habis.") })
        c.generateFlashcards(bab).join()
        assertEquals("Kuota habis.", c.flashcardsState.value.error)
        assertFalse(c.flashcardsLoading.value)
    }

    @Test
    fun `respons yang tidak dapat dibaca diganti kalimat baku`() = runBlocking {
        val c = controller(FakeFlashcardStore(), FakeGenerator { "bukan json" })
        c.generateFlashcards(bab).join()
        assertEquals("Respons AI tidak dapat dibaca. Coba lagi.", c.flashcardsState.value.error)
    }

    @Test
    fun `daftar kosong dari AI menjadi pesan galat`() = runBlocking {
        val c = controller(FakeFlashcardStore(), FakeGenerator { "[]" })
        c.generateFlashcards(bab).join()
        assertEquals("AI tidak menghasilkan flashcard apa pun. Coba lagi.", c.flashcardsState.value.error)
    }

    @Test
    fun `tambah dan hapus kartu manual disimpan ke penyimpanan`() = runBlocking {
        val store = FakeFlashcardStore()
        val c = controller(store, FakeGenerator { "[]" })
        c.addFlashcard("Depan", "Belakang")
        assertEquals(1, store.saved["bab-1"]?.size)
        c.deleteFlashcard(c.flashcards.value.single().id)
        assertEquals(0, store.saved["bab-1"]?.size)
    }
}
