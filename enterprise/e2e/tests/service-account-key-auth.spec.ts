import { randomBytes } from "node:crypto";

import { type APIRequestContext, type APIResponse, type BrowserContext, expect, request, test } from "@playwright/test";

import { CS, RD, opik, seedWorkspaces, signedInAs } from "../lib/people";
import { PROJECTS_API, expectNoProjects } from "../lib/stack";

// US-SA-04 on the real stack: applications call Opik's backend with a service account key, Opik calls back the real
// management service (AUTH_API_KEY_RESOLUTION_CACHE_TTL_IN_SEC=0), real MySQL/ClickHouse. Only the identity source
// is the local stub. Keys are never printed: assertion messages only name the service account.
test.describe.configure({ mode: "serial" });

const CI_REGRESSION_EVAL = "ci-regression-eval";
const SUPPORT_AGENT_PROD = "support-agent-prod";

type ServiceAccount = { id: string; keys: string[] };

const people: Record<string, BrowserContext> = {};
const accounts: Record<string, ServiceAccount> = {};
let application: APIRequestContext;

/** What an application sends Opik: its key in `Authorization`, the workspace in `Comet-Workspace`. */
const withKey = (key: string, workspace: string) => {
  const headers = { Authorization: key, "Comet-Workspace": workspace };
  const url = (path: string) => `/api/v1/private${path}`;
  return {
    get: (path: string) => application.get(url(path), { headers }),
    post: (path: string, data: unknown) => application.post(url(path), { headers, data }),
    /** One root span over OTLP/JSON (bytes as base64, as protobuf's JSON mapping wants), into `project`. */
    otlpTrace: (project: string) =>
      application.post(url("/otel/v1/traces"), {
        headers: { ...headers, projectName: project, "Content-Type": "application/json" },
        data: {
          resourceSpans: [
            {
              resource: { attributes: [{ key: "service.name", value: { stringValue: "us-sa-04" } }] },
              scopeSpans: [
                {
                  spans: [
                    {
                      traceId: randomBytes(16).toString("base64"),
                      spanId: randomBytes(8).toString("base64"),
                      name: "us-sa-04",
                      kind: 1,
                      startTimeUnixNano: String(BigInt(Date.now()) * 1_000_000n),
                      endTimeUnixNano: String(BigInt(Date.now() + 5) * 1_000_000n),
                    },
                  ],
                },
              ],
            },
          ],
        },
      }),
  };
};

/** Created by the platform admin in effect with its first key; on a re-run its earlier keys are gone, so one more. */
const ensureServiceAccount = async (name: string, role: "Read" | "Write", purpose: string) => {
  const zhangWei = people["zhang.wei"];
  const created = await zhangWei.request.post(`/enterprise-api/workspaces/${RD}/service-accounts`, {
    data: { name, role, purpose },
  });
  if (created.status() === 201) {
    const body = await created.json();
    accounts[name] = { id: body.id, keys: [body.initialKey.secret] };
    return;
  }
  expect(created.status(), `creating ${name}`).toBe(409);
  const listed = await (await zhangWei.request.get(`/enterprise-api/workspaces/${RD}/service-accounts`)).json();
  accounts[name] = { id: listed.find((row: { name: string }) => row.name === name).id, keys: [] };
  await issueKey(name);
};

const issueKey = async (name: string) => {
  const issued = await people["li.na"].request.post(
    `/enterprise-api/workspaces/${RD}/service-accounts/${accounts[name].id}/keys`,
  );
  expect(issued.status(), `issuing a key of ${name}`).toBe(201);
  accounts[name].keys.push((await issued.json()).secret);
};

const keyOf = (name: string, index = 0) => accounts[name].keys[index];

const expectRefused = async (response: APIResponse, statuses = [401, 403]) =>
  expect(statuses, `refused, got ${response.status()}`).toContain(response.status());

/** What li.na sees of rd-agent-platform's traces in one project (none when the project does not exist). */
const tracesIn = async (project: string): Promise<number> => {
  const response = await opik(people["li.na"].request, RD).get(`/traces?project_name=${project}`);
  if (response.status() === 404) return 0;
  expect(response.status(), await response.text()).toBe(200);
  return ((await response.json()).content ?? []).length;
};

const projectExists = async (project: string) =>
  (((await (await opik(people["li.na"].request, RD).get(`/projects?name=${project}`)).json()).content ?? []) as Array<{
    name: string;
  }>).some((row) => row.name === project);

const lastUsedAt = async (name: string): Promise<string | null> => {
  const listed = await (await people["li.na"].request.get(`/enterprise-api/workspaces/${RD}/service-accounts`)).json();
  return listed.find((row: { name: string }) => row.name === name).lastUsedAt;
};

test.beforeAll(async ({ browser }) => {
  await seedWorkspaces(browser);
  for (const account of ["zhang.wei", "li.na"]) people[account] = await signedInAs(browser, account);
  application = await request.newContext({ baseURL: process.env.OPIK_BASE_URL });
  await ensureServiceAccount(CI_REGRESSION_EVAL, "Write", "CI 流水线跑回归评测，写入实验结果");
  await issueKey(CI_REGRESSION_EVAL);
  await ensureServiceAccount(SUPPORT_AGENT_PROD, "Read", "客服 Agent 线上服务运行时读取提示词");
});

test.afterAll(async () => {
  await application?.dispose();
  for (const context of Object.values(people)) await context.close();
});

// AC-1 · 按所属工作区和角色放行或拒绝
test.describe("US-SA-04 AC-1 a key is allowed only in its workspace and by its role", () => {
  test("ci-regression-eval (Write) creates an experiment in rd-agent-platform", async () => {
    const response = await withKey(keyOf(CI_REGRESSION_EVAL), RD).post("/experiments", {
      dataset_name: "us-sa-04-dataset",
      name: "us-sa-04-allowed",
    });
    expect(response.status(), await response.text()).toBe(201);
  });

  test("ci-regression-eval (Write) reports traces over OTLP to rd-agent-platform", async () => {
    const project = `us-sa-04-otlp-${Date.now()}`;

    const response = await withKey(keyOf(CI_REGRESSION_EVAL), RD).otlpTrace(project);

    expect(response.status(), await response.text()).toBe(200);
    await expect.poll(() => tracesIn(project)).toBe(1);
  });

  test("support-agent-prod (Read) reads prompts in rd-agent-platform", async () => {
    const response = await withKey(keyOf(SUPPORT_AGENT_PROD), RD).get("/prompts");
    expect(response.status(), await response.text()).toBe(200);
  });

  test("support-agent-prod (Read) creating a prompt in rd-agent-platform is refused", async () => {
    const name = "us-sa-04-refused-prompt";

    await expectRefused(await withKey(keyOf(SUPPORT_AGENT_PROD), RD).post("/prompts", { name, template: "hi" }));

    const found = await opik(people["li.na"].request, RD).get(`/prompts?name=${name}`);
    expect(((await found.json()).content ?? []).length).toBe(0);
  });

  test("ci-regression-eval (Write) reading cs-chatbot's project list is refused", async () => {
    const projects = await application.get(PROJECTS_API, {
      headers: { Authorization: keyOf(CI_REGRESSION_EVAL), "Comet-Workspace": CS },
    });

    // GET /v1/private/projects is one of Opik's public reads: after the refusal Opik asks for the workspace id,
    // which the management service answers 400, so the caller gets 400 and no project (opik-permission-mapping.md §8).
    await expectRefused(projects, [400, 403]);
    await expectNoProjects(projects);
  });

  test("ci-regression-eval (Write) changing rd-agent-platform's AI provider configuration is refused", async () => {
    const before = ((await (await opik(people["li.na"].request, RD).get("/llm-provider-key")).json()).content ?? [])
      .length;

    await expectRefused(
      await withKey(keyOf(CI_REGRESSION_EVAL), RD).post("/llm-provider-key", {
        provider: "openai",
        api_key: "sk-us-sa-04-not-a-real-key",
      }),
    );

    const after = ((await (await opik(people["li.na"].request, RD).get("/llm-provider-key")).json()).content ?? [])
      .length;
    expect(after).toBe(before);
  });
});

// AC-2 · 先读后写也拦得住 & AC-5 · 被拒的写入不产生数据
test.describe("US-SA-04 AC-2 & AC-5 a read-only key reporting traces is refused and writes nothing", () => {
  test("support-agent-prod reads the project list, then reports a trace over OTLP right after", async () => {
    const project = `us-sa-04-refused-${Date.now()}`;
    const read = await withKey(keyOf(SUPPORT_AGENT_PROD), RD).get("/projects");
    expect(read.status(), await read.text()).toBe(200);

    await expectRefused(await withKey(keyOf(SUPPORT_AGENT_PROD), RD).otlpTrace(project), [403]);

    // Give ClickHouse the moment it would need to show a trace that had been accepted.
    await new Promise((resolve) => setTimeout(resolve, 2_000));
    expect(await tracesIn(project)).toBe(0);
    expect(await projectExists(project)).toBe(false);
  });
});

// AC-3 · Key 删除后立即被拒
test.describe("US-SA-04 AC-3 a deleted key is refused at once", () => {
  test("li.na deletes one of ci-regression-eval's keys; its other key still works", async () => {
    const [deleted, other] = [keyOf(CI_REGRESSION_EVAL, 0), keyOf(CI_REGRESSION_EVAL, 1)];
    expect((await withKey(deleted, RD).get("/prompts")).status()).toBe(200);
    const keys = await (
      await people["li.na"].request.get(
        `/enterprise-api/workspaces/${RD}/service-accounts/${accounts[CI_REGRESSION_EVAL].id}/keys`,
      )
    ).json();
    const target = keys.find((key: { prefix: string }) => deleted.startsWith(key.prefix));

    const revoked = await people["li.na"].request.delete(
      `/enterprise-api/workspaces/${RD}/service-accounts/${accounts[CI_REGRESSION_EVAL].id}/keys/${target.id}`,
    );
    expect(revoked.ok(), `revoking: ${revoked.status()}`).toBe(true);

    expect((await withKey(deleted, RD).get("/prompts")).status()).toBe(401);
    expect((await withKey(other, RD).get("/prompts")).status()).toBe(200);
  });
});

// AC-4 · 不存在的 Key
test.describe("US-SA-04 AC-4 a made-up key", () => {
  test("is answered 401 on a private read, and gets no project from the public project list", async () => {
    const madeUp = `opik_sa_${randomBytes(16).toString("hex")}`;

    expect((await withKey(madeUp, RD).get("/prompts")).status()).toBe(401);
    const projects = await withKey(madeUp, RD).get("/projects");
    // opik-permission-mapping.md §8: Opik turns the 401 into a workspace-id lookup, answered 400.
    await expectRefused(projects, [400, 401]);
    await expectNoProjects(projects);
  });
});

// AC-6 · 写入的数据记在服务账号名下
test.describe("US-SA-04 AC-6 what a key writes is recorded under the service account's name", () => {
  test("ci-regression-eval creates regression-check, whose creator is ci-regression-eval", async () => {
    const created = await withKey(keyOf(CI_REGRESSION_EVAL, 1), RD).post("/experiments", {
      dataset_name: "us-sa-04-dataset",
      name: "regression-check",
    });
    expect(created.status(), await created.text()).toBe(201);
    const id = created.headers().location?.split("/").pop();
    expect(id).toBeTruthy();

    const experiment = await opik(people["li.na"].request, RD).get(`/experiments/${id}`);
    expect(experiment.status()).toBe(200);
    expect((await experiment.json()).created_by).toBe(CI_REGRESSION_EVAL);
  });
});

// AC-7 · 最近使用时间随调用更新
test.describe("US-SA-04 AC-7 the last use follows the calls", () => {
  test("support-agent-prod reads prompts; li.na sees that time in the service account list", async () => {
    const before = Date.now() - 60_000;
    expect((await withKey(keyOf(SUPPORT_AGENT_PROD), RD).get("/prompts")).status()).toBe(200);

    const recorded = await lastUsedAt(SUPPORT_AGENT_PROD);
    expect(recorded).not.toBeNull();
    expect(Date.parse(recorded!)).toBeGreaterThanOrEqual(before);

    const page = await people["li.na"].newPage();
    await page.goto(`/${RD}/access`);
    await page.getByRole("tab", { name: /Service accounts|服务账号/ }).click();
    const row = page.getByRole("row").filter({ hasText: SUPPORT_AGENT_PROD });
    const shown = await page.evaluate((iso) => {
      const at = new Date(iso);
      const pad = (value: number) => String(value).padStart(2, "0");
      return `${at.getFullYear()}-${pad(at.getMonth() + 1)}-${pad(at.getDate())} ${pad(at.getHours())}:${pad(
        at.getMinutes(),
      )}`;
    }, recorded!);
    await expect(row).toContainText(shown);
    await page.close();
  });
});
