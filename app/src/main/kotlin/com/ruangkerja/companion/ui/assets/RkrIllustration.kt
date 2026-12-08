package com.ruangkerja.companion.ui.assets

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.vectorResource
import com.ruangkerja.companion.R
import com.ruangkerja.companion.ui.theme.AppAccent
import com.ruangkerja.companion.ui.theme.AppBgCard
import com.ruangkerja.companion.ui.theme.AppBgMuted
import com.ruangkerja.companion.ui.theme.AppText
import com.ruangkerja.companion.ui.theme.AppTextMuted
import com.ruangkerja.companion.ui.theme.LocalIsDark

/**
 * [BARU, 6 Des — v2.2.112; 7 ilustrasi ditambah 7 Des — v2.2.115] 13 ilustrasi Empty State RKR (VectorDrawable 200x160dp,
 * `res/drawable/es_*.xml`). Warnanya dipetakan ulang ke token tema saat digambar
 * (lihat RkrIllustrationPalette), jadi tampil benar di mode Terang/Gelap dan semua aksen.
 * Tidak memakai `drawable-night/`: mode tema aplikasi dipilih di dalam aplikasi (ThemeMode),
 * bukan mengikuti konfigurasi malam sistem, sehingga qualifier `-night` tidak akan ikut berganti.
 */
enum class RkrIllustration(@DrawableRes val res: Int) {
    WelcomeWorkspace(R.drawable.es_01_welcome_workspace),
    EmptyWorkspace(R.drawable.es_02_empty_workspace),
    EmptyBab(R.drawable.es_03_empty_bab),
    EmptySearch(R.drawable.es_04_empty_search),
    EmptyFavorite(R.drawable.es_05_empty_favorite),
    EmptyDraft(R.drawable.es_06_empty_draft),
    // [BARU, 7 Des — v2.2.115] 7 ilustrasi tambahan, digambar dengan gaya dan palet yang sama.
    EmptyActivity(R.drawable.es_07_empty_activity),
    EmptyTasks(R.drawable.es_08_empty_tasks),
    EmptyFlashcard(R.drawable.es_09_empty_flashcard),
    EmptySummary(R.drawable.es_10_empty_summary),
    EmptyMindMap(R.drawable.es_11_empty_mindmap),
    EmptyChat(R.drawable.es_12_empty_chat),
    EmptyNotification(R.drawable.es_13_empty_notification);
}

/** Palet ilustrasi saat ini, diturunkan dari token tema (Terang: permukaan putih; Gelap: permukaan abu). */
@Composable
fun rememberRkrIllustrationPalette(): RkrIllustrationPalette {
    val surface = if (LocalIsDark.current) AppBgMuted else AppBgCard
    val text = AppText
    val textMuted = AppTextMuted
    val accent = AppAccent
    return remember(surface, text, textMuted, accent) {
        RkrIllustrationPalette.from(surface, text, textMuted, accent)
    }
}

/** Ukuran bawaan aset 200x160dp; ubah lewat [modifier] bila perlu (mis. `Modifier.size(...)`). */
@Composable
fun RkrIllustrationImage(
    illustration: RkrIllustration,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val base = ImageVector.vectorResource(illustration.res)
    val palette = rememberRkrIllustrationPalette()
    val themed = remember(base, palette) { base.recolored(palette::map) }
    Image(rememberVectorPainter(themed), contentDescription, modifier)
}
