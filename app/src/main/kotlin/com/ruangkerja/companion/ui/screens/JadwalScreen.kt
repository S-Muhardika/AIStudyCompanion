package com.ruangkerja.companion.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruangkerja.companion.auth.GoogleCalendarAuth
import com.ruangkerja.companion.data.db.ScheduleEntry
import com.ruangkerja.companion.data.db.Task
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.util.DateUtils
import com.ruangkerja.companion.viewmodel.AppViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

// ═══════════════════════════════════════════════════════════════════════════════════════════
// [DITULIS ULANG TOTAL, 24 Nov — permintaan langsung William: "Halaman jadwal di buat kayak
// gini bisa kan?" + screenshot referensi (kalender grid bulan + sel per-tanggal, tab "Semua/
// Agenda/Tugas", detail per-tanggal "Agenda"+"Todo List", "Agenda Mendatang"). Versi SEBELUMNYA
// (18 Nov) cuma daftar flat ScheduleEntry dikelompokkan per NAMA HARI (Senin..Minggu), lepas
// dari tanggal kalender beneran — versi ini gantinya satu kalender bulan sungguhan + detail per
// tanggal yang dipilih.
//
// [KEPUTUSAN SKEMA — PENTING, baca sebelum ubah apa pun di sini] ScheduleEntry TIDAK dikasih
// field tanggal spesifik baru (TETAP daysOfWeek: Set<Int> berulang-mingguan, lihat Entities.kt —
// SENGAJA TIDAK diubah skemanya ronde ini). Jadi "Agenda" di kalender ini = ScheduleEntry yang
// daysOfWeek-nya cocok sama day-of-week tanggal itu (diproyeksikan ke kalender beneran, bukan
// data tanggal-spesifik baru), sedangkan "Tugas"/Todo List = Task.deadline (field yang MEMANG
// sudah tanggal spesifik, "yyyy-MM-dd") yang sama persis dengan tanggal itu. Titik dua-warna di
// grid: hijau (Success) = ada Agenda di tanggal itu, kuning/amber (Warn) = ada Tugas bertenggat
// di tanggal itu — bukan biru seperti referensi gambar, SENGAJA pakai 2 warna semantik yang
// SUDAH ADA di token tema (Success/Warn) dari pada nulis warna baru yang belum ada pasangan
// light/dark-nya diverifikasi (lihat ui/theme/Color.kt — cuma Danger/Success/Warn yang punya
// pola itu).
//
// [SENGAJA DIPANGKAS dari referensi, demi 1 file per ronde & minim risiko — lihat CHANGELOG
// buat daftar lengkap]: (1) Header global "RKR + cari/notifikasi/profil" dari referensi TIDAK
// diduplikasi di sini — tetap pakai AppHeader standar yang sudah dipakai semua layar lain,
// biar nggak nambah parameter/callback baru ke MainActivity.kt (yang berarti ronde ini CUMA
// nyentuh 1 file). (3) Baris "Agenda Mendatang" buat Tugas SENGAJA tidak bisa diketuk (belum ada
// layar edit Tugas tersendiri yang bisa dibuka dari sini) — baris Agenda tetap bisa diketuk buat
// ubah (reuse ScheduleEntryDialog, sama seperti baris di kartu "Agenda" biasa).
//
// [UBAH, 26 Nov — permintaan William: "Aku mau semua logic dari halaman [Tugas & Jadwal] itu di
// pindah [ke Jadwal]" + "di halaman jadwal utama bikin Fab nya bisa bikin Todo list atau jadwal,
// dikasih pilihan kayak di beranda"] Halaman TaskScreen.kt (rute "tasks") DIPENSIUNKAN — seluruh
// logic-nya pindah ke sini:
//   - FAB buka menu 2-pilihan (Jadwal / Todo List), lihat `JadwalCreateMenuSheet` di bawah.
//     "Todo List" pakai `AddTaskSheet` (ui/components/AddTaskSheet.kt, ekstraksi form "Tugas Baru").
//   - Chip "Tugas" sekarang membuka MANAJER TUGAS penuh (semua tugas, bukan per-tanggal): filter
//     status Semua/Belum/Dikerjakan/Selesai, centang, pil prioritas/status, tenggat, menu titik-tiga
//     (sinkron Google Calendar/kalender HP, pengingat, hapus) lewat `TaskManageRow`
//     (ui/components/TaskManageRow.kt, dipindah apa adanya dari TaskRow TaskScreen.kt).
//   - Plumbing izin kalender/notifikasi + OAuth Google Calendar (ensure*) DISALIN dari TaskScreen.kt
//     ke sini (TaskScreen.kt dikosongkan, jadi ini satu-satunya salinan untuk baris tugas).
//   - Kartu "Todo List" di Akses Cepat Beranda & item Favorit mengarah ke sini lewat
//     `JadwalLaunchRequest` (langsung membuka chip "Tugas").
//
// [BELUM DIUJI DI COMPILER] sama seperti seluruh ronde di sandbox ini — sudah dicek
// brace-balance + dibaca ulang logis, TAPI belum pernah benar-benar di-render/dijalankan.
// ═══════════════════════════════════════════════════════════════════════════════════════════

/** Permintaan satu-kali dari luar (Beranda/Favorit) agar Jadwal langsung membuka chip "Tugas".
 *  Plain var cukup — dibaca SEKALI saat JadwalScreen pertama kali dikomposisi lalu di-reset. */
internal object JadwalLaunchRequest { var openTasksTab: Boolean = false }

private data class UpcomingItem(
    val date: LocalDate,
    val isTask: Boolean,
    val title: String,
    val sub: String,
    val entry: ScheduleEntry? = null
)

private val ID_LOCALE = Locale("id", "ID")
private val MONTH_YEAR_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", ID_LOCALE)
private val FULL_DATE_FMT = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", ID_LOCALE)
private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("d MMM", ID_LOCALE)
private val WEEKDAY_HEADERS = listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JadwalScreen(vm: AppViewModel) {
    val scheduleEntries by vm.scheduleEntries.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    // [BARU, 25 Nov — kelola Tugas di Jadwal] 3 StateFlow baru yang dibutuhkan AddTaskSheet
    // (workspaces/currentUser) + penanganan error vm.addTask/vm.deleteTask (taskError), pola
    // identik TaskScreen.kt.
    val workspaces by vm.workspaces.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val taskError by vm.taskError.collectAsStateWithLifecycle()

    // Pola identik layar lain (WorkspaceListScreen.kt todayDow) — gagal AMAN ke LocalDate.now()
    // device kalau DateUtils sempat melempar, bukan nge-crash seluruh layar.
    val today = remember { try { DateUtils.currentDate() } catch (e: Exception) { LocalDate.now() } }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var filterType by remember { mutableIntStateOf(if (JadwalLaunchRequest.openTasksTab) 1 else -1) } // -1 = Semua, 0 = Agenda, 1 = Tugas
    var taskStatusFilter by remember { mutableIntStateOf(-1) } // khusus chip Tugas: -1 Semua, 0 Belum, 1 Dikerjakan, 2 Selesai
    LaunchedEffect(Unit) { JadwalLaunchRequest.openTasksTab = false }
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ScheduleEntry?>(null) }
    // [BARU, 25 Nov] showCreateMenu = menu 2-pilihan (Agenda/Tugas) yang dibuka FAB; showAddTask =
    // sheet "Tugas Baru" (AddTaskSheet). showDialog (ScheduleEntryDialog, buat Agenda) di atas
    // TETAP seperti sebelumnya, nol diubah.
    var showCreateMenu by remember { mutableStateOf(false) }
    var showAddTask by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(taskError) {
        taskError?.let { snackbarHost.showSnackbar(it); vm.clearTaskError() }
    }

    // [BARU, 26 Nov — dipindah dari TaskScreen.kt] Plumbing izin kalender/notifikasi + OAuth Google
    // Calendar buat menu titik-tiga baris tugas. Logic NOL diubah dari TaskScreen.kt (lihat catatan
    // panjang di sana dulu soal login = preferensi, gagal Google → turun ke kalender HP).
    var pendingCalGrant by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingNotifGrant by remember { mutableStateOf<(() -> Unit)?>(null) }
    val calPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) pendingCalGrant?.invoke()
        pendingCalGrant = null
    }
    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingNotifGrant?.invoke()
        pendingNotifGrant = null
    }
    var pendingGoogleCalGrant by remember { mutableStateOf<((String) -> Unit)?>(null) }
    val googleCalLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        when (val outcome = GoogleCalendarAuth.resultFromIntent(context, result.data)) {
            is GoogleCalendarAuth.AuthOutcome.Authorized -> pendingGoogleCalGrant?.invoke(outcome.accessToken)
            is GoogleCalendarAuth.AuthOutcome.Failed -> scope.launch { snackbarHost.showSnackbar(outcome.message) }
            is GoogleCalendarAuth.AuthOutcome.NeedsConsent -> {}
        }
        pendingGoogleCalGrant = null
    }
    fun ensureCalendarPermission(onGranted: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        if (granted) onGranted()
        else { pendingCalGrant = onGranted; calPermLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)) }
    }
    fun ensureNotificationPermission(onGranted: () -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) { onGranted(); return }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (granted) onGranted()
        else { pendingNotifGrant = onGranted; notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
    fun ensureGoogleCalendarAccess(onDeviceFallback: () -> Unit, onGoogleToken: (String) -> Unit) {
        if (currentUser == null) { ensureCalendarPermission(onDeviceFallback); return }
        scope.launch {
            when (val outcome = GoogleCalendarAuth.authorize(context)) {
                is GoogleCalendarAuth.AuthOutcome.Authorized -> onGoogleToken(outcome.accessToken)
                is GoogleCalendarAuth.AuthOutcome.NeedsConsent -> {
                    pendingGoogleCalGrant = onGoogleToken
                    googleCalLauncher.launch(outcome.intentSenderRequest)
                }
                is GoogleCalendarAuth.AuthOutcome.Failed -> {
                    snackbarHost.showSnackbar("Google Calendar tidak dapat diakses sekarang — gunakan kalender HP terlebih dahulu.")
                    ensureCalendarPermission(onDeviceFallback)
                }
            }
        }
    }
    fun deleteTaskFull(t: Task) {
        if (t.googleCalendarEventId != null) {
            scope.launch { vm.deleteTask(t.id, GoogleCalendarAuth.getAccessTokenSilently(context)) }
        } else {
            vm.deleteTask(t.id)
        }
    }
    fun toggleCalendarFull(t: Task) {
        when {
            t.googleCalendarEventId != null ->
                scope.launch { vm.toggleCalendarSync(t, GoogleCalendarAuth.getAccessTokenSilently(context)) }
            t.calendarEventId != null -> vm.toggleCalendarSync(t)
            else -> ensureGoogleCalendarAccess(
                onDeviceFallback = { vm.toggleCalendarSync(t) },
                onGoogleToken = { token -> vm.toggleCalendarSync(t, token) }
            )
        }
    }
    fun toggleReminderFull(t: Task) {
        if (t.reminderEnabled) vm.toggleReminder(t)
        else ensureNotificationPermission { vm.toggleReminder(t) }
    }
    val visibleAllTasks = remember(tasks, taskStatusFilter) {
        if (taskStatusFilter == -1) tasks else tasks.filter { it.status == taskStatusFilter }
    }

    fun agendaOn(date: LocalDate): List<ScheduleEntry> =
        scheduleEntries.filter { date.dayOfWeek.value in it.daysOfWeek }.sortedBy { scheduleEntryMinutes(it.startTime) }
    fun tasksOn(date: LocalDate): List<Task> =
        tasks.filter { it.deadline == date.toString() }

    val selectedAgenda = remember(scheduleEntries, selectedDate) { agendaOn(selectedDate) }
    val selectedTasks = remember(tasks, selectedDate) { tasksOn(selectedDate) }

    // "Agenda Mendatang" — jendela 14 hari ke depan DARI HARI INI (bukan dari selectedDate),
    // biar daftar ini tetap stabil walau user lagi geser-geser bulan di kalender. Agenda
    // (ScheduleEntry berulang) ikut muncul di SETIAP tanggal yang day-of-week-nya cocok dalam
    // jendela itu (bisa lebih dari sekali kalau entry-nya berulang >1x dalam 14 hari) — Tugas
    // cuma muncul SEKALI persis di tanggal deadline-nya, dan yang statusnya sudah "Selesai"
    // (status==2) disaring keluar (gak ada gunanya diingatkan lagi).
    val upcoming = remember(scheduleEntries, tasks, today) {
        val list = mutableListOf<UpcomingItem>()
        for (offset in 1..14) {
            val d = today.plusDays(offset.toLong())
            agendaOn(d).forEach { e ->
                val timeRange = buildString {
                    if (e.startTime.isNotBlank()) append(e.startTime)
                    if (e.endTime.isNotBlank()) append(" – ${e.endTime}")
                }
                list += UpcomingItem(d, false, e.title, timeRange.ifBlank { "Agenda" }, e)
            }
            tasksOn(d).filter { it.status != 2 }.forEach { t ->
                list += UpcomingItem(d, true, t.title, "Tenggat tugas")
            }
        }
        list.sortedBy { it.date }.take(5)
    }

    Scaffold(
        containerColor = AppBg,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = { AppHeader(title = "Jadwal", subtitle = "Kelola agenda dan tugasmu di sini.") },
        floatingActionButton = {
            // [UBAH, 25 Nov] Dulu langsung buka ScheduleEntryDialog (cuma Agenda). Sekarang buka
            // menu 2-pilihan dulu (Agenda/Tugas) — lihat JadwalCreateMenuSheet di bawah file ini.
            FloatingActionButton(
                onClick = { showCreateMenu = true },
                containerColor = AppAccent, contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp)
            ) { Icon(Icons.Default.Add, "Tambah ke Jadwal", Modifier.size(22.dp)) }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(Spacing.lg, Spacing.md, Spacing.lg, 96.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            item {
                CalendarMonthCard(
                    visibleMonth = visibleMonth,
                    selectedDate = selectedDate,
                    today = today,
                    hasAgendaOn = { d -> scheduleEntries.any { d.dayOfWeek.value in it.daysOfWeek } },
                    hasTaskOn = { d -> tasks.any { it.deadline == d.toString() } },
                    onPrevMonth = { visibleMonth = visibleMonth.minusMonths(1) },
                    onNextMonth = { visibleMonth = visibleMonth.plusMonths(1) },
                    onSelectDate = { selectedDate = it }
                )
            }

            item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Row(
                        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (filterType == 1) {
                            Text("Semua Tugas", color = AppText, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("${tasks.count { it.status != 2 }} aktif", color = AppTextMuted, fontSize = 11.5.sp)
                        } else {
                            Text(
                                selectedDate.format(FULL_DATE_FMT).replaceFirstChar { it.uppercase() },
                                color = AppText, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                            )
                            val itemCount = if (filterType == 0) selectedAgenda.size else selectedAgenda.size + selectedTasks.size
                            Text("$itemCount item", color = AppTextMuted, fontSize = 11.5.sp)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(-1 to "Semua", 0 to "Agenda", 1 to "Tugas").forEach { (v, l) ->
                            FilterChip(
                                selected = filterType == v, onClick = { filterType = v },
                                label = { Text(l, fontSize = 12.sp, fontWeight = if (filterType == v) FontWeight.SemiBold else FontWeight.Normal) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AppAccent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary, containerColor = AppBgMuted, labelColor = AppTextMuted),
                                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = filterType == v, borderColor = AppBorder, selectedBorderColor = AppAccent)
                            )
                        }
                    }
                }
            }

            if (filterType != 1) {
                item {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        EyebrowLabel("Agenda")
                        if (selectedAgenda.isEmpty()) {
                            EmptyHint(Icons.Default.CalendarToday, "Tidak ada agenda di tanggal ini.", modifier = Modifier.padding(top = 2.dp))
                        } else {
                            Column(Modifier.fillMaxWidth().background(AppBgCard, RoundedCornerShape(Radius.card)).border(1.dp, AppBorder, RoundedCornerShape(Radius.card))) {
                                selectedAgenda.forEachIndexed { idx, entry ->
                                    if (idx > 0) HorizontalDivider(color = AppBorder.copy(alpha = 0.4f))
                                    JadwalEntryRow(entry) { editing = entry; showDialog = true }
                                }
                            }
                        }
                    }
                }
            }

            if (filterType == -1) {
                item {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        EyebrowLabel("Todo List")
                        if (selectedTasks.isEmpty()) {
                            EmptyHint(Icons.Default.TaskAlt, "Tidak ada tugas dengan tenggat di tanggal ini.", modifier = Modifier.padding(top = 2.dp))
                        } else {
                            Column(Modifier.fillMaxWidth().background(AppBgCard, RoundedCornerShape(Radius.card)).border(1.dp, AppBorder, RoundedCornerShape(Radius.card))) {
                                selectedTasks.forEachIndexed { idx, t ->
                                    if (idx > 0) HorizontalDivider(color = AppBorder.copy(alpha = 0.4f))
                                    TaskManageRow(
                                        task = t,
                                        onToggle = { vm.toggleTask(t) },
                                        onDelete = { deleteTaskFull(t) },
                                        onToggleCalendar = { toggleCalendarFull(t) },
                                        onToggleReminder = { toggleReminderFull(t) },
                                        onToggleFavorite = { vm.toggleFavoriteTask(t) },
                                        showDivider = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filterType == 1) {
                // [BARU, 26 Nov] Manajer Tugas penuh (isi bekas TaskScreen.kt): filter status + semua tugas.
                item {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(-1 to "Semua", 0 to "Belum", 1 to "Dikerjakan", 2 to "Selesai").forEach { (v, l) ->
                            FilterChip(
                                selected = taskStatusFilter == v, onClick = { taskStatusFilter = v },
                                label = { Text(l, fontSize = 12.sp, fontWeight = if (taskStatusFilter == v) FontWeight.SemiBold else FontWeight.Normal) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AppAccent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary, containerColor = AppBgMuted, labelColor = AppTextMuted),
                                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = taskStatusFilter == v, borderColor = AppBorder, selectedBorderColor = AppAccent)
                            )
                        }
                    }
                }
                if (visibleAllTasks.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(vertical = Spacing.xl), contentAlignment = Alignment.Center) {
                            if (taskStatusFilter == -1) {
                                EmptyView(
                                    Icons.Outlined.TaskAlt,
                                    "Belum ada tugas",
                                    "Catat tugas kuliah dan tenggatnya di sini, lengkap dengan pengingat dan sinkron kalender.",
                                    actionLabel = "Tambah Tugas",
                                    actionIcon = Icons.Default.Add,
                                    onAction = { showAddTask = true }
                                )
                            } else {
                                EmptyView(
                                    Icons.Outlined.TaskAlt,
                                    "Belum ada tugas \"${taskStatusLabel(taskStatusFilter)}\"",
                                    "Tugas dengan status ini akan muncul di sini.",
                                    actionLabel = "Tampilkan Semua",
                                    actionIcon = Icons.Default.Close,
                                    onAction = { taskStatusFilter = -1 }
                                )
                            }
                        }
                    }
                } else {
                    items(visibleAllTasks, key = { it.id }) { t ->
                        TaskManageRow(
                            task = t,
                            onToggle = { vm.toggleTask(t) },
                            onDelete = { deleteTaskFull(t) },
                            onToggleCalendar = { toggleCalendarFull(t) },
                            onToggleReminder = { toggleReminderFull(t) },
                            onToggleFavorite = { vm.toggleFavoriteTask(t) }
                        )
                    }
                }
            }

            if (filterType != 1) item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    EyebrowLabel("Agenda Mendatang")
                    if (upcoming.isEmpty()) {
                        EmptyHint(Icons.Default.CalendarToday, "Tidak ada agenda/tugas dalam 14 hari ke depan.", modifier = Modifier.padding(top = 2.dp))
                    } else {
                        Column(Modifier.fillMaxWidth().background(AppBgCard, RoundedCornerShape(Radius.card)).border(1.dp, AppBorder, RoundedCornerShape(Radius.card))) {
                            upcoming.forEachIndexed { idx, u ->
                                if (idx > 0) HorizontalDivider(color = AppBorder.copy(alpha = 0.4f))
                                val entry = u.entry
                                UpcomingRow(u) { if (entry != null) { editing = entry; showDialog = true } }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog tambah/ubah — REUSE ScheduleEntryDialog (CommonComponents.kt) apa adanya, NOL
    // ubahan dari versi sebelumnya.
    if (showDialog) {
        val currentEditing = editing
        ScheduleEntryDialog(
            initial = currentEditing,
            onDismiss = { showDialog = false },
            onSave = { title, start, end, loc, days ->
                if (currentEditing == null) vm.addScheduleEntry(title, start, end, loc, days)
                else vm.updateScheduleEntry(currentEditing.copy(title = title.trim(), startTime = start.trim(), endTime = end.trim(), location = loc.trim(), daysOfWeek = days))
                showDialog = false
            },
            onDelete = currentEditing?.let { entry -> { vm.deleteScheduleEntry(entry.id); showDialog = false } }
        )
    }

    // [BARU, 25 Nov] Menu 2-pilihan dipicu FAB — "Agenda" buka ScheduleEntryDialog (perilaku
    // lama), "Tugas" buka AddTaskSheet (BARU, lihat ui/components/AddTaskSheet.kt).
    if (showCreateMenu) {
        JadwalCreateMenuSheet(
            onDismiss = { showCreateMenu = false },
            onCreateAgenda = { editing = null; showDialog = true },
            onCreateTask = { showAddTask = true }
        )
    }

    if (showAddTask) {
        AddTaskSheet(
            workspaces = workspaces,
            isLoggedIn = currentUser != null,
            onDismiss = { showAddTask = false },
            onAdd = { title, desc, deadline, priority, syncCalendar, reminderOn, reminderMinutes, wsId, token ->
                vm.addTask(title, desc, deadline, priority, syncCalendar, reminderOn, reminderMinutes, wsId, token)
            },
            onCalendarUnavailable = { msg -> scope.launch { snackbarHost.showSnackbar(msg) } }
        )
    }
}

/** Menu 2-pilihan (Agenda/Tugas) dipicu FAB Jadwal — gaya & struktur niru `CreateMenuSheet`
 *  (WorkspaceListScreen.kt, private di sana jadi TIDAK bisa dipinjam langsung — tulis ulang
 *  versi kecil khusus di sini, label/ikon beda konteks). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JadwalCreateMenuSheet(onDismiss: () -> Unit, onCreateAgenda: () -> Unit, onCreateTask: () -> Unit) {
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
                Icon(Icons.Outlined.EditNote, null, tint = AppText, modifier = Modifier.size(22.dp))
                Column {
                    Text("Buat Baru", color = AppText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Pilih apa yang ingin Anda buat.", color = AppTextMuted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 1.dp))
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card)).background(AppBgMuted)) {
                JadwalCreateMenuRow(Icons.Default.CalendarToday, "Jadwal", "Kegiatan berulang mingguan, mis. kelas atau les.") {
                    onCreateAgenda(); closeSheet()
                }
                HorizontalDivider(color = AppBorder.copy(alpha = 0.4f))
                JadwalCreateMenuRow(Icons.Default.TaskAlt, "Todo List", "Tugas dengan tenggat, prioritas, dan pengingat.") {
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
                    Icon(Icons.Outlined.Close, null, tint = AppTextMuted, modifier = Modifier.size(13.dp))
                }
                Text("Batal", color = AppText, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun JadwalCreateMenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, desc: String, onClick: () -> Unit) {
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
        Icon(Icons.Default.ChevronRight, null, tint = AppTextDim, modifier = Modifier.size(18.dp))
    }
}

/** Kartu kalender bulan — grid 7 kolom (Minggu di kolom pertama, SESUAI referensi gambar
 *  William), dibangun pakai Column+Row biasa (BUKAN LazyVerticalGrid) karena cuma dipanggil
 *  dari dalam SATU `item{}` LazyColumn induk — nge-nest lazy-di-dalam-lazy butuh constraint
 *  tinggi manual & lebih riskan dipastikan benar tanpa compiler/preview, sedangkan grid 6×7
 *  sel biasa ringan banget buat di-render penuh tanpa virtualisasi. */
@Composable
private fun CalendarMonthCard(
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
                Icon(Icons.Default.ChevronLeft, "Bulan sebelumnya", tint = AppTextMuted, modifier = Modifier.size(20.dp))
            }
            Text(
                visibleMonth.atDay(1).format(MONTH_YEAR_FMT).replaceFirstChar { it.uppercase() },
                color = AppText, fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onNextMonth, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.ChevronRight, "Bulan berikutnya", tint = AppTextMuted, modifier = Modifier.size(20.dp))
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
private fun CalendarDayCell(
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
private fun UpcomingRow(item: UpcomingItem, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .let { if (!item.isTask) it.clickable(onClick = onClick) else it }
            .padding(horizontal = Spacing.lg, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            if (item.isTask) Icons.Default.TaskAlt else Icons.Default.CalendarToday,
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
        if (!item.isTask) Icon(Icons.Default.ChevronRight, null, tint = AppTextDim, modifier = Modifier.size(16.dp))
    }
}
