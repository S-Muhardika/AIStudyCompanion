package com.ruangkerja.companion.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [BARU, 8 Des — v2.2.118, login baru] Aturan murni masukan login. Belum dijalankan di sandbox (tanpa compiler);
 * jalankan `./gradlew :app:testDebugUnitTest`.
 */
class AuthInputTest {

    @Test
    fun `normalizeEmail membuang spasi ujung dan menerima bentuk umum`() {
        assertEquals("a@b.co", normalizeEmail("  a@b.co \n"))
        assertEquals("nama.belakang+tag@contoh.id", normalizeEmail("nama.belakang+tag@contoh.id"))
        assertEquals("x@sub.domain.example.com", normalizeEmail("x@sub.domain.example.com"))
    }

    @Test
    fun `normalizeEmail menolak bentuk yang jelas salah`() {
        assertNull(normalizeEmail(""))
        assertNull(normalizeEmail("tanpa-at.com"))
        assertNull(normalizeEmail("a@b"))
        assertNull(normalizeEmail("a b@c.com"))
        assertNull(normalizeEmail("@c.com"))
        assertNull(normalizeEmail("a@.com"))
        assertNull(normalizeEmail("a@c..com"))
    }

    @Test
    fun `passwordProblem memeriksa panjang`() {
        assertNotNull(passwordProblem("1234567"))
        assertNull(passwordProblem("12345678"))
        assertNull(passwordProblem("a".repeat(PASSWORD_MAX_LENGTH)))
        assertNotNull(passwordProblem("a".repeat(PASSWORD_MAX_LENGTH + 1)))
    }

    @Test
    fun `passwordProblem menolak kata sandi berisi spasi saja`() {
        assertNotNull(passwordProblem(" ".repeat(10)))
    }

    @Test
    fun `describeAuthError memetakan pesan server yang dikenal`() {
        assertEquals("Email atau kata sandi salah.", describeAuthError("Invalid login credentials"))
        assertTrue(describeAuthError("Email not confirmed").contains("belum dikonfirmasi"))
        assertTrue(describeAuthError("User already registered").contains("sudah terdaftar"))
        assertTrue(describeAuthError("Password should be at least 8 characters").contains("lemah"))
        assertTrue(describeAuthError("email rate limit exceeded").contains("Terlalu banyak"))
        assertTrue(describeAuthError("New password should be different from the old password.").contains("berbeda"))
        assertTrue(describeAuthError("Unable to resolve host x.supabase.co").contains("koneksi"))
    }

    @Test
    fun `describeAuthError tidak membuang pesan yang tidak dikenal`() {
        assertEquals("Gagal: sesuatu yang aneh", describeAuthError("sesuatu yang aneh"))
        assertTrue(describeAuthError(null).contains("tidak diketahui"))
        assertTrue(describeAuthError("  ").contains("tidak diketahui"))
    }

    @Test
    fun `isRecovery membaca fragmen dan query`() {
        assertTrue(AuthLinks.isRecovery("com.ruangkerja.companion://login-callback#access_token=abc&type=recovery"))
        assertTrue(AuthLinks.isRecovery("com.ruangkerja.companion://login-callback?type=recovery&code=1"))
        assertTrue(AuthLinks.isRecovery("com.ruangkerja.companion://login-callback#type=RECOVERY"))
        assertFalse(AuthLinks.isRecovery("com.ruangkerja.companion://login-callback#access_token=abc&type=signup"))
        assertFalse(AuthLinks.isRecovery("com.ruangkerja.companion://login-callback"))
        assertFalse(AuthLinks.isRecovery(null))
    }

    @Test
    fun `jendela atur ulang terbuka hanya antara sekarang dan batas waktu`() {
        val now = 1_000_000L
        assertTrue(RecoveryRequest.isOpen(now + 1, now))
        assertTrue(RecoveryRequest.isOpen(now + RecoveryRequest.TTL_MILLIS, now))
        assertFalse(RecoveryRequest.isOpen(now, now))
        assertFalse(RecoveryRequest.isOpen(now - 1, now))
        assertFalse(RecoveryRequest.isOpen(0L, now))
    }

    @Test
    fun `jendela atur ulang menolak nilai dari masa depan yang tidak wajar`() {
        val now = 1_000_000L
        assertFalse(RecoveryRequest.isOpen(now + RecoveryRequest.TTL_MILLIS + 1, now))
    }

    @Test
    fun `isAuthLink hanya menerima skema dan host aplikasi`() {
        assertTrue(AuthLinks.isAuthLink("com.ruangkerja.companion://login-callback#access_token=x"))
        assertTrue(AuthLinks.isAuthLink(AuthLinks.REDIRECT_URL))
        assertFalse(AuthLinks.isAuthLink("https://login-callback"))
        assertFalse(AuthLinks.isAuthLink("com.ruangkerja.companion://lain"))
        assertFalse(AuthLinks.isAuthLink(null))
    }
}
