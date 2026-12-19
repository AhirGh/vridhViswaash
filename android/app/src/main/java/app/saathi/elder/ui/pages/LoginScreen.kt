package app.saathi.elder.ui.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.saathi.elder.auth.AccountUser
import app.saathi.elder.auth.AuthService
import app.saathi.elder.auth.FakeAuthService
import app.saathi.elder.auth.FamilyLinkCode
import app.saathi.elder.auth.PhoneAuthValidator
import app.saathi.elder.auth.UserRole
import app.saathi.elder.data.Lang
import kotlinx.coroutines.launch

/**
 * Module C2: Login & Family Care-Circle Pairing Screen.
 * Mobile-optimized with vertical stacking, harmonic borders, and smooth animated states.
 */
@Composable
fun LoginScreen(
    authService: AuthService,
    lang: Lang = Lang.BN,
    onLangChange: (Lang) -> Unit = {},
    initialPairedCode: String? = null,
    onPairFamilyCode: (String) -> Unit = {},
    onSignedIn: (AccountUser) -> Unit = {},
    onSkipDemo: (() -> Unit)? = null,
    onOpenMenu: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var isElderRole by rememberSaveable { mutableStateOf(true) }
    var phone by rememberSaveable { mutableStateOf("") }
    var otpSent by rememberSaveable { mutableStateOf(false) }
    var otp by rememberSaveable { mutableStateOf("") }
    var linkCode by rememberSaveable { mutableStateOf(initialPairedCode.orEmpty()) }
    var pairedStatus by rememberSaveable { mutableStateOf(initialPairedCode) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by rememberSaveable { mutableStateOf<String?>(null) }

    fun submitOtpRequest() {
        keyboard?.hide()
        errorMsg = null
        val normalized = PhoneAuthValidator.normalizeIndianPhone(phone)
        if (!PhoneAuthValidator.isValidPhone(normalized)) {
            errorMsg = "Please enter a valid 10-digit mobile number."
            return
        }
        (authService as? FakeAuthService)?.apply {
            setPendingRole(if (isElderRole) UserRole.ELDER else UserRole.FAMILY)
            requestOtp(normalized)
        }
        phone = normalized
        otpSent = true
    }

    fun verifyOtp() {
        keyboard?.hide()
        errorMsg = null
        if (!PhoneAuthValidator.isValidOtp(otp)) {
            errorMsg = "Enter the 6-digit verification code."
            return
        }
        busy = true
        scope.launch {
            (authService as? FakeAuthService)?.setPendingRole(if (isElderRole) UserRole.ELDER else UserRole.FAMILY)
            val res = authService.signInWithOtp(phone, otp)
            busy = false
            res.onSuccess(onSignedIn)
                .onFailure { errorMsg = it.message ?: "Verification failed. Please try again." }
        }
    }

    SaathiLinenTheme {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                LinenTopBar(
                    title = "Saathi",
                    subtitle = if (isElderRole) PS.ROLE_ELDER.text(lang) else PS.ROLE_FAMILY.text(lang),
                    onOpenMenu = onOpenMenu,
                    trailing = {
                        LinenTagPill(
                            text = lang.label,
                            backgroundColor = LinenColors.NavySoft,
                            textColor = LinenColors.Navy,
                            borderColor = LinenColors.NavyBorder,
                        )
                    },
                )
            }

            // Full-width 3-language selector row so labels never wrap or collide with the header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Lang.entries.forEach { entry ->
                        val selected = entry == lang
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) LinenColors.Navy else LinenColors.Surface)
                                .border(1.2.dp, if (selected) LinenColors.Navy else LinenColors.Border, RoundedCornerShape(50))
                                .clickable { onLangChange(entry) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = entry.label,
                                color = if (selected) LinenColors.OnNavy else LinenColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item {
                LinenHeroBanner(
                    title = PS.LOGIN_WELCOME.text(lang),
                    subtitle = PS.LOGIN_SUB.text(lang),
                    icon = LinenIcons.Shield,
                )
            }

            item {
                AnimatedVisibility(
                    visible = errorMsg != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    errorMsg?.let {
                        LinenErrorBanner(
                            message = it,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                        )
                    }
                }
            }

            item {
                LinenSegmentedRoleToggle(
                    leftLabel = PS.ROLE_ELDER.text(lang),
                    rightLabel = PS.ROLE_FAMILY.text(lang),
                    leftSelected = isElderRole,
                    onSelectLeft = { isElderRole = true },
                    onSelectRight = { isElderRole = false },
                )
            }

            item {
                LinenCard(borderColor = LinenColors.NavyBorder) {
                    LinenTextField(
                        value = phone,
                        onValueChange = { phone = it; errorMsg = null },
                        label = PS.PHONE_LABEL.text(lang),
                        placeholder = PS.PHONE_HINT.text(lang),
                        leadingIcon = LinenIcons.Phone,
                        isError = errorMsg != null && !otpSent,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!otpSent) submitOtpRequest() }),
                    )

                    AnimatedVisibility(visible = !otpSent) {
                        LinenPillButton(
                            text = PS.SEND_OTP.text(lang),
                            onClick = ::submitOtpRequest,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    AnimatedVisibility(
                        visible = otpSent,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LinenTextField(
                                value = otp,
                                onValueChange = { otp = it.filter { c -> c.isDigit() }.take(6); errorMsg = null },
                                label = PS.OTP_LABEL.text(lang),
                                placeholder = PS.OTP_HINT.text(lang),
                                leadingIcon = LinenIcons.Lock,
                                isError = errorMsg != null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { verifyOtp() }),
                            )
                            LinenPillButton(
                                text = PS.VERIFY_LOGIN.text(lang),
                                onClick = ::verifyOtp,
                                enabled = !busy,
                                icon = LinenIcons.CheckCircle,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            LinenOutlinePillButton(
                                text = PS.RESEND_OTP.text(lang),
                                onClick = { otpSent = false; otp = ""; errorMsg = null },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    AnimatedVisibility(visible = !isElderRole) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LinenDivider()
                            Text(PS.OR_FAMILY.text(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                            LinenOutlinePillButton(
                                text = PS.GOOGLE_SIGN_IN.text(lang),
                                onClick = {
                                    busy = true
                                    errorMsg = null
                                    scope.launch {
                                        (authService as? FakeAuthService)?.setPendingRole(UserRole.FAMILY)
                                        val res = authService.signInWithGoogle("demo_google_id_token")
                                        busy = false
                                        res.onSuccess(onSignedIn).onFailure { errorMsg = it.message }
                                    }
                                },
                                enabled = !busy,
                                icon = LinenIcons.User,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // 6-Digit Family Link Code Card (vertically stacked actions for clean mobile layout)
            item {
                LinenCard(borderColor = LinenColors.TerracottaBorder) {
                    LinenTagPill(
                        text = "Family Pairing · F3",
                        backgroundColor = LinenColors.TerracottaSoft,
                        textColor = LinenColors.Terracotta,
                        borderColor = LinenColors.TerracottaBorder,
                        icon = LinenIcons.Link,
                    )
                    Text(PS.PAIR_TITLE.text(lang), style = MaterialTheme.typography.titleLarge)
                    Text(PS.PAIR_DESC.text(lang), color = LinenColors.TextMuted, style = MaterialTheme.typography.bodyMedium)

                    if (!pairedStatus.isNullOrBlank()) {
                        LinenTagPill(
                            text = PS.PAIR_SUCCESS.text(lang, mapOf("code" to FamilyLinkCode.formatSpaced(pairedStatus!!))),
                            backgroundColor = LinenColors.SageSoft,
                            textColor = LinenColors.Sage,
                            borderColor = LinenColors.SageBorder,
                            icon = LinenIcons.CheckCircle,
                        )
                    }

                    LinenTextField(
                        value = linkCode,
                        onValueChange = { linkCode = FamilyLinkCode.normalize(it); errorMsg = null },
                        label = PS.PAIR_TITLE.text(lang),
                        placeholder = PS.PAIR_HINT.text(lang),
                        leadingIcon = LinenIcons.Link,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinenPillButton(
                            text = PS.PAIR_CONNECT.text(lang),
                            onClick = {
                                if (FamilyLinkCode.isValid(linkCode)) {
                                    pairedStatus = linkCode
                                    onPairFamilyCode(linkCode)
                                } else {
                                    errorMsg = "Please enter a valid 6-digit family link code."
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LinenOutlinePillButton(
                            text = PS.PAIR_GENERATE.text(lang),
                            onClick = {
                                val generated = FamilyLinkCode.generate()
                                linkCode = generated
                                pairedStatus = generated
                                onPairFamilyCode(generated)
                            },
                            accentColor = LinenColors.Terracotta,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (onSkipDemo != null) {
                item {
                    OutlinedButton(
                        onClick = onSkipDemo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.2.dp, LinenColors.BorderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LinenColors.TextMuted),
                    ) {
                        Text(PS.SKIP_DEMO.text(lang), style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginScreenPreview() {
    LoginScreen(
        authService = FakeAuthService(),
        lang = Lang.EN,
        onSkipDemo = {},
        onOpenMenu = {},
    )
}
