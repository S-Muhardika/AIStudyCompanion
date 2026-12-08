# Perbaikan SOLID — v2.2.86, v2.2.87, v2.2.88 (30 Nov 2026)

Dasar: `audit-solid-ulang-dan-lisensi-29nov2026.md`. William: "Cek Limit AI itu cuma debug... hapus aja", "Perbaiki masalah SOLID dulu". Status: build v2.2.86, .87, .88 SUKSES (dikonfirmasi 30 Nov 15:32); tes perilaku di perangkat belum dilaporkan. Verifikasi sandbox (tanpa compiler): kurung seimbang, grep tanpa referensi tersisa, nama anggota AppViewModel dicocokkan satu per satu.

## v2.2.86 (versionCode 73) — hapus layar debug
- Dihapus: `AiUsageDebugActivity` (file dikosongkan di zip, William hapus manual berkas + folder `debug/`), entri manifest (ikon launcher kedua "Cek Limit AI"), `AiProxyClient.fetchUsageStats()` dan DTO `AiUsageReq/ProviderUsage/DeviceUsage/AccountUsage/AiUsageStatsResp`.
- Aksi `stats` di server ai-proxy tidak diubah (tak berbahaya; bisa dibuang di patch server berikutnya).

## v2.2.87 (versionCode 74) — ISP layar kecil (batch 1)
| Layar | Sekarang menerima |
|---|---|
| SearchOverlay | `search: (String) -> List<SearchResult>` |
| TabCatatan | `onSaveNotes: (String) -> Unit` |
| TabRingkasan | `sumState: StateFlow<AiState>`, `onSummarize`, `onClearError` |
| NotificationCenterScreen | `suggestionHistory: StateFlow<List<DraftSuggestion>>`, `onReopenSuggestion`, `onBack` |
| DraftEditorOverlay | `onDeleteDraft`, `onUpsertDraft`, `onSaveDraftAndCheckMatch` (+ `initial`, `onDismiss`) |

## v2.2.88 (versionCode 75) — ISP batch 2
| Layar | Sekarang menerima |
|---|---|
| AktivitasScreen | lima `StateFlow` (workspaces, chapters, materials, drafts, tasks) + `onOpenDraft`, `onOpenChapter`, `onOpenTasks` |
| FavoritScreen | lima `StateFlow` + `actions: FavoriteActions` + navigasi |
| TabFlashcard | tiga `StateFlow` + `onGenerate`, `onAdd`, `onClearError`, `onDelete` |
| TabDiskusi | `diskusi: DiskusiUi` (lima `StateFlow` + enam aksi), dirakit di ChapterDetailScreen |

## v2.2.93 (versionCode 80, 2 Des 2026) — ISP batch 3, langkah 1: SettingsScreen
`SettingsScreen` (26 anggota `vm` dipakai) tidak lagi menerima `AppViewModel`. Parameter: `tampilan: SettingsTampilan` (tiga `StateFlow` dan tiga aksi), `ai: AiSettings`, `notifikasi: SettingsNotifikasi` (tiga `StateFlow` dan tiga setter), `akun: SettingsAkun` (tujuh `StateFlow` dan empat aksi), `dataOps: SettingsData` (`buildExportFile`, `restoreFromFile`), `onBack`. Paket-paket itu didefinisikan di `SettingsScreen.kt` dan dirakit di `MainActivity` (pola sama dengan `FavoriteActions`). Grup Lanjutan memakai `AiSettings` (antarmuka dari DIP langkah 3), sehingga `SettingsScreen` tidak lagi bergantung pada `AiEngine` konkret. Verifikasi: kurung seimbang; tidak ada sisa `vm` di berkas; satu-satunya pemanggil (`MainActivity`) diperbarui. Belum dikompilasi.

## v2.2.95 (versionCode 82, 2 Des 2026) — ISP batch 3, langkah 2: TabMateri dan NotebookEditorScreen
Sepuluh anggota `vm` di `TabMateri.kt` ternyata tersebar di dua fungsi: enam di `TabMateri` (`importFromUrl`, `addMaterial`, `openEditor`, `togglePinMaterial`, `toggleFavoriteMaterial`, `deleteMaterial`) dan empat di `NotebookEditorScreen` (`editorTarget`, `updateMaterial`, `closeEditor`, `runTextAction`). Keduanya tidak lagi menerima `AppViewModel`. `TabMateri` menerima `actions: MateriActions` (enam aksi, `internal`), dirakit di `ChapterDetailScreen` dengan `remember(vm)` seperti `DiskusiUi`. `NotebookEditorScreen` menerima `editor: EditorUi` (satu `StateFlow` dan tiga aksi), dirakit di `MainActivity` karena layar ini adalah rute tersendiri. Pemanggil `TabMateri` dan `NotebookEditorScreen` hanya `ChapterDetailScreen` dan `MainActivity`; keduanya diperbarui. Verifikasi: kurung seimbang di tiga berkas; tidak ada sisa `vm` di `TabMateri.kt` selain komentar. Belum dikompilasi.

## v2.2.96 (versionCode 83, 2 Des 2026) — ISP batch 3, langkah 3: JadwalScreen
`JadwalScreen` (15 anggota `vm` dipakai) tidak lagi menerima `AppViewModel`. Layar ini mengelola dua hal sekaligus, jadi paketnya dipisah menurut peran: `agenda: JadwalAgenda` (`scheduleEntries` dan `add`, `update`, `delete`) dan `tugas: JadwalTugas` (`tasks`, `workspaces`, `currentUser`, `taskError` dan `clearError`, `add`, `delete`, `toggleCalendarSync`, `toggleReminder`, `toggleDone`, `toggleFavorite`). Parameter token Google dibuat eksplisit (`String?`) pada `delete` dan `toggleCalendarSync` karena lambda tidak punya nilai bawaan; pemanggil tanpa token mengirim `null`, sama dengan nilai bawaan `AppViewModel`. Kedua paket didefinisikan di `JadwalScreen.kt` dan dirakit di `MainActivity` (rute `schedule`); satu-satunya pemanggil `JadwalScreen`. Verifikasi: kurung biasa dan kurawal seimbang di dua berkas; tidak ada sisa `vm` di `JadwalScreen.kt` selain komentar. Belum dikompilasi.

## v2.2.97 (versionCode 84, 3 Des 2026) — ISP batch 3, langkah 4: TabMindMap
`TabMindMap` (15 anggota `vm` dipakai) tidak lagi menerima `AppViewModel`. Parameter: `mindMapUi: MindMapUi` (`mindMap`, `state`, `loading`, dan dua belas aksi: `generate`, `generateFromSummary`, `generateFromOutline`, `startManual`, `enrich`, `clear`, `addNode`, `updateNode`, `deleteNode`, `moveNode`, `addLink`, `deleteLink`). Paket didefinisikan di `TabMindMap.kt` (`internal`) dan dirakit di `ChapterDetailScreen` dengan `remember(vm)`, pola yang sama dengan `DiskusiUi` dan `MateriActions`. Parameter kategori pada `addNode` dibuat eksplisit karena `AppViewModel.addMindMapNode` punya nilai bawaan; satu-satunya pemanggil di berkas itu sudah mengirimnya. Satu-satunya pemanggil `TabMindMap` adalah `ChapterDetailScreen`. Verifikasi: kurung biasa dan kurawal seimbang di dua berkas; tidak ada sisa `vm` di `TabMindMap.kt` selain komentar. Belum dikompilasi.

## v2.2.98 (versionCode 85, 3 Des 2026) — ISP batch 3, langkah 5: WorkspaceDetailScreen
`WorkspaceDetailScreen` tidak lagi menerima `AppViewModel`. Anggota `vm` yang benar-benar dipakai ternyata 16, bukan 17 seperti hitungan awal: lima aliran state (`chapters`, `workspaces`, `layoutGrid`, `chapterGenLoading`, `chapterGenState`) dan sebelas aksi. Paket dipisah menurut pemakainya. `daftar: DaftarBabUi` berisi lima aliran, delapan aksi daftar (`toggleLayout`, `add`, `addBulk`, `updateInfo`, `move`, `delete`, `generateFromTopic`, `generateFromText`), dan `menu: BabMenuActions`. `BabMenuActions` (`duplicate`, `buildExportFile`, `toggleFavorite`) adalah satu-satunya yang diterima fungsi privat `ChapterCardGrid`, `ChapterRow`, dan `chapterMenuActions`, sehingga kartu Bab tidak mengenal aksi daftar yang lain. Kedua kelas didefinisikan di `WorkspaceDetailScreen.kt` dan dirakit di `MainActivity` (rute `workspace/{id}`), satu-satunya pemanggil. Parameter `onDone` pada `generateFromTopic` diteruskan sebagai argumen biasa, bukan trailing lambda, di perakit; di layar tetap dipanggil dengan trailing lambda. Verifikasi: kurung biasa dan kurawal seimbang di dua berkas; tidak ada sisa `vm` di berkas layar selain komentar. Belum dikompilasi.

## v2.2.99 (versionCode 86, 3 Des 2026) — ISP batch 3, langkah 6a: WorkspaceListScreen, bagian daftar Ruang Kerja
`WorkspaceListScreen` memakai 30 anggota `vm` yang berbeda (hitungan awal 33). Karena ini layar terbesar, pekerjaannya dibagi dua menurut kelompok fitur, satu zip per kelompok. Langkah 6a memindahkan kelompok daftar Ruang Kerja (12 anggota) ke dua paket: `ruangKerja: DaftarRuangKerjaUi` (aliran `workspaces`, `isReady`, `layoutGrid`, `manualMoveDraft`; aksi `toggleLayout`, `add`, `update`, `delete`, `search`, `cancelManualMove`, `pickForManualMove`; dan `menu`) serta `WorkspaceMenuActions` (`duplicate`, `buildExportFile`, `buildReportPdf`, `togglePin`, `toggleFavorite`) yang menjadi satu-satunya parameter `WorkspaceCardGrid`, `WorkspaceCard`, dan `workspaceMenuActions`. Keduanya didefinisikan di `WorkspaceListScreen.kt` dan dirakit di `MainActivity` (rute `home`), satu-satunya pemanggil. Sementara itu `vm` masih diterima untuk 14 anggota milik kelompok dasbor, Jadwal, dan Draft (`tasks`, `scheduleEntries`, `lastChapterCard`, `allChapters`, `allMaterials`, `showCreateDraft`, `toggleTask`, `setShowCreateDraft`, `addScheduleEntry`, `updateScheduleEntry`, `deleteScheduleEntry`, `deleteDraft`, `upsertDraft`, `saveDraftAndCheckMatch`); itu dikerjakan di langkah 6b. Verifikasi: kurung biasa dan kurawal seimbang di dua berkas; semua pemakaian `vm` yang tersisa di berkas layar sudah didaftar di atas. Belum dikompilasi.

## v2.2.100 (versionCode 87, 3 Des 2026) — ISP batch 3, langkah 6b: WorkspaceListScreen, dasbor, Jadwal, dan Draft
Langkah kedua menyelesaikan `WorkspaceListScreen`: parameter `vm` dihapus. Empat belas anggota yang tersisa dibagi dua menurut kelompok fitur. `dasbor: BerandaDashboardUi` berisi lima aliran (`tasks`, `scheduleEntries`, `lastChapterCard`, `allChapters`, `allMaterials`) dan empat aksi (`toggleTask`, `addScheduleEntry`, `updateScheduleEntry`, `deleteScheduleEntry`). `draftUi: BerandaDraftUi` berisi satu aliran (`showCreate`, dibagi dengan menu samping lewat ViewModel, jadi tetap aliran dari `AppViewModel`) dan empat aksi (`setShowCreate`, `delete`, `upsert`, `saveAndCheckMatch`) untuk `DraftEditorOverlay`. Layar kini menerima tiga paket: `ruangKerja`, `dasbor`, dan `draftUi`; semuanya didefinisikan di `WorkspaceListScreen.kt` dan dirakit di `MainActivity` (rute `home`), satu-satunya pemanggil. Parameter diberi nama `draftUi`, bukan `draft`, supaya tidak menimpa variabel lambda `draft` yang sudah ada di berkas. Verifikasi: kurung biasa dan kurawal seimbang di dua berkas; satu-satunya sisa `vm` di berkas layar ada di komentar. Belum dikompilasi.

## Sisa UI yang masih menerima `vm` (jumlah anggota `vm.*` yang dipakai)
WorkspaceListScreen 33 (30 anggota berbeda; SELESAI di v2.2.99 dan v2.2.100), SettingsScreen 26 (SELESAI di v2.2.93), WorkspaceDetailScreen 17 (SELESAI di v2.2.98; hitungan sebenarnya 16), JadwalScreen 15 (SELESAI di v2.2.96), TabMindMap 15 (SELESAI di v2.2.97), TabMateri 10 (SELESAI di v2.2.95, termasuk NotebookEditorScreen), ChapterDetailScreen (dispatcher tab), MainActivity (composition root, wajar).

## Keputusan William (30 Nov 15:32)
"Kita perbaiki arsitektur nya dulu" — arsitektur didahulukan sebelum kepatuhan rilis, chunks.json, R8.

## Berikutnya
1. ISP batch 3 (layar `vm` di atas), DIP lapis data (interface repository, `LocalStorage` di balik interface, satu OkHttpClient, composition root), CrudStore, pecah file UI besar, DraftBlock vs Block, paket mindmap/.
2. Setelah arsitektur: layar lisensi OSS, Data Safety ML Kit, credentials alpha, chunks.json, R8, `save()` error, hapus bertingkat atomik.
