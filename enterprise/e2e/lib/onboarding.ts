import { type Browser, expect } from "@playwright/test";

import { CS, RD, opik, seedWorkspaces, signedInAs } from "./people";
import { compose } from "./stack";

export const SEARCH_TEAM = "rd-search-team";
export const AGENT_CHAT = "agent-chat";
export const SUPPORT_AGENT = "support-agent";
export const ONLINE_ASSISTANT = "online-assistant";
/** The annotation queue each sample project has, scoring traces on HELPFULNESS. */
export const QUEUE = "us-acc-01-review";
export const HELPFULNESS = "helpfulness";

/** What the role smoke list creates (ui.md 原有页面按角色冒烟清单), removed again before each run. */
export const SMOKE = {
  managerProject: "us-acc-01-li-na",
  writerProject: "us-acc-01-wang-lei",
  writerPrompt: "us-acc-01-prompt",
  writerDataset: "us-acc-01-dataset",
};

/** A sample project of fixtures.md with one trace in it, sitting in its annotation queue. */
export type SampleProject = { workspace: string; projectId: string; traceId: string; queueId: string };

/** People 场景一 brings in: they start with no workspace and, but for 赵敏, have never signed in (fixtures.md). */
const NEWCOMERS = ["zhao.min", "gao.peng", "he.fang"];

const sql = (statement: string) =>
  compose(
    "exec", "-T", "mysql",
    "mysql", "-uroot", "-popik", "--default-character-set=utf8mb4", "opik_enterprise", "-e", statement,
  );

/** Opik data left in rd-search-team by an earlier run, removed by the platform admin who can manage every workspace. */
const emptySearchTeam = async (browser: Browser) => {
  const admin = await signedInAs(browser, "zhang.wei");
  const api = opik(admin.request, SEARCH_TEAM);
  const projects = await api.get("/projects?size=100");
  if (projects.ok()) {
    for (const project of (await projects.json()).content ?? []) {
      const deleted = await api.delete(`/projects/${project.id}`);
      expect(deleted.status(), `removing ${project.name} from ${SEARCH_TEAM}`).toBe(204);
    }
  }
  await admin.close();
};

type Api = ReturnType<typeof opik>;

const found = async (api: Api, path: string, name: string): Promise<Array<{ id: string; name: string }>> => {
  const response = await api.get(`${path}?name=${encodeURIComponent(name)}&size=100`);
  expect(response.status(), `looking up ${name}: ${await response.text()}`).toBe(200);
  return ((await response.json()).content ?? []).filter((item: { name: string }) => item.name === name);
};

/** Removes what the role smoke list created in rd-agent-platform on an earlier run. */
const removeSmokeLeftovers = async (api: Api) => {
  for (const name of [SMOKE.managerProject, SMOKE.writerProject]) {
    for (const { id } of await found(api, "/projects", name)) expect((await api.delete(`/projects/${id}`)).ok()).toBe(true);
  }
  for (const { id } of await found(api, "/prompts", SMOKE.writerPrompt)) {
    expect((await api.delete(`/prompts/${id}`)).ok()).toBe(true);
  }
  for (const { id } of await found(api, "/datasets", SMOKE.writerDataset)) {
    expect((await api.delete(`/datasets/${id}`)).ok()).toBe(true);
  }
};

/** fixtures.md's sample project, created by the workspace's manager if missing, with a fresh trace in its queue. */
const sampleProject = async (api: Api, workspace: string, project: string): Promise<SampleProject> => {
  const created = await api.post("/projects/", { name: project });
  expect([201, 409], `creating ${project}: ${await created.text()}`).toContain(created.status());
  const [{ id: projectId }] = await found(api, "/projects", project);

  const definition = await api.post("/feedback-definitions", {
    name: HELPFULNESS,
    type: "numerical",
    details: { min: 0, max: 1 },
  });
  expect([201, 409], `defining ${HELPFULNESS}: ${await definition.text()}`).toContain(definition.status());

  const trace = await api.post("/traces", {
    project_name: project,
    name: "us-acc-01",
    start_time: new Date().toISOString(),
    input: { question: "退货流程是什么？" },
    output: { answer: "七天内可申请退货。" },
  });
  expect(trace.status(), await trace.text()).toBe(201);
  const traceId = trace.headers().location!.split("/").pop()!;
  // ClickHouse makes the trace readable a moment after it is accepted.
  await expect.poll(async () => (await api.get(`/traces/${traceId}`)).status()).toBe(200);

  let [queue] = (await found(api, "/annotation-queues", QUEUE)).filter(
    (candidate) => (candidate as { project_id?: string }).project_id === projectId,
  );
  if (!queue) {
    const createdQueue = await api.post("/annotation-queues", {
      name: QUEUE,
      project_id: projectId,
      scope: "trace",
      feedback_definition_names: [HELPFULNESS],
    });
    expect(createdQueue.status(), await createdQueue.text()).toBe(201);
    [queue] = (await found(api, "/annotation-queues", QUEUE)).filter(
      (candidate) => (candidate as { project_id?: string }).project_id === projectId,
    );
  }
  const added = await api.post(`/annotation-queues/${queue.id}/items/add`, { ids: [traceId] });
  expect(added.status(), await added.text()).toBe(204);
  return { workspace, projectId, traceId, queueId: queue.id };
};

/** Sample data the role smoke list works on, prepared by each workspace's manager. */
const prepareSampleData = async (browser: Browser) => {
  const liNa = await signedInAs(browser, "li.na");
  const zhouTing = await signedInAs(browser, "zhou.ting");
  await removeSmokeLeftovers(opik(liNa.request, RD));
  const rd = await sampleProject(opik(liNa.request, RD), RD, SUPPORT_AGENT);
  const cs = await sampleProject(opik(zhouTing.request, CS), CS, ONLINE_ASSISTANT);
  await liNa.close();
  await zhouTing.close();
  return { rd, cs };
};

/**
 * Puts the stack back where 场景一 starts, whatever an earlier run left (AC-4): fixtures.md's rd-agent-platform and
 * cs-chatbot with their members, no rd-search-team (a workspace cannot be deleted through the product, so its rows go),
 * the newcomers without a workspace or a sign-in, and 何芳 in the employee directory; then the sample projects
 * support-agent and online-assistant each get a fresh trace in their annotation queue, and what the role smoke list
 * created last time is gone.
 */
export const resetOnboardingFixture = async (browser: Browser): Promise<{ rd: SampleProject; cs: SampleProject }> => {
  await seedWorkspaces(browser);
  await emptySearchTeam(browser);
  const newcomers = NEWCOMERS.map((account) => `'${account}'`).join(", ");
  const searchTeam = `SELECT id FROM workspace WHERE name = '${SEARCH_TEAM}'`;
  sql(
    [
      "DELETE k FROM service_account_api_key k JOIN service_account a ON a.id = k.service_account_id " +
        `WHERE a.workspace_id IN (${searchTeam})`,
      `DELETE FROM service_account WHERE workspace_id IN (${searchTeam})`,
      `DELETE FROM workspace_member WHERE workspace_id IN (${searchTeam})`,
      `DELETE FROM workspace WHERE name = '${SEARCH_TEAM}'`,
      `DELETE FROM workspace_member WHERE account IN (${newcomers})`,
      `DELETE FROM identity_session WHERE account IN (${newcomers})`,
      `DELETE FROM identity_user WHERE account IN (${newcomers})`,
      "INSERT INTO identity_directory_employee (account, name, department) VALUES ('he.fang', '何芳', '测试部') " +
        "ON DUPLICATE KEY UPDATE name = VALUES(name), department = VALUES(department)",
    ].join("; "),
  );
  return prepareSampleData(browser);
};
