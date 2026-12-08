# Kesiapan rilis (6 Des 2026)

Dasar: `audit-solid-ulang-dan-lisensi-29nov2026.md` (butir kepatuhan rilis) dan penutupan SOLID (v2.2.101 sampai v2.2.109). Dikerjakan pada v2.2.110.

## Yang dikerjakan
| Butir | Hasil |
|---|---|
| Lisensi proyek dan atribusi | `LICENSE` (MIT, v2.2.83) sudah ada. Baru: dialog "Lisensi Sumber Terbuka" di Pengaturan > Data & Privasi, memuat lisensi aplikasi dan daftar pustaka runtime dengan lisensinya (Apache-2.0, MIT, ketentuan Google). Pustaka debug dan tes tidak ikut rilis dan tidak didaftar. |
| `androidx.credentials` alpha | Dari 1.7.0-alpha03 ke 1.6.0 stabil (rilis April 2026, dari halaman rilis AndroidX; kedua artefak dirilis dengan nomor yang sama). Kode memakai empat kelas inti yang ada di rilis stabil. |
| Data Safety | `docs/PLAY_DATA_SAFETY.md`: aliran data per fitur, kategori Play, SDK, dan butir yang perlu dicek. |
| R8 | Sengaja ditunda (K-33). |

## Temuan baru yang menghalangi rilis publik
1. **Tidak ada hapus akun di dalam aplikasi.** Wajib bagi aplikasi Play yang memungkinkan membuat akun. Dicek ke skema server: semua kunci asing ke `auth.users` bersifat `CASCADE`, sehingga satu fungsi server yang menghapus akun pemanggil sudah cukup untuk membersihkan datanya. Belum dikerjakan karena membuat fungsi server berhak istimewa dan menghapus data pengguna adalah perubahan yang perlu persetujuan eksplisit.
2. **Kebijakan privasi** belum ada.
3. **Verifikasi OAuth Google** untuk scope `calendar.events`.
Rincian di `docs/PLAY_DATA_SAFETY.md` bagian 5.

## Yang belum dapat dibuktikan
- Lisensi `googleid` belum dapat dibaca dari sumber resminya (halaman Maven menolak akses otomatis); di dialog ia digolongkan "Ketentuan layanan Google" bersama Play services dan ML Kit, bukan diberi lisensi tertentu.
- Daftar pustaka turunan lengkap butuh `./gradlew :app:dependencies` di mesin build; dialog menyatakan bahwa pustaka turunan tunduk pada lisensinya masing-masing.
- Klaim ML Kit tentang metrik pemakaian perlu dicek pada halaman "Data disclosure" Google.
- Belum dikompilasi: `LicensesDialog.kt` dan perubahan versi `androidx.credentials`.

## Sisa sebelum rilis publik
Hapus akun, kebijakan privasi, verifikasi OAuth, R8 dengan build rilis yang diuji (K-33), redesain `chunks.json` (ditunda), konsolidasi paket `mindmap/` (ditunda), dan bahasa (lihat `audit-multi-bahasa-02des2026.md`).
