import React from "react";
import { useQuery } from "@tanstack/react-query";
import dayjs from "dayjs";

import useProjectsList from "@/api/projects/useProjectsList";
import { useActiveWorkspaceName } from "@/store/AppStore";
import { fetchWorkspaceOverview } from "../api";
import { useMessages } from "../i18n";

const NOT_AVAILABLE = "—";

// The overview lists at most this many projects; the rest are on the Projects page.
const PROJECTS_SHOWN = 5;

const formatDate = (value: string | null | undefined) =>
  value ? dayjs(value).format("YYYY-MM-DD") : NOT_AVAILABLE;

const NumberCard: React.FC<{ label: string; value: React.ReactNode }> = ({
  label,
  value,
}) => (
  <div
    role="group"
    aria-label={label}
    className="min-w-36 flex-1 whitespace-nowrap rounded-md border bg-background px-4 py-3"
  >
    <div className="comet-body-xs text-muted-slate">{label}</div>
    <div className="comet-title-s text-foreground">{value}</div>
  </div>
);

/**
 * A workspace's overview as any member sees it (US-OVW-01): its numbers, its first projects and the person's role with
 * whom to contact for more. Members and managers come from the management service, projects from Opik.
 */
const WorkspaceOverviewPage: React.FC = () => {
  const workspaceName = useActiveWorkspaceName();
  const { overview } = useMessages();

  const { data: summary } = useQuery({
    queryKey: ["enterprise", "workspace-overview", workspaceName],
    queryFn: () => fetchWorkspaceOverview(workspaceName),
    enabled: Boolean(workspaceName),
  });
  const { data: projects } = useProjectsList(
    { workspaceName, page: 1, size: PROJECTS_SHOWN },
    { enabled: Boolean(workspaceName) },
  );

  return (
    <div className="pt-6">
      <h1 className="comet-title-l">{overview.title}</h1>

      <div className="my-3 flex flex-wrap gap-3">
        <NumberCard
          label={overview.projectCount}
          value={projects?.total ?? NOT_AVAILABLE}
        />
        <NumberCard
          label={overview.memberCount}
          value={summary?.memberCount ?? NOT_AVAILABLE}
        />
        <NumberCard
          label={overview.createdAt}
          value={formatDate(summary?.createdAt)}
        />
      </div>
    </div>
  );
};

export default WorkspaceOverviewPage;
