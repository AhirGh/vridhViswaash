import type { Db } from "./types.js";
import { addDaysKey, fromIst } from "./time.js";

/** Demo data, taken from the team's UI mockups. Phone numbers are fake. */
export function seedDb(now: Date): Db {
  const slotsFor = (times: string[]): string[] => {
    const out: string[] = [];
    for (let day = 1; day <= 4; day++) {
      const key = addDaysKey(now, day);
      for (const t of times) out.push(fromIst(key, t).toISOString());
    }
    return out;
  };

  return {
    elder: { id: "elder_kamala", name: "Kamala Roy", age: 72, language: "bn", area: "Salt Lake", city: "Kolkata" },
    pharmacy: "Salt Lake Medicals (demo)",
    contacts: [
      { id: "c_arjun", name: "Arjun", relation: "son", phone: "+910000000001", role: "family", notifyOrder: 1 },
      { id: "c_das", name: "Mrs. Das", relation: "neighbour", phone: "+910000000002", role: "neighbour", notifyOrder: 2 },
      { id: "c_rahul", name: "Rahul", relation: "care responder", phone: "+910000000003", role: "responder", notifyOrder: 3 },
    ],
    doctors: [
      {
        id: "d_sen",
        name: "Dr. Sen",
        specialty: "General physician",
        clinic: "Sen Family Clinic",
        area: "Salt Lake",
        fee: 500,
        slots: slotsFor(["10:30", "17:00"]),
      },
      {
        id: "d_mukherjee",
        name: "Dr. Mukherjee",
        specialty: "Orthopaedic (bones and joints, knee pain)",
        clinic: "City Ortho Centre",
        area: "Bidhannagar",
        fee: 800,
        slots: slotsFor(["11:00", "18:30"]),
      },
      {
        id: "d_banerjee",
        name: "Dr. Banerjee",
        specialty: "Cardiologist (heart, blood pressure)",
        clinic: "Heart Care Kolkata",
        area: "Ultadanga",
        fee: 1000,
        slots: slotsFor(["09:30", "16:00"]),
      },
      {
        id: "d_ghosh",
        name: "Dr. Ghosh",
        specialty: "Eye specialist",
        clinic: "Clear Vision Eye Clinic",
        area: "Salt Lake",
        fee: 600,
        slots: slotsFor(["12:00"]),
      },
    ],
    appointments: [],
    medicines: [
      {
        id: "m_amlo",
        name: "Amlodipine 5 mg",
        purpose: "blood pressure",
        dose: "1 tablet",
        times: ["08:00"],
        instructions: "after breakfast",
        stockDays: 4,
        productId: "p_amlo",
      },
      {
        id: "m_metf",
        name: "Metformin 500 mg",
        purpose: "sugar (diabetes)",
        dose: "1 tablet",
        times: ["08:00", "20:00"],
        instructions: "after food",
        stockDays: 20,
        productId: "p_metf",
      },
      {
        id: "m_calc",
        name: "Calcium + Vitamin D3",
        purpose: "bones",
        dose: "1 tablet",
        times: ["13:00"],
        instructions: "after lunch",
        stockDays: 12,
        productId: "p_calc",
      },
      {
        id: "m_ator",
        name: "Atorvastatin 10 mg",
        purpose: "cholesterol",
        dose: "1 tablet",
        times: ["20:00"],
        instructions: "after dinner",
        stockDays: 9,
        productId: "p_ator",
      },
    ],
    doseLogs: [],
    products: [
      { id: "p_amlo", name: "Amlodipine 5 mg", pack: "strip of 15 tablets", price: 45 },
      { id: "p_metf", name: "Metformin 500 mg", pack: "strip of 15 tablets", price: 30 },
      { id: "p_calc", name: "Calcium + Vitamin D3", pack: "strip of 15 tablets", price: 110 },
      { id: "p_ator", name: "Atorvastatin 10 mg", pack: "strip of 10 tablets", price: 95 },
      { id: "p_para", name: "Paracetamol 500 mg", pack: "strip of 15 tablets", price: 20 },
      { id: "p_gel", name: "Diclofenac pain relief gel", pack: "30 g tube", price: 120 },
      { id: "p_ors", name: "ORS powder", pack: "pack of 5 sachets", price: 60 },
      { id: "p_bpm", name: "Digital BP monitor", pack: "1 device", price: 1800 },
    ],
    orders: [],
    pendingActions: [],
    checkins: [],
    feed: [
      {
        id: "f_setup",
        at: now.toISOString(),
        kind: "system",
        title: "Saathi is set up for Kamala",
        detail: "Medicines, doctors and the care circle are ready.",
        severity: "info",
      },
    ],
    alerts: [],
  };
}
