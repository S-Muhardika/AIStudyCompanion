# DIP lapis data (30 Nov 2026)

Dasar: `perbaikan-solid-isp-30nov2026.md` dan `audit-solid-ulang-dan-lisensi-29nov2026.md`. William: "Fix dip lapis data" (setelah build v2.2.84–.88 sukses dan keputusan "arsitektur dulu").

## Kondisi awal (hasil baca kode)
- 4 `OkHttpClient` terpisah (AiHttpClient.shared untuk ai-proxy dan Gemini; OpenAiCompatibleService, GoogleCalendarService, JinaExtractor membuat sendiri), tiap klien punya connection pool dan dispatcher sendiri.
- 11 instance `Json { ignoreUnknownKeys = true }` (LocalStorage, SyncMetaStore, 3 klien jaringan, MindMapCodec, 2 receiver, AppViewModel.AppJson) plus satu `Json { prettyPrint = true }` di AppRepository.
- `AppRepository` (348 baris, kelas konkret) dipakai 13 controller; `LocalStorage` (451 baris) hanya dipakai AppRepository. `AppViewModel` membuat semuanya sendiri (tidak ada Application class / composition root).
- Interface baru hanya `AiBackend` dan `WebContentExtractor`.

## Langkah 1 — v2.2.89 (versionCode 76): satu klien HTTP dan satu Json
- `network/HttpClients.kt`: satu klien dasar, tiga turunan lewat `newBuilder()` (pool dan dispatcher dibagi). `ai` 30/75/90 s, `calendar` 30/30 s, `webReader` 20/40 s; callTimeout 0 di dua yang terakhir = sama dengan perilaku lama.
- `AiProxyClient`, `GeminiDirectBackend`, `OpenAiCompatibleService`, `JinaExtractor` menerima `OkHttpClient` di konstruktor (default klien bersama). `GoogleCalendarService` adalah `object`, memakai `HttpClients.calendar` langsung.
- `util/AppJson.kt`: `AppJson` dan `AppJsonPretty` menggantikan semua instance Json; `AppJson` lama di `AppViewModel.kt` dihapus (3 controller mengimpor dari util).
- `AiHttpClient.kt` dikosongkan (William hapus manual). Tes baru `HttpClientsTest` (4 tes).

## Rencana langkah berikutnya
2. Antarmuka peran untuk repository (mis. WorkspaceStore/ChapterStore/MaterialStore/ChatStore/TaskStore/ScheduleStore/DraftStore/FlashcardStore/SyncStore); `AppRepository` mengimplementasikan semuanya; tiap controller bergantung ke antarmuka perannya saja (DIP + ISP). Tipe kembalian eksplisit di antarmuka.
3. Composition root (`AppContainer`) yang membuat LocalStorage, repository, AiEngine, klien HTTP; `AppViewModel` menerimanya. Opsional: antarmuka sumber data di bawah AppRepository supaya logika hapus bertingkat bisa dites dengan data palsu.

## Langkah 2 (1 Des 2026, v2.2.90): antarmuka peran untuk `AppRepository`
- `data/RepositoryRoles.kt`: sepuluh antarmuka (`DataReadiness`, `WorkspaceStore`, `ChapterStore`, `MaterialStore`, `ChunkStore`, `ChatStore`, `ScheduleStore`, `TaskStore`, `DraftStore`, `FlashcardStore`), 51 anggota; `AppRepository` mengimplementasikan semuanya (`override`), perilaku tidak berubah. Default parameter `persist = true` pada `updateChatMessage` pindah ke antarmuka.
- 12 controller menerima hanya antarmuka yang dipakainya sebagai parameter konstruktor terpisah (mis. `ChapterController(chapterStore, materialStore, flashcardStore, scope)`); `repo.x` di badan diganti `<peran>.x` lewat skrip dengan pemetaan anggota→antarmuka, tanpa anggota yang tidak terpetakan. `AppViewModel` meneruskan `repo` yang sama ke tiap parameter.
- Alasan parameter terpisah, bukan antarmuka gabungan per controller: Kotlin bersifat nominal, jadi antarmuka gabungan baru harus diimplementasikan juga oleh `AppRepository` (kebalikan arah ketergantungan).
- Sengaja belum: `SyncManager` (22 anggota khusus sinkron) dan `AppViewModel` tetap memakai `AppRepository` langsung; `LocalStorage` belum di balik antarmuka.
- Bukti nilai: `ScheduleControllerTest` memakai `ScheduleStore` palsu (3 tes), tanpa berkas JSON.
- Verifikasi: kurung seimbang pada semua berkas yang diubah, tidak ada sisa `repo` bukan-titik di controller, semua pemanggil konstruktor diperbarui. Belum dikompilasi.
- Berikutnya: antarmuka untuk `SyncManager`, lalu composition root `AppContainer`.

## Langkah 3 (2 Des 2026, v2.2.91): antarmuka `AiEngine` dan sinkronisasi
- **AI:** `network/AiRoles.kt` memuat delapan antarmuka (`AiSummarizer`, `AiChapterGenerator`, `AiChatService`, `AiEmbedder`, `AiFlashcardGenerator`, `AiMindMapService`, `AiTextActions`, `AiSettings`); `AiEngine` mengimplementasikan semuanya. Enam controller AI menerima hanya peran yang dipakainya (mis. `DiskusiController(chunkStore, chatStore, scope, chatService, embedder, ...)`). `AppViewModel` tetap membuat satu `AiEngine` publik (`vm.ai`) karena `SettingsScreen` masih memakainya; `AiSettings` disiapkan untuk ISP batch 3.
- **Sinkron:** `data/sync/CloudSync.kt` memuat `CloudSync` (`syncNow`, `switchAccountAndPullFresh`), `SyncLocalStore` (23 anggota yang dibutuhkan `SyncManager` dari data lokal), dan `SyncResult` yang dipindah dari anggota bersarang `SyncManager` menjadi tingkat atas (Kotlin tidak menurunkan kelas bersarang antarmuka lewat nama implementasi). `SyncManager : CloudSync` bergantung pada `SyncLocalStore` dan `SyncMetaStore`; `AppRepository : SyncLocalStore`; `AccountSyncController` bergantung pada `CloudSync`.
- `SyncMetaStore` menjadi antarmuka (4 anggota); kelas berbasis berkas bernama `FileSyncMetaStore`. Nilai bawaan parameter dipindah ke antarmuka.
- `wipeAllLocalDataForAccountSwitch` ditulis dengan badan blok agar tipe kembalian pasti `Unit`.
- Bukti nilai: `FlashcardControllerTest` (6 tes) memakai `FlashcardStore` dan `AiFlashcardGenerator` palsu.
- Sengaja belum: sisi jarak jauh `SyncManager` (`SupabaseAuthManager` dan klien Postgrest dipakai langsung, sehingga `SyncManager` sendiri belum dapat dites); `AccountSyncController` masih memakai `SupabaseAuthManager` statis; `LocalStorage` belum di balik antarmuka.
- Verifikasi: kurung seimbang pada semua berkas yang diubah; tidak ada sisa `ai`/`repo` bukan-titik di controller; semua pemanggil konstruktor diperbarui. Belum dikompilasi.
- Berikutnya: composition root `AppContainer`, lalu ISP batch 3.

## Langkah 4 (2 Des 2026, v2.2.92): composition root
- `AppContainer(app)` (di paket akar) adalah satu-satunya tempat yang tahu kelas konkret dan cara merakitnya: `prefs`, `syncMeta` (`FileSyncMetaStore`), `repository` (`AppRepository(LocalStorage(app), syncMeta)`), `ai` (`AiEngine`), `webExtractor` (`JinaExtractor` dengan kunci dibaca tiap permintaan), dan `cloudSync` (`SyncManager`). Semua `lazy`, sehingga receiver (alarm, boot) yang menghidupkan proses tidak membuat penyimpanan data; pembuatan terjadi saat `AppViewModel` pertama dibuat, sama seperti sebelumnya.
- `RkrApplication` memiliki satu `AppContainer` per proses dan didaftarkan lewat `android:name` di manifest. Sebelumnya setiap instans `AppViewModel` membuat `LocalStorage` sendiri.
- `AppViewModel` tetap berkonstruktor `(app: Application)` agar pabrik bawaan tetap berlaku; ia memakai `(app as? RkrApplication)?.container ?: AppContainer(app)`. Impor kelas konkret yang tak terpakai dihapus.
- Sengaja belum: `LocalStorage` di balik antarmuka; sisi jarak jauh `SyncManager`; `SettingsScreen` masih memakai `AiEngine` konkret.
- Verifikasi: kurung seimbang pada berkas yang diubah; tidak ada pemanggil lain yang membuat `LocalStorage`, `AppRepository`, `AiEngine`, `SyncManager` (diperiksa dengan pencarian). Belum dikompilasi.
- Catatan 4 Des: berkas `AppContainer.kt` dan `RkrApplication.kt` ternyata tidak terpasang di proyek (zip v2.2.92 memuatnya); dipasang ulang di Langkah 8.
- Berikutnya: ISP batch 3 (layar yang masih menerima `vm`).

## Langkah 5 (4 Des 2026, v2.2.102): antarmuka `AuthSession`
- `auth/AuthSession.kt` memuat antarmuka `AuthSession` (`currentUser: StateFlow<AuthUser?>`, `signInWithGoogle(context)`, `signOut()`) dan `AuthUser`, yang dipindah dari anggota bersarang `SupabaseAuthManager` menjadi tipe tingkat atas supaya antarmuka tidak bergantung pada kelas konkret. `auth/SupabaseAuthSession.kt` mengimplementasikannya dengan meneruskan panggilan ke `SupabaseAuthManager`.
- Alasan `SupabaseAuthSession` berupa kelas penerus, bukan `SupabaseAuthManager` yang langsung mengimplementasikan antarmuka: acuan ke object itu memicu inisialisasinya (pembuatan klien Supabase dan pemuatan kotlin-reflect), yang pada v2.2.94 sengaja dipindah ke thread latar. Kelas penerus tidak menyentuh object saat dibuat, jadi `AppViewModel` boleh membuatnya di main thread.
- Pemakai: `AccountSyncController(syncManager, auth, scope, app)`, `SyncManager(repo, syncMeta, auth, remote)`, `AiEngine(context, auth)` yang meneruskan ke `AiProxyClient(context, auth, client)`. `SyncManager` menerima klien Supabase sebagai `remote: () -> SupabaseClient` (dipanggil tiap pemakaian, bukan saat dibuat) dan `AppViewModel` mengirim `{ SupabaseAuthManager.client }`. `JadwalScreen`, `SettingsScreen`, dan `AppViewModel` memakai `AuthUser` tingkat atas.
- Manfaat: `SyncManager`, `AccountSyncController`, dan `AiProxyClient` kini bisa dites dengan sesi palsu; `SyncManager` masih memakai klien Postgrest sungguhan, jadi tes sinkron penuh butuh langkah lanjutan.
- Ketidakcocokan yang ditemukan: CHANGELOG v2.2.92 dan dokumen ini mencatat `AppContainer` dan `RkrApplication`, tetapi keduanya tidak ada di zip proyek v2.2.94 yang dilampirkan (tidak ada di `src`, tidak ada kelas hasil kompilasinya, manifest tanpa `android:name=".RkrApplication"`, dan `AppViewModel` masih membuat `LocalStorage`, `AiEngine`, dan `SyncManager` sendiri). Langkah 5 mengikuti kode yang ada. Dipastikan 4 Des: zip v2.2.92 memuat `AppContainer.kt`, `RkrApplication.kt`, `AppViewModel.kt`, dan manifest, tetapi tidak satu pun terpasang di proyek; lihat Langkah 8.
- Verifikasi: kurung biasa dan kurawal seimbang pada semua berkas yang diubah; tidak ada sisa acuan `SupabaseAuthManager` di luar `SupabaseAuthSession`, `AppViewModel` (perakit), dan komentar; semua pemanggil konstruktor (`AiEngine`, `AiProxyClient`, `SyncManager`, `AccountSyncController`) diperbarui. Belum dikompilasi.
- Berikutnya: lihat Langkah 6 di bawah.

## Langkah 6 (4 Des 2026, v2.2.103): antarmuka `LocalDataSource`
- `data/db/LocalDataSource.kt` memuat 53 anggota (`isReady`, `awaitFullyLoaded`, lima snapshot `all*Once`, dan operasi baca, tulis, hapus per entity: Workspace, Chapter, Material, Chunk, Diskusi, Task, ScheduleEntry, Draft, DraftSuggestion, Flashcard, serta `wipeAllLocalData`). `LocalStorage : LocalDataSource` dengan `override` pada tiap anggota publiknya (53 `override`, tidak ada anggota publik yang tertinggal); isi fungsi tidak diubah.
- `AppRepository(db: LocalDataSource, syncMeta)`. Satu-satunya pembuat `LocalStorage` di kode produksi adalah `AppViewModel`, dan itu tetap valid karena `LocalStorage` adalah `LocalDataSource`.
- Satu antarmuka, bukan pecahan per entity: `AppRepository` satu-satunya pemakai dan memakai semua anggotanya; peran per pemakai (ISP) sudah ada di `RepositoryRoles.kt`.
- Nilai bawaan `persist = true` pada `updateChatMessage` pindah ke antarmuka karena Kotlin melarang nilai bawaan pada `override`. `LocalStorageTest` memanggil `updateChatMessage(..., persist = false)` pada tipe `LocalStorage`; nama parameter tetap `persist`, jadi tes tetap valid.
- Manfaat: logika `AppRepository` (cap `updatedAt`, tombstone sinkron, `applyRemote*`) kini dapat diuji dengan penyimpanan palsu di memori. Tes semacam itu belum ditulis di langkah ini.
- Verifikasi: kurung biasa dan kurawal seimbang pada tiga berkas; 53 anggota antarmuka cocok dengan 53 `override`; satu-satunya acuan `LocalStorage(` di kode produksi adalah `AppViewModel`. Belum dikompilasi.
- Berikutnya: lihat Langkah 7 di bawah.

## Langkah 7 (4 Des 2026, v2.2.104): pembaca data latar belakang untuk receiver
- Dari empat receiver di `notification/`, hanya dua yang membaca JSON dari disk: `BootReceiver` (`tasks.json`) dan `DraftSuggestionCheckReceiver` (`suggestions.json` dan `drafts.json`). `DailyReminderReceiver` hanya membaca SharedPreferences dan `ReminderReceiver` hanya membaca extra Intent, jadi tidak diubah (daftar awal di handoff menyebut keempatnya).
- Masalahnya: nama berkas dan cara membaca (cek `exists()`, `readText()`, dekode) tertulis ulang di tiap receiver dan harus sama dengan yang ditulis `LocalStorage`; tidak ada yang menjaga kesamaan itu.
- `data/db/BackgroundDataReader.kt`: antarmuka `BackgroundDataReader` (`tasks()`, `draftSuggestions()`, `drafts()`) dan `FileBackgroundDataReader(dir)`. Berkas belum ada menghasilkan daftar kosong; berkas rusak melempar pengecualian, dan tiap receiver menanganinya seperti sebelumnya (Boot: pengecualian ditangkap di `catch` luar sehingga pemasangan ulang pengingat harian dan saran ikut terlewat; Saran Draf: `suggestions.json` rusak berhenti, `drafts.json` rusak dianggap tanpa draf). Perilaku Boot itu sengaja tidak diubah dalam langkah DIP; catatan untuk dipertimbangkan terpisah: kegagalan membaca `tasks.json` seharusnya tidak menghalangi pemasangan ulang alarm harian dan saran.
- `notification/ReceiverRules.kt`: tiga fungsi murni (`tasksToRearm`, `unresolvedSuggestions`, `countEligibleSuggestions`) yang disalin apa adanya dari kedua receiver, sehingga aturannya dapat diuji tanpa Android. Urutan pengecekan di `DraftSuggestionCheckReceiver` tidak berubah (`drafts.json` baru dibaca setelah ada saran yang belum ditindaklanjuti).
- Receiver dibuat oleh sistem Android, jadi tidak bisa disuntik lewat konstruktor; masing-masing membuat `FileBackgroundDataReader(context.filesDir)` sendiri. Nilai DIP di sini ada pada pemisahan pengetahuan berkas dan aturan, bukan pada penyuntikan.
- Tes baru: `BackgroundDataReaderTest` (3 tes: berkas belum ada, roundtrip dari `LocalStorage` yang menjaga kesamaan nama berkas, berkas rusak) dan `ReceiverRulesTest` (7 tes: pemasangan ulang pengingat, status saran, draf lama, batas tepat, draf baru, ditunda dan tunda habis, draf hilang). Belum dijalankan.
- Verifikasi: kurung biasa dan kurawal seimbang pada enam berkas; tidak ada sisa acuan `File`, `AppJson`, `Task`, `Draft`, atau `DraftSuggestion` di kedua receiver. Belum dikompilasi.
- Berikutnya: DIP kini selesai kecuali keputusan soal `AppContainer`. Kandidat berikutnya: SRP (pecah berkas UI besar).

## Langkah 8 (4 Des 2026, v2.2.105): composition root yang sebenarnya
- Latar: Langkah 4 dikirim di zip v2.2.92 (`AppContainer.kt`, `RkrApplication.kt`, `AppViewModel.kt`, manifest) dan dicatat selesai di CHANGELOG, tetapi zip proyek penuh versi 2.2.94 yang dilampirkan di awal sesi tidak memuat satu pun dari berkas itu (tidak ada di sumber, tidak ada kelas hasil kompilasi, manifest tanpa `android:name`, `AppViewModel` membuat semuanya sendiri); dokumen yang ikut dalam zip v2.2.92 pun sebagian belum terpasang (`audit-multi-bahasa`, teks K-22). Zip v2.2.92 yang kemudian dilampirkan memastikan berkas itu memang pernah dikirim. Aplikasi tetap dapat dibangun tanpa mereka, karena perubahan sesudahnya tidak bergantung padanya. Sebab tidak terpasangnya tidak dapat dipastikan dari sini.
- `AppContainer(app)` (paket akar) merakit, semuanya `lazy`: `prefs`, `syncMeta` (`FileSyncMetaStore`), `repository` (`AppRepository(LocalStorage(app), syncMeta)`), `authSession` (`SupabaseAuthSession`), `ai` (`AiEngine(app, authSession)`), `webExtractor` (`JinaExtractor`, kunci dibaca tiap permintaan), dan `cloudSync` (`SyncManager(repository, syncMeta, authSession) { SupabaseAuthManager.client }`). `RkrApplication` memiliki satu container per proses (`by lazy`, tanpa kerja di `onCreate`) dan didaftarkan di manifest.
- `AppViewModel` mengambil objeknya dari container: `(app as? RkrApplication)?.container ?: AppContainer(app)`. Konstruktor tetap `(app: Application)` sehingga pabrik bawaan tetap berlaku. Impor kelas konkret yang tidak terpakai dihapus.
- Perubahan perilaku yang disengaja: `LocalStorage` (dan repository, `AiEngine`) kini satu per proses, bukan satu per `AppViewModel`. Semua `lazy` sehingga receiver alarm yang menghidupkan proses tidak memuat data; pembuatan tetap terjadi saat `AppViewModel` pertama dibuat, di main thread seperti sebelumnya.
- Verifikasi: kurung biasa dan kurawal seimbang pada tiga berkas Kotlin; tidak ada sisa acuan kelas konkret yang dipindah di `AppViewModel` selain komentar; satu-satunya pemanggil `AppViewModel(` adalah pabrik bawaan. Belum dikompilasi.
- Dengan ini DIP selesai. Berikutnya: SRP (pecah berkas UI besar).

