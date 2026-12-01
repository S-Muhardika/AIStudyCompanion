# Catatan Keputusan Arsitektur

Keputusan penting yang membentuk kode, ditulis ringkas: apa yang diputuskan, mengapa, dan di mana jejaknya. Keadaan sistem sekarang ada di [`ARSITEKTUR.md`](ARSITEKTUR.md); urutan perubahan per versi ada di [`CHANGELOG.md`](../CHANGELOG.md). Tanggal yang tidak tercatat ditulis sebagai periode.

Status: **Berlaku** (masih dipakai), **Diganti** (digantikan keputusan lain), **Ditunda** (sengaja belum dikerjakan).

## Produk dan data

**K-01. Penyimpanan JSON lokal, bukan Room.** *(Juni 2026, berlaku)* Room/KSP tidak dapat dibangun di lingkungan ARM64 tempat aplikasi dikembangkan. Data disimpan sebagai berkas JSON lewat `LocalStorage`; konsekuensinya setiap mutasi menulis ulang satu berkas (lihat K-16, K-17).

**K-02. Local-first.** *(berlaku)* Fitur belajar inti harus berfungsi tanpa internet. Fitur AI boleh turun dengan mulus saat offline; sinkronisasi Supabase opsional dan hanya aktif setelah login.

**K-03. AI sebagai infrastruktur, bukan karakter.** *(berlaku)* Tanpa persona atau sapaan otomatis; semua pemanggilan AI dimulai pengguna; tombol AI bergaya sekunder.

**K-04. Dua sistem pengingat terpisah dengan sengaja.** *(berlaku)* `AlarmManager` + receiver untuk "Ingatkan Aku", dan `CalendarContract` untuk "Sinkron ke Kalender", ditambah Google Calendar API. Keandalan pengingat kalender bergantung pada aplikasi kalender perangkat, sehingga tidak dijadikan satu-satunya jalur. `AlarmManager` dipilih di atas WorkManager/FCM agar tetap mandiri.

**K-05. Tanggal dan waktu memakai `java.time` dengan satu zona pengguna.** *(Oktober 2026, berlaku)* `Instant` hanya untuk cap waktu, `LocalDate` untuk tanggal murni (jangan dipaksa lewat UTC); zona waktu dari satu sumber (`DateUtils`), bukan `ZoneId.systemDefault()` yang tersebar.

**K-06. Status `favorited` hanya lokal.** *(27 November 2026, berlaku)* Tidak ada kolom di server dan tidak ikut sinkron; duplikat tidak mewarisi status favorit.

## Editor dan Markdown

**K-07. Markdown hanya format serialisasi.** *(berlaku)* Pengguna tidak boleh melihat sintaks Markdown (`#`, `**`); heading H1–H3 dirender langsung dan tidak punya hierarki wajib. Karena satu blok dapat memuat beberapa paragraf, status heading harus per baris, bukan per blok. Menyimpan teks memakai `.toMarkdown()`, bukan `.text`, agar bold/italic tidak hilang.

**K-08. Editor sebagai destinasi navigasi, arsitektur hibrida, tanpa fork.** *(Juli–Agustus 2026, berlaku)* `Dialog` menangani inset keyboard berbeda dari layar biasa, sehingga editor menjadi tujuan navigasi. Teks dirender kontinu, tabel tetap komposabel kustom. `compose-rich-editor` tidak di-fork (terlalu terkait; kehilangan pembaruan upstream). Perbaikan kecil didahulukan; penulisan ulang besar hanya dengan bukti. Rinci: [`ARSITEKTUR_EDITOR.md`](../app/src/main/kotlin/com/ruangkerja/companion/editor/ARSITEKTUR_EDITOR.md).

**K-09. Mind Map berstruktur bebas.** *(Oktober 2026, berlaku)* Pohon `MindMapNode` tanpa jumlah level atau cabang tetap dan kategori tidak dikunci; model lima tipe tetap dihapus karena bertentangan dengan spesifikasi. Rinci: [`MINDMAP.md`](../app/src/main/kotlin/com/ruangkerja/companion/util/MINDMAP.md).

## AI dan sinkronisasi

**K-10. Fitur AI bawaan wajib login; kuota per akun.** *(27 Oktober 2026, berlaku)* Semua panggilan AI bawaan lewat edge function `ai-proxy`, yang memverifikasi token sesi di server; `user_id` selalu dari token, tidak dari body. Kuota harian per akun (60) adalah lapisan utama dan bersifat fail-closed. Materi, tugas, kalender, sinkron, dan jalur kunci pribadi tetap tidak memerlukan login.

**K-11. Routing penyedia di server, per fitur.** *(4–5 November 2026, berlaku)* `ai-proxy` memilih penyedia utama dan cadangan per fitur (mind map, chat, dan seterusnya) dengan fallback; klien tidak mengetahui urutannya. Kunci penyedia hanya ada di server.

**K-12. Saklar Fitur Lanjutan mati berarti selalu lewat `ai-proxy`.** *(28 November 2026, berlaku)* Walaupun kolom API key masih terisi, AI memakai jalur bawaan. Key lama tetap dimigrasi dan tidak dihapus saat saklar dimatikan.

**K-13. RAG lokal-primer.** *(Agustus 2026, berlaku)* Materi pribadi berskala kecil: potongan sekitar 900 karakter, embedding 768 dimensi, 5 potongan terdekat (cosine, brute-force), dan selalu mundur ke ringkasan bab bila RAG gagal. Vector DB tidak diperlukan. Penyimpanan embedding sebagai teks JSON diketahui belum optimal (lihat bagian "Ditunda dengan sadar").

**K-14. `thinkingLevel` Gemini diperiksa per model.** *(13 November 2026, berlaku)* Parameter hanya valid untuk model generasi 3 ke atas dan membuat permintaan gagal pada model 2.x; karena rantai fallback mencampur generasi, parameter ditambahkan per percobaan, bukan sekali di awal. Bila fallback jatuh ke model 2.x, pilihan pengguna dilewati, bukan dipaksa gagal.

**K-15. Perubahan data non-edit-pengguna tidak boleh bergantung pada `updatedAt`.** *(10 November 2026, berlaku sebagai prinsip)* Sinkron memilih baris dari `updatedAt > watermark`; perbaikan data yang sengaja mempertahankan `updatedAt` asli (agar tidak "menang" pada last-writer-wins) tidak akan pernah terkirim. Perubahan semacam itu butuh mekanisme terpisah, misalnya penanda kotor atau tombstone eksplisit.

## Struktur kode (audit SOLID, November 2026)

**K-16. Penulisan lokal diserialkan dengan satu `Mutex`.** *(29 November 2026, berlaku)* Semua fungsi tulis `LocalStorage` berjalan lewat `mutate`; pembacaan tidak dikunci. Menutup risiko dua penulisan tumpang tindih yang saling menimpa.

**K-17. Penulisan Diskusi saat streaming dibatasi.** *(30 November 2026, berlaku)* State di memori diperbarui tiap potongan, disk paling cepat tiap 700 ms dan pasti saat selesai, gagal, atau dibatalkan.

**K-18. `AppViewModel` sebagai fasad; logika di controller per domain.** *(27–29 November 2026, berlaku)* Setiap domain dipindah apa adanya ke `internal class XController` dengan nama publik tetap sebagai delegasi, sehingga UI tidak berubah dan setiap langkah dapat dibangun dan diuji sendiri. Hasil: `AppViewModel` 1632 → ±540 baris.

**K-19. `GeminiService` dipecah menurut peran.** *(28 November 2026, berlaku)* `AiProxyClient` (edge function) dan `GeminiDirectBackend` (key pengguna); pemilihan jalur pindah ke `AiEngine`.

**K-20. Nama berkas harus sesuai fungsinya, tanpa nama merek bila bukan intinya.** *(27 November 2026, berlaku)* Contoh: `CalendarService` → `DeviceCalendarService`, `ChapterNamer` → `DraftNaming`. Berkas yang digantikan dikosongkan di zip lalu dihapus manual.

**K-21. ISP lewat pengangkatan state (state hoisting).** *(30 November 2026, berlaku, berjalan)* Layar tidak menerima `AppViewModel` utuh, melainkan `StateFlow` dan lambda yang dipakai; bila aksinya banyak dikelompokkan di kelas kecil (`FavoriteActions`, `DiskusiUi`). Layar dengan belasan hingga puluhan anggota dipecah menurut bagian layarnya, bukan dioper satu per satu.

**K-22. DIP lapis data bertahap.** *(30 November 2026, berjalan)* Langkah 1 selesai: satu klien HTTP dasar dengan tiga turunan dan satu konfigurasi `Json`, klien disuntik lewat konstruktor. Berikutnya: antarmuka peran untuk `AppRepository`, lalu composition root. `LocalStorage` di balik antarmuka bersifat opsional.

**K-23. Hapus bertingkat harus membersihkan semua turunan.** *(berlaku)* Setiap `deleteX()` membersihkan referensi anak (flashcard, tautan tugas ke Ruang Kerja, `DraftSuggestion`), karena celahnya terlihat sebagai pelanggaran FK saat sinkron. Atomisitas hapus bertingkat masih ditunda.

**K-24. Field DTO yang memetakan kolom `NOT NULL` tidak boleh punya nilai bawaan Kotlin.** *(berlaku)* Dengan `encodeDefaults = false`, nilai yang sama dengan bawaan tidak dikirim dan melanggar `NOT NULL` di Postgres.

**K-25. Migrasi field lama dilakukan sekali di titik pemuatan.** *(16 Oktober 2026, berlaku)* Field lama dipertahankan hanya sebagai jembatan baca satu arah (digabung ke field baru saat berkas dimuat, lalu dikosongkan di memori), bukan dibaca logika lain.

## Proses dan lisensi

**K-26. Proyek open source berlisensi MIT, hak cipta 2026 S-Muhardika.** *(29 November 2026, berlaku)* Pemegang hak cipta mengikuti nama pengguna pemilik repositori. Layar lisensi pihak ketiga dan kepatuhan rilis dikerjakan setelah arsitektur selesai (ditunda).

**K-27. Verifikasi nyata di atas kenyamanan.** *(berlaku)* Lingkungan pengembangan pendukung tidak memiliki kompiler Android; log build Gradle dan konfirmasi di perangkat adalah satu-satunya bukti. Versi yang belum dikonfirmasi build ditandai di `CHANGELOG.md`.

**K-28. Pengiriman kode sebagai zip berisi berkas yang berubah saja.** *(2026, berlaku)* Satu zip per langkah, dengan CHANGELOG, panduan pasang-tes, dan kenaikan `versionCode`/`versionName`; pemilik proyek melakukan commit dan push sendiri.

**K-29. Jangan menyarankan uninstall untuk memecahkan masalah.** *(berlaku)* Uninstall menghapus `filesDir` dan seluruh data pengguna. Arahkan ke Ekspor Data lebih dulu dengan persetujuan eksplisit.

## Ditunda dengan sadar

- `save()` menelan galat tulis tanpa memberi tahu pengguna (butuh keputusan tampilan peringatan).
- Redesain `chunks.json` (embedding sebagai teks JSON, ditulis ulang utuh) beserta migrasinya.
- R8/minify belum aktif.
- Penyatuan `Block` dan `DraftBlock`; paket `mindmap/`.
- Ekosistem Draft lanjutan, `@mention`/`#hashtag`, warna cabang Mind Map kustom, penyuntingan tabel WYSIWYG sejati.
