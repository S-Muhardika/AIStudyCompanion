package com.ruangkerja.companion.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruangkerja.companion.data.db.*
import com.ruangkerja.companion.util.DateUtils
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.assets.*
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.viewmodel.SearchResult
import kotlinx.coroutines.flow.StateFlow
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

/** [BARU, 6 Des — v2.2.111] Tombol profil di header: foto akun bulat (huruf nama bila foto belum ada, ikon akun bila belum masuk). */
@Composable
private fun HeaderProfileBtn(profil: ProfilRingkas, onClick: () -> Unit) {
    val user by profil.currentUser.collectAsStateWithLifecycle()
    val profile by profil.profile.collectAsStateWithLifecycle()
    val avatar by profil.avatar.collectAsStateWithLifecycle()
    IconButton(onClick = onClick, modifier = Modifier.size(38.dp).semantics { contentDescription = "Akun" }) {
        ProfileAvatar(avatar, profile?.displayName, user?.email, size = 28.dp)
    }
}

/**
 * [BARU, 3 Des — audit SOLID ISP batch 3, langkah 6a] Aksi menu kartu Ruang Kerja (Duplikat, Ekspor, Laporan PDF, Pin,
 * Favorit) yang dipakai [workspaceMenuActions], [WorkspaceCardGrid], dan [WorkspaceCard]; ketiganya tidak perlu
 * mengenal AppViewModel maupun aksi daftar yang lain.
 */
class WorkspaceMenuActions(
    val duplicate: (Workspace) -> Unit,
    val buildExportFile: suspend (workspaceId: String) -> java.io.File?,
    val buildReportPdf: suspend (workspaceId: String) -> android.net.Uri?,
    val togglePin: (Workspace) -> Unit,
    val toggleFavorite: (Workspace) -> Unit
)

/**
 * [BARU, 3 Des — audit SOLID ISP batch 3, langkah 6a] Bagian "daftar Ruang Kerja" yang dibutuhkan Beranda dari luar:
 * empat aliran state (daftar, kesiapan data, tampilan grid, Draft yang sedang dipindahkan manual), tujuh aksi
 * (ganti tampilan, tambah, ubah, hapus, cari, batal dan pilih pada pemindahan manual), dan [menu] untuk kartu.
 * Bagian dasbor/Jadwal dan Draft ada di [BerandaDashboardUi] dan [BerandaDraftUi] (langkah 6b).
 */
class DaftarRuangKerjaUi(
    val workspaces: StateFlow<List<Workspace>>,
    val isReady: StateFlow<Boolean>,
    val layoutGrid: StateFlow<Boolean>,
    val manualMoveDraft: StateFlow<Draft?>,
    val toggleLayout: () -> Unit,
    val add: (name: String, description: String) -> Unit,
    val update: (Workspace) -> Unit,
    val delete: (workspaceId: String) -> Unit,
    val search: (query: String) -> List<SearchResult>,
    val cancelManualMove: () -> Unit,
    val pickForManualMove: (Workspace) -> Unit,
    val menu: WorkspaceMenuActions
)

/**
 * [BARU, 3 Des — audit SOLID ISP batch 3, langkah 6b] Bagian dasbor Beranda (Progres, Jadwal Hari Ini, Lanjutkan, Materi
 * Terbaru) yang dibutuhkan dari luar: lima aliran state dan empat aksi (centang Tugas, tambah, ubah, dan hapus Jadwal).
 */
class BerandaDashboardUi(
    val tasks: StateFlow<List<Task>>,
    val scheduleEntries: StateFlow<List<ScheduleEntry>>,
    val lastChapterCard: StateFlow<Pair<Chapter, Workspace>?>,
    val allChapters: StateFlow<List<Chapter>>,
    val allMaterials: StateFlow<List<Material>>,
    val toggleTask: (Task) -> Unit,
    val addScheduleEntry: (title: String, startTime: String, endTime: String, location: String, daysOfWeek: Set<Int>) -> Unit,
    val updateScheduleEntry: (ScheduleEntry) -> Unit,
    val deleteScheduleEntry: (entryId: String) -> Unit
)

/**
 * [BARU, 3 Des — audit SOLID ISP batch 3, langkah 6b] Bagian pembuatan Draft dari Beranda: pemicu overlay editor
 * (`showCreate`, dibagi dengan menu samping lewat ViewModel) dan tiga aksi simpan untuk [DraftEditorOverlay].
 */
class BerandaDraftUi(
    val showCreate: StateFlow<Boolean>,
    val setShowCreate: (Boolean) -> Unit,
    val delete: (draftId: String) -> Unit,
    val upsert: (Draft) -> Unit,
    val saveAndCheckMatch: (Draft, shouldSave: Boolean, onDone: () -> Unit) -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
// [UBAH, 3 Des — audit SOLID ISP batch 3, langkah 6a dan 6b] Dulu menerima AppViewModel utuh (30 anggota dipakai); kini
// [ruangKerja] (daftar Ruang Kerja), [dasbor] (dasbor dan Jadwal), dan [draftUi] (Draft).
fun WorkspaceListScreen(
    ruangKerja: DaftarRuangKerjaUi, dasbor: BerandaDashboardUi, draftUi: BerandaDraftUi, onOpen: (String) -> Unit, onOpenChapter: (String) -> Unit,
    // [UBAH, 6 Des — v2.2.111, halaman Akun] `onSettings` diganti `profil` + `onProfile`: ikon profil di header kini foto
    // akun dan membuka halaman Akun (bukan Pengaturan; Pengaturan tetap lewat drawer). `profil` juga memberi nama sapaan.
    profil: ProfilRingkas, onProfile: () -> Unit, onNotifications: () -> Unit, onOpenDrawer: () -> Unit,
    // [BARU, 18-19 Nov — redesain Beranda tahap 2, Akses Cepat baru Draft/Favorit/Kalender/Todo
    // List] 3 callback navigasi baru buat Akses Cepat yang BARU (lihat AksesCepatRow di bawah).
    // "Draft" Akses Cepat SENGAJA TIDAK dapet callback baru — reuse onOpenDrawer yang SUDAH ADA
    // (drawer isinya daftar draft, sama kayak tombol Menu header versi lama).
    onOpenTasks: () -> Unit, onOpenSchedule: () -> Unit, onOpenFavorit: () -> Unit
) {
    val workspaces by ruangKerja.workspaces.collectAsStateWithLifecycle()
    val isReady by ruangKerja.isReady.collectAsStateWithLifecycle()
    val layoutGrid by ruangKerja.layoutGrid.collectAsStateWithLifecycle()
    val tasks by dasbor.tasks.collectAsStateWithLifecycle()
    // [BARU, 16 Nov — redesain Beranda: Progres ring, Akses Cepat, "Lanjutkan", Jadwal Hari Ini]
    // Lihat AppViewModel.kt buat sumber scheduleEntries/lastChapterCard. Dasbor ini SENGAJA
    // nambah balik elemen "berkotak" yang SEBELUMNYA sengaja dihapus dari Beranda (lihat catatan
    // "[DIHAPUS] 3 pil..." di bawah) — keputusan EKSPLISIT William (desain referensi + minta
    // fitur Todo/Jadwal beneran dibikin, bukan cuma kosmetik), BUKAN kelupaan soal keputusan lama.
    val scheduleEntries by dasbor.scheduleEntries.collectAsStateWithLifecycle()
    val lastChapterCard by dasbor.lastChapterCard.collectAsStateWithLifecycle()
    // [BARU, 18-19 Nov — redesain Beranda tahap 2, Gambar 2: section "Materi Terbaru"] allChapters/
    // allMaterials BARU di AppViewModel (lintas-workspace, beda dari vm.chapters/vm.materials yang
    // ke-scope ke Bab/Ruang-Kerja yang lagi dibuka — lihat catatan di AppViewModel.kt). Dipakai
    // JUGA buat resolve nama Bab/Ruang-Kerja induk tiap Materi Terbaru (materiTerbaru di bawah).
    val allChapters by dasbor.allChapters.collectAsStateWithLifecycle()
    val allMaterials by dasbor.allMaterials.collectAsStateWithLifecycle()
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
    val showCreateDraft by draftUi.showCreate.collectAsStateWithLifecycle()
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
    val salam = when { hour in 4..10 -> "Selamat pagi"; hour in 11..14 -> "Selamat siang"; hour in 15..17 -> "Selamat sore"; else -> "Selamat malam" }
    // [BARU, 6 Des — v2.2.111] Nama depan hanya ada bila sudah masuk ("Selamat pagi, William"); tanpa login tetap "Selamat pagi".
    val greetingName by profil.greetingName.collectAsStateWithLifecycle()
    val greeting = greetingName?.let { "$salam, $it" } ?: salam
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
    // [UBAH, 6 Des — v2.2.111] Ikon profil dulu hanya pengganti visual yang membuka Pengaturan (app belum punya layar
    // Profil). Sekarang halaman Akun ada: ikon ini menampilkan foto akun (atau ikon akun bila belum masuk) dan membuka
    // halaman Akun lewat `onProfile`.
    Scaffold(
        containerColor = AppBg,
        topBar = {
            Column(Modifier.fillMaxWidth().background(AppBg).padding(top = cappedStatusBarTopPadding() + 8.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.sm, top = 6.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(RkrIcon.BookOpen.vector(), null, tint = AppAccent, modifier = Modifier.size(22.dp))
                    Text(
                        "RKR", color = AppText, fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 0.2.sp,
                        modifier = Modifier.weight(1f).padding(start = 6.dp)
                    )
                    HeaderIconBtn(RkrIcon.Search.vector(), "Cari") { showSearch = true }
                    // onNotifications SUDAH dipasang dari MainActivity.kt sejak lama (lihat
                    // composable("home")), tapi SEBELUM ini belum pernah benar-benar dipanggil
                    // di dalam badan WorkspaceListScreen — sekarang baru dipakai di sini.
                    HeaderIconBtn(RkrIcon.Bell.vector(), "Notifikasi", onNotifications)
                    HeaderProfileBtn(profil, onProfile)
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
                            Icon(RkrIcon.Warning.vector(), null, tint = Danger, modifier = Modifier.size(17.dp))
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
                                    onToggleTask = { dasbor.toggleTask(it) },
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
                                        RkrIcon.Folder.vector(),
                                        "Belum ada ruang kerja",
                                        "Ruang kerja membantumu mengelompokkan bab dan materi per topik atau mata kuliah.",
                                        actionLabel = "Buat Ruang Kerja",
                                        actionIcon = RkrIcon.Add.vector(),
                                        onAction = { showCreate = true },
                                        illustration = RkrIllustration.WelcomeWorkspace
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
                                    onToggleTask = { dasbor.toggleTask(it) },
                                    onOpenDraft = onOpenDrawer, onOpenFavorit = onOpenFavorit, onOpenSchedule = onOpenSchedule, onOpenTasks = onOpenTasks,
                                    onAddSchedule = { editingSchedule = null; showScheduleDialog = true },
                                    onEditSchedule = { editingSchedule = it; showScheduleDialog = true }
                                )
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                WorkspaceKamuHeader(layoutGrid) { ruangKerja.toggleLayout() }
                            }
                            items(workspaces, key = { it.id }) { ws ->
                                WorkspaceCardGrid(ws, ruangKerja.menu, onOpen, onRename = { renameTarget = ws }, onDelete = { confirmDel = ws })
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
                                    onToggleTask = { dasbor.toggleTask(it) },
                                    onOpenDraft = onOpenDrawer, onOpenFavorit = onOpenFavorit, onOpenSchedule = onOpenSchedule, onOpenTasks = onOpenTasks,
                                    onAddSchedule = { editingSchedule = null; showScheduleDialog = true },
                                    onEditSchedule = { editingSchedule = it; showScheduleDialog = true }
                                )
                                Spacer(Modifier.height(Spacing.sm))
                                WorkspaceKamuHeader(layoutGrid) { ruangKerja.toggleLayout() }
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
                                WorkspaceCard(ws, ruangKerja.menu, onOpen, onRename = { renameTarget = ws }, onDelete = { confirmDel = ws })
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
                ) { Icon(RkrIcon.Add.vector(), "Baru", Modifier.size(22.dp)) }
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
                    onCreateDraft = { draftUi.setShowCreate(true) }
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
                    PrimaryBtn("Buat", { if (name.isNotBlank()) { ruangKerja.add(name.trim(), desc.trim()); showCreate = false } }, Modifier.weight(2f), enabled = name.isNotBlank())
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
                if (existing == null) dasbor.addScheduleEntry(title, start, end, loc, days)
                else dasbor.updateScheduleEntry(existing.copy(title = title.trim(), startTime = start.trim(), endTime = end.trim(), location = loc.trim(), daysOfWeek = days))
                showScheduleDialog = false
            },
            onDelete = editingSchedule?.let { entry -> { dasbor.deleteScheduleEntry(entry.id); showScheduleDialog = false } }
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
            onDeleteDraft = { id -> draftUi.delete(id) },
            onUpsertDraft = { draft -> draftUi.upsert(draft) },
            onSaveDraftAndCheckMatch = { draft, shouldSave, onDone -> draftUi.saveAndCheckMatch(draft, shouldSave, onDone) },
            onDismiss = { draftUi.setShowCreate(false) }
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
    val manualMoveDraft by ruangKerja.manualMoveDraft.collectAsStateWithLifecycle()
    manualMoveDraft?.let { draft ->
        AppDialog("Pindahkan ke Ruang Kerja", { ruangKerja.cancelManualMove() }) {
            if (workspaces.isEmpty()) {
                Text("Belum ada Ruang Kerja. Buat Ruang Kerja terlebih dahulu.", color = AppTextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    workspaces.forEach { ws ->
                        GhostBtn(ws.name.ifBlank { "(Tanpa Nama)" }, { ruangKerja.pickForManualMove(ws) }, Modifier.fillMaxWidth())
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
                        if (name.isNotBlank()) { ruangKerja.update(ws.copy(name = name.trim())); renameTarget = null }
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
            icon             = { Icon(RkrIcon.Delete.vector(), null, tint = Danger) },
            title            = { Text("Hapus Ruang Kerja?", color = AppText, fontWeight = FontWeight.Bold) },
            text             = { Text("\"${ws.name}\" beserta semua bab dan materi di dalamnya akan dihapus permanen.", color = AppTextMuted, lineHeight = 20.sp) },
            confirmButton    = { TextButton(onClick = { ruangKerja.delete(ws.id); confirmDel = null }) { Text("Hapus", color = Danger, fontWeight = FontWeight.Bold) } },
            dismissButton    = { TextButton(onClick = { confirmDel = null }) { Text("Batal", color = AppTextMuted) } }
        )
    }

    if (showSearch) {
        SearchOverlay({ q -> ruangKerja.search(q) }, onOpenWorkspace = onOpen, onOpenChapter = onOpenChapter, onDismiss = { showSearch = false })
    }
}
