package com.ruangkerja.companion.network

import android.content.Context

/**
 * [PECAH, 21 Nov — Kelompok A audit SOLID] Penyimpanan preferensi AI (saklar Fitur Lanjutan,
 * konfigurasi BYOK provider/key/baseUrl/model, pilihan level thinking Diskusi) — TADINYA bagian
 * dari AiEngine sendiri (properti `advancedEnabled`/`chatThinkingLevel` + fungsi
 * `savedCustomConfig`/`saveCustomConfig`/`clearCustomConfig`/`hasSavedApiConfig`), dipisah ke
 * kelas sendiri ini murni biar AiEngine fokus ke ORKESTRASI pemanggilan AI (pilih backend mana,
 * fallback, streaming, dst — lihat AiEngine.run()/chatStream()), bukan lagi juga megang detail
 * baca/tulis SharedPreferences (SRP). Isi/urutan logic/nama key SharedPreferences DISALIN APA
 * ADANYA, nol ubahan perilaku.
 *
 * AiEngine TETAP mengekspos properti/fungsi publik dengan nama & signature PERSIS SAMA kayak
 * sebelumnya (`advancedEnabled`, `savedCustomConfig()`, `saveCustomConfig(...)`,
 * `clearCustomConfig()`, `chatThinkingLevel` — lihat AiEngine.kt), tinggal delegasi ke instance
 * kelas ini — jadi SettingsScreen.kt/AppViewModel.kt (pemanggil dari luar, lewat `vm.ai.xxx`)
 * TIDAK PERLU diubah SAMA SEKALI. [TIDAK DIUJI DI COMPILER] sama kayak seluruh ronde Kelompok A
 * — lihat CHANGELOG.
 */
class AiSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    // --- Fitur Lanjutan (saklar induk) ---
    // Belum pernah diatur → aktif HANYA kalau sudah ada konfigurasi API tersimpan, supaya pengguna
    // yang dulu sudah mengisi key sendiri tidak tiba-tiba kembali ke AI bawaan setelah update.
    // Dimatikan = konfigurasi API tetap TERSIMPAN tapi tidak dipakai (bukan dihapus).
    var advancedEnabled: Boolean
        get() = prefs.getBoolean("ai_advanced_enabled", hasSavedApiConfig())
        set(value) { prefs.edit().putBoolean("ai_advanced_enabled", value).apply() }

    private fun hasSavedApiConfig(): Boolean =
        !prefs.getString("ai_custom_key", "").isNullOrBlank() || !prefs.getString("gemini_api_key", "").isNullOrBlank()

    // --- Konfigurasi lanjutan (BYOK), disimpan manual oleh user lewat Settings ---
    /** Konfigurasi tersimpan APA ADANYA, terlepas dari saklar Fitur Lanjutan (dipakai buat mengisi form di Settings). */
    fun savedCustomConfig(): AiCustomConfig? {
        var key = prefs.getString("ai_custom_key", "") ?: ""
        var provider = AiProvider.fromId(prefs.getString("ai_custom_provider", null))
        if (key.isBlank()) {
            // Migrasi otomatis dari key Gemini manual yang sempat disimpan lewat alur
            // Settings versi sebelumnya, biar key yang udah dimasukkan nggak hilang.
            val legacy = prefs.getString("gemini_api_key", "") ?: ""
            if (legacy.isNotBlank()) {
                key = legacy; provider = AiProvider.GEMINI
                saveCustomConfig(provider, key, "", "")
            }
        }
        if (key.isBlank()) return null
        return AiCustomConfig(
            provider = provider,
            key = key,
            baseUrl = prefs.getString("ai_custom_base_url", "") ?: "",
            model = prefs.getString("ai_custom_model", "") ?: ""
        )
    }

    fun saveCustomConfig(provider: AiProvider, key: String, baseUrl: String, model: String) {
        prefs.edit()
            .putString("ai_custom_provider", provider.id)
            .putString("ai_custom_key", key.trim())
            .putString("ai_custom_base_url", baseUrl.trim())
            .putString("ai_custom_model", model.trim())
            .apply()
    }

    fun clearCustomConfig() {
        prefs.edit()
            .remove("ai_custom_provider").remove("ai_custom_key")
            .remove("ai_custom_base_url").remove("ai_custom_model")
            .remove("gemini_api_key")
            .apply()
    }

    // [BARU, 13 Nov — permintaan William: pilih level thinking Gemini di Diskusi] null =
    // "Default" (thinkingConfig TIDAK dikirim sama sekali, model pakai bawaannya sendiri).
    // Disimpan di SharedPreferences yang sama dengan konfigurasi lain di file ini, biar pilihan
    // user kepilih balik tiap buka app, bukan ke-reset tiap kali masuk Diskusi. Nilai yang
    // valid: null, "low", "medium", "high" — divalidasi/di-uppercase di GeminiDirectBackend pas
    // beneran dipakai, BUKAN di sini (di sini cuma penyimpanan mentah).
    var chatThinkingLevel: String?
        get() = prefs.getString("chat_thinking_level", null)
        set(value) { prefs.edit().putString("chat_thinking_level", value).apply() }

    // [BARU, 29 Nov — perbaikan Jina] API key Jina Reader (opsional) buat Impor dari URL. Terpisah dari
    // konfigurasi AI di atas: tidak ikut terhapus oleh clearCustomConfig(). Kosong = permintaan anonim.
    var jinaApiKey: String
        get() = prefs.getString("jina_api_key", "") ?: ""
        set(value) { prefs.edit().putString("jina_api_key", value.trim()).apply() }
}
