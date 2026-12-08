package com.ruangkerja.companion.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.editor.core.Block
import com.ruangkerja.companion.editor.controller.BlockManager
import com.ruangkerja.companion.editor.controller.CommandDispatcher
import com.ruangkerja.companion.editor.controller.HistoryManager
import com.ruangkerja.companion.editor.controller.parseBlocks
import com.ruangkerja.companion.editor.controller.blocksToText
import com.ruangkerja.companion.editor.controller.textBlock
import com.ruangkerja.companion.editor.controller.focusedBlockSourceText
import com.ruangkerja.companion.editor.controller.writeAiResultToBlock
import com.ruangkerja.companion.editor.controller.appendImageMarkdownToFocusedBlock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.ruangkerja.companion.ui.assets.*

// [PECAH, 4 Des — audit SOLID SRP, langkah 1] Berkas ini dulu 721 baris. Kini hanya merakit layar editor
// (judul, undo/redo, simpan otomatis, aksi AI, pemilih gambar). Daftar blok pindah ke EditorBlockList.kt,
// toolbar dan penurunan status format ke EditorToolbar.kt. Perilaku tidak berubah.

// ── Model blok — dokumen dipecah jadi urutan blok Teks & Tabel. Tabel SELALU
// tampil sebagai grid asli langsung di alur dokumen. Teks sekarang pakai Compose
// Rich Editor (RichTextState) — WYSIWYG beneran (com.mohamedrejeb.richeditor),
// bukan lagi markdown mentah yang syntax-nya disembunyiin doang secara visual.
//
// GANTI ARSITEKTUR BESAR dari versi sebelumnya — beberapa catatan penting:
// 1. DEPENDENCY BARU wajib ditambahin manual ke build.gradle (nggak ada di zip ini):
//      implementation("com.mohamedrejeb.richeditor:richeditor-compose:1.0.0")
// 2. Tabel TETAP hybrid pakai kode custom (TableGrid di TableEditor.kt) — library-nya nggak
//    punya dukungan tabel bawaan, jadi bagian ini nggak disentuh sama sekali.
// 3. Checklist toolbar masih DIBUANG — nggak ketemu API resmi buat itu di dokumentasi
//    library-nya, dari pada nebak nama method yang mungkin nggak ada. Blockquote ("Kotak
//    Contoh") SEBALIKNYA udah ditambahin lagi di v54 — bukan lewat API library (nggak ada),
//    tapi blok terpisah custom yang nyimpen prefix "> " manual, pola sama kayak tabel.
// 4. Aksi AI sekarang kerja di LEVEL SATU BLOK PENUH (toMarkdown/setMarkdown),
//    bukan lagi bisa pilih sebagian teks doang — soalnya posisi seleksi
//    (state.selection) itu di ruang teks-hasil-render, sedangkan markdown mentah
//    beda panjang karena ada syntax char; nggak ada API confirmed buat translate
//    antara dua ruang itu, jadi disederhanain ke seluruh isi blok biar aman.
// 5. Insert tabel sekarang nambah blok BARU setelah blok yang lagi fokus (bukan
//    motong persis di posisi kursor kayak sebelumnya) — alasan sama kayak no.4.
// 6. Insert gambar nempel di AKHIR blok yang fokus, bukan presisi di kursor.
// 7. Undo/redo BALIK LAGI, tapi sekarang HYBRID CUSTOM (persis kayak tabel) — bukan pakai
//    RichTextState bawaan (state.undo()/state.redo() TIDAK ADA, konfirmasi gagal compile
//    "Unresolved reference" di rc13). Nyimpen snapshot markdown seluruh dokumen sendiri
//    (undoStack/redoStack di dalam Composable), restore-nya lewat parseBlocks ulang. Histori-nya
//    jadi SATU gabungan se-dokumen (bukan per-blok) — lihat blok kode di dekat "liveText".
// 8. Toolbar disatuin jadi SATU baris aja (nggak ada lagi mode "lagi nyeleksi"
//    vs "normal" yang gonta-ganti) — lebih simpel & nggak butuh deteksi seleksi.
//
// GANTI KOMPONEN di v62: dari RichTextEditor (material3) ke BasicRichTextEditor —
// dugaan kuat RichTextEditor punya default background terisi ngikutin konvensi TextField
// Material3 (beda sama OutlinedTextField/BasicTextField yang transparan), itu penyebab
// Kotak Contoh kelihatan kayak kotak terpisah walau nggak ada background eksplisit yang
// ditambahin sendiri. BasicRichTextEditor CONFIRMED ada (kelihatan di riwayat rilis
// library-nya — "Expose BasicRichTextEditor"), tapi:
//   - Path package-nya (com.mohamedrejeb.richeditor.ui.BasicRichTextEditor, tanpa
//     .material3) itu inferensi dari konvensi library, bukan liat langsung di source.
//   - Parameter `placeholder` KEMUNGKINAN nggak ada di versi Basic ini (beda sama
//     BasicTextField Compose yang juga nggak punya placeholder bawaan) — makanya
//     placeholder Block.Text diganti Box overlay manual baca liveText, dan placeholder
//     Block.Quote dibuang aja (udah pre-fill "Contoh: " pas disisipkan, jadi jarang beneran
//     butuh state kosong).
//   - `textStyle` kemungkinan besar tetap ada (BasicTextField Compose juga punya ini).
//
// GANTI BESAR di v65: Heading ("Judul"/"Subjudul") sebelumnya diterapin lewat
// toggleSpanStyle(fontSize=X, fontWeight=Bold) doang — ini CUMA ngebesarin & nebelin teks,
// TANPA penanda semantik apa pun. Efeknya: kelihatan kayak heading pas ngedit, tapi pas
// disimpen (toMarkdown) nggak keluar sebagai "#"/"##", cuma jadi teks tebal biasa — hilang
// pas dibuka lagi di penampil. Ketemu akar & solusinya langsung dari dokumentasi RESMI
// (https://mohamedrejeb.github.io/compose-rich-editor/headings/, bukan tebakan lagi):
// library-nya PUNYA API heading khusus (`HeadingStyle` enum: Normal/H1..H6,
// `state.setHeadingStyle(HeadingStyle.H2)`, `state.currentHeadingStyle`) yang CONFIRMED
// round-trip lossless ke "#"/"##" markdown standar — dokumentasinya bahkan eksplisit bilang
// pendekatan SpanStyle lama itu "breaks the moment a user applies partial formatting",
// persis masalah yang kejadian. Sekarang "Judul" → HeadingStyle.H1, "Subjudul" → H2.
// Block & newId() PINDAH ke editor/core/Block.kt (Fase 1 migrasi arsitektur "jalan tengah" —
// compose-rich-editor TETAP dipakai apa adanya sebagai Layer 1, gak di-fork; Block jadi bagian
// Layer 2 "RKR Editor Engine"). Diimport di atas — bentuk & isi persis sama, murni pindah lokasi.

// isTableRow/isTableSeparator/isQuoteLine/stripQuotePrefix/addQuotePrefix/textBlock/quoteBlock/
// parseBlocks/blocksToText PINDAH ke editor/controller/BlockManager.kt (Fase 1 lanjutan —
// pindahan murni, gak ubah logic). Diimport di atas.

// ── [DIHAPUS, tahap 4 dead-code] Slash command ("/"): enum SlashCommand, commitSlashCommand(),
// SlashCommandMenu, CaretPopupPositionProvider, dan konstanta SLASH_TRIGGER_ID (editor/core/Block.kt).
// Terverifikasi tidak ada pemanggilnya, dan tidak ada satu pun registerTrigger("slash") di kode
// aktif — sejak mesin editor pindah ke EditText native, deteksi "/" memang tidak ada (lihat
// catatan di atas BlockManager.kt), jadi menu ini mustahil muncul. Kalau fitur ini mau dibangun
// ulang, mulai dari deteksi "/" di blok Text native; versi lama (berbasis Trigger RichTextState)
// ada di companion-v2.2.3-20260930.zip. ──

/**
 * Editor materi WYSIWYG — pakai Compose Rich Editor (com.mohamedrejeb.richeditor), lihat
 * catatan lengkap di komentar atas file soal dependency baru & batasan hasil migrasi.
 *
 * Auto-save didebounce 800ms, selalu jalan tanpa toggle, plus ikon Simpan manual di header.
 *
 * @param onClose dipanggil saat user tap panah kembali di header (satu-satunya jalur keluar —
 *        selalu save dulu sebelum nutup).
 * @param onPickImage suspend function yang nyalin gambar terpilih ke storage lokal app dan
 *        balikin path absolut buat disisipkan ke Markdown.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotebookEditor(
    initialTitle: String,
    initialContent: String,
    onSave: (title: String, content: String) -> Unit,
    onClose: () -> Unit,
    onPickImage: suspend (Uri) -> String?,
    onAIAction: (suspend (action: String, text: String) -> String?)? = null,
    modifier: Modifier = Modifier
) {
    var title by remember { mutableStateOf(initialTitle) }
    val blocks = remember { parseBlocks(initialContent).toMutableStateList() }
    // [FIX7] Kalau materi diakhiri Tabel/Kotak Contoh (bukan Teks), tambahin satu Block.Text
    // kosong di akhir — LOKAL di sini doang, parseBlocks() di BlockManager.kt gak disentuh
    // (dipakai di tempat lain juga, gak mau ubah kontraknya). Ini biar SELALU ada Block.Text
    // asli di ujung buat "nyerap" tap di ruang kosong bawah layar lewat .heightIn(min=...)
    // (lihat EditorBlockList) — bukan lewat requestFocus() terprogram yang IME-nya bisa nolak.
    if (blocks.lastOrNull() !is Block.Text) {
        blocks.add(textBlock(""))
    }
    var liveText by remember { mutableStateOf(blocksToText(blocks)) }
    val focusedBlockIndexState = remember { mutableIntStateOf((blocks.size - 1).coerceAtLeast(0)) }
    var focusedBlockIndex by focusedBlockIndexState
    val blockManager = remember { BlockManager(blocks, focusedBlockIndexState) }
    val dispatcher = remember { CommandDispatcher(blockManager) }
    // [FIX5] Token kepisah dari focusedBlockIndex — masalahnya: onFocusBlock (lihat di bawah)
    // dulu cuma `focusedBlockIndex = idx`. Kalau idx-nya SAMA kayak yang lagi kesimpen (kasus
    // paling umum: dokumen isi 1 blok, atau tap-area-kosong nunjuk balik ke blok yang emang
    // udah "focused" secara logika walau IME-nya lagi ketutup manual), Compose nganggep NILAI
    // GAK BERUBAH — apapun yang harusnya bereaksi ke situ (LaunchedEffect(isFocused) di Quote,
    // atau NativeTextField yang baca shouldHaveFocus) gak pernah keulang, keyboard gak pernah
    // nongol lagi. focusRequestSeq SELALU naik tiap ada PERMINTAAN fokus baru (baik dari tap
    // area kosong maupun dari blok lain yang di-tap langsung), dialirin ke EditorBlockList buat
    // dipakai sebagai token pembeda "ini permintaan BARU" di NativeTextField/Quote's effect.
    val focusRequestSeq = remember { mutableIntStateOf(0) }

    var savedTick by remember { mutableStateOf(false) }
    var aiLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val wordCount = remember(liveText) { liveText.trim().let { t -> if (t.isBlank()) 0 else t.split(Regex("\\s+")).size } }
    val charCount = liveText.length

    // ── Undo/redo HYBRID custom — dibangun sendiri di luar library (persis kayak tabel),
    // biar nggak gantung ke API RichTextState yang nggak ketemu buktinya. Nyimpen snapshot
    // markdown SELURUH DOKUMEN (gabungan semua blok, bukan per-blok). Restore-nya parseBlocks
    // ulang dari snapshot itu. Stack bookkeeping-nya di HistoryManager (Fase 3). ──
    val historyManager = remember { HistoryManager() }
    var suppressHistoryPush by remember { mutableStateOf(false) }
    fun restoreSnapshot(snapshot: String) {
        suppressHistoryPush = true
        val fresh = parseBlocks(snapshot)
        // Sebelumnya selalu lompat ke blok TERAKHIR abis undo/redo (makanya kerasa "geser-geser"
        // — posisi baca/scroll ketarik ke bawah tiap kali). Sekarang dipertahanin di INDEX yang
        // sama (di-clamp biar tetep valid), jadi nggak lompat kalau lagi ngedit di tengah dokumen.
        val keepIndex = focusedBlockIndex.coerceIn(0, (fresh.size - 1).coerceAtLeast(0))
        blocks.clear()
        blocks.addAll(fresh)
        focusedBlockIndex = keepIndex
        liveText = snapshot
    }
    fun performUndo() {
        val snap = historyManager.undo() ?: return
        restoreSnapshot(snap)
    }
    fun performRedo() {
        val snap = historyManager.redo() ?: return
        restoreSnapshot(snap)
    }

    fun doSave() = onSave(title, liveText)

    // ── PENTING: sebelumnya pakai derivedStateOf { blocksToText(blocks) } buat ngedeteksi
    // perubahan, TERNYATA nggak ke-trigger pas ngetik di RichTextEditor (undo/redo & auto-save
    // jadi mandek — dilaporkan langsung dari device). Kemungkinan besar RichTextState (state
    // punya library luar) nggak nge-propagate lewat derivedStateOf kalau cuma dibaca via
    // .toMarkdown() dari luar. Diganti total ke POLLING manual tiap 300ms yang baca
    // blocksToText(blocks) langsung — nggak gantung asumsi reactivity Compose ke state
    // punya library lain. wordCount/charCount/auto-save/histori-undo semua dari SATU sumber
    // (liveText, `mutableStateOf<String>` biasa yang dijamin reaktif) di loop ini. ──
    LaunchedEffect(Unit) {
        historyManager.seed(liveText)
        var lastSeen = liveText
        var lastSeenTitle = title
        var stableTicks = 0
        while (true) {
            delay(300)
            val now = blocksToText(blocks)
            liveText = now
            val nowTitle = title
            if (now == lastSeen && nowTitle == lastSeenTitle) {
                stableTicks++
            } else {
                stableTicks = 0
                lastSeen = now
                lastSeenTitle = nowTitle
            }
            if (stableTicks == 2) {
                if (!suppressHistoryPush) historyManager.pushIfChanged(now)
                suppressHistoryPush = false
                doSave()
                savedTick = true
                delay(1000)
                savedTick = false
            }
        }
    }

    // richState/focusedTextBlock/defaultTableRows/insertTableAtCursor/insertQuoteAtCursor/
    // removeTableBlock/removeQuoteBlock PINDAH ke BlockManager (Fase 1) — diakses lewat
    // blockManager.xxx() di bawah, pindahan murni gak ubah logic sama sekali.

    // ── Aksi AI di SELURUH ISI blok yang fokus — dua jalur (Text=NativeTextState/
    // Quote=RichTextState), API baca/tulis teksnya beda nama (.text vs .toMarkdown()).
    // [PECAH, 23 Nov — Kelompok B audit SOLID, item #2] Logic baca-teks-fokus/tulis-balik
    // pindah ke focusedBlockSourceText()/writeAiResultToBlock() (editor/controller/
    // EditorAiImageActions.kt, baru) — di sini TINGGAL wiring Compose (aiLoading/Toast/
    // scope.launch), nol ubahan perilaku. ──
    fun applyAIAction(action: String) {
        if (onAIAction == null || aiLoading) return
        val (focused, source) = focusedBlockSourceText(blockManager) ?: return
        aiLoading = true
        scope.launch {
            // [FIX] Dulu kegagalan AI = hasil null = tidak ada umpan balik sama sekali. Sekarang
            // pesan kegagalannya (koneksi / server / API) tampil lewat Toast.
            var failure: String? = null
            val result = try {
                onAIAction(action, source)
            } catch (e: kotlinx.coroutines.CancellationException) {
                aiLoading = false
                throw e
            } catch (e: Exception) {
                failure = e.message ?: "AI tidak dapat memproses teks ini. Coba lagi."
                null
            }
            aiLoading = false
            if (result.isNullOrBlank()) {
                Toast.makeText(ctx, failure ?: "AI tidak mengembalikan teks. Coba lagi.", Toast.LENGTH_LONG).show()
            } else {
                writeAiResultToBlock(focused, result)
            }
        }
    }

    // [PECAH, 23 Nov — sama seperti applyAIAction di atas] Logic sisip-gambar pindah ke
    // appendImageMarkdownToFocusedBlock() (file yang sama) — nol ubahan perilaku.
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = onPickImage(uri)
                if (path != null) {
                    appendImageMarkdownToFocusedBlock(blockManager, path)
                }
            }
        }
    }

    // ── PENTING (v84, fix cursor/seleksi berat): dua callback ini di-`remember` EKSPLISIT
    // (bukan lambda inline biasa) supaya referensinya STABIL lintas recomposition — biar
    // EditorBlockList(...) di bawah bisa di-SKIP Compose pas cuma status toolbar yang berubah
    // (currentSpanStyle/currentHeadingStyle/dst, baca di bawah). Kalau lambda-nya dibiarin
    // dibikin ulang tiap recomposition, EditorBlockList bakal keanggep "parameternya beda"
    // tiap kali walau isinya sama persis — parameter lain (blocks/blockManager) SUDAH stabil
    // dengan sendirinya (SnapshotStateList & class biasa yang di-remember sekali), cuma dua
    // lambda closure ini yang butuh dijamin manual. ──
    val onFocusBlock = remember { { idx: Int -> focusedBlockIndex = idx; focusRequestSeq.intValue += 1 } }

    Column(modifier.fillMaxSize().background(AppBg).windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom).union(WindowInsets.ime))) {
        // ── Header: AppHeader yang sama kayak semua layar lain. Judulnya SEKARANG ikut judul
        // materi yang lagi diketik (live), bukan label generik "Editor Materi" lagi — jadi
        // header nunjukin materi APA yang lagi dibuka, bukan sekadar nama layarnya. Fallback
        // "Tanpa Judul" pas masih kosong (dokumen baru), niru pola umum app catatan lain.
        // Undo/Redo balik lagi di sini, sekarang manggil performUndo/performRedo custom
        // (lihat catatan di atas file) — bukan lagi state.undo()/redo() yang nggak ada. ──
        // ── Header: AppHeader yang sama kayak semua layar lain. Judul SEKARANG diketik
        // LANGSUNG di sini (titleContent) — field besar terpisah yang dulu ada di badan
        // halaman (di bawah toolbar) UDAH DIBUANG, ini satu-satunya tempat edit judul.
        // Style disamain kayak Text() default AppHeader (18sp SemiBold) biar konsisten sama
        // header layar lain, bukan sebesar 21sp/Bold yang dulu (itu ukuran buat konteks
        // badan halaman, kegedean buat baris header yang sempit). ──
        AppHeader(
            title = title.ifBlank { "Tanpa Judul" },
            onBack = { doSave(); onClose() },
            titleContent = {
                BasicTextField(
                    value = title, onValueChange = { v -> title = v },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(color = AppText, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
                    cursorBrush = SolidColor(AppAccent), singleLine = true,
                    decorationBox = { inner ->
                        if (title.isEmpty()) Text("Tanpa Judul", color = AppTextDim, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                        inner()
                    }
                )
            }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = { performUndo() }, enabled = historyManager.canUndo, modifier = Modifier.size(30.dp)) {
                    Icon(RkrIcon.Undo.vector(), "Urungkan", tint = if (historyManager.canUndo) AppTextMuted else AppTextDim, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { performRedo() }, enabled = historyManager.canRedo, modifier = Modifier.size(30.dp)) {
                    Icon(RkrIcon.Redo.vector(), "Ulangi", tint = if (historyManager.canRedo) AppTextMuted else AppTextDim, modifier = Modifier.size(16.dp))
                }
                Box(Modifier.width(1.dp).height(18.dp).background(AppBorder))
                IconButton(onClick = { doSave(); Toast.makeText(ctx, "Tersimpan", Toast.LENGTH_SHORT).show() }, modifier = Modifier.size(30.dp)) {
                    Icon(RkrIcon.Save.vector(), "Simpan", tint = AppAccent, modifier = Modifier.size(17.dp))
                }
            }
        }

        // ── Toolbar format. Status format diturunkan di sini (dibaca LANGSUNG tiap recomposition,
        // lihat toolbarFormatStateOf di EditorToolbar.kt) dan digambar oleh EditorToolbar. [PECAH, 4 Des — SRP] ──
        val runAiMenuAction: (String) -> Unit = { action -> applyAIAction(action) }
        EditorToolbar(
            format = toolbarFormatStateOf(blockManager.focusedBlock()),
            onCommand = { command -> dispatcher.dispatch(command) },
            onPickImage = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onAiAction = if (onAIAction != null) runAiMenuAction else null
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppBorder))

        // ── Konten — nggak pakai card lagi, langsung nempel di background halaman ──
        Column(Modifier.weight(1f).fillMaxWidth()) {
            // ── v84: loop blok DIPINDAH ke composable terpisah EditorBlockList (berkas EditorBlockList.kt, bukan di
            // sini) — lihat komentar panjang di deket onFocusBlock/onCommitSlash di
            // atas buat alasannya. Parameter di bawah ini SENGAJA cuma yang beneran dibutuhin
            // isinya (bukan seluruh state NotebookEditor), biar Compose bisa nge-skip manggil
            // ulang seluruh isi EditorBlockList pas activeState.currentSpanStyle/dst di toolbar
            // (bawah dikit dari sini, atas file) berubah tiap drag seleksi. ──
            EditorBlockList(
                blocks = blocks,
                focusedBlockIndex = focusedBlockIndex,
                onFocusBlock = onFocusBlock,
                focusRequestSeq = focusRequestSeq.intValue,
                blockManager = blockManager,
                liveText = liveText,
                aiLoading = aiLoading,
                savedTick = savedTick,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(AppBorder))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$wordCount kata", color = AppTextMuted, fontSize = 10.5.sp)
                Text("$charCount karakter", color = AppTextMuted, fontSize = 10.5.sp)
            }
        }
    }
}
