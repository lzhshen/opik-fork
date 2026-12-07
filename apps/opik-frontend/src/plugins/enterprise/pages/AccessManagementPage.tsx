import React from "react";

import { useMessages } from "../i18n";

/**
 * A workspace's access management, opened from the menu by those who manage members (US-NAV-01). Only the page is
 * here; members, service accounts and the activity log arrive with US-MEM-*, US-SA-* and US-AUD-04.
 */
const AccessManagementPage: React.FC = () => {
  const { navigation } = useMessages();

  return (
    <div className="pt-6">
      <h1 className="comet-title-l">{navigation.access}</h1>
    </div>
  );
};

export default AccessManagementPage;
