package com.ruangkerja.companion.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import com.ruangkerja.companion.auth.GoogleCalendarAuth
import com.ruangkerja.companion.data.db.Workspace
import com.ruangkerja.companion.util.DateUtils
import com.ruangkerja.companion.ui.theme.*
import kotlinx.coroutines.launch

// ═══════════════════════════════════════════════════════════════════════════════════════════
// [UPDATE, 26 Nov] Catatan di bawah soal "TaskScreen.kt TETAP ADA" sudah BASI — TaskScreen.kt
// dikosongkan & rute "tasks" dihapus (permintaan William: semua logic pindah ke Jadwal). Satu-satunya
// pemanggil AddTaskSheet sekarang JadwalScreen.kt.
//
// [BARU, 25 Nov — permintaan William: "Tambah fitur kelola Tugas penuh di Jadwal", salah satu
// dari 2 opsi yang ditawarkan buat "gabungin Todo List ke Jadwal jadi satu tempat", dipilih
// LANGSUNG oleh William lewat pilihan eksplisit — BUKAN opsi "jadiin JadwalScreen satu-satunya
// pintu", jadi `TaskScreen.kt` (tab "Tugas") TETAP ADA APA ADANYA, cuma sekarang `JadwalScreen.kt`
// JUGA bisa dipakai buat nambah Tugas baru, bukan cuma Agenda (ScheduleEntry).
//
// File ini EKSTRAKSI MURNI (bukan tulis ulang) dari seluruh isi blok `if (showAdd)` di
// `TaskScreen.kt` SEBELUM ronde ini — logic form/validasi/permission/OAuth-nya NOL diubah, cuma
// dipindah dari "nested di dalam TaskScreen" jadi "composable publik berdiri sendiri" biar bisa
// dipanggil dari 2 layar (persis pola yang sama dipakai 21-22 Nov buat `ScheduleEntryDialog`/
// `JadwalEntryRow`, pindah dari WorkspaceListScreen.kt ke CommonComponents.kt biar JadwalScreen.kt
// bisa pinjam — preseden itu sudah terbukti aman/dikonfirmasi build sukses).
//
// [KEPUTUSAN PENTING — kenapa TIDAK sekalian ekstrak permission-launcher buat baris Tugas YANG
// SUDAH ADA (toggle kalender/pengingat di TaskRow, TaskScreen.kt)] Plumbing
// ensureCalendarPermission/ensureNotificationPermission/ensureGoogleCalendarAccess dipakai DUA
// tempat di TaskScreen.kt — (a) form tambah-Tugas ini, DAN (b) aksi overflow-menu di baris Tugas
// yang SUDAH ADA (sinkron-kalender/pengingat utk Tugas lama). Menyatukan keduanya ke satu sumber
// akan berarti menyentuh ulang jalur (b) yang SUDAH JALAN & SENSITIF (OAuth Google Calendar) demi
// alasan DRY semata — resikonya TIDAK sepadan buat ronde ini. Jadi file ini py COPY plumbing-nya
// sendiri (independen, dipakai HANYA buat form tambah-Tugas), sementara TaskScreen.kt
// MEMPERTAHANKAN salinan plumbing-nya sendiri (nol diubah) buat jalur (b). Duplikasi ini SENGAJA,
// bukan kelupaan — ditulis eksplisit di CHANGELOG.
//
// [BELUM DIUJI DI COMPILER] sama seperti seluruh ronde di sandbox ini.
// ═══════════════════════════════════════════════════════════════════════════════════════════

private val AddTaskReminderPresets = listOf(30 to "30 mnt", 60 to "1 jam", 1440 to "1 hari", 4320 to "3 hari")
private fun addTaskPriColor(p: Int) = when (p) { 2 -> Danger; 1 -> Warn; else -> Success }

/** Sheet "Tugas Baru" — form lengkap (judul/deskripsi/deadline/prioritas/Ruang Kerja opsional/
 *  sinkron-kalender/pengingat), dipakai TaskScreen.kt (tab "Tugas", perilaku lama) DAN
 *  JadwalScreen.kt (BARU, lewat menu "+" 2-pilihan Agenda/Tugas). Pure callback-based — fungsi
 *  ini NOL tahu soal AppViewModel, pemanggil yang nentuin apa yang terjadi pas "Tambah" dipencet
 *  (`onAdd`) dan apa yang terjadi kalau Google Calendar gagal diakses (`onCalendarUnavailable`,
 *  nerima pesan buat ditampilkan pakai snackbar MILIK layar pemanggil sendiri — sheet ini sendiri
 *  TIDAK punya SnackbarHost, biar nggak ada masalah pesan ke-render di dalam modal sheet). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTaskSheet(
    workspaces: List<Workspace>,
    isLoggedIn: Boolean,
    onDismiss: () -> Unit,
    onAdd: (title: String, desc: String, deadline: String, priority: Int, syncCalendar: Boolean, reminderOn: Boolean, reminderMinutes: Int, workspaceId: String?, googleToken: String?) -> Unit,
    onCalendarUnavailable: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("") }
    var priority by remember { mutableIntStateOf(1) }
    var syncCalendar by remember { mutableStateOf(false) }
    var googleCalToken by remember { mutableStateOf<String?>(null) }
    var reminderOn by remember { mutableStateOf(false) }
    var reminderMinutes by remember { mutableIntStateOf(1440) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showWorkspacePicker by remember { mutableStateOf(false) }
    var selectedWsId by remember { mutableStateOf<String?>(null) }
    val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Penjaga izin kalender/notifikasi + OAuth Google Calendar — SALINAN independen dari yang ada
    // di TaskScreen.kt (lihat catatan panjang di atas file ini soal kenapa tidak disatukan).
    var pendingCalGrant by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingNotifGrant by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingGoogleCalGrant by remember { mutableStateOf<((String) -> Unit)?>(null) }

    val calPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) pendingCalGrant?.invoke()
        pendingCalGrant = null
    }
    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingNotifGrant?.invoke()
        pendingNotifGrant = null
    }
    val googleCalLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        when (val outcome = GoogleCalendarAuth.resultFromIntent(context, result.data)) {
            is GoogleCalendarAuth.AuthOutcome.Authorized -> pendingGoogleCalGrant?.invoke(outcome.accessToken)
            is GoogleCalendarAuth.AuthOutcome.Failed -> onCalendarUnavailable(outcome.message)
            is GoogleCalendarAuth.AuthOutcome.NeedsConsent -> {} // gak mungkin balik NeedsConsent lagi dari sini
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
        if (!isLoggedIn) { ensureCalendarPermission(onDeviceFallback); return }
        scope.launch {
            when (val outcome = GoogleCalendarAuth.authorize(context)) {
                is GoogleCalendarAuth.AuthOutcome.Authorized -> onGoogleToken(outcome.accessToken)
                is GoogleCalendarAuth.AuthOutcome.NeedsConsent -> {
                    pendingGoogleCalGrant = onGoogleToken
                    googleCalLauncher.launch(outcome.intentSenderRequest)
                }
                is GoogleCalendarAuth.AuthOutcome.Failed -> {
                    onCalendarUnavailable("Google Calendar tidak dapat diakses sekarang — gunakan kalender HP terlebih dahulu.")
                    ensureCalendarPermission(onDeviceFallback)
                }
            }
        }
    }

    fun closeAddSheet() { scope.launch { addSheetState.hide() }.invokeOnCompletion { onDismiss() } }

    // [FIX, referensi desain William] ModalBottomSheet niru referensi: ikon di kiri tiap field,
    // garis tipis di bawah sebagai pemisah (bukan kotak numpuk), Prioritas jadi teks+garis-bawah
    // (bukan chip), Ruang Kerja dipencet buka picker sendiri (bukan chip inline).
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = addSheetState,
        containerColor = AppBgCard, contentColor = AppText,
        dragHandle = { BottomSheetDefaults.DragHandle(color = AppBorder) }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            contentPadding = PaddingValues(start = Spacing.md, top = 0.dp, end = Spacing.md, bottom = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(Modifier.fillMaxWidth()) {
                    IconButton(onClick = { closeAddSheet() }, modifier = Modifier.size(24.dp).align(Alignment.CenterStart)) {
                        Icon(Icons.Default.Close, "Tutup", tint = AppTextMuted, modifier = Modifier.size(19.dp))
                    }
                }
            }
            item {
                Column {
                    Text("Tugas Baru", color = AppText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Rencanakan hari, capai tujuan.", color = AppTextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }

            item {
                AddTaskFieldRow(Icons.Default.Title, "Judul") {
                    AppInputFlat(title, { title = it }, "Contoh: Ringkasan Bab 2 Fisika", maxLength = 100)
                }
            }

            item {
                AddTaskFieldRow(Icons.Outlined.Description, "Deskripsi (Opsional)") {
                    Column {
                        AppInput(desc, { if (it.length <= 500) desc = it }, "Tambahkan detail tugas di sini...", singleLine = false, minLines = 2)
                        Text("${desc.length}/500", color = AppTextDim, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().wrapContentWidth(Alignment.End).padding(top = 3.dp))
                    }
                }
            }

            item {
                AddTaskFieldRow(Icons.Outlined.CalendarMonth, "Deadline (Opsional)") {
                    Row(Modifier.fillMaxWidth().clickable { showDatePicker = true }, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (deadline.isBlank()) "Pilih tanggal" else DateUtils.formatDeadlineDisplay(deadline),
                            color = if (deadline.isBlank()) AppTextDim else AppText, fontSize = 13.sp, modifier = Modifier.weight(1f)
                        )
                        if (deadline.isNotBlank()) {
                            IconButton(onClick = { deadline = ""; syncCalendar = false; googleCalToken = null; reminderOn = false }, modifier = Modifier.size(18.dp)) {
                                Icon(Icons.Default.Close, "Hapus tanggal", tint = AppTextDim, modifier = Modifier.size(14.dp))
                            }
                        } else {
                            Icon(Icons.Default.ChevronRight, null, tint = AppTextDim, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            item {
                AddTaskFieldRow(Icons.Outlined.Flag, "Prioritas") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf(0 to "Rendah", 1 to "Sedang", 2 to "Tinggi").forEach { (p, l) ->
                            val selected = priority == p
                            val c = if (selected) addTaskPriColor(p) else AppTextMuted
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { priority = p }.padding(vertical = 2.dp)) {
                                Text(l, color = c, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                                Spacer(Modifier.height(4.dp))
                                Box(Modifier.width(28.dp).height(2.dp).background(if (selected) c else Color.Transparent))
                            }
                        }
                    }
                }
            }

            if (workspaces.isNotEmpty()) {
                item {
                    AddTaskFieldRow(Icons.Outlined.FolderOpen, "Ruang Kerja (Opsional)", caption = "Anda bisa mengubahnya nanti.") {
                        Row(Modifier.fillMaxWidth().clickable { showWorkspacePicker = true }, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                selectedWsId?.let { id -> workspaces.find { it.id == id }?.name } ?: "Pilih workspace",
                                color = if (selectedWsId == null) AppTextDim else AppText, fontSize = 13.sp, modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ChevronRight, null, tint = AppTextDim, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            item {
                AddTaskSyncToggleRow(
                    title = "Sinkron ke Kalender",
                    desc = if (isLoggedIn) "Buat acara otomatis di Google Calendar akun Anda." else "Buat acara otomatis di aplikasi kalender HP.",
                    checked = syncCalendar, enabled = deadline.isNotBlank(), icon = Icons.Outlined.CalendarMonth,
                    onCheckedChange = { checked ->
                        if (checked) ensureGoogleCalendarAccess(
                            onDeviceFallback = { syncCalendar = true },
                            onGoogleToken = { token -> googleCalToken = token; syncCalendar = true }
                        ) else { syncCalendar = false; googleCalToken = null }
                    },
                    disabledHint = if (deadline.isBlank()) "Isi deadline terlebih dahulu untuk mengaktifkan ini" else null
                )
            }

            item {
                AddTaskSyncToggleRow(
                    title = "Ingatkan Aku", desc = "Notifikasi lokal sebelum deadline.",
                    checked = reminderOn, enabled = deadline.isNotBlank(), icon = Icons.Default.Notifications, showDivider = false,
                    onCheckedChange = { checked -> if (checked) ensureNotificationPermission { reminderOn = true } else reminderOn = false },
                    disabledHint = if (deadline.isBlank()) "Isi deadline terlebih dahulu untuk mengaktifkan ini" else null
                ) {
                    if (reminderOn) {
                        Row(Modifier.padding(top = 6.dp, start = 27.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AddTaskReminderPresets.forEach { (m, l) ->
                                FilterChip(
                                    selected = reminderMinutes == m, onClick = { reminderMinutes = m },
                                    label = { Text(l, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AppAccent.copy(alpha = 0.15f), selectedLabelColor = AppAccent, containerColor = AppBgMuted, labelColor = AppTextMuted),
                                    border = FilterChipDefaults.filterChipBorder(enabled = true, selected = reminderMinutes == m, borderColor = AppBorder, selectedBorderColor = AppAccent),
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }
                    } else if (syncCalendar && !isLoggedIn) {
                        Text(
                            "Kalender HP tidak selalu menampilkan pengingat tepat waktu. Aktifkan ini juga apabila membutuhkan notifikasi yang pasti muncul.",
                            color = AppTextDim, fontSize = 10.5.sp, lineHeight = 13.sp,
                            modifier = Modifier.padding(top = 6.dp, start = 27.dp)
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.padding(top = 2.dp)) {
                    OutlinedButton(
                        onClick = { closeAddSheet() }, modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(50), colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText),
                        border = BorderStroke(1.dp, AppBorder)
                    ) { Text("Batal", fontWeight = FontWeight.Medium, fontSize = 14.sp) }
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onAdd(title.trim(), desc.trim(), deadline.trim(), priority, syncCalendar, reminderOn, reminderMinutes, selectedWsId, googleCalToken)
                                closeAddSheet()
                            }
                        },
                        modifier = Modifier.weight(2f).height(44.dp), enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = AppAccent, contentColor = MaterialTheme.colorScheme.onPrimary, disabledContainerColor = AppAccent.copy(alpha = 0.3f))
                    ) { Text("Tambah", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
                }
            }
        }
    }

    if (showWorkspacePicker) {
        AddTaskWorkspacePickerSheet(
            workspaces = workspaces, selectedId = selectedWsId,
            onSelect = { id -> selectedWsId = id },
            onDismiss = { showWorkspacePicker = false }
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = DateUtils.deadlineToUtcMillis(deadline) ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { deadline = DateUtils.utcMillisToDeadline(it) }
                    showDatePicker = false
                }) { Text("Pilih", color = AppAccent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Batal", color = AppTextMuted) } },
            colors = DatePickerDefaults.colors(containerColor = AppBgCard)
        ) {
            DatePicker(state = pickerState, showModeToggle = false)
        }
    }
}

// ── Pola field "ikon di kiri, label di atas kontennya, garis tipis di bawah" — dipindah apa
// adanya dari TaskScreen.kt (dulu `TaskFieldRow`, private di sana) biar dipakai bareng di sini. ──
@Composable
private fun AddTaskFieldRow(icon: ImageVector, label: String, caption: String? = null, showDivider: Boolean = true, content: @Composable () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = AppTextMuted, modifier = Modifier.size(17.dp).padding(top = 1.dp))
            Column(Modifier.weight(1f)) {
                Text(label, color = AppText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(5.dp))
                content()
                if (caption != null) Text(caption, color = AppTextDim, fontSize = 10.5.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
        if (showDivider) HorizontalDivider(color = AppBorder, thickness = 1.dp, modifier = Modifier.padding(top = 10.dp))
    }
}

/** Picker Ruang Kerja sebagai bottom sheet terpisah — dipindah apa adanya dari TaskScreen.kt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTaskWorkspacePickerSheet(workspaces: List<Workspace>, selectedId: String?, onSelect: (String?) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pickerScope = rememberCoroutineScope()
    fun pick(id: String?) {
        onSelect(id)
        pickerScope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState,
        containerColor = AppBgCard, contentColor = AppText,
        dragHandle = { BottomSheetDefaults.DragHandle(color = AppBorder) }
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.lg).padding(bottom = Spacing.md)) {
            Text("Pilih Ruang Kerja", color = AppText, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = Spacing.sm))
            AddTaskWorkspacePickerRow("Tidak ada", selectedId == null) { pick(null) }
            workspaces.forEach { ws -> AddTaskWorkspacePickerRow(ws.name, selectedId == ws.id) { pick(ws.id) } }
        }
    }
}

@Composable
private fun AddTaskWorkspacePickerRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = if (selected) AppAccent else AppText, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Default.Check, null, tint = AppAccent, modifier = Modifier.size(18.dp))
    }
}

/** Baris toggle reusable buat opsi kalender/pengingat — dipindah apa adanya dari TaskScreen.kt. */
@Composable
private fun AddTaskSyncToggleRow(
    title: String, desc: String, checked: Boolean, enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit, disabledHint: String? = null,
    icon: ImageVector? = null, showDivider: Boolean = true,
    extra: @Composable () -> Unit = {}
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            if (icon != null) Icon(icon, null, tint = AppTextMuted, modifier = Modifier.size(17.dp).padding(top = 1.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = Spacing.sm)) {
                    Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = AppText)
                    Text(desc, fontSize = 11.sp, color = AppTextMuted, lineHeight = 14.sp)
                    if (!enabled && disabledHint != null) Text(disabledHint, fontSize = 10.sp, color = AppTextDim, modifier = Modifier.padding(top = 2.dp))
                }
                Switch(
                    checked = checked, enabled = enabled, onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(checkedThumbColor = AppAccent, checkedTrackColor = AppAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.scale(0.85f)
                )
            }
        }
        extra()
        if (showDivider) HorizontalDivider(color = AppBorder, thickness = 1.dp, modifier = Modifier.padding(top = 10.dp))
    }
}
