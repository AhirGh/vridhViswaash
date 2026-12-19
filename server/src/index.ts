import { existsSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { serve } from "@hono/node-server";
import { createStore } from "./store.js";
import { createApp } from "./app.js";
import { createAgent } from "./ai.js";

const here = dirname(fileURLToPath(import.meta.url));
const envFile = join(here, "..", ".env");
if (existsSync(envFile)) process.loadEnvFile(envFile);

const store = createStore({ file: join(here, "..", "data", "db.json") });
const agent = createAgent(store);
const app = createApp({ store, agent: agent.turn, mode: agent.provider });
const port = Number(process.env.PORT ?? 8787);

serve({ fetch: app.fetch, port, hostname: "0.0.0.0" }, () => {
  console.log(`[saathi] server on http://localhost:${port}  mode=${agent.provider}`);
});
