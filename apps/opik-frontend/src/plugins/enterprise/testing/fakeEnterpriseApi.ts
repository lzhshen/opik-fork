import { vi } from "vitest";

type Reply = { status: number; body?: unknown };
type Route = (init?: RequestInit) => Reply;

/**
 * Stands in for the management service at the fetch boundary: each `/enterprise-api/...` path answers with the
 * given reply. Unknown paths answer 404. Returns the spy so tests can inspect what was sent.
 */
export const fakeEnterpriseApi = (routes: Record<string, Reply | Route>) => {
  const fetchSpy = vi.fn(
    async (input: RequestInfo | URL, init?: RequestInit) => {
      const path = new URL(String(input), "http://localhost").pathname;
      const route = routes[path];
      const reply: Reply =
        typeof route === "function" ? route(init) : (route ?? { status: 404 });
      return new Response(
        reply.body === undefined ? null : JSON.stringify(reply.body),
        {
          status: reply.status,
          headers: { "Content-Type": "application/json" },
        },
      );
    },
  );
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
};

export const ADMIN = {
  account: "admin",
  name: "admin",
  department: "",
  platformRole: "PLATFORM_ADMIN",
};

export const LI_NA = {
  account: "li.na",
  name: "李娜",
  department: "研发 · Agent 组",
  platformRole: "MEMBER",
};

export const GAO_PENG = {
  account: "gao.peng",
  name: "高鹏",
  department: "研发 · Agent 组",
  platformRole: "MEMBER",
};
