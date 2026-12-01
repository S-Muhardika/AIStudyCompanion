# Audit Jina / Impor dari URL (29 Nov 2026) — dasar zip v2.2.82

Permintaan William: perbaiki Jina sebisanya; hasil sekarang kurang bagus dan pemakaian Jina kemungkinan membesar.
Batasan: Jina tidak bisa dipanggil dari sandbox (proxy memblokir r.jina.ai, HTTP 403), jadi kualitas hasil TIDAK diuji langsung. Perbaikan berdasar kode + README resmi jina-ai/reader.

## Alur sebelumnya
TabMateri → AppViewModel.importFromUrl → MaterialController.importFromUrl → `JinaExtractor.extract(url)` (object, panggilan langsung) → `MarkdownStructureCleaner.clean(raw, sourceUrl)` → `addMaterial(chId, cleaned)` (judul selalu kosong).

## Temuan
1. Permintaan selalu anonim, tanpa API key: README Jina menyebut trafik anonim paling agresif dibatasi lajunya. Tidak ada retry, jadi satu 429/5xx langsung gagal.
2. `resp` tidak ditutup pada jalur HTTP error (kebocoran koneksi OkHttp). Hanya jalur sukses yang menutup lewat `body.string()`.
3. Pesan error mentah ("Gagal mengambil konten (HTTP 429)" atau pesan IOException teknis); offline dan timeout tidak dibedakan.
4. Judul halaman ("Title:" di header Jina) dibuang; materi hasil impor selalu tanpa judul.
5. Gambar Markdown (`![..](url)`) ikut ke teks materi dan potongan RAG (header `X-Retain-Images` tidak dipakai; default Jina = semua gambar dipertahankan).
6. Tautan tanpa teks (`[](url)`, ikon/logo) lolos dari pembersih; baris kosong berisi spasi lolos dari pelipatan (trimEnd dijalankan SETELAH replace `\n{3,}`).
7. Jina bisa membalas 200 dengan header "Warning: Target URL returned error ..." dan isi kosong; dulu jadi "Konten terlalu pendek" yang menyesatkan.
8. Hasil pembersihan kosong tetap disimpan sebagai materi kosong.
9. Struktur: pemakai bergantung langsung ke `object JinaExtractor` (DIP/OCP).

## Yang diubah (v2.2.82)
- `network/WebContentExtractor.kt` baru: `interface WebContentExtractor { suspend fun extract(url): ExtractedPage }`, `ExtractedPage(title, content)`.
- `JinaExtractor` jadi `class` di balik interface; API key opsional (header Authorization Bearer) dibaca lewat lambda tiap permintaan; retry 2x (429/5xx/IOException) dengan jeda dan Retry-After; `use {}` di semua jalur; pesan error Indonesia spesifik; judul diparse; `X-Retain-Images: none`.
- API key disimpan di `AiSettingsStore.jinaApiKey` (didelegasikan lewat `AiEngine.jinaApiKey`), kolom baru di Pengaturan > Lanjutan > "Pengambilan Konten Web". Hanya dipakai saat Fitur Lanjutan aktif.
- `MarkdownStructureCleaner`: buang gambar dan tautan kosong; urutan trimEnd/lipat baris kosong dibalik.
- `MaterialController`: menerima `WebContentExtractor`, memakai judul halaman, menolak hasil kosong.
- Bonus: fix `DiskusiController.sendChat` (pesan error ke thread yang dipakai giliran itu).

## Belum dikerjakan / opsi lanjutan
- Kualitas riil belum terukur: perlu William coba beberapa URL nyata dan laporkan yang masih jelek (situs + gejalanya) supaya aturan per-domain di `applyDomainRules` bisa ditambah.
- Jalur lewat server (key Jina di ai-proxy sebagai rahasia, seperti provider AI lain) supaya semua pengguna dapat kuota berkey tanpa mengisi sendiri; butuh patch + deploy manual server oleh William.
- Rantai pengekstrak (fallback ke layanan lain kalau Jina gagal) — kini cukup bikin implementasi baru `WebContentExtractor`.
- Header Jina lain yang tersedia (belum dipakai): `x-target-selector`, `x-remove-selector` (tidak terdokumentasi di README yang dibaca), `x-engine` (browser/curl/auto), `x-timeout`, `x-no-cache`, `x-retain-links`, `x-markdown-chunking`, `x-preset`, `x-with-generated-alt`.
