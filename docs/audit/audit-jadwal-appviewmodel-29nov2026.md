# Audit domain Jadwal di AppViewModel (29 Nov 2026)

Domain ketiga yang dipecah dari `AppViewModel` (setelah `DraftSuggestionController` v2.2.63 dan `TaskController` v2.2.70). Dikirim sebagai companion-v2.2.72-20261129.

## Isi domain
Blok "ScheduleEntry — Jadwal Hari Ini" di `AppViewModel.kt` (±14 baris): `scheduleEntries` (StateFlow dari `repo.scheduleEntries()`), `addScheduleEntry` (abaikan kalau judul kosong atau hari kosong; trim semua teks), `updateScheduleEntry`, `deleteScheduleEntry`.

## Temuan
1. Domain terisolasi penuh: hanya memakai `repo` dan `viewModelScope`; tidak membaca atau menulis state lain di `AppViewModel`. Tidak ada kalender, notifikasi, atau sinkron (ScheduleEntry lokal-saja, alasan di `Entities.kt` / `AppRepository.kt`).
2. Pemakai di luar: `JadwalScreen.kt` dan `WorkspaceListScreen.kt` (lewat `vm.scheduleEntries` dan tiga fungsi CRUD). Nama publik dipertahankan sebagai delegasi, jadi UI tidak berubah.
3. Domain ini sangat kecil: `AppViewModel` tetap ±1293 baris setelah pemecahan (delegasi menggantikan isi). Manfaatnya batas domain yang eksplisit dan pola yang sama dengan dua controller sebelumnya, bukan penyusutan.

## Hasil
- `viewmodel/ScheduleController.kt` (`internal class ScheduleController(repo, scope)`, tanpa `init`). Perubahan mekanis: `viewModelScope` → `scope`.
- `AppViewModel`: `private val scheduleController` dideklarasikan di atas (urutan inisialisasi), blok lama jadi delegasi satu-baris.
- Verifikasi: pemeriksaan frontend compiler Kotlin atas seluruh source (tanpa Android SDK): tidak ada error sintaks, deklarasi ganda, atau simbol proyek yang tidak ditemukan; error lain hanya noise library yang tidak ada di sandbox. Belum dikompilasi dengan Android SDK dan belum dites di perangkat.

## Sisa domain AppViewModel (kandidat)
Favorit, "Lanjutkan" (kartu Beranda), Ruang Kerja/Bab/Materi, Mind Map, Diskusi (chat), Sinkronisasi/Akun. Pilihan berikut diserahkan ke William.
