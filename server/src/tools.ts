import type Anthropic from "@anthropic-ai/sdk";
import type { Store } from "./store.js";
import { newId } from "./store.js";
import type { Alert, Db, FeedEvent, OrderItem, PendingAction } from "./types.js";
import { formatClock, formatSlot, istDateKey } from "./time.js";
import { medicinesToday, upcomingAppointments } from "./views.js";

export type ClientAction =
  | { type: "call"; name: string; phone: string }
  | { type: "confirm"; pending: PendingAction }
  | { type: "sos"; alertId: string }
  | { type: "done"; text: string };

export interface ToolCtx {
  store: Store;
  conversationId: string;
  turn: number;
}

export interface ToolOutcome {
  result: Record<string, unknown>;
  actions: ClientAction[];
  isError?: boolean;
}

type Schema = Anthropic.Beta.Messages.BetaTool["input_schema"];

const str = (description: string) => ({ type: "string", description });
const obj = (properties: Record<string, unknown>): Schema => ({
  type: "object",
  properties,
  required: Object.keys(properties),
  additionalProperties: false,
});

const def = (name: string, description: string, input_schema: Schema): Anthropic.Beta.Messages.BetaTool => ({
  name,
  description,
  input_schema,
  strict: true,
});

export const TOOL_DEFS: Anthropic.Beta.Messages.BetaTool[] = [
  def(
    "get_today",
    "Today's picture for the elder: her medicines with each dose's status (taken, due, upcoming, snoozed), medicines running low, upcoming appointments, actions waiting for her yes, and her care circle. Call this first whenever the request touches medicines, appointments or family.",
    obj({}),
  ),
  def(
    "find_doctors",
    "Find doctors near the elder and their free slots. Query in English with words for the speciality or name, e.g. 'knee pain', 'heart', 'eyes', 'Dr. Sen'. An empty string lists all doctors.",
    obj({ query: str("English words to match against name or speciality, or an empty string") }),
  ),
  def(
    "propose_appointment",
    "Prepare a booking for one free slot. This does NOT book it: it returns a summary that you must read to the elder, then ask yes or no. Only after she says yes in her next reply, call confirm_pending_action.",
    obj({
      doctor_id: str("doctor_id from find_doctors"),
      slot: str("The exact slot string from find_doctors next_slots"),
    }),
  ),
  def(
    "search_medicines",
    "Search the partner pharmacy's catalogue. Query in English, e.g. 'bp tablets', 'paracetamol', 'pain gel'. Results mark which products are her own regular medicines.",
    obj({ query: str("English words for the medicine or product") }),
  ),
  def(
    "propose_medicine_order",
    "Prepare a medicine order. This does NOT order: it returns the items and total that you must read to the elder, then ask yes or no. Only after she says yes in her next reply, call confirm_pending_action. Quantity is number of packs, 1 to 10.",
    obj({
      items: {
        type: "array",
        description: "Products to order",
        items: obj({
          product_id: str("product_id from search_medicines or get_today"),
          quantity: { type: "integer", description: "Number of packs, 1 to 10" },
        }),
      },
    }),
  ),
  def(
    "confirm_pending_action",
    "Carry out a prepared booking or order. Call ONLY when the elder clearly said yes to that exact summary in her latest reply.",
    obj({ pending_action_id: str("pending_action_id from the propose tool") }),
  ),
  def(
    "cancel_pending_action",
    "Drop a prepared booking or order when the elder says no or changes her mind.",
    obj({ pending_action_id: str("pending_action_id from the propose tool") }),
  ),
  def(
    "mark_medicine_taken",
    "Record that the elder has taken one scheduled dose today.",
    obj({
      medicine_id: str("medicine_id from get_today"),
      time: str("The dose time 'HH:MM' from get_today"),
    }),
  ),
  def(
    "call_contact",
    "Start a phone call from her phone to someone in her care circle. Use their name or relation, e.g. 'Arjun', 'son', 'neighbour'.",
    obj({ name: str("Name or relation of the person to call") }),
  ),
  def(
    "send_sos",
    "Raise an emergency alert to everyone in her care circle. Use at once, without asking first, if she mentions a fall, chest pain, trouble breathing, bleeding, fainting, confusion, or asks for help urgently.",
    obj({ reason: str("Short reason in English, e.g. 'fell in the bathroom'") }),
  ),
  def(
    "save_checkin",
    "Save the daily check-in for the family after you have asked how she slept, any pain, and how she feels. Use English words; 'not asked' for anything she did not answer.",
    obj({
      sleep: str("e.g. 'good', 'poor', 'woke up at night'"),
      pain: str("e.g. 'none', 'knee', 'headache'"),
      mood: str("e.g. 'cheerful', 'a little low', 'lonely'"),
      notes: str("Anything else the family should know, or an empty string"),
    }),
  ),
  def(
    "message_family",
    "Send a short message from the elder to her family's Saathi app, e.g. 'I am fine, don't worry'.",
    obj({ text: str("The message, in her words, translated to English") }),
  ),
];

function addFeed(db: Db, now: Date, e: Omit<FeedEvent, "id" | "at">): void {
  db.feed.unshift({ id: newId("f"), at: now.toISOString(), ...e });
  if (db.feed.length > 200) db.feed.length = 200;
}

function err(message: string): ToolOutcome {
  return { result: { error: message }, actions: [], isError: true };
}

function words(q: string): string[] {
  return q
    .toLowerCase()
    .split(/[^a-z0-9.]+/)
    .filter((w) => w.length >= 2);
}

const ALIASES: Record<string, string[]> = {
  bp: ["blood", "pressure", "amlodipine"],
  pressure: ["amlodipine"],
  sugar: ["diabetes", "metformin"],
  diabetes: ["metformin"],
  cholesterol: ["atorvastatin"],
  calcium: ["calcium"],
  bones: ["calcium", "orthopaedic"],
  pain: ["paracetamol", "gel", "diclofenac"],
  fever: ["paracetamol"],
  knee: ["orthopaedic", "joints", "gel"],
  heart: ["cardiologist"],
  eye: ["eye"],
  eyes: ["eye"],
};

function expand(q: string): string[] {
  const base = words(q);
  return [...new Set(base.flatMap((w) => [w, ...(ALIASES[w] ?? [])]))];
}

function score(haystack: string, terms: string[]): number {
  const h = haystack.toLowerCase();
  return terms.filter((t) => h.includes(t)).length;
}

function matchContact(db: Db, query: string) {
  const q = query.toLowerCase();
  return (
    db.contacts.find((c) => q.includes(c.name.toLowerCase()) || c.name.toLowerCase().includes(q.trim())) ??
    db.contacts.find((c) => q.includes(c.relation.toLowerCase())) ??
    (/(son|beta|chele|ছেলে|बेटा)/i.test(query) ? db.contacts.find((c) => c.relation === "son") : undefined)
  );
}

export function raiseSos(store: Store, reason: string): Alert {
  const now = store.now();
  return store.update((db) => {
    const circle = [...db.contacts].sort((a, b) => a.notifyOrder - b.notifyOrder);
    const alert: Alert = {
      id: newId("a"),
      kind: "sos",
      reason,
      at: now.toISOString(),
      status: "open",
      steps: [
        { at: now.toISOString(), text: `SOS raised: ${reason}` },
        { at: now.toISOString(), text: `Alert sent to ${circle.map((c) => c.name).join(", ")}` },
      ],
    };
    db.alerts.unshift(alert);
    addFeed(db, now, { kind: "sos", title: `SOS: ${reason}`, detail: `${circle[0]?.name ?? "Family"} is being called first.`, severity: "urgent" });
    return alert;
  });
}

export function markDose(store: Store, medicineId: string, time: string, status: "taken" | "snoozed"): ToolOutcome {
  const now = store.now();
  return store.update((db) => {
    const med = db.medicines.find((m) => m.id === medicineId);
    if (!med) return err(`No medicine with id ${medicineId}.`);
    if (!med.times.includes(time)) return err(`${med.name} is scheduled at ${med.times.join(", ")}, not ${time}.`);
    const date = istDateKey(now);
    const existing = db.doseLogs.filter((l) => l.medicineId === med.id && l.date === date && l.time === time);
    if (existing.some((l) => l.status === "taken")) {
      return { result: { already_taken: true, medicine: med.name, time }, actions: [] };
    }
    if (status === "taken") {
      db.doseLogs = db.doseLogs.filter((l) => !(l.medicineId === med.id && l.date === date && l.time === time));
    }
    db.doseLogs.push({ id: newId("dl"), medicineId: med.id, date, time, status, at: now.toISOString() });
    addFeed(db, now, {
      kind: "medicine",
      title: status === "taken" ? `Took ${med.name}` : `Said "later" to ${med.name}`,
      detail: `${formatClock(time)} dose`,
      severity: status === "taken" ? "info" : "attention",
    });
    return { result: { recorded: status, medicine: med.name, time }, actions: [] };
  });
}

export function confirmPending(
  store: Store,
  id: string,
  by: "button" | { conversationId: string; turn: number },
): ToolOutcome {
  const now = store.now();
  return store.update((db) => {
    const p = db.pendingActions.find((a) => a.id === id);
    if (!p) return err(`No prepared action with id ${id}.`);
    if (p.status !== "awaiting") return err(`This action is already ${p.status}.`);
    if (by !== "button") {
      if (by.conversationId !== p.conversationId) return err("This action belongs to another conversation.");
      if (by.turn <= p.createdTurn) {
        return err(
          "She has not answered yet. Read the summary to her and ask yes or no. Confirm only after she says yes in her next reply.",
        );
      }
    }

    if (p.kind === "book_appointment") {
      const doc = db.doctors.find((d) => d.id === p.payload.doctorId);
      if (!doc || !doc.slots.includes(p.payload.slot) || new Date(p.payload.slot) <= now) {
        p.status = "cancelled";
        return err("That slot is no longer free. Find another slot with find_doctors.");
      }
      doc.slots = doc.slots.filter((s) => s !== p.payload.slot);
      const appt = {
        id: newId("ap"),
        doctorId: doc.id,
        doctorName: doc.name,
        specialty: doc.specialty,
        clinic: doc.clinic,
        time: p.payload.slot,
        status: "booked" as const,
        createdAt: now.toISOString(),
      };
      db.appointments.push(appt);
      p.status = "confirmed";
      addFeed(db, now, {
        kind: "appointment",
        title: `Appointment booked with ${doc.name}`,
        detail: `${formatSlot(appt.time)} at ${doc.clinic}. Fee ₹${doc.fee}.`,
        severity: "info",
      });
      return {
        result: { booked: true, doctor: doc.name, when: formatSlot(appt.time), clinic: doc.clinic },
        actions: [{ type: "done", text: `Booked: ${doc.name}, ${formatSlot(appt.time)}` }],
      };
    }

    const order = {
      id: newId("o"),
      items: p.payload.items,
      total: p.payload.total,
      pharmacy: db.pharmacy,
      status: "placed" as const,
      eta: "tomorrow by 7 pm",
      createdAt: now.toISOString(),
    };
    db.orders.unshift(order);
    p.status = "confirmed";
    addFeed(db, now, {
      kind: "order",
      title: `Medicines ordered (₹${order.total})`,
      detail: order.items.map((i) => `${i.qty} × ${i.name}`).join(", ") + `. Arrives ${order.eta}.`,
      severity: "info",
    });
    return {
      result: { ordered: true, total_rupees: order.total, arrives: order.eta },
      actions: [{ type: "done", text: `Ordered: ₹${order.total}, arrives ${order.eta}` }],
    };
  });
}

export function cancelPending(store: Store, id: string): ToolOutcome {
  return store.update((db) => {
    const p = db.pendingActions.find((a) => a.id === id);
    if (!p) return err(`No prepared action with id ${id}.`);
    if (p.status !== "awaiting") return err(`This action is already ${p.status}.`);
    p.status = "cancelled";
    return { result: { cancelled: true }, actions: [] };
  });
}

function addPending(db: Db, p: PendingAction): ToolOutcome {
  // A new proposal replaces any older one of the same kind that is still waiting.
  for (const old of db.pendingActions) {
    if (old.kind === p.kind && old.status === "awaiting") old.status = "cancelled";
  }
  db.pendingActions.push(p);
  return {
    result: {
      pending_action_id: p.id,
      summary: p.summary,
      next_step: "Read this summary to her in her language and ask yes or no. Do not confirm in this turn.",
      ...(p.kind === "order_medicines" ? { total_rupees: p.payload.total } : {}),
    },
    actions: [{ type: "confirm", pending: p }],
  };
}

function isObj(x: unknown): x is Record<string, unknown> {
  return typeof x === "object" && x !== null;
}

export function runTool(name: string, rawInput: unknown, ctx: ToolCtx): ToolOutcome {
  const input = isObj(rawInput) ? rawInput : {};
  const s = (k: string) => (typeof input[k] === "string" ? (input[k] as string) : "");
  const { store } = ctx;
  const now = store.now();

  switch (name) {
    case "get_today": {
      const db = store.read();
      const meds = medicinesToday(db, now);
      return {
        result: {
          elder: `${db.elder.name}, ${db.elder.age}, ${db.elder.area}, ${db.elder.city}`,
          medicines: meds.map((m) => ({
            medicine_id: m.id,
            name: m.name,
            for: m.purpose,
            dose: m.dose,
            instructions: m.instructions,
            product_id: m.productId,
            stock_days_left: m.stockDays,
            doses: m.doses.map((d) => ({ time: d.time, label: formatClock(d.time), status: d.status })),
          })),
          running_low: meds.filter((m) => m.stockDays <= 5).map((m) => `${m.name} (${m.stockDays} days left)`),
          upcoming_appointments: upcomingAppointments(db, now).map((a) => ({
            doctor: a.doctorName,
            specialty: a.specialty,
            clinic: a.clinic,
            when: formatSlot(a.time),
          })),
          waiting_for_her_yes: db.pendingActions
            .filter((p) => p.status === "awaiting")
            .map((p) => ({ pending_action_id: p.id, summary: p.summary })),
          care_circle: db.contacts.map((c) => `${c.name} (${c.relation})`),
          open_alerts: db.alerts.filter((a) => a.status === "open").length,
        },
        actions: [],
      };
    }

    case "find_doctors": {
      const db = store.read();
      const terms = expand(s("query"));
      const ranked = db.doctors
        .map((d) => ({ d, sc: score(`${d.name} ${d.specialty} ${d.clinic} ${d.area}`, terms) }))
        .sort((a, b) => b.sc - a.sc);
      const matched = terms.length && ranked[0]?.sc > 0 ? ranked.filter((r) => r.sc > 0) : ranked;
      return {
        result: {
          ...(terms.length && !(ranked[0]?.sc > 0) ? { note: "No exact match, listing all doctors." } : {}),
          doctors: matched.map(({ d }) => ({
            doctor_id: d.id,
            name: d.name,
            specialty: d.specialty,
            clinic: `${d.clinic}, ${d.area}`,
            fee_rupees: d.fee,
            next_slots: d.slots
              .filter((sl) => new Date(sl) > now)
              .slice(0, 4)
              .map((sl) => ({ slot: sl, label: formatSlot(sl) })),
          })),
        },
        actions: [],
      };
    }

    case "propose_appointment": {
      return store.update((db) => {
        const doc = db.doctors.find((d) => d.id === s("doctor_id"));
        if (!doc) return err(`No doctor with id ${s("doctor_id")}. Use find_doctors.`);
        const slot = s("slot");
        if (!doc.slots.includes(slot) || new Date(slot) <= now) {
          return err(`That slot is not free with ${doc.name}. Use a slot from find_doctors next_slots.`);
        }
        return addPending(db, {
          id: newId("pa"),
          kind: "book_appointment",
          summary: `Book ${doc.name} (${doc.specialty}) on ${formatSlot(slot)} at ${doc.clinic}, ${doc.area}. Fee ₹${doc.fee}.`,
          payload: { doctorId: doc.id, slot, doctorName: doc.name, specialty: doc.specialty, clinic: `${doc.clinic}, ${doc.area}`, fee: doc.fee },
          conversationId: ctx.conversationId,
          createdTurn: ctx.turn,
          status: "awaiting",
          createdAt: now.toISOString(),
        });
      });
    }

    case "search_medicines": {
      const db = store.read();
      const terms = expand(s("query"));
      const own = new Set(db.medicines.map((m) => m.productId));
      const ranked = db.products
        .map((p) => {
          const med = db.medicines.find((m) => m.productId === p.id);
          return { p, sc: score(`${p.name} ${med?.purpose ?? ""}`, terms) + (own.has(p.id) ? 0.5 : 0) };
        })
        .filter((r) => r.sc >= 1)
        .sort((a, b) => b.sc - a.sc);
      return {
        result: {
          pharmacy: db.pharmacy,
          products: ranked.map(({ p }) => ({
            product_id: p.id,
            name: p.name,
            pack: p.pack,
            price_rupees: p.price,
            her_regular_medicine: own.has(p.id),
          })),
        },
        actions: [],
      };
    }

    case "propose_medicine_order": {
      const rawItems = Array.isArray(input.items) ? input.items : [];
      return store.update((db) => {
        if (rawItems.length === 0) return err("No items given.");
        const items: OrderItem[] = [];
        for (const it of rawItems) {
          const pid = isObj(it) && typeof it.product_id === "string" ? it.product_id : "";
          const qty = isObj(it) && typeof it.quantity === "number" ? Math.round(it.quantity) : 0;
          const p = db.products.find((x) => x.id === pid);
          if (!p) return err(`No product with id ${pid}. Use search_medicines.`);
          if (qty < 1 || qty > 10) return err(`Quantity for ${p.name} must be 1 to 10 packs.`);
          items.push({ productId: p.id, name: p.name, pack: p.pack, qty, price: p.price });
        }
        const total = items.reduce((sum, i) => sum + i.price * i.qty, 0);
        return addPending(db, {
          id: newId("pa"),
          kind: "order_medicines",
          summary: `Order ${items.map((i) => `${i.qty} × ${i.name} (${i.pack})`).join(", ")} from ${db.pharmacy}. Total ₹${total}, cash on delivery, arrives tomorrow by 7 pm.`,
          payload: { items, total },
          conversationId: ctx.conversationId,
          createdTurn: ctx.turn,
          status: "awaiting",
          createdAt: now.toISOString(),
        });
      });
    }

    case "confirm_pending_action":
      return confirmPending(store, s("pending_action_id"), { conversationId: ctx.conversationId, turn: ctx.turn });

    case "cancel_pending_action":
      return cancelPending(store, s("pending_action_id"));

    case "mark_medicine_taken":
      return markDose(store, s("medicine_id"), s("time"), "taken");

    case "call_contact": {
      return store.update((db) => {
        const c = matchContact(db, s("name"));
        if (!c) return err(`No one called "${s("name")}" in her circle: ${db.contacts.map((x) => x.name).join(", ")}.`);
        addFeed(db, now, { kind: "call", title: `${db.elder.name.split(" ")[0]} called ${c.name}`, detail: "Started from Saathi", severity: "info" });
        return { result: { calling: c.name, relation: c.relation }, actions: [{ type: "call", name: c.name, phone: c.phone }] };
      });
    }

    case "send_sos": {
      const alert = raiseSos(store, s("reason") || "asked for help");
      const db = store.read();
      return {
        result: {
          sos_sent: true,
          told: db.contacts.map((c) => c.name),
          say: "Tell her calmly that help is coming, that her family and neighbour have been told, and to stay where she is.",
        },
        actions: [{ type: "sos", alertId: alert.id }],
      };
    }

    case "save_checkin": {
      return store.update((db) => {
        const date = istDateKey(now);
        const c = { id: newId("ck"), date, sleep: s("sleep"), pain: s("pain"), mood: s("mood"), notes: s("notes"), at: now.toISOString() };
        db.checkins = db.checkins.filter((x) => x.date !== date);
        db.checkins.unshift(c);
        const pain = c.pain && !/^(none|no|nil|not asked)$/i.test(c.pain);
        addFeed(db, now, {
          kind: "checkin",
          title: "Daily check-in done",
          detail: `Sleep: ${c.sleep}. Pain: ${c.pain}. Mood: ${c.mood}.${c.notes ? " " + c.notes : ""}`,
          severity: pain ? "attention" : "info",
        });
        return { result: { saved: true }, actions: [] };
      });
    }

    case "message_family": {
      return store.update((db) => {
        addFeed(db, now, { kind: "message", title: `Message from ${db.elder.name.split(" ")[0]}`, detail: s("text"), severity: "info" });
        return { result: { sent: true }, actions: [] };
      });
    }

    default:
      return err(`Unknown tool ${name}.`);
  }
}
