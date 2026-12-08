package com.ruangkerja.companion.viewmodel

import android.graphics.Bitmap
import com.ruangkerja.companion.auth.AuthUser
import com.ruangkerja.companion.data.profile.AvatarSource
import com.ruangkerja.companion.data.profile.ProfileCache
import com.ruangkerja.companion.data.profile.ProfileStore
import com.ruangkerja.companion.data.profile.UserProfile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [BARU, 6 Des — v2.2.111, halaman Akun] ProfileController diuji tanpa Supabase, SharedPreferences, maupun jaringan:
 * cukup tiga pengganti (server, salinan lokal, pengunduh foto). Scope memakai Dispatchers.Unconfined seperti tes
 * controller lain, sehingga setiap `launch` selesai sebelum pemanggilnya kembali kecuali sengaja ditahan ([gate]).
 * Belum dijalankan di sandbox (tanpa compiler); jalankan `./gradlew :app:testDebugUnitTest`.
 */
class ProfileControllerTest {

    private class FakeStore : ProfileStore {
        val rows = mutableMapOf<String, UserProfile>()
        var failFetch = false
        var failUpdate = false
        /** true = server menerima perintah tetapi tidak mengubah baris (mis. RLS menolak diam-diam). */
        var ignoreUpdate = false
        var gate: CompletableDeferred<Unit>? = null
        var updates = 0

        override suspend fun fetch(userId: String): UserProfile? {
            gate?.await()
            if (failFetch) throw RuntimeException("offline")
            return rows[userId]
        }

        override suspend fun updateDisplayName(userId: String, name: String) {
            updates++
            if (failUpdate) throw RuntimeException("offline")
            if (ignoreUpdate) return
            rows[userId] = (rows[userId] ?: UserProfile(null, null)).copy(displayName = name)
        }
    }

    private class FakeCache : ProfileCache {
        var ownerId: String? = null
        var stored: UserProfile? = null
        var cleared = 0
        override fun load(userId: String): UserProfile? = if (ownerId == userId) stored else null
        override fun save(userId: String, profile: UserProfile) { ownerId = userId; stored = profile }
        override fun clear() { ownerId = null; stored = null; cleared++ }
    }

    private class FakeAvatars : AvatarSource {
        val requested = mutableListOf<String>()
        override suspend fun load(url: String): Bitmap? { requested += url; return null }
    }

    private class Rig(user: AuthUser? = null) {
        val auth = MutableStateFlow(user)
        val store = FakeStore()
        val cache = FakeCache()
        val avatars = FakeAvatars()
        val controller = ProfileController(CoroutineScope(Dispatchers.Unconfined), auth, store, cache, avatars)
    }

    private val u1 = AuthUser("u1", "satu@example.com", "tok")
    private val u2 = AuthUser("u2", "dua@example.com", "tok")

    @Test
    fun `tanpa login tidak ada profil dan tidak ada nama sapaan`() = runBlocking {
        val r = Rig(user = null)
        assertNull(r.controller.profile.value)
        assertNull(r.controller.greetingName.value)
        assertEquals(0, r.store.updates)
    }

    @Test
    fun `setelah masuk salinan lokal tampil lebih dulu lalu diganti data server`() = runBlocking {
        val r = Rig()
        r.cache.save("u1", UserProfile("Lama", null))
        r.store.rows["u1"] = UserProfile("William Hartono", null)
        val gate = CompletableDeferred<Unit>()
        r.store.gate = gate

        r.auth.value = u1
        assertEquals("Lama", r.controller.profile.value?.displayName)
        assertEquals("Lama", r.controller.greetingName.value)

        gate.complete(Unit)
        assertEquals("William Hartono", r.controller.profile.value?.displayName)
        assertEquals("William", r.controller.greetingName.value)
        assertEquals("William Hartono", r.cache.stored?.displayName)
    }

    @Test
    fun `gagal mengambil dari server tidak menghapus salinan dan tidak menampilkan galat`() = runBlocking {
        val r = Rig()
        r.cache.save("u1", UserProfile("Siti", null))
        r.store.failFetch = true
        r.auth.value = u1
        assertEquals("Siti", r.controller.profile.value?.displayName)
        assertNull(r.controller.error.value)
    }

    @Test
    fun `salinan milik akun lain tidak dipakai`() = runBlocking {
        val r = Rig()
        r.cache.save("u1", UserProfile("Pemilik Satu", null))
        r.store.failFetch = true
        r.auth.value = u2
        assertNull(r.controller.profile.value)
    }

    @Test
    fun `keluar mengosongkan profil dan sapaan`() = runBlocking {
        val r = Rig()
        r.store.rows["u1"] = UserProfile("Budi Santoso", null)
        r.auth.value = u1
        assertEquals("Budi", r.controller.greetingName.value)
        r.auth.value = null
        assertNull(r.controller.profile.value)
        assertNull(r.controller.greetingName.value)
    }

    @Test
    fun `forget menghapus salinan lokal dan tampilan`() = runBlocking {
        val r = Rig()
        r.store.rows["u1"] = UserProfile("Budi", null)
        r.auth.value = u1
        r.controller.forget()
        assertEquals(1, r.cache.cleared)
        assertNull(r.controller.profile.value)
        assertNull(r.controller.avatar.value)
    }

    @Test
    fun `simpan nama merapikan, menyimpan ke server, memperbarui salinan dan sapaan`() = runBlocking {
        val r = Rig()
        r.store.rows["u1"] = UserProfile("Nama Google", null)
        r.auth.value = u1
        r.controller.saveDisplayName("  Wili   Aam  ")
        assertEquals("Wili Aam", r.store.rows["u1"]?.displayName)
        assertEquals("Wili Aam", r.controller.profile.value?.displayName)
        assertEquals("Wili Aam", r.cache.stored?.displayName)
        assertEquals("Wili", r.controller.greetingName.value)
        assertNull(r.controller.error.value)
        assertFalse(r.controller.saving.value)
    }

    @Test
    fun `nama kosong ditolak tanpa menghubungi server`() = runBlocking {
        val r = Rig()
        r.store.rows["u1"] = UserProfile("Budi", null)
        r.auth.value = u1
        r.controller.saveDisplayName("   ")
        assertNotNull(r.controller.error.value)
        assertEquals(0, r.store.updates)
        assertEquals("Budi", r.controller.profile.value?.displayName)
    }

    @Test
    fun `nama lebih dari 80 karakter ditolak`() = runBlocking {
        val r = Rig()
        r.store.rows["u1"] = UserProfile("Budi", null)
        r.auth.value = u1
        r.controller.saveDisplayName("a".repeat(81))
        assertNotNull(r.controller.error.value)
        assertEquals(0, r.store.updates)
    }

    @Test
    fun `simpan nama tanpa login ditolak`() = runBlocking {
        val r = Rig(user = null)
        r.controller.saveDisplayName("Budi")
        assertEquals("Masuk terlebih dahulu untuk menyimpan nama.", r.controller.error.value)
        assertEquals(0, r.store.updates)
    }

    @Test
    fun `gagal menyimpan melaporkan galat dan nama lama tetap`() = runBlocking {
        val r = Rig()
        r.store.rows["u1"] = UserProfile("Budi", null)
        r.auth.value = u1
        r.store.failUpdate = true
        r.controller.saveDisplayName("Baru")
        assertTrue(r.controller.error.value!!.startsWith("Nama belum tersimpan"))
        assertEquals("Budi", r.controller.profile.value?.displayName)
        assertFalse(r.controller.saving.value)
    }

    @Test
    fun `server yang diam-diam tidak mengubah baris dilaporkan sebagai gagal`() = runBlocking {
        val r = Rig()
        r.store.rows["u1"] = UserProfile("Budi", null)
        r.auth.value = u1
        r.store.ignoreUpdate = true
        r.controller.saveDisplayName("Baru")
        assertTrue(r.controller.error.value!!.startsWith("Nama belum tersimpan"))
        assertEquals("Budi", r.controller.profile.value?.displayName)
        assertEquals("Budi", r.cache.stored?.displayName ?: "Budi")
    }

    @Test
    fun `galat dihapus setelah dibaca dan hilang saat simpan berikutnya dimulai`() = runBlocking {
        val r = Rig()
        r.store.rows["u1"] = UserProfile("Budi", null)
        r.auth.value = u1
        r.controller.saveDisplayName("")
        assertNotNull(r.controller.error.value)
        r.controller.clearError()
        assertNull(r.controller.error.value)
        r.controller.saveDisplayName("")
        r.controller.saveDisplayName("Ani")
        assertNull(r.controller.error.value)
        assertEquals("Ani", r.controller.profile.value?.displayName)
    }

    @Test
    fun `foto diminta dari alamat di profil`() = runBlocking {
        val r = Rig()
        r.store.rows["u1"] = UserProfile("Budi", "https://lh3.googleusercontent.com/a/abc")
        r.auth.value = u1
        assertEquals(listOf("https://lh3.googleusercontent.com/a/abc"), r.avatars.requested)
    }

    @Test
    fun `tanpa alamat foto tidak ada permintaan unduhan`() = runBlocking {
        val r = Rig()
        r.store.rows["u1"] = UserProfile("Budi", null)
        r.auth.value = u1
        assertTrue(r.avatars.requested.isEmpty())
        assertNull(r.controller.avatar.value)
    }
}
