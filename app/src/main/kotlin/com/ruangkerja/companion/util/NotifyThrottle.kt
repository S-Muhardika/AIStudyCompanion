package com.ruangkerja.companion.util

/**
 * [BARU, 5 Des — audit fondasi data] Pembatas laju untuk pemberitahuan yang bisa datang bertubi-tubi, misalnya
 * kegagalan menulis saat simpan otomatis editor (tiap beberapa ratus milidetik). Murni (waktu dikirim dari luar)
 * sehingga dapat diuji tanpa Android.
 */
internal class NotifyThrottle(private val minIntervalMs: Long) {
    private var last: Long? = null

    /** `true` bila pemberitahuan boleh ditampilkan sekarang; panggilan yang diizinkan memulai jeda baru. */
    fun shouldNotify(nowMs: Long): Boolean {
        val previous = last
        if (previous != null && nowMs - previous < minIntervalMs) return false
        last = nowMs
        return true
    }
}
