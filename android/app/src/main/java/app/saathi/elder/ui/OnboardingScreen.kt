package app.saathi.elder.ui

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.auth.Auth

private enum class OnboardingPhase {
    ACCOUNT_CHOICE,
    STEP_IDENTITY,
    STEP_MEDICAL,
    STEP_PRIVACY,
}

private val BLOOD_GROUPS = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-", "Not sure")
private val CONDITION_CHIPS = listOf("Blood Pressure", "Diabetes", "Arthritis", "Cholesterol", "Heart Care", "Thyroid")
private val RELATION_CHIPS = listOf("Son", "Daughter", "Spouse", "Neighbour")

/**
 * Multi-step Onboarding & Account Registration Screen:
 * - Allows existing/returning users to sign in with Google or restore their existing account profile directly to Home
 * - Guides new users step-by-step through Identity & Language, Medical ID & Care Circle, and Privacy Setup
 */
@Composable
fun OnboardingScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val firebaseReady = Auth.available(context)
    val initialElder = vm.state?.elder

    var phase by remember {
        mutableStateOf(
            if (Auth.signedIn(context) && initialElder?.onboardingCompleted != true) OnboardingPhase.STEP_IDENTITY
            else OnboardingPhase.ACCOUNT_CHOICE,
        )
    }

    // Registration & Setup Form State
    var name by remember { mutableStateOf(vm.accountName?.takeIf { it.isNotBlank() } ?: initialElder?.name.orEmpty()) }
    var ageText by remember { mutableStateOf(if ((initialElder?.age ?: 0) > 0) initialElder!!.age.toString() else "70") }
    var phone by remember { mutableStateOf(initialElder?.phone.orEmpty()) }
    var area by remember { mutableStateOf(initialElder?.area.orEmpty()) }
    var city by remember { mutableStateOf(initialElder?.city.orEmpty()) }
    var speakSlower by remember { mutableStateOf(vm.state?.settings?.speakSlower ?: false) }

    var bloodGroup by remember { mutableStateOf(initialElder?.bloodGroup.orEmpty()) }
    var conditions by remember { mutableStateOf(initialElder?.conditions.orEmpty()) }
    var allergies by remember { mutableStateOf(initialElder?.allergies.orEmpty()) }
    var emergencyNotes by remember { mutableStateOf(initialElder?.emergencyNotes.orEmpty()) }

    var contactName by remember { mutableStateOf("") }
    var contactRelation by remember { mutableStateOf("Son") }
    var contactPhone by remember { mutableStateOf("") }

    var shareMedicines by remember { mutableStateOf(true) }
    var shareAppointments by remember { mutableStateOf(true) }
    var shareMood by remember { mutableStateOf(true) }
    var shareLocationOnSos by remember { mutableStateOf(true) }
    var consentAccepted by remember { mutableStateOf(true) }

    var formError by remember { mutableStateOf<String?>(null) }
    var serverOfflineOffer by remember { mutableStateOf(false) }

    val scroll = rememberScrollState()

    fun toggleConditionChip(chip: String) {
        val current = conditions.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        if (current.any { it.equals(chip, ignoreCase = true) }) {
            current.removeAll { it.equals(chip, ignoreCase = true) }
        } else {
            current.add(chip)
        }
        conditions = current.joinToString(", ")
    }

    fun buildSubmission(): OnboardingSubmission = OnboardingSubmission(
        name = name.trim(),
        age = ageText.trim().toIntOrNull()?.coerceIn(1, 130) ?: 70,
        phone = phone.trim(),
        area = area.trim(),
        city = city.trim(),
        lang = lang,
        speakSlower = speakSlower,
        bloodGroup = bloodGroup.trim(),
        conditions = conditions.trim(),
        allergies = allergies.trim(),
        emergencyNotes = emergencyNotes.trim(),
        emergencyContactName = contactName.trim(),
        emergencyContactRelation = contactRelation.trim().ifEmpty { "family" },
        emergencyContactPhone = contactPhone.trim(),
        shareMedicinesWithFamily = shareMedicines,
        shareAppointmentsWithFamily = shareAppointments,
        shareCheckinMoodWithFamily = shareMood,
        shareLocationOnSos = shareLocationOnSos,
        consentAccepted = consentAccepted,
    )

    Column(Modifier.fillMaxSize()) {
        SaathiTopBar(
            title = S.ONBOARDING_TITLE.text(lang),
            subtitle = when (phase) {
                OnboardingPhase.ACCOUNT_CHOICE -> S.SIGNIN_TITLE.text(lang)
                OnboardingPhase.STEP_IDENTITY -> S.ONBOARDING_STEP.text(lang, mapOf("n" to "1", "t" to "3")) + " · Personal details"
                OnboardingPhase.STEP_MEDICAL -> S.ONBOARDING_STEP.text(lang, mapOf("n" to "2", "t" to "3")) + " · Health & care circle"
                OnboardingPhase.STEP_PRIVACY -> S.ONBOARDING_STEP.text(lang, mapOf("n" to "3", "t" to "3")) + " · Privacy & finish"
            },
        ) {
            RoundIconButton(Icons.AutoMirrored.Outlined.ArrowBack, S.BACK.text(lang)) {
                formError = null
                serverOfflineOffer = false
                when (phase) {
                    OnboardingPhase.ACCOUNT_CHOICE -> vm.backToLoading()
                    OnboardingPhase.STEP_IDENTITY -> phase = OnboardingPhase.ACCOUNT_CHOICE
                    OnboardingPhase.STEP_MEDICAL -> phase = OnboardingPhase.STEP_IDENTITY
                    OnboardingPhase.STEP_PRIVACY -> phase = OnboardingPhase.STEP_MEDICAL
                }
            }
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val errorText = formError ?: vm.loginError
            AnimatedVisibility(visible = errorText != null) {
                errorText?.let { msg ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiCautionCard(SaathiShapes.Small, elevation = 4.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(msg, color = SaathiColors.Amber, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
                        if (serverOfflineOffer) {
                            OutlineBigButton("Continue offline & sync later", Modifier.fillMaxWidth()) {
                                serverOfflineOffer = false
                                formError = null
                                vm.submitOnboarding(buildSubmission(), allowOfflineFallback = true) { formError = it }
                            }
                        }
                    }
                }
            }

            when (phase) {
                OnboardingPhase.ACCOUNT_CHOICE -> {
                    // Banner illustration from app_images/
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .saathiGlassCard(RoundedCornerShape(24.dp), elevation = 10.dp)
                            .padding(6.dp),
                    ) {
                        SaathiSlotImage(
                            slot = AppImageSlot.ONBOARDING_BANNER,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)),
                            contentDescription = "Saathi personal care setup banner",
                            contentScale = ContentScale.Crop,
                        )
                    }

                    // Option A: Register as New User (full onboarding setup phase)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiMintCard(SaathiShapes.Card)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(26.dp))
                            Text(
                                "New here? Register & set up",
                                color = SaathiColors.Text,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            "Create your profile, add health & emergency info, and choose your preferred language and family contact.",
                            color = SaathiColors.Muted,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                        )
                        BigButton(
                            text = "Start registration & setup",
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Outlined.PersonAdd,
                        ) {
                            formError = null
                            phase = OnboardingPhase.STEP_IDENTITY
                        }
                    }

                    // Option B: Returning user (Sign In & go directly to Home if already set up)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiGlassCard(SaathiShapes.Card)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "Already registered beforehand?",
                            color = SaathiColors.Text,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            S.SIGNIN_BODY.text(lang),
                            color = SaathiColors.Muted,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                        )

                        if (firebaseReady) {
                            Button(
                                onClick = {
                                    formError = null
                                    (context as? Activity)?.let { act ->
                                        vm.signInWithGoogle(act) {
                                            name = vm.accountName.orEmpty()
                                            phase = OnboardingPhase.STEP_IDENTITY
                                        }
                                    }
                                },
                                enabled = !vm.signingIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .shadow(8.dp, RoundedCornerShape(18.dp), ambientColor = SaathiColors.Shadow, spotColor = SaathiColors.Shadow),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, SaathiColors.Border),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = SaathiColors.Text,
                                ),
                            ) {
                                Box(
                                    Modifier.size(28.dp).clip(CircleShape).background(SaathiColors.GreenDeep),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("G", color = SaathiColors.GreenDark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    (if (vm.signingIn) S.SIGNING_IN else S.GOOGLE_BTN).text(lang),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else {
                            OutlineBigButton(
                                text = if (vm.signingIn) S.SIGNING_IN.text(lang) else "Sign in / restore existing account",
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !vm.signingIn,
                                icon = Icons.Outlined.CloudSync,
                            ) {
                                formError = null
                                vm.restoreExistingAccount { res ->
                                    res.onFailure {
                                        formError = "Could not restore account from server (${vm.settings.baseUrl}). Check Server setup or register as new user above."
                                    }
                                }
                            }
                        }

                        Text(
                            S.PRIVACY_NOTE.text(lang),
                            color = SaathiColors.Subtle,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                    }

                    // Server settings link (for Wi-Fi local testing)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .saathiGlassCard(SaathiShapes.Small, elevation = 4.dp)
                            .clickable { vm.navigateTo(AppViewModel.Screen.SETTINGS) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, tint = SaathiColors.GreenDark, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(S.SERVER_SETUP_OPEN.text(lang), color = SaathiColors.GreenDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(vm.settings.baseUrl, color = SaathiColors.Muted, fontSize = 13.sp)
                        }
                    }
                }

                OnboardingPhase.STEP_IDENTITY -> {
                    StepProgressHeader(step = 1, total = 3, title = "Personal details & language")
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiGlassCard(SaathiShapes.Card)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; formError = null },
                            label = { Text("Full name *") },
                            placeholder = { Text("e.g. Kamala Roy") },
                            singleLine = true,
                            shape = SaathiShapes.Small,
                            modifier = Modifier.fillMaxWidth(),
                            colors = saathiFieldColors(),
                        )
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { ageText = it.filter { c -> c.isDigit() }.take(3); formError = null },
                            label = { Text("Age") },
                            placeholder = { Text("e.g. 72") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = SaathiShapes.Small,
                            modifier = Modifier.fillMaxWidth(),
                            colors = saathiFieldColors(),
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it.take(20); formError = null },
                            label = { Text("Phone number (optional)") },
                            placeholder = { Text("e.g. +91 98300 00000") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = SaathiShapes.Small,
                            modifier = Modifier.fillMaxWidth(),
                            colors = saathiFieldColors(),
                        )
                        OutlinedTextField(
                            value = area,
                            onValueChange = { area = it },
                            label = { Text("Neighbourhood / Area") },
                            placeholder = { Text("e.g. Salt Lake") },
                            singleLine = true,
                            shape = SaathiShapes.Small,
                            modifier = Modifier.fillMaxWidth(),
                            colors = saathiFieldColors(),
                        )
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("City") },
                            placeholder = { Text("e.g. Kolkata") },
                            singleLine = true,
                            shape = SaathiShapes.Small,
                            modifier = Modifier.fillMaxWidth(),
                            colors = saathiFieldColors(),
                        )

                        SectionLabel("Preferred language")
                        LanguageChoice(lang) { vm.chooseLang(it) }

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(SaathiShapes.Small)
                                .background(SaathiColors.MintBg)
                                .border(1.dp, SaathiColors.GreenLine, SaathiShapes.Small)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(S.SPEAK_SLOWER.text(lang), color = SaathiColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text("Saathi speaks calmly at a gentler pace", color = SaathiColors.Muted, fontSize = 13.sp)
                            }
                            SaathiSwitch(speakSlower, S.SPEAK_SLOWER.text(lang)) { speakSlower = !speakSlower }
                        }
                    }

                    ButtonRow {
                        OutlineBigButton(S.BACK.text(lang), Modifier.weight(1f)) {
                            phase = OnboardingPhase.ACCOUNT_CHOICE
                        }
                        BigButton("Next step", Modifier.weight(1.4f)) {
                            if (name.trim().isEmpty()) {
                                formError = "Please enter your name to continue."
                                return@BigButton
                            }
                            formError = null
                            phase = OnboardingPhase.STEP_MEDICAL
                        }
                    }
                }

                OnboardingPhase.STEP_MEDICAL -> {
                    StepProgressHeader(step = 2, total = 3, title = "Medical ID & emergency contact")
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiGlassCard(SaathiShapes.Card)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(20.dp))
                            SectionLabel("Blood group (optional)")
                        }
                        BLOOD_GROUPS.chunked(3).forEach { rowItems ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowItems.forEach { bg ->
                                    val selected = bloodGroup.equals(bg, ignoreCase = true)
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .clip(SaathiShapes.Small)
                                            .background(if (selected) SaathiColors.GreenDeep else Color.White)
                                            .border(1.dp, if (selected) SaathiColors.Green else SaathiColors.Border, SaathiShapes.Small)
                                            .clickable { bloodGroup = if (selected) "" else bg },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            bg,
                                            color = if (selected) SaathiColors.GreenDark else SaathiColors.Text,
                                            fontSize = 14.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }

                        SectionLabel("Regular health conditions")
                        CONDITION_CHIPS.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { chip ->
                                    val selected = conditions.contains(chip, ignoreCase = true)
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .clip(SaathiShapes.Small)
                                            .background(if (selected) SaathiColors.GreenDeep else Color.White)
                                            .border(1.dp, if (selected) SaathiColors.Green else SaathiColors.Border, SaathiShapes.Small)
                                            .clickable { toggleConditionChip(chip) }
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            chip,
                                            color = if (selected) SaathiColors.GreenDark else SaathiColors.Text,
                                            fontSize = 14.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = conditions,
                            onValueChange = { conditions = it },
                            label = { Text("Conditions summary") },
                            placeholder = { Text("e.g. Blood Pressure, Diabetes") },
                            shape = SaathiShapes.Small,
                            modifier = Modifier.fillMaxWidth(),
                            colors = saathiFieldColors(),
                        )
                        OutlinedTextField(
                            value = allergies,
                            onValueChange = { allergies = it },
                            label = { Text("Known allergies") },
                            placeholder = { Text("e.g. Penicillin, Sulfa, or None") },
                            shape = SaathiShapes.Small,
                            modifier = Modifier.fillMaxWidth(),
                            colors = saathiFieldColors(),
                        )
                        OutlinedTextField(
                            value = emergencyNotes,
                            onValueChange = { emergencyNotes = it },
                            label = { Text("Care or emergency notes") },
                            placeholder = { Text("e.g. Keeps inhaler in bedside drawer") },
                            shape = SaathiShapes.Small,
                            modifier = Modifier.fillMaxWidth(),
                            colors = saathiFieldColors(),
                        )
                    }

                    // Primary Care Circle contact
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiGlassCard(SaathiShapes.Card)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SectionLabel("Primary care circle contact (optional)")
                        OutlinedTextField(
                            value = contactName,
                            onValueChange = { contactName = it },
                            label = { Text("Family or caregiver name") },
                            placeholder = { Text("e.g. Arjun Roy") },
                            singleLine = true,
                            shape = SaathiShapes.Small,
                            modifier = Modifier.fillMaxWidth(),
                            colors = saathiFieldColors(),
                        )
                        RELATION_CHIPS.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { rel ->
                                    val selected = contactRelation.equals(rel, ignoreCase = true)
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .clip(SaathiShapes.Small)
                                            .background(if (selected) SaathiColors.GreenDeep else Color.White)
                                            .border(1.dp, if (selected) SaathiColors.Green else SaathiColors.Border, SaathiShapes.Small)
                                            .clickable { contactRelation = rel },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            rel,
                                            color = if (selected) SaathiColors.GreenDark else SaathiColors.Text,
                                            fontSize = 14.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = contactPhone,
                            onValueChange = { contactPhone = it.take(20) },
                            label = { Text("Contact phone number") },
                            placeholder = { Text("e.g. +91 98300 00001") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = SaathiShapes.Small,
                            modifier = Modifier.fillMaxWidth(),
                            colors = saathiFieldColors(),
                        )
                    }

                    ButtonRow {
                        OutlineBigButton(S.BACK.text(lang), Modifier.weight(1f)) {
                            phase = OnboardingPhase.STEP_IDENTITY
                        }
                        BigButton("Next: Privacy", Modifier.weight(1.4f)) {
                            formError = null
                            phase = OnboardingPhase.STEP_PRIVACY
                        }
                    }
                }

                OnboardingPhase.STEP_PRIVACY -> {
                    StepProgressHeader(step = 3, total = 3, title = "Privacy, family sharing & finish")

                    // Summary review card
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiMintCard(SaathiShapes.Card)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Ready to create your Saathi space", color = SaathiColors.GreenDark, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            listOfNotNull(
                                name.trim(),
                                ageText.trim().takeIf { it.isNotEmpty() }?.let { "Age $it" },
                                listOf(area.trim(), city.trim()).filter { it.isNotEmpty() }.joinToString(", ").takeIf { it.isNotEmpty() },
                            ).joinToString(" · "),
                            color = SaathiColors.Text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Language: ${lang.label}" +
                                (if (bloodGroup.isNotBlank()) " · Blood $bloodGroup" else "") +
                                (if (contactName.isNotBlank()) " · Emergency: $contactName" else ""),
                            color = SaathiColors.Muted,
                            fontSize = 14.sp,
                        )
                    }

                    Column(
                        Modifier
                            .fillMaxWidth()
                            .saathiGlassCard(SaathiShapes.Card)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(20.dp))
                            SectionLabel(S.PRIVACY_SHARING.text(lang))
                        }
                        PrivacyToggleRow("Share medicine discipline & schedule", shareMedicines) { shareMedicines = !shareMedicines }
                        PrivacyToggleRow("Share clinic appointments with family", shareAppointments) { shareAppointments = !shareAppointments }
                        PrivacyToggleRow("Share daily check-in mood", shareMood) { shareMood = !shareMood }
                        PrivacyToggleRow("Share location alert on SOS", shareLocationOnSos) { shareLocationOnSos = !shareLocationOnSos }

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(SaathiShapes.Small)
                                .background(if (consentAccepted) SaathiColors.GreenDeep else Color.White)
                                .border(1.dp, if (consentAccepted) SaathiColors.Green else SaathiColors.AmberLine, SaathiShapes.Small)
                                .clickable { consentAccepted = !consentAccepted; formError = null }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = consentAccepted,
                                onCheckedChange = { consentAccepted = it; formError = null },
                                colors = CheckboxDefaults.colors(checkedColor = SaathiColors.Green, checkmarkColor = Color.White),
                            )
                            Text(
                                "I agree to save my profile and share my chosen care updates with family.",
                                color = SaathiColors.Text,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    ButtonRow {
                        OutlineBigButton(S.BACK.text(lang), Modifier.weight(1f), enabled = !vm.onboardingBusy) {
                            phase = OnboardingPhase.STEP_MEDICAL
                        }
                        BigButton(
                            text = if (vm.onboardingBusy) "Saving…" else "Complete setup",
                            modifier = Modifier.weight(1.5f),
                            enabled = !vm.onboardingBusy,
                            icon = Icons.Outlined.CheckCircle,
                        ) {
                            if (!consentAccepted) {
                                formError = "Please tick the consent box above to complete registration."
                                return@BigButton
                            }
                            formError = null
                            serverOfflineOffer = false
                            vm.submitOnboarding(buildSubmission(), allowOfflineFallback = false) { err ->
                                formError = err
                                serverOfflineOffer = true
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun StepProgressHeader(step: Int, total: Int, title: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .saathiGlassCard(SaathiShapes.Small, elevation = 4.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = SaathiColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "$step / $total",
                color = SaathiColors.GreenDark,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(SaathiShapes.Chip)
                    .background(SaathiColors.GreenDeep)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        LinearProgressIndicator(
            progress = { step.toFloat() / total.toFloat() },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(SaathiShapes.Pill),
            color = SaathiColors.Green,
            trackColor = SaathiColors.MintTrack,
        )
    }
}

@Composable
private fun PrivacyToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SaathiShapes.Small)
            .background(Color.White)
            .border(1.dp, SaathiColors.Border, SaathiShapes.Small)
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = SaathiColors.Text,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f).padding(end = 10.dp),
        )
        SaathiSwitch(checked, label, onToggle)
    }
}
