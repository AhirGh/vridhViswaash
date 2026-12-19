package app.saathi.elder.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.saathi.elder.auth.AccessibilityPreferences
import app.saathi.elder.data.Lang

/**
 * Module C5: Accessibility & Assisted Mode (H20).
 */
@Composable
fun AccessibilityModeScreen(
    prefs: AccessibilityPreferences,
    onPrefsChange: (AccessibilityPreferences) -> Unit,
    lang: Lang = Lang.BN,
    onOpenMenu: (() -> Unit)? = null,
    onBack: () -> Unit = {},
) {
    SaathiLinenTheme(extraLargeText = prefs.extraLargeText) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                LinenTopBar(
                    title = PS.A11Y_TITLE.text(lang),
                    subtitle = PS.A11Y_SUB.text(lang),
                    onOpenMenu = onOpenMenu,
                    onBack = onBack,
                )
            }

            item {
                LinenCard(
                    containerColor = LinenColors.SurfaceWarm,
                    borderColor = LinenColors.TerracottaBorder,
                ) {
                    LinenTagPill(
                        text = PS.A11Y_PREVIEW.text(lang),
                        backgroundColor = LinenColors.Surface,
                        textColor = LinenColors.Terracotta,
                        borderColor = LinenColors.TerracottaBorder,
                        icon = LinenIcons.Eye,
                    )
                    Text(PS.A11Y_PREVIEW_BODY.text(lang), style = MaterialTheme.typography.titleLarge)
                }
            }

            item {
                LinenToggleCard(
                    title = PS.A11Y_XL.text(lang),
                    description = PS.A11Y_XL_DESC.text(lang),
                    checked = prefs.extraLargeText,
                    onCheckedChange = { onPrefsChange(prefs.copy(extraLargeText = it)) },
                    icon = LinenIcons.Eye,
                    borderColor = LinenColors.NavyBorder,
                )
            }

            item {
                LinenToggleCard(
                    title = PS.A11Y_SLOW.text(lang),
                    description = PS.A11Y_SLOW_DESC.text(lang),
                    checked = prefs.slowerSpeechByDefault,
                    onCheckedChange = { onPrefsChange(prefs.copy(slowerSpeechByDefault = it)) },
                    icon = LinenIcons.Speaker,
                    iconTint = LinenColors.Terracotta,
                    iconBg = LinenColors.TerracottaSoft,
                    borderColor = LinenColors.TerracottaBorder,
                )
            }

            item {
                LinenToggleCard(
                    title = PS.A11Y_GENTLE.text(lang),
                    description = PS.A11Y_GENTLE_DESC.text(lang),
                    checked = prefs.gentleConfirmPrompts,
                    onCheckedChange = { onPrefsChange(prefs.copy(gentleConfirmPrompts = it)) },
                    icon = LinenIcons.CheckCircle,
                    borderColor = LinenColors.NavyBorder,
                )
            }

            item {
                LinenToggleCard(
                    title = PS.A11Y_GUARD.text(lang),
                    description = PS.A11Y_GUARD_DESC.text(lang),
                    checked = prefs.tapGuardDebounce,
                    onCheckedChange = { onPrefsChange(prefs.copy(tapGuardDebounce = it)) },
                    icon = LinenIcons.Shield,
                    iconTint = LinenColors.Terracotta,
                    iconBg = LinenColors.TerracottaSoft,
                    borderColor = LinenColors.TerracottaBorder,
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AccessibilityModeScreenPreview() {
    AccessibilityModeScreen(
        prefs = AccessibilityPreferences(extraLargeText = true),
        onPrefsChange = {},
        lang = Lang.EN,
        onOpenMenu = {},
    )
}
