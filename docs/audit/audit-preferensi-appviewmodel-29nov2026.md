# Audit domain Preferensi di AppViewModel (29 Nov 2026)

Domain keenam yang dipecah dari `AppViewModel` (urutan nomor 1 dari usulan di `audit-mindmap-flashcard-appviewmodel-29nov2026.md`). Dikirim sebagai companion-v2.2.75-20261129.

## Isi domain
Dua blok di `AppViewModel.kt` yang hanya membaca dan menulis SharedPreferences "app_prefs":
- Tampilan: `themeMode`, `accent`, `language`, `layoutGrid` beserta `setLanguage`, `toggleDarkMode`, `setThemeMode`, `setAccent`, `toggleLayoutGrid`.
- Notifikasi: `quietHoursEnabled`, `dailyReminderEnabled`, `draftSuggestionNotifEnabled` dan setter masing-masing. Dua setter terakhir juga menjadwalkan atau membatalkan alarm lewat `NotificationHelper`.

## Temuan
1. Terisolasi penuh: tidak ada state preferensi yang dibaca di bagian lain `AppViewModel` (dicek dengan pencarian `_themeMode`, `_accent`, `_language`, `_layoutGrid`, `_quietHours…`, `_dailyReminder…`, `_draftSuggestionNotif…` di luar kedua blok: nol). Pemakai di luar hanya layar (lewat `vm.xxx`, 21 titik) dan tidak berubah.
2. Satu-satunya ketergantungan keluar: `prefs` (SharedPreferences) dan `Application` (untuk `NotificationHelper`). Dua kali `getApplication<Application>()` diganti parameter `app`.
3. Nilai awal dibaca dari prefs saat konstruksi. Controller dibuat setelah `prefs` di bagian atas kelas sehingga waktu baca tetap sama; nama key dan nilai default tidak berubah, jadi pengaturan yang sudah tersimpan di perangkat tetap terbaca.
4. Tiga hal di sekitar blok ini SENGAJA tidak dipindah: `markStudiedToday()` (pencatatan aktivitas belajar, dipanggil `selectChapter()`), `search()` dan `SearchResult` (pencarian, bukan preferensi; kebetulan berada di antara dua blok).

## Hasil
- `viewmodel/PreferencesController.kt` (±104 baris, `internal`, tanpa `init`). `AppViewModel`: 1180 → 1134.
- Verifikasi: pemeriksaan frontend compiler Kotlin atas seluruh source (tanpa Android SDK): tidak ada error sintaks, deklarasi ganda, atau simbol proyek yang tidak ditemukan; sisa error hanya noise library. Belum dikompilasi dengan Android SDK dan belum dites di perangkat.

## Sisa urutan
Ekspor (±84) → Lanjutkan+Favorit (±50) → Diskusi (±214, terakhir). Kandidat lain: Chapter detail dan Chapters (±230), Akun dan Sinkronisasi (±90).
