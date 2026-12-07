// The management service, reached on the same origin under /enterprise-api/ (ADR-0001).

export type PlatformRole = "PLATFORM_ADMIN" | "MEMBER";

export type Principal = {
  account: string;
  name: string;
  department: string;
  platformRole: PlatformRole;
};

export type SignInOptions = {
  builtInAdminEnabled: boolean;
};

export const SIGN_IN_ENTRY = "/enterprise-api/auth/sign-in";

type SessionExpiredListener = () => void;
const sessionExpiredListeners = new Set<SessionExpiredListener>();

/** Tells the listener whenever a request finds the session over (401); returns the unsubscribe. */
export const onSessionExpired = (listener: SessionExpiredListener) => {
  sessionExpiredListeners.add(listener);
  return () => {
    sessionExpiredListeners.delete(listener);
  };
};

export const reportSessionExpired = () =>
  sessionExpiredListeners.forEach((listener) => listener());

// Built-in admin sign-in answers 401 for a wrong password: that is no session ending.
const NOT_SESSION_BOUND = new Set(["/enterprise-api/auth/local-login"]);

const send = async (path: string, init?: RequestInit) => {
  const response = await fetch(path, { credentials: "same-origin", ...init });
  if (response.status === 401 && !NOT_SESSION_BOUND.has(path)) {
    reportSessionExpired();
  }
  return response;
};

/** Who is signed in, or null without a live session. */
export const fetchCurrentPrincipal = async (): Promise<Principal | null> => {
  const response = await send("/enterprise-api/auth/me");
  return response.ok ? ((await response.json()) as Principal) : null;
};

export const fetchSignInOptions = async (): Promise<SignInOptions> => {
  const response = await send("/enterprise-api/auth/sign-in-options");
  if (!response.ok) return { builtInAdminEnabled: false };
  return (await response.json()) as SignInOptions;
};

export type LocalLoginOutcome = "signed-in" | "bad-credentials" | "unavailable";

export const signInAsBuiltInAdmin = async (
  username: string,
  password: string,
): Promise<LocalLoginOutcome> => {
  const response = await send("/enterprise-api/auth/local-login", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username, password }),
  });
  if (response.ok) return "signed-in";
  return response.status === 401 ? "bad-credentials" : "unavailable";
};

/** Ends the session server-side; a session that already ended answers 401, which leaves the person signed out too. */
export const signOut = async (): Promise<void> => {
  await send("/enterprise-api/auth/sign-out", { method: "POST" });
};

/** The workspaces the signed-in person can enter, oldest first; null without a live session or when unavailable. */
export const fetchMyWorkspaces = async (): Promise<string[] | null> => {
  const response = await send("/enterprise-api/workspaces/mine");
  if (!response.ok) return null;
  return ((await response.json()) as { name: string }[]).map(
    ({ name }) => name,
  );
};

/** One row of a workspace's member list; name and department are null when nothing is known about the person. */
export type WorkspaceMember = {
  account: string;
  name: string | null;
  department: string | null;
  roleId: string;
  roleName: string;
  joinedAt: string | null;
  neverSignedIn: boolean;
};

/** The role the signed-in person acts with in a workspace and the permission names it grants (rule 1). */
export type MyPermissions = {
  roleId: string;
  roleName: string;
  permissions: string[];
};

const workspacePath = (workspaceName: string, resource: string) =>
  `/enterprise-api/workspaces/${encodeURIComponent(workspaceName)}/${resource}`;

/** What the signed-in person may do in the workspace; null when they cannot enter it. */
export const fetchMyPermissions = async (
  workspaceName: string,
): Promise<MyPermissions | null> => {
  const response = await send(workspacePath(workspaceName, "permissions"));
  return response.ok ? ((await response.json()) as MyPermissions) : null;
};

/** The workspace's members in the order they joined; null when the person may not manage its members. */
export const fetchWorkspaceMembers = async (
  workspaceName: string,
): Promise<WorkspaceMember[] | null> => {
  const response = await send(workspacePath(workspaceName, "members"));
  return response.ok ? ((await response.json()) as WorkspaceMember[]) : null;
};
