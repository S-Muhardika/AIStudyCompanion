package com.ruangkerja.companion

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.screens.*
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.viewmodel.AppViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController

// [PECAH, 5 Des — audit SOLID SRP] Definisi rute NavHost dipindah dari MainActivity.kt (RuangKerjaApp dulu ±500 baris
// karena semua rute ditulis di sana). Satu fungsi per rute; isi tiap rute DISALIN APA ADANYA (hanya ditulis ulang
// menjadi ekstensi NavGraphBuilder). Rute "progress" dan "notifications" satu baris dan tetap di MainActivity.kt.
// Yang dibutuhkan dari RuangKerjaApp dikirim sebagai parameter: vm, nav, aksi buka Jadwal tab Tugas, dan aksi buka drawer.

internal fun NavGraphBuilder.homeRoute(vm: AppViewModel, nav: NavHostController, openTasksInJadwal: () -> Unit, openDrawer: () -> Unit) {
        composable("home") {
            // [UBAH, 3 Des — audit SOLID ISP batch 3, langkah 6a dan 6b] Layar menerima tiga paket kecil, bukan AppViewModel.
            WorkspaceListScreen(
                ruangKerja = DaftarRuangKerjaUi(
                    workspaces = vm.workspaces,
                    isReady = vm.isReady,
                    layoutGrid = vm.layoutGrid,
                    manualMoveDraft = vm.manualMoveWorkspacePicker,
                    toggleLayout = { vm.toggleLayoutGrid() },
                    add = { name, desc -> vm.addWorkspace(name, desc) },
                    update = { w -> vm.updateWorkspace(w) },
                    delete = { id -> vm.deleteWorkspace(id) },
                    search = { q -> vm.search(q) },
                    cancelManualMove = { vm.cancelManualMove() },
                    pickForManualMove = { w -> vm.pickWorkspaceForManualMove(w) },
                    menu = WorkspaceMenuActions(
                        duplicate = { w -> vm.duplicateWorkspace(w) },
                        buildExportFile = { id -> vm.buildWorkspaceExportFile(id) },
                        buildReportPdf = { id -> vm.buildWorkspaceReportPdf(id) },
                        togglePin = { w -> vm.toggleWorkspacePin(w) },
                        toggleFavorite = { w -> vm.toggleFavoriteWorkspace(w) }
                    )
                ),
                dasbor = BerandaDashboardUi(
                    tasks = vm.tasks,
                    scheduleEntries = vm.scheduleEntries,
                    lastChapterCard = vm.lastChapterCard,
                    allChapters = vm.allChapters,
                    allMaterials = vm.allMaterials,
                    toggleTask = { t -> vm.toggleTask(t) },
                    addScheduleEntry = { title, start, end, loc, days -> vm.addScheduleEntry(title, start, end, loc, days) },
                    updateScheduleEntry = { entry -> vm.updateScheduleEntry(entry) },
                    deleteScheduleEntry = { id -> vm.deleteScheduleEntry(id) }
                ),
                draftUi = BerandaDraftUi(
                    showCreate = vm.showCreateDraft,
                    setShowCreate = { show -> vm.setShowCreateDraft(show) },
                    delete = { id -> vm.deleteDraft(id) },
                    upsert = { d -> vm.upsertDraft(d) },
                    saveAndCheckMatch = { d, shouldSave, onDone -> vm.saveDraftAndCheckMatch(d, shouldSave, onDone) }
                ),
                onOpen = { id -> vm.selectWorkspace(id); nav.navigate("workspace/$id") },
                onOpenChapter = { id -> vm.selectChapter(id); nav.navigate("chapter/$id") },
                profil = profilRingkas(vm),
                onProfile = { nav.navigate("akun") },
                onNotifications = { nav.navigate("notifications") },
                onOpenDrawer = { openDrawer() },
                // [BARU, 18-19 Nov — Akses Cepat baru] "Todo List" → rute "tasks" yang sudah
                // ada (lepas dari bottom-nav, tapi rute & TaskScreen.kt tetap hidup, lihat
                // catatan TABS di atas). "Kalender" → rute "schedule" BARU (JadwalScreen.kt).
                // "Favorit" → rute "favorit" BARU (FavoritScreen.kt).
                onOpenTasks = openTasksInJadwal,
                // [FIX, 25 Nov — laporan William: abis buka Jadwal dari kartu "Kalender" di
                // Akses Cepat, nge-tap "Beranda"/tab lain di bottom nav nggak ngefek] AKAR
                // MASALAH: "schedule" itu salah satu dari 3 rute TAB (lihat TABS di atas) —
                // satu-satunya cara aman pindah ANTAR rute tab di Navigation Compose adalah
                // SELALU pakai kombinasi launchSingleTop+popUpTo(start){saveState}+
                // restoreState (ini dipakai NavigationBarItem di bawah, PERSIS rekomendasi
                // resmi Android: developer.android.com/guide/navigation/navigation-ui —
                // "Navigating to each destination" buat BottomNavigationView/NavigationBar).
                // Kartu "Kalender" ini SATU-SATUNYA jalur lain yang juga nuju rute tab, tapi
                // panggilannya cuma `nav.navigate("schedule")` POLOS — push instance "schedule"
                // BARU ke back stack TANPA lewat skema popUpTo/singleTop yang sama, bikin back
                // stack berisi 2 "jalur" ke tab yang nggak konsisten satu sama lain. Disamain
                // di sini biar PERSIS kayak nge-tap tab "Jadwal" sendiri — back stack jadi
                // konsisten lagi kayak cuma ada SATU cara masuk ke tiap rute tab.
                onOpenSchedule = {
                    nav.navigate("schedule") {
                        launchSingleTop = true
                        popUpTo("home") { saveState = true }
                        restoreState = true
                    }
                },
                onOpenFavorit = { nav.navigate("favorit") }
            )
        }
}

internal fun NavGraphBuilder.workspaceRoute(vm: AppViewModel, nav: NavHostController) {
        composable("workspace/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
            val id = it.arguments?.getString("id") ?: return@composable
            LaunchedEffect(id) { vm.selectWorkspace(id) }
            // [UBAH, 3 Des — audit SOLID ISP batch 3] Layar menerima paket kecil, bukan AppViewModel.
            WorkspaceDetailScreen(
                wsId = id,
                daftar = DaftarBabUi(
                    chapters = vm.chapters,
                    workspaces = vm.workspaces,
                    layoutGrid = vm.layoutGrid,
                    generationLoading = vm.chapterGenLoading,
                    generationState = vm.chapterGenState,
                    toggleLayout = { vm.toggleLayoutGrid() },
                    add = { wsId, name, desc -> vm.addChapter(wsId, name, desc) },
                    addBulk = { wsId, items -> vm.addChaptersBulk(wsId, items) },
                    updateInfo = { c -> vm.updateChapterInfo(c) },
                    move = { c, targetWsId -> vm.moveChapter(c, targetWsId) },
                    delete = { chId -> vm.deleteChapter(chId) },
                    generateFromTopic = { wsId, topic, count, onDone -> vm.generateChaptersFromTopic(wsId, topic, count, onDone) },
                    generateFromText = { wsId, text -> vm.generateChaptersFromText(wsId, text) },
                    menu = BabMenuActions(
                        duplicate = { c -> vm.duplicateChapter(c) },
                        buildExportFile = { chId -> vm.buildChapterExportFile(chId) },
                        toggleFavorite = { c -> vm.toggleFavoriteChapter(c) }
                    )
                ),
                onOpen = { cId -> vm.clearTransientState(); vm.selectChapter(cId); nav.navigate("chapter/$cId") },
                onBack = { nav.popBackStack() }
            )
        }
}

internal fun NavGraphBuilder.chapterRoute(vm: AppViewModel, nav: NavHostController) {
        composable("chapter/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
            val id = it.arguments?.getString("id") ?: return@composable
            LaunchedEffect(id) { vm.selectChapter(id) }
            // [UBAH, 3 Des — audit SOLID ISP batch 3, langkah 7] Layar menerima satu paket, bukan AppViewModel; perakitan
            // paket tiap tab diangkat dari ChapterDetailScreen ke sini (dibuat sekali per ViewModel, bukan per komposisi).
            val chapterUi = remember(vm) {
                ChapterDetailUi(
                    chapter = vm.chapter,
                    materials = vm.materials,
                    materi = MateriActions(
                        importFromUrl = { chapterId, url -> vm.importFromUrl(chapterId, url) },
                        addMaterial = { chapterId, content -> vm.addMaterial(chapterId, content) },
                        openEditor = { matId, chapterId, title, content, createdAt -> vm.openEditor(matId, chapterId, title, content, createdAt) },
                        togglePin = { mat -> vm.togglePinMaterial(mat) },
                        toggleFavorite = { mat -> vm.toggleFavoriteMaterial(mat) },
                        delete = { matId -> vm.deleteMaterial(matId) }
                    ),
                    saveNotes = { c, notes -> vm.saveNotes(c, notes) },
                    ringkasan = RingkasanUi(
                        state = vm.sumState,
                        summarize = { c -> vm.summarize(c) },
                        clearError = { vm.clearSumError() }
                    ),
                    mindMap = MindMapUi(
                        mindMap = vm.mindMap, state = vm.mindMapState, loading = vm.mindMapLoading,
                        generate = { c -> vm.generateMindMap(c) },
                        generateFromSummary = { c -> vm.generateMindMapFromSummary(c) },
                        generateFromOutline = { c, outline -> vm.generateMindMapFromOutline(c, outline) },
                        startManual = { c -> vm.startManualMindMap(c) },
                        enrich = { c -> vm.enrichMindMapWithAI(c) },
                        clear = { vm.clearMindMap() },
                        addNode = { parentId, label, category -> vm.addMindMapNode(parentId, label, category) },
                        updateNode = { nodeId, label, category, relation, ordered, note -> vm.updateMindMapNode(nodeId, label, category, relation, ordered, note) },
                        deleteNode = { nodeId -> vm.deleteMindMapNode(nodeId) },
                        moveNode = { nodeId, delta -> vm.moveMindMapNode(nodeId, delta) },
                        addLink = { from, to, relation -> vm.addMindMapLink(from, to, relation) },
                        deleteLink = { from, to -> vm.deleteMindMapLink(from, to) }
                    ),
                    flashcard = FlashcardUi(
                        cards = vm.flashcards, loading = vm.flashcardsLoading, state = vm.flashcardsState,
                        generate = { c -> vm.generateFlashcards(c) },
                        add = { front, back -> vm.addFlashcard(front, back) },
                        clearError = { vm.clearFlashcardsError() },
                        delete = { cardId -> vm.deleteFlashcard(cardId) }
                    ),
                    diskusi = DiskusiUi(
                        messages = vm.chat, loading = vm.chatLoading, threads = vm.chatThreads,
                        activeThreadId = vm.activeThreadId, thinkingLevel = vm.chatThinkingLevel,
                        onNewThread = { vm.newChatThread() },
                        onSelectThread = { threadId -> vm.selectChatThread(threadId) },
                        onDeleteThread = { threadId -> vm.deleteChatThread(threadId) },
                        onSetThinkingLevel = { level -> vm.setChatThinkingLevel(level) },
                        onCancel = { vm.cancelChat() },
                        onSend = { text, chapterId, fallback -> vm.sendChat(text, chapterId, fallback) }
                    )
                )
            }
            ChapterDetailScreen(chId = id, ui = chapterUi, onBack = { nav.popBackStack() }, onOpenEditor = { nav.navigate("editor") })
        }
}

internal fun NavGraphBuilder.editorRoute(vm: AppViewModel, nav: NavHostController) {
        composable("editor") {
            // [UBAH, 2 Des — audit SOLID ISP batch 3] Layar menerima paket kecil, bukan AppViewModel.
            NotebookEditorScreen(
                editor = EditorUi(
                    target = vm.editorTarget,
                    onSave = { id, chapterId, content, createdAt, title -> vm.updateMaterial(id, chapterId, content, createdAt, title) },
                    onClose = { vm.closeEditor() },
                    onTextAction = { action, text -> vm.runTextAction(action, text) }
                ),
                onBack = { nav.popBackStack() }
            )
        }
}

internal fun NavGraphBuilder.activityRoute(vm: AppViewModel, nav: NavHostController, openTasksInJadwal: () -> Unit) {
        // [BARU, 18 Nov — restrukturisasi nav bawah jadi 3 tab] Rute buat 2 tab BARU, lihat
        // catatan panjang di definisi TABS di atas soal kenapa "tasks"/"progress" di atas
        // tetap hidup apa adanya.
        composable("activity") {
            // [UBAH, 26 Nov] Aktivitas bukan placeholder lagi — linimasa 7 hari terakhir (AktivitasScreen.kt).
            // Buka bab → rute chapter/{id} yang sama dipakai Beranda/Favorit; buka tugas → tab Jadwal chip "Tugas".
            AktivitasScreen(
                workspacesFlow = vm.workspaces,
                chaptersFlow = vm.allChapters,
                materialsFlow = vm.allMaterials,
                draftsFlow = vm.drafts,
                tasksFlow = vm.tasks,
                onOpenDraft = { d -> vm.setDraftEditTarget(d) },
                onOpenChapter = { id -> vm.selectChapter(id); nav.navigate("chapter/$id") },
                onOpenTasks = openTasksInJadwal
            )
        }
}

internal fun NavGraphBuilder.scheduleRoute(vm: AppViewModel) {
        composable("schedule") {
            // [UBAH, 2 Des — audit SOLID ISP batch 3] JadwalScreen menerima dua paket kecil, bukan AppViewModel.
            JadwalScreen(
                agenda = JadwalAgenda(
                    scheduleEntries = vm.scheduleEntries,
                    add = { title, start, end, loc, days -> vm.addScheduleEntry(title, start, end, loc, days) },
                    update = { entry -> vm.updateScheduleEntry(entry) },
                    delete = { id -> vm.deleteScheduleEntry(id) }
                ),
                tugas = JadwalTugas(
                    tasks = vm.tasks,
                    workspaces = vm.workspaces,
                    currentUser = vm.currentUser,
                    taskError = vm.taskError,
                    clearError = { vm.clearTaskError() },
                    add = { title, desc, deadline, priority, syncCalendar, reminderOn, reminderMinutes, wsId, token ->
                        vm.addTask(title, desc, deadline, priority, syncCalendar, reminderOn, reminderMinutes, wsId, token)
                    },
                    delete = { id, token -> vm.deleteTask(id, token) },
                    toggleCalendarSync = { t, token -> vm.toggleCalendarSync(t, token) },
                    toggleReminder = { t -> vm.toggleReminder(t) },
                    toggleDone = { t -> vm.toggleTask(t) },
                    toggleFavorite = { t -> vm.toggleFavoriteTask(t) }
                )
            )
        }
}

internal fun NavGraphBuilder.favoritRoute(vm: AppViewModel, nav: NavHostController, openTasksInJadwal: () -> Unit) {
        // [BARU, 18-19 Nov — Task #49 "Bangun sistem Favorit"] Rute "favorit" — dibuka dari
        // item Akses Cepat "Favorit" di Beranda (lihat composable("home") di atas). Bukan tab
        // bottom-nav (cuma 3: Beranda/Aktivitas/Jadwal) — ini layar "push" biasa kayak
        // workspace/{id} atau chapter/{id}, makanya punya onBack, bukan masuk TABS/TAB_ROUTES.
        composable("favorit") {
            FavoritScreen(
                workspacesFlow = vm.workspaces,
                chaptersFlow = vm.allChapters,
                materialsFlow = vm.allMaterials,
                tasksFlow = vm.tasks,
                draftsFlow = vm.drafts,
                actions = FavoriteActions(
                    toggleWorkspace = { w -> vm.toggleFavoriteWorkspace(w) },
                    toggleChapter = { c -> vm.toggleFavoriteChapter(c) },
                    toggleMaterial = { m -> vm.toggleFavoriteMaterial(m) },
                    toggleTask = { t -> vm.toggleFavoriteTask(t) },
                    toggleDraft = { d -> vm.toggleFavoriteDraft(d) },
                    openDraft = { d -> vm.setDraftEditTarget(d) }
                ),
                onBack = { nav.popBackStack() },
                onOpenWorkspace = { id -> vm.selectWorkspace(id); nav.navigate("workspace/$id") },
                onOpenChapter = { id -> vm.selectChapter(id); nav.navigate("chapter/$id") },
                onOpenTasks = openTasksInJadwal
            )
        }
}

internal fun NavGraphBuilder.settingsRoute(vm: AppViewModel, nav: NavHostController) {
        composable("settings") {
            // [UBAH, 2 Des — audit SOLID ISP batch 3] SettingsScreen menerima paket kecil per grup, bukan AppViewModel.
            SettingsScreen(
                tampilan = SettingsTampilan(
                    themeMode = vm.themeMode, accent = vm.accent, language = vm.language,
                    onToggleDark = { vm.toggleDarkMode() },
                    onSetAccent = { vm.setAccent(it) },
                    onSetLanguage = { vm.setLanguage(it) }
                ),
                ai = vm.ai,
                notifikasi = SettingsNotifikasi(
                    quietHoursEnabled = vm.quietHoursEnabled,
                    dailyReminderEnabled = vm.dailyReminderEnabled,
                    draftSuggestionNotifEnabled = vm.draftSuggestionNotifEnabled,
                    setQuietHoursEnabled = { vm.setQuietHoursEnabled(it) },
                    setDailyReminderEnabled = { vm.setDailyReminderEnabled(it) },
                    setDraftSuggestionNotifEnabled = { vm.setDraftSuggestionNotifEnabled(it) }
                ),
                dataOps = SettingsData(
                    buildExportFile = { vm.buildExportFile() },
                    restoreFromFile = { vm.restoreFromFile(it) }
                ),
                onBack = { nav.popBackStack() }
            )
        }
}

// [BARU, 6 Des — v2.2.111] Halaman Akun, terpisah dari Pengaturan: kartu profil (nama, foto) dan grup Akun & Sinkronisasi.
internal fun NavGraphBuilder.akunRoute(vm: AppViewModel, nav: NavHostController) {
        composable("akun") {
            AkunScreen(
                profil = ProfilUi(
                    profile = vm.profile, avatar = vm.avatar, saving = vm.profileSaving, error = vm.profileError,
                    saveDisplayName = { vm.saveDisplayName(it) },
                    clearError = { vm.clearProfileError() },
                    refresh = { vm.refreshProfile() }
                ),
                akun = AkunUi(
                    currentUser = vm.currentUser, authLoading = vm.authLoading, authError = vm.authError,
                    syncLoading = vm.syncLoading, syncError = vm.syncError, lastSyncedAt = vm.lastSyncedAt,
                    accountMismatchEmail = vm.accountMismatchEmail,
                    signInWithGoogle = { vm.signInWithGoogle(it) },
                    syncNow = { vm.syncNow() },
                    signOut = { vm.signOut() },
                    switchAccount = { vm.switchAccount() },
                    deleteLoading = vm.accountDeleting, deleteError = vm.accountDeleteError,
                    deleteAccount = { vm.deleteAccount() },
                    clearDeleteError = { vm.clearAccountDeleteError() },
                    masuk = akunMasukUi(vm)
                ),
                onBack = { nav.popBackStack() }
            )
        }
}

/** Paket profil ringkas untuk header Beranda, drawer, dan sapaan (satu bentuk di semua tempat). */
internal fun profilRingkas(vm: AppViewModel) = ProfilRingkas(
    currentUser = vm.currentUser, profile = vm.profile, avatar = vm.avatar, greetingName = vm.greetingName
)

/** [BARU, 8 Des — v2.2.118] Paket cara masuk baru; dipakai halaman Akun dan dialog kata sandi baru di tingkat aplikasi. */
internal fun akunMasukUi(vm: AppViewModel) = MasukUi(
    loading = vm.loginLoading, error = vm.loginError, notice = vm.loginNotice,
    signInWithEmail = { e, p -> vm.signInWithEmail(e, p) },
    signUpWithEmail = { e, p -> vm.signUpWithEmail(e, p) },
    sendPasswordReset = { vm.sendPasswordReset(it) },
    signInWithSocial = { vm.signInWithSocial(it) },
    clearMessages = { vm.clearLoginMessages() },
    passwordRecovery = vm.passwordRecovery, passwordSaving = vm.passwordSaving, passwordError = vm.passwordError,
    setNewPassword = { vm.setNewPassword(it) },
    dismissPasswordRecovery = { vm.dismissPasswordRecovery() }
)
