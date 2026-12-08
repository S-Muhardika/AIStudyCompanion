package com.ruangkerja.companion.data.db

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.ruangkerja.companion.util.AppJson

// [UBAH, 4 Des — audit SOLID DIP, langkah 6] Mengimplementasikan [LocalDataSource], satu-satunya yang dikenal
// AppRepository. Isi tiap fungsi tidak berubah; hanya `override` ditambahkan. Nilai bawaan `persist = true` pada
// updateChatMessage pindah ke antarmuka (Kotlin melarang nilai bawaan pada override).
class LocalStorage(context: Context) : LocalDataSource {

    private val dir  = context.filesDir
    private val json = AppJson

    // [PECAH, 21 Nov — Kelompok A audit SOLID] Helper I/O file JSON mentah (writeAtomic/
    // quarantineCorruptFile/load/save/loadMap) SUDAH PINDAH ke kelas terpisah JsonFileStore
    // (file baru data/db/JsonFileStore.kt) — SRP: file ini sekarang fokus ke ATURAN BISNIS
    // per-entity (cascade delete workspace/chapter, migrasi field Draft lama, dst), bukan lagi
    // juga ngurusin detail baca/tulis file JSON mentah. Isi tiap fungsi DISALIN APA ADANYA (nol
    // ubahan logic/urutan try-catch/nama file) — panggilannya di bawah berubah dari `save(...)`
    // dkk (dulu method privat sendiri) jadi `fileStore.save(...)` dkk (dulu delegasi ke member
    // baru ini). Trio CRUD per entity (insert/update/delete tiap Workspace/Chapter/dkk) TIDAK
    // DISENTUH SAMA SEKALI — itu scope Kelompok C (CrudStore<T> generik), BUKAN ronde ini.
    // [SELESAI, 5 Des — audit SOLID OCP] Kelompok C kini dikerjakan: trio CRUD memakai CrudStore (CrudStore.kt).
    // [TIDAK DIUJI DI COMPILER] sama kayak seluruh ronde Kelompok A — lihat CHANGELOG.
    //
    // [PENTING] Dideklarasikan DI SINI (sebelum ioScope/coreJob/heavyJob di bawah), BUKAN di
    // dekat pemakaian pertamanya — properti Kotlin diinisialisasi berurutan sesuai urutan teks
    // di body class. coreJob/heavyJob di bawah ini langsung `ioScope.async { ... }` (mulai
    // dijadwalkan ke thread pool IO SAAT properti itu diinisialisasi, bukan ditunda), dan
    // lambda-nya memanggil fileStore.load(...)/loadMap(...) — kalau fileStore dideklarasikan
    // SETELAH coreJob/heavyJob (sempat begitu di percobaan pertama ronde ini), ada risiko race
    // construction: coroutine coreJob bisa saja mulai jalan di thread IO sebelum constructor
    // LocalStorage beres nyampe ke baris fileStore, jadi fileStore kebaca belum terinisialisasi.
    // Taruh di awal (sebelum ioScope) ngejamin fileStore SELALU siap duluan sebelum ada coroutine
    // apa pun yang mungkin memakainya.
    private val fileStore = JsonFileStore(dir, json)

    // Scope milik LocalStorage sendiri (bukan GlobalScope) — supaya nggak "menggantung"
    // tanpa pemilik yang jelas dan konsisten dengan siklus hidup singleton ini.
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // [BARU, 29 Nov — audit lapis data, risiko data terbesar] SATU kunci tulis untuk SEMUA fungsi yang mengubah data
    // (insert/update/delete/replace/save/wipe di bawah). Sebelumnya tiap fungsi itu membaca `_xxx.value`, menghitung
    // daftar baru, menulis file, lalu mengisi `_xxx.value` TANPA kunci apa pun, sementara dipanggil dari banyak
    // coroutine di Dispatchers.IO yang berjalan paralel (autosave editor, Diskusi streaming yang menyimpan pesan,
    // sinkronisasi, aksi pengguna). Dua panggilan yang tumpang tindih bisa sama-sama membaca daftar lama, lalu yang
    // terakhir menimpa yang pertama: perubahan HILANG diam-diam (lost update), dan keduanya menulis ke "<nama>.tmp"
    // yang sama sehingga isi file bisa tercampur. Pola ini sama dengan SyncMetaStore (yang sudah memakai Mutex).
    // Kunci TIDAK reentrant: fungsi yang memakai [mutate] tidak boleh memanggil fungsi [mutate] lain di dalamnya
    // (sudah dicek: nol pemanggilan bersarang di 28 fungsi). Pembacaan (flow/`...Once`) tidak memakai kunci.
    private val writeLock = Mutex()
    private suspend fun <T> mutate(block: suspend () -> T): T =
        withContext(Dispatchers.IO) { writeLock.withLock { block() } }

    // [BARU, 5 Des — audit fondasi data] Langkah penghapusan bertingkat: tulis berkas dulu, baru ubah memori, dan
    // beri tahu pemanggil bila penulisan gagal supaya rangkaian bisa berhenti (`&&`). Memori hanya berubah untuk
    // langkah yang benar-benar sudah tertulis, jadi memori dan disk tidak pernah berselisih di tengah rangkaian.
    private inline fun <reified T> commit(filename: String, list: List<T>, onSaved: (List<T>) -> Unit): Boolean {
        if (!fileStore.saveChecked(filename, list)) return false
        onSaved(list)
        return true
    }
    private inline fun <reified T> commitValue(filename: String, value: T, onSaved: (T) -> Unit): Boolean {
        if (!fileStore.saveValueChecked(filename, value)) return false
        onSaved(value)
        return true
    }

    private val _workspaces = MutableStateFlow<List<Workspace>>(emptyList())
    private val _chapters   = MutableStateFlow<List<Chapter>>(emptyList())
    private val _materials  = MutableStateFlow<List<Material>>(emptyList())
    private val _tasks      = MutableStateFlow<List<Task>>(emptyList())
    private val _drafts     = MutableStateFlow<List<Draft>>(emptyList())
    // [BARU, 16 Nov — redesain Beranda] "Jadwal Hari Ini" ditampilkan di Beranda begitu app
    // kebuka, jadi ScheduleEntry ikut coreJob (bukan heavyJob) — pola sama persis kayak
    // _tasks/_drafts di atas, BUKAN kayak _chatThreads/_chunks (yang nunggu layar lain dibuka
    // dulu baru kepake). Lihat Entities.kt buat alasan lengkap kenapa entity ini lokal-only.
    private val _scheduleEntries = MutableStateFlow<List<ScheduleEntry>>(emptyList())
    private val _flashcardMap = MutableStateFlow<Map<String, List<FlashcardData>>>(emptyMap())
    // [BARU] Chunk materi + embedding buat RAG (Diskusi grounded) — pola sama persis kayak
    // state lain di file ini (MutableStateFlow + JSON lokal), "lokal jadi primary" (keputusan
    // hybrid: Supabase kalau nanti dikonfigurasi cuma sync/backup opsional, app tetep jalan
    // penuh tanpa itu).
    private val _chunks = MutableStateFlow<List<MaterialChunk>>(emptyList())

    // [BARU, Fase 2 ekosistem draft] Riwayat saran draft->workspace buat Notification Center.
    // Bukan data inti (app tetep jalan normal walau ini kosong/belum kemuat), jadi ikut
    // heavyJob kayak flashcard/chunks, bukan coreJob.
    private val _suggestions = MutableStateFlow<List<DraftSuggestion>>(emptyList())

    // [BARU, 13 Nov — Diskusi: histori multi-thread] Sama alasan dengan _chunks/_suggestions di
    // atas: bukan data "inti" buat Beranda, jadi ikut heavyJob bukan coreJob. Lokal-only,
    // SENGAJA tidak ikut SyncManager (lihat catatan lengkap di Entities.kt ChatThread/ChatMsg).
    private val _chatThreads = MutableStateFlow<List<ChatThread>>(emptyList())
    private val _chatMessages = MutableStateFlow<List<ChatMsg>>(emptyList())

    // [BARU, 5 Des — audit SOLID OCP] Operasi CRUD generik per daftar (lihat CrudStore.kt). Entitas baru = satu baris
    // `store(...)` di sini + `_xxx` di atas + pemuatan awal; tidak ada lagi pola baca-hitung-tulis yang disalin.
    private inline fun <reified T : Any> store(filename: String, state: MutableStateFlow<List<T>>, noinline idOf: (T) -> String) =
        CrudStore(state, idOf) { fileStore.saveChecked(filename, it) }
    private val workspacesStore = store("workspaces.json", _workspaces) { it.id }
    private val chaptersStore = store("chapters.json", _chapters) { it.id }
    private val materialsStore = store("materials.json", _materials) { it.id }
    private val tasksStore = store("tasks.json", _tasks) { it.id }
    private val draftsStore = store("drafts.json", _drafts) { it.id }
    private val scheduleEntriesStore = store("schedule_entries.json", _scheduleEntries) { it.id }
    private val chunksStore = store("chunks.json", _chunks) { it.id }
    private val suggestionsStore = store("suggestions.json", _suggestions) { it.id }
    private val chatThreadsStore = store("chat_threads.json", _chatThreads) { it.id }
    private val chatMessagesStore = store("chat_messages.json", _chatMessages) { it.id }

    // Dipakai UI (lewat AppRepository/AppViewModel) buat nampilin loading state
    // yang jujur, alih-alih "Belum ada Ruang Kerja" yang sekilas nongol duluan
    // padahal datanya masih dibaca dari disk.
    private val _isReady = MutableStateFlow(false)
    override val isReady: Flow<Boolean> = _isReady

    // [BARU, 5 Des — audit fondasi data] Kegagalan menulis berkas dilaporkan ke atas (lihat JsonFileStore.failures).
    override val writeFailures: Flow<WriteFailure> = fileStore.failures

    // [OPTIMASI STARTUP] Sebelumnya SATU initJob nunggu SEMUA 7 file, termasuk chunks.json
    // (chunk + embedding RAG buat "Diskusi") yang bisa membengkak jauh lebih besar dari file
    // lain seiring pemakaian — bikin Beranda nunggu lama padahal dia cuma butuh 5 data "inti"
    // di bawah. Sekarang dipecah jadi 2 job PARALEL: coreJob (workspace/chapter/material/task/
    // draft — nge-gate isReady, dipakai Beranda) dan heavyJob (flashcard/chunks — jalan sendiri
    // di belakang layar, gak nge-block isReady sama sekali). Begitu tab Flashcard/Diskusi
    // beneran dibuka, heavyJob biasanya udah lama kelar duluan (biasanya cuma telat sepersekian
    // detik dari coreJob, jauh sebelum user sempet navigasi ke situ).
    private val coreJob = ioScope.async {
        val wsDef   = async { fileStore.load<Workspace>("workspaces.json") }
        val chDef   = async { fileStore.load<Chapter>("chapters.json") }
        val matDef  = async { fileStore.load<Material>("materials.json") }
        val taskDef = async { fileStore.load<Task>("tasks.json") }
        val draftDef = async { fileStore.load<Draft>("drafts.json") }
        // [BARU, 16 Nov] Jadwal Hari Ini — lihat catatan _scheduleEntries di atas kenapa ini
        // ikut coreJob, bukan heavyJob.
        val scheduleDef = async { fileStore.load<ScheduleEntry>("schedule_entries.json") }
        _workspaces.value = wsDef.await()
        _chapters.value   = chDef.await()
        _materials.value  = matDef.await()
        _tasks.value      = taskDef.await()
        // [HOTFIX, 17 Nov] Dibungkus try/catch — `load()` sendiri sudah robust (balikin
        // emptyList() kalau file belum ada/korup, lihat definisinya di bawah), tapi ini jaga-jaga
        // EKSTRA: kalau SESUATU yang gak kebaca dari sini tetap bikin scheduleDef.await() nge-throw,
        // JANGAN sampai itu gagalin `_isReady.value = true` di baris paling bawah fungsi ini —
        // kalau itu kelewat, Beranda nyangkut nunggu isReady SELAMANYA (persis gejala "nyangkut
        // di splash" yang dilaporkan William), padahal cuma 1 dari 6 data inti yang kena masalah.
        _scheduleEntries.value = try { scheduleDef.await() } catch (e: Exception) { emptyList() }
        // [FIX, 16 Okt — masukan William: migrasi otomatis, bukan dibiarin ilang] Draft.
        // dismissedMatchWorkspaceId (field tunggal lama) DIGABUNGIN ke dismissedMatchWorkspaceIds
        // (Set baru) di SINI, satu-satunya titik drafts.json dibaca dari disk — bukan cuma
        // dibiarin ada buat jaga-jaga. Field lama sekalian dikosongin (null) abis nilainya
        // kepindah, jadi gak nyisain data dobel di memori. Ini jalan tiap app dibuka, jadi
        // draft yang gak pernah disentuh lagi pun tetap ke-migrasi tiap kali ke-load — bukan
        // migrasi SEKALI doang terus berharap keburu kesave. Hasil migrasi baru beneran nempel
        // ke drafts.json pas draft itu sendiri disave lagi (autosave/dihapus/dipindah) — draft
        // yang didiemin aja di disk tetep nyimpen field lama di sana, tapi itu gak masalah:
        // in-memory (yang beneran dipakai DraftMatcher/UI) selalu benar sejak app baru kebuka,
        // field lama di disk cuma sisa gak kepake yang gak pernah lagi dibaca dari sini.
        _drafts.value = draftDef.await().map { d ->
            if (d.dismissedMatchWorkspaceId != null)
                d.copy(
                    dismissedMatchWorkspaceIds = d.dismissedMatchWorkspaceIds + d.dismissedMatchWorkspaceId,
                    dismissedMatchWorkspaceId = null
                )
            else d
        }
        _isReady.value = true
    }

    private val heavyJob = ioScope.async {
        val fcDef   = async { fileStore.loadMap<Map<String, List<FlashcardData>>>("flashcards.json") }
        val chunkDef = async { fileStore.load<MaterialChunk>("chunks.json") }
        val suggDef = async { fileStore.load<DraftSuggestion>("suggestions.json") }
        // [BARU, 13 Nov] Diskusi: histori multi-thread.
        val threadDef = async { fileStore.load<ChatThread>("chat_threads.json") }
        val msgDef    = async { fileStore.load<ChatMsg>("chat_messages.json") }
        _flashcardMap.value = fcDef.await()
        _chunks.value     = chunkDef.await()
        _suggestions.value = suggDef.await()
        _chatThreads.value = threadDef.await()
        _chatMessages.value = msgDef.await()
    }

    /** Gerbang wajib di awal fungsi baca-ubah-tulis yang CUMA nyentuh data "inti" (workspace/
     * chapter/material/task/draft). Kalau load awal udah kelar (kasus normal — biasanya
     * berdurasi milidetik), `await()` langsung lolos tanpa delay berarti. */
    private suspend fun ready() = coreJob.await()

    /** Gerbang buat fungsi yang nyentuh _flashcardMap ATAU _chunks — WAJIB nunggu heavyJob juga,
     * bukan cuma coreJob, atau race condition yang sama kayak sebelum ada `ready()` bisa kejadian
     * lagi (baca-ubah-tulis nyempil sebelum load awal-nya sendiri kelar, hasil tulisnya ketiban
     * balik pas heavyJob akhirnya assign _xxx.value). Dipanggil juga oleh
     * AppRepository.awaitFullyReady() (dipakai SyncManager sebelum push — sync butuh SEMUA data
     * kebaca, bukan cuma yang "inti"). */
    private suspend fun readyHeavy() { coreJob.await(); heavyJob.await() }

    override suspend fun awaitFullyLoaded() = readyHeavy()

    // Ekspor — snapshot SEMUA data lintas workspace, dipakai fitur Ekspor Data di Pengaturan
    override fun allWorkspacesOnce(): List<Workspace> = _workspaces.value
    override fun allChaptersOnce(): List<Chapter> = _chapters.value
    override fun allMaterialsOnce(): List<Material> = _materials.value
    override fun allTasksOnce(): List<Task> = _tasks.value
    // [BARU] Dipakai SyncManager buat push — perlu tau SEMUA chapter yang punya flashcard
    // (termasuk yang disimpan SEBELUM fitur sync ini ada), bukan cuma satu chapterId spesifik
    // kayak flashcardsOnce(chId).
    override fun allFlashcardSetsOnce(): Map<String, List<FlashcardData>> = _flashcardMap.value

    // Workspace
    override fun workspacesFlow(): Flow<List<Workspace>> = _workspaces.map { it.sortedWith(compareByDescending<Workspace> { w -> w.pinned }.thenBy { w -> w.createdAt }) }
    override suspend fun insertWorkspace(w: Workspace) = mutate {
        ready()
        workspacesStore.insertReplacing(w)
    }
    override suspend fun deleteWorkspace(id: String) { mutate {
        readyHeavy() // nyentuh _chunks & _flashcardMap juga, bukan cuma data "inti"
        val chIds = _chapters.value.filter { it.workspaceId == id }.map { it.id }.toSet()
        val mats = _materials.value.filter { it.chapterId !in chIds }
        val chs  = _chapters.value.filter { it.workspaceId != id }
        val wss  = _workspaces.value.filter { it.id != id }
        val chunks = _chunks.value.filter { it.chapterId !in chIds }
        // [FIX] Sama kayak deleteChapter — sebelumnya _flashcardMap TIDAK ikut dibersihin buat
        // SEMUA chapter yang ke-cascade-hapus bareng workspace ini, jadi flashcard-flashcard itu
        // jadi yatim (lihat catatan lengkap di deleteChapter di atas).
        val flashcards = _flashcardMap.value - chIds
        // [FIX] Task yang nempel ke workspace ini SEBELUMNYA dibiarkan nunjuk ke workspaceId yang
        // udah gak ada (dangling) — task-nya sendiri TETAP valid tanpa workspace (beda kasus sama
        // chapter/material/flashcard yang emang percuma tanpa induknya), jadi link-nya di-null-in
        // aja, BUKAN task-nya ikut kehapus. Ini nyamain perilaku lokal sama ON DELETE SET NULL
        // yang udah didefinisikan di tasks.workspace_id, supabase/schema.sql.
        val tasksFixed = _tasks.value.map { if (it.workspaceId == id) it.copy(workspaceId = null) else it }
        // [BARU, 13 Nov] Sama alasan dengan flashcards/chunks di atas — thread+pesan Diskusi
        // SEMUA bab yang ikut ke-cascade-hapus bareng workspace ini harus ikut dibersihin juga,
        // atau jadi yatim nunjuk ke chapterId yang udah gak ada di mana pun.
        val threadIdsGone = _chatThreads.value.filter { it.chapterId in chIds }.map { it.id }.toSet()
        val threads = _chatThreads.value.filter { it.chapterId !in chIds }
        val msgs = _chatMessages.value.filter { it.threadId !in threadIdsGone }
        // [UBAH, 5 Des — audit fondasi data] Urutan tulis: data anak dulu, induk TERAKHIR (chapters.json lalu
        // workspaces.json), dan berhenti di kegagalan pertama. Sebelumnya workspaces.json ditulis di urutan ketiga
        // dan tiap kegagalan diabaikan, sehingga kegagalan di tengah bisa meninggalkan chunk, flashcard, atau
        // percakapan yatim (flashcard yatim pernah membuat sinkron menabrak foreign key). Kini kegagalan di tengah
        // meninggalkan Ruang Kerja beserta sisa isinya; menghapus ulang menyelesaikannya.
        commit("chunks.json", chunks) { _chunks.value = it } &&
            commit("chat_messages.json", msgs) { _chatMessages.value = it } &&
            commit("chat_threads.json", threads) { _chatThreads.value = it } &&
            commitValue("flashcards.json", flashcards) { _flashcardMap.value = it } &&
            commit("materials.json", mats) { _materials.value = it } &&
            commit("tasks.json", tasksFixed) { _tasks.value = it } &&
            commit("chapters.json", chs) { _chapters.value = it } &&
            commit("workspaces.json", wss) { _workspaces.value = it }
    } }

    // Chapter
    // [BARU, 18 Nov — fitur "Favorit"] Versi GLOBAL dari chaptersFlow(wsId) di bawah, pola
    // persis allMaterialsFlow() di atas.
    override fun allChaptersFlow(): Flow<List<Chapter>> = _chapters
    override fun chaptersFlow(wsId: String): Flow<List<Chapter>> =
        _chapters.map { it.filter { c -> c.workspaceId == wsId }.sortedWith(compareBy({ it.orderIndex }, { it.createdAt })) }
    override suspend fun chapter(id: String): Chapter? { ready(); return _chapters.value.find { it.id == id } }
    override suspend fun insertChapter(c: Chapter) = mutate {
        ready()
        chaptersStore.insertReplacing(c)
    }
    override suspend fun updateChapter(c: Chapter) = mutate {
        ready()
        chaptersStore.replace(c)
    }
    override suspend fun deleteChapter(id: String) { mutate {
        readyHeavy() // nyentuh _chunks & _flashcardMap juga, bukan cuma data "inti"
        val mats = _materials.value.filter { it.chapterId != id }
        val chs  = _chapters.value.filter { it.id != id }
        val chunks = _chunks.value.filter { it.chapterId != id }
        // [FIX] Sebelumnya _flashcardMap TIDAK ikut dibersihin di sini — flashcard punya chapter
        // yang dihapus jadi "yatim", nunjuk ke chapter_id yang udah nggak eksis di mana pun.
        // Ketauan pas SyncManager.pushFlashcardSets() nabrak foreign key gara-gara ini.
        val flashcards = _flashcardMap.value - id
        // [BARU, 13 Nov] Thread+pesan Diskusi bab ini ikut dihapus — sama alasan persis kayak
        // _flashcardMap/_chunks di atas (lihat catatan panjang deleteWorkspace soal ini juga).
        val threadIdsGone = _chatThreads.value.filter { it.chapterId == id }.map { it.id }.toSet()
        val threads = _chatThreads.value.filter { it.chapterId != id }
        val msgs = _chatMessages.value.filter { it.threadId !in threadIdsGone }
        // [UBAH, 5 Des — audit fondasi data] Anak dulu, induk (chapters.json) terakhir, berhenti di kegagalan pertama;
        // alasannya sama dengan deleteWorkspace.
        commit("chunks.json", chunks) { _chunks.value = it } &&
            commit("chat_messages.json", msgs) { _chatMessages.value = it } &&
            commit("chat_threads.json", threads) { _chatThreads.value = it } &&
            commitValue("flashcards.json", flashcards) { _flashcardMap.value = it } &&
            commit("materials.json", mats) { _materials.value = it } &&
            commit("chapters.json", chs) { _chapters.value = it }
    } }
    override suspend fun chapterCount(wsId: String): Int { ready(); return _chapters.value.count { it.workspaceId == wsId } }

    // Material
    // [BARU, 18 Nov — "Materi Terbaru" di Beranda] Versi GLOBAL (lintas semua Bab/Workspace) dari
    // materialsFlow(chId) di bawah — cuma expose _materials apa adanya, urutan/filter diserahkan
    // ke pemanggil (AppViewModel). Nol logic loading baru, _materials udah ke-load dari coreJob.
    override fun allMaterialsFlow(): Flow<List<Material>> = _materials
    override fun materialsFlow(chId: String): Flow<List<Material>> = _materials.map { it.filter { m -> m.chapterId == chId }.sortedWith(compareByDescending<Material> { m -> m.pinned }.thenBy { m -> m.createdAt }) }
    override suspend fun materialsOnce(chId: String): List<Material> { ready(); return _materials.value.filter { it.chapterId == chId }.sortedBy { it.createdAt } }
    override suspend fun insertMaterial(m: Material) = mutate {
        ready()
        materialsStore.append(m)
    }
    override suspend fun updateMaterial(m: Material) = mutate {
        ready()
        materialsStore.upsert(m)
    }
    override suspend fun deleteMaterial(id: String) = mutate {
        readyHeavy() // nyentuh _chunks juga
        materialsStore.remove(id)
        chunksStore.replaceAll(_chunks.value.filter { it.materialId != id })
    }

    // Chunk — pola beda dikit dari entity lain: "replace" (bukan insert/update terpisah)
    // karena tiap kali materi di-embed ulang, SEMUA chunk lama punya materi itu diganti utuh
    // (bukan di-merge satu-satu) — lebih sederhana & gak ada chunk basi ketinggalan kalau
    // materinya diedit sampe potongan-potongannya berubah semua.
    override fun chunksForChapter(chId: String): List<MaterialChunk> = _chunks.value.filter { it.chapterId == chId }
    override suspend fun replaceChunksForMaterial(materialId: String, newChunks: List<MaterialChunk>) = mutate {
        readyHeavy()
        chunksStore.replaceAll(_chunks.value.filter { it.materialId != materialId } + newChunks)
    }

    // Diskusi — thread + pesan percakapan. Lokal-only (lihat catatan Entities.kt), readyHeavy()
    // karena dimuat di heavyJob — pola sama persis seperti Chunk di atas (Flow + Once + insert).
    override fun chatThreadsFlow(chId: String): Flow<List<ChatThread>> =
        _chatThreads.map { it.filter { t -> t.chapterId == chId }.sortedByDescending { t -> t.updatedAt } }
    override suspend fun chatThreadsOnce(chId: String): List<ChatThread> {
        readyHeavy(); return _chatThreads.value.filter { it.chapterId == chId }.sortedByDescending { it.updatedAt }
    }
    override suspend fun insertChatThread(t: ChatThread) = mutate {
        readyHeavy()
        chatThreadsStore.insertReplacing(t)
    }
    /** Dipanggil tiap kali ada pesan baru masuk thread ini — supaya daftar riwayat (diurutkan
     *  updatedAt desc di atas) nunjukin percakapan yang baru DIPAKAI, bukan cuma yang baru DIBUAT. */
    override suspend fun touchChatThread(id: String, updatedAt: Long) = mutate {
        readyHeavy()
        chatThreadsStore.update(id) { it.copy(updatedAt = updatedAt) }
    }
    override suspend fun deleteChatThread(id: String) = mutate {
        readyHeavy()
        chatThreadsStore.remove(id)
        chatMessagesStore.replaceAll(_chatMessages.value.filter { it.threadId != id })
    }
    override fun chatMessagesFlow(threadId: String): Flow<List<ChatMsg>> =
        _chatMessages.map { it.filter { m -> m.threadId == threadId }.sortedBy { m -> m.createdAt } }
    override suspend fun chatMessagesOnce(threadId: String): List<ChatMsg> {
        readyHeavy(); return _chatMessages.value.filter { it.threadId == threadId }.sortedBy { it.createdAt }
    }
    override suspend fun insertChatMessage(m: ChatMsg) = mutate {
        readyHeavy()
        chatMessagesStore.append(m)
    }
    // [BARU, 14-15 Nov — streaming native Diskusi] insertChatMessage() di atas PURE APPEND (tidak
    // pernah cek id sebelumnya) — sengaja TIDAK dipakai ulang buat update progres pesan yang
    // sedang STREAMING, karena motret ulang `m` yang sama (id sama, text makin panjang) lewat
    // insertChatMessage() bakal bikin BEBERAPA entri dengan id yang SAMA di chat_messages.json
    // (LazyColumn items(key=it.id) di TabDiskusi bakal crash "key sudah dipakai", dan histori
    // yang dikirim ke AI jadi dobel). Pola method ini PERSIS sama seperti updateMaterial() di
    // atas: replace-by-id kalau sudah ada, insert kalau somehow belum (harusnya tidak pernah
    // kejadian lewat jalur normal, tapi aman dibiarkan sbg fallback daripada diam-diam hilang).
    //
    // [BARU, 30 Nov — audit efisiensi] [persist] = false: perbarui HANYA state di memori (layar tetap terbarui),
    // TANPA menulis ulang seluruh chat_messages.json. Dipakai streaming Diskusi untuk potongan token di antara dua
    // checkpoint; DiskusiController memanggil lagi dengan persist = true (default) tiap ≥ ~700 ms dan pasti di status
    // akhir. Tulisan berikutnya dari fungsi lain mana pun membawa isi memori terbaru, jadi tidak ada yang tertinggal.
    override suspend fun updateChatMessage(m: ChatMsg, persist: Boolean) = mutate {
        readyHeavy()
        chatMessagesStore.upsert(m, persist)
    }

    // Task
    override fun tasksFlow(): Flow<List<Task>> = _tasks
    override suspend fun insertTask(t: Task) = mutate {
        ready()
        tasksStore.append(t)
    }
    override suspend fun updateTask(t: Task) = mutate {
        ready()
        tasksStore.replace(t)
    }
    override suspend fun deleteTask(id: String) = mutate {
        ready()
        tasksStore.remove(id)
    }

    // [BARU, 16 Nov] ScheduleEntry — "Jadwal Hari Ini", pola CRUD sama persis kayak Task di atas.
    override fun scheduleEntriesFlow(): Flow<List<ScheduleEntry>> = _scheduleEntries
    override suspend fun insertScheduleEntry(s: ScheduleEntry) = mutate {
        ready()
        scheduleEntriesStore.append(s)
    }
    override suspend fun updateScheduleEntry(s: ScheduleEntry) = mutate {
        ready()
        scheduleEntriesStore.replace(s)
    }
    override suspend fun deleteScheduleEntry(id: String) = mutate {
        ready()
        scheduleEntriesStore.remove(id)
    }

    // Draft — catatan cepat, gak terikat Workspace
    override fun draftsFlow(): Flow<List<Draft>> = _drafts.map { it.sortedByDescending { d -> d.updatedAt } }
    override suspend fun insertDraft(d: Draft) = mutate {
        ready()
        draftsStore.append(d)
    }
    override suspend fun updateDraft(d: Draft) = mutate {
        ready()
        draftsStore.replace(d)
    }
    override suspend fun deleteDraft(id: String) = mutate {
        ready()
        draftsStore.remove(id)
    }

    // [BARU, Fase 2 ekosistem draft] Notification Center — pola sama persis kayak Draft di
    // atas, cuma readyHeavy() (bukan ready()) karena ini dimuat di heavyJob.
    override fun suggestionsFlow(): Flow<List<DraftSuggestion>> = _suggestions.map { it.sortedByDescending { s -> s.updatedAt } }
    override suspend fun insertSuggestion(s: DraftSuggestion) = mutate {
        readyHeavy()
        suggestionsStore.append(s)
    }
    override suspend fun updateSuggestion(s: DraftSuggestion) = mutate {
        readyHeavy()
        suggestionsStore.replace(s)
    }
    override suspend fun deleteSuggestion(id: String) = mutate {
        readyHeavy()
        suggestionsStore.remove(id)
    }

    // Flashcard
    override fun flashcardsOnce(chId: String): List<FlashcardData> = _flashcardMap.value[chId] ?: emptyList()
    override suspend fun saveFlashcards(chId: String, cards: List<FlashcardData>) = mutate {
        readyHeavy()
        val u = _flashcardMap.value.toMutableMap().apply { put(chId, cards) }
        fileStore.saveValueChecked("flashcards.json", u)
        _flashcardMap.value = u
    }

    // [BARU] Bersihin SEMUA data lokal sekaligus — SATU-SATUNYA pemanggil yang dimaksud adalah
    // AppRepository.wipeAllLocalDataForAccountSwitch(), dipakai pas user ganti akun Google di HP
    // yang sama (lihat catatan panjang soal ini di SyncModels.kt & SyncManager.kt). SENGAJA
    // TIDAK lewat deleteWorkspace/deleteChapter/dkk satu-satu — itu masing-masing nyatet
    // tombstone yang di sini justru gak relevan (kita LAGI meninggalkan sesi akun lama
    // sepenuhnya, bukan mau bilang ke akun lama "ini dihapus").
    override suspend fun wipeAllLocalData() = mutate {
        readyHeavy()
        workspacesStore.clear()
        chaptersStore.clear()
        materialsStore.clear()
        tasksStore.clear()
        // [BARU, 16 Nov] Jadwal ikut dibersihkan juga pas ganti akun — sama alasannya kayak
        // data "inti" lain di atas (tasks/drafts/dkk), biar gak kebawa ke akun baru di HP yang sama.
        scheduleEntriesStore.clear()
        draftsStore.clear()
        _flashcardMap.value = emptyMap(); fileStore.saveValueChecked("flashcards.json", _flashcardMap.value)
        chunksStore.clear()
        // [BARU, 13 Nov] Thread+pesan Diskusi juga HARUS ikut bersih pas ganti akun — kalau
        // kelewat, user yang baru login bisa lihat riwayat chat akun SEBELUMNYA di HP yang sama
        // (persis kelas bug yang jadi alasan fungsi wipeAllLocalData() ini ada sama sekali).
        chatThreadsStore.clear()
        chatMessagesStore.clear()
    }
}
