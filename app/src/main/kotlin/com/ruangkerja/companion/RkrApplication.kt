package com.ruangkerja.companion

import android.app.Application

/**
 * [BARU, 4 Des — audit SOLID DIP, langkah 8] Pemilik [AppContainer] untuk seluruh umur proses. Sengaja tidak melakukan
 * apa pun di `onCreate`: container (dan semua isinya) dibuat malas saat pertama dipakai, sehingga proses yang
 * dihidupkan receiver alarm tetap ringan. Didaftarkan lewat `android:name` di AndroidManifest.xml.
 */
class RkrApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
