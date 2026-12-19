package app.saathi.elder.auth

import android.content.Context
import app.saathi.elder.data.Lang

/** Minimal key-value abstraction so storage logic can be tested on JVM without Android Context. */
interface KeyValueStore {
    fun getString(key: String, default: String?): String?
    fun putString(key: String, value: String)
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun remove(key: String)
}

class AndroidPrefsStore(context: Context, name: String = "saathi_coworker_pages") : KeyValueStore {
    private val prefs = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getString(key: String, default: String?): String? = prefs.getString(key, default)
    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
    override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }
    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
}

enum class AddressStyle { RESPECTFUL, WARM_FIRST_NAME }

enum class SpeechSpeed(val rate: Float) {
    SLOWER(0.75f),
    NORMAL(0.95f),
}

data class DignityPreferences(
    val language: Lang = Lang.BN,
    val addressStyle: AddressStyle = AddressStyle.RESPECTFUL,
    val speechSpeed: SpeechSpeed = SpeechSpeed.NORMAL,
)

data class AccessibilityPreferences(
    val extraLargeText: Boolean = false,
    val gentleConfirmPrompts: Boolean = true,
    val tapGuardDebounce: Boolean = true,
    val slowerSpeechByDefault: Boolean = false,
)

data class MedicalIdProfile(
    val fullName: String = "Kamala Roy",
    val age: Int = 72,
    val bloodGroup: String = "O+",
    val allergies: List<String> = listOf("Sulfa"),
    val conditions: List<String> = listOf("Hypertension", "Type 2 Diabetes"),
    val regularMedicines: List<String> = listOf(
        "Amlodipine 5 mg (morning)",
        "Metformin 500 mg (morning & night)",
        "Calcium + Vitamin D3 (lunch)",
        "Atorvastatin 10 mg (night)",
    ),
    val emergencyContactName: String = "Arjun Roy",
    val emergencyContactRelation: String = "Son",
    val emergencyContactPhone: String = "+91 98300 00001",
    val notes: String = "Lives alone in Salt Lake, Kolkata. Speaks Bangla.",
)

/** Local offline-ready storage for Modules C2–C5. */
class PagesStorage(private val store: KeyValueStore) {

    fun loadPrivacy(): PrivacyPreferences = PrivacyPreferences(
        consentAccepted = store.getBoolean(KEY_CONSENT_ACCEPTED, false),
        familyAssistedConsent = store.getBoolean(KEY_CONSENT_ASSISTED, false),
        shareMedicinesWithFamily = store.getBoolean(KEY_SHARE_MEDS, true),
        shareAppointmentsWithFamily = store.getBoolean(KEY_SHARE_APPTS, true),
        shareCheckinMoodWithFamily = store.getBoolean(KEY_SHARE_MOOD, true),
        shareLocationOnSos = store.getBoolean(KEY_SHARE_SOS_LOC, true),
    )

    fun savePrivacy(prefs: PrivacyPreferences) {
        store.putBoolean(KEY_CONSENT_ACCEPTED, prefs.consentAccepted)
        store.putBoolean(KEY_CONSENT_ASSISTED, prefs.familyAssistedConsent)
        store.putBoolean(KEY_SHARE_MEDS, prefs.shareMedicinesWithFamily)
        store.putBoolean(KEY_SHARE_APPTS, prefs.shareAppointmentsWithFamily)
        store.putBoolean(KEY_SHARE_MOOD, prefs.shareCheckinMoodWithFamily)
        store.putBoolean(KEY_SHARE_SOS_LOC, prefs.shareLocationOnSos)
    }

    fun clearHealthAndPrivacyData() {
        store.remove(KEY_CONSENT_ACCEPTED)
        store.remove(KEY_CONSENT_ASSISTED)
        store.remove(KEY_SHARE_MEDS)
        store.remove(KEY_SHARE_APPTS)
        store.remove(KEY_SHARE_MOOD)
        store.remove(KEY_SHARE_SOS_LOC)
    }

    fun loadDignity(): DignityPreferences {
        val lang = Lang.from(store.getString(KEY_LANG, Lang.BN.code))
        val addr = runCatching {
            AddressStyle.valueOf(store.getString(KEY_ADDRESS, AddressStyle.RESPECTFUL.name) ?: AddressStyle.RESPECTFUL.name)
        }.getOrDefault(AddressStyle.RESPECTFUL)
        val speed = runCatching {
            SpeechSpeed.valueOf(store.getString(KEY_SPEED, SpeechSpeed.NORMAL.name) ?: SpeechSpeed.NORMAL.name)
        }.getOrDefault(SpeechSpeed.NORMAL)
        return DignityPreferences(lang, addr, speed)
    }

    fun saveDignity(d: DignityPreferences) {
        store.putString(KEY_LANG, d.language.code)
        store.putString(KEY_ADDRESS, d.addressStyle.name)
        store.putString(KEY_SPEED, d.speechSpeed.name)
    }

    fun loadAccessibility(): AccessibilityPreferences = AccessibilityPreferences(
        extraLargeText = store.getBoolean(KEY_A11Y_XL, false),
        gentleConfirmPrompts = store.getBoolean(KEY_A11Y_GENTLE, true),
        tapGuardDebounce = store.getBoolean(KEY_A11Y_TAP_GUARD, true),
        slowerSpeechByDefault = store.getBoolean(KEY_A11Y_SLOW, false),
    )

    fun saveAccessibility(a: AccessibilityPreferences) {
        store.putBoolean(KEY_A11Y_XL, a.extraLargeText)
        store.putBoolean(KEY_A11Y_GENTLE, a.gentleConfirmPrompts)
        store.putBoolean(KEY_A11Y_TAP_GUARD, a.tapGuardDebounce)
        store.putBoolean(KEY_A11Y_SLOW, a.slowerSpeechByDefault)
    }

    fun loadMedicalId(): MedicalIdProfile {
        val defaults = MedicalIdProfile()
        return MedicalIdProfile(
            fullName = store.getString(KEY_MED_NAME, defaults.fullName) ?: defaults.fullName,
            age = store.getString(KEY_MED_AGE, defaults.age.toString())?.toIntOrNull() ?: defaults.age,
            bloodGroup = store.getString(KEY_MED_BLOOD, defaults.bloodGroup) ?: defaults.bloodGroup,
            allergies = splitLines(store.getString(KEY_MED_ALLERGIES, null), defaults.allergies),
            conditions = splitLines(store.getString(KEY_MED_CONDITIONS, null), defaults.conditions),
            regularMedicines = splitLines(store.getString(KEY_MED_MEDS, null), defaults.regularMedicines),
            emergencyContactName = store.getString(KEY_MED_CONTACT_NAME, defaults.emergencyContactName) ?: defaults.emergencyContactName,
            emergencyContactRelation = store.getString(KEY_MED_CONTACT_REL, defaults.emergencyContactRelation) ?: defaults.emergencyContactRelation,
            emergencyContactPhone = store.getString(KEY_MED_CONTACT_PHONE, defaults.emergencyContactPhone) ?: defaults.emergencyContactPhone,
            notes = store.getString(KEY_MED_NOTES, defaults.notes) ?: defaults.notes,
        )
    }

    fun saveMedicalId(profile: MedicalIdProfile) {
        store.putString(KEY_MED_NAME, profile.fullName)
        store.putString(KEY_MED_AGE, profile.age.toString())
        store.putString(KEY_MED_BLOOD, profile.bloodGroup)
        store.putString(KEY_MED_ALLERGIES, profile.allergies.joinToString("\n"))
        store.putString(KEY_MED_CONDITIONS, profile.conditions.joinToString("\n"))
        store.putString(KEY_MED_MEDS, profile.regularMedicines.joinToString("\n"))
        store.putString(KEY_MED_CONTACT_NAME, profile.emergencyContactName)
        store.putString(KEY_MED_CONTACT_REL, profile.emergencyContactRelation)
        store.putString(KEY_MED_CONTACT_PHONE, profile.emergencyContactPhone)
        store.putString(KEY_MED_NOTES, profile.notes)
    }

    fun loadPairedCode(): String? = store.getString(KEY_PAIRED_CODE, null)

    fun savePairedCode(code: String) {
        store.putString(KEY_PAIRED_CODE, FamilyLinkCode.normalize(code))
    }

    private fun splitLines(raw: String?, fallback: List<String>): List<String> {
        if (raw == null) return fallback
        return raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
    }

    companion object {
        private const val KEY_CONSENT_ACCEPTED = "privacy_consent"
        private const val KEY_CONSENT_ASSISTED = "privacy_assisted"
        private const val KEY_SHARE_MEDS = "privacy_share_meds"
        private const val KEY_SHARE_APPTS = "privacy_share_appts"
        private const val KEY_SHARE_MOOD = "privacy_share_mood"
        private const val KEY_SHARE_SOS_LOC = "privacy_share_sos_loc"

        private const val KEY_LANG = "dignity_lang"
        private const val KEY_ADDRESS = "dignity_address"
        private const val KEY_SPEED = "dignity_speed"

        private const val KEY_A11Y_XL = "a11y_xl"
        private const val KEY_A11Y_GENTLE = "a11y_gentle"
        private const val KEY_A11Y_TAP_GUARD = "a11y_tap_guard"
        private const val KEY_A11Y_SLOW = "a11y_slow"

        private const val KEY_MED_NAME = "medid_name"
        private const val KEY_MED_AGE = "medid_age"
        private const val KEY_MED_BLOOD = "medid_blood"
        private const val KEY_MED_ALLERGIES = "medid_allergies"
        private const val KEY_MED_CONDITIONS = "medid_conditions"
        private const val KEY_MED_MEDS = "medid_meds"
        private const val KEY_MED_CONTACT_NAME = "medid_contact_name"
        private const val KEY_MED_CONTACT_REL = "medid_contact_rel"
        private const val KEY_MED_CONTACT_PHONE = "medid_contact_phone"
        private const val KEY_MED_NOTES = "medid_notes"

        private const val KEY_PAIRED_CODE = "family_paired_code"
    }
}
