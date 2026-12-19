import Anthropic from "@anthropic-ai/sdk";
import { GoogleGenAI } from "@google/genai";
import type { Store } from "./store.js";
import type { Lang } from "./types.js";
import type { AgentReply } from "./agent.js";
import type { Conversation } from "./conversations.js";
import { claudeTurn } from "./claudeAgent.js";
import { geminiTurn } from "./geminiAgent.js";

export type Provider = "gemini" | "claude" | "offline";
export type AgentTurn = (conv: Conversation, text: string, lang: Lang) => Promise<AgentReply>;

export interface Agent {
  provider: Provider;
  /** null when running offline: the caller uses the keyword assistant */
  turn: AgentTurn | null;
}

/**
 * Picks the AI provider from the environment.
 * Gemini first (GEMINI_API_KEY), then Claude (ANTHROPIC_API_KEY / sign-in), else offline.
 * Set SAATHI_OFFLINE=1 to force offline, SAATHI_PROVIDER=gemini|claude to force one.
 * GEMINI_MODEL overrides the model (default gemini-2.5-flash; confirm the current name in Google AI Studio).
 */
export function createAgent(store: Store, env: NodeJS.ProcessEnv = process.env): Agent {
  if (env.SAATHI_OFFLINE === "1") return { provider: "offline", turn: null };

  const forced = env.SAATHI_PROVIDER;
  const hasGemini = Boolean(env.GEMINI_API_KEY || env.GOOGLE_API_KEY);
  const hasClaude = Boolean(env.ANTHROPIC_API_KEY || env.ANTHROPIC_AUTH_TOKEN || env.SAATHI_USE_CLAUDE === "1");

  if ((forced === "gemini" || !forced) && hasGemini) {
    const ai = new GoogleGenAI({ apiKey: env.GEMINI_API_KEY ?? env.GOOGLE_API_KEY });
    const model = env.GEMINI_MODEL || "gemini-2.5-flash";
    return {
      provider: "gemini",
      turn: (conv, text, lang) => geminiTurn(conv, text, lang, { store, model, generate: (p) => ai.models.generateContent(p) }),
    };
  }

  if ((forced === "claude" || !forced) && hasClaude) {
    const client = new Anthropic();
    return {
      provider: "claude",
      turn: (conv, text, lang) => claudeTurn(conv, text, lang, { store, create: (p) => client.beta.messages.create(p) }),
    };
  }

  return { provider: "offline", turn: null };
}
