# SRP: pemecahan berkas UI besar (4 Des 2026)

Dasar: `audit-solid-ulang-dan-lisensi-29nov2026.md` dan `dip-lapis-data-30nov2026.md`. ISP dan DIP sudah selesai; SRP dikerjakan satu berkas per zip, tanpa mengubah perilaku.

## Kondisi awal (ukuran berkas Kotlin terbesar, 4 Des)
| Berkas | Baris |
|---|---|
| `ui/screens/WorkspaceListScreen.kt` | 784 (bertambah dari 719 karena paket ISP) |
| `MainActivity.kt` | 733 (merakit semua rute) |
| `ui/screens/TabMindMap.kt` | 724 |
| `ui/screens/JadwalScreen.kt` | 724 |
| `ui/components/NotebookEditor.kt` | 721 |
| `ui/screens/SettingsScreen.kt` | 688 |
| `ui/screens/DraftEditor.kt` | 675 |
| `ui/components/CommonComponents.kt` | 600 |

Daftar lama di handoff hanya menyebut enam berkas; `MainActivity` dan `CommonComponents` juga sudah sebesar itu. Ukuran saja bukan ukuran SRP, jadi tiap berkas dibaca dulu dan dipecah hanya di batas tanggung jawab yang jelas.

## Langkah 1 (v2.2.106): `NotebookEditor.kt`
### Peta tanggung jawab
`NotebookEditor.kt` memuat lima hal: (1) 70 baris komentar sejarah, (2) merakit layar (judul, urungkan dan ulangi, simpan otomatis lewat polling 300 ms, aksi AI, pemilih gambar), (3) toolbar format beserta penurunan status format dari blok yang fokus, (4) daftar blok (Teks, Kotak Contoh, Tabel) dengan area ketuk kosong dan pil status, (5) tiga komposabel kecil toolbar.

### Hasil
- `NotebookEditor.kt` (378 baris): hanya poin 2 dan komentar sejarahnya.
- `EditorBlockList.kt` (262 baris): poin 4, dipindah apa adanya; satu-satunya perubahan `private` menjadi `internal` pada `EditorBlockList`.
- `EditorToolbar.kt` (172 baris): poin 3 dan 5. `ToolbarFormatState` (10 boolean), `toolbarFormatStateOf(blok)` (isi disalin dari rangkaian `isBoldNow` dan kawan-kawannya), dan `EditorToolbar(format, onCommand, onPickImage, onAiAction)`.

### Keputusan desain
- Status format tetap dihitung di lingkup `NotebookEditor` dan dibaca langsung tiap recomposition (`toolbarFormatStateOf(blockManager.focusedBlock())`). Alasannya: komentar v92 menyebut pembacaan itu sengaja tidak di-`remember`. Memindahkan pembacaan ke dalam komposabel anak membuat pembaruan bergantung pada skip Compose; sebagai fungsi biasa yang hasilnya dikirim sebagai parameter, toolbar murni fungsi dari parameternya.
- `aiMenuOpen` pindah ke `EditorToolbar` (hanya dipakai di sana). Tombol AI tampil bila `onAiAction != null`, sama seperti dulu `onAIAction != null`.
- Aksi toolbar lewat lambda (`onCommand`, `onPickImage`, `onAiAction`), jadi toolbar tidak mengenal `CommandDispatcher`, `rememberLauncherForActivityResult`, maupun AI.
- Sengaja belum: polling, urungkan/ulangi, dan simpan otomatis tetap di `NotebookEditor`. Ketiganya berbagi satu loop (`liveText`, `suppressHistoryPush`) yang dijelaskan komentar sejarah sebagai koordinasi; memisahkannya ke pemegang state butuh uji di perangkat dan tidak sebanding dengan risikonya sekarang.

### Verifikasi
- Kurung biasa dan kurawal seimbang pada ketiga berkas.
- Tiga berkas dihasilkan dari potongan baris berkas asli (bukan ditulis ulang), dengan asersi pada nomor baris dan jumlah penggantian (12 pemanggilan `dispatcher.dispatch`, 6 `applyAIAction`, 10 penanda status).
- Semua simbol yang dipakai tiap berkas punya impor; tidak ada nama ganda di paket `ui.components`; satu-satunya pemanggil `NotebookEditor` (`TabMateri.kt`) tidak berubah karena tanda tangannya sama.
- Belum dikompilasi.

## Langkah 2 (v2.2.108): tujuh berkas sisa
### Peta tanggung jawab dan hasil
| Berkas | Sebelum | Sesudah | Dipindah ke |
|---|---|---|---|
| `MainActivity.kt` | 750 | 255 | `AppRootDialogs.kt` (162, dialog tingkat akar), `AppNavigation.kt` (102, `NavTab`, `TABS`, `TAB_ROUTES`, `navLabel`, `AppBottomBar`), `AppNavRoutes.kt` (323, delapan fungsi rute) |
| `WorkspaceListScreen.kt` | 785 | 567 | `WorkspaceListParts.kt` (240: menu buat, kartu, kepala grid) |
| `TabMindMap.kt` | 725 | 343 | `MindMapDialogs.kt` (404: lembar detail dan ubah node, kategori, tautan, garis besar) |
| `JadwalScreen.kt` | 725 | 500 | `JadwalParts.kt` (251: menu buat, kartu bulan, sel hari, baris mendatang) |
| `SettingsScreen.kt` | 689 | 294 | `SettingsAiGroups.kt` (224), `SettingsAccountGroups.kt` (215) |
| `DraftEditor.kt` | 676 | 424 | `DraftText.kt` (276: model blok Draf, penguraian, serialisasi, transformasi teks kaya) |
| `CommonComponents.kt` | 601 | 476 | `ScheduleEntryParts.kt` (149: baris dan dialog entri jadwal) |

### Cara kerja
- Pemecahan dilakukan dengan skrip yang memotong baris berkas asli (bukan menulis ulang) pada batas deklarasi tingkat atas. Komentar yang menempel di atas deklarasi ikut pindah.
- `private` pada deklarasi yang dipindah menjadi `internal`. Deklarasi `private` yang tetap di berkas sumber tetapi dipakai berkas baru juga menjadi `internal` (mis. `UpcomingItem`, `ID_LOCALE`, `SettingsGroup`, `SettingsRow`, `SettingsDivider`).
- Rute `NavHost` menjadi fungsi ekstensi `NavGraphBuilder`; isi tiap rute disalin apa adanya. Yang dibutuhkan dari `RuangKerjaApp` dikirim sebagai parameter: `vm`, `nav`, aksi buka tab Tugas di Jadwal, dan aksi buka drawer. Rute `progress` dan `notifications` (satu baris) tetap di `MainActivity.kt`.
- Impor tiap berkas dipangkas ke yang dipakai; skrip berhenti bila ada nama yang bertabrakan dengan berkas lain di paket yang sama. `TABS` privat di `ChapterDetailScreen.kt` ada di paket lain dan tidak bertabrakan dengan `TABS` internal di paket akar.
- Kurung biasa dan kurawal seimbang di semua 17 berkas yang disentuh. Belum dikompilasi.

### Sengaja belum
Fungsi komposabel utama yang masih panjang: `WorkspaceListScreen` (±470 baris), `JadwalScreen` (±365), `TabMindMap` (±290), dan `RuangKerjaApp`. Memecahnya berarti membelah state lokal yang saling terkait dan perlu dibaca serta diuji di perangkat, sehingga risikonya tidak sebanding dengan manfaatnya sekarang. Dicatat sebagai butir lanjutan UI/UX, bukan fondasi.

## Berikutnya
OCP (`CrudStore` generik di `LocalStorage` dan `SyncManager`, v2.2.109), lalu kesiapan rilis (v2.2.110). Menyatukan `Block` dan `DraftBlock` dibatalkan (K-31); merapikan paket `mindmap/` tetap ditunda.
