package com.ruangkerja.companion.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.*
import com.ruangkerja.companion.data.db.Draft
import com.ruangkerja.companion.editor.core.lineBoundsAt
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.theme.*
import java.util.*

// [PECAH, 5 Des — audit SOLID SRP] Dipindah apa adanya dari DraftEditor.kt (isi dan komentar tidak diubah; modifier
// `private` pada deklarasi tingkat atas menjadi `internal` karena kini beda berkas).

// ── Helper format Draft — dipakai toolbar baru di atas (checklist/bold/heading/tabel/divider).
// SEMUA beroperasi di atas TextFieldValue (bukan String polos) khusus biar tau POSISI KURSOR
// SEKARANG, jadi insert/toggle-nya kejadian PERSIS di titik yang diketik user, bukan asal
// nempel di akhir teks. Sengaja dipisah dari mesin block-based NotebookEditor — Draft tetap
// satu String panjang (nggak ada migrasi data model / skema sync), "rich"-nya murni dari
// syntax ringan (☐/☑, **, #, |tabel|, ---) + VisualTransformation pas nge-render.
// Alasan lengkap kenapa kedua editor TERPISAH (dan apa saja yang boleh dibagi): editor/ARSITEKTUR_EDITOR.md.
internal const val CHECKBOX_UNCHECKED = "☐"
internal const val CHECKBOX_CHECKED = "☑"
internal val DRAFT_BOLD_REGEX = Regex("\\*\\*(.+?)\\*\\*")
// [FIX] Dulu tombol Divider nyisipin "---" doang (3 dash) — nyaris gak keliatan sebagai garis di
// layar HP biasa, dan gak ada styling apapun buat itu (VisualTransformation di bawah gak nyentuh
// dash/pipe sama sekali sebelumnya). 30 dash tetep valid thematic-break Markdown (CommonMark: 3+
// dash berturut = <hr>) — jadi >=3 dipertahanin di regex biar draft LAMA yang masih pakai "---"
// manual ikut kena styling dim juga (backward compatible), gak cuma draft baru.
internal val DRAFT_DIVIDER_LINE = "-".repeat(30)
internal val DRAFT_DIVIDER_REGEX = Regex("^-{3,}$")
// Baris separator tabel (mis. "|---------|---------|" atau baris kosong "|         |         |")
// — murni struktural/belum keisi, jadi didim + dipaksa monospace biar gak ngalihin perhatian dari
// baris isi/header beneran (yang cuma dipaksa monospace tanpa didim, lihat when-block di bawah).
internal val DRAFT_TABLE_SEPARATOR_REGEX = Regex("^\\|[\\s:\\-|]+\\|$")

/** Toggle prefix (dipakai buat "# " Heading) di baris tempat kursor SEKARANG berada — kalau baris
 *  itu udah diawali prefix-nya (abaikan spasi di depan), dibuang; kalau belum, ditambahin.
 *  [FIX] Checklist DULU juga lewat fungsi generik ini dengan prefix "☐ " — masalahnya fungsi ini
 *  cuma ngerti SATU prefix tetap, jadi nge-tap tombol Checklist di baris yang udah "☑ " (checked)
 *  gak match stripped.startsWith("☐ ") dan malah numpuk jadi "☐ ☑ ...", DAN gak ada jalan lain buat
 *  nulis "☑ " ke teks sama sekali (simbolnya cuma pernah dipakai buat STYLING di
 *  rememberDraftRichTextTransformation) — checklist gak akan bisa dicentang selama-lamanya.
 *  Checklist sekarang pakai toggleChecklistLine() sendiri di bawah yang ngerti dua-duanya &
 *  cycle 3 state. */
internal fun toggleLinePrefix(value: TextFieldValue, prefix: String): TextFieldValue {
    val text = value.text
    val cursor = value.selection.start
    val bounds = lineBoundsAt(text, cursor)
    val start = bounds.first; val end = bounds.last
    val line = text.substring(start, end)
    val stripped = line.trimStart()
    val leadingWs = line.length - stripped.length
    return if (stripped.startsWith(prefix)) {
        val newLine = line.substring(0, leadingWs) + stripped.removePrefix(prefix)
        val newText = text.substring(0, start) + newLine + text.substring(end)
        val newCursor = (cursor - prefix.length).coerceAtLeast(start + leadingWs)
        value.copy(text = newText, selection = TextRange(newCursor))
    } else {
        val newLine = line.substring(0, leadingWs) + prefix + stripped
        val newText = text.substring(0, start) + newLine + text.substring(end)
        value.copy(text = newText, selection = TextRange(cursor + prefix.length))
    }
}

/** Cycle checklist di baris kursor SEKARANG: (gak ada checkbox) -> "☐ " -> "☑ " -> (gak ada
 *  checkbox) -> ulang lagi. Ditulis TERPISAH dari toggleLinePrefix (lihat [FIX] di doc-nya) karena
 *  butuh ngerti DUA prefix berbeda, bukan cuma satu. "☐" & "☑" sama-sama 1 code unit UTF-16 (BMP)
 *  jadi tukar ☐<->☑ gak geser panjang teks / posisi kursor sama sekali — cuma cabang HAPUS & TAMBAH
 *  yang perlu koreksi posisi kursor, pola sama kayak toggleLinePrefix. */
internal fun toggleChecklistLine(value: TextFieldValue): TextFieldValue {
    val text = value.text
    val cursor = value.selection.start
    val bounds = lineBoundsAt(text, cursor)
    val start = bounds.first; val end = bounds.last
    val line = text.substring(start, end)
    val stripped = line.trimStart()
    val leadingWs = line.length - stripped.length
    val uncheckedPrefix = "$CHECKBOX_UNCHECKED "
    val checkedPrefix = "$CHECKBOX_CHECKED "
    return when {
        stripped.startsWith(uncheckedPrefix) -> {
            val newLine = line.substring(0, leadingWs) + checkedPrefix + stripped.removePrefix(uncheckedPrefix)
            val newText = text.substring(0, start) + newLine + text.substring(end)
            value.copy(text = newText) // panjang gak berubah -> posisi kursor gak perlu digeser
        }
        stripped.startsWith(checkedPrefix) -> {
            val newLine = line.substring(0, leadingWs) + stripped.removePrefix(checkedPrefix)
            val newText = text.substring(0, start) + newLine + text.substring(end)
            val newCursor = (cursor - checkedPrefix.length).coerceAtLeast(start + leadingWs)
            value.copy(text = newText, selection = TextRange(newCursor))
        }
        else -> {
            val newLine = line.substring(0, leadingWs) + uncheckedPrefix + stripped
            val newText = text.substring(0, start) + newLine + text.substring(end)
            value.copy(text = newText, selection = TextRange(cursor + uncheckedPrefix.length))
        }
    }
}

/** Bungkus teks yang lagi diseleksi dengan "**...**". Kalau gak ada seleksi (cuma kursor doang),
 *  sisipin "****" dengan kursor pas di tengah, siap diketik langsung. */
internal fun wrapSelectionBold(value: TextFieldValue): TextFieldValue {
    val text = value.text
    val selStart = value.selection.min
    val selEnd = value.selection.max
    return if (selStart == selEnd) {
        val newText = text.substring(0, selStart) + "****" + text.substring(selStart)
        value.copy(text = newText, selection = TextRange(selStart + 2))
    } else {
        val selected = text.substring(selStart, selEnd)
        val newText = text.substring(0, selStart) + "**" + selected + "**" + text.substring(selEnd)
        value.copy(text = newText, selection = TextRange(selStart, selEnd + 4))
    }
}

/** Sisip teks di posisi kursor SEKARANG (dipakai tombol Garis pembatas; Tabel sekarang pakai
 *  insertTableBlock() di DraftEditorOverlay, bukan sisip teks lagi — lihat [FIX2] di bawah). */
internal fun insertAtCursor(value: TextFieldValue, insertion: String): TextFieldValue {
    val cursor = value.selection.start
    val newText = value.text.substring(0, cursor) + insertion + value.text.substring(cursor)
    return value.copy(text = newText, selection = TextRange(cursor + insertion.length))
}

// ── [FIX2] Tabel Draft SEBELUMNYA "rich"-nya cuma teks pipe di-monospace-in lewat
// VisualTransformation — kelurus tapi tetep teks polos, bukan tabel beneran (gak ada
// border/cell/tombol tambah baris-kolom). VisualTransformation emang gak bisa gambar grid;
// dia cuma bisa ganti GAYA teks, gak bisa bikin layout 2D. Jadi sekarang content Draft
// dipecah jadi daftar blok Teks/Tabel DI RUNTIME doang (DraftBlock) — blok Tabel dirender
// sebagai grid Compose beneran (border + BasicTextField per cell) lewat TableGrid — komposabel
// yang SAMA dengan tabel di NotebookEditor (TableEditor.kt), yang juga jadi sumber
// parseTableLines()/buildTableMarkdown() (bukan nulis ulang parser).
// Yang DISIMPAN ke DB/sync TETAP satu String polos kayak sebelumnya (serializeDraftBlocks)
// — draft lama/baru tetap kompatibel, TIDAK ada migrasi skema.
// Konversi teks->tabel HANYA kejadian pas: (1) draft dibuka pertama kali (parseDraftBlocks
// baca ulang konten tersimpan), atau (2) tombol Tabel ditekan (insertTableBlock, bikin blok
// baru langsung tanpa lewat teks). ENGGAK ada scan-ulang tiap keystroke — ngetik manual
// "|begini|" gak otomatis jadi grid sampai draft ditutup-buka lagi (dihindari sengaja,
// scan tiap keystroke = segmen berubah tiap ketikan = fokus/kursor gampang keganggu).
internal sealed class DraftBlock(val id: Int) {
    class Txt(id: Int, initial: TextFieldValue) : DraftBlock(id) {
        var tfv by mutableStateOf(initial)
        // [FIX3] Tiap blok Teks punya FocusRequester SENDIRI (dulu cuma blok pertama yang
        // punya) — biar fokus bisa dipindah ke BLOK MANA PUN secara terprogram: tap area
        // kosong di bawah semua blok (focusEndOrCreateTrailingBlock) atau abis insertTableBlock.
        val focusRequester = FocusRequester()
    }
    class Tbl(id: Int, initialRows: List<List<String>>) : DraftBlock(id) {
        val rows: SnapshotStateList<SnapshotStateList<String>> = mutableStateListOf<SnapshotStateList<String>>().apply {
            initialRows.forEach { r -> add(mutableStateListOf(*r.toTypedArray())) }
        }
    }
}

internal var draftBlockIdSeq = 0
internal fun nextDraftBlockId(): Int = draftBlockIdSeq++

/** Baris dianggap bagian tabel kalau (setelah di-trim) diawali & diakhiri "|" dan panjangnya
 *  >1 (biar satu karakter "|" nyasar doang gak keanggep tabel). Heuristik SAMA persis kayak
 *  yang dulu dipakai VisualTransformation, cuma sekarang dipakai buat SEGMENTASI blok. */
internal fun isDraftTableLine(line: String): Boolean {
    val t = line.trim()
    return t.length > 1 && t.startsWith("|") && t.endsWith("|")
}

/** Pecah content mentah jadi daftar blok Teks/Tabel. Udah disimulasikan di Python dulu
 *  (round-trip parse->serialize buat ~10 kasus tepi: kosong, tabel di awal/akhir/tengah,
 *  dua tabel berdempet, baris kosong di sekitar tabel, dst) sebelum ditulis di sini. */
internal fun parseDraftBlocks(text: String): List<DraftBlock> {
    val lines = text.split("\n")
    val blocks = mutableListOf<DraftBlock>()
    var curText = mutableListOf<String>()
    var i = 0
    while (i < lines.size) {
        if (isDraftTableLine(lines[i])) {
            if (curText.isNotEmpty()) {
                blocks.add(DraftBlock.Txt(nextDraftBlockId(), TextFieldValue(curText.joinToString("\n"))))
                curText = mutableListOf()
            }
            val tableLines = mutableListOf<String>()
            while (i < lines.size && isDraftTableLine(lines[i])) { tableLines.add(lines[i]); i++ }
            blocks.add(DraftBlock.Tbl(nextDraftBlockId(), parseTableLines(tableLines)))
        } else {
            curText.add(lines[i]); i++
        }
    }
    if (curText.isNotEmpty()) {
        blocks.add(DraftBlock.Txt(nextDraftBlockId(), TextFieldValue(curText.joinToString("\n"))))
    }
    if (blocks.isEmpty()) {
        blocks.add(DraftBlock.Txt(nextDraftBlockId(), TextFieldValue("")))
    }
    // [FIX7] Kalau draft diakhiri Tabel (jarang, biasanya cuma konten lama), tetep tambahin
    // satu blok Teks kosong di akhir — biar SELALU ada field asli buat "nyerap" tap di ruang
    // kosong bawah layar (lihat pemakaian .heightIn(min=...) di blok TERAKHIR, DraftEditorOverlay).
    if (blocks.last() is DraftBlock.Tbl) {
        blocks.add(DraftBlock.Txt(nextDraftBlockId(), TextFieldValue("")))
    }
    return blocks
}

/** Kebalikan parseDraftBlocks — gabung semua blok balik jadi satu String buat disimpan.
 *  Blok Tabel lewat buildTableMarkdown() (sama persis dipakai TableEditor.kt/NotebookEditor). */
internal fun serializeDraftBlocks(blocks: List<DraftBlock>): String =
    blocks.joinToString("\n") { b ->
        when (b) {
            is DraftBlock.Txt -> b.tfv.text
            is DraftBlock.Tbl -> buildTableMarkdown(b.rows.map { it.toList() })
        }
    }

/** VisualTransformation READ-TIME doang (teks yang BENERAN tersimpan tetap markdown polos) —
 *  nge-bold rentang "**...**" & mbesarin baris "# "/"## ", nge-dim+coret baris checklist yang
 *  udah dicentang, plus [FIX] nge-dim baris divider ("---" dst) & bikin baris tabel (diawali "|")
 *  monospace biar kolomnya kebaca sejajar (baris separator "|---------|---------|" ikut didim
 *  karena struktural, bukan isi). Sebelumnya tabel & divider PLAIN aja, gak disentuh sama sekali
 *  di sini walau komentar desain di atas DraftEditorOverlay udah nyebut keduanya sebagai bagian
 *  dari "rich". OffsetMapping.Identity karena panjang teks yang dirender SAMA PERSIS kayak
 *  aslinya (cuma nambah gaya, bukan nyembunyiin karakter) — gak perlu mapping manual.
 *  Warna (AppTextDim) WAJIB ditangkep di sini (konteks composable), BUKAN di dalam lambda
 *  VisualTransformation-nya sendiri — itu jalan di luar composition, sama kasusnya kayak Str
 *  yang sempet salah dipanggil di dalam scope.launch beberapa sesi lalu. */
@Composable
internal fun rememberDraftRichTextTransformation(): VisualTransformation {
    val dimColor = AppTextDim
    return remember(dimColor) {
        VisualTransformation { annotated ->
            val raw = annotated.text
            val builder = AnnotatedString.Builder(raw)
            DRAFT_BOLD_REGEX.findAll(raw).forEach { m ->
                builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
            }
            var offset = 0
            raw.lineSequence().forEach { line ->
                val lineEnd = offset + line.length
                val trimmed = line.trim()
                when {
                    line.startsWith("## ") -> builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp), offset, lineEnd)
                    line.startsWith("# ") -> builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 21.sp), offset, lineEnd)
                    line.trimStart().startsWith(CHECKBOX_CHECKED) -> builder.addStyle(SpanStyle(color = dimColor, textDecoration = TextDecoration.LineThrough), offset, lineEnd)
                    DRAFT_DIVIDER_REGEX.matches(trimmed) -> builder.addStyle(SpanStyle(color = dimColor, letterSpacing = 2.sp), offset, lineEnd)
                    DRAFT_TABLE_SEPARATOR_REGEX.matches(trimmed) -> builder.addStyle(SpanStyle(color = dimColor, fontFamily = FontFamily.Monospace), offset, lineEnd)
                    trimmed.startsWith("|") && trimmed.endsWith("|") -> builder.addStyle(SpanStyle(fontFamily = FontFamily.Monospace), offset, lineEnd)
                }
                offset = lineEnd + 1
            }
            TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
        }
    }
}

@Composable
internal fun DraftToolbarBtn(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    IconActionBtn(icon, contentDescription, 19.dp, onClick)
}
