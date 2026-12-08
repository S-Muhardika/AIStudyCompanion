package com.ruangkerja.companion

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.screens.*
import com.ruangkerja.companion.ui.theme.*
import com.ruangkerja.companion.util.MatchConfidence
import com.ruangkerja.companion.util.draftDisplayTitle
import com.ruangkerja.companion.viewmodel.AppViewModel
import com.ruangkerja.companion.ui.assets.*

// [PECAH, 5 Des — audit SOLID SRP] Dipindah apa adanya dari MainActivity.kt (isi dan komentar tidak diubah; modifier
// `private` pada deklarasi tingkat atas menjadi `internal` karena kini beda berkas).

@Composable
internal fun AppRootDialogs(vm: AppViewModel) {
    // [DIPINDAH, 19 Okt — masukan William: "untuk munculin pop up nya nggak usah di tutup
    // halaman notifikasi biar aja tetep di dalam sana, ribet kalau harus buka tutup lagi"]
    // Alur "ekosistem draft" (draftEditTarget, draftMatch, chapterPicker, newChapterPrompt) —
    // dulu SEMUA dirender di dalam WorkspaceListScreen.kt (Beranda doang), jadi kalau trigger-nya
    // (SuggestionRow di NotificationCenterScreen) dipencet dari layar LAIN, popup-nya gak akan
    // pernah kebaca — NavHost di atas cuma nge-compose SATU rute aktif per waktu, dan
    // WorkspaceListScreen gak termasuk rute aktif itu kalau user lagi di halaman Notifikasi.
    // Sekarang keempatnya dirender di SINI — level RuangKerjaApp, sejajar ModalNavigationDrawer
    // di atas — jadi SELALU ter-compose berapa pun & di mana pun rute aktifnya. Isi & aksi tiap
    // dialognya PERSIS SAMA kayak sebelumnya, cuma lokasinya yang pindah (plus draft.title.
    // ifBlank{"Tanpa Judul"} di 2 tempat diganti draftDisplayTitle(draft) — lihat masukan
    // William soal draft tanpa judul, util/DraftNaming.kt).
    val draftEditTarget by vm.draftEditTarget.collectAsStateWithLifecycle()
    draftEditTarget?.let { d ->
        DraftEditorOverlay(
            initial = d,
            onDeleteDraft = { id -> vm.deleteDraft(id) },
            onUpsertDraft = { draft -> vm.upsertDraft(draft) },
            onSaveDraftAndCheckMatch = { draft, shouldSave, onDone -> vm.saveDraftAndCheckMatch(draft, shouldSave, onDone) },
            onDismiss = { vm.setDraftEditTarget(null) }
        )
    }

    // [BARU, Fase 1] Ekosistem draft — muncul abis draft ditutup, kalau kata kunci nama salah
    // satu workspace nyantol di draft itu (lihat AppViewModel.checkDraftMatch/util/DraftMatcher.kt).
    val draftMatch by vm.draftMatch.collectAsStateWithLifecycle()
    draftMatch?.let { (draft, match) ->
        // [FIX, 18 Okt — masukan William: "jangan 'kemungkinan cocok', kayak plin-plan"] Ganti
        // frasa hedging ("kemungkinan besar"/"mungkin") jadi pernyataan langsung — kata kunci
        // yang nyantol itu FAKTA (hasil regex, bukan tebakan AI), yang "gak pasti" cuma soal
        // relevan-nggaknya buat user, bukan soal ketemunya sendiri. HIGH/MEDIUM tetap dibedain
        // lewat kadar kata-katanya, bukan lewat hedge "mungkin"/"kemungkinan". Sama persis
        // dengan SuggestionRow di NotificationCenterScreen.kt, biar konsisten di 2 tempat.
        val penjelasan = if (match.confidence == MatchConfidence.HIGH)
            "cocok dengan" else "ada kaitan dengan"
        // [UBAH, 19 Okt — ronde 4/4, redesign dari referensi gambar William] Badge ikon (IconBox
        // bawaan AppDialog, lihat CommonComponents.kt) di atas judul; "Lihat"/"Pindahkan" tetap 2
        // tombol sejajar, "Pindahkan" nambah panah di kanan (trailingIcon di PrimaryBtn).
        // [UBAH, 21 Okt — masukan William atas hasil ronde 4/4 di atas] 3 perbaikan kecil, AKSI
        // (snoozeDraftMatch/dismissDraftMatch/moveDraftToWorkspace/clearDraftMatchPopup) SAMA
        // PERSIS kayak sebelumnya, murni ubah tampilan + 1 ubah pemetaan tombol-aksi:
        //   - "Ingatkan nanti": ikon kotak centang (CheckBoxOutlineBlank) dihapus, baris kustom
        //     border+clickable manual diganti GhostBtn biasa (ikon lonceng tetap, kiri teks) —
        //     biar jelas kebaca sebagai TOMBOL, bukan item checklist yang bisa "dicentang".
        //   - "Batal": dulu SALAH manggil dismissDraftMatch() (nandain status Diabaikan permanen)
        //     — sekarang cuma nutup pop-up TANPA ubah status (clearDraftMatchPopup, sama persis
        //     kayak tombol X/tap-di-luar dialog), sesuai konfirmasi William bagian ini salah.
        //   - "Abaikan" dikembaliin jadi tombol sendiri yang KELIHATAN (sempat ke-gabung diam-
        //     diam ke tombol Batal pas redesign ronde 4/4 — itu yang bikin William nanya "tombol
        //     abaikan nya kemana?"). Manggil dismissDraftMatch() kayak dulu, biar kategori
        //     "Diabaikan" di Notification Center tetap keisi.
        AppDialog("Saran Ruang Kerja", { vm.clearDraftMatchPopup() }, icon = RkrIcon.Folder.vector()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(
                    "Draft \"${draftDisplayTitle(draft)}\" $penjelasan Ruang Kerja \"${match.workspace.name}\", berdasarkan kata kunci yang terdapat pada judul atau isinya.",
                    color = AppTextMuted, fontSize = 13.sp, lineHeight = 19.sp
                )
                GhostBtn("Ingatkan nanti", { vm.snoozeDraftMatch() }, Modifier.fillMaxWidth(), icon = RkrIcon.Bell.vector())
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    // "Lihat" nutup pop-up TANPA dismiss/snooze, terus buka draft-nya —
                    // biar user baca dulu sebelum mutusin (lihat clearDraftMatchPopup()).
                    GhostBtn("Lihat", { vm.clearDraftMatchPopup(); vm.setDraftEditTarget(draft) }, Modifier.weight(1f))
                    PrimaryBtn("Pindahkan", { vm.moveDraftToWorkspace() }, Modifier.weight(1f), icon = RkrIcon.ArrowRight.vector(), trailingIcon = true)
                }
                HorizontalDivider(color = AppBorder)
                // [UBAH, 21 Okt] "Batal" (cancel murni) & "Abaikan" (dismissDraftMatch, status
                // permanen) sekarang 2 tombol teks terpisah sejajar — dulu sempat ke-gabung jadi
                // 1 tombol "Batal" doang yang diam-diam manggil dismissDraftMatch().
                Row(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.dismissDraftMatch() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Abaikan", color = AppTextMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.clearDraftMatchPopup() }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Batal", color = AppTextMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }

    // [BARU, Fase 1] Muncul kalau workspace tujuan (dari dialog di atas, tombol "Pindahkan")
    // punya lebih dari 1 bab — biar draft nyasar ke bab yang relevan, bukan asal dump.
    val chapterPicker by vm.chapterPicker.collectAsStateWithLifecycle()
    chapterPicker?.let { (draft, ws, chapters) ->
        AppDialog("Pilih Bab Tujuan", { vm.cancelChapterPicker() }) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                chapters.forEach { ch ->
                    GhostBtn(ch.name.ifBlank { "(Tanpa Judul Bab)" }, { vm.moveDraftToChapter(ch) }, Modifier.fillMaxWidth())
                }
                GhostBtn("+ Buat Bab Baru", { vm.moveDraftToNewChapter() }, Modifier.fillMaxWidth())
            }
        }
    }

    // [BARU, 18 Okt — masukan William: "nanti di tanya mau di masukkan ke suatu materi yang
    // udah ada atau bikin baru dengan nama buatan sendiri atau dari sistem, dan nama dari
    // sistem jangan template"] Muncul abis user mutusin draft perlu Bab BARU (baik dari alur
    // otomatis maupun pemindahan manual) — field nama udah keisi SARAN dari
    // generateChapterName() (lihat util/DraftNaming.kt), tapi user bebas ganti total sebelum
    // Bab-nya beneran dibikin di AppViewModel.confirmNewChapterName().
    val newChapterPrompt by vm.newChapterPrompt.collectAsStateWithLifecycle()
    newChapterPrompt?.let { prompt ->
        var name by remember(prompt) { mutableStateOf(prompt.suggestedName) }
        AppDialog("Nama Bab Baru", { vm.cancelNewChapterPrompt() }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Draft \"${draftDisplayTitle(prompt.draft)}\" akan dipindahkan ke Bab baru di Ruang Kerja \"${prompt.workspace.name}\".",
                    color = AppTextMuted, fontSize = 13.sp, lineHeight = 19.sp
                )
                AppInputFlat(name, { name = it }, "Nama Bab")
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.padding(top = 4.dp)) {
                    GhostBtn("Batal", { vm.cancelNewChapterPrompt() }, Modifier.weight(1f))
                    PrimaryBtn("Buat & Pindahkan", { vm.confirmNewChapterName(name) }, Modifier.weight(2f), enabled = name.isNotBlank())
                }
            }
        }
    }
}
