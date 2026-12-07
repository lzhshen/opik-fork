import React, { useCallback, useEffect, useMemo, useState } from "react";
import { Outlet, useRouter, useRouterState } from "@tanstack/react-router";
import { isAxiosError } from "axios";

import api from "@/api/api";
import useAppStore from "@/store/AppStore";
import {
  MyWorkspace,
  Principal,
  checkSession,
  fetchMyWorkspaces,
  onSessionExpired,
  reportSessionExpired,
} from "./api";
import {
  ACCOUNT_DISABLED_PATH,
  decideLanding,
  readLastWorkspace,
  rememberLastWorkspace,
} from "./landing";
import LoginPage from "./login/LoginPage";
import HostPageTranslator from "./hostI18n/HostPageTranslator";
import { MyWorkspacesContext } from "./myWorkspaces";
import AccountDisabledPage from "./pages/AccountDisabledPage";
import WorkspaceAccessGate from "./navigation/WorkspaceAccessGate";
import { PrincipalContext } from "./principal";
import { rememberVisit } from "./workspaceSelector/preferences";

type WorkspacePreloaderProps = {
  children: React.ReactNode;
};

type SessionState =
  | { status: "checking" }
  | { status: "signed-out" }
  | { status: "deactivated" }
  | {
      status: "signed-in";
      principal: Principal;
      myWorkspaces: MyWorkspace[];
    };

const loadSession = async (): Promise<SessionState> => {
  const principal = await checkSession();
  if (principal === "deactivated") return { status: "deactivated" };
  if (!principal) return { status: "signed-out" };
  const myWorkspaces = await fetchMyWorkspaces();
  if (!myWorkspaces) return { status: "signed-out" };
  return { status: "signed-in", principal, myWorkspaces };
};

/**
 * Outermost slot of Opik's WorkspaceGuard (ADR-0003). Without a live session it short-circuits to the login page;
 * when the session ends while working (any 401 from Opik or the management service, US-AUTH-01 AC-6) it switches
 * back to it, keeping the address so signing in again returns there. A deactivated person gets the "account
 * deactivated" page instead, also without a session (US-USR-03 AC-2, AC-3).
 *
 * Signed in, it puts the person where they belong (US-AUTH-02): a workspace they can enter is mounted with Opik's
 * layout; the admin console and the "no workspace yet" page are opened on their own, and any other address is
 * redirected before anything of it is rendered, so no Opik request is sent for a workspace they cannot enter.
 * Inside a workspace, its pages wait for the person's permissions there (US-NAV-01, WorkspaceAccessGate) and Opik's
 * own words on them follow the person's language (EN-06, HostPageTranslator).
 */
const WorkspacePreloader: React.FC<WorkspacePreloaderProps> = ({
  children,
}) => {
  const [session, setSession] = useState<SessionState>({ status: "checking" });
  const router = useRouter();
  // The address whose route is mounted under the guard, not the one being navigated to: right after a redirect the
  // location already holds the target while <Outlet/> still renders the previous match (e.g. Opik's `/`, which would
  // navigate into the active workspace's Projects tab), so deciding on the location would let that route mount.
  const pathname = useRouterState({
    select: (state) => (state.resolvedLocation ?? state.location).pathname,
  });

  useEffect(() => {
    let active = true;
    loadSession()
      .then((loaded) => active && setSession(loaded))
      .catch(() => active && setSession({ status: "signed-out" }));
    return () => {
      active = false;
    };
  }, []);

  // A session can end because the person signed out elsewhere or it expired (back to the login page), or because
  // they were deactivated (on to "account deactivated", US-USR-03 AC-3): only the management service can tell which.
  useEffect(
    () =>
      onSessionExpired(() => {
        checkSession()
          .catch(() => null)
          .then((ended) =>
            setSession({
              status: ended === "deactivated" ? "deactivated" : "signed-out",
            }),
          );
      }),
    [],
  );

  const refreshMyWorkspaces = useCallback(async () => {
    const latest = await fetchMyWorkspaces().catch(() => null);
    if (!latest) return;
    setSession((current) =>
      current.status === "signed-in"
        ? { ...current, myWorkspaces: latest }
        : current,
    );
  }, []);
  const myWorkspaces =
    session.status === "signed-in" ? session.myWorkspaces : null;
  const myWorkspacesValue = useMemo(
    () => ({ workspaces: myWorkspaces ?? [], refresh: refreshMyWorkspaces }),
    [myWorkspaces, refreshMyWorkspaces],
  );

  const signedIn = session.status === "signed-in";
  useEffect(() => {
    if (!signedIn) return;
    const interceptor = api.interceptors.response.use(undefined, (error) => {
      if (isAxiosError(error) && error.response?.status === 401) {
        reportSessionExpired();
      }
      return Promise.reject(error);
    });
    return () => api.interceptors.response.eject(interceptor);
  }, [signedIn]);

  const landing =
    session.status === "signed-in"
      ? decideLanding({
          principal: session.principal,
          myWorkspaces: session.myWorkspaces.map(({ name }) => name),
          pathname,
          lastWorkspace: readLastWorkspace(session.principal.account),
        })
      : null;
  const redirectTo = landing?.redirectTo;
  const workspace = landing?.page === "workspace" ? landing.workspace : null;

  if (workspace && useAppStore.getState().activeWorkspaceName !== workspace) {
    useAppStore.getState().setActiveWorkspaceName(workspace);
  }

  useEffect(() => {
    if (redirectTo) router.history.replace(redirectTo);
  }, [redirectTo, router]);

  const deactivated = session.status === "deactivated";
  useEffect(() => {
    if (deactivated && pathname !== ACCOUNT_DISABLED_PATH) {
      router.history.replace(ACCOUNT_DISABLED_PATH);
    }
  }, [deactivated, pathname, router]);

  // Entering a workspace, by landing in it or by switching to it (US-NAV-03 最近访问); not every refresh of the list.
  const account =
    session.status === "signed-in" ? session.principal.account : null;
  useEffect(() => {
    if (account && workspace && !redirectTo) {
      rememberLastWorkspace(account, workspace);
      rememberVisit(account, workspace);
    }
  }, [account, workspace, redirectTo]);

  if (session.status === "checking") return null;
  if (
    deactivated ||
    (session.status === "signed-out" && pathname === ACCOUNT_DISABLED_PATH)
  ) {
    return <AccountDisabledPage />;
  }
  if (session.status === "signed-out" || !landing) return <LoginPage />;
  if (redirectTo) return null;

  return (
    <PrincipalContext.Provider value={session.principal}>
      <MyWorkspacesContext.Provider value={myWorkspacesValue}>
        {landing.page === "workspace" ? (
          <WorkspaceAccessGate
            workspace={landing.workspace}
            pathname={pathname}
          >
            <HostPageTranslator />
            {children}
          </WorkspaceAccessGate>
        ) : (
          <Outlet />
        )}
      </MyWorkspacesContext.Provider>
    </PrincipalContext.Provider>
  );
};

export default WorkspacePreloader;
