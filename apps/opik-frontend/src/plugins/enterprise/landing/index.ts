import type { Principal } from "../api";

/** Where the signed-in person is put; `redirectTo` is set when the current address is not that place. */
export type Landing =
  | { page: "workspace"; workspace: string; redirectTo?: string }
  | { page: "admin"; redirectTo?: string }
  | { page: "no-workspace"; redirectTo?: string };

export type LandingInput = {
  principal: Principal;
  /** The workspaces they can enter, oldest first (`GET /enterprise-api/workspaces/mine`). */
  myWorkspaces: string[];
  pathname: string;
  /** The workspace they were last in, in this browser. */
  lastWorkspace: string | null;
};

export const ADMIN_OVERVIEW_PATH = "/admin/overview";
export const ADMIN_WORKSPACES_PATH = "/admin/workspaces";
export const ADMIN_ROLES_PATH = "/admin/roles";
export const ADMIN_SERVICE_ACCOUNTS_PATH = "/admin/service-accounts";
export const ADMIN_USERS_PATH = "/admin/users";
export const ADMIN_AUDIT_PATH = "/admin/audit";
export const ADMIN_SETTINGS_PATH = "/admin/settings";
export const NO_WORKSPACE_PATH = "/no-workspace";
export const ACCOUNT_DISABLED_PATH = "/account-disabled";

/** First path segments that are pages of their own rather than a workspace name (ADR-0003). */
const NON_WORKSPACE_SEGMENTS = new Set([
  "",
  "account-disabled",
  "admin",
  "login",
  "no-workspace",
]);

export const workspaceInPath = (pathname: string): string | null => {
  const segment = decodeURIComponent(pathname.split("/")[1] ?? "");
  return NON_WORKSPACE_SEGMENTS.has(segment) ? null : segment;
};

const overviewOf = (workspace: string) =>
  `/${encodeURIComponent(workspace)}/overview`;

/** One workspace's page in the admin console (US-WS-03). */
export const adminWorkspacePath = (workspace: string) =>
  `${ADMIN_WORKSPACES_PATH}/${encodeURIComponent(workspace)}`;

/** The admin console's pages; any other admin address goes to the first, its overview. */
const ADMIN_CONSOLE_PAGES = [
  ADMIN_OVERVIEW_PATH,
  ADMIN_WORKSPACES_PATH,
  ADMIN_USERS_PATH,
  ADMIN_ROLES_PATH,
  ADMIN_SERVICE_ACCOUNTS_PATH,
  ADMIN_AUDIT_PATH,
  ADMIN_SETTINGS_PATH,
];

const isWorkspaceDetailPath = (pathname: string) =>
  /^\/admin\/workspaces\/[^/]+$/.test(pathname);

/** A page of its own, with a redirect to the first of its addresses unless the address is already one of them. */
const page = (
  name: "admin" | "no-workspace",
  paths: string[],
  pathname: string,
): Landing =>
  paths.includes(pathname) ||
  (name === "admin" && isWorkspaceDetailPath(pathname))
    ? { page: name }
    : { page: name, redirectTo: paths[0] };

/**
 * US-AUTH-02 (prototype `enter()`): a platform admin lands in the admin console's overview (US-ADM-01), someone without a
 * workspace on the "no workspace yet" page, anyone else in the overview of the workspace they were last in, or else
 * their oldest one. An address inside a workspace they can enter is kept; any other workspace address is never shown.
 */
export const decideLanding = ({
  principal,
  myWorkspaces,
  pathname,
  lastWorkspace,
}: LandingInput): Landing => {
  const requested = workspaceInPath(pathname);
  if (requested !== null && myWorkspaces.includes(requested)) {
    return { page: "workspace", workspace: requested };
  }

  if (principal.platformRole === "PLATFORM_ADMIN") {
    return page("admin", ADMIN_CONSOLE_PAGES, pathname);
  }

  if (myWorkspaces.length === 0) {
    return page("no-workspace", [NO_WORKSPACE_PATH], pathname);
  }

  const workspace =
    lastWorkspace !== null && myWorkspaces.includes(lastWorkspace)
      ? lastWorkspace
      : myWorkspaces[0];
  return { page: "workspace", workspace, redirectTo: overviewOf(workspace) };
};

// A personal browser preference like the language (design §2.1 scenario 5): signing out keeps it.
const lastWorkspaceKey = (account: string) =>
  `opik.enterprise.lastWorkspace.${account}`;

export const readLastWorkspace = (account: string): string | null => {
  try {
    return window.localStorage.getItem(lastWorkspaceKey(account));
  } catch {
    return null;
  }
};

export const rememberLastWorkspace = (account: string, workspace: string) => {
  try {
    window.localStorage.setItem(lastWorkspaceKey(account), workspace);
  } catch {
    // Storage can be blocked (e.g. privacy mode); the next sign-in then starts from the oldest workspace.
  }
};
