package com.ruangkerja.companion.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.ruangkerja.companion.ui.theme.*

// [BARU, 6 Des — kesiapan rilis] Layar "Lisensi Sumber Terbuka" (dialog di Pengaturan > Data & Privasi). Memuat lisensi aplikasi
// sendiri (MIT, berkas LICENSE di akar repo) dan daftar pustaka pihak ketiga beserta lisensinya, sebagai atribusi yang umumnya
// dipersyaratkan lisensi Apache-2.0 dan MIT saat biner didistribusikan. Daftar mengikuti `dependencies` di app/build.gradle;
// bila dependensi runtime ditambah atau dihapus, ubah juga [OSS_LIBRARIES] di bawah. Dependensi debug dan tes tidak ikut rilis.

private class OssEntry(val name: String, val owner: String, val license: String)

private const val APACHE = "Apache License 2.0"
private const val GOOGLE_TERMS = "Ketentuan layanan Google"

private val OSS_LIBRARIES = listOf(
    OssEntry("Kotlin, kotlinx.coroutines, kotlinx.serialization", "JetBrains", APACHE),
    OssEntry("Jetpack Compose, AndroidX Core, Activity, Lifecycle, Navigation, Credentials", "Google / AOSP", APACHE),
    OssEntry("Compose Rich Editor", "Mohamed Rejeb", APACHE),
    OssEntry("OkHttp", "Square", APACHE),
    OssEntry("Ktor Client", "JetBrains", APACHE),
    OssEntry("supabase-kt", "Supabase Community", "MIT License"),
    OssEntry("Google Identity (googleid), Google Play services Auth", "Google", GOOGLE_TERMS),
    OssEntry("ML Kit Text Recognition (bukan sumber terbuka)", "Google", GOOGLE_TERMS)
)

@Composable
internal fun LicensesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppBgCard,
        shape = RoundedCornerShape(Radius.dialog),
        title = { Text("Lisensi Sumber Terbuka", color = AppText, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Ruang Kerja Ringkas", color = AppText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Dilisensikan di bawah MIT License. Hak cipta © 2026 S-Muhardika. Teks lengkap ada pada berkas LICENSE di repositori aplikasi.",
                    color = AppTextMuted, fontSize = 12.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = Spacing.xs)
                )
                Spacer(Modifier.height(Spacing.lg))
                Text("Pustaka pihak ketiga", color = AppText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                for (lib in OSS_LIBRARIES) {
                    Column(Modifier.padding(top = Spacing.md)) {
                        Text(lib.name, color = AppText, fontSize = 13.sp, lineHeight = 18.sp)
                        Text("${lib.owner} · ${lib.license}", color = AppTextDim, fontSize = 12.sp)
                    }
                }
                Text(
                    "Pustaka turunan yang ikut terbawa oleh pustaka di atas tunduk pada lisensinya masing-masing. Teks Apache License 2.0 tersedia di apache.org/licenses/LICENSE-2.0 dan teks MIT License di opensource.org/license/mit.",
                    color = AppTextDim, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = Spacing.lg)
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = AppText, fontWeight = FontWeight.Bold) } }
    )
}
