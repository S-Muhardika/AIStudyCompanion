# Tugas Pemilik Proyek (di luar kode)

Diperbarui 8 Desember 2026 (v2.2.119). Daftar ini berisi pekerjaan yang hanya bisa dikerjakan pemilik proyek di dashboard atau akun masing-masing. Urutannya dari yang paling menghalangi. Centang di sini saat selesai.

## A. Agar login baru berfungsi (v2.2.118)
- [ ] Supabase: tambahkan Redirect URL `com.ruangkerja.companion://login-callback`
- [ ] Supabase: aktifkan penyedia Email (Confirm email tetap menyala, panjang minimal 8)
- [ ] Supabase: pasang SMTP sendiri (Resend, Brevo, dan sejenisnya)
- [ ] Discord: buat aplikasi developer, isi Client ID dan Secret ke Supabase
- [ ] Facebook: buat aplikasi developer, isi App ID dan Secret ke Supabase; tambahkan akun uji sebagai Tester
- Rincian: `docs/LOGIN_BARU_DASHBOARD.md` bagian 1 sampai 3.

## B. Agar tombol berlogo tampil lengkap (v2.2.119) — SELESAI 8 Desember 2026
- [x] Unduh logo resmi Google, Discord, Facebook; simpan sebagai `brand_google.png`, `brand_discord.png`, `brand_facebook.png` di `app/src/main/res/drawable-xhdpi/`
- Rincian dan tautan sumber: `docs/LOGIN_BARU_DASHBOARD.md` bagian 7.

## C. Blokir rilis publik di Play
- [ ] GitHub: Settings > Pages > branch `main`, folder `/docs`; buka `privasi.html` dan `hapus-akun.html` di peramban untuk memastikan tampil
- [ ] Play Console: isi alamat kebijakan privasi `https://s-muhardika.github.io/AIStudyCompanion/privasi.html`
- [ ] Play Console: isi formulir Data Safety (`docs/PLAY_DATA_SAFETY.md`) dan deklarasi izin alarm tepat dan kalender
- [ ] Facebook: isi Privacy Policy URL dan User Data Deletion URL (`.../hapus-akun.html`) sebelum aplikasinya dijadikan Live
- [ ] Layar persetujuan OAuth Google: isi alamat kebijakan privasi, lalu ajukan verifikasi scope `calendar.events` (`docs/VERIFIKASI_OAUTH_GOOGLE.md`). Risiko: Google bisa menolak domain `github.io`; alternatifnya domain sendiri yang diarahkan ke Pages, atau rilis pertama tanpa sinkron Google Kalender.
- [ ] Konfirmasi dua kalimat bawaan saya di K-41: "tidak ditujukan bagi anak di bawah 13 tahun" dan komitmen hapus lewat email dalam 30 hari

## D. Keamanan dan operasional
- [ ] Supabase: aktifkan Leaked password protection (Attack Protection; bila paketmu mendukung)
- [ ] Cek isi folder `shared_prefs/` aplikasi di HP: adakah berkas `com.ruangkerja.companion_preferences.xml` berisi token sesi (verifikasi aturan backup, S-1 audit pra-rilis)
- [ ] (Disarankan) CAPTCHA untuk pendaftaran email; perlu perubahan aplikasi, minta saya mengerjakan bagiannya
- [ ] Cek kunci API penyedia AI yang masih kosong di edge function `ai-proxy` dan pemakaian AI harian (saya bisa membacanya bila diminta)

## E. Pembersihan manual berkas lama
- [ ] Hapus: `debug/` (aktivitas debug lama), `network/AiHttpClient.kt`, `res/layout/activity_main.xml`, `res/xml/interaction_service.xml`, `res/xml/recognition_service.xml`, dan (opsional) `SettingsAccountGroups.kt`

## F. Keputusan yang masih menunggu kamu
- R8/minify tetap ditunda (K-33) sampai ada waktu menguji rilis.
- Tawaran: bersihkan sekitar 21 komentar `[BELUM DIUJI DI COMPILER ANDROID ...]`.
- `./gradlew test` belum pernah dilaporkan hasilnya (tes baru: AuthInputTest, LoginControllerTest, tes aset RKR).
- Ide WebView untuk editor materi: belum diputuskan.
