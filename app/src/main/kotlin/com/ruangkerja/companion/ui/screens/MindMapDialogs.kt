package com.ruangkerja.companion.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.ruangkerja.companion.data.db.*
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.util.MindMapCategories
import com.ruangkerja.companion.util.MindMapOps
import com.ruangkerja.companion.ui.assets.*

// [PECAH, 5 Des — audit SOLID SRP] Dipindah apa adanya dari TabMindMap.kt (isi dan komentar tidak diubah; modifier
// `private` pada deklarasi tingkat atas menjadi `internal` karena kini beda berkas).

// ── Detail node (mode lihat) ──────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NodeDetailSheet(
    data: MindMapData, node: MindMapNode, canFocus: Boolean,
    onDismiss: () -> Unit, onFocus: () -> Unit, onAddChild: () -> Unit, onEdit: () -> Unit
) {
    val path = remember(data, node.id) { MindMapOps.pathTo(data.root, node.id) }
    val labelOf = remember(data) { MindMapOps.allNodes(data.root).associate { it.id to it.label } }
    val nodeLinks = data.links.filter { it.from == node.id || it.to == node.id }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppBgCard, contentColor = AppText,
        dragHandle = { BottomSheetDefaults.DragHandle(color = AppBorder) }
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = Spacing.lg).padding(bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            if (path.size > 1) {
                Text(path.dropLast(1).joinToString(" › ") { it.label }, color = AppTextDim, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(node.label, color = AppText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (node.category.isNotBlank()) {
                    val c = categoryColor(node.category)
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).background(c.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(c))
                        Text(node.category, color = c, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
                if (node.ordered) InfoChip("Langkah berurutan")
            }
            if (node.relation.isNotBlank()) {
                Text("Hubungan ke induk: ${node.relation}", color = AppTextMuted, fontSize = 12.5.sp)
            }
            if (node.note.isNotBlank()) {
                // [FIX, 12 Nov — Tahap 1 arsitektur, audit "markdown mentah kelihatan"] note
                // bisa hasil "Buat dengan AI"/"Lengkapi dengan AI" — MarkdownInlineText render
                // bold/italic/strikethrough/kode-nya, bukan tampil mentah.
                MarkdownInlineText(node.note, color = AppText, fontSize = 13.5.sp, lineHeight = 20.sp)
            }
            if (node.children.isNotEmpty()) {
                EyebrowLabel("Sub-node (${node.children.size})")
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    node.children.take(12).forEachIndexed { i, c ->
                        Text((if (node.ordered) "${i + 1}. " else "• ") + c.label, color = AppTextMuted, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (node.children.size > 12) Text("+ ${node.children.size - 12} lainnya", color = AppTextDim, fontSize = 11.5.sp)
                }
            }
            if (nodeLinks.isNotEmpty()) {
                EyebrowLabel("Berhubungan dengan")
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    nodeLinks.forEach { l ->
                        val outgoing = l.from == node.id
                        val other = labelOf[if (outgoing) l.to else l.from] ?: "?"
                        Text(linkText(outgoing, l.relation, other), color = AppTextMuted, fontSize = 12.5.sp)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (canFocus) GhostBtn("Fokus", onFocus, Modifier.weight(1f))
                // Sub-node bisa punya sub-node lagi: tombol ini ada di SETIAP node, di tingkat berapa pun.
                GhostBtn("Sub-node", onAddChild, Modifier.weight(1f), icon = RkrIcon.Add.vector())
                PrimaryBtn("Ubah", onEdit, Modifier.weight(1f))
            }
        }
    }
}

/** Teks satu cross-link di daftar: "→ menyebabkan · Node" / "← Node · menyebabkan"; tanpa label, tidak mengarang label generik. */
internal fun linkText(outgoing: Boolean, relation: String, other: String): String = when {
    relation.isBlank() -> if (outgoing) "→ $other" else "← $other"
    outgoing -> "→ $relation · $other"
    else -> "← $other · $relation"
}

@Composable
internal fun InfoChip(text: String) {
    Text(
        text, color = AppTextMuted, fontSize = 11.5.sp,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(AppBgMuted).padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

// ── Edit node (mode edit) ─────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NodeEditSheet(
    data: MindMapData, node: MindMapNode,
    onDismiss: () -> Unit,
    onSave: (label: String, category: String, relation: String, ordered: Boolean, note: String) -> Unit,
    onAddChild: () -> Unit, onLink: () -> Unit, onMove: (Int) -> Unit, onDelete: () -> Unit,
    onDeleteLink: (String, String) -> Unit
) {
    val isRoot = node.id == data.root.id
    var label by remember(node.id) { mutableStateOf(node.label) }
    var category by remember(node.id) { mutableStateOf(node.category) }
    var relation by remember(node.id) { mutableStateOf(node.relation) }
    var ordered by remember(node.id) { mutableStateOf(node.ordered) }
    var note by remember(node.id) { mutableStateOf(node.note) }
    var confirmDelete by remember(node.id) { mutableStateOf(false) }

    val path = remember(data, node.id) { MindMapOps.pathTo(data.root, node.id) }
    val parent = path.getOrNull(path.size - 2)
    val idx = parent?.children?.indexOfFirst { it.id == node.id } ?: -1
    val canUp = idx > 0
    val canDown = parent != null && idx >= 0 && idx < parent.children.size - 1
    val canOrder = node.children.size >= 2
    val labelOf = remember(data) { MindMapOps.allNodes(data.root).associate { it.id to it.label } }
    val nodeLinks = data.links.filter { it.from == node.id || it.to == node.id }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppBgCard, contentColor = AppText,
        dragHandle = { BottomSheetDefaults.DragHandle(color = AppBorder) }
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                .padding(horizontal = Spacing.lg).padding(bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            EyebrowLabel(if (isRoot) "Ubah judul utama" else "Ubah node")
            if (path.size > 1) Text(path.dropLast(1).joinToString(" › ") { it.label }, color = AppTextDim, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // Struktur di ATAS (tambah sub-node, hubungkan, geser) supaya mudah ditemukan — sub-node bisa punya sub-node lagi.
            EyebrowLabel("Struktur")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedButton(onClick = onAddChild, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AppBorder), colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText), modifier = Modifier.weight(1f)) {
                    Icon(RkrIcon.Add.vector(), null, Modifier.size(14.dp)); Spacer(Modifier.width(6.dp)); Text("Sub-node", fontSize = 12.5.sp)
                }
                OutlinedButton(onClick = onLink, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AppBorder), colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText), modifier = Modifier.weight(1f)) {
                    Icon(RkrIcon.Link.vector(), null, Modifier.size(14.dp)); Spacer(Modifier.width(6.dp)); Text("Hubungkan", fontSize = 12.5.sp)
                }
            }
            if (!isRoot) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(onClick = { onMove(-1) }, enabled = canUp, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AppBorder), colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText), modifier = Modifier.weight(1f)) {
                        Icon(RkrIcon.ChevronUp.vector(), null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Naik", fontSize = 12.5.sp)
                    }
                    OutlinedButton(onClick = { onMove(1) }, enabled = canDown, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AppBorder), colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText), modifier = Modifier.weight(1f)) {
                        Icon(RkrIcon.ChevronDown.vector(), null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Turun", fontSize = 12.5.sp)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(AppBorder))
            AppInput(label, { label = it.take(MindMapOps.MAX_LABEL) }, "Nama node (istilah singkat, bukan kalimat)")

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EyebrowLabel("Kategori")
                CategoryPicker(selected = category, onSelect = { category = it })
            }

            if (!isRoot) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EyebrowLabel("Hubungan ke induk (opsional)")
                    AppInput(relation, { relation = it.take(MindMapOps.MAX_RELATION) }, "Kosongkan untuk hubungan biasa (bagian dari)")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MindMapCategories.RELATIONS.forEach { r ->
                            Text(
                                r, color = if (relation == r) AppAccent else AppTextMuted, fontSize = 11.5.sp,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                    .background(if (relation == r) AppAccent.copy(alpha = 0.14f) else AppBgMuted)
                                    .clickable { relation = if (relation == r) "" else r }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Sub-node adalah langkah berurutan", color = if (canOrder) AppText else AppTextDim, fontSize = 13.sp)
                    Text(if (canOrder) "Ditampilkan bernomor (prosedur, tahapan, siklus)" else "Perlu minimal 2 sub-node", color = AppTextDim, fontSize = 11.sp)
                }
                Switch(checked = ordered && canOrder, onCheckedChange = { ordered = it }, enabled = canOrder)
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EyebrowLabel("Rincian (opsional)")
                AppInput(note, { note = it.take(MindMapOps.MAX_NOTE) }, "Penjelasan singkat yang dibuka lewat detail node", singleLine = false, minLines = 2)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                GhostBtn("Batal", onDismiss, Modifier.weight(1f))
                PrimaryBtn(
                    "Simpan",
                    { onSave(label, category, if (isRoot) "" else relation, ordered && canOrder, note); onDismiss() },
                    Modifier.weight(2f), enabled = label.isNotBlank()
                )
            }

            if (nodeLinks.isNotEmpty()) {
                EyebrowLabel("Hubungan silang")
                nodeLinks.forEach { l ->
                    val outgoing = l.from == node.id
                    val other = labelOf[if (outgoing) l.to else l.from] ?: "?"
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(linkText(outgoing, l.relation, other), color = AppTextMuted, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onDeleteLink(l.from, l.to) }, modifier = Modifier.size(32.dp)) {
                            Icon(RkrIcon.Close.vector(), "Hapus hubungan", tint = AppTextDim, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (!isRoot) {
                if (!confirmDelete) {
                    GhostBtn("Hapus node ini", { confirmDelete = true }, Modifier.fillMaxWidth(), color = Danger)
                } else {
                    val extra = MindMapOps.count(node) - 1
                    Text(
                        "Hapus \"${node.label}\"" + (if (extra > 0) " beserta $extra sub-node-nya?" else "?"),
                        color = Danger, fontSize = 12.5.sp, lineHeight = 18.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        GhostBtn("Batal", { confirmDelete = false }, Modifier.weight(1f))
                        PrimaryBtn("Ya, hapus", onDelete, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

// ── Pemilih kategori: kosakata sebagai saran, teks bebas tetap boleh ──
@Composable
internal fun CategoryPicker(selected: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(AppBgMuted)
                .border(1.dp, AppBorder, RoundedCornerShape(10.dp))
                .clickable { open = !open }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(categoryColor(selected)))
            Text(selected.ifBlank { "Tanpa kategori" }, color = AppText, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Icon(if (open) RkrIcon.ChevronUp.vector() else RkrIcon.ChevronDown.vector(), null, tint = AppTextDim, modifier = Modifier.size(18.dp))
        }
        if (open) {
            Column(Modifier.heightIn(max = 230.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf("") + MindMapCategories.VOCABULARY).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { cat ->
                            val isSel = cat.equals(selected, ignoreCase = true)
                            val c = categoryColor(cat)
                            Row(
                                Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) c.copy(alpha = 0.15f) else AppBgMuted)
                                    .border(1.dp, if (isSel) c else AppBorder, RoundedCornerShape(10.dp))
                                    .clickable { onSelect(cat); open = false }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(c))
                                Text(cat.ifBlank { "Tanpa" }, color = if (isSel) AppText else AppTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            AppInput(custom, { custom = it.take(24) }, "Atau ketik kategori sendiri…")
            if (custom.isNotBlank()) GhostBtn("Pakai \"${custom.trim()}\"", { onSelect(MindMapCategories.normalize(custom)); custom = ""; open = false }, Modifier.fillMaxWidth())
        }
    }
}

// ── Dialog: tambah node ──
@Composable
internal fun AddNodeDialog(parentLabel: String, onConfirm: (String, String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    AppDialog("Tambah di \"${parentLabel.take(28)}\"", onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AppInput(text, { text = it.take(MindMapOps.MAX_LABEL) }, "Nama node (istilah singkat)")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EyebrowLabel("Kategori (opsional)")
                CategoryPicker(selected = category, onSelect = { category = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                GhostBtn("Batal", onDismiss, Modifier.weight(1f))
                PrimaryBtn("Tambah", { if (text.isNotBlank()) onConfirm(text, category) }, Modifier.weight(2f), enabled = text.isNotBlank())
            }
        }
    }
}

// ── Dialog: cross-link (pilih node tujuan, lalu jenis hubungan) ──
@Composable
internal fun LinkDialog(data: MindMapData, from: MindMapNode, onConfirm: (String, String) -> Unit, onDismiss: () -> Unit) {
    var target by remember { mutableStateOf<MindMapNode?>(null) }
    var query by remember { mutableStateOf("") }
    var relation by remember { mutableStateOf("") }
    val parents = remember(data) { MindMapOps.parentMap(data.root) }
    val candidates = remember(data, query, from.id) {
        MindMapOps.allNodes(data.root).filter {
            it.id != from.id && parents[it.id] != from.id && parents[from.id] != it.id &&
                (query.isBlank() || it.label.contains(query, ignoreCase = true))
        }
    }
    val picked = target
    AppDialog(if (picked == null) "Hubungkan ke…" else "Jenis hubungan", onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (picked == null) {
                Text("Pilih node tujuan untuk \"${from.label.take(30)}\". Hubungan silang paling berguna antar-cabang yang berbeda.", color = AppTextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                AppInput(query, { query = it }, "Cari node…")
                LazyColumn(Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(candidates, key = { it.id }) { n ->
                        val where = remember(n.id) { MindMapOps.pathTo(data.root, n.id).dropLast(1).joinToString(" › ") { it.label } }
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { target = n }.padding(horizontal = 8.dp, vertical = 7.dp)
                        ) {
                            Text(n.label, color = AppText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (where.isNotBlank()) Text(where, color = AppTextDim, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (candidates.isEmpty()) Text("Tidak ada node yang cocok.", color = AppTextDim, fontSize = 12.sp)
                GhostBtn("Batal", onDismiss, Modifier.fillMaxWidth())
            } else {
                Text("${from.label.take(26)}  →  ${picked.label.take(26)}", color = AppText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                AppInput(relation, { relation = it.take(MindMapOps.MAX_RELATION) }, "mis. memengaruhi (boleh kosong)")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MindMapCategories.RELATIONS.forEach { r ->
                        Text(
                            r, color = if (relation == r) AppAccent else AppTextMuted, fontSize = 11.5.sp,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(if (relation == r) AppAccent.copy(alpha = 0.14f) else AppBgMuted)
                                .clickable { relation = if (relation == r) "" else r }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    GhostBtn("Kembali", { target = null }, Modifier.weight(1f))
                    PrimaryBtn("Hubungkan", { onConfirm(picked.id, relation.trim()) }, Modifier.weight(2f))
                }
            }
        }
    }
}

@Composable
internal fun MindMapOutlineDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AppDialog("Tempel/Ketik Outline", onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(
                "Contoh format (kedalaman bebas, ikuti indentasi):\nKomputer\n  Hardware\n    CPU\n    RAM\n  Software\n    Sistem Operasi\n    Aplikasi",
                color = AppTextDim, fontSize = 11.sp
            )
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                placeholder = { Text("Tempel outline di sini…", fontSize = 13.sp) },
                minLines = 6, maxLines = 12,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AppAccent, unfocusedBorderColor = AppBorder,
                    focusedContainerColor = AppBgCard, unfocusedContainerColor = AppBgCard
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                GhostBtn("Batal", onDismiss, Modifier.weight(1f))
                PrimaryBtn("Susun", { if (text.isNotBlank()) onConfirm(text) }, Modifier.weight(2f), enabled = text.isNotBlank())
            }
        }
    }
}
