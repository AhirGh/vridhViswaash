package app.saathi.elder.ui.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.saathi.elder.auth.PrivacyPreferences
import app.saathi.elder.data.Lang
import kotlinx.coroutines.launch

/**
 * Module C4: DPDP Privacy, Multilingual Consent & Family Sharing Controls (G3, G4, H4).
 */
@Composable
fun PrivacyConsentScreen(
    prefs: PrivacyPreferences,
    onPrefsChange: (PrivacyPreferences) -> Unit,
    lang: Lang = Lang.BN,
    extraLargeText: Boolean = false,
    onDeleteMyData: suspend () -> Result<Unit> = { Result.success(Unit) },
    onOpenMenu: (() -> Unit)? = null,
    onBack: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var busyDelete by remember { mutableStateOf(false) }
    var statusBanner by rememberSaveable { mutableStateOf<String?>(null) }
    var errorBanner by rememberSaveable { mutableStateOf<String?>(null) }

    SaathiLinenTheme(extraLargeText = extraLargeText) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                LinenTopBar(
                    title = PS.PRIVACY_TITLE.text(lang),
                    subtitle = PS.PRIVACY_SUB.text(lang),
                    onOpenMenu = onOpenMenu,
                    onBack = onBack,
                )
            }

            item {
                AnimatedVisibility(
                    visible = errorBanner != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    errorBanner?.let { LinenErrorBanner(it) }
                }
            }

            item {
                AnimatedVisibility(
                    visible = statusBanner != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    statusBanner?.let {
                        LinenTagPill(
                            text = it,
                            backgroundColor = LinenColors.SageSoft,
                            textColor = LinenColors.Sage,
                            borderColor = LinenColors.SageBorder,
                            icon = LinenIcons.CheckCircle,
                        )
                    }
                }
            }

            // DPDP Consent Summary Card (G3)
            item {
                LinenCard(borderColor = LinenColors.NavyBorder) {
                    LinenTagPill(
                        text = PS.DPDP_BADGE.text(lang),
                        backgroundColor = LinenColors.SageSoft,
                        textColor = LinenColors.Sage,
                        borderColor = LinenColors.SageBorder,
                        icon = LinenIcons.Shield,
                    )
                    Text(PS.DPDP_WHAT.text(lang), style = MaterialTheme.typography.bodyLarge)
                    LinenDivider()
                    Text(PS.DPDP_WHERE.text(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                    Text(PS.DPDP_AI.text(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                }
            }

            item {
                LinenToggleCard(
                    title = PS.ASSISTED_CONSENT.text(lang),
                    description = PS.PRIVACY_SUB.text(lang),
                    checked = prefs.familyAssistedConsent,
                    onCheckedChange = { onPrefsChange(prefs.copy(familyAssistedConsent = it)) },
                    icon = LinenIcons.User,
                    iconTint = LinenColors.Terracotta,
                    iconBg = LinenColors.TerracottaSoft,
                    borderColor = LinenColors.TerracottaBorder,
                )
            }

            item {
                if (prefs.consentAccepted) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        LinenTagPill(
                            text = PS.CONSENT_ACCEPTED.text(lang),
                            backgroundColor = LinenColors.SageSoft,
                            textColor = LinenColors.Sage,
                            borderColor = LinenColors.SageBorder,
                            icon = LinenIcons.CheckCircle,
                        )
                    }
                } else {
                    LinenPillButton(
                        text = PS.ACCEPT_CONSENT.text(lang),
                        onClick = { onPrefsChange(prefs.copy(consentAccepted = true)) },
                        icon = LinenIcons.CheckCircle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Elder Transparency & Sharing Controls (H4)
            item {
                LinenSectionHeader(
                    title = PS.SHARING_HEADER.text(lang),
                    subtitle = PS.PRIVACY_SUB.text(lang),
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinenToggleCard(
                        title = PS.SHARE_MOOD.text(lang),
                        description = PS.SHARE_MOOD_DESC.text(lang),
                        checked = prefs.shareCheckinMoodWithFamily,
                        onCheckedChange = { onPrefsChange(prefs.copy(shareCheckinMoodWithFamily = it)) },
                        icon = LinenIcons.HeartPulse,
                        borderColor = LinenColors.NavyBorder,
                    )
                    LinenToggleCard(
                        title = PS.SHARE_MEDS.text(lang),
                        description = PS.SHARE_MEDS_DESC.text(lang),
                        checked = prefs.shareMedicinesWithFamily,
                        onCheckedChange = { onPrefsChange(prefs.copy(shareMedicinesWithFamily = it)) },
                        icon = LinenIcons.Pill,
                        borderColor = LinenColors.NavyBorder,
                    )
                    LinenToggleCard(
                        title = PS.SHARE_APPTS.text(lang),
                        description = PS.SHARE_APPTS_DESC.text(lang),
                        checked = prefs.shareAppointmentsWithFamily,
                        onCheckedChange = { onPrefsChange(prefs.copy(shareAppointmentsWithFamily = it)) },
                        icon = LinenIcons.Bell,
                        borderColor = LinenColors.NavyBorder,
                    )
                    LinenToggleCard(
                        title = PS.SHARE_SOS.text(lang),
                        description = PS.SHARE_SOS_DESC.text(lang),
                        checked = true,
                        onCheckedChange = {},
                        icon = LinenIcons.Alert,
                        iconTint = LinenColors.Terracotta,
                        iconBg = LinenColors.TerracottaSoft,
                        borderColor = LinenColors.TerracottaBorder,
                        lockedBadge = PS.ALWAYS_ACTIVE.text(lang),
                    )
                }
            }

            // Delete My Data (G4)
            item {
                LinenCard(borderColor = LinenColors.CrimsonBorder) {
                    LinenOutlinePillButton(
                        text = PS.DELETE_BTN.text(lang),
                        onClick = { showDeleteDialog = true },
                        enabled = !busyDelete,
                        icon = LinenIcons.Trash,
                        accentColor = LinenColors.CrimsonSos,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showDeleteDialog) {
        LinenConfirmDialog(
            title = PS.DELETE_TITLE.text(lang),
            body = PS.DELETE_BODY.text(lang),
            confirmText = PS.DELETE_CONFIRM.text(lang),
            cancelText = PS.CANCEL.text(lang),
            destructive = true,
            onConfirm = {
                showDeleteDialog = false
                busyDelete = true
                errorBanner = null
                scope.launch {
                    val res = onDeleteMyData()
                    busyDelete = false
                    res.onSuccess {
                        onPrefsChange(PrivacyPreferences())
                        statusBanner = PS.DELETED_DONE.text(lang)
                    }.onFailure {
                        errorBanner = it.message ?: "Could not delete data."
                    }
                }
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PrivacyConsentScreenPreview() {
    PrivacyConsentScreen(
        prefs = PrivacyPreferences(),
        onPrefsChange = {},
        lang = Lang.EN,
        onOpenMenu = {},
    )
}
