import { createContext, useContext } from "react";

import type { Principal } from "./api";

/** The signed-in person, provided by WorkspacePreloader to the pages it opens. */
export const PrincipalContext = createContext<Principal | null>(null);

export const usePrincipal = () => useContext(PrincipalContext);
