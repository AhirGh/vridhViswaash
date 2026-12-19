package app.saathi.elder.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The Saathi palette: green on near-black. Unchanged by the redesign. */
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

/** Shapes mean something: pills are for buttons, 20 dp for the yes card, 12 dp for small marks. */
object SaathiShapes {
    val Pill = RoundedCornerShape(50)
    val Card = RoundedCornerShape(20.dp)
    val Small = RoundedCornerShape(12.dp)
}

/**
 * One place to change the typeface. The design calls for Atkinson Hyperlegible (made for low vision):
 * add atkinson_regular.ttf and atkinson_bold.ttf to res/font and point this at them. Until then the phone's own font is used,
 * which also covers Bangla and Hindi.
 */
val SaathiFont: FontFamily = FontFamily.SansSerif

/** Elder screens: nothing below 14 sp, body 18 to 20 sp, tap targets at least 56 dp. */
private val SaathiTypography = Typography(
    displayMedium = TextStyle(fontFamily = SaathiFont, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontFamily = SaathiFont, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontFamily = SaathiFont, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontFamily = SaathiFont, fontSize = 20.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontFamily = SaathiFont, fontSize = 18.sp, lineHeight = 26.sp),
    bodySmall = TextStyle(fontFamily = SaathiFont, fontSize = 15.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontFamily = SaathiFont, fontSize = 18.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontFamily = SaathiFont, fontSize = 15.sp),
)

@Composable
fun SaathiTheme(content: @Composable () -> Unit) {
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
