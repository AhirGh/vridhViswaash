package app.saathi.elder

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import app.saathi.elder.ui.LoadingScreen
import app.saathi.elder.ui.MedicinesScreen
import app.saathi.elder.ui.OnboardingScreen
import app.saathi.elder.ui.PeopleScreen
import app.saathi.elder.ui.PrescriptionFormScreen
import app.saathi.elder.ui.ProfileScreen
import app.saathi.elder.ui.S
import app.saathi.elder.ui.SaathiGlobalNavBar
import app.saathi.elder.ui.SaathiGlassBackdrop
import app.saathi.elder.ui.SaathiTabBar
import app.saathi.elder.ui.SaathiTheme
import app.saathi.elder.ui.SaathiTime
import app.saathi.elder.ui.ScanScreen
import app.saathi.elder.ui.SettingsScreen
import app.saathi.elder.ui.TalkScreen
import app.saathi.elder.ui.motionAllowed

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
                    BackHandler(
                        enabled = vm.stage == Stage.ONBOARDING ||
                            (vm.stage == Stage.APP && vm.screen != Screen.HOME) ||
                            vm.screen == Screen.SETTINGS,
                    ) {
                        when {
                            vm.stage != Stage.APP && vm.screen == Screen.SETTINGS -> vm.screen = Screen.HOME
                            vm.screen == Screen.PROFILE -> vm.toggleProfile()
                            vm.stage == Stage.APP && vm.screen != Screen.HOME -> vm.navigateTo(Screen.HOME)
                            vm.stage == Stage.ONBOARDING -> vm.backToLoading()
                        }
                    }

                    val showTabBar = vm.stage == Stage.APP && vm.screen !in setOf(
                        Screen.LIVE,
                        Screen.TALK,
                    )
                    val animateMotion = motionAllowed()
                    val animMs = if (animateMotion) 220 else 0
                    val lang = vm.lang

                    Column(Modifier.fillMaxSize()) {
                        val windowLabel = when {
                            vm.stage != Stage.APP && vm.screen == Screen.SETTINGS -> S.SETTINGS.text(lang)
                            vm.stage == Stage.LOADING -> S.WELCOME_TITLE.text(lang).substringBefore(',')
                            vm.stage == Stage.ONBOARDING -> S.SETUP_BADGE.text(lang)
                            else -> when (vm.screen) {
                                Screen.HOME -> S.TAB_HOME.text(lang)
                                Screen.MEDICINES -> S.TAB_MEDS.text(lang)
                                Screen.PEOPLE -> S.TAB_PEOPLE.text(lang)
                                Screen.SETTINGS -> S.SETTINGS.text(lang)
                                Screen.TALK -> S.TALK_TITLE.text(lang)
                                Screen.LIVE -> S.LIVE_TITLE.text(lang)
                                Screen.SCAN -> S.SCAN_SHORT.text(lang)
                                Screen.PRESCRIPTION_FORM -> S.RX_FORM_SHORT.text(lang)
                                Screen.HEALTH_METRICS -> S.METRICS_TITLE.text(lang)
                                Screen.PROFILE -> S.PROFILE_TITLE.text(lang)
                            }
                        }
                        val firstName = (vm.state?.elder?.name ?: vm.accountName).orEmpty().substringBefore(' ')
                        val infoLine = when {
                            vm.stage == Stage.LOADING -> S.LOADING_TAGLINE.text(lang)
                            vm.stage == Stage.ONBOARDING -> vm.settings.baseUrl
                            vm.serverError -> listOfNotNull(
                                firstName.takeIf { it.isNotBlank() },
                                S.NAV_LOCAL.text(lang),
                            ).joinToString(" · ")
                            vm.state != null -> listOfNotNull(
                                firstName.takeIf { it.isNotBlank() },
                                "${SaathiTime.digits(lang, vm.state!!.medicineDiscipline.adherencePercent.toString())}% adherence",
                                S.NAV_CONNECTED.text(lang),
                            ).joinToString(" · ")
                            else -> S.CONNECTING.text(lang)
                        }

                        SaathiGlobalNavBar(
                            windowLabel = windowLabel,
                            infoLine = infoLine,
                            online = vm.stage == Stage.APP && !vm.serverError && vm.state != null,
                            profileActive = vm.screen == Screen.PROFILE,
                            canReturnHome = vm.stage == Stage.APP,
                            showUserIcon = vm.stage != Stage.LOADING || vm.isReturningUser(),
                            onLogoClick = {
                                if (vm.stage == Stage.APP) vm.navigateTo(Screen.HOME)
                            },
                            onUserIconClick = {
                                when (vm.stage) {
                                    Stage.APP -> vm.toggleProfile()
                                    Stage.ONBOARDING -> vm.screen = if (vm.screen == Screen.SETTINGS) Screen.HOME else Screen.SETTINGS
                                    Stage.LOADING -> vm.continueFromLoading()
                                }
                            },
                        )

                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            AnimatedContent(
                                targetState = Pair(vm.stage, vm.screen),
                                transitionSpec = {
                                    (fadeIn(tween(animMs)) + slideInHorizontally(tween(animMs)) { it / 10 })
                                        .togetherWith(fadeOut(tween(animMs)) + slideOutHorizontally(tween(animMs)) { -it / 10 })
                                },
                                label = "saathiNav",
                            ) { (st, scr) ->
                                when {
                                    // Settings can be opened from onboarding to configure the server address.
                                    scr == Screen.SETTINGS && st != Stage.APP ->
                                        SettingsScreen(vm, standalone = true)
                                    st == Stage.LOADING -> LoadingScreen(vm)
                                    st == Stage.ONBOARDING -> OnboardingScreen(vm)
                                    else -> when (scr) {
                                        Screen.HOME -> HomeScreen(vm)
                                        Screen.MEDICINES -> MedicinesScreen(vm)
                                        Screen.PEOPLE -> PeopleScreen(vm)
                                        Screen.SETTINGS -> SettingsScreen(vm, standalone = false)
                                        Screen.TALK -> TalkScreen(vm)
                                        Screen.LIVE -> LiveScreen(vm)
                                        Screen.SCAN -> ScanScreen(vm)
                                        Screen.PRESCRIPTION_FORM -> PrescriptionFormScreen(vm)
                                        Screen.HEALTH_METRICS -> HealthMetricsScreen(vm)
                                        Screen.PROFILE -> ProfileScreen(vm)
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = showTabBar,
                            enter = fadeIn(tween(animMs)) + slideInVertically(tween(animMs)) { it / 2 },
                            exit = fadeOut(tween(animMs)) + slideOutVertically(tween(animMs)) { it / 2 },
                        ) {
                            SaathiTabBar(
                                current = vm.screen,
                                lang = vm.lang,
                                onSelect = { vm.navigateTo(it) },
                            )
                        }
                    }
                }
            }
        }
    }
}
