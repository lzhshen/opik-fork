import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import {
  createBrowserHistory,
  createMemoryHistory,
  createRootRoute,
  createRoute,
  createRouter,
  Outlet,
  RouterProvider,
} from "@tanstack/react-router";
import { act, fireEvent, render, screen } from "@testing-library/react";
import type { AxiosAdapter, InternalAxiosRequestConfig } from "axios";
import { AxiosError } from "axios";
import { QueryParamProvider } from "use-query-params";
import { WindowHistoryAdapter } from "use-query-params/adapters/window";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import api from "@/api/api";
import { PermissionsProvider } from "@/contexts/PermissionsContext";
import { TooltipProvider } from "@/ui/tooltip";
import usePluginsStore from "@/store/PluginsStore";
import { DEFAULT_PERMISSIONS } from "@/types/permissions";
import TopBar from "@/v2/layout/TopBar/TopBar";
import ProjectsPage from "@/v2/pages/ProjectsPage/ProjectsPage";
import { fetchCurrentPrincipal } from "./api";
import {
  LI_NA,
  fakeEnterpriseApi,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import UserMenu from "./UserMenu";
import WorkspacePreloader from "./WorkspacePreloader";

// Opik's real top bar and Projects page, with the enterprise UserMenu in the host's plugin slot.
const openProjectsPage = async () => {
  vi.resetModules();
  const { default: UserMenu } = await import("./UserMenu");
  usePluginsStore.setState({ UserMenu });

  const rootRoute = createRootRoute({
    component: () => (
      <>
        <TopBar />
        <Outlet />
      </>
    ),
  });
  const projectsRoute = createRoute({
    getParentRoute: () => rootRoute,
    path: "/$workspaceName/projects",
    component: ProjectsPage,
  });
  const router = createRouter({
    routeTree: rootRoute.addChildren([projectsRoute]),
    history: createMemoryHistory({
      initialEntries: ["/rd-agent-platform/projects"],
    }),
  });

  await act(async () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <QueryParamProvider adapter={WindowHistoryAdapter}>
          <TooltipProvider>
            <PermissionsProvider value={DEFAULT_PERMISSIONS}>
              <RouterProvider router={router} />
            </PermissionsProvider>
          </TooltipProvider>
        </QueryParamProvider>
      </QueryClientProvider>,
    );
    await router.load();
  });
};

describe("Opik's own pages next to the enterprise plugin", () => {
  beforeEach(() => {
    window.localStorage.clear();
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
    });
    // The Opik backend is the only thing replaced: an empty project list.
    vi.spyOn(api, "get").mockResolvedValue({
      data: { content: [], total: 0, page: 1, size: 10 },
    });
  });

  afterEach(() => {
    usePluginsStore.setState({ UserMenu: null });
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it("renders Opik's page beside the plugin's Chinese user menu without console errors (outside a workspace session nothing of Opik's is translated)", async () => {
    const consoleError = vi.spyOn(console, "error");

    await openProjectsPage();

    expect(
      await screen.findByRole("button", { name: "打开用户菜单" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("heading", { name: "Projects" }),
    ).toBeInTheDocument();
    expect(consoleError).not.toHaveBeenCalled();
  });
});

// Opik's backend at its HTTP transport: every request through Opik's axios instance gets `answer()`.
const fakeOpikBackend = (answer: () => number) => {
  const original = api.defaults.adapter;
  const adapter: AxiosAdapter = async (config: InternalAxiosRequestConfig) => {
    const status = answer();
    const response = {
      data:
        status === 200
          ? { content: [], total: 0, page: 1, size: 10 }
          : { code: status, message: "Not authenticated" },
      status,
      statusText: String(status),
      headers: {},
      config,
    };
    if (status >= 400) {
      throw new AxiosError(
        `Request failed with status code ${status}`,
        AxiosError.ERR_BAD_REQUEST,
        config,
        null,
        response,
      );
    }
    return response;
  };
  api.defaults.adapter = adapter;
  return () => {
    api.defaults.adapter = original;
  };
};

// Opik's real top bar and Projects page inside the enterprise WorkspacePreloader, on the browser's own history.
// Imported statically so the preloader watches the very axios instance Opik's pages send through.
const openWorkspaceInBrowser = async (path: string) => {
  window.history.replaceState(null, "", path);
  usePluginsStore.setState({ UserMenu });

  const rootRoute = createRootRoute({
    component: () => (
      <WorkspacePreloader>
        <TopBar />
        <Outlet />
      </WorkspacePreloader>
    ),
  });
  const projectsRoute = createRoute({
    getParentRoute: () => rootRoute,
    path: "/$workspaceName/projects",
    component: ProjectsPage,
  });
  const router = createRouter({
    routeTree: rootRoute.addChildren([projectsRoute]),
    history: createBrowserHistory(),
  });

  await act(async () => {
    render(
      <QueryClientProvider
        client={
          new QueryClient({ defaultOptions: { queries: { retry: false } } })
        }
      >
        <QueryParamProvider adapter={WindowHistoryAdapter}>
          <TooltipProvider>
            <PermissionsProvider value={DEFAULT_PERMISSIONS}>
              <RouterProvider router={router} />
            </PermissionsProvider>
          </TooltipProvider>
        </QueryParamProvider>
      </QueryClientProvider>,
    );
    await router.load();
  });
};

describe("US-AUTH-01 AC-1: opening a workspace page without a session", () => {
  let opikRequests = 0;
  let restoreOpik: () => void;

  beforeEach(() => {
    window.localStorage.clear();
    opikRequests = 0;
    restoreOpik = fakeOpikBackend(() => {
      opikRequests += 1;
      return 200;
    });
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 401 },
      "/enterprise-api/auth/sign-in-options": {
        status: 200,
        body: { builtInAdminEnabled: false },
      },
    });
  });

  afterEach(() => {
    restoreOpik();
    usePluginsStore.setState({ UserMenu: null });
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
    window.history.replaceState(null, "", "/");
  });

  it("shows the login page instead of Opik's Projects page, sends nothing to Opik and keeps the address to return to", async () => {
    await openWorkspaceInBrowser("/rd-agent-platform/projects");

    expect(
      await screen.findByRole("heading", { name: "登录企业 Opik 平台" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("heading", { name: /^(Projects|项目)$/ }),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "打开用户菜单" }),
    ).not.toBeInTheDocument();
    expect(opikRequests).toBe(0);
    const form = screen
      .getByRole("button", { name: "使用企业账号登录" })
      .closest("form")!;
    expect(
      form.querySelector<HTMLInputElement>('input[name="returnTo"]')?.value,
    ).toBe("/rd-agent-platform/projects");
  });

  it('titles the login page "Sign in to your company\'s Opik" in English', async () => {
    await openWorkspaceInBrowser("/rd-agent-platform/projects");
    fireEvent.click(await screen.findByRole("button", { name: "English" }));

    expect(
      await screen.findByRole("heading", {
        name: "Sign in to your company's Opik",
      }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("heading", { name: /^(Projects|项目)$/ }),
    ).not.toBeInTheDocument();
    expect(opikRequests).toBe(0);

    // The language choice is a browser-wide preference; put it back for the next page.
    fireEvent.click(screen.getByRole("button", { name: "中文" }));
  });
});

describe("US-AUTH-01 AC-6: a session that expires while working", () => {
  let opikStatus = 200;
  let restoreOpik: () => void;

  beforeEach(() => {
    window.localStorage.clear();
    opikStatus = 200;
    restoreOpik = fakeOpikBackend(() => opikStatus);
  });

  afterEach(() => {
    restoreOpik();
    usePluginsStore.setState({ UserMenu: null });
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
    window.history.replaceState(null, "", "/");
  });

  it("goes back to the login page from Opik's Projects page and keeps the workspace to return to", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": myWorkspaces(
        "rd-agent-platform",
        "cs-chatbot",
      ),
      "/enterprise-api/auth/sign-in-options": {
        status: 200,
        body: { builtInAdminEnabled: false },
      },
    });
    await openWorkspaceInBrowser("/rd-agent-platform/projects");
    expect(
      await screen.findByRole("heading", { name: "项目" }),
    ).toBeInTheDocument();

    opikStatus = 401;
    fireEvent.change(screen.getByPlaceholderText("Search by name"), {
      target: { value: "agent" },
    });

    expect(
      await screen.findByRole(
        "heading",
        { name: "登录企业 Opik 平台" },
        { timeout: 3000 },
      ),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("heading", { name: /^(Projects|项目)$/ }),
    ).not.toBeInTheDocument();
    const form = screen
      .getByRole("button", { name: "使用企业账号登录" })
      .closest("form")!;
    expect(
      form.querySelector<HTMLInputElement>('input[name="returnTo"]')?.value,
    ).toMatch(/^\/rd-agent-platform\/projects(\?|$)/);
  });

  it("goes back to the login page when the management service says the session is over", async () => {
    let meStatus = 200;
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": () =>
        meStatus === 200 ? { status: 200, body: LI_NA } : { status: 401 },
      "/enterprise-api/workspaces/mine": myWorkspaces(
        "rd-agent-platform",
        "cs-chatbot",
      ),
      "/enterprise-api/auth/sign-in-options": {
        status: 200,
        body: { builtInAdminEnabled: false },
      },
    });
    await openWorkspaceInBrowser("/rd-agent-platform/projects");
    expect(
      await screen.findByRole("button", { name: "打开用户菜单" }),
    ).toBeInTheDocument();

    meStatus = 401;
    await act(async () => {
      await fetchCurrentPrincipal();
    });

    expect(
      await screen.findByRole("heading", { name: "登录企业 Opik 平台" }),
    ).toBeInTheDocument();
  });
});
