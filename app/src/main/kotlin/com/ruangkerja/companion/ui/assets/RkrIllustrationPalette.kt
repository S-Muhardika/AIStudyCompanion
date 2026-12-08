package com.ruangkerja.companion.ui.assets

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * [BARU, 6 Des — v2.2.112] Pemetaan 6 warna tertanam di ilustrasi Empty State RKR (`es_*.xml`,
 * dirancang untuk tema gelap-hijau) ke token tema aplikasi, supaya ilustrasi mengikuti mode
 * Terang/Gelap DAN aksen yang dipilih (dan kelak tema Nusantara/International) dari SATU berkas
 * sumber. Logika ini murni (tanpa Android/Compose runtime) sehingga bisa diuji unit.
 *
 * Peran tiap warna sumber:
 *  - 232825 → permukaan (isi kartu/bidang)
 *  - 173A2E → isi bernuansa aksen (permukaan dicampur aksen; opak supaya bentuk bertumpuk tidak tembus)
 *  - 3FD6A0 → aksen utama
 *  - 9BC4AE → garis lembut bernuansa aksen (aksen dicampur teks)
 *  - 46504A → garis netral (permukaan dicampur teks redup)
 *  - 5E8A74 → titik hias redup (aksen dicampur permukaan)
 * Warna di luar enam ini diteruskan apa adanya.
 */
@Immutable
data class RkrIllustrationPalette(
    val surface: Color,
    val accentFill: Color,
    val accent: Color,
    val accentSoftLine: Color,
    val neutralLine: Color,
    val mutedDot: Color
) {
    fun map(source: Color): Color = when (source) {
        SRC_SURFACE -> surface
        SRC_ACCENT_FILL -> accentFill
        SRC_ACCENT -> accent
        SRC_ACCENT_SOFT_LINE -> accentSoftLine
        SRC_NEUTRAL_LINE -> neutralLine
        SRC_MUTED_DOT -> mutedDot
        else -> source
    }

    companion object {
        val SRC_SURFACE = Color(0xFF232825)
        val SRC_ACCENT_FILL = Color(0xFF173A2E)
        val SRC_ACCENT = Color(0xFF3FD6A0)
        val SRC_ACCENT_SOFT_LINE = Color(0xFF9BC4AE)
        val SRC_NEUTRAL_LINE = Color(0xFF46504A)
        val SRC_MUTED_DOT = Color(0xFF5E8A74)

        /** Turunan dari 4 token tema: permukaan, teks, teks redup (opak), dan aksen. */
        fun from(surface: Color, text: Color, textMuted: Color, accent: Color): RkrIllustrationPalette =
            RkrIllustrationPalette(
                surface = surface,
                accentFill = lerp(surface, accent, 0.18f),
                accent = accent,
                accentSoftLine = lerp(accent, text, 0.35f),
                neutralLine = lerp(surface, textMuted, 0.40f),
                mutedDot = lerp(accent, surface, 0.45f)
            )
    }
}
