# Patch ai-proxy v58 — thinking tokens vs maxOutputTokens (29 Nov 2026)

Sumber audit: ai-proxy v57 live (25 file, dibaca lewat MCP Supabase, proyek RKR `[DIREDAKSI]`).

## Masalah
- Di Gemini 3, thinking tokens ikut dihitung dalam `generationConfig.maxOutputTokens` (dokumentasi thinking Google dan thread resmi discuss.ai.google.dev "Gemini 3.8 Flash HIGH: does maxOutputTokens include thinking tokens?"). Thread itu juga melaporkan jatah ini kadang terlampaui (soft cap) dan finishReason tidak selalu bisa diandalkan.
- Server (`providers/gemini.ts`, jalur JSON `callGemini` dan stream `callGeminiStream`) mengirim `maxOutputTokens = maxTokens` mentah. Klien Diskusi mengirim 1500 (`AiEngine.chatStream` → `proxyClient.chatStream(..., 1500, level)`).
- Akibat: level HIGH, dan juga mode Default (Gemini 3 berpikir secara bawaan), bisa menghabiskan jatah untuk berpikir. Jalur stream lalu melempar `output-truncated` (finishReason MAX_TOKENS) atau `empty-stream` (nol karakter) di `streaming/sse.ts`, dan request jatuh ke provider cadangan (Groq). Pemilih thinking jadi tidak berguna dan kuota Gemini terbuang.

## Perubahan (hanya `providers/gemini.ts` + `CHANGELOG.ts`)
- `outputBudgetFor(model, maxTokens, level)`: untuk model `gemini-3*` jatah = maxTokens + ruang berpikir (MINIMAL +512, LOW +2048, MEDIUM +4096, HIGH +8192; level kosong dihitung HIGH), maksimum 16384. Model non-gemini-3 tidak berubah.
- Dipakai di kedua jalur (JSON dan stream) saat membangun `attemptBody`; berlaku juga saat thinkingConfig ditolak (retry tanpa thinking).
- Log: `PROVIDER_ATTEMPT_START` mencatat `max_output`; `PROVIDER_SUCCEEDED` (JSON) mencatat `thought_tokens`.
- Panjang jawaban yang tampil tetap diatur system prompt, bukan lagi oleh batas ini.

## Cara pasang
Dashboard Supabase > Edge Functions > ai-proxy: timpa `providers/gemini.ts` dan `CHANGELOG.ts` dengan isi dari zip `ai-proxy-v58-patch.zip`, deploy. Deploy lewat MCP tidak dicoba karena payload 25 file terlalu besar (sama seperti v57). Syntax dicek dengan node (strip-types); belum dijalankan di Deno.

## Cara verifikasi setelah pasang
Kirim pesan Diskusi dengan level HIGH, lalu cek log: `max_output` ~9692 untuk pesan Diskusi, bukan 1500, dan jawaban tidak lagi jatuh ke Groq (cari `output-truncated` / `empty-stream` / `gemini-exhausted` di log).

## Belum diubah
- Klien masih mengirim 1500 untuk Diskusi (cukup, karena server menambah ruang).
- `sse.ts` masih menganggap `MAX_TOKENS` sebagai kegagalan walau sudah ada teks; dibiarkan agar perilaku failover tidak berubah.
