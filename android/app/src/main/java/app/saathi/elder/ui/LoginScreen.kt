package app.saathi.elder.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.auth.Auth

/** Sign in or sign up, in one step, with Google through Firebase. A new person gets an account automatically. */
@Composable
fun LoginScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val lang = vm.lang
    val ready = Auth.available(context)

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Wordmark()
            RoundIconButton(Icons.AutoMirrored.Outlined.ArrowBack, S.BACK.text(lang)) { vm.backToWelcome() }
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(S.SIGNIN_TITLE.text(lang), color = SaathiColors.Text, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.size(14.dp))
            Text(S.SIGNIN_BODY.text(lang), color = SaathiColors.Muted, fontSize = 18.sp, lineHeight = 27.sp)
            if (!ready) {
                Spacer(Modifier.size(16.dp))
                Text(
                    "This build has no Firebase setup, so Google sign-in is not possible. Add android/app/google-services.json and build again.",
                    color = SaathiColors.Amber, fontSize = 15.sp,
                )
            }
            vm.loginError?.let {
                Spacer(Modifier.size(16.dp))
                Text(it, color = SaathiColors.Amber, fontSize = 16.sp, lineHeight = 22.sp)
            }
        }

        // The Google button: a light pill so it reads as a different kind of action from our green one.
        Button(
            onClick = { (context as? Activity)?.let { vm.signIn(it) } },
            enabled = ready && !vm.signingIn,
            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
            shape = SaathiShapes.Pill,
            colors = ButtonDefaults.buttonColors(
                containerColor = SaathiColors.Text, contentColor = SaathiColors.InkOnGreen,
                disabledContainerColor = SaathiColors.Surface2, disabledContentColor = SaathiColors.Muted,
            ),
        ) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(SaathiColors.InkOnGreen), contentAlignment = Alignment.Center) {
                Text("G", color = SaathiColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Text((if (vm.signingIn) S.SIGNING_IN else S.GOOGLE_BTN).text(lang), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.size(14.dp))
        Text(S.PRIVACY_NOTE.text(lang), color = SaathiColors.Muted, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.fillMaxWidth())
        Text(
            "Server settings", color = SaathiColors.Muted, fontSize = 15.sp,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { vm.screen = AppViewModel.Screen.SETTINGS }.padding(top = 14.dp),
        )
    }
}
