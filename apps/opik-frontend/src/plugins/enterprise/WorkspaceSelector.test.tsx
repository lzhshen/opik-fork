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
