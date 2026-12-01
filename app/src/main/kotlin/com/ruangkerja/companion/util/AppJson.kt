package com.ruangkerja.companion.util

import kotlinx.serialization.json.Json

/**
 * [BARU, 30 Nov — audit SOLID DIP, langkah 1] Konfigurasi Json bersama. Dulu 11 instance `Json { ignoreUnknownKeys = true }`
 * tersebar di LocalStorage, SyncMetaStore, tiga klien jaringan, MindMapCodec, dua receiver, dan AppViewModel; semuanya
 * berkonfigurasi sama, jadi cukup satu. `Json` aman dipakai antar-thread.
 */
internal val AppJson = Json { ignoreUnknownKeys = true }

/** Untuk berkas yang dibaca manusia (cadangan sebelum ganti akun). */
internal val AppJsonPretty = Json { ignoreUnknownKeys = true; prettyPrint = true }
