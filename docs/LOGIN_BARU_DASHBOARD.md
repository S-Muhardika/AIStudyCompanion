# Pengaturan Dashboard untuk Login Baru (v2.2.118)

Disusun 8 Desember 2026. Kode login email, Discord, dan Facebook sudah ada di aplikasi, tetapi TIDAK akan berfungsi sebelum langkah di bawah dikerjakan pemilik proyek di dashboard masing-masing. Semua langkah ini tidak dapat dilakukan dari kode.

Tiga nilai yang dipakai berulang:
- **Alamat callback Supabase** (dipasang di Discord dan Facebook): `https://idjzudpdbhmrwyxrjqec.supabase.co/auth/v1/callback`
- **Alamat kembali ke aplikasi** (dipasang di Supabase): `com.ruangkerja.companion://login-callback`
- **Alamat petunjuk hapus data** (dipasang di Facebook): `https://s-muhardika.github.io/AIStudyCompanion/hapus-akun.html`

## 1. Supabase (wajib untuk ketiganya)
1. Authentication > URL Configuration > **Redirect URLs** > Add URL: `com.ruangkerja.companion://login-callback` (persis, tanpa garis miring di akhir). Tanpa ini, tautan konfirmasi email, tautan atur ulang kata sandi, dan login Discord/Facebook tidak bisa kembali ke aplikasi.
2. Authentication > Sign In / Providers > **Email**: aktifkan. Biarkan **Confirm email** menyala. Atur **Minimum password length** = 8 (sama dengan aplikasi).
3. Authentication > **SMTP Settings**: pasang SMTP sendiri (misalnya Resend, Brevo, atau SMTP Gmail dengan sandi aplikasi). Email bawaan Supabase dibatasi sangat ketat (hanya beberapa email per jam dan hanya ke anggota tim), sehingga pendaftaran dan atur ulang kata sandi akan gagal bagi pengguna biasa.
4. Authentication > **Email Templates**: tinjau templat "Confirm signup" dan "Reset password". Pastikan tautannya memakai `{{ .ConfirmationURL }}` (bawaan sudah benar) dan ubah teks ke bahasa Indonesia bila mau.
5. Authentication > Sign In / Providers: **jangan** mengaktifkan penyedia yang tidak dipakai. Jangan menyalakan opsi yang mengizinkan masuk dengan email belum terverifikasi; Supabase menautkan identitas yang beralamat email terverifikasi sama ke satu akun, dan celah ini bergantung pada verifikasi tersebut.
6. (Disarankan) Authentication > Attack Protection > aktifkan **Leaked password protection** (memeriksa kata sandi terhadap daftar kebocoran; setahuku fitur ini hanya ada di paket berbayar Supabase; advisor keamanan menandainya belum aktif).
7. (Disarankan) Authentication > Attack Protection: aktifkan **CAPTCHA** (Cloudflare Turnstile atau hCaptcha) setelah aplikasi siap. Catatan: CAPTCHA memerlukan perubahan di aplikasi (token CAPTCHA dikirim saat daftar); belum ada di v2.2.118.

## 2. Discord
1. https://discord.com/developers/applications > New Application.
2. OAuth2 > **Redirects** > tambahkan alamat callback Supabase di atas.
3. Salin **Client ID** dan **Client Secret** (Reset Secret bila perlu).
4. Supabase > Authentication > Sign In / Providers > Discord: aktifkan, tempel Client ID dan Secret, simpan.
5. Scope yang dipakai: `identify` dan `email` (bawaan Supabase). Pengguna Discord tanpa email terverifikasi tidak bisa masuk.

## 3. Facebook
1. https://developers.facebook.com > My Apps > Create App (tipe Consumer atau "Authenticate and request data from users with Facebook Login").
2. Tambahkan produk **Facebook Login** > Settings > **Valid OAuth Redirect URIs**: alamat callback Supabase di atas.
3. Permissions: `email` dan `public_profile` (keduanya tersedia tanpa App Review).
4. Settings > Basic: isi **Privacy Policy URL** = `https://s-muhardika.github.io/AIStudyCompanion/privasi.html` dan **User Data Deletion** = alamat petunjuk hapus data di atas, ikon aplikasi, dan kategori.
5. Salin **App ID** dan **App Secret**; Supabase > Providers > Facebook: aktifkan dan tempel, simpan.
6. Aplikasi Facebook baru berstatus **Development**: hanya akun yang tercatat sebagai Admin/Developer/Tester yang bisa masuk. Untuk pengguna umum, ubah ke **Live** (toggle di bagian atas dashboard); ini mensyaratkan butir 4 terisi.

Catatan v2.2.120: aplikasi memakai alur PKCE. Tautan konfirmasi email dan atur ulang kata sandi hanya membuat sesi bila dibuka di HP yang sama dengan yang memintanya (email tetap terkonfirmasi di perangkat lain, tetapi pengguna harus masuk manual).

## 4. Provider lain (Instagram, TikTok, dan sebagainya)
Supabase tidak mendukung Instagram dan TikTok sebagai penyedia login bawaan. Yang didukung secara asli antara lain: Google, Discord, Facebook, GitHub, Twitch, Spotify, Slack, Apple, dan beberapa lainnya. Menambah penyedia di aplikasi cukup satu entri di `SocialProvider` (`auth/AuthSession.kt`) dan satu cabang di `SupabaseAuthManager.signInWithSocial`, ditambah pengaturan di dashboard seperti di atas.

## 5. Catatan keamanan dan penyalahgunaan AI
Pendaftaran email yang mudah melemahkan batas AI per akun (60 per hari): satu orang bisa membuat banyak akun dengan email sekali pakai. Lapisan yang tetap berlaku: batas per perangkat (60 per hari, ID acak per instalasi), anggaran harian global per penyedia AI, wajib konfirmasi email, dan (bila dipasang) CAPTCHA serta SMTP sendiri. Bila anggaran global sering habis, pertimbangkan menurunkan batas per perangkat atau menambah CAPTCHA.

## 6. Daftar periksa uji di HP (setelah dashboard siap)
Lihat `docs/PANDUAN_PASANG_DAN_TES.md`, bagian v2.2.118.

## 7. Logo penyedia di tombol masuk (v2.2.119)
Berkas logo TIDAK ikut di kode (merek dagang, tiap penyedia punya aturan). Unduh yang resmi lalu letakkan di `app/src/main/res/drawable-xhdpi/` dengan nama persis di bawah. Format PNG berlatar transparan, kira-kira 96 x 96 piksel (atau XML vector bila kamu punya SVG yang sudah dikonversi; letakkan di `drawable/`). Jangan ubah warna, bentuk, atau perbandingan logo. Tanpa berkas, tombol tetap jalan dengan ikon pengganti.

| Penyedia | Nama berkas | Sumber resmi |
|---|---|---|
| Google | `brand_google.png` | https://developers.google.com/identity/branding-guidelines (ambil logo "G" standar; ikuti aturan tombolnya) |
| Discord | `brand_discord.png` | https://discord.com/branding (logo Discord / Clyde sesuai aturan di halaman itu) |
| Facebook | `brand_facebook.png` | https://www.meta.com/brand/resources/facebook/logo/ (logo "f"; baca aturan pemakaian untuk tombol login) |

Email memakai ikon surat RKR (`ic_mail`), tanpa berkas tambahan.
