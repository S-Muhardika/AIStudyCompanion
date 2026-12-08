# Perbaikan startup: klien Supabase di main thread (2 Desember 2026, v2.2.94)

Sumber: dua berkas `rkr-diagnostik-*.txt` dari OPPO CPH2631, 1 Desember 2026. Pencatat `StartupDiagnostics` menulis jejak main thread bila komposisi pertama belum selesai dalam 6 detik.

## Temuan
- **20261201-235659 (penyebab jelas).** Main thread berada di `AppViewModel` → `AccountSyncController.<init>` (`val currentUser = SupabaseAuthManager.currentUser`) → inisialisasi object `SupabaseAuthManager` → pembuatan klien Supabase (Ktor `HttpClient`, plugin Auth dan Postgrest) → Ktor memuat `kotlin-reflect` (jejak `ProtoBuf`, `readBuiltinsPackageFragment`). Semua itu berjalan sinkron sebelum layar pertama muncul.
- **20261201-132807 (tidak cukup bukti).** Main thread sedang menggambar satu frame (`View.draw`), tidak berada di kode aplikasi. Hanya menunjukkan penggambaran pertama yang lambat; penyebabnya tidak dapat disimpulkan dari satu jejak.

## Perbaikan
`AccountSyncController` tidak lagi menyentuh `SupabaseAuthManager` di main thread. `currentUser` menjadi `StateFlow` lokal (awal `null`) yang diisi coroutine di `Dispatchers.Default`; di thread itulah object diinisialisasi. Pemakai flow (login, sinkron, tunggu status setelah login, UI) tidak berubah. Nilai awal `null` sama dengan keadaan "belum login" yang memang ada selama auth-kt berstatus Initializing.

Sengaja tidak dilakukan: pemanasan di `Application.onCreate`, karena proses yang dihidupkan receiver (alarm, boot) ikut membangun klien tanpa perlu.

## Sisa risiko
- Bila pengguna menekan Sinkron atau Login sebelum inisialisasi latar selesai, `signInWithGoogle` dapat menunggu di main thread sebentar (jarang; `syncNow` sudah tertahan oleh pemeriksaan `currentUser`).
- Berkas 13:28 belum dijelaskan. Bila gejala berulang di peluncuran biasa, kirim berkas diagnostik baru.
