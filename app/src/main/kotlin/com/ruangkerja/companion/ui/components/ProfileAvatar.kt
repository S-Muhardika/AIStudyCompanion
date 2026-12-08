package com.ruangkerja.companion.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.ruangkerja.companion.auth.AuthUser
import com.ruangkerja.companion.data.profile.UserProfile
import com.ruangkerja.companion.data.profile.initialOf
import com.ruangkerja.companion.ui.theme.AppAccent
import com.ruangkerja.companion.ui.theme.AppAccentSoft
import kotlinx.coroutines.flow.StateFlow
import com.ruangkerja.companion.ui.assets.*

/**
 * [BARU, 6 Des — v2.2.111, halaman Akun] Bagian profil yang dibutuhkan tampilan ringkas (ikon header Beranda, baris
 * profil di drawer, sapaan): siapa yang masuk, profilnya, fotonya, dan nama depan untuk sapaan. Paket kecil agar layar
 * tidak perlu mengenal AppViewModel (pola ISP yang sama dengan paket Ui lain).
 */
class ProfilRingkas(
    val currentUser: StateFlow<AuthUser?>,
    val profile: StateFlow<UserProfile?>,
    val avatar: StateFlow<Bitmap?>,
    val greetingName: StateFlow<String?>
)

/**
 * Foto profil bulat. Urutan tampilan: foto bila sudah ada, kalau tidak huruf pertama nama (atau email), kalau tidak juga
 * ikon akun. Tanpa login, nama dan email keduanya null, jadi yang tampil ikon akun (placeholder lama di header).
 */
@Composable
fun ProfileAvatar(bitmap: Bitmap?, name: String?, email: String?, size: Dp, modifier: Modifier = Modifier) {
    val image = remember(bitmap) { bitmap?.asImageBitmap() }
    val initial = remember(name, email) { initialOf(name, email) }
    Box(
        modifier.size(size).clip(CircleShape).background(AppAccentSoft),
        contentAlignment = Alignment.Center
    ) {
        when {
            image != null -> Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            initial != null -> Text(initial, color = AppAccent, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
            else -> Icon(RkrIcon.User.vector(), contentDescription = null, tint = AppAccent, modifier = Modifier.size(size * 0.7f))
        }
    }
}
