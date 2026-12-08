package com.ruangkerja.companion.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.ruangkerja.companion.data.db.ScheduleEntry
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.ui.assets.*

// [PECAH, 5 Des — audit SOLID SRP] Dipindah apa adanya dari CommonComponents.kt (isi dan komentar tidak diubah; modifier
// `private` pada deklarasi tingkat atas menjadi `internal` karena kini beda berkas).

// [PINDAH, 21 Nov — Kelompok A audit SOLID] JadwalEntryRow, scheduleEntryMinutes, dan
// ScheduleEntryDialog TADINYA tinggal di WorkspaceListScreen.kt (diubah private → internal 18
// Nov biar bisa dipakai ulang dari JadwalScreen.kt, lihat catatan lama di situ). Sekarang
// dipindah ke sini SEMATA-MATA karena ketiganya genuinely dipakai BERSAMA oleh dua layar
// (WorkspaceListScreen.kt via BerandaDashboard.kt, dan JadwalScreen.kt) — jadi lebih pas
// tinggal di file komponen bersama ini daripada numpang di salah satu layar pemanggilnya.
// Isi/logic/validasi DISALIN APA ADANYA, nol ubahan perilaku. JadwalScreen.kt &
// WorkspaceListScreen.kt sama-sama sudah `import com.ruangkerja.companion.ui.components.*`,
// jadi perpindahan ini TIDAK butuh perubahan import apa pun di kedua file pemanggil.
// [TIDAK DIUJI DI COMPILER] sama kayak seluruh ronde Kelompok A — lihat CHANGELOG.
@Composable
internal fun JadwalEntryRow(entry: ScheduleEntry, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Spacing.lg, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(RkrIcon.Clock.vector(), null, tint = AppAccent, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.title, color = AppText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = buildString {
                if (entry.startTime.isNotBlank()) append(entry.startTime)
                if (entry.endTime.isNotBlank()) append(" – ${entry.endTime}")
                if (entry.location.isNotBlank()) { if (isNotEmpty()) append(" · "); append(entry.location) }
            }
            if (sub.isNotBlank()) Text(sub, color = AppTextMuted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
        }
        Icon(RkrIcon.ChevronRight.vector(), null, tint = AppTextDim, modifier = Modifier.size(16.dp))
    }
}

/** "HH:mm" → menit sejak 00:00, buat ngurutin ScheduleEntry per jam. Parsing GAGAL AMAN (balik
 *  0, bukan crash) kalau user ngetik format aneh di field teks bebas jam mulai/selesai. */
internal fun scheduleEntryMinutes(hhmm: String): Int {
    val parts = hhmm.split(":")
    val h = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 0
    val m = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
    return h.coerceIn(0, 23) * 60 + m.coerceIn(0, 59)
}

/** Dialog tambah/ubah ScheduleEntry. Jam mulai/selesai SENGAJA teks bebas (placeholder "08:00"),
 *  BUKAN TimePickerDialog Material3 — keputusan sadar buat ngejaga risiko perubahan tetap kecil
 *  di ronde ini (gak ada compiler buat verifikasi API time-picker yang belum pernah dipakai di
 *  manapun di codebase ini sebelumnya). Lihat CHANGELOG soal ini sebagai follow-up yang masuk akal. */
@Composable
internal fun ScheduleEntryDialog(
    initial: ScheduleEntry?,
    onDismiss: () -> Unit,
    onSave: (title: String, start: String, end: String, loc: String, days: Set<Int>) -> Unit,
    onDelete: (() -> Unit)?
) {
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var startTime by remember(initial) { mutableStateOf(initial?.startTime ?: "") }
    var endTime by remember(initial) { mutableStateOf(initial?.endTime ?: "") }
    var location by remember(initial) { mutableStateOf(initial?.location ?: "") }
    var days by remember(initial) { mutableStateOf(initial?.daysOfWeek ?: emptySet()) }
    val dayLabels = listOf(1 to "Sen", 2 to "Sel", 3 to "Rab", 4 to "Kam", 5 to "Jum", 6 to "Sab", 7 to "Min")
    val valid = title.isNotBlank() && days.isNotEmpty()

    AppDialog(if (initial == null) "Jadwal Baru" else "Ubah Jadwal", onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column { EyebrowLabel("Nama", modifier = Modifier.padding(bottom = 6.dp)); AppInputFlat(title, { title = it }, "cth: Kerja Kelompok") }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Column(Modifier.weight(1f)) { EyebrowLabel("Jam Mulai", modifier = Modifier.padding(bottom = 6.dp)); AppInputFlat(startTime, { startTime = it }, "08:00") }
                Column(Modifier.weight(1f)) { EyebrowLabel("Jam Selesai", modifier = Modifier.padding(bottom = 6.dp)); AppInputFlat(endTime, { endTime = it }, "Opsional") }
            }
            Column { EyebrowLabel("Lokasi", modifier = Modifier.padding(bottom = 6.dp)); AppInputFlat(location, { location = it }, "Opsional") }
            Column {
                EyebrowLabel("Hari", modifier = Modifier.padding(bottom = 6.dp))
                // [FIX, 24 Nov — laporan William: di dialog "Jadwal Baru", chip hari "Min"
                // (Minggu) gak kelihatan/gak kepencet] AKAR MASALAH: Row biasa TANPA
                // horizontalScroll/wrap — begitu total lebar 7 chip (Sen..Min) lebih lebar dari
                // lebar dialog (Dialog bawaan Compose nge-clamp lebar jendelanya sendiri,
                // nggak selebar layar penuh), chip ke-7 (Min) KEPOTONG DI LUAR batas jendela
                // dialog — bukan ketutup/ ketimpa apa pun, posisinya beneran di luar jendela
                // yang bisa dirender, jadi SAMA SEKALI gak bisa dipilih. Ini bug beneran, bukan
                // cuma kosmetik (Minggu gak pernah bisa jadi hari jadwal berulang selama ini).
                // DIGANTI ke FlowRow (androidx.compose.foundation.layout, sudah tercakup wildcard
                // import file ini, STABLE/non-experimental sejak lama — bukan API baru yang
                // beresiko) — perilakunya identik Row kalau semua chip muat, tapi otomatis lanjut
                // ke baris ke-2 kalau kepanjangan, jadi SEMUA 7 chip SELALU kelihatan & bisa
                // dipencet di ukuran layar berapa pun, tanpa perlu digeser/scroll yang gak
                // kelihatan ada indikatornya. Isi/logic tiap chip (warna terpilih, klik
                // toggle) NOL diubah — cuma wadah barisnya yang diganti.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dayLabels.forEach { (num, label) ->
                        val selected = num in days
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) AppAccent else AppBgMuted)
                                .clickable { days = if (selected) days - num else days + num }
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else AppTextMuted,
                                fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.padding(top = 4.dp)) {
                GhostBtn("Batal", onDismiss, Modifier.weight(1f))
                PrimaryBtn("Simpan", { if (valid) onSave(title, startTime, endTime, location, days) }, Modifier.weight(2f), enabled = valid)
            }
            if (onDelete != null) {
                Text(
                    "Hapus jadwal ini",
                    color = Danger, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onDelete).padding(top = 6.dp, bottom = 2.dp)
                )
            }
        }
    }
}
