package com.ruangkerja.companion.ui.assets

import androidx.compose.ui.graphics.toArgb
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [BARU, 6 Des — v2.2.112] Menjaga konvensi resource aset RKR (dibaca langsung dari src/main/res,
 * jadi tidak butuh perangkat): nama snake_case, tanpa duplikat nama beda format (PNG/WebP),
 * ikon bergaris putih (siap di-tint), ilustrasi hanya memakai 6 warna yang dipetakan palet,
 * Content Preview raster hanya di drawable-xhdpi dan hanya WebP.
 */
class RkrAssetResourcesTest {

    private val res = File("src/main/res")
    private val drawable = File(res, "drawable")

    private fun assetFiles(prefix: String) =
        drawable.listFiles { f -> f.name.startsWith(prefix) && f.extension == "xml" }.orEmpty().sortedBy { it.name }

    @Test fun `ada 98 ikon (31 dasar + 54 tambahan + 12 sisa + 1 surat), 13 ilustrasi, 9 preview`() {
        assertEquals(98, assetFiles("ic_").size)
        assertEquals(13, assetFiles("es_").size)
        val tiles = File(res, "drawable-xhdpi").listFiles { f -> f.name.startsWith("tile_") }.orEmpty()
        assertEquals(9, tiles.size)
        assertTrue(tiles.all { it.extension == "webp" })
    }

    @Test fun `semua nama resource drawable snake_case dan tanpa duplikat nama`() {
        val all = res.listFiles { f -> f.isDirectory && f.name.startsWith("drawable") }.orEmpty()
            .flatMap { dir -> dir.listFiles().orEmpty().filter { it.isFile }.map { it } }
        val regex = Regex("[a-z][a-z0-9_]*")
        all.forEach { assertTrue("Nama resource tidak valid: ${it.name}", regex.matches(it.nameWithoutExtension)) }
        val dup = all.groupBy { it.nameWithoutExtension }.filterValues { it.size > 1 }.keys
        assertTrue("Nama resource ganda: $dup", dup.isEmpty())
    }

    @Test fun `katalog RkrIcon memuat tepat semua berkas ikon`() {
        val source = File("src/main/kotlin/com/ruangkerja/companion/ui/assets/RkrIcon.kt").readText()
        val inCatalog = Regex("R\\.drawable\\.(ic_[a-z0-9_]+)").findAll(source).map { it.groupValues[1] }.toList()
        val onDisk = assetFiles("ic_").map { it.nameWithoutExtension }
        assertEquals("Entri katalog ganda", inCatalog.size, inCatalog.toSet().size)
        assertEquals("Berkas tanpa entri: ${onDisk.toSet() - inCatalog.toSet()}; entri tanpa berkas: ${inCatalog.toSet() - onDisk.toSet()}",
            onDisk.toSet(), inCatalog.toSet())
    }

    @Test fun `ikon ui bergaris putih tanpa tint statis`() {
        val icons = assetFiles("ic_")
        icons.forEach { f ->
            val t = f.readText()
            assertTrue("${f.name}: harus 24dp", t.contains("android:width=\"24dp\"") && t.contains("android:height=\"24dp\""))
            assertTrue("${f.name}: tidak boleh ada android:tint statis", !t.contains("android:tint"))
            val colors = Regex("(?:stroke|fill)Color=\"(#[0-9A-Fa-f]+)\"").findAll(t).map { it.groupValues[1].uppercase() }.toSet()
            assertTrue("${f.name}: hanya boleh #FFFFFFFF, ditemukan $colors", colors.all { it == "#FFFFFFFF" })
        }
    }

    @Test fun `ilustrasi hanya memakai enam warna sumber palet`() {
        val allowed = listOf(
            RkrIllustrationPalette.SRC_SURFACE, RkrIllustrationPalette.SRC_ACCENT_FILL, RkrIllustrationPalette.SRC_ACCENT,
            RkrIllustrationPalette.SRC_ACCENT_SOFT_LINE, RkrIllustrationPalette.SRC_NEUTRAL_LINE, RkrIllustrationPalette.SRC_MUTED_DOT
        ).map { String.format("#%08X", it.toArgb()) }.toSet()
        assetFiles("es_").forEach { f ->
            val colors = Regex("(?:stroke|fill)Color=\"(#[0-9A-Fa-f]+)\"").findAll(f.readText()).map { it.groupValues[1].uppercase() }.toSet()
            assertTrue("${f.name}: warna di luar palet: ${colors - allowed}", allowed.containsAll(colors))
        }
    }
}
