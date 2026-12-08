import React from "react";
import { Link } from "@tanstack/react-router";

import { useMessages } from "../i18n";
import {
  ADMIN_AUDIT_PATH,
  ADMIN_OVERVIEW_PATH,
  ADMIN_ROLES_PATH,
  ADMIN_SERVICE_ACCOUNTS_PATH,
  ADMIN_SETTINGS_PATH,
  ADMIN_USERS_PATH,
  ADMIN_WORKSPACES_PATH,
} from "../landing";
import StandalonePage from "./StandalonePage";

/**
 * A page of the admin console (prototype `vAdmin()`): outside any workspace, with the console's left menu to move
 * between its pages. Platform admins only: anyone else is sent back by the WorkspacePreloader before it is rendered.
 */
const AdminConsolePage: React.FC<{ children: React.ReactNode }> = ({
  children,
}) => {
  const { adminConsole } = useMessages();
  const pages = [
    { path: ADMIN_OVERVIEW_PATH, label: adminConsole.overview },
    { path: ADMIN_WORKSPACES_PATH, label: adminConsole.workspaces },
    { path: ADMIN_USERS_PATH, label: adminConsole.users },
    { path: ADMIN_ROLES_PATH, label: adminConsole.roles },
    { path: ADMIN_SERVICE_ACCOUNTS_PATH, label: adminConsole.serviceAccounts },
    { path: ADMIN_AUDIT_PATH, label: adminConsole.audit },
    { path: ADMIN_SETTINGS_PATH, label: adminConsole.settings },
  ];

  return (
    <StandalonePage section={adminConsole.title}>
      <div className="flex grow">
        <nav
          aria-label={adminConsole.title}
          className="w-48 shrink-0 border-r px-3 py-4"
        >
          <ul className="flex flex-col gap-1">
            {pages.map(({ path, label }) => (
              <li key={path} className="flex">
                <Link
                  to={path}
                  className="comet-body-s block w-full rounded px-3 py-1.5 text-foreground hover:bg-primary-foreground data-[status=active]:bg-primary-100 data-[status=active]:text-primary"
                >
                  {label}
                </Link>
              </li>
            ))}
          </ul>
        </nav>
        <div className="flex grow flex-col gap-4 px-6 py-4">{children}</div>
      </div>
    </StandalonePage>
  );
};

export default AdminConsolePage;
