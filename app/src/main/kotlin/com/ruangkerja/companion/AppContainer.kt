package com.ruangkerja.companion

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import com.ruangkerja.companion.auth.AuthSession
import com.ruangkerja.companion.auth.SupabaseAuthManager
import com.ruangkerja.companion.auth.SupabaseAuthSession
import com.ruangkerja.companion.data.AppRepository
import com.ruangkerja.companion.data.db.LocalStorage
import com.ruangkerja.companion.data.profile.AvatarLoader
import com.ruangkerja.companion.data.profile.AvatarSource
import com.ruangkerja.companion.data.profile.PrefsProfileCache
import com.ruangkerja.companion.data.profile.ProfileCache
import com.ruangkerja.companion.data.profile.ProfileStore
import com.ruangkerja.companion.data.profile.SupabaseProfileStore
import com.ruangkerja.companion.data.sync.CloudSync
import com.ruangkerja.companion.data.sync.FileSyncMetaStore
import com.ruangkerja.companion.data.sync.SyncManager
import com.ruangkerja.companion.data.sync.SyncMetaStore
import com.ruangkerja.companion.network.AiEngine
import com.ruangkerja.companion.network.HttpClients
import com.ruangkerja.companion.network.JinaExtractor
import com.ruangkerja.companion.network.WebContentExtractor
import java.io.File

/**
 * [BARU, 4 Des — audit SOLID DIP, langkah 8] Composition root: satu-satunya tempat yang tahu kelas konkret mana yang
 * dipakai dan cara merakitnya (penyimpanan lokal, repository, sesi login, AI, pengambil isi web, sinkronisasi cloud).
 * `AppViewModel` mengambil semuanya dari sini, bukan membuatnya sendiri.
 *
 * (Bagian ini dicatat selesai di v2.2.92, tetapi berkasnya ternyata tidak pernah ada di proyek; dibuat di sini.)
 *
 * Semua `lazy`: receiver alarm (boot, pengingat) yang menghidupkan proses tidak membuat penyimpanan data, sesi login,
 * atau klien AI; semuanya baru dibuat saat `AppViewModel` pertama kali dibuat, sama seperti sebelumnya. Satu instans per
 * proses (dimiliki [RkrApplication]), jadi `LocalStorage` tidak lagi dibuat ulang tiap `AppViewModel` baru.
 */
class AppContainer(private val app: Application) {

    val prefs: SharedPreferences by lazy { app.getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }

    val syncMeta: SyncMetaStore by lazy { FileSyncMetaStore(app) }

    val repository: AppRepository by lazy { AppRepository(LocalStorage(app), syncMeta) }

    /** Membuatnya tidak menyentuh `SupabaseAuthManager` (lihat `SupabaseAuthSession`; perbaikan startup v2.2.94). */
    val authSession: AuthSession by lazy { SupabaseAuthSession { prefs } }

    val ai: AiEngine by lazy { AiEngine(app, authSession) }

    /** Kunci Jina dibaca TIAP permintaan dan hanya dipakai bila Fitur Lanjutan aktif (sama seperti kunci AI pribadi). */
    val webExtractor: WebContentExtractor by lazy {
        JinaExtractor(apiKey = { if (ai.advancedEnabled) ai.jinaApiKey.ifBlank { null } else null })
    }

    /** Klien Supabase diminta lewat fungsi supaya baru dibuat saat sinkron pertama dijalankan (lihat `SyncManager`). */
    val cloudSync: CloudSync by lazy { SyncManager(repository, syncMeta, authSession) { SupabaseAuthManager.client } }

    // [BARU, 6 Des — v2.2.111, halaman Akun] Profil pengguna (nama tampilan dan foto): server, salinan di perangkat, dan
    // pengunduh foto. Klien Supabase juga diminta lewat fungsi (dibuat saat dipakai pertama kali).
    val profileStore: ProfileStore by lazy { SupabaseProfileStore { SupabaseAuthManager.client } }
    val profileCache: ProfileCache by lazy { PrefsProfileCache(prefs) }
    val avatarSource: AvatarSource by lazy { AvatarLoader(HttpClients.image, File(app.cacheDir, "avatars")) }
}
