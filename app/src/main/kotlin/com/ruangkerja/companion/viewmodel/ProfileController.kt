package com.ruangkerja.companion.viewmodel

import android.graphics.Bitmap
import com.ruangkerja.companion.auth.AuthUser
import com.ruangkerja.companion.data.profile.AvatarSource
import com.ruangkerja.companion.data.profile.ProfileCache
import com.ruangkerja.companion.data.profile.ProfileStore
import com.ruangkerja.companion.data.profile.UserProfile
import com.ruangkerja.companion.data.profile.firstName as firstNameOf
import com.ruangkerja.companion.data.profile.normalizeDisplayName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 6 Des — v2.2.111, halaman Akun] Profil pengguna: nama tampilan (disimpan di server dan ikut ke semua
// perangkat), foto dari akun Google, dan nama depan untuk sapaan serta Diskusi.
//
// Aturan yang disepakati dengan William (5-6 Des):
//  - Nama hanya ada untuk pengguna yang sudah masuk. Tanpa login, [profile] selalu null dan sapaan tetap tanpa nama.
//  - Nama diisi otomatis dari Google saat akun dibuat (trigger server); pengguna boleh mengubahnya, dan nama yang
//    diubah itulah yang disimpan di `profiles.display_name`. Foto hanya dibaca (kolom avatar_url tidak diubah aplikasi).
//  - Tampilan tidak menunggu jaringan: salinan terakhir ([ProfileCache]) dipakai lebih dulu, lalu diperbarui dari server.
//    Gagal mengambil dari server diam-diam (salinan tetap dipakai); gagal MENYIMPAN nama dilaporkan lewat [error].
//  - Menyimpan nama diverifikasi dengan membaca ulang dari server, sehingga baris yang tidak ikut terubah (RLS, baris
//    belum ada) tidak terlihat seolah berhasil.
//
// Kelas `internal` (pola AccountSyncController): AppViewModel membuatnya, layar hanya menerima aliran dan aksi.
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class ProfileController(
    private val scope: CoroutineScope,
    private val user: StateFlow<AuthUser?>,
    private val store: ProfileStore,
    private val cache: ProfileCache,
    private val avatars: AvatarSource
) {
    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile

    private val _avatar = MutableStateFlow<Bitmap?>(null)
    val avatar: StateFlow<Bitmap?> = _avatar

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** Nama depan untuk sapaan di Beranda; null bila belum masuk atau nama kosong. */
    val greetingName: StateFlow<String?> =
        _profile.map { firstNameOf(it?.displayName) }.stateIn(scope, SharingStarted.Eagerly, null)

    init {
        // Ganti akun (atau masuk/keluar): tampilkan salinan akun itu lebih dulu, lalu segarkan dari server.
        scope.launch {
            user.map { it?.id }.distinctUntilChanged().collectLatest { id ->
                if (id == null) {
                    _profile.value = null
                } else {
                    _profile.value = cache.load(id)
                    fetchInto(id)
                }
            }
        }
        // Unduh foto tiap alamatnya berubah; foto lama tetap tampil selama yang baru belum selesai.
        scope.launch {
            _profile.map { it?.avatarUrl }.distinctUntilChanged().collectLatest { url ->
                _avatar.value = if (url == null) null else avatars.load(url)
            }
        }
    }

    /** Ambil ulang dari server (dipanggil saat halaman Akun dibuka dan saat Sinkron ditekan). Gagal = diam. */
    fun refresh() {
        val id = user.value?.id ?: return
        scope.launch { fetchInto(id) }
    }

    private suspend fun fetchInto(id: String) {
        try {
            val remote = store.fetch(id) ?: return
            // Akun bisa berganti selama menunggu jaringan; hasil akun lama tidak boleh menimpa akun baru.
            if (user.value?.id != id) return
            cache.save(id, remote)
            _profile.value = remote
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Salinan lokal tetap dipakai.
        }
    }

    /** Simpan nama baru. Hasilnya terlihat lewat [profile], [saving], dan [error]. */
    fun saveDisplayName(raw: String) {
        val id = user.value?.id
        if (id == null) {
            _error.value = "Masuk terlebih dahulu untuk menyimpan nama."
            return
        }
        val name = normalizeDisplayName(raw)
        if (name == null) {
            _error.value = "Nama tidak boleh kosong dan paling banyak 80 karakter."
            return
        }
        if (_saving.value) return
        _saving.value = true
        _error.value = null
        scope.launch {
            try {
                store.updateDisplayName(id, name)
                val confirmed = store.fetch(id) ?: throw IllegalStateException("Profil tidak ditemukan di server.")
                if (confirmed.displayName != name) throw IllegalStateException("Server belum menyimpan perubahan.")
                if (user.value?.id == id) {
                    cache.save(id, confirmed)
                    _profile.value = confirmed
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = "Nama belum tersimpan: ${e.message ?: "periksa koneksi internet lalu coba lagi."}"
            } finally {
                _saving.value = false
            }
        }
    }

    fun clearError() { _error.value = null }

    /** Dipanggil saat keluar: hapus salinan profil dan foto dari tampilan. Data di server tidak disentuh. */
    fun forget() {
        cache.clear()
        _profile.value = null
        _avatar.value = null
        _error.value = null
    }
}
