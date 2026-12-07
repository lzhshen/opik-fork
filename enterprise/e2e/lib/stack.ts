import { execFileSync } from "node:child_process";
import path from "node:path";

import { type APIResponse, expect } from "@playwright/test";

const COMPOSE_SH = path.resolve(__dirname, "../../deploy/compose.sh");

/** Mode the running stack was started in by enterprise/deploy/up.sh; run.sh exports it. */
const stackMode = (): string[] => (process.env.OPIK_STACK_MODE === "open-source" ? ["--open-source"] : []);

/** Runs `docker compose` against the stack under test, with the same files and project up.sh used. */
export const compose = (...args: string[]): string =>
  execFileSync(COMPOSE_SH, [...stackMode(), ...args], { encoding: "utf8" });

/** Runs SQL statements in the management service's database of the stack under test. */
export const managementSql = (statement: string): string =>
  compose(
    "exec", "-T", "mysql",
    "mysql", "-uroot", "-popik", "--default-character-set=utf8mb4", "opik_enterprise", "-e", statement,
  );

type ComposeService = { Service: string; State: string; Health: string };

/** Health each service's container reports, e.g. { backend: "healthy" }. */
export const serviceHealth = (): Record<string, string> => {
  const output = compose("ps", "--all", "--format", "json").trim();
  const services: ComposeService[] = output.startsWith("[")
    ? JSON.parse(output)
    : output.split("\n").filter(Boolean).map((line) => JSON.parse(line));
  return Object.fromEntries(services.map((service) => [service.Service, service.Health || service.State]));
};

export const PROJECTS_API = "/api/v1/private/projects";

/** The response carries no project: neither a page of projects nor a single project. */
export const expectNoProjects = async (response: APIResponse) => {
  const body = await response.text();
  let parsed: unknown;
  try {
    parsed = JSON.parse(body);
  } catch {
    parsed = undefined;
  }
  const page = parsed as { content?: unknown[]; id?: unknown } | undefined;
  expect(page?.content ?? [], `project list in response: ${body}`).toEqual([]);
  expect(page?.id, `project in response: ${body}`).toBeUndefined();
};
