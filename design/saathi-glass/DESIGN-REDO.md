# Saathi design redo: green-and-white glass version

Date: 2026-12-20. Branch: `design/saathi-glass-redo`. Status: **design prototype only. No app or server code is changed in this PR.**

Open `design/saathi-glass/index.html` in a browser to see it. It needs no build. Use the `ডেমো সময়` dropdown at the top to switch between "dose due", "dose overdue" and "evening". Fonts come from Google Fonts, so they look right only with internet.

## 1. What this is, and what it is not

- A **second visual version** of the elder-facing screens, in green-and-white glass, kept **next to** the current dark app. Nothing is replaced.
- Screens: Home (big square talk card), Live talk, Connection interrupted, **Medicines (new tab)**, **People (new tab)**, Settings.
- It is a clickable HTML mock with invented data. It is **not** wired to the server and **not** Kotlin yet.
- Because it adds only files under `design/`, merging this PR cannot break the Android app or the server.

## 2. Decisions taken (the owner said "use your defaults")

| Question | Default used |
|---|---|
| Target OS | Android first |
| Transcript script | Bengali script (bn-IN) when Bangla is the language; only drug names stay in English |
| Dev settings (server address) | Removed from the normal Settings. Moved behind a family PIN |
| Medicine check-off | One `খেয়েছি` per time slot, not one per drug |
| Scan and doctor | Scan lives in the Medicines tab header. Doctor is on the People tab |
| Accessibility floor | 16 px body text, large targets, 4.5:1 contrast (see section 7: not fully met yet) |

## 3. Everything that changed, in order

### Round A. Fixes to the current design (Figma "v2" frames)
Figma file `IJPxcOywOI0xe7rHfWgNTM`, row at y=1514. The originals were never edited.
- Home: name "MD" replaced by a real name; greeting and clock now agree (morning); pulse ring hidden; `লিখে জানান` became a proper 48 px outlined button; dose text raised to 16 px; scan and doctor became a "Quick actions" strip; contacts reduced to three with matching avatars; SOS bar red with white text and a hold-progress track.
- Live talk: Bengali transcript, waveform instead of mic, `থামাতে ট্যাপ করুন` hint, working noise switch, the × removed.
- Connection interrupted: Bengali transcript, inline `অর্জুনকে কল করুন`, consistent button names.
- Settings: Bengali strings, language chevron, server address replaced by a PIN-protected family card, clearer buttons.
- Not built in Figma: sign-out confirmation dialog.

### Round B. New glass version (this prototype)
- Light mint-to-white background, translucent white cards, soft green accents, red only for SOS and danger.
- Home: a **358 x 358 square talk card** (about 60% of the screen) with a large mic and `লিখে জানান`. A compact dose card and the SOS bar sit below it.
- **Medicines tab (new)**: scan from the OCR, upcoming alarms, what was taken, stock and an order recommendation.
- Bottom tab bar: হোম, ওষুধ, মানুষজন, সেটিংস.

### Round C. After the UX review (High items first)
1. **Medicines hierarchy.** A low-stock warning (7 days or less) is now the first card under the header. Scanning shrank to a small header button. The bare alarm toggle is gone: each alarm shows a status label and a `বদলান` button, and turning one off asks for confirmation.
2. **Legibility.** Cards are almost opaque white with a 1 px border. The background gradient is much quieter. Scroll screens have a solid top bar so text no longer slides under the clock. The status-bar icons were redrawn.
3. **Copy and trust.** `ফোন বন্ধ থাকলেও` ("even if the phone is switched off") was wrong and is now `অ্যাপ বন্ধ থাকলেও` ("even if the app is closed"). The language box showed English on a Bengali screen. It now shows `বাংলা`; Hindi and English are greyed "coming soon". More space was added above the tab bar for SOS.
4. **Quick wins.** Tab `বাড়ি` became `হোম`. The `MZ` avatar was removed. Times are in Bengali with a time-of-day word (`সকাল ৮:০০`). `500 mg` no longer splits across lines. Stock bars are measured against 30 days with `১৮ / ৩০ দিন`.
5. **Missing states, now designed.**
   - Home dose: due, overdue, snoozed, all done.
   - Scan: blurry photo, retry, a **review screen where nothing is added until the user confirms**, and manual entry.
   - Order: confirm, then "waiting for delivery", then `ওষুধ পৌঁছে গেছে`. Stock can be corrected by hand (a family member bought a strip).
   - Battery permission shows a live status.
   - Family PIN sheet with a forgot-PIN link, then the server setup sheet. The demo PIN is 1234.
   - SOS: a real 3-second hold with a countdown, vibration, then a 5-second cancel window, then a "family notified" screen.
   - People tab (Arjun, Sunita, Rahul) with a doctor card. Live talk hides the tab bar so nobody switches tabs mid-call.
6. **Layout bugs found while testing.** The toolbar covered the top of the phone in narrow windows. The overdue Home state pushed SOS onto the tab bar. Both are fixed (the talk card shrinks in the overdue state).

## 4. What changed in the app while we were designing (read this)

`main` moved on. These landed in PR #3 and the commit before it. The glass prototype does **not** show any of them yet.

| Upstream change | Where | What it means for the redesign |
|---|---|---|
| Prescription form screen | `ui/PrescriptionFormScreen.kt` (about 1,300 lines), `ocr/PrescriptionScan.kt` | The glass scan-review sheet is a mock. The real flow is this form. Redesign the form, do not add a second one |
| Health metrics dashboard | `ui/HealthMetricsScreen.kt` (about 940 lines), `metrics/MetricsModule.kt` | Not in the prototype at all. It needs a place (a Home entry or its own tab) |
| Medicine adherence stats | `Models.kt` (`MedicineDisciplineStats`), `Stats.kt`, `MedicineHistory.kt` | Home shows `adherencePercent` as a button label today. The glass Home has no equivalent |
| Home now has two extra buttons (prescription form, metrics) | `ui/HomeScreen.kt` | The glass Home is simpler. Decide where those two go |
| Family dashboard rewritten | `Dashboard.kt`, `static/theme.css` | Web page only. Unaffected |
| `.env.example` added | repo root | Copy it to `server-kt/.env`. Never commit the real file |
| Navigation | `MainActivity.kt`, `AppViewModel.Screen` | One `Screen` enum, **no tab bar**. See section 5 |

Also in the app and not in the prototype: **appointments** on Home with `BOOK_DOCTOR`, a Welcome and Google sign-in flow, and three languages (Bangla default).

## 5. How to bring this into the real app without breaking it

The app is Kotlin and Compose. The prototype assumes things the app does not have yet.

**Hard facts about the current code**
1. The dark palette is a fixed object, `SaathiColors` in `ui/Theme.kt` (`Bg #040605`, `Green #39E58C`, and so on). Screens read it directly. The README says "palette: do not change".
2. Navigation is one `vm.screen` enum with a back handler. There is **no bottom tab bar**, no Medicines screen and no People screen.
3. `MedicineToday` has `stockDays` but **no tablet count**. The server has no order endpoint, no "alarm on/off per time" endpoint and no manual stock edit.
4. Every elder-facing string must exist in English, Hindi and Bangla in `ui/Strings.kt`.
5. `MainActivity.kt` and `.gitignore` have caused merge clashes before (README, last line). `HomeScreen.kt` was also edited by PR #3, so expect more clashes there.

**Rules to follow**
1. **Do not restyle in place.** Editing colours inside the existing screens will clash with teammates and silently change the live app.
2. **Step 1 (zero visual change):** put the colours behind a theme the screens read (for example `CompositionLocal`), with today's dark values as the default. Merge it alone. If the app looks identical, it worked.
3. **Step 2:** add the light glass palette as a **second theme** switched by a setting. Dark stays the default until the owner approves the switch.
4. **Step 3:** add the tab bar and the two new screens (`Screen.MEDICINES`, `Screen.PEOPLE`) **new files first**, then one small change to `MainActivity.kt`. Keep `Screen.HOME` as the back target.
5. **Step 4:** the server work in section 6, behind new routes. Do not change the existing route shapes. The app and `/family` page both use them.
6. **Port one screen per PR.** Run the compile commands and tests from the README before each push (`.\gradlew.bat compileKotlin compileTestKotlin --no-daemon` in `server-kt/`, `.\gradlew.bat compileDebugKotlin compileDebugUnitTestKotlin --no-daemon` in `android/`). About 30 tests were never run. Run them first, so a new failure is clearly new.
7. **Never press SOS on a real phone while the contacts are demo numbers.** The real SOS dials the first contact. The prototype's cancel window changes that behaviour, so get the owner's sign-off and write tests first.
8. Keep keys out of git: `.env`, `google-services.json` and the Firebase key file are ignored. Check `git status` before every commit.

## 6. Server and data work the new screens need

| Screen feature | Missing today | Suggested route |
|---|---|---|
| Tablet count and days left | Only `stockDays` is sent | Add `stockTablets` and `perDay` to `MedicineToday` (additive fields with defaults) |
| Order a refill and track it | Nothing | `POST /api/medicines/{id}/order`, status `ordered`, `received` |
| Fix stock by hand | Nothing | `POST /api/medicines/{id}/stock` |
| Turn an alarm off or on | Alarms are scheduled on the phone only | A per-slot setting, saved per user |
| People tab and doctor card | Contacts and appointments exist in state | No new route needed for reading |
| Language per account | Saved on the phone only (README, known problem 2) | Needed before the glass copy can be trusted |

## 7. Honest gaps and things not verified

- **Accessibility floor not met.** The README sets 14 sp minimum text and 56 dp targets. The prototype uses some 13 px labels and 46 to 52 px buttons. Fix before porting.
- **README design rules conflict with this look.** "Rows and thin lines, not grids of cards" and "one memorable element, the voice ring" are replaced here by glass cards and a square talk card. The owner asked for this, but it needs an explicit sign-off.
- **Bengali copy was written by me**, not a native speaker. The README already asks for native review of all strings.
- **All data is invented** (Sunita, stock counts, the scan date, the demo PIN).
- Not designed: Welcome and Google sign-in in glass, the prescription form, the health metrics page, appointments, add-person and add-doctor pages, a real camera flow.
- Not tested on a phone. It was tested only in a desktop browser pane.
- Figma has the original and v2 sets. The glass set is **not** in Figma: the Figma Starter plan hit its tool-call limit.
- Possible existing bug seen in a separate capture, **not checked by me and not in this repo**: `saathi-current-ui/NOTES.txt` says the app may crash on Android 14 and newer after install, from `BootReceiver`, and that the language picker only shows Bangla. `Alarms.kt` says `setAlarmClock` needs no exact-alarm permission, which disagrees with the note, so test on an Android 14 device before trusting either.

## 8. Next steps (suggested order)

1. Owner reviews the prototype and approves or rejects the departures listed in section 7.
2. Run the existing tests on `main` and record the result.
3. Do the zero-change theme PR (section 5, step 1).
4. Add the server fields and routes (section 6), each with tests.
5. Build Medicines, then People, then the tab bar, one PR each.
6. Redesign the prescription form and health metrics in glass.
7. Native-speaker review of Bangla and Hindi strings.
