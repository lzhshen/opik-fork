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
    ).toEqual(["姓名 / 账号", "部门", "加入时间", "工作区角色"]);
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
    ).toEqual(["Name / Username", "Department", "Joined", "Workspace role"]);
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
    fireEvent.click(await within(dialog).findByRole("checkbox", { name: /高鹏/ }));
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
