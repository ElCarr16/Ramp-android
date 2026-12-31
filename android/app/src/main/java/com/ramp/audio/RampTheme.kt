package com.ramp.audio

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * [ID] Mode kecerahan tema antarmuka RAMP.
 * [EN] Brightness mode for the RAMP user interface theme.
 */
enum class ThemeMode {
    /** [ID] Mode gelap untuk kenyamanan di lingkungan redup. | [EN] Dark mode for low-light environments. */
    DARK,
    /** [ID] Mode terang untuk keterbacaan tinggi. | [EN] Light mode for bright-environment legibility. */
    LIGHT
}

/**
 * [ID] Tujuh gaya desain antarmuka (UI Design Style) autentik yang didukung RAMP, mengatur
 * palet permukaan, radius sudut, border/bayangan, latar ambient, dan keluarga huruf.
 * [EN] Seven authentic UI design styles supported by RAMP, controlling surface palettes,
 * corner radii, borders/shadows, ambient backdrops, and typography.
 */
enum class UiDesignStyle(
    val labelId: String,
    val labelEn: String,
    val descId: String,
    val descEn: String
) {
    /** [ID] Minimalis bersih, ringan & modern. | [EN] Clean, airy & modern minimalist look. */
    MINIMALIST("Minimalist", "Minimalist", "Bersih, ringan & modern", "Clean, airy & modern"),
    /** [ID] Kaca buram (frosted glass) + kilau diagonal & orb latar. | [EN] Frosted glass with diagonal sheen & luminous background orbs. */
    GLASSMORPHISM("Glassmorphism", "Glassmorphism", "Kaca buram bercahaya + orb warna", "Frosted glass + luminous color orbs"),
    /** [ID] Neo-Brutalisme: border tebal, sudut tegas & bayangan solid. | [EN] Neo-Brutalism: bold borders, sharp corners & hard offset shadows. */
    NEO_BRUTALISM("Neo-Brutalism", "Neo-Brutalism", "Garis tebal, sudut tegas & bayangan solid", "Bold borders, sharp corners & hard shadows"),
    /** [ID] Neumorfisme: permukaan timbul 3D matte dengan dual-shadow. | [EN] Neumorphism: soft extruded 3D matte surfaces with dual shadows. */
    NEUMORPHISM("Neumorphism", "Neumorphism", "Permukaan timbul lembut 3D matte", "Soft tactile 3D extruded surfaces"),
    /** [ID] Claymorfisme: kartu bantal 3D empuk & sudut ekstra bulat. | [EN] Claymorphism: plush 3D puffed pillows with extra-rounded corners. */
    CLAYMORPHISM("Claymorphism", "Claymorphism", "Bantal 3D empuk & sudut ekstra bulat", "Plush 3D puffed pillows & soft depth"),
    /** [ID] Editorial klasik bergaya cetak majalah dengan font Serif. | [EN] Classic magazine print aesthetic paired with Serif typography. */
    EDITORIAL("Editorial", "Editorial", "Gaya majalah klasik & tipografi Serif", "Magazine print aesthetic & Serif headings"),
    /** [ID] Retro-Futuristic cyber-HUD neon, grid synthwave & font Monospace. | [EN] Retro-Futuristic neon cyber-HUD, synthwave grid & Monospace font. */
    RETRO_FUTURISTIC("Retro-Futuristic", "Retro-Futuristic", "Neon cyber-HUD, grid & font Monospace", "Neon synthwave HUD, scanlines & Monospace")
}

/**
 * [ID] Sepuluh palet warna aksen pilihan pengguna yang menyesuaikan kontras mode gelap & terang.
 * [EN] Ten selectable accent color palettes tuned for dark and light mode contrast.
 */
enum class AccentTheme(
    val label: String,
    val primaryDark: Color,
    val primaryLight: Color,
    val secondaryOrb: Color
) {
    CYAN("Electric Cyan", Color(0xFF00C8FF), Color(0xFF0284C7), Color(0xFF7B4DFF)),
    GOLD("Amber Gold", Color(0xFFF4B942), Color(0xFFB47608), Color(0xFFE05D44)),
    EMERALD("Emerald Mint", Color(0xFF1ED793), Color(0xFF059669), Color(0xFF2B8AFF)),
    CRIMSON("Studio Crimson", Color(0xFFFF4D73), Color(0xFFD91E48), Color(0xFF8B47F5)),
    VIOLET("Royal Violet", Color(0xFFA855F7), Color(0xFF7C3AED), Color(0xFFEC4899)),
    SUNSET("Sunset Coral", Color(0xFFFF7A45), Color(0xFFEA580C), Color(0xFFFF2E93)),
    COBALT("Deep Cobalt", Color(0xFF4F8BFF), Color(0xFF2563EB), Color(0xFF06B6D4)),
    ROSE("Sakura Rose", Color(0xFFFF6BB5), Color(0xFFDB2777), Color(0xFF8B5CF6)),
    LIME("Acid Lime", Color(0xFFA3E635), Color(0xFF65A30D), Color(0xFF06B6D4)),
    MONOCHROME("Titanium Mono", Color(0xFFE2E8F0), Color(0xFF334155), Color(0xFF64748B))
}

/**
 * [ID] Token palet warna terpadu (immutable) untuk seluruh komponen UI RAMP via [LocalRampColors].
 * [EN] Unified immutable color token set provided across all RAMP UI components via [LocalRampColors].
 */
@Immutable
data class RampColors(
    val isDark: Boolean,
    val accent: Color,
    val onAccent: Color,
    val accentSoftBg: Color,
    val secondaryOrb: Color,
    val bgTop: Color,
    val bgBottom: Color,
    val cardBg: Color,
    val cardSelectedBg: Color,
    val panelBg: Color,
    val barBg: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val trackInactive: Color
)

/**
 * [ID] Membangun [RampColors] berdasarkan kombinasi [ThemeMode], [AccentTheme], dan [UiDesignStyle]
 * untuk seluruh 7 gaya desain pada mode gelap maupun terang.
 * [EN] Builds a [RampColors] palette from [ThemeMode], [AccentTheme], and [UiDesignStyle]
 * covering all 7 design styles in both dark and light modes.
 */
fun buildRampColors(
    mode: ThemeMode,
    accentTheme: AccentTheme,
    designStyle: UiDesignStyle = UiDesignStyle.MINIMALIST
): RampColors {
    val isDark = mode == ThemeMode.DARK
    val accent = if (isDark) accentTheme.primaryDark else accentTheme.primaryLight

    return when (designStyle) {
        UiDesignStyle.MINIMALIST -> if (isDark) {
            RampColors(
                isDark = true, accent = accent, onAccent = Color(0xFF071019),
                accentSoftBg = accent.copy(alpha = 0.15f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFF0C0F15), bgBottom = Color(0xFF080A0F),
                cardBg = Color(0x99141923), cardSelectedBg = Color(0xCC1A2434),
                panelBg = Color(0xEE121620), barBg = Color(0xF510141D),
                border = Color(0x18FFFFFF), textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFF94A3B8), textMuted = Color(0xFF64748B),
                trackInactive = Color(0xFF1F2937)
            )
        } else {
            RampColors(
                isDark = false, accent = accent, onAccent = Color.White,
                accentSoftBg = accent.copy(alpha = 0.12f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFFFAFBFC), bgBottom = Color(0xFFF1F5F9),
                cardBg = Color(0xE6FFFFFF), cardSelectedBg = Color(0xFFEFF6FF),
                panelBg = Color(0xFAFFFFFF), barBg = Color(0xFAFFFFFF),
                border = Color(0x180F172A), textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF475569), textMuted = Color(0xFF64748B),
                trackInactive = Color(0xFFCBD5E1)
            )
        }

        UiDesignStyle.GLASSMORPHISM -> if (isDark) {
            RampColors(
                isDark = true, accent = accent, onAccent = Color(0xFF06101A),
                accentSoftBg = accent.copy(alpha = 0.28f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFF0A142D), bgBottom = Color(0xFF060916),
                cardBg = Color(0x4A1D2E4C), cardSelectedBg = Color(0x74243D63),
                panelBg = Color(0xC8101C33), barBg = Color(0xBA0F1A30),
                border = Color(0x5CFFFFFF), textPrimary = Color.White,
                textSecondary = Color(0xFFC5D8F2), textMuted = Color(0xFF8FA9CC),
                trackInactive = Color(0x4D445E85)
            )
        } else {
            RampColors(
                isDark = false, accent = accent, onAccent = Color.White,
                accentSoftBg = accent.copy(alpha = 0.20f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFFDFECFC), bgBottom = Color(0xFFEDE2FA),
                cardBg = Color(0x88FFFFFF), cardSelectedBg = Color(0xC2FFFFFF),
                panelBg = Color(0xDCF7FBFF), barBg = Color(0xC8FFFFFF),
                border = Color(0xB8FFFFFF), textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF334155), textMuted = Color(0xFF64748B),
                trackInactive = Color(0x6B94A3B8)
            )
        }

        UiDesignStyle.NEO_BRUTALISM -> if (isDark) {
            RampColors(
                isDark = true, accent = accent, onAccent = Color(0xFF0A0A0C),
                accentSoftBg = accent.copy(alpha = 0.30f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFF121217), bgBottom = Color(0xFF121217),
                cardBg = Color(0xFF1D1D26), cardSelectedBg = Color(0xFF282838),
                panelBg = Color(0xFF191922), barBg = Color(0xFF191922),
                border = Color(0xFFFAFAFC), textPrimary = Color(0xFFFFFFFF),
                textSecondary = Color(0xFFD8DCE6), textMuted = Color(0xFFA1A7B5),
                trackInactive = Color(0xFF343445)
            )
        } else {
            RampColors(
                isDark = false, accent = accent, onAccent = Color.White,
                accentSoftBg = accent.copy(alpha = 0.24f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFFF8F2DF), bgBottom = Color(0xFFF8F2DF),
                cardBg = Color(0xFFFFFFFF), cardSelectedBg = Color(0xFFFFF2B8),
                panelBg = Color(0xFFFFFFFF), barBg = Color(0xFFFFFFFF),
                border = Color(0xFF111111), textPrimary = Color(0xFF111111),
                textSecondary = Color(0xFF262626), textMuted = Color(0xFF525252),
                trackInactive = Color(0xFFD6CCB2)
            )
        }

        UiDesignStyle.NEUMORPHISM -> if (isDark) {
            RampColors(
                isDark = true, accent = accent, onAccent = Color(0xFF081018),
                accentSoftBg = accent.copy(alpha = 0.20f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFF1F242E), bgBottom = Color(0xFF1C2029),
                cardBg = Color(0xFF212631), cardSelectedBg = Color(0xFF282F3D),
                panelBg = Color(0xFF222733), barBg = Color(0xFF1F242E),
                border = Color(0x26FFFFFF), textPrimary = Color(0xFFEEF3FA),
                textSecondary = Color(0xFFA2AFC4), textMuted = Color(0xFF75839B),
                trackInactive = Color(0xFF141820)
            )
        } else {
            RampColors(
                isDark = false, accent = accent, onAccent = Color.White,
                accentSoftBg = accent.copy(alpha = 0.16f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFFE6EDF5), bgBottom = Color(0xFFE2EAF3),
                cardBg = Color(0xFFE6EDF5), cardSelectedBg = Color(0xFFD9E5F4),
                panelBg = Color(0xFFE9F0F8), barBg = Color(0xFFE6EDF5),
                border = Color(0xCCFFFFFF), textPrimary = Color(0xFF1E293B),
                textSecondary = Color(0xFF47576E), textMuted = Color(0xFF718199),
                trackInactive = Color(0xFFC5D1E0)
            )
        }

        UiDesignStyle.CLAYMORPHISM -> if (isDark) {
            RampColors(
                isDark = true, accent = accent, onAccent = Color(0xFF071019),
                accentSoftBg = accent.copy(alpha = 0.26f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFF1B1F36), bgBottom = Color(0xFF131629),
                cardBg = Color(0xFF282F4D), cardSelectedBg = Color(0xFF323C63),
                panelBg = Color(0xFF252B47), barBg = Color(0xFF242A45),
                border = Color(0x38FFFFFF), textPrimary = Color(0xFFFDFEFF),
                textSecondary = Color(0xFFB8C4E3), textMuted = Color(0xFF8896BD),
                trackInactive = Color(0xFF171B30)
            )
        } else {
            RampColors(
                isDark = false, accent = accent, onAccent = Color.White,
                accentSoftBg = accent.copy(alpha = 0.18f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFFEEF3FD), bgBottom = Color(0xFFE3ECFA),
                cardBg = Color(0xFFFAFCFF), cardSelectedBg = Color(0xFFEAF2FF),
                panelBg = Color(0xFFFAFCFF), barBg = Color(0xFFFAFCFF),
                border = Color(0xDCFFFFFF), textPrimary = Color(0xFF16203B),
                textSecondary = Color(0xFF47567A), textMuted = Color(0xFF7382A6),
                trackInactive = Color(0xFFCCD6EB)
            )
        }

        UiDesignStyle.EDITORIAL -> if (isDark) {
            RampColors(
                isDark = true, accent = accent, onAccent = Color(0xFF0B0B0D),
                accentSoftBg = accent.copy(alpha = 0.18f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFF0B0B0D), bgBottom = Color(0xFF09090B),
                cardBg = Color(0xFF131317), cardSelectedBg = Color(0xFF1C1B21),
                panelBg = Color(0xFF121216), barBg = Color(0xFF101014),
                border = Color(0x38EFE6D5), textPrimary = Color(0xFFF7F2E7),
                textSecondary = Color(0xFFBEB5A6), textMuted = Color(0xFF857D70),
                trackInactive = Color(0xFF292724)
            )
        } else {
            RampColors(
                isDark = false, accent = accent, onAccent = Color.White,
                accentSoftBg = accent.copy(alpha = 0.14f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFFFBF7EE), bgBottom = Color(0xFFF5EFE1),
                cardBg = Color(0xFFFFFEF9), cardSelectedBg = Color(0xFFF2E9D6),
                panelBg = Color(0xFFFFFEF9), barBg = Color(0xFFFBF7EE),
                border = Color(0x401C1917), textPrimary = Color(0xFF181512),
                textSecondary = Color(0xFF524D47), textMuted = Color(0xFF78716A),
                trackInactive = Color(0xFFD6CEC0)
            )
        }

        UiDesignStyle.RETRO_FUTURISTIC -> if (isDark) {
            RampColors(
                isDark = true, accent = accent, onAccent = Color(0xFF050814),
                accentSoftBg = accent.copy(alpha = 0.25f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFF050716), bgBottom = Color(0xFF0D0622),
                cardBg = Color(0xCC0D132E), cardSelectedBg = Color(0xE816224A),
                panelBg = Color(0xF00B1028), barBg = Color(0xF0070B1E),
                border = accent.copy(alpha = 0.62f), textPrimary = Color(0xFFF0FAFF),
                textSecondary = Color(0xFF9AC2E4), textMuted = Color(0xFF6388B0),
                trackInactive = Color(0xFF1B264B)
            )
        } else {
            RampColors(
                isDark = false, accent = accent, onAccent = Color.White,
                accentSoftBg = accent.copy(alpha = 0.18f), secondaryOrb = accentTheme.secondaryOrb,
                bgTop = Color(0xFFE7F0FA), bgBottom = Color(0xFFEEE5FA),
                cardBg = Color(0xE6F5F9FE), cardSelectedBg = Color(0xFFE0ECFD),
                panelBg = Color(0xF5F3F8FE), barBg = Color(0xF2EEF5FD),
                border = accent.copy(alpha = 0.62f), textPrimary = Color(0xFF0B142B),
                textSecondary = Color(0xFF31466B), textMuted = Color(0xFF5C749B),
                trackInactive = Color(0xFFBCCEE6)
            )
        }
    }
}

/** [ID] CompositionLocal penyedia palet warna aktif ([RampColors]). | [EN] CompositionLocal supplying active [RampColors]. */
val LocalRampColors = compositionLocalOf {
    buildRampColors(ThemeMode.DARK, AccentTheme.CYAN, UiDesignStyle.MINIMALIST)
}

/** [ID] CompositionLocal penyedia gaya desain aktif ([UiDesignStyle]). | [EN] CompositionLocal supplying active [UiDesignStyle]. */
val LocalRampStyle = compositionLocalOf {
    UiDesignStyle.MINIMALIST
}

/**
 * [ID] Menghitung radius sudut (`Dp`) yang disesuaikan dengan [style] aktif dari nilai dasar [base].
 * [EN] Computes the corner radius (`Dp`) adapted to the active [style] from [base].
 */
fun styleCornerDp(style: UiDesignStyle, base: Dp = 14.dp): Dp = when (style) {
    UiDesignStyle.MINIMALIST -> base
    UiDesignStyle.GLASSMORPHISM -> (base + 4.dp).coerceAtMost(24.dp)
    UiDesignStyle.NEO_BRUTALISM -> 4.dp
    UiDesignStyle.NEUMORPHISM -> (base + 4.dp).coerceAtMost(22.dp)
    UiDesignStyle.CLAYMORPHISM -> (base + 10.dp).coerceAtMost(28.dp)
    UiDesignStyle.EDITORIAL -> 3.dp
    UiDesignStyle.RETRO_FUTURISTIC -> 6.dp
}

/** [ID] Mengembalikan [Shape] sudut membulat sesuai [style] aktif. | [EN] Returns a rounded [Shape] matching the active [style]. */
fun styleShape(style: UiDesignStyle, base: Dp = 14.dp): Shape =
    RoundedCornerShape(styleCornerDp(style, base))

/** [ID] Memetakan keluarga huruf (Serif untuk Editorial, Monospace untuk Retro-Futuristic). | [EN] Maps font family (Serif for Editorial, Monospace for Retro-Futuristic). */
fun styleFontFamily(style: UiDesignStyle): FontFamily = when (style) {
    UiDesignStyle.EDITORIAL -> FontFamily.Serif
    UiDesignStyle.RETRO_FUTURISTIC -> FontFamily.Monospace
    else -> FontFamily.Default
}

/**
 * [ID] Menerapkan perlakuan visual autentik untuk seluruh 7 gaya desain UI ([UiDesignStyle])
 * pada kontainer atau kartu (latar, kilau gradien, border, serta bayangan/pendar `drawBehind`).
 * [EN] Applies authentic visual styling for all 7 UI design styles ([UiDesignStyle]) to any
 * container/card (fill, sheen gradients, borders, and `drawBehind` shadows or neon glow).
 */
@Composable
fun Modifier.rampStyledCard(
    baseCorner: Dp = 14.dp,
    selected: Boolean = false,
    elevated: Boolean = false,
    fillOverride: Color? = null
): Modifier {
    val colors = LocalRampColors.current
    val style = LocalRampStyle.current
    val radius = styleCornerDp(style, baseCorner)
    val shape = RoundedCornerShape(radius)
    val fill = fillOverride ?: if (selected) colors.cardSelectedBg else colors.cardBg

    return when (style) {
        // ID: 1. Minimalist — latar bersih dengan border tipis saat dipilih/elevated | EN: 1. Minimalist — clean surface with subtle border when selected/elevated
        UiDesignStyle.MINIMALIST -> {
            this
                .clip(shape)
                .background(if (selected) colors.cardSelectedBg else fill.copy(alpha = if (elevated) 0.92f else 0.65f))
                .then(
                    if (selected || elevated) Modifier.border(1.dp, if (selected) colors.accent.copy(alpha = 0.75f) else colors.border, shape)
                    else Modifier
                )
        }

        // ID: 2. Glassmorphism — kaca buram + kilau diagonal + bingkai gradien bercahaya | EN: 2. Glassmorphism — frosted glass + diagonal sheen + luminous gradient rim
        UiDesignStyle.GLASSMORPHISM -> {
            val topHighlight = if (colors.isDark) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.68f)
            val diagonalSheen = Brush.linearGradient(
                colors = listOf(
                    topHighlight,
                    Color.White.copy(alpha = if (colors.isDark) 0.05f else 0.18f),
                    Color.Transparent,
                    colors.accent.copy(alpha = if (colors.isDark) 0.10f else 0.06f)
                )
            )
            val rimBrush = Brush.linearGradient(
                colors = if (selected) {
                    listOf(colors.accent.copy(alpha = 0.95f), Color.White.copy(alpha = 0.72f), colors.secondaryOrb.copy(alpha = 0.78f))
                } else {
                    listOf(
                        Color.White.copy(alpha = if (colors.isDark) 0.56f else 0.95f),
                        Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.42f),
                        colors.accent.copy(alpha = if (colors.isDark) 0.36f else 0.28f)
                    )
                }
            )
            this
                .clip(shape)
                .background(fill)
                .background(diagonalSheen)
                .border(width = if (selected) 1.6.dp else 1.15.dp, brush = rimBrush, shape = shape)
        }

        // ID: 3. Neo-Brutalism — bayangan offset solid keras + border tebal 2.4dp | EN: 3. Neo-Brutalism — hard solid offset shadow + bold 2.4dp border
        UiDesignStyle.NEO_BRUTALISM -> {
            val shadowColor = if (colors.isDark) colors.accent.copy(alpha = 0.92f) else Color(0xFF111111)
            val borderColor = if (selected) colors.accent else colors.border
            this
                .drawBehind {
                    val off = if (elevated || selected) 4.5.dp.toPx() else 3.5.dp.toPx()
                    val r = radius.toPx()
                    drawRoundRect(
                        color = shadowColor,
                        topLeft = Offset(off, off),
                        size = size,
                        cornerRadius = CornerRadius(r, r)
                    )
                }
                .clip(shape)
                .background(fill)
                .border(2.4.dp, borderColor, shape)
        }

        // ID: 4. Neumorphism — dual-shadow (terang kiri-atas & gelap kanan-bawah) timbul 3D | EN: 4. Neumorphism — dual light/dark shadows for tactile 3D extruded depth
        UiDesignStyle.NEUMORPHISM -> {
            val lightShadow = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.95f)
            val darkShadow = if (colors.isDark) Color.Black.copy(alpha = 0.60f) else Color(0xFF9FB0C7).copy(alpha = 0.72f)
            this
                .drawBehind {
                    val off = if (elevated) 4.5.dp.toPx() else 3.5.dp.toPx()
                    val r = radius.toPx()
                    drawRoundRect(
                        color = darkShadow,
                        topLeft = Offset(off, off),
                        size = size,
                        cornerRadius = CornerRadius(r, r)
                    )
                    drawRoundRect(
                        color = lightShadow,
                        topLeft = Offset(-off * 0.8f, -off * 0.8f),
                        size = size,
                        cornerRadius = CornerRadius(r, r)
                    )
                }
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            if (colors.isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.45f),
                            Color.Transparent,
                            if (colors.isDark) Color.Black.copy(alpha = 0.14f) else Color(0xFF9FB0C7).copy(alpha = 0.14f)
                        )
                    )
                )
                .background(fill.copy(alpha = 0.82f))
                .then(
                    if (selected) Modifier.border(1.5.dp, colors.accent.copy(alpha = 0.85f), shape)
                    else Modifier.border(0.7.dp, lightShadow, shape)
                )
        }

        // ID: 5. Claymorphism — bayangan jatuh lembut + gradien inner-highlight bantal 3D | EN: 5. Claymorphism — soft drop shadow + vertical inner highlight/shade pillow
        UiDesignStyle.CLAYMORPHISM -> {
            val outerDrop = if (colors.isDark) Color(0x99040610) else Color(0x4D7F91BD)
            val innerTop = if (colors.isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.92f)
            val innerBot = if (colors.isDark) Color.Black.copy(alpha = 0.42f) else Color(0x3B7789B5)
            this
                .drawBehind {
                    val r = radius.toPx()
                    drawRoundRect(
                        color = outerDrop,
                        topLeft = Offset(2.dp.toPx(), 6.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(r, r)
                    )
                }
                .clip(shape)
                .background(fill)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(innerTop, Color.Transparent, Color.Transparent, innerBot)
                    )
                )
                .border(
                    width = if (selected) 2.2.dp else 1.5.dp,
                    color = if (selected) colors.accent else innerTop,
                    shape = shape
                )
        }

        // ID: 6. Editorial — sudut tegas dengan garis bingkai tipis ala tata letak cetak | EN: 6. Editorial — crisp corners with fine hairline print-style border
        UiDesignStyle.EDITORIAL -> {
            this
                .clip(shape)
                .background(fill)
                .border(if (selected) 1.6.dp else 0.85.dp, if (selected) colors.accent else colors.border, shape)
        }

        // ID: 7. Retro-Futuristic — pendar neon luar (outer glow) + bingkai cyber-HUD | EN: 7. Retro-Futuristic — outer neon stroke glow + sharp cyber-HUD frame
        UiDesignStyle.RETRO_FUTURISTIC -> {
            val glowColor = if (selected) colors.accent else colors.border
            this
                .drawBehind {
                    val r = radius.toPx()
                    drawRoundRect(
                        color = glowColor.copy(alpha = if (selected) 0.30f else 0.16f),
                        topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
                        size = Size(size.width + 4.dp.toPx(), size.height + 4.dp.toPx()),
                        cornerRadius = CornerRadius(r + 2.dp.toPx(), r + 2.dp.toPx()),
                        style = Stroke(width = 3.2.dp.toPx())
                    )
                }
                .clip(shape)
                .background(fill)
                .border(if (selected) 1.6.dp else 1.05.dp, glowColor, shape)
        }
    }
}

/**
 * [ID] Latar belakang ambient layar penuh yang mengikuti [UiDesignStyle] aktif: orb kaca
 * (Glassmorphism), grid HUD synthwave + horizon glow (Retro-Futuristic), atau pendar lembut (Claymorphism).
 * [EN] Full-screen ambient backdrop matching the active [UiDesignStyle]: luminous glass orbs
 * (Glassmorphism), synthwave HUD grid + horizon glows (Retro-Futuristic), or soft glows (Claymorphism).
 */
@Composable
fun RampStyleBackdrop(modifier: Modifier = Modifier) {
    val colors = LocalRampColors.current
    val style = LocalRampStyle.current

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = listOf(colors.bgTop, colors.bgBottom)))
    ) {
        when (style) {
            UiDesignStyle.GLASSMORPHISM -> {
                // ID: Tiga orb gradien radial agar kartu kaca buram membiaskan warna | EN: Three layered radial orbs so frosted glass cards visibly refract color
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = if (colors.isDark) 0.50f else 0.40f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.14f),
                        radius = size.width * 0.82f
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.14f),
                    radius = size.width * 0.82f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.secondaryOrb.copy(alpha = if (colors.isDark) 0.46f else 0.34f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.44f),
                        radius = size.width * 0.78f
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.44f),
                    radius = size.width * 0.78f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = if (colors.isDark) 0.32f else 0.26f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.24f, size.height * 0.86f),
                        radius = size.width * 0.72f
                    ),
                    center = Offset(size.width * 0.24f, size.height * 0.86f),
                    radius = size.width * 0.72f
                )
            }

            UiDesignStyle.RETRO_FUTURISTIC -> {
                // ID: Grid HUD synthwave 36dp + pendar neon ganda atas/bawah | EN: 36dp synthwave HUD grid + dual top/bottom neon horizon glows
                val gridColor = colors.accent.copy(alpha = if (colors.isDark) 0.10f else 0.11f)
                val step = 36.dp.toPx()
                var x = 0f
                while (x <= size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y <= size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.secondaryOrb.copy(alpha = if (colors.isDark) 0.30f else 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.10f),
                        radius = size.width * 0.88f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.10f),
                    radius = size.width * 0.88f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = if (colors.isDark) 0.20f else 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.92f),
                        radius = size.width * 0.75f
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.92f),
                    radius = size.width * 0.75f
                )
            }

            UiDesignStyle.CLAYMORPHISM -> {
                // ID: Pendar radial halus di sudut diagonal untuk kedalaman 3D | EN: Soft diagonal radial glows accentuating 3D clay card depth
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = if (colors.isDark) 0.20f else 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.82f, size.height * 0.14f),
                        radius = size.width * 0.65f
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.14f),
                    radius = size.width * 0.65f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.secondaryOrb.copy(alpha = if (colors.isDark) 0.16f else 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.84f),
                        radius = size.width * 0.60f
                    ),
                    center = Offset(size.width * 0.16f, size.height * 0.84f),
                    radius = size.width * 0.60f
                )
            }

            else -> Unit
        }
    }
}

/**
 * [ID] Tema akar aplikasi RAMP yang membungkus `MaterialTheme`, menyediakan [LocalRampColors]
 * dan [LocalRampStyle], menganimasikan transisi warna 320 ms, dan menyesuaikan tipografi aktif.
 * [EN] Root RAMP theme wrapping `MaterialTheme`, providing [LocalRampColors] and [LocalRampStyle],
 * smoothly animating color transitions over 320 ms, and applying style-specific typography.
 */
@Composable
fun RampTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentTheme: AccentTheme = AccentTheme.CYAN,
    designStyle: UiDesignStyle = UiDesignStyle.MINIMALIST,
    content: @Composable () -> Unit
) {
    val target = buildRampColors(themeMode, accentTheme, designStyle)
    // ID: Animasi transisi warna halus 320 ms saat tema/gaya berubah | EN: Smooth 320 ms color transition when theme or design style changes
    val animSpec = tween<Color>(durationMillis = 320)

    val accent by animateColorAsState(target.accent, animSpec, label = "accent")
    val onAccent by animateColorAsState(target.onAccent, animSpec, label = "onAccent")
    val accentSoftBg by animateColorAsState(target.accentSoftBg, animSpec, label = "accentSoftBg")
    val secondaryOrb by animateColorAsState(target.secondaryOrb, animSpec, label = "secondaryOrb")
    val bgTop by animateColorAsState(target.bgTop, animSpec, label = "bgTop")
    val bgBottom by animateColorAsState(target.bgBottom, animSpec, label = "bgBottom")
    val cardBg by animateColorAsState(target.cardBg, animSpec, label = "cardBg")
    val cardSelectedBg by animateColorAsState(target.cardSelectedBg, animSpec, label = "cardSelectedBg")
    val panelBg by animateColorAsState(target.panelBg, animSpec, label = "panelBg")
    val barBg by animateColorAsState(target.barBg, animSpec, label = "barBg")
    val border by animateColorAsState(target.border, animSpec, label = "border")
    val textPrimary by animateColorAsState(target.textPrimary, animSpec, label = "textPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, animSpec, label = "textSecondary")
    val textMuted by animateColorAsState(target.textMuted, animSpec, label = "textMuted")
    val trackInactive by animateColorAsState(target.trackInactive, animSpec, label = "trackInactive")

    val rampColors = RampColors(
        isDark = target.isDark,
        accent = accent,
        onAccent = onAccent,
        accentSoftBg = accentSoftBg,
        secondaryOrb = secondaryOrb,
        bgTop = bgTop,
        bgBottom = bgBottom,
        cardBg = cardBg,
        cardSelectedBg = cardSelectedBg,
        panelBg = panelBg,
        barBg = barBg,
        border = border,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        trackInactive = trackInactive
    )

    // ID: Terapkan keluarga font gaya aktif ke seluruh skala tipografi | EN: Apply active style's font family across the Material typography scale
    val fontFamily = styleFontFamily(designStyle)
    val baseTypo = Typography()
    val customTypo = Typography(
        displayLarge = baseTypo.displayLarge.copy(fontFamily = fontFamily),
        headlineLarge = baseTypo.headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = baseTypo.headlineMedium.copy(fontFamily = fontFamily),
        titleLarge = baseTypo.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = baseTypo.titleMedium.copy(fontFamily = fontFamily),
        bodyLarge = baseTypo.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = baseTypo.bodyMedium.copy(fontFamily = fontFamily),
        labelLarge = baseTypo.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = baseTypo.labelMedium.copy(fontFamily = fontFamily)
    )

    val scheme = if (rampColors.isDark) {
        darkColorScheme(
            primary = rampColors.accent,
            background = rampColors.bgBottom,
            surface = rampColors.panelBg
        )
    } else {
        lightColorScheme(
            primary = rampColors.accent,
            background = rampColors.bgBottom,
            surface = rampColors.panelBg
        )
    }

    // ID: Sediakan token warna & gaya desain ke subtree Composable | EN: Provide color tokens & design style to the Composable subtree
    CompositionLocalProvider(
        LocalRampColors provides rampColors,
        LocalRampStyle provides designStyle
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = customTypo,
            content = content
        )
    }
}
