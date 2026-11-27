package com.ruangkerja.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruangkerja.companion.data.db.Task
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.util.DateUtils

// ═══════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 26 Nov — permintaan William: "Aku mau semua logic dari halaman [Tugas & Jadwal] itu di
// pindah [ke halaman Jadwal]"] Baris tugas LENGKAP (centang status, pil prioritas+status, tenggat,
// ikon kalender/pengingat, menu titik-tiga: sinkron kalender / pengingat / hapus) — dulu
// `TaskRow` PRIVATE di TaskScreen.kt, sekarang dipindah apa adanya ke sini biar JadwalScreen.kt
// bisa pakai. Isi tampilan & aksi NOL diubah dari versi TaskScreen.kt, cuma ditambah parameter
// `showDivider` (garis tipis bawah baris dimatikan kalau baris ditaruh DI DALAM kartu yang sudah
// punya pemisah sendiri). Komposabel ini murni callback (nol akses AppViewModel) — pola sama
// kayak AddTaskSheet.kt & ScheduleEntryDialog.
// [BELUM DIUJI DI COMPILER]
// ═══════════════════════════════════════════════════════════════════════════════════════════

private fun taskRowPriColor(p: Int) = when (p) { 2 -> Danger; 1 -> Warn; else -> Success }
private fun taskRowPriLabel(p: Int) = when (p) { 2 -> "Tinggi"; 1 -> "Sedang"; else -> "Rendah" }

/** Label status tugas: 0 = Belum, 1 = Dikerjakan, 2 = Selesai (dipakai juga filter status di Jadwal). */
fun taskStatusLabel(s: Int) = when (s) { 2 -> "Selesai"; 1 -> "Dikerjakan"; else -> "Belum" }

@Composable
fun TaskManageRow(
    task: Task,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onToggleCalendar: () -> Unit,
    onToggleReminder: () -> Unit,
    onToggleFavorite: () -> Unit,
    showDivider: Boolean = true
) {
    val pColor = taskRowPriColor(task.priority)
    val calendarSynced = task.calendarEventId != null || task.googleCalendarEventId != null
    val menuActions = listOf(
        if (calendarSynced)
            CardMenuAction("Hapus dari Kalender", Icons.Outlined.EventBusy, onClick = onToggleCalendar)
        else
            CardMenuAction("Sinkron ke Kalender", Icons.Outlined.CalendarMonth, enabled = task.deadline.isNotBlank(), onClick = onToggleCalendar),
        if (task.reminderEnabled)
            CardMenuAction("Matikan Pengingat", Icons.Outlined.NotificationsOff, onClick = onToggleReminder)
        else
            CardMenuAction("Aktifkan Pengingat", Icons.Outlined.NotificationsActive, enabled = task.deadline.isNotBlank(), onClick = onToggleReminder),
        // [BARU, 27 Nov] Satu-satunya jalan menandai tugas sebagai Favorit.
        CardMenuAction(if (task.favorited) "Hapus dari Favorit" else "Tambah ke Favorit", if (task.favorited) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, onClick = onToggleFavorite),
        CardMenuAction("Hapus Tugas", Icons.Outlined.DeleteOutline, danger = true, onClick = onDelete)
    )
    // Sengaja TANPA background/border kartu per tugas (arahan lama: tab Tugas jangan terlalu
    // ngandelin card) — aksen warna prioritas di kiri + garis tipis di bawah cukup misahin baris.
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(pColor))
            Row(Modifier.padding(vertical = Spacing.md, horizontal = Spacing.sm).weight(1f), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                IconButton(onClick = onToggle, modifier = Modifier.size(24.dp).padding(top = 2.dp)) {
                    Icon(if (task.status == 2) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint = if (task.status == 2) Success else AppBorder, modifier = Modifier.size(21.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(task.title, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = if (task.status == 2) AppTextDim else AppText, textDecoration = if (task.status == 2) TextDecoration.LineThrough else TextDecoration.None)
                    if (task.description.isNotBlank()) Text(task.description, fontSize = 12.sp, color = AppTextMuted, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
                    Row(
                        Modifier.padding(top = 7.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
                    ) {
                        Pill(taskRowPriLabel(task.priority), pColor)
                        Pill(taskStatusLabel(task.status), AppTextMuted)
                        if (task.deadline.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Outlined.Schedule, null, tint = AppTextDim, modifier = Modifier.size(11.dp))
                                Text(DateUtils.formatDeadlineDisplay(task.deadline), color = AppTextDim, fontSize = 11.sp)
                            }
                        }
                        if (task.googleCalendarEventId != null) Icon(Icons.Outlined.CalendarMonth, "Tersinkron ke Google Calendar", tint = AppAccent, modifier = Modifier.size(13.dp))
                        else if (task.calendarEventId != null) Icon(Icons.Outlined.CalendarMonth, "Tersinkron ke kalender HP", tint = AppAccent, modifier = Modifier.size(13.dp))
                        if (task.reminderEnabled) Icon(Icons.Outlined.NotificationsActive, "Pengingat aktif", tint = AppAccent, modifier = Modifier.size(13.dp))
                    }
                }
                CardOverflowMenu(menuActions, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (showDivider) HorizontalDivider(color = AppBorder)
    }
}
