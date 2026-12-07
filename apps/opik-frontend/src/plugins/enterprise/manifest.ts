import { createRoute } from "@tanstack/react-router";

import { definePlugin } from "@/lib/plugins";
import WorkspaceSidebar, {
  isWorkspaceMenuPage,
} from "./access/WorkspaceSidebar";
import LoginPage from "./login/LoginPage";
import AccessManagementPage from "./pages/AccessManagementPage";
import AdminWorkspacesPage from "./pages/AdminWorkspacesPage";
import NoWorkspacePage from "./pages/NoWorkspacePage";
import WorkspaceOverviewPage from "./pages/WorkspaceOverviewPage";

// Keep routes in alphabetical path order: parallel stories append here.
export default definePlugin({
  name: "enterprise",
  routes: ({ workspaceGuard }) => [
    createRoute({
      path: "/$workspaceName/access",
      getParentRoute: () => workspaceGuard,
      component: AccessManagementPage,
    }),
    createRoute({
      path: "/$workspaceName/overview",
      getParentRoute: () => workspaceGuard,
      component: WorkspaceOverviewPage,
    }),
    createRoute({
      path: "/admin/workspaces",
      getParentRoute: () => workspaceGuard,
      component: AdminWorkspacesPage,
    }),
    createRoute({
      path: "/login",
      getParentRoute: () => workspaceGuard,
      component: LoginPage,
    }),
    createRoute({
      path: "/no-workspace",
      getParentRoute: () => workspaceGuard,
      component: NoWorkspacePage,
    }),
  ],
  sidebar: {
    matches: isWorkspaceMenuPage,
    Content: WorkspaceSidebar,
  },
});
