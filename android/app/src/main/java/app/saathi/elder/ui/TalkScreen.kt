package app.saathi.elder.ui

import android.speech.SpeechRecognizer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.data.ClientAction
import app.saathi.elder.data.PendingAction
import app.saathi.elder.sos.Sos
import app.saathi.elder.voice.Speech
import kotlinx.coroutines.launch

private enum class TalkStatus { IDLE, LISTENING, THINKING, SPEAKING }
private data class TalkMsg(val fromMe: Boolean, val text: String)

/**
 * Saathi Glass typed + phone-speech assistant screen.
 * Reuses the glass chat bubbles, status pill, and floating composer from the Saathi Glass design language.
 */
@Composable
fun TalkScreen(vm: AppViewModel) {
    val lang = vm.lang
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val speech = remember { Speech(context) }
    val msgs = remember { mutableStateListOf<TalkMsg>() }
    val listState = rememberLazyListState()
    var status by remember { mutableStateOf(TalkStatus.IDLE) }
    var interim by remember { mutableStateOf("") }
    var card by remember { mutableStateOf<PendingAction?>(null) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<S?>(if (speech.canListen()) null else S.NO_SPEECH) }
    var slow by remember { mutableStateOf(vm.state?.settings?.speakSlower ?: false) }
    var typed by remember { mutableStateOf("") }
    var conversationId by remember { mutableStateOf<String?>(null) }
    var lastReply by remember { mutableStateOf("") }
    var emptyTries by remember { mutableStateOf(0) }

    DisposableEffect(Unit) { onDispose { speech.shutdown() } }
    LaunchedEffect(msgs.size, interim, card) { if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size) }

    suspend fun say(text: String) {
        msgs += TalkMsg(false, text)
        lastReply = text
        status = TalkStatus.SPEAKING
        speech.speak(text, lang, if (slow) 0.75f else 0.95f)
        status = TalkStatus.IDLE
    }

    lateinit var startListening: () -> Unit

    suspend fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        speech.stopListening()
        msgs += TalkMsg(true, clean)
        status = TalkStatus.THINKING
        runCatching { vm.api.talk(clean, lang, conversationId) }
            .onSuccess { r ->
                conversationId = r.conversationId
                r.actions.forEach { a ->
                    if (a.type == "confirm" && a.pending != null) card = a.pending
                    if (a.type == "done") card = null
                }
                vm.refresh()
                say(r.reply)
                val call: ClientAction? = r.actions.firstOrNull { it.type == "call" && it.phone != null }
                if (call != null) { Sos.dial(context, call.phone!!); return }
                val asks = r.reply.trimEnd().endsWith("?") || r.actions.any { it.type == "confirm" }
                if (asks && speech.canListen()) startListening()
            }
            .onFailure { say(S.SERVER_DOWN.text(lang)) }
    }

    startListening = {
        speech.stopSpeaking()
        interim = ""
        status = TalkStatus.LISTENING
        speech.listen(
            lang,
            onPartial = { interim = it },
            onFinal = { interim = ""; emptyTries = 0; scope.launch { send(it) } },
            onError = { code ->
                status = TalkStatus.IDLE
                interim = ""
                when (code) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> problem = S.MIC_BLOCKED
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> emptyTries++
                    else -> problem = problem ?: S.NO_SPEECH
                }
            },
        )
    }

    LaunchedEffect(Unit) {
        val name = vm.state?.elder?.name?.substringBefore(' ').orEmpty()
        val ask = vm.autoAsk
        vm.autoAsk = null
        if (ask != null) send(ask)
        else {
            say(S.GREETING.text(lang, mapOf("name" to name)))
            if (speech.canListen()) startListening()
        }
    }

    val family = vm.state?.contacts?.firstOrNull { it.role == "family" } ?: vm.state?.contacts?.firstOrNull()
    val statusText = when (status) {
        TalkStatus.LISTENING -> S.LISTENING
        TalkStatus.THINKING -> S.THINKING
        TalkStatus.SPEAKING -> S.SPEAKING
        TalkStatus.IDLE -> S.TAP_MIC
    }

    fun submitTyped() {
        val t = typed.trim()
        if (t.isEmpty()) return
        typed = ""
        keyboard?.hide()
        focusManager.clearFocus()
        scope.launch { send(t) }
    }

    Column(Modifier.fillMaxSize()) {
        SaathiTopBar(title = S.TALK_TITLE.text(lang)) {
            RoundIconButton(Icons.Outlined.Close, S.CLOSE.text(lang)) { vm.screen = AppViewModel.Screen.HOME }
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                SaathiStatusPill(text = statusText.text(lang), active = status != TalkStatus.IDLE)
            }

            problem?.let { p ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .saathiCautionCard(RoundedCornerShape(18.dp), elevation = 4.dp)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = SaathiColors.Amber, modifier = Modifier.size(20.dp))
                    Text(p.text(lang), color = SaathiColors.Amber, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }

            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(msgs) { m ->
                    GlassChatBubble(
                        sender = if (m.fromMe) S.YOU_NAME.text(lang) else S.SAATHI_NAME.text(lang),
                        text = m.text,
                        fromUser = m.fromMe,
                    )
                }
                if (interim.isNotEmpty()) {
                    item {
                        GlassChatBubble(sender = S.YOU_NAME.text(lang), text = interim, fromUser = true)
                    }
                }
                card?.let { c ->
                    item {
                        ConfirmCard(
                            c,
                            lang,
                            busy,
                            onYes = {
                                busy = true
                                scope.launch {
                                    speech.stopListening()
                                    runCatching { vm.api.confirm(c.id) }
                                        .onSuccess {
                                            card = null
                                            vm.refresh()
                                            say(if (c.kind == "book_appointment") S.DONE_BOOKED.text(lang) else S.DONE_ORDERED.text(lang))
                                        }
                                        .onFailure { card = null; say(S.COULD_NOT.text(lang)) }
                                    busy = false
                                }
                            },
                            onNo = {
                                busy = true
                                scope.launch {
                                    runCatching { vm.api.cancel(c.id) }
                                    card = null
                                    say(S.CANCELLED.text(lang))
                                    busy = false
                                }
                            },
                        )
                    }
                }
            }

            // Glass composer bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(shape = RoundedCornerShape(24.dp), elevation = 8.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(56.dp)
                        .shadow(6.dp, CircleShape, ambientColor = SaathiColors.Shadow, spotColor = SaathiColors.Shadow)
                        .clip(CircleShape)
                        .background(
                            if (status == TalkStatus.LISTENING) {
                                Brush.verticalGradient(listOf(SaathiColors.AmberAccent, SaathiColors.Amber))
                            } else {
                                Brush.verticalGradient(listOf(SaathiColors.GreenMid, SaathiColors.GreenOrbBottom))
                            },
                        )
                        .clickable {
                            if (status == TalkStatus.LISTENING) {
                                speech.stopListening()
                                status = TalkStatus.IDLE
                            } else {
                                startListening()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Mic, contentDescription = S.TAP_MIC.text(lang), tint = Color.White, modifier = Modifier.size(28.dp))
                }

                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    placeholder = { Text(S.TYPE_HERE.text(lang), fontSize = 15.sp) },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitTyped() }),
                    singleLine = true,
                    colors = saathiFieldColors(),
                )

                if (typed.isNotBlank()) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SaathiColors.Green)
                            .clickable { submitTyped() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = S.SEND.text(lang), tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }

            ButtonRow {
                OutlineBigButton(
                    text = (if (slow) S.SPEAK_NORMAL else S.SPEAK_SLOWER).text(lang),
                    modifier = Modifier.weight(1f),
                ) {
                    slow = !slow
                    vm.updateSpeakSlower(slow)
                    if (lastReply.isNotEmpty()) {
                        scope.launch {
                            status = TalkStatus.SPEAKING
                            speech.speak(lastReply, lang, if (slow) 0.75f else 0.95f)
                            status = TalkStatus.IDLE
                        }
                    }
                }
                BigButton(
                    text = S.TALK_PERSON.text(lang),
                    modifier = Modifier.weight(1f),
                    enabled = family != null,
                    icon = Icons.Outlined.Phone,
                ) { family?.let { Sos.dial(context, it.phone) } }
            }
        }
    }
}
