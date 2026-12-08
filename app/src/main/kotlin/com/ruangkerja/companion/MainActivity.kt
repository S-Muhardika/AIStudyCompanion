package com.ruangkerja.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.screens.*
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.viewmodel.AppViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // [BARU, 26 Nov — app v2.2.60 nyangkut di splash lalu ditendang keluar, logcat tidak ada]
        // Pencatat diagnostik startup (util/StartupDiagnostics.kt): kalau crash/macet, tulis file
        // `rkr-diagnostik-*.txt` di folder Unduh. Buang 3 baris StartupDiagnostics di file ini kalau tak perlu lagi.
        com.ruangkerja.companion.util.StartupDiagnostics.install(this)
        // [DIKEMBALIKAN, 27 Nov] Dugaan "state tersimpan" (v2.2.62) SALAH — penyebab asli crash startup
        // ketemu lewat rkr-diagnostik-*.txt (init-order AppViewModel), jadi pemulihan state normal dikembalikan.
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // [BARU, Fase 3 ekosistem draft] Notifikasi saran draft (NotificationHelper.
        // buildSuggestionNotification) nyisipin extra ini biar app kebuka LANGSUNG ke
        // halaman Notifikasi, bukan Beranda seperti biasa.
        val openNotifications = intent?.getBooleanExtra(
            com.ruangkerja.companion.notification.NotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false
        ) ?: false
        setContent {
            LaunchedEffect(Unit) { com.ruangkerja.companion.util.StartupDiagnostics.markFirstComposition() }
            val vm: AppViewModel = viewModel()
            // [BARU, 5 Des — audit fondasi data] Dulu kegagalan menulis data ke HP (disk penuh, galat I/O) diam-diam
            // diabaikan. Kini pengguna diberi tahu, dengan jeda 15 detik supaya simpan otomatis yang gagal
            // berulang tidak membanjiri layar.
            val context = androidx.compose.ui.platform.LocalContext.current
            LaunchedEffect(vm) {
                val throttle = com.ruangkerja.companion.util.NotifyThrottle(15_000L)
                vm.storageWriteFailures.collect {
                    if (throttle.shouldNotify(android.os.SystemClock.elapsedRealtime())) {
                        android.widget.Toast.makeText(
                            context,
                            "Data tidak dapat disimpan ke penyimpanan perangkat. Periksa ruang penyimpanan, lalu coba lagi.",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()
            val accent by vm.accent.collectAsStateWithLifecycle()
            val language by vm.language.collectAsStateWithLifecycle()
            AppTheme(themeMode = themeMode, accent = accent, language = language) {
                RuangKerjaApp(vm, openNotifications = openNotifications)
            }
        }
    }
}

@Composable
fun RuangKerjaApp(vm: AppViewModel, openNotifications: Boolean = false) {
    val nav = rememberNavController()
    // [BARU, 8 Des — v2.2.118, login baru] Dialog kata sandi baru setelah tautan "atur ulang kata sandi" dibuka dari email.
    // Hanya tampil bila sesi pemulihan benar-benar aktif (pengguna sudah masuk), dan di tingkat aplikasi karena tautan
    // bisa membuka aplikasi dari layar mana pun.
    val recovery by vm.passwordRecovery.collectAsStateWithLifecycle()
    val recoveryUser by vm.currentUser.collectAsStateWithLifecycle()
    if (recovery && recoveryUser != null) NewPasswordDialog(remember(vm) { akunMasukUi(vm) })
    val currentEntry by nav.currentBackStackEntryAsState()
    // [FIX, 15 Okt — laporan William: bottom nav bar + FAB "+" di Beranda "loncat" pas app baru
    // dibuka, tombolnya sempet gak kena pas diklik] currentBackStackEntryAsState() masih null di
    // FRAME PERTAMA — NavHost di bawah baru nempelin graph & pindah ke startDestination belakangan
    // di composition pass yang sama, sedangkan State dari currentBackStackEntryAsState() baru
    // kebaruin di recomposition BERIKUTNYA. Akibatnya currentRoute null sesaat → isHome/isBeranda
    // ikut false → NavigationBar() di slot bottomBar Scaffold bawah SAMA SEKALI gak dirender di
    // frame itu. WorkspaceListScreen nempatin FAB "+"-nya lewat Box(Modifier.align(BottomEnd)) yang
    // ngisi tinggi NavHost (dikurangin padding dari Scaffold ini) — pas NavigationBar belum ada,
    // tinggi yang kesedia buat NavHost SEMENTARA lebih tinggi dari harusnya, jadi FAB-nya kerender
    // lebih ke bawah. Begitu frame berikutnya currentRoute kebaca "home" & NavigationBar nongol,
    // Scaffold ngitung ulang padding-nya (NavHost ngecil nyisain tempat buat bar), FAB-nya "loncat"
    // naik — pas-pasan sama momen user ngeklik, jadi tombolnya kerasa gak kena/gak responsif.
    // Fallback "home" di bawah ini BUKAN tebakan sembarangan: itu persis startDestination NavHost
    // ("startDestination = "home"", lihat di bawah) — satu-satunya rute yang MUNGKIN aktif sebelum
    // graph-nya nempel. Abis frame pertama, currentEntry gak pernah null lagi selama app hidup
    // (termasuk pas dibuka dari notifikasi — LaunchedEffect(openNotifications) baru jalan belakangan,
    // frame pertamanya tetap "home" juga), jadi fallback ini gak pernah kepake di luar momen startup.
    val currentRoute = currentEntry?.destination?.route ?: "home"
    val isHome = currentRoute in TABS.map { it.route }   // = rute yang punya bottom bar (Beranda/Tugas/Progres), BUKAN cuma Beranda
    // [FIX, 1 Okt — laporan William: drawer bisa dibuka dari mana saja, harusnya cuma di Beranda]
    // ModalNavigationDrawer punya gesturesEnabled = true secara bawaan, jadi geser dari tepi kiri
    // membuka drawer di SEMUA rute (Tugas, Progres, Pengaturan, Detail Ruang Kerja/Bab, Editor,
    // Notifikasi). Padahal isinya (draf, saran, pintasan) hanya masuk akal di Beranda: tombol "Draf
    // baru" di drawer cuma mengubah state yang overlay-nya dirender WorkspaceListScreen, jadi dari
    // rute lain overlay-nya baru muncul tiba-tiba saat kembali ke Beranda. Sekarang gestur hanya
    // aktif di rute "home" (bukan Tugas/Progres, makanya `isHome` di atas tidak dipakai di sini).
    // Tombol Menu (onOpenDrawer) memang sudah cuma dipasang di WorkspaceListScreen.
    val isBeranda = currentRoute == "home"

    // [FIX, 22 Sep — laporan William: side drawer bikin konten "digeser ke bawah" & animasi
    // berantakan pas dibuka] Drawer Beranda DIPINDAH ke sini dari WorkspaceListScreen, ngebungkus
    // Scaffold PALING LUAR di bawah ini (termasuk bottomBar-nya) — bukan cuma konten NavHost
    // kayak sebelumnya. Akar masalahnya: dulu bottomBar disembunyiin manual pas drawer kebuka
    // (lewat isDrawerOpen di ViewModel) soalnya dia "slot" terpisah dari konten NavHost yang
    // dibungkus drawer, jadi kalau gak disembunyiin dia nempel di atas & gak ikut ketutup. Tapi
    // nyembunyiin/nampilin bottomBar itu sendiri bikin Scaffold paling luar ngitung ulang tinggi
    // & padding kontennya SAAT ITU JUGA — persis pas drawer lagi animasi slide masuk — makanya
    // kerasa "ketimpa jadi geser" & dua animasi itu saling nabrak/nggak singkron. Sekarang
    // bottomBar SELALU ada di komposisi apa adanya (gak pernah ditoggle lagi), drawer cuma
    // numpuk scrim+sheet DI ATAS segalanya (termasuk bottomBar) — layout di baliknya gak pernah
    // resize, jadi keliatan bener-bener ketimpa kayak drawer chat AI pada umumnya.
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    val drafts by vm.drafts.collectAsStateWithLifecycle()
    val suggestionHistory by vm.suggestionHistory.collectAsStateWithLifecycle()

    // [BARU, Fase 3 ekosistem draft] Sekali doang pas pertama kali dibuka dari notifikasi
    // saran draft — navigate ke halaman Notifikasi abis NavHost-nya siap (startDestination
    // "home" udah sempat ke-compose dulu sebelum ini jalan).
    LaunchedEffect(openNotifications) {
        if (openNotifications) nav.navigate("notifications")
    }

    // Pindah dari Beranda saat drawer masih terbuka (mis. buka Notifikasi lewat notifikasi sistem):
    // tutup dulu. Gestur sudah mati di rute lain, jadi drawer tidak boleh dibiarkan menggantung terbuka.
    LaunchedEffect(isBeranda) { if (!isBeranda && drawerState.isOpen) drawerState.close() }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = isBeranda,
        drawerContent = {
            HomeDrawerContent(
                drafts = drafts,
                pendingSuggestionCount = suggestionHistory.count { it.status == "SEEN" || it.status == "SNOOZED" || it.status == "PENDING" },
                onOpenDraft = { d -> drawerScope.launch { drawerState.close(); vm.setDraftEditTarget(d) } },
                onNewDraft = { drawerScope.launch { drawerState.close(); vm.setShowCreateDraft(true) } },
                onDeleteDraft = { d -> vm.deleteDraft(d.id) },
                onMoveDraft = { d -> drawerScope.launch { drawerState.close(); vm.startManualMove(d) } },
                onToggleFavoriteDraft = { d -> vm.toggleFavoriteDraft(d) },
                onSettings = { drawerScope.launch { drawerState.close(); nav.navigate("settings") } },
                onNotifications = { drawerScope.launch { drawerState.close(); nav.navigate("notifications") } },
                profil = profilRingkas(vm),
                onProfile = { drawerScope.launch { drawerState.close(); nav.navigate("akun") } }
            )
        }
    ) {
    Scaffold(
        containerColor = AppBg,
        // Tiap layar (AppHeader, header "Selamat pagi" di Beranda, dst) udah nangani
        // padding status bar-nya SENDIRI. Scaffold paling luar ini HARUS dimatiin auto-inset-nya,
        // soalnya kalau nggak, dia bakal nambahin padding status bar SEKALI LAGI di atas punya
        // tiap layar (dobel), dan Scaffold cuma otomatis skip itu kalau ada parameter `topBar`
        // yang diisi (di sini nggak ada, tiap layar bikin headernya sendiri-sendiri).
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            // Sekarang ModalNavigationDrawer ngebungkus Scaffold INI (lihat RuangKerjaApp di
            // atas), jadi bottomBar ini otomatis ikut ke-scrim & ketutup drawer sheet pas
            // dibuka — gak perlu lagi ditoggle manual berdasarkan status drawer.
            if (isHome) {
                AppBottomBar(currentRoute = currentRoute, nav = nav)
            }
        }
    ) { padding ->
        // [FIX, 26 Nov — laporan William (3x, sejak 23 Nov): "ruang hitam" di antara konten
        // Beranda/Jadwal dan bottom nav, "nggak pas sama menu bottom"] AKAR MASALAH (dikonfirmasi
        // dokumentasi resmi Android, developer.android.com/develop/ui/compose/system/material-insets:
        // "Scaffold does not apply the insets to content" + contoh `Modifier.consumeWindowInsets(
        // innerPadding)` "as scaffold doesn't do it by default"): tiap layar tab (Beranda =
        // WorkspaceListScreen, Aktivitas, Jadwal) punya Scaffold SENDIRI TANPA bottomBar dan tanpa
        // contentWindowInsets khusus → default-nya systemBars, jadi padding bawah kontennya =
        // tinggi inset navigation bar sistem. Padahal Scaffold LUAR (ini) SUDAH nyisihin tempat
        // buat NavigationBar (+ inset-nya sendiri) lewat `padding` di bawah, dan padding itu TIDAK
        // ditandai "sudah dikonsumsi" ke anak-anaknya. Hasilnya inset bar-sistem kehitung DUA KALI
        // di rute tab: satu di NavigationBar, satu lagi di Scaffold dalam → muncul strip kosong
        // setinggi inset itu tepat di atas bottom nav (warna AppBg, kelihatan "hitam" di samping
        // bar yang lebih terang), dan FAB ikut terangkat sebesar itu juga. Ini SEBABNYA dua
        // percobaan sebelumnya (padding bawah 96→76dp di v2.2.56, FAB inline di v2.2.58) NOL
        // efek — itu ngubah isi konten, sementara strip-nya bukan dari isi konten. Fix:
        // consumeWindowInsets(padding) — padding yang sudah dipakai NavigationBar ditandai
        // "terkonsumsi", jadi Scaffold di dalam gak nambah inset yang sama lagi. Di rute NON-tab
        // (tanpa NavigationBar) padding bawah = 0 → nol dikonsumsi → perilaku persis seperti
        // sebelumnya. Overlay Dialog (DraftEditorOverlay, SearchOverlay, AppDialog) jendelanya
        // terpisah dengan inset sendiri, jadi gak kena perubahan ini.
        // [BARU, 26 Nov] Tujuan baru "Todo List" (Akses Cepat Beranda + item Favorit): buka tab
        // Jadwal langsung di chip "Tugas". Pakai skema navigasi-tab yang sama persis kayak
        // NavigationBarItem (launchSingleTop + popUpTo(home){saveState} + restoreState), lihat
        // catatan FIX 25 Nov di bawah. JadwalLaunchRequest dibaca & di-reset oleh JadwalScreen.
        val openTasksInJadwal: () -> Unit = {
            JadwalLaunchRequest.openTasksTab = true
            nav.navigate("schedule") {
                launchSingleTop = true
                popUpTo("home") { saveState = true }
                restoreState = true
            }
        }
        NavHost(
            navController = nav, startDestination = "home", modifier = Modifier.padding(padding).consumeWindowInsets(padding).background(AppBg),
            // Pindah antar tab bawah (Beranda/Tugas/Progres) dibikin fade tipis & cepat —
            // nggak butuh animasi geser penuh kayak buka halaman detail, dan lebih ringan
            // buat dirender di HP yang speknya pas-pasan. Navigasi "masuk lebih dalam" (buka
            // workspace/bab/pengaturan) tetap pakai slide, biar kerasa arah navigasinya —
            // durasinya udah dipangkas dua kali (260→190→130) soalnya masih kerasa "delay".
            enterTransition = {
                if (initialState.destination.route in TAB_ROUTES && targetState.destination.route in TAB_ROUTES) fadeIn(animationSpec = tween(140))
                else slideInHorizontally(animationSpec = tween(130), initialOffsetX = { it / 5 }) + fadeIn(animationSpec = tween(120))
            },
            exitTransition = {
                if (initialState.destination.route in TAB_ROUTES && targetState.destination.route in TAB_ROUTES) fadeOut(animationSpec = tween(120))
                else slideOutHorizontally(animationSpec = tween(110), targetOffsetX = { -it / 8 }) + fadeOut(animationSpec = tween(100))
            },
            popEnterTransition = {
                if (initialState.destination.route in TAB_ROUTES && targetState.destination.route in TAB_ROUTES) fadeIn(animationSpec = tween(140))
                else slideInHorizontally(animationSpec = tween(130), initialOffsetX = { -it / 8 }) + fadeIn(animationSpec = tween(120))
            },
            popExitTransition = {
                if (initialState.destination.route in TAB_ROUTES && targetState.destination.route in TAB_ROUTES) fadeOut(animationSpec = tween(120))
                else slideOutHorizontally(animationSpec = tween(110), targetOffsetX = { it / 5 }) + fadeOut(animationSpec = tween(100))
            }
        ) {
            homeRoute(vm, nav, openTasksInJadwal, openDrawer = { drawerScope.launch { drawerState.open() } })
            workspaceRoute(vm, nav)
            chapterRoute(vm, nav)
            editorRoute(vm, nav)
            // [DIHAPUS, 26 Nov — permintaan William: semua logic halaman Tugas pindah ke Jadwal]
            // composable("tasks") { TaskScreen(vm) } — TaskScreen.kt dikosongkan, lihat catatan
            // di JadwalScreen.kt & CHANGELOG. Pintu masuk lamanya (Akses Cepat "Todo List", item
            // Favorit) sekarang lewat `openTasksInJadwal` di atas.
            // [UBAH, 23 Nov — Kelompok B #8 audit SOLID, ISP pilot] ProgressScreen sekarang nerima
            // 2 StateFlow spesifik (vm.workspaces, vm.tasks), bukan `vm` utuh — lihat catatan
            // panjang di definisi fungsinya (ProgressScreen.kt). Rute & TaskScreen di atasnya TIDAK
            // ikut berubah (belum giliran, masih nerima `vm` utuh seperti biasa).
            composable("progress") { ProgressScreen(vm.workspaces, vm.tasks) }
            activityRoute(vm, nav, openTasksInJadwal)
            scheduleRoute(vm)
            favoritRoute(vm, nav, openTasksInJadwal)
            settingsRoute(vm, nav)
            akunRoute(vm, nav)
            composable("notifications") { NotificationCenterScreen(vm.suggestionHistory, { s -> vm.reopenSuggestion(s) }, onBack = { nav.popBackStack() }) }
        }
    }
    } // tutup ModalNavigationDrawer

    // [PECAH, 21 Nov — Kelompok A audit SOLID] Alur "ekosistem draft" (draftEditTarget/
    // draftMatch/chapterPicker/newChapterPrompt) dipindah ke composable terpisah AppRootDialogs
    // di bawah file ini — RuangKerjaApp sekarang murni ngatur drawer+NavHost+bottom-nav (SRP),
    // render dialog level-root didelegasikan ke sana. Isi/aksi tiap dialog DISALIN APA ADANYA,
    // nol ubahan perilaku — sama posisinya di tree composition (sejajar ModalNavigationDrawer,
    // di luar NavHost), jadi tetap SELALU ter-compose berapa pun/di mana pun rute aktifnya,
    // persis seperti sebelumnya. [TIDAK DIUJI DI COMPILER] sama kayak seluruh ronde Kelompok A
    // — lihat CHANGELOG.
    AppRootDialogs(vm)
}
