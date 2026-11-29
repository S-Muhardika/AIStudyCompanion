package com.ruangkerja.companion.viewmodel

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 29 Nov — audit SOLID Kelompok C #10 (SRP)] State "target editor materi" — materi mana yang sedang
// dibuka di layar editor — DIPOTONG-TEMPEL apa adanya dari AppViewModel.kt (komentar & logic nol
// diubah). `EditorTarget` tadinya nested di AppViewModel; kini top-level di paket ini.
// `saveNotes`/`saveSummary` TIDAK ikut pindah (butuh refreshChapter() milik Chapter detail).
// Kelas ini `internal`, tanpa blok init.
// [BELUM DIUJI DI COMPILER ANDROID — lihat CHANGELOG v2.2.78]
// ════════════════════════════════════════════════════════════════════════════════════════════
// ── Editor Materi — dulu Dialog (window mengambang terpisah, `windowIsFloating=true`),
// yang ternyata nanganin inset keyboard beda dari window biasa dan susah dibikin bener
// (dua kali coba tambal window Dialog-nya masih gagal). Dipindah jadi destinasi navigasi
// biasa di MainActivity — otomatis kewarisin setup edge-to-edge yang sama kayak Diskusi
// (yang emang udah kebukti jalan), gantinya nyoba nge-replikasi manual di window terpisah. ──
data class EditorTarget(val materialId: String, val chapterId: String, val title: String, val content: String, val createdAt: Long)

internal class EditorController {
    private val _editorTarget = MutableStateFlow<EditorTarget?>(null)
    val editorTarget: StateFlow<EditorTarget?> = _editorTarget
    fun openEditor(materialId: String, chapterId: String, title: String, content: String, createdAt: Long) {
        _editorTarget.value = EditorTarget(materialId, chapterId, title, content, createdAt)
    }
    fun closeEditor() { _editorTarget.value = null }
}
