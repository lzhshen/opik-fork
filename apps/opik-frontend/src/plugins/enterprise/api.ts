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

/**
 * What the session in this browser is: who it belongs to, `"deactivated"` when it was ended by deactivating its owner
 * (US-USR-03 AC-3), or null when there is none. Unlike the other calls it never reports the session as expired, so
 * it can be asked when deciding what such a report means.
 */
export const checkSession = async (): Promise<
  Principal | "deactivated" | null
> => {
  const response = await fetch("/enterprise-api/auth/me", {
    credentials: "same-origin",
  });
  if (response.ok) return (await response.json()) as Principal;
  if (response.status !== 401) return null;
  const body = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return body?.code === "ACCOUNT_DEACTIVATED" ? "deactivated" : null;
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

/** The admin console overview's user numbers (`getUserSummary`); the built-in admin is in neither. */
export type UserCounts = {
  totalCount: number;
  activeLast7DaysCount: number;
};

/** Null when the person may not see them or they are unavailable. */
export const fetchUserSummary = async (): Promise<UserCounts | null> => {
  const response = await send("/enterprise-api/users/summary");
  return response.ok ? ((await response.json()) as UserCounts) : null;
};

/** An identity-source adapter a deployment can choose; an unimplemented one is listed but not selectable yet. */
export type IdentityAdapter = {
  name: string;
  implemented: boolean;
};

/** The settings page's identity source (US-SET-01): deployment configuration, read-only. */
export type IdentitySettings = {
  activeAdapter: string;
  availableAdapters: IdentityAdapter[];
  builtInAdminEnabled: boolean;
};

/** The identity source as deployed; platform admins only, null when refused or unavailable. */
export const fetchIdentitySettings =
  async (): Promise<IdentitySettings | null> => {
    const response = await send("/enterprise-api/settings/identity");
    return response.ok ? ((await response.json()) as IdentitySettings) : null;
  };

/** A workspace the signed-in person can enter, with the name of the role they hold there (built-in or custom). */
export type MyWorkspace = {
  name: string;
  role: string;
};

/** The workspaces the signed-in person can enter, oldest first; null without a live session or when unavailable. */
export const fetchMyWorkspaces = async (): Promise<MyWorkspace[] | null> => {
  const response = await send("/enterprise-api/workspaces/mine");
  if (!response.ok) return null;
  return (await response.json()) as MyWorkspace[];
};

/**
 * What the signed-in person may do in one workspace (`getMyPermissions`): the role they act with and its names;
 * `roleDescription` is what a custom role is for, as typed, and null (or absent) for the built-in ones.
 */
export type WorkspaceAccess = {
  role: string;
  roleDescription?: string | null;
  permissions: string[];
};

/** Null without a live session, outside the workspace or when unavailable. */
export const fetchMyPermissions = async (
  workspace: string,
): Promise<WorkspaceAccess | null> => {
  const response = await send(
    `/enterprise-api/workspaces/${encodeURIComponent(workspace)}/my-permissions`,
  );
  return response.ok ? ((await response.json()) as WorkspaceAccess) : null;
};

export type WorkspaceStatus = "ACTIVE" | "ARCHIVED";

/** One row of the admin console's workspace list (platform admins only). */
export type WorkspaceSummary = {
  name: string;
  status: WorkspaceStatus;
  managers: { account: string; name: string }[];
  memberCount: number;
  serviceAccountCount: number;
  createdAt: string;
  /** When it was archived; null while it is in use. */
  archivedAt: string | null;
};

/** Every workspace, archived ones last; null when the list cannot be had. */
export const fetchWorkspaces = async (): Promise<WorkspaceSummary[] | null> => {
  const response = await send("/enterprise-api/workspaces");
  return response.ok ? ((await response.json()) as WorkspaceSummary[]) : null;
};

export type UserStatus = "ACTIVE" | "DISABLED" | "DEACTIVATED";

/** One row of the admin console's user list: an employee who signed in at least once (platform admins only). */
export type EnterpriseUser = {
  account: string;
  name: string;
  department: string | null;
  platformRole: PlatformRole;
  status: UserStatus;
  lastSignInAt: string | null;
};

/** Everyone who signed in, narrowed to a name, account or department fragment; null when the list cannot be had. */
export const fetchUsers = async (
  keyword: string,
): Promise<EnterpriseUser[] | null> => {
  const query = new URLSearchParams({ q: keyword });
  const response = await send(`/enterprise-api/users?${query}`);
  return response.ok ? ((await response.json()) as EnterpriseUser[]) : null;
};

/** Deactivates or reactivates someone (US-USR-03); their row as it is now, or null when refused or unavailable. */
export const changeUserStatus = async (
  account: string,
  action: "deactivate" | "reactivate",
): Promise<EnterpriseUser | null> => {
  const response = await send(
    `/enterprise-api/users/${encodeURIComponent(account)}/${action}`,
    { method: "POST" },
  );
  return response.ok ? ((await response.json()) as EnterpriseUser) : null;
};

export type PlatformRoleRefusal =
  | "cannot-modify-self"
  | "last-platform-admin"
  | "failed";

const PLATFORM_ROLE_REFUSALS: Record<string, PlatformRoleRefusal> = {
  CANNOT_MODIFY_SELF: "cannot-modify-self",
  LAST_PLATFORM_ADMIN: "last-platform-admin",
};

/** Grants or takes back platform admin (`changePlatformRole`); it applies from the person's next request. */
export const changePlatformRole = async (
  account: string,
  platformRole: PlatformRole,
): Promise<{ changed: EnterpriseUser } | { refused: PlatformRoleRefusal }> => {
  const response = await send(
    `/enterprise-api/users/${encodeURIComponent(account)}/platform-role`,
    {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ platformRole }),
    },
  );
  if (response.ok) {
    return { changed: (await response.json()) as EnterpriseUser };
  }
  const error = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return { refused: PLATFORM_ROLE_REFUSALS[error?.code ?? ""] ?? "failed" };
};

/** In how many non-archived workspaces each account is a member; null when the numbers cannot be had. */
export const fetchWorkspaceCounts = async (
  accounts: string[],
): Promise<Record<string, number> | null> => {
  const query = new URLSearchParams(
    accounts.map((account) => ["accounts", account]),
  );
  const response = await send(
    `/enterprise-api/workspaces/member-counts?${query}`,
  );
  return response.ok
    ? ((await response.json()) as Record<string, number>)
    : null;
};

/** The admin console overview's workspace numbers (`getWorkspaceSummary`). */
export type WorkspaceCounts = {
  activeCount: number;
  archivedCount: number;
  /** Workspaces in use without a manager, oldest first. */
  workspacesWithoutManager: string[];
};

/** Null when the person may not see them or they are unavailable. */
export const fetchWorkspaceSummary =
  async (): Promise<WorkspaceCounts | null> => {
    const response = await send("/enterprise-api/workspaces/summary");
    return response.ok ? ((await response.json()) as WorkspaceCounts) : null;
  };

export type CreateWorkspaceRefusal =
  | "invalid-name"
  | "name-taken"
  | "first-manager-not-admissible"
  | "directory-unavailable"
  | "failed";

export type CreateWorkspaceOutcome =
  | { created: WorkspaceSummary }
  | { refused: CreateWorkspaceRefusal };

const REFUSALS: Record<string, CreateWorkspaceRefusal> = {
  INVALID_WORKSPACE_NAME: "invalid-name",
  WORKSPACE_NAME_TAKEN: "name-taken",
  FIRST_MANAGER_NOT_ADMISSIBLE: "first-manager-not-admissible",
  DIRECTORY_UNAVAILABLE: "directory-unavailable",
};

/** Creates a workspace, with its first manager when one is picked. */
export const createWorkspace = async (
  name: string,
  firstManagerAccount?: string,
): Promise<CreateWorkspaceOutcome> => {
  const response = await send("/enterprise-api/workspaces", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ name, firstManagerAccount }),
  });
  if (response.ok) {
    return { created: (await response.json()) as WorkspaceSummary };
  }
  const error = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return { refused: REFUSALS[error?.code ?? ""] ?? "failed" };
};

export type Employee = { account: string; name: string; department: string };

/**
 * Employees who can be put into a workspace (platform admins left out), by name, account or department; "unavailable"
 * when the employee directory cannot be reached, which is not the same as nobody found.
 */
export const searchAdmissibleEmployees = async (
  keyword: string,
): Promise<Employee[] | "unavailable"> => {
  const query = new URLSearchParams({
    q: keyword,
    excludePlatformAdmins: "true",
  });
  const response = await send(`/enterprise-api/directory/employees?${query}`);
  return response.ok ? ((await response.json()) as Employee[]) : "unavailable";
};

/** Someone found in the employee directory, marked as platform admin and as never signed in. */
export type DirectoryEmployee = Employee & {
  platformAdmin: boolean;
  neverSignedIn: boolean;
};

/**
 * Everyone in the employee directory matching a name, account or department, platform admins included and marked;
 * "unavailable" when the directory cannot be reached.
 */
export const searchEmployees = async (
  keyword: string,
): Promise<DirectoryEmployee[] | "unavailable"> => {
  const query = new URLSearchParams({ q: keyword });
  const response = await send(`/enterprise-api/directory/employees?${query}`);
  return response.ok
    ? ((await response.json()) as DirectoryEmployee[])
    : "unavailable";
};

/**
 * A role a workspace manager may give a member (`listAssignableRoles`): Manage, Write, Annotate, Read first, then the
 * custom roles; `description` is what a custom role is for, as typed, null for the built-in ones.
 */
export type AssignableRole = {
  id: string;
  name: string;
  kind: "BUILT_IN" | "CUSTOM";
  description: string | null;
};

/** Null when the person may not manage the workspace's members or the roles are unavailable. */
export const fetchAssignableRoles = async (
  workspaceName: string,
): Promise<AssignableRole[] | null> => {
  const response = await send(
    `/enterprise-api/workspaces/${encodeURIComponent(workspaceName)}/roles`,
  );
  return response.ok ? ((await response.json()) as AssignableRole[]) : null;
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

/** The workspace's members in the order they joined; null when the person may not manage its members. */
export const fetchWorkspaceMembers = async (
  workspaceName: string,
): Promise<WorkspaceMember[] | null> => {
  const response = await send(
    `/enterprise-api/workspaces/${encodeURIComponent(workspaceName)}/members`,
  );
  return response.ok ? ((await response.json()) as WorkspaceMember[]) : null;
};

export type ServiceAccountStatus = "PENDING_APPROVAL" | "ACTIVE";

/** One row of a workspace's service accounts; `roleName` is Read or Write, `lastUsedAt` null when never used. */
export type ServiceAccount = {
  id: string;
  name: string;
  workspaceName: string;
  /** Its workspace is archived, so its keys are refused whatever its own status. */
  workspaceArchived: boolean;
  roleId: string;
  roleName: string;
  purpose: string;
  keyCount: number;
  lastUsedAt: string | null;
  status: ServiceAccountStatus;
  requestedByAccount: string;
  requestedByName: string;
};

const ALL_SERVICE_ACCOUNTS = "/enterprise-api/service-accounts";

const serviceAccountsOf = (workspaceName: string) =>
  `/enterprise-api/workspaces/${encodeURIComponent(workspaceName)}/service-accounts`;

/** The workspace's service accounts, oldest first; null when the person may not manage them. */
export const fetchServiceAccounts = async (
  workspaceName: string,
): Promise<ServiceAccount[] | null> => {
  const response = await send(serviceAccountsOf(workspaceName));
  return response.ok ? ((await response.json()) as ServiceAccount[]) : null;
};

export type ApplyServiceAccountRefusal =
  | "name-required"
  | "purpose-required"
  | "name-taken"
  | "role-not-allowed"
  | "failed";

/** A service account just added; `initialKey` only when a platform admin created it in effect. */
export type AddedServiceAccount = ServiceAccount & {
  initialKey?: IssuedApiKey | null;
};

export type ApplyServiceAccountOutcome =
  | { applied: AddedServiceAccount }
  | { refused: ApplyServiceAccountRefusal };

const APPLY_REFUSALS: Record<string, ApplyServiceAccountRefusal> = {
  SERVICE_ACCOUNT_NAME_REQUIRED: "name-required",
  SERVICE_ACCOUNT_PURPOSE_REQUIRED: "purpose-required",
  SERVICE_ACCOUNT_NAME_TAKEN: "name-taken",
  SERVICE_ACCOUNT_ROLE_NOT_ALLOWED: "role-not-allowed",
};

/**
 * Adds a service account to the workspace: a manager's waits for a platform admin's approval; a platform admin's is
 * in effect at once, with its first key (whose secret is answered this once).
 */
export const applyServiceAccount = async (
  workspaceName: string,
  application: { name: string; role: "Read" | "Write"; purpose: string },
): Promise<ApplyServiceAccountOutcome> => {
  const response = await send(serviceAccountsOf(workspaceName), {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(application),
  });
  if (response.ok) {
    return { applied: (await response.json()) as AddedServiceAccount };
  }
  const error = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return { refused: APPLY_REFUSALS[error?.code ?? ""] ?? "failed" };
};

/** Withdraws a request still waiting for approval; it is not kept. False when the service refused. */
export const withdrawServiceAccount = async (
  workspaceName: string,
  serviceAccountId: string,
): Promise<boolean> => {
  const response = await send(
    `${serviceAccountsOf(workspaceName)}/${encodeURIComponent(serviceAccountId)}`,
    { method: "DELETE" },
  );
  return response.ok;
};

/**
 * Deletes a service account in effect with all its keys, which are refused from the next call on. From access
 * management it is asked of its workspace; from the admin console (`anyWorkspace`) of the platform admin's list.
 * False when the service refused (one waiting for approval is withdrawn instead).
 */
export const deleteServiceAccount = async (
  serviceAccount: { id: string; workspaceName: string },
  anyWorkspace = false,
): Promise<boolean> => {
  const id = encodeURIComponent(serviceAccount.id);
  const response = await send(
    anyWorkspace
      ? `${ALL_SERVICE_ACCOUNTS}/${id}/delete`
      : `${serviceAccountsOf(serviceAccount.workspaceName)}/${id}/delete`,
    { method: "POST" },
  );
  return response.ok;
};

/** One key of a service account, known by its prefix only; `lastUsedAt` is null when never used. */
export type ApiKey = {
  id: string;
  prefix: string;
  createdAt: string;
  lastUsedAt?: string | null;
};

/** A key just issued: its full `secret` is answered this once and can never be fetched again. */
export type IssuedApiKey = ApiKey & { secret: string };

const keysOf = (workspaceName: string, serviceAccountId: string) =>
  `${serviceAccountsOf(workspaceName)}/${encodeURIComponent(serviceAccountId)}/keys`;

/** The service account's keys, oldest first; null when they cannot be listed. */
export const fetchApiKeys = async (
  workspaceName: string,
  serviceAccountId: string,
): Promise<ApiKey[] | null> => {
  const response = await send(keysOf(workspaceName, serviceAccountId));
  return response.ok ? ((await response.json()) as ApiKey[]) : null;
};

export type IssueApiKeyOutcome =
  | { issued: IssuedApiKey }
  | { refused: "not-active" | "failed" };

/** Issues a new key; the answer holds its full secret, this once. */
export const issueApiKey = async (
  workspaceName: string,
  serviceAccountId: string,
): Promise<IssueApiKeyOutcome> => {
  const response = await send(keysOf(workspaceName, serviceAccountId), {
    method: "POST",
  });
  if (response.ok) return { issued: (await response.json()) as IssuedApiKey };
  const error = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return {
    refused:
      error?.code === "SERVICE_ACCOUNT_NOT_ACTIVE" ? "not-active" : "failed",
  };
};

/** Deletes one key of the service account. False when the service refused. */
export const revokeApiKey = async (
  workspaceName: string,
  serviceAccountId: string,
  keyId: string,
): Promise<boolean> => {
  const response = await send(
    `${keysOf(workspaceName, serviceAccountId)}/${encodeURIComponent(keyId)}`,
    { method: "DELETE" },
  );
  return response.ok;
};

/** Every workspace's service accounts, those waiting for approval first; null when the person may not see them. */
export const fetchAllServiceAccounts = async (): Promise<
  ServiceAccount[] | null
> => {
  const response = await send(ALL_SERVICE_ACCOUNTS);
  return response.ok ? ((await response.json()) as ServiceAccount[]) : null;
};

/** The admin console overview's service account numbers (`getServiceAccountSummary`). */
export type ServiceAccountCounts = {
  activeCount: number;
  pendingApprovalCount: number;
};

/** Null when the person may not see them or they are unavailable. */
export const fetchServiceAccountSummary =
  async (): Promise<ServiceAccountCounts | null> => {
    const response = await send(`${ALL_SERVICE_ACCOUNTS}/summary`);
    return response.ok
      ? ((await response.json()) as ServiceAccountCounts)
      : null;
  };

export type ReviewDecision = "approve" | "reject";

/** How a review ended: done, the request is no longer there (withdrawn meanwhile), or refused for another reason. */
export type ReviewOutcome = "done" | "gone" | "failed";

/** Approves or rejects a request waiting for approval; the comment is optional. */
export const reviewServiceAccount = async (
  serviceAccountId: string,
  decision: ReviewDecision,
  comment: string,
): Promise<ReviewOutcome> => {
  const response = await send(
    `${ALL_SERVICE_ACCOUNTS}/${encodeURIComponent(serviceAccountId)}/${decision}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ comment: comment.trim() || null }),
    },
  );
  if (response.ok) return "done";
  return response.status === 404 ? "gone" : "failed";
};

/** A manager to contact; name and department are null when nothing is known about them. */
export type WorkspaceManager = {
  account: string;
  name: string | null;
  department: string | null;
};

/** What a member sees about a workspace on its overview (`getWorkspaceSummary`); projects are asked of Opik. */
export type WorkspaceOverview = {
  name: string;
  createdAt: string;
  memberCount: number;
  managers: WorkspaceManager[];
};

/** Null without a live session, outside the workspace or when unavailable. */
export const fetchWorkspaceOverview = async (
  workspaceName: string,
): Promise<WorkspaceOverview | null> => {
  const response = await send(
    `/enterprise-api/workspaces/${encodeURIComponent(workspaceName)}/summary`,
  );
  return response.ok ? ((await response.json()) as WorkspaceOverview) : null;
};

export type AddMembersRefusal =
  | "already-a-member"
  | "not-admissible"
  | "directory-unavailable"
  | "failed";

export type AddMembersOutcome =
  | { added: WorkspaceMember[] }
  | { refused: AddMembersRefusal };

const ADD_MEMBERS_REFUSALS: Record<string, AddMembersRefusal> = {
  ALREADY_A_MEMBER: "already-a-member",
  NOT_ADMISSIBLE: "not-admissible",
  DIRECTORY_UNAVAILABLE: "directory-unavailable",
};

/** Puts these accounts into the workspace, all with the role `roleId`; any refusal adds nobody. */
export const addWorkspaceMembers = async (
  workspaceName: string,
  accounts: string[],
  roleId: string,
): Promise<AddMembersOutcome> => {
  const response = await send(
    `/enterprise-api/workspaces/${encodeURIComponent(workspaceName)}/members`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ accounts, roleId }),
    },
  );
  if (response.ok) {
    return { added: (await response.json()) as WorkspaceMember[] };
  }
  const error = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return { refused: ADD_MEMBERS_REFUSALS[error?.code ?? ""] ?? "failed" };
};

export type AssignManagerRefusal =
  | "not-admissible"
  | "already-manager"
  | "workspace-archived"
  | "directory-unavailable"
  | "failed";

export type AssignManagerOutcome =
  | { appointed: WorkspaceSummary }
  | { refused: AssignManagerRefusal };

const ASSIGN_MANAGER_REFUSALS: Record<string, AssignManagerRefusal> = {
  MANAGER_NOT_ADMISSIBLE: "not-admissible",
  ALREADY_MANAGER: "already-manager",
  WORKSPACE_ARCHIVED: "workspace-archived",
  DIRECTORY_UNAVAILABLE: "directory-unavailable",
};

/** Appoints a manager of the workspace (platform admins only): a non-member joins as Manage, a member is changed to it. */
export const assignManager = async (
  workspaceName: string,
  account: string,
): Promise<AssignManagerOutcome> => {
  const response = await send(
    `/enterprise-api/workspaces/${encodeURIComponent(workspaceName)}/managers`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ account }),
    },
  );
  if (response.ok) {
    return { appointed: (await response.json()) as WorkspaceSummary };
  }
  const error = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return { refused: ASSIGN_MANAGER_REFUSALS[error?.code ?? ""] ?? "failed" };
};

/** One workspace as a platform admin looks into it (`getWorkspace`), archived ones included; projects are asked of Opik. */
export type WorkspaceDetail = {
  name: string;
  status: WorkspaceStatus;
  createdAt: string;
  /** When it was archived; null while it is in use. */
  archivedAt: string | null;
  memberCount: number;
  serviceAccountCount: number;
  managers: WorkspaceMember[];
  members: WorkspaceMember[];
  serviceAccounts: ServiceAccount[];
};

const workspaceOf = (workspaceName: string) =>
  `/enterprise-api/workspaces/${encodeURIComponent(workspaceName)}`;

/** Null when there is no such workspace or it cannot be had. */
export const fetchWorkspaceDetail = async (
  workspaceName: string,
): Promise<WorkspaceDetail | null> => {
  const response = await send(workspaceOf(workspaceName));
  return response.ok ? ((await response.json()) as WorkspaceDetail) : null;
};

/**
 * Takes Manage away from a manager of the workspace (`revokeManager`, platform admins only): they stay a member with
 * Write; the last manager may go too. Answers the workspace as it is now, or null when refused.
 */
export const revokeManager = async (
  workspaceName: string,
  account: string,
): Promise<WorkspaceDetail | null> => {
  const response = await send(
    `${workspaceOf(workspaceName)}/managers/${encodeURIComponent(account)}`,
    { method: "DELETE" },
  );
  return response.ok ? ((await response.json()) as WorkspaceDetail) : null;
};

export type ArchiveRefusal = "last-active-workspace" | "failed";

/**
 * Archives the workspace (`archiveWorkspace`, platform admins only): members can no longer enter it and its service
 * account keys stop working; its data is kept. Refused while it is the last workspace in use.
 */
export const archiveWorkspace = async (
  workspaceName: string,
): Promise<{ archived: WorkspaceDetail } | { refused: ArchiveRefusal }> => {
  const response = await send(`${workspaceOf(workspaceName)}/archive`, {
    method: "POST",
  });
  if (response.ok) {
    return { archived: (await response.json()) as WorkspaceDetail };
  }
  const error = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return {
    refused:
      error?.code === "LAST_ACTIVE_WORKSPACE"
        ? "last-active-workspace"
        : "failed",
  };
};

/** Restores an archived workspace (`restoreWorkspace`, platform admins only); null when refused. */
export const restoreWorkspace = async (
  workspaceName: string,
): Promise<WorkspaceDetail | null> => {
  const response = await send(`${workspaceOf(workspaceName)}/restore`, {
    method: "POST",
  });
  return response.ok ? ((await response.json()) as WorkspaceDetail) : null;
};

export type MemberChangeRefusal =
  | "cannot-modify-self"
  | "last-manager"
  | "not-a-member"
  | "failed";

const MEMBER_CHANGE_REFUSALS: Record<string, MemberChangeRefusal> = {
  CANNOT_MODIFY_SELF: "cannot-modify-self",
  LAST_MANAGER: "last-manager",
  NOT_A_MEMBER: "not-a-member",
};

const memberOf = (workspaceName: string, account: string) =>
  `/enterprise-api/workspaces/${encodeURIComponent(workspaceName)}/members/${encodeURIComponent(account)}`;

const refusalOf = async (
  response: Response,
): Promise<{ refused: MemberChangeRefusal }> => {
  const error = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return { refused: MEMBER_CHANGE_REFUSALS[error?.code ?? ""] ?? "failed" };
};

/** Gives a member another role (`changeMemberRole`); it applies from their next request. */
export const changeMemberRole = async (
  workspaceName: string,
  account: string,
  roleId: string,
): Promise<{ changed: WorkspaceMember } | { refused: MemberChangeRefusal }> => {
  const response = await send(`${memberOf(workspaceName, account)}/role`, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ roleId }),
  });
  return response.ok
    ? { changed: (await response.json()) as WorkspaceMember }
    : refusalOf(response);
};

/** Takes a member out of the workspace (`removeMember`); what they created is kept. */
export const removeMember = async (
  workspaceName: string,
  account: string,
): Promise<{ removed: true } | { refused: MemberChangeRefusal }> => {
  const response = await send(memberOf(workspaceName, account), {
    method: "DELETE",
  });
  return response.ok ? { removed: true } : refusalOf(response);
};

export type RoleKind = "BUILT_IN" | "CUSTOM";

/** One role of `listRoles`: members count memberships, workspaces those with at least one of them. */
export type RoleSummary = {
  id: string;
  /** English name, `Manage / Write / Annotate / Read` for the built-in roles. */
  name: string;
  kind: RoleKind;
  /** The role a custom role starts from; null for the built-in ones. */
  baseRole: string | null;
  /** What a custom role is for, as typed (not translated, rule 8); null for the built-in ones. */
  description: string | null;
  memberCount: number;
  workspaceCount: number;
  /** The permission names the role grants. */
  permissions: string[];
};

export type PermissionGroup =
  | "OBSERVABILITY"
  | "DEVELOPMENT"
  | "EVALUATION"
  | "PRODUCTION"
  | "WORKSPACE_MANAGEMENT";

/** One of the 41 permission names in use; `own` marks the five the management service adds. */
export type PermissionEntry = {
  name: string;
  group: PermissionGroup;
  own: boolean;
  managementOnly: boolean;
};

/** The admin console's roles and permission matrix (`listRoles`). */
export type RoleCatalog = {
  roles: RoleSummary[];
  /** Group by group in rules.md §1's order. */
  permissions: PermissionEntry[];
};

/** Null when the person may not see them or they are unavailable. */
export const fetchRoles = async (): Promise<RoleCatalog | null> => {
  const response = await send("/enterprise-api/roles");
  return response.ok ? ((await response.json()) as RoleCatalog) : null;
};

/**
 * A custom role to create (`createCustomRole`) or save (`reviseCustomRole`): `baseRole` is `write`, `annotate` or `read`; `added` and `removed`
 * are the permission names that differ from it. A copy of another role is sent the same way.
 */
export type NewCustomRole = {
  name: string;
  description: string;
  baseRole: string;
  added: string[];
  removed: string[];
};

export type CreateCustomRoleRefusal =
  | "name-required"
  | "name-taken"
  | "name-too-long"
  | "failed";

const CUSTOM_ROLE_REFUSALS: Record<string, CreateCustomRoleRefusal> = {
  ROLE_NAME_REQUIRED: "name-required",
  ROLE_NAME_TAKEN: "name-taken",
  ROLE_NAME_TOO_LONG: "name-too-long",
};

/** Creates a custom role (platform admins only); the service checks the name and permissions again. */
export const createCustomRole = async (
  draft: NewCustomRole,
): Promise<{ created: RoleSummary } | { refused: CreateCustomRoleRefusal }> => {
  const response = await send("/enterprise-api/roles", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(draft),
  });
  if (response.ok) {
    return { created: (await response.json()) as RoleSummary };
  }
  const error = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return { refused: CUSTOM_ROLE_REFUSALS[error?.code ?? ""] ?? "failed" };
};

/** Saves changes to a custom role (platform admins only); whoever holds it gets the new permissions at once. */
export const reviseCustomRole = async (
  roleId: string,
  draft: NewCustomRole,
): Promise<{ revised: RoleSummary } | { refused: CreateCustomRoleRefusal }> => {
  const response = await send(
    `/enterprise-api/roles/${encodeURIComponent(roleId)}`,
    {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(draft),
    },
  );
  if (response.ok) {
    return { revised: (await response.json()) as RoleSummary };
  }
  const error = (await response.json().catch(() => null)) as {
    code?: string;
  } | null;
  return { refused: CUSTOM_ROLE_REFUSALS[error?.code ?? ""] ?? "failed" };
};

/** Deleting a custom role: done, refused because `memberCount` members still hold it, or failed. */
export type DeleteCustomRoleOutcome =
  | { deleted: true }
  | { inUse: number }
  | { failed: true };

/** Deletes a custom role nobody holds (platform admins only). */
export const deleteCustomRole = async (
  roleId: string,
): Promise<DeleteCustomRoleOutcome> => {
  const response = await send(
    `/enterprise-api/roles/${encodeURIComponent(roleId)}`,
    { method: "DELETE" },
  );
  if (response.ok) return { deleted: true };
  const error = (await response.json().catch(() => null)) as {
    code?: string;
    memberCount?: number;
  } | null;
  return error?.code === "ROLE_IN_USE"
    ? { inUse: error.memberCount ?? 1 }
    : { failed: true };
};

/** The platform's spans per day up to yesterday, oldest first (`getDailySpans`); `available` false shows "no data". */
export type DailySpans = {
  available: boolean;
  days: number;
  total: number | null;
  yesterday: { spans: number; changePercent: number | null } | null;
  points: { date: string; spans: number }[];
};

/** Platform admins only; null when refused or the request failed. */
export const fetchDailySpans = async (
  days: number,
): Promise<DailySpans | null> => {
  const response = await send(`/enterprise-api/usage/daily-spans?days=${days}`);
  return response.ok ? ((await response.json()) as DailySpans) : null;
};

/** Every workspace's spans in the last 30 days, highest first, with its share in percent (`getWorkspaceUsage`). */
export type WorkspaceUsage = {
  available: boolean;
  workspaces: { workspace: string; spans: number; sharePercent: number }[];
};

/** Platform admins only; null when refused or the request failed. */
export const fetchWorkspaceUsage = async (): Promise<WorkspaceUsage | null> => {
  const response = await send("/enterprise-api/usage/workspaces");
  return response.ok ? ((await response.json()) as WorkspaceUsage) : null;
};

/** One workspace's spans in the last 30 days; `spans` is null when usage is not available. */
export type OneWorkspaceUsage = {
  available: boolean;
  workspace: string;
  spans: number | null;
};

/** Platform admins and the workspace's members; null when refused or the request failed. */
export const fetchOneWorkspaceUsage = async (
  workspaceName: string,
): Promise<OneWorkspaceUsage | null> => {
  const response = await send(
    `/enterprise-api/usage/workspaces/${encodeURIComponent(workspaceName)}`,
  );
  return response.ok ? ((await response.json()) as OneWorkspaceUsage) : null;
};

export type AuditCategory =
  | "AUTH"
  | "MEMBER"
  | "SERVICE_ACCOUNT"
  | "WORKSPACE"
  | "SETTINGS"
  | "DATA";

export type AuditResult = "SUCCESS" | "FAILURE";

export type AuditTimeRange = "today" | "7d" | "30d";

/** One audit record (rules.md §7); target, workspace, details and source IP are null when there is none. */
export type AuditRecord = {
  recordCode: string;
  occurredAt: string;
  actor: string;
  /** The actor's company account; null for a service account or a key nobody holds. */
  actorAccount: string | null;
  category: AuditCategory;
  /** The action with its Chinese and English name. */
  action: { code: string; zh: string; en: string };
  target: string | null;
  workspaceName: string | null;
  detail: string | null;
  sourceIp: string | null;
  result: AuditResult;
};

/** What the audit log is narrowed to; an empty value means any. */
export type AuditSearch = {
  category: AuditCategory | "";
  workspace: string;
  result: AuditResult | "";
  keyword: string;
  range: AuditTimeRange;
};

export type AuditLog = { records: AuditRecord[]; retentionDays: number };

/**
 * The whole platform's audit records for the search, newest first, with how long records are kept (US-AUD-02,
 * platform admins only); the range's days are counted in the browser's time zone. Null when they cannot be had.
 */
export const fetchAuditRecords = async (
  search: AuditSearch,
): Promise<AuditLog | null> => {
  const response = await send(
    `/enterprise-api/audit-records?${auditQuery(search)}`,
  );
  return response.ok ? ((await response.json()) as AuditLog) : null;
};

/** The search as query parameters; the range's days are counted in the browser's time zone. */
const auditQuery = (search: AuditSearch) => {
  const query = new URLSearchParams({
    range: search.range,
    zone: Intl.DateTimeFormat().resolvedOptions().timeZone,
  });
  if (search.category) query.set("category", search.category);
  if (search.workspace) query.set("workspace", search.workspace);
  if (search.result) query.set("result", search.result);
  if (search.keyword.trim()) query.set("q", search.keyword.trim());
  return query;
};

/** How long audit records are kept (rules.md §7), and the four choices. */
export type AuditRetention = { retentionDays: number; options: number[] };

/** The audit retention; platform admins only, null when refused or unavailable. */
export const fetchAuditRetention = async (): Promise<AuditRetention | null> => {
  const response = await send("/enterprise-api/settings/audit-retention");
  return response.ok ? ((await response.json()) as AuditRetention) : null;
};

/** Keeps audit records this many days from now on (US-AUD-03); throws when the service refuses. */
export const changeAuditRetention = async (
  retentionDays: number,
): Promise<AuditRetention> => {
  const response = await send("/enterprise-api/settings/audit-retention", {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ retentionDays }),
  });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  return (await response.json()) as AuditRetention;
};

/** A downloaded file: its name and content. */
export type DownloadedFile = { name: string; content: Blob };

const FILE_NAME = /filename\*?=(?:UTF-8'')?"?([^";]+)"?/i;

/**
 * The audit records the search finds as a CSV file (US-AUD-03, platform admins only), its columns and names in
 * `lang`. Null when it cannot be had.
 */
export const exportAuditRecords = async (
  search: AuditSearch,
  lang: "zh" | "en",
): Promise<DownloadedFile | null> => {
  const query = auditQuery(search);
  query.set("lang", lang);
  const response = await send(`/enterprise-api/audit-records/export?${query}`);
  if (!response.ok) return null;
  const disposition = response.headers.get("Content-Disposition") ?? "";
  return {
    name: decodeURIComponent(
      FILE_NAME.exec(disposition)?.[1] ?? "audit-log.csv",
    ),
    content: await response.blob(),
  };
};

/** Saves the file the way the browser saves a download. */
export const saveFile = ({ name, content }: DownloadedFile) => {
  const href = URL.createObjectURL(content);
  const link = document.createElement("a");
  link.href = href;
  link.download = name;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(href);
};

/** One of a workspace's own records as its managers see them: every field but the source IP (rules.md §7). */
export type WorkspaceAuditRecord = Omit<AuditRecord, "sourceIp">;

/**
 * The workspace's own records, newest first; the `limit` newest when given (US-AUD-04, the workspace's managers and
 * platform admins only). Null when they cannot be had.
 */
export const fetchWorkspaceAuditRecords = async (
  workspaceName: string,
  limit?: number,
): Promise<WorkspaceAuditRecord[] | null> => {
  const query = limit === undefined ? "" : `?limit=${limit}`;
  const response = await send(
    `/enterprise-api/workspaces/${encodeURIComponent(workspaceName)}/audit-records${query}`,
  );
  return response.ok
    ? ((await response.json()) as { records: WorkspaceAuditRecord[] }).records
    : null;
};
