package app.saathi.elder.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Saathi Glass Welcome screen (not in HTML mockup — designed in matching mint-white glass language).
 */
@Composable
fun WelcomeScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val photo = remember { context.resources.getIdentifier("welcome_doctor", "drawable", context.packageName) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (photo != 0) {
                Image(
                    painterResource(photo),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(SaathiColors.MintBg, SaathiColors.BgBottom))),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(144.dp)
                            .saathiGlassCard(CircleShape, elevation = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Person, contentDescription = null, tint = SaathiColors.Green, modifier = Modifier.size(68.dp))
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, SaathiColors.BgMid))),
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .saathiGlassCard(RoundedCornerShape(30.dp), elevation = 14.dp)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Wordmark()
            Text(
                S.WELCOME_TITLE.text(lang),
                color = SaathiColors.Text,
                fontSize = 28.sp,
                lineHeight = 35.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                S.WELCOME_BODY.text(lang),
                color = SaathiColors.Muted,
                fontSize = 17.sp,
                lineHeight = 24.sp,
            )
            Spacer(Modifier.height(2.dp))
            BigButton(S.CONTINUE.text(lang), Modifier.fillMaxWidth()) { vm.continueToLogin() }
            LanguageChoice(lang) { vm.chooseLang(it) }
        }
    }
}
