import type Anthropic from "@anthropic-ai/sdk";
import type { Content } from "@google/genai";
import { newId } from "./store.js";

export interface Conversation {
  id: string;
  turn: number;
  messages: Anthropic.Beta.Messages.BetaMessageParam[];
  /** History in Gemini's format (used when the Gemini provider is active). */
  contents: Content[];
}

const MAX_CONVERSATIONS = 200;
/** A long chat starts afresh so requests stay small and fast; the store keeps everything that matters. */
const MAX_MESSAGES = 120;

const conversations = new Map<string, Conversation>();

export function newConversation(): Conversation {
  return { id: newId("conv"), turn: 0, messages: [], contents: [] };
}

export function getConversation(id?: string): Conversation {
  if (id) {
    const existing = conversations.get(id);
    if (existing) {
      if (existing.messages.length > MAX_MESSAGES) existing.messages = [];
      if (existing.contents.length > MAX_MESSAGES) existing.contents = [];
      return existing;
    }
  }
  const conv = newConversation();
  if (id) conv.id = id;
  conversations.set(conv.id, conv);
  if (conversations.size > MAX_CONVERSATIONS) {
    const oldest = conversations.keys().next().value;
    if (oldest) conversations.delete(oldest);
  }
  return conv;
}
