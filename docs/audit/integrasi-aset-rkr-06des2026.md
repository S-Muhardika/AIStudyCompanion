# Integrasi RKR Asset Library v1 (6 Des 2026, v2.2.112)

Permintaan pemilik proyek: memasang 31 ikon UI, 6 ilustrasi Empty State, dan 9 Content Preview dari `RKR-Assets-v1.zip` ke aplikasi tanpa mengubah fungsi, navigasi, struktur utama, atau ikon launcher. Laporan ini adalah hasil tahap 8 (laporan integrasi).

## 1. Pemeriksaan dokumen dan isi paket
- `RKR-ASSET-REMEDIATION.md` dan `RKR-ASSET-RELEASE-VERIFICATION.md` dibaca penuh; `README.md` dan `asset-registry.csv` (46 aset: IC-001 sampai IC-031, ES-01 sampai ES-06, CP-01 sampai CP-09) dibaca; contoh XML ikon dan ilustrasi dibuka.
- Isi paket sesuai laporan: 37 VectorDrawable di `android-res/drawable/` (31 `ic_*`, 6 `es_*`), 9 `tile-*` masing-masing PNG, SVG, dan WebP (192 x 192 px, lossless).
- Lembar pratinjau (`previews/`) dilihat: 31 ikon garis, 6 ilustrasi, 9 ubin.
- Lisensi aset di registri: "Milik proyek RKR", digambar sendiri; tidak ada pihak ketiga yang perlu dicantumkan di layar Lisensi.

## 2. Audit proyek
| Hal | Temuan |
|---|---|
| Resource | `res/drawable/` kosong sebelumnya; hanya ikon launcher (`drawable-nodpi`, `mipmap-*`), `values`, `values-night`, `xml`. Tidak ada tabrakan nama. |
| Ikon | Material Icons (`material-icons-extended`), sekitar 279 pemakaian, hampir semuanya `Icon(Icons.X, …)` dengan warna dari token tema. |
| Tema | `AppTheme(themeMode, accent, language)`; mode Terang/Gelap/Otomatis dipilih di dalam aplikasi; 6 aksen (masing-masing varian gelap dan terang); token `AppBg`, `AppBgCard`, `AppBgMuted`, `AppText`, `AppTextMuted`, `AppTextDim`, `AppBorder`, `AppAccent`, `AppAccentSoft`, `LocalIsDark`. |
| Empty State | Sudah ada `EmptyView` dan `EmptyIconBadge` (kartu bergaris putus dengan lencana ikon), dipakai beberapa layar; beberapa kondisi kosong memakai teks atau `EmptyHint` sendiri. |
| Build | `minSdk 26` (VectorDrawable XML aman), Compose BOM 2026.03.00, `ui-tooling-preview` tersedia. |

Dua temuan yang menentukan desain:
1. Mode tema bukan konfigurasi malam sistem, jadi pemecahan `drawable-night/` yang disarankan laporan aset tidak akan ikut berganti saat pengguna mengubah tema di Pengaturan.
2. Enam ilustrasi memakai enam warna tertanam bergaya gelap-hijau (`#232825`, `#173A2E`, `#3FD6A0`, `#9BC4AE`, `#46504A`, `#5E8A74`): tanpa penanganan, tampak janggal di mode Terang dan tidak mengikuti aksen.

## 3. Keputusan (dijawab pemilik proyek)
| Pertanyaan | Jawaban |
|---|---|
| Cakupan penggantian ikon | Terbatas pada titik yang jelas padanannya; sisanya bertahap |
| Tema Empty State | Diwarnai ulang lewat kode Compose dari token tema |
| Status aktif ikon (set ikon tidak punya varian terisi) | Tetap ikon garis, dibedakan dengan warna aksen |
| Pemasangan ilustrasi | Hanya untuk 6 kondisi yang cocok |
Rangkuman keputusan teknis: K-36.

## 4. Pemetaan aset ke komponen
### Ikon (31)
| Ikon | Status | Komponen |
|---|---|---|
| `ic_home`, `ic_activity`, `ic_calendar` | Terpasang | Bottom navigation (`NavTab`, `AppBottomBar`) |
| `ic_draft`, `ic_favorite`, `ic_calendar`, `ic_todo_list` | Terpasang | Akses Cepat Beranda |
| `ic_content_materi`, `_catatan`, `_ringkasan`, `_mind_map`, `_flashcard`, `_diskusi` | Terpasang | Enam tab Bab (`ChapterDetailScreen`) |
| `ic_content_materi`, `_catatan`, `_ringkasan`, `ic_todo_list`, `ic_activity` | Terpasang | Ikon jenis di `AktivitasScreen` |
| `ic_folder`, `ic_book_open`, `ic_content_materi`, `ic_todo_list`, `ic_draft` | Terpasang | Ikon kiri baris Favorit |
| `ic_folder_plus`, `ic_layers`, `ic_add`, `ic_edit`, `ic_delete`, `ic_search`, `ic_share`, `ic_more`, `ic_close`, `ic_back`, `ic_filter`, `ic_sort`, `ic_success`, `ic_warning`, `ic_error`, `ic_info`, `ic_loading` | Katalog saja | Belum dipasang (17 ikon). `ic_loading` sebaiknya tetap `CircularProgressIndicator` sesuai catatan registri. |
Total 14 ikon terlihat di layar, 17 ada di katalog `RkrIcon` dan siap dipakai.

### Ilustrasi Empty State (6)
| Ilustrasi | Kondisi | Layar |
|---|---|---|
| `es_01_welcome_workspace` | Belum ada Ruang Kerja | `WorkspaceListScreen` |
| `es_02_empty_workspace` | Ruang Kerja belum punya Bab | `WorkspaceDetailScreen` |
| `es_03_empty_bab` | Bab belum punya Materi | `TabMateri` |
| `es_04_empty_search` | Pencarian tanpa hasil | `SearchScreen` |
| `es_05_empty_favorite` | Favorit kosong | `FavoritScreen` |
| `es_06_empty_draft` | Belum ada draft | `HomeDrawer` (ukuran 140 x 112 dp) |
Kondisi kosong lain (Aktivitas, Tugas, Flashcard, Ringkasan, Mind Map, Diskusi, ringkasan Beranda/Jadwal) tetap lencana ikon.

### Content Preview (9)
`tile_materi`, `tile_catatan`, `tile_ringkasan`, `tile_mind_map`, `tile_flashcard`, `tile_diskusi`, `tile_file_pdf`, `tile_file_image`, `tile_attachment` tersedia lewat `RkrContentPreviewImage`. Belum dipasang: aplikasi belum punya layar daftar lampiran atau kartu jenis konten yang memerlukannya, dan latar ubin sudah gelap (tidak mengikuti tema). Perlu keputusan desain tempat pemakaiannya.

## 5. Hasil integrasi
- Resource: 37 XML ke `res/drawable/` (isi tidak diubah), 9 WebP Lossless ke `res/drawable-xhdpi/` dengan nama `tile_*` (192 px = 96 dp; tanpa PNG, tanpa duplikat nama). Hanya WebP yang disalin; PNG dan SVG tetap di paket sumber.
- `ui/assets/RkrIcon.kt`: enum 31 ikon dan `RkrIcon.vector()`; warna ditentukan pemanggil (`tint`).
- `ui/assets/RkrIllustration.kt`, `RkrIllustrationPalette.kt`, `ImageVectorRecolor.kt`: ilustrasi dimuat dengan `ImageVector.vectorResource`, setiap warna polos dipetakan ke token tema, lalu digambar dengan `rememberVectorPainter`. Pemetaan: permukaan (Gelap `AppBgMuted`, Terang `AppBgCard`), aksen = `AppAccent`, isi aksen = permukaan dicampur aksen 18%, garis lembut = aksen dicampur teks 35%, garis netral = permukaan dicampur teks redup 40%, titik redup = aksen dicampur permukaan 45%. Semua turunan opak.
- `ui/assets/RkrContentPreview.kt`: enum 9 preview dan `RkrContentPreviewImage` (96 dp).
- Perubahan pada berkas yang ada (seluruhnya penggantian ikon atau satu parameter opsional): `AppNavigation.kt`, `CommonComponents.kt` (`EmptyView`), `BerandaDashboard.kt`, `ChapterDetailScreen.kt`, `AktivitasScreen.kt`, `FavoritScreen.kt`, `SearchScreen.kt`, `TabMateri.kt`, `WorkspaceDetailScreen.kt`, `WorkspaceListScreen.kt`, `HomeDrawer.kt`. Tidak ada perubahan rute, callback, data, atau logika.

## 6. Pemeriksaan yang sudah dilakukan
- Struktur resource diperiksa dengan skrip: 31 `ic_*` dan 6 `es_*` di `res/drawable/`, 9 `tile_*.webp` di `drawable-xhdpi/`, semua nama snake_case, tidak ada nama sama lintas format; ikon hanya berwarna `#FFFFFFFF` tanpa `android:tint`; ilustrasi hanya memakai enam warna yang dipetakan palet. Pemeriksaan yang sama menjadi `RkrAssetResourcesTest`.
- Keseimbangan kurung semua berkas Kotlin yang diubah atau baru; seluruh pemanggil `EmptyView`, `SearchHint`, `actIcon`, dan `NavTab` diperiksa setelah perubahan tanda tangan.
- Simulasi tampilan ilustrasi: enam ilustrasi dirender dengan peta warna yang sama (rumus palet diulang di skrip) pada mode Gelap (Indigo, Emerald) dan Terang (Indigo, Teal, Terracotta, Emerald). Semua terbaca; isi aksen, garis, dan titik mengikuti aksen. Ini simulasi di peramban, bukan render VectorDrawable Android.

## 7. Yang belum dan tidak dapat diperiksa di lingkungan kerja ini
Lingkungan kerja tidak memiliki Gradle, kompiler Kotlin/Android, aapt2, maupun perangkat atau emulator.
1. Kompilasi resource (aapt2) untuk 37 XML dan 9 WebP belum pernah dijalankan, termasuk pada paket sumbernya (laporan aset mencatat hal yang sama).
2. Kompilasi Kotlin: tipe dan API `ImageVector.Builder`, `VectorPath`, dan `VectorGroup` yang dipakai pada `ImageVectorRecolor.kt` mengikuti Compose UI yang dikenal, tetapi belum dikompilasi. Bila build gagal, kemungkinan besar di berkas ini.
3. Render di Android: titik `h0.01` pada `ic_more`, `ic_info`, `ic_warning`, `ic_content_ringkasan` (hanya yang terakhir terlihat di layar) belum dibuktikan bulat; 17 ikon dan 9 preview belum terlihat di layar mana pun; kontras ikon kecil 14 dp pada tab Bab belum diukur.
4. `./gradlew test` belum pernah dilaporkan; 10 tes baru ikut di dalamnya.
Daftar pemeriksaan di perangkat: `docs/PANDUAN_PASANG_DAN_TES.md`, v2.2.112.

## 8. Risiko dan sisa pekerjaan
- Ikon tab dan bottom nav kini garis semua; bentuk Beranda/Jadwal tidak lagi berubah saat aktif (keputusan 3).
- Ikon `ic_back` tidak ber-auto-mirror untuk bahasa kanan-ke-kiri; tidak relevan sampai ada bahasa RTL.
- Bila pemilik proyek ingin memeriksa seluruh 31 ikon, 6 ilustrasi, dan 9 preview sekaligus di perangkat, diperlukan layar galeri khusus build debug (menyentuh Pengaturan atau navigasi; tidak ditambahkan tanpa persetujuan).
- Pemasangan bertahap ikon sisanya (sekitar 250 pemakaian Material), keputusan tempat Content Preview, dan dua tema (Nusantara Modern, International Modern): ikon cukup mengikuti token warna baru; ilustrasi sudah memakai token yang sama.

## 9. Tambahan v2.2.113: ikon yang belum tercakup
Pemeriksaan pemakaian: aplikasi memakai 108 ikon Material berbeda (279 pemakaian); set v1 hanya punya padanan untuk sekitar 30. Kekurangan terbesar: panah dan buka-tutup (±26 pemakaian), AI/`AutoAwesome` (11), centang dan kotak pilihan (±11), pin/penanda/simpan (11), notifikasi dan waktu (±11), berkas dan lampiran (±16), sinkron/cloud (±6), tampilan (8), toolbar editor (±20), dan sekitar 30 ikon lain.
Hasil: 54 ikon baru (IC-032 sampai IC-085) digambar dengan standar v1, dirender dan diperiksa pada ukuran 72 px dan 24 px di latar gelap dan terang (simulasi peramban, bukan render Android), lalu ditambahkan ke `res/drawable/` dan `RkrIcon` (85 entri). Ikon `list-numbered` hanya dua baris karena tiga angka tidak terbaca pada 24 px. Titik kecil pada `list-bullet` digambar sebagai garis pendek (bukan `h0.01`) agar tidak bergantung pada perilaku titik nol-panjang. Belum dipasang di layar mana pun; belum ada ikon untuk beberapa Material yang jarang dipakai (mis. `Flag`, `Fullscreen`, `DriveFileMove`, `SwapHoriz`, `Event`).
Paket sumber terpisah untuk Asset Library: `RKR-Icons-v1.1-additions.zip`.

## 10. Tambahan v2.2.114: pemasangan ikon di seluruh aplikasi
Pertanyaan pemilik proyek: "Kenapa nggak langsung di pasang?" Jawaban jujur: pembatasan di K-36 butir 3 dibuat sebelum 54 ikon tambahan ada, dan menjadi tidak berguna begitu padanannya tersedia. Maka K-36 butir 3 diganti K-38.
Hasil: 278 pemakaian ikon Material ditemukan; 221 diganti `RkrIcon.X.vector()` di 35 berkas (1 diganti manual: `AppHeader` tombol kembali); 52 dipertahankan karena tidak ada padanan (termasuk hati Favorit); 1 dipertahankan karena berada pada nilai bawaan parameter (non-Composable).
Metode dan pemeriksaan: skrip (di luar proyek) memetakan nama Material ke `RkrIcon`, lalu menganalisis tumpukan kurung kurawal untuk memastikan tiap pemakaian berada di konteks Composable; lambda `onClick`/`on*`, `remember`, `derivedStateOf`, `LaunchedEffect`, dan nilai bawaan parameter dianggap bukan Composable. Setelah penggantian: kurung `{}()[]` seimbang di 151 berkas Kotlin; tiap berkas yang memakai `RkrIcon` mengimpor `ui.assets.*`; semua 77 nama `RkrIcon` yang dipakai ada di katalog.
Dua kekeliruan pengklasifikasi sempat ditemukan dan diperbaiki di skrip sebelum menerapkan: tanda `fun` dari fungsi lokal yang terdahulu terbaca sebagai fungsi pembungkus, dan jendela pembacaan header terlalu pendek untuk fungsi berparameter banyak.
Belum diperiksa (tidak ada kompiler/perangkat di sini): kompilasi Kotlin, ukuran visual ikon baru dibanding Material, dan rendering di Android. Risiko terbesar: panggilan `.vector()` di konteks non-Composable yang lolos dari analisis; kompiler akan menolaknya dengan pesan yang jelas.

## 11. Tambahan v2.2.115: sisa ikon Material dan tujuh ilustrasi
Permintaan pemilik proyek (7 Des 08:12): selesaikan 52 pemakaian Material yang tersisa dan beri ilustrasi untuk tujuh kondisi kosong.
Ikon: pemakaian tersisa dipilah menurut makna. Yang punya padanan di katalog dipetakan (`EditNote`→`Edit`, `Description`→`ContentMateri`/`File`/`Download`/`Draft`/`Folder`, `TaskAlt`→`TodoList`/`Success`, `PendingActions`→`Clock`, `ListAlt`→`ViewList`, `Bedtime`→`Moon`, `Alarm`→`Clock`, `Event`→`Calendar`, `Circle`→`Radio`, `SwapHoriz`→`Sync`, `ArrowDropDown`→`ChevronDown`, `SearchOff`→`Search`, hati→`Favorite`). 12 ikon digambar karena tidak ada padanannya: `flag`, `expand`, `collapse`, `wand`, `mic`, `minus`, `fullscreen`, `image_broken`, `calendar_off`, `sliders`, `scan`, `folder_move` (IC-086 sampai IC-097; 24 dp, garis 1,75, putih). Kini tidak ada `Icons.*` di kode dan impor `androidx.compose.material.icons` dihapus dari 41 berkas; satu-satunya keterkaitan tersisa adalah dependensi `material-icons-extended` di `build.gradle` (belum dihapus).
Ilustrasi: tujuh VectorDrawable baru, memakai tepat enam warna sumber palet (diperiksa skrip dan `RkrAssetResourcesTest`): `es_07_empty_activity` (linimasa), `es_08_empty_tasks` (papan centang dengan lencana tambah), `es_09_empty_flashcard` (dua kartu dan kilau), `es_10_empty_summary` (halaman berpoin dan kilau), `es_11_empty_mindmap` (simpul pusat dan empat cabang), `es_12_empty_chat` (dua gelembung), `es_13_empty_notification` (lonceng tenang). Dipasang pada Aktivitas, tab Tugas (kosong dan kosong per status), Flashcard, Ringkasan, Mind Map, Diskusi (150 x 120 dp), dan Pusat Notifikasi (160 x 128 dp, hanya untuk kosong total; kosong per tab tetap teks). Satu perbedaan dari daftar awal: kondisi "Jadwal" hanya berupa baris petunjuk satu baris di dalam kartu, tidak cocok untuk ilustrasi 200 x 160 dp, sehingga posisi ketujuh diberikan kepada Notifikasi.
Pemeriksaan: kurung seimbang di semua berkas Kotlin; tiap pemanggilan `.vector()` (289) berada di konteks Composable (satu dilaporkan skrip, `AppHeader` baris 416, sudah dikenal sebagai salah-baca karena nilai bawaan `= {}` pada parameter); semua nama `RkrIcon` dan `RkrIllustration` yang dipakai ada di katalog; pratinjau tujuh ilustrasi dirender pada Gelap dan Terang dengan rumus palet yang sama (simulasi peramban, bukan render Android).
Belum diperiksa: kompilasi Kotlin dan aapt2, tampilan di Android (terutama kesan hati garis dan ikon baru pada 14 sampai 22 dp).
Paket sumber untuk Asset Library: `RKR-Assets-v1.2-additions.zip` (12 ikon: XML dan SVG; 7 ilustrasi: XML; lembar pratinjau).

## 12. Tambahan v2.2.116: hapus akun
Bukan bagian integrasi aset; dicatat di sini karena sesi dan dokumen kesiapan rilis yang sama. Syarat Play "penghapusan akun" (lihat `PLAY_DATA_SAFETY.md` bagian 5) dikerjakan atas persetujuan pemilik proyek (7 Des 12:52). Server: migrasi `delete_my_account_rpc`. Aplikasi: `CloudSync.deleteAccount()` (`SyncManager`), `AccountDeletionController`, `AkunUi` (4 anggota baru), tombol dan dialog di `AkunGroup`, `AppViewModel` dan `AppNavRoutes`.
Diperiksa: fungsi server lewat transaksi yang dibatalkan paksa (cascade jalan, pengguna lain utuh, `anon` dan tanpa token ditolak, tanpa sisa); kurung seimbang di berkas Kotlin yang berubah; tidak ada pelaksana `AuthSession` atau `CloudSync` lain di kode atau tes yang perlu disesuaikan (satu-satunya pelaksana `CloudSync` adalah `SyncManager`, tes memakai pengganti baru).
Belum diperiksa: kompilasi, sintaks `postgrest.rpc` pada supabase-kt 3.6.0 (dari dokumentasi, belum dibangun), penghapusan sungguhan dari HP, perilaku sesi setelah akun terhapus (diperkirakan `signOut` menolak di server tetapi sesi lokal tetap dibersihkan).
Sisa: halaman web penghapusan, kebijakan privasi, verifikasi OAuth Google, R8.

## 13. Tambahan v2.2.117: blokir rilis publik dan dependensi ikon
Dependensi `material-icons-extended` dihapus (disetujui). Diperiksa: tidak ada impor `androidx.compose.material.icons` atau pemakaian `Icons.*` di kode (satu sisa hanya di komentar `HomeDrawer.kt`). Belum diperiksa: build (pustaka lain yang membawa ikon Material secara transitif tidak terpengaruh).
Halaman web, tautan di aplikasi, dan bahan verifikasi OAuth ditulis; lihat K-41. Belum diperiksa: tampilan halaman di peramban sungguhan dan pada GitHub Pages (belum diaktifkan), serta penerimaan Google terhadap domain `github.io` pada layar persetujuan. Sisa: aktifkan Pages, isi Play Console, ajukan verifikasi OAuth, R8 (ditunda).

## 14. Tambahan v2.2.118: login baru
Email + kata sandi, Discord, dan Facebook ditambahkan (K-42). Diperiksa: kurung seimbang di 16 berkas Kotlin yang berubah atau baru; semua pelaksana `AuthSession` (`SupabaseAuthSession` dan pengganti di tes) mengimplementasikan seluruh fungsi; satu-satunya pembuat `AkunUi` sudah diperbarui; pemicu profil di server menangani nama dan foto kosong (diperiksa lewat SQL). Belum diperiksa: kompilasi dan tes (tidak ada compiler di sandbox), nama API supabase-kt 3.6.0 (`install(Auth) { scheme; host }`, `handleDeeplinks`, objek `Discord`/`Facebook`), perilaku deep link di perangkat nyata, serta seluruh pengaturan dashboard (Supabase, Discord, Facebook, SMTP). Risiko tersisa: pendaftaran email murah melemahkan batas AI per akun (lihat `docs/LOGIN_BARU_DASHBOARD.md` butir 5).
