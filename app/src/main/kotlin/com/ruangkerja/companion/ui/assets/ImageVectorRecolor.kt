package com.ruangkerja.companion.ui.assets

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath

/**
 * [BARU, 6 Des — v2.2.112] Menyalin ImageVector dengan setiap warna isi/garis polos (SolidColor)
 * dilewatkan ke [map]; bentuk, ukuran, dan properti garis tidak berubah. Dipakai untuk mewarnai
 * ulang ilustrasi Empty State dari satu berkas XML sumber (lihat RkrIllustrationPalette).
 */
internal fun ImageVector.recolored(map: (Color) -> Color): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = defaultWidth,
        defaultHeight = defaultHeight,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        tintColor = tintColor,
        tintBlendMode = tintBlendMode,
        autoMirror = autoMirror
    )
    for (child in root) builder.copyNode(child, map)
    return builder.build()
}

private fun ImageVector.Builder.copyNode(node: VectorNode, map: (Color) -> Color) {
    when (node) {
        is VectorPath -> addPath(
            pathData = node.pathData,
            pathFillType = node.pathFillType,
            name = node.name,
            fill = node.fill.mapped(map),
            fillAlpha = node.fillAlpha,
            stroke = node.stroke.mapped(map),
            strokeAlpha = node.strokeAlpha,
            strokeLineWidth = node.strokeLineWidth,
            strokeLineCap = node.strokeLineCap,
            strokeLineJoin = node.strokeLineJoin,
            strokeLineMiter = node.strokeLineMiter,
            trimPathStart = node.trimPathStart,
            trimPathEnd = node.trimPathEnd,
            trimPathOffset = node.trimPathOffset
        )
        is VectorGroup -> {
            addGroup(
                name = node.name,
                rotate = node.rotation,
                pivotX = node.pivotX,
                pivotY = node.pivotY,
                scaleX = node.scaleX,
                scaleY = node.scaleY,
                translationX = node.translationX,
                translationY = node.translationY,
                clipPathData = node.clipPathData
            )
            for (child in node) copyNode(child, map)
            clearGroup()
        }
    }
}

private fun Brush?.mapped(map: (Color) -> Color): Brush? =
    if (this is SolidColor) SolidColor(map(value)) else this
