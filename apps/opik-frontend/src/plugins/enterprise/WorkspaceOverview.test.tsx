import {
  act,
  cleanup,
  fireEvent,
  renderHook,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { useLocale } from "./i18n";
import {
  LIU_YANG,
  fakeEnterpriseApi,
  myPermissions,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RD = "rd-agent-platform";

type OpikProject = {
  id: string;
  name: string;
  last_updated_at: string;
  last_updated_trace_at?: string;
  traces: number;
};

// rd-agent-platform's projects in Opik (fixtures.md), most recently updated first as Opik lists them.
const RD_PROJECTS: OpikProject[] = [
  {
    id: "p-support-agent",
    name: "support-agent",
    last_updated_at: "2026-12-01T08:00:00Z",
    last_updated_trace_at: "2026-12-06T08:00:00Z",
    traces: 1284,
  },
  {
    id: "p-rag-search",
    name: "rag-search",
    last_updated_at: "2026-12-05T08:00:00Z",
    traces: 312,
  },
  {
    id: "p-code-review-bot",
    name: "code-review-bot",
    last_updated_at: "2026-11-28T08:00:00Z",
    last_updated_trace_at: "2026-12-02T08:00:00Z",
    traces: 45,
  },
];

/** rd-agent-platform as `GET /enterprise-api/workspaces/{name}/summary` answers it (fixtures.md). */
const RD_SUMMARY = {
  name: RD,
  createdAt: "2026-11-03T09:00:00Z",
  memberCount: 3,
  managers: [
    { account: "li.na", name: "李娜", department: "研发 · Agent 组" },
  ],
};

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

/** Opik answers with these projects: the first `size` of them for a page, a project by id, its trace counts. */
const opikHas = (projects: OpikProject[]) => {
  restoreOpik();
  restoreOpik = fakeOpikBackend(opikRequests, undefined, (url) => {
    const byId = projects.find(({ id }) => url.endsWith(`/${id}`));
    if (byId) return byId;
    if (url.endsWith("/projects/stats")) {
      return {
        content: projects.map(({ id, traces }) => ({
          project_id: id,
          trace_count: traces,
        })),
        total: projects.length,
      };
    }
    if (url.endsWith("/projects/")) {
      return { content: projects, total: projects.length, page: 1, size: 5 };
    }
    return undefined;
  });
};

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests);
  useAppStore.getState().setActiveWorkspaceName("");
  useAppStore.getState().setActiveProjectId(null);
});

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

afterEach(() => {
  cleanup();
  switchTo("zh");
  restoreOpik();
  usePluginsStore.setState({
    UserMenu: null,
    SidebarWorkspaceSelector: null,
    sidebarSections: [],
  });
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

/** Signs the person in to `workspace` acting with `role`; the management service summarises it as `summary`. */
const signedIn = (
  principal: object,
  workspace: string,
  role: "Manage" | "Write" | "Annotate" | "Read",
  summary: object,
) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(workspace),
    [`/enterprise-api/workspaces/${workspace}/my-permissions`]:
      myPermissions(role),
    [`/enterprise-api/workspaces/${workspace}/summary`]: {
      status: 200,
      body: summary,
    },
  });

/** The value shown on the number card labelled `label`. */
const card = (label: string) =>
  screen.getByRole("group", { name: label }).textContent?.replace(label, "");

describe("US-OVW-01 AC-1: number cards", () => {
  it("刘洋 sees 3 projects, 3 members and the creation date 2026-11-03", async () => {
    opikHas(RD_PROJECTS);
    signedIn(LIU_YANG, RD, "Read", RD_SUMMARY);
    await openInBrowser(`/${RD}/overview`);

    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    await waitFor(() => expect(card("项目数")).toBe("3"));
    await waitFor(() => expect(card("成员数")).toBe("3"));
    expect(card("创建时间")).toBe("2026-11-03");
    expect(screen.getAllByRole("group").map((group) => group.getAttribute("aria-label"))).toEqual([
      "项目数",
      "成员数",
      "创建时间",
    ]);
  });
});
