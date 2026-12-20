package app.saathi.elder.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.data.Lang
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Full-screen L0 atmospheric mint-to-emerald mesh canvas with 4 refraction light pools. */
@Composable
fun SaathiGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    0.0f to SaathiColors.Bg,
                    0.52f to SaathiColors.BgMid,
                    1.0f to SaathiColors.BgBottom,
                    start = Offset(0f, 0f),
                    end = Offset(400f, 1800f),
                ),
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Top-right vivid emerald refraction orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SaathiColors.OrbEmerald.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(w * 0.94f, h * 0.07f),
                    radius = w * 0.72f,
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.94f, h * 0.07f),
            )
            // Mid-left bright mint refraction orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SaathiColors.OrbMint.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(w * 0.02f, h * 0.40f),
                    radius = w * 0.68f,
                ),
                radius = w * 0.68f,
                center = Offset(w * 0.02f, h * 0.40f),
            )
            // Bottom-right deep teal orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SaathiColors.OrbTeal.copy(alpha = 0.26f), Color.Transparent),
                    center = Offset(w * 0.85f, h * 0.92f),
                    radius = w * 0.74f,
                ),
                radius = w * 0.74f,
                center = Offset(w * 0.85f, h * 0.92f),
            )
            // Bottom-left sunlit warm cream light pool (gives warmth behind dock & SOS)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SaathiColors.OrbWarm.copy(alpha = 0.56f), Color.Transparent),
                    center = Offset(w * 0.20f, h * 0.84f),
                    radius = w * 0.52f,
                ),
                radius = w * 0.52f,
                center = Offset(w * 0.20f, h * 0.84f),
            )
        }
        content()
    }
}

/** Draws a crisp specular top sheen & faint bottom emerald contact line inside frosted glass cards. */
private fun Modifier.specularRim(
    topAlpha: Float = 0.88f,
    bottomTint: Color = Color(0x14086747),
): Modifier = drawWithContent {
    drawContent()
    val stroke = 1.2.dp.toPx()
    val inset = stroke * 0.8f
    val padX = size.width.coerceAtMost(24.dp.toPx()) * 0.65f
    // Luminous specular top highlight
    drawLine(
        brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.18f to Color.White.copy(alpha = topAlpha),
            0.82f to Color.White.copy(alpha = topAlpha),
            1f to Color.Transparent,
        ),
        start = Offset(padX, inset),
        end = Offset(size.width - padX, inset),
        strokeWidth = stroke,
    )
    // Subtle inner bottom contact shade for physical glass thickness
    drawLine(
        brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.22f to bottomTint,
            0.78f to bottomTint,
            1f to Color.Transparent,
        ),
        start = Offset(padX, size.height - inset),
        end = Offset(size.width - padX, size.height - inset),
        strokeWidth = stroke,
    )
}

/** L1/L2 frosted glass card with diagonal translucency, specular top rim, and emerald-tinted depth shadow. */
fun Modifier.saathiGlassCard(
    shape: Shape = SaathiShapes.Card,
    elevation: Dp = 12.dp,
    borderColor: Color = SaathiColors.GlassEdge,
    topAlpha: Float = 0.86f,
    bottomAlpha: Float = 0.72f,
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = SaathiColors.ShadowSoft,
        spotColor = SaathiColors.Shadow,
    )
    .clip(shape)
    .background(
        Brush.linearGradient(
            0f to Color.White.copy(alpha = topAlpha),
            1f to Color(0xFFF0FAF5).copy(alpha = bottomAlpha),
            start = Offset(0f, 0f),
            end = Offset(500f, 700f),
        ),
    )
    .specularRim(topAlpha = 0.92f)
    .border(
        width = 1.dp,
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.98f), borderColor)),
        shape = shape,
    )

/** Mint-tinted confirmation / healthy status glass card. */
fun Modifier.saathiMintCard(
    shape: Shape = SaathiShapes.Card,
    elevation: Dp = 10.dp,
): Modifier = this
    .shadow(elevation, shape, ambientColor = SaathiColors.ShadowSoft, spotColor = SaathiColors.Shadow)
    .clip(shape)
    .background(
        Brush.linearGradient(
            listOf(SaathiColors.MintBg.copy(alpha = 0.94f), SaathiColors.GreenDeep.copy(alpha = 0.84f)),
        ),
    )
    .specularRim(topAlpha = 0.85f)
    .border(1.dp, SaathiColors.GreenLine, shape)

/** Warm amber caution glass card (due alarms, medium-confidence OCR). */
fun Modifier.saathiCautionCard(
    shape: Shape = SaathiShapes.Card,
    elevation: Dp = 10.dp,
): Modifier = this
    .shadow(elevation, shape, ambientColor = Color(0x1E6F4112), spotColor = Color(0x2B6F4112))
    .clip(shape)
    .background(
        Brush.linearGradient(
            listOf(SaathiColors.AmberCardBg.copy(alpha = 0.94f), Color(0xFFFFEFD4).copy(alpha = 0.84f)),
        ),
    )
    .specularRim(topAlpha = 0.86f, bottomTint = Color(0x186F4112))
    .border(1.5.dp, SaathiColors.AmberLine, shape)

/** Rose-crimson urgent glass card (overdue doses, critical low stock). */
fun Modifier.saathiUrgentCard(
    shape: Shape = SaathiShapes.Card,
    elevation: Dp = 10.dp,
): Modifier = this
    .shadow(elevation, shape, ambientColor = Color(0x20A81F18), spotColor = Color(0x2CA81F18))
    .clip(shape)
    .background(
        Brush.linearGradient(
            listOf(SaathiColors.RedOverBg.copy(alpha = 0.95f), Color(0xFFFFE9E5).copy(alpha = 0.86f)),
        ),
    )
    .specularRim(topAlpha = 0.86f, bottomTint = Color(0x18A81F18))
    .border(1.5.dp, SaathiColors.RedLine, shape)

/**
 * Persistent global top navigation bar anchored at the top across all windows:
 * shows Saathi logo + app name + active window/connection info on the left,
 * and the top-right User Profile & Navigation Hub button on the right.
 */
@Composable
fun SaathiGlobalNavBar(
    windowLabel: String,
    infoLine: String,
    online: Boolean,
    profileActive: Boolean,
    canReturnHome: Boolean,
    showUserIcon: Boolean = true,
    onLogoClick: () -> Unit,
    onUserIconClick: () -> Unit,
    userIconDescription: String = "Open profile and app navigation",
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF6FFFFFF), Color(0xEAF2FAF5)),
                ),
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .then(if (canReturnHome) Modifier.clickable(onClick = onLogoClick) else Modifier)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SaathiLogo(36.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text(
                            "Saathi",
                            color = SaathiColors.Text,
                            fontSize = 19.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            windowLabel,
                            color = SaathiColors.GreenDark,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(SaathiShapes.Pill)
                                .background(SaathiColors.GreenDeep)
                                .border(1.dp, SaathiColors.GreenLine, SaathiShapes.Pill)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (online) SaathiColors.GreenMid else SaathiColors.AmberAccent),
                        )
                        Text(
                            infoLine,
                            color = SaathiColors.Muted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (showUserIcon) {
                Spacer(Modifier.width(8.dp))

                // Top-right User Profile & Navigation Hub Icon Button (min 48.dp tap target)
                Box(
                    Modifier
                        .size(48.dp)
                        .shadow(
                            elevation = if (profileActive) 10.dp else 6.dp,
                            shape = CircleShape,
                            ambientColor = SaathiColors.ShadowSoft,
                            spotColor = SaathiColors.Shadow,
                        )
                        .clip(CircleShape)
                        .background(if (profileActive) SaathiColors.GreenDeep else Color.White)
                        .border(
                            width = if (profileActive) 2.2.dp else 1.2.dp,
                            color = if (profileActive) SaathiColors.Green else SaathiColors.GreenLine,
                            shape = CircleShape,
                        )
                        .clickable(onClick = onUserIconClick)
                        .semantics { contentDescription = userIconDescription; role = Role.Button },
                    contentAlignment = Alignment.Center,
                ) {
                    SaathiSlotImage(
                        slot = AppImageSlot.USER_AVATAR,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        contentDescription = userIconDescription,
                        fallback = {
                            Icon(
                                Icons.Outlined.Person,
                                contentDescription = null,
                                tint = SaathiColors.GreenDark,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                    )
                }
            }
        }
        Hairline(Modifier.background(SaathiColors.GlassEdge))
    }
}

/** Compact contextual page subheader strip displayed below SaathiGlobalNavBar when a screen has actions or a subtitle. */
@Composable
fun SaathiTopBar(
    title: String,
    subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(SaathiColors.TopBarBg.copy(alpha = 0.64f)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    title,
                    color = SaathiColors.Text,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        color = SaathiColors.Muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                trailing()
            }
        }
        Hairline(Modifier.background(SaathiColors.GlassEdge.copy(alpha = 0.45f)))
    }
}

/** Floating 4-tab glass dock (Home, Medicines, People, Settings). */
@Composable
fun SaathiTabBar(
    current: AppViewModel.Screen,
    lang: Lang,
    modifier: Modifier = Modifier,
    onSelect: (AppViewModel.Screen) -> Unit,
) {
    val tabs = listOf(
        Triple(AppViewModel.Screen.HOME, S.TAB_HOME.text(lang), Icons.Outlined.Home),
        Triple(AppViewModel.Screen.MEDICINES, S.TAB_MEDS.text(lang), Icons.Outlined.Medication),
        Triple(AppViewModel.Screen.PEOPLE, S.TAB_PEOPLE.text(lang), Icons.Outlined.People),
        Triple(AppViewModel.Screen.SETTINGS, S.TAB_SETTINGS.text(lang), Icons.Outlined.Settings),
    )
    Box(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .saathiGlassCard(
                    shape = SaathiShapes.Sheet,
                    elevation = 18.dp,
                    topAlpha = 0.90f,
                    bottomAlpha = 0.80f,
                )
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEach { (screen, label, icon) ->
                val selected = current == screen
                val fg by animateColorAsState(
                    targetValue = if (selected) Color.White else SaathiColors.Muted,
                    label = "tabFg",
                )
                val tabMod = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .then(
                        if (selected) {
                            Modifier
                                .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x45086747), spotColor = Color(0x60086747))
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF0E8F66), Color(0xFF06573C)),
                                    ),
                                )
                                .specularRim(topAlpha = 0.34f, bottomTint = Color(0x28000000))
                        } else {
                            Modifier.clip(RoundedCornerShape(22.dp))
                        },
                    )
                    .clickable { onSelect(screen) }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .semantics { contentDescription = label; role = Role.Tab }
                Column(
                    tabMod,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        label,
                        color = fg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Primary emerald gradient pill button with inner specular top sheen (at least 56 dp tall). */
@Composable
fun BigButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    shape: Shape = RoundedCornerShape(18.dp),
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 56.dp)
            .then(
                if (enabled) Modifier.shadow(10.dp, shape, ambientColor = Color(0x36086747), spotColor = Color(0x52086747))
                else Modifier,
            ),
        shape = shape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (enabled) Color.Transparent else SaathiColors.MintTrack,
            contentColor = SaathiColors.InkOnGreen,
            disabledContainerColor = SaathiColors.MintTrack,
            disabledContentColor = SaathiColors.Subtle,
        ),
    ) {
        val bgMod = if (enabled) {
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(Brush.verticalGradient(listOf(SaathiColors.GreenMid, SaathiColors.Green)))
                .specularRim(topAlpha = 0.34f, bottomTint = Color(0x28000000))
        } else {
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        }
        Row(
            bgMod.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Soft translucent white glass pill button with emerald border and ink. */
@Composable
fun OutlineBigButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    shape: Shape = RoundedCornerShape(18.dp),
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 56.dp)
            .then(
                if (enabled) Modifier.shadow(4.dp, shape, ambientColor = SaathiColors.ShadowSoft, spotColor = SaathiColors.ShadowSoft)
                else Modifier,
            ),
        shape = shape,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        border = BorderStroke(1.dp, if (enabled) SaathiColors.GlassEdge else SaathiColors.MintTrack),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White.copy(alpha = 0.88f),
            contentColor = SaathiColors.GreenDark,
            disabledContainerColor = SaathiColors.Surface2,
            disabledContentColor = SaathiColors.Subtle,
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Crimson gradient danger button with top specular sheen. */
@Composable
fun DangerBigButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    shape: Shape = RoundedCornerShape(18.dp),
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 56.dp)
            .then(
                if (enabled) Modifier.shadow(10.dp, shape, ambientColor = Color(0x38A81F18), spotColor = Color(0x52A81F18))
                else Modifier,
            ),
        shape = shape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (enabled) Color.Transparent else SaathiColors.RedBadgeBg,
            contentColor = Color.White,
            disabledContainerColor = SaathiColors.RedBadgeBg,
            disabledContentColor = SaathiColors.Red,
        ),
    ) {
        val bgMod = if (enabled) {
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(Brush.verticalGradient(listOf(SaathiColors.SosFillTop, SaathiColors.Red)))
                .specularRim(topAlpha = 0.30f, bottomTint = Color(0x28000000))
        } else {
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        }
        Row(
            bgMod.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ButtonRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** Round glass icon button (close, back). 48 dp minimum target with TalkBack description. */
@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .saathiGlassCard(shape = CircleShape, elevation = 6.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = SaathiColors.Text, modifier = Modifier.size(22.dp))
    }
}

/** Compact pill button used in headers (e.g., Scan in Medicines, Rx Form). */
@Composable
fun HeaderPillButton(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .heightIn(min = 48.dp)
            .saathiGlassCard(shape = SaathiShapes.Pill, elevation = 6.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics { role = Role.Button },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = SaathiColors.GreenDark, modifier = Modifier.size(20.dp))
        Text(text, color = SaathiColors.GreenDark, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = SaathiColors.Muted, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = modifier)
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(SaathiColors.Border))
}

/** The Saathi mark: deep emerald ring with bright center dot. */
@Composable
fun SaathiMark(size: Dp = 24.dp) {
    Box(
        Modifier
            .size(size)
            .border(2.5.dp, SaathiColors.Green, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size * 0.38f)
                .clip(CircleShape)
                .background(SaathiColors.GreenMid),
        )
    }
}

/** Saathi brand logo loaded from `<repo>/app_images/` with vector fallback. */
@Composable
fun SaathiLogo(size: Dp = 32.dp) {
    SaathiSlotImage(
        slot = AppImageSlot.LOGO,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, SaathiColors.GreenLine, CircleShape),
        contentDescription = "Saathi logo",
        fallback = { SaathiMark(size) },
    )
}

@Composable
fun Wordmark() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SaathiLogo(30.dp)
        Text("Saathi", color = SaathiColors.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
    }
}

/** True unless the person turned animations off on the phone. */
@Composable
fun motionAllowed(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
}

/**
 * Raised white halo + vertical emerald gradient orb with mic icon or live 5-bar waveform.
 * Matches .halo / .mic (Home) and .orb (Live / Interrupted) from design/saathi-glass/index.html.
 */
@Composable
fun SaathiVoiceOrb(
    haloSize: Dp,
    orbSize: Dp,
    active: Boolean,
    speaking: Boolean = false,
    disabled: Boolean = false,
    description: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val animate = active && motionAllowed()
    val transition = rememberInfiniteTransition(label = "orb")
    val breathing by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    val orbBrush = if (disabled) {
        Brush.verticalGradient(listOf(Color(0xFFB5C7BE), Color(0xFF8FA49A)))
    } else {
        Brush.linearGradient(
            0f to SaathiColors.GreenBright,
            0.46f to SaathiColors.GreenMid,
            1f to SaathiColors.GreenOrbBottom,
        )
    }

    // Outer faint emerald aura ring matching .halo box-shadow in Glass v2
    val outerClick = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    Box(
        modifier = outerClick
            .size(haloSize + 16.dp)
            .scale(if (animate && !speaking) breathing else 1f)
            .clip(CircleShape)
            .background(if (disabled) Color.Transparent else Color(0x1819C28D))
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(haloSize)
                .shadow(
                    elevation = if (disabled) 4.dp else 18.dp,
                    shape = CircleShape,
                    ambientColor = Color(0x2E06442F),
                    spotColor = Color(0x4A086747),
                )
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFAFFFFFF), Color(0xE0EBF8F1))))
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(orbSize)
                    .shadow(
                        elevation = if (disabled) 2.dp else 12.dp,
                        shape = CircleShape,
                        ambientColor = Color(0x38086747),
                        spotColor = Color(0x66086747),
                    )
                    .clip(CircleShape)
                    .background(orbBrush)
                    .drawWithContent {
                        drawContent()
                        if (!disabled) {
                            // Subtle top specular highlight arc
                            drawArc(
                                color = Color.White.copy(alpha = 0.36f),
                                startAngle = 210f,
                                sweepAngle = 120f,
                                useCenter = false,
                                topLeft = Offset(size.width * 0.14f, size.height * 0.08f),
                                size = Size(size.width * 0.72f, size.height * 0.56f),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (speaking && !disabled) {
                    EqualizerBars(animate = motionAllowed())
                } else {
                    Icon(
                        Icons.Outlined.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(orbSize * 0.44f),
                    )
                }
            }
        }
    }
}

/** 5-bar animated audio equalizer matching .wave in index.html. */
@Composable
private fun EqualizerBars(animate: Boolean) {
    val transition = rememberInfiniteTransition(label = "eq")
    val delays = listOf(0, 180, 380, 560, 100)
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(42.dp),
    ) {
        delays.forEachIndexed { idx, delayMs ->
            val h by transition.animateFloat(
                initialValue = 12f,
                targetValue = 38f,
                animationSpec = infiniteRepeatable(
                    animation = tween(900, delayMillis = delayMs, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar$idx",
            )
            Box(
                Modifier
                    .width(5.dp)
                    .height(if (animate) h.dp else 22.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White),
            )
        }
    }
}

/** Status badge pill with colored status dot (.pill in index.html). */
@Composable
fun SaathiStatusPill(text: String, active: Boolean) {
    Row(
        Modifier
            .clip(RoundedCornerShape(17.dp))
            .background(SaathiColors.PillMutedBg)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (active) Color(0xFF217653) else Color(0xFF8DA398)),
        )
        Text(text, color = SaathiColors.GreenDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

/** Smooth pill switch matching .switch in index.html. */
@Composable
fun SaathiSwitch(checked: Boolean, label: String, onToggle: () -> Unit) {
    val bg by animateColorAsState(if (checked) SaathiColors.Green else SaathiColors.PillOff, label = "swBg")
    val offset by animateDpAsState(if (checked) 25.dp else 3.dp, label = "swThumb")
    Box(
        Modifier
            .size(width = 52.dp, height = 30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(bg)
            .clickable(onClick = onToggle)
            .semantics { contentDescription = label; role = Role.Switch },
    ) {
        Box(
            Modifier
                .offset(x = offset, y = 3.dp)
                .size(24.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/** Modal bottom sheet matching .scrim + .sheet in index.html. */
@Composable
fun SaathiBottomSheet(
    onDismiss: () -> Unit,
    dismissOnBackdrop: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(SaathiColors.Scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { if (dismissOnBackdrop) onDismiss() }
            .padding(12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(26.dp, SaathiShapes.Sheet, ambientColor = Color(0x3306442F), spotColor = Color(0x4506442F))
                .clip(SaathiShapes.Sheet)
                .background(Brush.verticalGradient(listOf(Color(0xFAFFFFFF), Color(0xF2F3FAF6))))
                .specularRim(topAlpha = 0.96f)
                .border(1.dp, Color.White, SaathiShapes.Sheet)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(SaathiShapes.Pill)
                    .background(SaathiColors.Border2),
            )
            content()
        }
    }
}

/**
 * Equal-width 3-language glass pill bar (fixes the old Settings/Welcome horizontal squeeze bug!).
 */
@Composable
fun LanguageChoice(current: Lang, modifier: Modifier = Modifier, onPick: (Lang) -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .saathiGlassCard(shape = RoundedCornerShape(18.dp), elevation = 4.dp)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(Lang.BN, Lang.HI, Lang.EN).forEach { l ->
            val selected = l == current
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) SaathiColors.Green else Color.Transparent)
                    .clickable { onPick(l) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    l.label,
                    color = if (selected) Color.White else SaathiColors.Muted,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** Expandable language dropdown matching .select + .opts in index.html, with all 3 languages enabled. */
@Composable
fun LanguageDropdownCard(
    current: Lang,
    expanded: Boolean,
    onToggle: () -> Unit,
    onPick: (Lang) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(SaathiShapes.Small)
                .background(Color.White)
                .border(1.dp, SaathiColors.Border, SaathiShapes.Small)
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(current.label, color = SaathiColors.GreenDark, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(22.dp))
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(SaathiShapes.Small)
                    .background(Color.White)
                    .border(1.dp, SaathiColors.Border, SaathiShapes.Small),
            ) {
                listOf(Lang.BN, Lang.HI, Lang.EN).forEachIndexed { idx, l ->
                    if (idx > 0) Hairline(Modifier.background(Color(0xFFEEF3F0)))
                    val selected = l == current
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onPick(l) }
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            l.label,
                            color = if (selected) SaathiColors.Green else SaathiColors.Text,
                            fontSize = 16.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                        if (selected) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Shared light-glass input field colors for forms, settings, and chat composer. */
@Composable
fun saathiFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SaathiColors.Green,
    unfocusedBorderColor = SaathiColors.Border2,
    errorBorderColor = SaathiColors.Red,
    focusedLabelColor = SaathiColors.Green,
    unfocusedLabelColor = SaathiColors.Muted,
    focusedTextColor = SaathiColors.Text,
    unfocusedTextColor = SaathiColors.Text,
    focusedPlaceholderColor = SaathiColors.Subtle,
    unfocusedPlaceholderColor = SaathiColors.Subtle,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    cursorColor = SaathiColors.Green,
)

/** Shared localized clock formatter (matches index.html Bengali periods when BN is active). */
object SaathiTime {
    private val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun digits(lang: Lang, raw: String): String {
        if (lang != Lang.BN) return raw
        return buildString(raw.length) {
            for (c in raw) append(if (c in '0'..'9') bnDigits[c - '0'] else c)
        }
    }

    fun formatSlot(lang: Lang, hhmm: String): String {
        val parsed = runCatching { LocalTime.parse(hhmm) }.getOrNull() ?: return hhmm
        if (lang == Lang.BN) {
            val h = parsed.hour
            val m = parsed.minute
            val period = when {
                h < 4 -> "রাত"
                h < 12 -> "সকাল"
                h < 16 -> "দুপুর"
                h < 18 -> "বিকাল"
                h < 20 -> "সন্ধ্যা"
                else -> "রাত"
            }
            val h12 = if (h % 12 == 0) 12 else h % 12
            return "$period ${digits(lang, "%d:%02d".format(Locale.US, h12, m))}"
        }
        return parsed.format(DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag(lang.speechTag)))
    }

    fun nonBreakingDose(text: String): String = text.replace(" mg", "\u00A0mg").replace(" ml", "\u00A0ml")
}
