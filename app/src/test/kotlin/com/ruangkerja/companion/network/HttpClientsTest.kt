package com.ruangkerja.companion.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * [BARU, 30 Nov — audit SOLID DIP, langkah 1] Menjaga dua hal: batas waktu tiap klien SAMA dengan sebelum disatukan,
 * dan ketiga klien berbagi connection pool + dispatcher (itu inti penyatuannya). Murni JVM, tanpa jaringan.
 * Belum dijalankan di sandbox (tanpa compiler); jalankan `./gradlew :app:testDebugUnitTest`.
 */
class HttpClientsTest {

    @Test
    fun `klien ai punya batas waktu 30-75-90 detik`() {
        assertEquals(30_000, HttpClients.ai.connectTimeoutMillis)
        assertEquals(75_000, HttpClients.ai.readTimeoutMillis)
        assertEquals(90_000, HttpClients.ai.callTimeoutMillis)
    }

    @Test
    fun `klien kalender punya batas waktu 30-30 detik tanpa batas panggilan`() {
        assertEquals(30_000, HttpClients.calendar.connectTimeoutMillis)
        assertEquals(30_000, HttpClients.calendar.readTimeoutMillis)
        assertEquals(0, HttpClients.calendar.callTimeoutMillis)
    }

    @Test
    fun `klien pembaca web punya batas waktu 20-40 detik tanpa batas panggilan`() {
        assertEquals(20_000, HttpClients.webReader.connectTimeoutMillis)
        assertEquals(40_000, HttpClients.webReader.readTimeoutMillis)
        assertEquals(0, HttpClients.webReader.callTimeoutMillis)
    }

    @Test
    fun `klien gambar profil punya batas waktu 15-20-30 detik dan tidak mengikuti pengalihan https ke http`() {
        assertEquals(15_000, HttpClients.image.connectTimeoutMillis)
        assertEquals(20_000, HttpClients.image.readTimeoutMillis)
        assertEquals(30_000, HttpClients.image.callTimeoutMillis)
        assertFalse(HttpClients.image.followSslRedirects)
    }

    @Test
    fun `semua klien berbagi connection pool dan dispatcher`() {
        assertSame(HttpClients.ai.connectionPool, HttpClients.calendar.connectionPool)
        assertSame(HttpClients.ai.connectionPool, HttpClients.webReader.connectionPool)
        assertSame(HttpClients.ai.dispatcher, HttpClients.calendar.dispatcher)
        assertSame(HttpClients.ai.dispatcher, HttpClients.webReader.dispatcher)
        assertSame(HttpClients.ai.connectionPool, HttpClients.image.connectionPool)
        assertSame(HttpClients.ai.dispatcher, HttpClients.image.dispatcher)
    }
}
