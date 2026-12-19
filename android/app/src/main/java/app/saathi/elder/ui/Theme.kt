package app.saathi.elder.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Colours from the "Saathi: five green and black GUI concepts" mockups. */
object SaathiColors {
    val Bg = Color(0xFF040605)
    val Surface = Color(0xFF0B120E)
    val Surface2 = Color(0xFF111B15)
    val Border = Color(0xFF1E2D24)
    val Border2 = Color(0xFF2B4435)
    val Green = Color(0xFF39E58C)
    val GreenMid = Color(0xFF2E8F57)
    val GreenDeep = Color(0xFF0F2A1B)
    val GreenLine = Color(0xFF1F5A38)
    val InkOnGreen = Color(0xFF04100A)
    val Muted = Color(0xFF93AB9C)
    val Text = Color(0xFFE9F5EE)
    val Amber = Color(0xFFF2B544)
    val AmberBg = Color(0xFF2A2008)
    val AmberLine = Color(0xFF6B5114)
    val InkOnAmber = Color(0xFF1A1203)
}

/** Elder screens: body text at least 18 sp, tap targets at least 56 dp. */
private val SaathiTypography = Typography(
    bodyLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    labelLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun SaathiTheme(content: @Composable () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val unused = isSystemInDarkTheme() // always dark: the design is green on black
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = SaathiColors.Bg,
            surface = SaathiColors.Surface,
            primary = SaathiColors.Green,
            onPrimary = SaathiColors.InkOnGreen,
            onBackground = SaathiColors.Text,
            onSurface = SaathiColors.Text,
            outline = SaathiColors.Border2,
        ),
        typography = SaathiTypography,
        content = content,
    )
}
