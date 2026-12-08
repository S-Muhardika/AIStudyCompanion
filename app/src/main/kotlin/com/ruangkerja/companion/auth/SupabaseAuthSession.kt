package com.ruangkerja.companion.auth

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.StateFlow

/**
 * [BARU, 4 Des — audit SOLID DIP, langkah 5] Implementasi [AuthSession] di atas [SupabaseAuthManager]. Hanya meneruskan
 * panggilan, dan SENGAJA tidak menyentuh `SupabaseAuthManager` saat dibuat: object itu membuat klien Supabase (Ktor dan
 * kotlin-reflect) dan harus tetap diinisialisasi di thread latar, bukan di main thread saat `AppViewModel` dibuat
 * (lihat perbaikan startup v2.2.94). Object baru tersentuh ketika `currentUser`, `signInWithGoogle`, atau `signOut`
 * pertama kali dipanggil.
 */
class SupabaseAuthSession(private val prefs: () -> SharedPreferences) : AuthSession {
    override val currentUser: StateFlow<AuthUser?> get() = SupabaseAuthManager.currentUser

    override suspend fun signInWithGoogle(context: Context): Result<Unit> = SupabaseAuthManager.signInWithGoogle(context)

    override suspend fun signOut() = SupabaseAuthManager.signOut()

    override suspend fun signInWithEmail(email: String, password: String) = SupabaseAuthManager.signInWithEmail(email, password)
    override suspend fun signUpWithEmail(email: String, password: String) = SupabaseAuthManager.signUpWithEmail(email, password)
    override suspend fun sendPasswordReset(email: String): Result<Unit> =
        SupabaseAuthManager.sendPasswordReset(email).also { result ->
            // Buka jendela pengenal tautan atur ulang (lihat RecoveryRequest) hanya bila permintaan benar-benar terkirim.
            if (result.isSuccess) RecoveryRequest.open(prefs())
        }
    override suspend fun updatePassword(newPassword: String) = SupabaseAuthManager.updatePassword(newPassword)
    override suspend fun signInWithSocial(provider: SocialProvider) = SupabaseAuthManager.signInWithSocial(provider)
}
