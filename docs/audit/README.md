# Laporan audit dan perbaikan

Salinan laporan kerja audit dan perbaikan arsitektur, terutama November 2026. Tiap laporan mencatat temuan, keputusan, dan hasil satu langkah. Ringkasan keadaan terkini ada di [`../ARSITEKTUR.md`](../ARSITEKTUR.md) dan alasan keputusan di [`../KEPUTUSAN.md`](../KEPUTUSAN.md).

Arsip di [`../riwayat/`](../riwayat/) menyebut sebagian laporan dengan awalan `claude/<nama>.md`; awalan itu sama dengan folder ini (`docs/audit/<nama>.md`). Laporan yang disebut di sana tetapi tidak disertakan (riset penyedia AI, audit produksi, dan keputusan implementasi `ai-proxy`, Oktober sampai pertengahan November 2026) memuat rincian operasional server dan tidak disalin ke repositori.

## Arsitektur dan SOLID

| Laporan | Isi |
|---|---|
| [audit-solid-21nov2026.md](audit-solid-21nov2026.md) | Audit SOLID menyeluruh dan pembagian kelompok pekerjaan |
| [audit-penamaan-struktur-27nov2026.md](audit-penamaan-struktur-27nov2026.md) | Penamaan berkas dan struktur paket |
| [audit-langkah2-pecah-geminiservice-28nov2026.md](audit-langkah2-pecah-geminiservice-28nov2026.md) | Pemecahan `GeminiService` menurut peran |
| [audit-solid-ulang-dan-lisensi-29nov2026.md](audit-solid-ulang-dan-lisensi-29nov2026.md) | Audit SOLID ulang dan keputusan lisensi |
| [perbaikan-solid-isp-30nov2026.md](perbaikan-solid-isp-30nov2026.md) | ISP lewat pengangkatan state |
| [dip-lapis-data-30nov2026.md](dip-lapis-data-30nov2026.md) | DIP lapis data, langkah 1 sampai 8 |
| [perbaikan-startup-supabase-02des2026.md](perbaikan-startup-supabase-02des2026.md) | Startup lambat: klien Supabase di main thread |
| [audit-multi-bahasa-02des2026.md](audit-multi-bahasa-02des2026.md) | Audit multi bahasa: cakupan, kekurangan, rekomendasi |
| [srp-berkas-ui-04des2026.md](srp-berkas-ui-04des2026.md) | SRP: pemecahan berkas UI besar (langkah 1 NotebookEditor, langkah 2 tujuh berkas sisa) |
| [fondasi-data-05des2026.md](fondasi-data-05des2026.md) | Kegagalan tulis terlihat dan hapus bertingkat yang aman |
| [ocp-crudstore-05des2026.md](ocp-crudstore-05des2026.md) | OCP: `CrudStore` generik dan daftar langkah sinkron |
| [kesiapan-rilis-06des2026.md](kesiapan-rilis-06des2026.md) | Kesiapan rilis: lisensi, credentials, Data Safety, sisa pekerjaan |
| [akun-profil-06des2026.md](akun-profil-06des2026.md) | Halaman Akun terpisah, nama personalisasi, foto profil |
| [integrasi-aset-rkr-06des2026.md](integrasi-aset-rkr-06des2026.md) | Integrasi RKR Asset Library v1: pemetaan, keputusan tema, pemeriksaan |

## Pemecahan `AppViewModel` per domain

[Tugas](audit-tugas-appviewmodel-28nov2026.md) · [Jadwal](audit-jadwal-appviewmodel-29nov2026.md) · [Mind Map dan Flashcard](audit-mindmap-flashcard-appviewmodel-29nov2026.md) · [Preferensi](audit-preferensi-appviewmodel-29nov2026.md) · [Ekspor](audit-ekspor-appviewmodel-29nov2026.md) · [Akun dan sinkron](audit-akun-sinkron-appviewmodel-29nov2026.md) · [Daftar Bab](audit-bab-daftar-appviewmodel-29nov2026.md) · [Detail Bab dan Materi](audit-detail-bab-materi-appviewmodel-29nov2026.md) · [Empat domain kecil](audit-empat-domain-kecil-appviewmodel-29nov2026.md) · [Diskusi](audit-diskusi-appviewmodel-29nov2026.md)

## Lapis data, efisiensi, dan lainnya

| Laporan | Isi |
|---|---|
| [audit-lapis-data-write-lock-29nov2026.md](audit-lapis-data-write-lock-29nov2026.md) | Penulisan lokal diserialkan dengan `Mutex` |
| [pembersihan-dan-throttle-streaming-30nov2026.md](pembersihan-dan-throttle-streaming-30nov2026.md) | Pembersihan dan pembatasan tulis streaming |
| [audit-dead-code-efisiensi-30nov2026.md](audit-dead-code-efisiensi-30nov2026.md) | Audit kode mati dan efisiensi |
| [audit-jina-impor-url-29nov2026.md](audit-jina-impor-url-29nov2026.md) | Impor URL lewat Jina |
| [patch-ai-proxy-v58-thinking-29nov2026.md](patch-ai-proxy-v58-thinking-29nov2026.md) | Patch `ai-proxy` untuk tingkat thinking |
| [audit-changelog-dokumentasi-30nov2026.md](audit-changelog-dokumentasi-30nov2026.md) | Audit changelog dan dokumentasi |
| [pra-rilis-08des2026.md](pra-rilis-08des2026.md) | Audit pra-rilis: login baru, hapus akun, server produksi |

Laporan ditulis pada saat kejadian dan tidak diperbarui; bila berbeda dengan `ARSITEKTUR.md`, yang terakhir berlaku.
