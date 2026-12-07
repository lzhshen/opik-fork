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
  BuiltInRole,
  CHEN_JING,
  LIU_YANG,
  LI_NA,
  WANG_LEI,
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
const SUPPORT_AGENT = { id: "p-support-agent", name: "support-agent" };
const ONLINE_ASSISTANT = { id: "p-online-assistant", name: "online-assistant" };

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests, undefined, (url) =>
    [SUPPORT_AGENT, ONLINE_ASSISTANT].find(({ id }) => url.endsWith(`/${id}`)),
  );
  useAppStore.getState().setActiveWorkspaceName("");
  useAppStore.getState().setActiveProjectId(null);
});

afterEach(() => {
  cleanup();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null, sidebarSections: [] });
  const { result } = renderHook(() => useLocale());
  if (result.current.locale !== "zh") act(() => result.current.toggleLocale());
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

/** Signs the person in as a member of one workspace, acting there with this role. */
const memberOf = (principal: object, workspace: string, role: BuiltInRole) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(workspace),
    [`/enterprise-api/workspaces/${workspace}/my-permissions`]:
      myPermissions(role),
  });

const menu = async (name: string) =>
  within(await screen.findByRole("navigation", { name }))
    .getAllByRole("link")
    .map((link) => link.textContent);

const split = (items: string) => items.split("、");

describe("US-NAV-01 AC-1: the workspace menu follows the role", () => {
  it.each([
    ["李娜", LI_NA, RD, "Manage", "概览、项目、仪表盘、配置、访问管理"],
    ["王磊", WANG_LEI, RD, "Write", "概览、项目、仪表盘"],
    ["刘洋", LIU_YANG, RD, "Read", "概览、项目、仪表盘"],
    ["陈静", CHEN_JING, CS, "Annotate", "概览、项目"],
  ] as const)(
    "%s entering %s sees %s",
    async (_, principal, workspace, role, items) => {
      memberOf(principal, workspace, role as BuiltInRole);
      await openInBrowser(`/${workspace}/overview`);

      expect(await menu("工作区")).toEqual(split(items));
      expect(screen.getByRole("heading", { name: "概览" })).toBeInTheDocument();
    },
  );
});

describe("US-NAV-01 AC-2 & AC-3: the project menu follows the role, in Opik's groups", () => {
  it.each([
    [
      "王磊",
      WANG_LEI,
      RD,
      SUPPORT_AGENT,
      "Write",
      "首页、日志、仪表盘、提示词库、Agent 调试台、提示词调试台、优化任务、测试集、数据集、实验、标注队列、在线评测、告警",
      ["可观测", "开发", "评测", "生产"],
    ],
    [
      "刘洋",
      LIU_YANG,
      RD,
      SUPPORT_AGENT,
      "Read",
      "首页、日志、仪表盘、提示词库、优化任务、测试集、数据集、实验、标注队列、在线评测、告警",
      ["可观测", "开发", "评测", "生产"],
    ],
    [
      "陈静",
      CHEN_JING,
      CS,
      ONLINE_ASSISTANT,
      "Annotate",
      "首页、日志、标注队列",
      ["可观测", "评测"],
    ],
  ] as const)(
    "%s opening %s's project %s.name sees %s",
    async (_, principal, workspace, project, role, items, groups) => {
      memberOf(principal, workspace, role as BuiltInRole);
      await openInBrowser(`/${workspace}/projects/${project.id}/home`);

      const nav = await screen.findByRole("navigation", { name: "项目" });
      await waitFor(() =>
        expect(within(nav).getByText(project.name)).toBeInTheDocument(),
      );
      const links = within(nav)
        .getAllByRole("link")
        .map((link) => link.textContent);
      expect(links[0]).toBe("返回工作区");
      expect(links.slice(1)).toEqual(split(items));
      expect(
        within(nav)
          .getAllByRole("heading")
          .map((heading) => heading.textContent),
      ).toEqual(groups);
    },
  );

  it("返回工作区 takes 王磊 back to the workspace's projects", async () => {
    memberOf(WANG_LEI, RD, "Write");
    await openInBrowser(`/${RD}/projects/${SUPPORT_AGENT.id}/home`);

    const nav = await screen.findByRole("navigation", { name: "项目" });
    act(() => within(nav).getByRole("link", { name: "返回工作区" }).click());

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/projects`),
    );
    expect(await menu("工作区")).toEqual(split("概览、项目、仪表盘"));
  });
});

describe("US-NAV-01 AC-4: the role is shown above the workspace name", () => {
  it("刘洋 entering rd-agent-platform sees 工作区 · 只读 above rd-agent-platform", async () => {
    memberOf(LIU_YANG, RD, "Read");
    await openInBrowser(`/${RD}/overview`);

    const sidebar = await screen.findByRole("complementary");
    expect(
      await within(sidebar).findByText("工作区 · 只读"),
    ).toBeInTheDocument();
    expect(within(sidebar).getByText(RD)).toBeInTheDocument();
  });

  it("in English it reads Workspace · Read", async () => {
    memberOf(LIU_YANG, RD, "Read");
    await openInBrowser(`/${RD}/overview`);
    await screen.findByText("工作区 · 只读");

    fireEvent.keyDown(screen.getByRole("button", { name: "打开用户菜单" }), {
      key: "Enter",
    });
    fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));

    const sidebar = screen.getByRole("complementary");
    expect(
      await within(sidebar).findByText("Workspace · Read"),
    ).toBeInTheDocument();
    expect(within(sidebar).getByText(RD)).toBeInTheDocument();
    expect(await menu("Workspace")).toEqual([
      "Overview",
      "Projects",
      "Dashboards",
    ]);
  });
});

describe("US-NAV-01 AC-5: an address missing from the menu goes back to the overview", () => {
  it("陈静 opening cs-chatbot's access management never sees it and lands in 概览", async () => {
    memberOf(CHEN_JING, CS, "Annotate");
    await openInBrowser(`/${CS}/access`);

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${CS}/overview`),
    );
    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("heading", { name: "访问管理" }),
    ).not.toBeInTheDocument();
  });

  it("陈静 opening a project page missing from her menu lands in 概览 without asking Opik for it", async () => {
    memberOf(CHEN_JING, CS, "Annotate");
    await openInBrowser(`/${CS}/projects/${ONLINE_ASSISTANT.id}/prompts`);

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${CS}/overview`),
    );
    expect(opikRequests.some(({ url }) => url.includes("prompts"))).toBe(false);
  });

  it("李娜 opening rd-agent-platform's access management stays there", async () => {
    memberOf(LI_NA, RD, "Manage");
    await openInBrowser(`/${RD}/access`);

    expect(
      await screen.findByRole("heading", { name: "访问管理" }),
    ).toBeInTheDocument();
    expect(window.location.pathname).toBe(`/${RD}/access`);
  });
});
