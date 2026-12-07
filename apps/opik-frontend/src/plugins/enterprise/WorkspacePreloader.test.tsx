import { cleanup, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import usePluginsStore from "@/store/PluginsStore";
import {
  LI_NA,
  fakeEnterpriseApi,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests);
});

afterEach(() => {
  cleanup();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null });
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

describe("enterprise WorkspacePreloader", () => {
  it("short-circuits to the login page without a session and never renders the workspace (ADR-0003)", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 401 },
      "/enterprise-api/auth/sign-in-options": {
        status: 200,
        body: { builtInAdminEnabled: false },
      },
    });
    await openInBrowser("/rd-agent-platform/projects");

    expect(
      await screen.findByRole("heading", { name: "登录企业 Opik 平台" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("heading", { name: /^(Projects|项目)$/ }),
    ).not.toBeInTheDocument();
    expect(opikRequests).toEqual([]);
  });

  it("lets a signed-in person into a workspace they can enter", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": myWorkspaces("rd-agent-platform"),
    });
    await openInBrowser("/rd-agent-platform/projects");

    expect(
      await screen.findByRole("heading", { name: "项目" }),
    ).toBeInTheDocument();
    expect(window.location.pathname).toBe("/rd-agent-platform/projects");
  });
});
