package com.ruangkerja.companion.viewmodel

import android.app.Application
import android.content.SharedPreferences
import com.ruangkerja.companion.notification.NotificationHelper
import com.ruangkerja.companion.ui.theme.AccentChoice
import com.ruangkerja.companion.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP), domain ke-6 setelah DraftSuggestionController,
// TaskController, ScheduleController, MindMapController, FlashcardController] Seluruh preferensi
// tampilan dan notifikasi yang disimpan di SharedPreferences "app_prefs" — tema (terang/gelap),
// aksen warna, bahasa, layout grid/daftar, serta tiga saklar notifikasi (jam tenang, pengingat
// harian, notifikasi saran draft) — DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt (komentar &
// logic nol diubah). Perubahan mekanis saja: `getApplication<Application>()` → parameter `app`
// (dua tempat, di saklar yang menjadwalkan/membatalkan alarm).
//
// Nama key SharedPreferences, nilai default, dan urutan baca-saat-konstruksi DIPERTAHANKAN
// (nilai awal dibaca sekali saat AppViewModel dibuat, persis seperti dulu).
//
// SENGAJA TIDAK ikut pindah: `markStudiedToday()` (menulis "last_active_date", dipanggil dari
// selectChapter()) — itu pencatatan aktivitas belajar, bukan preferensi pengguna; `search()` yang
// kebetulan berada di antara blok tema dan blok notifikasi; dan tabel `SearchResult`.
//
// AppViewModel TETAP jadi pintu depan: semua nama publik lama dipertahankan sebagai delegasi,
// jadi NOL layar/UI yang perlu diubah. Kelas ini `internal` & TANPA blok init.
// [BELUM DIUJI DI COMPILER ANDROID — lihat CHANGELOG v2.2.75]
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class PreferencesController(
    private val prefs: SharedPreferences,
    private val app: Application
) {
    // ── Theme & Accent ────────────────────────────────────
    private val _themeMode = MutableStateFlow(
        ThemeMode.entries.find { it.name == prefs.getString("theme_mode", "DARK") } ?: ThemeMode.DARK
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode

    private val _accent = MutableStateFlow(
        AccentChoice.entries.find { it.name == prefs.getString("accent_choice", "INDIGO") } ?: AccentChoice.INDIGO
    )
    val accent: StateFlow<AccentChoice> = _accent

    private val _language = MutableStateFlow(
        com.ruangkerja.companion.ui.theme.AppLanguage.entries.find { it.name == prefs.getString("app_language", "ID") }
            ?: com.ruangkerja.companion.ui.theme.AppLanguage.ID
    )
    val language: StateFlow<com.ruangkerja.companion.ui.theme.AppLanguage> = _language
    fun setLanguage(lang: com.ruangkerja.companion.ui.theme.AppLanguage) {
        _language.value = lang
        prefs.edit().putString("app_language", lang.name).apply()
    }

    fun toggleDarkMode() {
        val next = if (_themeMode.value == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
        _themeMode.value = next
        prefs.edit().putString("theme_mode", next.name).apply()
    }
    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString("theme_mode", mode.name).apply()
    }
    fun setAccent(choice: AccentChoice) {
        _accent.value = choice
        prefs.edit().putString("accent_choice", choice.name).apply()
    }

    // ── Layout: Grid atau Daftar (persisten per-preferensi, dipakai Beranda & halaman bab) ──
    private val _layoutGrid = MutableStateFlow(prefs.getBoolean("layout_grid", false))
    val layoutGrid: StateFlow<Boolean> = _layoutGrid
    fun toggleLayoutGrid() {
        _layoutGrid.value = !_layoutGrid.value
        prefs.edit().putBoolean("layout_grid", _layoutGrid.value).apply()
    }

    // ── Notifikasi: Jam Tenang & Pengingat Harian ──────────
    private val _quietHoursEnabled = MutableStateFlow(prefs.getBoolean("quiet_hours_enabled", false))
    val quietHoursEnabled: StateFlow<Boolean> = _quietHoursEnabled
    fun setQuietHoursEnabled(on: Boolean) {
        _quietHoursEnabled.value = on
        prefs.edit().putBoolean("quiet_hours_enabled", on).apply()
    }

    private val _dailyReminderEnabled = MutableStateFlow(prefs.getBoolean("daily_reminder_enabled", false))
    val dailyReminderEnabled: StateFlow<Boolean> = _dailyReminderEnabled
    fun setDailyReminderEnabled(on: Boolean) {
        _dailyReminderEnabled.value = on
        prefs.edit().putBoolean("daily_reminder_enabled", on).apply()
        if (on) NotificationHelper.scheduleDailyCheck(app) else NotificationHelper.cancelDailyCheck(app)
    }

    // [BARU, Fase 3 ekosistem draft] Toggle notifikasi Android buat saran draft-workspace —
    // pola sama persis kayak dailyReminderEnabled di atas, cuma jadwal & receiver-nya beda
    // (lihat NotificationHelper.scheduleSuggestionCheck / DraftSuggestionCheckReceiver).
    private val _draftSuggestionNotifEnabled = MutableStateFlow(prefs.getBoolean("draft_suggestion_notif_enabled", false))
    val draftSuggestionNotifEnabled: StateFlow<Boolean> = _draftSuggestionNotifEnabled
    fun setDraftSuggestionNotifEnabled(on: Boolean) {
        _draftSuggestionNotifEnabled.value = on
        prefs.edit().putBoolean("draft_suggestion_notif_enabled", on).apply()
        if (on) NotificationHelper.scheduleSuggestionCheck(app) else NotificationHelper.cancelSuggestionCheck(app)
    }
}
