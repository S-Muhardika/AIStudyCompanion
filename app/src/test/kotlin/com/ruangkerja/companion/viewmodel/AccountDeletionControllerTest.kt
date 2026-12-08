package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.sync.CloudSync
import com.ruangkerja.companion.data.sync.SyncResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * [BARU, 7 Des — v2.2.116, hapus akun] AccountDeletionController diuji dengan pengganti `CloudSync` (tanpa Supabase dan
 * jaringan). Scope memakai Dispatchers.Unconfined seperti tes controller lain; [FakeCloud.gate] menahan permintaan
 * supaya keadaan "sedang menghapus" bisa diperiksa. Belum dijalankan di sandbox (tanpa compiler);
 * jalankan `./gradlew :app:testDebugUnitTest`.
 */
class AccountDeletionControllerTest {

    private class FakeCloud : CloudSync {
        var result: Result<Unit> = Result.success(Unit)
        var gate: CompletableDeferred<Unit>? = null
        var calls = 0

        override suspend fun deleteAccount(): Result<Unit> {
            calls++
            gate?.await()
            return result
        }

        override suspend fun syncNow(): SyncResult = throw UnsupportedOperationException()
        override suspend fun switchAccountAndPullFresh(filesDir: File): SyncResult = throw UnsupportedOperationException()
    }

    private class Rig {
        val cloud = FakeCloud()
        var deletedCallbacks = 0
        val controller = AccountDeletionController(CoroutineScope(Dispatchers.Unconfined), cloud) { deletedCallbacks++ }
    }

    @Test
    fun `sukses memanggil onDeleted sekali dan tidak meninggalkan galat`() = runBlocking {
        val r = Rig()
        r.controller.delete()
        assertEquals(1, r.cloud.calls)
        assertEquals(1, r.deletedCallbacks)
        assertNull(r.controller.error.value)
        assertFalse(r.controller.deleting.value)
    }

    @Test
    fun `gagal melaporkan galat dan tidak memanggil onDeleted`() = runBlocking {
        val r = Rig()
        r.cloud.result = Result.failure(RuntimeException("offline"))
        r.controller.delete()
        assertEquals(0, r.deletedCallbacks)
        val msg = r.controller.error.value
        assertNotNull(msg)
        assertTrue(msg!!.contains("Akun belum terhapus"))
        assertTrue(msg.contains("offline"))
        assertFalse(r.controller.deleting.value)
    }

    @Test
    fun `gagal tanpa pesan tetap menghasilkan galat yang bisa dibaca`() = runBlocking {
        val r = Rig()
        r.cloud.result = Result.failure(RuntimeException())
        r.controller.delete()
        assertEquals("Akun belum terhapus. Periksa koneksi internet lalu coba lagi.", r.controller.error.value)
    }

    @Test
    fun `selama berjalan menandai deleting dan mengabaikan panggilan kedua`() = runBlocking {
        val r = Rig()
        val gate = CompletableDeferred<Unit>()
        r.cloud.gate = gate

        r.controller.delete()
        assertTrue(r.controller.deleting.value)
        r.controller.delete()
        assertEquals(1, r.cloud.calls)

        gate.complete(Unit)
        assertFalse(r.controller.deleting.value)
        assertEquals(1, r.deletedCallbacks)
    }

    @Test
    fun `mencoba lagi setelah gagal membersihkan galat lama`() = runBlocking {
        val r = Rig()
        r.cloud.result = Result.failure(RuntimeException("offline"))
        r.controller.delete()
        assertNotNull(r.controller.error.value)

        r.cloud.result = Result.success(Unit)
        r.controller.delete()
        assertNull(r.controller.error.value)
        assertEquals(1, r.deletedCallbacks)
        assertEquals(2, r.cloud.calls)
    }

    @Test
    fun `clearError mengosongkan galat`() = runBlocking {
        val r = Rig()
        r.cloud.result = Result.failure(RuntimeException("x"))
        r.controller.delete()
        r.controller.clearError()
        assertNull(r.controller.error.value)
    }
}
