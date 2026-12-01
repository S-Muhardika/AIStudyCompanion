# Audit langkah 2 — pecah `network/GeminiService.kt` (28 Nov 2026)

Lanjutan `audit-penamaan-struktur-27nov2026.md`. Audit detail sebelum pemecahan, plus hasil yang dikirim sebagai companion-v2.2.69. Dasar: seluruh 735 baris `GeminiService.kt`, `AiEngine.kt`, `GeminiKeyModelRotation.kt`, `AiErrors.kt`, semua pemanggil, dan source edge function `ai-proxy` v56 yang live (dibaca langsung dari Supabase, 27 Nov).

## 1. Isi file: dua tanggung jawab dalam satu kelas

| Bagian | Baris | Milik |
|---|---|---|
| DTO Gemini asli (`GeminiReq`, `GConfig`, `GEmbed*`, …) | 28–64 | Gemini langsung |
| DTO ai-proxy (`EdgeChat*`, `EdgeEmbed*`) dan statistik (`AiUsage*`, `ProviderUsage`, …) | 65–141 | ai-proxy |
| `deviceId()`, `supabaseBaseUrl()`, `edgeUrl`, `edgePost`, `edgeMessage`, `edgeFailure`, `callEdgeProxy`, `callEdgeProxyStream`, `parseSseEvent`, `embedViaEdgeProxy`, `fetchUsageStats` | 186–560 | ai-proxy |
| `call()`, `embed()`, `thinkingConfigFor`, `geminiError` | 562–735 | Gemini langsung |
| Rotasi key/model | sudah di `GeminiKeyModelRotation` (22 Nov) | Gemini langsung |

Sekitar 60% file adalah klien ai-proxy, yaitu jalur default semua pengguna (10 provider di server). Nama "Gemini" menyesatkan.

## 2. Temuan

1. **Alasan penundaan 22 Nov tidak benar.** KDoc 22 Nov bilang pemisahan ditunda karena `edgeFailure()`/`geminiError()` "dipakai silang". Dicek per pemanggil: `edgeFailure` hanya dipakai jalur ai-proxy (callEdgeProxy, stream, embed), `geminiError` hanya jalur Gemini langsung (call, embed). Tidak ada pemakaian silang, jadi pemecahan bersih.
2. **Keputusan routing tersembunyi di dalam kelas.** `call()` dan `embed()` mengecek `currentKey().isBlank()` lalu lari ke ai-proxy; `chatStream()` mengecek lalu jatuh ke `call()`. Kelas Gemini jadi tahu tentang proxy dan sebaliknya. Pemanggil (`AiEngine`) tidak bisa tahu jalur mana yang dipakai.
3. **Kode ganda.** Cek konfigurasi, cek login, teks pesan login-wajib, dan pembuatan Request ditulis dua kali (`edgePost` dan `callEdgeProxyStream`, disalin sengaja). Teks pesan bisa diam-diam berbeda.
4. **Klien OkHttp dibuat per instance.** `backendFor()` membuat `GeminiService` baru tiap panggilan BYOK, jadi klien dan connection pool baru tiap kali.
5. **Layar debug membuat instance Gemini** (`GeminiService(context).fetchUsageStats()`) hanya untuk menjangkau proxy.
6. **Pref lama `gemini_api_key`.** Kalau masih terisi, jalur default (bukan hanya BYOK Lanjutan) langsung ke Gemini, walaupun saklar Fitur Lanjutan mati (`customConfig()` null tapi `allKeys` membaca pref). `clearCustomConfig()` menghapus pref itu, tetapi mematikan saklar tidak. Perilaku ini dipertahankan persis di v2.2.69 (routing lewat `hasKey`); tidak diubah karena di luar lingkup refactor. **SELESAI di v2.2.71 (29 Nov)** — lihat §6.
7. **Kontrak server, dicocokkan ke source live v56:** payload `action` (`chat`/`embed`/`stats`), `system`, `messages`, `maxTokens`, `feature`, `deviceId`, `stream`, `texts`, `taskType` cocok dengan DTO klien. Event SSE `status/delta/reset/done/error/ping` cocok dengan `parseSseEvent`. Respons `{text}`, `{embeddings}`, `{error}` cocok. Auth wajib untuk semua action (termasuk stats), cocok dengan cek login klien.
8. **`thinkingLevel` diabaikan server.** Klien mengirim field itu, tetapi `index.ts` tidak membacanya dan provider `gemini.ts` tidak punya thinking config (kata "thinking" hanya muncul sebagai komentar di `feature-priority.ts`). Jadi pemilih level thinking di Diskusi tidak berefek pada jalur default (ai-proxy); hanya berefek pada BYOK Gemini 3+. Keputusan William (28 Nov): patch server. **Patch v57 sudah ditulis dan lulus tes lokal, belum ter-deploy** — lihat §6.
9. **Test:** tidak ada test yang menyentuh kelas-kelas ini (hanya `LocalStorageTest`, `ChunkRetrievalTest`). Verifikasi hanya lewat build dan tes manual.

## 3. Rancangan dan hasil (v2.2.69)

- `network/AiProxyClient.kt` — `class AiProxyClient(context) : PromptedAiBackend()`: DTO edge + statistik, `deviceId` (pref `app_prefs` / `ai_device_id` tidak berubah), `buildRequest()` tunggal, `edgePost`, `edgeMessage`, `edgeFailure`, `complete`, `chatStream` (callbackFlow SSE), `parseSseEvent`, `embed`, `fetchUsageStats`.
- `network/GeminiDirectBackend.kt` — `class GeminiDirectBackend(context, overrideKey) : PromptedAiBackend()`: DTO Gemini, `call()`, `embed()`, `thinkingConfigFor`, `geminiError`, `chatStream` (dibungkus satu pancar), `hasKey`. (Diubah di v2.2.71: konstruktor `GeminiDirectBackend(apiKey)`, `hasKey` dihapus.)
- `network/AiHttpClient.kt` — satu `OkHttpClient` bersama, timeout 30/75/90 detik (sama).
- `AiEngine`: `defaultBackend()` = `legacyGemini` kalau `hasKey`, selain itu `proxyClient`. `chatStream()` dan `embed()` memakai aturan yang sama. (Diubah di v2.2.71: selalu `proxyClient`.)
- `AiUsageDebugActivity` memakai `AiProxyClient`.
- `GeminiService.kt` dikosongkan (hapus manual). Komentar yang menyebut `GeminiService` di 12 file disesuaikan.
- Satu perbedaan disengaja: `GeminiDirectBackend` tanpa key melempar `AiException(CONFIG)` alih-alih lari ke ai-proxy; lewat `AiEngine` tidak pernah terpanggil.

## 4. Risiko dan verifikasi

- Tidak dikompilasi di sini (tanpa Android SDK). Pengecekan statis: tidak ada simbol Gemini yang bocor ke `AiProxyClient` dan sebaliknya; semua nama pemanggil (`AiEngine`, `AiUsageDebugActivity`) cocok dengan deklarasi baru.
- Risiko terbesar: salah routing jalur default. Tes di `docs/PANDUAN_PASANG_DAN_TES.md` v2.2.69 mencakup streaming, non-streaming, embed, logout, layar debug, dan BYOK.

## 5. Sisa urutan

3. `JinaExtractor` di belakang interface (opsional, condong dilewati). 4. Pindah MindMap ke paket `mindmap/`. Pecah `AppViewModel`: Tugas (v2.2.70, selesai), Jadwal (v2.2.72).

## 6. Tindak lanjut (29 Nov 2026)

**Temuan #6 — saklar mati tapi key pribadi tetap dipakai (v2.2.71).** Keputusan William: saklar mati = selalu pakai default RKR walau form API terisi.
- `AiEngine`: jalur `legacyGemini` dan `hasKey` dihapus; `defaultBackend()` selalu `proxyClient`. `chatStream()` default selalu ke proxy.
- `GeminiDirectBackend(apiKey)` dan `GeminiKeyModelRotation(rawKeys)` tidak lagi membaca SharedPreferences; key hanya dari konfigurasi BYOK (saklar aktif). Beberapa key dipisah koma tetap dirotasi (format pref lama).
- `embed()`: langsung ke Gemini hanya kalau saklar aktif dan provider Gemini; selain itu ai-proxy. (Dulu penentunya pref lama. Pengguna lama yang pref-nya dimigrasi tetap langsung ke Gemini selama saklar hidup.)
- `AiSettingsStore` tidak diubah: pref `gemini_api_key` tetap dimigrasi ke konfigurasi BYOK dan tidak dihapus saat saklar dimatikan; saklar yang belum pernah diatur tetap default-hidup kalau ada key tersimpan (supaya pengguna lama tidak tiba-tiba pindah ke AI bawaan).

**Temuan #8 — patch server `ai-proxy` v57 (belum ter-deploy).**
- Perubahan: `providers/gemini.ts` (normalisasi level `MINIMAL/LOW/MEDIUM/HIGH`, `thinkingConfig` hanya untuk model `gemini-3*`, kalau HTTP 400 diulang sekali tanpa thinking), `providers/registry.ts` dan `index.ts` (meneruskan level, log `thinking=`), `CHANGELOG.ts`.
- Tes lokal: 16 tes mock lulus (tanpa level body tidak berubah; 400 → retry sekali tanpa thinking; stream dan non-stream); `tsc` tidak menambah error baru dibanding v56.
- Deploy tertahan: `deploy_edge_function` via MCP butuh seluruh 25 file (±134 KB) dalam satu panggilan dan terpotong batas output; sandbox tidak punya Supabase CLI/token. Production tetap v56. Diserahkan ke William lewat `ai-proxy-v57.patch` dan `ai-proxy-v57-source.zip` (pasang di dashboard Supabase atau CLI). Rollback = deploy ulang v56.
- Catatan terbuka: token thinking dihitung ke `maxOutputTokens`; level HIGH dengan batas 1500 token bisa menghasilkan jawaban terpotong/kosong. Belum ditangani.
