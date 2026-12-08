package com.ruangkerja.companion.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ruangkerja.companion.AppContainer
import com.ruangkerja.companion.RkrApplication
import com.ruangkerja.companion.auth.AuthUser
import com.ruangkerja.companion.data.AppRepository
import com.ruangkerja.companion.data.db.*
import com.ruangkerja.companion.data.profile.UserProfile
import com.ruangkerja.companion.ui.theme.AccentChoice
import com.ruangkerja.companion.ui.theme.ThemeMode
import com.ruangkerja.companion.util.DateUtils
import com.ruangkerja.companion.util.DraftMatch
import com.ruangkerja.companion.util.MatchConfidence
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AiState(val loading: Boolean = false, val error: String? = null)


// [UBAH, 30 Nov — audit SOLID DIP] `AppJson` pindah ke util/AppJson.kt (satu konfigurasi Json untuk seluruh app).

// [BARU, 18 Okt — ekosistem draft ronde 3] Top-level (BUKAN nested di dalam class AppViewModel)
// supaya bisa diimport & dipakai langsung dari WorkspaceListScreen.kt buat render dialog
// konfirmasi nama Bab baru — lihat AppViewModel.newChapterPrompt/confirmNewChapterName().
data class NewChapterPrompt(
    val draft: Draft, val workspace: Workspace, val confidence: MatchConfidence,
    val orderIndex: Int, val suggestedName: String
)


// [UBAH, 29 Nov] @OptIn(ExperimentalCoroutinesApi) dihapus dari kelas ini: flatMapLatest terakhir (chatThreads/chat)
// pindah ke DiskusiController.kt, yang punya OptIn sendiri (sama seperti ChapterController dan MaterialController).
class AppViewModel(app: Application) : AndroidViewModel(app) {

    // [UBAH, 4 Des — audit SOLID DIP, langkah 8] Objek konkret (penyimpanan, repository, sesi login, AI, pengambil isi web,
    // sinkronisasi) tidak lagi dibuat di sini; diambil dari AppContainer milik RkrApplication. `as?` + cadangan
    // `AppContainer(app)` menjaga ViewModel tetap bisa dibuat bila Application bukan RkrApplication.
    private val container: AppContainer = (app as? RkrApplication)?.container ?: AppContainer(app)
    private val repo  = container.repository
    val ai            = container.ai
    private val prefs = container.prefs
    // [BARU, 27 Nov — pilot audit SOLID] Controller ekosistem draft; WAJIB di atas semua properti yang
    // mengambil StateFlow-nya (draftMatch dst) — lihat catatan urutan inisialisasi di CHANGELOG v2.2.63.
    private val draftSuggestions = DraftSuggestionController(repo, repo, repo, repo, repo, viewModelScope)
    // [BARU, 28 Nov — audit SOLID, domain Tugas] Controller Tugas; WAJIB di atas properti yang mengambil
    // StateFlow-nya (tasks, taskError di bagian "Tasks" bawah) — urutan inisialisasi Kotlin, lihat v2.2.63.
    private val taskController = TaskController(repo, viewModelScope, app)
    // [BARU, 29 Nov — audit SOLID, domain Jadwal] Controller Jadwal; WAJIB di atas `scheduleEntries` (bagian
    // "ScheduleEntry" bawah) — urutan inisialisasi Kotlin, lihat v2.2.63.
    private val scheduleController = ScheduleController(repo, viewModelScope)
    // [BARU, 29 Nov — audit SOLID, domain Preferensi] Controller preferensi (tema/aksen/bahasa/layout/saklar
    // notifikasi); WAJIB SETELAH `prefs` dan SEBELUM properti delegasinya (bagian "Theme & Accent" bawah).
    private val preferencesController = PreferencesController(prefs, app)
    // [BARU, 29 Nov — audit SOLID, domain Ekspor/Backup] Controller ekspor/restore/laporan; tanpa state, jadi
    // urutan deklarasi tidak kritis, tetap ditaruh di sini bersama controller lain.
    private val exportController = ExportController(repo, repo, repo, repo, repo, app)
    // [BARU, 29 Nov — audit SOLID, domain Akun & Sinkronisasi] Controller akun + sinkronisasi cloud; WAJIB di atas
    // properti delegasinya (bagian "Akun & Sinkronisasi" bawah) — urutan inisialisasi Kotlin, lihat v2.2.63.
    private val accountSyncController = AccountSyncController(container.cloudSync, container.authSession, viewModelScope, app)
    // [BARU, 6 Des — v2.2.111, halaman Akun] Profil (nama tampilan, foto); DI BAWAH accountSyncController karena
    // mengikuti `currentUser`-nya, dan DI ATAS properti delegasinya serta diskusiController (urutan inisialisasi Kotlin).
    private val profileController = ProfileController(
        viewModelScope, accountSyncController.currentUser, container.profileStore, container.profileCache, container.avatarSource
    )
    // [BARU, 8 Des — v2.2.118, login baru] Email + kata sandi, Discord, Facebook. Sinkron otomatis sesudah masuk memakai jalur
    // yang sama dengan login Google (AccountSyncController.awaitUserThenSync).
    private val loginController = LoginController(
        scope = viewModelScope, auth = container.authSession, currentUser = accountSyncController.currentUser,
        recoveryEvents = com.ruangkerja.companion.auth.AuthLinkEvents.passwordRecovery,
        // Argumen bernama (bukan trailing lambda): lambda di ujung akan terikat ke parameter terakhir `socialWaitMillis` (Long).
        afterSignIn = { accountSyncController.awaitUserThenSync() }
    )
    // [BARU, 7 Des — v2.2.116, hapus akun] DI BAWAH profileController (memakainya saat berhasil menghapus).
    private val accountDeletionController = AccountDeletionController(viewModelScope, container.cloudSync) {
        profileController.forget()
        accountSyncController.clearSyncState()
    }
    // [BARU, 29 Nov — audit SOLID, domain Pencarian/Ruang Kerja/Editor Materi/Pembuatan Bab AI/Bab] Controller
    // berikut WAJIB di atas properti delegasinya. Ruang Kerja dan Pembuatan Bab AI memakai ChapterController
    // (copyChapterDeep, insertChaptersBulk) — dulu lewat lambda, diganti 29 Nov saat Bab dipecah.
    // [BARU, 29 Nov — domain Bab (daftar)] chapterController DI ATAS workspace/generation: keduanya memakainya.
    private val chapterController = ChapterController(repo, repo, repo, viewModelScope)
    private val searchController = SearchController(repo, repo, repo)
    private val workspaceController = WorkspaceController(repo, repo, viewModelScope, chapterController)
    private val editorController = EditorController()
    private val chapterGenerationController = ChapterGenerationController(ai, viewModelScope, chapterController)
    // [BARU, 29 Nov — audit SOLID, domain Detail Bab/Materi/Ringkasan AI] chapterDetail DI ATAS materialController
    // (memberinya StateFlow bab aktif) dan di atas alias `_chId` (bagian "Chapter detail" bawah).
    private val chapterDetail = ChapterDetailController(repo, repo, viewModelScope, ai)
    // [BARU, 29 Nov — audit SOLID langkah 3] Pengambil isi halaman web (Jina Reader) di balik interface; API key
    // Jina dibaca TIAP permintaan dan hanya dipakai kalau Fitur Lanjutan aktif (sama seperti key AI pribadi).
    // [UBAH, 4 Des] Kini dibuat oleh AppContainer.
    private val webExtractor = container.webExtractor
    private val materialController = MaterialController(repo, repo, viewModelScope, ai, ai, webExtractor, chapterDetail.chapterId)

    // ── Akun & Sinkronisasi (opsional, V2.0.1) ─────────────
    // [PECAH, 29 Nov — audit SOLID, domain Akun & Sinkronisasi] Login Google, keluar, sinkronisasi cloud, dan
    // pindah akun pindah ke AccountSyncController.kt; di sini tinggal delegasi dengan nama publik yang sama
    // (UI tidak berubah). `SyncManager` kini dibuat oleh controller (hanya dipakai di sini).
    val currentUser: StateFlow<AuthUser?> = accountSyncController.currentUser
    val authLoading: StateFlow<Boolean> = accountSyncController.authLoading
    val authError: StateFlow<String?> = accountSyncController.authError
    val syncLoading: StateFlow<Boolean> = accountSyncController.syncLoading
    val syncError: StateFlow<String?> = accountSyncController.syncError
    val lastSyncedAt: StateFlow<Long?> = accountSyncController.lastSyncedAt
    val accountMismatchEmail: StateFlow<String?> = accountSyncController.accountMismatchEmail

    fun signInWithGoogle(context: android.content.Context) = accountSyncController.signInWithGoogle(context)
    fun signOut() { profileController.forget(); accountSyncController.signOut() }

    // [BARU, 8 Des — v2.2.118, login baru]
    val loginLoading: StateFlow<Boolean> = loginController.loading
    val loginError: StateFlow<String?> = loginController.error
    val loginNotice: StateFlow<String?> = loginController.notice
    val passwordRecovery: StateFlow<Boolean> = loginController.passwordRecovery
    val passwordSaving: StateFlow<Boolean> = loginController.passwordSaving
    val passwordError: StateFlow<String?> = loginController.passwordError
    fun signInWithEmail(email: String, password: String) = loginController.signInWithEmail(email, password)
    fun signUpWithEmail(email: String, password: String) = loginController.signUpWithEmail(email, password)
    fun sendPasswordReset(email: String) = loginController.sendPasswordReset(email)
    fun signInWithSocial(provider: com.ruangkerja.companion.auth.SocialProvider) = loginController.signInWithSocial(provider)
    fun clearLoginMessages() = loginController.clearMessages()
    fun setNewPassword(password: String) = loginController.setNewPassword(password)
    fun dismissPasswordRecovery() = loginController.dismissRecovery()
    // [UBAH, 6 Des — v2.2.111] Sinkron juga menyegarkan profil (nama yang diubah di perangkat lain ikut masuk).
    fun syncNow() { accountSyncController.syncNow(); profileController.refresh() }
    fun switchAccount() = accountSyncController.switchAccount()

    // [BARU, 7 Des — v2.2.116] Hapus akun (server + catatan sinkron + keluar); data lokal HP tetap.
    val accountDeleting: StateFlow<Boolean> = accountDeletionController.deleting
    val accountDeleteError: StateFlow<String?> = accountDeletionController.error
    fun deleteAccount() = accountDeletionController.delete()
    fun clearAccountDeleteError() = accountDeletionController.clearError()

    // ── Profil (nama tampilan dan foto) ─────────────────────
    val profile: StateFlow<UserProfile?> = profileController.profile
    val avatar: StateFlow<Bitmap?> = profileController.avatar
    val profileSaving: StateFlow<Boolean> = profileController.saving
    val profileError: StateFlow<String?> = profileController.error
    /** Nama depan untuk sapaan di Beranda; null bila belum masuk. */
    val greetingName: StateFlow<String?> = profileController.greetingName
    fun saveDisplayName(raw: String) = profileController.saveDisplayName(raw)
    fun clearProfileError() = profileController.clearError()
    fun refreshProfile() = profileController.refresh()

    // ── Theme & Accent, Bahasa, Layout ───────────────────────
    // [PECAH, 29 Nov — audit SOLID, domain Preferensi] State + penyimpanan SharedPreferences untuk tema, aksen,
    // bahasa, layout grid/daftar, dan tiga saklar notifikasi pindah ke PreferencesController.kt; di sini tinggal
    // delegasi dengan nama publik yang sama (UI tidak berubah). `preferencesController` dideklarasikan di
    // bagian atas kelas (urutan inisialisasi Kotlin, lihat v2.2.63).
    val themeMode: StateFlow<ThemeMode> = preferencesController.themeMode
    val accent: StateFlow<AccentChoice> = preferencesController.accent
    val language: StateFlow<com.ruangkerja.companion.ui.theme.AppLanguage> = preferencesController.language
    fun setLanguage(lang: com.ruangkerja.companion.ui.theme.AppLanguage) = preferencesController.setLanguage(lang)
    fun toggleDarkMode() = preferencesController.toggleDarkMode()
    fun setThemeMode(mode: ThemeMode) = preferencesController.setThemeMode(mode)
    fun setAccent(choice: AccentChoice) = preferencesController.setAccent(choice)

    val layoutGrid: StateFlow<Boolean> = preferencesController.layoutGrid
    fun toggleLayoutGrid() = preferencesController.toggleLayoutGrid()

    // ── Search universal: workspace, bab, materi sekaligus ──────
    // [PECAH, 29 Nov — audit SOLID, domain Pencarian] Logic pencarian pindah ke SearchController.kt (beserta
    // `SearchResult`, kini top-level di paket viewmodel); di sini tinggal delegasi dengan nama publik yang sama.
    fun search(query: String): List<SearchResult> = searchController.search(query)

    // ── Notifikasi: Jam Tenang & Pengingat Harian (logic di PreferencesController.kt) ──────────
    val quietHoursEnabled: StateFlow<Boolean> = preferencesController.quietHoursEnabled
    fun setQuietHoursEnabled(on: Boolean) = preferencesController.setQuietHoursEnabled(on)
    val dailyReminderEnabled: StateFlow<Boolean> = preferencesController.dailyReminderEnabled
    fun setDailyReminderEnabled(on: Boolean) = preferencesController.setDailyReminderEnabled(on)
    val draftSuggestionNotifEnabled: StateFlow<Boolean> = preferencesController.draftSuggestionNotifEnabled
    fun setDraftSuggestionNotifEnabled(on: Boolean) = preferencesController.setDraftSuggestionNotifEnabled(on)

    /** Ditandai tiap kali user buka sebuah bab — dipakai DailyReminderReceiver buat tau
     *  apakah user "udah belajar hari ini" (biar nggak notif kalau udah aktif). */
    private fun markStudiedToday() {
        prefs.edit().putString("last_active_date", DateUtils.todayDateString()).apply()
    }

    // ── Ekspor Data ─────────────────────────────────────────
    // [PECAH, 29 Nov — audit SOLID, domain Ekspor/Backup] Kelima fungsi ekspor/restore/laporan (ekspor semua data +
    // restore dari zip, ekspor satu Ruang Kerja, laporan belajar PDF satu Ruang Kerja, ekspor satu Bab) dan
    // tiga data class bundel-nya pindah ke ExportController.kt; di sini tinggal delegasi dengan nama publik
    // yang sama (UI tidak berubah). Tadinya tersebar di empat bagian file ini (Ekspor Data, Workspaces,
    // Laporan Belajar, Chapters).
    suspend fun buildExportFile(): java.io.File = exportController.buildExportFile()
    suspend fun restoreFromFile(uri: android.net.Uri): Result<Int> = exportController.restoreFromFile(uri)
    suspend fun buildWorkspaceExportFile(wsId: String): java.io.File? = exportController.buildWorkspaceExportFile(wsId)
    suspend fun buildWorkspaceReportPdf(wsId: String): android.net.Uri? = exportController.buildWorkspaceReportPdf(wsId)
    suspend fun buildChapterExportFile(chId: String): java.io.File? = exportController.buildChapterExportFile(chId)

    // [FIX, 22 Sep — laporan William] Dulu ada isDrawerOpen di sini, dipakai RuangKerjaApp
    // buat nyembunyiin bottom nav bar Beranda selama drawer side-nya kebuka — soalnya dulu
    // drawer cuma ngebungkus konten NavHost, bukan Scaffold paling luar yang punya bottom
    // bar itu sendiri. Nyembunyiin/nampilin bottomBar ternyata JUSTRU sumber bug "digeser ke
    // bawah, animasinya berantakan" yang dilaporin William: toggle bottomBar bikin Scaffold
    // paling luar ngitung ulang padding-nya SAAT ITU JUGA (bertabrakan sama animasi slide
    // drawer). Sekarang ModalNavigationDrawer-nya dipindah ke RuangKerjaApp, ngebungkus
    // Scaffold paling luar (bottomBar ikut ke-scrim, gak pernah di-toggle lagi) — isDrawerOpen
    // gak kepake lagi, dihapus total.
    //
    // showCreateDraft & draftEditTarget pindah ke sini (dari local state WorkspaceListScreen)
    // karena sekarang dipicu dari 2 tempat beda file: FAB + popup saran ekosistem draft (masih
    // di WorkspaceListScreen.kt) DAN side drawer (sekarang di RuangKerjaApp/MainActivity.kt) —
    // keduanya harus nyetel state yang sama biar DraftEditorOverlay-nya (tetap di-render di
    // WorkspaceListScreen) kebuka.
    private val _showCreateDraft = MutableStateFlow(false)
    val showCreateDraft: StateFlow<Boolean> = _showCreateDraft
    fun setShowCreateDraft(show: Boolean) { _showCreateDraft.value = show }

    private val _draftEditTarget = MutableStateFlow<Draft?>(null)
    val draftEditTarget: StateFlow<Draft?> = _draftEditTarget
    fun setDraftEditTarget(draft: Draft?) { _draftEditTarget.value = draft }

    // ── Workspaces ────────────────────────────────────────
    val isReady = repo.isReady().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    // [BARU, 5 Des — audit fondasi data] Kegagalan menulis data ke HP; ditampilkan sebagai pesan oleh MainActivity.
    val storageWriteFailures: Flow<WriteFailure> = repo.writeFailures
    val workspaces: StateFlow<List<Workspace>> = workspaceController.workspaces
    val drafts = repo.drafts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    // [BARU, Fase 2 ekosistem draft] Riwayat buat layar Notification Center.
    val suggestionHistory = repo.suggestions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addWorkspace(name: String, desc: String) = workspaceController.addWorkspace(name, desc)
    fun deleteDraft(id: String) = viewModelScope.launch { repo.deleteDraft(id) }
    // [BARU] Dipakai DraftEditorOverlay buat autosave — satu pintu, gak peduli draft baru atau
    // lama (lihat catatan lengkap di AppRepository.upsertDraft()). Menggantikan addDraft() &
    // updateDraft() lama yang sekarang gak kepake lagi dari UI manapun.
    fun upsertDraft(d: Draft) = viewModelScope.launch { repo.upsertDraft(d) }

    // ── Ekosistem draft (saran pindah draft → workspace, pemilih bab, pindah manual, dialog nama bab) ──
    // [DIPINDAH, 27 Nov — PILOT audit SOLID Kelompok C #10] SELURUH logic-nya sekarang ada di
    // DraftSuggestionController.kt (dipotong-tempel apa adanya, termasuk semua komentar sejarahnya).
    // Di sini tinggal delegasi satu-baris dengan nama publik YANG SAMA PERSIS, jadi layar/UI nol berubah.
    // `draftSuggestions` dideklarasikan di bagian atas kelas (sebelum properti di bawah ini yang
    // memakainya — urutan inisialisasi Kotlin, lihat CHANGELOG v2.2.63).
    val draftMatch: StateFlow<Pair<Draft, DraftMatch>?> = draftSuggestions.draftMatch
    val chapterPicker: StateFlow<Triple<Draft, Workspace, List<Chapter>>?> = draftSuggestions.chapterPicker
    val manualMoveWorkspacePicker: StateFlow<Draft?> = draftSuggestions.manualMoveWorkspacePicker
    val newChapterPrompt: StateFlow<NewChapterPrompt?> = draftSuggestions.newChapterPrompt

    fun startManualMove(draft: Draft) = draftSuggestions.startManualMove(draft)
    fun cancelManualMove() = draftSuggestions.cancelManualMove()
    fun pickWorkspaceForManualMove(workspace: Workspace) = draftSuggestions.pickWorkspaceForManualMove(workspace)
    fun confirmNewChapterName(name: String) = draftSuggestions.confirmNewChapterName(name)
    fun cancelNewChapterPrompt() = draftSuggestions.cancelNewChapterPrompt()
    suspend fun checkDraftMatch(draft: Draft) = draftSuggestions.checkDraftMatch(draft)
    fun saveDraftAndCheckMatch(draft: Draft, shouldSave: Boolean, onDone: () -> Unit) = draftSuggestions.saveDraftAndCheckMatch(draft, shouldSave, onDone)
    fun reopenSuggestion(s: DraftSuggestion) = draftSuggestions.reopenSuggestion(s)
    fun clearDraftMatchPopup() = draftSuggestions.clearDraftMatchPopup()
    fun snoozeDraftMatch() = draftSuggestions.snoozeDraftMatch()
    fun dismissDraftMatch() = draftSuggestions.dismissDraftMatch()
    fun moveDraftToWorkspace() = draftSuggestions.moveDraftToWorkspace()
    fun cancelChapterPicker() = draftSuggestions.cancelChapterPicker()
    fun moveDraftToChapter(chapter: Chapter) = draftSuggestions.moveDraftToChapter(chapter)
    fun moveDraftToNewChapter() = draftSuggestions.moveDraftToNewChapter()

    // [DIPINDAH, 27 Nov] Blok init{} "cek draft dormant + pulihin kartu Lanjutkan" dulu ada DI SINI;
    // sekarang dipindah ke AKHIR kelas (lihat bagian paling bawah file). Alasan: di Kotlin, init{}
    // jalan berurutan dengan inisialisasi properti — properti yang dideklarasikan SETELAH init{}
    // masih NULL kalau coroutine di dalamnya jalan langsung (Dispatchers.Main.immediate + data
    // sudah siap = tanpa suspend). Itu penyebab crash NPE di resolveLastChapterCard (_lastChapterCard
    // dideklarasikan jauh di bawah) — lihat CHANGELOG v2.2.63.

    // [PECAH, 29 Nov — audit SOLID, domain Ruang Kerja] Tambah/ubah/hapus/pin/duplikat Ruang Kerja pindah ke
    // WorkspaceController.kt; di sini tinggal delegasi dengan nama publik yang sama. Penyalinan bab
    // (`copyChapterDeep`, milik ChapterController) dipanggil lewat ChapterController.
    fun deleteWorkspace(id: String) = workspaceController.deleteWorkspace(id)
    fun updateWorkspace(w: Workspace) = workspaceController.updateWorkspace(w)
    fun toggleWorkspacePin(w: Workspace) = workspaceController.toggleWorkspacePin(w)
    fun duplicateWorkspace(ws: Workspace) = workspaceController.duplicateWorkspace(ws)

    // [PECAH, 29 Nov] buildWorkspaceExportFile + WorkspaceExportBundle pindah ke ExportController.kt (delegasinya ada di bagian "Ekspor Data" di atas).

    // [PECAH, 29 Nov] buildWorkspaceReportPdf (Laporan Belajar PDF) pindah ke ExportController.kt (delegasinya ada di bagian "Ekspor Data" di atas).

    // ── Chapters ──────────────────────────────────────────
    // [PECAH, 29 Nov — audit SOLID, domain Bab (daftar)] Pilih Ruang Kerja, daftar `chapters`, tambah/hapus/ubah/
    // pindah/duplikat bab, tambah bab massal, dan penyalinan bab (`copyChapterDeep`, `insertChaptersBulk`)
    // pindah ke ChapterController.kt; di sini tinggal delegasi dengan nama publik yang sama (UI tidak berubah).
    fun selectWorkspace(id: String) = chapterController.selectWorkspace(id)
    val chapters: StateFlow<List<Chapter>> = chapterController.chapters

    fun addChapter(wsId: String, name: String, desc: String = "") = chapterController.addChapter(wsId, name, desc)
    fun deleteChapter(id: String) = chapterController.deleteChapter(id)
    fun addChaptersBulk(wsId: String, items: List<Pair<String, String>>) = chapterController.addChaptersBulk(wsId, items)
    fun updateChapterInfo(c: Chapter) = chapterController.updateChapterInfo(c)
    fun moveChapter(ch: Chapter, targetWsId: String) = chapterController.moveChapter(ch, targetWsId)
    fun duplicateChapter(ch: Chapter) = chapterController.duplicateChapter(ch)

    // [PECAH, 29 Nov] buildChapterExportFile + ChapterExportBundle pindah ke ExportController.kt (delegasinya ada di bagian "Ekspor Data" di atas).

    // ── Chapter detail ────────────────────────────────────
    // [PECAH, 29 Nov — audit SOLID, domain Detail Bab/Materi/Ringkasan AI] Bab yang sedang dibuka pindah ke
    // ChapterDetailController.kt; materi (CRUD, impor URL, RAG reindex, aksi AI di editor) ke MaterialController.kt.
    // Di sini tinggal delegasi dengan nama publik yang sama (UI tidak berubah) dan dua fungsi koordinator lintas
    // domain: selectChapter() dan clearTransientState().
    // `_chId` dipertahankan sebagai alias read-only supaya "AI: Diskusi" (chatThreads) tidak perlu disentuh.
    // Urutan: alias ini WAJIB SETELAH deklarasi `chapterDetail` (atas) — urutan inisialisasi Kotlin, lihat v2.2.63.
    private val _chId: StateFlow<String?> = chapterDetail.chapterId
    val chapter: StateFlow<Chapter?> = chapterDetail.chapter
    // [BARU, 29 Nov — audit SOLID, domain Mind Map] Controller Mind Map; WAJIB SETELAH `_chId` (dipakai lewat
    // lambda) dan SEBELUM properti `mindMap*` di bagian "Mind Map" bawah (mengambil StateFlow-nya) — urutan
    // inisialisasi Kotlin, lihat v2.2.63.
    private val mindMapController = MindMapController(repo, repo, viewModelScope, ai) { _chId.value }
    // [BARU, 29 Nov — audit SOLID, domain Flashcard] Controller Flashcard; aturan urutan sama seperti di atas.
    private val flashcardController = FlashcardController(repo, viewModelScope, ai) { _chId.value }
    // [BARU, 29 Nov — audit SOLID, domain Diskusi] Controller Diskusi; WAJIB SETELAH `_chId` (bab aktif dioper
    // ke konstruktor) dan SEBELUM properti `chatThreads`/`chat` dst di bagian "AI: Diskusi" bawah (mengambil
    // StateFlow-nya) — urutan inisialisasi Kotlin, lihat v2.2.63.
    private val diskusiController = DiskusiController(repo, repo, viewModelScope, ai, ai, _chId) { profileController.greetingName.value }

    fun selectChapter(id: String) {
        // [FIX] Laporan William: kerasa delay/gak stabil pas pindah halaman ke Bab. Akar
        // masalahnya BUKAN animasi NavHost — _chapter cuma ke-update DI DALAM
        // viewModelScope.launch di bawah, sementara ChapterDetailScreen mulai render DULUAN
        // begitu transisi NavHost kelar (baca _chapter.value lewat collectAsStateWithLifecycle
        // apa adanya). Kalau sebelumnya lagi buka Bab lain, _chapter.value MASIH nyimpen Bab
        // SEBELUMNYA sampe coroutine ini kelar — bukan cuma lambat, tapi SEMPET nampilin konten
        // Bab yang SALAH sekilas sebelum lompat ke Bab yang benar. Dikosongin SINKRON di sini
        // (sebelum launch), HANYA kalau emang ganti ke Bab lain (bukan re-select Bab yang
        // sama) — ChapterDetailScreen jatuh ke jalur spinner yang udah ada (ch == null), bukan
        // nampilin data basi.
        chapterDetail.open(id)
        mindMapController.clearState()
        flashcardController.clearFlashcardsError()
        markStudiedToday()
        // [BARU, 16 Nov — kartu "Lanjutkan"/akses-cepat "AI" di Beranda] selectChapter() ini
        // SATU-SATUNYA titik "user membuka sebuah bab" di seluruh app — sama alasannya kayak
        // markStudiedToday() di atas (pola persisted-pref sama persis), jadi dicatat di sini
        // juga. _lastChapterCard.value di-update di bawah, DI DALAM launch yang sama yang udah
        // resolve `ch` — sengaja TIDAK manggil resolveLastChapterCard(id) terpisah di sini biar
        // gak ada dua pemanggilan repo.chapter(id) yang redundan buat kejadian yang sama.
        prefs.edit().putString("last_chapter_id", id).apply()
        viewModelScope.launch {
            val ch = chapterDetail.load(id)
            mindMapController.load(ch?.mindMapJson)
            flashcardController.load(id)
            // [BARU, 13 Nov — permintaan William: histori Diskusi "kayak ai chat pada umumnya"]
            // Buka ulang percakapan TERAKHIR bab ini (kalau ada), bukan selalu kosong — biar
            // user lanjut dari mana berhenti. null (belum ada thread sama sekali di bab ini)
            // dibiarkan null — sendChat() yang nanti bikin thread baru begitu pesan pertama
            // dikirim (lazy-create, lihat catatan di sana).
            diskusiController.openLatestThread(id)
            // [HOTFIX, 17 Nov] Dibungkus try/catch — kegagalan di sini (kartu "Lanjutkan") TIDAK
            // boleh ikut gagalin pengisian _chapter/_mindMap/_cards/_activeThreadId di atas, yang
            // SEMUANYA sudah berhasil dihitung duluan di coroutine yang sama sebelum baris ini.
            try {
                val ws = ch?.workspaceId?.let { wsId -> repo.allWorkspacesOnce().find { it.id == wsId } }
                _lastChapterCard.value = if (ch != null && ws != null) ch to ws else null
            } catch (e: Exception) { /* non-fatal, kartu "Lanjutkan" sekadar gak ke-update */ }
        }
    }

    fun clearTransientState() {
        // [UBAH, 13 Nov] _chat (flat in-memory list) diganti _activeThreadId — lihat bagian
        // "AI: Diskusi" di bawah. Dikosongin SINKRON di sini (sebelum selectChapter() yang
        // menyusul resolve thread TERAKHIR bab baru secara async) — alasan SAMA PERSIS dengan
        // _chapter di atas: biar nggak sempat nampilin sekilas riwayat chat bab SEBELUMNYA.
        diskusiController.resetActiveThread()
        mindMapController.reset()
        flashcardController.reset()
        chapterDetail.clearSummaryState()
    }

    val materials = materialController.materials

    /** Dipakai NotebookEditor buat aksi AI di teks terpilih. Lihat catatan [FIX] di MaterialController.runTextAction. */
    suspend fun runTextAction(action: String, text: String): String? = materialController.runTextAction(action, text)

    // Materi: logic lengkap (termasuk catatan [FIX]/[DIUBAH]/[KOREKSI] lama) ada di MaterialController.kt.
    fun addMaterial(chId: String, content: String, title: String = "") = materialController.addMaterial(chId, content, title)
    suspend fun importFromUrl(chId: String, url: String) = materialController.importFromUrl(chId, url)
    fun updateMaterial(id: String, chId: String, content: String, createdAt: Long, title: String = "") =
        materialController.updateMaterial(id, chId, content, createdAt, title)
    fun deleteMaterial(id: String) = materialController.deleteMaterial(id)
    fun togglePinMaterial(m: Material) = materialController.togglePinMaterial(m)

    // ── Editor Materi ─────────────────────────────────────────
    // [PECAH, 29 Nov — audit SOLID, domain Editor Materi] State target editor (`EditorTarget`, kini top-level)
    // pindah ke EditorController.kt beserta catatan panjang kenapa editor jadi destinasi navigasi.
    // `saveNotes`/`saveSummary` ikut ChapterDetailController (keduanya memanggil refreshChapter() milik bab aktif).
    val editorTarget: StateFlow<EditorTarget?> = editorController.editorTarget
    fun openEditor(materialId: String, chapterId: String, title: String, content: String, createdAt: Long) =
        editorController.openEditor(materialId, chapterId, title, content, createdAt)
    fun closeEditor() = editorController.closeEditor()

    fun saveNotes(ch: Chapter, notes: String) = chapterDetail.saveNotes(ch, notes)
    fun saveSummary(ch: Chapter, summary: String) = chapterDetail.saveSummary(ch, summary)

    // ── AI: Ringkasan ─────────────────────────────────────
    // [PECAH, 29 Nov] State & logic ringkasan AI pindah ke ChapterDetailController.kt.
    val sumState: StateFlow<AiState> = chapterDetail.sumState
    fun summarize(ch: Chapter, extra: String = "") = chapterDetail.summarize(ch, extra)
    fun clearSumError() = chapterDetail.clearSumError()

    // ── AI: Diskusi ───────────────────────────────────────
    // [PECAH, 29 Nov — audit SOLID, domain Diskusi] Percakapan per bab, kirim pesan dengan streaming + checkpoint,
    // pembatalan, level thinking, dan retrieval RAG pindah ke DiskusiController.kt (beserta catatan sejarah
    // 13-15 Nov di sana); di sini tinggal delegasi dengan nama publik yang sama (UI tidak berubah).
    // `diskusiController` dideklarasikan di dekat `_chId` (atas, bagian Chapter detail) — urutan inisialisasi
    // Kotlin, lihat v2.2.63. `selectChapter()`/`clearTransientState()` tetap di sini sebagai koordinator.
    val chatThreads: StateFlow<List<ChatThread>> = diskusiController.chatThreads
    val activeThreadId: StateFlow<String?> = diskusiController.activeThreadId
    val chat: StateFlow<List<ChatMsg>> = diskusiController.chat
    val chatLoading: StateFlow<Boolean> = diskusiController.chatLoading
    val chatThinkingLevel: StateFlow<String?> = diskusiController.chatThinkingLevel

    fun setChatThinkingLevel(level: String?) = diskusiController.setChatThinkingLevel(level)
    fun selectChatThread(threadId: String) = diskusiController.selectChatThread(threadId)
    fun newChatThread() = diskusiController.newChatThread()
    fun deleteChatThread(threadId: String) = diskusiController.deleteChatThread(threadId)
    fun cancelChat() = diskusiController.cancelChat()
    fun sendChat(text: String, chapterId: String, fallbackCtx: String?) = diskusiController.sendChat(text, chapterId, fallbackCtx)

    // ── Mind Map ──────────────────────────────────────────
    // [PECAH, 29 Nov — audit SOLID, domain Mind Map] State + logic dipindah ke MindMapController.kt; di sini
    // tinggal delegasi dengan nama publik yang sama (UI tidak berubah). `mindMapController` dideklarasikan
    // di dekat `_chId` (atas, bagian Chapter detail) — urutan inisialisasi Kotlin, lihat v2.2.63.
    val mindMap: StateFlow<MindMapData?> = mindMapController.mindMap
    val mindMapLoading: StateFlow<Boolean> = mindMapController.mindMapLoading
    val mindMapState: StateFlow<AiState> = mindMapController.mindMapState

    fun generateMindMap(ch: Chapter) = mindMapController.generateMindMap(ch)
    fun enrichMindMapWithAI(ch: Chapter) = mindMapController.enrichMindMapWithAI(ch)
    fun generateMindMapFromSummary(ch: Chapter) = mindMapController.generateMindMapFromSummary(ch)
    fun generateMindMapFromOutline(ch: Chapter, outline: String) = mindMapController.generateMindMapFromOutline(ch, outline)
    fun startManualMindMap(ch: Chapter) = mindMapController.startManualMindMap(ch)
    fun clearMindMap() = mindMapController.clearMindMap()

    // ── Edit manual (berbasis id; root = node berinduk-kosong, tidak bisa dihapus) ──
    fun addMindMapNode(parentId: String, label: String, category: String = "") = mindMapController.addMindMapNode(parentId, label, category)
    fun updateMindMapNode(id: String, label: String, category: String, relation: String, ordered: Boolean, note: String) =
        mindMapController.updateMindMapNode(id, label, category, relation, ordered, note)
    fun deleteMindMapNode(id: String) = mindMapController.deleteMindMapNode(id)
    fun moveMindMapNode(id: String, delta: Int) = mindMapController.moveMindMapNode(id, delta)
    fun addMindMapLink(from: String, to: String, relation: String) = mindMapController.addMindMapLink(from, to, relation)
    fun deleteMindMapLink(from: String, to: String) = mindMapController.deleteMindMapLink(from, to)

    // ── Flashcard ─────────────────────────────────────────
    // [PECAH, 29 Nov — audit SOLID, domain Flashcard] State + logic dipindah ke FlashcardController.kt; di sini
    // tinggal delegasi dengan nama publik yang sama (UI tidak berubah). `flashcardController` dideklarasikan
    // di dekat `_chId` (atas, bagian Chapter detail) — urutan inisialisasi Kotlin, lihat v2.2.63.
    val flashcards: StateFlow<List<Flashcard>> = flashcardController.flashcards
    val flashcardsLoading: StateFlow<Boolean> = flashcardController.flashcardsLoading
    val flashcardsState: StateFlow<AiState> = flashcardController.flashcardsState

    fun addFlashcard(front: String, back: String) = flashcardController.addFlashcard(front, back)
    fun deleteFlashcard(id: String) = flashcardController.deleteFlashcard(id)
    fun generateFlashcards(ch: Chapter) = flashcardController.generateFlashcards(ch)
    fun clearFlashcardsError() = flashcardController.clearFlashcardsError()

    // ── AI: Pembuatan Bab (topik atau scan) ────────────────
    // [PECAH, 29 Nov — audit SOLID, domain Pembuatan Bab AI] Logic pembuatan bab dari topik/pindaian pindah ke
    // ChapterGenerationController.kt; di sini tinggal delegasi dengan nama publik yang sama. Penyisipan bab
    // (`insertChaptersBulk`) dilakukan lewat ChapterController.
    val chapterGenLoading: StateFlow<Boolean> = chapterGenerationController.chapterGenLoading
    val chapterGenState: StateFlow<AiState> = chapterGenerationController.chapterGenState

    fun generateChaptersFromTopic(wsId: String, topic: String, count: Int?, onDone: () -> Unit = {}) =
        chapterGenerationController.generateChaptersFromTopic(wsId, topic, count, onDone)
    fun generateChaptersFromText(wsId: String, text: String, onDone: () -> Unit = {}) =
        chapterGenerationController.generateChaptersFromText(wsId, text, onDone)

    // ── Tasks ─────────────────────────────────────────────
    // [DIPINDAH, 28 Nov — audit SOLID Kelompok C #10, domain ke-2] SELURUH logic Tugas (termasuk
    // catatan hubungan DeviceCalendarService / GoogleCalendarService / NotificationHelper) sekarang
    // ada di TaskController.kt (dipotong-tempel apa adanya, termasuk semua komentar sejarahnya).
    // Di sini tinggal delegasi satu-baris dengan nama publik YANG SAMA PERSIS, jadi layar/UI nol
    // berubah. `taskController` dideklarasikan di bagian atas kelas (urutan inisialisasi Kotlin,
    // lihat CHANGELOG v2.2.63).
    val tasks: StateFlow<List<Task>> = taskController.tasks
    val taskError: StateFlow<String?> = taskController.taskError
    fun clearTaskError() = taskController.clearTaskError()

    fun addTask(
        title: String, desc: String, deadline: String, priority: Int,
        syncCalendar: Boolean = false, reminderEnabled: Boolean = false, reminderMinutes: Int = 1440,
        wsId: String? = null, googleAccessToken: String? = null
    ) = taskController.addTask(title, desc, deadline, priority, syncCalendar, reminderEnabled, reminderMinutes, wsId, googleAccessToken)
    fun toggleTask(t: Task) = taskController.toggleTask(t)
    fun deleteTask(id: String, googleAccessToken: String? = null) = taskController.deleteTask(id, googleAccessToken)
    fun toggleCalendarSync(t: Task, googleAccessToken: String? = null) = taskController.toggleCalendarSync(t, googleAccessToken)
    fun toggleReminder(t: Task) = taskController.toggleReminder(t)

    // ── ScheduleEntry — "Jadwal Hari Ini" di Beranda (BARU, 16 Nov — redesain Beranda, lihat
    // Entities.kt/AppRepository.kt buat alasan lengkap kenapa entity ini lokal-only) ──────────
    // [PECAH, 29 Nov — audit SOLID, domain Jadwal] Logic-nya pindah ke ScheduleController.kt; di sini
    // tinggal delegasi satu-baris dengan nama publik yang sama (UI tidak berubah). `scheduleController`
    // dideklarasikan di bagian atas kelas (urutan inisialisasi Kotlin, lihat v2.2.63).
    val scheduleEntries: StateFlow<List<ScheduleEntry>> = scheduleController.scheduleEntries

    fun addScheduleEntry(title: String, startTime: String, endTime: String, location: String, daysOfWeek: Set<Int>) =
        scheduleController.addScheduleEntry(title, startTime, endTime, location, daysOfWeek)
    fun updateScheduleEntry(s: ScheduleEntry) = scheduleController.updateScheduleEntry(s)
    fun deleteScheduleEntry(id: String) = scheduleController.deleteScheduleEntry(id)

    // ── "Lanjutkan" (kartu Beranda) & akses-cepat "AI" — bab TERAKHIR dibuka (BARU, 16 Nov) ──
    // key "last_chapter_id" ditulis di SATU titik: selectChapter() di atas. StateFlow di sini
    // CUMA buat Beranda nampilin kartunya — bukan sumber kebenaran (itu tetap SharedPreferences
    // + _chapter/_chId yang udah ada), jadi aman kalau null (belum pernah buka bab apa pun, atau
    // bab/workspace-nya udah kehapus sejak terakhir dibuka — gak crash, kartunya cuma gak nongol).
    private val _lastChapterCard = MutableStateFlow<Pair<Chapter, Workspace>?>(null)
    val lastChapterCard: StateFlow<Pair<Chapter, Workspace>?> = _lastChapterCard

    private fun resolveLastChapterCard(chapterId: String?) {
        if (chapterId.isNullOrBlank()) { _lastChapterCard.value = null; return }
        // [HOTFIX, 17 Nov] Ini fungsi yang paling DICURIGAI jadi sumber force-close William —
        // dipanggil dari init{} tiap app baru nyala, dan untuk user yang SEBELUMNYA udah pernah
        // buka bab (kayak William, yang udah punya data asli), "last_chapter_id" di SharedPreferences
        // udah KEISI dari pemakaian lama → fungsi ini LANGSUNG jalan penuh di awal startup, bukan
        // cuma kondisi kosong/baru-install. Dibungkus try/catch biar kalau ADA apa pun yang gagal
        // di sini (repo.chapter, repo.allWorkspacesOnce, atau apa pun), app TETAP bisa kebuka —
        // paling buruk kartu "Lanjutkan" gak nongol, bukan seluruh app force-close.
        viewModelScope.launch {
            try {
                val ch = repo.chapter(chapterId)
                val ws = ch?.workspaceId?.let { wsId -> repo.allWorkspacesOnce().find { it.id == wsId } }
                _lastChapterCard.value = if (ch != null && ws != null) ch to ws else null
            } catch (e: Exception) {
                _lastChapterCard.value = null
            }
        }
    }

    // ── Fitur "Favorit" (BARU, 18 Nov — redesain Beranda tahap 2) ────────────────────────────
    // Lintas-jenis (Workspace/Chapter/Material/Task/Draft) — field `favorited` ditambah di
    // masing-masing entity (Entities.kt). Layar Favorit sendiri yang filter `.favorited` dari
    // flow GLOBAL di bawah (bukan AppViewModel yang expose list ter-filter) — lebih simpel &
    // nggak nambah StateFlow lagi tiap butuh kombinasi filter baru.
    //
    // `allChapters`/`allMaterials` BARU di sini — sebelum ini AppViewModel cuma expose
    // `chapters`/`materials` yang KE-SCOPE ke workspace/bab yang lagi dibuka (_wsId/_chId), bukan
    // semua. Favorit & "Materi Terbaru" di Beranda butuh versi global, makanya ditambah baru,
    // bukan reuse yang lama (biar nggak ganggu perilaku `chapters`/`materials` yang udah ada).
    val allChapters = repo.allChaptersFlow().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allMaterials = repo.allMaterialsFlow().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Workspace SENGAJA pakai insertWorkspace (bukan "updateWorkspace" — fungsi itu TIDAK ADA,
    // insertWorkspace di LocalStorage sudah upsert-by-id, lihat AppRepository.kt).
    fun toggleFavoriteWorkspace(w: Workspace) = viewModelScope.launch { repo.insertWorkspace(w.copy(favorited = !w.favorited)) }
    fun toggleFavoriteChapter(c: Chapter) = viewModelScope.launch { repo.updateChapter(c.copy(favorited = !c.favorited)) }
    fun toggleFavoriteMaterial(m: Material) = viewModelScope.launch { repo.updateMaterial(m.copy(favorited = !m.favorited)) }
    fun toggleFavoriteTask(t: Task) = taskController.toggleFavoriteTask(t)
    fun toggleFavoriteDraft(d: Draft) = viewModelScope.launch { repo.updateDraft(d.copy(favorited = !d.favorited)) }

    // ═════════════════════════════════════════════════════════════════════════════════════════
    // [DIPINDAH KE SINI, 27 Nov — FIX force-close saat startup] SENGAJA init{} DI PALING BAWAH
    // KELAS: semua properti (termasuk _lastChapterCard, _draftMatch, dst) sudah terinisialisasi
    // sebelum blok ini jalan. JANGAN taruh deklarasi properti baru di bawah blok ini, dan jangan
    // pindahkan init{} ini ke atas lagi.
    // ═════════════════════════════════════════════════════════════════════════════════════════
    // [BARU, 17 Okt — masukan William: pop-up/notifikasi jangan instan] Sekali per app dibuka
    // (ViewModel baru, bukan tiap balik ke Beranda — ViewModel-nya nempel sepanjang hidup
    // Activity), nunggu data inti kebaca (repo.isReady()) terus cek draft mana yang udah
    // "didiemin" cukup lama buat akhirnya ditunjukin — lihat checkDormantMatches() di bawah.
    init {
        viewModelScope.launch {
            repo.isReady().first { it }
            // [BARU, 16 Nov — kartu "Lanjutkan"/akses-cepat "AI" di Beranda] Pulihin bab terakhir
            // dibuka dari SharedPreferences pas app baru nyala (lihat resolveLastChapterCard &
            // catatan "last_chapter_id" di dekat selectChapter()).
            // [HOTFIX, 17 Nov] try/catch tambahan di titik panggil ini juga (bukan cuma di DALAM
            // resolveLastChapterCard) — jaga-jaga kalau prefs.getString() sendiri yang bermasalah,
            // bukan isi fungsinya.
            // [DIPINDAH, 27 Nov] Sekarang dijalankan DULUAN, sebelum urusan draft di bawah: dua
            // langkah draft itu nunggu heavyJob (awaitFullyReady) dan kartu "Lanjutkan" cuma butuh
            // data inti, jadi gak perlu ikut nunggu.
            try {
                resolveLastChapterCard(prefs.getString("last_chapter_id", null))
            } catch (e: Exception) { /* non-fatal, kartu "Lanjutkan" sekadar gak ke-isi */ }
            // [BARU, 27 Nov — isu "draft lama tidak terdeteksi"] Pindai draft yang belum pernah
            // diproses DULU (bikin entri PENDING), baru checkDormantMatches() yang memutuskan
            // mana yang sudah cukup lama didiemin buat dimunculin. try/catch: kegagalan di sini
            // (mis. file suggestions.json bermasalah) gak boleh bikin crash di viewModelScope.
            try {
                draftSuggestions.scanLegacyDrafts()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: Exception) { /* non-fatal, draft lama sekadar belum dipindai kali ini */ }
            try {
                draftSuggestions.checkDormantMatches()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: Exception) { /* non-fatal */ }
        }
    }
}
