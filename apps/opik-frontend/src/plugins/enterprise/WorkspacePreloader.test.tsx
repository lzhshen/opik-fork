import { render, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import api from "@/api/api";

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

const signedOut = {
  "/enterprise-api/auth/me": { status: 401 },
  "/enterprise-api/auth/sign-in-options": {
    status: 200,
    body: { builtInAdminEnabled: false },
  },
};

// Re-evaluating the plugin modules is what opening the address in a fresh browser does.
const openAddress = async (path: string) => {
  window.history.replaceState(null, "", path);
  vi.resetModules();
  const { default: FreshPreloader } = await import("./WorkspacePreloader");
  return render(
    <FreshPreloader>
      <div data-testid="workspace-content">workspace</div>
    </FreshPreloader>,
  );
};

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

  it("US-AUTH-01 AC-1: opening rd-agent-platform's projects without a session shows the login page and keeps the address to return to", async () => {
    fakeEnterpriseApi(signedOut);
    const opikRequest = vi.spyOn(api, "get");

    await openAddress("/rd-agent-platform/projects");

    expect(
      await screen.findByRole("heading", { name: "登录企业 Opik 平台" }),
    ).toBeInTheDocument();
    expect(screen.queryByTestId("workspace-content")).not.toBeInTheDocument();
    expect(opikRequest).not.toHaveBeenCalled();
    const form = screen
      .getByRole("button", { name: "使用企业账号登录" })
      .closest("form")!;
    expect(
      form.querySelector<HTMLInputElement>('input[name="returnTo"]')?.value,
    ).toBe("/rd-agent-platform/projects");
  });

  it("US-AUTH-01 AC-1: the login page title reads \"Sign in to your company's Opik\" in English", async () => {
    window.localStorage.setItem("opik.enterprise.locale", "en");
    fakeEnterpriseApi(signedOut);

    await openAddress("/rd-agent-platform/projects");

    expect(
      await screen.findByRole("heading", {
        name: "Sign in to your company's Opik",
      }),
    ).toBeInTheDocument();
  });

  it("lets a signed-in person through", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
    });
    renderPreloader();

    expect(await screen.findByTestId("workspace-content")).toBeInTheDocument();
  });
});
