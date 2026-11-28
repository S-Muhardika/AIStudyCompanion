package com.ruangkerja.companion.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

// [PECAH, 27 Nov — langkah 2 audit penamaan] File ini HASIL pemecahan network/GeminiService.kt:
// hanya jalur LANGSUNG ke API Gemini memakai key milik user (BYOK) — DTO format asli Google,
// rotasi key/model, thinkingConfig, mapping error Gemini. Jalur ai-proxy pindah ke
// AiProxyClient.kt. Perilaku tidak diubah, KECUALI satu hal yang disengaja: kalau tidak ada key,
// call()/embed() sekarang melempar AiException(CONFIG) alih-alih diam-diam lari ke ai-proxy
// (keputusan proxy-vs-langsung sekarang di AiEngine.defaultBackend(); jalur ini tidak pernah
// bisa terpanggil tanpa key lewat AiEngine).

@Serializable data class GeminiReq(val contents: List<GContent>, val systemInstruction: GSysInstr? = null, val generationConfig: GConfig? = null)
@Serializable data class GContent(val role: String, val parts: List<GPart>)
@Serializable data class GPart(val text: String)
@Serializable data class GSysInstr(val parts: List<GPart>)
// [UBAH, 13 Nov — permintaan William: pilih level thinking Gemini di Diskusi] thinkingConfig
// BARU, opsional. Dibangun lewat thinkingConfigFor() di bawah — TIDAK langsung diisi di sini,
// karena validitasnya tergantung MODEL yang lagi dicoba (lihat catatan lengkap di
// thinkingConfigFor soal kenapa generasi model penting di sini).
@Serializable data class GConfig(val temperature: Float = 0.7f, val maxOutputTokens: Int = 1500, val thinkingConfig: GThinkingConfig? = null)
// [BARU, 13 Nov] Field dicek LANGSUNG ke dokumentasi resmi generateContent (ai.google.dev/api/
// generate-content, GenerationConfig.ThinkingConfig) — BUKAN tebakan: "thinkingLevel" (enum
// LOW/MEDIUM/HIGH, juga ada MINIMAL) eksplisit "Recommended for Gemini 3 or later models. Use
// with earlier models results in an error." Makanya thinkingConfigFor() di bawah SENGAJA cuma
// mengisi field ini kalau model yang dicoba "gemini-3*" — model 2.5 (masih ada di MODELS/
// GEMINI_MODELS sebagai salah satu kandidat fallback) TIDAK PERNAH dikasih field ini.
@Serializable data class GThinkingConfig(val thinkingLevel: String)
// [FIX] DTO RESPONS dibedakan dari DTO request (GContent/GPart). Dulu respons ikut memakai GContent
// (role & parts wajib) dan GPart (text wajib) — padahal Gemini bisa membalas kandidat TANPA `parts`
// (finishReason MAX_TOKENS saat token habis dipakai "thinking" di model 2.5, atau SAFETY), dan
// itu meledak jadi SerializationException mentah di layar. Sekarang semua field respons opsional.
@Serializable data class GeminiResp(val candidates: List<GCandidate>? = null, val error: GError? = null, val promptFeedback: GPromptFeedback? = null)
@Serializable data class GCandidate(val content: GRespContent? = null, val finishReason: String? = null)
@Serializable data class GRespContent(val parts: List<GRespPart>? = null)
@Serializable data class GRespPart(val text: String? = null, val thought: Boolean? = null)
@Serializable data class GPromptFeedback(val blockReason: String? = null)
@Serializable data class GError(val message: String = "", val code: Int = 0, val status: String = "")

// ── [BARU] DTO khusus buat batchEmbedContents — BEDA bentuk dari generateContent di atas,
// dicek langsung dari dokumentasi resmi (ai.google.dev/api/embeddings), bukan tebakan.
// "content" versi embedding gak punya field "role" (beda dari GContent buat chat), makanya
// dibikin tipe terpisah (GEmbedContent) daripada maksa reuse GContent. ──
@Serializable data class GEmbedRequest(val requests: List<GEmbedContentRequest>)
@Serializable data class GEmbedContentRequest(val model: String, val content: GEmbedContent, val embedContentConfig: GEmbedConfig? = null)
@Serializable data class GEmbedContent(val parts: List<GPart>)
@Serializable data class GEmbedConfig(val taskType: String? = null, val outputDimensionality: Int? = null)
@Serializable data class GEmbedResponse(val embeddings: List<GContentEmbedding>? = null, val error: GError? = null)
@Serializable data class GContentEmbedding(val values: List<Float> = emptyList())

/**
 * Backend yang memanggil API Gemini LANGSUNG dengan API key milik user (BYOK) — dipakai kalau
 * Fitur Lanjutan aktif dengan provider Gemini ([overrideKey]), atau kalau masih ada pref lama
 * `gemini_api_key` (lihat [GeminiKeyModelRotation.allKeys]).
 *
 * Rotasi key dan model ada di [GeminiKeyModelRotation] (dipecah 22 Nov). Kelas ini sekarang
 * hanya transport Gemini + aturan kecilnya (gating thinkingLevel, mapping error); error mapping
 * ai-proxy (`edgeFailure`) di AiProxyClient — dua mapper itu ternyata TIDAK dipakai silang
 * (dicek 27 Nov), makanya pemecahan yang ditunda 22 Nov bisa dikerjakan bersih.
 */
class GeminiDirectBackend(context: Context, overrideKey: String? = null) : PromptedAiBackend() {

    private val rotation = GeminiKeyModelRotation(context, overrideKey)
    private val allKeys: List<String> get() = rotation.allKeys
    private fun currentKey(): String = rotation.currentKey()
    private fun rotateKey() { rotation.rotateKey() }
    private val MODELS = rotation.MODELS
    private val modelIdx: Int get() = rotation.modelIdx
    private fun currentModel() = rotation.currentModel()
    private fun rotateModel() { rotation.rotateModel() }
    private fun resetModel() { rotation.resetModel() }

    /** Ada key BYOK aktif? Dibaca AiEngine per panggilan (sama seperti `currentKey().isBlank()` dulu). */
    val hasKey: Boolean get() = allKeys.isNotEmpty()

    private val json = Json { ignoreUnknownKeys = true }
    // Klien OkHttp dipakai bersama (AiHttpClient) — timeout sama persis seperti dulu.
    private val client get() = AiHttpClient.shared
    private val BASE = "https://generativelanguage.googleapis.com/v1beta/models"

    /**
     * Versi "streaming" untuk key BYOK: tidak ada streaming asli ke Gemini langsung, jadi satu
     * balasan utuh dibungkus jadi Delta + Done. Dulu ini cabang defensif di dalam
     * GeminiService.chatStream(); dipindah ke sini supaya AiProxyClient tidak perlu tahu soal key.
     */
    fun chatStream(
        messages: List<Pair<String, String>>, sys: String, maxTokens: Int, thinkingLevel: String?
    ): Flow<ChatStreamEvent> = flow {
        val text = call(messages, sys, maxTokens = maxTokens, feature = "chat", thinkingLevel = thinkingLevel)
        emit(ChatStreamEvent.Delta(text = text, provider = "gemini", model = "non-streaming"))
        emit(ChatStreamEvent.Done(provider = "gemini", model = "non-streaming", finishReason = "buffered", outputCharacters = text.length))
    }

    private suspend fun call(
        messages: List<Pair<String, String>>,
        sys: String = AiPrompts.SYSTEM,
        retry: Int = 0,
        maxTokens: Int = 1500,
        feature: String = "",
        thinkingLevel: String? = null
    ): String = withContext(Dispatchers.IO) {
        val key = currentKey()
        if (key.isBlank()) throw AiException(AiFailure.CONFIG, "API key Gemini belum diisi. Isi di Pengaturan > Lanjutan.")
        val model = currentModel()
        val req = GeminiReq(
            contents = messages.map { (r, t) ->
                GContent(if (r == "assistant") "model" else "user", listOf(GPart(t)))
            },
            systemInstruction = GSysInstr(listOf(GPart(sys))),
            generationConfig  = GConfig(maxOutputTokens = maxTokens, thinkingConfig = thinkingConfigFor(model, thinkingLevel))
        )
        val body = json.encodeToString(req).toRequestBody("application/json".toMediaType())
        val resp = try {
            client.newCall(
                Request.Builder().url("$BASE/$model:generateContent?key=$key").post(body).build()
            ).execute()
        } catch (e: IOException) {
            // [FIX] execute() wajib dibungkus — tanpa itu exception mentah OkHttp (mis. "Unable to
            // resolve host ...") yang nyampe ke UI. Sekarang dibedakan: DNS / timeout / TLS / lainnya.
            throw AiErrors.network(e, "Gemini")
        }
        val code = resp.code
        val respStr = resp.body?.string() ?: throw AiException(AiFailure.RESPONSE, "Respons kosong dari server Gemini.")
        if (code == 429) {
            // [FIX] `retry` dulu dibandingkan ke `allKeys.size` doang, padahal dia juga naik
            // pas rotasi MODEL (bukan cuma rotasi key) — akibatnya kalau ada >1 model per key,
            // budget retry abis duluan SEBELUM semua key kebagian dicoba (nyerah prematur padahal
            // masih ada key valid yang belum sempet dites). Budget yang benar itu MODELS×keys
            // (jumlah kombinasi key×model unik), bukan cuma jumlah key.
            val maxAttempts = MODELS.size * allKeys.size
            if (retry + 1 >= maxAttempts) throw AiException(AiFailure.QUOTA, "Semua model dan key sedang rate limit. Coba lagi dalam beberapa menit.")
            if (modelIdx < MODELS.size - 1) rotateModel() else { rotateKey(); resetModel() }
            return@withContext call(messages, sys, retry + 1, maxTokens, feature, thinkingLevel)
        }
        val parsed = try { json.decodeFromString<GeminiResp>(respStr) } catch (e: IllegalArgumentException) {
            throw if (code in 200..299) AiException(AiFailure.RESPONSE, "Respons Gemini tidak dapat dibaca (HTTP $code).") else AiErrors.http(code, "Gemini")
        }
        val err = parsed.error
        if (err != null) {
            // [FIX] 404 (model tidak ada / tidak dilayani untuk key ini) dan 503 (model kelebihan beban)
            // dulu langsung nyerah — beda dari 429 yang sudah rotasi. Sekarang coba model berikutnya dulu.
            if ((code == 404 || code == 503) && modelIdx < MODELS.size - 1) {
                rotateModel()
                return@withContext call(messages, sys, retry + 1, maxTokens, feature, thinkingLevel)
            }
            throw geminiError(code, err)
        }
        if (code !in 200..299) throw AiErrors.http(code, "Gemini")
        val cand = parsed.candidates?.firstOrNull()
        val text = cand?.content?.parts?.firstOrNull { it.thought != true && !it.text.isNullOrBlank() }?.text
        if (text != null) return@withContext text
        throw AiException(
            AiFailure.RESPONSE,
            when {
                parsed.promptFeedback?.blockReason != null || cand?.finishReason == "SAFETY" ->
                    "Permintaan diblokir oleh filter keamanan Gemini. Ubah isi teks, lalu coba lagi."
                cand?.finishReason == "MAX_TOKENS" ->
                    "Respons Gemini terpotong sebelum jawaban selesai (batas token tercapai). Coba lagi atau persingkat teks."
                else -> "Model tidak mengembalikan respons. Coba lagi."
            }
        )
    }

    /** [BARU] Embedding buat RAG (Diskusi grounded) — model gemini-embedding-001 (confirmed
     * dari dokumentasi resmi, bukan tebakan), endpoint batchEmbedContents biar 1 panggilan
     * buat banyak chunk sekaligus (bukan 1 chunk = 1 call, ngirit kuota). Numpang PERSIS
     * infrastruktur rotasi key yang udah ada (currentKey/rotateKey) — otomatis kepakein
     * semua akun yang udah dikonfigurasi user, gak ada mekanisme rotasi baru yang perlu dibikin.
     *
     * [taskType] WAJIB beda antara nyimpen materi ("RETRIEVAL_DOCUMENT") vs nyari lewat
     * pertanyaan user ("RETRIEVAL_QUERY") — dua konstanta itu confirmed dari dokumentasi resmi
     * (TaskType enum), model-nya emang didesain beda cara embed teks "dokumen yang disimpen"
     * vs "query buat nyari", ngasih taskType yang salah bikin hasil pencarian kurang akurat.
     *
     * outputDimensionality dipangkas ke 768 (dari default 3072-dimensi model ini) — app nyimpen
     * embedding-nya LOKAL sebagai JSON biasa, vektor 3072 kegedean buat itu (~30-45KB PER
     * CHUNK kalau gak dipangkas). Model ini pakai Matryoshka Representation Learning (MRL,
     * confirmed dari dokumentasi resmi) — didesain justru buat dipotong gini tanpa ngerusak
     * kualitas semantik secara signifikan, beda dari sekadar motong vektor sembarang model. */
    suspend fun embed(texts: List<String>, taskType: String, retry: Int = 0): List<List<Float>> = withContext(Dispatchers.IO) {
        if (texts.isEmpty()) return@withContext emptyList()
        val key = currentKey()
        if (key.isBlank()) throw AiException(AiFailure.CONFIG, "API key Gemini belum diisi. Isi di Pengaturan > Lanjutan.")
        val model = "gemini-embedding-001"
        val req = GEmbedRequest(
            requests = texts.map { t ->
                GEmbedContentRequest(
                    model = "models/$model",
                    content = GEmbedContent(listOf(GPart(t))),
                    embedContentConfig = GEmbedConfig(taskType = taskType, outputDimensionality = 768)
                )
            }
        )
        val body = json.encodeToString(req).toRequestBody("application/json".toMediaType())
        val resp = try {
            client.newCall(
                Request.Builder().url("$BASE/$model:batchEmbedContents?key=$key").post(body).build()
            ).execute()
        } catch (e: IOException) {
            throw AiErrors.network(e, "Gemini")
        }
        val code = resp.code
        val respStr = resp.body?.string() ?: throw AiException(AiFailure.RESPONSE, "Respons kosong dari server Gemini.")
        if (code == 429) {
            if (retry < allKeys.size) { rotateKey(); return@withContext embed(texts, taskType, retry + 1) }
            throw AiException(AiFailure.QUOTA, "Semua key sedang rate limit untuk embedding. Coba lagi dalam beberapa menit.")
        }
        val parsed = try { json.decodeFromString<GEmbedResponse>(respStr) } catch (e: IllegalArgumentException) {
            throw if (code in 200..299) AiException(AiFailure.RESPONSE, "Respons embedding Gemini tidak dapat dibaca (HTTP $code).") else AiErrors.http(code, "Gemini")
        }
        val err = parsed.error
        if (err != null) throw geminiError(code, err)
        parsed.embeddings?.map { it.values } ?: throw AiException(AiFailure.RESPONSE, "Model tidak mengembalikan embedding. Coba lagi.")
    }

    /** Titik masuk 8 fitur AI dari [PromptedAiBackend] ke Gemini langsung (rotasi key/model ada di call()). */
    override suspend fun complete(messages: List<Pair<String, String>>, sys: String, maxTokens: Int, feature: String, thinkingLevel: String?): String =
        call(messages, sys, maxTokens = maxTokens, feature = feature, thinkingLevel = thinkingLevel)

    /**
     * [BARU, 13 Nov] `thinkingLevel` ("low"/"medium"/"high", dari AiEngine.chatThinkingLevel)
     * HANYA valid dikirim ke model Gemini 3+ — dikonfirmasi LANGSUNG dari dokumentasi resmi
     * generateContent (ai.google.dev/api/generate-content, GenerationConfig.ThinkingConfig):
     * field "thinkingLevel" "Recommended for Gemini 3 or later models. Use with earlier models
     * results in an error." MODELS di atas MENCAMPUR generasi (gemini-2.5-flash,
     * gemini-2.5-flash-lite DULUAN, gemini-3.5-flash-lite di urutan TERAKHIR sebagai cadangan —
     * lihat rotateModel()), dan model yang dicoba bisa beda-beda antar percobaan (429/404/503).
     * Kalau field ini dipaksa ikut utk SEMUA model, percobaan ke model 2.5 pasti error duluan
     * (bukan cuma diabaikan) — jadi SENGAJA dikosongkan sama sekali kalau model yang lagi
     * dicoba bukan generasi 3. Efeknya: pilihan level thinking user "kelewat" pas kebetulan
     * giliran jatuh ke model 2.5 (yang justru paling sering dicoba DULUAN di app ini — lihat
     * urutan MODELS), BUKAN bikin Diskusi gagal total — trade-off yang jauh lebih aman daripada
     * memaksakan & menjamin error.
     */
    private fun thinkingConfigFor(model: String, level: String?): GThinkingConfig? {
        if (level.isNullOrBlank() || !model.startsWith("gemini-3")) return null
        return GThinkingConfig(thinkingLevel = level.uppercase())
    }

    /**
     * [FIX] Menggantikan cleanError() lama yang mencocokkan potongan kata pada pesan mentah. Bug-nya:
     * `raw.contains("rate")` juga cocok dengan "gene-RATE-Content", jadi error 404 model Gemini
     * ("...is not supported for generateContent") tampil sebagai "Kuota API habis sementara. Sedang
     * mencoba model cadangan..." — salah diagnosis, dan sebenarnya tidak ada model cadangan yang dicoba.
     * Sekarang diputuskan dari status HTTP + `status` bawaan Google (RESOURCE_EXHAUSTED, NOT_FOUND, dst.).
     */
    private fun geminiError(code: Int, err: GError): AiException {
        val status = err.status
        val msg = err.message
        return when {
            code == 429 || status == "RESOURCE_EXHAUSTED" ->
                AiException(AiFailure.QUOTA, "Kuota Gemini habis atau dibatasi sementara. Coba lagi dalam beberapa menit.")
            msg.contains("API key not valid", ignoreCase = true) || msg.contains("API_KEY_INVALID", ignoreCase = true) ->
                AiException(AiFailure.AUTH, "API key Gemini tidak valid. Periksa kembali di Pengaturan > Fitur Lanjutan.")
            code == 401 || code == 403 || status == "UNAUTHENTICATED" || status == "PERMISSION_DENIED" ->
                AiException(AiFailure.AUTH, "API key Gemini ditolak atau tidak memiliki akses ke model ini (HTTP $code).")
            code == 404 || status == "NOT_FOUND" ->
                AiException(AiFailure.MODEL, "Model Gemini tidak ditemukan atau tidak tersedia untuk key ini (HTTP $code).")
            code == 503 || status == "UNAVAILABLE" ->
                AiException(AiFailure.SERVER, "Server Gemini sedang sibuk. Coba lagi dalam beberapa saat.")
            code in 500..599 ->
                AiException(AiFailure.SERVER, "Server Gemini sedang mengalami gangguan (HTTP $code).")
            else ->
                AiException(AiFailure.SERVER, "Gemini menolak permintaan (HTTP $code${if (msg.isNotBlank()) ": ${msg.take(100)}" else ""}).")
        }
    }
}
