import { RouterContextProvider } from "@tanstack/react-router";
import {
  act,
  cleanup,
  fireEvent,
  render,
  renderHook,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { useLocale } from "./i18n";
import ManageWorkspaceMembersLink from "./pages/ManageWorkspaceMembersLink";
import {
  LI_NA,
  RD_MEMBERS,
  ZHANG_WEI,
  fakeEnterpriseApi,
  myPermissions,
  myWorkspacesWithRoles,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const RISK = "risk-llm-eval";

/** cs-chatbot's members as `GET /enterprise-api/workspaces/cs-chatbot/members` lists them (fixtures.md). */
const CS_MEMBERS = [
  {
    account: "zhou.ting",
    name: "周婷",
    department: "客服部",
    roleId: "manage",
    roleName: "Manage",
    joinedAt: "2026-11-08T09:00:00Z",
    neverSignedIn: false,
  },
  {
    account: "li.na",
    name: "李娜",
    department: "研发 · Agent 组",
    roleId: "write",
    roleName: "Write",
    joinedAt: "2026-11-09T09:00:00Z",
    neverSignedIn: false,
  },
  {
    account: "chen.jing",
    name: "陈静",
    department: "客服 · 质检组",
    roleId: "annotate",
    roleName: "Annotate",
    joinedAt: "2026-11-10T09:00:00Z",
    neverSignedIn: false,
  },
];

/** The admin console's list as `GET /enterprise-api/workspaces` answers it; risk-llm-eval has been archived. */
const ALL_WORKSPACES = [
  { name: RD, status: "ACTIVE", createdAt: "2026-11-03T09:00:00Z" },
  { name: CS, status: "ACTIVE", createdAt: "2026-11-08T09:00:00Z" },
  { name: RISK, status: "ARCHIVED", createdAt: "2026-11-20T09:00:00Z" },
].map((workspace) => ({
  ...workspace,
  managers: [],
  memberCount: 3,
  serviceAccountCount: 0,
}));

const summaryOf = (name: string) => ({
  status: 200,
  body: {
    name,
    createdAt: "2026-11-03T09:00:00Z",
    memberCount: 3,
    managers: [],
  },
});

let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  const opikRequests: OpikRequest[] = [];
  restoreOpik = fakeOpikBackend(opikRequests);
  useAppStore.getState().setActiveWorkspaceName("");
});

/** Switches the page language the way the language toggle does (rule 8). */
const switchLanguageTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

afterEach(() => {
  cleanup();
  switchLanguageTo("zh");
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

/**
 * 张伟, platform admin and member of no workspace: the management service lets him into every workspace not archived
 * (risk-llm-eval is), as Manage, and lists only the real members there.
 */
const zhangWeiSignedIn = () =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
    "/enterprise-api/workspaces/mine": myWorkspacesWithRoles(
      [RD, "Manage"],
      [CS, "Manage"],
    ),
    "/enterprise-api/workspaces": { status: 200, body: ALL_WORKSPACES },
    [`/enterprise-api/workspaces/${RD}/my-permissions`]:
      myPermissions("Manage"),
    [`/enterprise-api/workspaces/${CS}/my-permissions`]:
      myPermissions("Manage"),
    [`/enterprise-api/workspaces/${RD}/members`]: {
      status: 200,
      body: RD_MEMBERS,
    },
    [`/enterprise-api/workspaces/${CS}/members`]: {
      status: 200,
      body: CS_MEMBERS,
    },
    [`/enterprise-api/workspaces/${RD}/summary`]: summaryOf(RD),
    [`/enterprise-api/workspaces/${CS}/summary`]: summaryOf(CS),
  });

const landsOn = async (pathname: string) =>
  waitFor(() => expect(window.location.pathname).toBe(pathname));

/** Opens a Radix dropdown the way a keyboard user does, and returns it. */
const openDropdown = async (trigger: HTMLElement) => {
  fireEvent.keyDown(trigger, { key: "Enter" });
  return within(await screen.findByRole("menu"));
};

describe("US-WS-05 AC-1: from the admin console, search and go to a workspace", () => {
  it("张伟 clicks 进入工作区, searches cs, clicks cs-chatbot and is in its 概览", async () => {
    zhangWeiSignedIn();
    await openInBrowser("/admin/workspaces");

    const menu = await openDropdown(
      await screen.findByRole("button", { name: "进入工作区" }),
    );
    expect(await menu.findByRole("menuitem", { name: RD })).toBeInTheDocument();
    expect(menu.getByRole("menuitem", { name: CS })).toBeInTheDocument();
    expect(
      menu.queryByRole("menuitem", { name: RISK }),
    ).not.toBeInTheDocument();

    fireEvent.change(menu.getByRole("textbox", { name: "搜索工作区" }), {
      target: { value: "cs" },
    });
    expect(menu.queryByRole("menuitem", { name: RD })).not.toBeInTheDocument();
    fireEvent.click(menu.getByRole("menuitem", { name: CS }));

    await landsOn(`/${CS}/overview`);
    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    expect(useAppStore.getState().activeWorkspaceName).toBe(CS);
  });

  it("says 没有找到工作区 when nothing matches", async () => {
    zhangWeiSignedIn();
    await openInBrowser("/admin/workspaces");

    const menu = await openDropdown(
      await screen.findByRole("button", { name: "进入工作区" }),
    );
    fireEvent.change(menu.getByRole("textbox", { name: "搜索工作区" }), {
      target: { value: "nothing-like-this" },
    });

    expect(menu.getByText("没有找到工作区")).toBeInTheDocument();
    expect(menu.queryByRole("menuitem")).not.toBeInTheDocument();
  });

  it("reads Go to workspace, Search workspace and No workspaces found in English", async () => {
    switchLanguageTo("en");
    zhangWeiSignedIn();
    await openInBrowser("/admin/workspaces");

    const menu = await openDropdown(
      await screen.findByRole("button", { name: "Go to workspace" }),
    );
    fireEvent.change(menu.getByRole("textbox", { name: "Search workspace" }), {
      target: { value: "zzz" },
    });

    expect(menu.getByText("No workspaces found")).toBeInTheDocument();
  });
});

const workspaceMenu = async () =>
  within(await screen.findByRole("navigation", { name: "工作区" }))
    .getAllByRole("link")
    .map((link) => link.textContent);

const workspaceButton = async () =>
  within(await screen.findByRole("complementary")).findByRole("button", {
    name: /切换工作区|switch workspace/i,
  });

describe("US-WS-05 AC-2: inside a workspace the platform admin is shown as its manager", () => {
  it("张伟 in cs-chatbot sees the manager's menu and 工作区 · 平台管理员, and is not in its member list", async () => {
    zhangWeiSignedIn();
    await openInBrowser(`/${CS}/overview`);

    await waitFor(async () =>
      expect(await workspaceMenu()).toEqual([
        "概览",
        "项目",
        "仪表盘",
        "配置",
        "访问管理",
      ]),
    );
    expect(await workspaceButton()).toHaveTextContent("工作区 · 平台管理员");
    expect(await workspaceButton()).toHaveTextContent(CS);

    fireEvent.click(await screen.findByRole("link", { name: "访问管理" }));
    await landsOn(`/${CS}/access`);
    await waitFor(() => expect(screen.getAllByRole("row")).toHaveLength(4));
    const members = screen
      .getAllByRole("row")
      .slice(1)
      .map((row) => row.textContent ?? "");
    expect(members.join()).toContain("周婷");
    expect(members.join()).not.toContain("张伟");
  });

  it("reads Workspace · Platform admin in English", async () => {
    switchLanguageTo("en");
    zhangWeiSignedIn();
    await openInBrowser(`/${CS}/overview`);

    await waitFor(async () =>
      expect(await workspaceButton()).toHaveTextContent(
        "Workspace · Platform admin",
      ),
    );
  });
});

describe("US-WS-05 AC-3: back to the admin console", () => {
  it("张伟 in cs-chatbot clicks 管理后台 at the top right and is back in the admin console", async () => {
    zhangWeiSignedIn();
    await openInBrowser(`/${CS}/overview`);

    const adminConsole = await screen.findByRole("button", {
      name: "管理后台",
    });
    expect(
      screen.queryByRole("button", { name: "进入工作区" }),
    ).not.toBeInTheDocument();
    fireEvent.click(adminConsole);

    await landsOn("/admin/workspaces");
    expect(
      await screen.findByRole("button", { name: "进入工作区" }),
    ).toBeInTheDocument();
  });

  it("also goes back from 管理后台 in the avatar menu", async () => {
    zhangWeiSignedIn();
    await openInBrowser(`/${CS}/overview`);

    const avatarMenu = await openDropdown(
      await screen.findByRole("button", { name: /用户菜单/ }),
    );
    fireEvent.click(avatarMenu.getByRole("menuitem", { name: "管理后台" }));

    await landsOn("/admin/workspaces");
  });

  it("reads Admin console in English", async () => {
    switchLanguageTo("en");
    zhangWeiSignedIn();
    await openInBrowser(`/${CS}/overview`);

    expect(
      await screen.findByRole("button", { name: "Admin console" }),
    ).toBeInTheDocument();
  });
});

/** Clicks the workspace name at the top left and returns the opened switcher. */
const openSwitcher = async () => openDropdown(await workspaceButton());

describe("US-WS-05 AC-4: the switcher lists every workspace not archived", () => {
  it("张伟 sees rd-agent-platform and cs-chatbot, no risk-llm-eval, and 管理全部工作区 at the bottom", async () => {
    zhangWeiSignedIn();
    await openInBrowser(`/${CS}/overview`);

    const switcher = await openSwitcher();
    expect(await switcher.findByText(RD)).toBeInTheDocument();
    expect(switcher.getByText(CS)).toBeInTheDocument();
    expect(switcher.queryByText(RISK)).not.toBeInTheDocument();
    const items = switcher.getAllByRole("menuitem");
    const manageAll = items[items.length - 1];
    expect(manageAll).toHaveTextContent("管理全部工作区");

    fireEvent.click(manageAll);
    await landsOn("/admin/workspaces");
  });

  it("reads Manage workspaces in English", async () => {
    switchLanguageTo("en");
    zhangWeiSignedIn();
    await openInBrowser(`/${CS}/overview`);

    const switcher = await openSwitcher();
    expect(
      await switcher.findByRole("menuitem", { name: "Manage workspaces" }),
    ).toBeInTheDocument();
  });
});

const memberRows = () =>
  screen
    .getAllByRole("row")
    .slice(1)
    .map((row) => row.textContent ?? "");

describe("US-WS-05 AC-5: from a workspace's details, straight to managing its members", () => {
  it("张伟 clicks 到工作区内管理成员 → for rd-agent-platform and is in its 访问管理 → 成员", async () => {
    zhangWeiSignedIn();
    const router = await openInBrowser("/admin/workspaces");
    // The link as the admin console's workspace details (US-WS-03) place it, under the same router.
    render(
      <RouterContextProvider router={router}>
        <ManageWorkspaceMembersLink workspaceName={RD} />
      </RouterContextProvider>,
    );

    fireEvent.click(screen.getByRole("link", { name: "到工作区内管理成员 →" }));

    await landsOn(`/${RD}/access`);
    await waitFor(() => expect(memberRows()).toHaveLength(3));
    expect(
      screen.getByRole("heading", { name: "访问管理" }),
    ).toBeInTheDocument();
    expect(useAppStore.getState().activeWorkspaceName).toBe(RD);
    expect(screen.getByRole("tab", { name: /成员/ })).toHaveAttribute(
      "aria-selected",
      "true",
    );
    expect(memberRows().join()).toContain("李娜");
    expect(memberRows().join()).not.toContain("张伟");
  });

  it("reads Manage members in the workspace → in English", async () => {
    switchLanguageTo("en");
    zhangWeiSignedIn();
    const router = await openInBrowser("/admin/workspaces");
    render(
      <RouterContextProvider router={router}>
        <ManageWorkspaceMembersLink workspaceName={RD} />
      </RouterContextProvider>,
    );

    expect(
      screen.getByRole("link", { name: "Manage members in the workspace →" }),
    ).toHaveAttribute("href", `/${RD}/access`);
  });
});

describe("US-WS-05 AC-6: members have none of these ways", () => {
  it("李娜 signed in has no 管理后台 or 进入工作区, nor 管理全部工作区 in the switcher", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": myWorkspacesWithRoles(
        [RD, "Manage"],
        [CS, "Write"],
      ),
      [`/enterprise-api/workspaces/${RD}/my-permissions`]:
        myPermissions("Manage"),
      [`/enterprise-api/workspaces/${RD}/summary`]: summaryOf(RD),
    });
    await openInBrowser(`/${RD}/overview`);

    const avatarMenu = await openDropdown(
      await screen.findByRole("button", { name: /用户菜单/ }),
    );
    expect(avatarMenu.getByText("普通成员")).toBeInTheDocument();
    expect(
      avatarMenu.queryByRole("menuitem", { name: "管理后台" }),
    ).not.toBeInTheDocument();
    fireEvent.keyDown(screen.getByRole("menu"), { key: "Escape" });
    await waitFor(() =>
      expect(screen.queryByRole("menu")).not.toBeInTheDocument(),
    );
    expect(
      screen.queryByRole("button", { name: "管理后台" }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "进入工作区" }),
    ).not.toBeInTheDocument();

    const switcher = await openSwitcher();
    expect(await switcher.findByText(CS)).toBeInTheDocument();
    expect(switcher.queryByText("管理全部工作区")).not.toBeInTheDocument();
  });
});
