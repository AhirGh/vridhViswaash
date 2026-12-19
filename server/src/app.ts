import { Hono } from "hono";
import { cors } from "hono/cors";
import type { Store } from "./store.js";
import type { Lang } from "./types.js";
import type { AgentReply } from "./agent.js";
import type { AgentTurn } from "./ai.js";
import { offlineTurn } from "./offlineAgent.js";
import { getConversation } from "./conversations.js";
import { cancelPending, confirmPending, markDose, raiseSos } from "./tools.js";
import { medicinesToday, upcomingAppointments } from "./views.js";
import { istDateKey } from "./time.js";

const LANGS: Lang[] = ["en", "hi", "bn"];

export function createApp(deps: { store: Store; agent: AgentTurn | null; mode: string }) {
  const { store, agent, mode } = deps;
  const app = new Hono();
  // The Android app loads from its own origin (http://localhost inside the app), so allow cross-origin calls.
  app.use("/api/*", cors());

  const body = async (req: Request): Promise<Record<string, unknown>> => {
    try {
      const b = await req.json();
      return typeof b === "object" && b !== null ? (b as Record<string, unknown>) : {};
    } catch {
      return {};
    }
  };

  app.get("/api/state", (c) => {
    const db = store.read();
    const now = store.now();
    return c.json({
      mode,
      today: istDateKey(now),
      now: now.toISOString(),
      elder: db.elder,
      contacts: db.contacts,
      medicinesToday: medicinesToday(db, now),
      appointments: upcomingAppointments(db, now),
      orders: db.orders.slice(0, 10),
      feed: db.feed.slice(0, 40),
      alerts: db.alerts.slice(0, 10),
      checkins: db.checkins.slice(0, 7),
      pending: db.pendingActions.filter((p) => p.status === "awaiting"),
    });
  });

  app.post("/api/talk", async (c) => {
    const b = await body(c.req.raw);
    const text = typeof b.text === "string" ? b.text.trim().slice(0, 500) : "";
    if (!text) return c.json({ error: "text is required" }, 400);
    const lang: Lang = LANGS.includes(b.lang as Lang) ? (b.lang as Lang) : store.read().elder.language;
    const conv = getConversation(typeof b.conversationId === "string" ? b.conversationId : undefined);

    let reply: AgentReply;
    if (agent) {
      reply = await agent(conv, text, lang);
    } else {
      conv.turn += 1;
      reply = offlineTurn(text, lang, { store, conversationId: conv.id, turn: conv.turn });
    }
    return c.json({ conversationId: conv.id, ...reply });
  });

  app.post("/api/actions/:id/confirm", (c) => {
    const out = confirmPending(store, c.req.param("id"), "button");
    return c.json(out, out.isError ? 409 : 200);
  });

  app.post("/api/actions/:id/cancel", (c) => {
    const out = cancelPending(store, c.req.param("id"));
    return c.json(out, out.isError ? 409 : 200);
  });

  for (const status of ["taken", "later"] as const) {
    app.post(`/api/medicines/:id/${status}`, async (c) => {
      const b = await body(c.req.raw);
      const out = markDose(store, c.req.param("id"), String(b.time ?? ""), status === "taken" ? "taken" : "snoozed");
      return c.json(out, out.isError ? 400 : 200);
    });
  }

  // The SOS button never waits for the AI.
  app.post("/api/sos", async (c) => {
    const b = await body(c.req.raw);
    const alert = raiseSos(store, typeof b.reason === "string" && b.reason ? b.reason.slice(0, 120) : "SOS button held");
    return c.json({ alert, contacts: [...store.read().contacts].sort((a, z) => a.notifyOrder - z.notifyOrder) });
  });

  app.post("/api/alerts/:id/resolve", (c) => {
    const ok = store.update((db) => {
      const a = db.alerts.find((x) => x.id === c.req.param("id"));
      if (!a) return false;
      a.status = "resolved";
      a.steps.push({ at: store.now().toISOString(), text: "Marked safe by family" });
      return true;
    });
    return c.json({ ok }, ok ? 200 : 404);
  });

  app.post("/api/reset", (c) => {
    store.reset();
    return c.json({ ok: true });
  });

  return app;
}
