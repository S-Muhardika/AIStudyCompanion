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

## Sisa UI yang masih menerima `vm` (jumlah anggota `vm.*` yang dipakai)
WorkspaceListScreen 33, SettingsScreen 26, WorkspaceDetailScreen 17, JadwalScreen 15, TabMindMap 15, TabMateri 10, ChapterDetailScreen (dispatcher tab), MainActivity (composition root, wajar).

## Keputusan William (30 Nov 15:32)
"Kita perbaiki arsitektur nya dulu" — arsitektur didahulukan sebelum kepatuhan rilis, chunks.json, R8.

## Berikutnya
1. ISP batch 3 (layar `vm` di atas), DIP lapis data (interface repository, `LocalStorage` di balik interface, satu OkHttpClient, composition root), CrudStore, pecah file UI besar, DraftBlock vs Block, paket mindmap/.
2. Setelah arsitektur: layar lisensi OSS, Data Safety ML Kit, credentials alpha, chunks.json, R8, `save()` error, hapus bertingkat atomik.
