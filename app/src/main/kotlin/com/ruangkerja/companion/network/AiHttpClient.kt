package com.ruangkerja.companion.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Satu klien OkHttp untuk SEMUA panggilan AI langsung (ai-proxy dan Gemini BYOK). Dulu dibuat di
 * dalam GeminiService, jadi tiap `backendFor()` (satu per panggilan BYOK) membuat klien + connection
 * pool baru. Klien OkHttp memang dirancang dipakai bersama.
 *
 * [UBAH, 9 Nov — tahap 1 reliabilitas AI] Deadline Mind Map server direncanakan 55 detik. Beri
 * ruang 75 detik untuk membaca response + 90 detik hard cap seluruh call, agar client tidak
 * membatalkan request sebelum deadline server selesai. Nilai SAMA PERSIS dengan sebelum dipecah.
 */
internal object AiHttpClient {
    val shared: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(75, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .build()
    }
}
