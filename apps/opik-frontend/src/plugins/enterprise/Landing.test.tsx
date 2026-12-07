import { cleanup, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import {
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

  it("张伟 lands in the admin console's workspace page and nothing is asked of Opik", async () => {
    signedInAs(ZHANG_WEI, RD, CS, RISK);
    await openInBrowser("/");

    await landsOn("/admin/workspaces");
    expect(
      await screen.findByRole("heading", { name: "工作区" }),
    ).toBeInTheDocument();
    expect(screen.getByText("管理后台")).toBeInTheDocument();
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
      screen.queryByRole("heading", { name: "Projects" }),
    ).not.toBeInTheDocument();
    expect(opikRequests).toEqual([]);
  });
});
