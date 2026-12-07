import { execFileSync, execSync } from "node:child_process";
import { mkdtempSync, readFileSync } from "node:fs";
import { createServer } from "node:net";
import { tmpdir } from "node:os";
import path from "node:path";

import { type Page, expect } from "@playwright/test";

// The agent-chat example application (US-ING-01), run the way its README says.
export const REPO_ROOT = path.resolve(__dirname, "../../..");
export const APP_DIR = path.join(REPO_ROOT, "enterprise/examples/agent-chat");
export const README = path.join(APP_DIR, "README.md");

/** Every command line inside the README's ```bash blocks, in order. */
export const readmeCommands = (): string[] => {
  const blocks = [...readFileSync(README, "utf8").matchAll(/```bash\n([\s\S]*?)```/g)].map((match) => match[1]);
  return blocks.flatMap((block) => block.split("\n").map((line) => line.trim())).filter(Boolean);
};

/** The README's command for one of build / start / stop, e.g. `enterprise/examples/agent-chat/run.sh build`. */
export const readmeCommand = (step: "build" | "start" | "stop"): string => {
  const command = readmeCommands().find((line) => new RegExp(`run\\.sh ${step}$`).test(line));
  if (!command) throw new Error(`README.md has no \`run.sh ${step}\` command`);
  return command;
};

/** Runs a README command from the repository root, as the README tells the reader to; returns its output. */
export const runReadmeCommand = (command: string, env: Record<string, string> = {}): string =>
  execSync(command, { cwd: REPO_ROOT, env: { ...process.env, ...env }, encoding: "utf8", timeout: 600_000 });

/** A port nothing listens on right now. */
export const freePort = (): Promise<number> =>
  new Promise((resolve, reject) => {
    const server = createServer();
    server.once("error", reject);
    server.listen(0, "127.0.0.1", () => {
      const address = server.address();
      server.close(() => (typeof address === "object" && address ? resolve(address.port) : reject(new Error("no port"))));
    });
  });

/** Whether something answers HTTP on this port of 127.0.0.1. */
export const answers = async (port: number): Promise<boolean> => {
  try {
    await fetch(`http://127.0.0.1:${port}/`);
    return true;
  } catch {
    return false;
  }
};

/** The app's own log in its run directory. */
export const appLog = (runDir: string): string => {
  try {
    return readFileSync(path.join(runDir, "agent-chat.log"), "utf8");
  } catch {
    return "";
  }
};

/** Builds the jar unless it is already there (the README's build step is covered by its own test). */
export const ensureBuilt = () => {
  try {
    execFileSync("test", ["-f", path.join(APP_DIR, "target/agent-chat.jar")]);
  } catch {
    runReadmeCommand(readmeCommand("build"));
  }
};

export type RunningApp = { url: string; port: number; log: () => string; stop: () => void };

/** Starts the built app with `run.sh start` on a free port and its own run directory, configured by `env`. */
export const startApp = async (env: Record<string, string>): Promise<RunningApp> => {
  const port = await freePort();
  const runDir = mkdtempSync(path.join(tmpdir(), "agent-chat-run-"));
  const own = { ...env, CHAT_PORT: String(port), CHAT_RUN_DIR: runDir };
  const stop = () => runReadmeCommand(readmeCommand("stop"), own);
  try {
    runReadmeCommand(readmeCommand("start"), own);
  } catch (error) {
    stop();
    throw new Error(`agent-chat did not start: ${appLog(runDir)}`, { cause: error });
  }
  return { url: `http://127.0.0.1:${port}`, port, log: () => appLog(runDir), stop };
};

/** Opik's OTLP traces endpoint on the stack under test. */
export const otlpEndpoint = () => `${process.env.OPIK_BASE_URL}/api/v1/private/otel/v1/traces`;

/** Sends one message on the app's chat page and returns the answer the page shows for it. */
export const chat = async (page: Page, message: string): Promise<string> => {
  const answers = page.locator("#messages article.message.assistant[data-status='completed'] .text");
  const before = await answers.count();
  await page.locator("#prompt").fill(message);
  await page.locator("#send").click();
  await expect(answers).toHaveCount(before + 1, { timeout: 30_000 });
  return (await answers.last().textContent()) ?? "";
};
