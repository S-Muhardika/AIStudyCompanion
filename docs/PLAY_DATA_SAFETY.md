# Bahan jawaban Data Safety (Play Console)

Disusun 6 Desember 2026 dari kode (v2.2.110), manifes, dan skema server Supabase. Ini bahan kerja untuk mengisi formulir, bukan nasihat hukum dan bukan jawaban yang sudah dikirim. Hal yang tidak dapat dipastikan dari kode ditandai **[cek]**: periksa sendiri di dokumentasi penyedia atau di Play Console sebelum mengirim. Bila perilaku aplikasi berubah (penyedia AI baru, SDK baru), dokumen ini perlu diperbarui.

## 1. Data yang tidak pernah meninggalkan perangkat
Tanpa login dan tanpa memakai fitur AI, seluruh isi belajar (Ruang Kerja, Bab, Materi, Catatan, Tugas, Draf, Jadwal, flashcard, mind map, riwayat Diskusi) hanya tersimpan sebagai berkas JSON di penyimpanan privat aplikasi. Pengenalan teks (OCR) dari foto memakai ML Kit pada perangkat.

## 2. Data yang dikirim ke server, per fitur
| Fitur | Data yang dikirim | Ke mana | Wajib atau opsional |
|---|---|---|---|
| Masuk dengan Google | Token identitas Google (email, nama, ID akun Google) | Supabase Auth (hosted) | Opsional |
| Masuk dengan email dan kata sandi (v2.2.118) | Email dan kata sandi (disimpan sebagai hash oleh Supabase Auth); email konfirmasi dan atur ulang dikirim lewat SMTP pengembang | Supabase Auth (hosted), penyedia SMTP | Opsional |
| Masuk dengan Discord atau Facebook (v2.2.118) | Email, nama atau nama pengguna, ID akun, foto profil (bila tersedia) dari penyedia; login terjadi di peramban pada situs penyedia | Supabase Auth (hosted); Discord, Meta | Opsional |
| Sinkronisasi (setelah masuk) | Ruang Kerja, Bab (termasuk catatan, ringkasan, mind map), Materi, set flashcard, Tugas, Draf, beserta ID akun | Supabase Postgres (hosted), dilindungi RLS per `user_id` | Opsional, aktif setelah masuk |
| Fitur AI bawaan (ringkas, flashcard, mind map, Diskusi, penamaan) | Teks yang dikirim ke AI: isi Materi atau Bab terkait, pertanyaan, dan potongan riwayat Diskusi; khusus Diskusi, nama depan pengguna yang sudah masuk (v2.2.111, K-34) | Fungsi `ai-proxy` (Supabase Edge) lalu penyedia AI yang dipilih server (Gemini, Groq, OpenRouter, NVIDIA, Z.ai, Cohere, SiliconFlow, Cloudflare Workers AI, Aion Labs) | Opsional, dimulai pengguna; butuh login |
| Profil (halaman Akun, v2.2.111) | Nama tampilan yang diubah pengguna (disimpan di `profiles.display_name`); foto hanya dibaca dari `profiles.avatar_url` dan diunduh dari alamatnya (host Google) | Supabase Postgres (hosted); unduhan foto langsung ke host foto dari perangkat | Opsional, setelah masuk |
| Fitur AI dengan kunci sendiri (BYOK, Pengaturan > Lanjutan) | Teks yang sama, langsung ke penyedia yang dikonfigurasi pengguna, memakai kunci milik pengguna | Penyedia yang dipilih pengguna | Opsional |
| Impor dari URL | URL halaman yang diimpor | Jina Reader (`r.jina.ai`); kunci API Jina milik pengguna bila diisi | Opsional |
| Google Kalender (Tugas) | Judul, deskripsi, dan tenggat tugas yang disinkronkan ke kalender; token akses scope `calendar.events` tersimpan di perangkat | Google Calendar API | Opsional, butuh izin Google |
| Kalender perangkat | Dibaca dan ditulis lokal lewat izin `READ_CALENDAR` dan `WRITE_CALENDAR` | Tidak keluar dari perangkat | Opsional |

Data yang dicatat server selain konten pengguna (dari skema yang dicek 6 Desember 2026): `ai_usage_account_daily` (jumlah permintaan AI per hari per akun), `ai_usage_daily` (jumlah per hari, per ID perangkat acak per instalasi, per penyedia), dan `profiles` (nama tampilan dan URL avatar dari akun Google). Isi pertanyaan atau jawaban AI tidak disimpan di tabel mana pun di skema `public`. Log platform Supabase atau penyedia AI di luar kendali aplikasi **[cek]**.

## 3. Pemetaan ke kategori Data Safety
| Kategori Play | Dikumpulkan? | Dibagikan? | Catatan |
|---|---|---|---|
| Info pribadi: nama, alamat email, ID pengguna | Ya, hanya bila masuk | Tidak (Supabase bertindak sebagai pemroses atas nama aplikasi) | Opsional; tujuan: fungsi aplikasi, manajemen akun |
| Konten pengguna: lainnya (catatan, materi, tugas, draf) | Ya, hanya bila masuk (sinkron) atau memakai AI | Ya, teks dikirim ke penyedia AI saat fitur AI dipakai **[cek: apakah pengiriman ke penyedia AI dihitung "dibagikan" atau "diproses atas nama"; Play menganggap pengiriman ke pemroses atas nama Anda tidak sebagai berbagi, tetapi pengguna yang memakai kunci sendiri mengirim ke pihak yang mereka pilih]** | Opsional, dimulai pengguna |
| Foto dan video | Tidak dikirim; foto dipakai untuk OCR di perangkat | Tidak | Kamera hanya untuk memindai teks |
| Aktivitas aplikasi dan info perangkat | Jumlah permintaan AI dan ID perangkat acak per instalasi | Tidak | ID acak bukan ID iklan |
| Lokasi, kontak, keuangan, kesehatan, riwayat web | Tidak | Tidak | Tidak ada izin atau kode untuk itu |
| Diagnostik, crash | Tidak ada SDK crash atau analitik di `app/build.gradle` | Tidak | **[cek]** ML Kit mungkin mengirim metrik pemakaian SDK ke Google (lihat bagian 4) |

Enkripsi saat transit: semua panggilan jaringan lewat HTTPS. Pengguna dapat menghapus akun dan seluruh datanya di cloud dari dalam aplikasi (v2.2.116, K-40); jalur web masih belum ada: **lihat bagian 5**.

## 4. SDK pihak ketiga yang perlu dideklarasikan
- **ML Kit Text Recognition 16.0.1 (bundel)**: pengenalan berjalan di perangkat. Dokumentasi ML Kit menyatakan SDK dapat mengirim metrik performa dan penggunaan ke Google **[cek halaman "Data disclosure" ML Kit untuk versi ini]**; bila benar, isi sebagai data "Diagnostik" dan "Info perangkat atau ID lain" yang dikumpulkan dan dibagikan ke Google.
- **Google Play services Auth, Credential Manager, googleid**: masuk dan otorisasi Kalender. Data identitas ditangani Google; kebijakan privasi Google berlaku.
- **Supabase (auth-kt, postgrest-kt)**: klien untuk server hosted milik pengembang.
- **Discord dan Meta (Facebook)** (v2.2.118): hanya sebagai penyedia identitas lewat peramban (OAuth); tidak ada SDK mereka di aplikasi. Facebook mensyaratkan URL kebijakan privasi dan URL petunjuk hapus data (lihat `docs/LOGIN_BARU_DASHBOARD.md`).
- **OkHttp, Ktor**: pustaka jaringan tanpa pengumpulan data sendiri.

## 5. Kewajiban Play yang belum terpenuhi (blokir rilis publik)
1. **Penghapusan akun.** *Di dalam aplikasi: terpenuhi sejak v2.2.116, menunggu konfirmasi tes di perangkat.* Halaman Akun punya tombol "Hapus Akun…" dengan konfirmasi ketik "HAPUS"; fungsi server `delete_my_account()` menghapus baris `auth.users` pemanggil, dan semua tabel pengguna (`workspaces`, `chapters`, `materials`, `tasks`, `drafts`, `flashcard_sets`, `profiles`, `ai_usage_account_daily`) terhapus lewat `ON DELETE CASCADE` (diuji 7 Desember 2026). Tidak ikut terhapus: data lokal di perangkat, event Google Calendar yang sudah dibuat, dan `ai_usage_daily` (hitungan per ID perangkat acak, tidak terhubung ke akun); nyatakan ini di formulir Data Safety. **Yang masih kurang: tautan web** untuk meminta penghapusan tanpa membuka aplikasi (Play mewajibkannya dan menampilkannya di halaman toko). Cara termudah: halaman statis berisi langkah di aplikasi dan alamat surel kontak, atau halaman web yang masuk dengan Google lalu memanggil fungsi yang sama; keputusan ada pada pemilik proyek.
2. **Kebijakan privasi** pada URL publik: ditulis di v2.2.117 (`docs/privasi.html`, juga memuat ringkasan Inggris dan pernyataan Limited Use). **Masih perlu dilakukan pemilik proyek:** aktifkan GitHub Pages (Settings > Pages > branch `main`, folder `/docs`), lalu isi alamat `https://s-muhardika.github.io/AIStudyCompanion/privasi.html` di Play Console. Tautan hapus akun web untuk Play: `https://s-muhardika.github.io/AIStudyCompanion/hapus-akun.html` (v2.2.117).
3. **Verifikasi OAuth Google** untuk scope `calendar.events` (scope sensitif) bila aplikasi dirilis ke publik; di mode pengujian hanya pengguna uji yang dapat memberi izin. Bahan pengajuan: `docs/VERIFIKASI_OAUTH_GOOGLE.md` (dikerjakan di Google Cloud Console oleh pemilik proyek).
4. **Deklarasi izin** `SCHEDULE_EXACT_ALARM` (pengingat tugas) dan `READ_CALENDAR`/`WRITE_CALENDAR` di formulir Play, dengan alasan penggunaannya.
