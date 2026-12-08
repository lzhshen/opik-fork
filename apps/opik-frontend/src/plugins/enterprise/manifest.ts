import { createRoute } from "@tanstack/react-router";

import { definePlugin } from "@/lib/plugins";
import { workspaceInPath } from "./landing";
import LoginPage from "./login/LoginPage";
import EnterpriseSidebar from "./navigation/EnterpriseSidebar";
import AccessManagementPage from "./pages/AccessManagementPage";
import AccountDisabledPage from "./pages/AccountDisabledPage";
import AdminAuditPage from "./pages/AdminAuditPage";
import AdminOverviewPage from "./pages/AdminOverviewPage";
import AdminRolesPage from "./pages/AdminRolesPage";
import AdminServiceAccountsPage from "./pages/AdminServiceAccountsPage";
import AdminSettingsPage from "./pages/AdminSettingsPage";
import AdminUsersPage from "./pages/AdminUsersPage";
import AdminWorkspaceDetailPage from "./pages/AdminWorkspaceDetailPage";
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
      path: "/account-disabled",
      getParentRoute: () => workspaceGuard,
      component: AccountDisabledPage,
    }),
    createRoute({
      path: "/admin/audit",
      getParentRoute: () => workspaceGuard,
      component: AdminAuditPage,
    }),
    createRoute({
      path: "/admin/overview",
      getParentRoute: () => workspaceGuard,
      component: AdminOverviewPage,
    }),
    createRoute({
      path: "/admin/roles",
      getParentRoute: () => workspaceGuard,
      component: AdminRolesPage,
    }),
    createRoute({
      path: "/admin/service-accounts",
      getParentRoute: () => workspaceGuard,
      component: AdminServiceAccountsPage,
    }),
    createRoute({
      path: "/admin/settings",
      getParentRoute: () => workspaceGuard,
      component: AdminSettingsPage,
    }),
    createRoute({
      path: "/admin/users",
      getParentRoute: () => workspaceGuard,
      component: AdminUsersPage,
    }),
    createRoute({
      path: "/admin/workspaces",
      getParentRoute: () => workspaceGuard,
      component: AdminWorkspacesPage,
    }),
    createRoute({
      path: "/admin/workspaces/$workspaceName",
      getParentRoute: () => workspaceGuard,
      component: AdminWorkspaceDetailPage,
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
  // Every page inside a workspace gets the plugin's menu instead of Opik's (US-NAV-01).
  sidebar: {
    matches: (pathname) => workspaceInPath(pathname) !== null,
    Content: EnterpriseSidebar,
  },
});
