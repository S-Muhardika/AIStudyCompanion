package com.ruangkerja.companion.network

import java.util.concurrent.atomic.AtomicInteger

/**
 * [PECAH, 22 Nov — Kelompok B audit SOLID] Rotasi key BYOK (allKeys/keyIdx/currentKey/rotateKey)
 * + rotasi model Gemini (MODELS/modelIdx/currentModel/rotateModel/resetModel). Tadinya properti
 * `private` di dalam GeminiService; dipisah supaya state rotasi punya kelas sendiri (SRP).
 * `modelIdx` adalah `val` dengan setter privat: state rotasi model hanya boleh diubah lewat
 * `rotateModel()`/`resetModel()`, tidak di-assign bebas dari luar.
 *
 * [27 Nov — langkah 2 audit penamaan] GeminiService sendiri sudah dipecah: pemakai kelas ini
 * sekarang GeminiDirectBackend (jalur langsung ke Gemini), sedangkan jalur ai-proxy pindah ke
 * AiProxyClient dan tidak memakai rotasi sama sekali. Isi kelas ini tidak berubah.
 *
 * [29 Nov — v2.2.71] Tidak lagi membaca SharedPreferences sama sekali: key diberikan lewat
 * konstruktor ([rawKeys]).
 */
internal class GeminiKeyModelRotation(rawKeys: String) {

    // [UBAH, 29 Nov — v2.2.71] Key HANYA datang dari konfigurasi BYOK (Settings > Lanjutan, saklar
    // aktif) lewat konstruktor. Dulu kelas ini juga membaca pref lama `gemini_api_key` sendiri, itu
    // yang bikin app tetap langsung ke Gemini walau saklar mati. Pref lama kini hanya dimigrasi
    // oleh AiSettingsStore.savedCustomConfig(). Boleh beberapa key dipisah koma (format pref lama).
    val allKeys: List<String> = rawKeys.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()

    private val keyIdx = AtomicInteger(0)
    fun currentKey(): String {
        val k = allKeys
        return if (k.isEmpty()) "" else k[keyIdx.get() % k.size]
    }
    fun rotateKey() { keyIdx.incrementAndGet() }

    // gemini-2.0-flash & gemini-2.0-flash-lite dihentikan Google per 1 Juni 2026 — fallback sekarang
    // ke gemini-2.5-flash-lite. Halaman deprecations Google (per Sep 2026) juga menyebut akses model
    // 2.5 dibatasi untuk pengguna yang sudah pernah memakainya, dan menyarankan 3.5 Flash-Lite buat
    // proyek baru — makanya gemini-3.5-flash-lite ditaruh PALING AKHIR sebagai cadangan (dicoba
    // otomatis kalau model di depannya 404/429/503; urutan utama tidak berubah).
    val MODELS = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-3.5-flash-lite")
    var modelIdx = 0
        private set
    fun currentModel() = MODELS[modelIdx.coerceIn(0, MODELS.size - 1)]
    fun rotateModel() { if (modelIdx < MODELS.size - 1) modelIdx++ }
    fun resetModel() { modelIdx = 0 }
}
