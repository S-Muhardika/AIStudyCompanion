package com.ruangkerja.companion.data.db

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * [BARU, 5 Des — audit SOLID OCP] Operasi CRUD generik atas satu daftar entitas yang disimpan di satu berkas JSON.
 * Dulu tiap entitas di [LocalStorage] menulis ulang pola yang sama (baca daftar, hitung daftar baru, tulis berkas,
 * isi `MutableStateFlow`) sehingga menambah entitas berarti menyalin ±15 baris. Kini entitas baru cukup membuat satu
 * `CrudStore` dan memanggil operasi yang diperlukan.
 *
 * Aturan yang dipertahankan dari kode lama (tidak ada perubahan perilaku):
 *  - Urutan: berkas ditulis lebih dulu, lalu memori diperbarui. Satu-satunya pengecualian adalah [clear], yang dulu
 *    mengosongkan memori lebih dulu (dipakai ganti akun).
 *  - Kegagalan menulis tidak membatalkan pembaruan memori (K-30). Kegagalan dilaporkan oleh `write` itu sendiri
 *    (lihat `JsonFileStore.failures`); hasil Boolean-nya sengaja diabaikan di sini.
 *  - Kelas ini TIDAK memegang kunci dan TIDAK menunggu pemuatan awal. Pemanggil membungkus tiap panggilan dengan
 *    `mutate { ready(); ... }` di [LocalStorage], persis seperti sebelumnya.
 *
 * @param state    daftar di memori yang diamati UI.
 * @param idOf     pengambil id entitas.
 * @param write    menulis daftar ke berkas; mengembalikan false bila gagal.
 */
internal class CrudStore<T : Any>(
    val state: MutableStateFlow<List<T>>,
    private val idOf: (T) -> String,
    private val write: (List<T>) -> Boolean
) {
    /** Tambah; entitas lama dengan id sama dibuang lebih dulu (Ruang Kerja, Bab, utas Diskusi). */
    fun insertReplacing(item: T) {
        val id = idOf(item)
        commit(state.value.filter { idOf(it) != id } + item)
    }

    /** Tambah di akhir tanpa memeriksa id (Materi, Tugas, Jadwal, Draf, Saran, pesan Diskusi). */
    fun append(item: T) {
        commit(state.value + item)
    }

    /** Ganti entitas ber-id sama; bila tidak ada, daftar tidak berubah (tetap ditulis, seperti dulu). */
    fun replace(item: T) {
        val id = idOf(item)
        commit(state.value.map { if (idOf(it) == id) item else it })
    }

    /** Ubah entitas ber-id [id] lewat [transform]; bila tidak ada, daftar tidak berubah. */
    fun update(id: String, transform: (T) -> T) {
        commit(state.value.map { if (idOf(it) == id) transform(it) else it })
    }

    /**
     * Ganti entitas ber-id sama, atau tambahkan di akhir bila belum ada (Materi, pesan Diskusi yang sedang streaming).
     * Bila [persist] false, hanya memori yang diperbarui dan berkas tidak ditulis.
     */
    fun upsert(item: T, persist: Boolean = true) {
        val id = idOf(item)
        val exists = state.value.any { idOf(it) == id }
        val u = if (exists) state.value.map { if (idOf(it) == id) item else it } else state.value + item
        if (persist) commit(u) else state.value = u
    }

    /** Buang entitas ber-id [id]. */
    fun remove(id: String) {
        commit(state.value.filter { idOf(it) != id })
    }

    /** Ganti seluruh isi dengan [list] (berkas lebih dulu, lalu memori). */
    fun replaceAll(list: List<T>) {
        commit(list)
    }

    /** Kosongkan: memori dulu, lalu berkas (urutan lama `wipeAllLocalData`). */
    fun clear() {
        state.value = emptyList()
        write(emptyList())
    }

    private fun commit(list: List<T>) {
        write(list)
        state.value = list
    }
}
