package com.epannxd.animein.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.epannxd.animein.domain.model.AppThemeMode
import com.example.R

val PlayfairDisplayFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display, FontWeight.Bold)
)

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val BangersComicFamily = FontFamily(
    Font(R.font.bangers, FontWeight.Normal)
)

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

@Immutable
data class AnimeInTokens(
    val themeMode: AppThemeMode,
    val backgroundBase: Color,
    val backgroundSecondary: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentHighlight: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val warmShadow: Color,
    val neutralShadow: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val cardRadius: Dp,
    val chipRadius: Dp,
    val borderWidth: Dp,
    val useHardComicShadow: Boolean,
    val useHalftonePattern: Boolean,
    val useLiquidMesh: Boolean,
    val grainAlpha: Float,
    val displayFont: FontFamily,
    val bodyFont: FontFamily
)

val VintageGlassTokens = AnimeInTokens(
    themeMode = AppThemeMode.VINTAGE_GLASS,
    backgroundBase = Color(0xFFF4EBD9),
    backgroundSecondary = Color(0xFFEDE0C8),
    inkPrimary = Color(0xFF2B2118),
    inkSecondary = Color(0xFF5D4D3D),
    accentPrimary = Color(0xFFB5542D),
    accentSecondary = Color(0xFF7A8B6F),
    accentHighlight = Color(0xFFC9A227),
    glassSurface = Color(0x59FFF8EB), // rgba(255,248,235,0.35)
    glassBorder = Color(0x80FFFFFF),  // rgba(255,255,255,0.5)
    warmShadow = Color(0x2E7C4D2B),
    neutralShadow = Color(0x1A1C1611),
    shimmerBase = Color(0xFFE7D7BA),
    shimmerHighlight = Color(0xFFF3DFA2), // Krem ke gold
    cardRadius = 24.dp,
    chipRadius = 12.dp,
    borderWidth = 1.dp,
    useHardComicShadow = false,
    useHalftonePattern = false,
    useLiquidMesh = false,
    grainAlpha = 0.055f,
    displayFont = PlayfairDisplayFamily,
    bodyFont = PlusJakartaSansFamily
)

val LiquidGlassTokens = AnimeInTokens(
    themeMode = AppThemeMode.LIQUID_GLASS,
    backgroundBase = Color(0xFFE3F4F6),
    backgroundSecondary = Color(0xFFCEEAF0),
    inkPrimary = Color(0xFF0E2631),
    inkSecondary = Color(0xFF345664),
    accentPrimary = Color(0xFF0E7C86),
    accentSecondary = Color(0xFF2A9D8F),
    accentHighlight = Color(0xFF3B82F6),
    glassSurface = Color(0x66F0FCFF),
    glassBorder = Color(0xB3FFFFFF),
    warmShadow = Color(0x260E7C86),
    neutralShadow = Color(0x1F0B222C),
    shimmerBase = Color(0xFFCAE9EE),
    shimmerHighlight = Color(0xFFFFFFFF),
    cardRadius = 26.dp,
    chipRadius = 14.dp,
    borderWidth = 1.2.dp,
    useHardComicShadow = false,
    useHalftonePattern = false,
    useLiquidMesh = true,
    grainAlpha = 0.025f,
    displayFont = SpaceGroteskFamily,
    bodyFont = PlusJakartaSansFamily
)

val ComicStyleTokens = AnimeInTokens(
    themeMode = AppThemeMode.COMIC_STYLE,
    backgroundBase = Color(0xFFFFF8DC),
    backgroundSecondary = Color(0xFFFFEEAA),
    inkPrimary = Color(0xFF111111),
    inkSecondary = Color(0xFF333333),
    accentPrimary = Color(0xFFE53935),
    accentSecondary = Color(0xFF1E88E5),
    accentHighlight = Color(0xFFFDD835),
    glassSurface = Color(0xF5FFFFFF),
    glassBorder = Color(0xFF111111),
    warmShadow = Color(0xFF111111),
    neutralShadow = Color(0xFF111111),
    shimmerBase = Color(0xFFFFE57F),
    shimmerHighlight = Color(0xFFFFF9C4),
    cardRadius = 18.dp,
    chipRadius = 10.dp,
    borderWidth = 3.dp,
    useHardComicShadow = true,
    useHalftonePattern = true,
    useLiquidMesh = false,
    grainAlpha = 0.03f,
    displayFont = BangersComicFamily,
    bodyFont = PlusJakartaSansFamily
)

val MonoInkTokens = AnimeInTokens(
    themeMode = AppThemeMode.MONO_INK,
    backgroundBase = Color(0xFFF8F7F4),
    backgroundSecondary = Color(0xFFECEAE4),
    inkPrimary = Color(0xFF121212),
    inkSecondary = Color(0xFF555555),
    accentPrimary = Color(0xFFB5542D), // Satu aksen tajam ala stempel manga
    accentSecondary = Color(0xFF2B2B2B),
    accentHighlight = Color(0xFF121212),
    glassSurface = Color(0xCCFFFFFF),
    glassBorder = Color(0xFF1A1A1A),
    warmShadow = Color(0x1F000000),
    neutralShadow = Color(0x14000000),
    shimmerBase = Color(0xFFE2E0DA),
    shimmerHighlight = Color(0xFFF9F8F5),
    cardRadius = 20.dp,
    chipRadius = 12.dp,
    borderWidth = 1.dp,
    useHardComicShadow = false,
    useHalftonePattern = false,
    useLiquidMesh = false,
    grainAlpha = 0.045f,
    displayFont = PlayfairDisplayFamily,
    bodyFont = SpaceGroteskFamily
)

fun tokensFor(mode: AppThemeMode): AnimeInTokens = when (mode) {
    AppThemeMode.VINTAGE_GLASS -> VintageGlassTokens
    AppThemeMode.LIQUID_GLASS -> LiquidGlassTokens
    AppThemeMode.COMIC_STYLE -> ComicStyleTokens
    AppThemeMode.MONO_INK -> MonoInkTokens
}

val LocalAnimeInTokens = staticCompositionLocalOf { VintageGlassTokens }
