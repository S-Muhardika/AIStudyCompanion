package com.ruangkerja.companion.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruangkerja.companion.data.db.*
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.assets.*
import com.ruangkerja.companion.ui.theme.*

// [PECAH, 21 Nov — Kelompok A audit SOLID] Seluruh isi file ini TADINYA bagian dari
// WorkspaceListScreen.kt (composable BerandaDashboard + semua sub-bagiannya) — dipindah ke file
// terpisah ini SEMATA-MATA buat ngecilin ukuran WorkspaceListScreen.kt yang sebelumnya 1087 baris
// jadi dua file yang lebih kecil & fokus satu tanggung jawab (SRP), BUKAN perubahan tampilan/
// perilaku apa pun. Isi tiap composable DISALIN APA ADANYA (copy-paste), nol ubahan logic.
// `BerandaDashboard` & `MateriTerbaruRow` DIUBAH visibility dari `private` jadi `internal` (satu-
// satunya perubahan non-kosmetik di sini) karena sekarang dipanggil LINTAS FILE dari
// WorkspaceListScreen.kt (top-level `private` di Kotlin itu scope-nya PER FILE, bukan per
// package) — project ini single-module jadi `internal` otomatis kebaca di semua file app ini,
// pola sama persis kayak CompletionRing (ProgressScreen.kt) atau JadwalEntryRow (sekarang di
// CommonComponents.kt, lihat catatan di sana). Composable turunan yang CUMA dipanggil di dalam
// file ini sendiri (GreetingHeader, TodoHariIniSection/Row, ProgresRingRow, AksesCepatRow/Item,
// LanjutkanCard, MateriTerbaruSection/RowItem, JadwalHariIniSection/TimelineRow) TETAP `private`
// — nol ubahan visibility buat yang ini. `WorkspaceKamuHeader` SENGAJA TIDAK ikut pindah ke sini
// — dia dipanggil langsung dari badan WorkspaceListScreen (bukan dari dalam BerandaDashboard) dan
// lebih ke daftar Ruang Kerja (toggle Grid/List-nya), jadi tetap tinggal di sana.
// [TIDAK DIUJI DI COMPILER] sama kayak seluruh ronde Kelompok A — lihat CHANGELOG.

// [BARU, 16 Nov — redesain Beranda] Dasbor baru: Progres (reuse CompletionRing dari
// ProgressScreen.kt — diubah `internal`, lihat catatan di sana), Akses Cepat (Workspace→buka
// pencarian, AI→lanjut ke bab terakhir dibuka), "Lanjutkan" (bab terakhir dibuka), dan "Jadwal
// Hari Ini" (ScheduleEntry BARU + Task yang deadline-nya hari ini, digabung satu daftar).
//
// Desain referensi William (board "RKR Ruang Kerja Ringkas") dipakai buat STRUKTUR dasbornya
// (ring+akses cepat+kartu lanjut+jadwal), TAPI semua teks berbau "belajar" diganti jadi netral
// sesuai instruksi eksplisit William ("RKR bukan aplikasi belajar") — makanya judul-judul di
// bawah cuma "Progres"/"Lanjutkan", bukan "Progres Belajar"/"Lanjutkan Belajar" kayak referensi
// aslinya. Kalender & Catatan di desain referensi SENGAJA tidak diikutin (dikonfirmasi William:
// "itu cuma kesalahan desain", Catatan udah ada di dalam Bab/Workspace).

// [UBAH TOTAL, 18-19 Nov — redesain Beranda tahap 2, Gambar 2] Urutan section BARU: salam+
// tagline → Progres (TETAP, lihat alasan di AktivitasScreen.kt kenapa Aktivitas jadi placeholder
// kosong) → Todo Hari Ini (checklist Task INTERAKTIF, BARU — dulu Task hari-ini cuma ditampilin
// statis digabung ke Jadwal Hari Ini, sekarang dipisah + bisa dicentang langsung) → Akses Cepat
// (BARU: Draft/Favorit/Kalender/Todo List, ganti Workspace/AI versi lama — lihat AksesCepatRow)
// → Lanjutkan (TETAP, nol ubahan) → Materi Terbaru (BARU, lintas-workspace) → Jadwal Hari Ini
// (gaya TIMELINE, SEKARANG murni ScheduleEntry — tugas hari-ini udah pindah ke Todo Hari Ini).
@Composable
internal fun BerandaDashboard(
    greeting: String,
    doneTasks: Int,
    activeTasks: Int,
    completionRatio: Float,
    lastChapterCard: Pair<Chapter, Workspace>?,
    tasks: List<Task>,
    tasksToday: List<Task>,
    todayScheduleEntries: List<ScheduleEntry>,
    materiTerbaru: List<MateriTerbaruRow>,
    onOpenChapter: (String) -> Unit,
    onToggleTask: (Task) -> Unit,
    onOpenDraft: () -> Unit,
    onOpenFavorit: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenTasks: () -> Unit,
    onAddSchedule: () -> Unit,
    onEditSchedule: (ScheduleEntry) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        GreetingHeader(greeting)
        ProgresRingRow(doneTasks, activeTasks, completionRatio)
        TodoHariIniSection(tasksToday, onToggleTask)
        AksesCepatRow(onOpenDraft, onOpenFavorit, onOpenSchedule, onOpenTasks)
        lastChapterCard?.let { (ch, ws) -> LanjutkanCard(ch, ws, tasks) { onOpenChapter(ch.id) } }
        MateriTerbaruSection(materiTerbaru, onOpenChapter)
        JadwalHariIniSection(todayScheduleEntries, onAddSchedule, onEditSchedule)
    }
}

/** Baris data materi terbaru LINTAS workspace (BARU, 18-19 Nov) — nama Bab/Ruang-Kerja induk
 *  SUDAH diresolve sebelum sampai sini (lihat `materiTerbaru` di WorkspaceListScreen), biar
 *  Composable-nya sendiri nggak perlu tau soal lookup map sama sekali. */
internal data class MateriTerbaruRow(val material: Material, val chapterName: String, val workspaceName: String)

/** Salam + tagline (BARU, 18-19 Nov, gantiin teks "Ruang Kerja" di header lama yang sekarang
 *  jadi wordmark "RKR" doang). `greeting` ("Selamat pagi"/dst) dihitung di WorkspaceListScreen
 *  (nol ubahan logic-nya, cuma PINDAH dari header ke sini). [UBAH, 6 Des — v2.2.111] `greeting` sekarang
 *  memuat nama depan pengguna yang sudah masuk ("Selamat pagi, William"); tanpa login tetap tanpa nama. Nama dirangkai
 *  di WorkspaceListScreen dari profil akun (data/profile), bukan dari AuthUser. */
@Composable
private fun GreetingHeader(greeting: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(greeting, color = AppTextMuted, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        Text(
            "Ini ringkasan aktivitasmu hari ini.", color = AppText, fontSize = 19.sp, fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp, modifier = Modifier.padding(top = 1.dp)
        )
    }
}

/** "Todo Hari Ini" (BARU, 18-19 Nov) — checklist INTERAKTIF buat Task yang deadline-nya hari
 *  ini (data `tasksToday` SAMA PERSIS kayak yang dulu dipakai statis di Jadwal Hari Ini, nol
 *  ubahan filter/sumber data). BEDA dari sebelumnya: baris di sini bisa DIKETUK buat nyentang
 *  (reuse vm.toggleTask lewat callback onToggle, pola identik TaskScreen.kt). */
@Composable
private fun TodoHariIniSection(tasksToday: List<Task>, onToggle: (Task) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        EyebrowLabel("Todo Hari Ini")
        if (tasksToday.isEmpty()) {
            EmptyHint(RkrIcon.TodoList.vector(), "Tidak ada tugas dengan tenggat hari ini.", modifier = Modifier.padding(top = 2.dp))
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card)).background(AppBgCard).border(1.dp, AppBorder, RoundedCornerShape(Radius.card))) {
                tasksToday.forEachIndexed { idx, t ->
                    if (idx > 0) HorizontalDivider(color = AppBorder.copy(alpha = 0.4f))
                    TodoHariIniRow(t, onToggle)
                }
            }
        }
    }
}

@Composable
private fun TodoHariIniRow(task: Task, onToggle: (Task) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onToggle(task) }.padding(horizontal = Spacing.lg, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            if (task.status == 2) RkrIcon.Success.vector() else RkrIcon.Radio.vector(),
            null, tint = if (task.status == 2) Success else AppTextMuted, modifier = Modifier.size(20.dp)
        )
        Text(
            task.title, color = if (task.status == 2) AppTextDim else AppText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            textDecoration = if (task.status == 2) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Kartu ringkasan Progres — ring-nya REUSE CompletionRing dari ProgressScreen.kt (satu
 *  package yang sama, lihat catatan `internal` di sana), BUKAN implementasi Canvas baru yang
 *  kebetulan mirip. Isinya sengaja identik sama hero row tab Progres (done/aktif), cuma versi
 *  ringkas buat Beranda. */
// [UBAH, 23 Nov — laporan William: kartu Progres di Beranda kegedean] Ring dikecilin lewat
// parameter baru CompletionRing(size/stroke/fontSize) — lihat ProgressScreen.kt, tab Progres
// sendiri NOL berubah (dia manggil CompletionRing tanpa parameter ini). Padding kartu & font teks
// di kolom kanan ikut dikecilin proporsional. [CATATAN JUJUR] tebakan terbaik, belum diukur di
// device beneran — gampang disetel lagi kalau masih kurang/kelebihan kecil.
@Composable
private fun ProgresRingRow(done: Int, active: Int, ratio: Float) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        EyebrowLabel("Progres")
        Row(
            Modifier.fillMaxWidth().background(AppBgCard, RoundedCornerShape(Radius.card)).border(1.dp, AppBorder, RoundedCornerShape(Radius.card)).padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            CompletionRing(ratio, size = 64.dp, stroke = 6.dp, fontSize = 14.sp)
            Column {
                Text("Selesai", color = AppTextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("$done Tugas", color = AppText, fontSize = 16.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(4.dp))
                Text("Aktif", color = AppTextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("$active Tugas", color = AppAccent, fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

// [UBAH TOTAL, 18-19 Nov — redesain Beranda tahap 2] Dulu Workspace/AI (2 item), sekarang
// Draft/Favorit/Kalender/Todo List (4 item) — persis instruksi William: "Ganti ke Draft/Favorit/
// Kalender/Todo List". Workspace & AI TIDAK hilang dari app, cuma akses-nya pindah:
//   - Workspace: sekarang section "Workspace Kamu" di bawah LanjutkanCard (lihat
//     WorkspaceKamuHeader) — daftarnya ITU SENDIRI Beranda ini, jadi "akses cepat" lewat search
//     di atasnya sudah cukup, Akses Cepat gak perlu nunjuk ke situ lagi.
//   - AI: SEKARANG TIDAK ADA pintu masuk global sama sekali (TIDAK dari tab, TIDAK dari Akses
//     Cepat, TIDAK dari kartu Beranda) — murni lewat tab Diskusi di dalam sebuah Bab, sesuai
//     instruksi eksplisit William: "Cuma lewat dalam sebuah Bab (buka Bab → tab Diskusi)".
//
// [BELUM DIUJI/asumsi, lihat CHANGELOG] Pemetaan 4 tombol ini ke tujuan konkretnya ASUMSI saya
// sendiri (belum dikonfirmasi eksplisit satu-satu oleh William):
//   - Draft   → buka drawer yang SUDAH ADA (isinya daftar Draft, sama kayak tombol Menu header
//     versi lama).
//   - Favorit → layar Favorit BARU (rute "favorit").
//   - Kalender→ layar Jadwal/Kalender PENUH BARU (rute "schedule"), BUKAN cuma scroll ke Jadwal
//     Hari Ini yang udah ada di Beranda.
//   - Todo List → [UBAH, 26 Nov] tab Jadwal, chip "Tugas" (halaman Tugas lama sudah dipensiunkan) —
//     BEDA dari "Todo Hari Ini" checklist di atas (yang itu cuma tugas tenggat HARI INI, yang ini
//     SEMUA tugas).
@Composable
private fun AksesCepatRow(onDraft: () -> Unit, onFavorit: () -> Unit, onKalender: () -> Unit, onTodoList: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        EyebrowLabel("Akses Cepat")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AksesCepatItem(RkrIcon.Draft.vector(), "Draft", Modifier.weight(1f), onClick = onDraft)
            AksesCepatItem(RkrIcon.Favorite.vector(), "Favorit", Modifier.weight(1f), onClick = onFavorit)
            AksesCepatItem(RkrIcon.Calendar.vector(), "Kalender", Modifier.weight(1f), onClick = onKalender)
            AksesCepatItem(RkrIcon.TodoList.vector(), "Todo List", Modifier.weight(1f), onClick = onTodoList)
        }
    }
}

// [UBAH, 23 Nov — laporan William: 4 kotak Akses Cepat kegedean] Padding/ikon/teks dikecilin
// proporsional. [CATATAN JUJUR] tebakan terbaik, belum diukur di device beneran.
@Composable
private fun AksesCepatItem(icon: ImageVector, label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(Radius.card))
            .background(AppBgCard)
            .border(1.dp, AppBorder.copy(alpha = if (enabled) 0.5f else 0.25f), RoundedCornerShape(Radius.card))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = if (enabled) AppAccent else AppTextDim, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = if (enabled) AppText else AppTextDim, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Kartu "Lanjutkan" — bab terakhir dibuka. Bar progres di sini JUJUR representasinya: rasio
 *  tugas selesai di RUANG KERJA bab ini berada (bukan progres per-bab, yang memang belum ada
 *  datanya sama sekali di model data — lihat catatan audit soal ini). Label teksnya sengaja
 *  eksplisit "...di ruang kerja ini" biar gak kesan presisi per-bab yang sebenarnya gak ada. */
@Composable
private fun LanjutkanCard(chapter: Chapter, workspace: Workspace, tasks: List<Task>, onClick: () -> Unit) {
    val wsTasks = remember(tasks, workspace.id) { tasks.filter { it.workspaceId == workspace.id } }
    val wsDone = wsTasks.count { it.status == 2 }
    val wsTotal = wsTasks.size
    val ratio = if (wsTotal > 0) wsDone.toFloat() / wsTotal else 0f
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(AppAccentSoft)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = 10.dp)
    ) {
        // [UBAH, 26 Nov — laporan William: kartu "Lanjutkan" terlalu besar dibanding kartu lain]
        // Padding Spacing.lg(16dp) → md(12dp) horizontal/10dp vertikal (sama skala kartu Progres &
        // Akses Cepat), jarak antar teks dirapatkan, judul 16→14sp, bar progres 6→4dp. Isi/logic
        // NOL diubah. [CATATAN JUJUR] ukuran tebakan proporsional, belum diukur di device.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("LANJUTKAN", color = AppAccent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            Icon(RkrIcon.ChevronRight.vector(), null, tint = AppAccent, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(chapter.name, color = AppText, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Text(workspace.name, color = AppTextMuted, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(top = 1.dp))
        if (wsTotal > 0) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { if (ratio > 0f) ratio else 0.02f },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
                color = AppAccent, trackColor = AppBg
            )
            Text("$wsDone/$wsTotal tugas selesai di ruang kerja ini", color = AppTextDim, fontSize = 10.sp, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

/** "Materi Terbaru" (BARU, 18-19 Nov) — lintas SEMUA workspace, diurut updatedAt terbaru, dibatasi
 *  5 item (`materiTerbaru` sudah di-slice di WorkspaceListScreen). Section ini SEMBUNYI TOTAL
 *  kalau belum ada materi sama sekali di seluruh app (bukan nampilin EmptyHint kosong) — biar
 *  Beranda nggak penuh "kotak kosong" pas user baru mulai pakai app. [KEPUTUSAN DESAIN sendiri,
 *  belum dikonfirmasi William]. Tap → buka Bab INDUK materinya (belum ada layar detail Materi
 *  tersendiri, lihat catatan lengkap di FavoritScreen.kt soal keterbatasan yang sama). */
@Composable
private fun MateriTerbaruSection(items: List<MateriTerbaruRow>, onOpenChapter: (String) -> Unit) {
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        EyebrowLabel("Materi Terbaru")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card)).background(AppBgCard).border(1.dp, AppBorder, RoundedCornerShape(Radius.card))) {
            items.forEachIndexed { idx, row ->
                if (idx > 0) HorizontalDivider(color = AppBorder.copy(alpha = 0.4f))
                MateriTerbaruRowItem(row) { onOpenChapter(row.material.chapterId) }
            }
        }
    }
}

@Composable
private fun MateriTerbaruRowItem(row: MateriTerbaruRow, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Spacing.lg, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(RkrIcon.ContentMateri.vector(), null, tint = AppAccent, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f)) {
            Text(row.material.title.ifBlank { "(Tanpa Judul Materi)" }, color = AppText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text("${row.chapterName} · ${row.workspaceName}", color = AppTextMuted, fontSize = 11.5.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
        }
        Icon(RkrIcon.ChevronRight.vector(), null, tint = AppTextDim, modifier = Modifier.size(16.dp))
    }
}

/** "Jadwal Hari Ini" — [UBAH, 18-19 Nov] SEKARANG murni ScheduleEntry, gaya TIMELINE (titik+garis
 *  vertikal penghubung antar baris jam — lihat JadwalTimelineRow). Task tenggat-hari-ini yang
 *  DULU digabung tampilannya ke sini sudah PINDAH ke TodoHariIniSection di atas (checklist bisa
 *  dicentang — ScheduleEntry sendiri gak punya konsep "selesai", jadi makin masuk akal dipisah).
 *  [BELUM DIUJI SECARA VISUAL] connector garis vertikal pakai pola Modifier.height(IntrinsicSize.
 *  Min) + weight(1f) — idiom Compose yang sudah terbukti buat timeline, tapi tetap belum pernah
 *  di-render beneran di sandbox ini (nol compiler Kotlin, lihat CHANGELOG). */
@Composable
private fun JadwalHariIniSection(
    todayScheduleEntries: List<ScheduleEntry>,
    onAddClick: () -> Unit,
    onEditEntry: (ScheduleEntry) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            EyebrowLabel("Jadwal Hari Ini")
            IconActionBtn(RkrIcon.Add.vector(), "Tambah Jadwal", 18.dp, onAddClick)
        }
        if (todayScheduleEntries.isEmpty()) {
            EmptyHint(RkrIcon.Calendar.vector(), "Tidak ada jadwal untuk hari ini.", modifier = Modifier.padding(top = 2.dp))
        } else {
            Column(Modifier.fillMaxWidth()) {
                todayScheduleEntries.forEachIndexed { idx, entry ->
                    JadwalTimelineRow(entry, isLast = idx == todayScheduleEntries.lastIndex) { onEditEntry(entry) }
                }
            }
        }
    }
}

@Composable
private fun JadwalTimelineRow(entry: ScheduleEntry, isLast: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clickable(onClick = onClick), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(20.dp).fillMaxHeight().padding(top = 14.dp)) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(AppAccent))
            if (!isLast) Box(Modifier.width(1.5.dp).weight(1f).background(AppBorder))
        }
        Column(Modifier.weight(1f).padding(bottom = if (isLast) 0.dp else 4.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card)).background(AppBgCard).border(1.dp, AppBorder, RoundedCornerShape(Radius.card)).padding(horizontal = Spacing.md, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(entry.title, color = AppText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    val sub = buildString {
                        if (entry.startTime.isNotBlank()) append(entry.startTime)
                        if (entry.endTime.isNotBlank()) append(" – ${entry.endTime}")
                        if (entry.location.isNotBlank()) { if (isNotEmpty()) append(" · "); append(entry.location) }
                    }
                    if (sub.isNotBlank()) Text(sub, color = AppTextMuted, fontSize = 11.5.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
                }
                Icon(RkrIcon.ChevronRight.vector(), null, tint = AppTextDim, modifier = Modifier.size(16.dp))
            }
        }
    }
}
