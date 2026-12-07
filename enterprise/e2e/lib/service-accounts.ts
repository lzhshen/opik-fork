import { type APIRequestContext, type BrowserContext, expect } from "@playwright/test";

import { RD } from "./people";

/**
 * A fresh key of a service account in rd-agent-platform that is in effect: the platform admin creates the account
 * with its first key; when it already exists (a re-run), its manager li.na issues one more.
 * Keys are secrets: callers must never print them.
 */
export const keyOfServiceAccount = async (
  people: { "zhang.wei": BrowserContext; "li.na": BrowserContext },
  name: string,
  role: "Read" | "Write",
  purpose: string,
): Promise<string> => {
  const created = await people["zhang.wei"].request.post(`/enterprise-api/workspaces/${RD}/service-accounts`, {
    data: { name, role, purpose },
  });
  if (created.status() === 201) return (await created.json()).initialKey.secret;
  expect(created.status(), `creating ${name}`).toBe(409);

  const listed = await (await people["li.na"].request.get(`/enterprise-api/workspaces/${RD}/service-accounts`)).json();
  const account = listed.find((row: { name: string }) => row.name === name);
  expect(String(account?.roleId).toLowerCase(), `${name} exists with role ${role}`).toBe(role.toLowerCase());
  const issued = await people["li.na"].request.post(
    `/enterprise-api/workspaces/${RD}/service-accounts/${account.id}/keys`,
  );
  expect(issued.status(), `issuing a key of ${name}`).toBe(201);
  return (await issued.json()).secret;
};

/** What an application sends Opik's API: its key in `Authorization`, the workspace in `Comet-Workspace`. */
export const opikWithKey = (application: APIRequestContext, key: string, workspace: string) => {
  const headers = { Authorization: key, "Comet-Workspace": workspace };
  const url = (path: string) => `/api/v1/private${path}`;
  return {
    get: (path: string) => application.get(url(path), { headers }),
    post: (path: string, data: unknown) => application.post(url(path), { headers, data }),
  };
};
