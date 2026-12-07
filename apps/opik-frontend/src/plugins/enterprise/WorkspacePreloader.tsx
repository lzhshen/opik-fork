import React, { useEffect, useState } from "react";

import { fetchCurrentPrincipal } from "./api";
import LoginPage from "./login/LoginPage";

type WorkspacePreloaderProps = {
  children: React.ReactNode;
};

type SessionState = "checking" | "signed-in" | "signed-out";

/**
 * Outermost slot of Opik's WorkspaceGuard (ADR-0003). Without a live session it short-circuits to the login page
 * and never mounts the workspace, which would otherwise fire Opik's workspace requests.
 */
const WorkspacePreloader: React.FC<WorkspacePreloaderProps> = ({
  children,
}) => {
  const [session, setSession] = useState<SessionState>("checking");

  useEffect(() => {
    let active = true;
    fetchCurrentPrincipal()
      .then(
        (principal) =>
          active && setSession(principal ? "signed-in" : "signed-out"),
      )
      .catch(() => active && setSession("signed-out"));
    return () => {
      active = false;
    };
  }, []);

  if (session === "checking") return null;
  return session === "signed-in" ? <>{children}</> : <LoginPage />;
};

export default WorkspacePreloader;
