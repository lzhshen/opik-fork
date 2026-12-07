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
  RD_MEMBERS,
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
const RISK = "risk-llm-eval";

type Member = (typeof RD_MEMBERS)[number];
type Detail = {
  name: string;
  status: string;
  createdAt: string;
  memberCount: number;
  serviceAccountCount: number;
  managers: Member[];
  members: Member[];
  serviceAccounts: typeof RD_SERVICE_ACCOUNTS;
};

const RISK_MEMBERS: Member[] = [
  {
    account: "sun.hao",
    name: "孙浩",
    department: "风控部",
    roleId: "manage",
    roleName: "Manage",
    joinedAt: "2026-11-20T09:00:00Z",
    neverSignedIn: false,
  },
  {
    account: "lin.yue",
    name: "林悦",
    department: "风控部",
    roleId: "annotate",
    roleName: "Annotate",
    joinedAt: "2026-11-21T09:00:00Z",
    neverSignedIn: false,
  },
];

const PROJECTS = { [RD]: 3, [RISK]: 1 };

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests, () => 200, PROJECTS);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  // Opik's toasts live in a module-wide store; close the last one so the next page starts without it.
  toast({}).dismiss();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null, sidebarSections: [] });
  const { result } = renderHook(() => useLocale());
  if (result.current.locale !== "zh") act(() => result.current.toggleLocale());
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

/**
 * 张伟 signed in to a management service holding rd-agent-platform and risk-llm-eval (fixtures.md, 王磊 optionally a
 * second manager of rd-agent-platform). It answers the detail, revoking and appointing the way the real one does.
 */
const zhangWeiLookingInto = ({ wangLeiManages = false } = {}) => {
  const details: Record<string, Detail> = {
    [RD]: {
      name: RD,
      status: "ACTIVE",
      createdAt: "2026-11-03T09:00:00Z",
      memberCount: 3,
      serviceAccountCount: 3,
      managers: [],
      members: RD_MEMBERS.map((member) =>
        wangLeiManages && member.account === "wang.lei"
          ? { ...member, roleId: "manage", roleName: "Manage" }
          : { ...member },
      ),
      serviceAccounts: RD_SERVICE_ACCOUNTS,
    },
    [RISK]: {
      name: RISK,
      status: "ACTIVE",
      createdAt: "2026-11-20T09:00:00Z",
      memberCount: 2,
      serviceAccountCount: 0,
      managers: [],
      members: RISK_MEMBERS.map((member) => ({ ...member })),
      serviceAccounts: [],
    },
  };
  const detailOf = (workspace: string) => {
    const detail = details[workspace];
    detail.managers = detail.members.filter(
      ({ roleId }) => roleId === "manage",
    );
    return detail;
  };
  const summaryOf = (workspace: string) => {
    const detail = detailOf(workspace);
    return {
      name: detail.name,
      status: detail.status,
      managers: detail.managers.map(({ account, name }) => ({ account, name })),
      memberCount: detail.memberCount,
      serviceAccountCount: detail.serviceAccountCount,
      createdAt: detail.createdAt,
    };
  };
  const revoked: { workspace: string; account: string; method?: string }[] =
    [];
  const appointed: { workspace: string; account: string }[] = [];
  const routes: Parameters<typeof fakeEnterpriseApi>[0] = {
    "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, RISK),
    "/enterprise-api/workspaces": () => ({
      status: 200,
      body: [RD, RISK].map(summaryOf),
    }),
    "/enterprise-api/directory/employees": () => ({
      status: 200,
      body: RISK_MEMBERS.map(({ account, name, department }) => ({
        account,
        name,
        department,
      })),
    }),
  };
  [RD, RISK].forEach((workspace) => {
    routes[`/enterprise-api/workspaces/${workspace}`] = () => ({
      status: 200,
      body: detailOf(workspace),
    });
    routes[`/enterprise-api/workspaces/${workspace}/members`] = () => ({
      status: 200,
      body: details[workspace].members,
    });
    routes[`/enterprise-api/workspaces/${workspace}/managers`] = (init) => {
      const { account } = JSON.parse(String(init?.body));
      appointed.push({ workspace, account });
      const member = details[workspace].members.find(
        (candidate) => candidate.account === account,
      )!;
      member.roleId = "manage";
      member.roleName = "Manage";
      return { status: 200, body: summaryOf(workspace) };
    };
    details[workspace].members.forEach(({ account }) => {
      routes[`/enterprise-api/workspaces/${workspace}/managers/${account}`] = (
        init,
      ) => {
        revoked.push({ workspace, account, method: init?.method });
        const member = details[workspace].members.find(
          (candidate) => candidate.account === account,
        )!;
        member.roleId = "write";
        member.roleName = "Write";
        return { status: 200, body: detailOf(workspace) };
      };
    });
  });
  const fetchSpy = fakeEnterpriseApi(routes);
  return { fetchSpy, revoked, appointed };
};

const section = async (heading: string | RegExp) =>
  (await screen.findByRole("heading", { name: heading })).closest(
    "section",
  ) as HTMLElement;

const rowOf = (container: HTMLElement, text: string) =>
  within(container).getByText(text).closest("tr") as HTMLElement;

describe("US-WS-03 AC-1: what the detail page shows", () => {
  it("张伟 clicks rd-agent-platform in the list and sees its counts, managers, members and service accounts", async () => {
    zhangWeiLookingInto();
    await openInBrowser("/admin/workspaces");

    fireEvent.click(await screen.findByRole("link", { name: RD }));

    expect(
      await screen.findByRole("heading", { level: 1, name: RD }),
    ).toBeInTheDocument();
    expect(window.location.pathname).toBe(`/admin/workspaces/${RD}`);
    const tiles = screen.getByRole("list", { name: "概况" });
    await waitFor(() =>
      expect(
        within(tiles)
          .getAllByRole("listitem")
          .map((tile) => tile.textContent),
      ).toEqual(["成员数3", "项目数3", "服务账号3", "创建时间2026-11-03"]),
    );
    expect(opikRequests.map(({ workspace }) => workspace)).toContain(RD);

    const managers = await section("管理者");
    expect(within(managers).getByText("李娜")).toBeInTheDocument();
    expect(within(managers).queryByText("王磊")).not.toBeInTheDocument();

    const members = await section("成员 (3)");
    expect(
      within(members)
        .getAllByRole("row")
        .slice(1)
        .map((row) =>
          within(row)
            .getAllByRole("cell")
            .map((cell) => cell.textContent),
        ),
    ).toEqual([
      ["李娜 li.na", "研发 · Agent 组", "管理", "2026-11-03"],
      ["王磊 wang.lei", "研发 · Agent 组", "读写", "2026-11-05"],
      ["刘洋 liu.yang", "产品部", "只读", "2026-11-12"],
    ]);

    const serviceAccounts = await section("服务账号");
    ["support-agent-prod", "ci-regression-eval", "rag-search-prompts"].forEach(
      (name) =>
        expect(within(serviceAccounts).getByText(name)).toBeInTheDocument(),
    );
    expect(screen.queryByText("近 30 日 span 数")).not.toBeInTheDocument();
    expect(screen.queryByText("最近操作")).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "进入工作区" }),
    ).not.toBeInTheDocument();
  });

  it("opening the detail's address directly keeps 张伟 on it", async () => {
    zhangWeiLookingInto();
    await openInBrowser(`/admin/workspaces/${RD}`);

    expect(
      await screen.findByRole("heading", { level: 1, name: RD }),
    ).toBeInTheDocument();
    expect(window.location.pathname).toBe(`/admin/workspaces/${RD}`);
    expect(
      within(screen.getByRole("navigation", { name: "管理后台" })).getByRole(
        "link",
        { name: "工作区" },
      ),
    ).toHaveAttribute("data-status", "active");
  });
});
