package com.ruangkerja.companion.viewmodel

import android.app.Application
import com.ruangkerja.companion.data.AppRepository
import com.ruangkerja.companion.data.db.Task
import com.ruangkerja.companion.network.DeviceCalendarService
import com.ruangkerja.companion.network.GoogleCalendarService
import com.ruangkerja.companion.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ═══════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 28 Nov — audit SOLID Kelompok C #10 (SRP), domain ke-2 setelah DraftSuggestionController]
// Seluruh logic domain Tugas — daftar tugas (`tasks`), pesan error (`taskError`), tambah, ubah
// status, hapus, sinkron kalender (Google / on-device), pengingat notifikasi, dan tanda Favorit
// tugas — DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt (komentar & logic nol diubah) ke kelas
// ini. Perubahan mekanis saja: `viewModelScope.launch` → `scope.launch` (parameter `scope` diisi
// AppViewModel dengan viewModelScope — umur sama) dan `getApplication<Application>()` → `app`
// (parameter konstruktor; dulu dipanggil ulang di tiap fungsi).
//
// AppViewModel TETAP jadi pintu depan: semua nama publik lama (tasks, taskError, addTask, dst)
// dipertahankan sebagai delegasi satu-baris, jadi NOL layar/UI yang perlu diubah.
// Kelas ini `internal` & TANPA blok init — tidak ada coroutine yang jalan di konstruktor
// (`tasks` hanya `stateIn(WhileSubscribed)`, mulai mengalir saat ada yang mengumpulkan), jadi
// kelas bug init-order v2.2.63 tidak bisa terulang.
// [BELUM DIUJI DI COMPILER ANDROID — lihat CHANGELOG v2.2.70]
// ═══════════════════════════════════════════════════════════════════════════════════════════
internal class TaskController(
    private val repo: AppRepository,
    private val scope: CoroutineScope,
    private val app: Application
) {

    // ── Tasks ─────────────────────────────────────────────
    val tasks = repo.tasks().stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _taskError = MutableStateFlow<String?>(null)
    val taskError: StateFlow<String?> = _taskError
    fun clearTaskError() { _taskError.value = null }

    // ═══ HUBUNGAN DeviceCalendarService / GoogleCalendarService / NotificationHelper (audit item 3,
    // 28 Sep — ditulis biar keputusan ini eksplisit, bukan cuma kesimpulan diam-diam dari kode
    // yang kebetulan begini) ═══
    // Tiga hal ini SENGAJA independen satu sama lain, bukan kebetulan/belum sempat disatuin:
    // - DeviceCalendarService (on-device) & GoogleCalendarService (akun Google) = buat VISIBILITAS —
    //   biar tugas keliatan di app Kalender HP/Google Calendar user, di antara jadwal lain
    //   mereka. Reminder BAWAAN dua-duanya (CalendarContract.Reminders / reminders.overrides)
    //   ini best-effort: yang beneran nampilin notifnya itu app Kalender/OS (on-device) atau
    //   infra Google (akun Google) — BUKAN kode RKR. RKR nulis permintaannya, tapi nggak bisa
    //   jamin kapan/apakah itu beneran muncul (bisa ketunda kebijakan baterai OEM, dll — laporan
    //   William soal "pengingat kalender nggak muncul" ini asalnya dari sini, bukan bug nulis
    //   data). GoogleCalendarService relatif LEBIH bisa diandalkan (infra Google), DeviceCalendarService
    //   PALING nggak pasti (tergantung app Kalender & pengaturan baterai HP masing-masing).
    // - NotificationHelper = satu-satunya yang RKR BENERAN bisa jamin: AlarmManager dijadwalin
    //   & dieksekusi oleh kode RKR sendiri, independen total dari ada/nggaknya sinkron kalender.
    // Makanya toggle "Sinkron ke Kalender" & "Ingatkan Aku" di TaskScreen.kt SENGAJA terpisah
    // (bukan satu jadi otomatis nyalain yang lain) — orang yang cuma mau tugasnya keliatan di
    // kalender tanpa notif RKU tambahan tetap bisa milih itu doang. TaskScreen.kt kasih hint
    // ke user pas Sinkron ke Kalender aktif tapi Ingatkan Aku belum (lihat SyncToggleRow kedua),
    // ngarahin ke jalur yang beneran bisa dijamin RKR.
    //
    // Login = PREFERENSI pakai Google Calendar kalau bisa, BUKAN komitmen mutlak — kalau
    // googleAccessToken gagal didapat (offline dll, lihat ensureGoogleCalendarAccess di
    // TaskScreen.kt), jalur turun ke DeviceCalendarService on-device, SAMA kayak user yang logout.
    // DeviceCalendarService TIDAK boleh dihapus selama masih ada kemungkinan ini (fitur offline
    // bergantung penuh ke sana).
    // [FIX] wsId dulu gak ada di parameter sama sekali — Task.workspaceId jadi SELALU null,
    // padahal buildWorkspaceExportFile()/buildWorkspaceReportPdf() sudah nge-filter tugas
    // pakai field ini (`it.workspaceId == wsId`). Efeknya ekspor & Laporan Belajar per-Ruang-
    // Kerja gak akan PERNAH menyertakan tugas apa pun, tanpa error/tanda apa-apa. wsId dibuat
    // opsional (default null) — tetap boleh bikin tugas tanpa kaitin ke Ruang Kerja manapun.
    fun addTask(
        title: String, desc: String, deadline: String, priority: Int,
        syncCalendar: Boolean = false, reminderEnabled: Boolean = false, reminderMinutes: Int = 1440,
        wsId: String? = null, googleAccessToken: String? = null
    ) = scope.launch {
        var task = Task(
            title = title, description = desc, deadline = deadline, priority = priority,
            workspaceId = wsId,
            reminderEnabled = reminderEnabled && deadline.isNotBlank(),
            reminderMinutesBefore = reminderMinutes
        )
        if (syncCalendar && deadline.isNotBlank()) {
            try {
                // [BARU] googleAccessToken cuma keisi kalau user login DAN udah authorize scope
                // Calendar (lihat TaskScreen.kt: ensureGoogleCalendarAccess) — kalau nggak login,
                // tetap jalan kayak sebelumnya lewat DeviceCalendarService (kalender on-device).
                if (googleAccessToken != null) {
                    val eventId = GoogleCalendarService.addTask(googleAccessToken, title, desc, deadline)
                    task = task.copy(googleCalendarEventId = eventId)
                } else {
                    val eventId = DeviceCalendarService.addTask(app, title, desc, deadline)
                    task = task.copy(calendarEventId = eventId)
                }
            } catch (e: Exception) {
                _taskError.value = "Tugas disimpan, tapi gagal sinkron ke kalender: ${e.message}"
            }
        }
        repo.insertTask(task)
        if (task.reminderEnabled) NotificationHelper.scheduleReminder(app, task)
    }

    fun toggleTask(t: Task) = scope.launch {
        val newStatus = when (t.status) { 0 -> 1; 1 -> 2; else -> 0 }
        val updated = t.copy(status = newStatus)
        repo.updateTask(updated)
        if (newStatus == 2) NotificationHelper.cancelReminder(app, t.id)
        else if (updated.reminderEnabled) NotificationHelper.scheduleReminder(app, updated)
    }

    fun deleteTask(id: String, googleAccessToken: String? = null) = scope.launch {
        val t = tasks.value.find { it.id == id }
        if (t != null) {
            NotificationHelper.cancelReminder(app, t.id)
            // [BARU] googleAccessToken di sini didapat best-effort/diam-diam (lihat
            // GoogleCalendarAuth.getAccessTokenSilently) — kalau gagal/null, event Google
            // Calendar-nya dibiarin nyangkut (gak nge-block hapus tugasnya sendiri), sama
            // persis semangatnya kayak catch(_:Exception){} di bawah buat jalur on-device.
            if (t.googleCalendarEventId != null) {
                if (googleAccessToken != null) {
                    try { GoogleCalendarService.deleteTask(googleAccessToken, t.googleCalendarEventId) } catch (_: Exception) {}
                }
            } else if (t.calendarEventId != null) {
                try { DeviceCalendarService.deleteTask(app, t.calendarEventId) } catch (_: Exception) {}
            }
        }
        repo.deleteTask(id)
    }

    /** Toggle sinkron kalender buat tugas yang udah ada. Kalau googleAccessToken ada, sinkron
     * ke Google Calendar akun user; kalau nggak, fallback ke kalender on-device kayak sebelumnya. */
    fun toggleCalendarSync(t: Task, googleAccessToken: String? = null) = scope.launch {
        if (t.calendarEventId != null || t.googleCalendarEventId != null) {
            if (t.googleCalendarEventId != null) {
                if (googleAccessToken != null) {
                    try { GoogleCalendarService.deleteTask(googleAccessToken, t.googleCalendarEventId) } catch (_: Exception) {}
                }
            } else if (t.calendarEventId != null) {
                try { DeviceCalendarService.deleteTask(app, t.calendarEventId) } catch (_: Exception) {}
            }
            repo.updateTask(t.copy(calendarEventId = null, googleCalendarEventId = null))
        } else {
            if (t.deadline.isBlank()) { _taskError.value = "Tugas ini belum punya deadline."; return@launch }
            try {
                if (googleAccessToken != null) {
                    val eventId = GoogleCalendarService.addTask(googleAccessToken, t.title, t.description, t.deadline)
                    repo.updateTask(t.copy(googleCalendarEventId = eventId))
                } else {
                    val eventId = DeviceCalendarService.addTask(app, t.title, t.description, t.deadline)
                    repo.updateTask(t.copy(calendarEventId = eventId))
                }
            } catch (e: Exception) { _taskError.value = "Gagal sinkron ke kalender: ${e.message}" }
        }
    }

    /** Toggle pengingat notifikasi lokal buat tugas yang udah ada. Butuh deadline. */
    fun toggleReminder(t: Task) = scope.launch {
        if (t.reminderEnabled) {
            NotificationHelper.cancelReminder(app, t.id)
            repo.updateTask(t.copy(reminderEnabled = false))
        } else {
            if (t.deadline.isBlank()) { _taskError.value = "Tugas ini belum punya deadline."; return@launch }
            val updated = t.copy(reminderEnabled = true)
            repo.updateTask(updated)
            NotificationHelper.scheduleReminder(app, updated)
        }
    }

    // ── Favorit (tanda favorit tugas; layar Favorit yang memfilter `tasks` — lihat catatan di AppViewModel) ──
    fun toggleFavoriteTask(t: Task) = scope.launch { repo.updateTask(t.copy(favorited = !t.favorited)) }
}
