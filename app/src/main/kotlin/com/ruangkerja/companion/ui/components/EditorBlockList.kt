package com.ruangkerja.companion.ui.components

import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import com.ruangkerja.companion.editor.controller.BlockManager
import com.ruangkerja.companion.editor.core.Block
import com.ruangkerja.companion.editor.core.BlockId
import com.ruangkerja.companion.ui.theme.*
import kotlinx.coroutines.delay
import com.ruangkerja.companion.ui.assets.*

// [PECAH, 4 Des — audit SOLID SRP, langkah 1] Dipindah apa adanya dari NotebookEditor.kt (dulu private
// di berkas itu; kini internal karena beda berkas). Isi dan komentar tidak diubah; hanya modifier
// `private` menjadi `internal`. Tanggung jawab berkas ini: menggambar daftar blok (Teks/Kotak Contoh/Tabel),
// area ketuk kosong, dan pil status simpan/AI.

// ── EditorBlockList (BARU v84) — seluruh loop render blok (Teks/Quote/Tabel) + tap-catcher
// area kosong + status auto-save floating, DIPISAH dari NotebookEditor buat fix "cursor/
// seleksi berat pas drag". AKAR MASALAH yang ketemu: di NotebookEditor, baris baca
// activeState.currentSpanStyle/currentHeadingStyle/isUnorderedList/dst (buat nyalain tombol
// toolbar sesuai posisi kursor) ada di SCOPE COMPOSABLE YANG SAMA kayak seluruh loop blok ini
// — dan properti-properti itu BERUBAH TIAP FRAME pas nge-drag seleksi (bukan cuma pas ganti
// blok). Karena gak ada BATAS composable antara pembacaan itu sama loop blok, Compose kepaksa
// nyusurin ULANG SELURUH isi loop (walau isi tiap blok akhirnya di-skip individual) tiap kali
// itu kejadian — biayanya numpuk sebanding jumlah blok di dokumen, jalan di TIAP FRAME drag.
// Motong jadi composable terpisah kayak di bawah ini bikin Compose bisa SKIP manggil ulang
// SELURUH function ini kalau parameter-nya (blocks/focusedBlockIndex/liveText/dst) gak
// beneran berubah — toolbar di NotebookEditor tetep recompose tiap drag (WAJAR, dia emang
// harus nampilin status format live), tapi EditorBlockList di bawah TIDAK IKUT KETARIK lagi.
//
// PARAMETER PENTING: onFocusBlock & onCommitSlash HARUS lambda yang di-`remember` stabil dari
// pemanggil (lihat NotebookEditor) — bukan lambda inline biasa, soalnya lambda baru tiap
// recomposition bikin Compose ngira parameter-nya "beda" walau isinya sama, yang balikin lagi
// masalah yang mau difix. `blocks` (SnapshotStateList) & `blockManager` (class biasa yang
// di-remember sekali di NotebookEditor) udah stabil dengan sendirinya, gak perlu perlakuan
// khusus.
//
// key(block.id) di tiap iterasi: identitas eksplisit per blok (BUKAN cuma posisi index) buat
// Compose — biar insert/hapus blok di tengah dokumen (Tabel/Kotak Contoh) gak bikin state
// blok-blok SETELAHNYA (FocusRequester/BringIntoViewRequester yang udah di-remember(block.id))
// ketuker slot-nya. Sejalan sama pola remember(block.id) yang emang udah dipake dari awal,
// cuma sekarang ditegasin di level composable-nya juga.
//
// CATATAN JUJUR: fix ini ngilangin biaya "nyusurin semua blok tiap frame drag" di LEVEL APP.
// KALAU habis ini di-test di HP masih kerasa berat, itu artinya sisa bebannya emang dari
// DALEM BasicRichTextEditor sendiri (kerja internal library ngitung ulang layout/annotated
// string tiap event seleksi, di LUAR kendali kode kita) — baru di titik itu opsi (a) balik ke
// markdown-mentah+preview jadi relevan lagi. Coba fix ini dulu sebelum mikir opsi (a). ──
@Composable
internal fun EditorBlockList(
    blocks: SnapshotStateList<Block>,
    focusedBlockIndex: Int,
    onFocusBlock: (Int) -> Unit,
    focusRequestSeq: Int,
    blockManager: BlockManager,
    liveText: String,
    aiLoading: Boolean,
    savedTick: Boolean,
    modifier: Modifier = Modifier
) {
    // [FIX8] Box -> BoxWithConstraints — maxHeight dari sini dipakai buat tinggi minimum blok
    // Teks TERAKHIR di bawah (gantiin angka tebakan 400dp yang kebukti nyisain "zona mati" di
    // draft/materi yang isinya dikit — user ngirim tangkapan layar nunjukin persis batasnya).
    BoxWithConstraints(modifier) {
        // [FIX9] Ditangkep ke val biasa DI SINI — BoxWithConstraintsScope.maxHeight ke-blok
        // Kotlin (@LayoutScopeMarker) kalau diakses implisit dari DALAM scope lain (ColumnScope
        // dari Column{} di bawah). Val Dp biasa gak punya masalah itu.
        val availableHeight = maxHeight
        val contentScroll = rememberScrollState()
        // [FIX5] Buat blok Quote (BasicRichTextEditor, Compose murni — beda dari Block.Text yang
        // native EditText di atas) — requestFocus() doang gak jamin IME kebuka LAGI kalau View
        // ini UDAH "focused" dari sebelumnya (IME ditutup manual gak ngilangin fokus Compose-nya
        // juga). Diminta muncul eksplisit lewat keyboardController.show() sekalian.
        val keyboardController = LocalSoftwareKeyboardController.current
        val view = LocalView.current
        // ── Tap di area KOSONG (di bawah/sekitar konten, gak kena blok mana pun) =
        // fokus ke blok teks TERAKHIR, kursor ke UJUNG teksnya — niru "klik di bawah
        // baris terakhir" ala Word, biar gak harus presisi nge-tap pas di teksnya.
        // DI BELAKANG (Z-order sebelum) Column konten — tap yang KENA blok asli tetap
        // ditangani blok itu sendiri duluan (blok di depan/atas selalu menang), ini
        // cuma nadah tap yang "tembus" karena gak ada apa-apa di posisi itu. ──
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                val idx = blockManager.lastTextBlockIndex() ?: return@clickable
                when (val b = blocks.getOrNull(idx)) {
                    is Block.Text -> { val end = b.nativeState.text.length; b.nativeState.applyStyled(b.nativeState.text, b.nativeState.inlineStyles, end, end) }
                    is Block.Quote -> b.state.selection = TextRange(b.state.annotatedString.text.length)
                    else -> {}
                }
                onFocusBlock(idx)
            }
        )
        Column(Modifier.fillMaxSize().verticalScroll(contentScroll).padding(horizontal = 8.dp)) {
            // Hardening key(block.id) — SARAN AUDIT: id di-generate UUID lewat newId()/textBlock()/
            // quoteBlock() di BlockManager, jadi HARUSNYA selalu unik — tapi itu cuma dijaga lewat
            // DISIPLIN di semua call site pembuatan Block, bukan jaminan struktural. key() Compose
            // MEWAJIBKAN key unik antar-saudara di scope yang sama; kalau suatu saat ada jalur baru
            // yang somehow ngasih id yang udah kepake (mis. undo/redo restore snapshot lama, fitur
            // duplicate-block, atau nanti pull dari sync cloud yang bawa id yang udah ada di lokal),
            // Compose CRASH KERAS ("Key ... was already used"), bukan cuma glitch kecil.
            // Guard ini: kalau ketemu id yang somehow udah muncul sebelumnya di render PASS ini,
            // block yang duplikat jatuh ke key gabungan sama index (kehilangan continuity state-nya
            // doang, mis. posisi fokus/scroll blok itu) alih-alih bikin SELURUH layar crash. Jalur
            // normal (id selalu unik, kondisi hari ini) sama sekali gak kepengaruh — tetep key murni
            // block.id kayak sebelumnya.
            val seenBlockIds = HashSet<BlockId>()
            blocks.forEachIndexed { idx, block ->
                val keyValue: Any = if (seenBlockIds.add(block.id)) block.id else "${block.id.value}#dup$idx"
                key(keyValue) {
                    when (block) {
                        is Block.Text -> {
                            val bringIntoView = remember(block.id) { BringIntoViewRequester() }
                            val isFocused = focusedBlockIndex == idx
                            LaunchedEffect(isFocused) {
                                if (isFocused) {
                                    delay(50)
                                    bringIntoView.bringIntoView()
                                }
                            }
                            // BasicRichTextEditor DIGANTI NativeTextField (v90, mesin EditText native
                            // — lihat NativeTextField.kt) — placeholder-nya masih pola sama, dicek dari
                            // liveText yang confirmed reaktif, bukan baca state langsung.
                            Box(Modifier.fillMaxWidth()) {
                                if (liveText.isBlank() && blocks.size == 1) {
                                    Text("Mulai tulis di sini…", color = AppTextDim, fontSize = 12.sp)
                                }
                                NativeTextField(
                                    state = block.nativeState,
                                    // [FIX7]+[FIX8] Blok Teks TERAKHIR dikasih tinggi minimum =
                                    // SISA RUANG BENERAN (maxHeight dari BoxWithConstraints,
                                    // bukan angka tebakan lagi) — tap di ruang kosong bawah jadi
                                    // tap ASLI ke EditText native ini (touch->focus->IME bawaan
                                    // Android, TERBUKTI reliable), bukan lewat requestFocus()
                                    // terprogram doang yang ternyata gak cukup buat manggil
                                    // keyboard balik walau fokus/kursor Compose-nya kepindah
                                    // (lihat NativeTextField.kt [FIX5]/[FIX6] — itu tetep
                                    // dipertahankan sebagai jaring pengaman kasus tepi).
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (idx == blocks.lastIndex) Modifier.heightIn(min = availableHeight) else Modifier)
                                        .bringIntoViewRequester(bringIntoView),
                                    textColor = AppText,
                                    fontSizeSp = 12f,
                                    shouldHaveFocus = isFocused,
                                    focusRequestToken = focusRequestSeq,
                                    onFocusChanged = { hasFocus -> if (hasFocus) onFocusBlock(idx) }
                                )
                            }
                        }
                        is Block.Quote -> {
                            val bringIntoView = remember(block.id) { BringIntoViewRequester() }
                            val focusRequester = remember(block.id) { FocusRequester() }
                            val isFocused = focusedBlockIndex == idx
                            // [FIX5] Ditambah focusRequestSeq sebagai key kedua — dulu cuma
                            // LaunchedEffect(isFocused), jadi kalau blok INI SAJA yang di-tap
                            // ulang (isFocused TETEP true dari awal, gak pernah balik false),
                            // efek ini gak pernah restart & requestFocus() gak pernah kepanggil
                            // lagi. focusRequestSeq naik tiap ada permintaan fokus baru dari
                            // onFocusBlock (lihat NotebookEditor), walau ke blok yang sama.
                            LaunchedEffect(isFocused, focusRequestSeq) {
                                if (isFocused) {
                                    delay(50)
                                    bringIntoView.bringIntoView()
                                    focusRequester.requestFocus()
                                    keyboardController?.show()
                                    // [FIX6] Jaring pengaman: panggilan tegas SHOW_FORCED
                                    // langsung, buat jaga-jaga keyboardController.show() di
                                    // internal-nya senasib sama SHOW_IMPLICIT (bisa diabaikan
                                    // sistem abis user nutup manual).
                                    val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                    imm?.showSoftInput(view, InputMethodManager.SHOW_FORCED)
                                }
                            }
                            val onBlockFocusChanged = remember(block.id, idx) {
                                { fs: FocusState -> if (fs.isFocused) onFocusBlock(idx) }
                            }
                            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(IntrinsicSize.Min)) {
                                Box(Modifier.width(3.dp).fillMaxHeight().background(AppAccent, RoundedCornerShape(2.dp)))
                                Spacer(Modifier.width(12.dp))
                                BasicRichTextEditor(
                                    state = block.state,
                                    modifier = Modifier
                                        .weight(1f)
                                        .bringIntoViewRequester(bringIntoView)
                                        .focusRequester(focusRequester)
                                        .onFocusChanged(onBlockFocusChanged),
                                    textStyle = TextStyle(color = AppTextMuted, fontSize = 12.sp)
                                )
                                IconButton(onClick = { blockManager.removeQuoteBlock(idx) }, modifier = Modifier.size(26.dp)) {
                                    Icon(RkrIcon.Close.vector(), "Hapus kotak contoh", tint = AppTextDim, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                        is Block.Table -> TableGrid(rows = block.rows, onDelete = { blockManager.removeTableBlock(idx) }, onFocus = { onFocusBlock(idx) })
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        // ── Status auto-save FLOATING di atas konten — sebelumnya di Row TERPISAH
        // di bawah yang tinggi-nya berubah tergantung ada-nggaknya teks (kosong = cuma
        // padding, ada teks = padding+tinggi teks), jadi kolom konten di atasnya (yang
        // pakai weight(1f)) ikut nyusut-melebar tiap kali status itu muncul/ilang — itu
        // penyebab kerasa "geser-geser". Sekarang float di ATAS konten via Box overlay,
        // sama sekali nggak ikut alur layout, jadi nggak ada yang ke-reflow lagi. ──
        androidx.compose.animation.AnimatedVisibility(
            visible = aiLoading || savedTick,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { h -> -h / 2 },
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { h -> -h / 2 }
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(AppBgCard)
                    .border(1.dp, AppBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (aiLoading) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp, color = AppAccent)
                    Text("AI sedang menulis…", color = AppAccent, fontSize = 10.5.sp)
                } else if (savedTick) {
                    Icon(RkrIcon.Success.vector(), null, tint = Success, modifier = Modifier.size(12.dp))
                    Text("Disimpan otomatis", color = AppTextMuted, fontSize = 10.5.sp)
                }
            }
        }
    }
}
