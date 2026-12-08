package com.ruangkerja.companion.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruangkerja.companion.data.db.*
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.util.MindMapOps
import com.ruangkerja.companion.viewmodel.AiState
import kotlinx.coroutines.flow.StateFlow
import com.ruangkerja.companion.ui.assets.*

// ── TAB: MIND MAP ─────────────────────────────────────────
// Peta POHON BEBAS kedalaman (spek Mind Map): ketuk node → detail (path, kategori, hubungan, rincian, cross-link);
// chevron di node = ciut/buka cabang; legenda kategori = filter; "Fokus" = tampilkan satu cabang saja; mode Edit =
// ubah/tambah/hapus/geser node, atur kategori & urutan, dan buat cross-link. Kepadatan tinggi ditangani lewat zoom,
// ciut/buka, fokus, dan filter — batas tampilan BUKAN batas struktur pengetahuan.
/**
 * [BARU, 3 Des — audit SOLID ISP batch 3] Seluruh yang dibutuhkan tab Mind Map dari luar: tiga aliran state dan dua belas aksi.
 * Dibuat dari AppViewModel di MainActivity (lewat ChapterDetailUi); tab ini tidak mengenal AppViewModel.
 */
internal class MindMapUi(
    val mindMap: StateFlow<MindMapData?>,
    val state: StateFlow<AiState>,
    val loading: StateFlow<Boolean>,
    val generate: (Chapter) -> Unit,
    val generateFromSummary: (Chapter) -> Unit,
    val generateFromOutline: (Chapter, outline: String) -> Unit,
    val startManual: (Chapter) -> Unit,
    val enrich: (Chapter) -> Unit,
    val clear: () -> Unit,
    val addNode: (parentId: String, label: String, category: String) -> Unit,
    val updateNode: (id: String, label: String, category: String, relation: String, ordered: Boolean, note: String) -> Unit,
    val deleteNode: (id: String) -> Unit,
    val moveNode: (id: String, delta: Int) -> Unit,
    val addLink: (from: String, to: String, relation: String) -> Unit,
    val deleteLink: (from: String, to: String) -> Unit
)

@Composable
// [UBAH, 3 Des — audit SOLID ISP batch 3] Dulu menerima AppViewModel utuh (15 anggota dipakai); kini [MindMapUi].
internal fun TabMindMap(ch: Chapter, mindMapUi: MindMapUi) {
    val mm by mindMapUi.mindMap.collectAsStateWithLifecycle()
    val mmState by mindMapUi.state.collectAsStateWithLifecycle()
    val loading by mindMapUi.loading.collectAsStateWithLifecycle()
    var editMode by remember { mutableStateOf(false) }
    var outlineDialog by remember { mutableStateOf(false) }

    // State tampilan per peta: id root berubah tiap peta baru dibuat/dihapus → semuanya kembali ke awal.
    val mapKey = mm?.root?.id
    var scale by remember(mapKey) { mutableFloatStateOf(1f) }
    var offset by remember(mapKey) { mutableStateOf(Offset.Zero) }
    var collapsed by remember(mapKey) { mutableStateOf(mm?.let { MindMapOps.defaultCollapsed(it) } ?: emptySet<String>()) }
    var focusId by remember(mapKey) { mutableStateOf<String?>(null) }
    var filter by remember(mapKey) { mutableStateOf<String?>(null) }
    var selectedId by remember(mapKey) { mutableStateOf<String?>(null) }
    var addParentId by remember(mapKey) { mutableStateOf<String?>(null) }
    var linkFromId by remember(mapKey) { mutableStateOf<String?>(null) }

    if (outlineDialog) {
        MindMapOutlineDialog(
            onConfirm = { text -> mindMapUi.generateFromOutline(ch, text); outlineDialog = false },
            onDismiss = { outlineDialog = false }
        )
    }

    if (mm == null) {
        Column(
            Modifier.fillMaxSize().padding(Spacing.lg).verticalScroll(rememberScrollState()).emptyEntrance(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            RkrIllustrationImage(RkrIllustration.EmptyMindMap)
            Spacer(Modifier.height(Spacing.md))
            Text("Belum ada mind map untuk bab ini", color = AppText, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text("Mind map ini menunjukkan struktur pengetahuan materi (konsep, bagian-bagiannya, dan hubungan antar-konsep), bukan alur pengerjaan.", color = AppTextMuted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = Spacing.md))
            mmState.error?.let {
                Spacer(Modifier.height(Spacing.sm))
                Text(it, color = Danger, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(Spacing.lg))

            // Jalur 1: algoritma dari ringkasan (offline, tanpa AI)
            OutlinedButton(
                onClick = { mindMapUi.generateFromSummary(ch) },
                enabled = ch.summary != null,
                shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AppBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText),
                modifier = Modifier.fillMaxWidth(0.85f)
            ) {
                Icon(RkrIcon.ContentMindMap.vector(), null, Modifier.size(14.dp)); Spacer(Modifier.width(8.dp))
                Text("Susun Otomatis dari Ringkasan", fontSize = 13.sp)
            }
            Text("Algoritma, tanpa AI — hierarki heading/bullet ringkasan dipertahankan sedalam teksnya", color = AppTextDim, fontSize = 10.5.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 3.dp, bottom = Spacing.sm))

            // Jalur 2: algoritma dari outline yang diketik sendiri
            OutlinedButton(
                onClick = { outlineDialog = true },
                shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AppBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText),
                modifier = Modifier.fillMaxWidth(0.85f)
            ) {
                Icon(RkrIcon.ListBullet.vector(), null, Modifier.size(14.dp)); Spacer(Modifier.width(8.dp))
                Text("Tempel/Ketik Outline Sendiri", fontSize = 13.sp)
            }
            Text("Algoritma, tanpa AI — cocok untuk struktur dari buku panduan", color = AppTextDim, fontSize = 10.5.sp, modifier = Modifier.padding(top = 3.dp, bottom = Spacing.sm))

            // Jalur 3: AI (butuh internet)
            OutlinedButton(
                onClick = { mindMapUi.generate(ch) },
                enabled = !loading && ch.summary != null,
                shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AppBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppTextMuted),
                modifier = Modifier.fillMaxWidth(0.85f)
            ) {
                if (loading) { CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = AppAccent); Spacer(Modifier.width(8.dp)); Text("Membuat mind map…", fontSize = 13.sp) }
                else { Icon(RkrIcon.Sparkles.vector(), null, Modifier.size(14.dp)); Spacer(Modifier.width(8.dp)); Text("Buat dengan AI", fontSize = 13.sp) }
            }
            Text("Butuh internet — AI menyusun struktur adaptif, kategori, urutan, dan hubungan antar-konsep", color = AppTextDim, fontSize = 10.5.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 3.dp, bottom = Spacing.sm))

            if (ch.summary == null) {
                Spacer(Modifier.height(2.dp))
                Text("Tips: buat ringkasan terlebih dahulu di tab Ringkasan supaya opsi otomatis & AI dapat digunakan.", color = AppTextDim, fontSize = 11.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(Spacing.sm))
            }

            // Jalur 4: manual sepenuhnya
            TextButton(onClick = { mindMapUi.startManual(ch); editMode = true }) {
                Icon(RkrIcon.Edit.vector(), null, Modifier.size(13.dp), tint = AppTextDim); Spacer(Modifier.width(6.dp))
                Text("Atau susun manual dari kosong", color = AppTextDim, fontSize = 12.5.sp)
            }
        }
        return
    }

    val data = mm!!
    val focusNode = focusId?.let { MindMapOps.find(data.root, it) }
    val displayRoot = focusNode ?: data.root
    val highlight = filter?.let { MindMapOps.matchingIds(data.root, it) }
    val selected = selectedId?.let { MindMapOps.find(data.root, it) }
    val nodeCount = remember(data) { MindMapOps.count(data.root) }

    Box(Modifier.fillMaxSize()) {
        var headerHeightPx by remember { mutableStateOf(0) }
        val density = LocalDensity.current

        // ── Header toolbar ──
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(AppBg)
                .zIndex(2f)
                .onSizeChanged { headerHeightPx = it.height }
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    EyebrowLabel("Mind Map")
                    Text("$nodeCount node" + if (data.links.isNotEmpty()) " · ${data.links.size} hubungan silang" else "", color = AppTextDim, fontSize = 10.5.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { editMode = !editMode }) {
                        Icon(if (editMode) RkrIcon.Success.vector() else RkrIcon.Edit.vector(), null, modifier = Modifier.size(14.dp), tint = if (editMode) AppAccent else AppTextDim)
                        Spacer(Modifier.width(4.dp)); Text(if (editMode) "Selesai" else "Edit", color = if (editMode) AppAccent else AppTextDim, fontSize = 12.sp)
                    }
                    TextButton(onClick = { mindMapUi.clear(); editMode = false }) { Text("Hapus", color = AppTextDim, fontSize = 12.sp) }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.md).padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { collapsed = MindMapOps.collapseAll(displayRoot) }) { Text("Ciutkan semua", color = AppTextDim, fontSize = 11.5.sp) }
                TextButton(onClick = { collapsed = emptySet() }) { Text("Buka semua", color = AppTextDim, fontSize = 11.5.sp) }
                if (editMode) Text("Ketuk node untuk mengubah", color = AppAccent, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp))
            }
            if (focusNode != null) {
                // Navigasi antar-level: ketuk salah satu tingkat di jalur untuk naik ke sana; "Seluruh peta" = kembali ke root.
                val trail = MindMapOps.pathTo(data.root, focusNode.id).drop(1)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Seluruh peta", color = AppAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(AppAccent.copy(alpha = 0.12f))
                            .clickable { focusId = null }.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    trail.forEachIndexed { i, step ->
                        Text("›", color = AppTextDim, fontSize = 12.sp)
                        if (i == trail.size - 1) {
                            Text(step.label, color = AppText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp))
                        } else {
                            Text(
                                step.label, color = AppTextMuted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 120.dp).clip(RoundedCornerShape(8.dp)).clickable { focusId = step.id }.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            mmState.error?.let {
                Text(it, color = Danger, fontSize = 11.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = Spacing.lg, vertical = 4.dp))
            }
        }

        // ── Canvas ──
        val topPad = with(density) { headerHeightPx.toDp() }
        MindMapCanvasView(
            root = displayRoot,
            links = data.links,
            collapsed = collapsed,
            highlightIds = highlight,
            modifier = Modifier.fillMaxSize().padding(top = topPad, bottom = 72.dp),
            onNodeClick = { selectedId = it.id },
            onToggleCollapse = { id -> collapsed = if (id in collapsed) collapsed - id else collapsed + id },
            scale = scale, offset = offset,
            onTransform = { pan, zoom -> scale = (scale * zoom).coerceIn(0.3f, 2.5f); offset += pan }
        )

        // ── Kontrol bawah ──
        if (!editMode) {
            MindMapLegend(
                categories = MindMapOps.categoriesUsed(data.root),
                selected = filter,
                onSelect = { filter = it },
                modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.md)
            )
        } else {
            OutlinedButton(
                onClick = { addParentId = displayRoot.id },
                modifier = Modifier.align(Alignment.BottomStart).padding(Spacing.md),
                shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AppBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppTextMuted, containerColor = AppBgCard)
            ) {
                Icon(RkrIcon.Add.vector(), null, Modifier.size(14.dp)); Spacer(Modifier.width(7.dp)); Text("Tambah Cabang", fontSize = 13.sp)
            }
        }
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.md),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!editMode) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(AppBgCard)
                        .border(1.dp, AppAccent.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                        .clickable(enabled = !loading) { mindMapUi.enrich(ch) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 2.dp, color = AppAccent)
                        Text("Memproses…", color = AppTextDim, fontSize = 12.sp)
                    } else {
                        Icon(RkrIcon.Sparkles.vector(), null, modifier = Modifier.size(14.dp), tint = AppAccent)
                        Text("Lengkapi dengan AI", color = AppAccent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            MindMapZoomBar(
                zoomPercent = (scale * 100).toInt(),
                onZoomOut = { scale = (scale - 0.2f).coerceAtLeast(0.3f) },
                onZoomIn  = { scale = (scale + 0.2f).coerceAtMost(2.5f) },
                onFit     = { scale = 1f; offset = Offset.Zero }
            )
        }
    }

    // ── Lembar detail / edit node ──
    if (selected != null) {
        if (editMode) {
            NodeEditSheet(
                data = data, node = selected,
                onDismiss = { selectedId = null },
                onSave = { label, category, relation, ordered, note -> mindMapUi.updateNode(selected.id, label, category, relation, ordered, note) },
                onAddChild = { addParentId = selected.id },
                onLink = { linkFromId = selected.id },
                onMove = { delta -> mindMapUi.moveNode(selected.id, delta) },
                onDelete = { mindMapUi.deleteNode(selected.id); selectedId = null },
                onDeleteLink = { from, to -> mindMapUi.deleteLink(from, to) }
            )
        } else {
            NodeDetailSheet(
                data = data, node = selected,
                canFocus = selected.children.isNotEmpty() && selected.id != displayRoot.id,
                onDismiss = { selectedId = null },
                onFocus = { focusId = selected.id; selectedId = null; offset = Offset.Zero; scale = 1f },
                onAddChild = { addParentId = selected.id },
                onEdit = { editMode = true }
            )
        }
    }

    addParentId?.let { parentId ->
        val parent = MindMapOps.find(data.root, parentId)
        if (parent == null) addParentId = null else {
            AddNodeDialog(
                parentLabel = parent.label,
                onConfirm = { label, category ->
                    mindMapUi.addNode(parentId, label, category)
                    collapsed = collapsed - parentId   // buka induknya supaya node baru langsung terlihat
                    addParentId = null
                },
                onDismiss = { addParentId = null }
            )
        }
    }

    linkFromId?.let { fromId ->
        val from = MindMapOps.find(data.root, fromId)
        if (from == null) linkFromId = null else {
            LinkDialog(
                data = data, from = from,
                onConfirm = { toId, relation -> mindMapUi.addLink(fromId, toId, relation); linkFromId = null },
                onDismiss = { linkFromId = null }
            )
        }
    }
}
