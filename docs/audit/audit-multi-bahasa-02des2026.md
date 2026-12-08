# Audit multi bahasa (2 Desember 2026)

Hanya membaca kode; tidak ada perubahan kode. Angka literal adalah perkiraan berbasis pencarian pola, bukan hitungan pasti.

## Keadaan sekarang
- Mekanisme: `ui/theme/Strings.kt` memuat `AppLanguage { ID, EN, AR, ZH, JA }` dan `L10n` (31 isian) dengan satu paket per bahasa. Bahasa disimpan di SharedPreferences `app_language` oleh `PreferencesController`.
- Pemakai: hanya `SettingsScreen` (±17 pemakaian) dan label navigasi di `MainActivity`. Layar lain tidak memakai `Str`.
- `res/values/strings.xml` hanya berisi `app_name`; tidak ada `values-en` atau folder bahasa lain; `stringResource` tidak dipakai; label manifest tertulis langsung.
- Teks Indonesia tertulis langsung di kode: ±1.250 literal. Terbanyak: `ui/screens` ±575 (TabMindMap 85, WorkspaceDetailScreen 75, SettingsScreen 73, WorkspaceListScreen 58), `network` ±181 (prompt AI, Jina, pesan galat), `util/MindMapCategories` 162 (nama kategori bersifat data), `ui/components` ±114, `viewmodel` ±81, `report/ReportPdfBuilder` 25, `notification` 15, `MainActivity` 23.
- Tanggal terkunci ke bahasa Indonesia: `DateUtils` memakai `Locale("id","ID")`, `JadwalScreen` memakai `ID_LOCALE`.
- Bahasa Arab ditawarkan tetapi tanpa dukungan kanan-ke-kiri (tidak ada `supportsRtl` atau penanganan `LayoutDirection`).
- Tidak ada dukungan bahasa per aplikasi Android 13+ (`locales_config`, `AppCompatDelegate.setApplicationLocales`).
- Prompt AI (`AiPrompts`) berbahasa Indonesia, sehingga keluaran AI mengabaikan pilihan bahasa.
- Notifikasi dari receiver tidak dapat memakai `Str` (Compose).

## Kesimpulan
Pilihan bahasa saat ini hanya menerjemahkan layar Pengaturan dan tiga label navigasi. Sisa aplikasi tetap Indonesia, jadi memilih Inggris, Arab, Mandarin, atau Jepang menghasilkan antarmuka campuran.

## Rekomendasi
1. Pindah ke sumber daya Android (`values`, `values-en`, dan seterusnya, `stringResource`, `plurals`) dan aktifkan lint `MissingTranslation`; `Strings.kt` dihapus bertahap.
2. Bahasa per aplikasi lewat `AppCompatDelegate.setApplicationLocales` dan `locales_config`, sehingga label manifest, notifikasi, dan PDF ikut.
3. Format tanggal berdasarkan locale yang dipilih, bukan `id-ID` tetap.
4. Tambahkan instruksi bahasa pada prompt AI.
5. Selesaikan ID dan EN lebih dulu. AR, ZH, JA memerlukan peninjau penutur asli; AR memerlukan dukungan RTL, atau ditunda dan dikeluarkan dari pilihan sementara.
6. Urutan: sesudah ISP batch 3 dan pemecahan berkas UI besar, agar layar yang sama tidak disentuh dua kali. Infrastruktur (sumber daya, bahasa per aplikasi, locale tanggal) boleh lebih dulu.
