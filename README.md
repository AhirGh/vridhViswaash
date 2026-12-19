# Saathi

A talking assistant for elders who live alone. She speaks in Bangla, Hindi or English; Saathi books a doctor, orders medicines, tells and records her medicines, calls family and raises SOS. The family sees it all live.

- **The one main document (start here): [docs/superpowers/plans/2026-12-19-saathi-master-plan.md](docs/superpowers/plans/2026-12-19-saathi-master-plan.md)**: decisions, current state, open questions, features, 3 phases, voice tiers, worst cases, integrations.
- Older documents (superseded by the master plan): the two links below.
- Design (modules and worst cases): [docs/superpowers/specs/2026-12-18-saathi-mvp-design.md](docs/superpowers/specs/2026-12-18-saathi-mvp-design.md)
- Build plan: [docs/superpowers/plans/2026-12-18-saathi-voice-mvp.md](docs/superpowers/plans/2026-12-18-saathi-voice-mvp.md)

## What is where

| Folder | What it is |
|---|---|
| `server-kt/` | **The same server in Kotlin (Ktor)**, with the family dashboard at `/family`. Run: `cd server-kt && ./gradlew run`. Tests: `./gradlew test` (61). |
| `server/` | Node + TypeScript (original; kept until you delete it). The assistant (Claude with 12 tools, or a keyword assistant when there is no AI key), the data store, the HTTP API. 59 tests. |
| `web/` | React app: elder screens (`/`, `/talk`), family dashboard (`/family`), setup (`/settings`). |
| `android/` | **The elder's Android app in Kotlin + Jetpack Compose** (scaffold, not yet compiled). |
| `web/android/` | An earlier Capacitor wrapper of the web app; to be deleted once `android/` builds. |

## Run it on a laptop

```
npm install
npm run dev
```

Open http://localhost:5173 (elder phone screen) and http://localhost:5173/family (family dashboard). Without a key the assistant runs in "simple mode" (keyword matching). Voice needs Chrome; the browser asks for the microphone.

## Turn on the AI

Copy `server/.env.example` to `server/.env` and set `GEMINI_API_KEY` (Gemini is tried first), or `ANTHROPIC_API_KEY` for Claude, then restart. The server prints `mode=gemini` or `mode=claude`. If an AI call fails, that turn falls back to simple mode.

## Try it on an Android phone (browser)

The phone must be on the same Wi-Fi. Phones allow the microphone only over HTTPS, so:

```
npm run dev:phone
```

Open the `https://<laptop-ip>:5173` address it prints, in Chrome, and accept the certificate warning.

## Build the Kotlin Android app

See [the master plan](docs/superpowers/plans/2026-12-19-saathi-master-plan.md), task P1-1. Open the `android/` folder in Android Studio and let it sync (close other apps first; it needs a few GB of memory). Then run on the emulator or a phone. In the app, open Settings and set the server address (emulator: `http://10.0.2.2:8787`; phone: `http://<laptop-ip>:8787`). The code has not been compiled yet.

## Tests

```
npm test
```

## Reset demo data

`curl -X POST http://localhost:8787/api/reset`

## Publish to GitHub

Your keys live in `server-kt/.env`, which is git-ignored (so are `*.apk`, `build/`, `node_modules`). From `C:\founderHouse`:

```
git init -b main
git add .
git status
git ls-files | Select-String "\.env$|\.apk$|node_modules"   # must print nothing
git commit -m "Saathi: Kotlin server, Android app and plan"
git remote add origin https://github.com/Zeeshan3h3/vridhViswaash.git
git push -u origin main
```

Make the repository private. If a key is ever pushed, create a new key at once.
