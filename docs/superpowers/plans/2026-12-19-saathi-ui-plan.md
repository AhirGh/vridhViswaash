# Saathi UI Redesign Plan (Medica-Inspired Layouts on Existing `SaathiColors`)

**Date:** 2026-12-19
**Reference screenshots:** `uiIdea/` (Medica originals + `generated_01` through `generated_06` dark-green adaptations)
**Target codebase:** `android/app/src/main/java/app/saathi/elder/`
**Related plans:**
- [2026-12-19-saathi-master-plan.md](2026-12-19-saathi-master-plan.md) (core server, voice, alarms, SOS, and coworker engineering rules)
- [coworker_handoff_plan.md](coworker_handoff_plan.md) (isolated `auth/` and `ui/pages/` modules owned by coworker)

> **Core Design Rule:** **Keep the existing `SaathiColors` dark green-on-black color scheme (`Theme.kt`) as-is.** Adopt the *structural layouts, spacing, pill actions, circular badges, search/filter patterns, empty states, and detail-card hierarchy* from `uiIdea/`, while **expressing each UI pattern specifically for its Saathi functionality** (voice action, medicine adherence, doctor/medicine discovery, care circle, SOS, and supporting pages).

---

## 1. Visual System: Existing Colors + `uiIdea/` Structural Patterns

### 1.1 Color Scheme (Unchanged — `app.saathi.elder.ui.SaathiColors`)
Do **not** switch to Medica's `#246BFD` blue or light-mode white. Keep `Theme.kt` tokens exact:

| Role | Token | Hex | Functional Use |
|---|---|---|---|
| Background | `SaathiColors.Bg` | `#040605` | Screen canvas |
| Surface | `SaathiColors.Surface` / `Surface2` | `#0B120E` / `#111B15` | Search bars, list cards, chat bubbles, specialty tiles |
| Borders | `SaathiColors.Border` / `Border2` | `#1E2D24` / `#2B4435` | Hairline dividers, outlined pill buttons, inactive chips |
| Primary Accent | `SaathiColors.Green` / `GreenMid` | `#39E58C` / `#2E8F57` | Filled primary pills, active chips, active nav, hero CTA, mic |
| Tinted Container | `SaathiColors.GreenDeep` / `GreenLine` | `#0F2A1B` / `#1F5A38` | Hero card gradient/fill, medicine card, confirm card, category tag pills |
| Text | `SaathiColors.Text` / `Muted` | `#E9F5EE` / `#93AB9C` | Headlines/body (`>= 18.sp`) and subtitles/timestamps |
| Emergency / Due | `SaathiColors.Amber` / `AmberBg` / `AmberLine` | `#F2B544` / `#2A2008` / `#6B5114` | Hold-to-SOS bar, due-now dose badge, urgent alerts |
| Ink on Accents | `SaathiColors.InkOnGreen` / `InkOnAmber` | `#04100A` / `#1A1203` | High-contrast labels on green and amber fills |

### 1.2 Ergonomics & File Ownership Boundaries
- **Tap targets:** `>= 56.dp` height on all elder buttons, list actions, and toggles (`BigButton` / `OutlineBigButton`).
- **Body text:** `>= 18.sp` (`20.sp` preferred for reading), tested with `en`, `hi`, and `bn` strings (`Strings.kt`).
- **Module separation (per `coworker_handoff_plan.md`):**
  - **Core team** owns `HomeScreen.kt`, `TalkScreen.kt`, `ConfirmCard.kt`, `SosButton.kt`, `AppViewModel.kt`, `MainActivity.kt`, plus any core discovery/history screens (`CareScreen.kt`, `CircleScreen.kt`, `GuideDetailScreen.kt`).
  - **Coworker (Member 1)** owns `auth/` and `ui/pages/` (`LoginScreen.kt`, `AppSettingsScreen.kt`, `PrivacyConsentScreen.kt`, `MedicalIdScreen.kt`, `AccessibilityModeScreen.kt`, `HelpAboutScreen.kt`) via `AccountBridge.kt`, **without editing core files**.

---

## 2. How Each Functionality Expresses the `uiIdea/` Layout Grammar

Instead of making every screen look identical, adapt the `uiIdea/` patterns to fit each distinct job:

| Functionality | `uiIdea/` Inspiration | Saathi Expression (Using `SaathiColors`) |
|---|---|---|
| **1. Home Hub** (`HomeScreen.kt`) | Medica Home (`Medica - Thumbnails Figma.png`) | **Command & Ritual Hub:** Compact greeting header (`Kamala` + lang pill + gear/medical-ID icon) → featured `GreenDeep`→`GreenMid` gradient Hero Card (*Tap & Speak* / *Morning Check-in* CTA pill) → high-priority **Next Medicine** card (`Taken` / `Later`) → 4-column circular icon grid (`GreenDeep` circles + `Green` icons for *Ortho/Knee*, *Heart/BP*, *Eye*, *Medicines*, *Call Family*, *Guides*) → persistent **Amber Hold-to-SOS** bar. |
| **2. Live Voice & Confirm Gate** (`TalkScreen.kt`, `ConfirmCard.kt`) | Medica Chat / `History` | **Focused Conversational Flow (No Bottom Nav Distraction):** Prominent status header (`Listening` / `Thinking` / `Speaking`), soft `Surface` AI bubbles vs `GreenDeep` user bubbles, unmistakable `ConfirmCard` (`2.dp` `Green` border, `Yes, do it` / `No` `>= 56.dp` pills), bottom mic + typed box + `Speak slower` / `Talk to a person` row. |
| **3. Doctor & Medicine Discovery** (`CareScreen.kt`) | `32_Dark_search result not found.png` + `Select Date` | **Guided Browse & Slot Picker:** Pill search bar (`Surface` fill, `Border2` outline, filter icon) → horizontal `FilterChipRow` (`All` filled `Green`, specialties outlined `Border2`) → count & sort row → doctor cards with `GreenDeep` pill time-slot chips (`10:30 AM`). **0 results** renders an illustrated `Green`-accented **Not Found** state + *"Ask Saathi by Voice"* pill. Tapping a slot still routes through the server confirm gate. |
| **4. Care Circle & Activity** (`CircleScreen.kt`) | `100_Dark_settings invited friends.png` + Medica `History` | **Two-Tab Social & Audit View (`Care Circle` \| `History`):** Care Circle rows use `56.dp` circular initial avatars with muted tinted backdrops + name/relation/phone + right-aligned `Green` pill (`Call`) and status pill (`Telegram Linked` / `Link`). History uses `Message` / `Calls & Alerts` style cards with `Amber` vs `Green` severity chips. |
| **5. Guides, Visit Summaries & Medical ID** (`GuideDetailScreen.kt`, `ui/pages/MedicalIdScreen.kt`, `HelpAboutScreen.kt`) | `91_Dark_article details.png` | **Distraction-Free Large-Print Reader:** Back arrow + **Read Aloud 🔊** button (`Speech.speak`) in top bar → rounded hero graphic/header → bold `24.sp` title + date + `GreenDeep` category pill → `Border` divider → `18–20.sp` spacious paragraphs. `MedicalIdScreen` uses the same calm card layout with high-contrast `Amber` allergy/condition callouts for paramedics. |
| **6. Full-Screen Medicine Alarm** (`B4` extension) | *(Beyond `uiIdea/`)* | **Zero-Clutter Lock-Screen Takeover:** `Bg` `#040605`, oversized medicine name (`28–32.sp`), auto-spoken prompt, and only two giant `>= 64.dp` buttons: **Taken** (`Green`) and **Later** (`Outline`). |
| **7. Auth, Settings & DPDP Privacy** (`ui/pages/LoginScreen.kt`, `AppSettingsScreen.kt`, `PrivacyConsentScreen.kt`) | Clean settings rows & `100_Dark` list rhythm | **Step-by-Step Low-Stress Forms:** Categorized `Surface` cards (`56.dp+` inputs/buttons), role toggle (Elder vs Family), collapsible developer/server section (`SettingsCallbacks.voiceModeContent` slot), manufacturer-aware battery optimization card (`G5`), and plain-language DPDP toggles (`H4`) with SOS marked always-on. |

---

## 3. Phased Build Plan

### Phase A — Shared `uiIdea/`-Style Primitives on `SaathiColors` (`Components.kt`)
- **Files:** `android/app/src/main/java/app/saathi/elder/ui/Components.kt`, `android/app/src/test/java/app/saathi/elder/UiHelpersTest.kt`
- **Add reusable composables (keeping `SaathiColors` unchanged):**
  - `PillButton` / `OutlinePillButton` (`RoundedCornerShape(50)`, `heightIn(min = 56.dp)`, `Green` fill or `Border2` outline).
  - `SaathiSearchBar` (`RoundedCornerShape(50)`, `Surface` fill, `Border`, search & filter icons).
  - `FilterChipRow` (selected = `Green` fill + `InkOnGreen` text; unselected = `Surface` + `Border2` + `Text`).
  - `CircularBadgeIcon` (`56.dp` circle, `GreenDeep` fill, `Green` border/icon, centered `>= 15.sp` label below).
  - `CircleAvatar` (`56.dp` circle with deterministic soft dark-friendly tinted backdrops and crisp initials).
  - `SaathiBottomBar` (4 large elder tabs: `Home`, `Talk`, `Care`, `Circle` on `Surface`, active indicator `Green`).
- **Done when:** Existing `BigButton`/`OutlineBigButton` callers remain unbroken and `UiHelpersTest` passes.

### Phase B — Home Screen & Persistent SOS Refresh (`HomeScreen.kt`, `SosButton.kt`, `Strings.kt`)
- **Files:** `HomeScreen.kt`, `SosButton.kt`, `Strings.kt`
- **Changes:**
  - Greeting top row with `CircleAvatar` + elder name + `LangPicker` + icon link to `MedicalIdScreen` / `Settings`.
  - Search-bar shortcut (routes to `CareScreen`).
  - Featured `GreenDeep` → `GreenMid` Hero Card for *Tap and Speak* / *Morning Check-in*.
  - `Next Medicine` card with `Amber` (`Due now`) vs `Green` (`Next`) chip + `Taken` / `Later` pill buttons.
  - 4-column `CircularBadgeIcon` quick grid (Specialties + Medicines + Call Family + Guides).
  - Keep `SosButton` (`Amber` `#F2B544` 3-second hold) permanently visible on Home.
- **Done when:** Home works live against `server-kt` in `en`, `hi`, and `bn` with zero clipped labels.

### Phase C — Doctor & Medicine Search + Slot Picker (`CareScreen.kt`, `CareFilter.kt`)
- **Files:** New `CareScreen.kt`, `CareFilter.kt`, `CareFilterTest.kt`; optionally expose read-only `doctors` & `products` in `StateView` (`server-kt/.../App.kt`, backward-compatible defaults).
- **Changes:** `SaathiSearchBar` + `FilterChipRow` + count/sort bar + doctor cards with pill time slots (routing to `TalkScreen` / `ConfirmCard` so the server confirm gate is never bypassed) + illustrated **Not Found** empty state with *"Ask Saathi by Voice"* CTA.
- **Done when:** `CareFilterTest` passes and populated + empty states render cleanly.

### Phase D — Care Circle, History & Guide Reader (`CircleScreen.kt`, `GuideDetailScreen.kt`, `TalkScreen.kt`)
- **Files:** New `CircleScreen.kt`, `GuideDetailScreen.kt`; minor visual polish in `TalkScreen.kt` and `ConfirmCard.kt`.
- **Changes:**
  - `CircleScreen`: `Care Circle` (`100_Dark` contact rows with `Call` pills) and `History` (`feed`, `appointments`, `orders` cards) tabs.
  - `GuideDetailScreen`: `91_Dark`-inspired reader for medicine instructions, visit summaries, and wellness guides, paired with a **Read Aloud** (`Speech.speak`) button.
  - `TalkScreen`: Rounded `Surface`/`GreenDeep` bubbles and `SaathiSearchBar`-style input, keeping `ConfirmCard` and `Speak slower` / `Talk to a person` intact.

### Phase E — Integration with Coworker Modules (`auth/` & `ui/pages/`)
- **Files (merged once together with coworker branch per `coworker_handoff_plan.md`):** `MainActivity.kt`, `AppViewModel.kt`.
- Wire `AccountBridge.kt` (`AuthService`, `PrivacyPreferences`, `SettingsCallbacks`) to connect `LoginScreen`, `AppSettingsScreen` (with `voiceModeContent` slot), `PrivacyConsentScreen`, `MedicalIdScreen`, `AccessibilityModeScreen`, and `HelpAboutScreen` cleanly into the navigation shell.

---

## 4. Verification Checklist (Follow Master Plan & Coworker Rules)
- `cd server-kt && ./gradlew test --no-daemon` passes (all 61+ tests).
- `cd android && ./gradlew assembleDebug testDebugUnitTest --no-daemon` passes (`ModelsTest`, `UiHelpersTest`, `CareFilterTest`, plus coworker tests in `auth/` & `pages/`).
- Every elder button/row is `>= 56.dp` tall, body text `>= 18.sp`, and tested in `en`, `hi`, and `bn` on `#040605` dark green `SaathiColors`.
- Never use `adb shell monkey`; never trigger real SOS calls before `P1-19`; update Section 11 of `2026-12-19-saathi-master-plan.md` after implementation.
