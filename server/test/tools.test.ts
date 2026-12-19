import { describe, it, expect, beforeEach } from "vitest";
import { createStore, type Store } from "../src/store.js";
import { runTool, confirmPending, cancelPending, TOOL_DEFS } from "../src/tools.js";

const NOW = new Date("2026-12-18T14:30:00Z"); // Friday 8:00 pm IST
let store: Store;
const ctx = (turn: number, conversationId = "c1") => ({ store, conversationId, turn });

beforeEach(() => {
  store = createStore({ now: () => NOW });
});

function proposeFirstSlot(turn = 1) {
  const doc = store.read().doctors[0];
  const slot = doc.slots[0];
  const out = runTool("propose_appointment", { doctor_id: doc.id, slot }, ctx(turn));
  return { doc, slot, out, pendingId: out.result.pending_action_id as string };
}

describe("tool definitions", () => {
  it("every tool is strict with a closed schema", () => {
    expect(TOOL_DEFS.length).toBe(12);
    for (const t of TOOL_DEFS) {
      expect(t.strict).toBe(true);
      expect(t.input_schema.additionalProperties).toBe(false);
    }
  });
});

describe("appointments", () => {
  it("propose then confirm in a later turn books it and removes the slot", () => {
    const { slot, out, pendingId } = proposeFirstSlot(1);
    expect(out.isError).toBeFalsy();
    expect(out.actions[0].type).toBe("confirm");

    const c = runTool("confirm_pending_action", { pending_action_id: pendingId }, ctx(2));
    expect(c.isError).toBeFalsy();
    const db = store.read();
    expect(db.appointments).toHaveLength(1);
    expect(db.appointments[0].time).toBe(slot);
    expect(db.doctors[0].slots).not.toContain(slot);
    expect(db.feed.some((f) => f.kind === "appointment")).toBe(true);
  });

  it("confirm in the same turn as the proposal is refused", () => {
    const { pendingId } = proposeFirstSlot(1);
    const c = runTool("confirm_pending_action", { pending_action_id: pendingId }, ctx(1));
    expect(c.isError).toBe(true);
    expect(store.read().appointments).toHaveLength(0);
  });

  it("confirm from another conversation is refused", () => {
    const { pendingId } = proposeFirstSlot(1);
    const c = runTool("confirm_pending_action", { pending_action_id: pendingId }, ctx(5, "other"));
    expect(c.isError).toBe(true);
  });

  it("a taken or past slot is refused", () => {
    const doc = store.read().doctors[0];
    const past = runTool("propose_appointment", { doctor_id: doc.id, slot: "2026-12-17T05:00:00.000Z" }, ctx(1));
    expect(past.isError).toBe(true);

    const { slot, pendingId } = proposeFirstSlot(1);
    confirmPending(store, pendingId, "button");
    const again = runTool("propose_appointment", { doctor_id: doc.id, slot }, ctx(3));
    expect(again.isError).toBe(true);
  });

  it("button confirm works any time", () => {
    const { pendingId } = proposeFirstSlot(1);
    const c = confirmPending(store, pendingId, "button");
    expect(c.isError).toBeFalsy();
    expect(store.read().appointments).toHaveLength(1);
  });

  it("a cancelled action cannot be confirmed", () => {
    const { pendingId } = proposeFirstSlot(1);
    cancelPending(store, pendingId);
    const c = confirmPending(store, pendingId, "button");
    expect(c.isError).toBe(true);
    expect(store.read().appointments).toHaveLength(0);
  });

  it("find_doctors ranks the knee doctor first for 'knee pain'", () => {
    const out = runTool("find_doctors", { query: "knee pain" }, ctx(1));
    const doctors = out.result.doctors as { name: string }[];
    expect(doctors[0].name).toBe("Dr. Mukherjee");
  });
});

describe("medicine orders", () => {
  it("total is the sum of price times quantity, and confirm places the order", () => {
    const out = runTool(
      "propose_medicine_order",
      { items: [{ product_id: "p_amlo", quantity: 2 }, { product_id: "p_para", quantity: 1 }] },
      ctx(1),
    );
    expect(out.isError).toBeFalsy();
    expect(out.result.total_rupees).toBe(110);
    confirmPending(store, out.result.pending_action_id as string, "button");
    const db = store.read();
    expect(db.orders).toHaveLength(1);
    expect(db.orders[0].total).toBe(110);
  });

  it("unknown product is refused", () => {
    const out = runTool("propose_medicine_order", { items: [{ product_id: "p_nope", quantity: 1 }] }, ctx(1));
    expect(out.isError).toBe(true);
  });

  it("search finds her BP tablets for 'bp'", () => {
    const out = runTool("search_medicines", { query: "bp tablets" }, ctx(1));
    const products = out.result.products as { product_id: string }[];
    expect(products[0].product_id).toBe("p_amlo");
  });
});

describe("medicines, calls, sos, check-in", () => {
  it("get_today shows dose status, and marking taken twice keeps one log", () => {
    const before = runTool("get_today", {}, ctx(1));
    const metf = (before.result.medicines as { medicine_id: string; doses: { time: string; status: string }[] }[]).find(
      (m) => m.medicine_id === "m_metf",
    )!;
    expect(metf.doses.find((d) => d.time === "20:00")!.status).toBe("due");

    runTool("mark_medicine_taken", { medicine_id: "m_metf", time: "20:00" }, ctx(1));
    runTool("mark_medicine_taken", { medicine_id: "m_metf", time: "20:00" }, ctx(1));
    expect(store.read().doseLogs.filter((l) => l.status === "taken")).toHaveLength(1);

    const after = runTool("get_today", {}, ctx(2));
    const metf2 = (after.result.medicines as { medicine_id: string; doses: { time: string; status: string }[] }[]).find(
      (m) => m.medicine_id === "m_metf",
    )!;
    expect(metf2.doses.find((d) => d.time === "20:00")!.status).toBe("taken");
  });

  it("call_contact finds Arjun case-insensitively", () => {
    const out = runTool("call_contact", { name: "ARJUN" }, ctx(1));
    expect(out.actions[0]).toEqual({ type: "call", name: "Arjun", phone: "+910000000001" });
  });

  it("call_contact finds the son by relation", () => {
    const out = runTool("call_contact", { name: "my son" }, ctx(1));
    expect(out.actions[0]).toMatchObject({ type: "call", name: "Arjun" });
  });

  it("send_sos opens an alert and an urgent feed event", () => {
    const out = runTool("send_sos", { reason: "I fell in the bathroom" }, ctx(1));
    const db = store.read();
    expect(db.alerts[0].status).toBe("open");
    expect(db.feed.some((f) => f.kind === "sos" && f.severity === "urgent")).toBe(true);
    expect(out.actions[0].type).toBe("sos");
  });

  it("save_checkin stores one check-in per day", () => {
    runTool("save_checkin", { sleep: "poor", pain: "knee", mood: "a little low", notes: "" }, ctx(1));
    runTool("save_checkin", { sleep: "ok", pain: "knee", mood: "better", notes: "" }, ctx(2));
    const db = store.read();
    expect(db.checkins).toHaveLength(1);
    expect(db.checkins[0].mood).toBe("better");
  });

  it("unknown tool returns an error", () => {
    expect(runTool("make_tea", {}, ctx(1)).isError).toBe(true);
  });
});
