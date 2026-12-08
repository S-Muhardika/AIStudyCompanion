package com.ruangkerja.companion.ui.assets

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** [BARU, 6 Des — v2.2.112] Pemetaan warna ilustrasi Empty State ke token tema + penyalinan ImageVector. */
class RkrIllustrationPaletteTest {

    private val surface = Color(0xFFFFFFFF)
    private val text = Color(0xFF1C1917)
    private val textMuted = Color(0xFF57534E)
    private val accent = Color(0xFF0D9488)
    private val palette = RkrIllustrationPalette.from(surface, text, textMuted, accent)

    @Test fun `enam warna sumber dipetakan ke peran masing-masing`() {
        assertEquals(surface, palette.map(RkrIllustrationPalette.SRC_SURFACE))
        assertEquals(accent, palette.map(RkrIllustrationPalette.SRC_ACCENT))
        assertEquals(palette.accentFill, palette.map(RkrIllustrationPalette.SRC_ACCENT_FILL))
        assertEquals(palette.accentSoftLine, palette.map(RkrIllustrationPalette.SRC_ACCENT_SOFT_LINE))
        assertEquals(palette.neutralLine, palette.map(RkrIllustrationPalette.SRC_NEUTRAL_LINE))
        assertEquals(palette.mutedDot, palette.map(RkrIllustrationPalette.SRC_MUTED_DOT))
    }

    @Test fun `warna di luar enam sumber diteruskan apa adanya`() {
        val other = Color(0xFF123456)
        assertEquals(other, palette.map(other))
    }

    @Test fun `warna turunan opak supaya bentuk bertumpuk tidak tembus`() {
        listOf(palette.accentFill, palette.accentSoftLine, palette.neutralLine, palette.mutedDot)
            .forEach { assertEquals(1f, it.alpha, 0f) }
    }

    @Test fun `aksen berbeda menghasilkan palet berbeda`() {
        val indigo = RkrIllustrationPalette.from(surface, text, textMuted, Color(0xFF6366F1))
        assertNotEquals(palette.accent, indigo.accent)
        assertNotEquals(palette.accentFill, indigo.accentFill)
    }

    @Test fun `recolored mengganti warna isi dan garis tanpa mengubah bentuk`() {
        val nodes = PathParser().parsePathString("M0 0h10v10z").toNodes()
        val src = ImageVector.Builder(
            name = "t", defaultWidth = 200.dp, defaultHeight = 160.dp,
            viewportWidth = 200f, viewportHeight = 160f
        ).addPath(
            pathData = nodes,
            fill = SolidColor(RkrIllustrationPalette.SRC_ACCENT_FILL),
            stroke = SolidColor(RkrIllustrationPalette.SRC_ACCENT),
            strokeLineWidth = 3f
        ).build()

        val out = src.recolored(palette::map)
        val path = out.root.first() as VectorPath
        assertEquals(SolidColor(palette.accentFill), path.fill)
        assertEquals(SolidColor(palette.accent), path.stroke)
        assertEquals(3f, path.strokeLineWidth, 0f)
        assertEquals(nodes, path.pathData)
        assertEquals(200f, out.viewportWidth, 0f)
        assertEquals(160f, out.viewportHeight, 0f)
    }

    @Test fun `recolored menjaga grup dan jumlah node`() {
        val nodes = PathParser().parsePathString("M0 0h5").toNodes()
        val b = ImageVector.Builder(
            name = "g", defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 24f, viewportHeight = 24f
        )
        b.addGroup(name = "grup")
        b.addPath(pathData = nodes, stroke = SolidColor(RkrIllustrationPalette.SRC_NEUTRAL_LINE))
        b.clearGroup()
        b.addPath(pathData = nodes, fill = SolidColor(Color(0xFF123456)))
        val out = b.build().recolored(palette::map)

        val children = out.root.toList()
        assertEquals(2, children.size)
        val group = children[0] as VectorGroup
        assertEquals("grup", group.name)
        assertEquals(SolidColor(palette.neutralLine), (group.first() as VectorPath).stroke)
        assertTrue((children[1] as VectorPath).fill == SolidColor(Color(0xFF123456)))
    }
}
