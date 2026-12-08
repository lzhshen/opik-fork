import React from "react";
import { useQuery } from "@tanstack/react-query";

import { fetchWorkspaceAuditRecords } from "../api";
import { useMessages } from "../i18n";
import AuditRecordsTable from "./AuditRecordsTable";

const RECENT_RECORDS = 5;

/**
 * A workspace's five most recent records (prototype `pOverview()` and `aWsDetail()` 「最近操作」), a row opening its
 * details; `link` goes beside the title. Only rendered for those who may read the workspace's records.
 */
const RecentActivity: React.FC<{
  workspaceName: string;
  link?: React.ReactNode;
}> = ({ workspaceName, link }) => {
  const { workspaceAudit } = useMessages();
  const { data: records } = useQuery({
    queryKey: ["enterprise", "workspace-audit", workspaceName, RECENT_RECORDS],
    queryFn: () => fetchWorkspaceAuditRecords(workspaceName, RECENT_RECORDS),
    enabled: Boolean(workspaceName),
  });

  return (
    <section aria-labelledby="recent-activity" className="mb-3">
      <div className="flex items-center pb-2 pt-1">
        <h2 id="recent-activity" className="comet-title-s">
          {workspaceAudit.recentActivity}
        </h2>
        {link && <span className="ml-auto">{link}</span>}
      </div>
      {records && <AuditRecordsTable records={records} full={false} />}
    </section>
  );
};

export default RecentActivity;
