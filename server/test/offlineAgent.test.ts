import { describe, it, expect, beforeEach } from "vitest";
import { createStore, type Store } from "../src/store.js";
import { offlineTurn } from "../src/offlineAgent.js";

const NOW = new Date("2026-12-18T14:30:00Z"); // Friday 8:00 pm IST
let store: Store;
const ctx = (turn: number) => ({ store, conversationId: "c1", turn });

beforeEach(() => {
  store = createStore({ now: () => NOW });
});

describe("offline agent", () => {
  it("'call arjun' starts a call", () => {
    const r = offlineTurn("please call arjun", "en", ctx(1));
    expect(r.mode).toBe("offline");
    expect(r.actions[0]).toMatchObject({ type: "call", name: "Arjun" });
  });

  it.each(["help me", "bachao", "বাঁচাও", "मदद करो", "I fell down"])("'%s' raises SOS", (text) => {
    const r = offlineTurn(text, "bn", ctx(1));
    expect(r.actions[0].type).toBe("sos");
    expect(store.read().alerts[0].status).toBe("open");
  });

  it("asking for a knee doctor proposes Dr. Mukherjee", () => {
    const r = offlineTurn("I need a doctor for my knee", "en", ctx(1));
    const a = r.actions[0];
    expect(a.type).toBe("confirm");
    if (a.type === "confirm") expect(a.pending.summary).toContain("Dr. Mukherjee");
  });

  it.each(["haan", "হ্যাঁ", "হ্যা", "ji theek hai", "yes please"])("'%s' after a proposal confirms it", (yes) => {
    offlineTurn("doctor", "en", ctx(1));
    const r = offlineTurn(yes, "en", ctx(2));
    expect(store.read().appointments).toHaveLength(1);
    expect(r.actions.some((x) => x.type === "done")).toBe(true);
  });

  it("'haan kar do na' (yes, please do) confirms rather than cancels", () => {
    offlineTurn("doctor", "en", ctx(1));
    offlineTurn("haan kar do na", "hi", ctx(2));
    expect(store.read().appointments).toHaveLength(1);
  });

  it.each(["no", "না", "nahi", "na rehne do"])("'%s' after a proposal cancels it", (no) => {
    offlineTurn("doctor", "en", ctx(1));
    offlineTurn(no, "en", ctx(2));
    expect(store.read().appointments).toHaveLength(0);
    expect(store.read().pendingActions[0].status).toBe("cancelled");
  });

  it.each(["dawai", "ওষুধ", "my medicines"])("'%s' lists today's medicines", (text) => {
    const r = offlineTurn(text, "en", ctx(1));
    expect(r.reply).toContain("Metformin");
  });

  it("'order my bp tablets' proposes Amlodipine", () => {
    const r = offlineTurn("order my bp tablets", "en", ctx(1));
    const a = r.actions[0];
    expect(a.type).toBe("confirm");
    if (a.type === "confirm") expect(a.pending.summary).toContain("Amlodipine");
  });

  it("unknown request gets a help reply in Bangla", () => {
    const r = offlineTurn("what is the weather", "bn", ctx(1));
    expect(r.actions).toHaveLength(0);
    expect(r.reply).toMatch(/[\u0980-\u09FF]/);
  });
});
