package com.ruangkerja.companion.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruangkerja.companion.data.db.*
import com.ruangkerja.companion.util.DateUtils
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.viewmodel.AppViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Tombol ikon header — POLOS (cuma ikon, tanpa kotak/border), biar Beranda gak numpuk
 *  "kotak" di mana-mana. [UBAH, 18-19 Nov] Dulu dipanggil 4x (Menu/Cari/Grid/Pengaturan) di
 *  header lama, SEKARANG cuma 3x (Cari/Notifikasi/Profil) — Menu & Grid pindah tempat, lihat
 *  catatan panjang di topBar WorkspaceListScreen soal ke mana perginya. Composable ini sendiri
 *  nol ubahan isi. */
@Composable
private fun HeaderIconBtn(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    IconActionBtn(icon, contentDescription, 20.dp, onClick)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceListScreen(
    vm: AppViewModel, onOpen: (String) -> Unit, onOpenChapter: (String) -> Unit, onSettings: () -> Unit, onNotifications: () -> Unit, onOpenDrawer: () -> Unit,
    // [BARU, 18-19 Nov — redesain Beranda tahap 2, Akses Cepat baru Draft/Favorit/Kalender/Todo
    // List] 3 callback navigasi baru buat Akses Cepat yang BARU (lihat AksesCepatRow di bawah).
    // "Draft" Akses Cepat SENGAJA TIDAK dapet callback baru — reuse onOpenDrawer yang SUDAH ADA
    // (drawer isinya daftar draft, sama kayak tombol Menu header versi lama).
    onOpenTasks: () -> Unit, onOpenSchedule: () -> Unit, onOpenFavorit: () -> Unit
) {
    val workspaces by vm.workspaces.collectAsStateWithLifecycle()
    val isReady by vm.isReady.collectAsStateWithLifecycle()
    val layoutGrid by vm.layoutGrid.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    // [BARU, 16 Nov — redesain Beranda: Progres ring, Akses Cepat, "Lanjutkan", Jadwal Hari Ini]
    // Lihat AppViewModel.kt buat sumber scheduleEntries/lastChapterCard. Dasbor ini SENGAJA
    // nambah balik elemen "berkotak" yang SEBELUMNYA sengaja dihapus dari Beranda (lihat catatan
    // "[DIHAPUS] 3 pil..." di bawah) — keputusan EKSPLISIT William (desain referensi + minta
    // fitur Todo/Jadwal beneran dibikin, bukan cuma kosmetik), BUKAN kelupaan soal keputusan lama.
    val scheduleEntries by vm.scheduleEntries.collectAsStateWithLifecycle()
    val lastChapterCard by vm.lastChapterCard.collectAsStateWithLifecycle()
    // [BARU, 18-19 Nov — redesain Beranda tahap 2, Gambar 2: section "Materi Terbaru"] allChapters/
    // allMaterials BARU di AppViewModel (lintas-workspace, beda dari vm.chapters/vm.materials yang
    // ke-scope ke Bab/Ruang-Kerja yang lagi dibuka — lihat catatan di AppViewModel.kt). Dipakai
    // JUGA buat resolve nama Bab/Ruang-Kerja induk tiap Materi Terbaru (materiTerbaru di bawah).
    val allChapters by vm.allChapters.collectAsStateWithLifecycle()
    val allMaterials by vm.allMaterials.collectAsStateWithLifecycle()
    // [FIX, 20 Nov — laporan William: app nggak bisa dibuka dari icon (nyangkut lama di splash
    // lalu force-close TANPA pesan error, tapi sukses kalau dibuka lewat tombol Run AndroidIDE)
    // SETELAH pasang v2.2.44/45] BELUM ROOT-CAUSE-CONFIRMED — belum ada stack trace logcat asli
    // (log yang dikirim 19 Nov cuma tab "Log IDE", isinya operasional Gradle/editor doang, bukan
    // output app-nya sendiri). Ini mitigasi DEFENSIF berdasarkan dugaan masuk akal, pola sama
    // kayak hotfix v2.2.43 (defensif dulu, root-cause nunggu bukti): `materiTerbaru` di bawah ini
    // dulu dihitung LANGSUNG di body @Composable lewat remember{} — jalan di MAIN THREAD, nyortir
    // SEMUA `allMaterials` LINTAS-WORKSPACE (data baru v2.2.44, beda dari `materials` biasa yang
    // ke-scope 1 workspace) tiap kali Beranda pertama kali dirender. Kalau data materi William
    // sudah banyak menumpuk (sudah dipakai berbulan-bulan), ini kerjaan yang lumayan — cocok sama
    // gejala "kayak ngumpulin data besar sekaligus" yang dia laporkan, DAN cocok sama kenapa lewat
    // Run AndroidIDE (device lebih longgar resource-nya saat itu) bisa lolos sedangkan lewat icon
    // (start dingin biasa, RAM/CPU lebih berebut sama app lain) nggak. Dipindah ke LaunchedEffect
    // + Dispatchers.Default (coroutine background, BUKAN main thread) di bawah — kalaupun ini
    // BUKAN akar masalah sebenarnya, perubahan ini aman (hasil akhirnya identik, cuma telat
    // sepersekian detik) dan tetap pantas dilakukan buat jaga-jaga ke depan.
    var materiTerbaru by remember { mutableStateOf<List<MateriTerbaruRow>>(emptyList()) }
    LaunchedEffect(allMaterials, allChapters, workspaces) {
        materiTerbaru = withContext(Dispatchers.Default) {
            val chById = allChapters.associateBy { it.id }
            val wsById = workspaces.associateBy { it.id }
            allMaterials.sortedByDescending { it.updatedAt }.take(5).mapNotNull { m ->
                // mapNotNull — materi yang Bab/Ruang-Kerja induknya gak ketemu (data gak konsisten,
                // harusnya gak mungkin tapi gagal AMAN kalau terjadi) DILEWATI, bukan nge-crash.
                val ch = chById[m.chapterId] ?: return@mapNotNull null
                val ws = wsById[ch.workspaceId] ?: return@mapNotNull null
                MateriTerbaruRow(m, ch.name, ws.name)
            }
        }
    }
    val doneTasks = tasks.count { it.status == 2 }
    val activeTasks = tasks.count { it.status != 2 }
    val completionRatio = if (tasks.isEmpty()) 0f else doneTasks.toFloat() / tasks.size
    // DateUtils.currentZoned()/.todayDateString() — pola & sumber jam SAMA PERSIS kayak `hour`
    // di bawah (userZoneId terpusat), BUKAN Calendar.getInstance()/java.util.Date langsung.
    // [HOTFIX, 17 Nov — William lapor force close setelah v2.2.42] Dibungkus try/catch — baris
    // `.dayOfWeek.value` ini jalan TANPA SYARAT tiap Beranda dirender (Beranda = layar pembuka
    // app), jadi kalau ini yang nge-throw di device William (compile sukses TIDAK berarti aman
    // di runtime — saya gak punya salinan DateUtils.kt buat mastiin), efeknya PERSIS app force
    // close tiap dibuka tanpa pesan error apa pun, karena exception di tengah composition Compose
    // nutup activity-nya langsung. Kalau gagal, todayDow jatuh ke 0 (gak pernah cocok 1-7),
    // "Jadwal Hari Ini" cuma gak nampilin ScheduleEntry — gagal AMAN, bukan ngehang seluruh app.
    val todayDow = remember { try { DateUtils.currentZoned().dayOfWeek.value } catch (e: Exception) { 0 } }
    val todayStr = remember { try { DateUtils.todayDateString() } catch (e: Exception) { "" } }
    val todayScheduleEntries = remember(scheduleEntries, todayDow) {
        scheduleEntries.filter { todayDow in it.daysOfWeek }.sortedBy { scheduleEntryMinutes(it.startTime) }
    }
    // [CATATAN JUJUR, lihat CHANGELOG] "Tugas hari ini" di sini dicocokkan ke
    // DateUtils.todayDateString() APA ADANYA (string sama persis), BUKAN parsing tanggal manual —
    // kalau format Task.deadline ternyata beda dari todayDateString(), daftar ini akan tampil
    // kosong (gagal AMAN, bukan nampilin data salah/crash), bukan ketebak-tebak formatnya di sini.
    val tasksToday = remember(tasks, todayStr) { tasks.filter { it.status != 2 && it.deadline == todayStr } }
    var showCreate by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<ScheduleEntry?>(null) }
    // [FIX, 22 Sep] showCreateDraft dipindah ke AppViewModel — dipicu dari 2 tempat beda file:
    // FAB di sini, DAN side drawer yang udah pindah ke RuangKerjaApp/MainActivity.kt (lihat
    // komentar di sana buat alasan drawer-nya pindah). State-nya harus dibagi lewat ViewModel,
    // gak bisa lagi local `remember` punya layar ini.
    // [DIPINDAH, 19 Okt] draftEditTarget (overlay-nya) udah pindah RENDER-nya ke
    // RuangKerjaApp/MainActivity.kt — lihat catatan relokasi di bawah, dekat bekas lokasinya.
    val showCreateDraft by vm.showCreateDraft.collectAsStateWithLifecycle()
    var fabMenuOpen by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var confirmDel by remember { mutableStateOf<Workspace?>(null) }
    var renameTarget by remember { mutableStateOf<Workspace?>(null) }
    // [FIX, 11 Okt — audit] Calendar.getInstance() (ikut timezone DEVICE) diganti
    // DateUtils.currentZoned() (userZoneId terpusat, lihat util/DateUtils.kt) — pelanggaran
    // prinsip Date & Time Standardization yang kelewat pas migrasi 9 file 26-27 Sep (baris ini
    // baru ada di file ini belakangan, abis split WorkspaceListScreen 28 Sep). import java.util.*
    // yang jadi nggak kepake sama sekali di file ini ikut dibuang. Perilaku berubah dikit DENGAN
    // SENGAJA: salam sekarang tetap ngikutin WIB walau timezone device beda, sesuai keputusan
    // "zona waktu aplikasi" di dokumen audit 11 Okt — remember{} tetap sekali-hitung per
    // komposisi, TIDAK ditambah mekanisme refresh baru (scope perbaikan ini cuma ganti sumber jam).
    val hour = remember { DateUtils.currentZoned().hour }
    val greeting = when { hour in 4..10 -> "Selamat pagi"; hour in 11..14 -> "Selamat siang"; hour in 15..17 -> "Selamat sore"; else -> "Selamat malam" }
    // [FIX, 22 Sep] Side drawer Beranda ("ala chat AI") DIPINDAH ke RuangKerjaApp
    // (MainActivity.kt), ngebungkus Scaffold PALING LUAR di sana (termasuk bottom nav bar-nya)
    // — bukan di sini lagi. Alasannya: dibungkus di LAYAR INI doang bikin drawer cuma nutupin
    // konten NavHost, sedangkan bottom nav bar (slot Scaffold luar yang terpisah) gak ikut
    // ketutup — dulu ditambal dengan nyembunyiin bottom bar manual pas drawer kebuka, tapi itu
    // JUSTRU bikin Scaffold luar resize mendadak (isi kelihatan "digeser ke bawah", animasinya
    // nabrak). Trigger-nya (ikon Menu di header bawah) tetap di sini — cuma buka drawer-nya
    // sekarang lewat callback onOpenDrawer dari RuangKerjaApp, bukan drawerState lokal lagi.
    //
    // FAB Beranda dibikin lebih kecil (SmallFloatingActionButton) & lebih rendah (bottom=16dp,
    // sedikit di bawah punya bab/materi yang 20dp) — dipindah dari slot Scaffold ke overlay
    // manual biar ukurannya nggak dipaksa jadi ukuran FAB standar 56dp.
    // [UBAH, 18-19 Nov — redesain Beranda tahap 2, Gambar 2: header baru ikon buku+"RKR"/cari/
    // lonceng notifikasi/profil] Header LAMA (Menu/salam+"Ruang Kerja"/Cari/Grid-List/Pengaturan)
    // diganti total. 2 hal yang HILANG dari header TIDAK dihapus dari app, cuma PINDAH tempat:
    //   - Menu (buka drawer berisi daftar Draft) → sekarang lewat item "Draft" di Akses Cepat
    //     (lihat AksesCepatRow baru di bawah) — onOpenDrawer TETAP dipanggil persis sama.
    //   - Toggle Grid/List → pindah jadi tombol kecil di sebelah label "Workspace Kamu" (lihat
    //     WorkspaceKamuHeader di bawah), bukan dihapus — fiturnya tetap ada, cuma lebih dekat ke
    //     konten yang dia pengaruhi (daftar Ruang Kerja), bukan nempel di header paling atas.
    // Ikon profil ARAHNYA ke onSettings (SAMA PERSIS kayak ikon Pengaturan versi lama) — app ini
    // TIDAK punya layar Profil tersendiri (SupabaseAuthManager.AuthUser cuma punya id/email/
    // accessToken, nggak ada nama tampilan), jadi "profil" di sini murni ikon pengganti visual,
    // BUKAN fitur baru. [BELUM DIUJI] 3 nama ikon baru (MenuBook/NotificationsNone/AccountCircle)
    // — standar Material Icons, tapi belum ada compiler buat verifikasi (lihat CHANGELOG).
    Scaffold(
        containerColor = AppBg,
        topBar = {
            Column(Modifier.fillMaxWidth().background(AppBg).padding(top = cappedStatusBarTopPadding() + 8.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.sm, top = 6.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.MenuBook, null, tint = AppAccent, modifier = Modifier.size(22.dp))
                    Text(
                        "RKR", color = AppText, fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 0.2.sp,
                        modifier = Modifier.weight(1f).padding(start = 6.dp)
                    )
                    HeaderIconBtn(Icons.Default.Search, "Cari") { showSearch = true }
                    // onNotifications SUDAH dipasang dari MainActivity.kt sejak lama (lihat
                    // composable("home")), tapi SEBELUM ini belum pernah benar-benar dipanggil
                    // di dalam badan WorkspaceListScreen — sekarang baru dipakai di sini.
                    HeaderIconBtn(Icons.Outlined.NotificationsNone, "Notifikasi", onNotifications)
                    HeaderIconBtn(Icons.Outlined.AccountCircle, "Profil", onSettings)
                }
                HorizontalDivider(color = AppBorder)
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            Column(Modifier.fillMaxSize()) {
                // ── Kartu ringkasan (Ruang Kerja/Aktif/Selesai) dipindah KELUAR dari
                // LazyColumn/LazyVerticalGrid — sebelumnya jadi baris pertama LazyColumn doang,
                // jadi ikut ke-scroll ilang DAN gak pernah muncul di mode grid sama sekali.
                // Sekarang statis di atas, dipakai bareng dua mode. ──
                if (isReady && workspaces.isNotEmpty()) {
                    // [DIHAPUS] 3 pil "Ruang Kerja/Aktif/Selesai" — dobel sama tab Progres (yang
                    // malah lebih detail) dan gak actionable buat layar pilih-Ruang-Kerja ini,
                    // plus jadi elemen paling "berkotak" yang tersisa padahal arah Beranda udah
                    // dikurangin kotaknya dari beberapa ronde sebelumnya. Banner overdue TETAP
                    // ada karena itu genuinely actionable, beda kelas sama statistik vanity.
                    val overdueTasks = tasks.count { it.status != 2 && DateUtils.isDeadlineOverdue(it.deadline) }
                    if (overdueTasks > 0) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
                                .clip(RoundedCornerShape(12.dp)).background(Danger.copy(alpha = 0.12f)).padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = Danger, modifier = Modifier.size(17.dp))
                            Text(
                                if (overdueTasks == 1) "1 tugas telah melewati deadline" else "$overdueTasks tugas telah melewati deadline",
                                color = Danger, fontSize = 12.5.sp, fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (!isReady) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = AppAccent)
                        }
                    } else if (workspaces.isEmpty()) {
                        // [UBAH, 16 Nov] Dulu Box statis isinya EmptyView doang. Sekarang
                        // LazyColumn — dasbor (Progres/Akses Cepat/Lanjutkan/Jadwal) HARUS tetap
                        // kelihatan walau belum ada Ruang Kerja sama sekali (Jadwal/Progres independen
                        // dari Ruang Kerja), EmptyView jadi item PALING BAWAH, bukan satu-satunya isi.
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            // [DIKEMBALIKAN, 26 Nov] 96dp = jarak aman biar baris/kartu TERAKHIR gak
                            // ketutup tombol "+" ngambang (FAB 56dp + jarak bawah 20dp = 76dp area
                            // FAB, +20dp buffer). Sempat dikecilin ke 76dp (v2.2.56) buat ngejar
                            // "ruang hitam" di bawah Beranda — ternyata NOL efek, karena ruang itu
                            // BUKAN dari angka ini; sumber aslinya inset bar-sistem yang kehitung
                            // dobel (lihat catatan FIX 26 Nov di MainActivity.kt, NavHost). Makanya
                            // dikembalikan ke nilai semula, sama persis dengan 5 layar lain ber-FAB.
                            contentPadding = PaddingValues(Spacing.lg, Spacing.sm, Spacing.lg, 96.dp),
                            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                        ) {
                            item {
                                BerandaDashboard(
                                    greeting = greeting,
                                    doneTasks = doneTasks, activeTasks = activeTasks, completionRatio = completionRatio,
                                    lastChapterCard = lastChapterCard, tasks = tasks, tasksToday = tasksToday,
                                    todayScheduleEntries = todayScheduleEntries, materiTerbaru = materiTerbaru,
                                    onOpenChapter = onOpenChapter,
                                    onToggleTask = { vm.toggleTask(it) },
                                    onOpenDraft = onOpenDrawer, onOpenFavorit = onOpenFavorit, onOpenSchedule = onOpenSchedule, onOpenTasks = onOpenTasks,
                                    onAddSchedule = { editingSchedule = null; showScheduleDialog = true },
                                    onEditSchedule = { editingSchedule = it; showScheduleDialog = true }
                                )
                            }
                            // [BARU, 18-19 Nov] Label "Workspace Kamu" — SENGAJA tanpa toggle
                            // Grid/List di cabang kosong ini (nggak ada apa-apa buat di-toggle).
                            item { EyebrowLabel("Workspace Kamu") }
                            item {
                                Box(Modifier.fillMaxWidth().padding(top = Spacing.md), contentAlignment = Alignment.Center) {
                                    EmptyView(
                                        Icons.Outlined.FolderOpen,
                                        "Belum ada ruang kerja",
                                        "Ruang kerja membantumu mengelompokkan bab dan materi per topik atau mata kuliah.",
                                        actionLabel = "Buat Ruang Kerja",
                                        actionIcon = Icons.Default.Add,
                                        onAction = { showCreate = true }
                                    )
                                }
                            }
                        }
                    } else if (layoutGrid) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(Spacing.lg, Spacing.sm, Spacing.lg, 96.dp),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(Spacing.md)
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                BerandaDashboard(
                                    greeting = greeting,
                                    doneTasks = doneTasks, activeTasks = activeTasks, completionRatio = completionRatio,
                                    lastChapterCard = lastChapterCard, tasks = tasks, tasksToday = tasksToday,
                                    todayScheduleEntries = todayScheduleEntries, materiTerbaru = materiTerbaru,
                                    onOpenChapter = onOpenChapter,
                                    onToggleTask = { vm.toggleTask(it) },
                                    onOpenDraft = onOpenDrawer, onOpenFavorit = onOpenFavorit, onOpenSchedule = onOpenSchedule, onOpenTasks = onOpenTasks,
                                    onAddSchedule = { editingSchedule = null; showScheduleDialog = true },
                                    onEditSchedule = { editingSchedule = it; showScheduleDialog = true }
                                )
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                WorkspaceKamuHeader(layoutGrid) { vm.toggleLayoutGrid() }
                            }
                            items(workspaces, key = { it.id }) { ws ->
                                WorkspaceCardGrid(ws, vm, onOpen, onRename = { renameTarget = ws }, onDelete = { confirmDel = ws })
                            }
                        }
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(Spacing.lg, Spacing.sm, Spacing.lg, 96.dp),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                        ) {
                            item {
                                BerandaDashboard(
                                    greeting = greeting,
                                    doneTasks = doneTasks, activeTasks = activeTasks, completionRatio = completionRatio,
                                    lastChapterCard = lastChapterCard, tasks = tasks, tasksToday = tasksToday,
                                    todayScheduleEntries = todayScheduleEntries, materiTerbaru = materiTerbaru,
                                    onOpenChapter = onOpenChapter,
                                    onToggleTask = { vm.toggleTask(it) },
                                    onOpenDraft = onOpenDrawer, onOpenFavorit = onOpenFavorit, onOpenSchedule = onOpenSchedule, onOpenTasks = onOpenTasks,
                                    onAddSchedule = { editingSchedule = null; showScheduleDialog = true },
                                    onEditSchedule = { editingSchedule = it; showScheduleDialog = true }
                                )
                                Spacer(Modifier.height(Spacing.sm))
                                WorkspaceKamuHeader(layoutGrid) { vm.toggleLayoutGrid() }
                                Spacer(Modifier.height(Spacing.sm))
                            }
                            // [FIX, 23 Nov — laporan William: scroll daftar Ruang Kerja (mode List)
                            // "berhenti-berhenti"/nggak smooth] Dulu tiap item dibungkus
                            // EntranceItem(idx) (fade+slide-in, delay sampai 192ms+animasi 240ms —
                            // lihat CommonComponents.kt). EntranceItem pakai `remember` LOKAL ke
                            // composable itemnya sendiri — begitu item ke-scroll KELUAR layar lalu
                            // balik lagi ke dalam viewport (lazy list membuang & membuat ulang
                            // composable di luar jendela tampilnya), animasinya PUTAR ULANG dari
                            // awal. Jadi makin banyak/makin sering di-scroll, makin sering tiap
                            // item "nongol belakangan" alih-alih langsung kelihatan — itu yang
                            // kerasa sebagai "berhenti terus, nggak smooth". Mode Grid (lihat
                            // WorkspaceCardGrid di atas) TIDAK PERNAH pakai EntranceItem sama
                            // sekali — nggak ada laporan serupa dari mode itu — jadi mode List di
                            // sini SEKARANG DISAMAKAN: EntranceItem dihapus, kartu langsung tampil
                            // tanpa delay/animasi, sama seperti mode Grid. EntranceItem sendiri
                            // TIDAK dihapus dari CommonComponents.kt (masih dipakai TaskScreen.kt
                            // & WorkspaceDetailScreen.kt — SENGAJA tidak disentuh, bukan bagian
                            // dari laporan ini).
                            items(workspaces, key = { it.id }) { ws ->
                                WorkspaceCard(ws, vm, onOpen, onRename = { renameTarget = ws }, onDelete = { confirmDel = ws })
                            }
                        }
                    }
                }
            }
            // FAB dibikin IDENTIK persis sama semua layar (Beranda/bab/materi) — komponen sama
            // (FloatingActionButton standar 56dp), shape sama, ukuran ikon sama, padding sama
            // persis (bottom=20dp, end=16dp). Kalau beda-beda dikit aja, pas transisi geser
            // antar halaman FAB-nya kelihatan "loncat" karena dia ikut kebawa animasi slide
            // layar — bukan animasi khusus yang dipasang ke FAB itu sendiri. Sekarang buka
            // menu 2 pilihan (Draft/Ruang Kerja) dulu — tampilan FAB-nya sendiri TETAP sama.
            // [DIKEMBALIKAN, 26 Nov] Sempat dibungkus `if (!fabFitsInline)` (v2.2.58, FAB inline di
            // bawah daftar kalau konten pendek) — dibuang lagi: dibangun di atas diagnosis "ruang
            // hitam = konten pendek" yang SALAH. Sumber aslinya inset bar-sistem dobel (lihat
            // MainActivity.kt, NavHost). FAB balik ke perilaku asli: selalu ngambang di pojok.
            Box(Modifier.align(Alignment.BottomEnd).padding(bottom = 20.dp, end = 16.dp)) {
                FloatingActionButton(
                    onClick = { fabMenuOpen = true },
                    containerColor = AppAccent,
                    contentColor   = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp)
                ) { Icon(Icons.Default.Add, "Baru", Modifier.size(22.dp)) }
            }
            // [FIX, 22 Sep — masukan William] Menu 2-pilihan (Draft/Ruang Kerja) tadinya
            // DropdownMenu polos (bubble kecil nempel FAB) — sekarang ModalBottomSheet dengan
            // judul+deskripsi per opsi, niru gambar referensi yang dikasih William ("Mulai
            // sesuatu" ala Drive). Ditaruh sebagai overlay TERPISAH dari Box FAB di atas (bukan
            // anchored kayak DropdownMenu), soalnya ModalBottomSheet emang bukan dropdown — dia
            // nempatin dirinya sendiri relatif ke layar, bukan ke composable pemicunya.
            if (fabMenuOpen) {
                CreateMenuSheet(
                    onDismiss = { fabMenuOpen = false },
                    onCreateWorkspace = { showCreate = true },
                    onCreateDraft = { vm.setShowCreateDraft(true) }
                )
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AppDialog("Ruang Kerja Baru", { showCreate = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column { EyebrowLabel("Nama", modifier = Modifier.padding(bottom = 6.dp)); AppInputFlat(name, { name = it }, "cth: Kuliah Semester 5") }
                Column { EyebrowLabel("Deskripsi (Opsional)", modifier = Modifier.padding(bottom = 6.dp)); AppInputFlat(desc, { desc = it }, "Topik atau tujuan belajar...", singleLine = false, minLines = 2) }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.padding(top = 4.dp)) {
                    GhostBtn("Batal", { showCreate = false }, Modifier.weight(1f))
                    PrimaryBtn("Buat", { if (name.isNotBlank()) { vm.addWorkspace(name.trim(), desc.trim()); showCreate = false } }, Modifier.weight(2f), enabled = name.isNotBlank())
                }
            }
        }
    }

    // [BARU, 16 Nov] Dialog tambah/ubah ScheduleEntry — dipicu dari tombol "+" ATAU tap salah
    // satu baris jadwal di section "Jadwal Hari Ini" (lihat BerandaDashboard/JadwalHariIniSection
    // di bawah file ini).
    if (showScheduleDialog) {
        ScheduleEntryDialog(
            initial = editingSchedule,
            onDismiss = { showScheduleDialog = false },
            onSave = { title, start, end, loc, days ->
                val existing = editingSchedule
                if (existing == null) vm.addScheduleEntry(title, start, end, loc, days)
                else vm.updateScheduleEntry(existing.copy(title = title.trim(), startTime = start.trim(), endTime = end.trim(), location = loc.trim(), daysOfWeek = days))
                showScheduleDialog = false
            },
            onDelete = editingSchedule?.let { entry -> { vm.deleteScheduleEntry(entry.id); showScheduleDialog = false } }
        )
    }

    // ── Draft — dulu dialog kecil (AppInput berkotak, minLines=5, tombol Simpan manual).
    // Sekarang overlay LAYAR PENUH tanpa kotak/border (mirip rasa nulis di notebook beneran),
    // autosave berjalan sendiri (gak perlu tombol Simpan) — lihat DraftEditorOverlay di bawah.
    // showCreateDraft sebagai TRIGGER tetap sama persis kayak sebelumnya, cuma yang
    // di-render pas aktif yang berubah.
    if (showCreateDraft) {
        DraftEditorOverlay(
            initial = null,
            onDeleteDraft = { id -> vm.deleteDraft(id) },
            onUpsertDraft = { draft -> vm.upsertDraft(draft) },
            onSaveDraftAndCheckMatch = { draft, shouldSave, onDone -> vm.saveDraftAndCheckMatch(draft, shouldSave, onDone) },
            onDismiss = { vm.setShowCreateDraft(false) }
        )
    }

    // [DIPINDAH, 19 Okt — masukan William: "untuk munculin pop up nya nggak usah di tutup
    // halaman notifikasi biar aja tetep di dalam sana, ribet kalau harus buka tutup lagi"]
    // draftEditTarget (overlay "Lihat"), draftMatch (popup saran — dulu di sini, dengan
    // Ingatkan-nanti/Lihat/Pindahkan/Batal), DAN chapterPicker (lanjutan draftMatch, muncul
    // kalau tombol "Pindahkan" ditekan & workspace tujuan punya >1 bab) semuanya dipindah ke
    // RuangKerjaApp (MainActivity.kt) — dirender DI ATAS NavHost di sana sekarang, bukan di
    // sini lagi. Alasannya: trigger-nya (SuggestionRow di NotificationCenterScreen) ada di
    // LAYAR LAIN (bukan Beranda), jadi kalau popup-nya masih dirender di sini, dia gak akan
    // pernah kebaca sama sekali selama user masih di halaman Notifikasi — NavHost cuma
    // nge-compose SATU rute aktif pada satu waktu. State & isi dialognya tetap sama persis di
    // AppViewModel, cuma lokasi RENDER-nya yang pindah. newChapterPrompt (lanjutan chapterPicker,
    // kalau user pilih "+ Buat Bab Baru") ikut pindah juga — lihat catatan di bekas lokasinya,
    // tepat di bawah manualMoveDraft ini.
    //
    // [BARU, 18 Okt — masukan William: "siapkan juga pemindahan custom jadi user bisa pindahin
    // itu sesuka hati"] Beda dari draftMatch (itu OTOMATIS dari kecocokan kata kunci, sekarang
    // dirender di MainActivity.kt — lihat catatan relokasi di atas) — ini user MANUAL milih
    // Ruang Kerja tujuan sendiri, dari mana aja (lihat vm.startManualMove, dipicu dari menu
    // titik tiga draft di drawer). Abis pilih Ruang Kerja, nyambung ke chapterPicker yang SAMA
    // persis (ikut dirender di MainActivity.kt juga sekarang) — gak bikin alur/dialog Bab
    // terpisah.
    val manualMoveDraft by vm.manualMoveWorkspacePicker.collectAsStateWithLifecycle()
    manualMoveDraft?.let { draft ->
        AppDialog("Pindahkan ke Ruang Kerja", { vm.cancelManualMove() }) {
            if (workspaces.isEmpty()) {
                Text("Belum ada Ruang Kerja. Buat Ruang Kerja terlebih dahulu.", color = AppTextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    workspaces.forEach { ws ->
                        GhostBtn(ws.name.ifBlank { "(Tanpa Nama)" }, { vm.pickWorkspaceForManualMove(ws) }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    // [DIPINDAH, 19 Okt] newChapterPrompt ("Muncul abis user mutusin draft perlu Bab BARU, baik
    // dari alur otomatis draftMatch maupun pemindahan manual di atas — field nama udah keisi
    // SARAN dari generateChapterName(), util/DraftNaming.kt") ikut pindah ke MainActivity.kt
    // bareng draftMatch/chapterPicker — alasan sama persis: dia lanjutan chapterPicker ("+ Buat
    // Bab Baru"), jadi harus kebaca juga walau trigger-nya dari luar Beranda.

    renameTarget?.let { ws ->
        var name by remember(ws.id) { mutableStateOf(ws.name) }
        AppDialog("Ubah Nama", { renameTarget = null }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppInputFlat(name, { name = it }, "Nama ruang kerja")
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.padding(top = 4.dp)) {
                    GhostBtn("Batal", { renameTarget = null }, Modifier.weight(1f))
                    PrimaryBtn("Simpan", {
                        if (name.isNotBlank()) { vm.updateWorkspace(ws.copy(name = name.trim())); renameTarget = null }
                    }, Modifier.weight(2f), enabled = name.isNotBlank())
                }
            }
        }
    }

    confirmDel?.let { ws ->
        AlertDialog(
            onDismissRequest = { confirmDel = null },
            containerColor   = AppBgCard,
            shape            = RoundedCornerShape(Radius.dialog),
            icon             = { Icon(Icons.Default.DeleteForever, null, tint = Danger) },
            title            = { Text("Hapus Ruang Kerja?", color = AppText, fontWeight = FontWeight.Bold) },
            text             = { Text("\"${ws.name}\" beserta semua bab dan materi di dalamnya akan dihapus permanen.", color = AppTextMuted, lineHeight = 20.sp) },
            confirmButton    = { TextButton(onClick = { vm.deleteWorkspace(ws.id); confirmDel = null }) { Text("Hapus", color = Danger, fontWeight = FontWeight.Bold) } },
            dismissButton    = { TextButton(onClick = { confirmDel = null }) { Text("Batal", color = AppTextMuted) } }
        )
    }

    if (showSearch) {
        SearchOverlay({ q -> vm.search(q) }, onOpenWorkspace = onOpen, onOpenChapter = onOpenChapter, onDismiss = { showSearch = false })
    }
}

// ── Menu FAB Beranda — ModalBottomSheet "Mulai sesuatu" niru gambar referensi William
// (pola ala Drive: judul+subjudul di atas, opsi dikelompokkan dalam satu kartu dengan
// ikon+judul+deskripsi+chevron per baris, Batal berdiri sendiri di bawah kartu). Pola
// hide()-dulu-baru-dismiss sama persis kayak CardOverflowMenu di CommonComponents.kt —
// biar animasi nutupnya mulus, bukan ujug-ujug ilang. ──
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateMenuSheet(onDismiss: () -> Unit, onCreateWorkspace: () -> Unit, onCreateDraft: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun closeSheet() { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }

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
                    Text("Mulai sesuatu", color = AppText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Pilih apa yang ingin Anda buat.", color = AppTextMuted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 1.dp))
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card)).background(AppBgMuted)) {
                CreateMenuRow(Icons.Outlined.FolderOpen, "Workspace", "Buat ruang kerja baru untuk materi dan bab Anda.") {
                    onCreateWorkspace(); closeSheet()
                }
                HorizontalDivider(color = AppBorder.copy(alpha = 0.4f))
                CreateMenuRow(Icons.Outlined.Description, "Draft", "Catatan cepat, kapan saja.") {
                    onCreateDraft(); closeSheet()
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
private fun CreateMenuRow(icon: ImageVector, title: String, desc: String, onClick: () -> Unit) {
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

// ── Aksi menu kartu Ruang Kerja. [DIGABUNG, audit duplikasi 2 Okt] Dulu daftar aksi (Ubah nama, Duplikat,
// Ekspor, Laporan PDF, Pin, Hapus) PLUS fungsi ekspornya ditulis dua kali persis sama di WorkspaceCardGrid
// dan WorkspaceCard (tampilan grid vs daftar) — menambah satu menu di salah satunya membuat dua tampilan
// itu beda diam-diam. Sekarang satu sumber; kedua tampilan cuma beda tata letak. ──
@Composable
private fun workspaceMenuActions(ws: Workspace, vm: AppViewModel, onRename: () -> Unit, onDelete: () -> Unit): List<CardMenuAction> {
    val date = remember(ws.createdAt) { DateUtils.formatDisplayDate(ws.createdAt) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    return listOf(
        CardMenuAction("Dibuat $date", Icons.Default.CalendarToday, enabled = false, onClick = {}),
        CardMenuAction("Ubah nama", Icons.Outlined.EditNote, onClick = onRename),
        CardMenuAction("Duplikat", Icons.Outlined.ContentCopy, onClick = { vm.duplicateWorkspace(ws) }),
        CardMenuAction("Ekspor", Icons.Outlined.IosShare, onClick = {
            launchExportShare(scope, ctx, "application/json", "Ekspor Ruang Kerja", "Gagal ekspor ruang kerja.") { vm.buildWorkspaceExportFile(ws.id) }
        }),
        CardMenuAction("Buat Laporan (PDF)", Icons.Outlined.PictureAsPdf, onClick = {
            scope.launch {
                try {
                    val uri = vm.buildWorkspaceReportPdf(ws.id)
                    if (uri == null) { Toast.makeText(ctx, "Gagal membuat laporan (perlu Android 10 ke atas).", Toast.LENGTH_LONG).show(); return@launch }
                    Toast.makeText(ctx, "Laporan tersimpan di Documents/Ruang Kerja", Toast.LENGTH_LONG).show()
                } catch (e: Exception) { Toast.makeText(ctx, "Gagal membuat laporan: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }),
        CardMenuAction(if (ws.pinned) "Lepas Pin" else "Pin ke atas", Icons.Outlined.PushPin, onClick = { vm.toggleWorkspacePin(ws) }),
        // [BARU, 27 Nov — Favorit gak bisa di-set dari mana pun, layar Favorit selalu kosong]
        CardMenuAction(if (ws.favorited) "Hapus dari Favorit" else "Tambah ke Favorit", if (ws.favorited) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, onClick = { vm.toggleFavoriteWorkspace(ws) }),
        CardMenuAction("Hapus", Icons.Outlined.DeleteOutline, danger = true, onClick = onDelete)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkspaceCardGrid(ws: Workspace, vm: AppViewModel, onOpen: (String) -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    var menuExpanded by remember { mutableStateOf(false) }


    // TANPA fill/background (bukan AppCard), tapi dikasih outline 1dp tipis biar tetep
    // ada batas antar tile — kalau polos tanpa apa-apa, di grid malah lebih parah nggak
    // kelihatan batasnya dibanding mode list (nggak ada garis pemisah natural kayak divider).
    // [UBAH, 23 Nov — laporan William: kartu Ruang Kerja mode Grid kegedean] Padding/ikon/teks
    // dikecilin proporsional. [CATATAN JUJUR] tebakan terbaik, belum diukur di device beneran.
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .border(1.dp, AppBorder.copy(alpha = 0.5f), RoundedCornerShape(Radius.card))
            .combinedClickable(onClick = { onOpen(ws.id) }, onLongClick = { menuExpanded = true })
            .padding(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.FolderOpen, null, tint = AppTextMuted, modifier = Modifier.size(24.dp))
            CardOverflowMenu(
                expanded = menuExpanded,
                onExpandedChange = { menuExpanded = it },
                actions = workspaceMenuActions(ws, vm, onRename, onDelete)
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (ws.pinned) Icon(Icons.Outlined.PushPin, null, tint = AppAccent, modifier = Modifier.size(10.dp))
            Text(ws.name, color = AppText, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        if (ws.description.isNotBlank()) {
            Text(ws.description, color = AppTextMuted, fontSize = 11.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkspaceCard(ws: Workspace, vm: AppViewModel, onOpen: (String) -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    var menuExpanded by remember { mutableStateOf(false) }


    // TANPA AppCard, tapi dikasih garis pembatas tipis di bawah tiap baris — pas dicoba
    // ternyata tanpa itu beneran nggak kerasa ada batas antar item (apalagi di mode terang,
    // AppBgCard cuma beda dikit banget dari AppBg).
    // [UBAH, 23 Nov — laporan William: baris Ruang Kerja mode List kegedean] Padding/ikon/teks
    // dikecilin proporsional. [CATATAN JUJUR] tebakan terbaik, belum diukur di device beneran.
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = { onOpen(ws.id) }, onLongClick = { menuExpanded = true })
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Outlined.FolderOpen, null, tint = AppTextMuted, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (ws.pinned) Icon(Icons.Outlined.PushPin, null, tint = AppAccent, modifier = Modifier.size(11.dp))
                    Text(ws.name, color = AppText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                }
                if (ws.description.isNotBlank()) Text(ws.description, color = AppTextMuted, fontSize = 11.5.sp, maxLines = 1, modifier = Modifier.padding(top = 1.dp))
            }
            CardOverflowMenu(
                expanded = menuExpanded,
                onExpandedChange = { menuExpanded = it },
                actions = workspaceMenuActions(ws, vm, onRename, onDelete)
            )
        }
        HorizontalDivider(color = AppBorder.copy(alpha = 0.5f))
    }
}

// [PECAH, 21 Nov — Kelompok A audit SOLID] Composable dasbor Beranda (BerandaDashboard,
// GreetingHeader, TodoHariIniSection/Row, ProgresRingRow, AksesCepatRow/Item, LanjutkanCard,
// MateriTerbaruSection/RowItem, JadwalHariIniSection/TimelineRow, data class MateriTerbaruRow)
// SUDAH PINDAH ke file baru BerandaDashboard.kt (package yang sama, ui.screens) — murni biar
// file ini nggak sebesar sebelumnya (dulu 1086 baris), ISI/LOGIC-nya DISALIN APA ADANYA, nol
// ubahan perilaku. JadwalEntryRow, scheduleEntryMinutes, dan ScheduleEntryDialog (dulu di bawah
// file ini, dipakai bareng JadwalScreen.kt) SUDAH PINDAH juga ke ui/components/CommonComponents.kt
// — lebih pas di situ karena genuinely dipakai BERSAMA oleh WorkspaceListScreen.kt (lewat
// BerandaDashboard.kt) dan JadwalScreen.kt, bukan cuma "numpang" di salah satu layar pemanggilnya.
// WorkspaceKamuHeader di bawah ini TETAP TINGGAL di sini (BUKAN ikut pindah ke BerandaDashboard.kt)
// karena dia dipanggil LANGSUNG dari badan WorkspaceListScreen (bukan dari dalam BerandaDashboard)
// dan lebih berkaitan erat sama daftar Ruang Kerja (toggle Grid/List yang dia tampilkan ada tepat
// di atas WorkspaceCardGrid/WorkspaceCard). [TIDAK DIUJI DI COMPILER] sama kayak seluruh ronde
// Kelompok A — lihat CHANGELOG.

/** Label section "Workspace Kamu" (BARU, 18-19 Nov) — satu-satunya pengganti akses tab/kartu
 *  Workspace lama. Toggle Grid/List PINDAH ke sini (dulu di header paling atas) — fiturnya TETAP
 *  ADA, nol ubahan logic (masih vm.toggleLayoutGrid() yang sama), cuma lebih dekat ke daftar
 *  Ruang Kerja yang dia pengaruhi. */
@Composable
private fun WorkspaceKamuHeader(layoutGrid: Boolean, onToggleLayout: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        EyebrowLabel("Workspace Kamu")
        IconActionBtn(if (layoutGrid) Icons.Default.ViewList else Icons.Default.GridView, if (layoutGrid) "Tampilan Daftar" else "Tampilan Grid", 18.dp, onToggleLayout)
    }
}

