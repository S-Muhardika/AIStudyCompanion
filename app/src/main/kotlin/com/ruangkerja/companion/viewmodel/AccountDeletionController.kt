package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.sync.CloudSync
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 7 Des — v2.2.116, hapus akun] Penghapusan akun dari dalam aplikasi (syarat Google Play untuk aplikasi yang
// punya pembuatan akun). Terpisah dari AccountSyncController supaya bisa diuji hanya dengan pengganti `CloudSync`.
//
// Yang dilakukan: minta `CloudSync.deleteAccount()` (server menghapus akun dan seluruh datanya, lalu HP mereset catatan
// sinkron dan keluar). Sukses -> [onDeleted] dipanggil sekali (AppViewModel memakainya untuk melupakan profil di HP dan
// mengosongkan status sinkron). Gagal -> [error] berisi pesan, akun TIDAK berubah, pengguna boleh mencoba lagi.
// Konfirmasi ke pengguna (ketik kata kunci) ada di layar; controller ini tidak menanyakannya lagi.
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class AccountDeletionController(
    private val scope: CoroutineScope,
    private val cloud: CloudSync,
    private val onDeleted: () -> Unit
) {
    private val _deleting = MutableStateFlow(false)
    val deleting: StateFlow<Boolean> = _deleting

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun delete() {
        if (_deleting.value) return
        _deleting.value = true
        _error.value = null
        scope.launch {
            try {
                val result = cloud.deleteAccount()
                if (result.isSuccess) {
                    onDeleted()
                } else {
                    _error.value = describeFailure(result.exceptionOrNull())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = describeFailure(e)
            } finally {
                _deleting.value = false
            }
        }
    }

    fun clearError() { _error.value = null }

    private fun describeFailure(e: Throwable?): String {
        val detail = e?.message?.takeIf { it.isNotBlank() }
        return "Akun belum terhapus" + (detail?.let { " ($it)" } ?: "") +
            ". Periksa koneksi internet lalu coba lagi."
    }
}
