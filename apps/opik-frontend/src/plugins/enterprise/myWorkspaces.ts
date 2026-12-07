import { createContext, useContext } from "react";

import type { MyWorkspace } from "./api";

export type MyWorkspacesValue = {
  /** The workspaces the signed-in person can enter, oldest first, as last fetched. */
  workspaces: MyWorkspace[];
  /** Asks the management service again, e.g. when the switcher opens, so a workspace one was removed from goes away. */
  refresh: () => Promise<void>;
};

/** Provided by WorkspacePreloader to every page of a signed-in person: inside a workspace and in the admin console. */
export const MyWorkspacesContext = createContext<MyWorkspacesValue>({
  workspaces: [],
  refresh: async () => undefined,
});

export const useMyWorkspaces = () => useContext(MyWorkspacesContext);
