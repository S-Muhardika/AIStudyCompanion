package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.ChapterStore
import com.ruangkerja.companion.data.DataReadiness
import com.ruangkerja.companion.data.DraftStore
import com.ruangkerja.companion.data.MaterialStore
import com.ruangkerja.companion.data.WorkspaceStore
import com.ruangkerja.companion.data.db.*
import com.ruangkerja.companion.util.DRAFT_DORMANT_MS
import com.ruangkerja.companion.util.DraftMatch
import com.ruangkerja.companion.util.MatchConfidence
import com.ruangkerja.companion.util.findMatchingWorkspace
import com.ruangkerja.companion.util.generateChapterName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ═══════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 27 Nov — PILOT audit SOLID Kelompok C #10 (SRP): "pecah AppViewModel jadi controller
// per-domain, pilot di ekosistem Draft-Suggestion dulu"] Seluruh logic ekosistem draft — saran
// pindah draft ke workspace (draftMatch), pemilih bab (chapterPicker), pindah manual
// (manualMoveWorkspacePicker), dialog nama bab baru (newChapterPrompt), dan semua transisi status
// DraftSuggestion (PENDING/SEEN/SNOOZED/DISMISSED/ACCEPTED) — DIPOTONG-TEMPEL apa adanya dari
// AppViewModel.kt (komentar & logic nol diubah) ke kelas ini. Dua perubahan mekanis saja:
// `viewModelScope.launch` → `scope.launch` (parameter `scope` diisi AppViewModel dengan
// viewModelScope — umur sama), dan `checkDormantMatches()` jadi publik (dipanggil dari init{}
// AppViewModel). Komentar lama yang menyebut "viewModelScope"/"di atas kelas ini" dibiarkan
// apa adanya sebagai catatan sejarah — maksudnya sekarang `scope`/AppViewModel.
//
// AppViewModel TETAP jadi pintu depan: semua nama publik lama (draftMatch, moveDraftToWorkspace, dst)
// dipertahankan sebagai delegasi satu-baris, jadi NOL layar/UI yang perlu diubah.
// Kelas ini `internal` & TANPA blok init — nggak ada coroutine yang jalan di konstruktor, jadi
// kelas bug init-order v2.2.63 nggak bisa terulang di sini.
// ═══════════════════════════════════════════════════════════════════════════════════════════
internal class DraftSuggestionController(
    private val readiness: DataReadiness,
    private val workspaceStore: WorkspaceStore,
    private val chapterStore: ChapterStore,
    private val materialStore: MaterialStore,
    private val draftStore: DraftStore,
    private val scope: CoroutineScope
) {

    // ── [BARU, Fase 1+2] Ekosistem draft — draft yang kata kuncinya cocok sama nama salah satu
    // workspace disaranin buat dipindahin (lihat util/DraftMatcher.kt). draftMatch null = gak
    // ada saran ditampilin; non-null = pop-up 4-aksi (Lihat/Pindahkan/Nanti/Abaikan) lagi
    // ditampilin di WorkspaceListScreen. chapterPicker dipakai kalau workspace tujuan punya
    // >1 bab. Tiap transisi status (SEEN/SNOOZED/DISMISSED/ACCEPTED) direkam ke DraftSuggestion
    // (lihat suggestionHistory di atas) buat layar Notification Center — id-nya STABIL
    // (suggestionId) biar draft yang diedit dikit UPDATE entri lama, bukan bikin baru
    // (spek "duplicate prevention"). ──
    private val _draftMatch = MutableStateFlow<Pair<Draft, DraftMatch>?>(null)
    val draftMatch: StateFlow<Pair<Draft, DraftMatch>?> = _draftMatch

    private val _chapterPicker = MutableStateFlow<Triple<Draft, Workspace, List<Chapter>>?>(null)
    val chapterPicker: StateFlow<Triple<Draft, Workspace, List<Chapter>>?> = _chapterPicker

    // [BARU, 18 Okt — ekosistem draft ronde 3, masukan William: "pemindahan custom... pindahin
    // sesuka hati"] Pintu masuk MANUAL — beda dari _draftMatch/_chapterPicker di atas yang
    // SELALU dipicu dari hasil auto-match (DraftMatcher), ini bisa dipicu dari draft APAPUN
    // kapan aja (tombol "Pindahkan" di drawer — lihat HomeDrawer.kt), mulai dari user milih
    // SENDIRI Ruang Kerja tujuannya. Begitu dipilih, funnel ke _chapterPicker yang SAMA persis
    // kayak alur auto-match (reuse penuh — termasuk "Bab Baru" + prompt nama di bawah), gak ada
    // dialog/logic baru buat tahap pilih-Bab-nya.
    private val _manualMoveWorkspacePicker = MutableStateFlow<Draft?>(null)
    val manualMoveWorkspacePicker: StateFlow<Draft?> = _manualMoveWorkspacePicker

    fun startManualMove(draft: Draft) { _manualMoveWorkspacePicker.value = draft }
    fun cancelManualMove() { _manualMoveWorkspacePicker.value = null }

    fun pickWorkspaceForManualMove(workspace: Workspace) {
        val draft = _manualMoveWorkspacePicker.value ?: return
        _manualMoveWorkspacePicker.value = null
        scope.launch {
            val chapters = chapterStore.allChaptersOnce().filter { it.workspaceId == workspace.id }
            _chapterPicker.value = Triple(draft, workspace, chapters)
        }
    }

    // [BARU, 18 Okt — ekosistem draft ronde 3, masukan William: "ditanya... nama buatan sendiri
    // atau dari sistem"] Dulu moveDraftToWorkspace()/moveDraftToNewChapter() LANGSUNG bikin Bab
    // baru nama hardcode "Catatan Cepat" tanpa nanya. Sekarang dua-duanya mampir ke sini dulu —
    // nyodorin nama HEURISTIK (generateChapterName, non-AI — lihat util/DraftNaming.kt) buat
    // dikonfirmasi/diedit user lewat dialog (confirmNewChapterName), BUKAN langsung dieksekusi.
    // (NewChapterPrompt deklarasinya top-level, bukan di sini — lihat atas class ini — soalnya
    // perlu diakses dari WorkspaceListScreen.kt buat render dialognya, StateFlow publik gak
    // boleh "bocorin" tipe private.)
    private val _newChapterPrompt = MutableStateFlow<NewChapterPrompt?>(null)
    val newChapterPrompt: StateFlow<NewChapterPrompt?> = _newChapterPrompt

    private fun promptNewChapterName(draft: Draft, workspace: Workspace, confidence: MatchConfidence, orderIndex: Int) {
        _newChapterPrompt.value = NewChapterPrompt(draft, workspace, confidence, orderIndex, generateChapterName(draft))
    }

    /** User konfirmasi (atau edit) nama Bab baru di dialog — baru di sini Bab-nya BENERAN
     *  dibikin & draft-nya dipindah. Nama kosong (user ngehapus semuanya) jatuh balik ke saran
     *  heuristik, bukan dibiarin jadi Bab tanpa nama. */
    fun confirmNewChapterName(name: String) {
        val p = _newChapterPrompt.value ?: return
        _newChapterPrompt.value = null
        scope.launch {
            val chapter = Chapter(workspaceId = p.workspace.id, name = name.trim().ifBlank { p.suggestedName }, orderIndex = p.orderIndex)
            chapterStore.insertChapter(chapter)
            finishMoveDraft(p.draft, p.workspace, p.confidence, chapter)
        }
    }

    /** Dialog nama Bab ditutup TANPA konfirmasi (back/Batal) — draft tetap draft, gak ada Bab
     *  yang kebikin, gak ada yang dipindah. */
    fun cancelNewChapterPrompt() { _newChapterPrompt.value = null }

    private fun suggestionId(draftId: String, workspaceId: String) = "${draftId}_$workspaceId"

    /** Update-in-place kalau entrinya udah ada (createdAt & field lain yang gak disebut tetep
     *  kebawa), bikin baru kalau belum. Dipanggil dari semua titik transisi status di bawah. */
    private suspend fun upsertSuggestionStatus(
        draft: Draft, workspace: Workspace, confidence: MatchConfidence, status: String,
        resolvedChapterName: String? = null
    ) {
        val id = suggestionId(draft.id, workspace.id)
        val existing = draftStore.suggestions().first().firstOrNull { it.id == id }
        draftStore.upsertSuggestion(
            (existing ?: DraftSuggestion(
                id = id, draftId = draft.id, draftTitleSnapshot = draft.title,
                draftContentSnapshot = draft.content,
                workspaceId = workspace.id, workspaceNameSnapshot = workspace.name,
                confidence = confidence.name, status = status
            )).copy(
                draftTitleSnapshot = draft.title, draftContentSnapshot = draft.content,
                workspaceNameSnapshot = workspace.name,
                confidence = confidence.name, status = status,
                resolvedChapterNameSnapshot = resolvedChapterName ?: existing?.resolvedChapterNameSnapshot
            )
        )
    }

    /** Dipanggil abis draft ditutup (commitAndClose di DraftEditorOverlay) — BUKAN tiap
     *  autosave, biar gak nyeletuk pop-up di tengah user masih ngetik. Skip total kalau
     *  draft ini lagi di-snooze ("Nanti" — lihat snoozeDraftMatch()). */
    // [UBAH] Dulu `fun` biasa yang nge-launch coroutine sendiri buat nulis suggestion (fire-
    // and-forget) — penulisannya bisa aja belum kelar pas draft editor udah kebuka ketutup
    // dan user langsung buka halaman Notifikasi, jadi kelihatan "delay" padahal cuma balapan
    // sama coroutine yang belum selesai. Sekarang `suspend fun`, DITUNGGU sampai selesai
    // nulis sebelum draft editor beneran ketutup — lihat saveDraftAndCheckMatch() di bawah,
    // dipanggil dari commitAndClose() yang sekarang juga nunggu (lewat rememberCoroutineScope).
    // [UBAH, 17 Okt — masukan William: "kalau udah ketemu langsung diminta pindah, harusnya
    // tunggu sampai draft didiemin dulu"] Dulu HIGH confidence langsung munculin pop-up di
    // sini juga (lihat histori git/CHANGELOG kalau perlu versi lama). Sekarang checkDraftMatch
    // CUMA nyatet match-nya (status PENDING) — gak peduli HIGH/MEDIUM, dua-duanya DIAM dulu.
    // Pop-up/notifikasi beneran baru nongol belakangan lewat checkDormantMatches() (dalam-app)
    // & DraftSuggestionCheckReceiver (notif Android), begitu draft ini "didiemin" >=7 hari
    // (DRAFT_DORMANT_MS) — lihat komentar di util/DraftMatcher.kt.
    suspend fun checkDraftMatch(draft: Draft) {
        if (System.currentTimeMillis() < draft.snoozedMatchUntil) return
        val match = findMatchingWorkspace(draft, workspaceStore.allWorkspacesOnce()) ?: return
        upsertSuggestionStatus(draft, match.workspace, match.confidence, "PENDING")
    }

    /** [BARU, 17 Okt — ekosistem draft timing] Dipanggil SEKALI tiap app dibuka (lihat init{}
     *  di atas kelas ini). Saran yang masih PENDING (match ketemu, tapi belum PERNAH
     *  ditunjukin ke user) baru dimunculin pop-up-nya begitu draft sumbernya "didiemin"
     *  (Draft.updatedAt) >=DRAFT_DORMANT_MS DAN gak lagi di-snooze. Cuma SATU yang ditunjukin
     *  per app-open (pola sama kayak pop-up modal lainnya — satu dalam satu waktu); yang lain
     *  tetap PENDING, actionable dari Notification Center, nunggu giliran app-open berikutnya.
     *  Transisi PENDING→SEEN di sini PERSIS sama maknanya kayak transisi HIGH-instan yang lama
     *  (SEEN = "udah pernah ditunjukin ke user"), cuma sekarang dipicu oleh WAKTU, bukan INSTAN. */
    suspend fun checkDormantMatches() {
        // [FIX, 27 Nov] suggestions.json dimuat di heavyJob LocalStorage yang TIDAK nge-gate
        // isReady (cuma coreJob yang nge-gate) — tanpa nunggu ini, draftStore.suggestions().first() di
        // bawah bisa kebaca LIST KOSONG kalau dipanggil tepat setelah isReady (persis titik
        // panggil init{} AppViewModel), jadi pop-up draft dormant diam-diam gak muncul.
        readiness.awaitFullyReady()
        if (_draftMatch.value != null) return
        val now = System.currentTimeMillis()
        val drafts = draftStore.drafts().first()
        val workspaces = workspaceStore.allWorkspacesOnce()
        val pending = draftStore.suggestions().first().filter { it.status == "PENDING" }
        for (s in pending) {
            val draft = drafts.firstOrNull { it.id == s.draftId } ?: continue
            if (now - draft.updatedAt < DRAFT_DORMANT_MS) continue
            if (now < draft.snoozedMatchUntil) continue
            val ws = workspaces.firstOrNull { it.id == s.workspaceId } ?: continue
            val confidence = if (s.confidence == "HIGH") MatchConfidence.HIGH else MatchConfidence.MEDIUM
            _draftMatch.value = draft to DraftMatch(ws, confidence)
            upsertSuggestionStatus(draft, ws, confidence, "SEEN")
            break
        }
    }

    /** [BARU, 27 Nov — isu "draft lama tidak terdeteksi saran pindahnya"] Pindai draft yang
     *  BELUM PERNAH diproses: suggestion cuma dibuat oleh checkDraftMatch() yang cuma kepanggil
     *  pas editor draft ditutup, jadi draft lama (mis. hasil restore/sinkron, atau yang gak
     *  pernah dibuka lagi) gak pernah dapat saran. Dipanggil SEKALI tiap app dibuka dari init{}
     *  AppViewModel, SEBELUM checkDormantMatches().
     *
     *  Aturan (sengaja konservatif, prinsip "relevansi di atas frekuensi"):
     *  - Cuma draft yang gak punya entri suggestion APAPUN (draftId belum tercatat) — draft yang
     *    pernah diproses (PENDING/SEEN/SNOOZED/DISMISSED/ACCEPTED) gak disentuh, jadi status yang
     *    udah ada TIDAK PERNAH ketimpa balik jadi PENDING.
     *  - Draft yang lagi di-snooze dan draft kosong dilewati; "Abaikan" per-workspace dihormati
     *    oleh findMatchingWorkspace() (dismissedMatchWorkspaceIds).
     *  - Cuma NYATET (status PENDING) — gak munculin pop-up/notifikasi sendiri. Kapan benar-benar
     *    muncul tetap diatur checkDormantMatches()/receiver pakai DRAFT_DORMANT_MS dari
     *    Draft.updatedAt (draft lama otomatis langsung memenuhi syarat, itu memang tujuannya).
     *  - Draft tanpa kecocokan gak dicatat apa-apa, jadi dipindai ulang tiap app dibuka (murah)
     *    — sengaja, biar kecocokan baru muncul kalau William nambah/ganti nama Ruang Kerja. */
    suspend fun scanLegacyDrafts() {
        // WAJIB nunggu heavyJob: suggestions.json dimuat di sana. Kalau tidak nunggu, daftar
        // suggestion kebaca kosong → SEMUA draft keliatan "belum diproses" → entri lama
        // (mis. DISMISSED) ketimpa/duplikat jadi PENDING. Lihat catatan di checkDormantMatches().
        readiness.awaitFullyReady()
        val drafts = draftStore.drafts().first()
        if (drafts.isEmpty()) return
        val workspaces = workspaceStore.allWorkspacesOnce()
        if (workspaces.isEmpty()) return
        val handled = draftStore.suggestions().first().map { it.draftId }.toSet()
        val now = System.currentTimeMillis()
        // Pencocokan (Regex per kata kunci per workspace per draft) dipindah ke Dispatchers.Default
        // supaya gak numpuk di main thread pas startup; penulisannya tetap berurutan di bawah.
        val candidates = withContext(Dispatchers.Default) {
            drafts.mapNotNull { d ->
                if (d.id in handled) return@mapNotNull null
                if (d.title.isBlank() && d.content.isBlank()) return@mapNotNull null
                if (now < d.snoozedMatchUntil) return@mapNotNull null
                findMatchingWorkspace(d, workspaces)?.let { m -> d to m }
            }
        }
        for ((d, m) in candidates) {
            upsertSuggestionStatus(d, m.workspace, m.confidence, "PENDING")
        }
    }

    /** Dipanggil dari commitAndClose() — nyimpen draft (kalau isinya beneran berubah) DAN
     *  ngecek kecocokannya, baru manggil [onDone] (biasanya onDismiss() si Composable) SETELAH
     *  keduanya kelar. Ini mastiin saran yang muncul (kalau ada) udah bener-bener kesimpen di
     *  penyimpanan & langsung kebaca di Notification Center begitu user balik ke Beranda.
     *  [FIX regresi] Sengaja pakai viewModelScope di sini, BUKAN rememberCoroutineScope() milik
     *  DraftEditorOverlay — scope Composable itu ke-cancel begitu Dialog-nya di-dismiss sistem
     *  (misal back button Android), yang bisa kejadian SEBELUM coroutine-nya sempat kelar,
     *  motong checkDraftMatch di tengah jalan (persis balik ke bug "trigger kadang ilang" yang
     *  udah pernah difix). viewModelScope umurnya ikut ViewModel, bukan ikut hidup-matinya
     *  Dialog, jadi nggak keputus walau dialog-nya udah keburu ilang dari layar. */
    fun saveDraftAndCheckMatch(draft: Draft, shouldSave: Boolean, onDone: () -> Unit) {
        scope.launch {
            if (shouldSave) draftStore.upsertDraft(draft.copy(updatedAt = System.currentTimeMillis()))
            checkDraftMatch(draft)
            onDone()
        }
    }

    /** Notification Center — tap riwayat yang statusnya masih bisa ditindaklanjuti
     *  (SEEN/SNOOZED) buat munculin lagi pop-up 4-aksi yang sama. Kalau draft atau workspace
     *  aslinya udah kehapus, diam-diam gak ngapa-ngapain — histori tetap kebaca apa adanya,
     *  cuma gak bisa ditindaklanjuti lagi. */
    fun reopenSuggestion(s: DraftSuggestion) {
        if (s.status != "SEEN" && s.status != "SNOOZED" && s.status != "PENDING") return
        scope.launch {
            val draft = draftStore.drafts().first().firstOrNull { it.id == s.draftId } ?: return@launch
            val ws = workspaceStore.allWorkspacesOnce().firstOrNull { it.id == s.workspaceId } ?: return@launch
            val confidence = if (s.confidence == "HIGH") MatchConfidence.HIGH else MatchConfidence.MEDIUM
            _draftMatch.value = draft to DraftMatch(ws, confidence)
        }
    }

    /** "Lihat" — cuma nutup pop-up-nya, BUKAN nge-dismiss/snooze apapun: kalau draft-nya
     *  ditutup lagi tanpa diedit, commitAndClose skip cek (isinya sama persis kayak
     *  terakhir disimpan) jadi saran yang sama gak nongol ulang — tapi kalau diedit ke arah
     *  yang beda, tetep bisa disaranin lagi. UI yang manggil ini JUGA yang buka draft-nya. */
    fun clearDraftMatchPopup() { _draftMatch.value = null }

    /** "Nanti" (snooze) — BEDA dari Abaikan: ini nunda SEMUA saran buat draft ini (bukan cuma
     *  pasangan sama workspace ini) selama beberapa jam, karena user lagi gak mau mikirin
     *  soal ini dulu — bukan berarti sarannya salah (lihat Draft.snoozedMatchUntil). */
    fun snoozeDraftMatch() {
        val (draft, match) = _draftMatch.value ?: return
        _draftMatch.value = null
        val sixHours = 6 * 60 * 60 * 1000L
        scope.launch {
            draftStore.upsertDraft(draft.copy(snoozedMatchUntil = System.currentTimeMillis() + sixHours))
            upsertSuggestionStatus(draft, match.workspace, match.confidence, "SNOOZED")
        }
    }

    /** "Abaikan" — catet id workspace-nya di draft biar saran ke PASANGAN draft+workspace
     *  ini spesifik gak nongol lagi (draft cocok ke workspace LAIN tetap bisa disaranin).
     *  [FIX, 16 Okt — temuan audit notifikasi #2] Dulu `dismissedMatchWorkspaceId = ...` (field
     *  tunggal) — NIMPA dismissal sebelumnya kalau draft ini pernah di-"Abaikan" ke workspace lain
     *  duluan. Sekarang nambah ke Set (dismissedMatchWorkspaceIds), jadi semua yang pernah
     *  di-"Abaikan" tetap diinget, bukan cuma yang paling baru. */
    fun dismissDraftMatch() {
        val (draft, match) = _draftMatch.value ?: return
        _draftMatch.value = null
        scope.launch {
            draftStore.upsertDraft(draft.copy(dismissedMatchWorkspaceIds = draft.dismissedMatchWorkspaceIds + match.workspace.id))
            upsertSuggestionStatus(draft, match.workspace, match.confidence, "DISMISSED")
        }
    }

    /** "Pindahkan" — kalau workspace tujuan cuma punya 1 bab, langsung pindah ke situ. Kalau
     *  punya >1 bab, munculin chapterPicker dulu biar user milih bab yang relevan, bukan asal
     *  dump ke satu bab generik padahal ada bab lain yang lebih pas. Kalau workspace-nya masih
     *  KOSONG sama sekali (0 bab) — [UBAH, 18 Okt, lihat promptNewChapterName()] dulu LANGSUNG
     *  bikin Bab "Catatan Cepat" hardcode, sekarang mampir nanya nama dulu. */
    fun moveDraftToWorkspace() {
        val (draft, match) = _draftMatch.value ?: return
        _draftMatch.value = null
        scope.launch {
            val siblingChapters = chapterStore.allChaptersOnce().filter { it.workspaceId == match.workspace.id }
            if (siblingChapters.size > 1) {
                _chapterPicker.value = Triple(draft, match.workspace, siblingChapters)
            } else {
                val chapter = siblingChapters.firstOrNull()
                if (chapter != null) {
                    finishMoveDraft(draft, match.workspace, match.confidence, chapter)
                } else {
                    promptNewChapterName(draft, match.workspace, match.confidence, 0)
                }
            }
        }
    }

    /** Chapter picker ditutup TANPA milih bab (back/tap luar) — draft tetep draft, gak jadi dipindah. */
    fun cancelChapterPicker() { _chapterPicker.value = null }

    // [DIGABUNG, audit duplikasi 2 Okt] Dulu ekspresi ini disalin di moveDraftToChapter & moveDraftToNewChapter.
    private suspend fun suggestionConfidence(draftId: String, workspaceId: String): MatchConfidence =
        draftStore.suggestions().first().firstOrNull { it.id == suggestionId(draftId, workspaceId) }
            ?.let { if (it.confidence == "HIGH") MatchConfidence.HIGH else MatchConfidence.MEDIUM } ?: MatchConfidence.MEDIUM

    /** User milih bab spesifik di chapterPicker. */
    fun moveDraftToChapter(chapter: Chapter) {
        val (draft, ws, _) = _chapterPicker.value ?: return
        _chapterPicker.value = null
        scope.launch {
            val confidence = suggestionConfidence(draft.id, ws.id)
            finishMoveDraft(draft, ws, confidence, chapter)
        }
    }

    /** User milih "Bab baru" di chapterPicker — workspace-nya udah punya bab lain (atau user
     *  masuk sini lewat pindah manual, lihat pickWorkspaceForManualMove), tapi mau taruh draft
     *  ini di bab baru daripada nyampur ke bab yang udah ada. [UBAH, 18 Okt] Dulu LANGSUNG bikin
     *  Bab "Catatan Cepat" hardcode di sini, sekarang mampir nanya nama dulu lewat
     *  promptNewChapterName() — Bab-nya baru BENERAN dibikin pas user konfirmasi. */
    fun moveDraftToNewChapter() {
        val (draft, ws, existing) = _chapterPicker.value ?: return
        _chapterPicker.value = null
        scope.launch {
            val confidence = suggestionConfidence(draft.id, ws.id)
            promptNewChapterName(draft, ws, confidence, existing.size)
        }
    }

    /** Draft jadi Material baru di bawah [chapter], draft ASLINYA dihapus (pindah, bukan
     *  disalin/digandakan), suggestion-nya direkam ACCEPTED + nama bab tujuan buat histori. */
    private suspend fun finishMoveDraft(draft: Draft, workspace: Workspace, confidence: MatchConfidence, chapter: Chapter) {
        materialStore.insertMaterial(Material(chapterId = chapter.id, title = draft.title, content = draft.content))
        draftStore.deleteDraft(draft.id)
        upsertSuggestionStatus(draft, workspace, confidence, "ACCEPTED", resolvedChapterName = chapter.name)
    }
}
