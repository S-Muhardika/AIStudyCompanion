package com.ruangkerja.companion.network

import android.content.Context
import com.ruangkerja.companion.BuildConfig
import com.ruangkerja.companion.auth.SupabaseAuthManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

// [PECAH, 27 Nov — langkah 2 audit penamaan] File ini HASIL pemecahan network/GeminiService.kt:
// semua yang berhubungan dengan edge function `ai-proxy` (DTO, HTTP, SSE streaming, embed,
// statistik pemakaian, deviceId) pindah ke sini TANPA ubahan perilaku. Jalur langsung-ke-Gemini
// (BYOK) pindah ke GeminiDirectBackend.kt. Nama DTO dan nama field-nya TIDAK diubah — itu kontrak
// JSON dengan server (dicocokkan ulang ke source ai-proxy v56 yang live, 27 Nov).


// ── [BARU] DTO buat manggil edge function `ai-proxy` (proxy Supabase yang megang key
// Gemini/Groq/Cerebras bawaan di server) — dipakai HANYA kalau nggak ada key BYOK aktif
// (tidak ada key BYOK aktif). Bentuknya SENGAJA polos (role+content, bukan role+parts kayak GContent)
// karena ini kontrak sendiri dgn ai-proxy, bukan format asli Gemini.
// [FIX] `action` TIDAK BOLEH punya nilai default di sini: Json{} di file ini memakai encodeDefaults=false,
// jadi field yang nilainya sama dengan default Kotlin-nya (mis. "chat"/"embed") DIAM-DIAM tidak ikut
// terkirim — persis pola bug NOT NULL di SyncModels (lihat technical-principles). Sekarang wajib
// diisi eksplisit di tempat pemanggilan. ──
@Serializable data class EdgeChatMsg(val role: String, val content: String)
// [UBAH, 25 Okt] `feature` BARU — nama fitur pemanggil (lihat komentar lengkap di
// PromptedAiBackend.complete di AiEngine.kt), dipakai ai-proxy buat milih urutan provider
// per fitur (mind map vs lainnya). TIDAK dikasih default, sama kayak `action` di atas —
// alasan sama: encodeDefaults=false bikin field bernilai-default diam-diam gak ikut terkirim.
// [UBAH, 26 Okt] `deviceId` BARU — ID acak per-instalasi (lihat deviceId() di bawah), dipakai
// ai-proxy buat (1) nyatet statistik pemakaian per provider, (2) batas harian per device biar
// endpoint nggak bisa dihabisin dari luar app kalau URL+anon key ketauan orang lain (lihat
// komentar lengkap soal ini di ai-proxy/index.ts — bukan tembok sempurna, cuma nutup kasus
// paling umum). TIDAK dikasih default juga, sama alasan di atas — meski praktiknya UUID random
// nggak pernah kebetulan sama dengan default manapun, konsisten aja biar nggak ambigu.
// [BARU, 13 Nov — permintaan William: pilih level thinking Gemini di Diskusi] `thinkingLevel`
// BARU, NULLABLE dengan default null — BEDA dari `action`/`feature`/`deviceId` di atas (yang
// SENGAJA tidak dikasih default karena encodeDefaults=false bikin nilai-sama-dengan-default
// diam-diam gak ikut terkirim): di sini defaultnya MEMANG null, dan null MEMANG seharusnya
// tidak ikut terkirim (fitur selain chat, atau chat tanpa level dipilih user, tetap kirim
// body yang sama persis seperti sebelum field ini ada) — jadi TIDAK kena bug yang sama.
// PENTING: field ini SAAT INI diteruskan apa adanya ke ai-proxy tapi BELUM dibaca/diteruskan
// oleh index.ts ke Gemini sama sekali (dicek langsung ke source server, 13 Nov) — jadi utk
// jalur bawaan (non-BYOK), mengisi field ini belum ada efeknya ke respons AI sampai server
// diupdate. Lihat claude/keputusan-implementasi-ai-proxy-04nov2026.md §16 buat spek patch
// server yang persis dibutuhkan.
// [BARU, 14-15 Nov — streaming native Diskusi, lihat project doc
// audit-rencana-streaming-checkpoint-14nov2026.md] `stream` BARU, default false — SAMA POLA
// dengan `thinkingLevel` di atas (BUKAN seperti `action`/`feature`/`deviceId`): defaultnya
// MEMANG false, dan false MEMANG seharusnya tidak ikut terkirim (encodeDefaults=false), supaya
// permintaan non-chat ATAU chat yang (nanti) sengaja tidak streaming kirim body BYTE-PER-BYTE
// SAMA seperti sebelum field ini ada. Field ini HANYA pernah di-set true lewat
// AiProxyClient.chatStream (dipanggil chatStream, HANYA dari jalur chat non-BYOK —
// lihat AiEngine.chatStream). 7 fitur AI lain tetap lewat callEdgeProxy() lama, stream selalu
// default false/tidak terkirim.
@Serializable data class EdgeChatReq(val action: String, val system: String, val messages: List<EdgeChatMsg>, val maxTokens: Int, val feature: String, val deviceId: String, val thinkingLevel: String? = null, val stream: Boolean = false)
@Serializable data class EdgeChatResp(val text: String? = null, val error: String? = null)
@Serializable data class EdgeEmbedReq(val action: String, val texts: List<String>, val taskType: String, val deviceId: String)
@Serializable data class EdgeEmbedResp(val embeddings: List<List<Float>>? = null, val error: String? = null)

// ── [BARU, 26 Okt] DTO buat action="stats" — debug-only, baca statistik pemakaian AI hari ini
// dari ai-proxy. Dipakai AiUsageDebugActivity, BUKAN bagian dari alur AI utama (lihat
// fetchUsageStats() di bawah). Semua field dikasih default biar parsing toleran kalau bentuk
// respons meleset dikit (beda dari DTO request di atas — ini DTO respons, bukan yang dikirim).
@Serializable data class AiUsageReq(val action: String, val deviceId: String)
// [UBAH, 26 Okt] `budget` BARU — anggaran harian GLOBAL yang RKR tetapkan SENDIRI buat provider
// ini (lihat PROVIDER_DAILY_BUDGET di ai-proxy/index.ts), null kalau entah kenapa provider itu
// gak kebagian budget. BUKAN "limit asli provider" — beberapa provider gak expose angka resminya
// sama sekali, lihat komentar panjang di index.ts.
// [BARU, 5 Nov] `configured`/`models`/`activeInRouting` — permintaan William buat bisa debug
// "provider mana yang key-nya udah di-set" langsung dari app (lihat PROVIDER_INFO & usageStats()
// di ai-proxy/index.ts). `configured` TIDAK PERNAH membawa isi key-nya sendiri, cuma ada/kosong.
@Serializable data class ProviderUsage(
    val provider: String = "",
    val count: Int = 0,
    val budget: Int? = null,
    val configured: Boolean = false,
    val models: List<String> = emptyList(),
    val activeInRouting: Boolean = false,
)
@Serializable data class DeviceUsage(val deviceId: String = "", val count: Int = 0, val cap: Int = 0)
// [BARU, 27 Okt] Pemakaian AKUN (bukan device) hari ini — lapisan PERTAMA/utama sejak ai-proxy
// wajib login (lihat ai_usage_account_daily di ai-proxy/index.ts). `device` di atas masih
// dikirim & ditampilkan sebagai sinyal TAMBAHAN (bukan lagi yang utama), konsisten sama catatan
// di planning: device_id boleh jadi lapisan tambahan, bukan identitas utama.
@Serializable data class AccountUsage(val count: Int = 0, val cap: Int = 0)
@Serializable data class AiUsageStatsResp(
    val today: String? = null,
    val providers: List<ProviderUsage>? = null,
    val device: DeviceUsage? = null,
    val account: AccountUsage? = null,
    val error: String? = null
)

/**
 * Klien edge function `ai-proxy` (Supabase) — jalur DEFAULT aplikasi (tanpa API key milik user).
 * Server yang memilih provider (10 provider, urutan per fitur) dan memegang semua key; klien cuma
 * mengirim 1 request. Wajib login (token sesi user di header Authorization).
 *
 * TIDAK tahu apa-apa soal API key BYOK atau Gemini langsung — keputusan "pakai proxy atau
 * langsung" ada di AiEngine (defaultBackend), bukan di sini (dulu tersebar di dalam GeminiService:
 * call()/embed()/chatStream() mengecek currentKey() sendiri).
 */
class AiProxyClient(context: Context) : PromptedAiBackend() {

    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    // [BARU, 26 Okt] ID acak dibikin SEKALI pas pertama app ini manggil ai-proxy, disimpan lokal,
    // dipakai terus selanjutnya — cuma penanda "ini instalasi yang sama" buat ai-proxy ngitung
    // pemakaian per device. Reset otomatis kalau app di-uninstall/install ulang (SharedPreferences
    // ikut kehapus) — itu cukup buat tujuannya, nggak perlu lebih permanen dari itu.
    // [UBAH, 27 Okt] SEJAK ai-proxy wajib login, device_id ini TURUN jadi sinyal TAMBAHAN doang
    // — identitas SEBENARNYA sekarang dari user_id hasil verifikasi token di server (lihat
    // buildRequest() & ai-proxy/index.ts), bukan dari ID lokal kayak gini yang gampang ke-reset.
    // [27 Nov] Nama pref ("app_prefs") dan kuncinya ("ai_device_id") SENGAJA tidak diubah supaya ID
    // instalasi yang sudah terkirim ke server tetap sama.
    private fun deviceId(): String {
        prefs.getString("ai_device_id", null)?.let { return it }
        val id = java.util.UUID.randomUUID().toString()
        prefs.edit().putString("ai_device_id", id).apply()
        return id
    }

    private val json = Json { ignoreUnknownKeys = true }
    // [UBAH, 27 Nov] Klien OkHttp sekarang dipakai bersama (AiHttpClient) — timeout-nya sama persis
    // seperti dulu (connect 30s / read 75s / call 90s, lihat catatan di AiHttpClient.kt).
    private val client get() = AiHttpClient.shared

    // ── Jalur default (bukan BYOK): edge function `ai-proxy` di Supabase ──────────────────────────
    // Key provider bawaan cuma ada di secrets server (nggak pernah nyampe ke APK), dan rantai
    // provider dijalankan server — dari sisi Kotlin cukup 1 kali panggil.
    //
    // [FIX 29 Sep] Versi sebelumnya bikin kegagalan mustahil dibaca:
    //  1. Status HTTP tidak pernah dicek. Balasan gateway Supabase ({"code":401,"message":"Invalid JWT"}
    //     dst.) di-decode ke EdgeChatResp; semua field-nya null (ignoreUnknownKeys) dan yang tampil
    //     cuma "AI tidak merespons" — apa pun penyebabnya.
    //  2. Balasan non-JSON (halaman HTML dari WiFi publik/ISP) melempar SerializationException mentah.
    //  3. `action` di request punya nilai default + encodeDefaults=false → "chat"/"embed" tidak pernah
    //     ikut terkirim (lihat komentar DTO di atas). Sekarang selalu eksplisit.
    //  4. Kunci Supabase jenis baru (sb_publishable_...) BUKAN JWT. [SUDAH TIDAK BERLAKU, 27 Okt]
    //     Sejak ai-proxy wajib login, Authorization SELALU token sesi user, dan verify_jwt platform
    //     dinyalakan sebagai lapisan tambahan. Poin ini dibiarkan sebagai riwayat.
    /**
     * [FIX 30 Sep] Alamat Supabase dirapikan sebelum dipakai. Penyebab nyata yang ketemu lewat tes
     * koneksi sementara (fiturnya sudah dihapus lagi): SUPABASE_URL di build tertulis "https://https://xxxx.supabase.co"
     * (skema dobel). Login/sinkron tetap jalan karena supabase-kt mengambil bagian setelah skema
     * TERAKHIR dan menambah "https://" sendiri, sedangkan jalur AI memakai OkHttp yang menolak
     * alamat seperti itu — jadi hanya AI yang gagal, tanpa tanda apa pun di bagian lain aplikasi.
     * Sekarang jalur AI memakai aturan yang sama: ambil bagian setelah skema terakhir, lalu pasang
     * satu skema (http:// hanya kalau itu satu-satunya skema yang tertulis, mis. Supabase lokal).
     * Alamat tanpa skema, spasi, tanda kutip, garis miring terbalik (sisa salah-ketik di
     * local.properties), dan "/" di ujung juga dirapikan.
     */
    private fun supabaseBaseUrl(raw: String = BuildConfig.SUPABASE_URL): String {
        val cleaned = raw.filterNot { it.isWhitespace() || it == '"' || it == '\'' || it == '\\' }.removePrefix("//")
        val rest = cleaned.substringAfterLast("://")
        if (rest.isEmpty()) return ""
        val plainHttpOnly = cleaned.contains("http://", ignoreCase = true) && !cleaned.contains("https://", ignoreCase = true)
        return "${if (plainHttpOnly) "http://" else "https://"}$rest".trimEnd('/')
    }

    private val edgeUrl: String get() = "${supabaseBaseUrl()}/functions/v1/ai-proxy"

    /**
     * Kirim [payload] ke ai-proxy; kembalikan (status HTTP, isi respons) APA ADANYA — penafsirannya di pemanggil.
     *
     * [UBAH, 27 Okt — keputusan William "wajib login semua" buat jalur ai-proxy, lihat planning
     * lengkap di percakapan 26-27 Okt & CHANGELOG] Dulu header Authorization isinya anon/publishable
     * key SENDIRI (dan cuma kekirim kalau kebetulan bentuknya JWT, yang buat proyek ini TIDAK
     * PERNAH kejadian — publishable key baru BUKAN JWT). Sekarang Authorization WAJIB berisi token
     * SESI USER yang login (dari SupabaseAuthManager, bukan key aplikasi) — itu satu-satunya cara
     * ai-proxy bisa tau SIAPA yang manggil buat nerapin kuota per akun, bukan cuma per device yang
     * gampang direset. Dicek di SINI (klien) dulu SEBELUM request dikirim — murni biar gagalnya
     * cepat & pesannya jelas (hemat 1 round-trip jaringan buat kasus yang udah pasti bakal ditolak
     * server); BUKAN satu-satunya pertahanan — ai-proxy sendiri tetap wajib verifikasi ulang token
     * ini di server (klien yang sudah di-decompile/dimodif bisa aja lewatin cek ini), lihat
     * komentar di ai-proxy/index.ts. Kunci apikey (anon/publishable, identitas PROYEK Supabase)
     * tetap selalu dikirim seperti biasa — itu beda hal dari identitas USER di Authorization.
     *
     * Jalur BYOK TIDAK PERNAH lewat sini sama sekali (AiEngine yang memilih, lihat defaultBackend()) — jadi orang yang pakai API key sendiri TETAP tidak perlu login, cuma yang makan
     * jatah AI gratis bawaan William yang sekarang wajib.
     */
    private suspend fun edgePost(payload: String): Pair<Int, String> = withContext(Dispatchers.IO) {
        val req = buildRequest(payload)
        try {
            client.newCall(req).execute().use { r -> r.code to (r.body?.string() ?: "") }
        } catch (e: IOException) {
            throw AiErrors.network(e, "AI")
        }
    }


    /**
     * [BARU, 27 Nov] Satu-satunya tempat yang membangun Request ke ai-proxy: cek konfigurasi, cek
     * login, lalu pasang header. Dulu logika + teks pesan ini ditulis DUA kali (edgePost() dan
     * callEdgeProxyStream(), yang sengaja disalin) — sekarang keduanya memanggil fungsi ini, jadi
     * pesan error tidak bisa lagi berbeda diam-diam. Melempar [AiException]; pemanggil yang
     * berbasis callbackFlow menangkapnya lalu close(e), pemanggil biasa membiarkannya naik.
     */
    private fun buildRequest(payload: String): Request {
        val key = BuildConfig.SUPABASE_ANON_KEY.trim()
        if (supabaseBaseUrl().isEmpty() || key.isBlank())
            throw AiException(AiFailure.CONFIG, "Layanan AI bawaan belum dikonfigurasi pada aplikasi ini.")
        val accessToken = SupabaseAuthManager.currentUser.value?.accessToken
            ?: throw AiException(
                AiFailure.LOGIN_REQUIRED,
                "Fitur AI bawaan sekarang butuh masuk (login) dulu dengan akun Google — buka " +
                    "Pengaturan > Akun, lalu \"Masuk dengan Google\". Ini supaya jatah AI gratisnya " +
                    "bisa dijaga per akun, bukan gampang disalahgunakan orang lain. Kalau tidak mau " +
                    "login, isi API key Gemini/Groq/dll. milik sendiri di Pengaturan > Lanjutan."
            )
        return try {
            Request.Builder().url(edgeUrl)
                .header("apikey", key)
                .header("Authorization", "Bearer $accessToken")
                .post(payload.toRequestBody("application/json".toMediaType())).build()
        } catch (e: IllegalArgumentException) {
            throw AiException(AiFailure.CONFIG, "Alamat atau kunci server AI pada aplikasi ini tidak valid.")
        }
    }

    /** Ambil pesan error dari semua bentuk balasan: {"error":"..."} (ai-proxy), {"error":{"message":"..."}}, {"message":"..."} / {"msg":"..."} (gateway Supabase). */
    private fun edgeMessage(body: String): String? {
        val root: JsonElement? = try { json.parseToJsonElement(body) } catch (e: IllegalArgumentException) { null }
        val obj = root as? JsonObject ?: return null
        fun str(e: JsonElement?): String? = (e as? JsonPrimitive)?.takeIf { it.isString }?.content
        return str(obj["error"]) ?: str((obj["error"] as? JsonObject)?.get("message")) ?: str(obj["message"]) ?: str(obj["msg"])
    }

    /** Ubah balasan yang BUKAN hasil sukses jadi AiException yang menyebut lapisan penyebabnya. */
    private fun edgeFailure(code: Int, body: String): AiException {
        val msg = edgeMessage(body)
        val isJson = body.trimStart().startsWith("{")
        val detail = msg?.take(100)?.let { ": $it" } ?: ""
        return when {
            // Bukan JSON + status 5xx = gateway/server yang sedang bermasalah (halaman error HTML). Bukan JSON
            // + status lain (mis. 200/403 berisi HTML) = jaringan yang mengalihkan/memblokir permintaan
            // (WiFi publik dengan halaman login, pemblokiran ISP).
            !isJson && code in 500..599 -> AiException(AiFailure.SERVER, "Server AI sedang mengalami gangguan (HTTP $code).")
            !isJson -> AiException(AiFailure.NETWORK, "Respons dari server AI tidak dapat dibaca (HTTP $code). Jaringan Anda mungkin memblokir atau mengalihkan permintaan; coba jaringan lain.")
            // [UBAH, 27 Okt] 401 sekarang paling sering berarti sesi login habis/tidak valid
            // (ai-proxy wajib login buat jalur ai-proxy, lihat edgePost() di atas) — pesan dari
            // server (msg) sudah ditulis supaya siap tampil apa adanya, jadi dipakai langsung
            // kalau ada (bukan dibungkus "akses ditolak" generik yang kurang jelas buat user).
            code == 401 || code == 403 -> AiException(AiFailure.AUTH, msg?.take(200) ?: "Akses ke server AI ditolak (HTTP $code).")
            code == 404 -> AiException(AiFailure.SERVER, "Layanan AI tidak ditemukan di server (HTTP 404).")
            // [UBAH, 26 Okt] Dulu selalu pesan generik "coba lagi dalam beberapa menit" buat SEMUA
            // 429 — sekarang pakai pesan dari body kalau ada (mis. batas harian per device di
            // ai-proxy balikin pesan "coba lagi besok", beda konteks dari provider yang rate-limit
            // sesaat). Fallback ke pesan generik lama kalau body-nya nggak ada pesan terbaca.
            code == 429 -> AiException(AiFailure.QUOTA, msg?.take(160) ?: "Layanan AI sedang dibatasi (HTTP 429). Coba lagi dalam beberapa menit.")
            msg != null -> AiException(AiFailure.SERVER, "Server AI: ${msg.take(160)}")
            code in 200..299 -> AiException(AiFailure.RESPONSE, "Server AI membalas tanpa hasil. Coba lagi dalam beberapa saat.")
            else -> AiException(AiFailure.SERVER, "Server AI sedang mengalami gangguan (HTTP $code).")
        }
    }

    /** Titik masuk 8 fitur AI dari [PromptedAiBackend] ke ai-proxy. */
    override suspend fun complete(messages: List<Pair<String, String>>, sys: String, maxTokens: Int, feature: String, thinkingLevel: String?): String =
        callEdgeProxy(messages, sys, maxTokens, feature, thinkingLevel)

    private suspend fun callEdgeProxy(
        messages: List<Pair<String, String>>, sys: String, maxTokens: Int, feature: String, thinkingLevel: String? = null
    ): String {
        val payload = json.encodeToString(
            EdgeChatReq(
                action = "chat",
                system = sys,
                messages = messages.map { (r, t) -> EdgeChatMsg(if (r == "assistant") "assistant" else "user", t) },
                maxTokens = maxTokens,
                feature = feature,
                deviceId = deviceId(),
                thinkingLevel = thinkingLevel
            )
        )
        val (code, body) = edgePost(payload)
        if (code in 200..299) {
            val parsed = try { json.decodeFromString<EdgeChatResp>(body) } catch (e: IllegalArgumentException) { null }
            parsed?.text?.takeIf { it.isNotBlank() }?.let { return it }
        }
        throw edgeFailure(code, body)
    }

    // ── [BARU, 14-15 Nov — streaming native Diskusi, lihat project doc
    // audit-rencana-streaming-checkpoint-14nov2026.md] Jalur streaming utk fitur chat (Diskusi)
    // SAJA — dipanggil HANYA dari AiEngine.chatStream, HANYA kalau tidak ada BYOK aktif.
    // 7 fitur AI lain (summarize, mindMap, dst) tetap lewat complete()/callEdgeProxy().
    // [UBAH, 27 Nov] Dulu ada pembungkus chatStream() yang mengecek currentKey() lalu jatuh ke
    // call() Gemini kalau ada key BYOK — pengecekan itu dipindah ke AiEngine (yang memutuskan
    // proxy vs Gemini langsung), jadi kelas ini tidak perlu tahu soal key sama sekali. ──
    /**
     * [BARU, 14-15 Nov] Versi streaming dari callEdgeProxy() di atas — BUKAN memanggil edgePost()
     * yang ada (itu baca body LENGKAP sekali jalan lewat .string(), berlawanan total dengan
     * tujuan streaming), tapi memakai buildRequest() yang sama lalu membaca body-nya BERTAHAP per
     * baris lewat BufferedSource — mengikuti kontrak event yang sama persis dengan yang dikirim
     * ai-proxy/streaming/handler.ts (status/delta/reset/done/error/ping, dikonfirmasi langsung
     * ke source live 14 Nov, lihat project doc §2/§3).
     *
     * Dibangun lewat callbackFlow (bukan flow{} polos) karena OkHttp Call tidak punya bentuk
     * suspend bawaan utk dibatalkan SAAT SEDANG membaca body bertahap. awaitClose{call.cancel()}
     * di bawah adalah SATU-SATUNYA tempat Call.cancel() dipanggil di seluruh file ini, dan ini
     * PERSIS yang menghubungkan pembatalan Job Kotlin (AppViewModel.cancelChat) ke pembatalan
     * jaringan OkHttp yang SEBENARNYA — lihat project doc §7.4 soal kenapa ini penting (execute()
     * polos yang dipakai call()/embed() di atas TIDAK PUNYA titik henti seperti ini sama sekali,
     * dan dikonfirmasi lewat audit 14 Nov bahwa itu memang belum pernah ada di app ini).
     *
     * Pembacaan baris blocking (readUtf8Line) sengaja dijalankan di coroutine ANAK terpisah
     * (launch(Dispatchers.IO)), BUKAN langsung di body callbackFlow ini — kalau langsung di sini,
     * awaitClose{} di baris paling akhir baru akan dieksekusi SETELAH seluruh pembacaan selesai
     * (withContext akan menunda, bukan berjalan bersamaan), sehingga pembatalan di tengah jalan
     * tidak akan pernah terdaftar tepat waktu.
     */
    fun chatStream(
        messages: List<Pair<String, String>>, sys: String, maxTokens: Int, thinkingLevel: String?
    ): Flow<ChatStreamEvent> = callbackFlow {
        val payload = json.encodeToString(
            EdgeChatReq(
                action = "chat",
                system = sys,
                messages = messages.map { (r, t) -> EdgeChatMsg(if (r == "assistant") "assistant" else "user", t) },
                maxTokens = maxTokens,
                feature = "chat",
                deviceId = deviceId(),
                thinkingLevel = thinkingLevel,
                stream = true,
            )
        )
        val request = try {
            buildRequest(payload)
        } catch (e: AiException) {
            close(e)
            return@callbackFlow
        }
        val call = client.newCall(request)
        launch(Dispatchers.IO) {
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        val bodyStr = try { response.body?.string() ?: "" } catch (_: IOException) { "" }
                        throw edgeFailure(response.code, bodyStr)
                    }
                    val source = response.body?.source()
                        ?: throw AiException(AiFailure.RESPONSE, "Respons kosong dari server AI.")
                    var currentEvent = "message"
                    val dataLines = StringBuilder()
                    suspend fun dispatchPendingBlock() {
                        if (dataLines.isEmpty()) return
                        val raw = dataLines.toString()
                        dataLines.clear()
                        parseSseEvent(currentEvent, raw)?.let { send(it) }
                    }
                    while (true) {
                        val line = try { source.readUtf8Line() } catch (e: IOException) {
                            throw AiErrors.network(e, "AI")
                        } ?: break
                        when {
                            line.isEmpty() -> { dispatchPendingBlock(); currentEvent = "message" }
                            line.startsWith("event:") -> currentEvent = line.removePrefix("event:").trim()
                            line.startsWith("data:") -> {
                                if (dataLines.isNotEmpty()) dataLines.append('\n')
                                dataLines.append(line.removePrefix("data:").removePrefix(" "))
                            }
                            // Baris lain (komentar SSE ":..." dst, kalau ada) sengaja diabaikan.
                        }
                    }
                    dispatchPendingBlock() // jaga-jaga kalau blok terakhir tidak diakhiri baris kosong
                }
                close()
            } catch (e: Exception) {
                close(e)
            }
        }
        awaitClose { call.cancel() }
    }

    /** Ubah satu blok event SSE mentah (nama event + isi data gabungan) jadi ChatStreamEvent.
     *  null = event tidak dikenal (server lebih baru dari client) ATAU data bukan JSON object
     *  yang valid — diabaikan dengan aman di kedua kasus, BUKAN dianggap gagal total (biar
     *  client lama tidak pernah crash hanya karena server menambah event baru di masa depan). */
    private fun parseSseEvent(eventName: String, rawData: String): ChatStreamEvent? {
        val el: JsonElement = try { json.parseToJsonElement(rawData) } catch (e: IllegalArgumentException) { return null }
        val obj = el as? JsonObject ?: return null
        fun str(key: String): String? = (obj[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        fun int(key: String): Int? = (obj[key] as? JsonPrimitive)?.content?.toIntOrNull()
        return when (eventName) {
            "status" -> ChatStreamEvent.Status(phase = str("phase") ?: "", message = str("message"), provider = str("provider"))
            "delta" -> {
                val text = str("text") ?: return null
                ChatStreamEvent.Delta(text = text, provider = str("provider") ?: "", model = str("model") ?: "")
            }
            // keepText null (field ini memang belum ada di backend saat ini, dikonfirmasi audit
            // 14 Nov) ATAU strategy apa pun selain "continue_from_checkpoint" — PEMANGGIL
            // (AppViewModel) yang wajib menafsirkan keepText==null sebagai restart total, BUKAN
            // fungsi ini — di sini cuma melaporkan apa adanya dari server.
            "reset" -> ChatStreamEvent.Reset(
                provider = str("provider") ?: "",
                discardedCharacters = int("discardedCharacters") ?: 0,
                reason = str("reason") ?: "",
                strategy = str("strategy") ?: "restart_from_beginning",
                keepText = str("keepText"),
            )
            "done" -> ChatStreamEvent.Done(
                provider = str("provider") ?: "",
                model = str("model") ?: "",
                finishReason = str("finishReason") ?: "",
                outputCharacters = int("outputCharacters") ?: 0,
            )
            "error" -> ChatStreamEvent.ServerError(code = str("code") ?: "unknown", message = str("message") ?: "Terjadi kesalahan.")
            "ping" -> ChatStreamEvent.Heartbeat
            else -> null
        }
    }


    /** Embedding lewat ai-proxy (action="embed", model dipilih server). Daftar kosong = hasil kosong tanpa request. */
    suspend fun embed(texts: List<String>, taskType: String): List<List<Float>> {
        if (texts.isEmpty()) return emptyList()
        val payload = json.encodeToString(EdgeEmbedReq(action = "embed", texts = texts, taskType = taskType, deviceId = deviceId()))
        val (code, body) = edgePost(payload)
        if (code in 200..299) {
            val parsed = try { json.decodeFromString<EdgeEmbedResp>(body) } catch (e: IllegalArgumentException) { null }
            parsed?.embeddings?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        throw edgeFailure(code, body)
    }

    /**
     * [BARU, 26 Okt] Debug-only — baca statistik pemakaian AI hari ini dari ai-proxy
     * (action="stats"): berapa kali tiap provider berhasil dipanggil hari ini (gabungan semua
     * device), plus pemakaian+batas device INI sendiri. BUKAN bagian dari alur AI utama — cuma
     * dipakai AiUsageDebugActivity. Numpang edgePost()/edgeMessage() yang sama (termasuk
     * perbaikan bug URL dobel-skema dkk yang sudah ada), bukan bikin koneksi baru dari nol.
     */
    suspend fun fetchUsageStats(): AiUsageStatsResp {
        val payload = json.encodeToString(AiUsageReq(action = "stats", deviceId = deviceId()))
        val (code, body) = edgePost(payload)
        if (code in 200..299) {
            try { return json.decodeFromString<AiUsageStatsResp>(body) } catch (e: IllegalArgumentException) { /* jatuh ke error di bawah */ }
        }
        return AiUsageStatsResp(error = edgeMessage(body) ?: "Gagal mengambil statistik (HTTP $code).")
    }
}
