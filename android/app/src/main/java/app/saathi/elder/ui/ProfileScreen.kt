package app.saathi.elder.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.saathi.elder.data.UpdateProfileRequest
import app.saathi.elder.data.UpdateSettingsRequest

private data class NavDest(
    val screen: AppViewModel.Screen,
    val title: String,
    val hint: String,
    val icon: ImageVector,
)

/**
 * Full User Profile & App Navigation Hub opened via the top-right User Icon.
 * Displays complete user identity, medical ID, wellness summary, privacy sharing toggles,
 * profile editor sheet, and direct one-tap links to every window of the app.
 */
@Composable
fun ProfileScreen(vm: AppViewModel) {
    val lang = vm.lang
    val state = vm.state
    val elder = state?.elder
    val displayName = elder?.name?.ifBlank { null } ?: vm.accountName ?: "Saathi User"

    var showEditSheet by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val windows = remember(lang, state?.medicineDiscipline?.adherencePercent) {
        val adh = state?.medicineDiscipline?.adherencePercent
        listOf(
            NavDest(AppViewModel.Screen.HOME, S.TAB_HOME.text(lang), "Daily view & SOS", Icons.Outlined.Home),
            NavDest(AppViewModel.Screen.LIVE, S.LIVE_TITLE.text(lang), "Voice assistant", Icons.Outlined.Mic),
            NavDest(AppViewModel.Screen.TALK, S.TALK_TITLE.text(lang), "Type or speak", Icons.AutoMirrored.Outlined.Chat),
            NavDest(AppViewModel.Screen.MEDICINES, S.TAB_MEDS.text(lang), "Alarms & stock", Icons.Outlined.Medication),
            NavDest(AppViewModel.Screen.PRESCRIPTION_FORM, S.RX_FORM_SHORT.text(lang), "Build schedule", Icons.Outlined.EditNote),
            NavDest(AppViewModel.Screen.SCAN, S.SCAN_SHORT.text(lang), "Read Rx photo", Icons.Outlined.DocumentScanner),
            NavDest(
                AppViewModel.Screen.HEALTH_METRICS,
                S.METRICS_TITLE.text(lang),
                if (adh != null) "$adh% discipline" else "Stats & checkups",
                Icons.Outlined.MonitorHeart,
            ),
            NavDest(AppViewModel.Screen.PEOPLE, S.TAB_PEOPLE.text(lang), "Family & doctors", Icons.Outlined.People),
            NavDest(AppViewModel.Screen.SETTINGS, S.SETTINGS.text(lang), "Language & server", Icons.Outlined.Settings),
        )
    }

    Column(Modifier.fillMaxSize()) {
        SaathiTopBar(
            title = S.PROFILE_TITLE.text(lang),
            subtitle = displayName,
        ) {
            RoundIconButton(Icons.Outlined.Close, S.CLOSE.text(lang)) {
                vm.toggleProfile()
            }
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AnimatedVisibility(visible = feedback != null) {
                feedback?.let { msg ->
                    Text(
                        msg,
                        color = SaathiColors.GreenDark,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .saathiMintCard(SaathiShapes.Small, elevation = 4.dp)
                            .padding(12.dp),
                    )
                }
            }

            // 1. User Identity Card (vertically arranged details so narrow screens never wrap poorly)
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card, elevation = 14.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(SaathiColors.GreenDeep)
                            .border(2.dp, SaathiColors.Green, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        SaathiSlotImage(
                            slot = AppImageSlot.USER_AVATAR,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentDescription = "User avatar",
                            fallback = {
                                Icon(Icons.Outlined.Person, contentDescription = null, tint = SaathiColors.GreenDark, modifier = Modifier.size(36.dp))
                            },
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            displayName,
                            color = SaathiColors.Text,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val ageLoc = listOfNotNull(
                            elder?.age?.takeIf { it > 0 }?.let { "Age $it" },
                            listOfNotNull(elder?.area?.ifBlank { null }, elder?.city?.ifBlank { null })
                                .joinToString(", ")
                                .ifBlank { null },
                        ).joinToString(" · ")
                        if (ageLoc.isNotEmpty()) {
                            Text(ageLoc, color = SaathiColors.Muted, fontSize = 15.sp)
                        }
                        if (!elder?.phone.isNullOrBlank()) {
                            Text(elder!!.phone, color = SaathiColors.Muted, fontSize = 14.sp)
                        }
                        Text(
                            vm.accountEmail ?: "${lang.label} · ${vm.settings.baseUrl}",
                            color = SaathiColors.GreenDark,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                OutlineBigButton(
                    text = S.EDIT_PROFILE.text(lang),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    icon = Icons.Outlined.Edit,
                ) {
                    feedback = null
                    showEditSheet = true
                }
            }

            // 2. Medical ID & Health Context Card
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(20.dp))
                    SectionLabel(S.MEDICAL_ID.text(lang))
                }
                ProfileDetailRow("Blood group", elder?.bloodGroup?.ifBlank { "Not added yet" } ?: "Not added yet")
                ProfileDetailRow("Health conditions", elder?.conditions?.ifBlank { "None listed" } ?: "None listed")
                ProfileDetailRow("Allergies", elder?.allergies?.ifBlank { "None listed" } ?: "None listed")
                ProfileDetailRow("Emergency note", elder?.emergencyNotes?.ifBlank { "No special note" } ?: "No special note")
            }

            // 3. Care & Adherence Snapshot Card
            if (state != null) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .saathiMintCard(SaathiShapes.Card)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SectionLabel("Your Saathi summary")
                    ProfileDetailRow(
                        "7-day medicine discipline",
                        "${state.medicineDiscipline.adherencePercent}% (${state.medicineDiscipline.streakDays}d streak)",
                    )
                    ProfileDetailRow(
                        "Medicines",
                        "${state.medicinesToday.size} active · ${state.medicineHistory.size} ever tracked",
                    )
                    ProfileDetailRow(
                        "Care circle",
                        "${state.contacts.size} contacts · ${state.appointments.size} upcoming visits",
                    )
                    ProfileDetailRow(
                        "Logged checkups",
                        "${state.healthMetrics.size} readings · ${state.prescriptions.size} saved prescriptions",
                    )
                }
            }

            // 4. All App Windows Quick Navigation Hub
            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(SaathiShapes.Card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionLabel(S.ALL_WINDOWS.text(lang))
                windows.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { dest ->
                            val isPrevious = vm.previousScreen == dest.screen
                            Column(
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = 76.dp)
                                    .clip(SaathiShapes.Small)
                                    .background(if (isPrevious) SaathiColors.GreenDeep else Color.White)
                                    .border(
                                        width = if (isPrevious) 1.5.dp else 1.dp,
                                        color = if (isPrevious) SaathiColors.Green else SaathiColors.Border,
                                        shape = SaathiShapes.Small,
                                    )
                                    .clickable { vm.navigateTo(dest.screen) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(dest.icon, contentDescription = null, tint = SaathiColors.GreenDark, modifier = Modifier.size(22.dp))
                                Text(
                                    dest.title,
                                    color = SaathiColors.Text,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    dest.hint,
                                    color = SaathiColors.Muted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            // 5. Family Sharing Privacy Controls
            val st = state?.settings
            if (st != null) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .saathiGlassCard(SaathiShapes.Card)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(20.dp))
                        SectionLabel(S.PRIVACY_SHARING.text(lang))
                    }
                    ProfileSwitchRow("Share medicine discipline", st.shareMedicinesWithFamily) {
                        vm.updatePrivacySettings(UpdateSettingsRequest(shareMedicinesWithFamily = !st.shareMedicinesWithFamily))
                    }
                    ProfileSwitchRow("Share clinic visits", st.shareAppointmentsWithFamily) {
                        vm.updatePrivacySettings(UpdateSettingsRequest(shareAppointmentsWithFamily = !st.shareAppointmentsWithFamily))
                    }
                    ProfileSwitchRow("Share check-in mood", st.shareCheckinMoodWithFamily) {
                        vm.updatePrivacySettings(UpdateSettingsRequest(shareCheckinMoodWithFamily = !st.shareCheckinMoodWithFamily))
                    }
                    ProfileSwitchRow("Share location on SOS", st.shareLocationOnSos) {
                        vm.updatePrivacySettings(UpdateSettingsRequest(shareLocationOnSos = !st.shareLocationOnSos))
                    }
                }
            }

            // 6. Session Switch / Sign Out
            DangerBigButton(
                text = S.SIGN_OUT.text(lang),
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.AutoMirrored.Outlined.Logout,
            ) { showSignOutConfirm = true }

            Spacer(Modifier.height(10.dp))
        }
    }

    if (showEditSheet) {
        var editName by remember { mutableStateOf(elder?.name ?: vm.accountName.orEmpty()) }
        var editAge by remember { mutableStateOf(if ((elder?.age ?: 0) > 0) elder!!.age.toString() else "70") }
        var editPhone by remember { mutableStateOf(elder?.phone.orEmpty()) }
        var editArea by remember { mutableStateOf(elder?.area.orEmpty()) }
        var editCity by remember { mutableStateOf(elder?.city.orEmpty()) }
        var editBlood by remember { mutableStateOf(elder?.bloodGroup.orEmpty()) }
        var editConditions by remember { mutableStateOf(elder?.conditions.orEmpty()) }
        var editAllergies by remember { mutableStateOf(elder?.allergies.orEmpty()) }
        var editNotes by remember { mutableStateOf(elder?.emergencyNotes.orEmpty()) }
        var editErr by remember { mutableStateOf<String?>(null) }

        Dialog(
            onDismissRequest = { if (!busy) showEditSheet = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            SaathiBottomSheet(onDismiss = { if (!busy) showEditSheet = false }) {
                Text(S.EDIT_PROFILE.text(lang), color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it; editErr = null },
                    label = { Text("Full name") },
                    singleLine = true,
                    shape = SaathiShapes.Small,
                    modifier = Modifier.fillMaxWidth(),
                    colors = saathiFieldColors(),
                )
                OutlinedTextField(
                    value = editAge,
                    onValueChange = { editAge = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Age") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = SaathiShapes.Small,
                    modifier = Modifier.fillMaxWidth(),
                    colors = saathiFieldColors(),
                )
                OutlinedTextField(
                    value = editPhone,
                    onValueChange = { editPhone = it.take(20) },
                    label = { Text("Phone number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = SaathiShapes.Small,
                    modifier = Modifier.fillMaxWidth(),
                    colors = saathiFieldColors(),
                )
                OutlinedTextField(
                    value = editArea,
                    onValueChange = { editArea = it },
                    label = { Text("Neighbourhood / Area") },
                    singleLine = true,
                    shape = SaathiShapes.Small,
                    modifier = Modifier.fillMaxWidth(),
                    colors = saathiFieldColors(),
                )
                OutlinedTextField(
                    value = editCity,
                    onValueChange = { editCity = it },
                    label = { Text("City") },
                    singleLine = true,
                    shape = SaathiShapes.Small,
                    modifier = Modifier.fillMaxWidth(),
                    colors = saathiFieldColors(),
                )
                OutlinedTextField(
                    value = editBlood,
                    onValueChange = { editBlood = it.take(12) },
                    label = { Text("Blood group") },
                    singleLine = true,
                    shape = SaathiShapes.Small,
                    modifier = Modifier.fillMaxWidth(),
                    colors = saathiFieldColors(),
                )
                OutlinedTextField(
                    value = editConditions,
                    onValueChange = { editConditions = it },
                    label = { Text("Health conditions") },
                    shape = SaathiShapes.Small,
                    modifier = Modifier.fillMaxWidth(),
                    colors = saathiFieldColors(),
                )
                OutlinedTextField(
                    value = editAllergies,
                    onValueChange = { editAllergies = it },
                    label = { Text("Allergies") },
                    shape = SaathiShapes.Small,
                    modifier = Modifier.fillMaxWidth(),
                    colors = saathiFieldColors(),
                )
                OutlinedTextField(
                    value = editNotes,
                    onValueChange = { editNotes = it },
                    label = { Text("Emergency notes") },
                    shape = SaathiShapes.Small,
                    modifier = Modifier.fillMaxWidth(),
                    colors = saathiFieldColors(),
                )
                editErr?.let {
                    Text(it, color = SaathiColors.Red, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                ButtonRow {
                    OutlineBigButton(S.CANCEL.text(lang), Modifier.weight(1f), enabled = !busy) { showEditSheet = false }
                    BigButton(if (busy) "Saving…" else S.SAVE.text(lang), Modifier.weight(1f), enabled = !busy) {
                        if (editName.trim().isEmpty()) {
                            editErr = "Name cannot be empty."
                            return@BigButton
                        }
                        busy = true
                        vm.updateProfile(
                            UpdateProfileRequest(
                                name = editName.trim(),
                                age = editAge.toIntOrNull(),
                                phone = editPhone.trim(),
                                area = editArea.trim(),
                                city = editCity.trim(),
                                bloodGroup = editBlood.trim(),
                                conditions = editConditions.trim(),
                                allergies = editAllergies.trim(),
                                emergencyNotes = editNotes.trim(),
                                onboardingCompleted = true,
                            ),
                        ) { res ->
                            busy = false
                            if (res.isSuccess) {
                                showEditSheet = false
                                feedback = "Profile saved and synced."
                            } else {
                                editErr = S.COULD_NOT.text(lang)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSignOutConfirm) {
        Dialog(
            onDismissRequest = { showSignOutConfirm = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            SaathiBottomSheet(onDismiss = { showSignOutConfirm = false }) {
                Text(S.SIGN_OUT_TITLE.text(lang), color = SaathiColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(S.SIGN_OUT_DESC.text(lang), color = SaathiColors.Muted, fontSize = 15.sp, lineHeight = 22.sp)
                ButtonRow {
                    OutlineBigButton(S.CANCEL.text(lang), Modifier.weight(1f)) { showSignOutConfirm = false }
                    DangerBigButton(S.SIGN_OUT.text(lang), Modifier.weight(1f)) {
                        showSignOutConfirm = false
                        vm.signOut()
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SaathiShapes.Small)
            .background(Color.White.copy(alpha = 0.85f))
            .border(1.dp, SaathiColors.Border, SaathiShapes.Small)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, color = SaathiColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = SaathiColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProfileSwitchRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SaathiShapes.Small)
            .background(Color.White.copy(alpha = 0.85f))
            .border(1.dp, SaathiColors.Border, SaathiShapes.Small)
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = SaathiColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(end = 10.dp))
        SaathiSwitch(checked, label, onToggle)
    }
}
