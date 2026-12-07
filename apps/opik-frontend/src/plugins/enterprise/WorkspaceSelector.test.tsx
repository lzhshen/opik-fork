import {
  cleanup,
  fireEvent,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import {
  LI_NA,
  fakeEnterpriseApi,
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

let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  const opikRequests: OpikRequest[] = [];
  restoreOpik = fakeOpikBackend(opikRequests);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null, SidebarWorkspaceSelector: null });
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

/** 李娜 as fixtures.md has her: Manage in rd-agent-platform, Write in cs-chatbot, not in risk-llm-eval. */
const liNaSignedIn = () =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: LI_NA },
    "/enterprise-api/workspaces/mine": myWorkspacesWithRoles(
      [RD, "Manage"],
      [CS, "Write"],
    ),
  });

const sidebar = () => within(screen.getByRole("navigation", { name: "sidebar" }));

/** Clicks the workspace name at the top left and returns the opened switcher. */
const openSwitcher = async () => {
  fireEvent.keyDown(
    await sidebar().findByRole("button", { name: /切换工作区|switch workspace/i }),
    { key: "Enter" },
  );
  return within(await screen.findByRole("menu"));
};

describe("US-NAV-03 AC-1: only the workspaces one has joined are listed", () => {
  it("李娜 sees rd-agent-platform and cs-chatbot, not risk-llm-eval", async () => {
    liNaSignedIn();
    await openInBrowser(`/${RD}/overview`);

    const switcher = await openSwitcher();

    expect(await switcher.findByText(RD)).toBeInTheDocument();
    expect(switcher.getByText(CS)).toBeInTheDocument();
    expect(switcher.queryByText(RISK)).not.toBeInTheDocument();
  });
});

const workspaceButton = () =>
  sidebar().findByRole("button", { name: /切换工作区|switch workspace/i });

const landsOn = async (pathname: string) =>
  waitFor(() => expect(window.location.pathname).toBe(pathname));

const toggleLanguage = async (current: RegExp) => {
  fireEvent.keyDown(
    await screen.findByRole("button", { name: /用户菜单|user menu/i }),
    { key: "Enter" },
  );
  fireEvent.click(await screen.findByRole("menuitem", { name: current }));
};

describe("US-NAV-03 AC-2: after switching, the new workspace's role is shown", () => {
  it("李娜, Manage in rd-agent-platform, clicks cs-chatbot and is in its overview as 读写", async () => {
    liNaSignedIn();
    await openInBrowser(`/${RD}/overview`);
    await waitFor(async () =>
      expect(await workspaceButton()).toHaveTextContent("工作区 · 管理"),
    );
    expect(await workspaceButton()).toHaveTextContent(RD);

    const switcher = await openSwitcher();
    fireEvent.click(await switcher.findByRole("menuitem", { name: new RegExp(CS) }));

    await landsOn(`/${CS}/overview`);
    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    expect(useAppStore.getState().activeWorkspaceName).toBe(CS);
    await waitFor(async () =>
      expect(await workspaceButton()).toHaveTextContent("工作区 · 读写"),
    );
    expect(await workspaceButton()).toHaveTextContent(CS);
    expect(screen.queryByRole("menu")).not.toBeInTheDocument();
  });

  it("shows the role in English as Workspace · Write", async () => {
    liNaSignedIn();
    await openInBrowser(`/${CS}/overview`);
    await toggleLanguage(/语言/);

    await waitFor(async () =>
      expect(await workspaceButton()).toHaveTextContent("Workspace · Write"),
    );

    // The language is a browser-wide preference; put it back for the next page.
    await toggleLanguage(/Language/);
    await waitFor(async () =>
      expect(await workspaceButton()).toHaveTextContent("工作区 · 读写"),
    );
  });
});

describe("US-NAV-03 AC-3: searching", () => {
  it("narrows to cs-chatbot for cs and says 没有找到工作区 for xyz", async () => {
    liNaSignedIn();
    await openInBrowser(`/${RD}/overview`);
    const switcher = await openSwitcher();
    const search = switcher.getByRole("textbox", { name: "搜索工作区" });

    fireEvent.change(search, { target: { value: "cs" } });
    expect(switcher.getAllByRole("menuitem").map((item) => item.textContent)).toEqual([CS]);

    fireEvent.change(search, { target: { value: "xyz" } });
    expect(switcher.queryAllByRole("menuitem")).toEqual([]);
    expect(switcher.getByText("没有找到工作区")).toBeInTheDocument();
  });

  it("says No workspaces found in English", async () => {
    liNaSignedIn();
    await openInBrowser(`/${RD}/overview`);
    await toggleLanguage(/语言/);
    const switcher = await openSwitcher();

    fireEvent.change(switcher.getByRole("textbox", { name: "Search workspace" }), {
      target: { value: "xyz" },
    });
    expect(switcher.getByText("No workspaces found")).toBeInTheDocument();

    fireEvent.keyDown(switcher.getByRole("textbox"), { key: "Escape" });
    await toggleLanguage(/Language/);
  });
});
