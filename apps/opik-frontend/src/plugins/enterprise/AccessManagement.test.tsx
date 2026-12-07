import {
  act,
  cleanup,
  fireEvent,
  renderHook,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import dayjs from "dayjs";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import { useLocale } from "./i18n";
import usePluginsStore from "@/store/PluginsStore";
import { toast } from "@/ui/use-toast";
import {
  LI_NA,
  RD_MEMBERS,
  WANG_LEI,
  XU_LI_MEMBER,
  fakeEnterpriseApi,
  DIRECTORY,
  myPermissions,
  myWorkspaces,
  searchDirectory,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RD = "rd-agent-platform";

let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  const opikRequests: OpikRequest[] = [];
  restoreOpik = fakeOpikBackend(opikRequests);
  useAppStore.getState().setActiveWorkspaceName("");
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

/** Signs the person in to rd-agent-platform acting with `role`; the management service lists `members` there. */
const signedInToRd = (
  principal: object,
  role: "Manage" | "Write" | "Read",
  members: object[] = RD_MEMBERS,
) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]: myPermissions(role),
    [`/enterprise-api/workspaces/${RD}/members`]:
      role === "Manage" ? { status: 200, body: members } : { status: 403 },
  });

const memberRows = () =>
  screen
    .getAllByRole("row")
    .slice(1)
    .map((row) => row.textContent ?? "");

describe("US-MEM-01 AC-1: a manager sees access management and the member list", () => {
  it("李娜 opens 访问管理 from the left menu and sees her three members", async () => {
    signedInToRd(LI_NA, "Manage");
    await openInBrowser(`/${RD}/overview`);

    fireEvent.click(await screen.findByRole("link", { name: "访问管理" }));

    await waitFor(() => expect(window.location.pathname).toBe(`/${RD}/access`));
    expect(
      await screen.findByRole("heading", { name: "访问管理" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText("管理谁、以及哪些应用可以访问本工作区。"),
    ).toBeInTheDocument();
    expect(screen.getByRole("tab", { name: "成员 (3)" })).toHaveAttribute(
      "aria-selected",
      "true",
    );
    await waitFor(() => expect(memberRows()).toHaveLength(3));

    const [liNa, wangLei, liuYang] = screen.getAllByRole("row").slice(1);
    expect(within(liNa).getByText("李娜")).toBeInTheDocument();
    expect(within(liNa).getByText("我")).toBeInTheDocument();
    expect(within(liNa).getByText("管理")).toBeInTheDocument();
    expect(within(liNa).getByText("li.na")).toBeInTheDocument();
    expect(within(liNa).getByText("研发 · Agent 组")).toBeInTheDocument();
    expect(within(liNa).getByText("2026-11-03")).toBeInTheDocument();
    expect(within(wangLei).getByText("王磊")).toBeInTheDocument();
    expect(within(wangLei).getByText("读写")).toBeInTheDocument();
    expect(within(wangLei).queryByText("我")).not.toBeInTheDocument();
    expect(within(liuYang).getByText("刘洋")).toBeInTheDocument();
    expect(within(liuYang).getByText("只读")).toBeInTheDocument();
    expect(within(liuYang).getByText("产品部")).toBeInTheDocument();
    expect(within(liuYang).getByText("2026-11-12")).toBeInTheDocument();
    expect(
      screen.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual(["姓名 / 账号", "部门", "加入时间", "工作区角色", ""]);
  });
});

describe("US-MEM-01 AC-2: platform admins are not in the member list", () => {
  it("李娜 sees no 张伟 and is told platform admins always have full access", async () => {
    signedInToRd(LI_NA, "Manage");
    await openInBrowser(`/${RD}/access`);

    await waitFor(() => expect(memberRows()).toHaveLength(3));
    expect(screen.queryByText("张伟")).not.toBeInTheDocument();
    expect(screen.getByRole("note")).toHaveTextContent(
      "平台管理员始终拥有完全权限，不在此列出。",
    );
  });
});

describe("US-MEM-01 AC-3: searching by name, department or role", () => {
  it.each([
    ["只读", ["刘洋"]],
    ["产品部", ["刘洋"]],
    ["wang", ["王磊"]],
  ])("「%s」 lists %j", async (keyword, expected) => {
    signedInToRd(LI_NA, "Manage");
    await openInBrowser(`/${RD}/access`);
    await waitFor(() => expect(memberRows()).toHaveLength(3));

    fireEvent.change(screen.getByPlaceholderText("按姓名、部门或角色搜索"), {
      target: { value: keyword },
    });

    const rows = screen.getAllByRole("row").slice(1);
    expect(rows).toHaveLength(expected.length);
    expected.forEach((name, index) =>
      expect(within(rows[index]).getByText(name)).toBeInTheDocument(),
    );
  });

  it("「风控」 finds nobody and says 没有找到成员", async () => {
    signedInToRd(LI_NA, "Manage");
    await openInBrowser(`/${RD}/access`);
    await waitFor(() => expect(memberRows()).toHaveLength(3));

    fireEvent.change(screen.getByPlaceholderText("按姓名、部门或角色搜索"), {
      target: { value: "风控" },
    });

    expect(memberRows()).toEqual(["没有找到成员"]);
  });
});

describe("US-MEM-01 AC-4: members who never signed in are marked", () => {
  it("徐丽's row carries 从未登录 and nobody else's does", async () => {
    signedInToRd(LI_NA, "Manage", [...RD_MEMBERS, XU_LI_MEMBER]);
    await openInBrowser(`/${RD}/access`);

    await waitFor(() => expect(memberRows()).toHaveLength(4));
    const rows = screen.getAllByRole("row").slice(1);
    expect(within(rows[3]).getByText("徐丽")).toBeInTheDocument();
    expect(within(rows[3]).getByText("从未登录")).toBeInTheDocument();
    expect(screen.getAllByText("从未登录")).toHaveLength(1);
    expect(screen.getByRole("tab", { name: "成员 (4)" })).toBeInTheDocument();
  });
});

describe("US-MEM-01 AC-5: non-managers neither see nor reach it", () => {
  it("王磊 (Write) has no 访问管理 in the left menu", async () => {
    const fetchSpy = signedInToRd(WANG_LEI, "Write");
    await openInBrowser(`/${RD}/overview`);

    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(
        fetchSpy.mock.calls.some(([input]) =>
          String(input).endsWith(`/${RD}/my-permissions`),
        ),
      ).toBe(true),
    );
    expect(
      screen.queryByRole("link", { name: "访问管理" }),
    ).not.toBeInTheDocument();
  });

  it("王磊 typing the address is redirected to overview and shown no member", async () => {
    signedInToRd(WANG_LEI, "Write");
    await openInBrowser(`/${RD}/access`);

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(screen.queryByRole("row")).not.toBeInTheDocument();
  });

  it("shows no-access refusal and no member if the service answers 403", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": myWorkspaces(RD),
      [`/enterprise-api/workspaces/${RD}/my-permissions`]:
        myPermissions("Manage"),
      [`/enterprise-api/workspaces/${RD}/members`]: { status: 403 },
    });
    await openInBrowser(`/${RD}/access`);

    expect(
      await screen.findByText("你没有管理本工作区成员的权限。"),
    ).toBeInTheDocument();
    expect(screen.queryByRole("row")).not.toBeInTheDocument();
  });
});

describe("US-MEM-01: access management in English (rule 8)", () => {
  it("shows every text and the built-in role names in English", async () => {
    switchTo("en");
    signedInToRd(LI_NA, "Manage", [...RD_MEMBERS, XU_LI_MEMBER]);
    await openInBrowser(`/${RD}/overview`);

    fireEvent.click(
      await screen.findByRole("link", { name: "Access management" }),
    );

    expect(
      await screen.findByRole("heading", { name: "Access management" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "Manage which people and applications can access this workspace.",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("tab", { name: "Members (4)" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("note")).toHaveTextContent(
      "Platform admins always have full access and are not listed here.",
    );
    await waitFor(() => expect(memberRows()).toHaveLength(4));
    expect(
      screen.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual([
      "Name / Username",
      "Department",
      "Joined",
      "Workspace role",
      "",
    ]);
    const rows = screen.getAllByRole("row").slice(1);
    expect(within(rows[0]).getByText("You")).toBeInTheDocument();
    expect(within(rows[0]).getByText("Manage")).toBeInTheDocument();
    expect(within(rows[1]).getByText("Write")).toBeInTheDocument();
    expect(within(rows[2]).getByText("Read")).toBeInTheDocument();
    expect(within(rows[3]).getByText("Never signed in")).toBeInTheDocument();

    fireEvent.change(
      screen.getByPlaceholderText("Search by name, department, or role"),
      { target: { value: "risk" } },
    );
    expect(memberRows()).toEqual(["No members found"]);
  });
});

type AddRequest = { accounts: string[]; roleId: string };

/**
 * 李娜 manages rd-agent-platform; the management service keeps its member list and adds whoever is posted, as the
 * built-in role posted, joining now. `directory` answers the add dialog's searches.
 */
const managingRd = (
  directory: Parameters<typeof fakeEnterpriseApi>[0][string] = searchDirectory,
) => {
  const members: object[] = [...RD_MEMBERS];
  const added: AddRequest[] = [];
  const roleNames: Record<string, string> = {
    manage: "Manage",
    write: "Write",
    annotate: "Annotate",
    read: "Read",
  };
  const fetchSpy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: LI_NA },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]:
      myPermissions("Manage"),
    "/enterprise-api/directory/employees": directory,
    [`/enterprise-api/workspaces/${RD}/members`]: (init) => {
      if (init?.method !== "POST") return { status: 200, body: members };
      const request = JSON.parse(String(init.body)) as AddRequest;
      added.push(request);
      const joined = request.accounts.map((account) => {
        const person = DIRECTORY.find((entry) => entry.account === account)!;
        return {
          account,
          name: person.name,
          department: person.department,
          roleId: request.roleId,
          roleName: roleNames[request.roleId],
          joinedAt: new Date().toISOString(),
          neverSignedIn: person.neverSignedIn,
        };
      });
      members.push(...joined);
      return { status: 201, body: joined };
    },
  });
  return { fetchSpy, added };
};

const openAddDialog = async () => {
  await openInBrowser(`/${RD}/access`);
  await waitFor(() => expect(memberRows()).toHaveLength(3));
  fireEvent.click(screen.getByRole("button", { name: "添加成员" }));
  return screen.findByRole("dialog", { name: "添加成员到 rd-agent-platform" });
};

const searchEmployees = (dialog: HTMLElement, keyword: string) =>
  fireEvent.change(
    within(dialog).getByPlaceholderText("按姓名、账号或部门搜索员工"),
    { target: { value: keyword } },
  );

describe("US-MEM-02 AC-1: finding a colleague and adding them", () => {
  it("李娜 adds 高鹏 as the default 读写 and sees him listed from today", async () => {
    const { added } = managingRd();
    const dialog = await openAddDialog();

    searchEmployees(dialog, "高鹏");
    fireEvent.click(
      await within(dialog).findByRole("checkbox", { name: /高鹏/ }),
    );
    expect(within(dialog).getByLabelText("工作区角色")).toHaveDisplayValue(
      "读写",
    );
    fireEvent.click(
      within(dialog).getByRole("button", { name: "添加 1 名成员" }),
    );

    expect(
      await screen.findByText("已添加 1 名成员，角色：读写"),
    ).toBeInTheDocument();
    expect(added).toEqual([{ accounts: ["gao.peng"], roleId: "write" }]);
    await waitFor(() => expect(memberRows()).toHaveLength(4));
    const gaoPeng = screen.getAllByRole("row")[4];
    expect(within(gaoPeng).getByText("高鹏")).toBeInTheDocument();
    expect(within(gaoPeng).getByText("读写")).toBeInTheDocument();
    expect(
      within(gaoPeng).getByText(dayjs().format("YYYY-MM-DD")),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("dialog", { name: "添加成员到 rd-agent-platform" }),
    ).not.toBeInTheDocument();
  });
});

describe("US-MEM-02 AC-2: several people at once, sharing one role", () => {
  it("李娜 picks 何芳 and 徐丽 as 标注; both are listed as 标注", async () => {
    const { added } = managingRd();
    const dialog = await openAddDialog();

    searchEmployees(dialog, "何芳");
    fireEvent.click(
      await within(dialog).findByRole("checkbox", { name: /何芳/ }),
    );
    searchEmployees(dialog, "徐丽");
    fireEvent.click(
      await within(dialog).findByRole("checkbox", { name: /徐丽/ }),
    );
    fireEvent.change(within(dialog).getByLabelText("工作区角色"), {
      target: { value: "annotate" },
    });

    const submit = within(dialog).getByRole("button", {
      name: "添加 2 名成员",
    });
    fireEvent.click(submit);

    expect(
      await screen.findByText("已添加 2 名成员，角色：标注"),
    ).toBeInTheDocument();
    expect(added).toEqual([
      { accounts: ["he.fang", "xu.li"], roleId: "annotate" },
    ]);
    await waitFor(() => expect(memberRows()).toHaveLength(5));
    const [heFang, xuLi] = screen.getAllByRole("row").slice(4);
    expect(within(heFang).getByText("何芳")).toBeInTheDocument();
    expect(within(heFang).getByText("标注")).toBeInTheDocument();
    expect(within(xuLi).getByText("徐丽")).toBeInTheDocument();
    expect(within(xuLi).getByText("标注")).toBeInTheDocument();
  });
});

describe("US-MEM-02 AC-3: picking a role shows what it can do", () => {
  it.each([
    ["manage", "管理", "完全权限。可管理成员、设置和全部资源。"],
    ["write", "读写", "可创建项目、上报 trace、运行实验。"],
    ["annotate", "标注", "可查看数据并添加标注与反馈。"],
    ["read", "只读", "可查看数据，不能修改。"],
  ])("%s (%s) reads 「%s」", async (roleId, label, description) => {
    managingRd();
    const dialog = await openAddDialog();

    const role = within(dialog).getByLabelText("工作区角色");
    fireEvent.change(role, { target: { value: roleId } });

    expect(role).toHaveDisplayValue(label);
    expect(within(dialog).getByText(description)).toBeInTheDocument();
  });

  it("offers only the four built-in roles", async () => {
    managingRd();
    const dialog = await openAddDialog();

    expect(
      within(within(dialog).getByLabelText("工作区角色"))
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["管理", "读写", "标注", "只读"]);
  });
});

describe("US-MEM-02 AC-4: members and platform admins cannot be picked", () => {
  it("王磊 shows 已是成员 · 读写 and 张伟 shows 平台管理员, neither pickable", async () => {
    managingRd();
    const dialog = await openAddDialog();

    searchEmployees(dialog, "王磊");
    const wangLei = await within(dialog).findByRole("checkbox", {
      name: /王磊/,
    });
    expect(wangLei).toBeDisabled();
    expect(within(dialog).getByText("已是成员 · 读写")).toBeInTheDocument();

    searchEmployees(dialog, "张伟");
    const zhangWei = await within(dialog).findByRole("checkbox", {
      name: /张伟/,
    });
    expect(zhangWei).toBeDisabled();
    expect(within(dialog).getByText("平台管理员")).toBeInTheDocument();
    fireEvent.click(zhangWei);
    expect(
      within(dialog).getByRole("button", { name: "添加成员" }),
    ).toBeDisabled();
  });
});

describe("US-MEM-02 AC-5: someone who never signed in can be added", () => {
  it("马超 is marked 从未登录 yet added as 只读", async () => {
    const { added } = managingRd();
    const dialog = await openAddDialog();

    searchEmployees(dialog, "马超");
    const maChao = await within(dialog).findByRole("checkbox", {
      name: /马超/,
    });
    expect(within(dialog).getByText("从未登录")).toBeInTheDocument();
    expect(maChao).toBeEnabled();
    fireEvent.click(maChao);
    fireEvent.change(within(dialog).getByLabelText("工作区角色"), {
      target: { value: "read" },
    });
    fireEvent.click(
      within(dialog).getByRole("button", { name: "添加 1 名成员" }),
    );

    expect(
      await screen.findByText("已添加 1 名成员，角色：只读"),
    ).toBeInTheDocument();
    expect(added).toEqual([{ accounts: ["ma.chao"], roleId: "read" }]);
  });

  it("马超's first sign-in lands him in rd-agent-platform's 概览", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": {
        status: 200,
        body: {
          account: "ma.chao",
          name: "马超",
          department: "运营部",
          platformRole: "MEMBER",
        },
      },
      "/enterprise-api/workspaces/mine": myWorkspaces(RD),
      [`/enterprise-api/workspaces/${RD}/my-permissions`]:
        myPermissions("Read"),
    });
    await openInBrowser("/");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
  });
});

describe("US-MEM-02 AC-6: nobody picked, nothing to add", () => {
  it("the button reads 添加成员 and is disabled", async () => {
    const { fetchSpy } = managingRd();
    const dialog = await openAddDialog();

    const submit = within(dialog).getByRole("button", { name: "添加成员" });
    expect(submit).toBeDisabled();
    fireEvent.click(submit);
    expect(
      fetchSpy.mock.calls.some(([, init]) => init?.method === "POST"),
    ).toBe(false);
  });
});

describe("US-MEM-02 AC-7: the employee directory is unavailable", () => {
  it("the dialog says so and cannot add; the member list still shows names", async () => {
    const { fetchSpy } = managingRd(() => ({
      status: 503,
      body: { code: "DIRECTORY_UNAVAILABLE" },
    }));
    const dialog = await openAddDialog();

    searchEmployees(dialog, "高鹏");

    expect(
      await within(dialog).findByText("员工目录暂时不可用，请稍后重试。"),
    ).toBeInTheDocument();
    expect(within(dialog).queryByRole("checkbox")).not.toBeInTheDocument();
    expect(
      within(dialog).getByRole("button", { name: "添加成员" }),
    ).toBeDisabled();
    fireEvent.click(within(dialog).getByRole("button", { name: "取消" }));

    await waitFor(() =>
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
    );
    const names = memberRows();
    expect(names).toHaveLength(3);
    ["李娜", "王磊", "刘洋"].forEach((name, index) =>
      expect(names[index]).toContain(name),
    );
    expect(
      fetchSpy.mock.calls.some(([, init]) => init?.method === "POST"),
    ).toBe(false);
  });

  it("an outage discovered when submitting adds nobody and says so", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": myWorkspaces(RD),
      [`/enterprise-api/workspaces/${RD}/my-permissions`]:
        myPermissions("Manage"),
      "/enterprise-api/directory/employees": searchDirectory,
      [`/enterprise-api/workspaces/${RD}/members`]: (init) =>
        init?.method === "POST"
          ? { status: 503, body: { code: "DIRECTORY_UNAVAILABLE" } }
          : { status: 200, body: RD_MEMBERS },
    });
    const dialog = await openAddDialog();

    searchEmployees(dialog, "高鹏");
    fireEvent.click(
      await within(dialog).findByRole("checkbox", { name: /高鹏/ }),
    );
    fireEvent.click(
      within(dialog).getByRole("button", { name: "添加 1 名成员" }),
    );

    expect(
      await within(dialog).findByText("员工目录暂时不可用，请稍后重试。"),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole("button", { name: "添加 1 名成员" }),
    ).toBeDisabled();
    // The page behind the open dialog is hidden from assistive technology, yet still lists the same three.
    expect(screen.getAllByRole("row", { hidden: true }).slice(1)).toHaveLength(
      3,
    );
  });
});

describe("US-MEM-02: adding members in English (rule 8)", () => {
  it("shows every text of the dialog, the role names and the toast in English", async () => {
    switchTo("en");
    const { added } = managingRd();
    await openInBrowser(`/${RD}/access`);
    await waitFor(() => expect(memberRows()).toHaveLength(3));

    fireEvent.click(screen.getByRole("button", { name: "Add members" }));
    const dialog = await screen.findByRole("dialog", {
      name: "Add members to rd-agent-platform",
    });
    expect(
      within(dialog).getByRole("button", { name: "Add members" }),
    ).toBeDisabled();
    expect(
      within(dialog).getByRole("button", { name: "Cancel" }),
    ).toBeEnabled();
    const role = within(dialog).getByLabelText("Workspace role");
    expect(role).toHaveDisplayValue("Write");
    expect(
      within(role)
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["Manage", "Write", "Annotate", "Read"]);
    [
      ["manage", "Full access. Manage members, settings and all resources."],
      ["write", "Create projects, log traces, run experiments."],
      ["annotate", "View data and add annotations / feedback."],
      ["read", "View data, cannot make changes."],
    ].forEach(([roleId, description]) => {
      fireEvent.change(role, { target: { value: roleId } });
      expect(within(dialog).getByText(description)).toBeInTheDocument();
    });

    const search = within(dialog).getByPlaceholderText(
      "Search employees by name, username, or department",
    );
    fireEvent.change(search, { target: { value: "nobody-here" } });
    expect(
      await within(dialog).findByText("No employees found"),
    ).toBeInTheDocument();
    fireEvent.change(search, { target: { value: "研发 · Agent 组" } });
    expect(
      await within(dialog).findByText("Member · Write"),
    ).toBeInTheDocument();
    expect(within(dialog).getByText("Member · Manage")).toBeInTheDocument();
    expect(within(dialog).getByText("Never signed in")).toBeInTheDocument();
    fireEvent.change(search, { target: { value: "zhang" } });
    expect(
      await within(dialog).findByText("Platform admin"),
    ).toBeInTheDocument();

    fireEvent.change(search, { target: { value: "he.fang" } });
    fireEvent.click(
      await within(dialog).findByRole("checkbox", { name: /何芳/ }),
    );
    expect(
      within(dialog).getByRole("button", { name: "Add 1 member" }),
    ).toBeEnabled();
    fireEvent.change(search, { target: { value: "xu.li" } });
    fireEvent.click(
      await within(dialog).findByRole("checkbox", { name: /徐丽/ }),
    );
    fireEvent.change(role, { target: { value: "annotate" } });
    fireEvent.click(
      within(dialog).getByRole("button", { name: "Add 2 members" }),
    );

    expect(
      await screen.findByText("Added 2 member(s) as Annotate"),
    ).toBeInTheDocument();
    expect(added).toEqual([
      { accounts: ["he.fang", "xu.li"], roleId: "annotate" },
    ]);
  });

  it("says the directory is unavailable in English", async () => {
    switchTo("en");
    managingRd(() => ({
      status: 503,
      body: { code: "DIRECTORY_UNAVAILABLE" },
    }));
    await openInBrowser(`/${RD}/access`);
    await waitFor(() => expect(memberRows()).toHaveLength(3));
    fireEvent.click(screen.getByRole("button", { name: "Add members" }));
    const dialog = await screen.findByRole("dialog", {
      name: "Add members to rd-agent-platform",
    });

    fireEvent.change(
      within(dialog).getByPlaceholderText(
        "Search employees by name, username, or department",
      ),
      { target: { value: "gao" } },
    );

    expect(
      await within(dialog).findByText(
        "The employee directory is temporarily unavailable. Please try again later.",
      ),
    ).toBeInTheDocument();
  });
});
