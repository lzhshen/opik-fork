import React from "react";

import { useMessages } from "../i18n";
import AdminConsolePage from "./AdminConsolePage";

/** The admin console's overview (prototype `aOverview()`, US-ADM-01): where a platform admin lands. */
const AdminOverviewPage: React.FC = () => {
  const { adminConsole } = useMessages();

  return (
    <AdminConsolePage>
      <h1 className="comet-title-l">{adminConsole.overview}</h1>
    </AdminConsolePage>
  );
};

export default AdminOverviewPage;
