package com.ruangkerja.companion

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.*
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.screens.*
import com.ruangkerja.companion.ui.assets.*
import com.ruangkerja.companion.ui.theme.*
import androidx.navigation.NavHostController

// [PECAH, 5 Des — audit SOLID SRP] Tab navigasi bawah (NavTab, TABS, TAB_ROUTES, navLabel) dan AppBottomBar dipindah dari
// MainActivity.kt. Isi dan komentar tidak diubah; `private` menjadi `internal` karena kini beda berkas.

internal data class NavTab(val route: String, val label: String, val icon: RkrIcon)
// [UBAH, 18 Nov — redesain nav bawah, permintaan William: "Nav bar kan? Bikin 3 aja, beranda,
// aktivitas, kalender atau jadwal."] Dulu home/tasks/progress, sekarang home/activity/schedule.
// Rute "tasks"/"progress" SENGAJA TIDAK dihapus dari NavHost di bawah (composable("tasks")/
// ("progress") tetap ada apa adanya) — cuma lepas dari TABS/bottom-nav:
//   - "tasks": masih dipakai sebagai tujuan item "Todo List" di Akses Cepat Beranda (lihat
//     WorkspaceListScreen.kt/AksesCepatRow).
//   - "progress": per instruksi William ("progres... bar progres udah di beranda") sekarang
//     TIDAK ADA lagi tombol/kartu yang nuju ke sana secara eksplisit — rute & TaskScreen.kt/
//     ProgressScreen.kt sendiri TIDAK disentuh sama sekali, cuma jadi "tidak lagi ada pintu
//     masuk dari UI" buat sementara. Lihat CHANGELOG soal ini.
// "activity"/"schedule" BARU: Aktivitas = linimasa 7 hari terakhir (AktivitasScreen.kt; dulu
// placeholder kosong sampai 26 Nov), Jadwal adalah layar Kalender/
// Jadwal PENUH (JadwalScreen.kt) — bukan cuma "Jadwal Hari Ini" yang di Beranda.
internal val TABS = listOf(
    NavTab("home",     "Beranda",   RkrIcon.Home),
    NavTab("activity", "Aktivitas", RkrIcon.Activity),
    NavTab("schedule", "Jadwal",    RkrIcon.Calendar)
)
internal val TAB_ROUTES = TABS.map { it.route }.toSet()

@Composable
internal fun navLabel(route: String): String = when (route) {
    "home" -> Str.navHome
    "activity" -> Str.navActivity
    "schedule" -> Str.navSchedule
    else -> route
}

/** Bottom navigation bar tiga tab (Beranda, Aktivitas, Jadwal). Dipindah dari Scaffold di RuangKerjaApp (SRP). */
@Composable
internal fun AppBottomBar(currentRoute: String, nav: NavHostController) {
    // [UBAH, 18 Nov — permintaan William: "buat jadi sedikit lebih kecil"] Tinggi
    // default Material3 NavigationBar (80dp) dipangkas ke 64dp, ikon 24dp (bawaan)
    // ke 20dp, label 12sp (bawaan Typography.labelMedium) ke 11sp.
    // [FIX, 19 Nov — laporan William: "Layar utama nutupin bottom menu beranda"] Akar
    // masalahnya persis di Modifier.height(64.dp) yang tadi ditempel di baris ini.
    // NavigationBar bawaan Material3 nge-reserve ruang buat system navigation/gesture
    // bar lewat windowInsetsPadding() DI DALAM Row-nya sendiri (sebelum ikon+label),
    // jadi tinggi TOTAL yang dia butuhin sebenarnya = tinggi konten (ikon+label,
    // minimal 80dp hardcoded di Material3, gak ada parameter publik buat override)
    // DITAMBAH tinggi inset system bar (beda-beda per device/mode navigasi — bisa
    // lebih dari 64dp sendirian di navigasi 3-tombol). Modifier.height(64.dp) di
    // Surface terluar numpuk konten+inset itu jadi dipaksa muat di SATU angka tetap
    // 64dp — di device yang insetnya aja sudah >64dp, ruang yang kesisa buat ikon+
    // label abis kesedot inset, sementara Scaffold (induk, lihat RuangKerjaApp) sudah
    // kadung ngukur "tinggi NavigationBar" = 64dp itu buat nentuin padding bawah
    // NavHost — makanya kebaca sebagai konten Beranda "nutupin" bottom bar. Diperbaiki
    // dengan BUANG Modifier.height(64.dp)-nya, balik ke tinggi otomatis Material3
    // (history proyek ini NOL laporan serupa sebelum perubahan 18 Nov nambahin baris
    // itu) — ikon 20dp & label 11sp di bawah TETAP DIBIARIN, dua itu bukan sumber
    // masalahnya (murni ukuran konten, gak ganggu perhitungan inset). Konsekuensinya
    // bar balik SEDIKIT lebih tinggi dari target 64dp semula (~80dp+inset, Material3
    // gak punya cara resmi buat nge-kecilin di bawah itu tanpa bikin bottom-bar custom
    // dari nol) — tapi aman, gak ketimpa lagi. Kalau William masih mau lebih kecil
    // dari ini, perlu ronde terpisah bikin bottom bar sendiri (bukan NavigationBar
    // bawaan Material3 lagi).
    NavigationBar(containerColor = AppBgCard, tonalElevation = 0.dp) {
        TABS.forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == tab.route,
                onClick = {
                    nav.navigate(tab.route) {
                        launchSingleTop = true
                        popUpTo("home") { saveState = true }
                        restoreState = true
                    }
                },
                icon  = { Icon(tab.icon.vector(), navLabel(tab.route), modifier = Modifier.size(20.dp)) },
                label = { Text(navLabel(tab.route), fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor   = AppAccent,
                    selectedTextColor   = AppAccent,
                    unselectedIconColor = AppTextMuted,
                    unselectedTextColor = AppTextMuted,
                    indicatorColor      = AppAccentSoft
                )
            )
        }
    }
}
