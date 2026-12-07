import React from "react";
import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";

import { Tag } from "@/ui/tag";
import { fetchWorkspaces, fetchWorkspaceUsage } from "../api";
import { useLocale, useMessages } from "../i18n";
import { formatCount } from "../i18n/formatCount";
import { adminWorkspacePath } from "../landing";
import { ProjectCount, WORKSPACES_QUERY_KEY } from "./AdminWorkspacesPage";

/**
 * Usage by workspace (prototype `aOverview()`, `WS_USAGE`): the workspaces in use, by their spans in the last 30 days
 * highest first, with their share, managers, members, projects (asked of Opik) and service accounts.
 */
const WorkspaceUsageTable: React.FC = () => {
  const { usage: messages } = useMessages();
  const { locale } = useLocale();
  const { data: usage, isPending } = useQuery({
    queryKey: ["enterprise", "admin-overview", "workspace-usage"],
    queryFn: fetchWorkspaceUsage,
  });
  const { data: workspaces } = useQuery({
    queryKey: WORKSPACES_QUERY_KEY,
    queryFn: fetchWorkspaces,
  });

  const inUse = (workspaces ?? []).filter(({ status }) => status === "ACTIVE");
  const usageOf = (name: string) =>
    usage?.workspaces.find(({ workspace }) => workspace === name);
  const rows = inUse
    .map((workspace) => ({
      workspace,
      spans: usageOf(workspace.name)?.spans ?? 0,
      share: usageOf(workspace.name)?.sharePercent ?? 0,
    }))
    .sort((a, b) => b.spans - a.spans);
  const highest = Math.max(...rows.map(({ spans }) => spans), 1);
  const columns = [
    messages.columnWorkspace,
    messages.columnRecentSpans,
    messages.columnShare,
    messages.columnManagers,
    messages.columnMembers,
    messages.columnProjects,
    messages.columnServiceAccounts,
  ];

  return (
    <section aria-labelledby="usage-by-workspace" className="rounded border">
      <div className="px-4 pb-2 pt-3">
        <h2 id="usage-by-workspace" className="comet-title-s">
          {messages.byWorkspaceTitle}
        </h2>
        <p className="comet-body-xs text-muted-slate">
          {messages.byWorkspaceHint}
        </p>
      </div>
      {!isPending && !usage?.available && (
        <p className="comet-body-s px-4 pb-4 text-center text-muted-slate">
          {messages.noData}
        </p>
      )}
      {usage?.available && workspaces && (
        <table className="comet-body-s w-full">
          <thead>
            <tr className="border-t text-left text-muted-slate">
              {columns.map((column) => (
                <th key={column} className="px-4 py-2 font-medium">
                  {column}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map(({ workspace, spans, share }) => (
              <tr key={workspace.name} className="border-t">
                <td className="px-4 py-2">
                  <Link
                    to={adminWorkspacePath(workspace.name)}
                    className="font-medium text-primary hover:underline"
                  >
                    {workspace.name}
                  </Link>
                </td>
                <td className="w-2/5 px-4 py-2">
                  <div className="flex items-center gap-2">
                    <div className="grow">
                      <div
                        aria-hidden
                        className="h-2 rounded bg-primary"
                        style={{
                          width: `${Math.max((spans / highest) * 100, 0.5)}%`,
                        }}
                      />
                    </div>
                    <span className="w-20 whitespace-nowrap text-right">
                      {formatCount(spans, locale)}
                    </span>
                  </div>
                </td>
                <td className="px-4 py-2 text-right">{`${share.toFixed(1)}%`}</td>
                <td className="px-4 py-2">
                  {workspace.managers.length > 0 ? (
                    workspace.managers
                      .map(({ account, name }) => name || account)
                      .join(messages.nameSeparator)
                  ) : (
                    <Tag variant="red">{messages.noManager}</Tag>
                  )}
                </td>
                <td className="px-4 py-2">{workspace.memberCount}</td>
                <td className="px-4 py-2">
                  <ProjectCount workspace={workspace} />
                </td>
                <td className="px-4 py-2">{workspace.serviceAccountCount}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
};

export default WorkspaceUsageTable;
