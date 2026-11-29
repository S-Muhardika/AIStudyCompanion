package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.AppRepository
import com.ruangkerja.companion.data.db.ScheduleEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP), domain ke-3 setelah DraftSuggestionController
// dan TaskController] Seluruh logic domain Jadwal ("Jadwal Hari Ini" di Beranda dan layar Jadwal:
// daftar `scheduleEntries`, tambah, ubah, hapus) DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt
// (logic nol diubah). Perubahan mekanis saja: `viewModelScope` → parameter `scope` (diisi
// AppViewModel dengan viewModelScope — umur sama).
//
// ScheduleEntry LOKAL-SAJA (tidak ikut sinkron, tanpa kalender/notifikasi) — alasannya di
// Entities.kt/AppRepository.kt. Domain ini TIDAK punya hubungan dengan Tugas (Task) selain
// sama-sama tampil di layar Jadwal.
//
// AppViewModel TETAP jadi pintu depan: nama publik lama (scheduleEntries, addScheduleEntry,
// updateScheduleEntry, deleteScheduleEntry) dipertahankan sebagai delegasi satu-baris, jadi NOL
// layar/UI yang perlu diubah. Kelas ini `internal` & TANPA blok init (kelas bug init-order
// v2.2.63 tidak bisa terulang). [BELUM DIUJI DI COMPILER ANDROID — lihat CHANGELOG v2.2.72]
// ════════════════════════════════════════════════════════════════════════════════════════════
internal class ScheduleController(
    private val repo: AppRepository,
    private val scope: CoroutineScope
) {
    val scheduleEntries: StateFlow<List<ScheduleEntry>> =
        repo.scheduleEntries().stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addScheduleEntry(title: String, startTime: String, endTime: String, location: String, daysOfWeek: Set<Int>) = scope.launch {
        if (title.isBlank() || daysOfWeek.isEmpty()) return@launch
        repo.insertScheduleEntry(
            ScheduleEntry(title = title.trim(), startTime = startTime.trim(), endTime = endTime.trim(), location = location.trim(), daysOfWeek = daysOfWeek)
        )
    }
    fun updateScheduleEntry(s: ScheduleEntry) = scope.launch { repo.updateScheduleEntry(s) }
    fun deleteScheduleEntry(id: String) = scope.launch { repo.deleteScheduleEntry(id) }
}
