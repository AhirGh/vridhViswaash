package app.saathi.elder.ui

import android.speech.SpeechRecognizer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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

private enum class Status { IDLE, LISTENING, THINKING, SPEAKING }
private data class Msg(val fromMe: Boolean, val text: String)

/** The talking screen: listen, ask the server, speak the reply, show a yes/no card for anything that spends money or time. */
@Composable
fun TalkScreen(vm: AppViewModel) {
    val lang = vm.lang
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val speech = remember { Speech(context) }
    val msgs = remember { mutableStateListOf<Msg>() }
    val listState = rememberLazyListState()
    var status by remember { mutableStateOf(Status.IDLE) }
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
        msgs += Msg(false, text)
        lastReply = text
        status = Status.SPEAKING
        speech.speak(text, lang, if (slow) 0.75f else 0.95f)
        status = Status.IDLE
    }

    lateinit var startListening: () -> Unit

    suspend fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        speech.stopListening()
        msgs += Msg(true, clean)
        status = Status.THINKING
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
        status = Status.LISTENING
        speech.listen(
            lang,
            onPartial = { interim = it },
            onFinal = { interim = ""; emptyTries = 0; scope.launch { send(it) } },
            onError = { code ->
                status = Status.IDLE
                interim = ""
                when (code) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> problem = S.MIC_BLOCKED
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> emptyTries++
                    else -> problem = problem ?: S.NO_SPEECH
                }
            },
        )
    }

    // Greet, then either ask what the home screen requested or start listening.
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
        Status.LISTENING -> S.LISTENING; Status.THINKING -> S.THINKING; Status.SPEAKING -> S.SPEAKING; Status.IDLE -> S.TAP_MIC
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(S.TALK_TITLE.text(lang), color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            RoundIconButton(androidx.compose.material.icons.Icons.Outlined.Close, S.CLOSE.text(lang)) { vm.screen = AppViewModel.Screen.HOME }
        }
        Text(statusText.text(lang), color = SaathiColors.Muted, fontSize = 16.sp, modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        problem?.let {
            Text(it.text(lang), color = SaathiColors.Amber, fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SaathiColors.AmberBg).padding(12.dp))
        }

        LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(msgs) { m -> Bubble(m) }
            if (interim.isNotEmpty()) item { Bubble(Msg(true, interim), faded = true) }
            card?.let { c ->
                item {
                    ConfirmCard(c, lang, busy,
                        onYes = {
                            busy = true
                            scope.launch {
                                speech.stopListening()
                                runCatching { vm.api.confirm(c.id) }
                                    .onSuccess { card = null; vm.refresh(); say(if (c.kind == "book_appointment") S.DONE_BOOKED.text(lang) else S.DONE_ORDERED.text(lang)) }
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
                        })
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(84.dp).clip(CircleShape)
                    .background(if (status == Status.LISTENING) SaathiColors.GreenMid else SaathiColors.Green)
                    .clickable { if (status == Status.LISTENING) { speech.stopListening(); status = Status.IDLE } else startListening() },
                contentAlignment = Alignment.Center,
            ) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Mic, contentDescription = S.TAP_MIC.text(lang), tint = SaathiColors.InkOnGreen, modifier = Modifier.size(40.dp)) }
            OutlinedTextField(
                value = typed, onValueChange = { typed = it },
                placeholder = { Text(S.TYPE_HERE.text(lang)) },
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    val t = typed
                    typed = ""
                    // Close the keyboard so the answer and the yes/no card are not hidden behind it.
                    keyboard?.hide()
                    focusManager.clearFocus()
                    scope.launch { send(t) }
                }),
                singleLine = true,
            )
        }
        ButtonRow {
            OutlineBigButton(
                (if (slow) S.SPEAK_NORMAL else S.SPEAK_SLOWER).text(lang), Modifier.weight(1f),
            ) {
                slow = !slow
                vm.updateSpeakSlower(slow)
                if (lastReply.isNotEmpty()) scope.launch { status = Status.SPEAKING; speech.speak(lastReply, lang, if (slow) 0.75f else 0.95f); status = Status.IDLE }
            }
            BigButton(S.TALK_PERSON.text(lang), Modifier.weight(1f), enabled = family != null) { family?.let { Sos.dial(context, it.phone) } }
        }
    }
}

@Composable
private fun Bubble(m: Msg, faded: Boolean = false) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (m.fromMe) Alignment.CenterEnd else Alignment.CenterStart) {
        Text(
            m.text, color = SaathiColors.Text, fontSize = 20.sp, lineHeight = 28.sp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .clip(RoundedCornerShape(22.dp))
                .background(if (m.fromMe) SaathiColors.GreenDeep else SaathiColors.Surface)
                .border(1.dp, if (m.fromMe) SaathiColors.GreenLine else SaathiColors.Border, RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 13.dp),
            maxLines = 12,
        )
    }
    @Suppress("UNUSED_EXPRESSION") faded
}
