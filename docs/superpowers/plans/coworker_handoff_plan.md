# Saathi — Coworker Module Guide (Auth, Settings, Privacy & Supporting UI)

> **Send this document directly to your teammate.** Everything here is self-contained, builds independently from the core voice/AI backend, and is structured so **you and your teammate never edit the same code files**.

---

## 1. What We Are Building (30-Second Context)

**Saathi** is an Android app (Kotlin + Jetpack Compose) for elderly parents living alone in India (e.g., Kamala, age 72, speaks Bangla/Hindi/English), paired with a live family dashboard.
- **Core Team Member (Partner)** owns the AI server (`server-kt/`), voice engine (`Speech.kt`, ElevenLabs), medicine alarms, SOS calling, and main elder conversation flow (`HomeScreen.kt`, `TalkScreen.kt`).
- **You (Member 1)** own **Authentication & Account Onboarding, the Full Settings Hub, Privacy/DPDP Consent Pages, Medical ID, and Supporting/Simple UI Pages**.

---

## 2. Golden Rules for Zero Merge Conflicts

### Files You Own (Create & Edit Freely)
Create all your Kotlin code inside **two brand-new packages** under `android/app/src/main/java/app/saathi/elder/`:
1. `android/app/src/main/java/app/saathi/elder/auth/` — Firebase Auth, session state, FCM push token helper, family link-code logic.
2. `android/app/src/main/java/app/saathi/elder/ui/pages/` — All your Compose screens (`LoginScreen.kt`, `AppSettingsScreen.kt`, `PrivacyConsentScreen.kt`, `MedicalIdScreen.kt`, `AccessibilityModeScreen.kt`, `HelpAboutScreen.kt`).
3. Unit tests under `android/app/src/test/java/app/saathi/elder/auth/` and `.../pages/`.

### Files You Must NOT Touch (Prevents Merge Conflicts)
- **Do NOT edit** anything inside `server-kt/`, `server/`, or `web/`.
- **Do NOT edit** `TalkScreen.kt`, `HomeScreen.kt`, `ConfirmCard.kt`, `SosButton.kt`, `AppViewModel.kt`, `MainActivity.kt`, `Speech.kt`, `Alarms.kt`, `Sos.kt`, `Api.kt`, or `Models.kt`.
- **Exception (Only Once Together at Merge Time):** Adding Firebase plugins/dependencies to `android/app/build.gradle.kts` + `android/gradle/libs.versions.toml` and registering your screens in `MainActivity.kt`. Work on a separate Git branch (e.g., `feat/auth-and-pages`) and follow the **Bridge Contract** in Section 4 so your UI compiles and previews standalone without touching `MainActivity.kt`!

---

## 3. Design & Accessibility Rules (Must Match Existing App)

Reuse the exact colors and minimum sizes from `app.saathi.elder.ui.SaathiColors` (`Theme.kt`) and `BigButton` / `OutlineBigButton` (`Components.kt`):

| Rule | Exact Value |
|---|---|
| **Background / Surface** | Background `#040605` · Surface `#0B120E` · Surface2 `#111B15` |
| **Borders** | Border `#1E2D24` · Border2 `#2B4435` |
| **Primary Accent (Green)** | `#39E58C` (text on green: `#04100A`) · Deep green card: `#0F2A1B` |
| **Warning / Emergency (Amber)** | `#F2B544` (amber card bg: `#2A2008`, ink on amber: `#1A1203`) |
| **Text Colors** | Primary `#E9F5EE` · Muted `#93AB9C` |
| **Tap Targets (Mandatory)** | Every clickable button, toggle, or icon on elder screens must be **at least `56.dp` tall** (`heightIn(min = 56.dp)`). |
| **Text Size (Mandatory)** | Body text **at least `18.sp`** (`20.sp` preferred for elder reading). High contrast always. |
| **Languages** | Support **English (`en`)**, **Hindi (`hi`)**, and **Bangla (`bn`)** via simple string maps (reuse the `Lang` enum pattern). |
| **Low-RAM Gradle Command** | Always build with: `cd android` then `.\gradlew.bat assembleDebug testDebugUnitTest --no-daemon` |

---

## 4. Frozen Integration Contract (How Your Modules Connect Cleanly)

Create a tiny `auth/AccountBridge.kt` file defining interfaces so your screens never depend directly on `AppViewModel` or `SaathiApi` internals:

```kotlin
package app.saathi.elder.auth

data class AccountUser(
    val uid: String,
    val displayName: String,
    val phoneOrEmail: String,
    val role: String, // "elder" or "family"
)

data class PrivacyPreferences(
    val consentAccepted: Boolean = false,
    val shareMedicinesWithFamily: Boolean = true,
    val shareAppointmentsWithFamily: Boolean = true,
    val shareCheckinMoodWithFamily: Boolean = true,
    val shareLocationOnSos: Boolean = true,
)

interface AuthService {
    val currentUser: AccountUser?
    suspend fun signInWithOtp(phone: String, code: String): Result<AccountUser>
    suspend fun signInWithGoogle(idToken: String): Result<AccountUser>
    suspend fun signOut()
}

data class SettingsCallbacks(
    val serverUrl: String,
    val onSaveServerUrl: (String) -> Unit,
    val onTestConnection: suspend () -> String,
    val onRearmAlarms: () -> String,
    val voiceModeContent: @Composable () -> Unit = {}, // Slot where core team drops voice/timing widget
)
```

- **Why this works:** You test all your UI screens using a `FakeAuthService` and dummy `SettingsCallbacks` right away. When your teammate merges your branch, they simply pass real lambdas into your composables inside `MainActivity.kt`—**zero conflicts, zero broken builds**.

---

## 5. Your Independent Modules (Build One by One)

Each module is self-contained. If an API key (like Firebase `google-services.json`) is not ready yet, the fake implementation lets you build and test every screen immediately.

### Module C1: Firebase Authentication Engine (`auth/`)
- **What to Build:**
  1. Add `AuthState` (`SignedOut`, `SigningIn`, `SignedIn(user)`, `Error(msg)`).
  2. Implement `FakeAuthService` first (instant test login for previews & unit tests).
  3. Implement `FirebaseAuthService` using `firebase-auth` (`FirebaseAuth`):
     - Phone Number + OTP verification (`PhoneAuthProvider`, default country `+91`) — easiest for elders/Indian families.
     - Google Sign-In / Email-Password fallback for family members abroad.
     - Persist login state cleanly across app restarts; add `signOut()`.
  4. *(Optional hook for Phase 2 `D7`)*: Add `PushTokenHelper` wrapping `FirebaseMessaging.getInstance().token` so the server can send emergency FCM pushes once wired.
- **Requires From Owner:** Firebase project created for package `app.saathi.elder` + `google-services.json` placed in `android/app/` (with Phone Auth & SHA-1 configured for debug keystore).
- **Done When:** Unit tests pass against `AuthService` / `FakeAuthService`; on a real phone with `google-services.json`, OTP login succeeds and returns a valid `AccountUser` + Firebase ID token.

---

### Module C2: Login & Family Care-Circle Pairing Screen (`ui/pages/LoginScreen.kt`)
- **What to Build:**
  1. Role toggle at top: **"I am using this for myself (Elder)"** vs **"I am a Family Member setting this up"**.
  2. Clean, uncluttered phone number input + **"Send OTP"** button + 6-digit OTP entry (`>= 56.dp` height, `>= 18.sp` font, clear Bangla/Hindi/English labels).
  3. Google Sign-In button for family setup.
  4. **6-Digit Family Link Code Card (`F3` / `H19`):** A simple input/display screen where family enters or generates a 6-digit pairing code to connect their dashboard to the elder's device.
  5. Clear inline error states (invalid OTP, network down) that never freeze the screen, plus a **"Continue offline / Skip for demo"** callback slot if needed during local demos.
- **Done When:** Login flow works end-to-end in Compose Preview and on device; invalid OTP shows a readable message without crashing.

---

### Module C3: Full Application Settings Hub (`ui/pages/AppSettingsScreen.kt`)
*Replaces/expands the temporary developer-only settings screen into a proper categorized Settings hub.*
- **What to Build:**
  1. **Language & Dignity Section (`H17`):**
     - Language switcher (`বাংলা`, `हिन्दी`, `English`).
     - Form-of-address & reading preference (e.g., respectful `"Apni / Aap"` default, speech rate preference).
  2. **Elder & Care-Circle Summary (Read-Only View):**
     - Displays Elder Name, Area/City, Linked Family Contacts & Telegram Link Status (`Linked / Not linked` badge passed via props).
  3. **Medicine Alarms & Battery Survival Guide (`G5`):**
     - **"Test / Re-arm Medicine Alarms"** button (calls `onRearmAlarms()`).
     - **Xiaomi / Realme / Vivo / Oppo / Samsung Battery Helper:** Detects manufacturer (`android.os.Build.MANUFACTURER`) and shows step-by-step instructions + an intent button opening `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` / App Info so background alarms are never killed by OEM battery savers.
  4. **Developer / Server Setup Section (Collapsible Card):**
     - Server URL field + **"Save & Test Connection"** button (uses `SettingsCallbacks`).
     - **Voice Mode & Timing Slot (`voiceModeContent`)**: Clean empty Compose slot where the Core Owner plugs in `VoiceMode` + last-5 latency rows without editing your layout.
  5. **Account & Navigation Links:** Buttons opening **Privacy & Consent (`C4`)**, **Medical ID (`C5`)**, **Help / About (`C5`)**, and **Sign Out**.
- **Done When:** Every toggle persists in `SharedPreferences`; battery optimization button safely opens Android system settings (with fallback `Toast`/text if an OEM blocks the intent); all buttons meet `>= 56.dp`.

---

### Module C4: DPDP Privacy, Multilingual Consent & Data Controls (`ui/pages/PrivacyConsentScreen.kt`)
*Required by India's DPDP Act posture and judged heavily in healthcare demos (`G3`, `G4`, `H4`).*
- **What to Build:**
  1. **First-Time Multilingual Consent Screen (`G3`):**
     - Explains in simple Bangla, Hindi, and English:
       - *What is stored:* check-in notes, medicine schedule, booked appointments, care-circle contacts.
       - *Where it lives:* India region database (with zero voice audio recordings stored).
       - *Who processes AI turns:* Google Gemini & ElevenLabs (no retention by Saathi).
     - Big **"I Understand & Agree"** button (`>= 56.dp`) + option for family-assisted consent.
  2. **Elder Transparency & Sharing Controls (`H4`):**
     - Shows Kamala the exact list of what her family can see on their dashboard.
     - Simple toggle switches letting her turn non-emergency sharing off (e.g., *Share daily mood check-in*, *Share medicine adherence*, *Share booked appointments*) while clearly marking **SOS Emergency Alert** as always active for safety.
  3. **Delete My Data Flow (`G4`):**
     - **"Delete all my health notes & history"** button protected by a clear two-step confirmation dialog (`"Are you sure?"`), calling an `onDeleteMyData: suspend () -> Result<Unit>` callback.
- **Done When:** Consent state persists locally; toggles update `PrivacyPreferences` cleanly; delete confirmation dialog requires explicit confirmation before firing callback.

---

### Module C5: Simple Supporting & Post-Core Pages (`ui/pages/`)
Build these standalone low-risk pages once `C1`–`C4` are complete:
1. **`MedicalIdScreen.kt` (`H10`):**
   - Clean emergency card displaying Blood Group, Allergies, Chronic Conditions (e.g., Diabetes, Hypertension), Regular Medicines, and Emergency Contacts — designed to be shown to paramedics or ER doctors even offline (cached locally in `SharedPreferences`).
2. **`AccessibilityModeScreen.kt` (`H20`):**
   - Simple toggle for **"Extra-Large / Assisted Mode"** (increases font scale, disables accidental rapid taps, slows speech rate, adds gentle confirmation prompts).
3. **`HelpAboutScreen.kt`:**
   - Simple 3-step visual guide (*How to talk to Saathi*, *How medicine alarms work*, *How to hold SOS for 3 seconds*) in `bn`/`hi`/`en` + App Version & Safety Disclaimer (*"Saathi is not a doctor and never gives medical advice"*).

---

## 6. Quick Verification Checklist Before Sending Your Branch for Merge

- [ ] Zero edits outside `android/.../auth/`, `android/.../ui/pages/`, and `android/.../test/` (and Firebase config if ready).
- [ ] `cd android` → `.\gradlew.bat testDebugUnitTest --no-daemon` passes 100%.
- [ ] `.\gradlew.bat assembleDebug --no-daemon` compiles cleanly with zero warnings/errors.
- [ ] Every elder button/row is `>= 56.dp` tall and text is `>= 18.sp`.
- [ ] All screens have English, Hindi, and Bangla labels and look crisp on the `#040605` dark green theme.
