import { cleanup, fireEvent, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import {
  LI_NA,
  LIU_YANG,
  WANG_LEI,
  ZHANG_WEI,
  ZHAO_MIN,
  fakeEnterpriseApi,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const RISK = "risk-llm-eval";

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null });
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

/** Signs the person in: the management service now knows them and the workspaces they can enter. */
const signedInAs = (principal: object, ...workspaces: string[]) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(...workspaces),
  });

const landsOn = async (pathname: string) =>
  waitFor(() => expect(window.location.pathname).toBe(pathname));

describe("US-AUTH-02 AC-1: where each person lands after signing in", () => {
  it("王磊 lands in rd-agent-platform's overview, working in rd-agent-platform", async () => {
    signedInAs(WANG_LEI, RD);
    await openInBrowser("/");

    await landsOn(`/${RD}/overview`);
    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    expect(useAppStore.getState().activeWorkspaceName).toBe(RD);
    expect(opikRequests.every(({ workspace }) => workspace === RD)).toBe(true);
  });

  it("张伟 lands in the admin console's overview and nothing is asked of Opik", async () => {
    signedInAs(ZHANG_WEI, RD, CS, RISK);
    await openInBrowser("/");

    await landsOn("/admin/overview");
    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    expect(screen.getByText("管理后台")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "概览" })).toHaveAttribute(
      "data-status",
      "active",
    );
    expect(
      screen.getByRole("button", { name: "打开用户菜单" }),
    ).toBeInTheDocument();
    expect(opikRequests).toEqual([]);
  });

  it("赵敏 lands on the no-workspace page and nothing is asked of Opik", async () => {
    signedInAs(ZHAO_MIN);
    await openInBrowser("/");

    await landsOn("/no-workspace");
    expect(
      await screen.findByRole("heading", { name: "你还没有加入任何工作区" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("heading", { name: /^(Projects|项目)$/ }),
    ).not.toBeInTheDocument();
    expect(opikRequests).toEqual([]);
  });
});

const openAvatarMenu = async () =>
  fireEvent.keyDown(
    await screen.findByRole("button", { name: /用户菜单|user menu/i }),
    { key: "Enter" },
  );

describe("US-AUTH-02 AC-2: someone without a workspace is told who to ask", () => {
  it("shows the title, who to ask and the signed-in account, in Chinese", async () => {
    signedInAs(ZHAO_MIN);
    await openInBrowser("/");

    expect(
      await screen.findByRole("heading", { name: "你还没有加入任何工作区" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "请联系工作区管理员把你添加进去，对方可以按姓名或账号找到你。",
      ),
    ).toBeInTheDocument();
    expect(screen.getByText("赵敏（zhao.min）")).toBeInTheDocument();
    expect(screen.getByText(/当前账号/)).toBeInTheDocument();
  });

  it("switches the page to English from the avatar menu", async () => {
    signedInAs(ZHAO_MIN);
    await openInBrowser("/");
    await screen.findByRole("heading", { name: "你还没有加入任何工作区" });

    await openAvatarMenu();
    fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));

    expect(
      await screen.findByRole("heading", {
        name: "You don't have a workspace yet",
      }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "Ask a workspace manager to add you to their workspace. They can find you by name or username.",
      ),
    ).toBeInTheDocument();
    expect(screen.getByText(/Signed in as/)).toBeInTheDocument();
    expect(screen.getByText("赵敏（zhao.min）")).toBeInTheDocument();

    // The language is a browser-wide preference; put it back for the next page.
    await openAvatarMenu();
    fireEvent.click(await screen.findByRole("menuitem", { name: /Language/ }));
    await screen.findByRole("heading", { name: "你还没有加入任何工作区" });
  });

  it("signs out from the avatar menu", async () => {
    const fetchSpy = fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: ZHAO_MIN },
      "/enterprise-api/workspaces/mine": myWorkspaces(),
      "/enterprise-api/auth/sign-out": { status: 204 },
    });
    await openInBrowser("/");
    await screen.findByRole("heading", { name: "你还没有加入任何工作区" });

    await openAvatarMenu();
    fireEvent.click(await screen.findByRole("menuitem", { name: "退出登录" }));

    await waitFor(() =>
      expect(
        fetchSpy.mock.calls.some(
          ([input, init]) =>
            String(input) === "/enterprise-api/auth/sign-out" &&
            init?.method === "POST",
        ),
      ).toBe(true),
    );
  });
});

describe("US-AUTH-02 AC-3: added to a workspace, the next sign-in enters it", () => {
  it.each(["/", "/no-workspace"])(
    "赵敏 opening %s after being added to rd-agent-platform lands in its overview",
    async (path) => {
      signedInAs(ZHAO_MIN);
      await openInBrowser("/");
      await landsOn("/no-workspace");
      cleanup();

      signedInAs(ZHAO_MIN, RD);
      await openInBrowser(path);

      await landsOn(`/${RD}/overview`);
      expect(
        await screen.findByRole("heading", { name: "概览" }),
      ).toBeInTheDocument();
      expect(useAppStore.getState().activeWorkspaceName).toBe(RD);
    },
  );
});

describe("US-AUTH-02 AC-4 / AC-5: back to the workspace they were last in", () => {
  it("李娜 returns to cs-chatbot, and to rd-agent-platform once removed from cs-chatbot", async () => {
    signedInAs(LI_NA, RD, CS);
    await openInBrowser(`/${CS}/projects`);
    expect(
      await screen.findByRole("heading", { name: "项目" }),
    ).toBeInTheDocument();
    cleanup(); // signs out; the browser keeps its preferences

    signedInAs(LI_NA, RD, CS);
    await openInBrowser("/");
    await landsOn(`/${CS}/overview`);
    expect(useAppStore.getState().activeWorkspaceName).toBe(CS);
    cleanup();

    opikRequests.length = 0;
    signedInAs(LI_NA, RD);
    await openInBrowser("/");
    await landsOn(`/${RD}/overview`);
    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    expect(useAppStore.getState().activeWorkspaceName).toBe(RD);
    expect(opikRequests.some(({ workspace }) => workspace === CS)).toBe(false);
  });

  it("someone else signing in on the same browser does not get 李娜's last workspace", async () => {
    signedInAs(LI_NA, RD, CS);
    await openInBrowser(`/${CS}/projects`);
    await screen.findByRole("heading", { name: "项目" });
    cleanup();

    signedInAs({ ...LI_NA, account: "zhou.ting", name: "周婷" }, RD, CS);
    await openInBrowser("/");

    await landsOn(`/${RD}/overview`);
  });
});

describe("US-AUTH-02 AC-6: opening the address of a workspace they cannot enter", () => {
  it("刘洋 sees nothing of cs-chatbot, nothing is asked of Opik for it, and he is back in rd-agent-platform", async () => {
    signedInAs(LIU_YANG, RD);
    await openInBrowser(`/${CS}/projects`);

    await landsOn(`/${RD}/overview`);
    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("heading", { name: /^(Projects|项目)$/ }),
    ).not.toBeInTheDocument();
    expect(useAppStore.getState().activeWorkspaceName).toBe(RD);
    expect(opikRequests.filter(({ workspace }) => workspace === CS)).toEqual(
      [],
    );
    expect(opikRequests.filter(({ url }) => url.includes(CS))).toEqual([]);
  });
});
