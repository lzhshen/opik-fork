import { lazy } from "react";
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
import { FeatureTogglesProvider } from "@/contexts/feature-toggles-provider";
import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { Toaster } from "@/ui/toaster";
import { TooltipProvider } from "@/ui/tooltip";
import PermissionsGuard from "@/v2/layout/PermissionsGuard/PermissionsGuard";
import SideBar from "@/v2/layout/SideBar/SideBar";
import TopBar from "@/v2/layout/TopBar/TopBar";
import AnnotationQueuePage from "@/v2/pages/AnnotationQueuePage/AnnotationQueuePage";
import AnnotationQueuesPage from "@/v2/pages/AnnotationQueuesPage/AnnotationQueuesPage";
import ConfigurationPage from "@/v2/pages/ConfigurationPage/ConfigurationPage";
import DatasetsPage from "@/v2/pages/DatasetsPage/DatasetsPage";
import HomePage from "@/v2/pages/HomePage/HomePage";
import LogsPage from "@/v2/pages/LogsPage/LogsPage";
import ProjectHomePage from "@/v2/pages/ProjectHomePage/ProjectHomePage";
import ProjectPage from "@/v2/pages/ProjectPage/ProjectPage";
import ProjectsPage from "@/v2/pages/ProjectsPage/ProjectsPage";
import PromptsPage from "@/v2/pages/PromptsPage/PromptsPage";
import manifest from "../manifest";
import PermissionsProvider from "../PermissionsProvider";
import SidebarWorkspaceSelector from "../SidebarWorkspaceSelector";
import UserMenu from "../UserMenu";
import WorkspacePreloader from "../WorkspacePreloader";

export type OpikRequest = {
  url: string;
  workspace: string | undefined;
  method?: string;
  data?: unknown;
};

/**
 * Opik's backend at its HTTP transport: every request through Opik's axios instance is recorded with the workspace
 * it was sent for (with its method and body) and answered with `answer()`: for 200, what `bodyForOrTotals(url, request)` gives (when a function) or an
 * empty page whose `total` is `bodyForOrTotals[workspace]` when given (e.g. a workspace's number of projects).
 * Returns the restore function.
 */
export const fakeOpikBackend = (
  requests: OpikRequest[],
  answer: () => number = () => 200,
  bodyForOrTotals:
    | ((url: string, request: OpikRequest) => unknown)
    | Record<string, number> = {},
) => {
  const original = api.defaults.adapter;
  const adapter: AxiosAdapter = async (config: InternalAxiosRequestConfig) => {
    const workspace = config.headers?.["Comet-Workspace"] as string | undefined;
    const request: OpikRequest = {
      url: String(config.url),
      workspace,
      method: config.method,
      data:
        typeof config.data === "string" ? JSON.parse(config.data) : config.data,
    };
    requests.push(request);
    const status = answer();
    const emptyPage = {
      content: [],
      total:
        typeof bodyForOrTotals === "function"
          ? 0
          : (workspace && bodyForOrTotals[workspace]) || 0,
      page: 1,
      size: 10,
    };
    const response = {
      data:
        status === 200
          ? typeof bodyForOrTotals === "function"
            ? (bodyForOrTotals(request.url, request) ?? emptyPage)
            : emptyPage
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

// The host's WorkspaceGuard: whatever PermissionsProvider the plugins registered, around Opik's PermissionsGuard.
const WorkspaceGuardLayout = () => {
  const PluginPermissionsProvider = usePluginsStore(
    (state) => state.PermissionsProvider,
  );
  const layout = (
    <FeatureTogglesProvider>
      <SideBar expanded canToggle={false} onToggle={() => {}} />
      <TopBar />
      <Outlet />
    </FeatureTogglesProvider>
  );
  return (
    <WorkspacePreloader>
      {PluginPermissionsProvider && (
        <PluginPermissionsProvider>
          <PermissionsGuard>{layout}</PermissionsGuard>
        </PluginPermissionsProvider>
      )}
    </WorkspacePreloader>
  );
};

/**
 * Opens `path` in the browser the way Opik's router does: the enterprise WorkspacePreloader around the plugin's
 * PermissionsProvider and Opik's PermissionsGuard (as `WorkspaceGuard.tsx` nests them), then Opik's real side bar
 * (with the plugin's sidebar section and workspace switcher, as the host collects them), top bar and pages under the
 * workspace guard: Opik's Projects page and project routes (logs, prompts, datasets, annotation queues), its workspace
 * Configuration page and annotator's view, plus every route the plugin manifest registers, and Opik's toaster beside
 * the router as in `v2/App.tsx`.
 */
export const openInBrowser = async (path: string) => {
  window.history.replaceState(null, "", path);
  usePluginsStore.setState({
    UserMenu,
    SidebarWorkspaceSelector,
    PermissionsProvider,
    sidebarSections: manifest.sidebar ? [manifest.sidebar] : [],
  });

  const rootRoute = createRootRoute();
  const workspaceGuard = createRoute({
    id: "workspaceGuard",
    getParentRoute: () => rootRoute,
    component: WorkspaceGuardLayout,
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
  // Opik's projects section as in `v2/router.tsx`: the list, and a project's pages under `$projectId` so the side
  // bar knows it is inside a project.
  const projectsRoute = createRoute({
    getParentRoute: () => workspaceGuard,
    path: "/$workspaceName/projects",
  });
  const projectsListRoute = createRoute({
    getParentRoute: () => projectsRoute,
    path: "/",
    component: ProjectsPage,
  });
  const projectRoute = createRoute({
    getParentRoute: () => projectsRoute,
    path: "/$projectId",
    component: ProjectPage,
    staticData: { param: "projectId" },
  });
  const projectHomeRoute = createRoute({
    getParentRoute: () => projectRoute,
    path: "/home",
    component: ProjectHomePage,
  });
  const logsRoute = createRoute({
    getParentRoute: () => projectRoute,
    path: "/logs",
    component: LogsPage,
  });
  const promptsRoute = createRoute({
    getParentRoute: () => projectRoute,
    path: "/prompts",
    component: PromptsPage,
  });
  const datasetsRoute = createRoute({
    getParentRoute: () => projectRoute,
    path: "/datasets",
    component: DatasetsPage,
  });
  const annotationQueuesRoute = createRoute({
    getParentRoute: () => projectRoute,
    path: "/annotation-queues",
  });
  const annotationQueuesListRoute = createRoute({
    getParentRoute: () => annotationQueuesRoute,
    path: "/",
    component: AnnotationQueuesPage,
  });
  const annotationQueueRoute = createRoute({
    getParentRoute: () => annotationQueuesRoute,
    path: "/$annotationQueueId",
    component: AnnotationQueuePage,
    staticData: { param: "annotationQueueId" },
  });
  const configurationRoute = createRoute({
    getParentRoute: () => workspaceGuard,
    path: "/$workspaceName/configuration",
    component: ConfigurationPage,
  });
  // Opik's annotator's view (`/$workspaceName/sme`), lazily loaded as in `v2/router.tsx`.
  const smeRoute = createRoute({
    getParentRoute: () => workspaceGuard,
    path: "/$workspaceName/sme",
    component: lazy(() => import("@/v2/pages/SMEFlowPage/SMEFlowPage")),
  });
  const router = createRouter({
    routeTree: rootRoute.addChildren([
      workspaceGuard.addChildren([
        baseRoute,
        homeRoute,
        configurationRoute,
        smeRoute,
        projectsRoute.addChildren([
          projectsListRoute,
          projectRoute.addChildren([
            projectHomeRoute,
            logsRoute,
            promptsRoute,
            datasetsRoute,
            annotationQueuesRoute.addChildren([
              annotationQueuesListRoute,
              annotationQueueRoute,
            ]),
          ]),
        ]),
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
            <RouterProvider router={router} />
          </TooltipProvider>
          <Toaster />
        </QueryParamProvider>
      </QueryClientProvider>,
    );
    await router.load();
  });
  return router;
};
