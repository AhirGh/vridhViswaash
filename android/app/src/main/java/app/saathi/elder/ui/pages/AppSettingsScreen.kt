package app.saathi.elder.ui.pages

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.auth.AddressStyle
import app.saathi.elder.auth.CareCircleSummary
import app.saathi.elder.auth.DignityPreferences
import app.saathi.elder.auth.SettingsCallbacks
import app.saathi.elder.auth.SpeechSpeed
import app.saathi.elder.data.Lang
import kotlinx.coroutines.launch

/**
 * Module C3: Full Application Settings Hub.
 * Vertically stacks contact name, phone number, and status pills for clean mobile readability.
 */
@Composable
fun AppSettingsScreen(
    callbacks: SettingsCallbacks,
    dignity: DignityPreferences,
    onDignityChange: (DignityPreferences) -> Unit,
    extraLargeText: Boolean = false,
    onOpenMenu: (() -> Unit)? = null,
    onBack: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenMedicalId: () -> Unit = {},
    onOpenAccessibility: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lang = dignity.language
    val oemAdvice = remember { OemBatteryGuide.adviceFor(Build.MANUFACTURER.orEmpty()) }

    var url by rememberSaveable(callbacks.serverUrl) { mutableStateOf(callbacks.serverUrl) }
    var serverStatus by rememberSaveable { mutableStateOf("") }
    var alarmStatus by rememberSaveable { mutableStateOf("") }
    var batteryNote by rememberSaveable { mutableStateOf("") }
    var showServerCard by rememberSaveable { mutableStateOf(false) }

    fun openBatteryOptimizationSettings() {
        val opened = runCatching {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.isSuccess || runCatching {
            val appDetails = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(appDetails)
        }.isSuccess
        batteryNote = if (opened) "" else PS.BATTERY_FALLBACK.text(lang)
    }

    SaathiLinenTheme(extraLargeText = extraLargeText) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                LinenTopBar(
                    title = PS.SETTINGS_TITLE.text(lang),
                    subtitle = PS.SETTINGS_SUB.text(lang),
                    onOpenMenu = onOpenMenu,
                    onBack = onBack,
                )
            }

            // 1. Language & Dignity (H17)
            item {
                LinenCard(borderColor = LinenColors.NavyBorder) {
                    Text(PS.LANG_DIGNITY.text(lang), style = MaterialTheme.typography.titleLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Lang.entries.forEach { entry ->
                            val selected = entry == lang
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) LinenColors.Navy else LinenColors.Bg)
                                    .border(1.2.dp, if (selected) LinenColors.Navy else LinenColors.Border, RoundedCornerShape(50))
                                    .clickable(role = Role.RadioButton) { onDignityChange(dignity.copy(language = entry)) }
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = entry.label,
                                    color = if (selected) Color.White else LinenColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    LinenDivider()
                    Text(PS.ADDRESS_LABEL.text(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceRowButton(
                            label = PS.ADDRESS_RESPECTFUL.text(lang),
                            selected = dignity.addressStyle == AddressStyle.RESPECTFUL,
                            onClick = { onDignityChange(dignity.copy(addressStyle = AddressStyle.RESPECTFUL)) },
                        )
                        ChoiceRowButton(
                            label = PS.ADDRESS_WARM.text(lang),
                            selected = dignity.addressStyle == AddressStyle.WARM_FIRST_NAME,
                            onClick = { onDignityChange(dignity.copy(addressStyle = AddressStyle.WARM_FIRST_NAME)) },
                        )
                    }

                    LinenDivider()
                    Text(PS.SPEECH_RATE.text(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                    LinenSegmentedRoleToggle(
                        leftLabel = PS.PACE_NORMAL.text(lang),
                        rightLabel = PS.PACE_SLOWER.text(lang),
                        leftSelected = dignity.speechSpeed == SpeechSpeed.NORMAL,
                        onSelectLeft = { onDignityChange(dignity.copy(speechSpeed = SpeechSpeed.NORMAL)) },
                        onSelectRight = { onDignityChange(dignity.copy(speechSpeed = SpeechSpeed.SLOWER)) },
                    )
                }
            }

            // 2. Elder & Care Circle Read-Only Summary (vertically stacked Name -> Number -> Status)
            item {
                LinenCard(borderColor = LinenColors.Border) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LinenAvatar(callbacks.elderName, size = 52.dp, warmAccent = true)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(callbacks.elderName, style = MaterialTheme.typography.titleLarge)
                            Text(callbacks.elderLocation, color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    if (callbacks.careCircle.isNotEmpty()) {
                        LinenDivider()
                        Text(PS.CARE_CIRCLE_TITLE.text(lang), style = MaterialTheme.typography.titleMedium)
                        callbacks.careCircle.forEach { contact ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(LinenColors.Bg)
                                    .border(1.2.dp, LinenColors.Border, RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LinenAvatar(contact.name, size = 44.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(contact.name, style = MaterialTheme.typography.titleMedium)
                                        Text(contact.relation, color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                Text(
                                    text = contact.phone,
                                    color = LinenColors.TextPrimary,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                LinenTagPill(
                                    text = if (contact.telegramLinked) PS.TELEGRAM_LINKED.text(lang) else PS.TELEGRAM_NOT_LINKED.text(lang),
                                    backgroundColor = if (contact.telegramLinked) LinenColors.NavySoft else LinenColors.TerracottaSoft,
                                    textColor = if (contact.telegramLinked) LinenColors.Navy else LinenColors.Terracotta,
                                    borderColor = if (contact.telegramLinked) LinenColors.NavyBorder else LinenColors.TerracottaBorder,
                                )
                            }
                        }
                    }
                }
            }

            // 3. Medicine Alarms & OEM Battery Survival Guide (G5)
            item {
                LinenCard(borderColor = LinenColors.TerracottaBorder) {
                    LinenTagPill(
                        text = oemAdvice.brandLabel,
                        backgroundColor = LinenColors.TerracottaSoft,
                        textColor = LinenColors.Terracotta,
                        borderColor = LinenColors.TerracottaBorder,
                        icon = LinenIcons.Battery,
                    )
                    Text(PS.ALARMS_BATTERY.text(lang), style = MaterialTheme.typography.titleLarge)
                    Text(oemAdvice.steps(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)

                    LinenPillButton(
                        text = PS.REARM_ALARMS.text(lang),
                        onClick = { alarmStatus = callbacks.onRearmAlarms() },
                        icon = LinenIcons.Bell,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (alarmStatus.isNotEmpty()) {
                        LinenTagPill(alarmStatus, LinenColors.SageSoft, LinenColors.Sage, LinenColors.SageBorder, LinenIcons.CheckCircle)
                    }

                    LinenOutlinePillButton(
                        text = PS.OPEN_BATTERY_SETTINGS.text(lang),
                        onClick = ::openBatteryOptimizationSettings,
                        icon = LinenIcons.Battery,
                        accentColor = LinenColors.Terracotta,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (batteryNote.isNotEmpty()) {
                        Text(batteryNote, color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // 4. Safety, Medical ID, Accessibility & Help Navigation Links
            item {
                LinenSectionHeader(PS.MORE_PAGES.text(lang))
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsNavRow(
                        title = PS.OPEN_PRIVACY.text(lang),
                        icon = LinenIcons.Shield,
                        iconTint = LinenColors.Navy,
                        iconBg = LinenColors.NavySoft,
                        borderColor = LinenColors.NavyBorder,
                        onClick = onOpenPrivacy,
                    )
                    SettingsNavRow(
                        title = PS.OPEN_MEDICAL_ID.text(lang),
                        icon = LinenIcons.HeartPulse,
                        iconTint = LinenColors.Terracotta,
                        iconBg = LinenColors.TerracottaSoft,
                        borderColor = LinenColors.TerracottaBorder,
                        onClick = onOpenMedicalId,
                    )
                    SettingsNavRow(
                        title = PS.OPEN_A11Y.text(lang),
                        icon = LinenIcons.Eye,
                        iconTint = LinenColors.Navy,
                        iconBg = LinenColors.NavySoft,
                        borderColor = LinenColors.NavyBorder,
                        onClick = onOpenAccessibility,
                    )
                    SettingsNavRow(
                        title = PS.OPEN_HELP.text(lang),
                        icon = LinenIcons.HelpCircle,
                        iconTint = LinenColors.Terracotta,
                        iconBg = LinenColors.TerracottaSoft,
                        borderColor = LinenColors.TerracottaBorder,
                        onClick = onOpenHelp,
                    )
                }
            }

            // 5. Collapsible Developer / Server Setup Card + Voice Slot
            item {
                LinenCard(borderColor = LinenColors.BorderStrong) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) { showServerCard = !showServerCard },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(LinenIcons.Gear, contentDescription = null, tint = LinenColors.Navy)
                            Text(PS.SERVER_SETUP.text(lang), style = MaterialTheme.typography.titleMedium)
                        }
                        LinenTagPill(
                            text = if (showServerCard) PS.HIDE.text(lang) else PS.SHOW.text(lang),
                            backgroundColor = LinenColors.NavySoft,
                            textColor = LinenColors.Navy,
                            borderColor = LinenColors.NavyBorder,
                        )
                    }

                    AnimatedVisibility(
                        visible = showServerCard,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LinenTextField(
                                value = url,
                                onValueChange = { url = it },
                                label = PS.SERVER_URL.text(lang),
                                placeholder = "http://localhost:8787",
                                leadingIcon = LinenIcons.Link,
                            )
                            LinenPillButton(
                                text = PS.SAVE_TEST.text(lang),
                                onClick = {
                                    callbacks.onSaveServerUrl(url.trim())
                                    serverStatus = "Checking…"
                                    scope.launch { serverStatus = callbacks.onTestConnection() }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (serverStatus.isNotEmpty()) {
                                Text(serverStatus, color = LinenColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                            }
                            callbacks.voiceModeContent()
                        }
                    }
                }
            }

            item {
                LinenOutlinePillButton(
                    text = PS.SIGN_OUT.text(lang),
                    onClick = onSignOut,
                    accentColor = LinenColors.CrimsonSos,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ChoiceRowButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) LinenColors.NavySoft else LinenColors.Bg)
            .border(if (selected) 1.4.dp else 1.dp, if (selected) LinenColors.Navy else LinenColors.Border, RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = if (selected) LinenColors.Navy else LinenColors.TextPrimary,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (selected) {
            Icon(LinenIcons.CheckCircle, contentDescription = null, tint = LinenColors.Navy, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    borderColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(LinenColors.Surface)
            .border(1.2.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(LinenIcons.ChevronRight, contentDescription = null, tint = LinenColors.TextMuted)
    }
}

@Preview(showBackground = true)
@Composable
private fun AppSettingsScreenPreview() {
    AppSettingsScreen(
        callbacks = SettingsCallbacks(
            serverUrl = "http://localhost:8787",
            onSaveServerUrl = {},
            onTestConnection = { "Connected. Kamala Roy loaded." },
            onRearmAlarms = { "14 alarms scheduled for the next 7 days." },
            careCircle = listOf(
                CareCircleSummary("Arjun Roy", "Son", "+91 98300 00001", telegramLinked = true),
                CareCircleSummary("Mrs. Das", "Neighbour", "+91 98300 00002", telegramLinked = false),
            ),
        ),
        dignity = DignityPreferences(language = Lang.EN),
        onDignityChange = {},
        onOpenMenu = {},
    )
}
