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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.saathi.elder.data.Lang
import app.saathi.elder.data.ServerSettings
import app.saathi.elder.ui.BigButton
import app.saathi.elder.ui.OutlineBigButton
import app.saathi.elder.ui.SaathiColors
import app.saathi.elder.ui.SaathiGlassBackdrop
import app.saathi.elder.ui.SaathiShapes
import app.saathi.elder.ui.SaathiTheme
import app.saathi.elder.ui.SaathiTime
import app.saathi.elder.ui.saathiCautionCard
import app.saathi.elder.ui.saathiGlassCard
import app.saathi.elder.ui.saathiMintCard
import kotlinx.coroutines.delay

/**
 * Full-screen medicine alarm migrated to Saathi Glass (bright mint-white glass for immediate daylight/morning readability).
 * Opens over the lock screen and talks only to RingActions.
 */
class RingActivity : ComponentActivity() {
    private lateinit var ringer: Ringer
    private var ring by mutableStateOf<Ringing?>(null)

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

        val lang = Lang.from(ServerSettings(this).langCode)
        val text = RingTexts.of(lang)
        setContent {
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
            SaathiTheme {
                SaathiGlassBackdrop(Modifier.fillMaxSize().safeDrawingPadding()) {
                    val now = ring
                    if (now != null) {
                        var done by remember(now.token) { mutableStateOf<String?>(null) }
                        LaunchedEffect(now.token) {
                            ringer.start(now.info.level)
                            for (s in 0..RingPolicy.SCREEN_RING_SECONDS) {
                                ringer.setVolume(RingPolicy.volume(now.info.level, s))
                                delay(1_000)
                            }
                            ringer.stop()
                        }
                        LaunchedEffect(now.token) {
                            if (RingActions.takenOnServer(applicationContext, now.info)) { ringer.stop(); finish() }
                        }
                        LaunchedEffect(done) {
                            if (done != null) { delay(1_800); finish() }
                        }
                        val ledgerNow = RingLedger(this@RingActivity)
                        val canSnooze = RingPolicy.canSnooze(ledgerNow.snoozes(ledgerNow.key(now.info.date, now.info.time)))
                        RingScreen(
                            info = now.info,
                            lang = lang,
                            text = text,
                            canSnooze = canSnooze,
                            done = done,
                            onTaken = { ringer.stop(); RingActions.taken(this@RingActivity, now.info); done = text.thanks },
                            onLater = { ringer.stop(); if (RingActions.later(this@RingActivity, now.info)) done = text.snoozed },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val info = RingInfo.from(intent) ?: return
        val ledger = RingLedger(this)
        if (ledger.isTaken(ledger.key(info.date, info.time))) { finish(); return }
        accept(info)
    }

    private fun accept(info: RingInfo) {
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
    lang: Lang,
    text: RingText,
    canSnooze: Boolean,
    done: String?,
    onTaken: () -> Unit,
    onLater: () -> Unit,
) {
    val clock = remember(info.time, lang) { SaathiTime.formatSlot(lang, info.time) }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(
                        SaathiShapes.Hero,
                        elevation = 20.dp,
                        topAlpha = 0.92f,
                        bottomAlpha = 0.80f,
                    )
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    Modifier
                        .clip(SaathiShapes.Pill)
                        .background(SaathiColors.AmberBg)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = SaathiColors.Amber, modifier = Modifier.size(20.dp))
                    Text(text.title, color = SaathiColors.Amber, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                }

                Box(
                    Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .saathiMintCard(RoundedCornerShape(22.dp), elevation = 6.dp)
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                ) {
                    Text(clock, color = SaathiColors.Green, fontSize = 44.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }

                info.names.forEach { med ->
                    Text(
                        SaathiTime.nonBreakingDose(med),
                        color = SaathiColors.Text,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }

                if (done == null) {
                    if (info.level > 0 || RingPolicy.isLastLevel(info.level)) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .saathiCautionCard(SaathiShapes.Small, elevation = 2.dp)
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (info.level > 0) {
                                Text(text.reminderOf(info.level + 1), color = SaathiColors.Amber, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                            if (RingPolicy.isLastLevel(info.level)) {
                                Text(text.lastWarning, color = SaathiColors.Amber, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                } else {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .saathiMintCard(SaathiShapes.Small, elevation = 2.dp)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(24.dp))
                        Text(
                            " $done",
                            color = SaathiColors.GreenDark,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        if (done == null) {
            Spacer(Modifier.height(14.dp))
            BigButton(
                text = text.taken,
                modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
                icon = Icons.Outlined.Check,
                shape = SaathiShapes.Pill,
                onClick = onTaken,
            )
            if (canSnooze) {
                Spacer(Modifier.height(12.dp))
                OutlineBigButton(
                    text = text.later,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp),
                    icon = Icons.Outlined.Schedule,
                    shape = SaathiShapes.Pill,
                    onClick = onLater,
                )
                Text(
                    text.laterNote,
                    color = SaathiColors.Muted,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
