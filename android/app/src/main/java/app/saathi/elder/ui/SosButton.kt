package app.saathi.elder.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.saathi.elder.data.Contact
import app.saathi.elder.data.Lang
import app.saathi.elder.data.SaathiApi
import app.saathi.elder.sos.Sos
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val HOLD_MS = 3000
private const val CANCEL_WINDOW_SEC = 5

private enum class SosSheetState { COUNTDOWN, SENT_OK, SENT_OFFLINE }

/**
 * Crimson SOS hold bar matching index.html:
 * 3-second hold with countdown track -> 5-second cancel window sheet -> calls first contact & alerts server.
 */
@Composable
fun SosButton(lang: Lang, contacts: List<Contact>, api: SaathiApi) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val holdProgress = remember { Animatable(0f) }
    var holding by remember { mutableStateOf(false) }
    var releasedEarlyHint by remember { mutableStateOf(false) }
    var sheetState by remember { mutableStateOf<SosSheetState?>(null) }
    var countdownSec by remember { mutableIntStateOf(CANCEL_WINDOW_SEC) }
    val first = contacts.minByOrNull { it.notifyOrder }
    val contactName = first?.name?.takeIf { it.isNotBlank() } ?: S.YOUR_PEOPLE.text(lang)

    LaunchedEffect(holding) {
        if (holding) {
            releasedEarlyHint = false
            holdProgress.snapTo(0f)
            holdProgress.animateTo(1f, tween(HOLD_MS, easing = LinearEasing))
        } else {
            holdProgress.snapTo(0f)
        }
    }

    LaunchedEffect(releasedEarlyHint) {
        if (releasedEarlyHint) {
            delay(2200)
            releasedEarlyHint = false
        }
    }

    suspend fun dispatchSos() {
        val told = Sos.fire(context, api, contacts)
        sheetState = if (told) SosSheetState.SENT_OK else SosSheetState.SENT_OFFLINE
    }

    // 5-second cancel countdown once the 3s hold completes
    LaunchedEffect(sheetState) {
        if (sheetState == SosSheetState.COUNTDOWN) {
            countdownSec = CANCEL_WINDOW_SEC
            while (countdownSec > 0 && sheetState == SosSheetState.COUNTDOWN) {
                delay(1_000)
                countdownSec--
            }
            if (sheetState == SosSheetState.COUNTDOWN) {
                dispatchSos()
            }
        }
    }

    val remainingHoldSec = ((1f - holdProgress.value) * 3f).toInt().coerceIn(1, 3)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .shadow(14.dp, RoundedCornerShape(26.dp), ambientColor = Color(0x388C1B15), spotColor = Color(0x56B71C1C))
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(SaathiColors.SosFillTop, Color(0xFFB71C1C))))
            .border(1.dp, SaathiColors.SosBorder, RoundedCornerShape(26.dp))
            .pointerInput(contacts) {
                awaitEachGesture {
                    awaitFirstDown()
                    holding = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    var released = false
                    withTimeoutOrNull(HOLD_MS.toLong()) {
                        waitForUpOrCancellation()
                        released = true
                    }
                    holding = false
                    if (released) {
                        releasedEarlyHint = true
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        sheetState = SosSheetState.COUNTDOWN
                        waitForUpOrCancellation()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = when {
                        holding -> S.SOS_KEEP.text(lang, mapOf("n" to SaathiTime.digits(lang, remainingHoldSec.toString())))
                        releasedEarlyHint -> S.SOS_HOLD_ERR.text(lang)
                        else -> S.SOS_HOLD.text(lang)
                    },
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.35f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(holdProgress.value)
                        .height(4.dp)
                        .background(Color.White),
                )
            }
        }
    }

    sheetState?.let { mode ->
        Dialog(
            onDismissRequest = { if (mode != SosSheetState.COUNTDOWN) sheetState = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            SaathiBottomSheet(
                onDismiss = { if (mode != SosSheetState.COUNTDOWN) sheetState = null },
                dismissOnBackdrop = mode != SosSheetState.COUNTDOWN,
            ) {
                when (mode) {
                    SosSheetState.COUNTDOWN -> {
                        val barAnim = remember { Animatable(0f) }
                        LaunchedEffect(Unit) {
                            barAnim.animateTo(1f, tween(CANCEL_WINDOW_SEC * 1000, easing = LinearEasing))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = SaathiColors.Red, modifier = Modifier.size(26.dp))
                            Text(S.SOS_SENDING.text(lang), color = SaathiColors.Red, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            S.SOS_COUNTDOWN.text(
                                lang,
                                mapOf(
                                    "name" to contactName,
                                    "s" to SaathiTime.digits(lang, countdownSec.toString()),
                                ),
                            ),
                            color = SaathiColors.Muted,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(SaathiColors.RedBadgeBg),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(barAnim.value)
                                    .height(8.dp)
                                    .background(SaathiColors.SosFill),
                            )
                        }
                        DangerBigButton(
                            text = S.SOS_CANCEL.text(lang),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                        ) {
                            sheetState = null
                        }
                        OutlineBigButton(
                            text = S.SOS_SEND_NOW.text(lang),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            scope.launch { dispatchSos() }
                        }
                    }

                    SosSheetState.SENT_OK, SosSheetState.SENT_OFFLINE -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = null,
                                tint = if (mode == SosSheetState.SENT_OK) SaathiColors.Green else SaathiColors.Amber,
                                modifier = Modifier.size(26.dp),
                            )
                            Text(
                                S.SOS_NOTIFIED.text(lang),
                                color = if (mode == SosSheetState.SENT_OK) SaathiColors.Green else SaathiColors.Amber,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            (if (mode == SosSheetState.SENT_OK) S.SOS_SENT else S.SOS_FAILED)
                                .text(lang, mapOf("name" to contactName)),
                            color = SaathiColors.Text,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                        )
                        first?.let {
                            Text(it.phone, color = SaathiColors.Muted, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlineBigButton(S.CLOSE.text(lang), Modifier.fillMaxWidth()) {
                            sheetState = null
                        }
                    }
                }
            }
        }
    }
}
