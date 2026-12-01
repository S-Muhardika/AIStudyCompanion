# Audit domain Akun & Sinkronisasi di AppViewModel (29 Nov 2026)

Domain kedelapan yang dipecah dari `AppViewModel`. Dikirim sebagai companion-v2.2.77-20261129. Menggantikan butir "Lanjutkan+Favorit" pada urutan usulan di `audit-ekspor-appviewmodel-29nov2026.md` (alasan di bawah).

## Kenapa Lanjutkan dan Favorit tidak dipecah
- **Favorit:** isinya dua flow global (`allChapters`, `allMaterials`, yang juga dipakai "Materi Terbaru" di Beranda, bukan khusus Favorit) dan lima fungsi `toggleFavorite*` satu-baris. Memindahkannya hanya mengganti satu-baris dengan satu-baris delegasi ke satu-baris; tidak ada logic yang terisolasi.
- **Lanjutkan:** ±25 baris (`_lastChapterCard` + `resolveLastChapterCard`), dipanggil dari `init` dan `selectChapter()`, dan fungsi ini pernah jadi tersangka force-close saat startup (hotfix 17 Nov). Risiko regresi startup lebih besar daripada manfaatnya.
Keduanya dibiarkan di `AppViewModel`; dapat ditinjau lagi bila domain Chapter dipecah.

## Isi domain Akun & Sinkronisasi
Status login (`currentUser`, diturunkan dari `SupabaseAuthManager`), `authLoading`/`authError`, `signInWithGoogle`, `signOut`, status sinkron (`syncLoading`, `syncError`, `lastSyncedAt`), `accountMismatchEmail`, `applySyncResult`, `syncNow`, `switchAccount`.

## Temuan
1. Terisolasi penuh: tidak ada pemakaian `currentUser`, state sinkron, atau `syncManager` di bagian lain `AppViewModel` (dicek). `SyncManager` dideklarasikan di `AppViewModel` tetapi HANYA dipakai blok ini; sekarang dibuat saat membuat controller.
2. Ketergantungan keluar: `SyncManager`, `SupabaseAuthManager` (object), `viewModelScope` (jadi parameter `scope`), dan `Application` (hanya `filesDir`, untuk backup sebelum pindah akun).
3. Komentar panjang tentang race condition login→sync (`currentUser` diturunkan di scope milik `SupabaseAuthManager`, jadi `syncNow()` harus menunggu emisinya dengan `withTimeoutOrNull(3000)`) dipindah utuh dan logic-nya tidak diubah. Ini bagian paling sensitif waktu: urutan `await → syncNow()` dipertahankan persis.
4. Guard dobel: `syncNow` dan `switchAccount` sama-sama menolak jalan kalau belum login atau sedang loading (`_syncLoading`). Perilaku dipertahankan.

## Hasil
- `viewmodel/AccountSyncController.kt` (±123 baris, `internal`, tanpa `init`). `AppViewModel`: 1020 → 948.
- Verifikasi: pemeriksaan frontend compiler Kotlin atas seluruh source (tanpa Android SDK): tidak ada error sintaks, deklarasi ganda, atau simbol proyek yang tidak ditemukan; sisa error hanya noise library. Belum dikompilasi dengan Android SDK dan belum dites di perangkat (perlu akun Google dan internet).

## Sisa AppViewModel (948 baris)
Diskusi (±214, terbesar tapi paling berisiko: streaming dan checkpoint), Chapter detail (±150), Chapters (±85, termasuk duplikasi bab), Ekosistem draft (±75, sebagian sudah di `DraftSuggestionController`), Workspaces (±50), Editor Materi, Lanjutkan, Favorit, pencarian, `init`. Usulan: Chapters + Chapter detail (satu domain "Bab") sebelum Diskusi.
