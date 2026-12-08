package com.ruangkerja.companion.network

import kotlinx.coroutines.flow.Flow

// ─────────────────────────────────────────────────────────────────────────
// [BARU, 2 Des — audit SOLID, DIP langkah 3] Antarmuka peran untuk `AiEngine`.
//
// Controller di `viewmodel/` tadinya bergantung pada kelas konkret `AiEngine` (membutuhkan `Context`,
// SharedPreferences, dan jaringan), sehingga tidak dapat diuji tanpa perangkat. Sekarang tiap controller
// menerima hanya peran AI yang dipakainya. `AiEngine` mengimplementasikan semuanya; perilakunya TIDAK
// berubah. Antarmuka `AiBackend` (satu penyedia) tidak berubah dan tetap berada di `AiEngine.kt`.
// ─────────────────────────────────────────────────────────────────────────

interface AiSummarizer {
    suspend fun summarize(text: String): String
}

interface AiChapterGenerator {
    suspend fun chaptersFromTopic(topic: String, count: Int?): String
    suspend fun chaptersFromText(text: String): String
}

/** Diskusi: satu balasan utuh (`chat`) atau mengalir (`chatStream`), dan tingkat berpikir pilihan pengguna. */
interface AiChatService {
    var chatThinkingLevel: String?
    /** [UBAH, 6 Des — v2.2.111] `userName`: nama depan pengguna yang sudah masuk (opsional), dipakai AI hanya bila wajar. */
    suspend fun chat(history: List<Pair<String, String>>, ctx: String?, userName: String? = null): String
    fun chatStream(history: List<Pair<String, String>>, ctx: String?, userName: String? = null): Flow<ChatStreamEvent>
}

interface AiEmbedder {
    suspend fun embed(texts: List<String>, taskType: String): List<List<Float>>
}

interface AiFlashcardGenerator {
    suspend fun flashcards(text: String): String
}

interface AiMindMapService {
    suspend fun mindMap(text: String): String
    suspend fun enrichMindMap(structure: String, maxLinks: Int): String
}

interface AiTextActions {
    suspend fun textAction(action: String, text: String): String
}

/** Pengaturan AI milik pengguna: saklar Fitur Lanjutan, konfigurasi BYOK, dan kunci Jina. */
interface AiSettings {
    var advancedEnabled: Boolean
    var jinaApiKey: String
    fun savedCustomConfig(): AiCustomConfig?
    fun saveCustomConfig(provider: AiProvider, key: String, baseUrl: String, model: String)
    fun clearCustomConfig()
}
