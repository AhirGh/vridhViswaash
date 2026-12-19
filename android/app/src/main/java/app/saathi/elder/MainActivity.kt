package app.saathi.elder

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.saathi.elder.ui.AppViewModel
import app.saathi.elder.ui.AppViewModel.Screen
import app.saathi.elder.ui.AppViewModel.Stage
import app.saathi.elder.ui.HealthMetricsScreen
import app.saathi.elder.ui.HomeScreen
import app.saathi.elder.ui.LiveScreen
import app.saathi.elder.ui.LoginScreen
import app.saathi.elder.ui.PrescriptionFormScreen
import app.saathi.elder.ui.SaathiColors
import app.saathi.elder.ui.SaathiTheme
import app.saathi.elder.ui.ScanScreen
import app.saathi.elder.ui.SettingsScreen
import app.saathi.elder.ui.TalkScreen
import app.saathi.elder.ui.WelcomeScreen

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wanted = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
        permissions.launch(wanted.toTypedArray())

        setContent {
            SaathiTheme {
                Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding(), color = SaathiColors.Bg) {
                    // Back: sign-in goes back to the welcome page; any other screen goes back to home.
                    BackHandler(enabled = vm.stage == Stage.LOGIN || vm.screen != Screen.HOME) {
                        if (vm.screen != Screen.HOME) vm.screen = Screen.HOME else vm.backToWelcome()
                    }
                    when {
                        // Settings can be opened from the sign-in page too (to set the server address).
                        vm.screen == Screen.SETTINGS -> SettingsScreen(vm)
                        vm.stage == Stage.WELCOME -> WelcomeScreen(vm)
                        vm.stage == Stage.LOGIN -> LoginScreen(vm)
                        else -> when (vm.screen) {
                            Screen.HOME -> HomeScreen(vm)
                            Screen.TALK -> TalkScreen(vm)
                            Screen.LIVE -> LiveScreen(vm)
                            Screen.SCAN -> ScanScreen(vm)
                            Screen.PRESCRIPTION_FORM -> PrescriptionFormScreen(vm)
                            Screen.HEALTH_METRICS -> HealthMetricsScreen(vm)
                            Screen.SETTINGS -> SettingsScreen(vm)
                        }
                    }
                }
            }
        }
    }
}
