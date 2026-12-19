package app.saathi.elder.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import app.saathi.elder.alarms.Alarms
import app.saathi.elder.data.Lang
import kotlinx.coroutines.launch

private enum class SettingsSheet { SIGN_OUT, PIN, SERVER }

private fun hasAlarmAndNotifPerm(context: Context): Boolean {
    val notifOk = NotificationManagerCompat.from(context).areNotificationsEnabled()
    val alarmOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.canScheduleExactAlarms() || true // setAlarmClock works without SCHEDULE_EXACT_ALARM
    } else true
    return notifOk && alarmOk
}

private fun isBatteryUnrestricted(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

/**
 * Saathi Glass Settings tab (matches #settings in index.html):
 * 1. Account card + Sign out confirmation sheet
 * 2. Language dropdown card (Bangla, Hindi, English all live)
 * 3. Reminders card with live Notification & Battery status badges + Set alarms / Test alarm screen
 * 4. Family-PIN protected Server setup card -> PIN sheet -> Server setup sheet
 */
@Composable
fun SettingsScreen(vm: AppViewModel, standalone: Boolean = false) {
    val context = LocalContext.current
    val lang = vm.lang
    val scope = rememberCoroutineScope()
    val name = vm.accountName ?: vm.state?.elder?.name
    var langExpanded by remember { mutableStateOf(false) }
    var alarmsMsg by remember { mutableStateOf("") }
    var sheet by remember { mutableStateOf<SettingsSheet?>(null) }

    val alarmPermOk = remember(vm.screen) { hasAlarmAndNotifPerm(context) }
    val batteryOk = remember(vm.screen) { isBatteryUnrestricted(context) }

    Column(Modifier.fillMaxSize()) {
        SaathiTopBar(title = S.SETTINGS.text(lang)) {
            if (standalone) {
                RoundIconButton(Icons.Outlined.Close, S.CLOSE.text(lang)) {
                    vm.screen = AppViewModel.Screen.HOME
                }
            }
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Account Card
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CardTitleRow(Icons.Outlined.Person, S.ACCOUNT_CARD.text(lang))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            name ?: S.NOT_SIGNED_IN.text(lang),
                            color = SaathiColors.Text,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        vm.accountEmail?.let {
                            Text(it, color = SaathiColors.Muted, fontSize = 14.sp)
                        }
                    }
                    if (vm.accountEmail != null) {
                        OutlinedButton(
                            onClick = { sheet = SettingsSheet.SIGN_OUT },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, SaathiColors.Green),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 44.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = SaathiColors.GreenDark,
                            ),
                        ) {
                            Text(S.SIGN_OUT.text(lang), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 2. Language Card (dropdown with all 3 languages live)
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CardTitleRow(Icons.Outlined.Language, S.LANGUAGE_CARD.text(lang))
                LanguageDropdownCard(
                    current = lang,
                    expanded = langExpanded,
                    onToggle = { langExpanded = !langExpanded },
                    onPick = { picked ->
                        vm.chooseLang(picked)
                        langExpanded = false
                    },
                )
            }

            // 3. Reminders & Permissions Card
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CardTitleRow(Icons.Outlined.Notifications, S.REMINDERS_CARD.text(lang))
                Text(
                    S.REMINDERS_DESC.text(lang),
                    color = SaathiColors.Muted,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                )
                PermStatusRow(label = S.ALARM_PERM_LABEL.text(lang), ok = alarmPermOk, lang = lang) {
                    if (!alarmPermOk) {
                        runCatching {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    }
                }
                PermStatusRow(label = S.BATTERY_PERM_LABEL.text(lang), ok = batteryOk, lang = lang) {
                    if (!batteryOk) {
                        runCatching {
                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    }
                }

                BigButton(
                    text = S.SET_ALARMS_NOW.text(lang),
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Outlined.NotificationsActive,
                ) {
                    val meds = vm.state?.medicinesToday
                    alarmsMsg = if (meds == null) {
                        S.SERVER_DOWN.text(lang)
                    } else {
                        Alarms.schedule(context, meds, force = true)
                        "${Alarms.upcoming(Alarms.slotsFor(meds)).size} alarms set for the next 7 days."
                    }
                }
                if (alarmsMsg.isNotEmpty()) {
                    Text(alarmsMsg, color = SaathiColors.GreenDark, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                OutlineBigButton(
                    text = S.TEST_RING_BTN.text(lang),
                    modifier = Modifier.fillMaxWidth(),
                ) { Alarms.testRing(context) }
            }

            // 4. For Family Members (PIN-protected Server Setup)
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CardTitleRow(Icons.Outlined.Lock, S.FAMILY_SECTION.text(lang))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(SaathiShapes.Small)
                        .background(Color.White)
                        .border(1.dp, SaathiColors.Border, SaathiShapes.Small)
                        .clickable { sheet = if (standalone) SettingsSheet.SERVER else SettingsSheet.PIN }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (standalone) S.SERVER_SETUP_OPEN.text(lang) else S.SERVER_SETUP_ROW.text(lang),
                        color = SaathiColors.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = SaathiColors.Muted)
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }

    sheet?.let { activeSheet ->
        Dialog(
            onDismissRequest = { sheet = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            SaathiBottomSheet(onDismiss = { sheet = null }) {
                when (activeSheet) {
                    SettingsSheet.SIGN_OUT -> {
                        Text(S.SIGN_OUT_TITLE.text(lang), color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(S.SIGN_OUT_DESC.text(lang), color = SaathiColors.Muted, fontSize = 15.sp, lineHeight = 22.sp)
                        ButtonRow {
                            OutlineBigButton(S.CANCEL.text(lang), Modifier.weight(1f)) { sheet = null }
                            DangerBigButton(S.SIGN_OUT.text(lang), Modifier.weight(1f)) {
                                sheet = null
                                vm.signOut()
                            }
                        }
                    }

                    SettingsSheet.PIN -> {
                        var pin by remember { mutableStateOf("") }
                        var pinErr by remember { mutableStateOf<String?>(null) }

                        Text(S.PIN_TITLE.text(lang), color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(S.PIN_DESC.text(lang), color = SaathiColors.Muted, fontSize = 15.sp, lineHeight = 22.sp)
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { raw ->
                                pin = raw.filter { it.isDigit() }.take(4)
                                pinErr = null
                            },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            placeholder = { Text("••••") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = SaathiShapes.Small,
                            colors = saathiFieldColors(),
                        )
                        pinErr?.let {
                            Text(it, color = SaathiColors.Red, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        ButtonRow {
                            OutlineBigButton(S.CANCEL.text(lang), Modifier.weight(1f)) { sheet = null }
                            BigButton(S.UNLOCK.text(lang), Modifier.weight(1f)) {
                                if (vm.verifyFamilyPin(pin)) {
                                    sheet = SettingsSheet.SERVER
                                } else {
                                    pinErr = S.PIN_WRONG.text(lang)
                                }
                            }
                        }
                    }

                    SettingsSheet.SERVER -> {
                        var url by remember { mutableStateOf(vm.settings.baseUrl) }
                        var checkMsg by remember { mutableStateOf("") }
                        var checkOk by remember { mutableStateOf<Boolean?>(null) }

                        Text(S.SERVER_SETUP_OPEN.text(lang), color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Emulator: http://10.0.2.2:8787 · Phone USB: http://localhost:8787 · Wi-Fi: laptop IP.",
                            color = SaathiColors.Muted,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it; checkMsg = "" },
                            label = { Text(S.SERVER_ADDR.text(lang)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth(),
                            shape = SaathiShapes.Small,
                            colors = saathiFieldColors(),
                        )
                        if (checkMsg.isNotEmpty()) {
                            Text(
                                checkMsg,
                                color = when (checkOk) {
                                    true -> SaathiColors.Green
                                    false -> SaathiColors.Red
                                    null -> SaathiColors.Muted
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        ButtonRow {
                            OutlineBigButton(S.CLOSE.text(lang), Modifier.weight(1f)) { sheet = null }
                            BigButton(S.SAVE_AND_TEST.text(lang), Modifier.weight(1f)) {
                                val clean = url.trim()
                                if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
                                    checkOk = false
                                    checkMsg = "Start address with http:// or https://"
                                    return@BigButton
                                }
                                vm.settings.baseUrl = clean
                                checkOk = null
                                checkMsg = S.CONNECTING.text(lang)
                                scope.launch {
                                    runCatching { vm.api.state() }
                                        .onSuccess { st ->
                                            checkOk = true
                                            checkMsg = "✓ Connected (${st.elder.name}, ${st.mode})"
                                            vm.refresh()
                                        }
                                        .onFailure {
                                            checkOk = false
                                            checkMsg = "Could not reach server. Check address & USB/Wi-Fi link."
                                        }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardTitleRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = SaathiColors.GreenDark, modifier = Modifier.size(19.dp))
        Text(title, color = SaathiColors.GreenDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PermStatusRow(label: String, ok: Boolean, lang: Lang, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(SaathiShapes.Chip)
            .clickable(enabled = !ok, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = SaathiColors.Text, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (ok) SaathiColors.GreenDeep else SaathiColors.AmberBadgeBg)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                if (ok) Icons.Outlined.Check else Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = if (ok) SaathiColors.GreenDark else SaathiColors.Amber,
                modifier = Modifier.size(15.dp),
            )
            Text(
                if (ok) S.PERM_OK.text(lang) else S.PERM_NEED.text(lang),
                color = if (ok) SaathiColors.GreenDark else SaathiColors.Amber,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
