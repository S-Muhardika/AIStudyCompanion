package com.ruangkerja.companion.ui.screens

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruangkerja.companion.auth.AuthUser
import com.ruangkerja.companion.data.profile.DISPLAY_NAME_MAX
import com.ruangkerja.companion.data.profile.UserProfile
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.theme.*
import kotlinx.coroutines.flow.StateFlow
import com.ruangkerja.companion.ui.assets.*

// ─────────────────────────────────────────────────────────────────────────
// [BARU, 6 Des — v2.2.111] Halaman Akun, terpisah dari Pengaturan. Isinya: kartu profil (foto, nama yang bisa diubah,
// email) dan grup Akun & Sinkronisasi (masuk, sinkron, keluar, pindah akun; [AkunGroup]). Pengaturan tinggal Tampilan,
// Lanjutan, Notifikasi, dan Data & Privasi. Dibuka dari ikon profil di header Beranda dan baris profil di drawer.
// ─────────────────────────────────────────────────────────────────────────

/** Grup Akun: login Google dan sinkronisasi. (Dulu `SettingsAkun` di SettingsScreen.kt; isinya sama.) */
class AkunUi(
    val currentUser: StateFlow<AuthUser?>,
    val authLoading: StateFlow<Boolean>,
    val authError: StateFlow<String?>,
    val syncLoading: StateFlow<Boolean>,
    val syncError: StateFlow<String?>,
    val lastSyncedAt: StateFlow<Long?>,
    val accountMismatchEmail: StateFlow<String?>,
    val signInWithGoogle: (Context) -> Unit,
    val syncNow: () -> Unit,
    val signOut: () -> Unit,
    val switchAccount: () -> Unit,
    // [BARU, 7 Des — v2.2.116, hapus akun]
    val deleteLoading: StateFlow<Boolean>,
    val deleteError: StateFlow<String?>,
    val deleteAccount: () -> Unit,
    val clearDeleteError: () -> Unit,
    // [BARU, 8 Des — v2.2.118, login baru]
    val masuk: MasukUi
)

/** Cara masuk selain Google (v2.2.118): email + kata sandi, Discord, Facebook, serta pengisian kata sandi baru setelah tautan atur ulang. */
class MasukUi(
    val loading: StateFlow<Boolean>,
    val error: StateFlow<String?>,
    val notice: StateFlow<String?>,
    val signInWithEmail: (String, String) -> Unit,
    val signUpWithEmail: (String, String) -> Unit,
    val sendPasswordReset: (String) -> Unit,
    val signInWithSocial: (com.ruangkerja.companion.auth.SocialProvider) -> Unit,
    val clearMessages: () -> Unit,
    val passwordRecovery: StateFlow<Boolean>,
    val passwordSaving: StateFlow<Boolean>,
    val passwordError: StateFlow<String?>,
    val setNewPassword: (String) -> Unit,
    val dismissPasswordRecovery: () -> Unit
)

/** Profil di halaman Akun: aliran state dan tiga aksi (simpan nama, hapus pesan galat, segarkan dari server). */
class ProfilUi(
    val profile: StateFlow<UserProfile?>,
    val avatar: StateFlow<Bitmap?>,
    val saving: StateFlow<Boolean>,
    val error: StateFlow<String?>,
    val saveDisplayName: (String) -> Unit,
    val clearError: () -> Unit,
    val refresh: () -> Unit
)

@Composable
fun AkunScreen(profil: ProfilUi, akun: AkunUi, onBack: () -> Unit) {
    val user by akun.currentUser.collectAsStateWithLifecycle()
    // Buka halaman = ambil profil terbaru (nama yang diubah di perangkat lain). Gagal = diam, salinan lokal tetap dipakai.
    LaunchedEffect(user?.id) { if (user != null) profil.refresh() }

    Scaffold(
        containerColor = AppBg,
        topBar = { AppHeader(title = "Akun", onBack = onBack) }
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl)
        ) {
            Spacer(Modifier.height(Spacing.lg))
            if (user != null) ProfilCard(profil, email = user?.email)
            AkunGroup(akun)
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

/** Kartu profil: foto, nama, email, dan tombol ubah nama. Hanya tampil setelah masuk. */
@Composable
private fun ProfilCard(profil: ProfilUi, email: String?) {
    val profile by profil.profile.collectAsStateWithLifecycle()
    val avatar by profil.avatar.collectAsStateWithLifecycle()
    val saving by profil.saving.collectAsStateWithLifecycle()
    val error by profil.error.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }

    // Dialog ditutup sendiri begitu penyimpanan selesai tanpa galat; bila galat, dialog tetap terbuka dan menampilkannya.
    var wasSaving by remember { mutableStateOf(false) }
    LaunchedEffect(saving) {
        if (wasSaving && !saving && error == null) editing = false
        wasSaving = saving
    }

    val name = profile?.displayName

    Column(
        Modifier.fillMaxWidth().background(AppBgCard, RoundedCornerShape(Radius.card)).border(1.dp, AppBorder, RoundedCornerShape(Radius.card)).padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        ProfileAvatar(avatar, name, email, size = 72.dp)
        Text(
            name ?: "Belum ada nama", color = if (name != null) AppText else AppTextMuted, fontSize = 18.sp,
            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Spacing.xs)
        )
        if (email != null) Text(email, color = AppTextMuted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        GhostBtn("Ubah Nama", { profil.clearError(); editing = true }, icon = RkrIcon.Edit.vector(), modifier = Modifier.padding(top = Spacing.sm))
        Text(
            "Nama dipakai untuk sapaan di Beranda dan agar jawaban AI di Diskusi terasa lebih personal. " +
                "Nama tersimpan di akun cloud Anda dan ikut ke semua perangkat.",
            color = AppTextDim, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = Spacing.xs)
        )
    }

    if (editing) {
        var text by remember { mutableStateOf(name.orEmpty()) }
        AppDialog("Ubah Nama", { if (!saving) editing = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppInput(text, { text = it.take(DISPLAY_NAME_MAX) }, "Nama Anda")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.5.sp, lineHeight = 16.sp) }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.padding(top = 4.dp)) {
                    GhostBtn("Batal", { editing = false }, Modifier.weight(1f), enabled = !saving)
                    PrimaryBtn(
                        if (saving) "Menyimpan…" else "Simpan", { profil.saveDisplayName(text) }, Modifier.weight(2f),
                        enabled = text.isNotBlank() && !saving, loading = saving
                    )
                }
            }
        }
    }
}
