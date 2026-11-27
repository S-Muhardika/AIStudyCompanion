package com.ruangkerja.companion.editor.controller

import com.ruangkerja.companion.editor.core.Block

/**
 * [PECAH, 23 Nov — Kelompok B audit SOLID, item #2] Logic "ambil teks blok yang lagi fokus" +
 * "tulis balik hasil (AI atau gambar) ke blok itu" — TADINYA inline di dalam closure
 * applyAIAction()/imagePicker di NotebookEditor.kt (ui/components), dipisah ke sini murni biar
 * NotebookEditor fokus ke WIRING Compose (state `aiLoading`/Toast/`scope.launch`), bukan lagi
 * juga megang detail "baca/tulis isi blok yang dualitas Block.Text(NativeTextState)/
 * Block.Quote(RichTextState)" tiap kali dibutuhkan (SRP — salah satu dari 5 hal yang nyampur di
 * NotebookEditor.kt menurut audit SOLID 21 Nov, "derivasi status toolbar aktif" yang MIRIP-MIRIP
 * tapi BEDA kasus SENGAJA TIDAK ikut dipindah ronde ini — itu baca status FORMAT per-karakter yang
 * harus reaktif tiap frame drag seleksi, beda sifat dari baca/tulis ISI blok di sini yang cuma
 * sekali jalan per aksi, dan NotebookEditor.kt sendiri sudah punya catatan panjang soal betapa
 * sensitifnya bagian toolbar itu ke masalah performa — tidak disentuh ronde ini).
 *
 * Isi/urutan logic DISALIN APA ADANYA dari NotebookEditor.kt, nol ubahan perilaku — termasuk pola
 * penting "ambil blok fokus SEKALI SAJA sebelum suspend (lihat applyAIAction lama), pakai
 * referensi [Block] yang SAMA buat nulis balik setelah suspend selesai", supaya hasil AI tetap
 * nempel ke blok yang BENAR biarpun user sempat pindah fokus ke blok lain selama nunggu AI
 * membalas — bukan dicari ulang lewat blockManager.focusedBlock() yang kedua kalinya (yang bisa
 * saja sudah menunjuk ke blok yang berbeda).
 *
 * BUKAN kelas (nol state yang perlu disimpan di sini) — cukup top-level fun biasa, non-Compose,
 * nerima [BlockManager]/[Block] + parameter polos, persis seperti arah audit ("fungsi/class biasa
 * yang nerima BlockManager+callback").
 *
 * [FIX, 23 Nov — gagal compile kedua, laporan William] Percobaan pertama ketiga fungsi di bawah
 * ini `fun` polos (= public secara default) — GAGAL compile beneran di AndroidIDE William: "public
 * function exposes its internal return type/parameter type 'Block'/'BlockManager'". `Block`
 * (editor/core/Block.kt) dan `BlockManager` (file ini juga) itu `internal sealed class`/
 * `internal class` — Kotlin MEMANG melarang deklarasi `public` (fungsi/properti) menyebutkan tipe
 * yang visibility-nya LEBIH TERTUTUP (`internal`) di signature-nya (parameter ATAU return type),
 * karena kalau dibolehkan, modul LAIN yang suatu saat depend ke modul ini bisa "lihat" nama fungsi
 * publik ini tapi nggak pernah bisa benar-benar pakai (tipe parameternya nggak keliatan dari luar
 * modul) — Kotlin compiler menolak duluan daripada ngebiarin API yang nggak konsisten kayak gitu.
 * Ini KELAS KESALAHAN YANG SAMA (visibility level ketinggalan pas pindah ke file/permukaan baru)
 * kayak fix JsonFileStore.kt 22 Nov kemarin, tapi ATURAN KOTLIN YANG BEDA (itu soal fungsi
 * `inline` akses properti `private`; ini soal deklarasi `public` menyebut tipe `internal`).
 * Diperbaiki: ketiga fungsi di bawah jadi `internal fun` (bukan `fun` polos) — `internal` cukup
 * (dipanggil cuma dari NotebookEditor.kt dalam modul/app yang sama), dan `internal` sejalan
 * sempurna dengan visibility `Block`/`BlockManager` yang disentuhnya, jadi nggak ada lagi
 * ketimpangan level. `internal` DI KOTLIN BERLAKU SE-MODUL (bukan se-package) — jadi
 * NotebookEditor.kt di package `ui.components` (beda dari `editor.controller` di sini) tetap bisa
 * memanggilnya tanpa masalah, satu modul `app` yang sama.
 */

/**
 * Blok yang lagi fokus + teks sumbernya, APA ADANYA dari badan `applyAIAction()` lama di
 * NotebookEditor.kt — null kalau tidak ada blok yang fokus, tipe bloknya bukan Text/Quote
 * (Table tidak didukung aksi AI), atau isinya kosong/blank.
 */
internal fun focusedBlockSourceText(blockManager: BlockManager): Pair<Block, String>? {
    val focused = blockManager.focusedBlock() ?: return null
    val source = when (focused) {
        is Block.Text -> focused.nativeState.text
        is Block.Quote -> focused.state.toMarkdown()
        else -> return null
    }
    if (source.isBlank()) return null
    return focused to source
}

/**
 * Tulis hasil AI balik ke [focused] — referensi blok yang SAMA dari [focusedBlockSourceText] di
 * atas, diambil SEBELUM suspend (lihat catatan kelas di atas) — APA ADANYA dari badan
 * `applyAIAction()` lama.
 */
internal fun writeAiResultToBlock(focused: Block, result: String) {
    when (focused) {
        is Block.Text -> focused.nativeState.setMarkdown(result)
        is Block.Quote -> focused.state.setMarkdown(result)
        else -> {}
    }
}

/**
 * Sisipkan markdown gambar `![]($path)` di akhir blok yang lagi fokus — APA ADANYA dari badan
 * `imagePicker` lama di NotebookEditor.kt (termasuk pemanggilan `.toMarkdown()` pada
 * `Block.Text.nativeState`, bukan `.text` — beda dari [focusedBlockSourceText] di atas, tapi itu
 * memang perilaku ASLI yang disalin apa adanya, bukan salah ketik yang "diperbaiki" di sini).
 */
internal fun appendImageMarkdownToFocusedBlock(blockManager: BlockManager, path: String) {
    when (val focused = blockManager.focusedBlock()) {
        is Block.Text -> focused.nativeState.setMarkdown(focused.nativeState.toMarkdown().trimEnd() + "\n\n![]($path)\n")
        is Block.Quote -> focused.state.setMarkdown(focused.state.toMarkdown().trimEnd() + "\n\n![]($path)\n")
        else -> {}
    }
}
