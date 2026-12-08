package com.ruangkerja.companion.data.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [BARU, 6 Des — v2.2.111, halaman Akun] Aturan murni profil: merapikan nama, nama depan untuk sapaan, huruf avatar,
 * kelayakan URL foto, dan faktor pengecilan gambar. Tanpa Android dan tanpa jaringan.
 * Belum dijalankan di sandbox (tanpa compiler); jalankan `./gradlew :app:testDebugUnitTest`.
 */
class ProfileModelsTest {

    @Test
    fun `nama dirapikan spasinya dan karakter kontrolnya dibuang`() {
        assertEquals("William Hartono", normalizeDisplayName("  William \t  Hartono \n"))
        assertEquals("Budi", normalizeDisplayName("Bu\u0000di"))
    }

    @Test
    fun `nama kosong atau kelewat panjang ditolak`() {
        assertNull(normalizeDisplayName(""))
        assertNull(normalizeDisplayName("   \n\t "))
        assertNull(normalizeDisplayName("a".repeat(DISPLAY_NAME_MAX + 1)))
    }

    @Test
    fun `nama tepat 80 karakter diterima`() {
        val name = "a".repeat(DISPLAY_NAME_MAX)
        assertEquals(name, normalizeDisplayName(name))
    }

    @Test
    fun `nama depan diambil dari kata pertama`() {
        assertEquals("William", firstName("William Hartono"))
        assertEquals("Siti", firstName("  Siti  "))
        assertEquals("Budi", firstName("Budi"))
    }

    @Test
    fun `nama depan null bila nama kosong`() {
        assertNull(firstName(null))
        assertNull(firstName(""))
        assertNull(firstName("   "))
    }

    @Test
    fun `huruf avatar dari nama dulu lalu email`() {
        assertEquals("W", initialOf("william", "x@y.z"))
        assertEquals("S", initialOf("  siti", null))
        assertEquals("A", initialOf(null, "ani@y.z"))
        assertEquals("A", initialOf("", "ani@y.z"))
    }

    @Test
    fun `huruf avatar melewati tanda baca dan null bila tidak ada`() {
        assertEquals("R", initialOf("-- rani", null))
        assertNull(initialOf(null, null))
        assertNull(initialOf("  ", "@@"))
    }

    @Test
    fun `hanya https yang aman dipakai untuk foto`() {
        assertTrue(isSafeAvatarUrl("https://lh3.googleusercontent.com/a/abc=s96-c"))
        assertTrue(isSafeAvatarUrl("HTTPS://example.com/a.png"))
        assertFalse(isSafeAvatarUrl("http://example.com/a.png"))
        assertFalse(isSafeAvatarUrl("file:///sdcard/a.png"))
        assertFalse(isSafeAvatarUrl("javascript:alert(1)"))
        assertFalse(isSafeAvatarUrl(null))
        assertFalse(isSafeAvatarUrl(""))
    }

    @Test
    fun `url foto yang terlalu panjang ditolak`() {
        val ok = "https://example.com/" + "a".repeat(AVATAR_URL_MAX - 20)
        assertTrue(ok.length <= AVATAR_URL_MAX)
        assertTrue(isSafeAvatarUrl(ok))
        assertFalse(isSafeAvatarUrl(ok + "aaaaaaaaaaaaaaaaaaaaaaaa"))
    }

    @Test
    fun `faktor pengecilan gambar pangkat dua dan tidak membuat gambar lebih kecil dari target`() {
        assertEquals(1, sampleSizeFor(200, 200))
        assertEquals(1, sampleSizeFor(256, 256))
        assertEquals(2, sampleSizeFor(512, 300))
        assertEquals(4, sampleSizeFor(1024, 800))
        assertEquals(8, sampleSizeFor(2048, 2048))
        // Sisi terpanjang setelah dikecilkan selalu >= target selama gambar aslinya >= target.
        for (side in listOf(257, 511, 512, 700, 1500, 4000)) {
            val s = sampleSizeFor(side, 10)
            assertTrue(side / s >= AVATAR_TARGET_PX)
        }
    }
}
