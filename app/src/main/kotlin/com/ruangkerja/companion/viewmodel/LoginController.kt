package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.auth.AuthSession
import com.ruangkerja.companion.auth.AuthUser
import com.ruangkerja.companion.auth.SignUpOutcome
import com.ruangkerja.companion.auth.SocialProvider
import com.ruangkerja.companion.auth.describeAuthError
import com.ruangkerja.companion.auth.normalizeEmail
import com.ruangkerja.companion.auth.passwordProblem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 8 Des — v2.2.118, login baru] Cara masuk SELAIN Google: email + kata sandi (masuk, daftar, lupa kata sandi, kata
// sandi baru) dan login sosial lewat peramban (Discord, Facebook). Login Google tetap di AccountSyncController.
//
// Tanggung jawab controller ini hanya masukan, status layar, dan pesan. Pembuatan sesi ada di [AuthSession]; yang dilakukan
// SESUDAH masuk (menunggu `currentUser` terisi lalu sinkron) diberikan lewat [afterSignIn] supaya controller ini tidak
// mengenal sinkronisasi. Pesan galat server dirapikan oleh `describeAuthError`.
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class LoginController(
    private val scope: CoroutineScope,
    private val auth: AuthSession,
    private val currentUser: StateFlow<AuthUser?>,
    /** Penanda "tautan atur ulang kata sandi dibuka"; sumbernya `AuthLinkEvents.passwordRecovery`. */
    private val recoveryEvents: MutableStateFlow<Boolean>,
    private val afterSignIn: suspend () -> Unit,
    private val socialWaitMillis: Long = SOCIAL_WAIT_MILLIS
) {
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** Pesan informasi (bukan galat): email konfirmasi terkirim, tautan atur ulang terkirim, kata sandi diperbarui. */
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice

    val passwordRecovery: StateFlow<Boolean> = recoveryEvents

    private val _passwordSaving = MutableStateFlow(false)
    val passwordSaving: StateFlow<Boolean> = _passwordSaving

    private val _passwordError = MutableStateFlow<String?>(null)
    val passwordError: StateFlow<String?> = _passwordError

    private var socialWait: Job? = null

    fun clearMessages() { _error.value = null; _notice.value = null }

    fun signInWithEmail(emailRaw: String, password: String) {
        val email = validEmailOrReport(emailRaw) ?: return
        if (password.isEmpty()) { _error.value = "Isi kata sandi."; return }
        runAuth {
            auth.signInWithEmail(email, password).fold(
                onSuccess = { afterSignIn() },
                onFailure = { _error.value = describeAuthError(it.message) }
            )
        }
    }

    fun signUpWithEmail(emailRaw: String, password: String) {
        val email = validEmailOrReport(emailRaw) ?: return
        passwordProblem(password)?.let { _error.value = it; return }
        runAuth {
            auth.signUpWithEmail(email, password).fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        SignUpOutcome.SignedIn -> { afterSignIn() }
                        SignUpOutcome.ConfirmationRequired -> {
                            _notice.value = "Kami mengirim email konfirmasi ke $email. Buka tautan di email itu, lalu kembali ke sini dan masuk."
                        }
                    }
                },
                onFailure = { _error.value = describeAuthError(it.message) }
            )
        }
    }

    fun sendPasswordReset(emailRaw: String) {
        val email = validEmailOrReport(emailRaw) ?: return
        runAuth {
            auth.sendPasswordReset(email).fold(
                // Kalimat sengaja tidak memastikan email itu terdaftar (mencegah orang menebak email yang punya akun).
                onSuccess = { _notice.value = "Jika $email terdaftar, email untuk mengatur ulang kata sandi sudah dikirim. Buka tautannya di perangkat ini." },
                onFailure = { _error.value = describeAuthError(it.message) }
            )
        }
    }

    /**
     * Membuka peramban ke halaman login penyedia. Selesai di peramban dan kembali lewat deep link bisa makan waktu, jadi
     * tombol tidak dikunci; controller menunggu `currentUser` terisi sampai [socialWaitMillis], lalu menjalankan [afterSignIn].
     */
    fun signInWithSocial(provider: SocialProvider) {
        if (_loading.value) return
        clearMessages()
        scope.launch {
            _loading.value = true
            val result = try { auth.signInWithSocial(provider) } finally { _loading.value = false }
            result.fold(
                onSuccess = {
                    socialWait?.cancel()
                    socialWait = scope.launch {
                        val user = withTimeoutOrNull(socialWaitMillis) { currentUser.filterNotNull().first() }
                        if (user != null) afterSignIn()
                    }
                },
                onFailure = { _error.value = describeAuthError(it.message) }
            )
        }
    }

    /** Dipanggil dari dialog "Atur Kata Sandi Baru" (muncul setelah tautan atur ulang dibuka; sesi pemulihan sudah aktif). */
    fun setNewPassword(password: String) {
        if (_passwordSaving.value) return
        passwordProblem(password)?.let { _passwordError.value = it; return }
        _passwordError.value = null
        scope.launch {
            _passwordSaving.value = true
            try {
                auth.updatePassword(password).fold(
                    onSuccess = {
                        recoveryEvents.value = false
                        _notice.value = "Kata sandi berhasil diperbarui."
                    },
                    onFailure = { _passwordError.value = describeAuthError(it.message) }
                )
            } finally {
                _passwordSaving.value = false
            }
        }
    }

    /** Pengguna menunda mengisi kata sandi baru. Tetap masuk lewat sesi pemulihan; kata sandi lama tidak berubah. */
    fun dismissRecovery() { recoveryEvents.value = false; _passwordError.value = null }

    private fun validEmailOrReport(raw: String): String? {
        val email = normalizeEmail(raw)
        if (email == null) _error.value = "Format email tidak valid."
        return email
    }

    private fun runAuth(block: suspend () -> Unit) {
        if (_loading.value) return
        clearMessages()
        scope.launch {
            _loading.value = true
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } finally {
                _loading.value = false
            }
        }
    }

    companion object {
        /** Lama menunggu pengguna menyelesaikan login di peramban sebelum sinkron otomatis dibatalkan (sinkron manual tetap ada). */
        const val SOCIAL_WAIT_MILLIS = 5 * 60 * 1000L
    }
}
