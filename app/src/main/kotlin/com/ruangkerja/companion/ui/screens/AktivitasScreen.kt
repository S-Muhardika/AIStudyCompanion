package com.ruangkerja.companion.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruangkerja.companion.data.db.Chapter
import com.ruangkerja.companion.data.db.Draft
import com.ruangkerja.companion.data.db.Material
import com.ruangkerja.companion.data.db.Task
import com.ruangkerja.companion.data.db.Workspace
import com.ruangkerja.companion.ui.components.AppHeader
import com.ruangkerja.companion.ui.components.EmptyHint
import com.ruangkerja.companion.ui.components.EmptyView
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.util.DateUtils
import com.ruangkerja.companion.util.draftDisplayTitle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.StateFlow

// ═══════════════════════════════════════════════════════════════════════════════════════════
// [DIBANGUN, 26 Nov — permintaan William: "Buat halaman aktivitas jadi layak gini, yang sekarang
// masih kosong" + screenshot rancangan] Tab "Aktivitas": 4 kartu statistik (Materi, Catatan,
// Ringkasan, Tugas Selesai), chip filter, dan linimasa per hari (Hari Ini / Kemarin / tanggal)
// untuk 7 hari terakhir.
//
// ASAL DATA — PENTING DIBACA: app ini TIDAK punya tabel/log aktivitas. Linimasa di sini
// DITURUNKAN dari stempel waktu yang sudah ada di data (createdAt/updatedAt), tanpa mengubah
// skema atau menambah penyimpanan baru. Konsekuensinya, ada pendekatan yang SENGAJA dipilih dan
// perlu diketahui:
//   1. SATU BARIS PER ITEM. Materi/draft yang dibuat dalam 7 hari tampil sekali ("Menambahkan"),
//      pada waktu dibuat — edit sesudahnya tidak jadi baris baru. Materi/draft yang dibuat
//      SEBELUM jendela tapi diubah di dalamnya tampil sebagai "Memperbarui" pada waktu
//      updatedAt terakhir.
//   2. "Diubah" = updatedAt lebih dari 60 detik setelah createdAt. updatedAt juga ikut berubah
//      kalau item cuma ditandai favorit / disinkron dari perangkat lain, jadi sesekali ada baris
//      "Memperbarui" yang sebenarnya bukan edit isi.
//   3. Bab (Chapter) menyimpan catatan DAN ringkasan dalam SATU baris data dengan SATU updatedAt,
//      jadi tidak bisa dibedakan mana yang diubah. Aturannya: hanya catatan terisi → "Catatan";
//      hanya ringkasan terisi → "Ringkasan"; dua-duanya terisi → jenis "Lainnya" (muncul hanya
//      di filter Semua, TIDAK dihitung di kartu statistik); keduanya kosong → tidak ditampilkan.
//      Membuat peta pikiran juga menyentuh updatedAt bab, jadi bisa tercatat sebagai
//      "Memperbarui ringkasan".
//   4. "Menyelesaikan tugas" memakai updatedAt tugas berstatus Selesai sebagai perkiraan waktu
//      selesai (tidak ada stempel waktu selesai khusus). Mengubah tugas selesai itu belakangan
//      (mis. sinkron kalender) menggeser waktunya.
// Angka di kartu statistik = jumlah baris jenis itu pada 7 hari terakhir (bukan total seumur
// hidup). Zona waktu = zona perangkat, sama seperti DateUtils.formatDisplayDate.
// [BELUM DIUJI DI COMPILER]
// ═══════════════════════════════════════════════════════════════════════════════════════════

private enum class ActType { MATERI, CATATAN, RINGKASAN, TUGAS, LAINNYA }
private enum class ActTarget { NONE, CHAPTER, DRAFT, TASKS }

private data class ActEvent(
    val key: String,
    val type: ActType,
    val at: Long,
    val title: String,
    val subtitle: String,
    val target: ActTarget,
    val targetId: String? = null,
    val taskDone: Boolean = false
)

private const val ACT_WINDOW_DAYS = 7L
private const val ACT_EDIT_THRESHOLD_MS = 60_000L
private val ActViolet = Color(0xFF8B5CF6)
private val ActTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun actColor(t: ActType): Color = when (t) {
    ActType.MATERI -> AppAccent
    ActType.CATATAN -> Warn
    ActType.RINGKASAN -> ActViolet
    ActType.TUGAS -> Success
    ActType.LAINNYA -> AppTextMuted
}

private fun actIcon(t: ActType): ImageVector = when (t) {
    ActType.MATERI -> Icons.Outlined.Description
    ActType.CATATAN -> Icons.Outlined.EditNote
    ActType.RINGKASAN -> Icons.Outlined.AutoAwesome
    ActType.TUGAS -> Icons.Outlined.TaskAlt
    ActType.LAINNYA -> Icons.Outlined.History
}

private fun joinSub(action: String, ctx: String?): String =
    if (ctx.isNullOrBlank()) action else "$action · $ctx"

/** Menurunkan daftar kejadian 7 hari terakhir dari data yang ada (lihat catatan di atas). */
private fun buildActivityEvents(
    workspaces: List<Workspace>,
    chapters: List<Chapter>,
    materials: List<Material>,
    drafts: List<Draft>,
    tasks: List<Task>,
    zone: ZoneId
): List<ActEvent> {
    val today = DateUtils.currentInstant().atZone(zone).toLocalDate()
    val cutoff = today.minusDays(ACT_WINDOW_DAYS - 1).atStartOfDay(zone).toInstant().toEpochMilli()
    val wsName = workspaces.associate { it.id to it.name }
    val chById = chapters.associateBy { it.id }
    val out = ArrayList<ActEvent>()

    fun chapterName(c: Chapter): String = c.name.ifBlank { "(Tanpa Judul Bab)" }
    fun chapterContext(chapterId: String): String? {
        val c = chById[chapterId] ?: return null
        val w = wsName[c.workspaceId]
        return if (w.isNullOrBlank()) chapterName(c) else "${chapterName(c)} · $w"
    }

    for (m in materials) {
        val chapterKnown = chById.containsKey(m.chapterId)
        val target = if (chapterKnown) ActTarget.CHAPTER else ActTarget.NONE
        val title = m.title.ifBlank { "Materi tanpa judul" }
        val ctx = chapterContext(m.chapterId)
        if (m.createdAt >= cutoff) {
            out.add(ActEvent("m-${m.id}", ActType.MATERI, m.createdAt, title, joinSub("Menambahkan materi", ctx), target, m.chapterId))
        } else if (m.updatedAt >= cutoff && m.updatedAt - m.createdAt > ACT_EDIT_THRESHOLD_MS) {
            out.add(ActEvent("m-${m.id}", ActType.MATERI, m.updatedAt, title, joinSub("Memperbarui materi", ctx), target, m.chapterId))
        }
    }

    for (c in chapters) {
        if (c.updatedAt < cutoff || c.updatedAt - c.createdAt <= ACT_EDIT_THRESHOLD_MS) continue
        val hasNotes = c.notes.isNotBlank()
        val hasSummary = !c.summary.isNullOrBlank()
        val type: ActType
        val action: String
        if (hasNotes && !hasSummary) { type = ActType.CATATAN; action = "Memperbarui catatan bab" }
        else if (hasSummary && !hasNotes) { type = ActType.RINGKASAN; action = "Memperbarui ringkasan" }
        else if (hasNotes && hasSummary) { type = ActType.LAINNYA; action = "Memperbarui catatan/ringkasan" }
        else continue
        out.add(ActEvent("c-${c.id}", type, c.updatedAt, chapterName(c), joinSub(action, wsName[c.workspaceId]), ActTarget.CHAPTER, c.id))
    }

    for (d in drafts) {
        if (d.title.isBlank() && d.content.isBlank()) continue
        val title = draftDisplayTitle(d)
        if (d.createdAt >= cutoff) {
            out.add(ActEvent("d-${d.id}", ActType.CATATAN, d.createdAt, title, "Membuat catatan cepat", ActTarget.DRAFT, d.id))
        } else if (d.updatedAt >= cutoff && d.updatedAt - d.createdAt > ACT_EDIT_THRESHOLD_MS) {
            out.add(ActEvent("d-${d.id}", ActType.CATATAN, d.updatedAt, title, "Memperbarui catatan cepat", ActTarget.DRAFT, d.id))
        }
    }

    for (t in tasks) {
        val wsLabel = t.workspaceId?.let { wsName[it] }
        if (t.createdAt >= cutoff) {
            val deadlineText = if (t.deadline.isNotBlank()) "Tenggat ${DateUtils.formatDeadlineDisplay(t.deadline)}" else null
            val ctx = listOfNotNull(wsLabel?.takeIf { it.isNotBlank() }, deadlineText).joinToString(" · ")
            out.add(ActEvent("t-new-${t.id}", ActType.TUGAS, t.createdAt, t.title, joinSub("Menambahkan tugas", ctx), ActTarget.TASKS))
        }
        if (t.status == 2 && t.updatedAt >= cutoff) {
            out.add(ActEvent("t-done-${t.id}", ActType.TUGAS, t.updatedAt, t.title, joinSub("Menyelesaikan tugas", wsLabel), ActTarget.TASKS, taskDone = true))
        }
    }

    return out.sortedByDescending { it.at }
}

@Composable
// [UBAH, 30 Nov — audit SOLID ISP] Dulu menerima AppViewModel utuh (6 anggota dipakai); kini lima aliran data dan aksi membuka draft.
fun AktivitasScreen(
    workspacesFlow: StateFlow<List<Workspace>>,
    chaptersFlow: StateFlow<List<Chapter>>,
    materialsFlow: StateFlow<List<Material>>,
    draftsFlow: StateFlow<List<Draft>>,
    tasksFlow: StateFlow<List<Task>>,
    onOpenDraft: (Draft) -> Unit,
    onOpenChapter: (String) -> Unit,
    onOpenTasks: () -> Unit
) {
    val workspaces by workspacesFlow.collectAsStateWithLifecycle()
    val chapters by chaptersFlow.collectAsStateWithLifecycle()
    val materials by materialsFlow.collectAsStateWithLifecycle()
    val drafts by draftsFlow.collectAsStateWithLifecycle()
    val tasks by tasksFlow.collectAsStateWithLifecycle()

    val zone = remember { ZoneId.systemDefault() }
    val events = remember(workspaces, chapters, materials, drafts, tasks) {
        buildActivityEvents(workspaces, chapters, materials, drafts, tasks, zone)
    }

    var filter by remember { mutableStateOf<ActType?>(null) }

    val countMateri = events.count { it.type == ActType.MATERI }
    val countCatatan = events.count { it.type == ActType.CATATAN }
    val countRingkasan = events.count { it.type == ActType.RINGKASAN }
    val countTugasSelesai = events.count { it.taskDone }

    val shown = if (filter == null) events else events.filter { it.type == filter }
    val today = DateUtils.currentInstant().atZone(zone).toLocalDate()
    val grouped = shown.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }

    Scaffold(
        containerColor = AppBg,
        topBar = { AppHeader(title = "Aktivitas", subtitle = "Riwayat aktivitasmu di RKR.") }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(Spacing.lg, Spacing.xs, Spacing.lg, Spacing.xxl)
        ) {
            item(key = "stats") {
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    ActStatCard(ActType.MATERI, countMateri, "Materi", { filter = ActType.MATERI }, Modifier.weight(1f).fillMaxHeight())
                    ActStatCard(ActType.CATATAN, countCatatan, "Catatan", { filter = ActType.CATATAN }, Modifier.weight(1f).fillMaxHeight())
                    ActStatCard(ActType.RINGKASAN, countRingkasan, "Ringkasan", { filter = ActType.RINGKASAN }, Modifier.weight(1f).fillMaxHeight())
                    ActStatCard(ActType.TUGAS, countTugasSelesai, "Tugas Selesai", { filter = ActType.TUGAS }, Modifier.weight(1f).fillMaxHeight())
                }
            }

            item(key = "chips") {
                Row(
                    Modifier.fillMaxWidth().padding(top = Spacing.md).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    listOf<Pair<ActType?, String>>(
                        null to "Semua",
                        ActType.MATERI to "Materi",
                        ActType.CATATAN to "Catatan",
                        ActType.RINGKASAN to "Ringkasan",
                        ActType.TUGAS to "Tugas"
                    ).forEach { (v, l) ->
                        FilterChip(
                            selected = filter == v, onClick = { filter = v },
                            label = { Text(l, fontSize = 12.sp, fontWeight = if (filter == v) FontWeight.SemiBold else FontWeight.Normal) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AppAccent, selectedLabelColor = MaterialTheme.colorScheme.onPrimary, containerColor = AppBgMuted, labelColor = AppTextMuted),
                            border = FilterChipDefaults.filterChipBorder(enabled = true, selected = filter == v, borderColor = AppBorder, selectedBorderColor = AppAccent)
                        )
                    }
                }
            }

            if (events.isEmpty()) {
                item(key = "empty-all") {
                    Box(Modifier.fillMaxWidth().padding(top = Spacing.xl), contentAlignment = Alignment.Center) {
                        EmptyView(
                            Icons.Outlined.History,
                            "Belum ada aktivitas",
                            "Materi, catatan, ringkasan, dan tugas yang dibuat atau diperbarui dalam 7 hari terakhir akan muncul di sini."
                        )
                    }
                }
            } else if (shown.isEmpty()) {
                item(key = "empty-filter") {
                    EmptyHint(Icons.Outlined.History, "Belum ada aktivitas untuk filter ini.", modifier = Modifier.padding(top = Spacing.xl))
                }
            } else {
                grouped.forEach { (date, dayEvents) ->
                    val dayLabel = when {
                        date == today -> "Hari Ini"
                        date == today.minusDays(1) -> "Kemarin"
                        else -> DateUtils.formatDisplayDate(dayEvents.first().at)
                    }
                    item(key = "h-$date") {
                        Text(
                            dayLabel, color = AppText, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = Spacing.lg, bottom = Spacing.sm)
                        )
                    }
                    itemsIndexed(dayEvents, key = { _, e -> e.key }) { index, e ->
                        ActivityRow(
                            e = e,
                            isLastInDay = index == dayEvents.lastIndex,
                            timeText = Instant.ofEpochMilli(e.at).atZone(zone).format(ActTimeFormat),
                            onClick = {
                                when (e.target) {
                                    ActTarget.CHAPTER -> e.targetId?.let { onOpenChapter(it) }
                                    ActTarget.DRAFT -> drafts.firstOrNull { it.id == e.targetId }?.let { onOpenDraft(it) }
                                    ActTarget.TASKS -> onOpenTasks()
                                    ActTarget.NONE -> {}
                                }
                            }
                        )
                    }
                }
                item(key = "footer") {
                    Text(
                        "Menampilkan aktivitas $ACT_WINDOW_DAYS hari terakhir",
                        color = AppTextDim, fontSize = 11.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.lg)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActStatCard(type: ActType, value: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = actColor(type)
    val shape = RoundedCornerShape(Radius.card)
    Column(
        modifier
            .clip(shape)
            .background(AppBgCard)
            .border(1.dp, AppBorder, shape)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.md, horizontal = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(actIcon(type), null, tint = color, modifier = Modifier.size(16.dp))
        }
        Text(value.toString(), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppText)
        Text(label, fontSize = 10.5.sp, color = AppTextMuted, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 13.sp)
    }
}

@Composable
private fun ActivityRow(e: ActEvent, isLastInDay: Boolean, timeText: String, onClick: () -> Unit) {
    val color = actColor(e.type)
    val shape = RoundedCornerShape(Radius.card)
    val canOpen = e.target != ActTarget.NONE
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        // Kolom kiri: lingkaran ikon + garis penghubung vertikal ke baris berikutnya di hari yang sama.
        Box(Modifier.width(32.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            if (!isLastInDay) {
                Box(Modifier.padding(top = 34.dp).width(2.dp).fillMaxHeight().background(AppBorder))
            }
            Box(Modifier.size(32.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(actIcon(e.type), null, tint = color, modifier = Modifier.size(17.dp))
            }
        }
        Spacer(Modifier.width(Spacing.md))
        Row(
            Modifier
                .weight(1f)
                .padding(bottom = Spacing.sm)
                .clip(shape)
                .background(AppBgCard)
                .border(1.dp, AppBorder, shape)
                .then(if (canOpen) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = Spacing.md, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(e.title, color = AppText, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(e.subtitle, color = AppTextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(timeText, color = AppTextDim, fontSize = 11.sp)
            if (canOpen) Icon(Icons.Default.ChevronRight, null, tint = AppTextDim, modifier = Modifier.size(16.dp))
        }
    }
}
