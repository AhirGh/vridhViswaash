package app.saathi.elder.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.data.Contact
import app.saathi.elder.data.Lang
import app.saathi.elder.data.SaathiApi
import app.saathi.elder.sos.Sos
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val HOLD_MS = 3000

/** Hold for 3 seconds to raise SOS; letting go early cancels. Never depends on the AI. */
@Composable
fun SosButton(lang: Lang, contacts: List<Contact>, api: SaathiApi) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var holding by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf<Boolean?>(null) } // null = nothing yet; true = server told; false = server not reached
    val first = contacts.minByOrNull { it.notifyOrder }

    LaunchedEffect(holding) {
        if (holding) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(HOLD_MS, easing = LinearEasing))
        } else {
            progress.snapTo(0f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(SaathiShapes.Pill)
            .background(SaathiColors.AmberBg)
            .border(1.5.dp, SaathiColors.AmberLine, SaathiShapes.Pill)
            .pointerInput(contacts) {
                awaitEachGesture {
                    awaitFirstDown()
                    holding = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    var released = false
                    // If she lets go before 3 seconds, the wait ends with released = true and nothing happens.
                    withTimeoutOrNull(HOLD_MS.toLong()) {
                        waitForUpOrCancellation()
                        released = true
                    }
                    holding = false
                    if (!released) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch { sent = Sos.fire(context, api, contacts) }
                        waitForUpOrCancellation() // ignore the rest of this press
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.value)
                .background(SaathiColors.Amber.copy(alpha = 0.35f))
                .align(Alignment.CenterStart),
        )
        Text(
            text = (if (holding) S.SOS_KEEP else S.SOS_HOLD).text(lang),
            color = SaathiColors.Amber,
            fontSize = 19.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            modifier = Modifier.padding(vertical = 20.dp),
        )
    }

    sent?.let { told ->
        val name = first?.name.orEmpty()
        AlertDialog(
            onDismissRequest = { sent = null },
            containerColor = SaathiColors.AmberBg,
            title = { Text((if (told) S.SOS_SENT else S.SOS_FAILED).text(lang, mapOf("name" to name)), color = SaathiColors.Text) },
            text = { Column { if (first != null) Text(first.phone, color = SaathiColors.AmberLine) } },
            confirmButton = {
                BigButton(S.CLOSE.text(lang)) { sent = null }
            },
        )
    }
}
