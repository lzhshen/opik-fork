import React from "react";

import LoginPage from "./login/LoginPage";

type WorkspacePreloaderProps = {
  children: React.ReactNode;
};

/**
 * Outermost slot of Opik's WorkspaceGuard (ADR-0003). Nobody can be signed in before US-AUTH-01 / EN-02 ships,
 * so the skeleton always short-circuits to the login page and never mounts the workspace, which would otherwise
 * fire Opik's workspace requests.
 */
const WorkspacePreloader: React.FC<WorkspacePreloaderProps> = () => (
  <LoginPage />
);

export default WorkspacePreloader;
