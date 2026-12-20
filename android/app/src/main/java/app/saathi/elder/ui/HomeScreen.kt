package app.saathi.elder.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.data.Lang
import app.saathi.elder.data.nextDose
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val IST = ZoneId.of("Asia/Kolkata")

private fun greeting(): S {
    val h = ZonedDateTime.now(IST).hour
    return if (h < 12) S.MORNING else if (h < 17) S.AFTERNOON else S.EVENING
}

private fun todayDateLine(lang: Lang): String =
    SaathiTime.digits(
        lang,
        ZonedDateTime.now(IST).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag(lang.speechTag))),
    )

private fun visitSummary(lang: Lang, iso: String): String =
    runCatching {
        SaathiTime.digits(
            lang,
            Instant.parse(iso).atZone(IST).format(DateTimeFormatter.ofPattern("EEE · h:mm a", Locale.forLanguageTag(lang.speechTag))),
        )
    }.getOrDefault("")

private fun formatDuration(lang: Lang, minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    val parts = buildList {
        if (h > 0) add(
            when (lang) {
                Lang.BN -> "${SaathiTime.digits(lang, h.toString())} ঘণ্টা"
                Lang.HI -> "$h घंटे"
                Lang.EN -> "${h}h"
            },
        )
        if (m > 0) add(
            when (lang) {
                Lang.BN -> "${SaathiTime.digits(lang, m.toString())} মিনিট"
                Lang.HI -> "$m मिनट"
                Lang.EN -> "${m}m"
            },
        )
    }
    return parts.joinToString(" ")
}

/**
 * Saathi Glass Home: Greeting -> Hero Glass Talk Card -> Compact Dose Card -> Rx/Health Shortcuts -> SOS Hold Bar.
 */
@Composable
fun HomeScreen(vm: AppViewModel) {
    val state = vm.state
    val lang = vm.lang

    if (state == null) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SaathiMark(34.dp)
                Text(
                    if (vm.serverError) S.SERVER_DOWN.text(lang) else S.CONNECTING.text(lang),
                    color = SaathiColors.Muted,
                    fontSize = 17.sp,
                )
                BigButton(S.START_AGAIN.text(lang), Modifier.fillMaxWidth()) { vm.refresh() }
                OutlineBigButton(S.SETTINGS.text(lang), Modifier.fillMaxWidth()) {
                    vm.navigateTo(AppViewModel.Screen.SETTINGS)
                }
            }
        }
        return
    }

    val next = state.nextDose()
    val appt = state.appointments.firstOrNull()
    val firstName = state.elder.name.substringBefore(' ').ifBlank { vm.accountName?.substringBefore(' ').orEmpty() }
    val nowIst = ZonedDateTime.now(IST).toLocalTime()
    val lateMinutes = if (next != null) {
        runCatching { ChronoUnit.MINUTES.between(LocalTime.parse(next.time), nowIst).toInt() }.getOrDefault(0)
    } else 0
    val isOverdue = next != null && next.isDue && lateMinutes > 60
    val isSnoozed = next != null && next.items.any { it.second.status == "snoozed" }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Greeting header (matches .greet in index.html, plus optional appointment badge)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${greeting().text(lang)} · ${todayDateLine(lang)}",
                    color = SaathiColors.Muted,
                    fontSize = 14.sp,
                )
                Text(
                    firstName,
                    color = SaathiColors.Text,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (appt != null) {
                Row(
                    Modifier
                        .clip(SaathiShapes.Pill)
                        .background(SaathiColors.GreenDeep)
                        .border(1.dp, SaathiColors.GreenLine, SaathiShapes.Pill)
                        .clickable { vm.navigateTo(AppViewModel.Screen.PEOPLE) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = SaathiColors.GreenDark, modifier = Modifier.size(15.dp))
                    Text(
                        "${appt.doctorName} · ${visitSummary(lang, appt.time)}",
                        color = SaathiColors.GreenDark,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Hero Square Glass Talk Card (L2 floating glass surface)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 250.dp, max = 324.dp)
                .saathiGlassCard(
                    shape = SaathiShapes.Hero,
                    elevation = 18.dp,
                    topAlpha = 0.90f,
                    bottomAlpha = 0.78f,
                )
                .clickable { vm.navigateTo(AppViewModel.Screen.LIVE) }
                .padding(horizontal = 18.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Soft emerald inner aura behind the orb
            Canvas(Modifier.matchParentSize()) {
                val c = Offset(size.width / 2f, size.height * 0.34f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x5219C28D), Color.Transparent),
                        center = c,
                        radius = size.minDimension * 0.50f,
                    ),
                    radius = size.minDimension * 0.50f,
                    center = c,
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SaathiVoiceOrb(
                    haloSize = 126.dp,
                    orbSize = 98.dp,
                    active = false,
                    description = S.TALK_TO_SAATHI.text(lang),
                    onClick = { vm.navigateTo(AppViewModel.Screen.LIVE) },
                )
                Text(
                    S.TALK_TO_SAATHI.text(lang),
                    color = SaathiColors.Text,
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    S.SAY_WHAT.text(lang),
                    color = SaathiColors.Muted,
                    fontSize = 16.sp,
                )
                // Type instead pill inside hero card (.typebtn)
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .border(1.dp, SaathiColors.Border, RoundedCornerShape(24.dp))
                        .clickable {
                            vm.autoAsk = null
                            vm.navigateTo(AppViewModel.Screen.TALK)
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Keyboard, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(20.dp))
                    Text(
                        S.TYPE_INSTEAD.text(lang),
                        color = SaathiColors.Green,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Compact Dose Card (L1/L2 frosted glass — warm amber when due, rose-crimson when overdue)
        val doseModifier = when {
            isOverdue -> Modifier.fillMaxWidth().saathiUrgentCard(SaathiShapes.Card)
            next != null && next.isDue -> Modifier.fillMaxWidth().saathiCautionCard(SaathiShapes.Card)
            else -> Modifier.fillMaxWidth().saathiGlassCard(SaathiShapes.Card)
        }
        Column(
            doseModifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (next != null && next.isDue) {
                val medNames = next.items.joinToString(", ") { (m, _) ->
                    val label = if (m.dose.isNotBlank() && !m.name.contains(m.dose, ignoreCase = true)) {
                        "${m.name} · ${m.dose}"
                    } else m.name
                    SaathiTime.nonBreakingDose(label)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        Modifier
                            .clip(SaathiShapes.Chip)
                            .background(SaathiColors.AmberBg)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = SaathiColors.Amber, modifier = Modifier.size(16.dp))
                        Text(
                            SaathiTime.formatSlot(lang, next.time),
                            color = SaathiColors.Amber,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = when {
                            isOverdue -> "${S.OVERDUE.text(lang)} · ${formatDuration(lang, lateMinutes)}"
                            isSnoozed -> S.SNOOZED_HINT.text(lang)
                            else -> S.DUE_NOW.text(lang)
                        },
                        color = if (isOverdue) SaathiColors.Red else SaathiColors.Amber,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    medNames,
                    color = SaathiColors.Text,
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                ButtonRow {
                    BigButton(
                        text = S.TAKEN.text(lang),
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Check,
                    ) { vm.markDose(true) }
                    OutlineBigButton(
                        text = S.LATER.text(lang),
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Schedule,
                    ) { vm.markDose(false) }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(20.dp))
                    Text(
                        if (next != null) S.NO_DOSE_DUE_NOW.text(lang) else S.ALL_DONE.text(lang),
                        color = SaathiColors.Green,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (next != null) {
                    val medNames = next.items.joinToString(", ") { (m, _) ->
                        SaathiTime.nonBreakingDose(m.name)
                    }
                    Text(
                        S.NEXT_DOSE_LINE.text(
                            lang,
                            mapOf("time" to SaathiTime.formatSlot(lang, next.time), "meds" to medNames),
                        ),
                        color = SaathiColors.Muted,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                    )
                }
            }
        }

        // PR #3 Quick Access Glass Pills (keeps new Prescription Form & Health Metrics 1 tap away)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HomeQuickPill(
                text = S.RX_FORM_SHORT.text(lang),
                icon = Icons.Outlined.EditNote,
                modifier = Modifier.weight(1f),
            ) { vm.navigateTo(AppViewModel.Screen.PRESCRIPTION_FORM) }

            HomeQuickPill(
                text = S.METRICS_SHORT.text(
                    lang,
                    mapOf("p" to SaathiTime.digits(lang, state.medicineDiscipline.adherencePercent.toString())),
                ),
                icon = Icons.Outlined.MonitorHeart,
                modifier = Modifier.weight(1f),
            ) { vm.navigateTo(AppViewModel.Screen.HEALTH_METRICS) }
        }

        // Crimson SOS hold bar
        SosButton(lang, state.contacts, vm.api)
    }
}

@Composable
private fun HomeQuickPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .heightIn(min = 52.dp)
            .saathiGlassCard(shape = RoundedCornerShape(18.dp), elevation = 6.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text,
            color = SaathiColors.GreenDark,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
