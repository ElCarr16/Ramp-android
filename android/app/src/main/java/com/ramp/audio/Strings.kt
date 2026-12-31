package com.ramp.audio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val label: String) {
    EN("English"),
    ID("Indonesia")
}

enum class LibraryViewMode(val labelEn: String, val labelId: String) {
    COMPACT_LIST("Compact", "Ringkas"),
    DETAIL_LIST("Detail", "Detail"),
    SMALL_GRID("Small Grid", "Grid Kecil"),
    LARGE_GRID("Large Grid", "Grid Besar")
}

enum class LyricsDisplayMode(val labelEn: String, val labelId: String) {
    DUAL_LINE("Dual Line", "Dua Baris"),
    REPLACE("Replace", "Ganti Asli")
}

enum class NavigationStyle(val labelEn: String, val labelId: String) {
    TOP_NAVBAR("Upper Navbar", "Navbar Atas"),
    BOTTOM_NAVBAR("Bottom Navbar", "Navbar Bawah"),
    LEFT_SIDEBAR("Left Sidebar", "Sidebar Kiri"),
    RIGHT_SIDEBAR("Right Sidebar", "Sidebar Kanan")
}

val LocalAppLang = staticCompositionLocalOf { AppLanguage.EN }

@Composable
fun tr(id: String, en: String): String {
    return if (LocalAppLang.current == AppLanguage.ID) id else en
}

fun trLang(lang: AppLanguage, id: String, en: String): String {
    return if (lang == AppLanguage.ID) id else en
}
