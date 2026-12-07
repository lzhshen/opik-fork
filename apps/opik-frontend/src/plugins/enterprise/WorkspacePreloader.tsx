import React, { useEffect, useState } from "react";
import { isAxiosError } from "axios";

import api from "@/api/api";
import {
  fetchCurrentPrincipal,
  onSessionExpired,
  reportSessionExpired,
} from "./api";
import LoginPage from "./login/LoginPage";

type WorkspacePreloaderProps = {
  children: React.ReactNode;
};

type SessionState = "checking" | "signed-in" | "signed-out";

/**
 * Outermost slot of Opik's WorkspaceGuard (ADR-0003). Without a live session it short-circuits to the login page
 * and never mounts the workspace, which would otherwise fire Opik's workspace requests. When the session ends while
 * working (any 401 from Opik or the management service, US-AUTH-01 AC-6) it switches back to the login page, which
 * keeps the current address so signing in again returns there.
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

  useEffect(() => onSessionExpired(() => setSession("signed-out")), []);

  useEffect(() => {
    if (session !== "signed-in") return;
    const interceptor = api.interceptors.response.use(undefined, (error) => {
      if (isAxiosError(error) && error.response?.status === 401) {
        reportSessionExpired();
      }
      return Promise.reject(error);
    });
    return () => api.interceptors.response.eject(interceptor);
  }, [session]);

  if (session === "checking") return null;
  return session === "signed-in" ? <>{children}</> : <LoginPage />;
};

export default WorkspacePreloader;
