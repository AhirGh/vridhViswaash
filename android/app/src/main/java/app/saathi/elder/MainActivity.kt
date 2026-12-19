package app.saathi.elder

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import app.saathi.elder.ui.AppViewModel
import app.saathi.elder.ui.AppViewModel.Screen
import app.saathi.elder.ui.AppViewModel.Stage
import app.saathi.elder.ui.HealthMetricsScreen
import app.saathi.elder.ui.HomeScreen
import app.saathi.elder.ui.LiveScreen
import app.saathi.elder.ui.LoginScreen
import app.saathi.elder.ui.MedicinesScreen
import app.saathi.elder.ui.PeopleScreen
import app.saathi.elder.ui.PrescriptionFormScreen
import app.saathi.elder.ui.SaathiGlassBackdrop
import app.saathi.elder.ui.SaathiTabBar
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
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
            SaathiTheme {
                SaathiGlassBackdrop(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    BackHandler(enabled = vm.stage == Stage.LOGIN || vm.screen != Screen.HOME) {
                        if (vm.screen != Screen.HOME) vm.screen = Screen.HOME else vm.backToWelcome()
                    }
                    val showTabBar = vm.stage == Stage.APP && vm.screen in setOf(
                        Screen.HOME,
                        Screen.MEDICINES,
                        Screen.PEOPLE,
                        Screen.SETTINGS,
                    )
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            when {
                                // Settings can be opened from the sign-in page too (to set the server address).
                                vm.screen == Screen.SETTINGS && vm.stage != Stage.APP ->
                                    SettingsScreen(vm, standalone = true)
                                vm.stage == Stage.WELCOME -> WelcomeScreen(vm)
                                vm.stage == Stage.LOGIN -> LoginScreen(vm)
                                else -> when (vm.screen) {
                                    Screen.HOME -> HomeScreen(vm)
                                    Screen.MEDICINES -> MedicinesScreen(vm)
                                    Screen.PEOPLE -> PeopleScreen(vm)
                                    Screen.SETTINGS -> SettingsScreen(vm, standalone = false)
                                    Screen.TALK -> TalkScreen(vm)
                                    Screen.LIVE -> LiveScreen(vm)
                                    Screen.SCAN -> ScanScreen(vm)
                                    Screen.PRESCRIPTION_FORM -> PrescriptionFormScreen(vm)
                                    Screen.HEALTH_METRICS -> HealthMetricsScreen(vm)
                                }
                            }
                        }
                        if (showTabBar) {
                            SaathiTabBar(
                                current = vm.screen,
                                lang = vm.lang,
                                onSelect = { vm.screen = it },
                            )
                        }
                    }
                }
            }
        }
    }
}
