package app.saathi.elder.alarms

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.data.Lang
import app.saathi.elder.data.ServerSettings
import app.saathi.elder.ui.SaathiColors
import app.saathi.elder.ui.SaathiShapes
import app.saathi.elder.ui.SaathiTheme
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The full-screen medicine alarm. It opens over the lock screen, rings on the alarm volume, and has two big buttons.
 * It talks only to RingActions, so it does not depend on the rest of the app or on the network.
 * Back or the 60-second timeout silences it but does NOT count as taken: the next reminder still comes.
 */
class RingActivity : ComponentActivity() {
    private lateinit var ringer: Ringer
    private var ring by mutableStateOf<Ringing?>(null)

    /** One ring on screen. A new reminder for the same dose replaces it (new [token], so the sound restarts). */
    private data class Ringing(val info: RingInfo, val token: Long = System.nanoTime())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        ringer = Ringer(this)
        val info = RingInfo.from(intent)
        if (info == null) { finish(); return }
        val ledger = RingLedger(this)
        if (ledger.isTaken(ledger.key(info.date, info.time))) { finish(); return }
        accept(info)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = silenceAndLeave()
        })

        val text = RingTexts.of(Lang.from(ServerSettings(this).langCode))
        setContent {
            SaathiTheme {
                val now = ring
                if (now != null) {
                    var done by remember(now.token) { mutableStateOf<String?>(null) }
                    // The sound: eases in on the first ring, full at once on later ones, quiet after a minute.
                    LaunchedEffect(now.token) {
                        ringer.start(now.info.level)
                        for (s in 0..RingPolicy.SCREEN_RING_SECONDS) {
                            ringer.setVolume(RingPolicy.volume(now.info.level, s))
                            delay(1_000)
                        }
                        ringer.stop()
                    }
                    // If she already took it somewhere else (the home screen), say nothing and go.
                    LaunchedEffect(now.token) {
                        if (RingActions.takenOnServer(applicationContext, now.info)) { ringer.stop(); finish() }
                    }
                    LaunchedEffect(done) {
                        if (done != null) { delay(1_800); finish() }
                    }
                    val ledgerNow = RingLedger(this@RingActivity)
                    val canSnooze = RingPolicy.canSnooze(ledgerNow.snoozes(ledgerNow.key(now.info.date, now.info.time)))
                    RingScreen(
                        info = now.info, text = text, canSnooze = canSnooze, done = done,
                        onTaken = { ringer.stop(); RingActions.taken(this@RingActivity, now.info); done = text.thanks },
                        onLater = { ringer.stop(); if (RingActions.later(this@RingActivity, now.info)) done = text.snoozed },
                    )
                }
            }
        }
    }

    /** The next reminder for a dose arrives while this screen is still open (singleTask): show it and ring again. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val info = RingInfo.from(intent) ?: return
        val ledger = RingLedger(this)
        if (ledger.isTaken(ledger.key(info.date, info.time))) { finish(); return }
        accept(info)
    }

    private fun accept(info: RingInfo) {
        // The loud notification would keep ringing under this screen. The screen has its own sound now.
        RingNotifier.cancel(this, info.time)
        ring = Ringing(info)
    }

    private fun silenceAndLeave() {
        ringer.stop()
        ring?.info?.let { RingNotifier.showQuiet(this, it) }
        finish()
    }

    override fun onDestroy() {
        ringer.stop()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun RingScreen(
    info: RingInfo,
    text: RingText,
    canSnooze: Boolean,
    done: String?,
    onTaken: () -> Unit,
    onLater: () -> Unit,
) {
    val clock = remember(info.time) {
        runCatching { LocalTime.parse(info.time).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)) }.getOrDefault(info.time)
    }
    Column(
        Modifier.fillMaxSize().background(SaathiColors.Bg).padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text.title, color = SaathiColors.Amber, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(clock, color = SaathiColors.Green, fontSize = 64.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            info.names.forEach {
                Text(it, color = SaathiColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp))
            }
            if (done == null) {
                if (info.level > 0) {
                    Spacer(Modifier.height(20.dp))
                    Text(text.reminderOf(info.level + 1), color = SaathiColors.Amber, fontSize = 22.sp, textAlign = TextAlign.Center)
                }
                if (RingPolicy.isLastLevel(info.level)) {
                    Spacer(Modifier.height(8.dp))
                    Text(text.lastWarning, color = SaathiColors.Amber, fontSize = 20.sp, lineHeight = 28.sp, textAlign = TextAlign.Center)
                }
            } else {
                Spacer(Modifier.height(28.dp))
                Text(done, color = SaathiColors.Green, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
        if (done == null) {
            Button(
                onClick = onTaken, shape = SaathiShapes.Pill,
                colors = ButtonDefaults.buttonColors(containerColor = SaathiColors.Green, contentColor = SaathiColors.InkOnGreen),
                modifier = Modifier.fillMaxWidth().height(96.dp),
            ) { Text(text.taken, fontSize = 34.sp, fontWeight = FontWeight.Bold) }
            if (canSnooze) {
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onLater, shape = SaathiShapes.Pill,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SaathiColors.Text),
                    modifier = Modifier.fillMaxWidth().height(72.dp),
                ) { Text(text.later, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                Text(text.laterNote, color = SaathiColors.Muted, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
