import React from "react";

import { useMessages } from "../i18n";
import StandalonePage from "./StandalonePage";

/**
 * Where a platform admin lands: the admin console's workspace page. Only the entry is here; the workspace list
 * itself arrives with US-WS-01 and the console overview with US-ADM-01.
 */
const AdminWorkspacesPage: React.FC = () => {
  const { adminConsole } = useMessages();

  return (
    <StandalonePage section={adminConsole.title}>
      <div className="px-6 py-4">
        <h1 className="comet-title-l">{adminConsole.workspaces}</h1>
      </div>
    </StandalonePage>
  );
};

export default AdminWorkspacesPage;
