# Audit dan pemecahan domain Tugas di `AppViewModel` (28 Nov 2026)

Lanjutan audit SOLID 21 Nov, Kelompok C #10 ("pecah `AppViewModel` jadi controller per-domain, pilot satu domain dulu"). Pilot pertama: `DraftSuggestionController` (v2.2.64). Domain ke-2 pilihan William ("pecah domain Tugas dulu"): Tugas. Hasil dikirim sebagai companion-v2.2.70.

## 1. Audit: apa yang termasuk domain Tugas

Di `AppViewModel.kt` (1411 baris sebelum pemecahan):

| Anggota | Jenis | Catatan |
|---|---|---|
| `tasks` | `StateFlow<List<Task>>` | `repo.tasks().stateIn(viewModelScope, WhileSubscribed(5000), emptyList())` |
| `taskError`, `clearTaskError()` | state + aksi | pesan error sinkron kalender / tanpa deadline |
| `addTask(...)` | aksi | buat Task, opsional buat event kalender (Google bila ada token, kalau tidak kalender HP), jadwalkan pengingat |
| `toggleTask(t)` | aksi | siklus status 0→1→2→0; pengingat dibatalkan saat selesai, dijadwalkan ulang saat dibuka kembali |
| `deleteTask(id, token)` | aksi | batalkan pengingat, hapus event kalender (best-effort), hapus dari repo |
| `toggleCalendarSync(t, token)` | aksi | tambah/hapus event kalender untuk tugas yang sudah ada |
| `toggleReminder(t)` | aksi | nyalakan/matikan pengingat notifikasi lokal |
| `toggleFavoriteTask(t)` | aksi | tanda Favorit tugas (berada di blok Favorit lintas jenis) |

Ketergantungan keluar: `AppRepository` (insert/update/delete/tasks), `Application` (konteks untuk `NotificationHelper` dan `DeviceCalendarService`), `GoogleCalendarService` (objek statis), `NotificationHelper` (objek statis), `viewModelScope`.

Pemanggil di UI (semua lewat nama publik `AppViewModel`, jadi tidak ikut berubah): `JadwalScreen` (tambah, hapus, sinkron, pengingat, centang, favorit, `taskError`), `WorkspaceListScreen` + `BerandaDashboard` (centang, daftar), `AktivitasScreen`, `FavoritScreen` (daftar, favorit), `MainActivity` (meneruskan `vm.tasks` ke `ProgressScreen`).

Yang SENGAJA tidak ikut dipindah (domain lain): ekspor/impor Ruang Kerja yang membawa tugas (`allTasksOnce`, `insertTask` di bundle), karena itu bagian ekspor Ruang Kerja; dan `ScheduleEntry` (jadwal harian), domain terpisah walau letaknya bersebelahan.

## 2. Temuan

1. **Terisolasi.** Tidak ada anggota Tugas yang dipakai fungsi non-Tugas di `AppViewModel` kecuali ekspor/impor (lewat repo, bukan lewat `tasks`). Satu-satunya pembaca `tasks.value` dari dalam adalah `deleteTask`.
2. **Urutan inisialisasi.** `tasks` adalah properti yang dihitung saat konstruksi. Controller baru harus dideklarasikan di atas properti yang mengambil flow-nya (pelajaran v2.2.63). `stateIn(WhileSubscribed)` tidak memulai aliran saat konstruksi, dan tidak ada blok `init` di controller, jadi kelas bug init-order tidak bisa terulang.
3. **Kode ganda di dalam domain (tidak diubah, sengaja).** Blok "buat event kalender (Google atau perangkat)" muncul di `addTask` dan `toggleCalendarSync`; blok "hapus event kalender" muncul di `deleteTask` dan `toggleCalendarSync`. Pesan error di tiap tempat berbeda. Pemecahan ini murni pindah (seperti pilot) supaya diff mudah diverifikasi; deduplikasi bisa jadi langkah kecil berikutnya.
4. **`deleteTask` membaca `tasks.value`.** Aman selama ada yang mengumpulkan `tasks` (hanya `JadwalScreen` yang memanggilnya, dan layar itu mengumpulkan `tasks`). Kalau suatu saat dipanggil dari layar yang tidak mengumpulkan, nilainya bisa daftar awal kosong dan event kalender tidak terhapus. Tidak diubah.
5. **Event Google Calendar yatim.** Kalau token tidak didapat saat hapus (offline), event Google dibiarkan; ini terdokumentasi di komentar lama dan dipertahankan.
6. **`toggleFavoriteTask` mencap `updatedAt`** lewat `repo.updateTask` (sama seperti Favorit jenis lain, sudah tercatat 27 Nov).
7. **Ketergantungan statis.** `GoogleCalendarService`, `DeviceCalendarService`, `NotificationHelper` adalah objek statis; controller belum bisa diuji terpisah. Interface tipis (mis. gerbang kalender) bisa jadi langkah DIP nanti, belum dikerjakan.

## 3. Hasil

- `viewmodel/TaskController.kt` (175 baris, `internal class TaskController(repo, scope, app)`): semua anggota di tabel di atas, dipotong-tempel apa adanya termasuk komentar sejarah (catatan "HUBUNGAN DeviceCalendarService / GoogleCalendarService / NotificationHelper"). Perubahan mekanis: `viewModelScope` → `scope`; `getApplication<Application>()` → `app`.
- `AppViewModel.kt`: 1411 → 1293 baris. Controller dideklarasikan di bagian atas kelas, di bawah `draftSuggestions`. Blok Tasks tinggal delegasi satu-baris dengan nama publik sama; `toggleFavoriteTask` tetap di blok Favorit tapi mendelegasikan. Dua import yang tidak terpakai lagi dihapus.
- Tidak ada layar, resource, atau migrasi yang berubah.

## 4. Verifikasi dan risiko

- Frontend kompiler Kotlin dijalankan di seluruh source di sandbox: nol syntax error, nol deklarasi ganda, nol referensi tak terselesaikan ke `TaskController`/`taskController` atau nama delegasi. Error tersisa hanya karena library Android/coroutines tidak ada di sandbox (bukan hasil build sesungguhnya).
- Risiko utama: salah urutan inisialisasi (`taskController` dideklarasikan sebelum `val tasks = taskController.tasks`, sudah diverifikasi secara berurutan di file) dan salah label `return@launch` (label tetap `launch`).
- Tes manual di `docs/PANDUAN_PASANG_DAN_TES.md` bagian v2.2.70: tambah, centang, pengingat, sinkron kalender, tanpa deadline, hapus, favorit.

## 5. Sisa pemecahan `AppViewModel`

Domain berikutnya yang terpisah jelas di file yang sama: Jadwal (`ScheduleEntry`, ±15 baris), Favorit lintas jenis, lalu blok besar (CRUD Ruang Kerja/Bab/Materi, AI, Mind Map). Satu domain per zip.
