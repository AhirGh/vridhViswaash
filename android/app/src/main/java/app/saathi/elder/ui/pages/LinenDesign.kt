package app.saathi.elder.ui.pages

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Color tokens from `uiIdea/generated_scheme3_linen_navy_terracotta_*.jpg`
 * with color-harmonic borders tuned for crisp mobile card separation and contrast.
 */
object LinenColors {
    val Bg = Color(0xFFFDF8F2)              // Warm linen / almond cream
    val Surface = Color(0xFFFFFFFF)         // Crisp white elevated cards
    val SurfaceWarm = Color(0xFFFAF0E6)     // Pale peach-cream soft surface

    // Color-harmonic borders for distinct surface separation
    val Border = Color(0xFFDDD0C0)          // Warm sand border (clear contrast on #FDF8F2 & #FFFFFF)
    val BorderStrong = Color(0xFFC5B39E)    // Inputs & outlined buttons

    val Navy = Color(0xFF234075)            // Primary deep warm indigo-navy
    val NavyLight = Color(0xFF345899)       // Hero gradient end
    val NavySoft = Color(0xFFEDF2FA)        // Soft navy pill & badge fill
    val NavyBorder = Color(0xFFB9C8E4)      // Harmonic indigo border
    val OnNavy = Color(0xFFFFFFFF)

    val Terracotta = Color(0xFFC85A32)      // Warm terracotta accent
    val TerracottaSoft = Color(0xFFFAF0E6)  // Soft peach-terracotta pill fill
    val TerracottaBorder = Color(0xFFE5B9A4)// Harmonic terracotta border

    val TextPrimary = Color(0xFF231F1D)     // Deep espresso charcoal
    val TextMuted = Color(0xFF5D544E)       // High-contrast umber secondary text (>= 5.8:1)

    val Sage = Color(0xFF1F6E4A)            // Positive / connected / check-in ok
    val SageSoft = Color(0xFFEAF4EE)
    val SageBorder = Color(0xFFB3D9C4)      // Harmonic sage border

    val CrimsonSos = Color(0xFFC83E2B)      // Emergency / delete / allergy highlight
    val CrimsonSoft = Color(0xFFFDECE9)
    val CrimsonBorder = Color(0xFFEBB3AB)   // Harmonic crimson border
}

val LocalExtraLargeText = staticCompositionLocalOf { false }

/**
 * Mobile-tuned typography: readable on 360dp-wide screens without unwanted line wraps,
 * scaling cleanly (+2.sp) when Assisted Extra-Large Mode is turned on.
 */
private fun linenTypography(extraLarge: Boolean): Typography {
    val bump = if (extraLarge) 2 else 0
    return Typography(
        headlineMedium = TextStyle(fontSize = (22 + bump).sp, lineHeight = (29 + bump).sp, fontWeight = FontWeight.Bold, color = LinenColors.TextPrimary),
        titleLarge = TextStyle(fontSize = (19 + bump).sp, lineHeight = (26 + bump).sp, fontWeight = FontWeight.Bold, color = LinenColors.TextPrimary),
        titleMedium = TextStyle(fontSize = (17 + bump).sp, lineHeight = (23 + bump).sp, fontWeight = FontWeight.SemiBold, color = LinenColors.TextPrimary),
        bodyLarge = TextStyle(fontSize = (17 + bump).sp, lineHeight = (24 + bump).sp, fontWeight = FontWeight.Normal, color = LinenColors.TextPrimary),
        bodyMedium = TextStyle(fontSize = (15 + bump).sp, lineHeight = (21 + bump).sp, fontWeight = FontWeight.Normal, color = LinenColors.TextPrimary),
        labelLarge = TextStyle(fontSize = (16 + bump).sp, lineHeight = (20 + bump).sp, fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun SaathiLinenTheme(
    extraLargeText: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalExtraLargeText provides extraLargeText) {
        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = LinenColors.Navy,
                onPrimary = LinenColors.OnNavy,
                secondary = LinenColors.Terracotta,
                onSecondary = Color.White,
                background = LinenColors.Bg,
                onBackground = LinenColors.TextPrimary,
                surface = LinenColors.Surface,
                onSurface = LinenColors.TextPrimary,
                surfaceVariant = LinenColors.SurfaceWarm,
                onSurfaceVariant = LinenColors.TextMuted,
                outline = LinenColors.BorderStrong,
                error = LinenColors.CrimsonSos,
                onError = Color.White,
            ),
            typography = linenTypography(extraLargeText),
            content = {
                Surface(color = LinenColors.Bg) { content() }
            },
        )
    }
}

@Composable
fun LinenTopBar(
    title: String,
    subtitle: String? = null,
    onOpenMenu: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    menuDescription: String = "Open navigation menu",
    backDescription: String = "Back",
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (onOpenMenu != null) {
            TopIconCircle(icon = LinenIcons.Menu, description = menuDescription, onClick = onOpenMenu)
        }
        if (onBack != null) {
            TopIconCircle(icon = LinenIcons.ArrowBack, description = backDescription, onClick = onBack)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            }
            Text(
                text = title,
                color = LinenColors.TextPrimary,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        }
        if (trailing != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = trailing)
        }
    }
}

@Composable
private fun TopIconCircle(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(LinenColors.Surface)
            .border(1.2.dp, LinenColors.Border, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = LinenColors.Navy, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun LinenHeroBanner(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentWarm: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    val brush = if (accentWarm) {
        Brush.linearGradient(listOf(LinenColors.Terracotta, Color(0xFFD9744E)))
    } else {
        Brush.linearGradient(listOf(LinenColors.Navy, LinenColors.NavyLight))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(brush)
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium)
            if (action != null) {
                Spacer(Modifier.height(4.dp))
                action()
            }
        }
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = LinenColors.TerracottaSoft, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
fun LinenCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LinenColors.Border,
    containerColor: Color = LinenColors.Surface,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.2.dp, borderColor),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(padding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun LinenSectionHeader(title: String, subtitle: String? = null) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            color = LinenColors.TextPrimary,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Primary pill CTA enforcing >= 52.dp height and clean single/double-line mobile typography. */
@Composable
fun LinenPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = LinenColors.Navy,
    contentColor: Color = Color.White,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.42f),
            disabledContentColor = contentColor.copy(alpha = 0.78f),
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Outlined pill CTA enforcing >= 52.dp height and harmonic border. */
@Composable
fun LinenOutlinePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accentColor: Color = LinenColors.Navy,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.4.dp, if (enabled) accentColor else LinenColors.BorderStrong),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = LinenColors.Surface,
            contentColor = accentColor,
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun LinenTagPill(
    text: String,
    backgroundColor: Color = LinenColors.NavySoft,
    textColor: Color = LinenColors.Navy,
    borderColor: Color = textColor.copy(alpha = 0.25f),
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(16.dp))
        }
        Text(text, color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun LinenSegmentedRoleToggle(
    leftLabel: String,
    rightLabel: String,
    leftSelected: Boolean,
    onSelectLeft: () -> Unit,
    onSelectRight: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(LinenColors.Surface)
            .border(1.2.dp, LinenColors.Border, RoundedCornerShape(50))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SegmentChip(leftLabel, leftSelected, onSelectLeft, Modifier.weight(1f))
        SegmentChip(rightLabel, !leftSelected, onSelectRight, Modifier.weight(1f))
    }
}

@Composable
private fun SegmentChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) LinenColors.Navy else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else LinenColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LinenTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = LinenColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium) },
            leadingIcon = leadingIcon?.let {
                { Icon(it, contentDescription = null, tint = if (isError) LinenColors.CrimsonSos else LinenColors.Navy) }
            },
            isError = isError,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = LinenColors.TextPrimary),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = LinenColors.Surface,
                unfocusedContainerColor = LinenColors.Surface,
                focusedBorderColor = LinenColors.Navy,
                unfocusedBorderColor = LinenColors.BorderStrong,
                errorBorderColor = LinenColors.CrimsonSos,
                focusedTextColor = LinenColors.TextPrimary,
                unfocusedTextColor = LinenColors.TextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp),
        )
    }
}

@Composable
fun LinenToggleCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    iconTint: Color = LinenColors.Navy,
    iconBg: Color = LinenColors.NavySoft,
    borderColor: Color = LinenColors.Border,
    lockedBadge: String? = null,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = lockedBadge == null, role = Role.Switch) { onCheckedChange(!checked) },
        shape = RoundedCornerShape(18.dp),
        color = LinenColors.Surface,
        border = BorderStroke(1.2.dp, borderColor),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(iconBg)
                        .border(1.dp, iconTint.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, color = LinenColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(description, color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                }
                if (lockedBadge == null) {
                    Switch(
                        checked = checked,
                        onCheckedChange = onCheckedChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = LinenColors.Navy,
                            uncheckedThumbColor = LinenColors.TextMuted,
                            uncheckedTrackColor = LinenColors.SurfaceWarm,
                            uncheckedBorderColor = LinenColors.BorderStrong,
                        ),
                    )
                }
            }
            if (lockedBadge != null) {
                LinenTagPill(
                    text = lockedBadge,
                    backgroundColor = LinenColors.TerracottaSoft,
                    textColor = LinenColors.Terracotta,
                    borderColor = LinenColors.TerracottaBorder,
                    icon = LinenIcons.Lock,
                )
            }
        }
    }
}

@Composable
fun LinenErrorBanner(message: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LinenColors.CrimsonSoft)
            .border(1.2.dp, LinenColors.CrimsonBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(LinenIcons.Alert, contentDescription = null, tint = LinenColors.CrimsonSos, modifier = Modifier.size(22.dp))
        Text(message, color = LinenColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun LinenAvatar(name: String, size: Dp = 52.dp, warmAccent: Boolean = false) {
    val initials = name.replace(Regex("^(Mrs?\\.|Dr\\.)\\s*"), "")
        .split(" ")
        .mapNotNull { it.firstOrNull() }
        .joinToString("")
        .take(2)
        .uppercase()
        .ifEmpty { "S" }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (warmAccent) LinenColors.TerracottaSoft else LinenColors.NavySoft)
            .border(1.2.dp, if (warmAccent) LinenColors.TerracottaBorder else LinenColors.NavyBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = if (warmAccent) LinenColors.Terracotta else LinenColors.Navy,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun LinenDivider() {
    HorizontalDivider(color = LinenColors.Border, thickness = 1.dp)
}

@Composable
fun LinenConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    cancelText: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LinenColors.Surface,
        shape = RoundedCornerShape(22.dp),
        title = { Text(title, color = LinenColors.TextPrimary, style = MaterialTheme.typography.titleLarge) },
        text = { Text(body, color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            LinenPillButton(
                text = confirmText,
                onClick = onConfirm,
                containerColor = if (destructive) LinenColors.CrimsonSos else LinenColors.Navy,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        dismissButton = {
            LinenOutlinePillButton(
                text = cancelText,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}
