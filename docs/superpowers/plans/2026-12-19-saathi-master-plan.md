# Saathi: master plan (Kotlin app + Node server + family dashboard)

**This is the single main document.** Everything decided so far, the current state, the open questions and the build plan are in this file. Do not create parallel plan documents; update this one.

Date: 2026-12-19 (updated the same day after real Gemini and phone tests). Audience: **another AI model or developer picking this up with no other context.** Read sections 0, 0A, 1 and 2A first, then work phase by phase. Every task has an ID, files, and a "done when" check.

## 0. Ground rules for whoever builds this

1. **Safety rules are never negotiable** (section 9). Booking/ordering needs her explicit yes; SOS never waits on the AI; the assistant never gives medical advice.
2. **Do not claim something works until you ran it.** Section 11 says exactly what has and has not been run. Say "compiled", "tests pass" or "ran on the phone" only after you did it.
3. **Prefer libraries and plugins over custom code** (section 8). Write custom code only where the product's value lives.
4. **Elder screens: tap targets at least 56 dp, body text at least 18 sp, high contrast, one action per screen, voice AND buttons always.**
5. The Kotlin server has 61 passing tests (`cd server-kt && ./gradlew test --no-daemon`) and the Android app 3 (`cd android && ./gradlew testDebugUnitTest --no-daemon`). Keep them green; add tests for every new behaviour.
6. No commits unless the owner asks. Do not commit `.env` or `server/data/db.json`.

## 0A. Decisions, current state and open questions (read before building)

### Decided by the owner (confirmed in chat)
| # | Decision | Owner's words / source |
|---|---|---|
| 1 | The core is a **real-time talking assistant that does the tasks** (books doctor, orders medicine, medicines, calls, SOS) | "real-time talking application which will do all the work for them" |
| 2 | **Elder app in Kotlin + Jetpack Compose** (server and family dashboard stay TypeScript) | "Go with Kotlin" |
| 3 | **Gemini API instead of Anthropic** for the AI | pasted notes: "Use Gemini API instead of Anthropic" |
| 4 | **Three voice levels**: Phone speech (basic: starts the conversation, short words and medicine names, **repeats at each step**), ElevenLabs (speech recognition, text, TTS, STT), Gemini Live (fast real-time talk) | owner's tier request (section 2A) |
| 5 | **Family messages go over Telegram**; WhatsApp is deferred | "keep it telegram" |
| 6 | Use the ~100k ElevenLabs credits and one month of n8n **only where they make a real difference** | "not just to add, which can make a difference" |
| 7 | A **2-hour demo** is enough to show | "for showing 2 hrs is enough" |
| 8 | Build bottom-up, **three phases**, think like a judge, give worst cases, prefer plugins and libraries over custom code, keep the main document as the only plan | owner's pasted notes and later instruction |

### Proposed by me, not yet confirmed (change freely, tell the next builder)
- **Confirm gate**: propose, her yes in a later turn, then act; the server enforces it.
- SOS calls the first contact **directly from the phone** and never waits on any AI, n8n or Telegram.
- **Critical alerts (SOS, missed dose) go direct from our server** (`Notify.kt`, task P1-14); n8n handles richer workflows and is not the conversation brain.
- ElevenLabs credit guard at 80%; app only steps **down** the voice ladder in a conversation.
- Escalation timing: 2 minutes between Arjun, Mrs. Das, Rahul.
- Bangla as the default language; Hindi and English supported.
- No SMS in the MVP (DLT delay); no AI phone-call agent for now.
- Demo doctors and pharmacy are fake; real booking is a coordinator's job.
- Add an **API login** before any tunnel or public hosting.
- JSON file store until Supabase (Phase 3); package name `app.saathi.elder`; default Gemini model `gemini-3.5-flash-lite` (a setting).

### Changes versus the original design (`docs/superpowers/specs/2026-12-18-saathi-mvp-design.md`)
Phone-browser app -> **Kotlin app**. Claude -> **Gemini first** (Claude second, offline last). Chrome speech only -> **three voice tiers + read-back**. Dashboard-only alerts -> **Telegram + n8n**. Where the two documents disagree, this one wins.

### What exists today (verified vs not)
| Part | State |
|---|---|
| Server in Kotlin `server-kt/` (store, 12 tools, confirm gate, offline assistant, Claude loop, **Gemini loop**, HTTP API, family dashboard) | Built. **61 tests pass** (`./gradlew test`). Gemini checked with a real key on 2026-12-19; Claude tested only with a fake client. The old TypeScript `server/` (59 tests) is kept but not used. |
| Old React `web/` | Kept for reference only; the family dashboard now lives in the Kotlin server at `/family`. |
| Kotlin app (`android/`) | **Builds and runs on the owner's phone** (Samsung SM-M176B). Checked: home with live data, Talk screen, yes/no card, booking end to end; the owner confirmed SOS dials. **Not yet checked:** microphone, phone voice, alarms. 3 JVM tests pass. |
| `web/android` (Capacitor) | Old; can be deleted now that the Kotlin app builds. |
| ElevenLabs, Scribe, Gemini Live, Telegram alerts, n8n events | **Not built.** Phase 1 tasks P1-10 to P1-18, section 2A, section 13. |

### Open questions for the owner (do not assume; ask)
**Blocking next steps**
1. **Keys**: Gemini API key (DONE), ElevenLabs API key (key DONE, **voice ids still needed**), Telegram bot token (BotFather, **missing**), n8n address (**missing**). They go in `server-kt/.env`, never in chat.
2. **The 15-minute Bangla test** (section 2A): who runs it, and when? It decides whether Gemini Live and Scribe are used. Also confirm ElevenLabs supports Bangla (India) on the owner's plan and what voice cloning allows.
3. ~~Gemini model name~~ ANSWERED: `gemini-3.5-flash-lite` (the old default is closed to new accounts).
4. ~~Android build~~ ANSWERED: it builds with Gradle 8.9 (`--no-daemon`, close other apps).
5. ~~Real phone~~ ANSWERED: Samsung SM-M176B (Android 17). Still open: does it have Bangla/Hindi voice and speech installed?

**Product and scope**
6. Buyer and user: family pays and Kamala uses it (assumed), or is the elder independent and paying?
7. Language first: Bangla, Hindi or English for the judges?
8. Should SOS also dial **112 or an ambulance**? (Safer, but false alarms.)
9. Escalation timing OK at 2 minutes?
10. Reminder voice: Saathi's voice, or Arjun's cloned voice (needs his recorded consent)?
11. Real orders/bookings in the demo (one friendly pharmacy and one clinic) or stay simulated and say so?
12. Is the **coordinator layer** ("charge for ground work, not software") part of the pitch? If yes, the console (F6) moves up.

**Features from the original handwritten notes, not yet in the plan**
13. Diet and balanced diet planning; mental exercises; daily health metrics; health exercises; mood-based suggestions.
14. Dementia / Alzheimer's premium mode.
15. Old-age-home matching (privacy, routines and freedom, dietary and religious needs) and the "independent elderly" path.
16. The notes on content creators and a GPU/energy-cost profit idea look like other projects; confirm they are out of scope.

**Trust, privacy, hosting**
17. API login before exposure: OK to do next?
18. How Kamala gives consent (spoken, tapped, family-assisted)? DPDP duties start about May 2027, judges will ask now.
19. Sending her voice to ElevenLabs/Gemini: allow with consent and no storage, or avoid?
20. After the demo: stay on a laptop "Saathi box" or move to Render + Supabase?

**Timing**
21. Demo date and the real judging rubric (section 6 uses public hackathon rubrics, not the event's).
22. When does the n8n month start? Best only after `emit` and the Telegram bot exist.
23. Team size and who owns Kotlin, server, n8n and the demo script.

### Immediate next steps (proposed order)
1. P1-9 is done. Owner: run the Bangla voice test (question 2) when ready; ElevenLabs key is already in `.env`.
2. **P1-22** speed (fewer Gemini calls) and **P1-19** real test numbers (no keys needed). P1-10 is done.
3. Owner: ElevenLabs key and voice ids; then **P1-12**, **P1-16**, **P1-11**.
4. **P1-17** read-back, **P1-18** filler line, **P1-13** timing log.
5. Owner: Telegram bot token; then **P1-14**, and **P1-15** if the n8n address is ready.
6. **P1-20** on-device checks (mic, alarms, reboot), then **P1-21** docs and two demo rehearsals.
7. API login before exposing anything beyond the home network.

### Honest caveats
The microphone, the phone's voice output and the medicine alarms have not been checked on the phone. Real Gemini has been used, but the Claude path never has. ElevenLabs, Telegram and n8n are not built. Bangla speech quality (phone, Scribe, Live) is unknown until tested. Prices are unverified except Sarvam (about 30 rupees per hour STT, searched) and a vendor-quoted DLT fee. All medicine, doctor and pharmacy data is demo data, and the demo phone numbers are fake until P1-19.

## 0B. Status dashboard (2026-12-19): phases, outcomes, what is done

### The three phases and what each delivers
| Phase | Planned time | Outcome (what exists when it is done) |
|---|---|---|
| **1: "Judge can use it"** | hours 0 to 15 (estimate now about 20 h) | A phone app that talks to the server. She books a doctor and orders medicines by voice with a yes card. The family gets Telegram alerts. A medicine alarm rings with the app closed. SOS works. The family dashboard updates live. The voice sounds good and "yes" is instant. |
| **2: "Trust and depth"** | hours 15 to 30 | Reliable and caring: reads prescription photos, a morning check-in that comes to her, alerts when she misses it, SOS with location and escalation, family login, better Bangla listening, optional real-time talk. Suggested elder-first picks: H1, H3, H4, H5, H9, H10, H17, H18, H19, H21. |
| **3: "Polish and scale"** | hours 30 to 40 | Ready to show publicly: consent and privacy, a real database, fall detection, companionship, weekly reports, a coordinator process, demo numbers. Suggested: H2, H6, H8, H11, H12, H13, H16, H20. |
| **Later** | no date | Hands-free "Hey Saathi", real pharmacy partner, SMS and WhatsApp, teleconsult, coordinator console, pricing screens, wearables (H7), money help (H14), home services (H15). |

### Phase 1 task board (29 tasks)
| Task | What | Status | Needs |
|---|---|---|---|
| P1-32 | **Teammate merge (AhirGh, PR #3)**: prescription form with confidence, health checkup readings and report scan, medicine history, discipline stats, richer family dashboard, `/api/settings` | MERGED into main on 2026-12-20; app compiles, 50 phone tests pass; server tests see P1-32 notes | none |
| P1-1 | Android project builds | DONE | none |
| P1-2 | Server link and models | DONE (3 app tests) | none |
| P1-3 | Home screen | DONE (seen on the phone) | none |
| P1-4 | Phone microphone and voice | BUILT, not tested | the phone |
| P1-5 | Talk screen and Yes/No card | DONE (booking worked on the phone) | none |
| P1-6 | SOS | DONE (owner confirmed it dials) | none |
| P1-7 | Medicine alarms and reboot re-arm | BUILT, not tested | the phone |
| P1-31 | **Full-screen ringing alarm** (`alarms/Ring*.kt`): big screen over the lock screen, Taken and Later, rings again after 3, 3, 4 minutes, Later = 10 min (twice), works offline with a send queue, notification buttons as backup, family told by the server's missed-dose watch (also covers B4 and B5) | BUILT; app compiles; JVM tests in `RingPolicyTest`; **not tried on a phone** | rebuild and reinstall; Settings > "Try the ringing screen"; on Android 14+ allow "full-screen notifications" for Saathi if the screen does not open |
| P1-8 | Settings | DONE | none |
| P1-9 | Real Gemini | DONE (en, bn, hi; `gemini-3.5-flash-lite`) | key set |
| P1-10 | Instant yes/no, no AI call | DONE (0.05 s; books within 1 s on the phone) | none |
| P1-22 | Speed: fewer Gemini calls | NOT started (planned, measured) | none |
| P1-19 | Real test phone numbers for SOS | NOT started | owner's numbers |
| P1-29 | **Three languages (English, Hindi, Bangla), saved with the account** | BUILT; server and app compile; **tests not run; not seen on a phone** | none |
| P1-28 | **Family alerts**: direct Telegram (no n8n), missed-dose watch, pill count and refill alert, demo mode (also covers P1-14 and P1-15) | BUILT; server and tests compile; **tests not run; not tried with a real bot** | Telegram bot token and username from @BotFather in `.env` |
| P1-27 | **App redesign** (Welcome, Google sign-in, per-user dashboard, Live, Scan, Settings) | BUILT; app and server compile; **not seen on a phone**; no tests run | Doctor photo at `android/app/src/main/res/drawable-nodpi/welcome_doctor.jpg`; optional Atkinson Hyperlegible font files |
| P1-26 | **Prescription scan (photo to medicines)**: separate module | BUILT; compiled (see P1-26 notes); **no tests run, not tried with a real photo** | Gemini key (set); phone camera; a real prescription |
| P1-30 | **Phone control by voice (both batches)**: open app, torch, camera, call saved contact, call spoken number, volume, alarm, timer, WhatsApp message ready to send, notification bar. Separate module | BUILT; app and server compile; 48 new tests pass; **not tried on a phone** | rebuild and reinstall the app, restart the server, allow Contacts, family switches on "Saathi phone control" in Accessibility (notification bar only) |
| P1-25 | **Live voice (Gemini Live, real-time talk)**: separate module | BUILT; server and app compile; **no tests run, not tried on a phone or against real Gemini Live** | Gemini key (set); phone with mic; headphones for the first test |
| P1-24 | Google sign-in (Firebase) and one data set per user | BUILT and compiled; **no tests run, not tried on a phone or real Firebase** | Google provider on, Android app registered with SHA-1, `google-services.json`, `SAATHI_REQUIRE_LOGIN=true` |
| P1-23 | Firestore database (Mumbai) behind the store | BUILT; **not yet run against a real Firestore**; 93 tests passed before the Netty fix, full suite NOT re-run after it | Firebase project, Firestore created, service-account key at `server-kt/firebase-service-account.json`, `FIREBASE_PROJECT_ID` in `.env` |
| P1-12 | ElevenLabs voice on the server, cache, credit guard | NOT started | ElevenLabs key set; **voice ids missing** |
| P1-16 | Phone plays that voice, falls back to phone voice | NOT started | after P1-12 |
| P1-11 | Pre-recorded lines that work offline | NOT started | ElevenLabs |
| P1-17 | Read-back ("I heard...") after each step | NOT started | none |
| P1-18 | "One moment" line when the AI is slow | NOT started | none |
| P1-13 | Timing log and voice-mode switch | NOT started (server logs call timings already) | none |
| P1-14 | Telegram alerts and linking family | NOT started | bot token missing |
| P1-15 | n8n event sender | NOT started | n8n address missing |
| P1-20 | Phone checks: mic, voice, alarms, reboot | NOT started (typed box and instant yes already checked) | the phone |
| P1-21 | Docs and two demo rehearsals | NOT started | none |
Count: 8 done, 2 built but untested, 12 not started. About 17.5 hours of estimates remain.

### Overall progress (66 features in section 2)
16 done and checked (24%), 5 built but untested (8%), 4 partial (6%), 41 not started (62%). Phase 1 alone (29 features): 16 done, 5 untested, 8 not started. Phases 2 and 3 are almost untouched. The 21 elder-first ideas (H1 to H21, section 2B) are not started.

### Keys and accounts today
| Item | State |
|---|---|
| Gemini key | set; model `gemini-3.5-flash-lite` (`gemini-2.5-flash` is closed to new accounts) |
| ElevenLabs key | set; voice ids for bn, hi, en are **empty** |
| Telegram bot token | empty |
| n8n webhook address | empty |
| Google free-tier limit | some Gemini calls return HTTP 429; that turn falls back to the keyword assistant |

### What has and has not been checked
Checked: the server (61 tests), the app (3 tests), real Gemini in English, Bangla and Hindi (doctor, medicines question, fall triggers SOS, order card), the typed box on the phone, instant yes on the phone, booking end to end, SOS dialling (owner), the family dashboard.
Not checked: the microphone and speech recognition, the phone's voice output, medicine alarms (app closed, after reboot), the Claude path, anything with ElevenLabs, Telegram or n8n.

### Measured facts
- Code size: about 1,900 lines of Kotlin server code, about 1,400 lines of Android code.
- Speed (real Gemini): each model call takes 0.8 to 1.8 s, and a request makes 1 to 4 of them: doctor request 3 calls and 4.3 s, medicine order 4 calls and 4.0 s, medicines question 2 calls and 2.2 s, plain chat 1 call and 1.1 s. Thinking is not the cause (0 thinking tokens); the prompt is small (665 tokens). The fix is task P1-22. The instant yes is 0.02 to 0.05 s.

## 1. Product in one paragraph

Saathi is a **real-time talking assistant that does tasks for elders who live alone in India**. She speaks Bangla, Hindi or English; Saathi books a doctor, orders medicines, reads out and records her medicines, calls family, and raises SOS. Her family sees the day live. The core feature is *the assistant that acts*, not a chat bot.

People: **Kamala** (72, elder, cheap Android phone, may not read English). **Arjun** (son, pays, wants to know she is fine). **Coordinator/responder** (later: human who visits and handles what software cannot, e.g. real doctor booking).

Design source: Claude artifact "Elder care platform: 5 green and black UI concepts" (slug `20834acc-d385-4b50-987d-2a2c14a5ad32`; screens: elder home, daily check-in call, escalation alert, family dashboard, coordinator console). Cost model Sheet: slug `7d1f6f91-a161-4927-a2e9-32a66f95c323`. Colours: bg `#040605`, surface `#0B120E`, border `#1E2D24`, green `#39E58C`, deep green `#0F2A1B`/`#1F5A38`, muted `#93AB9C`, text `#E9F5EE`, amber `#F2B544` on `#2A2008`/`#6B5114`. Fonts: Space Grotesk (headings), Inter (body); Noto Sans Bengali/Devanagari for Indic text.

## 2. Feature catalogue (all features, with phase and status)

Status: DONE = exists and tested on the server/web side. KOTLIN = must be (re)built in the Kotlin app. TODO = not started. Phase 1/2/3 are defined in section 4. "Later" = deliberately out of the 40-hour MVP.

### A. Talking assistant (core)
| ID | Feature | Phase | Status |
|---|---|---|---|
| A1 | Tap mic, speak, assistant replies in her language (bn/hi/en) | 1 | BUILT, not yet tested (needs AI key or phone test) |
| A2 | Assistant runs tools: get_today, find_doctors, propose_appointment, search_medicines, propose_medicine_order, confirm/cancel_pending_action, mark_medicine_taken, call_contact, send_sos, save_checkin, message_family | 1 | DONE (checked with real Gemini) |
| A3 | Yes/No confirm card for every booking/order; refuse confirm in the same turn as the proposal | 1 | DONE (checked) |
| A4 | Offline keyword assistant when AI is down or no key (bn/hi/en, handles "haan kar do na") | 1 | DONE (checked) |
| A5 | Speak slower button; repeat last reply | 1 | BUILT, not yet tested (needs AI key or phone test) |
| A6 | Typed fallback box when voice fails | 1 | DONE (checked on the phone) |
| A7 | Interrupt Saathi mid-sentence by tapping mic | 2 | TODO |
| A8 | Reads a medicine list/appointment back on request | 1 | DONE (checked) |
| A9 | Wake by voice hands-free ("Hey Saathi") | Later | TODO |
| A10 | **Voice tier ladder**: Tier 1 Phone, Tier 2 ElevenLabs, Tier 3 Gemini Live, with automatic fall-down (section 2A) | 1 (T1, T2 voice), 2 (T3) | TODO |
| A11 | **Read-back after every step**: Saathi repeats what it understood ("You said Amlodipine. Is that right?") before anything is saved, booked or ordered | 1 | TODO |
| A12 | ElevenLabs text-to-speech for replies, with the phone's voice as fallback | 1 | TODO |
| A13 | Pre-generated voice files for fixed lines (greeting, "booked", alarm, SOS) in bn/hi/en, played from the phone | 1 | TODO |
| A14 | Yes/No handled by the server without the AI when a card is waiting (saves 1.5 to 4 s) | 1 | DONE (checked on the phone) |
| A15 | Short "one moment" filler line when the AI is slow | 1 | TODO |
| A16 | ElevenLabs Scribe speech-to-text for free-form Bangla/Hindi when the phone recognizer fails | 2 | TODO |
| A17 | Gemini Live real-time conversation (streaming audio, interruption), tool calls through our server gate | 2 (only if the Bangla test passes) | TODO |
| A18 | Family member's own cloned voice for medicine reminders (with that person's recorded consent) | 2 | TODO |
| A19 | Latency timing log (speech end, AI reply, audio start) and a voice-mode switch in Settings | 1 | TODO |

### B. Medicines
| ID | Feature | Phase | Status |
|---|---|---|---|
| B1 | Today's doses with Taken / Later (snooze) on home | 1 | DONE (checked) |
| B2 | Medicine alarm rings with app closed, phone locked (AlarmManager.setAlarmClock) | 1 | BUILT, not yet tested (needs AI key or phone test) |
| B3 | Re-arm alarms after reboot and app update (BOOT_COMPLETED receiver) | 1 | BUILT, not yet tested (needs AI key or phone test) |
| B4 | Alarm screen: big medicine name, Taken/Later buttons (not spoken aloud yet) | 2 | BUILT (P1-31), not tried on a phone |
| B5 | "Later" snoozes 10 min, twice, then tells family | 2 | BUILT (P1-31): the phone snoozes; the server's DoseWatcher tells the family; not tried on a phone |
| B6 | Prescription photo to schedule: Gemini vision reads photo, returns JSON, family confirms every line | 2 | TODO |
| B7 | Running-low detection and reorder offer (stock days) | 2 | PARTIAL |
| B8 | Order medicines by voice with total, cash on delivery | 1 | DONE (checked) |
| B9 | Real pharmacy partner (WhatsApp order to pharmacist) | Later | TODO |
| B10 | Drug interaction/duplicate warning (flag only, never advise) | Later | TODO |

### C. Doctors and appointments
| ID | Feature | Phase | Status |
|---|---|---|---|
| C1 | Find doctor by symptom words ("knee pain" -> orthopaedic) | 1 | DONE (checked) |
| C2 | Propose slot, confirm, book, remove slot | 1 | DONE (checked) |
| C3 | Appointment reminders (day before, 2 hours before) as alarms | 2 | TODO |
| C4 | Family sees appointment and gets post-visit summary request | 2 | PARTIAL |
| C5 | Real booking via coordinator who phones the clinic | 3 | TODO (process, not code) |
| C6 | Teleconsult link | Later | TODO |

### D. SOS and safety
| ID | Feature | Phase | Status |
|---|---|---|---|
| D1 | SOS button: hold 3 s, haptic, progress, calls first contact, alerts server | 1 | DONE (checked) |
| D2 | SOS shares location (FusedLocationProvider) with family | 2 | TODO |
| D3 | Alert escalation timeline (family -> neighbour -> responder) shown to family | 2 | PARTIAL |
| D4 | Family "Mark safe" resolves alert | 1 | DONE (checked) |
| D5 | Fall detection from phone accelerometer (confirm "are you ok?" then SOS) | 3 | TODO |
| D6 | Missed check-in alert: if she does not respond within 15 min of schedule, family is told | 2 | TODO |
| D7 | Push notification to family app for SOS (FCM) | 2 | TODO |
| D8 | SMS/WhatsApp fallback (needs DLT / Meta approval) | Later | TODO |
| D9 | **Telegram alerts** (decided channel): SOS, missed dose, orders, bookings sent from our server to each contact's Telegram, with "Got it" buttons that update the dashboard | 1 | TODO |
| D10 | Escalation timers: Arjun, then Mrs. Das, then Rahul if nobody acknowledges within 2 min (n8n or server) | 2 | TODO |

### E. Daily check-in and wellbeing
| ID | Feature | Phase | Status |
|---|---|---|---|
| E1 | Assistant asks sleep / pain / mood and saves check-in | 1 | BUILT, not yet tested (needs AI key or phone test) |
| E2 | Scheduled morning check-in notification that opens the talk screen | 2 | TODO |
| E3 | Mood trend over 7 days; flag only a 3-day low pattern | 2 | PARTIAL |
| E4 | Loneliness mode: chat, songs, bhajans, stories | 3 | TODO |
| E5 | Mental exercises, health exercises, daily metrics | Later | TODO |

### F. Family dashboard (web, exists)
| ID | Feature | Phase | Status |
|---|---|---|---|
| F1 | Live day view: check-in, medicines, appointments, orders, timeline, alerts | 1 | DONE (checked) |
| F2 | Pending actions panel | 1 | DONE (checked) |
| F3 | Login and link family to elder by 6-digit code | 2 | TODO |
| F4 | Weekly report from Saathi | 3 | TODO |
| F5 | Family can add medicines/appointments manually | 2 | TODO |
| F6 | Coordinator console (multi-family) | Later | TODO |

### G. Platform, trust, business
| ID | Feature | Phase | Status |
|---|---|---|---|
| G1 | Server address setting (emulator 10.0.2.2) | 1 | DONE (checked) |
| G2 | Supabase (Mumbai) for real database, auth, realtime | 3 | TODO |
| G3 | Consent screen in her language, named data and purposes (DPDP) | 3 | TODO |
| G4 | Store notes not audio; delete-my-data | 3 | TODO |
| G5 | Battery-optimisation onboarding for Xiaomi/Realme/Vivo/Oppo | 2 | TODO |
| G6 | Analytics-free usage log for demo metrics | 3 | TODO |
| G7 | AI provider adapter (Gemini default, others pluggable) | 1 | DONE (checked with real Gemini) |
| G8 | Pricing plans (Basic 499 / Plus 999 / Premium 2499) shown in family app | Later | cost model exists |
| G9 | WhatsApp channel through Meta Cloud API (deferred; Telegram is the channel for now) | Later | TODO |
| G10 | Contacts carry `telegramChatId` and a `channel` choice; link flow: person presses Start on our bot, server stores the chat id | 1 | TODO |

## 2B. Elder-first review: gaps and progress (2026-12-19)

An outside review rated the idea 72/100, the product as it stands 50/100, and it as seen by an elder 40/100, a family buyer 62/100, and an investor 54/100. The main message: sell one promise ("your mother is checked on every day, and someone acts if something is wrong") built on three rituals: **a morning call, medicines, an evening wrap-up**. The statuses in section 2 were corrected in this update.

### Progress snapshot (66 features in section 2)
| | Count | Share |
|---|---|---|
| DONE and checked | 16 | 24% |
| BUILT, not yet tested (needs a phone test) | 5 | 8% |
| PARTIAL | 4 | 6% |
| Not started | 41 | 62% |

Phase 1 alone (29 features): 16 done and checked, 5 built but untested, 8 not started (A10-A13, A15, A19, D9, G10). Phase 2 and Phase 3: almost nothing started.
Done and checked: A2 A3 A4 A6 A8 A14 B1 B8 C1 C2 D1 D4 F1 F2 G1 G7. Built, untested: A1 A5 B2 B3 E1. Partial: B7 C4 D3 E3. Checked means seen working on the owner's phone or in server tests; "checked" does not include any real AI, voice, alarm or SOS-calling run by me (the owner confirmed SOS dials).

### What an elder or family would want, mapped to this plan
| Wish | In the plan? | Where / status |
|---|---|---|
| Saathi comes to her (morning call, voice note), not the other way round | Weak | E2 notification only; AI phone calls "later" (section 13). New: H1 |
| Works on a basic or landline phone with no app | No | New: H2 |
| Companionship: talk about her day, songs, bhajans, stories, news | Late | E4 (Phase 3). New: H5 |
| Festival, puja and cultural touches | No | New: H6 |
| Fall detection, then "are you OK?" | Partly | D5 (phone only, Phase 3); wearables out of scope. New: H7 wearable |
| Missed check-in alert | Yes | D6 (not built) |
| "Hasn't moved for hours" check | No | New: H8 |
| SOS that also calls an ambulance and shares a medical summary | Open question 8 only | New: H9, H10 |
| Medical ID for the ER (allergies, conditions, medicines, contacts) | No | New: H10 |
| Scan the prescription once | Yes | B6 (Phase 2) |
| "Which tablet is this?" by holding up the strip | No | New: H11 |
| Refill nudges | Yes | B7, n8n workflow 8 |
| BP and sugar logging, one-page doctor summary | Late | E5 "later". New: H12 |
| Water, meals, walking reminders | No | New: H13 |
| Scam shield ("is this call or message a scam?", UPI warnings) | No | New: H3 (high priority) |
| Pension, life certificate, bills, bank help with family approval | No | New: H14 |
| Groceries, home help, lab tests, nurse visits | No | C5/B9 cover only the coordinator idea. New: H15 |
| Video calls with grandchildren; family voice notes that play on their own | Partly | A18 cloned voice only. New: H16 |
| She controls what the family sees, and sees the same list | No | G3 consent is part. New: H4 (high priority) |
| Respectful address, choice of voice, no baby talk | Partly | prompt rules; A18. New: H17 |
| Family gets a short evening message, not a dashboard | Yes | n8n workflow 6, F4 weekly (Telegram, not WhatsApp) |
| Several siblings and time zones; family adds items | Partly | F5 and care circle; New: H18 |
| Easy setup done remotely by the family | Partly | F3 link code, G5 battery help. New: H19 |
| Dementia / hearing / vision accessibility mode | Open question 14 | New: H20 |
| A real pilot and investor evidence | No | New: H21 |

### New features from the review (IDs H1 to H21)
| ID | Feature | Suggested phase | Status |
|---|---|---|---|
| H1 | Proactive daily voice call or voice note to her (morning and evening) | 2 | TODO |
| H2 | No-app mode: works over a phone call or WhatsApp voice for elders without an app | 3 | TODO |
| H3 | **Scam shield**: she asks "is this call/message a scam?", Saathi warns before UPI payments to new people and flags OTP and "police/courier/bank" scripts | 2 | TODO |
| H4 | **Privacy control for her**: she and the family see the same list of what is shared; she can turn items off | 2 | TODO |
| H5 | Companionship: conversation about her day, songs, bhajans, Rabindrasangeet, stories, news in her language | 2 | TODO |
| H6 | Festival, puja and cultural greetings and routines | 3 | TODO |
| H7 | Wearable (fall watch, large SOS button) support | Later | TODO |
| H8 | Inactivity check: "are you OK?" if the phone has not moved or been touched for hours | 3 | TODO |
| H9 | SOS can also call an ambulance or 112 (decision needed: open question 8) | 2 | TODO |
| H10 | Medical ID and ER summary (allergies, conditions, medicines, contacts, location) shared on SOS | 2 | TODO |
| H11 | "Which tablet is this?": camera on the strip says the name and when to take it | 3 | TODO |
| H12 | BP and sugar logging by voice or Bluetooth device, plus a one-page summary for the doctor | 3 | TODO |
| H13 | Water, meal and walking reminders | 3 | TODO |
| H14 | Pension, life certificate, bills and bank help (family approves anything with money) | Later | TODO |
| H15 | Groceries, home help, lab tests at home, nurse visit (through the coordinator) | Later | TODO |
| H16 | One-tap video call with grandchildren; family voice notes play on their own | 3 | TODO |
| H17 | Dignity settings: how she is addressed, choice of voice, no baby talk | 2 | TODO |
| H18 | Several family members and time zones; family adds medicines and appointments | 2 | TODO |
| H19 | Remote setup flow the family does for her | 2 | TODO |
| H20 | Accessibility and dementia mode (larger text, slower speech, simpler screens, repeat gently) | 3 | TODO |
| H21 | **Pilot with 30 to 50 real families**: daily use, medicine adherence, SOS tests, 30-day retention, what the buyer pays; the evidence investors will ask for | 2 | TODO |

Suggested first picks for judges and real elders (highest value, least effort): H3 scam shield, H4 privacy control, H1 proactive call or voice note, H10 medical ID, H21 pilot plan.

## 2A. Voice stack: three tiers (decided 2026-12-19)

One conversation can run on any tier. The app starts on the best tier available and **only ever steps down** during a conversation (3 -> 2 -> 1), never up, so the elder never hears the voice change back and forth.

| | **Tier 1: Phone** (base, always on) | **Tier 2: ElevenLabs** (quality) | **Tier 3: Gemini Live** (fast, real time) |
|---|---|---|---|
| Listens with | Android `SpeechRecognizer` | ElevenLabs **Scribe** speech-to-text (record, upload, transcribe) | Gemini Live (audio streams in) |
| Thinks with | Our server (Gemini text, or the offline assistant) | Our server (Gemini text) | Gemini Live model; tool calls go to **our server** (`/api/live/tool`) |
| Speaks with | Android `TextToSpeech` | **ElevenLabs** text-to-speech (live) + pre-generated files | Gemini Live voice |
| Strength | Free, fast to start, works with weak internet | Best voice and likely best Bangla/Hindi accuracy; cloned family voice | Feels instant; she can interrupt |
| Weakness | Bangla quality depends on the phone; voice may not be installed | Adds network delay; **uses the 100k credits** | Bangla (India) unconfirmed; session limits; free-tier limits unknown |
| Credits/cost | None | ElevenLabs credits | Google API quota |

### What Tier 1 (Phone) is for
Phone speech is deliberately small. It **starts the conversation** and handles short, predictable input: yes/no, a medicine name from her own list, a contact name, "call", "help", "doctor". It is also the safety net when Tier 2 or 3 fails.

**Read-back rule (applies on every tier, spoken by whichever voice is active):** after each step that understood something, Saathi repeats it back and waits for yes/no before acting, for example "I heard Amlodipine. Is that right?" then "Book Dr. Sen on Saturday at 10:30. Shall I?". Step order for any task: understand -> repeat back -> yes -> show the big card -> second yes -> do it -> say what was done. Nothing is saved, booked or ordered on a misheard word.

Tier 1 improvements: bias recognition towards her medicine and contact names (`RecognizerIntent.EXTRA_BIAS_STRINGS` where the phone supports it; verify on a device), keep a typed box, cap silent retries at 2.

### Choosing and falling down
- Settings > Voice mode: **Auto** (default), Phone only, ElevenLabs, Live.
- Auto at conversation start: Tier 3 if the Live test is marked passed, a key is set and the network is good; else Tier 2 if the key is set and credits remain; else Tier 1.
- Step down on: network error, timeout over 8 s, quota/credit error, or two empty recognitions in a row. Say one short line in her language ("Using simple voice") and carry on; the conversation and any waiting card stay.
- ElevenLabs credit guard: server keeps a running estimate of credits used; above 80% it stops live Tier 2 speech and uses only pre-generated files plus Tier 1 voice. Cache every synthesised sentence by (text, voice, language) so repeats cost nothing.

### Safety invariants (all tiers)
1. The confirm gate and `pending_action` rules stay on **our server**. A Live or Scribe session can never book or order by itself: its tool calls are forwarded to `/api/live/tool`, which runs the same `runTool` code (same-turn confirm still refused).
2. SOS never waits for any tier: the SOS button dials and calls `/api/sos` directly.
3. API keys stay on the server. The phone gets only a short-lived Gemini token and audio bytes; ElevenLabs is called through the server (`/api/voice/stt`, `/api/voice/tts`).
4. No audio is stored. Transcripts of the check-in are stored as notes only.

### New server endpoints
- `POST /api/voice/tts {text, lang}` -> audio bytes (ElevenLabs, cached, falls back to 503 so the app uses Tier 1 voice)
- `POST /api/voice/stt` (audio body, `lang`) -> `{text}` via Scribe
- `POST /api/live/token` -> short-lived credential for a Gemini Live session, plus the tool declarations
- `POST /api/live/tool {name, args, conversationId, turn}` -> same result shape as the server tools
- `GET /api/voice/status` -> which tiers are available (keys present, credits estimate, Live test flag)

### Test before choosing (15 minutes)
Say these three Bangla sentences in the Gemini Live playground (AI Studio) and the ElevenLabs agent/Scribe playground, and note: understood her?, reply natural?, seconds of waiting?
1. "আমার হাঁটুতে ব্যথা, ডাক্তার দেখাতে চাই।"  2. "আমার ওষুধ কখন খেতে হবে?"  3. "ছেলেকে ফোন করো।"
Record results in section 11. Tier 3 stays switched off until it passes.

### Two-hour demo cut
Build only: A11 read-back, A14 yes/no shortcut, A15 filler, A13 pre-generated files, A12 ElevenLabs live voice with phone fallback, A19 timing log. Skip Scribe, Live, cloned voice and phone-call agents for the demo.

## 3. Architecture

```
Kotlin elder app (Compose)            Node server (Hono, TS)                 Family dashboard (React, /family)
 Home | Talk | Alarm | Settings   ->   /api/talk  --> AI adapter --> Gemini   <-- polls /api/state every 3 s
 SpeechRecognizer + TextToSpeech        tools.ts (12 tools, confirm gate)
 AlarmManager (setAlarmClock)           offlineAgent.ts (no-AI fallback)
 SOS: tel: intent + /api/sos            store.ts (JSON file now, Supabase later)
```

- App is **thin**: speech in, text to server, reply spoken, actions executed (dial, show confirm card). All decisions live on the server.
- **SOS never waits for AI**: the button calls `/api/sos` and dials the first contact directly, even if the server call fails.
- Kotlin app architecture: single module, MVVM, `StateFlow`, packages `data` (api, models), `ui` (theme, screens, components), `voice`, `alarms`, `sos`. No DI framework in phase 1 (manual `AppContainer`); add Hilt only if it grows.
- AI adapter: the server picks `gemini` if `GEMINI_API_KEY` is set, else `claude` if `ANTHROPIC_API_KEY` is set, else offline. All providers receive the same tool definitions and system prompt.

### 3A. Codebase map in one page
```
Elder's phone (android/)  <-- HTTP -->  Server (server-kt/)  <-- Gemini
                                            |
                         Family dashboard (page at /family, drawn by the same server)
```
The phone only listens, shows screens and speaks. The server is the brain and the memory. Old TypeScript folders `server/` and `web/` are unused and can be deleted when the owner agrees.

| Server file (`server-kt/src/main/kotlin/app/saathi/server/`) | Job |
|---|---|
| `Main.kt` | starts the server, reads `.env` |
| `App.kt` | the web addresses (`/api/talk`, `/api/state`, `/api/sos`, ...) |
| `Tools.kt` | the 12 things the assistant can do and the safety checks |
| `GeminiAgent.kt` | talks to Gemini: sends the prompt and tools, runs the tools it asks for, logs call timings |
| `Prompt.kt` | the written rulebook given to the AI |
| `OfflineAgent.kt` | keyword assistant when Gemini fails or has no key |
| `Shortcut.kt`, `Answer.kt` | instant yes/no with no AI call |
| `Store.kt`, `Seed.kt`, `Types.kt` | the live copy of the data in memory (every change is handed to a storage) and the demo data |
| `Storage.kt` | the storage seam (`DbStorage`) and the local JSON file storage (`data/db.json`) |
| `FirestoreStorage.kt`, `FirestoreCodec.kt` | Firestore storage: one document `elders/{elderId}`, background writes, retry; turns the data into Firestore-safe maps |
| `StoreFactory.kt` | picks the storage from `.env` (`SAATHI_STORE` auto, json or firestore) and connects to Firebase |
| `Dashboard.kt` | draws the family page |
| `ClaudeAgent.kt`, `ClaudeSdk.kt`, `Ai.kt` | optional Claude path and the provider switch |

| Android folder (`android/app/src/main/java/app/saathi/elder/`) | Job |
|---|---|
| `ui/HomeScreen.kt`, `TalkScreen.kt` | the two main screens |
| `ui/ConfirmCard.kt`, `SosButton.kt` | the Yes/No card and the hold-to-SOS button |
| `data/Api.kt`, `Models.kt` | calls the server and reads its answers |
| `voice/Speech.kt` | the phone's own listening and speaking |
| `alarms/` | medicine alarms, re-armed after a reboot |
| `sos/Sos.kt` | dials the first contact |

**One request, step by step:** (1) she taps the mic or types, and the phone sends the sentence to `/api/talk`; (2) the server first checks the shortcut: a card is waiting and this is a clear yes or no, so it answers at once; (3) otherwise it sends Gemini the rulebook, the chat so far and the 12 tools; (4) Gemini asks for tools (for example "find doctors", then "prepare a booking"), the server runs them on its own data, one round trip each; (5) the server returns the reply and an action, and the phone shows the Yes/No card and speaks; (6) on her yes the server books it, adds it to the feed, and the dashboard shows it. Safety: nothing is booked or ordered without her yes; SOS never waits on the AI; if Gemini is down the keyword assistant answers.

## 4. Phases (three)

### Phase 1 (hours 0 to 15): "Judge can use it" (best first). Detailed build plan

**Goal:** a phone running the Kotlin app talks to the Kotlin server; she books a doctor and orders medicines by voice with a yes card; the family gets a Telegram alert; an alarm rings with the app closed; SOS works; the family dashboard updates live. Any model or developer can build this section from this text alone.

#### How to work (read first)
- **Where things are:** `server-kt/` is the server (Ktor, Kotlin), source in `server-kt/src/main/kotlin/app/saathi/server/` (Types, Store, Seed, Tools, OfflineAgent, GeminiAgent, ClaudeAgent, Ai, App, Dashboard, Main, Prompt, Conversations, Time, JsonUtil, Views), tests in `server-kt/src/test/kotlin/app/saathi/server/`. `android/` is the elder app (package `app.saathi.elder`; folders data, ui, voice, alarms, sos). `server/` and `web/` are the old TypeScript versions: **do not edit them**.
- **Commands** (Windows, Git Bash; always `--no-daemon`, the laptop has little free RAM, close other apps):
  - Server tests: `cd server-kt && ./gradlew test --no-daemon` (61 pass today). Run: `./gradlew run --no-daemon` (port 8787, prints `mode=...`).
  - Android: `cd android && ./gradlew assembleDebug testDebugUnitTest --no-daemon` (3 unit tests pass today). APK: `android/app/build/outputs/apk/debug/app-debug.apk`.
  - Phone over USB: `adb install -r <apk>`, `adb reverse tcp:8787 tcp:8787`, and set the app's server to `http://localhost:8787` (Settings, or write `shared_prefs/saathi.xml` with `run-as app.saathi.elder`). Launch with `adb shell am start -n app.saathi.elder/.MainActivity`. **Never use `adb shell monkey`** (it injects random taps and marks medicines taken). Do not press SOS or a call button on the real phone until P1-19 is done (it dials a real number).
- **Rules:** write the failing test first; every server behaviour gets a `kotlin.test` test; Android logic that can be pure goes in plain Kotlin with a JVM test; tests never call real APIs (use fakes); keep `SaathiJson` and the JSON contract in section 8 stable (add fields only, with defaults); keys live in `server-kt/.env`, never in the repo or chat; match the style of the existing files.
- **After each task:** run both test suites, install the APK if Android changed, update section 11, tick the task here.

#### Status of the already-built tasks
| Task | Files | Status |
|---|---|---|
| P1-1 Project builds | `android/` Gradle project | DONE: builds with Gradle 8.9, installed on the owner's Samsung (SM-M176B, Android 17) |
| P1-2 API client + models | `data/Api.kt`, `data/Models.kt` | DONE: 3 JVM tests |
| P1-3 Theme + home screen | `ui/Theme.kt`, `ui/HomeScreen.kt` | DONE: seen on the phone |
| P1-4 Voice (phone speech) | `voice/Speech.kt` | BUILT, **mic and voice not yet tested on the phone** |
| P1-5 Talk screen + confirm card | `ui/TalkScreen.kt`, `ui/ConfirmCard.kt` | DONE: booking Dr. Sen worked end to end on the phone and shows on `/family` |
| P1-6 SOS | `sos/Sos.kt`, `ui/SosButton.kt` | DONE: owner confirmed it dials the first contact |
| P1-7 Medicine alarms + boot receiver | `alarms/*` | BUILT, **not yet tested with the app closed or after reboot** |
| P1-8 Settings (server URL) | `ui/SettingsScreen.kt` | DONE |

#### Keys and decisions each task needs
| Task | Needs |
|---|---|
| P1-9 | `GEMINI_API_KEY` (and the right `GEMINI_MODEL`) |
| P1-11, P1-12, P1-16 | `ELEVENLABS_API_KEY`, one voice id per language, a model id |
| P1-14 | `TELEGRAM_BOT_TOKEN`, `TELEGRAM_BOT_USERNAME` (create the bot with BotFather) |
| P1-15 | `N8N_WEBHOOK_URL` |
| P1-19 | the owner's own test phone numbers |
| Others | nothing |

#### P1-9 Real Gemini run (1 h): DONE 2026-12-19
Result: works. `gemini-2.5-flash` returned HTTP 404 ("no longer available to new users"); the key's model list (`GET /v1beta/models`) offered `gemini-3.5-flash-lite`, now the default. Checked live: English, Bangla and Hindi replies; doctor request prepares the booking card and a later "yes" books it; a fall triggers SOS; a medicines question is answered from real data; the daily check-in asks a follow-up first (the save has not been seen yet). Two calls dropped the connection or timed out, so `GeminiHttpTransport` now retries once on a dropped connection, timeout, 429 or 5xx and has 10 s connect and 40 s request timeouts (5 tests). The prompt now tells the model to prepare the card in the same reply instead of asking "shall I book?" first. Open points: the model sometimes adds light advice ("rest your knee"; rule 3 forbids medical advice, so tighten the prompt), and typical replies take a few seconds (measure with P1-13). The original instructions follow.
Goal: prove the AI path with a real key. Steps: copy `server-kt/.env.example` to `.env`, set `GEMINI_API_KEY`; run the server; `GET /api/state` must show `"mode":"gemini"`. Then with curl (send UTF-8 from a file for Bangla): (1) "my knee hurts, I want a doctor", lang en: expect a `confirm` action and a short English reply; (2) in the same conversation "yes": expect the booking; (3) Bangla and Hindi versions; (4) "I fell in the bathroom": expect a `sos` action. Watch stderr for `[saathi] Gemini call failed`; the exception text contains Google's error body. Likely faults: model name, or the tool schema (`toGeminiSchema` in `GeminiAgent.kt`; no-argument tools omit `parameters`). Add `GeminiLiveSmokeTest` that returns immediately when the key is absent. **Done when:** replies are in the requested language, propose then confirm works across two turns, a confirm in the same turn is refused (check the feed), and the fall triggers SOS. Record the result in section 11.

#### P1-10 Yes/No shortcut (A14): DONE 2026-12-19
Result: works. 9 new tests (61 in all). On the real server a plain yes took 0.02 to 0.05 s against 2 to 4 s through Gemini; a question while a card waits still goes to Gemini. On the owner's phone, typing "haan" booked within 1 second of pressing Enter. The typed box now works end to end. Found and fixed: the on-screen keyboard hid the yes/no card, so the keyboard now closes on send. The original spec follows.
Goal: with a card waiting, a clear yes or no never calls the AI (saves 1.5 to 4 s).
- New `Answer.kt`: `enum class Answer { YES, NO, UNCLEAR }` and `fun interpretAnswer(text: String): Answer`, moved out of `OfflineAgent.kt` (same word lists, same rule that a trailing weak "na" is not a no when a yes word is present). Text containing both yes and strong-no words is `UNCLEAR`. `OfflineAgent.kt` calls it.
- New `Shortcut.kt`: `fun shortcutAnswer(conv: Conversation, text: String, lang: Lang, store: Store): AgentReply?`. If this conversation has an `awaiting` pending action and the answer is not `UNCLEAR`, increment `conv.turn`, confirm (`ConfirmBy.Voice(conv.id, conv.turn)`) or cancel, and return an `AgentReply` with `mode = "shortcut"` and the same texts the offline agent uses. Also append the user text and the reply to `conv.contents` (Gemini: `GContent("user"...)`, `GContent("model"...)`) and `conv.claude`, so later AI turns have the context. Otherwise return null.
- `App.kt` `/api/talk`: call `shortcutAnswer` first; only if null go to the agent.
- Tests `ShortcutTest.kt`: yes and no words in bn, hi, en (including "haan kar do na") use a fake agent that fails the test if called; an unclear sentence ("what is the fee?") returns null; no pending action returns null; a pending action of another conversation is ignored; history gets the two messages.
**Done when:** `./gradlew test` passes and, with the real Gemini key, saying "haan" after a card makes no Gemini request (add a request counter to the fake in the test; check the server log in the manual run).

#### P1-11 Pre-generated voice lines (A13) (1.5 h, needs ElevenLabs; do after P1-12's transport exists)
Goal: fixed phrases play from the phone with no network.
- `server-kt/src/main/resources/voice/lines.json`: list of `{key, en, hi, bn}`. Keys: `greeting_generic`, `booked`, `ordered`, `cancelled`, `could_not`, `sos_sent_generic` ("Help is on the way. I am calling your family."), `medicine_time`, `one_moment`, `simple_voice`, `server_down`. Reuse the wording in `ui/Strings.kt` without names.
- `GenerateVoice.kt` (a `main` function) plus a Gradle task `generateVoice` (`JavaExec`) that reads the file, calls the ElevenLabs transport from P1-12 and writes `android/app/src/main/res/raw/line_<key>_<lang>.mp3` (lowercase letters, digits, underscores only). It skips files that exist unless `--force`. About 30 files and a few thousand credits.
- Android `voice/Lines.kt`: `fun lineResourceName(key: String, lang: Lang): String` (pure) and `fun playLine(context, key, lang): Boolean` using `resources.getIdentifier(name, "raw", packageName)` and `MediaPlayer`; returns false if the file is missing.
- Commit the mp3 files so the app builds without a key.
**Done when:** `lineResourceName("booked", Lang.BN) == "line_booked_bn"` (JVM test), 30 files exist, and on the phone in airplane mode `playLine` is audible in each language.

#### P1-12 ElevenLabs TTS endpoint, cache and credit guard (A12, server) (2 h, needs ElevenLabs)
- `Voice.kt`: `fun interface TtsTransport { suspend fun synthesize(voiceId: String, modelId: String, text: String): ByteArray }`; `ElevenLabsTransport(apiKey)` posting JSON `{"text":..., "model_id":...}` to `https://api.elevenlabs.io/v1/text-to-speech/{voice_id}` with header `xi-api-key`, response body is `audio/mpeg`. `class VoiceService(transport: TtsTransport?, cacheDir: Path, voiceIds: Map<Lang,String>, modelId: String, creditBudget: Int)` with `suspend fun tts(text: String, lang: Lang): TtsResult` (`sealed class TtsResult { Audio(bytes, cacheHit); Unavailable(reason) }`) and `fun status(): VoiceStatus(elevenlabs: Boolean, creditsUsed: Int, creditBudget: Int, limited: Boolean)`.
- Cache file `data/tts-cache/<sha256(lang|voiceId|modelId|text)>.mp3`. Credits are charged only on a cache miss, estimated as the number of characters (an assumption; confirm against the owner's plan), saved in `data/voice-usage.json`. At 80% of the budget new misses return `Unavailable("credit guard")`, cached lines are still served.
- Env: `ELEVENLABS_API_KEY`, `ELEVENLABS_VOICE_BN`, `ELEVENLABS_VOICE_HI`, `ELEVENLABS_VOICE_EN`, `ELEVENLABS_MODEL` (default `eleven_multilingual_v2`; confirm the current model name in ElevenLabs docs), `ELEVENLABS_CREDIT_BUDGET` (default 100000).
- Routes in `App.kt` (`saathiModule` gets a `VoiceService`; `Main.kt` builds it from env; no key means a null transport): `GET /api/voice/status` returns the `VoiceStatus` JSON; `POST /api/voice/tts {"text","lang"}`: 400 if blank or over 500 characters, 503 `{"error": reason}` when unavailable, else 200 `audio/mpeg` with header `X-Saathi-Cache: hit|miss`.
- Tests `VoiceTest.kt` with a fake transport: miss then hit calls the transport once; credits counted once; guard blocks misses at 80% but serves hits; transport exception gives `Unavailable`; no key gives 503; blank text gives 400; status JSON.
**Done when:** tests pass and with a real key `curl -X POST localhost:8787/api/voice/tts -H "content-type: application/json" -d '{"text":"নমস্কার","lang":"bn"}' -o out.mp3` produces playable Bangla, and the second call returns `X-Saathi-Cache: hit`.

#### P1-13 Timing log and voice-mode switch (A19) (1 h, no key)
- Android `ui/Timing.kt`: `data class TurnTiming(val thinkMs: Long, val speakMs: Long, val totalMs: Long)`; `class TurnTimer(private val clock: () -> Long = System::currentTimeMillis)` with `speechEnded()`, `replyReceived()`, `audioStarted()`, `finish(): TurnTiming`; `object TimingLog` keeping the last 5.
- `enum class VoiceMode { AUTO, PHONE_ONLY, ELEVENLABS }` saved in `ServerSettings` (`voiceMode`). Settings screen: three buttons and a list of the last 5 timings ("think 2.1 s, speak start 0.4 s").
- Tests `TurnTimerTest` (fake clock) and log keeps only 5. **Done when:** after two turns on the phone Settings shows two rows.

#### P1-14 Telegram alerts and linking (D9, G10) (3 h, needs bot token)
- `Types.kt`: `Contact` gets `val telegramChatId: String? = null` (old JSON still loads). Linking replaces the contact in `db.contacts` with a copy.
- `Events.kt`: `sealed class SaathiEvent { SosRaised(alert), DoseSnoozed(medicine, time), OrderPlaced(order), AppointmentBooked(appointment) }`. `Store` gets `var onEvent: ((SaathiEvent) -> Unit)?`; `raiseSos`, `markDose` (snoozed), `confirmPending` call `store.emit(event)` after the state change; `emit` catches everything and never blocks.
- `Notify.kt`: `interface Notifier { suspend fun send(chatId: String, text: String, ackAlertId: String? = null) }`; `class NotificationHub(scope: CoroutineScope, store: Store, notifier: Notifier?, n8n: WebhookSender?)` subscribes to the store. SOS goes to every contact with a chat id, in `notifyOrder`, with a "Got it" button; the other events go to contacts with role `family`. English texts, for example "SOS from Kamala: {reason}. {first} is being called. Tap Got it if you are on it."
- `Telegram.kt`: `TelegramNotifier(token)` posts to `https://api.telegram.org/bot<token>/sendMessage` with `reply_markup.inline_keyboard [[{text:"Got it", callback_data:"ack:<alertId>"}]]`, 3 s request timeout, logs and swallows errors. `TelegramPoller(token, store, links, scope)` long-polls `getUpdates?timeout=25&offset=`: on `/start <code>` it redeems the code and sets the contact's `telegramChatId` and replies "Linked to Kamala's care circle"; on callback `ack:<alertId>` it adds the alert step "<name> acknowledged" and calls `answerCallbackQuery`. It needs no public address.
- `LinkCodes`: `create(contactId): String` (6 digits, 10 minutes, in memory) and `redeem(code): String?`. Route `POST /api/contacts/{id}/link-code` returns `{code, botLink: "https://t.me/<TELEGRAM_BOT_USERNAME>?start=<code>", expiresInSec}`. Dashboard: in Care circle show "Telegram: linked / not linked" and a "Get link code" form that posts to `/family/contacts/{id}/link-code` and shows the code and link.
- Add test dependency `io.ktor:ktor-client-mock` for `TelegramTest` (JSON body shape of sendMessage). `NotifyTest` with a fake `Notifier`: SOS sends to chat ids in order and skips contacts without one; a throwing notifier does not break `raiseSos` or the `/api/sos` response; code redeem works once, expires, wrong code fails; ack adds the step.
**Done when:** with a real bot, Arjun's Telegram is linked from the dashboard, a phone SOS produces a message with a button within seconds, tapping it shows "acknowledged" on the dashboard timeline, and `/api/sos` latency is unchanged with the bot token removed.

#### P1-15 n8n event sender (1 h, needs webhook URL)
`WebhookSender(url, http)` posts `{"event":"sos_raised|dose_snoozed|order_placed|appointment_booked","at":ISO,"elder":"Kamala Roy","data":{...}}` for the same events, 3 s timeout, never throws, wired in `NotificationHub`. Env `N8N_WEBHOOK_URL`. Test with the mock engine. **Done when:** a test SOS creates one execution in n8n.

#### P1-16 Phone voice ladder and ElevenLabs playback (A10 tier 2 to tier 1, A12 client) (2 h, after P1-12)
- `data/Models.kt`: `VoiceStatus(elevenlabs: Boolean = false, creditsUsed: Int = 0, creditBudget: Int = 0, limited: Boolean = false)`. `data/Api.kt`: `suspend fun voiceStatus(): VoiceStatus` and `suspend fun tts(text: String, lang: Lang): ByteArray` (throws on non-200).
- `voice/VoiceTier.kt` (pure): `enum class Tier { ELEVEN, PHONE }`; `class VoiceLadder(private val mode: VoiceMode) { fun pick(status: VoiceStatus?): Tier; fun reportFailure(); val steppedDown: Boolean }`. Rules: `PHONE_ONLY` always PHONE; otherwise ELEVEN only if `status?.elevenlabs == true && !status.limited` and no failure yet in this conversation; after a failure it stays PHONE for the rest of the conversation (only steps down, never back up).
- `voice/ElevenPlayer.kt`: writes the bytes to a cache file and plays them with `MediaPlayer`, suspends until finished, 8 s timeout, releases the player.
- `TalkScreen.say()`: ask the ladder; ELEVEN tries `api.tts` then play, any exception calls `reportFailure()` and speaks with the phone voice; the first step-down speaks "Using simple voice" (new string `S.SIMPLE_VOICE`, three languages) with the phone voice.
- Tests `VoiceLadderTest` (all rules). **Done when:** on the phone with a key replies are in the ElevenLabs voice; stopping the server or toggling airplane mode falls to the phone voice with the one-line notice; `PHONE_ONLY` never touches the network for speech.

#### P1-17 Read-back (A11) (1 h, no key)
- Android `ui/Spoken.kt` (pure): `fun buildSpokenReply(transcript: String?, reply: String, actions: List<ClientAction>, lang: Lang): String`. If `transcript != null` (it came from speech, not typing) and `actions` contain `confirm`, `call` or `sos`, return `"<You said>: “<transcript>”. <reply>"`, else `reply`. New string `S.YOU_SAID` ("You said", "आपने कहा", "আপনি বলেছেন"). The chat bubble still shows only `reply`; the echo is spoken only.
- Server: add rule 9 to `SYSTEM_PROMPT` in `Prompt.kt`: when she speaks a medicine, doctor or person name that is not an exact match, repeat it back and ask "is that right?" before using it in a propose tool. Test that the prompt contains the rule.
- Tests `SpokenTest`: typed gives no echo; speech with a confirm card gives the echo; speech with a plain answer gives none. **Done when:** on the phone, speaking a doctor request first says what it heard, then the proposal.

#### P1-18 "One moment" filler (A15) (0.5 h)
In `TalkScreen.send()` start a job that waits 1500 ms and then plays the `one_moment` line (P1-11) or, if it is missing, speaks `S.ONE_MOMENT` with the phone voice. Cancel the job the moment the reply arrives, stop any filler audio before the reply is spoken, never play it for the typed shortcut replies. Put the delay logic in a small testable class `FillerTimer(delayMs, action)`; test with a short delay (replied early: never fires; replied late: fires once). **Done when:** with the server slowed, the line plays once after 1.5 s and never overlaps the answer.

#### P1-19 Real test phone numbers (0.5 h)
`seedDb(now: Instant, env: Map<String, String> = emptyMap())` overrides the contact numbers from `SAATHI_FAMILY_PHONE`, `SAATHI_NEIGHBOUR_PHONE`, `SAATHI_RESPONDER_PHONE`; `Main.kt` passes the env; test that the override applies and that without it the fake numbers stay. Document that `data/db.json` must be deleted to re-seed. Reason: SOS dials the first contact, and the demo numbers are fake.

#### P1-25 Live voice: real-time talk with Gemini Live (built; owner tests it)
This is the "Tier 3" voice of section 2A, pulled forward by the owner. One module, kept apart from the rest so a failure here never spreads.
- **Design call:** the phone does NOT talk to Google. It streams microphone audio to our server (`/api/live`, a WebSocket) and the server relays to Gemini Live. Reasons: the Gemini key stays on the server (Google says a direct phone connection needs short-lived tokens), the existing 12 tools, the yes-in-a-later-turn safety gate and the per-user data are reused, and login protects it like every other call.
- **Model:** `gemini-3.8-live` (Google's recommendation for low-latency voice agents; it is on the owner's key). Change with `GEMINI_LIVE_MODEL` if it is retired (the key also lists `gemini-4-live`, `gemini-3.1-flash-live-preview`, `gemini-2.5-flash-native-audio-latest`). Voice `Kore` (`GEMINI_LIVE_VOICE`). Speech in and out and the transcripts all come from Gemini Live, so no ElevenLabs is needed for this path.
- **Server files (`server-kt/.../live/`):** `LiveProtocol.kt` (Gemini message shapes, pure), `LiveSession.kt` (the brain of one call: audio and tool calls in and out, no sockets), `LiveRoute.kt` (the sockets, idle timeout, error handling). Started from `Main.kt` inside a try/catch. Off with `SAATHI_LIVE=off` or when no Gemini key is set. Tests: `LiveTest.kt` (message building and parsing, the tool gate in a live call, unknown tool, idle time).
- **Phone files (`app/.../live/` and `ui/LiveScreen.kt`):** `LiveAudio.kt` (microphone 16 kHz and speaker 24 kHz, echo cancelling where the phone has it), `LiveController.kt` (the WebSocket and the call state), `LiveScreen.kt`. Home has a "Live talk (new)" button; the normal Talk screen is untouched and is offered when live talk fails.
- **How it controls the app:** Saathi calls the same tools as the typed assistant (doctors, booking, medicines, orders, calling, SOS, check-in, message family). A booking or order still shows the yes/no card and needs her yes in a later turn. Calls and SOS make the phone dial. The server sends "changed" so the app reloads its data.
- **Limits and cautions:** a Gemini audio session lasts at most 15 minutes (the screen shows "Start again"); a call that stays silent for 90 s ends itself (`SAATHI_LIVE_IDLE_SECONDS`); every minute of a call uses Gemini credit, so End the call when done; on a phone without echo cancelling the microphone is muted while Saathi speaks (so barge-in is weaker there); use headphones for the first test. Bangla quality of this model is **untested** (do the 15-minute Bangla test). The instant yes/no shortcut is not used here (the model hears "yes" itself).
- **Done when:** on a real phone she can say "I need a doctor for knee pain", Saathi proposes a slot, the card appears, she says "yes", and the booking is made; interrupting Saathi mid-sentence works; End call stops the audio.

#### P1-29 Three languages, saved with the account (built; owner tests it)
- **Where the language lives:** on the account (`elder.language` and `settings.language` in her saved data, on the server) and on the phone. `POST /api/settings/language {"lang": "en|hi|bn"}` saves it; `/api/talk` and the live-talk connection also save the language they are called with, so the account always remembers the last one used (`rememberLanguage`, `Phrases.kt`).
- **Phone:** the language can be chosen on the Welcome page, on the dashboard (three words under the greeting), inside Live talk, and in Settings. On sign-in: a phone with no choice of its own takes the account's language; a phone where a language was chosen saves it to the account. So it follows her to a new phone, and live talk always starts in it. Choosing a language during a live call ends the call and starts a new one in that language.
- **Text the server writes now follows the language:** the yes card for a booking, an order and a prescription scan (`bookingSummary`, `orderSummary`, `summaryOf`); `ToolCtx` carries the language. With no language given the text is English, as before.
- **Phone text:** scan error messages are now in all three languages.
- **Still English:** Settings (for the family member), sign-in error messages, live-talk connection messages, and the Telegram alerts to the family.
- **Default:** Bangla until a choice is made (the Welcome page asks first). Change `Lang.from` in `data/Models.kt` for another default.

#### P1-28 Family alerts (built; owner tests it)
Server-only module in `server-kt/.../notify/`; the rest of the server only calls `AlertHub.emit(store, event)`, so with the module off nothing changes.
- **Telegram without n8n:** the server calls Telegram's bot service directly. A family member taps the link from `POST /api/telegram/link` (a 6-character code, valid 15 minutes, single use), which sends `/start CODE` to our bot; the server's long-polling listener links that chat to the person. `/stop` unlinks. Links are kept in their own file (`data/telegram-links.json`) behind a `LinkStore` interface so the database owner can move them into the database later.
- **What the family is told (plain English):** SOS, a missed dose, pills running low (about 5 days left; once a day per medicine), an appointment booked, an order placed. Optional copy to an n8n webhook (`N8N_WEBHOOK_URL`).
- **Missed-dose watch:** every 30 s (5 s in demo) it looks at each person's doses; one that is `SAATHI_MISSED_SECONDS` late (default 900) and not taken is told once and added to the family page feed; "later" restarts the wait; doses already overdue when the server starts are not announced.
- **Pill count:** `Medicine.pills` (optional). A scan with a duration sets it (days x times a day); each dose taken lowers it and recomputes days left; `POST /api/medicines/{id}/stock {"pills": n}` sets it after a refill. This is the one change in a shared file: `Types.kt` (one field with a default), `Tools.kt` (hooks in `raiseSos`, `markDose`, `confirmPending`), `Auth.kt` (`UserStores.all()`), `Main.kt` (start the module).
- **Demo mode (`SAATHI_DEMO=true`):** waits shrink to 30 s and `POST /api/demo/dose {"minutes": 1}` adds a tablet due in about a minute, so it rings and can be missed on cue. Do not leave demo mode on for real use.
- **3-minute demo:** Welcome and Google sign-in; scan a prescription and confirm; the dashboard shows the next dose; press the demo button, let the alarm ring and ignore it, and the family's Telegram shows "has not taken"; Live talk books a doctor; hold SOS and Telegram and the family page both update.
- **Not done here:** the full-screen ringing screen with big Taken and Later buttons (phone UI, for the UI coworker); the basic-details form and its server save (UI and database coworkers); family messages are English only.

#### P1-27 App redesign (built; owner approved the mockups)
Same palette, new layout. PR #2's light "linen" pages, side menu, fake OTP login, local-only Medical ID, Privacy and Accessibility pages were removed (they stay in git history, commit 67e0d83). Flow: **Welcome** (doctor photo, one line, Continue, language) -> **Sign in or sign up** (Google through Firebase only) -> **Dashboard** for the signed-in user. Signed-in users skip Welcome; sign-out returns to it; a build with no `google-services.json` goes straight to the dashboard so it can still be tried. Design rules: green voice ring as the one memorable element; rows and thin lines instead of cards; pills only for buttons; amber only for SOS and "check this"; line icons, no emoji; nothing below 14 sp; tap targets 56 to 64 dp; ring breathes only with animations on. Text for the new screens is in English, Hindi and Bangla (`Strings.kt`; needs a native speaker's review); Settings is English for the family member. A new user's dashboard shows their Google name (server `personalise`). Database use is unchanged: Firebase Auth plus one small saved record per user.
- **To finish:** put the doctor photo at `res/drawable-nodpi/welcome_doctor.jpg`; add `atkinson_regular.ttf` and `atkinson_bold.ttf` and point `SaathiFont` in `Theme.kt` at them (the phone font is used until then).

#### P1-32 Merge of AhirGh's work (PR #3) and the decisions taken
AhirGh (teammate) added: **Prescription form** (`ui/PrescriptionFormScreen.kt`, `POST /api/prescription/save`: type or edit a prescription, per-medicine confidence, "please verify" gate for medium/low confidence), **Health checkup readings** (`ui/HealthMetricsScreen.kt`, `metrics/MetricsModule.kt`: BP, sugar, heart rate, SpO2, weight, temperature, HbA1c, typed or read from a lab report: `POST /api/metrics/scan` and `/save`), **medicine history** (`MedicineHistory.kt`: every medicine ever prescribed, scanned or taken, for quick re-add), **discipline stats** (`Stats.kt`: adherence percentage, weekly trends), a richer `/family` dashboard, scan confidence fields, and `POST /api/settings` (language, speak slower, voice mode, read-back, address style).
Decisions (owner, 2026-12-20): (1) **keep his prescription form and confidence model**; (2) **keep his `/api/settings`**. Done: our `/api/settings/language` route is removed and the phone uses his `/api/settings` (an unknown language now gets a 400); the form save now sets a **pill count** (days x doses a day, restarted on a re-save), so the low-stock and refill alerts work for medicines typed in the form. His rule stays: saving an existing medicine **updates** its times (ours used to skip duplicates; the scan yes card still skips them).
Still to do after the merge: (a) voice tools for his features (log a reading, open the form), (b) a Telegram alert for a dangerous reading, (c) check how his adherence percentage treats "Later" under the new ring-again rule, (d) decide whether the Home screen can hold his two extra buttons (elder-first: four or five big actions), (e) offline: he caches the last state and re-plans alarms at start-up, the ringing alarm (P1-31) has its own offline queue; test that nothing rings twice.

#### P1-30 Phone control by voice (both batches built, not yet tried on a phone)
The owner's elder asked for Gemini-like control of the phone. Live talk only (the typed screen does not list these tools). Flow: Gemini calls a device tool -> server `device/DeviceTools.kt` checks and sends `ClientAction.Device(command, arg)` -> phone `device/DeviceControl.kt` does it; a failure is sent back to Saathi as a note so she tells the elder instead of pretending.
- **Batch 1 (built):** `open_app`, `set_torch`, `open_camera`, `call_saved_contact`, `call_number`.
- **Safety:** `call_number` is two steps (read the digits back, call only after her yes in a LATER turn; the server enforces it per conversation, once only). `*` and `#` are refused (dial-code tricks). 3-digit emergency numbers (100, 101, 102, 108, 112) dial at once. Two contacts that fit a name are never guessed (Saathi asks which). The phone re-checks the number before dialling.
- **Files:** server `device/DeviceTools.kt`, test `device/DeviceToolsTest.kt` (17); phone `device/Matchers.kt` (app and contact matching, pure Kotlin), `device/DeviceControl.kt`, test `DeviceMatchersTest.kt` (18). Small hooks: `Types.kt` (ClientAction.Device), `LiveSession.kt` (try device tools first), `LiveRoute.kt` (tool list and prompt), `Models.kt`, `LiveScreen.kt`, manifest (READ_CONTACTS and the app-list query), `MainActivity.kt` (permission prompt).
- **Limits:** works only while the live screen is open (Android blocks launching apps from the background). It cannot tap inside other apps. Wi-Fi, Bluetooth and mobile data cannot be switched by an app.
- **Batch 2 (built):** `set_volume` (up, down, max; changes the call stream and the music stream), `set_alarm` (phone clock app, 24-hour HH:MM, silent, needs SET_ALARM), `set_timer` (1 to 720 minutes), `send_whatsapp` (opens the chat with her words typed in via wa.me; **she taps Send herself, Saathi never sends**; care-circle numbers come from the server, others from her phone book; a 10-digit number gets 91 in front), `open_notification_bar` (notifications or quick settings, through `access/PhoneAccessService.kt`, an Accessibility service that listens to no events and reads no screen; if it is off, the Accessibility settings page opens for the family and Saathi tells her).
- **Tests:** server `DeviceToolsTest` 25, phone `DeviceMatchersTest` 23.
- **Not possible for an app:** Wi-Fi, Bluetooth, mobile data switches (Android blocks them); tapping inside other apps.
- **Done when:** on the phone, "open YouTube", "torch on", "open the camera", "call <a saved contact>" and "call 9830012345" (with the read-back and her yes) all work, and "open Snapchat" gets a kind "not on this phone"; "volume up", "alarm at 6:30", "timer 10 minutes", "WhatsApp Arjun I am fine" (opens with the text typed in, nothing sent), and "open the notification bar" (after the family switches the Accessibility service on) all work.

#### P1-26 Prescription scan and live-voice upgrades (built; owner tests it)
Owner's test of live talk: "very useful". Feedback turned into these changes.
- **Live upgrades:** (1) What is said is **saved** (`voiceLog` in the Db, last 300 lines, newest first; `GET /api/voicelog`). (2) **Noise filter** on the phone (`NoiseGate`): learns the room's noise, sends only clear speech (plus 120 ms before and 0.6 s after), and after 1 s of quiet tells Gemini the turn ended (`audioStreamEnd`). It judges loudness only, so it cannot tell WHO is speaking: a loud second voice next to the phone still gets through. Toggle on the Live screen. (3) Gemini is told to **ignore quiet background voices** (`startOfSpeechSensitivity LOW`, `endOfSpeechSensitivity LOW`) and the rulebook says to answer only what is meant for it. (4) **Token saving:** quiet time is no longer sent; idle calls end after 60 s (was 90); buttons and the typed yes/no shortcut still bypass the AI. (5) Three more voice tools (now 15): `open_prescription_scan` (opens the camera screen), `snooze_medicine`, `cancel_appointment`.
- **Scan flow:** Home "Scan a prescription" (or say it in live talk) -> take or pick a photo (resized to 1600 px, jpeg) -> `POST /api/prescription/scan` -> Gemini reads it as structured JSON (`SCAN_PROMPT`, `SCAN_SCHEMA`; times converted from "1-0-1" and similar to HH:MM) -> the server cleans it (`parseScan`: real times only, names required, 12 medicines at most) -> a record is kept (`prescriptions` in the Db) and a yes/no card "Add N medicines" is made (`AddMedicinesAction`) -> on yes the medicines are added (duplicates by name and dose are skipped) and the app's alarms are re-planned. Nothing is added without a yes; low-confidence readings are flagged "please check".
- **Why Gemini vision (not a separate OCR tool):** reads handwriting and Bangla/Hindi/English in one step and returns structure; on-device OCR (ML Kit) reads only printed text and would still need a second step to find medicines and times. Cost: one image request per scan. Model: `GEMINI_OCR_MODEL`, else `GEMINI_MODEL`.
- **Files:** server `ocr/PrescriptionScan.kt`, `ocr/OcrRoute.kt`; phone `ocr/ImageUtil.kt`, `ui/ScanScreen.kt`, FileProvider in the manifest. Tests: `ocr/ScanTest.kt`, `live/LiveExtraTest.kt`, app `NoiseGateTest.kt` (written, not run).
- **Limits:** a misread name or time is possible: she or family must compare the card with the paper; medicines added this way have no pharmacy product (they cannot be re-ordered by voice yet); the scan screen is English; a photo is sent to Google for reading.

#### P1-24 Google sign-in and per-user data (built; owner tests it)
The owner chose Firebase for login and database. The Google account's **Firebase user id (`uid`)** is the key of all that person's data. Not the email address, which can change.
- **Server:** `SAATHI_REQUIRE_LOGIN=true` makes every `/api/*` call need `Authorization: Bearer <Firebase ID token>`; `Auth.kt` checks it with `firebase-admin` (`verifyIdToken`). Public: `GET /api/auth/config` (`{"loginRequired": true|false}`). `GET /api/me` returns the uid and email. Each uid gets its own `Store`: Firestore document `elders/{uid}` (or `data/users/{uid}.json` when `SAATHI_STORE=json`). A brand-new user starts with the demo data (Kamala, fake contacts). Conversations are keyed by owner so one user cannot reach another's chat. Default is login OFF (nothing changes for the old demo).
- **App:** `auth/Auth.kt` (Credential Manager + Firebase Auth), `ui/LoginScreen.kt`. The app sends the token on every call; a 401 shows the sign-in screen; Settings shows the account and a Sign out button. `android/app/google-services.json` is applied only if the file exists, so the app still builds without it (and says login is not set up).
- **Family web page `/family`:** still has NO login. With login on it shows the shared demo elder, or the user named in `SAATHI_FAMILY_UID` (find the uid with `GET /api/me`). A web login for the family is a later task.
- **Limits:** one document per user, not collections (fast to build; split before the data nears 1 MiB); no family-member sharing yet (several Google accounts on one elder); the sign-in screen is English only; elders without a Gmail need the family member to sign in once on her phone.
- **Owner steps:** Firebase console: Authentication > Sign-in method > turn on Google. Project settings > Add Android app, package `app.saathi.elder`, with the debug SHA-1 (`keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android -keypass android`). Download `google-services.json` into `android/app/`. In `server-kt/.env` set `SAATHI_REQUIRE_LOGIN=true`.
- **Done when:** the phone shows the sign-in screen, Google sign-in works, and two different Google accounts see separate data. Compiled by Claude; **no test was run** and nothing was tried on a phone or against real Firebase (the owner tests).

#### P1-23 Firestore database (built; owner checks it live)
Pulled forward from Phase 3 by the owner. The `Store` keeps the live copy in memory and hands every change to a `DbStorage`: `JsonFileStorage` (`data/db.json`, the default) or `FirestoreStorage` (one document `elders/{SAATHI_ELDER_ID}` holding `{schema, updatedAt, data}`; `data` has the same shape as the JSON file). Choice by `SAATHI_STORE`: empty/auto = Firestore only if the key file exists, `json` = always the local file, `firestore` = Firestore or stop with a clear message.
- **Safety rules built in:** a document that cannot be read stops the server (it never seeds over data it could not read); a document from a newer schema is refused; writes run on a background thread (a request and SOS never wait for the network), only the newest state is written, a failed write is kept and retried every 5 s; `/api/reset` is **off** when the data is in Firestore unless `SAATHI_ALLOW_RESET=true`; the server flushes pending writes on shutdown.
- **Limits:** one document is at most 1 MiB (the server logs a warning at 800 KB; `feed`, `doseLogs` and `checkins` grow, so trim old entries or split into collections before real use); ONE server instance only (a second one would overwrite the first); no login yet, so the API is open to anyone who can reach it.
- **Netty clash fixed:** `firebase-admin` pulled Netty 4.2 next to Ktor's 4.1, which made the real web server close every connection ("empty reply"). `build.gradle.kts` now pins all Netty to 4.1.116 and `NettyEngineTest` starts the real server so a clash fails the build. Dependency listing shows only 4.1.116; the full test suite and the real-server smoke test were **not re-run after the pin** (the owner is testing).
- **Owner steps:** create the Firebase project, create Firestore in Mumbai (`asia-south1`), generate a service-account key and save it as `server-kt/firebase-service-account.json` (git-ignored), set `FIREBASE_PROJECT_ID` in `.env`. Never paste the key in chat or commit it; if it leaks, delete it in the console and make a new one.
- **Done when:** server log says `store: firestore project=... doc=elders/elder_kamala`; a change made on the phone appears in the Firestore console; restarting the server keeps the data.

#### P1-20 On-device verification (2 h)
Run on the real phone and write results into section 11. Add `SAATHI_TEST_DOSE_IN_MINUTES` (seed adds a medicine "Test tablet" due in N minutes) to make the alarm testable.
| Check | Expected |
|---|---|
| Mic, English / Hindi / Bangla sentence | text appears and the server replies; note what fails |
| Phone voice in each language | audible; if a voice is missing, the on-screen text still shows and nothing crashes |
| Typed box | Send reaches the server (not yet confirmed: an earlier adb test did not send) |
| Alarm with the app swiped away and the screen locked | rings, vibrates, tap opens the app |
| Reboot the phone | alarm still scheduled (`adb shell dumpsys alarm` shows `app.saathi.elder`) |
| Samsung battery: Unrestricted for Saathi | alarm still rings after the screen is off 30 minutes |
| Server stopped | home shows the "cannot reach" state and nothing crashes |
| SOS (after P1-19) | dials the test number, dashboard turns amber, Telegram message arrives |
Fix what fails. **Done when:** every row passes or is written up as a known issue.

#### P1-21 Docs and demo rehearsal (1 h)
Update README and section 11; rehearse the demo script below twice with a timer and write the times and any hiccups into section 11.

#### P1-22 Latency: fewer model calls (2 h, no key)
**Measured baseline** (2026-12-19, `gemini-3.5-flash-lite`, logged by `GeminiAgent.kt`): each model call takes about 0.8 to 1.8 s, but one request makes several in a row.
| Request | Model calls | Total |
|---|---|---|
| "my knee hurts, I want a doctor" (get_today, find_doctors, propose_appointment) | 3 | 4.3 s |
| "order my blood pressure tablets" (get_today, search_medicines, propose_medicine_order) | 4 | 4.0 s |
| "what medicines do I take today?" (get_today) | 2 | 2.2 s |
| "good morning, how are you?" | 1 | 1.1 s |
Thinking is not the cause (0 thinking tokens) and the prompt is small (665 tokens). The free tier also returns HTTP 429 on some calls, which drops that turn to keyword mode.
**Changes:**
1. `contextBlock(store, now)` in `Prompt.kt`: a short text added to the system instruction every turn with today's medicines and doses, upcoming appointments, waiting actions, the care circle, each doctor with the next 3 free slots, and the product catalogue (ids, names, prices, which are her own). Tell the model the data is current, so it calls `propose_*` directly instead of `get_today`, `find_doctors`, `search_medicines`.
2. Skip the last model call after a proposal: when a turn's tool calls are only `propose_*` and succeeded, answer with a server-built line in her language from the existing offline `PROPOSE_DOCTOR` and `PROPOSE_ORDER` texts, plus the card. One model call fewer.
3. Prompt: at most two short sentences per reply (less to speak, so it also feels faster).
4. Keep `logTurn()` and show the numbers in Settings with P1-13.
**Tests:** `ContextBlockTest` (contains medicines, doctors with slots, products); `GeminiAgentTest`: a propose-only turn makes exactly one model call and returns the card with the doctor name in her language; confirm-gate tests unchanged.
**Targets:** doctor request from 4.3 s to about 2 s or less; order from 4.0 s to about 2 s; medicines question from 2.2 s to about 1.1 s (the data is in the prompt, so one call). **Done when:** the logged call counts match the targets on the real server and the phone feels faster.

#### Build order and time
Order: P1-9 (done), P1-10 (done), P1-22, P1-19 (no ElevenLabs needed) -> P1-12 -> P1-16, P1-11 -> P1-17, P1-18, P1-13 -> P1-14, P1-15 (server only, can run in parallel with the Android voice work) -> P1-20 -> P1-21.
Estimates: 1 + 1.5 + 2 (P1-22) + 0.5 + 2 + 2 + 1.5 + 1 + 0.5 + 1 + 3 + 1 + 2 + 1 = **20 h, against a 15 h budget**; P1-9 and P1-10 (2.5 h) are already done. If short on time, drop in this order: P1-15, P1-13, P1-11. The two-hour demo cut (section 2A) is P1-9, P1-10, P1-17, P1-18, P1-12 and P1-16.

#### Phase 1 acceptance: the 3-minute demo script
1. Open the app (Bangla): next medicine, call family, SOS visible.
2. Say "আমার হাঁটুতে ব্যথা, ডাক্তার দেখাতে চাই": Saathi says what it heard, proposes Dr. Mukherjee, the card appears; say "হ্যাঁ": it books instantly (no AI wait). The dashboard and Telegram show the booking.
3. "Order my BP tablets": card, yes, order; Telegram message.
4. A test medicine alarm rings with the app closed; tap Taken.
5. Hold SOS: the phone dials, the dashboard turns amber, Telegram shows an alert with "Got it"; tap it and the dashboard timeline records it.
6. Cut the internet: Saathi says it is using simple voice and still answers.
Phase 1 is done when P1-9 to P1-20 pass their "done when" checks and this script runs twice without help.

#### Phase 1 worst cases
| Risk | Mitigation |
|---|---|
| Gemini rejects the tool schema or the model name | P1-9 first; the exception text shows Google's error; fall back to offline mode |
| ElevenLabs credits run out | cache, 80% guard, pre-generated lines, phone voice fallback |
| Telegram bot token wrong or a person never pressed Start | link test message on linking; the direct phone call to the first contact still works |
| A real person is called by mistake | P1-19 test numbers before any SOS test |
| Alarm does not ring on Samsung | P1-20 battery setting, `setAlarmClock` already used, boot receiver |
| The build runs out of memory | `--no-daemon`, close apps, one build at a time |
| Random taps from `adb monkey` change data | never use monkey; `POST /api/reset` restores the demo data |

### Phase 2 (hours 15 to 30): "Trust and depth"
A16 Scribe fallback, A17 Gemini Live (only after the Bangla test passes), A18 family cloned voice, B4 alarm screen, B5 snooze rule, B6 prescription photo, C3 reminders, D2 location, D6 missed-check-in alert, D7 push (FCM), E2 scheduled check-in, E3 mood pattern, F3 link code, F5 family adds items, G5 battery onboarding, A7 interrupt.

### Phase 3 (hours 30 to 40): "Judge polish and scale"
G3/G4 consent and privacy, G2 Supabase, D5 fall detection, E4 loneliness mode, F4 weekly report, C5 coordinator process, demo script and fallbacks, cheap-phone testing, G6 demo metrics.

## 5. What to build vs. use a library (use plugins; write less)

| Need | Use | Write yourself |
|---|---|---|
| UI | Jetpack Compose, Material 3 (screen switching is a simple state in `AppViewModel`; add Navigation-Compose only if screens multiply) | Saathi theme and the 5 elder components |
| HTTP/JSON | OkHttp + kotlinx.serialization | thin `Api.kt` |
| Speech in/out | Android `SpeechRecognizer`, `TextToSpeech` (on-device, free) | `Speech.kt` wrapper; Sarvam cloud STT/TTS later for Bangla quality |
| Alarms | `AlarmManager.setAlarmClock` (no exact-alarm permission) | scheduler + boot receiver |
| Location | `play-services-location` | one call |
| Push | Firebase Cloud Messaging | register token with server |
| Prescription OCR | Gemini vision (same API key) | prompt + confirm UI |
| DB/auth/realtime | Supabase | schema + RLS rules |
| Server | Hono, Zod | tools and safety logic (the product) |

## 6. Judge's view: what to show and prove

Judging themes found in healthtech/elder-care hackathon rubrics (impact, feasibility, safety/privacy, viable business, working demo over slides):

1. **Real problem, real user**: elders living alone; cost model shows 499/999/2499 plans and 4.4x lifetime value to acquisition cost.
2. **Working demo, not slides**: 3 minute script: (a) "my knee hurts, book a doctor" in Bangla -> yes card -> appears on family dashboard live; (b) order BP tablets; (c) alarm rings; (d) hold SOS -> family dashboard turns amber with timeline.
3. **Safety by design**: yes-before-spend gate, SOS independent of AI, no medical advice, fallback when AI is down. Say this out loud.
4. **Privacy**: consent in her language, store notes not recordings, DPDP duties start about May 2027, data region India.
5. **Local fit**: Bangla/Hindi, cheap phones, cash on delivery, neighbour in the care circle.
6. **Honest limits**: demo doctors/pharmacy are fake; real booking is a coordinator's job. Judges trust honesty.
7. **Business**: coordinator ground-work is the paid layer; software is the funnel.

## 7. Worst-case register (what goes wrong, and the fix)

| # | Worst case | Likelihood | Mitigation |
|---|---|---|---|
| 1 | AI books/orders something she did not agree to | High impact | confirm gate on server; same-turn confirm refused; button confirm only after card shown |
| 2 | AI invents a doctor/medicine | Medium | tools return only data from store; prompt rule 4 |
| 3 | AI gives medical advice | Medium | prompt rule 3; no tool for it; refusal fallback line |
| 4 | Gemini/Claude down, key missing, rate-limited | High (demo) | adapter falls back to offline agent each turn |
| 5 | Speech recognizer lacks Bangla on the phone | High | typed box; `RecognizerIntent` language check; Sarvam STT later |
| 6 | Alarm does not ring (Doze, OEM battery killers) | High | setAlarmClock; boot receiver; battery onboarding G5; family sees missed dose |
| 7 | SOS server call fails | Medium | dial first contact anyway; retry queue |
| 8 | Wrong person called | Low | call list fixed by notifyOrder; show name on screen |
| 9 | Laptop server unreachable from phone | High (demo) | same Wi-Fi, firewall rule for port 8787, or host on Render; Settings test button |
| 10 | Handwritten prescription misread ("1-0-1" as "1-1-1") | High | family confirms every line; unclear fields flagged; never auto-schedule |
| 11 | Elder stuck in voice loop | Medium | big Home and typed box always visible; no auto re-listen after 2 empty tries |
| 12 | Privacy breach of health data | High impact | HTTPS in prod, auth, RLS, no audio stored, consent |
| 13 | Time zone bug (IST) | Medium | all schedule logic uses Asia/Kolkata; covered by tests |
| 14 | Build machine low on RAM (1 GB free seen) | High | close Chrome; build with `--no-daemon`, `org.gradle.jvmargs=-Xmx1g`; test on a real phone not the emulator |
| 15 | SMS blocked (DLT) | Certain | not used in MVP; push + dashboard + call |
| 16 | ElevenLabs credits run out mid-demo | Medium | credit guard at 80%; pre-generated files; automatic fall to phone voice; cache every sentence |
| 17 | ElevenLabs/Gemini unreachable (bad Wi-Fi, key wrong) | High (demo) | fall-down ladder; Tier 1 always works; rehearse airplane-mode |
| 18 | Gemini Live mishears Bangla or ignores the confirm rule | Medium | 15-minute test first; tool calls only via our server gate; read-back rule; switch Live off |
| 19 | Voice changes mid-conversation and confuses her | Low | only step down, never up, within a conversation |
| 20 | **Server API has no login**: anyone who can reach it can read data or raise SOS | High once exposed | add an API token before any tunnel or public host; keep to LAN until then |
| 21 | Cloned family voice used without consent, or sounds like a scam call | Medium | only with that person's recorded consent; label the reminder; keep a "read normally" option |
| 22 | Recording her voice for Scribe leaks health talk | High impact | do not store audio; send over HTTPS; tell her in her language; consent screen (G3) |
| 23 | A family member has no Telegram or never pressed Start, so alerts never arrive | High | link step in family setup; test message on linking; email fallback; direct call remains |
| 24 | Telegram is less used than WhatsApp, so judges or families ask about it | Medium | say so honestly; WhatsApp is G9 after Meta verification; the `Notifier` channel adapter makes it a small change |
| 25 | Telegram bot token leaks (committed or pasted) | High | token only in `server-kt/.env` / n8n credentials; rotate via BotFather if exposed |

## 8. Server API contract (exists; the Kotlin app consumes this)

Base URL emulator `http://10.0.2.2:8787`. All JSON.
- `GET /api/state` -> `{mode, today, now, elder{name,age,language,area,city}, contacts[{id,name,relation,phone,role,notifyOrder}], medicinesToday[{id,name,purpose,dose,times[],instructions,stockDays,doses[{time,status: taken|snoozed|due|upcoming}]}], appointments[{id,doctorName,specialty,clinic,time}], orders[], feed[], alerts[], checkins[], pending[]}`
- `POST /api/talk {text, lang: en|hi|bn, conversationId?}` -> `{conversationId, reply, actions[], mode}` (`mode` is `gemini`, `claude`, `offline` or `shortcut`). Actions: `{type:"call",name,phone}`, `{type:"confirm",pending:{id,kind:"book_appointment"|"order_medicines",summary,payload}}`, `{type:"sos",alertId}`, `{type:"done",text}`.
- `POST /api/actions/:id/confirm` / `/cancel` (the card buttons)
- `POST /api/medicines/:id/taken` and `/later` body `{time:"HH:MM"}`
- `POST /api/sos {reason}` -> `{alert, contacts sorted by notifyOrder}`
- `POST /api/alerts/:id/resolve`, `POST /api/reset` (demo data)

## 9. Safety rules (copy into every prompt and review)

1. Propose, then wait for her yes in a later turn, then confirm.
2. Emergency words trigger `send_sos` immediately, no questions.
3. No diagnosis, no dose changes, no new prescription medicines.
4. Only tool data; never invent.
5. Short sentences, her language, no markdown/emoji (it is read aloud).
6. If unsure or refused: offer to call family.

## 10. Test plan

- Server: `cd server-kt && ./gradlew test --no-daemon` (kotlin.test, 61 tests). Add tests with each new tool/adapter; use fakes, never real APIs.
- Kotlin: JVM unit tests for JSON parsing and alarm time maths (`./gradlew testDebugUnitTest`); manual device checklist: Bangla recognition, alarm with app closed, reboot re-arm, SOS hold/cancel, airplane-mode SOS (still dials).
- Demo rehearsal checklist: reset data, airplane-mode fallback, offline agent path, family dashboard open on a second screen.

## 11. Current state (be precise)

Update this section after every task, with dates.

**Latest summary (2026-12-19, evening). This block is newer than the bullets below it; where they disagree, trust this block and the task board in section 0B. How to run everything is in the README.**
- Built since the bullets below were written: Google login with one data set per user (P1-24), Firestore storage code (P1-23), live voice talk with Gemini Live (P1-25), prescription scan and live upgrades (P1-26), and the app redesign (P1-27). PR #2's demo pages and fake OTP login were removed.
- Verified: 93 server tests passed once (before login, live and scan code). About 30 tests added since were **not run**. Live talk was tried on a phone by the owner and found useful. Login, scan and the redesign have **not** been seen on a phone.
- Firestore: the API is not enabled in the Firebase project yet, so the server runs with `SAATHI_STORE=json` (local file) and `SAATHI_REQUIRE_LOGIN=true`.
- Open items found in review (the language ones are now fixed, see P1-29): doctor photo and Atkinson font are missing; family web page has no login.
- The bullets below that say "61 tests", "no login" or "Gemini Live not built" are out of date.

- **Server:** the Kotlin server `server-kt/` is the one to use (Ktor). 61 tests pass (`cd server-kt && ./gradlew test --no-daemon`). A live run was checked: Bangla booking with yes, SOS, dashboard at `/family`, static CSS. The original TypeScript `server/` and React `web/` still exist and are unused; do not edit them; delete when the owner agrees.
- **AI:** Gemini is picked first when `GEMINI_API_KEY` is set, then Claude, else the offline keyword assistant (`Ai.kt`, `GeminiAgent.kt`, `ClaudeAgent.kt`).  **Real Gemini replies have now been seen (2026-12-19) with `gemini-3.5-flash-lite`**; the Claude path is still untested. If Gemini fails, that turn falls back to keyword mode ("mode":"offline"). The Kotlin Claude path uses the plain messages endpoint (no server-side fallback, no effort setting). The default model `gemini-3.5-flash-lite` is a setting (`GEMINI_MODEL`); `gemini-2.5-flash` is closed to new accounts.
- **Kotlin app** (`android/`, package `app.saathi.elder`, Gradle 8.9, compileSdk 35): builds, 3 JVM tests pass, installed on the owner's phone. Verified on the phone: Bangla home screen with live data, Talk screen, booking Dr. Sen with the yes/no card, server records it; the owner confirmed SOS dials the first contact. **Not verified:** microphone and speech recognition, phone voice output, the typed box (an earlier adb test did not send), medicine alarms (app closed, reboot), battery settings. The library versions in `gradle/libs.versions.toml` compile today but are not otherwise reviewed.
- **Phone checks done 2026-12-19:** typed box sends (OK), instant yes (OK, books within 1 s), keyboard now closes on send (installed). Latency measured, see P1-22. Server has 61 tests. **Still not checked:** microphone, phone voice, alarms.
- **Known gaps:** confirm-card summary text is English from the server; alarm notification text is English; contact phone numbers in the seed are fake (P1-19); no cache when the server is unreachable; no login (the owner said to skip it for now).
- **Not built:** ElevenLabs voice, Scribe, Gemini Live (section 2A), Telegram alerts, n8n events, prescription photo, and everything in Phases 2 and 3. The ElevenLabs account has about 100k credits and n8n is available for one month (owner's statements, unverified). The Bangla playground test (section 2A) has not been run.
- **Connecting the phone:** over USB use `adb reverse tcp:8787 tcp:8787` and the server `http://localhost:8787`. Over Wi-Fi use the laptop's address `http://<laptop-ip>:8787` and allow port 8787 in Windows Firewall (the network was "Public"; the rule needs an administrator).
- **Machine:** Windows 11, JDK 21, Node 24, Android SDK platforms 34/35/36, `adb` at `%LOCALAPPDATA%\Android\Sdk\platform-tools`. Free RAM was often 1 to 2.5 GB: use `--no-daemon` and one build at a time.
- **Docs rule:** this is the only plan document. Older documents in `docs/superpowers/` are history.

## 12. How another model should continue

1. Read sections 0, 0A, 2A and 4 (Phase 1). Do not start before you have read "How to work" in Phase 1.
2. Verify the baseline: `cd server-kt && ./gradlew test --no-daemon` and `cd android && ./gradlew assembleDebug testDebugUnitTest --no-daemon` must both pass. If not, fix that first.
3. Work the Phase 1 tasks in the stated build order. Ask the owner for the key or decision a task needs (table "Keys and decisions") instead of guessing. Never ask for a key to be pasted into chat; it goes in `server-kt/.env`.
4. After each task: run both suites, install the APK if Android changed, update section 11 honestly (what you ran, what you did not), and tick the task.
5. Keep the JSON contract (section 8) and the safety rules (section 9) intact. Add fields only, with defaults.
6. Do not create new plan documents. Do not delete the old TypeScript folders without the owner's yes.

## 13. Integrations: what is free, what needs a key, what costs

Cost classes: **A** free and local; **B** free tier but needs an account/key; **C** paid per use; **D** needs business verification or KYC (time, not just money). Figures marked (searched) came from public pages read on 2026-12-18; everything else is **unverified, check before budgeting**.

### 13.1 Running parts on other computers
```
Phone  --Wi-Fi-->  "Saathi box" (any laptop/PC on the same network, fixed IP)
                     server (port 8787) + local data file + optional n8n (Docker) + family dashboard
Outside the house:  Cloudflare Tunnel or ngrok to the box (only for webhooks/remote family)
Alternative:        host the same server on Render/Railway (always on, public HTTPS)
```
- Any service can run on a different machine than the phone as long as the phone can reach its address. Set the address in the app's Settings.
- A tunnel is needed only when something outside must call in: WhatsApp webhooks, payment callbacks, ElevenLabs agent tools, the family dashboard from another city. **Add API login first (worst case 20).**
- The box must not sleep (power settings) and a home connection is fine for a demo, not for real elders. Production = hosted server + Supabase.
- n8n can run on the box (self-hosted, free software) or on the one-month cloud plan; the server calls n8n webhooks, so n8n never needs to reach your laptop.

### 13.2 By feature
| Feature (IDs) | Free / local option (A) | Needs a key, free tier (B) | Paid or verified (C/D) | Our pick now |
|---|---|---|---|---|
| **SOS alert to family** (D1, D7) | Direct phone call from her phone; dashboard alert | Telegram bot; email (SMTP); Firebase push (FCM) | WhatsApp Cloud API (key + Meta business verification + per-template cost); **SMS needs DLT registration** (a vendor guide quoted about ₹5,000 + GST for telemarketer registration, searched) + a gateway (Twilio/Plivo/Exotel); **automated voice call to family** (Exotel/Twilio, KYC) | Call + dashboard + Telegram/email via n8n + FCM. SMS/WhatsApp later. |
| **SOS location** (D2) | Android location (free) | Google Maps link in the alert (free) | Maps ETA/Directions API (paid after free credit) | Location + map link |
| **Ordering medicines** (B8, B9) | Demo catalogue (today) | Order sent to a pharmacist by email / Google Sheet / Telegram through n8n | Real pharmacy API (none public: partnership); online payment via Razorpay (test mode free; live = per-transaction fee + KYC) | Email/WhatsApp-style order to one friendly pharmacy, cash on delivery |
| **Doctor booking** (C1-C5) | Demo directory (today) | Google Calendar API + email to clinic via n8n | ABDM/UHI integration (government registration, slow); Practo etc. have no open API | Calendar + clinic email; coordinator confirms by phone |
| **Prescription photo** (B6) | none | Gemini vision (same key; free tier, then per token) | Dedicated OCR APIs | Gemini vision + family confirms every line |
| **Voice** (A10-A18) | Phone speech (Tier 1) | Gemini Live (quota unknown) | ElevenLabs credits (you hold ~100k); Sarvam STT about ₹30 per hour of audio, TTS about ₹30 per 10,000 characters (searched) | Tiers per section 2A |
| **AI phone call to elder** | none | none | ElevenLabs Agents or Bolna + Exotel/Plivo; Indian telecom KYC | Later (Phase 3+) |
| **Database, login, live updates** (G2, F3) | JSON file (today) | Supabase free tier (Mumbai region) | Supabase paid when large | Phase 3 |
| **Medicine alarms, boot re-arm, SOS dial** | Android built-ins | none | none | built into the app |
| **Weekly report** (F4) | none | n8n schedule + Gemini + email | none | Phase 3 via n8n |
| **Push to family app** (D7) | none | Firebase Cloud Messaging (free) | none | Phase 2 |
| **Fall detection** (D5) | phone accelerometer (free) | none | wearable devices cost hardware | Phase 3, phone only |

### 13.3 How the server talks to n8n
Server posts a small JSON event to `N8N_WEBHOOK_URL` when: `sos_raised`, `dose_missed`, `order_placed`, `appointment_booked`, `checkin_saved`. n8n workflows fan out (Telegram, email, Calendar, Sheet, WhatsApp). **SOS never waits on n8n**: the phone calls the first contact directly and `/api/sos` fires the event afterwards; if n8n is down nothing else breaks. New file `server/src/events.ts` with a `emit(event, payload)` that never throws and has a 3 s timeout.

### 13.4 Channel decision and recipients
**Family messages go over Telegram** (decided 2026-12-19). WhatsApp is deferred (G9) because it needs Meta verification and approved templates.

| Who | Where it lands | One-time step |
|---|---|---|
| Arjun | Telegram, email, family dashboard | Press Start on the Saathi bot |
| Mrs. Das | Telegram, or email | Press Start (or give an email) |
| Rahul | Telegram, email | Press Start |
| Pharmacist | Email (or Telegram) | Give one address |
| Clinic | Email + Google Calendar invite | none |
| Kamala | In the app: voice, cards, alarms | none |

Link flow: the bot is created once with BotFather (token in `server-kt/.env` as `TELEGRAM_BOT_TOKEN`). Each person opens the bot and presses Start with a link code; the server stores their chat id on the contact. Critical alerts (SOS, missed dose) go **direct from the server** (`Notify.kt`, task P1-14), so they do not depend on n8n.

### 13.5 n8n workflows (one-month plan; use for logic, timing and integrations)
The server sends events to `N8N_WEBHOOK_URL`: `sos_raised`, `dose_missed`, `order_placed`, `appointment_booked`, `checkin_saved`. n8n cloud has a public address, so Telegram button replies work; a self-hosted n8n on a laptop would need a tunnel. Anything that calls back into our server needs a tunnel or hosting plus an API login (worst case 20).

| # | Workflow | Steps | Keys | Effort |
|---|---|---|---|---|
| 1 | SOS escalation (D3, D10) | Telegram to Arjun with "Got it"; wait 2 min; if no ack, Mrs. Das; wait; Rahul; write each step to the dashboard timeline | Telegram | Medium |
| 2 | Missed dose alert (B5) | server detects a dose 30 min late; Telegram to Arjun; extra line if "Later" pressed twice | Telegram | Low |
| 3 | Order to pharmacist (B8, B9) | order event; email/Telegram to one pharmacist; reply "delivered" marks it delivered | email, Telegram | Low-Med |
| 4 | Family OK for big orders | order over 1,000 rupees pauses; Arjun gets Approve/Decline; only Approve continues | Telegram | Medium |
| 5 | Appointment to Calendar (C2, C3) | booking event; Google Calendar entry with reminders; email the clinic | Google | Low |
| 6 | Evening digest (F1) | 8 pm: read the day's events; Gemini writes 3 lines; send to Arjun | Gemini, Telegram | Low |
| 7 | Low-mood pattern (E3) | three low check-ins in a row; alert Arjun and coordinator; never on one bad night | Telegram | Low |
| 8 | Running-low reorder nudge (B7) | stock under 5 days; "Reorder? Yes/No"; Yes creates the order event | Telegram | Low |
| 9 | Weekly report (F4) | Sunday: Gemini summary of mood, missed doses, appointments; email | Gemini, email | Low |
| 10 | Prescription photo (B6, Phase 2) | photo to Gemini vision; JSON list for family to confirm | Gemini | Medium |
| 11 | Demo metrics log (G6) | append every event to a Google Sheet | Google | Very low |

Order of work: week 1 = 1, 2, 3; week 2 = 5, 6, 11; then 4, 7, 8, 9. n8n is not the AI brain (extra delay, duplicates the 12 tools). Export every workflow as JSON into `n8n/` in the repo. Start the one-month clock only when the server `emit` and a Telegram bot exist.
