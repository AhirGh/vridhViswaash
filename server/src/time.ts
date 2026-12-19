import type { Lang } from "./types.js";

const TZ = "Asia/Kolkata";
const IST_OFFSET_MIN = 330;

function part(date: Date, opts: Intl.DateTimeFormatOptions): string {
  return new Intl.DateTimeFormat("en-GB", { timeZone: TZ, ...opts }).format(date);
}

/** IST calendar date "YYYY-MM-DD" */
export function istDateKey(date: Date): string {
  const y = part(date, { year: "numeric" });
  const m = part(date, { month: "2-digit" });
  const d = part(date, { day: "2-digit" });
  return `${y}-${m}-${d}`;
}

/** IST clock time "HH:MM" (24h) */
export function istTime(date: Date): string {
  return part(date, { hour: "2-digit", minute: "2-digit", hourCycle: "h23" });
}

/** The instant at IST date `dateKey` and time `hhmm` */
export function fromIst(dateKey: string, hhmm: string): Date {
  const [y, m, d] = dateKey.split("-").map(Number);
  const [hh, mm] = hhmm.split(":").map(Number);
  return new Date(Date.UTC(y, m - 1, d, hh, mm) - IST_OFFSET_MIN * 60_000);
}

/** IST date key `days` days after `date` */
export function addDaysKey(date: Date, days: number): string {
  return istDateKey(new Date(date.getTime() + days * 86_400_000));
}

const LOCALE: Record<Lang, string> = { en: "en-IN", hi: "hi-IN", bn: "bn-IN" };

/** "Mon 22 Dec, 10:30 am" in the elder's language */
export function formatSlot(iso: string, lang: Lang = "en"): string {
  return new Intl.DateTimeFormat(LOCALE[lang], {
    timeZone: TZ,
    weekday: "short",
    day: "numeric",
    month: "short",
    hour: "numeric",
    minute: "2-digit",
    hour12: true,
  }).format(new Date(iso));
}

/** "8:00 pm" from "20:00" */
export function formatClock(hhmm: string, lang: Lang = "en"): string {
  return new Intl.DateTimeFormat(LOCALE[lang], {
    timeZone: TZ,
    hour: "numeric",
    minute: "2-digit",
    hour12: true,
  }).format(fromIst("2026-01-01", hhmm));
}

/** "Friday, 18 December 2026, 8:05 pm" for the model's context */
export function describeNow(date: Date): string {
  return new Intl.DateTimeFormat("en-IN", {
    timeZone: TZ,
    weekday: "long",
    day: "numeric",
    month: "long",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
    hour12: true,
  }).format(date);
}
