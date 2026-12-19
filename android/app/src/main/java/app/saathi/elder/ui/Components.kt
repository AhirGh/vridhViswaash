package app.saathi.elder.ui

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The main button: a green pill, at least 60 dp tall. Use one per screen where you can. */
@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 60.dp),
        shape = SaathiShapes.Pill,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SaathiColors.Green, contentColor = SaathiColors.InkOnGreen,
            disabledContainerColor = SaathiColors.Surface2, disabledContentColor = SaathiColors.Muted,
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
    }
}

/** The quieter pill: an outline. For "Later", "No", "End call". */
@Composable
fun OutlineBigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 60.dp),
        shape = SaathiShapes.Pill,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        border = BorderStroke(1.dp, SaathiColors.Border2),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = SaathiColors.Text, disabledContentColor = SaathiColors.Muted),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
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

/** A round icon button (close, back). 52 dp, so it is easy to hit. [description] is read out by TalkBack. */
@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).border(1.dp, SaathiColors.Border2, CircleShape)
            .clickable(onClick = onClick).semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = SaathiColors.Text, modifier = Modifier.size(24.dp)) }
}

/** A small label above a group, in plain sentence case. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = SaathiColors.Muted, fontSize = 15.sp, modifier = modifier)
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(SaathiColors.Border))
}

/** The Saathi mark: a green dot in a ring. */
@Composable
fun SaathiMark(size: Dp = 24.dp) {
    Box(Modifier.size(size).border(2.dp, SaathiColors.Green, CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 0.36f).clip(CircleShape).background(SaathiColors.Green))
    }
}

@Composable
fun Wordmark() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SaathiMark(24.dp)
        Text("Saathi", color = SaathiColors.Text, fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
    }
}

/** True unless the person turned animations off on the phone. */
@Composable
fun motionAllowed(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/**
 * The one memorable thing in the app: the voice ring. Tap to talk. While [active] (listening or speaking) the ring
 * breathes slowly; with animations off it stays still.
 */
@Composable
fun VoiceRing(size: Dp, active: Boolean, description: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val animate = active && motionAllowed()
    val transition = rememberInfiniteTransition(label = "voice-ring")
    val breathing = transition.animateFloat(
        initialValue = 1f, targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    ).value
    val base = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    Box(
        base.size(size).scale(if (animate) breathing else 1f).border(2.dp, SaathiColors.GreenLine, CircleShape)
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(size * 0.74f).clip(CircleShape).background(SaathiColors.Green), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Mic, contentDescription = null, tint = SaathiColors.InkOnGreen, modifier = Modifier.size(size * 0.36f))
        }
    }
}

val CardPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
