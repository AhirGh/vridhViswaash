import { describe, it, expect, beforeEach } from "vitest";
import type { GenerateContentResponse } from "@google/genai";
import { createStore, type Store } from "../src/store.js";
import { geminiTurn, type GenerateFn } from "../src/geminiAgent.js";
import { newConversation, type Conversation } from "../src/conversations.js";

const NOW = new Date("2026-12-18T14:30:00Z");
let store: Store;
let conv: Conversation;

beforeEach(() => {
  store = createStore({ now: () => NOW });
  conv = newConversation();
});

type Part = Record<string, unknown>;
function res(parts: Part[], finishReason = "STOP"): GenerateContentResponse {
  const calls = parts.filter((p) => p.functionCall).map((p) => p.functionCall as { name: string; args: Record<string, unknown> });
  const text = parts.filter((p) => typeof p.text === "string").map((p) => p.text).join("");
  return {
    candidates: [{ content: { role: "model", parts }, finishReason }],
    functionCalls: calls.length ? calls : undefined,
    text,
  } as unknown as GenerateContentResponse;
}

function fake(script: GenerateContentResponse[]) {
  const calls: Parameters<GenerateFn>[0][] = [];
  const generate: GenerateFn = async (p) => {
    calls.push(structuredClone(p));
    const next = script.shift();
    if (!next) throw new Error("script ran out");
    return next;
  };
  return { generate, calls };
}

describe("gemini agent loop", () => {
  it("runs a tool, then returns the final text and the actions", async () => {
    const { generate, calls } = fake([
      res([{ functionCall: { name: "call_contact", args: { name: "Arjun" } } }]),
      res([{ text: "Calling Arjun now." }]),
    ]);
    const r = await geminiTurn(conv, "call my son", "en", { store, generate, model: "m" });
    expect(r).toMatchObject({ reply: "Calling Arjun now.", mode: "gemini" });
    expect(r.actions[0]).toMatchObject({ type: "call", name: "Arjun" });
    const last = calls[1].contents.at(-1)!;
    expect(last.role).toBe("user");
    expect((last.parts![0] as { functionResponse: { name: string } }).functionResponse.name).toBe("call_contact");
  });

  it("returns all tool results of one response in one user turn", async () => {
    const { generate, calls } = fake([
      res([
        { functionCall: { name: "get_today", args: {} } },
        { functionCall: { name: "find_doctors", args: { query: "knee" } } },
      ]),
      res([{ text: "ok" }]),
    ]);
    await geminiTurn(conv, "knee doctor", "en", { store, generate, model: "m" });
    expect(calls[1].contents.at(-1)!.parts).toHaveLength(2);
  });

  it("sends model, 12 tools, system prompt with her language and the user text", async () => {
    const { generate, calls } = fake([res([{ text: "নমস্কার" }])]);
    await geminiTurn(conv, "hello", "bn", { store, generate, model: "gemini-x" });
    const p = calls[0];
    expect(p.model).toBe("gemini-x");
    const decls = (p.config.tools![0] as { functionDeclarations: unknown[] }).functionDeclarations;
    expect(decls).toHaveLength(12);
    expect(String(p.config.systemInstruction)).toContain("Bangla");
    expect(p.contents[0]).toMatchObject({ role: "user", parts: [{ text: "hello" }] });
  });

  it("a safety block gives the safe reply", async () => {
    const { generate } = fake([res([], "SAFETY")]);
    const r = await geminiTurn(conv, "x", "en", { store, generate, model: "m" });
    expect(r.reply).toContain("call your family");
  });

  it("when Gemini fails the offline agent answers and history is rolled back", async () => {
    const generate: GenerateFn = async () => {
      throw new Error("quota");
    };
    const r = await geminiTurn(conv, "call arjun", "en", { store, generate, model: "m" });
    expect(r.mode).toBe("offline");
    expect(r.actions[0]).toMatchObject({ type: "call", name: "Arjun" });
    expect(conv.contents).toHaveLength(0);
  });

  it("a booking proposed in one turn is confirmed in the next", async () => {
    const doc = store.read().doctors[0];
    const first = fake([
      res([{ functionCall: { name: "propose_appointment", args: { doctor_id: doc.id, slot: doc.slots[0] } } }]),
      res([{ text: "Shall I book?" }]),
    ]);
    const r1 = await geminiTurn(conv, "book dr sen", "en", { store, generate: first.generate, model: "m" });
    const pendingId = (r1.actions[0] as { pending: { id: string } }).pending.id;
    const second = fake([
      res([{ functionCall: { name: "confirm_pending_action", args: { pending_action_id: pendingId } } }]),
      res([{ text: "Booked." }]),
    ]);
    await geminiTurn(conv, "yes", "en", { store, generate: second.generate, model: "m" });
    expect(store.read().appointments).toHaveLength(1);
  });
});
