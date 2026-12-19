# Saathi Voice MVP Implementation Plan

> **Superseded 2026-12-19** by `2026-12-19-saathi-master-plan.md`. This was the first web-app plan; kept for history.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A talking assistant for elders that books doctors, orders medicines, handles medicines, calls family and raises SOS, plus a live family dashboard.

**Architecture:** Node server (Hono) holds a JSON-file store and runs a Claude tool loop per conversation; an offline keyword agent answers when no key is set. A React (Vite) phone-browser app uses Chrome speech-to-text and text-to-speech and renders the team's UI mockups.

**Tech Stack:** Node 24, TypeScript, Hono + @hono/node-server, @anthropic-ai/sdk, Vitest; React 18 + Vite + react-router-dom.

**Spec:** `docs/superpowers/specs/2026-12-18-saathi-mvp-design.md`

## Global Constraints

- Model `claude-opus-5-5`, `output_config.effort: "low"`, server-side fallbacks `"default"` with beta `server-side-fallback-2026-07-01`, manual tool loop, tools `strict: true`, max 6 tool rounds per turn.
- Booking/ordering run only through a pending action; a confirm in the same turn as its proposal is refused.
- SOS endpoint never calls the AI.
- Languages: `en`, `hi`, `bn`; speech locales `en-IN`, `hi-IN`, `bn-IN`.
- UI colours from the mockups: background `#040605`, surface `#0B120E`, border `#1E2D24`, green `#39E58C`, deep green `#0F2A1B`/`#1F5A38`, muted `#93AB9C`, text `#E9F5EE`, amber `#F2B544` on `#2A2008`/`#6B5114`. Fonts Inter + Space Grotesk. Tap targets at least 56 px on elder screens.
- Server port 8787; web dev server proxies `/api` to it.
- No commits until the team asks.

## Review Focus

1. Elder says yes as "haan", "ji", "হ্যাঁ", "হ্যা", "theek hai": the offline agent confirms the pending action (test in Task 3).
2. A slot already taken or in the past is refused with a plain reason (test in Task 2).
3. The model proposes and confirms in one turn: confirm refused (test in Task 2).
4. No speech recognition (non-Chrome, LAN http, in-app browser): text box and buttons work, a clear note shows (checked in Task 8 browser run).
5. Claude call fails (no key, auth error, network): the turn falls back to the offline agent, mode shows "offline" (test in Task 4).

---

### Task 1: Server store and seed data

**Files:** Create `server/package.json`, `server/tsconfig.json`, `server/src/types.ts`, `server/src/store.ts`, `server/src/seed.ts`; Test `server/test/store.test.ts`

**Interfaces:**
- Produces: types `Lang`, `Db`, `Elder`, `Contact`, `Doctor`, `Appointment`, `Medicine`, `DoseLog`, `Product`, `Order`, `PendingAction`, `Checkin`, `FeedEvent`, `Alert` in `types.ts`; `createStore(opts: { file?: string; now?: () => Date }): Store` with `Store.read(): Db`, `Store.update<T>(fn: (db: Db) => T): T`, `Store.reset(): void`, `Store.now(): Date`; `seedDb(now: Date): Db`.

- [ ] Test `seed has Kamala, three contacts, doctors with future slots, medicines`: `db.elder.name === "Kamala Roy"`, `contacts.length === 3`, every doctor slot is after `now`.
- [ ] Test `update persists to file and reloads`: write via `update`, new store on same file reads it back.
- [ ] Implement; run `npm test -w server`; PASS.

### Task 2: Tools

**Files:** Create `server/src/tools.ts`; Test `server/test/tools.test.ts`

**Interfaces:**
- Consumes: `Store`.
- Produces: `TOOL_DEFS: Anthropic.Beta.Messages.BetaTool[]`; `runTool(name: string, input: unknown, ctx: ToolCtx): ToolOutcome` where `ToolCtx = { store: Store; conversationId: string; turn: number }` and `ToolOutcome = { result: Record<string, unknown>; actions: ClientAction[]; isError?: boolean }`; `ClientAction = { type: "call"; name: string; phone: string } | { type: "confirm"; pending: PendingAction } | { type: "sos"; alertId: string } | { type: "done"; text: string }`; `confirmPending(store, id, by: "button" | { conversationId: string; turn: number }): ToolOutcome`; `cancelPending(store, id): ToolOutcome`.
- Tool names: `get_today`, `find_doctors`, `propose_appointment`, `search_medicines`, `propose_medicine_order`, `confirm_pending_action`, `cancel_pending_action`, `mark_medicine_taken`, `call_contact`, `send_sos`, `save_checkin`, `message_family`.

- [ ] Tests: `propose_appointment then confirm in later turn books and removes slot`; `confirm in same turn is refused`; `taken or past slot is refused`; `button confirm works any time`; `order total = sum(price*qty)`; `call_contact finds Arjun case-insensitively and returns call action`; `send_sos opens alert and urgent feed event`; `mark_medicine_taken twice keeps one log`; `unknown tool returns isError`.
- [ ] Implement; tests PASS.

### Task 3: Offline agent

**Files:** Create `server/src/offlineAgent.ts`; Test `server/test/offlineAgent.test.ts`

**Interfaces:**
- Consumes: `runTool`, `confirmPending`, `cancelPending`.
- Produces: `offlineTurn(text: string, lang: Lang, ctx: ToolCtx): AgentReply` where `AgentReply = { reply: string; actions: ClientAction[]; mode: "claude" | "offline" }`.

- [ ] Tests: `"call arjun" -> call action`; `"bachao"/"help"/"বাঁচাও" -> sos`; `"doctor" -> confirm action for first free slot`; `"haan"/"হ্যাঁ" with pending -> confirmed`; `"no"/"na"/"না" -> cancelled`; `"dawai"/"ওষুধ"/"medicine" -> reply lists today's medicines`; unknown text -> help reply in the same language.
- [ ] Implement; tests PASS.

### Task 4: Claude agent loop

**Files:** Create `server/src/prompt.ts`, `server/src/claudeAgent.ts`, `server/src/conversations.ts`; Test `server/test/claudeAgent.test.ts`

**Interfaces:**
- Produces: `SYSTEM_PROMPT: string`; `type CreateMessage = (params: Anthropic.Beta.Messages.MessageCreateParamsNonStreaming) => Promise<Anthropic.Beta.Messages.BetaMessage>`; `claudeTurn(conv: Conversation, text: string, lang: Lang, ctx: { store: Store; create: CreateMessage }): Promise<AgentReply>`; `Conversation = { id: string; turn: number; messages: Anthropic.Beta.Messages.BetaMessageParam[] }`; `getConversation(id?: string): Conversation`.
- Loop: append user message and a mid-conversation `system` message with time, weekday and reply language; call create; on `tool_use` run every tool, return all `tool_result`s in one user message; stop on `end_turn`; on `refusal` reply with a safe line and offer to call family; cap 6 rounds.

- [ ] Tests (fake `create`): `tool_use then end_turn returns final text and collected actions`; `two tool_use blocks get two results in one user message`; `refusal gives safe reply`; `create throws -> falls back to offline agent, mode offline`.
- [ ] Implement; tests PASS.

### Task 5: HTTP API

**Files:** Create `server/src/app.ts`, `server/src/index.ts`; Test `server/test/app.test.ts`

**Interfaces:**
- Produces routes: `GET /api/state` -> `StateView`; `POST /api/talk {conversationId?, text, lang}` -> `{conversationId} & AgentReply`; `POST /api/actions/:id/confirm|cancel`; `POST /api/medicines/:id/taken|later {time}`; `POST /api/sos {reason}`; `POST /api/alerts/:id/resolve`; `POST /api/reset`. `StateView = { mode, elder, contacts, medicinesToday: (Medicine & {doses: {time, status: "taken"|"due"|"upcoming"|"snoozed"}[]})[], appointments, orders, feed, alerts, checkins, pending }`.

- [ ] Tests via `app.request`: `talk in offline mode returns reply and conversationId`; `sos creates open alert visible in state`; `medicine taken shows as taken in state`.
- [ ] Implement; run server; `curl localhost:8787/api/state` returns JSON.

### Task 6: Web app shell, theme, i18n, API client

**Files:** Create `web/` (Vite React TS), `web/src/theme.css`, `web/src/i18n.ts`, `web/src/api.ts`, `web/src/App.tsx`; root `package.json` with workspaces and `dev` script.

- [ ] `npm run build -w web` passes; `/`, `/talk`, `/family` routes render.

### Task 7: Elder home screen

**Files:** Create `web/src/screens/Home.tsx`, `web/src/components/SosButton.tsx`

- [ ] Matches `Main.dc.html`: greeting, date, language picker, Tap and speak, next medicine with Taken/Later, Call {first family}, next appointment, SOS hold 3 s (progress ring, cancel on release).

### Task 8: Talk screen and voice

**Files:** Create `web/src/voice.ts`, `web/src/screens/Talk.tsx`, `web/src/components/ConfirmCard.tsx`

- [ ] Matches `Checkin.dc.html`: live badge, voice bars while listening/speaking, bubbles, confirm card with big Yes/No, "Speak slower", "Talk to a person", text box fallback, note when speech is unavailable. Replies spoken in the chosen language.

### Task 9: Family dashboard

**Files:** Create `web/src/screens/Family.tsx`

- [ ] Matches `Family.dc.html`; amber alert banner like `Escalation.dc.html` when an alert is open, with Resolve; polls `/api/state` every 3 s.

### Task 10: End-to-end check and README

- [ ] Run both servers; in the browser: ask for a doctor, confirm, see it on `/family`; order medicine; SOS hold; mark medicine taken. Screenshots. README with run steps, phone (HTTPS) steps, and how to add the Claude key.
