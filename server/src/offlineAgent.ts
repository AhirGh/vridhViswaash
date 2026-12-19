import type { Lang } from "./types.js";
import type { AgentReply } from "./agent.js";
import { runTool, confirmPending, cancelPending, type ToolCtx, type ClientAction } from "./tools.js";
import { formatClock, formatSlot } from "./time.js";
import { medicinesToday } from "./views.js";

/**
 * Keyword assistant used when no Claude key is set or the Claude call fails.
 * It covers the core tasks so a demo (or a bad network day) still works.
 */

type T = Record<Lang, string>;
const fill = (t: string, vars: Record<string, string | number>) =>
  t.replace(/\{(\w+)\}/g, (_, k: string) => String(vars[k] ?? ""));

const TXT = {
  help: {
    en: "I can book a doctor, order your medicines, tell you today's medicines, call {family}, or send help. What would you like?",
    hi: "मैं डॉक्टर की बुकिंग कर सकती हूँ, दवाइयाँ मँगा सकती हूँ, आज की दवाइयाँ बता सकती हूँ, {family} को फ़ोन कर सकती हूँ, या मदद बुला सकती हूँ। आप क्या चाहेंगी?",
    bn: "আমি ডাক্তার বুক করতে পারি, ওষুধ আনিয়ে দিতে পারি, আজকের ওষুধ বলে দিতে পারি, {family}-কে ফোন করতে পারি, বা সাহায্য ডাকতে পারি। কী করব বলুন?",
  },
  calling: { en: "Calling {name} now.", hi: "{name} को फ़ोन लगा रही हूँ।", bn: "{name}-কে ফোন করছি।" },
  sos: {
    en: "I have sent an alert to {names}. Help is coming. Please stay where you are.",
    hi: "मैंने {names} को खबर कर दी है। मदद आ रही है। आप वहीं रहिए।",
    bn: "আমি {names}-কে খবর দিয়েছি। সাহায্য আসছে। আপনি যেখানে আছেন সেখানেই থাকুন।",
  },
  proposeDoctor: {
    en: "{doctor}, {specialty}, is free on {when} at {clinic}. The fee is ₹{fee}. Shall I book it? Please say yes or no.",
    hi: "{doctor} ({specialty}) {when} को {clinic} में खाली हैं। फ़ीस ₹{fee} है। क्या मैं बुक कर दूँ? हाँ या ना बोलिए।",
    bn: "{doctor} ({specialty}) {when}-এ {clinic}-এ ফাঁকা আছেন। ফি ₹{fee}। বুক করে দেব? হ্যাঁ বা না বলুন।",
  },
  proposeOrder: {
    en: "I will order {items}. Total ₹{total}, it arrives tomorrow by 7 pm. Shall I order? Please say yes or no.",
    hi: "मैं {items} मँगा दूँगी। कुल ₹{total}, कल शाम 7 बजे तक आ जाएगी। मँगा दूँ? हाँ या ना बोलिए।",
    bn: "আমি {items} আনিয়ে দেব। মোট ₹{total}, কাল সন্ধ্যা ৭টার মধ্যে আসবে। অর্ডার করব? হ্যাঁ বা না বলুন।",
  },
  booked: {
    en: "Done. Your appointment with {doctor} is booked for {when}. I have told your family.",
    hi: "हो गया। {doctor} के साथ {when} की बुकिंग हो गई है। मैंने परिवार को बता दिया है।",
    bn: "হয়ে গেছে। {doctor}-এর সঙ্গে {when}-এ অ্যাপয়েন্টমেন্ট বুক হয়েছে। পরিবারকে জানিয়ে দিয়েছি।",
  },
  ordered: {
    en: "Done. Your medicines are ordered and will arrive tomorrow by 7 pm.",
    hi: "हो गया। आपकी दवाइयाँ मँगा दी हैं, कल शाम 7 बजे तक आ जाएँगी।",
    bn: "হয়ে গেছে। ওষুধ অর্ডার করা হয়েছে, কাল সন্ধ্যা ৭টার মধ্যে আসবে।",
  },
  cancelled: { en: "Okay, I have not done it.", hi: "ठीक है, मैंने रद्द कर दिया।", bn: "ঠিক আছে, বাতিল করে দিলাম।" },
  failed: { en: "Sorry, that could not be done. {why}", hi: "माफ़ कीजिए, यह नहीं हो पाया। {why}", bn: "দুঃখিত, এটা করা গেল না। {why}" },
  medsToday: { en: "Your medicines today: {list}.", hi: "आज की दवाइयाँ: {list}।", bn: "আজকের ওষুধ: {list}।" },
  taken: {
    en: "Good. I have noted {names} as taken.",
    hi: "अच्छा। मैंने {names} लेना दर्ज कर लिया।",
    bn: "ভালো। {names} খাওয়া হয়েছে বলে লিখে রাখলাম।",
  },
  noneDue: { en: "There is no medicine due right now.", hi: "अभी कोई दवा बाकी नहीं है।", bn: "এখন কোনো ওষুধ বাকি নেই।" },
  fine: {
    en: "I have told your family that you are fine.",
    hi: "मैंने आपके परिवार को बता दिया कि आप ठीक हैं।",
    bn: "আপনার পরিবারকে জানিয়ে দিলাম যে আপনি ভালো আছেন।",
  },
} satisfies Record<string, T>;

const STATUS: Record<string, T> = {
  taken: { en: "taken", hi: "ले ली", bn: "খাওয়া হয়েছে" },
  due: { en: "not taken yet", hi: "अभी लेनी है", bn: "এখনও খাওয়া হয়নি" },
  upcoming: { en: "later today", hi: "बाद में", bn: "পরে" },
  snoozed: { en: "reminding again soon", hi: "फिर याद दिलाऊँगी", bn: "আবার মনে করাব" },
};

const YES = ["yes", "yeah", "yep", "ok", "okay", "haan", "haa", "han", "ha", "ji", "jee", "theek", "thik", "sure", "hya", "hyan",
  "হ্যাঁ", "হ্যা", "হাঁ", "হুঁ", "ঠিক", "আচ্ছা", "হ্যাঁ,", "हाँ", "हां", "हा", "जी", "ठीक"];
const NO = ["no", "nope", "nahi", "nahin", "na", "naa", "mat", "cancel", "না", "নাহ", "নেহি", "নাহি", "नहीं", "नही", "ना", "मत"];
const WEAK_NO = ["na", "naa", "ना"];
const SOS_STRONG = ["bachao", "bachaao", "emergency", "fell", "fall down", "chest pain", "can't breathe", "cannot breathe",
  "বাঁচাও", "পড়ে গেছি", "বুকে ব্যথা", "বুকে ব্যাথা", "बचाओ", "गिर गई", "गिर गया", "सीने में दर्द"];
const SOS_WEAK = ["help", "সাহায্য", "मदद"];
const CALL = ["call", "phone", "ring", "ফোন", "কল", "फ़ोन", "फोन", "कॉल"];
const TAKEN = ["taken", "took", "kha li", "kha liya", "le li", "খেয়েছি", "খেয়ে নিয়েছি", "खा ली", "ले ली", "खा लिया"];
const ORDER = ["order", "mangao", "manga", "mangwa", "buy", "অর্ডার", "আনিয়ে", "আনাও", "মঙ্গা", "मंगा", "मँगा", "ऑर्डर"];
const DOCTOR = ["doctor", "dr ", "dr.", "appointment", "daktar", "ডাক্তার", "অ্যাপয়েন্টমেন্ট", "डॉक्टर", "डाक्टर", "अपॉइंटमेंट"];
const MEDS = ["medicine", "tablet", "dawai", "dawa", "goli", "ওষুধ", "ঔষধ", "दवा", "दवाई", "गोली"];
const FINE = ["i am fine", "i'm fine", "i am ok", "theek hoon", "thik hu", "ভালো আছি", "ঠিক আছি", "ठीक हूँ", "ठीक हूं"];

const SPECIALTY_HINTS: [string[], string][] = [
  [["knee", "joint", "bone", "হাঁটু", "হাড়", "घुटन", "हड्डी"], "knee"],
  [["heart", "pressure", "bp", "হার্ট", "প্রেশার", "दिल", "प्रेशर"], "heart"],
  [["eye", "চোখ", "आँख", "आंख"], "eye"],
];

const has = (text: string, list: string[]) => list.some((k) => text.includes(k));
const tokens = (text: string) => text.split(/[\s,.!?।]+/).filter(Boolean);

function describeOutcomeError(result: Record<string, unknown>): string {
  return typeof result.error === "string" ? result.error : "";
}

export function offlineTurn(rawText: string, lang: Lang, ctx: ToolCtx): AgentReply {
  const text = rawText.toLowerCase().trim();
  const db = ctx.store.read();
  const family = db.contacts.find((c) => c.role === "family") ?? db.contacts[0];
  const say = (t: T, vars: Record<string, string | number> = {}) => fill(t[lang], vars);
  const reply = (r: string, actions: ClientAction[] = []): AgentReply => ({ reply: r, actions, mode: "offline" });

  // 1. Answer to a prepared booking or order
  const pending = db.pendingActions.find((p) => p.status === "awaiting" && p.conversationId === ctx.conversationId);
  if (pending) {
    const toks = tokens(text);
    const yes = toks.some((t) => YES.includes(t));
    // A trailing "na" in Hindi is often emphasis ("haan kar do na" = "yes, please do"),
    // so a weak "na" only counts as no when there is no yes word.
    const strongNo = toks.some((t) => NO.includes(t) && !WEAK_NO.includes(t));
    const weakNo = toks.some((t) => WEAK_NO.includes(t));
    if (strongNo || (weakNo && !yes)) {
      cancelPending(ctx.store, pending.id);
      return reply(say(TXT.cancelled));
    }
    if (yes) {
      const out = confirmPending(ctx.store, pending.id, { conversationId: ctx.conversationId, turn: ctx.turn });
      if (out.isError) return reply(say(TXT.failed, { why: describeOutcomeError(out.result) }));
      if (pending.kind === "book_appointment") {
        const doc = db.doctors.find((d) => d.id === pending.payload.doctorId);
        return reply(say(TXT.booked, { doctor: doc?.name ?? "", when: formatSlot(pending.payload.slot, lang) }), out.actions);
      }
      return reply(say(TXT.ordered), out.actions);
    }
  }

  const sos = () => {
    const out = runTool("send_sos", { reason: rawText.slice(0, 80) || "asked for help" }, ctx);
    return reply(say(TXT.sos, { names: db.contacts.map((c) => c.name).join(", ") }), out.actions);
  };

  // 2. Emergency first
  if (has(text, SOS_STRONG)) return sos();

  // 3. Call someone
  if (has(text, CALL)) {
    let out = runTool("call_contact", { name: text }, ctx);
    if (out.isError && family) out = runTool("call_contact", { name: family.name }, ctx);
    const a = out.actions[0];
    if (a?.type === "call") return reply(say(TXT.calling, { name: a.name }), out.actions);
  }

  // 4. "I took my medicine"
  if (has(text, TAKEN)) {
    const due = medicinesToday(db, ctx.store.now()).flatMap((m) =>
      m.doses.filter((d) => d.status === "due" || d.status === "snoozed").map((d) => ({ m, d })),
    );
    if (due.length === 0) return reply(say(TXT.noneDue));
    for (const { m, d } of due) runTool("mark_medicine_taken", { medicine_id: m.id, time: d.time }, ctx);
    return reply(say(TXT.taken, { names: [...new Set(due.map((x) => x.m.name))].join(", ") }));
  }

  // 5. Order medicines
  if (has(text, ORDER)) {
    const found = runTool("search_medicines", { query: text }, ctx).result.products as { product_id: string }[];
    let productIds = found.length ? [found[0].product_id] : [];
    if (productIds.length === 0) productIds = db.medicines.filter((m) => m.stockDays <= 5).map((m) => m.productId);
    if (productIds.length === 0) productIds = [db.medicines[0].productId];
    const out = runTool("propose_medicine_order", { items: productIds.map((id) => ({ product_id: id, quantity: 2 })) }, ctx);
    if (out.isError) return reply(say(TXT.failed, { why: describeOutcomeError(out.result) }));
    const a = out.actions[0];
    if (a?.type === "confirm" && a.pending.kind === "order_medicines") {
      const items = a.pending.payload.items.map((i) => `${i.qty} × ${i.name}`).join(", ");
      return reply(say(TXT.proposeOrder, { items, total: a.pending.payload.total }), out.actions);
    }
  }

  // 6. Doctor
  if (has(text, DOCTOR) || SPECIALTY_HINTS.some(([k]) => has(text, k) && has(text, ["pain", "ব্যথা", "দেখা", "दर्द", "दिखा"]))) {
    const hint = SPECIALTY_HINTS.find(([k]) => has(text, k))?.[1] ?? "";
    const docs = runTool("find_doctors", { query: hint }, ctx).result.doctors as {
      doctor_id: string;
      next_slots: { slot: string }[];
    }[];
    const pick = docs.find((d) => d.next_slots.length > 0);
    if (pick) {
      const out = runTool("propose_appointment", { doctor_id: pick.doctor_id, slot: pick.next_slots[0].slot }, ctx);
      const doc = db.doctors.find((d) => d.id === pick.doctor_id)!;
      return reply(
        say(TXT.proposeDoctor, {
          doctor: doc.name,
          specialty: doc.specialty,
          when: formatSlot(pick.next_slots[0].slot, lang),
          clinic: doc.clinic,
          fee: doc.fee,
        }),
        out.actions,
      );
    }
  }

  // 7. Today's medicines
  if (has(text, MEDS)) {
    const list = medicinesToday(db, ctx.store.now())
      .flatMap((m) => m.doses.map((d) => `${m.name}, ${formatClock(d.time, lang)}: ${STATUS[d.status][lang]}`))
      .join(lang === "en" ? ". " : "। ");
    return reply(say(TXT.medsToday, { list }));
  }

  // 8. "I am fine"
  if (has(text, FINE)) {
    runTool("message_family", { text: "I am fine." }, ctx);
    return reply(say(TXT.fine));
  }

  // 9. A bare "help" with nothing else matched
  if (has(text, SOS_WEAK)) return sos();

  return reply(say(TXT.help, { family: family?.name ?? "" }));
}
