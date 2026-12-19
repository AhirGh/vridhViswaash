package app.saathi.elder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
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
import app.saathi.elder.device.DeviceControl
import app.saathi.elder.live.LiveController
import app.saathi.elder.live.LiveController.Status
import app.saathi.elder.sos.Sos
import kotlinx.coroutines.launch

/**
 * Real-time talking. The voice ring is the screen; what she says is small and quiet, what Saathi says is large.
 * No chat bubbles: it reads like a conversation on paper. The yes card appears for anything that spends money or time.
 * If live talk fails, a button takes her to the typed screen.
 */
@Composable
fun LiveScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var busy by remember { mutableStateOf(false) }

    // Keyed by language: choosing another language ends this call and starts a new one in it.
    val ctl = remember(lang) {
        val self = arrayOfNulls<LiveController>(1) // lets an action report back to its own call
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
                    // Phone control by voice. A failure goes back to Saathi so she tells her, instead of pretending it worked.
                    "device" -> (DeviceControl.run(context, a.command, a.arg, a.phone, a.text) as? DeviceControl.Result.Failed)
                        ?.let { f -> self[0]?.note("The phone could not do it: ${f.why} Tell her in one short, kind sentence.") }
                    // The alert is already raised on the server. The phone also dials the first person in her care circle.
                    "sos" -> vm.state?.contacts?.minByOrNull { it.notifyOrder }?.let { Sos.dial(context, it.phone) }
                }
            },
        ).also { self[0] = it }
    }

    LaunchedEffect(ctl) { ctl.start() }
    DisposableEffect(ctl) { onDispose { ctl.stop() } }
    LaunchedEffect(ctl.lines.size, ctl.card) { if (ctl.lines.isNotEmpty()) listState.animateScrollToItem(ctl.lines.size) }

    val statusText = when (ctl.status) {
        Status.IDLE -> ""
        Status.CONNECTING -> S.CONNECTING.text(lang)
        Status.LISTENING -> S.LISTENING.text(lang)
        Status.SPEAKING -> S.SPEAKING.text(lang)
        Status.ENDED -> S.CALL_ENDED.text(lang)
        Status.FAILED -> S.LIVE_STOPPED.text(lang)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(S.LIVE_TITLE.text(lang), color = SaathiColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            RoundIconButton(Icons.Outlined.Close, S.CLOSE.text(lang)) { ctl.stop(); vm.screen = AppViewModel.Screen.HOME }
        }

        LanguageChoice(lang) { vm.chooseLang(it) }

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            VoiceRing(128.dp, active = ctl.status == Status.LISTENING || ctl.status == Status.SPEAKING, description = statusText)
            Text(
                statusText,
                color = if (ctl.status == Status.LISTENING) SaathiColors.Green else SaathiColors.Muted,
                fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
        }

        ctl.message?.let {
            Text(
                it, color = SaathiColors.Amber, fontSize = 16.sp, lineHeight = 22.sp,
                modifier = Modifier.fillMaxWidth().clip(SaathiShapes.Small).background(SaathiColors.AmberBg).padding(12.dp),
            )
        }

        LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ctl.lines) { l ->
                if (l.fromMe) Text(l.text, color = SaathiColors.Muted, fontSize = 16.sp, lineHeight = 23.sp)
                else Text(l.text, color = SaathiColors.Text, fontSize = 21.sp, lineHeight = 30.sp)
            }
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
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { ctl.noiseFilter = !ctl.noiseFilter },
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(S.NOISE_FILTER.text(lang), color = SaathiColors.Muted, fontSize = 17.sp)
                Text(
                    (if (ctl.noiseFilter) S.ON else S.OFF).text(lang),
                    color = if (ctl.noiseFilter) SaathiColors.Green else SaathiColors.Muted, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                )
            }
            OutlineBigButton(S.END_CALL.text(lang), Modifier.fillMaxWidth()) { ctl.stop() }
        } else {
            BigButton(S.START_AGAIN.text(lang), Modifier.fillMaxWidth()) { scope.launch { ctl.start() } }
            OutlineBigButton(S.USE_TYPED.text(lang), Modifier.fillMaxWidth()) { vm.screen = AppViewModel.Screen.TALK }
        }
    }
}
