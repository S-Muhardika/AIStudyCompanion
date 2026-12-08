package com.ruangkerja.companion.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruangkerja.companion.ui.assets.*
import com.ruangkerja.companion.ui.theme.*

// ════════════════════════════════════════════════════════════════════════════════════════════
// [BARU, 8 Des — v2.2.119, logo penyedia login] Tombol masuk dengan logo penyedia.
//
// Logo resmi Google, Discord, dan Facebook TIDAK ikut di kode ini: itu merek dagang masing-masing dan tiap penyedia punya
// aturan pemakaian sendiri (tombol "Masuk dengan Google", logo Discord, logo "f" Facebook). Berkas logo resmi diunduh pemilik
// proyek dari halaman merek penyedia dan diletakkan di `app/src/main/res/drawable/` dengan nama persis di [LoginBrand.fileName].
// Logo dicari saat aplikasi berjalan (bukan lewat `R.drawable.x`), jadi aplikasi TETAP terbangun dan berjalan walau berkas
// belum ada: tombolnya memakai ikon umum sebagai pengganti. Berkas logo sengaja BUKAN berawalan `ic_` (itu ikon garis putih
// milik RkrAssetResourcesTest) melainkan `brand_`.
// ════════════════════════════════════════════════════════════════════════════════════════════

/** Penyedia masuk yang punya logo. `fileName` = nama berkas drawable (tanpa ekstensi) yang disediakan pemilik proyek. */
internal enum class LoginBrand(val fileName: String?) {
    Google("brand_google"),
    Discord("brand_discord"),
    Facebook("brand_facebook"),
    /** Email tidak punya merek; memakai ikon surat RKR (`ic_mail`) yang selalu ada. */
    Email(null)
}

/** Logo penyedia bila berkasnya ada; bila tidak, ikon umum "masuk" yang ikut diwarnai tema. */
@Composable
internal fun LoginBrandIcon(brand: LoginBrand, modifier: Modifier = Modifier.size(18.dp)) {
    val context = LocalContext.current
    val resId = remember(brand) {
        brand.fileName?.let { context.resources.getIdentifier(it, "drawable", context.packageName) } ?: 0
    }
    when {
        brand == LoginBrand.Email -> Icon(RkrIcon.Mail.vector(), null, modifier, tint = AppText)
        resId != 0 -> Image(painterResource(resId), contentDescription = null, modifier = modifier)
        else -> Icon(RkrIcon.Login.vector(), null, modifier, tint = AppText)
    }
}

/** Tombol seragam untuk semua cara masuk: logo di kiri, teks di tengah-kiri. Gaya garis (sama dengan GhostBtn). */
@Composable
internal fun LoginBrandButton(
    text: String, brand: LoginBrand, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true, loading: Boolean = false
) {
    OutlinedButton(
        onClick = onClick, modifier = modifier.fillMaxWidth().height(44.dp), enabled = enabled && !loading,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText),
        border = BorderStroke(1.dp, AppBorder)
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = AppAccent)
        else LoginBrandIcon(brand)
        Spacer(Modifier.width(10.dp))
        Text(text, fontWeight = FontWeight.Medium, fontSize = 14.sp)
    }
}
