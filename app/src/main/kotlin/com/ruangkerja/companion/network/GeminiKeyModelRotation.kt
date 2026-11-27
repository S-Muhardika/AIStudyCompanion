package com.ruangkerja.companion.network

import android.content.Context
import java.util.concurrent.atomic.AtomicInteger

/**
 * [PECAH, 22 Nov — Kelompok B audit SOLID] Rotasi key BYOK (allKeys/keyIdx/currentKey/rotateKey)
 * + rotasi model Gemini (MODELS/modelIdx/currentModel/rotateModel/resetModel) — TADINYA properti
 * `private` langsung di dalam GeminiService sendiri, dipisah ke kelas sendiri ini murni biar
 * GeminiService fokus ke TRANSPORT (panggil edge-proxy/Gemini langsung) + aturan bisnis kecil
 * (gating thinkingLevel, mapping error), bukan lagi juga megang STATE rotasi (SRP). Ini bagian
 * PERTAMA dari rekomendasi Kelompok B item #6 audit SOLID ("pisah transport dari business-logic
 * kecilnya; rotasi key/model jadi state holder sendiri") — bagian KEDUA (pisah transport vs
 * business-rule di GeminiService sendiri) SENGAJA BELUM dikerjakan ronde ini, ditunda ronde
 * terpisah karena lebih berisiko (fungsi error-mapping `edgeFailure()`/`geminiError()` dipakai
 * silang oleh jalur edge-proxy & jalur langsung-ke-Gemini, butuh fokus sendiri — konsisten dengan
 * rekomendasi audit "Kelompok B dikerjakan 1 file per ronde", bukan disapu sekaligus).
 *
 * Isi/urutan logic DISALIN APA ADANYA dari GeminiService.kt, nol ubahan perilaku — GeminiService
 * tetap punya properti/fungsi privat dengan nama PERSIS SAMA (`allKeys`, `currentKey()`,
 * `rotateKey()`, `MODELS`, `modelIdx`, `currentModel()`, `rotateModel()`), tinggal didelegasikan
 * ke satu instance kelas ini (`rotation`) — jadi badan `call()`/`embed()`/`chatStream()` di
 * GeminiService.kt TIDAK PERLU diubah SAMA SEKALI, kecuali SATU titik (`modelIdx = 0` lama di
 * dalam `call()`) yang diganti jadi `resetModel()`: `modelIdx` di sini sekarang `val` dengan
 * setter privat (bukan `var` bebas-assign seperti sebelumnya) — assignment langsung dari luar
 * kelas ini jadi tidak legal lagi, yang justru SENGAJA (state rotasi model seharusnya cuma
 * diubah lewat `rotateModel()`/`resetModel()`, bukan di-assign bebas dari luar — perbaikan
 * encapsulation kecil yang nempel gratis di refactor ini, nol perubahan perilaku: hasil akhirnya
 * sama persis, cuma titik mana yang boleh mengubahnya yang lebih terkontrol sekarang).
 *
 * `context` di constructor HANYA dipakai buat satu hal: baca SharedPreferences "app_prefs"
 * (nama file sama yang GeminiService sendiri juga pakai buat `deviceId()` — dua instance
 * `getSharedPreferences("app_prefs", ...)` di dua kelas terpisah ini AMAN & BUKAN duplikasi
 * data, karena Android men-cache SharedPreferences per nama-file per proses: keduanya memang
 * menunjuk ke penyimpanan fisik yang SAMA, cuma dua pegangan Kotlin yang berbeda).
 */
internal class GeminiKeyModelRotation(context: Context, private val overrideKey: String?) {

    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    // [UBAH, migrasi ke edge function] Dulu digabung sama BuildConfig.GEMINI_API_KEY (key
    // bawaan, dari local.properties). Key bawaan sekarang cuma ada di Supabase secrets, jadi
    // TIDAK ADA LAGI di client — allKeys sekarang murni buat jalur BYOK doang (overrideKey dari
    // Settings > Lanjutan, atau pref lama gemini_api_key). Kosong = nggak ada BYOK aktif =
    // call()/embed() di GeminiService otomatis lewat callEdgeProxy()/embedViaEdgeProxy().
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
