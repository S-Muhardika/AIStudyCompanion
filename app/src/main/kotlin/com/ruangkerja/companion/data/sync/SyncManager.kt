package com.ruangkerja.companion.data.sync

import com.ruangkerja.companion.auth.AuthSession
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Orkestrasi sinkronisasi cloud: push perubahan lokal -> Supabase, lalu pull perubahan dari
 * Supabase -> lokal. Dipanggil dari AppViewModel.syncNow(), BUKAN langsung dari UI — pola sama
 * persis kayak SupabaseAuthManager (isolasi detail SDK di satu tempat).
 *
 * ⚠️ CATATAN JUJUR: kode di file ini dirancang & ditelusuri hati-hati (termasuk verifikasi
 * sintaks Postgrest-kt v3.x lewat dokumentasi resmi), TAPI belum pernah dites lawan project
 * Supabase beneran — nggak ada akses jaringan/Android SDK buat itu di lingkungan pembuatan kode
 * ini. Kemungkinan titik gesekan paling besar kalau ada error compile: import
 * `io.github.jan.supabase.postgrest.*` yang exact path-nya bisa beda dikit tergantung versi
 * supabase-kt yang ke-pin di build.gradle (nggak ketauan dari zip project, gak ada file gradle-
 * nya). Kalau AndroidIDE nunjukin "unresolved reference" di salah satu baris impor, itu tandanya
 * cuma perlu disesuaikan sama saran auto-complete-nya, BUKAN berarti logikanya salah.
 *
 * URUTAN push MENGIKUTI dependensi foreign key di supabase/schema.sql: workspace duluan, baru
 * chapter (butuh workspace-nya udah ada di server), baru material & flashcard_set (butuh
 * chapter-nya udah ada). Task & draft nggak gantung ke keduanya, aman ditaruh kapan aja. Urutan
 * pull ikut pola yang sama biar konsisten, walau LocalStorage sendiri nggak menegakkan foreign
 * key (jadi urutan pull sebenarnya nggak wajib, cuma buat rapi).
 */
class SyncManager(
    private val repo: SyncLocalStore,
    private val syncMeta: SyncMetaStore,
    // [UBAH, 4 Des — audit SOLID DIP, langkah 5] Sesi login disuntik lewat antarmuka, bukan membaca object SupabaseAuthManager.
    private val auth: AuthSession,
    // Klien Supabase (Postgrest) diminta lewat fungsi supaya baru dibuat saat sinkron pertama dijalankan, bukan saat
    // SyncManager dibuat (pembuatannya berat; lihat perbaikan startup v2.2.94). Perakit mengirim `{ SupabaseAuthManager.client }`.
    private val remote: () -> SupabaseClient
) : CloudSync {

    private val client get() = remote()

    // [BARU, 5 Des — audit SOLID OCP] Entitas yang disinkronkan, satu langkah per entitas (lihat SyncSteps.kt).
    private val steps = syncSteps(repo, syncMeta)

    override suspend fun syncNow(): SyncResult = withContext(Dispatchers.IO) {
        val user = auth.currentUser.value
            ?: return@withContext SyncResult.Failure("Belum login — sinkronisasi butuh akun Google.")
        val userId = user.id
        try {
            // [FIX startup-optimasi] repo.isReady() sekarang cuma nunggu data "inti" (biar
            // Beranda cepet muncul, lihat LocalStorage.kt) — sync butuh LEBIH dari itu (perlu
            // allFlashcardSetsOnce() dkk juga udah kebaca), makanya awaitFullyReady() di sini,
            // bukan isReady() biasa.
            repo.awaitFullyReady()

            val meta = syncMeta.snapshot()
            // [BARU] Perbandingan MURNI LOKAL, TANPA jaringan — kalau akun yang login sekarang
            // beda dari yang terakhir disinkron di HP ini, BERHENTI DI SINI, jangan push/pull
            // apa pun. Lihat SyncModels.kt (SyncMeta.syncedAccountId) & switchAccountAndPullFresh
            // di bawah buat alur resolusinya.
            if (meta.syncedAccountId != null && meta.syncedAccountId != userId) {
                return@withContext SyncResult.AccountMismatch(meta.syncedAccountEmail)
            }

            val watermark = meta.lastSyncedAt
            // [FIX] Jalan tiap sync, sebelum push mulai — murah (cuma filter in-memory kalau
            // gak ada yang perlu dibenerin) dan aman diulang. Nangkep task lama yang
            // workspaceId-nya udah dangling dari SEBELUM deleteWorkspace() punya fix unlink-nya
            // (lihat AppRepository.unlinkDanglingTaskWorkspaceRefs) — kalau dibiarkan, push
            // task ini bakal nabrak foreign key tasks_workspace_id_fkey persis kayak kasus
            // flashcard yatim kemarin.
            repo.unlinkDanglingTaskWorkspaceRefs()

            // Dicatat SEBELUM push/pull mulai (bukan sesudah) — standar buat watermark
            // sinkronisasi inkremental: kalau ada perubahan lokal LAIN yang somehow nyempil PAS
            // sync ini lagi jalan, dia bakal punya updatedAt >= syncStartedAt, jadi tetep kena
            // included di sync BERIKUTNYA (watermark berikutnya = syncStartedAt ini), bukan
            // ketinggalan.
            val syncStartedAt = System.currentTimeMillis()

            // Urutan daftar `steps` = urutan lama (Ruang Kerja, Bab, Materi, flashcard, Tugas, Draf); lihat SyncSteps.kt.
            for (step in steps) step.push(client, userId, watermark, meta)
            pushTombstones(userId, meta.tombstones)

            for (step in steps) step.pull(client, watermark)

            // Watermark & tombstone CUMA di-advance/dikosongkan kalau SEMUA langkah di atas
            // sukses (nggak ada exception) — kalau ada yang gagal di tengah jalan, syncNow()
            // berikutnya otomatis mengulang dari watermark LAMA yang sama, aman di-retry karena
            // upsert & tombstone-push sama-sama idempotent (push ulang data yang identik = no-op
            // efektif, ditolak trigger LWW server kalau timestamp-nya sama).
            syncMeta.update {
                it.copy(
                    lastSyncedAt = syncStartedAt, tombstones = emptyList(),
                    syncedAccountId = userId, syncedAccountEmail = user.email
                )
            }
            SyncResult.Success(syncStartedAt)
        } catch (e: Exception) {
            SyncResult.Failure(e.message ?: "Sinkronisasi gagal karena kesalahan tidak diketahui.")
        }
    }

    /**
     * [BARU] Resolusi buat kasus AccountMismatch — dipanggil user secara EKSPLISIT lewat tombol
     * "Pindah ke Akun Ini" di Settings (SETELAH konfirmasi dialog, TIDAK pernah otomatis).
     *
     * Urutan SENGAJA begini (jangan diubah urutannya):
     *  1. Backup dulu SEMUA data lokal ke file JSON internal (writeLocalBackup) — kalau langkah
     *     ini gagal (exception), berhenti DI SINI, jangan lanjut ke langkah manapun berikutnya.
     *     Data lokal lama masih 100% utuh kalau sampai sini gagal.
     *  2. BARU bersihin semua data lokal (wipeAllLocalDataForAccountSwitch) + reset TOTAL
     *     bookkeeping sync ke SyncMeta() kosong (termasuk syncedAccountId balik ke null).
     *  3. Jalanin syncNow() BIASA — sekarang aman: syncedAccountId null berarti checkAccount di
     *     atas otomatis lolos (dianggap "belum pernah sync, akun manapun boleh"), watermark 0
     *     + lokal kosong berarti PUSH nggak ngirim apa-apa (nggak ada yang "dirty") dan PULL
     *     narik SELURUH histori akun baru dari awal.
     *
     * RISIKO YANG SADAR DIAMBIL: kalau jaringan putus PAS ANTARA langkah 2 dan 3 selesai, lokal
     * bakal keliatan kosong sementara sampai user coba lagi (tinggal tap "Sinkron" ulang — aman
     * di-retry, lihat poin 3). Backup dari langkah 1 tetap ada di penyimpanan internal aplikasi
     * sebagai jaring pengaman kalau ternyata ada yang kelihatan janggal.
     */
    override suspend fun switchAccountAndPullFresh(filesDir: java.io.File): SyncResult = withContext(Dispatchers.IO) {
        val user = auth.currentUser.value
            ?: return@withContext SyncResult.Failure("Belum login.")
        try {
            repo.awaitFullyReady() // sama alasannya kayak di syncNow() - lihat catatan di sana
            val previousEmail = syncMeta.snapshot().syncedAccountEmail
            repo.writeLocalBackup(filesDir, previousEmail) // gagal di sini -> exception -> lompat ke catch, TIDAK wipe apa pun
            repo.wipeAllLocalDataForAccountSwitch()
            syncMeta.update { SyncMeta() } // reset total: watermark 0, tombstone kosong, syncedAccountId null
            syncNow()
        } catch (e: Exception) {
            SyncResult.Failure("Gagal pindah akun: ${e.message ?: "kesalahan tidak diketahui"}. Data lokal TIDAK jadi dihapus.")
        }
    }

    /**
     * [BARU, 7 Des — v2.2.116, hapus akun] Urutan SENGAJA begini:
     *  1. Panggil fungsi server `delete_my_account` (SECURITY DEFINER; hanya menghapus akun milik pemanggil, lihat
     *     migrasi `delete_my_account_rpc`). Semua data pengguna ikut terhapus oleh ON DELETE CASCADE. Gagal (offline,
     *     token kedaluwarsa, server menolak) -> berhenti DI SINI: akun masih ada, sesi dan catatan sinkron utuh.
     *  2. BARU reset catatan sinkron lokal (`SyncMeta()` kosong). Tanpa ini, masuk lagi dengan akun Google yang sama
     *     membuat akun BARU (id berbeda) dan terbaca "akun berbeda" oleh `checkAccount`, padahal akun lama sudah tidak ada.
     *  3. Keluar. `signOut` sudah best-effort: sesi lokal dibersihkan walau permintaan logout ke server ditolak
     *     (pengguna sudah terhapus, jadi penolakan itu wajar).
     * Data lokal (materi, tugas, dst.) TIDAK dihapus; itu milik perangkat. Event Google Calendar yang sudah dibuat juga
     * tidak dihapus (milik akun Google pengguna, bukan data RKR).
     */
    override suspend fun deleteAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        if (auth.currentUser.value == null) return@withContext Result.failure(IllegalStateException("Belum login."))
        try {
            client.postgrest.rpc("delete_my_account")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
        // Akun sudah terhapus di server; kegagalan langkah lokal tidak boleh dilaporkan sebagai gagal hapus.
        try { syncMeta.update { SyncMeta() } } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        try { auth.signOut() } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        Result.success(Unit)
    }

    // ═══════════════════════════════ TOMBSTONE ═══════════════════════════════
    // Push dan pull tiap entitas ada di SyncSteps.kt (satu SyncStep per entitas).

    // UPDATE (bukan upsert) manual per tombstone — baris yang mau di-soft-delete ini kemungkinan
    // BESAR udah ada di server (kecuali dibuat lalu langsung dihapus SEBELUM sempat sync sama
    // sekali, dalam hal ini UPDATE yang gak nemu baris manapun cuma no-op standar REST/SQL,
    // BUKAN error). updated_at DIIKUT-sertakan sama nilai deletedAt-nya (bukan cuma deleted_at
    // doang) — trigger LWW server banding-in updated_at, jadi soft-delete ini WAJIB kebawa
    // updated_at yang fresh juga, atau bisa ke-tolak triggernya kalau baris itu kebetulan udah
    // pernah di-update sebelumnya dengan updated_at yang lebih baru dari deletedAt ini.
    // [FIX, 29 Okt — audit SEDANG #2] Nambahin filter eq("user_id", userId) di sini SEBAGAI
    // LAPISAN TAMBAHAN (defense-in-depth), BUKAN karena RLS dianggap salah — proteksi utama
    // lintas-akun TETAP RLS sisi server (lihat catatan PULL di SyncSteps.kt, dan CATATAN JUJUR di
    // header file ini soal belum pernah dites lawan project Supabase beneran). Ini jaga-jaga
    // murni: kalau suatu saat RLS policy-nya ada yang kurang pas, baris yang kena UPDATE dari
    // sini tetap gak bisa nyasar ke akun lain. Gak ngubah perilaku buat pemakaian normal (baris
    // yang di-update kan emang udah pasti milik userId yang lagi login).
    private suspend fun pushTombstones(userId: String, tombstones: List<Tombstone>) {
        for (t in tombstones) {
            val step = steps.firstOrNull { it.entity == t.entity } ?: continue
            val table = step.table
            val idColumn = step.idColumn
            client.from(table).update({
                set("deleted_at", t.deletedAt)
                set("updated_at", t.deletedAt)
            }) {
                filter {
                    eq(idColumn, t.id)
                    eq("user_id", userId)
                }
            }
        }
    }
}
