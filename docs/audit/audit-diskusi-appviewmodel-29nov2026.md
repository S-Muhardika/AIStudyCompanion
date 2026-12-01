# Audit domain Diskusi di AppViewModel (29 Nov 2026) — dasar zip v2.2.81

Sumber: AppViewModel.kt v2.2.80 (778 baris). Hasil: `viewmodel/DiskusiController.kt` (300 baris), AppViewModel → 536 baris.

## Isi domain yang dipindah
- State: `chatThreads` (flatMapLatest dari bab aktif), `_activeThreadId`/`activeThreadId`, `chat` (flatMapLatest dari thread aktif), `_chatLoading`/`chatLoading`, `_chatThinkingLevel`/`chatThinkingLevel`, `chatJob`.
- Fungsi: `setChatThinkingLevel`, `selectChatThread`, `newChatThread`, `deleteChatThread`, `cancelChat`, `sendChat` (lazy-create thread, filter riwayat status COMPLETED, streaming + checkpoint, cabang CancellationException dengan NonCancellable, cabang Exception), `buildRagContext` (private).
- Top-level: `SIMPLE_CHAT_PATTERNS` (private) dan `isSimpleChatTurn` (internal). Tidak ada pemakai di luar sendChat, dan tidak ada tes yang menyentuhnya (hasil grep seluruh `app/src`).

## Kopling yang dipetakan
1. `_chId`: alias read-only ke `chapterDetail.chapterId`. Dioper ke konstruktor sebagai `activeChapterId`.
2. `selectChapter()` menulis `_activeThreadId = repo.chatThreadsOnce(id).firstOrNull()?.id` di dalam launch, setelah `flashcardController.load(id)`. Diganti `diskusiController.openLatestThread(id)` (suspend, isi sama persis, posisi sama).
3. `clearTransientState()` menulis `_activeThreadId = null` sinkron. Diganti `diskusiController.resetActiveThread()`.
4. Level thinking: disimpan di `ai.chatThinkingLevel` (AiEngine → AiSettingsStore). Controller menerima `ai`, nilai awal diambil dari situ.
5. RAG: memakai `repo.chunksForChapter`, `ai.embed`, `topKSimilar` (rag/ChunkRetrieval.kt, internal, paket yang sama modulnya). Tidak butuh MaterialController.
6. UI: TabDiskusi.kt hanya memakai delegasi publik di AppViewModel (chat, chatLoading, chatThreads, activeThreadId, chatThinkingLevel, newChatThread, selectChatThread, deleteChatThread, setChatThinkingLevel, cancelChat, sendChat). Nol perubahan UI.

## Perubahan mekanis (diverifikasi lewat diff terhadap v2.2.80)
Hanya empat baris yang berbeda dari kode asli: `_chId` → `activeChapterId`, dan `viewModelScope` → `scope` (empat tempat). Komentar sejarah 13-15 Nov ikut pindah utuh.

## Pelajaran build yang dicek
- Init-order (v2.2.63): `diskusiController` dideklarasikan setelah `_chId` dan sebelum properti delegasi `chatThreads`/`chat`; controller tanpa blok init.
- `@OptIn(ExperimentalCoroutinesApi)` pindah ke DiskusiController; dihapus dari AppViewModel (tidak ada flatMapLatest tersisa).
- Tidak ada argumen bernama pada parameter bertipe fungsi; semua delegasi memakai argumen posisi.
- Visibilitas: controller `internal`, tipe yang dibuka ke luar (ChatThread, ChatMsg, StateFlow) publik; `diskusiController` private di AppViewModel.
- Import yang tidak terpakai lagi di AppViewModel dibuang (ChatStreamEvent, topKSimilar, markdownToPlainPreview, CancellationException, ExperimentalCoroutinesApi, Job, NonCancellable, withContext); `kotlinx.coroutines.CancellationException` di blok init tetap memakai nama lengkap.
- Cek balance kurung/brace (tokenizer-aware) lolos di kedua file. Ini BUKAN bukti bebas error compile.

## Temuan laten (tidak diubah, murni potong-tempel)
- Cabang `catch (e: Exception)` di sendChat, kalau pesan asisten belum sempat dibuat, memakai `_activeThreadId.value` (bukan `threadId` lokal). Kalau user pindah thread persis di jendela itu, pesan error bisa masuk ke thread lain. Sangat jarang; perbaikannya satu baris kalau William mau.
- Komentar di TabDiskusi.kt, Entities.kt, AiEngine.kt, AiProxyClient.kt masih menyebut `AppViewModel.sendChat`; masih benar sebagai pintu depan, hanya implementasinya sekarang di DiskusiController.

## Sisa pekerjaan setelah v2.2.81
- Sengaja tidak dipecah: Lanjutkan, Favorit, data draft kecil.
- Opsional: langkah 3 (JinaExtractor di balik interface, condong skip), langkah 4 (MindMap* ke paket `mindmap/`, paling akhir).
- Keputusan terbuka: cakupan ekspor global, thinking tokens vs maxOutputTokens di ai-proxy.
- William masih harus menghapus manual `network/GeminiService.kt` (stub kosong).
