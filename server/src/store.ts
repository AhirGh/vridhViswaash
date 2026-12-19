import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname } from "node:path";
import { randomUUID } from "node:crypto";
import type { Db } from "./types.js";
import { seedDb } from "./seed.js";

export interface Store {
  read(): Db;
  update<T>(fn: (db: Db) => T): T;
  reset(): void;
  now(): Date;
}

export interface StoreOptions {
  /** JSON file to persist to; in-memory when left out */
  file?: string;
  now?: () => Date;
}

export function newId(prefix: string): string {
  return `${prefix}_${randomUUID().slice(0, 8)}`;
}

export function createStore(opts: StoreOptions = {}): Store {
  const now = opts.now ?? (() => new Date());
  let db: Db;

  const save = () => {
    if (!opts.file) return;
    mkdirSync(dirname(opts.file), { recursive: true });
    writeFileSync(opts.file, JSON.stringify(db, null, 2));
  };

  if (opts.file && existsSync(opts.file)) {
    db = JSON.parse(readFileSync(opts.file, "utf8")) as Db;
  } else {
    db = seedDb(now());
    save();
  }

  return {
    read: () => db,
    update<T>(fn: (db: Db) => T): T {
      const result = fn(db);
      save();
      return result;
    },
    reset() {
      db = seedDb(now());
      save();
    },
    now,
  };
}
