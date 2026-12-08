package com.ruangkerja.companion.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.*
import com.ruangkerja.companion.ui.assets.*
import com.ruangkerja.companion.ui.components.*
import com.ruangkerja.companion.ui.theme.*

// [BARU, 8 Des — v2.2.118, login baru] Dua dialog untuk cara masuk selain Google. Seluruh logika (validasi, panggilan
// server, pesan galat) ada di LoginController; berkas ini hanya tampilan, sehingga tidak ada aturan yang tertulis dua kali.

private enum class EmailMode(val title: String, val action: String) {
    SignIn("Masuk dengan Email", "Masuk"),
    SignUp("Daftar dengan Email", "Daftar"),
    Reset("Atur Ulang Kata Sandi", "Kirim Tautan")
}

/** Kolom kata sandi dengan tombol tampil/sembunyi. Tidak menyimpan apa pun selain status tampil di dalam komposisi. */
@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, placeholder: String) {
    var visible by remember { mutableStateOf(false) }
    AppInput(
        value = value, onChange = onChange, placeholder = placeholder,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailing = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    (if (visible) RkrIcon.EyeOff else RkrIcon.Eye).vector(),
                    contentDescription = if (visible) "Sembunyikan kata sandi" else "Tampilkan kata sandi",
                    tint = AppTextMuted, modifier = Modifier.size(18.dp)
                )
            }
        }
    )
}

@Composable
internal fun EmailAuthDialog(masuk: MasukUi, onClose: () -> Unit) {
    val loading by masuk.loading.collectAsState()
    val error by masuk.error.collectAsState()
    val notice by masuk.notice.collectAsState()
    var mode by remember { mutableStateOf(EmailMode.SignIn) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    fun switchTo(next: EmailMode) { masuk.clearMessages(); mode = next }
    fun submit() {
        when (mode) {
            EmailMode.SignIn -> masuk.signInWithEmail(email, password)
            EmailMode.SignUp -> masuk.signUpWithEmail(email, password)
            EmailMode.Reset -> masuk.sendPasswordReset(email)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!loading) { masuk.clearMessages(); onClose() } },
        containerColor = AppBgCard,
        shape = RoundedCornerShape(Radius.dialog),
        title = { Text(mode.title, color = AppText, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                if (mode == EmailMode.Reset) {
                    Text("Masukkan email akun Anda. Bila terdaftar, tautan untuk membuat kata sandi baru akan dikirim ke sana.", color = AppTextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(Spacing.md))
                }
                AppInput(
                    value = email, onChange = { if (!loading) email = it }, placeholder = "Email",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                if (mode != EmailMode.Reset) {
                    Spacer(Modifier.height(Spacing.sm))
                    PasswordField(password, { if (!loading) password = it }, if (mode == EmailMode.SignUp) "Kata sandi (minimal 8 karakter)" else "Kata sandi")
                }
                notice?.let {
                    Text(it, color = AppTextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = Spacing.sm))
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = Spacing.sm))
                }
                Spacer(Modifier.height(Spacing.sm))
                when (mode) {
                    EmailMode.SignIn -> {
                        TextButton(onClick = { switchTo(EmailMode.Reset) }, enabled = !loading) { Text("Lupa kata sandi?", color = AppAccent, fontSize = 12.5.sp) }
                        TextButton(onClick = { switchTo(EmailMode.SignUp) }, enabled = !loading) { Text("Belum punya akun? Daftar", color = AppAccent, fontSize = 12.5.sp) }
                    }
                    EmailMode.SignUp -> TextButton(onClick = { switchTo(EmailMode.SignIn) }, enabled = !loading) { Text("Sudah punya akun? Masuk", color = AppAccent, fontSize = 12.5.sp) }
                    EmailMode.Reset -> TextButton(onClick = { switchTo(EmailMode.SignIn) }, enabled = !loading) { Text("Kembali ke Masuk", color = AppAccent, fontSize = 12.5.sp) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { submit() }, enabled = !loading && email.isNotBlank() && (mode == EmailMode.Reset || password.isNotEmpty())) {
                Text(if (loading) "Memproses…" else mode.action, color = if (loading) AppTextDim else AppAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { masuk.clearMessages(); onClose() }, enabled = !loading) { Text("Batal", color = AppTextMuted) }
        }
    )
}

/**
 * Muncul setelah pengguna membuka tautan "atur ulang kata sandi" dari email dan sesi pemulihan berhasil dibuat.
 * Dipasang di tingkat aplikasi (MainActivity) karena tautan bisa dibuka dari layar mana pun.
 */
@Composable
internal fun NewPasswordDialog(masuk: MasukUi) {
    val saving by masuk.passwordSaving.collectAsState()
    val error by masuk.passwordError.collectAsState()
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!saving) masuk.dismissPasswordRecovery() },
        containerColor = AppBgCard,
        shape = RoundedCornerShape(Radius.dialog),
        title = { Text("Buat Kata Sandi Baru", color = AppText, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Anda sudah masuk lewat tautan dari email. Tetapkan kata sandi baru untuk akun ini.", color = AppTextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(Spacing.md))
                PasswordField(password, { if (!saving) { password = it; mismatch = false } }, "Kata sandi baru (minimal 8 karakter)")
                Spacer(Modifier.height(Spacing.sm))
                PasswordField(confirm, { if (!saving) { confirm = it; mismatch = false } }, "Ulangi kata sandi baru")
                if (mismatch) {
                    Text("Kedua kata sandi tidak sama.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = Spacing.sm))
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = Spacing.sm))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (password != confirm) mismatch = true else masuk.setNewPassword(password) },
                enabled = !saving && password.isNotEmpty() && confirm.isNotEmpty()
            ) { Text(if (saving) "Menyimpan…" else "Simpan", color = if (saving) AppTextDim else AppAccent, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = { masuk.dismissPasswordRecovery() }, enabled = !saving) { Text("Nanti", color = AppTextMuted) }
        }
    )
}
