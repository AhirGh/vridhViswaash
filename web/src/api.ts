import { apiBase } from "./platform";

export type Lang = "en" | "hi" | "bn";

export interface Contact {
  id: string;
  name: string;
  relation: string;
  phone: string;
  role: "family" | "neighbour" | "responder";
  notifyOrder: number;
}

export type DoseStatus = "taken" | "snoozed" | "due" | "upcoming";

export interface MedicineToday {
  id: string;
  name: string;
  purpose: string;
  dose: string;
  times: string[];
  instructions: string;
  stockDays: number;
  doses: { time: string; status: DoseStatus }[];
}

export interface Appointment {
  id: string;
  doctorName: string;
  specialty: string;
  clinic: string;
  time: string;
}

export interface OrderItem {
  name: string;
  pack: string;
  qty: number;
  price: number;
}

export interface Order {
  id: string;
  items: OrderItem[];
  total: number;
  pharmacy: string;
  eta: string;
  createdAt: string;
}

export type PendingAction =
  | {
      id: string;
      kind: "book_appointment";
      summary: string;
      payload: { slot: string; doctorName: string; specialty: string; clinic: string; fee: number };
    }
  | { id: string; kind: "order_medicines"; summary: string; payload: { items: OrderItem[]; total: number } };

export interface FeedEvent {
  id: string;
  at: string;
  kind: string;
  title: string;
  detail: string;
  severity: "info" | "attention" | "urgent";
}

export interface Alert {
  id: string;
  reason: string;
  at: string;
  status: "open" | "resolved";
  steps: { at: string; text: string }[];
}

export interface Checkin {
  date: string;
  sleep: string;
  pain: string;
  mood: string;
  notes: string;
  at: string;
}

export interface AppState {
  mode: "claude" | "offline";
  today: string;
  now: string;
  elder: { name: string; age: number; language: Lang; area: string; city: string };
  contacts: Contact[];
  medicinesToday: MedicineToday[];
  appointments: Appointment[];
  orders: Order[];
  feed: FeedEvent[];
  alerts: Alert[];
  checkins: Checkin[];
  pending: PendingAction[];
}

export type ClientAction =
  | { type: "call"; name: string; phone: string }
  | { type: "confirm"; pending: PendingAction }
  | { type: "sos"; alertId: string }
  | { type: "done"; text: string };

export interface TalkReply {
  conversationId: string;
  reply: string;
  actions: ClientAction[];
  mode: "claude" | "offline";
}

async function post<T>(path: string, body: unknown = {}): Promise<T> {
  const res = await fetch(apiBase() + path, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify(body),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error((data as { result?: { error?: string }; error?: string }).result?.error ?? (data as { error?: string }).error ?? `HTTP ${res.status}`);
  return data as T;
}

export const api = {
  state: async (): Promise<AppState> => {
    const res = await fetch(apiBase() + "/api/state");
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return res.json();
  },
  talk: (text: string, lang: Lang, conversationId?: string) => post<TalkReply>("/api/talk", { text, lang, conversationId }),
  confirm: (id: string) => post<{ result: Record<string, unknown> }>(`/api/actions/${id}/confirm`),
  cancel: (id: string) => post(`/api/actions/${id}/cancel`),
  taken: (medicineId: string, time: string) => post(`/api/medicines/${medicineId}/taken`, { time }),
  later: (medicineId: string, time: string) => post(`/api/medicines/${medicineId}/later`, { time }),
  sos: (reason: string) => post<{ contacts: Contact[] }>("/api/sos", { reason }),
  resolveAlert: (id: string) => post(`/api/alerts/${id}/resolve`),
};

/** Starts a phone call on the device. */
export function dial(phone: string): void {
  const a = document.createElement("a");
  a.href = `tel:${phone}`;
  a.click();
}
