package com.ruangkerja.companion.data.profile

// ─────────────────────────────────────────────────────────────────────────
// [BARU, 6 Des — v2.2.111, halaman Akun] Model dan aturan murni untuk profil pengguna (nama tampilan dan foto).
// Sumber kebenaran adalah tabel `profiles` di Supabase (display_name ≤ 80 karakter, avatar_url https ≤ 2048 karakter).
// Berkas ini tidak menyentuh Android maupun jaringan, jadi seluruh aturannya diuji di JVM (ProfileModelsTest).
// ─────────────────────────────────────────────────────────────────────────

/** Profil pengguna yang sedang masuk. Keduanya boleh kosong. */
data class UserProfile(val displayName: String?, val avatarUrl: String?)

/** Batas panjang nama; sama dengan CHECK constraint `profiles.display_name` di server. */
const val DISPLAY_NAME_MAX = 80

/** Batas panjang URL foto; sama dengan CHECK constraint `profiles.avatar_url` di server. */
const val AVATAR_URL_MAX = 2048

/**
 * Merapikan nama yang diketik: spasi berulang, tab, dan baris baru menjadi satu spasi, karakter kontrol dibuang, ujung
 * dipangkas. Mengembalikan null bila hasilnya kosong atau lebih dari [DISPLAY_NAME_MAX] karakter (server akan menolaknya).
 */
fun normalizeDisplayName(raw: String): String? {
    val cleaned = raw.replace(Regex("\\s+"), " ").filterNot { it.isISOControl() }.trim()
    return if (cleaned.isEmpty() || cleaned.length > DISPLAY_NAME_MAX) null else cleaned
}

/** Kata pertama dari nama untuk sapaan ("William Hartono" → "William"); null bila nama kosong. */
fun firstName(displayName: String?): String? =
    displayName?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.takeIf { it.isNotEmpty() }

/**
 * Huruf untuk avatar pengganti saat foto belum ada: huruf atau angka pertama dari nama, kalau tidak ada dari email.
 * Null bila keduanya tidak punya karakter yang cocok (tampilan memakai ikon).
 */
fun initialOf(displayName: String?, email: String?): String? {
    fun pick(s: String?): String? = s?.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()
    return pick(displayName) ?: pick(email)
}

/** Foto profil hanya diambil dari https dengan panjang wajar (lihat [AVATAR_URL_MAX]); tidak pernah http atau skema lain. */
fun isSafeAvatarUrl(url: String?): Boolean =
    url != null && url.length <= AVATAR_URL_MAX && url.startsWith("https://", ignoreCase = true)
