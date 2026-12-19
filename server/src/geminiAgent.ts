import type { Content, GenerateContentConfig, GenerateContentResponse, Part } from "@google/genai";
import type { Lang } from "./types.js";
import type { Store } from "./store.js";
import type { AgentReply } from "./agent.js";
import type { Conversation } from "./conversations.js";
import { TOOL_DEFS, runTool, type ClientAction } from "./tools.js";
import { SYSTEM_PROMPT, SAFE_REPLY, contextNote } from "./prompt.js";
import { offlineTurn } from "./offlineAgent.js";

export type GenerateFn = (params: {
  model: string;
  contents: Content[];
  config: GenerateContentConfig;
}) => Promise<GenerateContentResponse>;

const MAX_ROUNDS = 6;

/** The shared tool list, in Gemini's function-declaration format. */
function functionDeclarations() {
  return TOOL_DEFS.map((t) => {
    const { additionalProperties: _drop, ...schema } = t.input_schema as Record<string, unknown>;
    return { name: t.name, description: t.description, parametersJsonSchema: schema };
  });
}

/**
 * One spoken turn through Gemini: her words in, Saathi's reply and phone actions out.
 * Same tools, same safety gate, same fallback as the Claude path.
 */
export async function geminiTurn(
  conv: Conversation,
  text: string,
  lang: Lang,
  deps: { store: Store; generate: GenerateFn; model: string },
): Promise<AgentReply> {
  const { store, generate, model } = deps;
  conv.turn += 1;
  const ctx = { store, conversationId: conv.id, turn: conv.turn };
  const historyLength = conv.contents.length;
  const actions: ClientAction[] = [];

  conv.contents.push({ role: "user", parts: [{ text }] });

  try {
    for (let round = 0; round < MAX_ROUNDS; round++) {
      const res = await generate({
        model,
        contents: conv.contents,
        config: {
          systemInstruction: `${SYSTEM_PROMPT}\n\n${contextNote(store.now(), lang)}`,
          tools: [{ functionDeclarations: functionDeclarations() }],
          maxOutputTokens: 1024,
        },
      });

      const candidate = res.candidates?.[0];
      if (!candidate || candidate.finishReason === "SAFETY" || candidate.finishReason === "PROHIBITED_CONTENT") {
        return { reply: SAFE_REPLY[lang], actions, mode: "gemini" };
      }
      if (candidate.content) conv.contents.push(candidate.content);

      const calls = res.functionCalls ?? [];
      if (calls.length > 0) {
        const parts: Part[] = calls.map((c) => {
          const out = runTool(c.name ?? "", c.args ?? {}, ctx);
          actions.push(...out.actions);
          return {
            functionResponse: {
              ...(c.id ? { id: c.id } : {}),
              name: c.name ?? "",
              response: out.isError ? { error: out.result.error } : { output: out.result },
            },
          };
        });
        conv.contents.push({ role: "user", parts });
        continue;
      }

      const spoken = (res.text ?? "").trim();
      return { reply: spoken || SAFE_REPLY[lang], actions, mode: "gemini" };
    }
    return { reply: SAFE_REPLY[lang], actions, mode: "gemini" };
  } catch (error) {
    console.error("[saathi] Gemini call failed, using offline agent:", error instanceof Error ? error.message : error);
    // Drop this turn's partial history so the next request starts from a valid conversation.
    conv.contents.length = historyLength;
    return offlineTurn(text, lang, ctx);
  }
}
