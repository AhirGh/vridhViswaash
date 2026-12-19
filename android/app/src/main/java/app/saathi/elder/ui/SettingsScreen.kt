package app.saathi.elder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.alarms.Alarms
import kotlinx.coroutines.launch

/** Setup for the family member installing the app. English on purpose. */
@Composable
fun SettingsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(vm.settings.baseUrl) }
    var check by remember { mutableStateOf("") }
    var alarms by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Setup", color = SaathiColors.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold)

        Text("Saathi server", color = SaathiColors.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text("Emulator: http://10.0.2.2:8787. Real phone: your laptop's Wi-Fi address, for example http://192.168.1.5:8787.", color = SaathiColors.Muted, fontSize = 14.sp)
        OutlinedTextField(value = url, onValueChange = { url = it }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        BigButton("Save and test", Modifier.fillMaxWidth()) {
            vm.settings.baseUrl = url
            check = "Checking…"
            scope.launch {
                check = runCatching { vm.api.state() }
                    .map { "Connected. ${it.elder.name}'s data loaded. Assistant: ${it.mode}." }
                    .getOrElse { "Could not reach the server. Is it running, and is the phone on the same Wi-Fi?" }
                vm.refresh()
            }
        }
        if (check.isNotEmpty()) Text(check, color = SaathiColors.Text, fontSize = 15.sp)

        Text("Account", color = SaathiColors.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(
            vm.accountEmail?.let { "Signed in as $it. Her data is saved under this Google account." }
                ?: "Not signed in. Sign-in is only needed when the server asks for it.",
            color = SaathiColors.Muted, fontSize = 14.sp,
        )
        if (vm.accountEmail != null) {
            OutlineBigButton("Sign out", Modifier.fillMaxWidth()) { vm.signOut() }
        }

        Text("Medicine alarms", color = SaathiColors.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Alarms ring even when Saathi is closed. On Xiaomi, Realme, Vivo and Oppo phones also set Saathi's battery use to \"No restrictions\", or alarms may not ring.",
            color = SaathiColors.Muted, fontSize = 14.sp,
        )
        OutlineBigButton("Set alarms now", Modifier.fillMaxWidth()) {
            val meds = vm.state?.medicinesToday
            if (meds == null) alarms = "Load medicines first (check the server)."
            else {
                Alarms.schedule(context, meds)
                alarms = "${Alarms.upcoming(Alarms.slotsFor(meds)).size} alarms set for the next 7 days."
            }
        }
        if (alarms.isNotEmpty()) Text(alarms, color = SaathiColors.Text, fontSize = 15.sp)

        OutlineBigButton("Done", Modifier.fillMaxWidth()) { vm.screen = AppViewModel.Screen.HOME }
    }
}
