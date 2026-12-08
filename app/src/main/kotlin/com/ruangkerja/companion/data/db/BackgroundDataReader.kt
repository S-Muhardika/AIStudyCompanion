package com.ruangkerja.companion.data.db

import com.ruangkerja.companion.util.AppJson
import java.io.File

/**
 * [BARU, 4 Des — audit SOLID DIP, langkah 7] Pembaca BACA-SAJA untuk data yang dibutuhkan proses latar belakang tanpa
 * menyalakan seluruh graf data aplikasi (receiver alarm: `BootReceiver`, `DraftSuggestionCheckReceiver`). Dulu tiap
 * receiver mengetahui nama berkas JSON dan cara membacanya sendiri (cek `exists()`, `readText()`, dekode). Kini
 * pengetahuan itu satu tempat, di sini, dan receiver hanya meminta daftar data.
 *
 * Aturan yang sama dengan sebelumnya: berkas belum ada berarti daftar kosong; berkas ada tetapi rusak MELEMPAR
 * pengecualian (tiap pemanggil memutuskan sendiri akibatnya, seperti sebelumnya).
 *
 * Nama berkas harus sama dengan yang ditulis [LocalStorage]; `BackgroundDataReaderTest` menjaganya dengan menulis lewat
 * `LocalStorage` lalu membaca lewat pembaca ini.
 */
interface BackgroundDataReader {
    fun tasks(): List<Task>
    fun draftSuggestions(): List<DraftSuggestion>
    fun drafts(): List<Draft>
}

/** Implementasi berbasis berkas; `dir` adalah `context.filesDir`, direktori yang sama dengan [LocalStorage]. */
class FileBackgroundDataReader(private val dir: File) : BackgroundDataReader {

    override fun tasks(): List<Task> = readList("tasks.json") { AppJson.decodeFromString<List<Task>>(it) }

    override fun draftSuggestions(): List<DraftSuggestion> =
        readList("suggestions.json") { AppJson.decodeFromString<List<DraftSuggestion>>(it) }

    override fun drafts(): List<Draft> = readList("drafts.json") { AppJson.decodeFromString<List<Draft>>(it) }

    private fun <T> readList(fileName: String, decode: (String) -> List<T>): List<T> {
        val file = File(dir, fileName)
        if (!file.exists()) return emptyList()
        return decode(file.readText())
    }
}
