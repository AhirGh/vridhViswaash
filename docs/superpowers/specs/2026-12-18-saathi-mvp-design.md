# Saathi MVP: design

Date: 2026-12-18. Status: built from this design on 2026-12-18 while the team was away; review when back.

> **Superseded 2026-12-19** by the master plan (`../plans/2026-12-19-saathi-master-plan.md`, section 0A). Kept for history; where they disagree, the master plan wins.

## Intent

Saathi is a talking assistant for elders who live alone in India. The elder talks to it in Bangla, Hindi or English, and it does the work for them: books a doctor, orders medicines, reminds and records medicines, calls family, raises an SOS. The family sees what happened on a dashboard.

The core feature is the **real-time talking assistant that acts**. Everything else supports it.

Who it is for:

- **The elder** (Kamala, 72, lives alone): poor eyesight, may not read English, may not like apps. Voice first, big buttons always as a backup.
- **The family** (Arjun, son, often in another city or abroad): pays, wants to know she is fine, approves nothing day to day but sees everything.

## Goals, non-goals, anti-goals

Goals for the MVP:

1. Elder taps one big button and speaks; Saathi answers by voice in her language and can do these tasks: book a doctor, order medicines, tell her today's medicines and mark them taken, call a family member, send a message to family, raise SOS, record a daily check-in (sleep, pain, mood).
2. Anything that spends money or books time is **read back and needs her "yes"** before it happens.
3. The family dashboard shows the day live: check-in, medicines, appointments, orders, alerts.
4. Works with no AI key (offline keyword mode) so a demo never dies on stage.

Non-goals for the MVP (later modules, see the module map): real phone calls from an AI, SMS/WhatsApp, real doctor or pharmacy integrations, payments, iOS, Telugu/Urdu, diet plans, mental exercises, dementia mode, wearables, coordinator console, prescription photo reading (built only if time is left).

Anti-goals (would make it a failure even if it "works"):

- Saathi books or orders something she did not clearly agree to.
- Saathi gives medical advice, changes doses, or delays an emergency.
- SOS depends on the AI or the internet being fast.
- The elder gets stuck in a voice loop with no button to get out.

## Constraints

- 40 hours total for the team. Android phones, often cheap ones (Xiaomi, Realme, Vivo).
- No Claude key or Android SDK on the build machine on day 1.
- Health data: India DPDP Act; the elder is the data owner, not the paying child.

## Approaches considered

| Approach | What it is | Trade-off |
|---|---|---|
| A. Phone-browser app now, Android wrapper later (chosen) | React web app, opened in Chrome on Android, installable to the home screen. Wrap with Capacitor for the Play Store later, same code. | Free Bangla/Hindi speech from Chrome, testable on any laptop today. Alarms with the app closed need the Capacitor step. |
| B. Expo (React Native) Android app from day 1 | Native app | Reliable alarms sooner, but needs Android SDK or an Expo cloud account to build, and a native speech library; slower to show a working demo. |
| C. AI phone calls (Bolna on Exotel/Plivo) | Saathi calls her landline or phone | Best for elders who won't use an app, but needs Indian telecom KYC; weeks, not hours. |

A was chosen because the team was away and the core feature had to be demonstrable on day 1. B's alarm work is module M3 below. C is a later module.

## Architecture

```
Elder phone (Chrome)  ──voice──>  Speech-to-text (Chrome, bn-IN / hi-IN / en-IN)
        │                                   │ text
        │                                   v
        │                        Saathi server  /api/talk
        │                          ├─ Claude agent (claude-opus-5-5, tools)
        │                          │     or offline keyword agent
        │                          ├─ Tools: doctors, pharmacy, medicines, contacts, SOS, check-in
        │                          └─ Store (JSON file now, Supabase later)
        │  reply text + actions             │
        <───────────────────────────────────┘
   Text-to-speech (Chrome)       Family dashboard (web) polls /api/state
```

- The server keeps each conversation in memory and runs the tool loop. The phone only sends text and gets back a reply plus actions (call this number, show this confirm card, SOS sent).
- **Safety gate:** booking and ordering tools only create a *pending action*. It runs only when the elder taps "Yes" on the card, or says yes in a **later** turn (the server refuses a confirm in the same turn as the proposal).
- **SOS** has its own endpoint the button calls directly; the AI can also trigger it, but never stands in the way.
- The Claude agent uses the Messages API with a manual tool loop, not Managed Agents: voice needs low latency, the confirm gate needs control of each tool call, and an elder's health talk should not sit in hosted session history.

## Module map (whole product)

Hours are for the full module; "MVP now" is what was built on day 1.

| # | Module | MVP now | What it does | Worst case | Mitigation |
|---|---|---|---|---|---|
| M1 | Voice loop | Yes | Listen, send text, speak reply | Chrome speech fails: Bangla model missing, TV noise, no HTTPS on LAN, in-app browsers lack speech | Text box + big buttons always present; HTTPS dev mode; later Sarvam cloud STT/TTS (~₹30/hour) |
| M2 | Agent + tools | Yes | Claude decides which task to run | Wrong tool, made-up doctor, slow replies (2-5 s), API down, no key | Tools return only real data; confirm gate; offline agent fallback; short replies |
| M3 | Medicine reminders | Partly (in-app list, Taken/Later) | Alarm at dose time even if app closed | Android 14 blocks exact alarms by default; Play revokes full-screen alarms; Xiaomi/Realme kill background apps | Capacitor/native wrapper with exact-alarm permission prompt, setAlarmClock, battery-optimisation onboarding |
| M4 | Doctor booking | Yes (demo directory) | Find doctor, propose slot, confirm, remind | No Indian booking API (Practo, ABDM/UHI not open) | Real booking = coordinator calls the clinic; app records and reminds |
| M5 | Medicine ordering | Yes (demo catalog) | Reorder her medicines | No open pharmacy API; wrong medicine substitution | Partner pharmacy + WhatsApp order to pharmacist; order lists exact names, family sees it |
| M6 | SOS + escalation | Yes (alert to family dashboard, call contact) | Hold 3 s, alert care circle in order | SMS needs DLT registration (days to weeks), silent failures; background SMS blocked by Android | Push notification + auto-call + dashboard now; DLT and WhatsApp templates later |
| M7 | Daily check-in | Yes (in conversation) | Sleep, pain, mood, medicines noted | She doesn't answer; low mood flagged on one bad night | Missed check-in alert (needs M3 scheduling); flag only 3-day patterns |
| M8 | Family dashboard | Yes | Live day view, timeline, alerts | Polling lag, no login | Supabase realtime + auth later |
| M9 | Accounts and linking | No | Family links to elder's phone with a 6-digit code | Shared phones, lost phones | Supabase auth, per-elder data rows with RLS |
| M10 | Prescription photo to schedule | No (stretch) | Photo, AI reads, family confirms | Handwriting misread ("1-0-1" read as "1-1-1") | Family confirms every line, unclear fields flagged, never auto-scheduled |
| M11 | Languages | Bangla, Hindi, English | UI strings + speech | Urdu is right-to-left; Telugu voices missing on some phones | Add after MVP with RTL layout check |
| M12 | Privacy and consent | Notice only | Elder consents to named data and purposes | DPDP duties from ~May 2027; AI providers process data abroad | Consent screen in her language; store notes not recordings; Mumbai region DB; disclose processors |
| M13 | AI phone calls | No | Saathi phones her for check-ins | Telecom KYC, cost per minute | Bolna + Exotel/Plivo after funding |

## Decisions left to the builder

- Exact Bangla/Hindi wording of UI strings (needs a native speaker's review).
- Demo data: doctors, pharmacy items, family names (taken from the UI mockups).
- Polling interval for the dashboard (3 seconds).
