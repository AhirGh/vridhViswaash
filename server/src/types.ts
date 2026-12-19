export type Lang = "en" | "hi" | "bn";

export interface Elder {
  id: string;
  name: string;
  age: number;
  language: Lang;
  area: string;
  city: string;
}

export interface Contact {
  id: string;
  name: string;
  relation: string;
  phone: string;
  role: "family" | "neighbour" | "responder";
  /** 1 = first to be called in an alert */
  notifyOrder: number;
}

export interface Doctor {
  id: string;
  name: string;
  specialty: string;
  clinic: string;
  area: string;
  fee: number;
  /** Free slots as ISO strings */
  slots: string[];
}

export interface Appointment {
  id: string;
  doctorId: string;
  doctorName: string;
  specialty: string;
  clinic: string;
  time: string;
  status: "booked" | "cancelled";
  createdAt: string;
}

export interface Medicine {
  id: string;
  name: string;
  purpose: string;
  dose: string;
  /** Local (IST) times "HH:MM" */
  times: string[];
  instructions: string;
  stockDays: number;
  productId: string;
}

export interface DoseLog {
  id: string;
  medicineId: string;
  /** IST date "YYYY-MM-DD" */
  date: string;
  /** Scheduled time "HH:MM" */
  time: string;
  status: "taken" | "snoozed";
  at: string;
}

export interface Product {
  id: string;
  name: string;
  pack: string;
  price: number;
}

export interface OrderItem {
  productId: string;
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
  status: "placed";
  eta: string;
  createdAt: string;
}

export type PendingAction =
  | {
      id: string;
      kind: "book_appointment";
      summary: string;
      payload: { doctorId: string; slot: string; doctorName: string; specialty: string; clinic: string; fee: number };
      conversationId: string;
      createdTurn: number;
      status: "awaiting" | "confirmed" | "cancelled";
      createdAt: string;
    }
  | {
      id: string;
      kind: "order_medicines";
      summary: string;
      payload: { items: OrderItem[]; total: number };
      conversationId: string;
      createdTurn: number;
      status: "awaiting" | "confirmed" | "cancelled";
      createdAt: string;
    };

export interface Checkin {
  id: string;
  date: string;
  sleep: string;
  pain: string;
  mood: string;
  notes: string;
  at: string;
}

export interface FeedEvent {
  id: string;
  at: string;
  kind: "appointment" | "order" | "sos" | "checkin" | "medicine" | "message" | "call" | "system";
  title: string;
  detail: string;
  severity: "info" | "attention" | "urgent";
}

export interface Alert {
  id: string;
  kind: "sos";
  reason: string;
  at: string;
  status: "open" | "resolved";
  steps: { at: string; text: string }[];
}

export interface Db {
  elder: Elder;
  pharmacy: string;
  contacts: Contact[];
  doctors: Doctor[];
  appointments: Appointment[];
  medicines: Medicine[];
  doseLogs: DoseLog[];
  products: Product[];
  orders: Order[];
  pendingActions: PendingAction[];
  checkins: Checkin[];
  feed: FeedEvent[];
  alerts: Alert[];
}
