package com.ruangkerja.companion.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.ruangkerja.companion.data.db.BackgroundDataReader
import com.ruangkerja.companion.data.db.FileBackgroundDataReader

/**
 * [BARU, Fase 3 ekosistem draft] Dipanggil AlarmManager tiap ±jam 19:00 (lewat
 * NotificationHelper.scheduleSuggestionCheck). Baca suggestions.json lewat pembaca baca-saja
 * (BackgroundDataReader, bukan lewat LocalStorage/AppRepository penuh) — sengaja ringan, sama kayak
 * DailyReminderReceiver yang baca SharedPreferences langsung, biar receiver background ini
 * nggak perlu nyalain seluruh graf data aplikasi cuma buat satu pengecekan singkat.
 *
 * Cuma nampilin notifikasi (SATU, terkelompok) kalau "Saran Draft" aktif DAN ada minimal
 * satu suggestion yang (a) statusnya masih PENDING/SEEN/SNOOZED (belum ditindaklanjuti) DAN
 * (b) draft sumbernya udah "didiemin" >=DRAFT_DORMANT_MS DAN (c) gak lagi di-snooze. Kalau
 * semua sudah ACCEPTED/DISMISSED, masih "anget" (baru disave, belum 7 hari), lagi di-snooze,
 * atau memang belum ada saran sama sekali, diam saja — nggak spam (spek: "RELEVANCE >
 * FREQUENCY").
 *
 * [FIX, 17 Okt — masukan William] Dulu SAMA SEKALI gak peduli umur draft maupun
 * snoozedMatchUntil — notif ini nagih dari HARI PERTAMA sebuah draft match, bahkan buat
 * MEDIUM yang pop-up-nya sendiri gak pernah muncul, dan pencet "Nanti" gak ngaruh apa-apa ke
 * notif ini (cuma ngecek status, bukan draft.snoozedMatchUntil). Sekarang ikut baca
 * drafts.json (lewat pembaca baca-saja yang sama, bukan lewat LocalStorage — filosofi ringan di atas
 * tetap dipegang) buat cross-check umur & status snooze tiap draft, pakai aturan SAMA PERSIS
 * kayak AppViewModel.checkDormantMatches() (satu angka ambang, DRAFT_DORMANT_MS, dari
 * util/DraftMatcher.kt — biar dua sisi gak diam-diam beda nilai).
 *
 * [UBAH, 4 Des — audit SOLID DIP, langkah 7] Pembacaan berkas pindah ke BackgroundDataReader, dan aturan
 * "saran mana yang layak diberi notifikasi" pindah ke ReceiverRules.kt (unresolvedSuggestions,
 * countEligibleSuggestions) supaya dapat diuji tanpa Android. Isi aturan dan urutan pengecekan tidak berubah.
 */
class DraftSuggestionCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("draft_suggestion_notif_enabled", false)) return
        if (!NotificationHelper.hasNotificationPermission(context)) return

        val reader: BackgroundDataReader = FileBackgroundDataReader(context.filesDir)
        // Berkas belum ada = daftar kosong (berhenti di pengecekan unresolved); berkas rusak = berhenti diam-diam, seperti sebelumnya.
        val suggestions = try { reader.draftSuggestions() } catch (_: Exception) { return }
        val unresolved = unresolvedSuggestions(suggestions)
        if (unresolved.isEmpty()) return

        // drafts.json rusak diperlakukan sebagai tanpa draf (tidak ada saran yang layak), seperti sebelumnya.
        val drafts = try { reader.drafts() } catch (_: Exception) { emptyList() }

        val eligibleCount = countEligibleSuggestions(unresolved, drafts, System.currentTimeMillis())
        if (eligibleCount == 0) return

        NotificationHelper.createSuggestionChannel(context)
        val notif = NotificationHelper.buildSuggestionNotification(context, eligibleCount)
        NotificationManagerCompat.from(context).notify(NotificationHelper.SUGGESTION_NOTIF_ID, notif)
    }
}
