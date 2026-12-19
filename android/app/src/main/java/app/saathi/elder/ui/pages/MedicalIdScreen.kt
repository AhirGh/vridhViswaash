package app.saathi.elder.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.saathi.elder.auth.MedicalIdProfile
import app.saathi.elder.data.Lang

/**
 * Module C5: Offline-ready Emergency Medical ID (H10).
 * Stacks Name -> Number -> Call button vertically to prevent text wrapping on mobile screens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicalIdScreen(
    profile: MedicalIdProfile,
    onSaveProfile: (MedicalIdProfile) -> Unit,
    lang: Lang = Lang.BN,
    extraLargeText: Boolean = false,
    onReadAloud: ((String) -> Unit)? = null,
    onCallEmergencyContact: (String) -> Unit = {},
    onOpenMenu: (() -> Unit)? = null,
    onBack: () -> Unit = {},
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable(profile.fullName) { mutableStateOf(profile.fullName) }
    var ageText by rememberSaveable(profile.age) { mutableStateOf(profile.age.toString()) }
    var blood by rememberSaveable(profile.bloodGroup) { mutableStateOf(profile.bloodGroup) }
    var allergiesText by rememberSaveable(profile.allergies) { mutableStateOf(profile.allergies.joinToString(", ")) }
    var conditionsText by rememberSaveable(profile.conditions) { mutableStateOf(profile.conditions.joinToString(", ")) }
    var medsText by rememberSaveable(profile.regularMedicines) { mutableStateOf(profile.regularMedicines.joinToString("\n")) }
    var contactName by rememberSaveable(profile.emergencyContactName) { mutableStateOf(profile.emergencyContactName) }
    var contactPhone by rememberSaveable(profile.emergencyContactPhone) { mutableStateOf(profile.emergencyContactPhone) }

    fun spokenSummary(): String = buildString {
        append("${profile.fullName}, age ${profile.age}. ")
        append("Blood group ${profile.bloodGroup}. ")
        if (profile.allergies.isNotEmpty()) append("Allergies: ${profile.allergies.joinToString(", ")}. ")
        if (profile.conditions.isNotEmpty()) append("Conditions: ${profile.conditions.joinToString(", ")}. ")
        if (profile.regularMedicines.isNotEmpty()) append("Medicines: ${profile.regularMedicines.joinToString(", ")}.")
    }

    SaathiLinenTheme(extraLargeText = extraLargeText) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                LinenTopBar(
                    title = PS.MED_ID_TITLE.text(lang),
                    subtitle = PS.MED_ID_SUB.text(lang),
                    onOpenMenu = onOpenMenu,
                    onBack = onBack,
                )
            }

            // Full-width vertically stacked controls so top bar title never wraps
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onReadAloud != null && !editing) {
                        LinenPillButton(
                            text = PS.READ_ALOUD.text(lang),
                            onClick = { onReadAloud(spokenSummary()) },
                            icon = LinenIcons.Speaker,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    LinenOutlinePillButton(
                        text = if (editing) PS.SAVE.text(lang) else PS.EDIT.text(lang),
                        onClick = {
                            if (editing) {
                                onSaveProfile(
                                    profile.copy(
                                        fullName = name.trim().ifEmpty { profile.fullName },
                                        age = ageText.toIntOrNull() ?: profile.age,
                                        bloodGroup = blood.trim().ifEmpty { profile.bloodGroup },
                                        allergies = allergiesText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                        conditions = conditionsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                        regularMedicines = medsText.lines().map { it.trim() }.filter { it.isNotEmpty() },
                                        emergencyContactName = contactName.trim().ifEmpty { profile.emergencyContactName },
                                        emergencyContactPhone = contactPhone.trim().ifEmpty { profile.emergencyContactPhone },
                                    ),
                                )
                            }
                            editing = !editing
                        },
                        accentColor = if (editing) LinenColors.Sage else LinenColors.Navy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (!editing) {
                item {
                    LinenCard(borderColor = LinenColors.TerracottaBorder) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LinenAvatar(profile.fullName, size = 56.dp, warmAccent = true)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(profile.fullName, style = MaterialTheme.typography.titleLarge)
                                Text("Age ${profile.age}", color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        LinenTagPill(
                            text = "${PS.BLOOD_GROUP.text(lang)}: ${profile.bloodGroup}",
                            backgroundColor = LinenColors.CrimsonSoft,
                            textColor = LinenColors.CrimsonSos,
                            borderColor = LinenColors.CrimsonBorder,
                        )

                        LinenDivider()

                        Text(PS.ALLERGIES.text(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val list = profile.allergies.ifEmpty { listOf("None noted") }
                            list.forEach { allergy ->
                                LinenTagPill(
                                    text = allergy,
                                    backgroundColor = LinenColors.CrimsonSoft,
                                    textColor = LinenColors.CrimsonSos,
                                    borderColor = LinenColors.CrimsonBorder,
                                    icon = LinenIcons.Alert,
                                )
                            }
                        }

                        Text(PS.CONDITIONS.text(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            profile.conditions.forEach { cond ->
                                LinenTagPill(
                                    text = cond,
                                    backgroundColor = LinenColors.NavySoft,
                                    textColor = LinenColors.Navy,
                                    borderColor = LinenColors.NavyBorder,
                                    icon = LinenIcons.HeartPulse,
                                )
                            }
                        }
                    }
                }

                item {
                    LinenCard(borderColor = LinenColors.Border) {
                        Text(PS.REGULAR_MEDS.text(lang), style = MaterialTheme.typography.titleLarge)
                        profile.regularMedicines.forEach { med ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(LinenColors.Bg)
                                    .border(1.dp, LinenColors.Border, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(LinenColors.TerracottaSoft)
                                        .border(1.dp, LinenColors.TerracottaBorder, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(LinenIcons.Pill, contentDescription = null, tint = LinenColors.Terracotta, modifier = Modifier.size(18.dp))
                                }
                                Text(med, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }

                // Emergency Contact vertically stacked: Avatar+Name -> Number -> Call button
                item {
                    LinenCard(borderColor = LinenColors.NavyBorder) {
                        Text(PS.EMERGENCY_CONTACT.text(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LinenAvatar(profile.emergencyContactName, size = 48.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.emergencyContactName, style = MaterialTheme.typography.titleLarge)
                                Text(profile.emergencyContactRelation, color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Text(
                            text = profile.emergencyContactPhone,
                            color = LinenColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        LinenPillButton(
                            text = "${PS.CALL_NOW.text(lang)} · ${profile.emergencyContactName}",
                            onClick = { onCallEmergencyContact(profile.emergencyContactPhone) },
                            icon = LinenIcons.Phone,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            } else {
                item {
                    LinenCard(borderColor = LinenColors.NavyBorder) {
                        LinenTextField(value = name, onValueChange = { name = it }, label = "Full name")
                        LinenTextField(value = ageText, onValueChange = { ageText = it.filter { c -> c.isDigit() } }, label = "Age")
                        LinenTextField(value = blood, onValueChange = { blood = it }, label = PS.BLOOD_GROUP.text(lang))
                        LinenTextField(value = allergiesText, onValueChange = { allergiesText = it }, label = "${PS.ALLERGIES.text(lang)} (comma separated)")
                        LinenTextField(value = conditionsText, onValueChange = { conditionsText = it }, label = "${PS.CONDITIONS.text(lang)} (comma separated)")
                        LinenTextField(
                            value = medsText,
                            onValueChange = { medsText = it },
                            label = "${PS.REGULAR_MEDS.text(lang)} (one per line)",
                            singleLine = false,
                            minLines = 3,
                        )
                        LinenTextField(value = contactName, onValueChange = { contactName = it }, label = PS.EMERGENCY_CONTACT.text(lang))
                        LinenTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = PS.PHONE_LABEL.text(lang))
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MedicalIdScreenPreview() {
    MedicalIdScreen(
        profile = MedicalIdProfile(),
        onSaveProfile = {},
        lang = Lang.EN,
        onReadAloud = {},
        onOpenMenu = {},
    )
}
