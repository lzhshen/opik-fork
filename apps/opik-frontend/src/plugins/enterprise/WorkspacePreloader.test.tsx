import { render, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { LI_NA, fakeEnterpriseApi } from "./testing/fakeEnterpriseApi";
import WorkspacePreloader from "./WorkspacePreloader";

beforeEach(() => {
  window.localStorage.clear();
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

const renderPreloader = () =>
  render(
    <WorkspacePreloader>
      <div data-testid="workspace-content">workspace</div>
    </WorkspacePreloader>,
  );

describe("enterprise WorkspacePreloader", () => {
  it("short-circuits to the login page without a session and never renders the workspace (ADR-0003)", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 401 },
      "/enterprise-api/auth/sign-in-options": {
        status: 200,
        body: { builtInAdminEnabled: false },
      },
    });
    renderPreloader();

    expect(
      await screen.findByRole("heading", { name: "登录企业 Opik 平台" }),
    ).toBeInTheDocument();
    expect(screen.queryByTestId("workspace-content")).not.toBeInTheDocument();
  });

  it("lets a signed-in person through", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
    });
    renderPreloader();

    expect(await screen.findByTestId("workspace-content")).toBeInTheDocument();
  });
});
