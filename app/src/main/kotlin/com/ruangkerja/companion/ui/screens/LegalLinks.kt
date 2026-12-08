package com.ruangkerja.companion.ui.screens

/**
 * [BARU, 7 Des — v2.2.117, kesiapan rilis] Alamat halaman hukum yang dihosting lewat GitHub Pages (sumber: folder `docs/`
 * di repo, berkas `privasi.html` dan `hapus-akun.html`). Alamat yang sama harus dimasukkan di Play Console (kebijakan
 * privasi dan tautan hapus akun), di layar persetujuan OAuth Google, dan di pengaturan aplikasi Facebook.
 * Bila alamat Pages berubah, cukup ubah di sini dan di tiga tempat itu.
 */
internal object LegalLinks {
    const val BASE = "https://s-muhardika.github.io/AIStudyCompanion/"
    const val PRIVACY_POLICY = BASE + "privasi.html"
    const val ACCOUNT_DELETION = BASE + "hapus-akun.html"
}
