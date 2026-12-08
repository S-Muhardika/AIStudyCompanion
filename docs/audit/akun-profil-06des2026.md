# Halaman Akun dan profil pengguna (6 Des 2026, v2.2.111)

Permintaan pemilik proyek: halaman Akun dipisah dari Pengaturan, dan sinkronisasi profil dapat menyimpan nama personalisasi. Keputusan desain dijawab pemilik proyek pada 6 Desember (lihat K-34 dan K-35 di `docs/KEPUTUSAN.md`).

## Keputusan yang disepakati
| Pertanyaan | Jawaban |
|---|---|
| Pintu masuk ke halaman Akun | Ikon profil di header Beranda (sebelumnya placeholder yang membuka Pengaturan) dan baris profil baru di menu samping, di bawah Pengaturan, memakai nama akun dan foto profil |
| Data & Privasi | Tetap di Pengaturan |
| Pemakaian nama | Sapaan Beranda, halaman Akun, dan AI; AI tidak boleh menyebut nama bila konteks tidak memungkinkan |
| Nama tanpa login | Hanya setelah masuk |

## Pemeriksaan server (tanpa perubahan)
Tabel `profiles` (`id`, `display_name` ≤ 80, `avatar_url` https ≤ 2048, `created_at`, `updated_at`) sudah ada. RLS `profiles_select_own` dan `profiles_update_own` (`auth.uid() = id`); peran `authenticated` punya SELECT semua kolom dan UPDATE hanya `display_name` dan `avatar_url`. Trigger `on_auth_user_created_profile` mengisi nama dan foto dari metadata Google saat akun dibuat. Jadi tidak ada migrasi: aplikasi cukup membaca baris sendiri dan memperbarui `display_name`.

## Hasil
### Lapis data (`data/profile/`)
- `ProfileModels.kt`: `UserProfile`, `normalizeDisplayName` (spasi dan karakter kontrol dirapikan, kosong atau > 80 ditolak), `firstName`, `initialOf`, `isSafeAvatarUrl`. Murni, tanpa Android.
- `ProfileStore.kt`: antarmuka `ProfileStore` dan `SupabaseProfileStore` (`select` dengan filter `id`, `update` `display_name`). Klien Supabase diminta lewat fungsi, seperti `SyncManager`.
- `ProfileCache.kt`: salinan di `SharedPreferences`, ditandai id pemilik; profil akun lain tidak pernah dikembalikan.
- `AvatarLoader.kt`: unduh foto lewat OkHttp (`HttpClients.image`), hanya https, maksimal 2 MB dibaca bertahap, dikecilkan dengan `inSampleSize`, cache memori (8) dan cache disk (`cacheDir/avatars`).

### `ProfileController` (`viewmodel/`)
Mengikuti `currentUser` dari `AccountSyncController`. Saat akun berganti: tampilkan salinan akun itu, lalu segarkan dari server (gagal = diam). Menyimpan nama: rapikan, validasi, kirim, lalu **baca ulang dari server** dan bandingkan; bila server diam-diam tidak mengubah baris, hasilnya dilaporkan sebagai gagal. Keluar menghapus salinan. Tombol Sinkron dan pembukaan halaman Akun ikut menyegarkan profil.

### UI
- `AkunScreen` (rute `akun`): `ProfilCard` (foto 72 dp, nama, email, Ubah Nama, penjelasan pemakaian nama) lalu `AkunGroup` (tidak berubah). Kartu profil hanya tampil setelah masuk.
- `ProfileAvatar` (foto, atau huruf pertama, atau ikon akun) dan `ProfilRingkas` di `ui/components/`.
- Header Beranda: ikon profil menjadi `HeaderProfileBtn`; menu samping: `DrawerProfileRow`; sapaan: "Selamat pagi, William".
- Pengaturan kehilangan grup Akun (`SettingsAkun` menjadi `AkunUi`); `SettingsAccountGroups.kt` dipecah menjadi `AkunGroup.kt` dan `SettingsDataGroup.kt` dan dikosongkan.

### AI (K-34)
`AiChatService.chat` dan `chatStream` serta `AiBackend.chat` menerima `userName: String? = null`; `AiPrompts.chatSystem(ctx, userName)` menambahkan baris `NAMA PENGGUNA: …` dengan aturan pemakaian. Hanya `DiskusiController` yang mengirimnya (dibaca tiap giliran lewat lambda). Nama dirapikan lagi di `chatSystem` (satu baris, ≤ 40 karakter) karena berasal dari server. Prompt tanpa nama sama persis dengan sebelumnya (diuji).

## Risiko dan keterbatasan
- Nama dikirim ke penyedia AI (bawaan maupun kunci sendiri) pada jalur Diskusi; `docs/PLAY_DATA_SAFETY.md` diperbarui. Penyedia AI lewat `ai-proxy` menerima nama di dalam prompt sistem seperti isi prompt lainnya.
- Mengubah nama butuh koneksi internet (sumber kebenaran di server). Saat offline dialog menampilkan galat; nama lama tetap.
- Foto tidak bisa diganti dari aplikasi (hak UPDATE `avatar_url` ada di server, tetapi sengaja tidak dipakai; mengunggah foto butuh Storage dan keputusan tersendiri).
- Hapus akun di dalam aplikasi tetap belum ada (lihat `kesiapan-rilis-06des2026.md`); halaman Akun kini tempat alami tombolnya.
- Teks halaman Akun masih berbahasa Indonesia tetap (belum lewat `Str`), seperti sebagian besar teks Pengaturan; lihat `audit-multi-bahasa-02des2026.md`.

## Verifikasi
- Kurung biasa dan kurawal seimbang di semua berkas yang disentuh (dicek dengan skrip; ketidakseimbangan kurung biasa yang muncul hanya berasal dari "https://" di dalam string yang terpotong pengurai kasar skrip).
- Semua pemakai `onSettings` Beranda, `SettingsAkun`, dan `SettingsScreen(akun = …)` sudah diganti; tidak ada sisa rujukan.
- Tes baru: `ProfileModelsTest` (10), `ProfileControllerTest` (15), `AiPromptsChatSystemTest` (5), tambahan di `HttpClientsTest`.
- Belum dikompilasi dan tes belum dijalankan. Titik paling berisiko: pemanggilan Postgrest di `ProfileStore.kt` (`select`/`update` pada `profiles`, polanya sama dengan `SyncSteps.kt` dan tombstone), `AvatarLoader.kt` (OkHttp dan `BitmapFactory`), dan parameter baru `userName` pada antarmuka AI.
