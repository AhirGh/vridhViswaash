import { describe, it, expect } from "vitest";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createStore } from "../src/store.js";

const NOW = new Date("2026-12-18T14:30:00Z"); // 8:00 pm IST

describe("store", () => {
  it("seed has Kamala, three contacts, doctors with future slots, medicines", () => {
    const store = createStore({ now: () => NOW });
    const db = store.read();
    expect(db.elder.name).toBe("Kamala Roy");
    expect(db.contacts).toHaveLength(3);
    expect(db.doctors.length).toBeGreaterThan(2);
    for (const d of db.doctors) {
      expect(d.slots.length).toBeGreaterThan(0);
      for (const s of d.slots) expect(new Date(s).getTime()).toBeGreaterThan(NOW.getTime());
    }
    expect(db.medicines.length).toBeGreaterThan(2);
    for (const m of db.medicines) {
      expect(db.products.some((p) => p.id === m.productId)).toBe(true);
    }
  });

  it("update persists to file and reloads", () => {
    const file = join(mkdtempSync(join(tmpdir(), "saathi-")), "db.json");
    const a = createStore({ file, now: () => NOW });
    a.update((db) => {
      db.elder.name = "Changed";
    });
    const b = createStore({ file, now: () => NOW });
    expect(b.read().elder.name).toBe("Changed");
  });

  it("reset restores the seed", () => {
    const store = createStore({ now: () => NOW });
    store.update((db) => {
      db.contacts = [];
    });
    store.reset();
    expect(store.read().contacts).toHaveLength(3);
  });
});
