package app.saathi.elder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Initial Loading / Splash screen:
 * - Displays the Saathi logo & wordmark header
 * - Renders the hero placeholder image from `<repo>/app_images/02_loading_screen_placeholder.*`
 * - Pinned bottom Continue button routes returning users directly to Home and new users into Onboarding
 */
@Composable
fun LoadingScreen(vm: AppViewModel) {
    val lang = vm.lang

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Scroll-safe hero placeholder & welcome card so small phones never clip the bottom Continue CTA
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp, max = 310.dp)
                    .saathiGlassCard(RoundedCornerShape(28.dp), elevation = 14.dp)
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(SaathiColors.MintBg, SaathiColors.BgBottom)))
                        .border(1.dp, SaathiColors.GreenLine.copy(alpha = 0.7f), RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    SaathiSlotImage(
                        slot = AppImageSlot.LOADING_HERO,
                        modifier = Modifier.fillMaxSize().padding(4.dp),
                        contentDescription = "Saathi loading illustration",
                        contentScale = ContentScale.Fit,
                        fallback = {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(110.dp)
                                        .saathiGlassCard(CircleShape, elevation = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = SaathiColors.Green,
                                        modifier = Modifier.size(52.dp),
                                    )
                                }
                                Text(
                                    "Placeholder · app_images/02_loading_screen_placeholder.png",
                                    color = SaathiColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                        },
                    )
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .saathiGlassCard(RoundedCornerShape(26.dp), elevation = 10.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    S.WELCOME_TITLE.text(lang),
                    color = SaathiColors.Text,
                    fontSize = 24.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    S.WELCOME_BODY.text(lang),
                    color = SaathiColors.Muted,
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                )
                Spacer(Modifier.height(2.dp))
                LanguageChoice(lang) { vm.chooseLang(it) }
            }
        }

        // Fixed Bottom Continue CTA
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BigButton(
                text = S.CONTINUE.text(lang),
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.AutoMirrored.Outlined.ArrowForward,
            ) { vm.continueFromLoading() }
        }
    }
}
