package com.ruangkerja.companion.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Looper
import android.provider.MediaStore
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ═══════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 26 Nov — app v2.2.60 "nyangkut di splash lalu ditendang keluar", logcat AndroidIDE
// tidak bisa dinyalakan] Pencatat diagnostik startup MINIMAL, supaya kali berikutnya ada BUKTI
// (bukan tebakan statis lagi). Dua hal saja:
//   1. Exception yang tak tertangani di thread mana pun → ditulis sebagai file teks
//      `rkr-diagnostik-<waktu>.txt` di folder UNDUH (Downloads) HP, lalu diteruskan ke handler
//      bawaan (app tetap crash seperti biasa — ini hanya MENCATAT, tidak menelan error).
//   2. "Jaga main thread": kalau komposisi pertama belum selesai dalam [HANG_MS], tumpukan
//      pemanggilan main thread dicatat ke file yang sama — menunjukkan DI MANA ia macet.
// Tulis ke Downloads lewat MediaStore (Android 10+, tanpa izin tambahan; di Android 9 ke bawah
// tidak menulis apa-apa). SEMUA jalur dibungkus try/catch: pencatat ini tidak boleh jadi
// penyebab crash baru. Dihapus kapan saja dengan membuang 3 baris pemanggilnya di MainActivity.kt.
// [BELUM DIUJI DI COMPILER]
// ═══════════════════════════════════════════════════════════════════════════════════════════
object StartupDiagnostics {
    private const val HANG_MS = 6000L
    private val breadcrumbs = ArrayList<String>()
    @Volatile private var firstCompositionDone = false
    @Volatile private var installed = false

    private fun stamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    @Synchronized
    fun note(msg: String) {
        breadcrumbs.add("${stamp()}  $msg")
    }

    /** Dipanggil sedini mungkin di MainActivity.onCreate. Aman dipanggil berulang. */
    fun install(context: Context) {
        try {
            if (installed) return
            installed = true
            val appContext = context.applicationContext ?: context
            note("onCreate dimulai (SDK ${Build.VERSION.SDK_INT}, ${Build.MANUFACTURER} ${Build.MODEL})")

            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    val sw = StringWriter()
                    throwable.printStackTrace(PrintWriter(sw))
                    writeReport(appContext, "CRASH di thread '${thread.name}'", sw.toString())
                } catch (_: Throwable) {
                }
                previous?.uncaughtException(thread, throwable)
            }

            val mainThread = Looper.getMainLooper().thread
            Thread({
                try {
                    Thread.sleep(HANG_MS)
                    if (!firstCompositionDone) {
                        val trace = mainThread.stackTrace.joinToString("\n") { "    at $it" }
                        writeReport(appContext, "MAIN THREAD BELUM SELESAI KOMPOSISI PERTAMA setelah ${HANG_MS} ms", "Main thread macet di:\n$trace")
                    }
                } catch (_: Throwable) {
                }
            }, "rkr-startup-watchdog").apply { isDaemon = true }.start()
        } catch (_: Throwable) {
        }
    }

    /** Dipanggil dari LaunchedEffect pertama di setContent — artinya komposisi pertama selesai. */
    fun markFirstComposition() {
        firstCompositionDone = true
        note("komposisi pertama selesai")
    }

    @Synchronized
    private fun writeReport(context: Context, title: String, body: String) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
            val sb = StringBuilder()
            sb.append("RKR diagnostik — ").append(title).append('\n')
            sb.append("Waktu: ").append(stamp()).append('\n')
            sb.append("Jejak startup:\n")
            for (b in breadcrumbs) sb.append("  ").append(b).append('\n')
            sb.append('\n').append(body).append('\n')
            val name = "rkr-diagnostik-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
            context.contentResolver.openOutputStream(uri)?.use { it.write(sb.toString().toByteArray(Charsets.UTF_8)) }
        } catch (_: Throwable) {
        }
    }
}
