import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import {
  createBrowserHistory,
  createRootRoute,
  createRoute,
  createRouter,
  Navigate,
  Outlet,
  RouterProvider,
} from "@tanstack/react-router";
import { act, render } from "@testing-library/react";
import type { AxiosAdapter, InternalAxiosRequestConfig } from "axios";
import { AxiosError } from "axios";
import { QueryParamProvider } from "use-query-params";
import { WindowHistoryAdapter } from "use-query-params/adapters/window";

import api from "@/api/api";
import { PermissionsProvider } from "@/contexts/PermissionsContext";
import { FeatureTogglesProvider } from "@/contexts/feature-toggles-provider";
import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { DEFAULT_PERMISSIONS } from "@/types/permissions";
import { TooltipProvider } from "@/ui/tooltip";
import SideBar from "@/v2/layout/SideBar/SideBar";
import TopBar from "@/v2/layout/TopBar/TopBar";
import HomePage from "@/v2/pages/HomePage/HomePage";
import ProjectsPage from "@/v2/pages/ProjectsPage/ProjectsPage";
import manifest from "../manifest";
import UserMenu from "../UserMenu";
import WorkspacePreloader from "../WorkspacePreloader";

export type OpikRequest = { url: string; workspace: string | undefined };

/**
 * Opik's backend at its HTTP transport: every request through Opik's axios instance is recorded with the workspace
 * it was sent for and answered with `answer()` (an empty page for 200). Returns the restore function.
 */
export const fakeOpikBackend = (
  requests: OpikRequest[],
  answer: () => number = () => 200,
) => {
  const original = api.defaults.adapter;
  const adapter: AxiosAdapter = async (config: InternalAxiosRequestConfig) => {
    requests.push({
      url: String(config.url),
      workspace: config.headers?.["Comet-Workspace"] as string | undefined,
    });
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

/**
 * Opens `path` in the browser the way Opik's router does: the enterprise WorkspacePreloader around Opik's real left
 * menu (with the plugin manifest's sidebar slot), top bar and pages under the workspace guard, Opik's Projects page
 * plus every route the plugin manifest registers.
 */
export const openInBrowser = async (path: string) => {
  window.history.replaceState(null, "", path);
  usePluginsStore.setState({
    UserMenu,
    sidebarSections: manifest.sidebar ? [manifest.sidebar] : [],
  });

  const rootRoute = createRootRoute();
  const workspaceGuard = createRoute({
    id: "workspaceGuard",
    getParentRoute: () => rootRoute,
    component: () => (
      <WorkspacePreloader>
        <FeatureTogglesProvider>
          <SideBar expanded canToggle={false} onToggle={() => {}} />
          <TopBar />
          <Outlet />
        </FeatureTogglesProvider>
      </WorkspacePreloader>
    ),
  });
  // Opik's `/` under the guard and its home page, as in `v2/router.tsx`: they redirect into the active workspace's
  // Projects tab, so they must never be mounted while the person is being put where they belong.
  const baseRoute = createRoute({
    getParentRoute: () => workspaceGuard,
    path: "/",
    component: () => (
      <Navigate
        to="/$workspaceName/home"
        params={{ workspaceName: useAppStore.getState().activeWorkspaceName }}
      />
    ),
  });
  const homeRoute = createRoute({
    getParentRoute: () => workspaceGuard,
    path: "/$workspaceName/home",
    component: HomePage,
  });
  const projectsRoute = createRoute({
    getParentRoute: () => workspaceGuard,
    path: "/$workspaceName/projects",
    component: ProjectsPage,
  });
  const router = createRouter({
    routeTree: rootRoute.addChildren([
      workspaceGuard.addChildren([
        baseRoute,
        homeRoute,
        projectsRoute,
        ...(manifest.routes?.({ workspaceGuard }) ?? []),
      ]),
    ]),
    history: createBrowserHistory(),
  });

  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  // Opik's left menu shows the GitHub star count from api.github.com: answered here, so no test reaches the internet.
  queryClient.setQueryDefaults(["github-starts"], { staleTime: Infinity });
  queryClient.setQueryData(["github-starts", {}], null);

  await act(async () => {
    render(
      <QueryClientProvider client={queryClient}>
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
  return router;
};
