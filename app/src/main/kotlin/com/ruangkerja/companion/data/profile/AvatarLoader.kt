package com.ruangkerja.companion.data.profile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

/** Sumber gambar foto profil. Controller hanya mengenal antarmuka ini (tes memakai pengganti tanpa jaringan). */
interface AvatarSource {
    /** Bitmap foto dari [url], atau null bila tidak aman, gagal diunduh, atau bukan gambar. Tidak melempar exception. */
    suspend fun load(url: String): Bitmap?
}

/** Sisi terpanjang foto setelah dikecilkan; foto tampil paling besar 72 dp, jadi 256 px sudah cukup tajam. */
internal const val AVATAR_TARGET_PX = 256

/** Batas ukuran unduhan foto. */
internal const val AVATAR_MAX_BYTES = 2 * 1024 * 1024

/**
 * Faktor pengecilan (pangkat dua) untuk `BitmapFactory.Options.inSampleSize` agar sisi terpanjang gambar tidak jauh di
 * atas [target]. Fungsi murni supaya bisa diuji.
 */
internal fun sampleSizeFor(width: Int, height: Int, target: Int = AVATAR_TARGET_PX): Int {
    var sample = 1
    val longest = maxOf(width, height)
    while (longest / (sample * 2) >= target) sample *= 2
    return sample
}

/**
 * [BARU, 6 Des — v2.2.111] Mengunduh foto profil (URL dari Google, disimpan server di `profiles.avatar_url`). Tanpa
 * pustaka gambar tambahan: OkHttp + BitmapFactory sudah cukup untuk satu foto kecil.
 *
 * Aturan keamanan dan hemat data:
 *  - hanya https ([isSafeAvatarUrl]); klien [HttpClients.image] juga tidak mengikuti pengalihan https → http;
 *  - unduhan dibatasi [AVATAR_MAX_BYTES], dibaca bertahap sehingga tidak pernah memuat berkas besar ke memori;
 *  - hasil disimpan di cache memori (8 foto) dan di cache disk (`cacheDir/avatars`, nama berkas = hash URL), jadi foto
 *    tidak diunduh ulang tiap aplikasi dibuka. Folder cacheDir boleh dibersihkan sistem kapan saja.
 */
internal class AvatarLoader(private val client: OkHttpClient, private val dir: File) : AvatarSource {

    private val memory = LruCache<String, Bitmap>(8)

    override suspend fun load(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (!isSafeAvatarUrl(url)) return@withContext null
        memory.get(url)?.let { return@withContext it }
        try {
            val file = File(dir, sha256(url))
            val bytes = if (file.isFile && file.length() > 0 && file.length() <= AVATAR_MAX_BYTES) file.readBytes() else download(url)?.also { saveToDisk(file, it) }
            val bitmap = bytes?.let { decode(it) }
            if (bitmap != null) memory.put(url, bitmap)
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    private fun download(url: String): ByteArray? =
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            val body = response.body
            if (!response.isSuccessful || body == null || body.contentLength() > AVATAR_MAX_BYTES) {
                null
            } else {
                readLimited(body.byteStream())
            }
        }

    /** Membaca stream paling banyak [AVATAR_MAX_BYTES]; null bila isinya lebih besar dari itu. */
    private fun readLimited(stream: java.io.InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        stream.use { input ->
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > AVATAR_MAX_BYTES) return null
            }
        }
        return out.toByteArray()
    }

    private fun saveToDisk(file: File, bytes: ByteArray) {
        try {
            dir.mkdirs()
            file.writeBytes(bytes)
        } catch (e: Exception) {
            // Cache disk hanya penghemat; gagal menulis tidak boleh menggagalkan tampilan foto.
        }
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight) }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
