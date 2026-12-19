package app.saathi.elder.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.data.Lang
import app.saathi.elder.data.nextDose
import app.saathi.elder.sos.Sos
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun greeting(): S {
    val h = ZonedDateTime.now(ZoneId.of("Asia/Kolkata")).hour
    return if (h < 12) S.MORNING else if (h < 17) S.AFTERNOON else S.EVENING
}

private fun today(lang: Lang): String =
    ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
        .format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag(lang.speechTag)))

private fun clock(lang: Lang, hhmm: String): String =
    java.time.LocalTime.parse(hhmm).format(DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag(lang.speechTag)))

/** The elder's home: one big mic, her next medicine, call family, doctor, SOS. Matches Main.dc.html. */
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

    val family = state.contacts.firstOrNull { it.role == "family" } ?: state.contacts.firstOrNull()
    val next = state.nextDose()
    val appt = state.appointments.firstOrNull()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(greeting().text(lang), color = SaathiColors.Muted, fontSize = 18.sp)
                Text(state.elder.name.substringBefore(' '), color = SaathiColors.Text, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                Text(today(lang), color = SaathiColors.Muted, fontSize = 16.sp)
            }
            LangPicker(lang) { vm.chooseLang(it) }
        }

        // Tap and speak
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(SaathiColors.Surface)
                .border(1.dp, SaathiColors.Border, RoundedCornerShape(28.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(128.dp).clip(CircleShape).background(SaathiColors.Green)
                    .semantics { contentDescription = S.TAP_SPEAK.text(lang) }
                    .clickable { vm.autoAsk = null; vm.screen = AppViewModel.Screen.TALK },
                contentAlignment = Alignment.Center,
            ) { Text("🎤", fontSize = 56.sp) }
            Text(S.TAP_SPEAK.text(lang), color = SaathiColors.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(S.TRY_HINT.text(lang, mapOf("family" to (family?.name ?: ""))), color = SaathiColors.Muted, fontSize = 15.sp)
        }

        // Real-time talk (a separate module: if it fails, the normal talk above still works)
        OutlineBigButton("🎙️ Live talk (new)", Modifier.fillMaxWidth()) { vm.screen = AppViewModel.Screen.LIVE }
        OutlineBigButton("📷 Scan a prescription", Modifier.fillMaxWidth()) { vm.screen = AppViewModel.Screen.SCAN }

        // Next medicine
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SaathiColors.GreenDeep)
                .border(1.dp, SaathiColors.GreenLine, RoundedCornerShape(24.dp)).padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (next == null) {
                Text(S.ALL_DONE.text(lang), color = SaathiColors.Green, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            } else {
                Text(
                    "${(if (next.isDue) S.DUE_NOW else S.NEXT).text(lang)} · ${clock(lang, next.time)}",
                    color = if (next.isDue) SaathiColors.Amber else SaathiColors.Green, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                )
                Text(next.items.joinToString(", ") { it.first.name }, color = SaathiColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                ButtonRow {
                    BigButton(S.TAKEN.text(lang), Modifier.weight(1f)) { vm.markDose(true) }
                    if (next.isDue) OutlineBigButton(S.LATER.text(lang), Modifier.weight(1f)) { vm.markDose(false) }
                }
            }
        }

        // Call family, doctor
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(S.CALL.text(lang, mapOf("name" to (family?.name ?: ""))), "📞", Modifier.weight(1f), enabled = family != null) {
                family?.let { Sos.dial(context, it.phone) }
            }
            if (appt != null) {
                Tile("${appt.doctorName}", "📅", Modifier.weight(1f)) { vm.autoAsk = null; vm.screen = AppViewModel.Screen.TALK }
            } else {
                Tile(S.BOOK_DOCTOR.text(lang), "📅", Modifier.weight(1f)) {
                    vm.autoAsk = S.ASK_DOCTOR.text(lang); vm.screen = AppViewModel.Screen.TALK
                }
            }
        }

        SosButton(lang, state.contacts, vm.api)

        Text(
            S.SETTINGS.text(lang),
            color = SaathiColors.Muted, fontSize = 14.sp,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { vm.screen = AppViewModel.Screen.SETTINGS }.padding(12.dp),
        )
    }
}

@Composable
private fun Tile(label: String, icon: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        modifier.heightIn(min = 92.dp).clip(RoundedCornerShape(22.dp)).background(SaathiColors.Surface)
            .border(BorderStroke(1.dp, SaathiColors.Border), RoundedCornerShape(22.dp))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(icon, fontSize = 26.sp)
        Spacer(Modifier.height(6.dp))
        Text(label, color = SaathiColors.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LangPicker(current: Lang, onPick: (Lang) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            current.label, color = SaathiColors.Text, fontSize = 15.sp,
            modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                .border(1.dp, SaathiColors.Border2, RoundedCornerShape(24.dp))
                .clickable { open = true }.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Lang.entries.forEach { l ->
                androidx.compose.material3.DropdownMenuItem(text = { Text(l.label, fontSize = 18.sp) }, onClick = { onPick(l); open = false })
            }
        }
    }
}
