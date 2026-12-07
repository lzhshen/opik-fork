import React, { useMemo } from "react";

import { PermissionsProvider as OpikPermissionsProvider } from "@/contexts/PermissionsContext";
import { PermissionsContextValue } from "@/types/permissions";
import { ANNOTATOR_VIEW_PERMISSION } from "./navigation";
import { useWorkspaceAccess } from "./navigation/WorkspaceAccessGate";
import { toOpikPermissions } from "./permissions";

// Opik 2.4.0 links its annotator's view (`/$workspaceName/sme`) from the annotation queue list ("Annotator's view")
// regardless of any switch, and from a queue with feedback definitions ("Annotate") even without
// `canAnnotateTraceSpanThread` (opik-permission-mapping.md §8). Without touching Opik, those links are taken off the
// page for someone who cannot annotate; the address itself is refused by WorkspaceAccessGate.
const HIDE_ANNOTATOR_VIEW_LINKS = `a[href$="/sme"], a[href*="/sme?"] { display: none !important; }`;

/**
 * Opik's PermissionsProvider slot (CAP-OPIK-FE, loaded by the host's WorkspaceGuard): Opik's own pages show the
 * buttons of the person's role in the workspace being worked in (US-NAV-02). It sits inside WorkspaceAccessGate, so
 * the permissions are already known and nothing is asked for again.
 */
const PermissionsProvider: React.FC<{ children: React.ReactNode }> = ({
  children,
}) => {
  const { permissions } = useWorkspaceAccess();
  const value: PermissionsContextValue = useMemo(
    () => ({ permissions: toOpikPermissions(permissions), isPending: false }),
    [permissions],
  );
  const canAnnotate = permissions.includes(ANNOTATOR_VIEW_PERMISSION);

  return (
    <OpikPermissionsProvider value={value}>
      {!canAnnotate && <style>{HIDE_ANNOTATOR_VIEW_LINKS}</style>}
      {children}
    </OpikPermissionsProvider>
  );
};

export default PermissionsProvider;
