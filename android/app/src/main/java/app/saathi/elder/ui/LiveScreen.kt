package app.saathi.elder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.auth.Auth
import app.saathi.elder.data.Lang
import app.saathi.elder.device.DeviceControl
import app.saathi.elder.live.LiveController
import app.saathi.elder.live.LiveController.Status
import app.saathi.elder.sos.Sos
import kotlinx.coroutines.launch

/**
 * Saathi Glass Live Talk & Connection Interrupted screen (matches #live and #interrupted in index.html).
 * Hides the bottom tab bar so the elder cannot accidentally switch tabs mid-call.
 */
@Composable
fun LiveScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var busy by remember { mutableStateOf(false) }

    val ctl = remember(lang) {
        val self = arrayOfNulls<LiveController>(1)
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
                    "device" -> (DeviceControl.run(context, a.command, a.arg, a.phone, a.text) as? DeviceControl.Result.Failed)
                        ?.let { f -> self[0]?.note("The phone could not do it: ${f.why} Tell her in one short, kind sentence.") }
                    "sos" -> vm.state?.contacts?.minByOrNull { it.notifyOrder }?.let { Sos.dial(context, it.phone) }
                }
            },
        ).also { self[0] = it }
    }

    LaunchedEffect(ctl) { ctl.start() }
    DisposableEffect(ctl) { onDispose { ctl.stop() } }
    LaunchedEffect(ctl.lines.size, ctl.card) {
        if (ctl.lines.isNotEmpty()) listState.animateScrollToItem(ctl.lines.size)
    }

    val isInterrupted = ctl.status == Status.FAILED || (ctl.status == Status.ENDED && ctl.message != null)
    val statusText = when (ctl.status) {
        Status.IDLE -> ""
        Status.CONNECTING -> S.CONNECTING.text(lang)
        Status.LISTENING -> S.LISTENING.text(lang)
        Status.SPEAKING -> S.SPEAKING.text(lang)
        Status.ENDED -> S.CALL_ENDED.text(lang)
        Status.FAILED -> S.LIVE_STOPPED.text(lang)
    }

    Column(Modifier.fillMaxSize()) {
        SaathiTopBar(title = S.LIVE_TITLE.text(lang)) {
            val nextLang = when (lang) {
                Lang.BN -> Lang.HI
                Lang.HI -> Lang.EN
                Lang.EN -> Lang.BN
            }
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .saathiGlassCard(shape = SaathiShapes.Pill, elevation = 4.dp)
                    .clickable { vm.chooseLang(nextLang) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(lang.label, color = SaathiColors.GreenDark, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            RoundIconButton(Icons.Outlined.Close, S.CLOSE.text(lang)) {
                ctl.stop()
                vm.screen = AppViewModel.Screen.HOME
            }
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // State card (.stateCard.glass)
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(shape = RoundedCornerShape(30.dp), elevation = 12.dp)
                    .padding(horizontal = 16.dp, vertical = if (isInterrupted) 12.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SaathiVoiceOrb(
                    haloSize = if (isInterrupted) 78.dp else 96.dp,
                    orbSize = if (isInterrupted) 58.dp else 74.dp,
                    active = ctl.status == Status.LISTENING || ctl.status == Status.SPEAKING,
                    speaking = ctl.status == Status.SPEAKING,
                    disabled = isInterrupted || ctl.status == Status.ENDED,
                    description = statusText,
                )
                SaathiStatusPill(text = statusText.ifEmpty { S.CONNECTING.text(lang) }, active = ctl.active)
                if (ctl.active) {
                    Text(
                        if (ctl.status == Status.SPEAKING) S.TAP_TO_STOP_HINT.text(lang) else S.PAUSE_DONE_HINT.text(lang),
                        color = SaathiColors.Muted,
                        fontSize = 14.sp,
                    )
                }
            }

            // Amber warning banner when interrupted or message present (.warn in index.html)
            ctl.message?.let { msg ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .saathiCautionCard(shape = RoundedCornerShape(18.dp), elevation = 4.dp)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = SaathiColors.Amber, modifier = Modifier.size(22.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(S.INTERRUPTED_TITLE.text(lang), color = SaathiColors.Amber, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(msg, color = SaathiColors.Amber, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }

            SectionLabel(S.CONVERSATION.text(lang), Modifier.padding(horizontal = 4.dp, vertical = 2.dp))

            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ctl.lines) { line ->
                    GlassChatBubble(
                        sender = if (line.fromMe) S.YOU_NAME.text(lang) else S.SAATHI_NAME.text(lang),
                        text = line.text,
                        fromUser = line.fromMe,
                    )
                }
                ctl.card?.let { c ->
                    item {
                        ConfirmCard(
                            c,
                            lang,
                            busy,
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

            // Bottom controls (.bottom in index.html)
            if (ctl.active) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { ctl.noiseFilter = !ctl.noiseFilter }
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(S.NOISE_FILTER.text(lang), color = SaathiColors.Muted, fontSize = 16.sp)
                    SaathiSwitch(checked = ctl.noiseFilter, label = S.NOISE_FILTER.text(lang)) {
                        ctl.noiseFilter = !ctl.noiseFilter
                    }
                }
                OutlineBigButton(
                    text = S.END_CALL.text(lang),
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Outlined.Stop,
                ) { ctl.stop() }
            } else {
                BigButton(
                    text = S.START_AGAIN.text(lang),
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Outlined.Refresh,
                ) { scope.launch { ctl.start() } }
                OutlineBigButton(
                    text = S.USE_TYPED.text(lang),
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Outlined.Keyboard,
                ) { vm.screen = AppViewModel.Screen.TALK }
            }
        }
    }
}

/** Shared glass chat bubble matching .msg.s and .msg.u in index.html. */
@Composable
fun GlassChatBubble(sender: String, text: String, fromUser: Boolean) {
    val shape = if (fromUser) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 8.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 8.dp, bottomEnd = 20.dp)
    }
    Box(
        Modifier.fillMaxWidth(),
        contentAlignment = if (fromUser) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Column(
            Modifier
                .fillMaxWidth(0.88f)
                .clip(shape)
                .background(if (fromUser) SaathiColors.GreenDeep else Color.White)
                .border(1.dp, if (fromUser) Color(0xFFC6E4D3) else SaathiColors.Border, shape)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(sender, color = SaathiColors.Green, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(text, color = SaathiColors.Text, fontSize = 17.sp, lineHeight = 25.sp)
        }
    }
}
