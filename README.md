# Saathi

A talking assistant for elders who live alone in India. She speaks in Bangla, Hindi or English. Saathi books a doctor, orders medicines, reads a prescription photo, reminds her about medicines, calls family and raises SOS. Her family sees what she chooses to share.

**New teammate? Read this page first, then the master plan.**

- **The one main document: [docs/superpowers/plans/2026-12-19-saathi-master-plan.md](docs/superpowers/plans/2026-12-19-saathi-master-plan.md).** Decisions, status dashboard and task board (section 0B), feature list (section 2), voice design (2A), code map (3A), the Phase 1 build plan, worst cases, safety rules, integrations. Keep everything in this one file. Please do not create parallel plan documents.
- The two older documents in `docs/superpowers/specs` and `docs/superpowers/plans` (dated 2026-12-18) are superseded. Ignore them.

## How it fits together

```
Android app (Kotlin, Jetpack Compose)  <--- HTTPS/HTTP + WebSocket --->  Server (Kotlin, Ktor, port 8787)
   Welcome > Google sign-in > Dashboard                                    |-- Gemini text (12 + 3 tools, yes-in-a-later-turn gate)
   Live talk (mic + speaker streaming)                                      |-- Gemini Live (relay: the key stays on the server)
   Scan prescription (camera)                                               |-- Gemini vision (prescription photo to medicines)
   Medicine alarms, SOS, calls                                              |-- Firebase Auth (checks the Google login token)
                                                                            '-- Store: local JSON file, or Firestore (one document per user)
```

Rules the design follows: nothing is booked, ordered or added without her clear yes; SOS never waits for the AI; the assistant never gives medical advice; each module is separate so a failure in one (live talk, scan) does not spread.

## Where things are

| Folder | What it is |
|---|---|
| `server-kt/` | **The server (use this).** Kotlin 2.0 + Ktor 3. Main code in `src/main/kotlin/app/saathi/server/`: `App.kt` (routes), `Tools.kt` (the 15 things Saathi can do), `GeminiAgent.kt` + `Prompt.kt` (typed assistant), `Auth.kt` (login check, one store per user), `Storage.kt` / `FirestoreStorage.kt` / `StoreFactory.kt` (where data is kept), `Seed.kt` (demo data), `Dashboard.kt` (family web page `/family`). **`live/`** is the live-voice module, **`ocr/`** is the prescription-scan module and **`notify/`** is the family-alerts module (Telegram, missed doses, refills). |
| `android/` | **The phone app.** Kotlin + Compose, package `app.saathi.elder`. `ui/` (screens and design pieces), `live/` (mic, speaker, noise filter, call controller), `ocr/` (photo resize), `auth/Auth.kt` (Google sign-in), `data/` (API client and models), `alarms/`, `sos/`, `voice/`. |
| `docs/` | The master plan. |
| `server/`, `web/` | The original Node and React version. Not used any more; kept until the owner says delete. |
| `build-apk.sh` | Optional script: tests, build the debug APK, install by USB. |

Server routes: `GET /api/state`, `POST /api/talk`, `POST /api/actions/{id}/confirm|cancel`, `POST /api/medicines/{id}/taken|later`, `POST /api/sos`, `POST /api/alerts/{id}/resolve`, `POST /api/reset`, `GET /api/auth/config` (public), `GET /api/me`, `GET /api/voicelog`, `POST /api/prescription/scan`, WebSocket `/api/live`, and the page `/family`.

## What each part does, and what is verified

| Part | State |
|---|---|
| Typed assistant (Gemini, yes/no card, instant yes without the AI) | Works. Tested on a phone earlier. |
| **Live talk** (`live/`, Gemini Live relay, noise filter, saved transcripts) | Built. The owner tried it on a phone and found it useful. |
| **Google login** (Firebase) and **one data set per user** | Built and compiled. Not yet confirmed on a phone. |
| **Prescription scan** (`ocr/`) | Built and compiled. Not tried with a real photo yet. |
| **Family alerts** (`notify/`: Telegram, missed-dose watch, pill counts) | Built and compiled. Needs a Telegram bot token to try. Not run against a real bot yet. |
| **App redesign** (Welcome, sign-in, dashboard, restyled Live, Scan, Settings) | Built and compiled. Not yet seen on a phone. |
| **Firestore** | Code built. The Firestore API is **not switched on** in the Firebase project yet, so the server uses the local file (`SAATHI_STORE=json`). |
| Tests | 93 server tests passed once. About 30 more were added after that (login, live, scan, storage) and **have not been run**. Run them first (below). |
| Not built yet | Telegram alerts, n8n, ElevenLabs voice, real SOS test numbers, family login for the web page, medicine and appointment pages, language saved per account. See the task board in the plan. |

## Run it (Windows)

Needs JDK 21, Android Studio, and a phone with USB debugging on.

**1. Your own settings.** Copy `server-kt/.env.example` to `server-kt/.env` and fill in your own keys. **Never commit `.env`, the Firebase key file, `google-services.json`, or an APK**: they are git-ignored. The repository is public: never paste a key into chat, an issue or a document. If a key leaks, create a new one at once.

| Setting | Meaning |
|---|---|
| `GEMINI_API_KEY` | Required for the assistant, live talk and scan. Get it at https://aistudio.google.com/apikey |
| `GEMINI_MODEL`, `GEMINI_LIVE_MODEL`, `GEMINI_OCR_MODEL` | Model names. Defaults are in `Ai.kt`, `live/LiveProtocol.kt`, `ocr/OcrRoute.kt`. Models get retired: list the ones your key can use if you see a 404. |
| `SAATHI_STORE` | empty = Firestore if the key file exists, else local file; `json` = local file; `firestore` = Firestore or stop. |
| `SAATHI_REQUIRE_LOGIN=true` | Every `/api` call needs a Google token, and each Google account gets its own data. Needs the Firebase key file. |
| `FIREBASE_PROJECT_ID`, `FIREBASE_SERVICE_ACCOUNT_PATH` | Firebase project and the key file (default `server-kt/firebase-service-account.json`). |
| `SAATHI_LIVE=off`, `SAATHI_LIVE_IDLE_SECONDS` | Switch live talk off; silence limit (default 60 s). |
| `TELEGRAM_BOT_TOKEN`, `TELEGRAM_BOT_USERNAME` | Family alerts on Telegram (make a bot with @BotFather). No n8n needed. |
| `SAATHI_MISSED_SECONDS`, `SAATHI_DEMO=true` | How late a dose may be before the family is told (default 900). Demo mode: 30 s waits and a `POST /api/demo/dose` button for presentations. |
| `SAATHI_ALLOW_RESET`, `SAATHI_FAMILY_UID` | Allow `/api/reset` with Firestore; which user the `/family` page shows. |

**2. Firebase (for Google login).** Each developer needs: Authentication with the Google sign-in method on; an Android app `app.saathi.elder` in the project with **your own debug SHA-1** added (`keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android -keypass android`); `google-services.json` downloaded **after** adding the SHA-1 and saved at `android/app/google-services.json`; a service-account key saved as `server-kt/firebase-service-account.json`. Ask the project owner to add you to the Firebase project and to register your SHA-1. Without `google-services.json` the app still builds and runs, but sign-in is not possible.

**3. Start the server** (one at a time; two cannot share port 8787):
```
cd server-kt
.\gradlew.bat run --no-daemon
```
Wait for `server on http://localhost:8787`. Quick check before a push: `.\gradlew.bat essentialTests --no-daemon` (14 test classes, about 1 minute, stops itself after 8 minutes). Everything: `.\gradlew.bat test --no-daemon` (about 4 minutes). Compile only: `.\gradlew.bat compileKotlin compileTestKotlin --no-daemon`.

**4. Run the app.** Open `android/` in Android Studio, pick the phone, press Run. Then link the phone to the server (this link is lost on every Run or cable reconnect, so repeat it):
```
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8787 tcp:8787
```
In the app the server address must be `http://localhost:8787` (Settings, "Save and test"). Emulator: `http://10.0.2.2:8787`.

## Design (the app)

Palette (do not change): background `#040605`, surface `#0B120E`, green `#39E58C`, amber `#F2B544` (only for SOS and "check this"), text `#E9F5EE`, muted `#93AB9C`. Tokens are in `android/.../ui/Theme.kt`.
Rules: one memorable element, the green **voice ring**; rows and thin lines, not grids of cards; pill shapes for buttons only; line icons, **no emoji**; nothing below 14 sp; tap targets 56 to 64 dp; motion only with phone animations on; every elder-facing string exists in English, Hindi and Bangla in `ui/Strings.kt` (needs a native speaker's review). Use `BigButton` and `OutlineBigButton` from `ui/Components.kt`.
Still to add: the doctor photo at `android/app/src/main/res/drawable-nodpi/welcome_doctor.jpg` (Welcome shows a placeholder until then), and the Atkinson Hyperlegible font files (`SaathiFont` in `Theme.kt`).

## Rules of the road

- **Keys** only in `server-kt/.env`. Never in code, chat or git. Check with `git status` before every commit.
- **One master plan.** Update it when you finish a task or decide something.
- **Do not use `adb shell monkey`**: it taps at random and once marked every medicine taken.
- **Do not press SOS or a call button on a real phone while the contacts are the demo numbers.** SOS dials the first contact. Real test numbers are task P1-19.
- Do not say "I fell" or "call my son" while testing live talk: those make real calls to the demo numbers.
- Check the app is in front before any `adb input tap`.
- Compile before you push. Server and app: the commands above, and in `android/`: `.\gradlew.bat compileDebugKotlin compileDebugUnitTestKotlin --no-daemon`.
- `.agents/` (AI helper folders) is git-ignored. Do not commit it.

## Known problems and next work (most useful first)

1. **Run the new tests** (server and app) and fix what fails. About 30 were never run.
2. **Language** is now saved with the account and the yes-card text follows it (P1-29, not yet seen on a phone). Still English: Settings, sign-in errors, live-talk connection messages and the Telegram alerts. The default is Bangla until a language is chosen.
3. **Switch on Firestore** (Firebase console: Build, Firestore Database, create in Mumbai), then set `SAATHI_STORE` empty and confirm a change survives a server restart. One document per user is the quick design; move to collections before it nears 1 MiB.
4. Doctor photo and font (above). Check the redesign and the Google login on a real phone.
5. **Family side:** login for the `/family` web page, Telegram alerts (P1-14), SOS test numbers (P1-19), n8n (P1-15).
6. Speed (P1-22), ElevenLabs voice (P1-12), the medicine and appointment pages, a real consent and privacy page connected to the server settings.

## If something breaks

| Symptom | Cause and fix |
|---|---|
| `Address already in use` when starting the server | Another server holds port 8787. Find it: `netstat -ano | findstr :8787`, stop it: `Stop-Process -Id <pid>`. |
| App says it cannot reach the server | The adb link was lost. Re-run the `adb reverse` command. |
| `no devices/emulators found` | Re-plug the cable, unlock the phone, accept the USB debugging prompt. |
| Google sign-in says "Account reauth failed" | Your debug SHA-1 is not registered in Firebase, or `google-services.json` was downloaded before adding it. Add the SHA-1, download the file again, rebuild. |
| Server answers nothing ("empty reply") after adding a library | A library pulled in a different Netty version. Netty is pinned to 4.1.116 in `server-kt/build.gradle.kts`; `NettyEngineTest` guards this. |
| Gemini 404 on a model | The model was retired. List the models your key can use and set `GEMINI_MODEL` / `GEMINI_LIVE_MODEL`. |
| App did not change after Run | Close the app fully and reopen it. |

Git notes: Windows prints "LF will be replaced by CRLF". It is harmless. Branch `main` on https://github.com/Zeeshan3h3/vridhViswaash. Work through pull requests when two people touch the same file (`MainActivity.kt` and `.gitignore` have clashed before).
