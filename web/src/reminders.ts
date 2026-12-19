import { LocalNotifications, type LocalNotificationSchema } from "@capacitor/local-notifications";
import type { Lang, MedicineToday } from "./api";
import { fmtClock, t } from "./i18n";
import { isNativeApp } from "./platform";

const CHANNEL = "medicines";
const DAYS_AHEAD = 7;
const ID_BASE = 1000;

/** IST date `days` from today, at hh:mm IST, as a Date. */
function istAt(days: number, hhmm: string, now = new Date()): Date {
  const key = new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Kolkata" }).format(new Date(now.getTime() + days * 86_400_000));
  const [y, m, d] = key.split("-").map(Number);
  const [hh, mm] = hhmm.split(":").map(Number);
  return new Date(Date.UTC(y, m - 1, d, hh, mm) - 330 * 60_000);
}

/**
 * Medicine alarms on the phone, so they ring even when Saathi is closed.
 * One-shot notifications for each dose time over the next 7 days (repeating ones can be
 * delayed by Android's Doze mode); rescheduled every time the app opens.
 */
export async function scheduleMedicineReminders(meds: MedicineToday[], lang: Lang): Promise<number> {
  if (!isNativeApp()) return 0;

  let perm = await LocalNotifications.checkPermissions();
  if (perm.display !== "granted") perm = await LocalNotifications.requestPermissions();
  if (perm.display !== "granted") return 0;

  await LocalNotifications.createChannel({
    id: CHANNEL,
    name: "Medicine reminders",
    description: "Rings when it is time for a medicine",
    importance: 5,
    visibility: 1,
    vibration: true,
  });

  const pending = await LocalNotifications.getPending();
  const ours = pending.notifications.filter((n) => n.id >= ID_BASE && n.id < ID_BASE + 1000);
  if (ours.length) await LocalNotifications.cancel({ notifications: ours.map((n) => ({ id: n.id })) });

  const byTime = new Map<string, string[]>();
  for (const m of meds) for (const time of m.times) byTime.set(time, [...(byTime.get(time) ?? []), m.name]);
  const times = [...byTime.keys()].sort();

  const now = new Date();
  const notifications: LocalNotificationSchema[] = [];
  for (let day = 0; day < DAYS_AHEAD; day++) {
    times.forEach((time, i) => {
      const at = istAt(day, time, now);
      if (at <= now) return;
      notifications.push({
        id: ID_BASE + day * 20 + i,
        channelId: CHANNEL,
        title: `${t(lang, "reminderTitle")} · ${fmtClock(lang, time)}`,
        body: `${byTime.get(time)!.join(", ")}. ${t(lang, "reminderOpen")}`,
        schedule: { at, allowWhileIdle: true },
        extra: { time },
      });
    });
  }
  if (notifications.length) await LocalNotifications.schedule({ notifications });
  return notifications.length;
}

export async function exactAlarmsAllowed(): Promise<boolean | null> {
  if (!isNativeApp()) return null;
  try {
    return (await LocalNotifications.checkExactNotificationSetting()).exact_alarm === "granted";
  } catch {
    return null;
  }
}

export async function openExactAlarmSettings(): Promise<void> {
  if (isNativeApp()) await LocalNotifications.changeExactNotificationSetting();
}
