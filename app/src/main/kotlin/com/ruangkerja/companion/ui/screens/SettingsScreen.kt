package com.ruangkerja.companion.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import com.ruangkerja.companion.auth.AuthUser
import com.ruangkerja.companion.network.AiSettings
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.theme.*
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import com.ruangkerja.companion.ui.assets.*

// ── Settings full-screen, mobile-first, list-grouped (pola shadcn Dialog/Settings) ──

// [UBAH, 2 Des — audit SOLID ISP batch 3] Dulu menerima AppViewModel utuh (±37 anggota dipakai). Kini tiap grup
// menerima paket kecil yang berisi HANYA state dan aksi miliknya; AppViewModel dirakit ke paket-paket ini di
// MainActivity. Grup "Lanjutan" memakai antarmuka peran AI [AiSettings], bukan AiEngine konkret.

/** Grup Tampilan: tema, warna aksen, bahasa. */
class SettingsTampilan(
    val themeMode: StateFlow<ThemeMode>,
    val accent: StateFlow<AccentChoice>,
    val language: StateFlow<AppLanguage>,
    val onToggleDark: () -> Unit,
    val onSetAccent: (AccentChoice) -> Unit,
    val onSetLanguage: (AppLanguage) -> Unit
)

/** Grup Notifikasi: jam tenang, pengingat harian, saran draft. */
class SettingsNotifikasi(
    val quietHoursEnabled: StateFlow<Boolean>,
    val dailyReminderEnabled: StateFlow<Boolean>,
    val draftSuggestionNotifEnabled: StateFlow<Boolean>,
    val setQuietHoursEnabled: (Boolean) -> Unit,
    val setDailyReminderEnabled: (Boolean) -> Unit,
    val setDraftSuggestionNotifEnabled: (Boolean) -> Unit
)

// [PINDAH, 6 Des — v2.2.111] Grup Akun (login Google dan sinkronisasi) tidak lagi di Pengaturan; kelasnya kini `AkunUi`
// di AkunScreen.kt dan tampil di halaman Akun.

/** Grup Data: ekspor dan pemulihan dari berkas. */
class SettingsData(
    val buildExportFile: suspend () -> File,
    val restoreFromFile: suspend (Uri) -> Result<Int>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    tampilan: SettingsTampilan,
    ai: AiSettings,
    notifikasi: SettingsNotifikasi,
    dataOps: SettingsData,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = AppBg,
        topBar = { AppHeader(title = Str.settingsTitle, onBack = onBack) }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl)
        ) {
            Spacer(Modifier.height(Spacing.lg))
            TampilanGroup(tampilan)
            LanjutanGroup(ai)
            NotifikasiGroup(notifikasi)
            DataGroup(dataOps)
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

// ── Grup: Tampilan ────────────────────────────────────────
@Composable
private fun TampilanGroup(tampilan: SettingsTampilan) {
    val themeMode by tampilan.themeMode.collectAsState()
    val accent by tampilan.accent.collectAsState()
    val darkActive = themeMode == ThemeMode.DARK

    SettingsGroup(title = Str.groupTampilanTitle, subtitle = Str.groupTampilanSubtitle) {
        SettingsRow(
            icon = if (darkActive) RkrIcon.Moon.vector() else RkrIcon.Sun.vector(),
            title = if (darkActive) "Mode Gelap" else "Mode Terang",
            desc  = "Kurangi ketegangan mata saat belajar malam"
        ) {
            Switch(
                checked = darkActive,
                onCheckedChange = { tampilan.onToggleDark() },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AppAccent, uncheckedThumbColor = Color.White, uncheckedTrackColor = AppBorder)
            )
        }
        SettingsDivider()
        Column(Modifier.fillMaxWidth().padding(vertical = Spacing.md)) {
            Text("Warna Aksen", color = AppText, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
            Text("Pilih warna utama antarmuka", color = AppTextMuted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 1.dp, bottom = Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                AccentChoice.entries.forEach { choice ->
                    val isSelected = accent == choice
                    val circleColor = if (darkActive) choice.dark else choice.light
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.clickable { tampilan.onSetAccent(choice) }) {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(circleColor)
                                .border(width = if (isSelected) 2.5.dp else 0.dp, color = if (isSelected) AppText.copy(alpha = 0.5f) else Color.Transparent, shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) { if (isSelected) Icon(RkrIcon.Check.vector(), null, tint = Color.White, modifier = Modifier.size(15.dp)) }
                        Text(choice.label, color = AppTextMuted, fontSize = 9.5.sp)
                    }
                }
            }
        }
        SettingsDivider()
        Column(Modifier.fillMaxWidth().padding(vertical = Spacing.md)) {
            Text(Str.languageRowTitle, color = AppText, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
            Text(Str.languageRowDesc, color = AppTextMuted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 1.dp, bottom = Spacing.md))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                val currentLang by tampilan.language.collectAsState()
                AppLanguage.entries.forEach { lang ->
                    val isSelected = currentLang == lang
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(Radius.control))
                            .background(if (isSelected) AppAccentSoft else AppBgMuted)
                            .border(1.dp, if (isSelected) AppAccent else AppBorder, RoundedCornerShape(Radius.control))
                            .clickable { tampilan.onSetLanguage(lang) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isSelected) Icon(RkrIcon.Check.vector(), null, tint = AppAccent, modifier = Modifier.size(14.dp))
                        Text(lang.label, color = if (isSelected) AppAccent else AppTextMuted, fontSize = 12.5.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

// ── Grup: Notifikasi ──────────────────────────────────────
@Composable
private fun NotifikasiGroup(notifikasi: SettingsNotifikasi) {
    val quietHours by notifikasi.quietHoursEnabled.collectAsState()
    val dailyReminder by notifikasi.dailyReminderEnabled.collectAsState()
    val draftSuggestionNotif by notifikasi.draftSuggestionNotifEnabled.collectAsState()
    val context = LocalContext.current
    var permWarning by remember { mutableStateOf(false) }

    fun hasNotifPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permWarning = !granted
    }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        context.startActivity(intent)
    }

    // Cek ulang tiap kali salah satu toggle notifikasi nyala, biar hint izin selalu akurat
    // (misal user cabut izin dari Setelan HP di luar app, terus balik lagi ke sini).
    LaunchedEffect(dailyReminder, draftSuggestionNotif) {
        permWarning = (dailyReminder || draftSuggestionNotif) && !hasNotifPermission()
    }

    SettingsGroup(title = Str.groupNotifTitle, subtitle = Str.groupNotifSubtitle) {
        SettingsRow(icon = RkrIcon.Moon.vector(), title = "Jam Tenang", desc = "Tunda pengingat tugas yang jatuh pukul 22:00–06:00 ke jam 06:00") {
            Switch(checked = quietHours, onCheckedChange = { notifikasi.setQuietHoursEnabled(it) }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AppAccent, uncheckedThumbColor = Color.White, uncheckedTrackColor = AppBorder))
        }
        SettingsDivider()
        SettingsRow(icon = RkrIcon.Clock.vector(), title = "Pengingat Harian", desc = "Notif jam 8 malam kalau belum buka bab apapun hari ini") {
            Switch(
                checked = dailyReminder,
                onCheckedChange = { checked ->
                    // Switch-nya SELALU langsung merespons — izin notifikasi dicek terpisah
                    // di bawah, nggak nge-block toggle-nya sendiri kalau izin belum ada/ditolak.
                    notifikasi.setDailyReminderEnabled(checked)
                    if (checked && !hasNotifPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AppAccent, uncheckedThumbColor = Color.White, uncheckedTrackColor = AppBorder)
            )
        }
        SettingsDivider()
        SettingsRow(icon = RkrIcon.Bell.vector(), title = "Saran Draft", desc = "Notif sore hari kalau ada draft yang mungkin berkaitan dengan salah satu Ruang Kerja") {
            Switch(
                checked = draftSuggestionNotif,
                onCheckedChange = { checked ->
                    notifikasi.setDraftSuggestionNotifEnabled(checked)
                    if (checked && !hasNotifPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AppAccent, uncheckedThumbColor = Color.White, uncheckedTrackColor = AppBorder)
            )
        }
        if (dailyReminder && permWarning) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { openAppSettings() }.padding(top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(RkrIcon.Warning.vector(), null, tint = Warn, modifier = Modifier.size(14.dp))
                Column {
                    Text(
                        "Izin notifikasi belum aktif — pengingat sudah dijadwalkan, tetapi tidak akan muncul sampai izin diberikan.",
                        color = Warn, fontSize = 11.sp, lineHeight = 15.sp
                    )
                    Text("Ketuk untuk membuka Pengaturan Izin →", color = Warn, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        SettingsDivider()
        SettingsRow(icon = RkrIcon.Calendar.vector(), title = "Tugas & Deadline", desc = "Notifikasi lokal otomatis aktif saat menambahkan tugas dengan tanggal") {}
    }
}

// ── Reusable: Card group dengan title di luar (pola shadcn) ──
@Composable
internal fun SettingsGroup(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = AppText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(subtitle, color = AppTextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = Spacing.sm))
        Column(
            Modifier.fillMaxWidth().background(AppBgCard, RoundedCornerShape(Radius.card)).border(1.dp, AppBorder, RoundedCornerShape(Radius.card)).padding(Spacing.lg),
            content = content
        )
    }
}

@Composable
internal fun SettingsRow(icon: ImageVector, title: String, desc: String, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(AppAccentSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = AppAccent, modifier = Modifier.size(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = AppText, fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
            if (desc.isNotBlank()) Text(desc, color = AppTextMuted, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 1.dp))
        }
        action()
    }
}

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(color = AppBorder.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 2.dp))
}
