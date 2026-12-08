package com.ruangkerja.companion.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotifyThrottleTest {

    @Test
    fun `panggilan pertama selalu diizinkan, termasuk pada waktu 0`() {
        assertTrue(NotifyThrottle(15_000L).shouldNotify(0L))
    }

    @Test
    fun `panggilan dalam jeda ditolak dan tidak memperpanjang jeda`() {
        val t = NotifyThrottle(15_000L)
        assertTrue(t.shouldNotify(1_000L))
        assertFalse(t.shouldNotify(5_000L))
        assertFalse(t.shouldNotify(15_999L))
        assertTrue("jeda dihitung dari pemberitahuan terakhir yang diizinkan", t.shouldNotify(16_000L))
    }

    @Test
    fun `tepat di batas jeda diizinkan, lalu jeda baru dimulai`() {
        val t = NotifyThrottle(10L)
        assertTrue(t.shouldNotify(100L))
        assertTrue(t.shouldNotify(110L))
        assertFalse(t.shouldNotify(119L))
    }
}
