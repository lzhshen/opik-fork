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
  GAO_PENG,
  LI_NA,
  RD_MEMBERS,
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
const CS = "cs-chatbot";
const SEARCH = "rd-search-team";

type Manager = { account: string; name: string };
type Row = {
  name: string;
  status: string;
  managers: Manager[];
  memberCount: number;
  serviceAccountCount: number;
  createdAt: string;
};
type Member = (typeof RD_MEMBERS)[number];

const employeeOf = ({ account, name, department }: typeof GAO_PENG) => ({
  account,
  name,
  department,
});

/** The employee directory (CAP-DIR) as `searchAdmissibleEmployees` asks it: platform admins already left out. */
const DIRECTORY = [GAO_PENG, WANG_LEI, LI_NA].map(employeeOf);

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests, () => 200, {});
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
 * 张伟 signed in to a management service holding rd-agent-platform (fixtures.md) and rd-search-team, created for
 * the acceptance without a manager. It appoints managers the way the real one answers: 200 with the updated row.
 */
const zhangWeiAppointing = (
  directory: (keyword: string) => { status: number; body?: unknown } = (
    keyword,
  ) => ({
    status: 200,
    body: DIRECTORY.filter(
      ({ account, name }) =>
        name.includes(keyword) || account.includes(keyword),
    ),
  }),
) => {
  const rows: Row[] = [
    {
      name: RD,
      status: "ACTIVE",
      managers: [{ account: "li.na", name: "李娜" }],
      memberCount: 3,
      serviceAccountCount: 0,
      createdAt: "2026-11-03T09:00:00Z",
    },
    {
      name: SEARCH,
      status: "ACTIVE",
      managers: [],
      memberCount: 0,
      serviceAccountCount: 0,
      createdAt: "2026-12-07T08:00:00Z",
    },
  ];
  const members: Record<string, Member[]> = {
    [RD]: RD_MEMBERS.map((member) => ({ ...member })),
    [SEARCH]: [],
  };
  const appointed: { workspace: string; body: unknown }[] = [];
  const managersRoute = (workspace: string) => (init?: RequestInit) => {
    const body = JSON.parse(String(init?.body));
    appointed.push({ workspace, body });
    const person = DIRECTORY.find(({ account }) => account === body.account)!;
    const row = rows.find(({ name }) => name === workspace)!;
    const existing = members[workspace].find(
      ({ account }) => account === person.account,
    );
    if (existing) {
      existing.roleId = "manage";
      existing.roleName = "Manage";
    } else {
      members[workspace].push({
        ...person,
        roleId: "manage",
        roleName: "Manage",
        joinedAt: "2026-12-07T08:00:00Z",
        neverSignedIn: true,
      });
    }
    row.managers = [
      ...row.managers,
      { account: person.account, name: person.name },
    ];
    row.memberCount = members[workspace].length;
    return { status: 200, body: row };
  };
  const fetchSpy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    "/enterprise-api/workspaces": () => ({ status: 200, body: rows }),
    "/enterprise-api/directory/employees": (_init, url) =>
      directory(url.searchParams.get("q") ?? ""),
    [`/enterprise-api/workspaces/${RD}/members`]: () => ({
      status: 200,
      body: members[RD],
    }),
    [`/enterprise-api/workspaces/${SEARCH}/members`]: () => ({
      status: 200,
      body: members[SEARCH],
    }),
    [`/enterprise-api/workspaces/${RD}/managers`]: managersRoute(RD),
    [`/enterprise-api/workspaces/${SEARCH}/managers`]: managersRoute(SEARCH),
  });
  return { fetchSpy, appointed };
};

/** The table row of this workspace, once the list has loaded. */
const rowOf = async (name: string) =>
  (await screen.findByText(name, { selector: "td *, td" })).closest(
    "tr",
  ) as HTMLElement;

const managersCell = (row: HTMLElement) => within(row).getAllByRole("cell")[1];

const openAppointDialog = async (workspace: string, button = "指定管理者") => {
  fireEvent.click(
    within(await rowOf(workspace)).getByRole("button", { name: button }),
  );
  return screen.findByRole("dialog");
};

const search = (
  dialog: HTMLElement,
  keyword: string,
  placeholder = "按姓名、账号或部门搜索员工",
) =>
  fireEvent.change(within(dialog).getByPlaceholderText(placeholder), {
    target: { value: keyword },
  });

const pick = async (dialog: HTMLElement, name: string) =>
  fireEvent.click(
    await within(dialog).findByRole("button", { name: new RegExp(name) }),
  );

describe("US-WS-02 AC-1: appointing someone who is not a member yet", () => {
  it("张伟 appoints 高鹏 as manager of rd-search-team, which had none", async () => {
    const { appointed } = zhangWeiAppointing();
    await openInBrowser("/admin/workspaces");

    const dialog = await openAppointDialog(SEARCH);
    expect(
      within(dialog).getByRole("heading", { name: `指定管理者 · ${SEARCH}` }),
    ).toBeInTheDocument();
    search(dialog, "高鹏");
    await pick(dialog, "高鹏");
    expect(
      within(dialog).getByText("将加入本工作区并成为管理者。"),
    ).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "确定" }));

    expect(
      await screen.findByText(`高鹏 已成为 ${SEARCH} 的管理者`),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
    );
    expect(appointed).toEqual([
      { workspace: SEARCH, body: { account: "gao.peng" } },
    ]);
    await waitFor(async () =>
      expect(managersCell(await rowOf(SEARCH))).toHaveTextContent(/^高鹏$/),
    );
  });
});

describe("US-WS-02 AC-2: appointing someone who is already a member", () => {
  it("张伟 appoints 王磊, who holds 读写 in rd-agent-platform, and the managers become 李娜、王磊", async () => {
    const { appointed } = zhangWeiAppointing();
    await openInBrowser("/admin/workspaces");

    const dialog = await openAppointDialog(RD);
    search(dialog, "王磊");
    const found = await within(dialog).findByRole("button", { name: /王磊/ });
    expect(found).toHaveTextContent("读写");
    fireEvent.click(found);
    expect(
      within(dialog).getByText('已是本工作区成员，角色将由"读写"改为"管理"。'),
    ).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "确定" }));

    expect(
      await screen.findByText(`王磊 已成为 ${RD} 的管理者`),
    ).toBeInTheDocument();
    expect(appointed).toEqual([
      { workspace: RD, body: { account: "wang.lei" } },
    ]);
    await waitFor(async () =>
      expect(managersCell(await rowOf(RD))).toHaveTextContent(/^李娜、王磊$/),
    );
  });
});

const menu = async (name: string) =>
  within(await screen.findByRole("navigation", { name }))
    .getAllByRole("link")
    .map((link) => link.textContent);

describe("US-WS-02 AC-3: the new manager gets the manager's menu at once", () => {
  it("王磊 refreshing rd-agent-platform after being appointed sees 配置 and 访问管理", async () => {
    let role: BuiltInRole = "Write";
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: WANG_LEI },
      "/enterprise-api/workspaces/mine": myWorkspaces(RD),
      [`/enterprise-api/workspaces/${RD}/my-permissions`]: () =>
        myPermissions(role),
    });
    await openInBrowser(`/${RD}/overview`);
    expect(await menu("工作区")).toEqual(["概览", "项目", "仪表盘"]);

    // 张伟 appoints him meanwhile; his session is the same, the page is reloaded.
    role = "Manage";
    cleanup();
    await openInBrowser(`/${RD}/overview`);

    expect(await menu("工作区")).toEqual([
      "概览",
      "项目",
      "仪表盘",
      "配置",
      "访问管理",
    ]);
  });
});

describe("US-WS-02 AC-4: the search leaves out platform admins and current managers", () => {
  it("searching 张伟 and then 李娜 for rd-agent-platform both show 没有找到员工", async () => {
    // The directory leaves platform admins out itself when asked to (excludePlatformAdmins=true).
    const { fetchSpy } = zhangWeiAppointing((keyword) => ({
      status: 200,
      body: DIRECTORY.filter(({ name }) => name.includes(keyword)),
    }));
    await openInBrowser("/admin/workspaces");

    const dialog = await openAppointDialog(RD);
    search(dialog, "张伟");
    expect(await within(dialog).findByText("没有找到员工")).toBeInTheDocument();
    search(dialog, "李娜");
    await waitFor(() =>
      expect(
        fetchSpy.mock.calls.some(([input]) =>
          String(input).includes(encodeURIComponent("李娜")),
        ),
      ).toBe(true),
    );
    expect(await within(dialog).findByText("没有找到员工")).toBeInTheDocument();
    expect(
      within(dialog).queryByRole("button", { name: /李娜/ }),
    ).not.toBeInTheDocument();

    const searches = fetchSpy.mock.calls
      .map(([input]) => new URL(String(input), "http://localhost"))
      .filter(
        ({ pathname }) => pathname === "/enterprise-api/directory/employees",
      );
    expect(searches.map((url) => url.searchParams.get("q"))).toEqual(
      expect.arrayContaining(["张伟", "李娜"]),
    );
    searches.forEach((url) =>
      expect(url.searchParams.get("excludePlatformAdmins")).toBe("true"),
    );
  });

  it("says the directory is temporarily unavailable rather than nobody found", async () => {
    zhangWeiAppointing(() => ({
      status: 503,
      body: { code: "DIRECTORY_UNAVAILABLE" },
    }));
    await openInBrowser("/admin/workspaces");

    const dialog = await openAppointDialog(RD);
    search(dialog, "王磊");

    expect(
      await within(dialog).findByText("员工目录暂时不可用"),
    ).toBeInTheDocument();
    expect(within(dialog).queryByText("没有找到员工")).not.toBeInTheDocument();
  });

  it("offers no 指定管理者 for an archived workspace", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
      "/enterprise-api/workspaces/mine": myWorkspaces(CS),
      "/enterprise-api/workspaces": {
        status: 200,
        body: [
          {
            name: RD,
            status: "ARCHIVED",
            managers: [{ account: "li.na", name: "李娜" }],
            memberCount: 3,
            serviceAccountCount: 0,
            createdAt: "2026-11-03T09:00:00Z",
          },
        ],
      },
    });
    await openInBrowser("/admin/workspaces");

    expect(
      within(await rowOf(RD)).queryByRole("button", { name: "指定管理者" }),
    ).not.toBeInTheDocument();
  });
});

describe("US-WS-02 AC-5: Confirm needs someone picked", () => {
  it("确定 is unavailable until someone is picked, and again after 更换", async () => {
    zhangWeiAppointing();
    await openInBrowser("/admin/workspaces");

    const dialog = await openAppointDialog(SEARCH);
    expect(within(dialog).getByRole("button", { name: "确定" })).toBeDisabled();
    search(dialog, "高鹏");
    await pick(dialog, "高鹏");
    expect(within(dialog).getByRole("button", { name: "确定" })).toBeEnabled();
    fireEvent.click(within(dialog).getByRole("button", { name: "更换" }));
    expect(within(dialog).getByRole("button", { name: "确定" })).toBeDisabled();
  });
});

describe("US-WS-02: appointing a manager in English", () => {
  it("shows the button, the dialog, the role change and the toast in English", async () => {
    zhangWeiAppointing();
    await openInBrowser("/admin/workspaces");
    await rowOf(RD);

    fireEvent.keyDown(screen.getByRole("button", { name: "打开用户菜单" }), {
      key: "Enter",
    });
    fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));

    const dialog = await openAppointDialog(RD, "Appoint manager");
    expect(
      within(dialog).getByRole("heading", { name: `Appoint manager · ${RD}` }),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByText(
        "Managers look after the members, roles and service accounts of this workspace. A workspace can have several.",
      ),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole("button", { name: "Confirm" }),
    ).toBeDisabled();
    search(dialog, "王磊", "Search employees by name, username, or department");
    const found = await within(dialog).findByRole("button", { name: /王磊/ });
    expect(found).toHaveTextContent("Write");
    fireEvent.click(found);
    expect(
      within(dialog).getByText(
        "Already a member; role changes from Write to Manage.",
      ),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole("button", { name: "Change" }),
    ).toBeVisible();
    expect(
      within(dialog).getByRole("button", { name: "Cancel" }),
    ).toBeVisible();
    fireEvent.click(within(dialog).getByRole("button", { name: "Confirm" }));

    expect(
      await screen.findByText(`王磊 is now a manager of ${RD}`),
    ).toBeInTheDocument();
  });

  it("tells a non-member will be added, in English", async () => {
    zhangWeiAppointing();
    await openInBrowser("/admin/workspaces");
    await rowOf(SEARCH);
    fireEvent.keyDown(screen.getByRole("button", { name: "打开用户菜单" }), {
      key: "Enter",
    });
    fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));

    const dialog = await openAppointDialog(SEARCH, "Appoint manager");
    search(dialog, "高鹏", "Search employees by name, username, or department");
    await pick(dialog, "高鹏");

    expect(
      within(dialog).getByText("Will be added to this workspace as a manager."),
    ).toBeInTheDocument();
  });
});
