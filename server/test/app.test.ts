import { describe, it, expect, beforeEach } from "vitest";
import { createStore, type Store } from "../src/store.js";
import { createApp } from "../src/app.js";

const NOW = new Date("2026-12-18T14:30:00Z");
let store: Store;
let app: ReturnType<typeof createApp>;

const post = (path: string, body: unknown = {}) =>
  app.request(path, { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(body) });

beforeEach(() => {
  store = createStore({ now: () => NOW });
  app = createApp({ store, agent: null, mode: "offline" });
});

describe("http api", () => {
  it("talk in offline mode returns a reply and a conversation id that carries over", async () => {
    const r1 = await post("/api/talk", { text: "doctor", lang: "en" });
    expect(r1.status).toBe(200);
    const b1 = await r1.json();
    expect(b1.mode).toBe("offline");
    expect(b1.conversationId).toBeTruthy();
    expect(b1.actions[0].type).toBe("confirm");

    const r2 = await post("/api/talk", { conversationId: b1.conversationId, text: "yes", lang: "en" });
    const b2 = await r2.json();
    expect(b2.actions.some((a: { type: string }) => a.type === "done")).toBe(true);
    expect(store.read().appointments).toHaveLength(1);
  });

  it("empty text is rejected", async () => {
    const r = await post("/api/talk", { text: "   ", lang: "en" });
    expect(r.status).toBe(400);
  });

  it("sos creates an open alert visible in state, and resolve closes it", async () => {
    await post("/api/sos", { reason: "SOS button" });
    const s1 = await (await app.request("/api/state")).json();
    expect(s1.alerts[0].status).toBe("open");
    await post(`/api/alerts/${s1.alerts[0].id}/resolve`);
    const s2 = await (await app.request("/api/state")).json();
    expect(s2.alerts[0].status).toBe("resolved");
  });

  it("medicine taken shows as taken in state", async () => {
    await post("/api/medicines/m_metf/taken", { time: "20:00" });
    const s = await (await app.request("/api/state")).json();
    const metf = s.medicinesToday.find((m: { id: string }) => m.id === "m_metf");
    expect(metf.doses.find((d: { time: string }) => d.time === "20:00").status).toBe("taken");
  });

  it("the confirm button books a proposed appointment", async () => {
    const b = await (await post("/api/talk", { text: "doctor", lang: "en" })).json();
    const id = b.actions[0].pending.id;
    const r = await post(`/api/actions/${id}/confirm`);
    expect(r.status).toBe(200);
    expect(store.read().appointments).toHaveLength(1);
  });
});
