import type { Lang } from "./api";

const LOCALE: Record<Lang, string> = { en: "en-IN", hi: "hi-IN", bn: "bn-IN" };
export const LANG_LABEL: Record<Lang, string> = { en: "English", hi: "हिन्दी", bn: "বাংলা" };

const S = {
  morning: { en: "Good morning,", hi: "सुप्रभात,", bn: "সুপ্রভাত," },
  afternoon: { en: "Good afternoon,", hi: "नमस्ते,", bn: "নমস্কার," },
  evening: { en: "Good evening,", hi: "शुभ संध्या,", bn: "শুভ সন্ধ্যা," },
  tapAndSpeak: { en: "Tap and speak", hi: "दबाइए और बोलिए", bn: "চাপুন আর বলুন" },
  tryHint: {
    en: "Try: “Call {family}” or “Book a doctor”",
    hi: "बोलिए: “{family} को फ़ोन करो” या “डॉक्टर बुक करो”",
    bn: "বলুন: “{family}-কে ফোন করো” বা “ডাক্তার দেখাতে চাই”",
  },
  next: { en: "Next", hi: "अगली दवा", bn: "পরের ওষুধ" },
  dueNow: { en: "Due now", hi: "अभी लेनी है", bn: "এখন খাওয়ার সময়" },
  taken: { en: "Taken", hi: "ले ली", bn: "খেয়েছি" },
  later: { en: "Later", hi: "बाद में", bn: "পরে" },
  allDone: { en: "All medicines done for today", hi: "आज की सारी दवाइयाँ हो गईं", bn: "আজকের সব ওষুধ খাওয়া হয়ে গেছে" },
  call: { en: "Call {name}", hi: "{name} को फ़ोन", bn: "{name}-কে ফোন" },
  bookDoctor: { en: "Book a doctor", hi: "डॉक्टर बुक करें", bn: "ডাক্তার দেখান" },
  askDoctor: { en: "I want to see a doctor", hi: "मुझे डॉक्टर को दिखाना है", bn: "আমি ডাক্তার দেখাতে চাই" },
  sosHold: { en: "SOS · hold for 3 seconds", hi: "SOS · 3 सेकंड दबाकर रखें", bn: "SOS · ৩ সেকেন্ড চেপে ধরুন" },
  sosKeep: { en: "Keep holding…", hi: "दबाए रखें…", bn: "চেপে ধরে থাকুন…" },
  sosSent: {
    en: "Help is on the way. Calling {name} now.",
    hi: "मदद आ रही है। {name} को फ़ोन लगा रहे हैं।",
    bn: "সাহায্য আসছে। {name}-কে ফোন করা হচ্ছে।",
  },
  sosToldAll: { en: "Your family, neighbour and responder have been told.", hi: "परिवार, पड़ोसी और सहायक को खबर कर दी गई है।", bn: "পরিবার, প্রতিবেশী আর সহায়ককে খবর দেওয়া হয়েছে।" },
  sosFailed: { en: "Could not reach Saathi. Calling {name} directly.", hi: "साथी से जुड़ नहीं पाए। सीधे {name} को फ़ोन लगा रहे हैं।", bn: "সাথীর সঙ্গে যোগাযোগ হল না। সরাসরি {name}-কে ফোন করা হচ্ছে।" },
  close: { en: "Close", hi: "बंद करें", bn: "বন্ধ করুন" },
  talkTitle: { en: "Talk to Saathi", hi: "साथी से बात", bn: "সাথীর সঙ্গে কথা" },
  listening: { en: "Saathi is listening", hi: "साथी सुन रही है", bn: "সাথী শুনছে" },
  thinking: { en: "Saathi is thinking", hi: "साथी सोच रही है", bn: "সাথী ভাবছে" },
  speaking: { en: "Saathi is speaking", hi: "साथी बोल रही है", bn: "সাথী বলছে" },
  tapMic: { en: "Tap the mic and speak", hi: "माइक दबाकर बोलिए", bn: "মাইক চেপে কথা বলুন" },
  speakSlower: { en: "Speak slower", hi: "धीरे बोलो", bn: "আস্তে বলো" },
  speakNormal: { en: "Normal speed", hi: "सामान्य गति", bn: "স্বাভাবিক গতি" },
  talkToPerson: { en: "Talk to a person", hi: "इंसान से बात", bn: "মানুষের সঙ্গে কথা" },
  typeHere: { en: "Or type here", hi: "या यहाँ लिखिए", bn: "অথবা এখানে লিখুন" },
  send: { en: "Send", hi: "भेजें", bn: "পাঠান" },
  greeting: {
    en: "Namaste {name}. How can I help you?",
    hi: "नमस्ते {name} जी। मैं आपकी क्या मदद करूँ?",
    bn: "নমস্কার {name}। আমি আপনার কী সাহায্য করতে পারি?",
  },
  noSpeech: {
    en: "Voice is not available in this browser. Use Chrome on an Android phone, or type below.",
    hi: "इस ब्राउज़र में आवाज़ नहीं चलती। Android फ़ोन पर Chrome खोलिए, या नीचे लिखिए।",
    bn: "এই ব্রাউজারে ভয়েস চলে না। Android ফোনে Chrome খুলুন, অথবা নিচে লিখুন।",
  },
  micBlocked: {
    en: "The microphone is blocked. Allow it in the browser, or type below.",
    hi: "माइक बंद है। ब्राउज़र में अनुमति दीजिए, या नीचे लिखिए।",
    bn: "মাইক বন্ধ আছে। ব্রাউজারে অনুমতি দিন, অথবা নিচে লিখুন।",
  },
  confirmTitle: { en: "Shall I do this?", hi: "क्या मैं यह कर दूँ?", bn: "এটা করে দেব?" },
  yesDoIt: { en: "Yes, do it", hi: "हाँ, कर दो", bn: "হ্যাঁ, করো" },
  no: { en: "No", hi: "नहीं", bn: "না" },
  fee: { en: "Fee", hi: "फ़ीस", bn: "ফি" },
  total: { en: "Total", hi: "कुल", bn: "মোট" },
  doneBooked: { en: "Done. It is booked.", hi: "हो गया। बुकिंग हो गई।", bn: "হয়ে গেছে। বুক করা হয়েছে।" },
  doneOrdered: { en: "Done. Your medicines are ordered.", hi: "हो गया। दवाइयाँ मँगा दी हैं।", bn: "হয়ে গেছে। ওষুধ অর্ডার করা হয়েছে।" },
  cancelled: { en: "Okay, I have not done it.", hi: "ठीक है, रद्द कर दिया।", bn: "ঠিক আছে, বাতিল করলাম।" },
  couldNot: { en: "Sorry, that could not be done.", hi: "माफ़ कीजिए, यह नहीं हो पाया।", bn: "দুঃখিত, এটা করা গেল না।" },
  noting: { en: "Saathi is noting for the family", hi: "साथी परिवार के लिए लिख रही है", bn: "সাথী পরিবারের জন্য লিখে রাখছে" },
  calling: { en: "Calling {name}…", hi: "{name} को फ़ोन लग रहा है…", bn: "{name}-কে ফোন করা হচ্ছে…" },
  offline: { en: "Simple mode (no AI key)", hi: "सरल मोड (AI कुंजी नहीं)", bn: "সহজ মোড (AI কী নেই)" },
  serverDown: { en: "Cannot reach Saathi. Check the internet.", hi: "साथी से जुड़ नहीं पा रहे। इंटरनेट देखिए।", bn: "সাথীর সঙ্গে যোগাযোগ হচ্ছে না। ইন্টারনেট দেখুন।" },
  home: { en: "Home", hi: "होम", bn: "হোম" },
  reminderTitle: { en: "Time for your medicine", hi: "दवा का समय हो गया", bn: "ওষুধ খাওয়ার সময় হয়েছে" },
  reminderOpen: { en: "Open Saathi and tap Taken", hi: "साथी खोलकर 'ले ली' दबाइए", bn: "সাথী খুলে 'খেয়েছি' চাপুন" },
  settings: { en: "Settings", hi: "सेटिंग", bn: "সেটিংস" },
  familyView: { en: "Family view", hi: "परिवार का दृश्य", bn: "পরিবারের দিক" },
} satisfies Record<string, Record<Lang, string>>;

export type Key = keyof typeof S;

export function t(lang: Lang, key: Key, vars: Record<string, string | number> = {}): string {
  return S[key][lang].replace(/\{(\w+)\}/g, (_, k: string) => String(vars[k] ?? ""));
}

export function greetingKey(date = new Date()): Key {
  const h = Number(new Intl.DateTimeFormat("en-GB", { timeZone: "Asia/Kolkata", hour: "numeric", hourCycle: "h23" }).format(date));
  return h < 12 ? "morning" : h < 17 ? "afternoon" : "evening";
}

export function fmtDate(lang: Lang, date = new Date()): string {
  return new Intl.DateTimeFormat(LOCALE[lang], { timeZone: "Asia/Kolkata", weekday: "long", day: "numeric", month: "long" }).format(date);
}

export function fmtClock(lang: Lang, hhmm: string): string {
  const [h, m] = hhmm.split(":").map(Number);
  return new Intl.DateTimeFormat(LOCALE[lang], { hour: "numeric", minute: "2-digit", hour12: true, timeZone: "UTC" }).format(
    new Date(Date.UTC(2026, 0, 1, h, m)),
  );
}

export function fmtSlot(lang: Lang, iso: string): string {
  return new Intl.DateTimeFormat(LOCALE[lang], {
    timeZone: "Asia/Kolkata",
    weekday: "short",
    day: "numeric",
    month: "short",
    hour: "numeric",
    minute: "2-digit",
    hour12: true,
  }).format(new Date(iso));
}

export function speechLocale(lang: Lang): string {
  return LOCALE[lang];
}
