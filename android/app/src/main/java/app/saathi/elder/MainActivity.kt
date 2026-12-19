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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.alarms.Alarms
import app.saathi.elder.auth.AndroidPrefsStore
import app.saathi.elder.auth.CareCircleSummary
import app.saathi.elder.auth.FakeAuthService
import app.saathi.elder.auth.PagesStorage
import app.saathi.elder.auth.SettingsCallbacks
import app.saathi.elder.sos.Sos
import app.saathi.elder.ui.AppViewModel
import app.saathi.elder.ui.AppViewModel.Screen
import app.saathi.elder.ui.HomeScreen
import app.saathi.elder.ui.LiveScreen
import app.saathi.elder.ui.LoginScreen as GoogleLoginScreen
import app.saathi.elder.ui.SaathiColors
import app.saathi.elder.ui.SaathiTheme
import app.saathi.elder.ui.ScanScreen
import app.saathi.elder.ui.SettingsScreen
import app.saathi.elder.ui.TalkScreen
import app.saathi.elder.ui.pages.AccessibilityModeScreen
import app.saathi.elder.ui.pages.AppSettingsScreen
import app.saathi.elder.ui.pages.HelpAboutScreen
import app.saathi.elder.ui.pages.LinenColors
import app.saathi.elder.ui.pages.LinenIcons
import app.saathi.elder.ui.pages.LoginScreen
import app.saathi.elder.ui.pages.MedicalIdScreen
import app.saathi.elder.ui.pages.PS
import app.saathi.elder.ui.pages.PrivacyConsentScreen
import app.saathi.elder.ui.pages.SaathiSidebarSheet
import app.saathi.elder.ui.pages.SidebarDestination
import app.saathi.elder.voice.Speech
import kotlinx.coroutines.launch

private enum class AppRoute(val depth: Int) {
    LOGIN(0),
    CORE(1),
    SETTINGS_HUB(2),
    MEDICAL_ID(3),
    PRIVACY(3),
    ACCESSIBILITY(3),
    HELP(3),
}

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wanted = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE)
        if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
        permissions.launch(wanted.toTypedArray())

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val drawerState = rememberDrawerState(DrawerValue.Closed)
            val prefsStore = remember { AndroidPrefsStore(context) }
            val storage = remember { PagesStorage(prefsStore) }
            val authService = remember { FakeAuthService(prefsStore) }
            val speech = remember { Speech(context) }
            DisposableEffect(Unit) { onDispose { speech.shutdown() } }

            var dignity by remember { mutableStateOf(storage.loadDignity()) }
            var privacy by remember { mutableStateOf(storage.loadPrivacy()) }
            var a11y by remember { mutableStateOf(storage.loadAccessibility()) }
            var medicalId by remember { mutableStateOf(storage.loadMedicalId()) }
            var pairedCode by remember { mutableStateOf(storage.loadPairedCode()) }

            var route by rememberSaveable {
                mutableStateOf(if (authService.currentUser != null) AppRoute.SETTINGS_HUB else AppRoute.LOGIN)
            }

            val lang = dignity.language
            val speechRate = if (a11y.slowerSpeechByDefault) 0.75f else dignity.speechSpeed.rate
            val readAloud: (String) -> Unit = { spokenText ->
                scope.launch { speech.speak(spokenText, lang, speechRate) }
            }
            val openMenu: () -> Unit = { scope.launch { drawerState.open() } }

            val careContacts = vm.state?.contacts?.map { c ->
                CareCircleSummary(name = c.name, relation = c.relation, phone = c.phone, telegramLinked = false)
            } ?: listOf(
                CareCircleSummary("Arjun Roy", "Son", "+91 98300 00001", telegramLinked = true),
                CareCircleSummary("Mrs. Das", "Neighbour", "+91 98300 00002", telegramLinked = false),
                CareCircleSummary("Rahul Sen", "Care Responder", "+91 98300 00003", telegramLinked = true),
            )

            val settingsCallbacks = SettingsCallbacks(
                serverUrl = vm.settings.baseUrl,
                onSaveServerUrl = { vm.settings.baseUrl = it },
                onTestConnection = {
                    runCatching { vm.api.state() }
                        .map { state ->
                            vm.refresh()
                            "Connected. ${state.elder.name}'s data loaded (${state.mode})."
                        }
                        .getOrElse { "Offline demo mode. Start server-kt on port 8787 to connect." }
                },
                onRearmAlarms = {
                    val meds = vm.state?.medicinesToday
                    if (meds == null) {
                        "Connect to server once to load medicine schedule."
                    } else {
                        Alarms.schedule(context, meds)
                        "${Alarms.upcoming(Alarms.slotsFor(meds)).size} alarms scheduled for the next 7 days."
                    }
                },
                elderName = vm.state?.elder?.name ?: medicalId.fullName,
                elderLocation = vm.state?.elder?.let { "${it.area}, ${it.city}" } ?: "Salt Lake, Kolkata",
                careCircle = careContacts,
            )

            val sidebarItems = listOf(
                SidebarDestination("CORE_HOME", "Elder Home", "Medicines, call & SOS", LinenIcons.Home),
                SidebarDestination("CORE_TALK", "Talk to Saathi", "Voice & confirm card", LinenIcons.Mic),
                SidebarDestination("CORE_LIVE", "Live talk", "Speak and Saathi answers", LinenIcons.Mic),
                SidebarDestination("CORE_SCAN", "Scan prescription", "Photo to medicines", LinenIcons.Eye),
                SidebarDestination("SETTINGS_HUB", PS.SETTINGS_TITLE.text(lang), "Language, alarms & server", LinenIcons.Gear),
                SidebarDestination("MEDICAL_ID", PS.MED_ID_TITLE.text(lang), "Blood group, allergies, meds", LinenIcons.HeartPulse, warmAccent = true),
                SidebarDestination("PRIVACY", PS.PRIVACY_TITLE.text(lang), "DPDP consent & sharing", LinenIcons.Shield),
                SidebarDestination("ACCESSIBILITY", PS.A11Y_TITLE.text(lang), "Large text & slower voice", LinenIcons.Eye),
                SidebarDestination("HELP", PS.HELP_TITLE.text(lang), "3-step guide & disclaimer", LinenIcons.HelpCircle, warmAccent = true),
                SidebarDestination("LOGIN", "Account & Pairing", "OTP login & 6-digit code", LinenIcons.User),
            )

            val activeSidebarId = when (route) {
                AppRoute.CORE -> when (vm.screen) {
                    Screen.TALK -> "CORE_TALK"
                    Screen.LIVE -> "CORE_LIVE"
                    Screen.SCAN -> "CORE_SCAN"
                    else -> "CORE_HOME"
                }
                AppRoute.SETTINGS_HUB -> "SETTINGS_HUB"
                AppRoute.MEDICAL_ID -> "MEDICAL_ID"
                AppRoute.PRIVACY -> "PRIVACY"
                AppRoute.ACCESSIBILITY -> "ACCESSIBILITY"
                AppRoute.HELP -> "HELP"
                AppRoute.LOGIN -> "LOGIN"
            }

            BackHandler(enabled = drawerState.isOpen) {
                scope.launch { drawerState.close() }
            }

            BackHandler(enabled = !drawerState.isOpen && (route != AppRoute.CORE || vm.screen != Screen.HOME)) {
                when (route) {
                    AppRoute.PRIVACY, AppRoute.MEDICAL_ID, AppRoute.ACCESSIBILITY, AppRoute.HELP ->
                        route = AppRoute.SETTINGS_HUB
                    AppRoute.SETTINGS_HUB -> route = AppRoute.CORE
                    AppRoute.LOGIN -> route = AppRoute.CORE
                    AppRoute.CORE -> vm.screen = Screen.HOME
                }
            }

            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    SaathiSidebarSheet(
                        elderName = settingsCallbacks.elderName,
                        elderLocation = settingsCallbacks.elderLocation,
                        activeId = activeSidebarId,
                        items = sidebarItems,
                        onSelect = { dest ->
                            scope.launch { drawerState.close() }
                            when (dest.id) {
                                "CORE_HOME" -> { vm.screen = Screen.HOME; route = AppRoute.CORE }
                                "CORE_TALK" -> { vm.screen = Screen.TALK; route = AppRoute.CORE }
                                "CORE_LIVE" -> { vm.screen = Screen.LIVE; route = AppRoute.CORE }
                                "CORE_SCAN" -> { vm.screen = Screen.SCAN; route = AppRoute.CORE }
                                "SETTINGS_HUB" -> route = AppRoute.SETTINGS_HUB
                                "MEDICAL_ID" -> route = AppRoute.MEDICAL_ID
                                "PRIVACY" -> route = AppRoute.PRIVACY
                                "ACCESSIBILITY" -> route = AppRoute.ACCESSIBILITY
                                "HELP" -> route = AppRoute.HELP
                                "LOGIN" -> route = AppRoute.LOGIN
                            }
                        },
                    )
                },
            ) {
                AnimatedContent(
                    targetState = route,
                    label = "saathi_window_transition",
                    transitionSpec = {
                        val forward = targetState.depth >= initialState.depth
                        val duration = 260
                        val slideIn = slideInHorizontally(tween(duration, easing = FastOutSlowInEasing)) { w ->
                            if (forward) w / 5 else -w / 5
                        } + fadeIn(tween(duration)) + scaleIn(initialScale = 0.985f, animationSpec = tween(duration))
                        val slideOut = slideOutHorizontally(tween(duration, easing = FastOutSlowInEasing)) { w ->
                            if (forward) -w / 6 else w / 5
                        } + fadeOut(tween(180))
                        slideIn togetherWith slideOut
                    },
                ) { activeRoute ->
                    if (activeRoute == AppRoute.CORE) {
                        SaathiTheme {
                            Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding(), color = SaathiColors.Bg) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (vm.needsLogin && vm.screen != Screen.SETTINGS) {
                                        GoogleLoginScreen(vm)
                                    } else AnimatedContent(
                                        targetState = vm.screen,
                                        label = "core_screen_transition",
                                        transitionSpec = {
                                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.985f, animationSpec = tween(220)))
                                                .togetherWith(fadeOut(tween(160)))
                                        },
                                    ) { screen ->
                                        when (screen) {
                                            Screen.HOME -> HomeScreen(vm)
                                            Screen.TALK -> TalkScreen(vm)
                                            Screen.SETTINGS -> SettingsScreen(vm)
                                            Screen.LIVE -> LiveScreen(vm)
                                            Screen.SCAN -> ScanScreen(vm)
                                        }
                                    }
                                    Button(
                                        onClick = openMenu,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, LinenColors.NavyBorder),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = LinenColors.Navy,
                                            contentColor = LinenColors.OnNavy,
                                        ),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(16.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                            Icon(LinenIcons.Menu, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Menu", fontSize = 15.sp)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding(), color = LinenColors.Bg) {
                            when (activeRoute) {
                                AppRoute.LOGIN -> LoginScreen(
                                    authService = authService,
                                    lang = lang,
                                    onLangChange = { newLang ->
                                        dignity = dignity.copy(language = newLang)
                                        storage.saveDignity(dignity)
                                        vm.chooseLang(newLang)
                                    },
                                    initialPairedCode = pairedCode,
                                    onPairFamilyCode = { code ->
                                        pairedCode = code
                                        storage.savePairedCode(code)
                                    },
                                    onSignedIn = { route = AppRoute.SETTINGS_HUB },
                                    onSkipDemo = { route = AppRoute.SETTINGS_HUB },
                                    onOpenMenu = openMenu,
                                )

                                AppRoute.SETTINGS_HUB -> AppSettingsScreen(
                                    callbacks = settingsCallbacks,
                                    dignity = dignity,
                                    onDignityChange = { updated ->
                                        dignity = updated
                                        storage.saveDignity(updated)
                                        vm.chooseLang(updated.language)
                                    },
                                    extraLargeText = a11y.extraLargeText,
                                    onOpenMenu = openMenu,
                                    onBack = { route = AppRoute.CORE; vm.screen = Screen.HOME },
                                    onOpenPrivacy = { route = AppRoute.PRIVACY },
                                    onOpenMedicalId = { route = AppRoute.MEDICAL_ID },
                                    onOpenAccessibility = { route = AppRoute.ACCESSIBILITY },
                                    onOpenHelp = { route = AppRoute.HELP },
                                    onSignOut = {
                                        scope.launch {
                                            authService.signOut()
                                            route = AppRoute.LOGIN
                                        }
                                    },
                                )

                                AppRoute.PRIVACY -> PrivacyConsentScreen(
                                    prefs = privacy,
                                    onPrefsChange = { updated ->
                                        privacy = updated
                                        storage.savePrivacy(updated)
                                    },
                                    lang = lang,
                                    extraLargeText = a11y.extraLargeText,
                                    onDeleteMyData = {
                                        storage.clearHealthAndPrivacyData()
                                        privacy = storage.loadPrivacy()
                                        Result.success(Unit)
                                    },
                                    onOpenMenu = openMenu,
                                    onBack = { route = AppRoute.SETTINGS_HUB },
                                )

                                AppRoute.MEDICAL_ID -> MedicalIdScreen(
                                    profile = medicalId,
                                    onSaveProfile = { updated ->
                                        medicalId = updated
                                        storage.saveMedicalId(updated)
                                    },
                                    lang = lang,
                                    extraLargeText = a11y.extraLargeText,
                                    onReadAloud = readAloud,
                                    onCallEmergencyContact = { phone -> Sos.dial(context, phone) },
                                    onOpenMenu = openMenu,
                                    onBack = { route = AppRoute.SETTINGS_HUB },
                                )

                                AppRoute.ACCESSIBILITY -> AccessibilityModeScreen(
                                    prefs = a11y,
                                    onPrefsChange = { updated ->
                                        a11y = updated
                                        storage.saveAccessibility(updated)
                                    },
                                    lang = lang,
                                    onOpenMenu = openMenu,
                                    onBack = { route = AppRoute.SETTINGS_HUB },
                                )

                                AppRoute.HELP -> HelpAboutScreen(
                                    lang = lang,
                                    extraLargeText = a11y.extraLargeText,
                                    onReadAloud = readAloud,
                                    onOpenMenu = openMenu,
                                    onBack = { route = AppRoute.SETTINGS_HUB },
                                )

                                AppRoute.CORE -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}
