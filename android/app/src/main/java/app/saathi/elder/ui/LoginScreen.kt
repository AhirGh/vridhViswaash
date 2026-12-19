package app.saathi.elder.ui

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.auth.Auth

/**
 * Saathi Glass Google Sign-In screen (not in HTML mockup — designed in matching mint-white glass language).
 */
@Composable
fun LoginScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val ready = Auth.available(context)

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Wordmark()
            RoundIconButton(Icons.AutoMirrored.Outlined.ArrowBack, S.BACK.text(lang)) { vm.backToWelcome() }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .saathiGlassCard(RoundedCornerShape(28.dp), elevation = 14.dp)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                S.SIGNIN_TITLE.text(lang),
                color = SaathiColors.Text,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                S.SIGNIN_BODY.text(lang),
                color = SaathiColors.Muted,
                fontSize = 17.sp,
                lineHeight = 25.sp,
            )

            if (!ready) {
                Text(
                    "This build has no Firebase setup, so Google sign-in is unavailable. Add android/app/google-services.json and rebuild.",
                    color = SaathiColors.Amber,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .saathiCautionCard(SaathiShapes.Small, elevation = 2.dp)
                        .padding(12.dp),
                )
            }

            vm.loginError?.let { err ->
                Text(
                    err,
                    color = SaathiColors.Red,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .saathiUrgentCard(SaathiShapes.Small, elevation = 2.dp)
                        .padding(12.dp),
                )
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = { (context as? Activity)?.let { vm.signIn(it) } },
                enabled = ready && !vm.signingIn,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = SaathiColors.Shadow, spotColor = SaathiColors.Shadow),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, SaathiColors.Border),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = SaathiColors.Text,
                    disabledContainerColor = SaathiColors.Surface2,
                    disabledContentColor = SaathiColors.Subtle,
                ),
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(SaathiColors.GreenDeep),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("G", color = SaathiColors.GreenDark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    (if (vm.signingIn) S.SIGNING_IN else S.GOOGLE_BTN).text(lang),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                S.PRIVACY_NOTE.text(lang),
                color = SaathiColors.Muted,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Row(
                Modifier
                    .heightIn(min = 48.dp)
                    .saathiGlassCard(SaathiShapes.Pill, elevation = 4.dp)
                    .clickable { vm.screen = AppViewModel.Screen.SETTINGS }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = null, tint = SaathiColors.GreenDark, modifier = Modifier.size(18.dp))
                Text(S.SERVER_SETUP_OPEN.text(lang), color = SaathiColors.GreenDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
