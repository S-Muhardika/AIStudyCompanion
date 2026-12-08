package com.ruangkerja.companion.auth

import kotlinx.coroutines.flow.MutableStateFlow

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 8 Des — v2.2.118, login baru] Aturan murni (tanpa Android dan tanpa SDK Supabase) untuk masukan login, pesan galat,
// dan alamat deep link. Dipisah supaya seluruhnya bisa diuji di JVM (AuthInputTest).
// ════════════════════════════════════════════════════════════════════════════════════════════

/** Panjang kata sandi minimal di sisi aplikasi. Atur nilai yang sama di Supabase (Authentication > Sign In / Providers > Email > Minimum password length). */
const val PASSWORD_MIN_LENGTH = 8

/** Batas atas kata sandi; bcrypt di server hanya memakai 72 byte pertama, jadi lebih panjang dari ini sia-sia. */
const val PASSWORD_MAX_LENGTH = 72

private val EMAIL_REGEX = Regex("^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$")

/** Email dirapikan (spasi ujung dibuang). Null bila bentuknya jelas tidak valid; server tetap yang memutuskan akhirnya. */
fun normalizeEmail(raw: String): String? {
    val e = raw.trim()
    return if (e.length in 5..254 && EMAIL_REGEX.matches(e)) e else null
}

/** Alasan kata sandi ditolak (dalam bahasa Indonesia), atau null bila memenuhi syarat. */
fun passwordProblem(password: String): String? = when {
    password.length < PASSWORD_MIN_LENGTH -> "Kata sandi minimal $PASSWORD_MIN_LENGTH karakter."
    password.length > PASSWORD_MAX_LENGTH -> "Kata sandi maksimal $PASSWORD_MAX_LENGTH karakter."
    password.isBlank() -> "Kata sandi tidak boleh kosong."
    else -> null
}

/**
 * Mengubah pesan galat mentah dari server menjadi kalimat Indonesia yang bisa ditindaklanjuti. Pencocokan memakai
 * potongan teks (bukan kelas galat SDK) agar tidak bergantung pada nama kelas yang bisa berubah antarversi SDK.
 * Pesan yang tidak dikenali dikembalikan apa adanya di dalam kalimat umum, supaya pengguna dan pengembang tetap melihat sebabnya.
 */
fun describeAuthError(raw: String?): String {
    val m = raw?.lowercase().orEmpty()
    return when {
        "invalid login credentials" in m || "invalid_credentials" in m -> "Email atau kata sandi salah."
        "email not confirmed" in m || "email_not_confirmed" in m -> "Email belum dikonfirmasi. Buka tautan konfirmasi yang dikirim ke email Anda."
        "already registered" in m || "already been registered" in m || "user_already_exists" in m -> "Email ini sudah terdaftar. Silakan masuk, atau atur ulang kata sandi."
        "password should be at least" in m || "weak_password" in m || "weak password" in m -> "Kata sandi terlalu lemah. Gunakan campuran huruf dan angka."
        "rate limit" in m || "over_email_send_rate_limit" in m || "too many requests" in m || "over_request_rate_limit" in m -> "Terlalu banyak percobaan. Tunggu beberapa menit lalu coba lagi."
        "same_password" in m || "different from the old password" in m -> "Kata sandi baru harus berbeda dari yang lama."
        "unable to resolve host" in m || "timeout" in m || "timed out" in m || "failed to connect" in m || "network" in m -> "Tidak dapat terhubung ke server. Periksa koneksi internet lalu coba lagi."
        "provider is not enabled" in m || "unsupported provider" in m -> "Metode masuk ini belum diaktifkan di server."
        raw.isNullOrBlank() -> "Terjadi kesalahan yang tidak diketahui."
        else -> "Gagal: $raw"
    }
}

/** Alamat deep link login: peramban atau aplikasi email membuka aplikasi lewat alamat ini. */
object AuthLinks {
    /** Harus sama dengan `scheme` dan `host` pada filter intent `AuthCallbackActivity` di manifest. */
    const val SCHEME = "com.ruangkerja.companion"
    const val HOST = "login-callback"

    /** Daftarkan alamat ini PERSIS di Supabase: Authentication > URL Configuration > Redirect URLs. */
    const val REDIRECT_URL = "$SCHEME://$HOST"

    /** True bila tautan berasal dari email atur ulang kata sandi (`type=recovery` di fragmen atau query). */
    fun isRecovery(uri: String?): Boolean {
        if (uri == null) return false
        val tail = uri.substringAfter('#', "") + "&" + uri.substringAfter('?', "").substringBefore('#')
        return tail.split('&').any { it.trim().equals("type=recovery", ignoreCase = true) }
    }

    /** True bila tautan ditujukan ke aplikasi ini (skema dan host cocok). */
    fun isAuthLink(uri: String?): Boolean =
        uri != null && uri.startsWith("$SCHEME://$HOST", ignoreCase = true)
}

/**
 * Peristiwa dari deep link yang perlu diketahui lapisan lain. Object tunggal (bukan terikat Activity) karena
 * `AuthCallbackActivity` dan `AppViewModel` hidup terpisah. Hanya berisi penanda; sesi login itu sendiri diurus SDK Supabase.
 */
object AuthLinkEvents {
    /** True sejak tautan atur ulang kata sandi dibuka sampai pengguna selesai mengisi kata sandi baru (atau keluar). */
    val passwordRecovery = MutableStateFlow(false)
}

/**
 * [BARU, 8 Des — v2.2.120, audit pra-rilis] Jendela "permintaan atur ulang kata sandi sedang menunggu tautan email".
 *
 * Alasan: dengan alur PKCE (lihat K-44) tautan atur ulang kata sandi hanya membawa `?code=...`, TANPA `type=recovery`, jadi
 * [AuthLinks.isRecovery] saja tidak lagi cukup untuk memunculkan dialog kata sandi baru. Aplikasi sendiri tahu kapan pengguna
 * baru meminta atur ulang (di perangkat ini; PKCE memang mensyaratkan perangkat yang sama), jadi waktu kedaluwarsa jendela
 * dicatat di SharedPreferences (selamat dari proses yang dimatikan saat pengguna membuka email) dan dibaca saat tautan kembali.
 *
 * Logika waktu dibuat murni ([isOpen]) supaya bisa diuji tanpa Android.
 */
object RecoveryRequest {
    const val PREF_KEY = "auth_recovery_expires_at"

    /** Sedikit di bawah masa berlaku tautan atur ulang Supabase (bawaan 1 jam). */
    const val TTL_MILLIS = 55 * 60_000L

    /** True bila [expiresAt] masih di depan [nowMillis] dan tidak lebih jauh dari [TTL_MILLIS] (nilai rusak atau dari masa depan ditolak). */
    fun isOpen(expiresAt: Long, nowMillis: Long): Boolean =
        expiresAt > nowMillis && expiresAt - nowMillis <= TTL_MILLIS

    fun open(prefs: android.content.SharedPreferences, nowMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(PREF_KEY, nowMillis + TTL_MILLIS).apply()
    }

    fun isOpen(prefs: android.content.SharedPreferences, nowMillis: Long = System.currentTimeMillis()): Boolean =
        isOpen(prefs.getLong(PREF_KEY, 0L), nowMillis)

    fun clear(prefs: android.content.SharedPreferences) {
        prefs.edit().remove(PREF_KEY).apply()
    }
}
