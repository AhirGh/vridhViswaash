package app.saathi.elder.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.saathi.elder.data.Lang

/**
 * Module C5: 3-Step Visual Guide & Safety Disclaimer in Scheme 3 Warm Linen palette.
 */
@Composable
fun HelpAboutScreen(
    lang: Lang = Lang.BN,
    extraLargeText: Boolean = false,
    onReadAloud: ((String) -> Unit)? = null,
    onOpenMenu: (() -> Unit)? = null,
    onBack: () -> Unit = {},
) {
    SaathiLinenTheme(extraLargeText = extraLargeText) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                LinenTopBar(
                    title = PS.HELP_TITLE.text(lang),
                    subtitle = PS.HELP_SUB.text(lang),
                    onOpenMenu = onOpenMenu,
                    onBack = onBack,
                )
            }

            item {
                LinenHeroBanner(
                    title = PS.HELP_TITLE.text(lang),
                    subtitle = PS.HELP_SUB.text(lang),
                    icon = LinenIcons.HelpCircle,
                    action = onReadAloud?.let { speak ->
                        {
                            LinenPillButton(
                                text = PS.READ_ALOUD.text(lang),
                                onClick = {
                                    speak(
                                        "${PS.HELP_STEP1_TITLE.text(lang)}. ${PS.HELP_STEP1_BODY.text(lang)} " +
                                            "${PS.HELP_STEP2_TITLE.text(lang)}. ${PS.HELP_STEP2_BODY.text(lang)} " +
                                            "${PS.HELP_STEP3_TITLE.text(lang)}. ${PS.HELP_STEP3_BODY.text(lang)}",
                                    )
                                },
                                icon = LinenIcons.Speaker,
                                containerColor = Color.White,
                                contentColor = LinenColors.Navy,
                            )
                        }
                    },
                )
            }

            item {
                GuideStepCard(
                    title = PS.HELP_STEP1_TITLE.text(lang),
                    body = PS.HELP_STEP1_BODY.text(lang),
                    icon = LinenIcons.Mic,
                    iconTint = LinenColors.Navy,
                    iconBg = LinenColors.NavySoft,
                    borderColor = LinenColors.NavyBorder,
                )
            }

            item {
                GuideStepCard(
                    title = PS.HELP_STEP2_TITLE.text(lang),
                    body = PS.HELP_STEP2_BODY.text(lang),
                    icon = LinenIcons.Bell,
                    iconTint = LinenColors.Terracotta,
                    iconBg = LinenColors.TerracottaSoft,
                    borderColor = LinenColors.TerracottaBorder,
                )
            }

            item {
                GuideStepCard(
                    title = PS.HELP_STEP3_TITLE.text(lang),
                    body = PS.HELP_STEP3_BODY.text(lang),
                    icon = LinenIcons.Alert,
                    iconTint = LinenColors.CrimsonSos,
                    iconBg = LinenColors.CrimsonSoft,
                    borderColor = LinenColors.CrimsonBorder,
                )
            }

            item {
                LinenCard(
                    borderColor = LinenColors.TerracottaBorder,
                    containerColor = LinenColors.SurfaceWarm,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(LinenIcons.Shield, contentDescription = null, tint = LinenColors.Terracotta)
                        Text(PS.DISCLAIMER_TITLE.text(lang), style = MaterialTheme.typography.titleLarge)
                    }
                    Text(PS.DISCLAIMER_BODY.text(lang), style = MaterialTheme.typography.bodyLarge)
                }
            }

            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(PS.APP_VERSION.text(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun GuideStepCard(
    title: String,
    body: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    borderColor: Color,
) {
    LinenCard(borderColor = borderColor) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(iconBg)
                    .border(1.dp, borderColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(body, color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HelpAboutScreenPreview() {
    HelpAboutScreen(lang = Lang.EN, onReadAloud = {}, onOpenMenu = {})
}
