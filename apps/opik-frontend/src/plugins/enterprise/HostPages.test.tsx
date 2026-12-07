import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import {
  createMemoryHistory,
  createRootRoute,
  createRoute,
  createRouter,
  Outlet,
  RouterProvider,
} from "@tanstack/react-router";
import { act, render, screen } from "@testing-library/react";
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
import { LI_NA, fakeEnterpriseApi } from "./testing/fakeEnterpriseApi";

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

  it("keeps the Projects title in English while the plugin UI is Chinese", async () => {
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
