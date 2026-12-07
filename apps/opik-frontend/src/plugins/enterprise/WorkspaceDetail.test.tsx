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
  BuiltInRole,
  LI_NA,
  RD_MEMBERS,
  RD_SERVICE_ACCOUNTS,
  WANG_LEI,
  ZHANG_WEI,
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
  const revoked: { workspace: string; account: string; method?: string }[] = [];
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
      ).toEqual([
        "成员数3",
        "项目数3",
        "服务账号3",
        // US-ADM-02: this management service has no usage to give.
        "近 30 日 span 数暂无数据",
        "创建时间2026-11-03",
      ]),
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
    const main = screen.getByRole("main");
    expect(within(main).queryByText("最近操作")).not.toBeInTheDocument();
    expect(
      within(main).queryByRole("button", { name: "进入工作区" }),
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

describe("US-WS-03 AC-2: revoking a manager", () => {
  it("张伟 removes 王磊 as manager: 李娜 alone remains and 王磊 holds 读写", async () => {
    const { revoked } = zhangWeiLookingInto({ wangLeiManages: true });
    await openInBrowser(`/admin/workspaces/${RD}`);
    const managers = await section("管理者");
    await within(managers).findByText("王磊");

    fireEvent.click(
      within(rowOf(managers, "王磊")).getByRole("button", {
        name: "取消管理者身份",
      }),
    );

    expect(
      await screen.findByText('王磊 不再是管理者，角色改为"读写"'),
    ).toBeInTheDocument();
    expect(revoked).toEqual([
      { workspace: RD, account: "wang.lei", method: "DELETE" },
    ]);
    await waitFor(() =>
      expect(within(managers).queryByText("王磊")).not.toBeInTheDocument(),
    );
    expect(within(managers).getByText("李娜")).toBeInTheDocument();
    const members = await section("成员 (3)");
    expect(rowOf(members, "王磊")).toHaveTextContent("读写");
  });
});

const menu = async (name: string) =>
  within(await screen.findByRole("navigation", { name }))
    .getAllByRole("link")
    .map((link) => link.textContent);

describe("US-WS-03 AC-3: the revoked manager loses the manager's menu at once", () => {
  it("王磊 refreshing rd-agent-platform after being revoked no longer sees 配置 and 访问管理", async () => {
    let role: BuiltInRole = "Manage";
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: WANG_LEI },
      "/enterprise-api/workspaces/mine": myWorkspaces(RD),
      [`/enterprise-api/workspaces/${RD}/my-permissions`]: () =>
        myPermissions(role),
    });
    await openInBrowser(`/${RD}/overview`);
    expect(await menu("工作区")).toEqual([
      "概览",
      "项目",
      "仪表盘",
      "配置",
      "访问管理",
    ]);

    // 张伟 revokes him meanwhile; his session is the same, the page is reloaded.
    role = "Write";
    cleanup();
    await openInBrowser(`/${RD}/overview`);

    expect(await menu("工作区")).toEqual(["概览", "项目", "仪表盘"]);
  });
});

describe("US-WS-03 AC-4: revoking the last manager", () => {
  it("removing 孙浩 leaves risk-llm-eval without a manager, in the detail and in the list", async () => {
    zhangWeiLookingInto();
    await openInBrowser(`/admin/workspaces/${RISK}`);
    const managers = await section("管理者");

    fireEvent.click(
      within(rowOf(managers, "孙浩")).getByRole("button", {
        name: "取消管理者身份",
      }),
    );

    expect(
      await within(managers).findByText(
        "这个工作区还没有管理者，成员和服务账号目前无人负责。",
      ),
    ).toBeInTheDocument();

    fireEvent.click(
      within(screen.getByRole("navigation", { name: "breadcrumb" })).getByRole(
        "link",
        { name: "工作区" },
      ),
    );
    const row = (await screen.findByRole("link", { name: RISK })).closest(
      "tr",
    ) as HTMLElement;
    await waitFor(() =>
      expect(within(row).getAllByRole("cell")[1]).toHaveTextContent(
        /^无管理者$/,
      ),
    );
  });
});

describe("US-WS-03 AC-5: appointing a manager from the detail page", () => {
  it("张伟 appoints 林悦 in risk-llm-eval's detail and she shows among its managers", async () => {
    const { appointed } = zhangWeiLookingInto();
    await openInBrowser(`/admin/workspaces/${RISK}`);
    const managers = await section("管理者");

    fireEvent.click(
      within(managers).getByRole("button", { name: "指定管理者" }),
    );
    const dialog = await screen.findByRole("dialog");
    fireEvent.change(
      within(dialog).getByPlaceholderText("按姓名、账号或部门搜索员工"),
      { target: { value: "林悦" } },
    );
    fireEvent.click(
      await within(dialog).findByRole("button", { name: /林悦/ }),
    );
    fireEvent.click(within(dialog).getByRole("button", { name: "确定" }));

    expect(
      await screen.findByText(`林悦 已成为 ${RISK} 的管理者`),
    ).toBeInTheDocument();
    expect(appointed).toEqual([{ workspace: RISK, account: "lin.yue" }]);
    expect(await within(managers).findByText("林悦")).toBeInTheDocument();
    expect(within(managers).getByText("孙浩")).toBeInTheDocument();
  });
});

describe("US-WS-03: the detail page in English", () => {
  it("shows the tiles, sections, buttons, no-manager notice and toast in English", async () => {
    zhangWeiLookingInto();
    await openInBrowser(`/admin/workspaces/${RISK}`);
    await section("管理者");
    fireEvent.keyDown(screen.getByRole("button", { name: "打开用户菜单" }), {
      key: "Enter",
    });
    fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));

    const tiles = await screen.findByRole("list", { name: "Overview" });
    expect(
      within(tiles)
        .getAllByRole("listitem")
        .map((tile) => tile.firstChild?.textContent),
    ).toEqual([
      "Members",
      "Projects",
      "Service accounts",
      "Spans, last 30 days",
      "Created",
    ]);
    const members = await section("Members (2)");
    expect(
      within(members)
        .getAllByRole("columnheader")
        .map((header) => header.textContent),
    ).toEqual(["Name / Username", "Department", "Workspace role", "Joined"]);
    expect(rowOf(members, "林悦")).toHaveTextContent("Annotate");
    expect(await section("Service accounts")).toBeInTheDocument();
    const managers = await section("Managers");
    expect(
      within(managers).getByRole("button", { name: "Appoint manager" }),
    ).toBeVisible();

    fireEvent.click(
      within(rowOf(managers, "孙浩")).getByRole("button", {
        name: "Remove as manager",
      }),
    );

    expect(
      await screen.findByText("孙浩 is no longer a manager; role set to Write"),
    ).toBeInTheDocument();
    expect(
      await within(managers).findByText(
        "This workspace has no manager; nobody is responsible for its members and service accounts.",
      ),
    ).toBeInTheDocument();
    expect(rowOf(members, "孙浩")).toHaveTextContent("Write");
  });
});

describe("US-WS-03: only platform admins reach the detail page", () => {
  it("李娜 opening rd-agent-platform's detail address is sent to her workspace and nothing is asked of the admin API", async () => {
    const fetchSpy = fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": myWorkspaces(RD),
      [`/enterprise-api/workspaces/${RD}/my-permissions`]:
        myPermissions("Manage"),
    });
    await openInBrowser(`/admin/workspaces/${RD}`);

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(
      fetchSpy.mock.calls.map(
        ([input]) => new URL(String(input), "http://localhost").pathname,
      ),
    ).not.toContain(`/enterprise-api/workspaces/${RD}`);
  });
});
