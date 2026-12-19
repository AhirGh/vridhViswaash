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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.data.Contact
import app.saathi.elder.data.Lang
import app.saathi.elder.data.nextDose
import app.saathi.elder.sos.Sos
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val IST = ZoneId.of("Asia/Kolkata")

private fun greeting(): S {
    val h = ZonedDateTime.now(IST).hour
    return if (h < 12) S.MORNING else if (h < 17) S.AFTERNOON else S.EVENING
}

private fun today(lang: Lang): String =
    ZonedDateTime.now(IST).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag(lang.speechTag)))

private fun clock(lang: Lang, hhmm: String): String =
    java.time.LocalTime.parse(hhmm).format(DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag(lang.speechTag)))

private fun visitDay(lang: Lang, iso: String): String =
    Instant.parse(iso).atZone(IST).format(DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag(lang.speechTag)))

private fun visitTime(lang: Lang, iso: String): String =
    Instant.parse(iso).atZone(IST).format(DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag(lang.speechTag)))

/**
 * The dashboard, for whoever is signed in. Order is what she needs first: talk, then what is next today,
 * then her people, then help. Rows and thin lines, not a grid of cards.
 */
@Composable
fun HomeScreen(vm: AppViewModel) {
    val state = vm.state
    val lang = vm.lang
    val context = LocalContext.current

    if (state == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (vm.serverError) S.SERVER_DOWN.text(lang) else "…", color = SaathiColors.Muted, fontSize = 18.sp)
            Spacer(Modifier.height(16.dp))
            OutlineBigButton(S.SETTINGS.text(lang)) { vm.screen = AppViewModel.Screen.SETTINGS }
        }
        return
    }

    val next = state.nextDose()
    val appt = state.appointments.firstOrNull()
    val people = state.contacts.sortedBy { it.notifyOrder }.take(3)
    val initials = state.elder.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column {
                Text(greeting().text(lang), color = SaathiColors.Muted, fontSize = 18.sp)
                Text(state.elder.name.substringBefore(' '), color = SaathiColors.Text, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold)
                Text(today(lang), color = SaathiColors.Muted, fontSize = 16.sp)
            }
            Box(
                Modifier.size(56.dp).clip(CircleShape).border(1.dp, SaathiColors.Border2, CircleShape)
                    .clickable { vm.screen = AppViewModel.Screen.SETTINGS }
                    .semantics { contentDescription = S.SETTINGS.text(lang); role = Role.Button },
                contentAlignment = Alignment.Center,
            ) { Text(initials, color = SaathiColors.Green, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        }

        // All three languages, one tap, saved with her account.
        LanguageChoice(lang, Arrangement.Start) { vm.chooseLang(it) }

        // The voice ring: the way in to everything.
        Row(
            Modifier.fillMaxWidth().clip(SaathiShapes.Card).clickable { vm.screen = AppViewModel.Screen.LIVE }.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VoiceRing(96.dp, active = false, description = S.TALK_TO_SAATHI.text(lang))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(S.TALK_TO_SAATHI.text(lang), color = SaathiColors.Text, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                Text(S.SAY_WHAT.text(lang), color = SaathiColors.Muted, fontSize = 17.sp)
                Text(
                    S.TYPE_INSTEAD.text(lang), color = SaathiColors.Green, fontSize = 16.sp,
                    modifier = Modifier.heightIn(min = 48.dp).clickable { vm.autoAsk = null; vm.screen = AppViewModel.Screen.TALK }.padding(top = 12.dp),
                )
            }
        }

        Hairline()
        SectionLabel(S.TODAY.text(lang))

        if (next == null) {
            Text(S.ALL_DONE.text(lang), color = SaathiColors.Green, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                Text(
                    clock(lang, next.time), color = if (next.isDue) SaathiColors.Amber else SaathiColors.Green,
                    fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(92.dp),
                )
                Column {
                    Text(next.items.joinToString(", ") { it.first.name }, color = SaathiColors.Text, fontSize = 22.sp, lineHeight = 28.sp)
                    if (next.isDue) Text(S.DUE_NOW.text(lang), color = SaathiColors.Amber, fontSize = 16.sp)
                }
            }
            ButtonRow {
                BigButton(S.TAKEN.text(lang), Modifier.weight(1f)) { vm.markDose(true) }
                if (next.isDue) OutlineBigButton(S.LATER.text(lang), Modifier.weight(1f)) { vm.markDose(false) }
            }
        }

        if (appt != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                Text(visitDay(lang, appt.time), color = SaathiColors.Muted, fontSize = 19.sp, modifier = Modifier.width(92.dp))
                Text("${appt.doctorName}, ${visitTime(lang, appt.time)}", color = SaathiColors.Text, fontSize = 22.sp, lineHeight = 28.sp)
            }
        } else {
            Text(
                S.BOOK_DOCTOR.text(lang), color = SaathiColors.Green, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable {
                    vm.autoAsk = S.ASK_DOCTOR.text(lang); vm.screen = AppViewModel.Screen.TALK
                }.padding(vertical = 12.dp),
            )
        }

        OutlineBigButton(
            text = S.RX_FORM_BTN.text(lang),
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.EditNote,
        ) { vm.screen = AppViewModel.Screen.PRESCRIPTION_FORM }

        OutlineBigButton(
            text = "${S.METRICS_DASH_BTN.text(lang)} · ${state.medicineDiscipline.adherencePercent}%",
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Outlined.MonitorHeart,
        ) { vm.screen = AppViewModel.Screen.HEALTH_METRICS }

        Hairline()
        SectionLabel(S.YOUR_PEOPLE.text(lang))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            people.forEachIndexed { i, c -> PersonButton(c, highlighted = i == 0) { Sos.dial(context, c.phone) } }
            Column(
                Modifier.width(76.dp).clip(SaathiShapes.Small).clickable { vm.screen = AppViewModel.Screen.SCAN },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).border(1.dp, SaathiColors.Border2, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(28.dp)) }
                Text(S.SCAN_SHORT.text(lang), color = SaathiColors.Text, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
            }
        }

        Spacer(Modifier.height(6.dp))
        SosButton(lang, state.contacts, vm.api)
    }
}

/** One person in her circle: a round initial and a name. One tap calls. */
@Composable
private fun PersonButton(c: Contact, highlighted: Boolean, onCall: () -> Unit) {
    Column(
        Modifier.width(76.dp).clip(SaathiShapes.Small).clickable(onClick = onCall)
            .semantics { contentDescription = c.name; role = Role.Button },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(64.dp).clip(CircleShape)
                .background(if (highlighted) SaathiColors.GreenDeep else SaathiColors.Surface)
                .border(1.dp, if (highlighted) SaathiColors.GreenLine else SaathiColors.Border2, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(c.name.take(1).uppercase(), color = SaathiColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        Text(c.name.substringBefore(' '), color = SaathiColors.Text, fontSize = 15.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
    }
}
