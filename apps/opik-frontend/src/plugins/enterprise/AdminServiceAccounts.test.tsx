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
  RD_MEMBERS,
  RD_SERVICE_ACCOUNTS,
  ZHANG_WEI,
  fakeEnterpriseApi,
  myPermissions,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import { fakeOpikBackend, openInBrowser } from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const RISK = "risk-llm-eval";
const ALL_SERVICE_ACCOUNTS = "/enterprise-api/service-accounts";
const RAG_SEARCH = "sa-rag-search-prompts";

/** Every service account of fixtures.md as `GET /enterprise-api/service-accounts` lists them, pending first. */
const seededServiceAccounts = () => {
  const [support, ci, ragSearch] = RD_SERVICE_ACCOUNTS.map((account) => ({
    ...account,
  }));
  return [
    ragSearch,
    support,
    ci,
    {
      id: "sa-online-assistant-feedback",
      name: "online-assistant-feedback",
      workspaceName: CS,
      roleId: "write",
      roleName: "Write",
      purpose: "在线助手把用户的点赞 / 点踩回写为反馈分数",
      keyCount: 1,
      lastUsedAt: null,
      status: "ACTIVE",
      requestedByAccount: "zhou.ting",
      requestedByName: "周婷",
    },
  ];
};

type Reply = { status: number; body?: unknown };
type ServiceAccountRow = ReturnType<typeof seededServiceAccounts>[number];

/**
 * The management service holding `accounts` for everyone: 张伟 (platform admin) or 李娜 (rd-agent-platform's
 * manager) signed in. Approving and rejecting answer as the service would, or with `reviewReply` when given.
 */
const managementService = (
  principal: typeof ZHANG_WEI | typeof LI_NA,
  accounts: ServiceAccountRow[] = seededServiceAccounts(),
  reviewReply?: Reply,
) => {
  const review =
    (decision: "approve" | "reject", account: ServiceAccountRow) =>
    (init?: RequestInit): Reply => {
      if (init?.method !== "POST") return { status: 404 };
      if (reviewReply) return reviewReply;
      if (decision === "reject") {
        accounts.splice(accounts.indexOf(account), 1);
        return { status: 204 };
      }
      account.status = "ACTIVE";
      return { status: 200, body: account };
    };
  const fetchSpy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS, RISK),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]:
      myPermissions("Manage"),
    [`/enterprise-api/workspaces/${RD}/members`]: {
      status: 200,
      body: RD_MEMBERS,
    },
    [`/enterprise-api/workspaces/${RD}/service-accounts`]: () => ({
      status: 200,
      body: accounts.filter((account) => account.workspaceName === RD),
    }),
    [ALL_SERVICE_ACCOUNTS]: () =>
      principal.platformRole === "PLATFORM_ADMIN"
        ? { status: 200, body: accounts }
        : { status: 403 },
    ...Object.fromEntries(
      accounts.flatMap((account) => [
        [
          `${ALL_SERVICE_ACCOUNTS}/${account.id}/approve`,
          review("approve", account),
        ],
        [
          `${ALL_SERVICE_ACCOUNTS}/${account.id}/reject`,
          review("reject", account),
        ],
      ]),
    ),
  });
  return { fetchSpy, accounts };
};

const requested = (
  spy: ReturnType<typeof fakeEnterpriseApi>,
  path: string,
  method?: string,
) =>
  spy.mock.calls.filter(
    ([input, init]) =>
      new URL(String(input), "http://localhost").pathname === path &&
      (method === undefined || init?.method === method),
  );

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

const tableRows = () => screen.getAllByRole("row").slice(1);

const rowOf = async (name: string) =>
  (await screen.findByText(name, { selector: "td" })).closest(
    "tr",
  ) as HTMLElement;

beforeEach(() => {
  window.localStorage.clear();
  restoreOpik = fakeOpikBackend([]);
  useAppStore.getState().setActiveWorkspaceName("");
});

let restoreOpik: () => void;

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

describe("US-SA-02 AC-1: every service account, pending ones first", () => {
  it("张伟 sees rag-search-prompts first, waiting for review, the other three in effect, each with its workspace", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/service-accounts");

    expect(
      await screen.findByRole("heading", { name: "服务账号" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "全平台的服务账号总览，待审批的排在最前。新建请到对应工作区的 访问管理 → 服务账号。",
      ),
    ).toBeInTheDocument();
    await waitFor(() => expect(tableRows()).toHaveLength(4));
    expect(
      screen.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual([
      "名称",
      "工作区",
      "角色",
      "用途",
      "Key",
      "最近使用",
      "状态",
      "申请人",
      "",
    ]);
    const [first, ...others] = tableRows();
    const cells = within(first).getAllByRole("cell");
    expect(cells[0]).toHaveTextContent("rag-search-prompts");
    expect(cells[1]).toHaveTextContent(RD);
    expect(cells[2]).toHaveTextContent("只读");
    expect(cells[6]).toHaveTextContent("待审批");
    expect(cells[7]).toHaveTextContent("李娜");
    expect(
      within(first).getByRole("button", { name: "审批" }),
    ).toBeInTheDocument();
    expect(
      others.map((row) => within(row).getAllByRole("cell")[6].textContent),
    ).toEqual(["已生效", "已生效", "已生效"]);
    expect(
      others.map((row) => within(row).getAllByRole("cell")[1].textContent),
    ).toEqual([RD, RD, CS]);
    others.forEach((row) =>
      expect(
        within(row).queryByRole("button", { name: "审批" }),
      ).not.toBeInTheDocument(),
    );
  });

  it("张伟 switches between 工作区 and 服务账号 in the admin console's left menu", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/workspaces");

    const menu = await screen.findByRole("navigation", { name: "管理后台" });
    fireEvent.click(within(menu).getByRole("link", { name: "服务账号" }));

    await waitFor(() =>
      expect(window.location.pathname).toBe("/admin/service-accounts"),
    );
    expect(
      await screen.findByRole("heading", { name: "服务账号" }),
    ).toBeInTheDocument();
    fireEvent.click(
      within(screen.getByRole("navigation", { name: "管理后台" })).getByRole(
        "link",
        { name: "工作区" },
      ),
    );
    await waitFor(() =>
      expect(window.location.pathname).toBe("/admin/workspaces"),
    );
  });
});

describe("US-SA-02 AC-7: only platform admins review", () => {
  it("李娜 opening the page is sent back to her workspace, and the list is never asked for", async () => {
    const { fetchSpy } = managementService(LI_NA);
    await openInBrowser("/admin/service-accounts");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(
      screen.queryByRole("button", { name: "审批" }),
    ).not.toBeInTheDocument();
    expect(requested(fetchSpy, ALL_SERVICE_ACCOUNTS)).toHaveLength(0);
  });
});
