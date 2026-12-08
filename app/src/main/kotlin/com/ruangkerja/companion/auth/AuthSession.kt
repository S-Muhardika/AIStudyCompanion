package com.ruangkerja.companion.auth

import android.content.Context
import kotlinx.coroutines.flow.StateFlow

/**
 * [BARU, 4 Des — audit SOLID DIP, langkah 5] Data sesi minimal yang dibutuhkan aplikasi tentang pengguna yang sedang
 * masuk. Sengaja BUKAN tipe dari SDK Supabase, supaya perubahan SDK tidak merambat ke layar dan controller.
 * (Dulu bersarang di `SupabaseAuthManager.AuthUser`; dipindah ke sini supaya pemakainya tidak perlu mengenal
 * implementasi Supabase.)
 *
 * `accessToken` adalah JWT sesi Supabase Auth (bukan token Google); dipakai `AiProxyClient` untuk header
 * "Authorization: Bearer" ke ai-proxy. Nilainya ikut diperbarui otomatis tiap sesi di-refresh.
 */
data class AuthUser(val id: String, val email: String?, val accessToken: String)

/**
 * [BARU, 4 Des — audit SOLID DIP, langkah 5] Yang dibutuhkan aplikasi dari sistem akun: siapa yang sedang masuk, masuk
 * dengan Google, dan keluar. `SyncManager`, `AccountSyncController`, `AiProxyClient`, dan `AiEngine` bergantung pada
 * antarmuka ini, bukan pada object `SupabaseAuthManager`; implementasi Supabase-nya adalah [SupabaseAuthSession].
 */
interface AuthSession {
    /** Pengguna yang sedang masuk, atau null bila belum masuk (termasuk selama sesi tersimpan masih dibaca). */
    val currentUser: StateFlow<AuthUser?>

    /** `context` harus activity context karena Credential Manager menampilkan bottom sheet. */
    suspend fun signInWithGoogle(context: Context): Result<Unit>

    suspend fun signOut()

    // ───────── [BARU, 8 Des — v2.2.118, login baru] Email + kata sandi, dan login sosial lewat peramban ─────────

    /** Masuk dengan email dan kata sandi. Gagal (kata sandi salah, email belum dikonfirmasi, dst.) = `Result.failure` dengan pesan mentah dari server. */
    suspend fun signInWithEmail(email: String, password: String): Result<Unit>

    /**
     * Daftar dengan email dan kata sandi. Bila "Confirm email" di Supabase aktif, sesi BELUM terbentuk dan hasilnya
     * [SignUpOutcome.ConfirmationRequired] (pengguna harus membuka tautan di email); bila tidak aktif, langsung [SignUpOutcome.SignedIn].
     */
    suspend fun signUpWithEmail(email: String, password: String): Result<SignUpOutcome>

    /** Kirim email atur ulang kata sandi. Tautan di email membuka aplikasi lewat deep link (lihat [AuthLinks]). */
    suspend fun sendPasswordReset(email: String): Result<Unit>

    /** Ganti kata sandi akun yang sedang masuk (dipakai setelah tautan atur ulang dibuka). */
    suspend fun updatePassword(newPassword: String): Result<Unit>

    /**
     * Mulai login sosial: membuka peramban sistem. Fungsi ini kembali begitu peramban terbuka; sesi baru terbentuk
     * belakangan, saat deep link kembali ke aplikasi (lihat `AuthCallbackActivity`) dan `currentUser` berubah.
     */
    suspend fun signInWithSocial(provider: SocialProvider): Result<Unit>
}

/** Penyedia login sosial yang tersedia selain Google. Menambah satu penyedia = satu entri di sini + satu cabang di implementasi. */
enum class SocialProvider(val label: String) { Discord("Discord"), Facebook("Facebook") }

/** Hasil pendaftaran email. */
enum class SignUpOutcome { SignedIn, ConfirmationRequired }
