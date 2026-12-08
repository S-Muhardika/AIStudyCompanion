package com.ruangkerja.companion.ui.assets

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.ruangkerja.companion.R

/**
 * [BARU, 6 Des — v2.2.112, integrasi RKR Asset Library v1] Katalog ikon UI RKR (31 ikon Asset Library v1 + 54 ikon tambahan v2.2.113 + 12 ikon v2.2.115) (VectorDrawable
 * `res/drawable/ic_*.xml`). Satu sistem ikon untuk semua tema: bentuk, siluet, dan maknanya tetap,
 * warna SELALU ditentukan pemanggil lewat `tint` (garis ikon berwarna putih di berkas XML, tanpa
 * `android:tint` statis), sehingga mengikuti tema/aksen aplikasi apa adanya.
 *
 * Pemakaian: `Icon(RkrIcon.Home.vector(), contentDescription, tint = AppAccent)`.
 * Ikon garis saja (tanpa varian terisi); status aktif dibedakan lewat warna oleh pemanggil.
 * Aturan penamaan: nama resource `ic_<nama>` snake_case = entri enum PascalCase di bawah.
 */
enum class RkrIcon(@DrawableRes val res: Int) {
    // Navigasi
    Home(R.drawable.ic_home),
    Activity(R.drawable.ic_activity),
    Calendar(R.drawable.ic_calendar),
    Draft(R.drawable.ic_draft),
    Favorite(R.drawable.ic_favorite),
    TodoList(R.drawable.ic_todo_list),

    // Ruang Kerja / Bab
    Folder(R.drawable.ic_folder),
    FolderPlus(R.drawable.ic_folder_plus),
    BookOpen(R.drawable.ic_book_open),
    Layers(R.drawable.ic_layers),

    // Jenis isi Bab
    ContentMateri(R.drawable.ic_content_materi),
    ContentCatatan(R.drawable.ic_content_catatan),
    ContentRingkasan(R.drawable.ic_content_ringkasan),
    ContentMindMap(R.drawable.ic_content_mind_map),
    ContentFlashcard(R.drawable.ic_content_flashcard),
    ContentDiskusi(R.drawable.ic_content_diskusi),

    // Aksi
    Add(R.drawable.ic_add),
    Edit(R.drawable.ic_edit),
    Delete(R.drawable.ic_delete),
    Search(R.drawable.ic_search),
    Share(R.drawable.ic_share),
    More(R.drawable.ic_more),
    Close(R.drawable.ic_close),
    Back(R.drawable.ic_back),
    Filter(R.drawable.ic_filter),
    Sort(R.drawable.ic_sort),

    // Status
    Success(R.drawable.ic_success),
    Warning(R.drawable.ic_warning),
    Error(R.drawable.ic_error),
    Info(R.drawable.ic_info),
    Loading(R.drawable.ic_loading),

    // [BARU, v2.2.113] 54 ikon tambahan, digambar dengan gaya yang sama (24 dp, garis 1,75, ujung bulat)
    // Panah dan buka-tutup
    ChevronRight(R.drawable.ic_chevron_right),
    ChevronLeft(R.drawable.ic_chevron_left),
    ChevronDown(R.drawable.ic_chevron_down),
    ChevronUp(R.drawable.ic_chevron_up),
    ArrowRight(R.drawable.ic_arrow_right),

    // Aksi, pilihan, berkas, tampilan, akun
    Sparkles(R.drawable.ic_sparkles),
    Check(R.drawable.ic_check),
    Checkbox(R.drawable.ic_checkbox),
    CheckboxChecked(R.drawable.ic_checkbox_checked),
    Radio(R.drawable.ic_radio),
    RadioChecked(R.drawable.ic_radio_checked),
    Pin(R.drawable.ic_pin),
    Bookmark(R.drawable.ic_bookmark),
    Save(R.drawable.ic_save),
    Upload(R.drawable.ic_upload),
    Download(R.drawable.ic_download),
    Eye(R.drawable.ic_eye),
    EyeOff(R.drawable.ic_eye_off),
    ViewList(R.drawable.ic_view_list),
    ViewGrid(R.drawable.ic_view_grid),
    Settings(R.drawable.ic_settings),
    User(R.drawable.ic_user),
    Login(R.drawable.ic_login),
    Logout(R.drawable.ic_logout),
    Copy(R.drawable.ic_copy),
    Send(R.drawable.ic_send),
    Stop(R.drawable.ic_stop),
    Sun(R.drawable.ic_sun),
    Moon(R.drawable.ic_moon),

    // Status, notifikasi, sinkron
    Bell(R.drawable.ic_bell),
    BellOff(R.drawable.ic_bell_off),
    Clock(R.drawable.ic_clock),
    Sync(R.drawable.ic_sync),
    Cloud(R.drawable.ic_cloud),
    CloudDone(R.drawable.ic_cloud_done),
    CloudOff(R.drawable.ic_cloud_off),

    // Berkas dan lampiran
    Link(R.drawable.ic_link),
    Attachment(R.drawable.ic_attachment),
    File(R.drawable.ic_file),
    Image(R.drawable.ic_image),
    Camera(R.drawable.ic_camera),

    // Toolbar editor
    Bold(R.drawable.ic_bold),
    Italic(R.drawable.ic_italic),
    Underline(R.drawable.ic_underline),
    Strikethrough(R.drawable.ic_strikethrough),
    ListBullet(R.drawable.ic_list_bullet),
    ListNumbered(R.drawable.ic_list_numbered),
    Quote(R.drawable.ic_quote),
    Code(R.drawable.ic_code),
    Heading(R.drawable.ic_heading),
    Table(R.drawable.ic_table),
    Divider(R.drawable.ic_divider),
    Undo(R.drawable.ic_undo),
    Redo(R.drawable.ic_redo),
    // v2.2.115 — ikon untuk sisa pemakaian Material
    Flag(R.drawable.ic_flag),
    Expand(R.drawable.ic_expand),
    Collapse(R.drawable.ic_collapse),
    Wand(R.drawable.ic_wand),
    Mic(R.drawable.ic_mic),
    Minus(R.drawable.ic_minus),
    Fullscreen(R.drawable.ic_fullscreen),
    ImageBroken(R.drawable.ic_image_broken),
    CalendarOff(R.drawable.ic_calendar_off),
    Sliders(R.drawable.ic_sliders),
    Scan(R.drawable.ic_scan),
    FolderMove(R.drawable.ic_folder_move),
    Mail(R.drawable.ic_mail);
}

/** ImageVector dari resource ikon — dipakai langsung oleh `Icon(...)` atau parameter bertipe ImageVector yang sudah ada. */
@Composable
fun RkrIcon.vector(): ImageVector = ImageVector.vectorResource(res)
