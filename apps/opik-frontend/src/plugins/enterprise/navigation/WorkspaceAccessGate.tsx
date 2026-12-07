import React, { createContext, useContext, useEffect, useState } from "react";
import { useRouter } from "@tanstack/react-router";

import { WorkspaceAccess, fetchMyPermissions } from "../api";
import { deniedPageRedirect } from "./index";

type Loaded = { workspace: string; access: WorkspaceAccess };

// Asked for but refused (e.g. removed from the workspace a moment ago): only what any member sees.
const NO_ACCESS: WorkspaceAccess = { role: "", permissions: [] };

const WorkspaceAccessContext = createContext<WorkspaceAccess>(NO_ACCESS);

/** The role and permission names of the signed-in person in the workspace being worked in. */
export const useWorkspaceAccess = () => useContext(WorkspaceAccessContext);

type WorkspaceAccessGateProps = {
  workspace: string;
  /** The address whose route is mounted, as WorkspacePreloader reads it. */
  pathname: string;
  children: React.ReactNode;
};

/**
 * Inside a workspace, nothing is shown until the person's permissions there are known (US-NAV-01): the side bar then
 * offers only what their role can open, and an address of a page it does not offer is replaced by the workspace's
 * overview before any of that page is rendered (AC-5).
 */
const WorkspaceAccessGate: React.FC<WorkspaceAccessGateProps> = ({
  workspace,
  pathname,
  children,
}) => {
  const [loaded, setLoaded] = useState<Loaded | null>(null);
  const router = useRouter();

  useEffect(() => {
    let active = true;
    fetchMyPermissions(workspace)
      .catch(() => null)
      .then(
        (access) =>
          active && setLoaded({ workspace, access: access ?? NO_ACCESS }),
      );
    return () => {
      active = false;
    };
  }, [workspace]);

  const access = loaded?.workspace === workspace ? loaded.access : null;
  const redirectTo = access
    ? deniedPageRedirect(pathname, access.permissions)
    : null;

  useEffect(() => {
    if (redirectTo) router.history.replace(redirectTo);
  }, [redirectTo, router]);

  if (!access || redirectTo) return null;

  return (
    <WorkspaceAccessContext.Provider value={access}>
      {children}
    </WorkspaceAccessContext.Provider>
  );
};

export default WorkspaceAccessGate;
