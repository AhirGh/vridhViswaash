import { describe, it, expect, beforeEach } from "vitest";
import type Anthropic from "@anthropic-ai/sdk";
import { createStore, type Store } from "../src/store.js";
import { claudeTurn, type CreateMessage } from "../src/claudeAgent.js";
import { newConversation, type Conversation } from "../src/conversations.js";

type Params = Anthropic.Beta.Messages.MessageCreateParamsNonStreaming;
type Block = Record<string, unknown>;

const NOW = new Date("2026-12-18T14:30:00Z");
let store: Store;
let conv: Conversation;

beforeEach(() => {
  store = createStore({ now: () => NOW });
  conv = newConversation();
});

function msg(stop_reason: string, content: Block[]) {
  return { id: "m", type: "message", role: "assistant", model: "claude-opus-5-5", stop_reason, content, usage: {} } as unknown as Anthropic.Beta.Messages.BetaMessage;
}

/** A fake Claude that returns the scripted responses in order and records every request. */
function fake(script: Anthropic.Beta.Messages.BetaMessage[]) {
  const calls: Params[] = [];
  const create: CreateMessage = async (params) => {
    calls.push(structuredClone(params));
    const next = script.shift();
    if (!next) throw new Error("script ran out");
    return next;
  };
  return { create, calls };
}

describe("claude agent loop", () => {
  it("runs a tool, then returns the final text and the collected actions", async () => {
    const { create, calls } = fake([
      msg("tool_use", [{ type: "tool_use", id: "t1", name: "call_contact", input: { name: "Arjun" } }]),
      msg("end_turn", [{ type: "text", text: "Calling Arjun now." }]),
    ]);
    const r = await claudeTurn(conv, "call my son", "en", { store, create });
    expect(r).toMatchObject({ reply: "Calling Arjun now.", mode: "claude" });
    expect(r.actions[0]).toMatchObject({ type: "call", name: "Arjun" });
    const last = calls[1].messages.at(-1)!;
    expect(last.role).toBe("user");
    expect((last.content as unknown as Block[])[0]).toMatchObject({ type: "tool_result", tool_use_id: "t1" });
  });

  it("returns every tool result of one response in a single user message", async () => {
    const { create, calls } = fake([
      msg("tool_use", [
        { type: "tool_use", id: "a", name: "get_today", input: {} },
        { type: "tool_use", id: "b", name: "find_doctors", input: { query: "knee" } },
      ]),
      msg("end_turn", [{ type: "text", text: "ok" }]),
    ]);
    await claudeTurn(conv, "knee doctor", "en", { store, create });
    const last = calls[1].messages.at(-1)!;
    expect((last.content as unknown as Block[]).map((b) => b.tool_use_id)).toEqual(["a", "b"]);
  });

  it("sends the model settings, the system prompt, and a context note in her language", async () => {
    const { create, calls } = fake([msg("end_turn", [{ type: "text", text: "নমস্কার" }])]);
    await claudeTurn(conv, "hello", "bn", { store, create });
    const p = calls[0] as Params & { fallbacks?: unknown };
    expect(p.model).toBe("claude-opus-5-5");
    expect(p.output_config?.effort).toBe("low");
    expect(p.fallbacks).toBe("default");
    expect(p.betas).toContain("server-side-fallback-2026-07-01");
    expect(p.tools?.length).toBe(12);
    expect(p.messages[0]).toMatchObject({ role: "user", content: "hello" });
    expect(p.messages[1].role).toBe("system");
    expect(String(p.messages[1].content)).toContain("Bangla");
  });

  it("a refusal gives a safe spoken reply", async () => {
    const { create } = fake([msg("refusal", [])]);
    const r = await claudeTurn(conv, "something odd", "en", { store, create });
    expect(r.reply).toContain("call your family");
    expect(r.mode).toBe("claude");
  });

  it("when Claude fails, the offline agent answers and history is rolled back", async () => {
    const create: CreateMessage = async () => {
      throw new Error("network down");
    };
    const r = await claudeTurn(conv, "call arjun", "en", { store, create });
    expect(r.mode).toBe("offline");
    expect(r.actions[0]).toMatchObject({ type: "call", name: "Arjun" });
    expect(conv.messages).toHaveLength(0);
  });

  it("a booking proposed in one turn is confirmed by the model in the next turn", async () => {
    const doc = store.read().doctors[0];
    const slot = doc.slots[0];
    const { create } = fake([
      msg("tool_use", [{ type: "tool_use", id: "p", name: "propose_appointment", input: { doctor_id: doc.id, slot } }]),
      msg("end_turn", [{ type: "text", text: "Shall I book?" }]),
    ]);
    const r1 = await claudeTurn(conv, "book dr sen", "en", { store, create });
    const pendingId = (r1.actions[0] as { pending: { id: string } }).pending.id;

    const second = fake([
      msg("tool_use", [{ type: "tool_use", id: "c", name: "confirm_pending_action", input: { pending_action_id: pendingId } }]),
      msg("end_turn", [{ type: "text", text: "Booked." }]),
    ]);
    await claudeTurn(conv, "yes", "en", { store, create: second.create });
    expect(store.read().appointments).toHaveLength(1);
  });
});
