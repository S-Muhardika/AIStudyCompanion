# Audit Pra-Rilis (v2.2.119 ke v2.2.120)

Tanggal: 8 Desember 2026. Cakupan sengaja difokuskan pada hal yang BARU sejak audit terakhir: hapus akun, login baru (email, Discord, Facebook), tautan balik (deep link), halaman web, dan keadaan server produksi. Audit ini dibaca ulang dari nol; laporan lama hanya pembanding.

## 1. Cakupan dan metode
| Bagian | Cara |
|---|---|
| `AndroidManifest.xml`, `backup_rules.xml`, `data_extraction_rules.xml` | dibaca penuh |
| `auth/*` (manager, sesi, callback, input), `LoginController`, `AccountSyncController` | dibaca penuh |
| Server Supabase: tabel, kebijakan RLS, hak eksekusi fungsi, pemicu profil, advisor keamanan dan performa | dibaca langsung dari proyek produksi lewat kueri baca-saja (tanpa mengubah data) |
| Edge function `ai-proxy` v58 | gerbang autentikasi (`auth/authentication.ts`) dan awal `index.ts` dibaca; sisa 25 berkas TIDAK dibaca ulang (tidak berubah sejak audit 29 Nov) |
| `LocalStorage`, `AppRepository`, `SyncManager`, layar UI | TIDAK dibaca ulang penuh; mengandalkan audit 29 sampai 30 Nov dan tes yang ada. Hanya di-grep untuk pola bahaya (WebView, TrustManager, PendingIntent, zip, log token, secret) |
| Pemindai otomatis (OSV, Gitleaks, Semgrep) | tidak dijalankan: jaringan sandbox mati. Diganti grep manual untuk secret |

## 2. Build dan tes
Build debug v2.2.119 sukses di HP William. `./gradlew test` belum pernah dilaporkan hasilnya (BELUM DIUJI). Lint tidak dijalankan. Perubahan v2.2.120 BELUM DIKOMPILASI.

## 3. Temuan
| ID | Tingkat | Temuan | Status |
|---|---|---|---|
| T-1 | TINGGI | Login memakai alur implicit (bawaan library) sementara `AuthCallbackActivity` bersifat BROWSABLE. Skenario: penyerang membuat akun sendiri di Supabase, mengambil token sesinya, lalu mengirim korban tautan `com.ruangkerja.companion://login-callback#access_token=...&refresh_token=...` (halaman web, pesan, atau aplikasi lain). Aplikasi korban masuk ke akun penyerang, dan data yang korban buat sesudahnya tersinkron ke akun yang dikuasai penyerang. Prasyarat: korban mengetuk tautan lalu terus memakai aplikasi tanpa memperhatikan akun di halaman Akun | DIPERBAIKI di v2.2.120 (PKCE, K-44); BELUM DIUJI di perangkat |
| S-1 | SEDANG | Sesi login Supabase kemungkinan disimpan di berkas preferensi bawaan (`com.ruangkerja.companion_preferences.xml`) yang tidak dikecualikan dari Auto Backup; hanya `app_prefs.xml` yang dikecualikan. Token bisa ikut cadangan ke akun Google pemilik. Lokasi sebenarnya BELUM DIVERIFIKASI (kode library tidak ada di sini) | Dimitigasi di v2.2.120 (dua berkas aturan memuat pengecualian tambahan; aman bila berkas tidak ada). Verifikasi: lihat isi `shared_prefs/` di HP |
| S-2 | SEDANG | "Leaked password protection" belum aktif (advisor Supabase). Relevan sekarang karena ada pendaftaran email | Butuh tindakan William di dashboard (setahuku fitur paket berbayar); tercatat di daftar tugas |
| S-3 | SEDANG | Daftar email yang mudah melemahkan batas AI per akun (60/hari): email sekali pakai membuat akun baru. Lapisan yang tetap berlaku: batas per perangkat, anggaran harian per penyedia, wajib konfirmasi email | Diterima dengan sadar (K-42); CAPTCHA disarankan sebelum rilis besar |
| S-4 | RENDAH | `ExportController.restoreFromFile` membaca `data.json` dari zip sepenuhnya ke memori tanpa batas ukuran. Zip berukuran sangat besar yang dipilih pengguna sendiri bisa membuat aplikasi kehabisan memori (bukan celah jarak jauh) | Belum diperbaiki; usulan: batasi ukuran baca (misalnya 50 MB) |
| S-5 | RENDAH | `deviceId` dikirim klien dan tidak diverifikasi; batas per perangkat bisa dihindari dengan mengganti id. Batas per akun dan anggaran global tetap berlaku | Diketahui, dicatat sebelumnya |
| S-6 | INFORMATIF | Advisor performa: 8 indeks belum terpakai (data masih kecil) | Tidak perlu tindakan sekarang |

## 4. Dikonfirmasi aman
- RLS aktif di 9 tabel publik. Semua tabel data pengguna memakai kebijakan `(select auth.uid()) = user_id` untuk peran `authenticated`; `profiles` hanya bisa dibaca dan diubah pemiliknya, tanpa insert/delete dari klien. Dua tabel pemakaian AI (RLS tanpa kebijakan) memang hanya diakses service role dari edge function.
- Semua fungsi di skema `public` dan `private` memiliki `search_path` kosong. Peran `anon` dan `public` TIDAK bisa mengeksekusi satu pun. Peran `authenticated` hanya bisa mengeksekusi `delete_my_account` (disengaja; fungsi hanya menghapus baris milik `auth.uid()` sendiri) dan `touch_profile_updated_at` (fungsi pemicu).
- Pemicu profil menangani nama dan foto kosong (pendaftaran email aman) dan menolak `avatar_url` non-https.
- `ai-proxy`: JWT diverifikasi ke server Auth untuk SEMUA aksi (fail closed), `userId` hanya dari token terverifikasi, tidak pernah dari isi permintaan; `verify_jwt` aktif.
- Manifest: komponen yang diekspor hanya yang wajib (peluncur, `BootReceiver`, dan `AuthCallbackActivity` untuk tautan balik); receiver lain `exported=false`; FileProvider tidak diekspor.
- Semua `PendingIntent` memakai `FLAG_IMMUTABLE`. Tidak ada WebView, `TrustManager` kustom, atau `HostnameVerifier`. Tidak ada log yang memuat token atau kata sandi.
- Tidak ada secret hardcoded di kode, gradle, atau xml; URL dan kunci anon Supabase datang dari `local.properties` (kunci anon memang dirancang publik dan dilindungi RLS). Nilai secret tidak ditampilkan di laporan ini.
- Impor zip hanya membaca `data.json` ke memori, tidak pernah memakai nama entri sebagai jalur berkas (tidak ada zip-slip).
- Tautan balik hanya memproses tautan ber-skema dan host aplikasi.

## 5. False positive / terkoreksi
- Advisor "SECURITY DEFINER dapat dieksekusi pengguna masuk" untuk `delete_my_account`: disengaja (fitur hapus akun), bukan celah.
- Advisor "RLS tanpa kebijakan" untuk dua tabel pemakaian AI: disengaja (hanya service role).

## 6. Belum diuji
- Kompilasi v2.2.120 (khususnya `import io.github.jan.supabase.auth.FlowType` dan `flowType = FlowType.PKCE`; sumber dokumentasi menunjukkan `install(Auth) { flowType = FlowType.PKCE }`, tetapi impornya tidak tercantum di sana).
- Perilaku PKCE di perangkat: tautan konfirmasi dan atur ulang kata sandi, Discord, Facebook, dan uji tautan palsu (langkah di PANDUAN v2.2.120).
- `./gradlew test`, lint, pemindai dependensi (OSV) dan secret (Gitleaks).
- Seluruh pengaturan dashboard (Supabase, Discord, Facebook, SMTP) dan verifikasi OAuth Google.

## 7. Perbaikan yang diterapkan (v2.2.120)
T-1 (PKCE + `RecoveryRequest`, tes `AuthInputTest`), S-1 (pengecualian backup), dan pembersihan 21 komentar `[BELUM DIUJI DI COMPILER ...]` yang usang.

## 8. Langkah berikutnya (urut prioritas)
1. Build v2.2.120 dan jalankan enam tes di PANDUAN (terutama butir 5, uji tautan palsu).
2. Selesaikan dashboard login dan daftar tugas pemilik proyek (`docs/TUGAS_PEMILIK_PROYEK.md`).
3. Aktifkan Leaked password protection dan, sebelum rilis besar, CAPTCHA pendaftaran.
4. Batasi ukuran baca impor zip (S-4).
5. Jalankan `./gradlew test` dan lint di AndroidIDE, kirim hasilnya.

## 9. Cara mengulang
Kueri baca-saja ke Supabase (kebijakan: `pg_policies`; hak fungsi: `has_function_privilege`; advisor keamanan dan performa), `grep` pola pada `app/src/main`, dan baca manifest serta berkas `auth/`.
