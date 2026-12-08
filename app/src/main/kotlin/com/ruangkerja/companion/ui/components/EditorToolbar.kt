package com.ruangkerja.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamedrejeb.richeditor.model.HeadingStyle
import com.ruangkerja.companion.editor.commands.EditorCommand
import com.ruangkerja.companion.editor.core.Block
import com.ruangkerja.companion.editor.core.InlineStyle
import com.ruangkerja.companion.editor.core.headingLevelActiveAt
import com.ruangkerja.companion.editor.core.isBulletActiveAt
import com.ruangkerja.companion.editor.core.isInlineStyleActiveAt
import com.ruangkerja.companion.editor.core.isNumberedActiveAt
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.ui.assets.*

// [PECAH, 4 Des — audit SOLID SRP, langkah 1] Toolbar format dipindah dari NotebookEditor.kt. Berkas ini
// hanya tahu dua hal: (1) status format di posisi kursor (ToolbarFormatState, diturunkan dari blok yang
// fokus) dan (2) cara menggambarnya (EditorToolbar). Tindakan yang dipicu tombol diteruskan lewat lambda,
// jadi toolbar tidak mengenal CommandDispatcher, pemilih gambar, maupun AI.

/** Status format di posisi kursor sekarang, sudah dinormalisasi supaya toolbar tidak perlu tahu jalur asalnya. */
internal data class ToolbarFormatState(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val bullet: Boolean = false,
    val numbered: Boolean = false,
    val code: Boolean = false,
    val normal: Boolean = false,
    val judul: Boolean = false,
    val subjudul: Boolean = false
)

/**
 * Menurunkan status format dari blok yang sedang fokus. Dibaca LANGSUNG tiap recomposition (bukan
 * derivedStateOf/di-remember) supaya toolbar ikut berubah real-time saat kursor pindah.
 * [v92] Bercabang menurut tipe blok fokus: Block.Quote membaca API RichTextState (currentSpanStyle dkk),
 * Block.Text (native) membaca isInlineStyleActiveAt(inlineStyles, ...) langsung ke daftar rentang gaya.
 * Isi fungsi disalin apa adanya dari NotebookEditor.kt.
 */
internal fun toolbarFormatStateOf(focusedBlockNow: Block?): ToolbarFormatState {
    val richActive = (focusedBlockNow as? Block.Quote)?.state
    val nativeActive = (focusedBlockNow as? Block.Text)?.nativeState
    val curSpan = richActive?.currentSpanStyle
    val nativeHeadingLevel = if (nativeActive != null) headingLevelActiveAt(nativeActive.headingLines, nativeActive.selectionEnd) else 0
    return ToolbarFormatState(
        bold = if (nativeActive != null) isInlineStyleActiveAt(nativeActive.inlineStyles, nativeActive.selectionEnd, InlineStyle.Bold) else curSpan?.fontWeight == FontWeight.Bold,
        italic = if (nativeActive != null) isInlineStyleActiveAt(nativeActive.inlineStyles, nativeActive.selectionEnd, InlineStyle.Italic) else curSpan?.fontStyle == FontStyle.Italic,
        underline = if (nativeActive != null) isInlineStyleActiveAt(nativeActive.inlineStyles, nativeActive.selectionEnd, InlineStyle.Underline) else curSpan?.textDecoration?.contains(TextDecoration.Underline) == true,
        strike = if (nativeActive != null) isInlineStyleActiveAt(nativeActive.inlineStyles, nativeActive.selectionEnd, InlineStyle.Strikethrough) else curSpan?.textDecoration?.contains(TextDecoration.LineThrough) == true,
        bullet = if (nativeActive != null) isBulletActiveAt(nativeActive.text, nativeActive.selectionEnd) else richActive?.isUnorderedList == true,
        numbered = if (nativeActive != null) isNumberedActiveAt(nativeActive.text, nativeActive.selectionEnd) else richActive?.isOrderedList == true,
        code = if (nativeActive != null) isInlineStyleActiveAt(nativeActive.inlineStyles, nativeActive.selectionEnd, InlineStyle.Code) else richActive?.isCodeSpan == true,
        normal = if (nativeActive != null) nativeHeadingLevel == 0 else richActive?.currentHeadingStyle == HeadingStyle.Normal,
        judul = if (nativeActive != null) nativeHeadingLevel == 1 else richActive?.currentHeadingStyle == HeadingStyle.H1,
        subjudul = if (nativeActive != null) nativeHeadingLevel == 2 else richActive?.currentHeadingStyle == HeadingStyle.H2
    )
}

/**
 * Toolbar format — satu baris chip gaya + satu baris ikon format (TETAP tampil terus). Memancarkan dua
 * Row langsung ke Column pemanggil.
 *
 * @param onAiAction null = tombol AI disembunyikan; selain itu menerima kode aksi
 *        ("continue", "rewrite", "expand", "shorten", "improve", "tone").
 */
@Composable
internal fun EditorToolbar(
    format: ToolbarFormatState,
    onCommand: (EditorCommand) -> Unit,
    onPickImage: () -> Unit,
    onAiAction: ((String) -> Unit)?
) {
    var aiMenuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        StyleChip("Normal", isHeading = false, active = format.normal) { onCommand(EditorCommand.SetHeading(HeadingStyle.Normal)) }
        StyleChip("Judul", isHeading = true, active = format.judul) { onCommand(EditorCommand.SetHeading(HeadingStyle.H1)) }
        StyleChip("Subjudul", isHeading = true, big = false, active = format.subjudul) { onCommand(EditorCommand.SetHeading(HeadingStyle.H2)) }
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        ToolbarBtn(RkrIcon.Bold.vector(), "Bold", active = format.bold) { onCommand(EditorCommand.ToggleBold) }
        ToolbarBtn(RkrIcon.Italic.vector(), "Italic", active = format.italic) { onCommand(EditorCommand.ToggleItalic) }
        ToolbarBtn(RkrIcon.Underline.vector(), "Underline", active = format.underline) { onCommand(EditorCommand.ToggleUnderline) }
        ToolbarBtn(RkrIcon.Strikethrough.vector(), "Coret", active = format.strike) { onCommand(EditorCommand.ToggleStrikethrough) }
        Box(Modifier.width(1.dp).height(20.dp).background(AppBorder))
        ToolbarBtn(RkrIcon.ListBullet.vector(), "Bullet", active = format.bullet) { onCommand(EditorCommand.ToggleBulletList) }
        ToolbarBtn(RkrIcon.ListNumbered.vector(), "Nomor", active = format.numbered) { onCommand(EditorCommand.ToggleNumberedList) }
        ToolbarBtn(RkrIcon.Code.vector(), "Kode", active = format.code) { onCommand(EditorCommand.ToggleCode) }
        Box(Modifier.width(1.dp).height(20.dp).background(AppBorder))
        ToolbarBtn(RkrIcon.Image.vector(), "Gambar") { onPickImage() }
        ToolbarBtn(RkrIcon.Table.vector(), "Tabel") { onCommand(EditorCommand.InsertTable) }
        ToolbarBtn(RkrIcon.Quote.vector(), "Kotak Contoh") { onCommand(EditorCommand.InsertCallout) }
        if (onAiAction != null) {
            Box(Modifier.width(1.dp).height(20.dp).background(AppBorder))
            Box {
                ToolbarBtn(RkrIcon.Sparkles.vector(), "AI") { aiMenuOpen = true }
                DropdownMenu(
                    expanded = aiMenuOpen, onDismissRequest = { aiMenuOpen = false },
                    containerColor = AppBgCard, shape = RoundedCornerShape(Radius.card),
                    modifier = Modifier.border(1.dp, AppBorder, RoundedCornerShape(Radius.card))
                ) {
                    AiMenuItem("Lanjutkan", RkrIcon.Sparkles.vector()) { aiMenuOpen = false; onAiAction("continue") }
                    AiMenuItem("Tulis Ulang", RkrIcon.Sync.vector()) { aiMenuOpen = false; onAiAction("rewrite") }
                    AiMenuItem("Perluas", RkrIcon.Expand.vector()) { aiMenuOpen = false; onAiAction("expand") }
                    AiMenuItem("Persingkat", RkrIcon.Collapse.vector()) { aiMenuOpen = false; onAiAction("shorten") }
                    AiMenuItem("Perbaiki", RkrIcon.Wand.vector()) { aiMenuOpen = false; onAiAction("improve") }
                    AiMenuItem("Ubah Nada", RkrIcon.Mic.vector()) { aiMenuOpen = false; onAiAction("tone") }
                }
            }
        }
    }
}

@Composable
private fun StyleChip(label: String, isHeading: Boolean, big: Boolean = true, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) AppAccent.copy(alpha = 0.18f) else AppBgMuted)
            .border(1.dp, if (active) AppAccent else AppBorder, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            label, color = if (isHeading) AppAccent else AppTextMuted,
            fontSize = if (isHeading && big) 12.sp else 11.sp,
            fontWeight = if (isHeading) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun AiMenuItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, color = AppText, fontSize = 13.sp) },
        leadingIcon = { Icon(icon, null, tint = AppAccent, modifier = Modifier.size(16.dp)) },
        onClick = onClick
    )
}

@Composable
private fun ToolbarBtn(icon: ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(if (active) AppAccent else AppBgMuted).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = if (active) MaterialTheme.colorScheme.onPrimary else AppTextMuted, modifier = Modifier.size(16.dp)) }
}
