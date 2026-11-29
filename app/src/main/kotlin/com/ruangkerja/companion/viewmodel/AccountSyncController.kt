package com.ruangkerja.companion.viewmodel

import android.app.Application
import com.ruangkerja.companion.auth.SupabaseAuthManager
import com.ruangkerja.companion.data.sync.SyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP), domain ke-8 setelah DraftSuggestionController,
// TaskController, ScheduleController, MindMapController, FlashcardController, PreferencesController,
// ExportController] Seluruh logic akun dan sinkronisasi cloud — status login (`currentUser`), login Google,
// keluar, sinkron manual/otomatis-setelah-login, deteksi dan penyelesaian akun-berbeda
// (`accountMismatchEmail`, `switchAccount`) — DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt (komentar &
// logic nol diubah). Perubahan mekanis saja: `viewModelScope` → parameter `scope`,
// `getApplication<Application>()` → parameter `app` (satu tempat: `filesDir` untuk backup sebelum pindah akun).
//
// `SyncManager` tadinya dibuat di AppViewModel tetapi HANYA dipakai blok ini, jadi sekarang diberikan
// langsung ke controller (AppViewModel membuatnya saat membuat controller).
//
// AppViewModel TETAP jadi pintu depan: semua nama publik lama dipertahankan sebagai delegasi,
// jadi NOL layar/UI yang perlu diubah. Kelas ini `internal` & TANPA blok init.
// [BELUM DIUJI DI COMPILER ANDROID — lihat CHANGELOG v2.2.77]
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class AccountSyncController(
    private val syncManager: SyncManager,
    private val scope: CoroutineScope,
    private val app: Application
) {
    // Login opsional buat sinkronisasi/materi/tugas — jangan gate fitur-fitur itu di belakang
    // ini. [UBAH, 27 Okt] PENGECUALIAN: fitur AI bawaan (jalur ai-proxy, bukan BYOK) sekarang
    // WAJIB login — lihat komentar lengkap di SupabaseAuthManager.kt & CHANGELOG 27 Okt.
    val currentUser: StateFlow<SupabaseAuthManager.AuthUser?> = SupabaseAuthManager.currentUser

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading
    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError

    // [FIX] init block yang manggil restoreSession() udah nggak perlu lagi — currentUser di
    // SupabaseAuthManager sekarang otomatis "hidup" & up-to-date begitu object-nya kesentuh
    // (val currentUser di atas), nggak butuh trigger manual lagi.

    fun signInWithGoogle(context: android.content.Context) = scope.launch {
        _authLoading.value = true
        _authError.value = null
        SupabaseAuthManager.signInWithGoogle(context)
            .onSuccess {
                // [FIX race condition, lihat laporan William 18 Sep] `currentUser` di
                // SupabaseAuthManager diturunkan dari sessionStatus lewat .map{}.stateIn(scope
                // MILIK OBJECT ITU SENDIRI, bukan viewModelScope) — begitu signInWithGoogle() di
                // atas selesai (network call-nya udah sukses), butuh SATU siklus dispatch lagi di
                // scope terpisah itu sebelum currentUser.value beneran pindah dari null ke
                // AuthUser. Kalau syncNow() dipanggil di sini TANPA nunggu itu, dia langsung liat
                // currentUser.value == null (masih versi lama) dan diam-diam return@launch, TANPA
                // sync ATAU error apa pun. Ini PERSIS gejala yang dilaporkan: auto-sync abis login
                // nggak mindahin data & Settings bersih tanpa error, padahal tombol "Sinkron"
                // manual (dipencet belakangan, pas currentUser udah pasti ke-update) selalu jalan
                // normal. Timeout 3 detik cuma jaring pengaman kalau emisinya lebih lama dari
                // dugaan — syncNow() sendiri tetap aman dipanggil sesudahnya baik currentUser
                // udah update atau belum (null check di dalamnya masih berlaku sebagai fallback).
                withTimeoutOrNull(3000) { currentUser.filterNotNull().first() }
                syncNow()
            }
            .onFailure { _authError.value = it.message ?: "Login gagal." }
        _authLoading.value = false
    }
    fun signOut() = scope.launch { SupabaseAuthManager.signOut() }

    // [BARU, V2.0.1] Sinkronisasi cloud — SEPENUHNYA opsional, cuma aktif kalau user login.
    // Trigger: (1) otomatis sekali abis login sukses di atas, (2) manual lewat tombol "Sinkron
    // Sekarang" di SettingsScreen (AkunGroup). SENGAJA TIDAK auto-sync tiap app dibuka/kembali
    // ke foreground buat V1 ini — biar perilakunya predictable & gampang di-debug on-device dulu
    // (tinggal satu baris tambahan di init kalau nanti mau nambah trigger itu juga).
    private val _syncLoading = MutableStateFlow(false)
    val syncLoading: StateFlow<Boolean> = _syncLoading
    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError
    private val _lastSyncedAt = MutableStateFlow<Long?>(null)
    val lastSyncedAt: StateFlow<Long?> = _lastSyncedAt
    // [BARU] Non-null berarti: akun yang lagi login BEDA dari akun yang terakhir disinkron di
    // HP ini (lihat SyncMeta.syncedAccountId). Nilainya email akun LAMA (buat ditampilin), atau
    // null kalau nggak tercatat sebelumnya. SettingsScreen nampilin peringatan + tombol "Pindah
    // ke Akun Ini" kalau ini non-null — TIDAK ADA push/pull yang jalan otomatis selama ini
    // belum diselesaikan (baik lewat auto-sync abis login maupun tombol "Sinkron" manual).
    private val _accountMismatchEmail = MutableStateFlow<String?>(null)
    val accountMismatchEmail: StateFlow<String?> = _accountMismatchEmail

    private fun applySyncResult(result: SyncManager.SyncResult) {
        when (result) {
            is SyncManager.SyncResult.Success -> {
                _lastSyncedAt.value = result.syncedAt
                _accountMismatchEmail.value = null
            }
            is SyncManager.SyncResult.Failure -> _syncError.value = result.message
            is SyncManager.SyncResult.AccountMismatch -> _accountMismatchEmail.value = result.previousEmail ?: "akun lain"
        }
    }

    fun syncNow() = scope.launch {
        if (currentUser.value == null || _syncLoading.value) return@launch
        _syncLoading.value = true
        _syncError.value = null
        applySyncResult(syncManager.syncNow())
        _syncLoading.value = false
    }

    /** Dipanggil user EKSPLISIT lewat tombol "Pindah ke Akun Ini" (setelah konfirmasi dialog di
     * Settings) — lihat SyncManager.switchAccountAndPullFresh buat urutan lengkap (backup dulu,
     * baru wipe, baru pull fresh). */
    fun switchAccount() = scope.launch {
        if (currentUser.value == null || _syncLoading.value) return@launch
        _syncLoading.value = true
        _syncError.value = null
        applySyncResult(syncManager.switchAccountAndPullFresh(app.filesDir))
        _syncLoading.value = false
    }
}
