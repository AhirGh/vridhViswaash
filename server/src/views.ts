import type { Db, Medicine } from "./types.js";
import { istDateKey, istTime } from "./time.js";

export type DoseStatus = "taken" | "snoozed" | "due" | "upcoming";

export interface MedicineToday extends Medicine {
  doses: { time: string; status: DoseStatus }[];
}

export function medicinesToday(db: Db, now: Date): MedicineToday[] {
  const today = istDateKey(now);
  const clock = istTime(now);
  return db.medicines.map((m) => ({
    ...m,
    doses: m.times.map((time) => {
      const logs = db.doseLogs.filter((l) => l.medicineId === m.id && l.date === today && l.time === time);
      let status: DoseStatus;
      if (logs.some((l) => l.status === "taken")) status = "taken";
      else if (logs.some((l) => l.status === "snoozed")) status = "snoozed";
      else status = time <= clock ? "due" : "upcoming";
      return { time, status };
    }),
  }));
}

export function upcomingAppointments(db: Db, now: Date) {
  return db.appointments
    .filter((a) => a.status === "booked" && new Date(a.time) > now)
    .sort((a, b) => a.time.localeCompare(b.time));
}
