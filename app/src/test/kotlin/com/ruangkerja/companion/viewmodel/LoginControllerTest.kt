package com.ruangkerja.companion.viewmodel

import android.content.Context
import com.ruangkerja.companion.auth.AuthSession
import com.ruangkerja.companion.auth.AuthUser
import com.ruangkerja.companion.auth.SignUpOutcome
import com.ruangkerja.companion.auth.SocialProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [BARU, 8 Des — v2.2.118, login baru] LoginController diuji dengan pengganti `AuthSession` (tanpa Supabase dan jaringan).
 * Scope memakai Dispatchers.Unconfined seperti tes controller lain. Belum dijalankan di sandbox (tanpa compiler);
 * jalankan `./gradlew :app:testDebugUnitTest`.
 */
class LoginControllerTest {

    private class FakeAuth : AuthSession {
        override val currentUser = MutableStateFlow<AuthUser?>(null)
        var signInResult: Result<Unit> = Result.success(Unit)
        var signUpResult: Result<SignUpOutcome> = Result.success(SignUpOutcome.ConfirmationRequired)
        var resetResult: Result<Unit> = Result.success(Unit)
        var updateResult: Result<Unit> = Result.success(Unit)
        var socialResult: Result<Unit> = Result.success(Unit)
        var gate: CompletableDeferred<Unit>? = null
        val calls = mutableListOf<String>()

        override suspend fun signInWithGoogle(context: Context): Result<Unit> = throw UnsupportedOperationException()
        override suspend fun signOut() { currentUser.value = null }

        override suspend fun signInWithEmail(email: String, password: String): Result<Unit> {
            calls += "signIn:$email"; gate?.await(); return signInResult
        }
        override suspend fun signUpWithEmail(email: String, password: String): Result<SignUpOutcome> {
            calls += "signUp:$email"; return signUpResult
        }
        override suspend fun sendPasswordReset(email: String): Result<Unit> { calls += "reset:$email"; return resetResult }
        override suspend fun updatePassword(newPassword: String): Result<Unit> { calls += "update"; return updateResult }
        override suspend fun signInWithSocial(provider: SocialProvider): Result<Unit> { calls += "social:${provider.name}"; return socialResult }
    }

    private class Rig(socialWaitMillis: Long = 200) {
        val auth = FakeAuth()
        val recovery = MutableStateFlow(false)
        var afterSignInCount = 0
        val controller = LoginController(
            scope = CoroutineScope(Dispatchers.Unconfined),
            auth = auth,
            currentUser = auth.currentUser as StateFlow<AuthUser?>,
            recoveryEvents = recovery,
            afterSignIn = { afterSignInCount++ },
            socialWaitMillis = socialWaitMillis
        )
    }

    @Test
    fun `masuk email sukses memanggil afterSignIn dan tanpa galat`() = runBlocking {
        val r = Rig()
        r.controller.signInWithEmail("  a@b.co ", "rahasia123")
        assertEquals(listOf("signIn:a@b.co"), r.auth.calls)
        assertEquals(1, r.afterSignInCount)
        assertNull(r.controller.error.value)
        assertFalse(r.controller.loading.value)
    }

    @Test
    fun `masuk email gagal menampilkan pesan Indonesia dan tidak sinkron`() = runBlocking {
        val r = Rig()
        r.auth.signInResult = Result.failure(Exception("Invalid login credentials"))
        r.controller.signInWithEmail("a@b.co", "salah-salah")
        assertEquals("Email atau kata sandi salah.", r.controller.error.value)
        assertEquals(0, r.afterSignInCount)
        assertFalse(r.controller.loading.value)
    }

    @Test
    fun `email tidak valid ditolak sebelum menyentuh server`() = runBlocking {
        val r = Rig()
        r.controller.signInWithEmail("bukan-email", "rahasia123")
        assertNotNull(r.controller.error.value)
        assertTrue(r.auth.calls.isEmpty())
    }

    @Test
    fun `daftar dengan kata sandi pendek ditolak sebelum menyentuh server`() = runBlocking {
        val r = Rig()
        r.controller.signUpWithEmail("a@b.co", "pendek")
        assertNotNull(r.controller.error.value)
        assertTrue(r.auth.calls.isEmpty())
    }

    @Test
    fun `daftar yang butuh konfirmasi menampilkan pemberitahuan dan tidak sinkron`() = runBlocking {
        val r = Rig()
        r.controller.signUpWithEmail("a@b.co", "rahasia123")
        assertTrue(r.controller.notice.value!!.contains("a@b.co"))
        assertNull(r.controller.error.value)
        assertEquals(0, r.afterSignInCount)
    }

    @Test
    fun `daftar yang langsung masuk menjalankan afterSignIn`() = runBlocking {
        val r = Rig()
        r.auth.signUpResult = Result.success(SignUpOutcome.SignedIn)
        r.controller.signUpWithEmail("a@b.co", "rahasia123")
        assertEquals(1, r.afterSignInCount)
        assertNull(r.controller.notice.value)
    }

    @Test
    fun `atur ulang kata sandi tidak memastikan email terdaftar`() = runBlocking {
        val r = Rig()
        r.controller.sendPasswordReset("a@b.co")
        assertTrue(r.controller.notice.value!!.startsWith("Jika "))
        assertEquals(listOf("reset:a@b.co"), r.auth.calls)
    }

    @Test
    fun `permintaan kedua diabaikan selama permintaan pertama berjalan`() = runBlocking {
        val r = Rig()
        r.auth.gate = CompletableDeferred()
        r.controller.signInWithEmail("a@b.co", "rahasia123")
        assertTrue(r.controller.loading.value)
        r.controller.signInWithEmail("a@b.co", "rahasia123")
        assertEquals(1, r.auth.calls.size)
        r.auth.gate!!.complete(Unit)
        assertFalse(r.controller.loading.value)
    }

    @Test
    fun `kata sandi baru sukses menurunkan penanda pemulihan`() = runBlocking {
        val r = Rig()
        r.recovery.value = true
        r.controller.setNewPassword("sandi-baru-123")
        assertFalse(r.recovery.value)
        assertFalse(r.controller.passwordSaving.value)
        assertNull(r.controller.passwordError.value)
        assertEquals("Kata sandi berhasil diperbarui.", r.controller.notice.value)
    }

    @Test
    fun `kata sandi baru yang ditolak server menyisakan penanda dan pesan`() = runBlocking {
        val r = Rig()
        r.recovery.value = true
        r.auth.updateResult = Result.failure(Exception("New password should be different from the old password."))
        r.controller.setNewPassword("sandi-baru-123")
        assertTrue(r.recovery.value)
        assertNotNull(r.controller.passwordError.value)
    }

    @Test
    fun `kata sandi baru yang pendek ditolak tanpa menyentuh server`() = runBlocking {
        val r = Rig()
        r.recovery.value = true
        r.controller.setNewPassword("pendek")
        assertNotNull(r.controller.passwordError.value)
        assertTrue(r.auth.calls.isEmpty())
    }

    @Test
    fun `dismissRecovery menurunkan penanda tanpa mengubah kata sandi`() = runBlocking {
        val r = Rig()
        r.recovery.value = true
        r.controller.dismissRecovery()
        assertFalse(r.recovery.value)
        assertTrue(r.auth.calls.isEmpty())
    }

    @Test
    fun `login sosial gagal membuka peramban menampilkan galat`() = runBlocking {
        val r = Rig()
        r.auth.socialResult = Result.failure(Exception("provider is not enabled"))
        r.controller.signInWithSocial(SocialProvider.Discord)
        assertEquals("Metode masuk ini belum diaktifkan di server.", r.controller.error.value)
        assertFalse(r.controller.loading.value)
        assertEquals(0, r.afterSignInCount)
    }

    @Test
    fun `login sosial sukses menjalankan afterSignIn begitu pengguna terisi`() = runBlocking {
        val r = Rig(socialWaitMillis = 5_000)
        r.controller.signInWithSocial(SocialProvider.Facebook)
        assertEquals(listOf("social:Facebook"), r.auth.calls)
        assertEquals(0, r.afterSignInCount)
        r.auth.currentUser.value = AuthUser("id-1", "a@b.co", "token")
        assertEquals(1, r.afterSignInCount)
    }

    @Test
    fun `login sosial yang tidak pernah selesai tidak menjalankan afterSignIn`() = runBlocking {
        val r = Rig(socialWaitMillis = 50)
        r.controller.signInWithSocial(SocialProvider.Discord)
        kotlinx.coroutines.delay(300)
        assertEquals(0, r.afterSignInCount)
    }
}
