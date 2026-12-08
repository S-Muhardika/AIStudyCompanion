package com.ruangkerja.companion.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruangkerja.companion.data.db.ScheduleEntry
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.theme.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import com.ruangkerja.companion.ui.assets.*

// [PECAH, 5 Des — audit SOLID SRP] Dipindah apa adanya dari JadwalScreen.kt (isi dan komentar tidak diubah; modifier
// `private` pada deklarasi tingkat atas menjadi `internal` karena kini beda berkas).

/** Menu 2-pilihan (Agenda/Tugas) dipicu FAB Jadwal — gaya & struktur niru `CreateMenuSheet`
 *  (WorkspaceListScreen.kt, private di sana jadi TIDAK bisa dipinjam langsung — tulis ulang
 *  versi kecil khusus di sini, label/ikon beda konteks). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun JadwalCreateMenuSheet(onDismiss: () -> Unit, onCreateAgenda: () -> Unit, onCreateTask: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScope = rememberCoroutineScope()
    fun closeSheet() { sheetScope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AppBgCard,
        contentColor = AppText,
        dragHandle = { BottomSheetDefaults.DragHandle(color = AppBorder) }
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.lg).padding(bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Icon(RkrIcon.Edit.vector(), null, tint = AppText, modifier = Modifier.size(22.dp))
                Column {
                    Text("Buat Baru", color = AppText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Pilih apa yang ingin Anda buat.", color = AppTextMuted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 1.dp))
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card)).background(AppBgMuted)) {
                JadwalCreateMenuRow(RkrIcon.Calendar.vector(), "Jadwal", "Kegiatan berulang mingguan, mis. kelas atau les.") {
                    onCreateAgenda(); closeSheet()
                }
                HorizontalDivider(color = AppBorder.copy(alpha = 0.4f))
                JadwalCreateMenuRow(RkrIcon.TodoList.vector(), "Todo List", "Tugas dengan tenggat, prioritas, dan pengingat.") {
                    onCreateTask(); closeSheet()
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.card))
                    .clickable { closeSheet() }
                    .padding(horizontal = Spacing.sm, vertical = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).border(1.dp, AppTextMuted, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(RkrIcon.Close.vector(), null, tint = AppTextMuted, modifier = Modifier.size(13.dp))
                }
                Text("Batal", color = AppText, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
internal fun JadwalCreateMenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, desc: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Spacing.lg, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(icon, null, tint = AppAccent, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = AppText, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = AppTextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 1.dp))
        }
        Icon(RkrIcon.ChevronRight.vector(), null, tint = AppTextDim, modifier = Modifier.size(18.dp))
    }
}

/** Kartu kalender bulan — grid 7 kolom (Minggu di kolom pertama, SESUAI referensi gambar
 *  William), dibangun pakai Column+Row biasa (BUKAN LazyVerticalGrid) karena cuma dipanggil
 *  dari dalam SATU `item{}` LazyColumn induk — nge-nest lazy-di-dalam-lazy butuh constraint
 *  tinggi manual & lebih riskan dipastikan benar tanpa compiler/preview, sedangkan grid 6×7
 *  sel biasa ringan banget buat di-render penuh tanpa virtualisasi. */
@Composable
internal fun CalendarMonthCard(
    visibleMonth: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    hasAgendaOn: (LocalDate) -> Boolean,
    hasTaskOn: (LocalDate) -> Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    Column(
        Modifier.fillMaxWidth().background(AppBgCard, RoundedCornerShape(Radius.card)).border(1.dp, AppBorder, RoundedCornerShape(Radius.card)).padding(Spacing.md)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevMonth, modifier = Modifier.size(32.dp)) {
                Icon(RkrIcon.ChevronLeft.vector(), "Bulan sebelumnya", tint = AppTextMuted, modifier = Modifier.size(20.dp))
            }
            Text(
                visibleMonth.atDay(1).format(MONTH_YEAR_FMT).replaceFirstChar { it.uppercase() },
                color = AppText, fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onNextMonth, modifier = Modifier.size(32.dp)) {
                Icon(RkrIcon.ChevronRight.vector(), "Bulan berikutnya", tint = AppTextMuted, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        Row(Modifier.fillMaxWidth()) {
            WEEKDAY_HEADERS.forEach { d ->
                Text(d, color = AppTextDim, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))

        val firstOfMonth = visibleMonth.atDay(1)
        val daysInMonth = visibleMonth.lengthOfMonth()
        // java.time.DayOfWeek.value: 1=Senin..7=Minggu. Grid ini Minggu-kolom-pertama, jadi
        // jumlah sel kosong di depan = dayOfWeek.value % 7 (Minggu(7)%7=0 — pas, Senin(1)%7=1
        // sel kosong, ..., Sabtu(6)%7=6 sel kosong).
        val leadingBlanks = firstOfMonth.dayOfWeek.value % 7
        val cells = remember(visibleMonth) {
            buildList<LocalDate?> {
                repeat(leadingBlanks) { add(null) }
                for (d in 1..daysInMonth) add(visibleMonth.atDay(d))
                while (size % 7 != 0) add(null)
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    CalendarDayCell(
                        date = date,
                        isToday = date == today,
                        isSelected = date == selectedDate,
                        hasAgenda = date != null && hasAgendaOn(date),
                        hasTask = date != null && hasTaskOn(date),
                        onClick = onSelectDate,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun CalendarDayCell(
    date: LocalDate?,
    isToday: Boolean,
    isSelected: Boolean,
    hasAgenda: Boolean,
    hasTask: Boolean,
    onClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .aspectRatio(1f)
            .then(
                if (date != null) {
                    val d = date
                    Modifier.clip(CircleShape).clickable { onClick(d) }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (date != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(if (isSelected) AppAccent else androidx.compose.ui.graphics.Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${date.dayOfMonth}",
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> AppAccent
                            else -> AppText
                        },
                        fontSize = 13.sp, fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.height(5.dp)) {
                    if (hasAgenda) Box(Modifier.size(5.dp).clip(CircleShape).background(Success))
                    if (hasTask) Box(Modifier.size(5.dp).clip(CircleShape).background(Warn))
                }
            }
        }
    }
}

/** Baris "Agenda Mendatang" — Agenda (ScheduleEntry) bisa diketuk buat ubah (reuse
 *  ScheduleEntryDialog, lewat callback `onClick`); Tugas SENGAJA TIDAK bisa diketuk (lihat
 *  catatan cakupan panjang di atas file ini — belum ada layar edit Tugas yang dibuka dari sini). */
@Composable
internal fun UpcomingRow(item: UpcomingItem, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .let { if (!item.isTask) it.clickable(onClick = onClick) else it }
            .padding(horizontal = Spacing.lg, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            if (item.isTask) RkrIcon.TodoList.vector() else RkrIcon.Calendar.vector(),
            null, tint = if (item.isTask) Warn else Success, modifier = Modifier.size(16.dp)
        )
        Column(Modifier.width(54.dp)) {
            Text(item.date.format(SHORT_DATE_FMT), color = AppText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text(item.date.dayOfWeek.getDisplayName(TextStyle.SHORT, ID_LOCALE), color = AppTextDim, fontSize = 10.sp)
        }
        Column(Modifier.weight(1f)) {
            Text(item.title, color = AppText, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.sub, color = AppTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
        }
        if (!item.isTask) Icon(RkrIcon.ChevronRight.vector(), null, tint = AppTextDim, modifier = Modifier.size(16.dp))
    }
}
