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
  WANG_LEI,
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
  usePluginsStore.setState({
    UserMenu: null,
    SidebarWorkspaceSelector: null,
    sidebarSections: [],
  });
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

const sidebar = async () => within(await screen.findByRole("complementary"));

/** Clicks the workspace name at the top left and returns the opened switcher. */
const openSwitcher = async () => {
  fireEvent.keyDown(
    await (
      await sidebar()
    ).findByRole("button", {
      name: /切换工作区|switch workspace/i,
    }),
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

const workspaceButton = async () =>
  (await sidebar()).findByRole("button", {
    name: /切换工作区|switch workspace/i,
  });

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
    fireEvent.click(
      await switcher.findByRole("menuitem", { name: new RegExp(CS) }),
    );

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
    expect(
      switcher.getAllByRole("menuitem").map((item) => item.textContent),
    ).toEqual([CS]);

    fireEvent.change(search, { target: { value: "xyz" } });
    expect(switcher.queryAllByRole("menuitem")).toEqual([]);
    expect(switcher.getByText("没有找到工作区")).toBeInTheDocument();
  });

  it("says No workspaces found in English", async () => {
    liNaSignedIn();
    await openInBrowser(`/${RD}/overview`);
    await toggleLanguage(/语言/);
    const switcher = await openSwitcher();

    fireEvent.change(
      switcher.getByRole("textbox", { name: "Search workspace" }),
      {
        target: { value: "xyz" },
      },
    );
    expect(switcher.getByText("No workspaces found")).toBeInTheDocument();

    fireEvent.keyDown(switcher.getByRole("textbox"), { key: "Escape" });
    await toggleLanguage(/Language/);
  });
});

const section = (switcher: ReturnType<typeof within>, name: string) =>
  within(switcher.getByRole("group", { name }));

const namesIn = (switcher: ReturnType<typeof within>, name: string) =>
  section(switcher, name)
    .getAllByRole("menuitem")
    .map((item) => item.textContent);

const closeSwitcher = () =>
  fireEvent.keyDown(screen.getByRole("menu"), { key: "Escape" });

describe("US-NAV-03 AC-4: pinning", () => {
  it("李娜 stars cs-chatbot: it moves to 已置顶 and she stays where she is", async () => {
    liNaSignedIn();
    await openInBrowser(`/${RD}/overview`);
    const switcher = await openSwitcher();
    expect(
      switcher.queryByRole("group", { name: "已置顶" }),
    ).not.toBeInTheDocument();

    fireEvent.click(
      within(
        switcher.getByRole("menuitem", { name: new RegExp(CS) }),
      ).getByRole("button", { name: "置顶" }),
    );

    expect(namesIn(switcher, "已置顶")).toEqual([CS]);
    expect(
      within(section(switcher, "已置顶").getByRole("menuitem")).getByRole(
        "button",
        {
          name: "取消置顶",
        },
      ),
    ).toBeInTheDocument();
    expect(window.location.pathname).toBe(`/${RD}/overview`);
    expect(useAppStore.getState().activeWorkspaceName).toBe(RD);
  });

  it("is still pinned after refreshing the page and after signing out and in again, for her only", async () => {
    liNaSignedIn();
    await openInBrowser(`/${RD}/overview`);
    let switcher = await openSwitcher();
    fireEvent.click(
      within(
        switcher.getByRole("menuitem", { name: new RegExp(CS) }),
      ).getByRole("button", { name: "置顶" }),
    );
    closeSwitcher();

    // Refreshing the page.
    cleanup();
    liNaSignedIn();
    await openInBrowser(`/${RD}/overview`);
    switcher = await openSwitcher();
    expect(namesIn(switcher, "已置顶")).toEqual([CS]);
    closeSwitcher();

    // 王磊 signs in on the same browser: her pins are not his.
    cleanup();
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: WANG_LEI },
      "/enterprise-api/workspaces/mine": myWorkspacesWithRoles(
        [RD, "Write"],
        [CS, "Read"],
      ),
    });
    await openInBrowser("/");
    switcher = await openSwitcher();
    expect(
      switcher.queryByRole("group", { name: "已置顶" }),
    ).not.toBeInTheDocument();
    closeSwitcher();

    // 李娜 signs in again.
    cleanup();
    liNaSignedIn();
    await openInBrowser("/");
    switcher = await openSwitcher();
    expect(namesIn(switcher, "已置顶")).toEqual([CS]);
  });
});

describe("US-NAV-03 AC-5: recently visited", () => {
  it("李娜, nothing pinned, goes from rd-agent-platform to cs-chatbot: 最近访问 lists cs-chatbot then rd-agent-platform", async () => {
    liNaSignedIn();
    await openInBrowser(`/${RD}/overview`);
    let switcher = await openSwitcher();
    fireEvent.click(switcher.getByRole("menuitem", { name: new RegExp(CS) }));
    await landsOn(`/${CS}/overview`);

    switcher = await openSwitcher();

    expect(namesIn(switcher, "最近访问")).toEqual([CS, RD]);
    expect(
      switcher.queryByRole("group", { name: "已置顶" }),
    ).not.toBeInTheDocument();
    expect(
      switcher.queryByRole("group", { name: "其他工作区" }),
    ).not.toBeInTheDocument();
  });

  it("shows at most 5 under 最近访问, the rest under 其他工作区", async () => {
    const W = ["w1", "w2", "w3", "w4", "w5", "w6", "w7"];
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": myWorkspacesWithRoles(
        ...W.map((name): [string, string] => [name, "Read"]),
      ),
    });
    await openInBrowser("/w1/overview");
    for (const next of ["w2", "w3", "w4", "w5", "w6"]) {
      const switcher = await openSwitcher();
      fireEvent.click(
        switcher.getByRole("menuitem", { name: new RegExp(next) }),
      );
      await landsOn(`/${next}/overview`);
    }

    const switcher = await openSwitcher();

    expect(namesIn(switcher, "最近访问")).toEqual([
      "w6",
      "w5",
      "w4",
      "w3",
      "w2",
    ]);
    expect(namesIn(switcher, "其他工作区")).toEqual(["w1", "w7"]);
  });
});

describe("US-NAV-03 AC-6: a workspace one was removed from leaves the switcher", () => {
  it("周婷 removes 李娜 from cs-chatbot: opening the switcher shows only rd-agent-platform, pinned and recent included", async () => {
    let removed = false;
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": () =>
        removed
          ? myWorkspacesWithRoles([RD, "Manage"])
          : myWorkspacesWithRoles([RD, "Manage"], [CS, "Write"]),
    });
    await openInBrowser(`/${CS}/overview`);
    let switcher = await openSwitcher();
    fireEvent.click(
      within(
        switcher.getByRole("menuitem", { name: new RegExp(CS) }),
      ).getByRole("button", { name: "置顶" }),
    );
    fireEvent.click(switcher.getByRole("menuitem", { name: new RegExp(RD) }));
    await landsOn(`/${RD}/overview`);
    switcher = await openSwitcher();
    expect(namesIn(switcher, "已置顶")).toEqual([CS]);
    expect(namesIn(switcher, "最近访问")).toEqual([RD]);
    closeSwitcher();

    removed = true;
    switcher = await openSwitcher();

    await waitFor(() =>
      expect(
        switcher.getAllByRole("menuitem").map((item) => item.textContent),
      ).toEqual([RD]),
    );
    expect(switcher.queryByText(CS)).not.toBeInTheDocument();
    expect(
      switcher.queryByRole("group", { name: "已置顶" }),
    ).not.toBeInTheDocument();
    expect(namesIn(switcher, "最近访问")).toEqual([RD]);
  });
});
