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
import { toast } from "@/ui/use-toast";
import { useLocale } from "./i18n";
import {
  LI_NA,
  RD_SERVICE_ACCOUNTS,
  ZHANG_WEI,
  fakeEnterpriseApi,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const RISK = "risk-llm-eval";
const RD_SEARCH = "rd-search-team";
const ALL_SERVICE_ACCOUNTS = "/enterprise-api/service-accounts";
const SUMMARIES = [
  "/enterprise-api/workspaces/summary",
  "/enterprise-api/service-accounts/summary",
  "/enterprise-api/users/summary",
];

type ServiceAccountRow = (typeof RD_SERVICE_ACCOUNTS)[number];

const workspace = (name: string, status = "ACTIVE", managers = ["li.na"]) => ({
  name,
  status,
  managers: managers.map((account) => ({ account, name: account })),
  memberCount: managers.length,
  serviceAccountCount: 0,
  createdAt: "2026-11-03T09:00:00Z",
});

/** fixtures.md's service accounts: three in effect, rag-search-prompts waiting for approval. */
const seededServiceAccounts = (): ServiceAccountRow[] => [
  ...RD_SERVICE_ACCOUNTS.map((account) => ({ ...account })),
  {
    ...RD_SERVICE_ACCOUNTS[0],
    id: "sa-online-assistant-feedback",
    name: "online-assistant-feedback",
    workspaceName: CS,
    status: "ACTIVE",
  },
];

type Platform = {
  workspaces?: ReturnType<typeof workspace>[];
  serviceAccounts?: ServiceAccountRow[];
};

/**
 * The management service as 张伟 (or `principal`) finds it: fixtures.md's three workspaces, nine people of whom six
 * signed in within the last 7 days, and the service accounts. The overview's summaries answer from that state, and
 * approving a request puts it in effect, as the service does.
 */
const managementService = (
  principal: typeof ZHANG_WEI | typeof LI_NA = ZHANG_WEI,
  {
    workspaces = [workspace(RD), workspace(CS), workspace(RISK)],
    serviceAccounts = seededServiceAccounts(),
  }: Platform = {},
) => {
  const adminOnly = (reply: () => unknown) => () =>
    principal.platformRole === "PLATFORM_ADMIN"
      ? { status: 200, body: reply() }
      : { status: 403 };
  const inUse = () => workspaces.filter(({ status }) => status === "ACTIVE");
  return fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    "/enterprise-api/workspaces": adminOnly(() => workspaces),
    "/enterprise-api/workspaces/summary": adminOnly(() => ({
      activeCount: inUse().length,
      archivedCount: workspaces.length - inUse().length,
      workspacesWithoutManager: inUse()
        .filter(({ managers }) => managers.length === 0)
        .map(({ name }) => name),
    })),
    "/enterprise-api/users/summary": adminOnly(() => ({
      totalCount: 9,
      activeLast7DaysCount: 6,
    })),
    "/enterprise-api/service-accounts/summary": adminOnly(() => ({
      activeCount: serviceAccounts.filter(
        (account) =>
          account.status === "ACTIVE" &&
          inUse().some(({ name }) => name === account.workspaceName),
      ).length,
      pendingApprovalCount: serviceAccounts.filter(
        ({ status }) => status === "PENDING_APPROVAL",
      ).length,
    })),
    [ALL_SERVICE_ACCOUNTS]: adminOnly(() => serviceAccounts),
    ...Object.fromEntries(
      serviceAccounts.map((account) => [
        `${ALL_SERVICE_ACCOUNTS}/${account.id}/approve`,
        (init?: RequestInit) => {
          if (init?.method !== "POST") return { status: 404 };
          account.status = "ACTIVE";
          return { status: 200, body: account };
        },
      ]),
    ),
  });
};

const requested = (spy: ReturnType<typeof fakeEnterpriseApi>, path: string) =>
  spy.mock.calls.filter(
    ([input]) => new URL(String(input), "http://localhost").pathname === path,
  );

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

const toDoList = async (name = "待办事项") =>
  within(await screen.findByRole("region", { name }));

const card = async (name: string) =>
  within(await screen.findByRole("region", { name }));

const toDoItem = async (text: string) =>
  (await screen.findByText(text)).closest("li") as HTMLElement;

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  // Opik's toasts live in a module-wide store; close the last one so the next page starts without it.
  toast({}).dismiss();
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

describe("US-ADM-01 AC-2: a service account request waiting for approval is on the to-do list", () => {
  it("张伟 sees 1 个服务账号申请等待审批 and 去处理 takes him to the service accounts page", async () => {
    managementService();
    await openInBrowser("/admin/overview");

    const item = await toDoItem("1 个服务账号申请等待审批");
    expect(within(item).getByText("待审批")).toBeInTheDocument();
    fireEvent.click(within(item).getByRole("button", { name: "去处理" }));

    await waitFor(() =>
      expect(window.location.pathname).toBe("/admin/service-accounts"),
    );
    expect(
      await screen.findByRole("heading", { name: "服务账号" }),
    ).toBeInTheDocument();
    expect(
      await screen.findByText("rag-search-prompts", { selector: "td" }),
    ).toBeInTheDocument();
  });
});

describe("US-ADM-01 AC-3: a workspace without a manager is on the to-do list", () => {
  it("张伟 sees 1 个工作区没有管理者：rd-search-team marked 需关注, and 去处理 takes him to the workspaces page", async () => {
    managementService(ZHANG_WEI, {
      workspaces: [
        workspace(RD),
        workspace(CS),
        workspace(RISK),
        workspace(RD_SEARCH, "ACTIVE", []),
      ],
      serviceAccounts: [],
    });
    await openInBrowser("/admin/overview");

    const item = await toDoItem(`1 个工作区没有管理者：${RD_SEARCH}`);
    expect(within(item).getByText("需关注")).toBeInTheDocument();
    fireEvent.click(within(item).getByRole("button", { name: "去处理" }));

    await waitFor(() =>
      expect(window.location.pathname).toBe("/admin/workspaces"),
    );
    expect(
      await screen.findByRole("heading", { name: "工作区" }),
    ).toBeInTheDocument();
    expect(await screen.findByText(RD_SEARCH)).toBeInTheDocument();
  });
});

describe("US-ADM-01 AC-4: once dealt with, the to-do is gone", () => {
  it("张伟 approves rag-search-prompts and back on 概览 there is nothing to do", async () => {
    managementService();
    await openInBrowser("/admin/overview");
    const item = await toDoItem("1 个服务账号申请等待审批");
    expect(
      (await toDoList()).getAllByRole("listitem").map((li) => li.textContent),
    ).toHaveLength(1);

    fireEvent.click(within(item).getByRole("button", { name: "去处理" }));
    const row = (
      await screen.findByText("rag-search-prompts", { selector: "td" })
    ).closest("tr") as HTMLElement;
    fireEvent.click(within(row).getByRole("button", { name: "审批" }));
    const dialog = await screen.findByRole("dialog", {
      name: "审批服务账号申请",
    });
    fireEvent.click(within(dialog).getByRole("button", { name: "通过" }));
    await waitFor(() =>
      expect(
        screen.queryByRole("dialog", { name: "审批服务账号申请" }),
      ).not.toBeInTheDocument(),
    );
    fireEvent.click(
      within(screen.getByRole("navigation", { name: "管理后台" })).getByRole(
        "link",
        { name: "概览" },
      ),
    );

    await waitFor(() =>
      expect(window.location.pathname).toBe("/admin/overview"),
    );
    const toDo = await toDoList();
    expect(await toDo.findByText("没有待处理事项")).toBeInTheDocument();
    expect(toDo.queryByRole("button", { name: "去处理" })).toBeNull();
  });
});

describe("US-ADM-01 AC-5: the number cards", () => {
  it("shows 3 workspaces, 9 users with those active in the last 7 days, 3 service accounts with 1 more pending", async () => {
    managementService();
    await openInBrowser("/admin/overview");

    const workspaces = await card("工作区");
    expect(await workspaces.findByText("3")).toBeInTheDocument();
    expect(workspaces.queryByText(/已归档/)).toBeNull();
    const users = await card("用户");
    expect(await users.findByText("9")).toBeInTheDocument();
    expect(users.getByText("近 7 日活跃 6 人")).toBeInTheDocument();
    const serviceAccounts = await card("服务账号");
    expect(await serviceAccounts.findByText("3")).toBeInTheDocument();
    expect(serviceAccounts.getByText("另有 1 个待审批")).toBeInTheDocument();
  });

  it("has US-ADM-02's usage beside them (see AdminUsage.test.tsx), and asks nothing of Opik without usage", async () => {
    managementService();
    await openInBrowser("/admin/overview");
    await (await card("用户")).findByText("9");

    for (const usage of ["昨日 span 数", "每日 span 数", "各工作区用量"]) {
      expect(await screen.findByRole("region", { name: usage })).toBeVisible();
    }
    expect(opikRequests).toEqual([]);
  });
});

describe("US-ADM-01 AC-6: archived workspaces are counted apart", () => {
  it("with risk-llm-eval archived, the workspaces card shows 2 and 另有 1 个已归档", async () => {
    managementService(ZHANG_WEI, {
      workspaces: [workspace(RD), workspace(CS), workspace(RISK, "ARCHIVED")],
    });
    await openInBrowser("/admin/overview");

    const workspaces = await card("工作区");
    expect(await workspaces.findByText("2")).toBeInTheDocument();
    expect(workspaces.getByText("另有 1 个已归档")).toBeInTheDocument();
  });
});

describe("US-ADM-01: the overview in English (rule 8)", () => {
  it("shows the to-do list, its buttons and the cards in English", async () => {
    switchTo("en");
    managementService(ZHANG_WEI, {
      workspaces: [
        workspace(RD),
        workspace(CS),
        workspace(RISK, "ARCHIVED"),
        workspace(RD_SEARCH, "ACTIVE", []),
      ],
    });
    await openInBrowser("/admin/overview");

    expect(
      await screen.findByRole("heading", { name: "Overview" }),
    ).toBeInTheDocument();
    const toDo = await toDoList("To do");
    const pending = await toDoItem("1 service account request(s) waiting");
    expect(within(pending).getByText("Pending")).toBeInTheDocument();
    const attention = await toDoItem(
      `1 workspace(s) without a manager: ${RD_SEARCH}`,
    );
    expect(within(attention).getByText("Attention")).toBeInTheDocument();
    expect(toDo.getAllByRole("button", { name: "Review" })).toHaveLength(2);
    const workspaces = await card("Workspaces");
    expect(await workspaces.findByText("3")).toBeInTheDocument();
    expect(workspaces.getByText("1 archived")).toBeInTheDocument();
    expect(
      (await card("Users")).getByText("6 active in last 7 days"),
    ).toBeInTheDocument();
    expect(
      (await card("Service accounts")).getByText("1 pending"),
    ).toBeInTheDocument();
  });

  it("says there is nothing to do in English", async () => {
    switchTo("en");
    managementService(ZHANG_WEI, { serviceAccounts: [] });
    await openInBrowser("/admin/overview");

    expect(
      await (await toDoList("To do")).findByText("Nothing needs attention"),
    ).toBeInTheDocument();
  });
});

describe("US-ADM-01: only platform admins see the overview", () => {
  it("李娜 opening it is sent back to her workspace and no summary is ever asked for", async () => {
    const fetchSpy = managementService(LI_NA);
    await openInBrowser("/admin/overview");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(screen.queryByRole("region", { name: "待办事项" })).toBeNull();
    for (const summary of SUMMARIES) {
      expect(requested(fetchSpy, summary)).toHaveLength(0);
    }
  });
});
