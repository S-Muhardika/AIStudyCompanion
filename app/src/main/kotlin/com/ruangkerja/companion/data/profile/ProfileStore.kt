package com.ruangkerja.companion.data.profile

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * [BARU, 6 Des — v2.2.111] Pintu ke profil di server. Antarmuka ini yang dilihat controller, sehingga tes memakai
 * pengganti tanpa jaringan (pola sama seperti `CloudSync`).
 */
interface ProfileStore {
    /** Profil milik [userId], atau null bila barisnya tidak ada. Melempar exception bila jaringan/server gagal. */
    suspend fun fetch(userId: String): UserProfile?

    /** Menyimpan nama tampilan. Pemanggil sudah merapikan nama lewat [normalizeDisplayName]. */
    suspend fun updateDisplayName(userId: String, name: String)
}

/**
 * Baris `profiles` apa adanya. Semua kolom dimodelkan (termasuk `created_at` dan `updated_at`) supaya decode tidak
 * bergantung pada pengaturan "abaikan kolom tak dikenal". Kolom nama dan foto boleh null di database, jadi boleh
 * punya nilai bawaan (aturan K-24 hanya melarang bawaan untuk kolom NOT NULL).
 */
@Serializable
internal class RemoteProfile(
    val id: String,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

/**
 * Implementasi Supabase. RLS membatasi baca ke baris sendiri (`profiles_select_own`) dan ubah ke baris sendiri
 * (`profiles_update_own`); hak UPDATE kolom hanya `display_name` dan `avatar_url`. Filter `id` tetap dipasang sebagai
 * lapisan tambahan, seperti pada tombstone di `SyncManager`. Klien diminta lewat fungsi supaya baru dibuat saat dipakai
 * (lihat perbaikan startup v2.2.94).
 */
internal class SupabaseProfileStore(private val remote: () -> SupabaseClient) : ProfileStore {

    override suspend fun fetch(userId: String): UserProfile? = withContext(Dispatchers.IO) {
        val row = remote().from("profiles").select { filter { eq("id", userId) } }.decodeList<RemoteProfile>().firstOrNull()
        row?.let { UserProfile(displayName = it.displayName, avatarUrl = it.avatarUrl) }
    }

    override suspend fun updateDisplayName(userId: String, name: String) {
        withContext(Dispatchers.IO) {
            remote().from("profiles").update({ set("display_name", name) }) { filter { eq("id", userId) } }
            Unit
        }
    }
}
