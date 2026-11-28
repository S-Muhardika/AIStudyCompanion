package com.ruangkerja.companion.network

import android.content.Context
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
 * `context` hanya dipakai membaca SharedPreferences "app_prefs" (file yang sama dengan yang
 * dipakai AiProxyClient.deviceId()). Dua pegangan Kotlin ke file yang sama itu aman: Android
 * men-cache SharedPreferences per nama-file per proses, jadi penyimpanannya tetap satu.
 */
internal class GeminiKeyModelRotation(context: Context, private val overrideKey: String?) {

    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    // [UBAH, migrasi ke edge function] Dulu digabung sama BuildConfig.GEMINI_API_KEY (key
    // bawaan, dari local.properties). Key bawaan sekarang cuma ada di Supabase secrets, jadi
    // TIDAK ADA LAGI di client — allKeys sekarang murni buat jalur BYOK doang (overrideKey dari
    // Settings > Lanjutan, atau pref lama gemini_api_key). Kosong = nggak ada BYOK aktif =
    // AiEngine.defaultBackend() otomatis memakai AiProxyClient (ai-proxy).
    val allKeys: List<String>
        get() {
            if (!overrideKey.isNullOrBlank()) return listOf(overrideKey)
            val fromPrefs = prefs.getString("gemini_api_key", "") ?: ""
            return fromPrefs.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
        }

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
