package com.ruangkerja.companion.data.db

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * [PECAH, 21 Nov — Kelompok A audit SOLID] Helper baca/tulis file JSON mentah — TADINYA fungsi
 * `private` di dalam LocalStorage sendiri (writeAtomic/quarantineCorruptFile/load/save/loadMap),
 * dipisah ke kelas sendiri ini murni biar LocalStorage fokus ke ATURAN BISNIS per-entity (cascade
 * delete, migrasi field lama, dst), bukan lagi juga megang detail I/O file (SRP). Isi/urutan
 * try-catch/nama file DISALIN APA ADANYA dari LocalStorage.kt, nol ubahan logic/perilaku — hanya
 * visibility yang berubah (dulu `private fun` di LocalStorage, sekarang method `internal` kelas
 * ini, dipanggil lewat `fileStore.xxx(...)` dari LocalStorage).
 *
 * [FIX, 22 Nov — gagal compile pertama, laporan William] Percobaan pertama ronde ini pakai
 * `private val dir`/`private val json` + `inline fun` TANPA modifier (= public secara default) —
 * GAGAL compile beneran di AndroidIDE William: "Public-API inline function cannot access
 * non-public-API property" (8 error, di load/save/loadMap — ketiganya `inline fun <reified T>`
 * biar `json.decodeFromString<T>()`/`encodeToString<T>()` bisa infer T). Kotlin MEMANG melarang
 * fungsi inline yang levelnya public/internal mengakses properti yang levelnya LEBIH TERTUTUP
 * (di sini: `private`) — soalnya badan fungsi inline di-copy-paste ke titik pemanggilnya saat
 * compile, jadi kalau propertinya private, titik panggil di luar kelas ini (LocalStorage.kt)
 * nggak akan bisa "lihat" `dir`/`json` itu. SEBELUMNYA di LocalStorage.kt fungsi-fungsi ini
 * `private` juga (private SELURUHNYA, fungsi+properti sama-sama private, jadi aman) — begitu
 * dipisah jadi kelas sendiri yang harus dipanggil dari LUAR (LocalStorage.kt), levelnya WAJIB
 * naik, dan properti yang disentuh ikut naik levelnya juga. Diperbaiki: `dir`/`json` jadi
 * `internal val`, `load`/`save`/`loadMap` jadi `internal inline fun` (bukan sekadar polos tanpa
 * modifier) — `internal` cukup (dipanggil cuma dari dalam modul/app ini sendiri, LocalStorage.kt),
 * dan `internal inline fun` boleh akses `internal val` tanpa perlu anotasi `@PublishedApi` (beda
 * kasus dari "public inline fun akses private val" yang DILARANG di atas). writeAtomic/
 * quarantineCorruptFile ikut dijadikan `internal` juga biar konsisten (keduanya bukan inline,
 * jadi sebenarnya nggak kena aturan ini, tapi visibility-nya disamakan biar jelas: seluruh isi
 * kelas ini memang HANYA dipakai LocalStorage.kt dalam modul yang sama, bukan API publik app).
 */
class JsonFileStore(internal val dir: File, internal val json: Json) {

    // [FIX, 29 Okt — audit TINGGI #1] writeAtomic() + quarantineCorruptFile() ditambahin buat
    // nutup risiko kehilangan data kalau proses app mati PERSIS di tengah nulis file (force-stop,
    // low-memory kill OS, dst). Detail lengkap ada di laporan audit project ini (temuan B1).
    //
    // writeAtomic: tulis dulu ke "<nama>.tmp" di direktori yang SAMA, baru rename() nimpa file
    // aslinya. rename() dalam satu direktori/filesystem (SELALU kasus di sini — satu-satunya
    // direktori yang dipakai LocalStorage adalah context.filesDir) atomik di level OS: proses
    // yang mati di tengah jalan nyisain file ASLI tetap utuh (belum kesentuh) ATAU file BARU yang
    // utuh — gak pernah ada kondisi "setengah ketulis" yang bikin JSON kepotong/korup. Kalau
    // rename() gagal (jarang — biasanya cuma masalah permission/storage), fallback tulis langsung
    // biar gak diam-diam gagal tanpa jejak sama sekali.
    internal fun writeAtomic(file: File, text: String) {
        val tmp = File(dir, "${file.name}.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) { file.writeText(text); tmp.delete() }
    }

    // File yang gagal di-parse (korup/terpotong) DIPINDAHIN dulu (bukan ditimpa/dihapus) sebelum
    // dianggap kosong oleh pemanggil load()/loadMap() — insert/save berikutnya sekarang nimpa
    // slot yang udah kosong secara SAH, BUKAN nimpa file korup yang masih mungkin bisa dipulihin
    // manual. Ini belum nyertain notifikasi ke user (itu perubahan UI terpisah) — minimal datanya
    // gak lenyap tanpa bekas sama sekali.
    internal fun quarantineCorruptFile(file: File) {
        try { file.renameTo(File(dir, "${file.name}.corrupt-${System.currentTimeMillis()}")) } catch (_: Exception) {}
    }

    internal inline fun <reified T> load(filename: String): List<T> {
        val file = File(dir, filename)
        if (!file.exists()) return emptyList()
        return try {
            json.decodeFromString(file.readText())
        } catch (_: Exception) {
            quarantineCorruptFile(file)
            emptyList()
        }
    }

    internal inline fun <reified T> save(filename: String, list: List<T>) = try {
        writeAtomic(File(dir, filename), json.encodeToString(list))
    } catch (_: Exception) {}

    internal inline fun <reified T> loadMap(filename: String): T {
        val file = File(dir, filename)
        if (!file.exists()) return json.decodeFromString("{}")
        return try {
            json.decodeFromString(file.readText())
        } catch (_: Exception) {
            quarantineCorruptFile(file)
            json.decodeFromString("{}")
        }
    }

}
