package app.saathi.elder

import app.saathi.elder.data.AppState
import app.saathi.elder.data.Lang
import app.saathi.elder.data.SaathiJson
import app.saathi.elder.data.UpdateProfileRequest
import app.saathi.elder.data.UpdateSettingsRequest
import app.saathi.elder.ui.AppImageResolver
import app.saathi.elder.ui.AppImageSlot
import app.saathi.elder.ui.AppViewModel
import app.saathi.elder.ui.OnboardingFlowLogic
import app.saathi.elder.ui.OnboardingSubmission
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingAndAssetsTest {
    @Test
    fun `initial stage is LOADING`() {
        assertEquals(AppViewModel.Stage.LOADING, OnboardingFlowLogic.initialStage())
    }

    @Test
    fun `returning user routing skips onboarding only when logged in and setup complete`() {
        // Fresh user without Firebase -> must go through Onboarding
        assertFalse(
            OnboardingFlowLogic.isReturningUser(
                firebaseAvailable = false,
                firebaseSignedIn = false,
                registeredLocally = false,
                onboardingDone = false,
                serverOnboarded = false,
            ),
        )

        // Registered & onboarded locally -> goes directly to Home after Continue
        assertTrue(
            OnboardingFlowLogic.isReturningUser(
                firebaseAvailable = false,
                firebaseSignedIn = false,
                registeredLocally = true,
                onboardingDone = true,
                serverOnboarded = false,
            ),
        )

        // Signed in with Firebase, server has onboardingCompleted=true (reinstall scenario) -> Home
        assertTrue(
            OnboardingFlowLogic.isReturningUser(
                firebaseAvailable = true,
                firebaseSignedIn = true,
                registeredLocally = false,
                onboardingDone = false,
                serverOnboarded = true,
            ),
        )

        // Signed in with Firebase, brand new account (neither local nor server onboarded) -> Onboarding
        assertFalse(
            OnboardingFlowLogic.isReturningUser(
                firebaseAvailable = true,
                firebaseSignedIn = true,
                registeredLocally = false,
                onboardingDone = false,
                serverOnboarded = false,
            ),
        )
    }

    @Test
    fun `image asset resolver finds png jpg and webp placeholders cleanly`() {
        val entries = arrayOf(
            "01_saathi_logo.png",
            "02_loading_screen_placeholder.JPG",
            "03_onboarding_banner_placeholder.webp",
            "README.md",
        )
        assertEquals("01_saathi_logo.png", AppImageResolver.resolveAssetFilename(entries, AppImageSlot.LOGO))
        assertEquals("02_loading_screen_placeholder.JPG", AppImageResolver.resolveAssetFilename(entries, AppImageSlot.LOADING_HERO))
        assertEquals("03_onboarding_banner_placeholder.webp", AppImageResolver.resolveAssetFilename(entries, AppImageSlot.ONBOARDING_BANNER))
        assertNull(AppImageResolver.resolveAssetFilename(entries, AppImageSlot.USER_AVATAR))
    }

    @Test
    fun `extended elder profile and settings serialize and parse cleanly`() {
        val req = UpdateProfileRequest(
            name = "Kamala Roy",
            age = 72,
            language = "bn",
            area = "Salt Lake",
            city = "Kolkata",
            phone = "+919830011223",
            bloodGroup = "O+",
            conditions = "Hypertension",
            allergies = "Sulfa",
            onboardingCompleted = true,
        )
        val rawReq = SaathiJson.encodeToString(req)
        assertTrue(rawReq.contains("\"bloodGroup\":\"O+\""))
        assertTrue(rawReq.contains("\"onboardingCompleted\":true"))

        val s = SaathiJson.encodeToString(UpdateSettingsRequest(consentAccepted = true, shareLocationOnSos = true))
        assertTrue(s.contains("\"consentAccepted\":true"))

        val stateJson = """
        {
          "mode":"offline","today":"2026-12-20","now":"2026-12-20T07:00:00Z",
          "elder":{"name":"Kamala Roy","age":72,"language":"bn","area":"Salt Lake","city":"Kolkata","bloodGroup":"O+","onboardingCompleted":true},
          "settings":{"language":"bn","consentAccepted":true,"shareMedicinesWithFamily":true}
        }
        """.trimIndent()
        val parsed = SaathiJson.decodeFromString<AppState>(stateJson)
        assertEquals("O+", parsed.elder.bloodGroup)
        assertTrue(parsed.elder.onboardingCompleted)
        assertTrue(parsed.settings.consentAccepted)

        val submission = OnboardingSubmission(
            name = "Asha Devi",
            age = 74,
            phone = "+919830011223",
            area = "Salt Lake",
            city = "Kolkata",
            lang = Lang.HI,
            speakSlower = true,
            bloodGroup = "O+",
            conditions = "Hypertension",
            allergies = "None",
            emergencyNotes = "Walks 6 am",
            emergencyContactName = "Arjun",
            emergencyContactRelation = "Son",
            emergencyContactPhone = "+919830000001",
            shareMedicinesWithFamily = true,
            shareAppointmentsWithFamily = true,
            shareCheckinMoodWithFamily = true,
            shareLocationOnSos = true,
            consentAccepted = true,
        )
        val roundTripSub = SaathiJson.decodeFromString<OnboardingSubmission>(SaathiJson.encodeToString(submission))
        assertEquals("Asha Devi", roundTripSub.name)
        assertEquals(Lang.HI, roundTripSub.lang)
        assertEquals("Arjun", roundTripSub.emergencyContactName)
    }
}
