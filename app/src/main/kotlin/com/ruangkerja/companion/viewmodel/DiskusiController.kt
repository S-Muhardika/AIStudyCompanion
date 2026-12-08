package com.ruangkerja.companion.viewmodel

import com.ruangkerja.companion.data.ChatStore
import com.ruangkerja.companion.data.ChunkStore
import com.ruangkerja.companion.data.db.ChatMsg
import com.ruangkerja.companion.data.db.ChatThread
import com.ruangkerja.companion.network.AiChatService
import com.ruangkerja.companion.network.AiEmbedder
// [BARU, 14-15 Nov — streaming native Diskusi] dipakai sendChat() versi streaming di bawah.
import com.ruangkerja.companion.network.ChatStreamEvent
import com.ruangkerja.companion.rag.topKSimilar
import com.ruangkerja.companion.util.markdownToPlainPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// [BARU, 30 Nov — audit efisiensi] Jeda minimum antar-penulisan chat_messages.json selama jawaban Diskusi mengalir.
// Lihat catatan di sendChat() dan LocalStorage.updateChatMessage(persist).
private const val STREAM_PERSIST_INTERVAL_MS = 700L

// [BARU, 11 Nov — dokumen sama §4] Pola percakapan sederhana yang TIDAK butuh pencarian materi
// (salam/terima kasih/konfirmasi/perpisahan/tanya identitas asisten) — dicocokkan PERSIS (bukan
// "contains"/substring) sesudah dinormalisasi lewat isSimpleChatTurn() di bawah, SENGAJA supaya
// pesan yang KEBETULAN memuat salah satu kata ini di tengah pertanyaan akademik (mis. "Oke, tapi
// kenapa transaksi ini dicatat debit?") tetap lanjut ke buildRagContext(). Dokumen eksplisit
// melarang aturan "semua pertanyaan pendek dilewati" — daftar di bawah SENGAJA tidak memuat
// pertanyaan pendek yang masih bisa menyinggung materi ("Apa itu akuntansi?", "Apa maksudnya?",
// "Jelaskan perbedaannya.", dst — semua itu HARUS tetap lolos retrieval).
private val SIMPLE_CHAT_PATTERNS = setOf(
    // Salam
    "hai", "halo", "hallo", "hi", "hey", "pagi", "siang", "sore", "malam",
    "selamat pagi", "selamat siang", "selamat sore", "selamat malam",
    "assalamualaikum", "assalamu'alaikum", "waalaikumsalam",
    // Ucapan terima kasih
    "terima kasih", "terimakasih", "makasih", "makasih ya", "makasih banyak",
    "thanks", "thank you", "trims",
    // Konfirmasi sederhana
    "oke", "ok", "oke deh", "oke sip", "baik", "baiklah", "siap", "ya", "iya", "yap", "yoi",
    "paham", "ngerti", "mengerti", "oh paham", "oh ngerti", "noted", "sip", "mantap",
    // Perpisahan
    "dadah", "bye", "sampai jumpa", "sampai nanti", "selesai", "cukup", "segini dulu", "udahan",
    // Identitas asisten (tanya LANGSUNG ke asisten, bukan soal materi)
    "siapa kamu", "siapa kau", "kamu siapa", "kau siapa", "siapa namamu",
    "kamu ini apa", "kamu ini siapa", "kamu ai apa", "kamu apa",
)

/** True kalau [text] SECARA UTUH (bukan sebagian/mengandung) cuma basa-basi yang gak butuh
 * pencarian materi — lihat SIMPLE_CHAT_PATTERNS. Normalisasi: lowercase, trim, buang tanda baca
 * akhir (.!?,) doang — SENGAJA tidak mengubah/membuang isi TENGAH kalimat, jadi sebuah pesan
 * panjang yang kebetulan DIAWALI kata sapaan ("Oke, tapi kenapa X?") tidak akan match (match
 * harus sama persis utuh dengan salah satu pola, bukan prefix/substring). Konservatif sesuai
 * instruksi dokumen — kalau ragu, function ini mengembalikan false (tetap jalankan retrieval). */
internal fun isSimpleChatTurn(text: String): Boolean {
    val normalized = text.trim().lowercase().trimEnd('.', '!', '?', ',', ' ')
    if (normalized.isEmpty()) return false
    return normalized in SIMPLE_CHAT_PATTERNS
}

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP)] Logic Diskusi (AI chat per bab) — daftar percakapan bab aktif
// (`chatThreads`), percakapan yang dibuka (`activeThreadId`), isi percakapan (`chat`), status kirim
// (`chatLoading`), level thinking, kirim pesan dengan streaming + checkpoint (`sendChat`), pembatalan
// (`cancelChat`), dan retrieval RAG (`buildRagContext`) — DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt
// (komentar & logic nol diubah). Perubahan mekanis: `viewModelScope` → parameter `scope`; `_chId` → parameter
// `activeChapterId` (StateFlow bab aktif milik ChapterDetailController, dioper lewat konstruktor).
//
// Dua fungsi BARU murni sebagai pintu bagi koordinator `AppViewModel.selectChapter()`/`clearTransientState()`
// yang dulu menulis `_activeThreadId` langsung: `openLatestThread(chapterId)` (isi satu baris yang sama persis
// dengan dulu) dan `resetActiveThread()`. Keduanya dipanggil di titik dan urutan yang sama seperti sebelumnya.
//
// `isSimpleChatTurn` + `SIMPLE_CHAT_PATTERNS` ikut pindah ke file ini (hanya dipakai sendChat).
// `@OptIn(ExperimentalCoroutinesApi)` dibawa pindah karena `chatThreads`/`chat` memakai flatMapLatest. Kelas ini
// `internal`, TANPA blok init. AppViewModel tetap pintu depan dengan nama publik yang sama.
// ════════════════════════════════════════════════════════════════════════════════════════════
@OptIn(ExperimentalCoroutinesApi::class)
internal class DiskusiController(
    private val chunkStore: ChunkStore,
    private val chatStore: ChatStore,
    private val scope: CoroutineScope,
    private val chatService: AiChatService,
    private val embedder: AiEmbedder,
    activeChapterId: StateFlow<String?>,
    // [BARU, 6 Des — v2.2.111] Nama depan pengguna yang sudah masuk (null bila belum masuk atau nama kosong), dibaca
    // TIAP giliran supaya perubahan nama langsung berlaku. Dikirim ke AI sebagai catatan opsional (AiPrompts.chatSystem).
    private val userName: () -> String? = { null }
) {
    val chatThreads: StateFlow<List<ChatThread>> =
        activeChapterId.flatMapLatest { if (it != null) chatStore.chatThreads(it) else flowOf(emptyList()) }
            .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _activeThreadId = MutableStateFlow<String?>(null)
    val activeThreadId: StateFlow<String?> = _activeThreadId
    val chat: StateFlow<List<ChatMsg>> =
        _activeThreadId.flatMapLatest { if (it != null) chatStore.chatMessages(it) else flowOf(emptyList()) }
            .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _chatLoading = MutableStateFlow(false)
    val chatLoading: StateFlow<Boolean> = _chatLoading

    // [BARU] Level thinking Gemini yang dipilih user ("low"/"medium"/"high", null = Default) —
    // dibungkus StateFlow di sini biar Compose bisa collectAsStateWithLifecycle, tapi disimpan
    // di AiEngine (SharedPreferences) supaya tetap kepilih tiap buka app. HANYA berlaku ke
    // Gemini (lihat GeminiDirectBackend.thinkingConfigFor) — provider lain (Groq/Cerebras/Custom di
    // Pengaturan > Lanjutan) mengabaikannya sepenuhnya, sesuai keputusan eksplisit William.
    private val _chatThinkingLevel = MutableStateFlow(chatService.chatThinkingLevel)
    val chatThinkingLevel: StateFlow<String?> = _chatThinkingLevel
    fun setChatThinkingLevel(level: String?) { chatService.chatThinkingLevel = level; _chatThinkingLevel.value = level }

    /** Buka thread yang sudah ada (dipilih dari daftar riwayat). */
    fun selectChatThread(threadId: String) { _activeThreadId.value = threadId }

    /** "+ Percakapan baru" — TIDAK langsung bikin ChatThread (lihat catatan di atas), cuma
     *  mengosongkan tampilan; thread beneran baru tercipta pas sendChat() pertama kali dipanggil. */
    fun newChatThread() { _activeThreadId.value = null }

    fun deleteChatThread(threadId: String) = scope.launch {
        chatStore.deleteChatThread(threadId)
        if (_activeThreadId.value == threadId) _activeThreadId.value = null
    }

    // [BARU, 14-15 Nov — streaming native Diskusi, lihat project doc
    // audit-rencana-streaming-checkpoint-14nov2026.md] Job dari sendChat() SEKARANG disimpan di
    // sini (dulu TIDAK PERNAH disimpan sama sekali, dikonfirmasi lewat audit 14 Nov — tidak ada
    // cara apa pun membatalkan sendChat() yang sedang jalan sebelum perubahan ini). cancelChat()
    // di bawah SATU-SATUNYA pemanggil .cancel() ini.
    private var chatJob: Job? = null

    /** Batalkan sendChat() yang sedang berjalan (kalau ada). Lihat catatan panjang di dalam
     *  sendChat() soal bagaimana ini benar-benar menghentikan koneksi jaringan OkHttp, bukan
     *  cuma berhenti menunggu hasilnya di sisi Kotlin. Aman dipanggil kapan pun, termasuk kalau
     *  tidak ada yang sedang berjalan (chatJob null / sudah selesai → tidak melakukan apa-apa). */
    fun cancelChat() { chatJob?.cancel() }

    fun sendChat(text: String, chapterId: String, fallbackCtx: String?) {
        chatJob = scope.launch {
            _chatLoading.value = true
            // [BARU, 14-15 Nov] nullable, bukan lateinit — dipakai kedua catch block di bawah
            // utk tahu APAKAH pesan asisten sempat dibuat sebelum kegagalan terjadi (lihat
            // catatan di catch(Exception) soal kenapa ini penting).
            var assistantMsg: ChatMsg? = null
            // [FIX, 29 Nov] Thread yang DIPAKAI giliran ini; dicatat begitu sudah pasti, dipakai catch(Exception) di
            // bawah. Dulu cabang itu membaca _activeThreadId.value, yang bisa sudah pindah thread (user buka thread
            // lain selagi menunggu) sehingga pesan error masuk ke percakapan yang salah.
            var turnThreadId: String? = null
            val acc = StringBuilder()
            try {
                // Lazy-create thread: belum ada thread aktif (baru tap "Percakapan baru" ATAU
                // memang belum pernah chat sama sekali di bab ini) → bikin ChatThread baru SEKARANG,
                // judul otomatis dari pesan pertama (markdownToPlainPreview sama seperti preview
                // kartu Materi di TabMateri, biar konsisten kalau pesannya kebetulan ada markdown-nya).
                val existingId = _activeThreadId.value
                val threadId: String
                val priorMsgs: List<ChatMsg>
                if (existingId == null) {
                    val title = markdownToPlainPreview(text).take(60).ifBlank { "Percakapan baru" }
                    val thread = ChatThread(chapterId = chapterId, title = title)
                    chatStore.insertChatThread(thread)
                    threadId = thread.id
                    _activeThreadId.value = threadId
                    priorMsgs = emptyList()
                } else {
                    threadId = existingId
                    priorMsgs = chatStore.chatMessagesOnce(threadId)
                }
                turnThreadId = threadId
                val userMsg = ChatMsg(threadId = threadId, role = "user", text = text)
                chatStore.insertChatMessage(userMsg)
                // [UBAH, 14-15 Nov — streaming native Diskusi] priorMsgs DIFILTER ke
                // role=="user" || status=="COMPLETED" sebelum dikirim ke AI — dulu TIDAK
                // difilter sama sekali (field status belum ada). Bug laten yang ketemu lewat
                // audit 14 Nov: pesan "Error: ..." dari giliran yang gagal ikut kebaca AI sbg
                // jawabannya SENDIRI di giliran berikutnya (lihat project doc §5.4). Pesan
                // STREAMING/FAILED/CANCELLED sekarang konsisten tidak pernah ikut histori ini.
                val history = (priorMsgs.filter { it.role == "user" || it.status == "COMPLETED" } + userMsg)
                    .map { it.role to it.text }
                // [KOREKSI, 11 Nov — "PLANNING IMPLEMENTASI RKR: PERBAIKAN RAG, CHUNKING, DAN
                // AUTOMATIC EMBEDDING" §4] DULU buildRagContext() (= 1 panggilan Gemini Embedding)
                // dipanggil buat SETIAP pesan, termasuk basa-basi kayak "Hai."/"Oke."/"Terima kasih."
                // yang jelas gak butuh pencarian materi. isSimpleChatTurn() di atas cuma match PERSIS
                // (bukan substring) ke daftar basa-basi tertutup — pertanyaan akademik pendek apa pun
                // ("Apa itu akuntansi?" dst) TETAP lewat buildRagContext() seperti biasa, sesuai
                // larangan dokumen soal "semua pertanyaan pendek dilewati". Fallback konteks bab juga
                // sengaja ikut di-skip utk giliran basa-basi ini (dokumen: "jangan sertakan fallback
                // konteks bab jika memang tidak diperlukan") — ctx jadi null sepenuhnya, chatService.chat()
                // jalan modal riwayat percakapan doang, PERSIS kelakuan sebelum RAG ada sama sekali.
                val isSimple = isSimpleChatTurn(text)
                val rag = if (isSimple) null else buildRagContext(text, chapterId)
                val fallback = if (isSimple) null else fallbackCtx
                val ctx = listOfNotNull(rag, fallback).joinToString("\n\n").ifBlank { null }

                // [BARU, 14-15 Nov] Pesan asisten dibuat SEKARANG, kosong, status STREAMING — beda
                // dari dulu (ChatMsg assistant baru "ada" setelah chatService.chat() balik lengkap SEKALI
                // pancar). id-nya TETAP SAMA sepanjang satu jawaban; chatStore.updateChatMessage (BUKAN
                // insertChatMessage lagi) dipakai tiap kali isinya berubah — lihat catatan panjang
                // di LocalStorage.updateChatMessage kenapa insertChatMessage() lama tidak boleh
                // dipanggil ulang utk ini (bakal bikin id dobel di chat_messages.json & bikin
                // LazyColumn items(key=id) di TabDiskusi crash).
                var current = ChatMsg(threadId = threadId, role = "assistant", text = "", status = "STREAMING")
                assistantMsg = current
                chatStore.insertChatMessage(current)

                // [BARU, 30 Nov — audit efisiensi] Tulis ke disk dibatasi: tiap potongan token cukup memperbarui state di
                // memori (layar tetap mengalir), sedangkan chat_messages.json (seluruh thread) hanya ditulis ulang
                // paling cepat tiap STREAM_PERSIST_INTERVAL_MS dan PASTI di status akhir. Checkpoint tetap melindungi
                // jawaban kalau proses mati (paling banyak ±0,7 detik teks yang belum tertulis).
                var lastPersistMs = 0L
                var unpersisted = false
                chatService.chatStream(history, ctx, userName()).collect { event ->
                    when (event) {
                        is ChatStreamEvent.Delta -> {
                            acc.append(event.text)
                            current = current.copy(text = acc.toString())
                        }
                        is ChatStreamEvent.Reset -> {
                            // keepText null = restart total (backend SAAT INI belum punya
                            // checkpoint sama sekali, dikonfirmasi audit 14 Nov — lihat project
                            // doc §7.1) ATAU memang sengaja restart. keepText terisi =
                            // MENGGANTIKAN akumulasi lama sepenuhnya (bukan ditambahkan) —
                            // discardedCharacters di event ini artinya sebagian teks lama memang
                            // harus dibuang, itulah inti checkpoint.
                            acc.setLength(0)
                            acc.append(event.keepText ?: "")
                            current = current.copy(text = acc.toString())
                        }
                        is ChatStreamEvent.Done -> {
                            current = current.copy(text = acc.toString(), status = "COMPLETED")
                        }
                        is ChatStreamEvent.ServerError -> {
                            current = current.copy(
                                text = acc.toString().ifBlank { "Error: ${event.message}" },
                                status = "FAILED",
                            )
                        }
                        // Belum ditampilkan di UI versi ini (lihat TabDiskusi) — sengaja
                        // dilewati di sini, bukan lupa ditangani.
                        is ChatStreamEvent.Status, is ChatStreamEvent.Heartbeat -> return@collect
                    }
                    assistantMsg = current
                    val nowMs = System.nanoTime() / 1_000_000L
                    val persist = event is ChatStreamEvent.Done || event is ChatStreamEvent.ServerError ||
                        nowMs - lastPersistMs >= STREAM_PERSIST_INTERVAL_MS
                    chatStore.updateChatMessage(current, persist)
                    if (persist) lastPersistMs = nowMs
                    unpersisted = !persist
                    if (event is ChatStreamEvent.Done) chatStore.touchChatThread(threadId, System.currentTimeMillis())
                }
                // Aliran berakhir tanpa event Done/ServerError: pastikan potongan terakhir yang masih di memori tertulis.
                if (unpersisted) chatStore.updateChatMessage(current)
            } catch (e: CancellationException) {
                // [BARU, 14-15 Nov] WAJIB ditangani TERPISAH dari catch(Exception) generik di
                // bawah — kalau tidak, pembatalan user lewat cancelChat() bakal kesimpen sbg
                // pesan "Error: ..." seolah kegagalan asli, padahal user sendiri yang membatalkan.
                // withContext(NonCancellable) WAJIB membungkus tulisan terakhir ini: begitu Job
                // ini berstatus cancelling, titik suspend APA PUN (termasuk chatStore.updateChatMessage
                // yang menulis ke disk) langsung melempar CancellationException lagi kalau TIDAK
                // dibungkus ini — status CANCELLED & checkpoint terakhir berisiko TIDAK PERNAH
                // benar-benar tersimpan. Dilempar ulang (bukan ditelan) di baris paling akhir —
                // begitu cara structured concurrency Kotlin diberi tahu coroutine ini memang
                // selesai DIBATALKAN, bukan selesai normal.
                val base = assistantMsg
                if (base != null) withContext(NonCancellable) {
                    chatStore.updateChatMessage(base.copy(text = acc.toString(), status = "CANCELLED"))
                }
                throw e
            } catch (e: Exception) {
                // [CATATAN] threadId/userMsg di atas sudah pasti ke-set begitu kita sampai sini
                // lewat jalur normal — tapi assistantMsg bisa saja MASIH null kalau gagalnya
                // justru SEBELUM pesan asisten sempat dibuat (mis. gagal simpan thread/pesan
                // user, jarang terjadi tapi mungkin). Cabang null di bawah mempertahankan PERSIS
                // kelakuan lama utk kasus itu: sisipkan pesan error baru (tidak ada apa pun yang
                // bisa diupdate). Cabang non-null menyimpan checkpoint terakhir (acc) kalau ada,
                // bukan cuma teks error polos — supaya sebagian jawaban yang sempat diterima
                // tidak hilang begitu saja dari layar.
                val base = assistantMsg
                val errText = "Error: ${e.message}"
                if (base != null) {
                    chatStore.updateChatMessage(base.copy(text = acc.toString().ifBlank { errText }, status = "FAILED"))
                } else {
                    // [KETEMU SAAT VERIFIKASI MANUAL, 14-15 Nov] status="FAILED" di sini WAJIB
                    // eksplisit, BUKAN dibiarkan default ("COMPLETED") — kalau dibiarkan default,
                    // pesan error ini bakal ikut lolos filter role=="user"||status=="COMPLETED"
                    // di giliran chat berikutnya dan kebaca AI sbg jawabannya sendiri, PERSIS bug
                    // lama yang coba diperbaiki field status ini (lihat project doc §5.4).
                    turnThreadId?.let { tid ->
                        chatStore.insertChatMessage(ChatMsg(threadId = tid, role = "assistant", text = errText, status = "FAILED"))
                    }
                }
            } finally {
                _chatLoading.value = false
            }
        }
    }

    // [BARU] Retrieval buat RAG — embed PERTANYAAN user (taskType beda dari embed DOKUMEN pas
    // reindexMaterial, confirmed emang harus beda dari dokumentasi resmi Gemini), cari 5 chunk
    // paling mirip di bab ini, gabung jadi teks konteks. GAGAL DIAM-DIAM (return null) kalau
    // apa pun meleset (offline, belum ada chunk buat bab ini, dst) — sendChat() di atas tetep
    // jalan pakai fallbackCtx (ringkasan bab) doang, PERSIS kelakuan SEBELUM RAG ada. RAG murni
    // nambah, gak pernah bikin Diskusi berhenti kerja kalau lagi gak tersedia.
    private suspend fun buildRagContext(question: String, chapterId: String): String? {
        val chunks = chunkStore.chunksForChapter(chapterId)
        if (chunks.isEmpty()) return null
        val queryEmbedding = try { embedder.embed(listOf(question), "RETRIEVAL_QUERY").firstOrNull() } catch (_: Exception) { null }
        if (queryEmbedding.isNullOrEmpty()) return null
        val top = topKSimilar(queryEmbedding, chunks, k = 5)
        if (top.isEmpty()) return null
        return "Kutipan relevan dari materi:\n" + top.joinToString("\n---\n") { it.text }
    }

    // [BARU, 29 Nov — pintu buat koordinator AppViewModel] Dulu `_activeThreadId.value = ...` ditulis langsung
    // dari selectChapter()/clearTransientState() di AppViewModel; isinya dipindah apa adanya ke dua fungsi ini.
    /** Buka percakapan TERAKHIR bab [chapterId] (null kalau belum ada thread). Dipanggil selectChapter(). */
    suspend fun openLatestThread(chapterId: String) {
        _activeThreadId.value = chatStore.chatThreadsOnce(chapterId).firstOrNull()?.id
    }

    /** Kosongkan percakapan aktif SINKRON. Dipanggil clearTransientState(). */
    fun resetActiveThread() { _activeThreadId.value = null }
}
