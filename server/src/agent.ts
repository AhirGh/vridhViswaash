import type { ClientAction } from "./tools.js";

export interface AgentReply {
  reply: string;
  actions: ClientAction[];
  mode: "gemini" | "claude" | "offline";
}
