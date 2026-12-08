package com.ruangkerja.companion.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.ruangkerja.companion.BuildConfig
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.theme.*
import kotlinx.coroutines.launch
import com.ruangkerja.companion.ui.assets.*

// [PINDAH, 6 Des — v2.2.111, halaman Akun] Dipindah dari SettingsAccountGroups.kt, yang namanya sudah tidak sesuai
// isinya setelah Akun dipisah dari Pengaturan. Isi dan komentar TIDAK diubah.

// ── Grup: Data & Privasi ──────────────────────────────────
@Composable
internal fun DataGroup(dataOps: SettingsData) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val strings = Str
    var exporting by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var showImportConfirm by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

    // Impor lewat Storage Access Framework (GetContent) — user milih file JSON hasil "Ekspor
    // Data" sebelumnya, hasilnya Uri (bukan path langsung), makanya restoreFromFile terima Uri.
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        scope.launch {
            val result = dataOps.restoreFromFile(uri)
            importing = false
            result.onSuccess { n -> Toast.makeText(context, strings.importSuccess(n), Toast.LENGTH_LONG).show() }
                .onFailure { e -> Toast.makeText(context, strings.importError(e.message ?: "?"), Toast.LENGTH_LONG).show() }
        }
    }

    SettingsGroup(title = Str.groupDataTitle, subtitle = Str.groupDataSubtitle) {
        SettingsRow(icon = RkrIcon.Download.vector(), title = Str.exportTitle, desc = Str.exportDesc) {
            GhostBtn(if (exporting) "Menyiapkan…" else "Ekspor", {
                if (!exporting) {
                    exporting = true
                    scope.launch {
                        try {
                            val file = dataOps.buildExportFile()
                            shareExportFile(context, file, "application/zip", "Ekspor Data Ruang Kerja Ringkas")
                        } catch (e: Exception) {
                            Toast.makeText(context, "Gagal mengekspor data: ${e.message}", Toast.LENGTH_SHORT).show()
                        } finally {
                            exporting = false
                        }
                    }
                }
            }, icon = RkrIcon.Download.vector(), enabled = !exporting)
        }
        SettingsDivider()
        SettingsRow(icon = RkrIcon.Upload.vector(), title = Str.importTitle, desc = Str.importDesc) {
            GhostBtn(if (importing) Str.importingButton else Str.importButton, {
                if (!importing) showImportConfirm = true
            }, icon = RkrIcon.Upload.vector(), enabled = !importing)
        }
        SettingsDivider()
        SettingsRow(icon = RkrIcon.Info.vector(), title = "Versi Aplikasi", desc = "Ruang Kerja Ringkas v${BuildConfig.VERSION_NAME}") {}
        SettingsDivider()
        // [BARU, 7 Des — v2.2.117] Kebijakan privasi dan petunjuk hapus akun (halaman web; dibuka di peramban).
        SettingsRow(icon = RkrIcon.Link.vector(), title = "Kebijakan Privasi", desc = "Data apa yang diproses dan ke mana dikirim") {
            GhostBtn("Buka", { runCatching { uriHandler.openUri(LegalLinks.PRIVACY_POLICY) } })
        }
        SettingsDivider()
        SettingsRow(icon = RkrIcon.Link.vector(), title = "Hapus Akun dan Data", desc = "Cara menghapus akun, di aplikasi maupun lewat web") {
            GhostBtn("Buka", { runCatching { uriHandler.openUri(LegalLinks.ACCOUNT_DELETION) } })
        }
        SettingsDivider()
        // [BARU, 6 Des — kesiapan rilis] Atribusi lisensi aplikasi dan pustaka pihak ketiga.
        SettingsRow(icon = RkrIcon.File.vector(), title = "Lisensi Sumber Terbuka", desc = "Lisensi aplikasi dan pustaka pihak ketiga") {
            GhostBtn("Lihat", { showLicenses = true })
        }
        SettingsDivider()
        Text(
            "Semua data belajar (materi, tugas, catatan) tersimpan lokal di perangkat Anda secara default. Apabila Anda masuk, sebagian data disinkronkan ke akun cloud milik Anda sendiri. Selain itu, data hanya terkirim ke server saat Anda menggunakan fitur AI.",
            color = AppTextDim, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = Spacing.sm)
        )
    }

    if (showLicenses) LicensesDialog(onDismiss = { showLicenses = false })

    // Konfirmasi SEBELUM buka file picker — impor bisa nimpa data yang ID-nya sama, jadi user
    // harus ngerti risikonya dulu (pola sama kayak dialog switch-akun & hapus workspace).
    if (showImportConfirm) {
        AlertDialog(
            onDismissRequest = { showImportConfirm = false },
            containerColor = AppBgCard,
            shape = RoundedCornerShape(Radius.dialog),
            icon = { Icon(RkrIcon.Warning.vector(), null, tint = Warn) },
            title = { Text(Str.importConfirmTitle, color = AppText, fontWeight = FontWeight.Bold) },
            text = { Text(Str.importConfirmText, color = AppTextMuted, lineHeight = 20.sp) },
            confirmButton = {
                TextButton(onClick = { showImportConfirm = false; importLauncher.launch("application/zip") }) {
                    Text(Str.importConfirmButton, color = Warn, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showImportConfirm = false }) { Text(Str.cancelButton, color = AppTextMuted) } }
        )
    }
}
