package app.saathi.elder.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.alarms.Alarms
import kotlinx.coroutines.launch

/**
 * Settings as a plain list: a label, a value, a thin line. The last block is for the family member who set the app up,
 * so it stays in English.
 */
@Composable
fun SettingsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(vm.settings.baseUrl) }
    var check by remember { mutableStateOf("") }
    var alarms by remember { mutableStateOf("") }
    val name = vm.accountName ?: vm.state?.elder?.name

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(S.SETTINGS.text(lang), color = SaathiColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            RoundIconButton(Icons.Outlined.Close, S.CLOSE.text(lang)) { vm.screen = AppViewModel.Screen.HOME }
        }

        SectionLabel("Account", Modifier.padding(top = 12.dp))
        Hairline()
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name ?: "Not signed in", color = SaathiColors.Text, fontSize = 20.sp)
                vm.accountEmail?.let { Text(it, color = SaathiColors.Muted, fontSize = 15.sp) }
            }
            if (vm.accountEmail != null) {
                Text(
                    "Sign out", color = SaathiColors.Amber, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.heightIn(min = 48.dp).clickable { vm.signOut() }.padding(start = 16.dp, top = 12.dp),
                )
            }
        }

        SectionLabel("Language", Modifier.padding(top = 12.dp))
        Hairline()
        LanguageChoice(lang) { vm.chooseLang(it) }

        SectionLabel("Reminders", Modifier.padding(top = 12.dp))
        Hairline()
        Text(
            "Medicine alarms ring even when Saathi is closed. On Xiaomi, Realme, Vivo and Oppo phones also set Saathi's battery use to \"No restrictions\".",
            color = SaathiColors.Muted, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(vertical = 6.dp),
        )
        OutlineBigButton("Set alarms now", Modifier.fillMaxWidth()) {
            val meds = vm.state?.medicinesToday
            alarms = if (meds == null) "Load your medicines first (check the server)."
            else {
                Alarms.schedule(context, meds, force = true)
                "${Alarms.upcoming(Alarms.slotsFor(meds)).size} alarms set for the next 7 days."
            }
        }
        if (alarms.isNotEmpty()) Text(alarms, color = SaathiColors.Text, fontSize = 16.sp)
        OutlineBigButton("Try the ringing screen", Modifier.fillMaxWidth()) { Alarms.testRing(context) }

        SectionLabel("For the family member who set this up", Modifier.padding(top = 16.dp))
        Hairline()
        Text(
            "Server address. Emulator: http://10.0.2.2:8787. Phone on USB: http://localhost:8787. Phone on Wi-Fi: your laptop's address.",
            color = SaathiColors.Muted, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(vertical = 6.dp),
        )
        OutlinedTextField(
            value = url, onValueChange = { url = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SaathiColors.Green, unfocusedBorderColor = SaathiColors.Border2,
                focusedTextColor = SaathiColors.Text, unfocusedTextColor = SaathiColors.Text, cursorColor = SaathiColors.Green,
            ),
        )
        OutlineBigButton("Save and test", Modifier.fillMaxWidth()) {
            vm.settings.baseUrl = url
            check = "Checking…"
            scope.launch {
                check = runCatching { vm.api.state() }
                    .map { "Connected. ${it.elder.name}'s data loaded. Assistant: ${it.mode}." }
                    .getOrElse { "Could not reach the server. Is it running, and is the phone linked to it?" }
                vm.refresh()
            }
        }
        if (check.isNotEmpty()) Text(check, color = SaathiColors.Text, fontSize = 16.sp)

        BigButton(S.BACK_HOME.text(lang), Modifier.fillMaxWidth().padding(top = 16.dp)) { vm.screen = AppViewModel.Screen.HOME }
    }
}
