package app.saathi.elder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.auth.Auth
import app.saathi.elder.live.LiveController
import app.saathi.elder.live.LiveController.Status
import app.saathi.elder.sos.Sos
import kotlinx.coroutines.launch

/**
 * Real-time talking: she just speaks, Saathi answers at once, and can book, order, call or raise an SOS by voice.
 * The yes/no card still appears for anything that spends money or time. Separate from the normal Talk screen:
 * if live talk fails, a button takes her there. English labels for now (the voice itself speaks her language).
 */
@Composable
fun LiveScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var busy by remember { mutableStateOf(false) }

    val ctl = remember {
        LiveController(
            context = context.applicationContext,
            baseUrl = { vm.settings.baseUrl },
            token = { Auth.idToken(context) },
            langCode = lang.code,
            onChanged = { vm.refresh() },
            onAction = { a ->
                when (a.type) {
                    "call" -> a.phone?.let { Sos.dial(context, it) }
                    "scan" -> vm.screen = AppViewModel.Screen.SCAN
                    // The alert is already raised on the server. The phone also dials the first person in her care circle.
                    "sos" -> vm.state?.contacts?.minByOrNull { it.notifyOrder }?.let { Sos.dial(context, it.phone) }
                }
            },
        )
    }

    LaunchedEffect(Unit) { ctl.start() }
    DisposableEffect(Unit) { onDispose { ctl.stop() } }
    LaunchedEffect(ctl.lines.size, ctl.card) { if (ctl.lines.isNotEmpty()) listState.animateScrollToItem(ctl.lines.size) }

    val statusText = when (ctl.status) {
        Status.IDLE -> ""
        Status.CONNECTING -> "Connecting…"
        Status.LISTENING -> "Listening. Just speak."
        Status.SPEAKING -> "Saathi is speaking"
        Status.ENDED -> "Call ended"
        Status.FAILED -> "Live talk stopped"
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Live talk", color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                "✕", color = SaathiColors.Text, fontSize = 22.sp,
                modifier = Modifier.size(48.dp).clip(CircleShape).border(1.dp, SaathiColors.Border2, CircleShape)
                    .clickable { ctl.stop(); vm.screen = AppViewModel.Screen.HOME }.padding(top = 10.dp),
                textAlign = TextAlign.Center,
            )
        }
        Text(
            statusText,
            color = if (ctl.status == Status.LISTENING) SaathiColors.Green else SaathiColors.Muted,
            fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        ctl.message?.let {
            Text(
                it, color = SaathiColors.Amber, fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SaathiColors.AmberBg).padding(12.dp),
            )
        }

        LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(ctl.lines) { l -> LiveBubble(l) }
            ctl.card?.let { c ->
                item {
                    ConfirmCard(
                        c, lang, busy,
                        onYes = {
                            busy = true
                            scope.launch {
                                runCatching { vm.api.confirm(c.id) }
                                    .onSuccess {
                                        ctl.card = null
                                        vm.refresh()
                                        ctl.note("She pressed the Yes button on the card, and it is now done. Tell her it is done, in one short sentence.")
                                    }
                                    .onFailure { ctl.note("Pressing Yes did not work. Tell her sorry, and offer to try again.") }
                                busy = false
                            }
                        },
                        onNo = {
                            busy = true
                            scope.launch {
                                runCatching { vm.api.cancel(c.id) }
                                ctl.card = null
                                ctl.note("She pressed No on the card. It is cancelled. Say that kindly in one short sentence.")
                                busy = false
                            }
                        },
                    )
                }
            }
        }

        if (ctl.active) {
            OutlineBigButton(
                if (ctl.noiseFilter) "Noise filter: ON (tap to turn off)" else "Noise filter: OFF (tap to turn on)",
                Modifier.fillMaxWidth(),
            ) { ctl.noiseFilter = !ctl.noiseFilter }
            OutlineBigButton("End call", Modifier.fillMaxWidth()) { ctl.stop() }
        } else {
            BigButton("Start again", Modifier.fillMaxWidth()) { scope.launch { ctl.start() } }
            OutlineBigButton("Use the normal Talk screen", Modifier.fillMaxWidth()) { vm.screen = AppViewModel.Screen.TALK }
        }
    }
}

@Composable
private fun LiveBubble(l: LiveController.Line) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (l.fromMe) Alignment.CenterEnd else Alignment.CenterStart) {
        Text(
            l.text, color = SaathiColors.Text, fontSize = 20.sp, lineHeight = 28.sp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .clip(RoundedCornerShape(22.dp))
                .background(if (l.fromMe) SaathiColors.GreenDeep else SaathiColors.Surface)
                .border(1.dp, if (l.fromMe) SaathiColors.GreenLine else SaathiColors.Border, RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 13.dp),
            maxLines = 12,
        )
    }
}
