package app.saathi.elder.auth

import app.saathi.elder.data.Lang
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryKeyValueStore : KeyValueStore {
    private val strings = mutableMapOf<String, String>()
    private val booleans = mutableMapOf<String, Boolean>()

    override fun getString(key: String, default: String?): String? = strings[key] ?: default
    override fun putString(key: String, value: String) { strings[key] = value }
    override fun getBoolean(key: String, default: Boolean): Boolean = booleans[key] ?: default
    override fun putBoolean(key: String, value: Boolean) { booleans[key] = value }
    override fun remove(key: String) {
        strings.remove(key)
        booleans.remove(key)
    }
}

class AuthAndPagesStorageTest {

    @Test
    fun normalizesAndValidatesIndianPhoneNumbers() {
        assertEquals("+919830000001", PhoneAuthValidator.normalizeIndianPhone("9830000001"))
        assertEquals("+919830000001", PhoneAuthValidator.normalizeIndianPhone("91 98300-00001"))
        assertTrue(PhoneAuthValidator.isValidPhone("9830000001"))
        assertFalse(PhoneAuthValidator.isValidPhone("12345"))
    }

    @Test
    fun fakeAuthSignsInWithOtpPersistsAndSignsOut() = runBlocking {
        val store = InMemoryKeyValueStore()
        val auth = FakeAuthService(store = store)
        auth.setPendingRole(UserRole.FAMILY)

        val bad = auth.signInWithOtp("9830000001", "000000")
        assertTrue(bad.isFailure)
        assertTrue(auth.authState.value is AuthState.Error)

        val ok = auth.signInWithOtp("9830000001", FakeAuthService.DEMO_OTP)
        assertTrue(ok.isSuccess)
        assertEquals("family", ok.getOrNull()!!.role)
        assertNotNull(auth.currentUser)

        // Reloading from the same store keeps the signed-in session.
        val reloaded = FakeAuthService(store = store)
        assertNotNull(reloaded.currentUser)
        assertEquals("+919830000001", reloaded.currentUser!!.phoneOrEmail)

        reloaded.signOut()
        assertNull(reloaded.currentUser)
        assertTrue(reloaded.authState.value is AuthState.SignedOut)
    }

    @Test
    fun familyLinkCodeValidatesFormatsAndGeneratesSixDigits() {
        assertTrue(FamilyLinkCode.isValid("482910"))
        assertTrue(FamilyLinkCode.isValid("482 910"))
        assertFalse(FamilyLinkCode.isValid("12345"))
        assertEquals("482 910", FamilyLinkCode.formatSpaced("482910"))

        val generated = FamilyLinkCode.generate(1_765_432_100_000L)
        assertTrue(FamilyLinkCode.isValid(generated))
        assertEquals(6, generated.length)
    }

    @Test
    fun pagesStorageRoundTripsAndClearsPrivacyData() {
        val storage = PagesStorage(InMemoryKeyValueStore())
        val updated = PrivacyPreferences(
            consentAccepted = true,
            familyAssistedConsent = true,
            shareMedicinesWithFamily = false,
            shareAppointmentsWithFamily = true,
            shareCheckinMoodWithFamily = false,
            shareLocationOnSos = true,
        )
        storage.savePrivacy(updated)
        assertEquals(updated, storage.loadPrivacy())

        storage.saveDignity(DignityPreferences(Lang.HI, AddressStyle.WARM_FIRST_NAME, SpeechSpeed.SLOWER))
        val dignity = storage.loadDignity()
        assertEquals(Lang.HI, dignity.language)
        assertEquals(SpeechSpeed.SLOWER, dignity.speechSpeed)

        val med = MedicalIdProfile(fullName = "Kamala Roy", age = 72, bloodGroup = "A+", allergies = listOf("Penicillin"))
        storage.saveMedicalId(med)
        assertEquals("A+", storage.loadMedicalId().bloodGroup)
        assertEquals(listOf("Penicillin"), storage.loadMedicalId().allergies)

        storage.clearHealthAndPrivacyData()
        assertFalse(storage.loadPrivacy().consentAccepted)
    }
}
