package com.ramp.audio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * [ID] Pilihan bahasa antarmuka aplikasi.
 * [EN] Application UI language options.
 *
 * @property label [ID] Nama bahasa pada menu pengaturan. / [EN] Display name in settings.
 */
enum class AppLanguage(val label: String) {
    EN("English"),
    ID("Indonesia")
}

/**
 * [ID] Mode tampilan daftar pustaka lagu.
 * [EN] Music library list/grid presentation modes.
 *
 * @property labelEn [ID] Label Bahasa Inggris. / [EN] English display label.
 * @property labelId [ID] Label Bahasa Indonesia. / [EN] Indonesian display label.
 */
enum class LibraryViewMode(val labelEn: String, val labelId: String) {
    COMPACT_LIST("Compact", "Ringkas"),
    DETAIL_LIST("Detail", "Detail"),
    SMALL_GRID("Small Grid", "Grid Kecil"),
    LARGE_GRID("Large Grid", "Grid Besar")
}

/**
 * [ID] Mode penyajian lirik ketika terjemahan atau romaji aktif.
 * [EN] Lyrics presentation mode when translation or romaji is enabled.
 *
 * @property labelEn [ID] Label Bahasa Inggris. / [EN] English display label.
 * @property labelId [ID] Label Bahasa Indonesia. / [EN] Indonesian display label.
 */
enum class LyricsDisplayMode(val labelEn: String, val labelId: String) {
    DUAL_LINE("Dual Line", "Dua Baris"),
    REPLACE("Replace", "Ganti Asli")
}

/**
 * [ID] Gaya tata letak bilah navigasi utama maupun layar Now Playing.
 * [EN] Navigation bar layout style for main screens and Now Playing.
 *
 * @property labelEn [ID] Label Bahasa Inggris. / [EN] English display label.
 * @property labelId [ID] Label Bahasa Indonesia. / [EN] Indonesian display label.
 */
enum class NavigationStyle(val labelEn: String, val labelId: String) {
    TOP_NAVBAR("Upper Navbar", "Navbar Atas"),
    BOTTOM_NAVBAR("Bottom Navbar", "Navbar Bawah"),
    LEFT_SIDEBAR("Left Sidebar", "Sidebar Kiri"),
    RIGHT_SIDEBAR("Right Sidebar", "Sidebar Kanan")
}

/**
 * [ID] CompositionLocal penyedia bahasa aktif di seluruh hierarki Jetpack Compose.
 * [EN] CompositionLocal providing the active [AppLanguage] across the Compose hierarchy.
 */
val LocalAppLang = staticCompositionLocalOf { AppLanguage.EN }

/**
 * [ID] Memilih string terlokalisasi berdasarkan [LocalAppLang] aktif di konteks Composable.
 * [EN] Selects the localized string based on the current [LocalAppLang] in a Composable scope.
 *
 * @param id [ID] Teks Bahasa Indonesia. / [EN] Indonesian text.
 * @param en [ID] Teks Bahasa Inggris. / [EN] English text.
 */
@Composable
fun tr(id: String, en: String): String {
    return if (LocalAppLang.current == AppLanguage.ID) id else en
}

/**
 * [ID] Memilih string terlokalisasi secara eksplisit di luar konteks Composable.
 * [EN] Selects the localized string explicitly outside a Composable scope.
 *
 * @param lang [ID] Bahasa target yang digunakan. / [EN] Target language.
 * @param id [ID] Teks Bahasa Indonesia. / [EN] Indonesian text.
 * @param en [ID] Teks Bahasa Inggris. / [EN] English text.
 */
fun trLang(lang: AppLanguage, id: String, en: String): String {
    return if (lang == AppLanguage.ID) id else en
}
