import React from "react";

import { useMessages } from "../i18n";

/**
 * A workspace's overview, where people land in their workspace. Only the landing place is here; its cards and
 * numbers arrive with US-OVW-01.
 */
const WorkspaceOverviewPage: React.FC = () => {
  const { overview } = useMessages();

  return (
    <div className="pt-6">
      <h1 className="comet-title-l">{overview.title}</h1>
    </div>
  );
};

export default WorkspaceOverviewPage;
