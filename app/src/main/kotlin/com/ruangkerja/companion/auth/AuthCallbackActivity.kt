package com.ruangkerja.companion.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.ruangkerja.companion.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * [BARU, 8 Des — v2.2.118, login baru] Pintu masuk deep link `com.ruangkerja.companion://login-callback` (lihat [AuthLinks]).
 * Peramban (login Discord/Facebook) dan aplikasi email (konfirmasi email, atur ulang kata sandi) membuka activity ini.
 * Tanpa tampilan: menyerahkan tautan ke SDK Supabase di thread latar, lalu membawa [MainActivity] ke depan dan selesai.
 *
 * Sengaja activity terpisah, bukan `MainActivity` diberi filter intent: mengubah `launchMode` MainActivity akan memengaruhi
 * pembukaan dari notifikasi (extra dibaca hanya di onCreate), dan tanpa itu deep link membuat salinan kedua MainActivity.
 */
class AuthCallbackActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val callback = intent
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        lifecycleScope.launch {
            withContext(Dispatchers.Default) {
                runCatching { SupabaseAuthManager.handleDeepLink(callback, prefs) }
            }
            startActivity(
                Intent(this@AuthCallbackActivity, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            )
            finish()
        }
    }
}
