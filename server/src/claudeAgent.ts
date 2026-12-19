import type Anthropic from "@anthropic-ai/sdk";
import type { Lang } from "./types.js";
import type { Store } from "./store.js";
import type { AgentReply } from "./agent.js";
import type { Conversation } from "./conversations.js";
import { TOOL_DEFS, runTool, type ClientAction } from "./tools.js";
import { MODEL, SYSTEM_PROMPT, SAFE_REPLY, contextNote } from "./prompt.js";
import { offlineTurn } from "./offlineAgent.js";

export type CreateMessage = (
  params: Anthropic.Beta.Messages.MessageCreateParamsNonStreaming,
) => Promise<Anthropic.Beta.Messages.BetaMessage>;

const MAX_ROUNDS = 6;

/**
 * One spoken turn: her words in, Saathi's reply and any phone actions out.
 * Increments conv.turn. On any Claude failure the offline agent answers instead.
 */
export async function claudeTurn(
  conv: Conversation,
  text: string,
  lang: Lang,
  deps: { store: Store; create: CreateMessage },
): Promise<AgentReply> {
  const { store, create } = deps;
  conv.turn += 1;
  const ctx = { store, conversationId: conv.id, turn: conv.turn };
  const historyLength = conv.messages.length;
  const actions: ClientAction[] = [];

  conv.messages.push({ role: "user", content: text });
  conv.messages.push({ role: "system", content: contextNote(store.now(), lang) });

  try {
    for (let round = 0; round < MAX_ROUNDS; round++) {
      const res = await create({
        model: MODEL,
        max_tokens: 16000,
        betas: ["server-side-fallback-2026-07-01"],
        fallbacks: "default",
        output_config: { effort: "low" },
        cache_control: { type: "ephemeral" },
        system: SYSTEM_PROMPT,
        tools: TOOL_DEFS,
        messages: conv.messages,
      });
      conv.messages.push({ role: "assistant", content: res.content });

      if (res.stop_reason === "refusal") return { reply: SAFE_REPLY[lang], actions, mode: "claude" };

      const toolUses = res.content.filter(
        (b): b is Anthropic.Beta.Messages.BetaToolUseBlock => b.type === "tool_use",
      );
      if (res.stop_reason === "tool_use" && toolUses.length > 0) {
        const results: Anthropic.Beta.Messages.BetaToolResultBlockParam[] = toolUses.map((tu) => {
          const out = runTool(tu.name, tu.input, ctx);
          actions.push(...out.actions);
          return {
            type: "tool_result",
            tool_use_id: tu.id,
            content: JSON.stringify(out.result),
            ...(out.isError ? { is_error: true } : {}),
          };
        });
        conv.messages.push({ role: "user", content: results });
        continue;
      }
      if (res.stop_reason === "pause_turn") continue;

      const spoken = res.content
        .filter((b): b is Anthropic.Beta.Messages.BetaTextBlock => b.type === "text")
        .map((b) => b.text)
        .join(" ")
        .trim();
      return { reply: spoken || SAFE_REPLY[lang], actions, mode: "claude" };
    }
    return { reply: SAFE_REPLY[lang], actions, mode: "claude" };
  } catch (error) {
    console.error("[saathi] Claude call failed, using offline agent:", error instanceof Error ? error.message : error);
    // Drop this turn's partial history so the next request starts from a valid conversation.
    conv.messages.length = historyLength;
    return offlineTurn(text, lang, ctx);
  }
}
