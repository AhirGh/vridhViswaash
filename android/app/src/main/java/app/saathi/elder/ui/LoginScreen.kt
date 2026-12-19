package app.saathi.elder.ui

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.auth.Auth

/** Shown when the server needs a login. For the family member who sets the app up. English on purpose. */
@Composable
fun LoginScreen(vm: AppViewModel) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, androidx.compose.ui.Alignment.CenterVertically),
    ) {
        Text("Saathi", color = SaathiColors.Green, fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Text(
            "Sign in with your Google account. Everything Saathi keeps (medicines, bookings, alerts) is saved under this account.",
            color = SaathiColors.Text, fontSize = 18.sp,
        )
        if (!Auth.available(context)) {
            Text(
                "This app build has no Firebase setup yet, so sign-in is not possible. Add android/app/google-services.json and build again.",
                color = SaathiColors.Amber, fontSize = 15.sp,
            )
        }
        BigButton(
            if (vm.signingIn) "Signing in…" else "Sign in with Google",
            Modifier.fillMaxWidth(),
            enabled = !vm.signingIn && Auth.available(context),
        ) { (context as? Activity)?.let { vm.signIn(it) } }
        vm.loginError?.let { Text(it, color = SaathiColors.Amber, fontSize = 15.sp) }
        OutlineBigButton("Server settings", Modifier.fillMaxWidth()) { vm.screen = AppViewModel.Screen.SETTINGS }
    }
}
