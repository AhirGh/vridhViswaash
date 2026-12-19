package app.saathi.elder.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Saathi Glass v2 palette (ui-ux-pro-max):
 * L0 sunlit mint-emerald atmospheric mesh, L1–L2 frosted translucent white glass with specular rims,
 * high-contrast forest ink (6.9:1+ emerald on white), warm amber caution, and crimson SOS.
 */
object SaathiColors {
    // L0 Atmospheric canvas gradient stops & ambient refraction light pools
    val Bg = Color(0xFFF6FBF8)
    val BgMid = Color(0xFFEBF5EF)
    val BgBottom = Color(0xFFE0EFE7)
    val OrbEmerald = Color(0xFF14B881)
    val OrbMint = Color(0xFF64DFAC)
    val OrbTeal = Color(0xFF0E9F6E)
    val OrbWarm = Color(0xFFFFF4D2)

    // L1–L3 Frosted glass card fills, luminous rims & emerald-tinted shadows
    val Surface = Color(0xFFFFFFFF)
    val Surface2 = Color(0xFFF2F9F5)
    val GlassTop = Color(0xEBFFFFFF)
    val GlassBottom = Color(0xCCF0FAF5)
    val GlassEdge = Color(0x21105038)
    val TopBarBg = Color(0xCCF6FBF8)
    val Border = Color(0xFFCDE0D6)
    val Border2 = Color(0xFFAEC8BB)
    val Shadow = Color(0x2E06442F)
    val ShadowSoft = Color(0x1806442F)
    val Scrim = Color(0x7A0F2B23)

    // Primary emerald & mint system (#086747 = 6.9:1 on #FFFFFF)
    val Green = Color(0xFF086747)
    val GreenDark = Color(0xFF054932)
    val GreenMid = Color(0xFF10A174)
    val GreenBright = Color(0xFF19C28D)
    val GreenOrbBottom = Color(0xFF055A3E)
    val GreenDeep = Color(0xFFDDF3E8)
    val GreenLine = Color(0xFFB8DCC9)
    val MintBg = Color(0xFFEEF8F3)
    val MintTrack = Color(0xFFD6E7DE)
    val PillOff = Color(0xFF94ABA0)
    val PillMutedBg = Color(0xFFEAF6F0)
    val InkOnGreen = Color(0xFFFFFFFF)

    // High-contrast ink (Muted >6.8:1, Subtle >4.7:1 on white glass)
    val Text = Color(0xFF0F2B23)
    val Muted = Color(0xFF3E5A50)
    val Subtle = Color(0xFF5B756B)

    // Caution / due (warm amber on cream, >7.2:1)
    val Amber = Color(0xFF6F4112)
    val AmberAccent = Color(0xFFCC8419)
    val AmberBg = Color(0xFFFFF4E2)
    val AmberCardBg = Color(0xFFFFFAF0)
    val AmberBadgeBg = Color(0xFFFFE9C8)
    val AmberLine = Color(0xFFE0BC86)
    val AmberBorderSoft = Color(0xFFEDD7B4)
    val InkOnAmber = Color(0xFFFFFFFF)

    // Urgent / SOS / error (crimson on soft blush, >6.6:1)
    val Red = Color(0xFFA81F18)
    val SosFill = Color(0xFFC62828)
    val SosFillTop = Color(0xFFD93832)
    val SosBorder = Color(0xFF8C1B15)
    val RedBg = Color(0xFFFFF1EF)
    val RedOverBg = Color(0xFFFFF6F4)
    val RedBadgeBg = Color(0xFFFFE2DF)
    val RedLine = Color(0xFFE5A7A1)
    val RedOverLine = Color(0xFFD9A39F)
}

object SaathiShapes {
    val Pill = RoundedCornerShape(50)
    val Hero = RoundedCornerShape(40.dp)
    val Sheet = RoundedCornerShape(28.dp)
    val Card = RoundedCornerShape(24.dp)
    val Small = RoundedCornerShape(16.dp)
    val Chip = RoundedCornerShape(12.dp)
}

val SaathiFont: FontFamily = FontFamily.SansSerif

/** Elder screens: minimum 14 sp everywhere, comfortable 16–20 sp body, tap targets at least 48–56 dp. */
private val SaathiTypography = Typography(
    displayMedium = TextStyle(fontFamily = SaathiFont, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontFamily = SaathiFont, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontFamily = SaathiFont, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontFamily = SaathiFont, fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = SaathiFont, fontSize = 16.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontFamily = SaathiFont, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = SaathiFont, fontSize = 17.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontFamily = SaathiFont, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun SaathiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            background = SaathiColors.Bg,
            surface = SaathiColors.Surface,
            surfaceVariant = SaathiColors.Surface2,
            primary = SaathiColors.Green,
            onPrimary = SaathiColors.InkOnGreen,
            secondary = SaathiColors.GreenMid,
            onSecondary = SaathiColors.InkOnGreen,
            onBackground = SaathiColors.Text,
            onSurface = SaathiColors.Text,
            onSurfaceVariant = SaathiColors.Muted,
            outline = SaathiColors.Border2,
            error = SaathiColors.Red,
            onError = Color.White,
        ),
        typography = SaathiTypography,
        content = content,
    )
}
