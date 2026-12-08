import React, { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useParams } from "@tanstack/react-router";

import { Button } from "@/ui/button";
import { Tag } from "@/ui/tag";
import { useToast } from "@/ui/use-toast";
import {
  WorkspaceDetail,
  WorkspaceMember,
  fetchWorkspaceDetail,
  fetchWorkspaces,
  revokeManager,
} from "../api";
import { formatRoleLabel, useMessages } from "../i18n";
import { ADMIN_WORKSPACES_PATH } from "../landing";
import AdminConsolePage from "./AdminConsolePage";
import {
  ProjectCount,
  WORKSPACES_QUERY_KEY,
  canArchiveAny,
  formatDate,
} from "./AdminWorkspacesPage";
import AppointManagerDialog from "./AppointManagerDialog";
import {
  ArchiveWorkspaceDialog,
  RestoreWorkspaceButton,
} from "./ArchiveWorkspace";
import RecentSpans from "./RecentSpans";
import RecentActivity from "./RecentActivity";
import ServiceAccountsTable from "./ServiceAccountsTable";

const detailQueryKey = (workspace: string) => [
  "enterprise",
  "admin-workspace",
  workspace,
];

const MANAGE = "Manage";

const Section: React.FC<{
  id: string;
  title: string;
  action?: React.ReactNode;
  children: React.ReactNode;
}> = ({ id, title, action, children }) => (
  <section aria-labelledby={id} className="rounded-md border bg-background">
    <div className="flex items-center px-4 pb-2 pt-3">
      <h2 id={id} className="comet-title-s">
        {title}
      </h2>
      <span className="ml-auto">{action}</span>
    </div>
    {children}
  </section>
);

const nameOf = (member: WorkspaceMember) => member.name ?? member.account;

const Managers: React.FC<{
  detail: WorkspaceDetail;
  onAppoint: () => void;
}> = ({ detail, onAppoint }) => {
  const { workspaceDetail: messages } = useMessages();
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const usable = detail.status === "ACTIVE";
  const revoking = useMutation({
    mutationFn: (manager: WorkspaceMember) =>
      revokeManager(detail.name, manager.account),
    onSuccess: async (updated, manager) => {
      if (updated === null) {
        toast({ variant: "destructive", description: messages.revokeFailed });
        return;
      }
      queryClient.setQueryData(detailQueryKey(detail.name), updated);
      toast({
        description: messages.revokedToast.replace("{name}", nameOf(manager)),
      });
      await queryClient.invalidateQueries({ queryKey: WORKSPACES_QUERY_KEY });
    },
    onError: () =>
      toast({ variant: "destructive", description: messages.revokeFailed }),
  });

  return (
    <Section
      id="workspace-managers"
      title={messages.managersTitle}
      action={
        usable && (
          <Button variant="outline" size="sm" onClick={onAppoint}>
            {messages.appointManager}
          </Button>
        )
      }
    >
      {detail.managers.length > 0 ? (
        <table className="comet-body-s w-full">
          <tbody>
            {detail.managers.map((manager) => (
              <tr key={manager.account} className="border-t">
                <td className="px-4 py-2">
                  <div className="font-medium">{nameOf(manager)}</div>
                  <div className="comet-body-xs text-muted-slate">
                    {[manager.account, manager.department]
                      .filter(Boolean)
                      .join(" · ")}
                  </div>
                </td>
                <td className="px-4 py-2 text-right">
                  {usable && (
                    <Button
                      variant="ghost"
                      size="sm"
                      disabled={revoking.isPending}
                      onClick={() => revoking.mutate(manager)}
                    >
                      {messages.revokeManager}
                    </Button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : (
        <p className="comet-body-s mx-4 mb-3 rounded bg-warning-box-bg px-3 py-2 text-warning-box-text">
          {messages.noManager}
        </p>
      )}
    </Section>
  );
};

const Members: React.FC<{ members: WorkspaceMember[] }> = ({ members }) => {
  const { workspaceDetail: messages } = useMessages();
  return (
    <Section
      id="workspace-members"
      title={messages.membersTitle.replace("{count}", String(members.length))}
    >
      {members.length > 0 ? (
        <table className="comet-body-s w-full">
          <thead>
            <tr className="border-t text-left text-muted-slate">
              <th className="px-4 py-2 font-medium">{messages.columnName}</th>
              <th className="px-4 py-2 font-medium">
                {messages.columnDepartment}
              </th>
              <th className="px-4 py-2 font-medium">{messages.columnRole}</th>
              <th className="px-4 py-2 font-medium">{messages.columnJoined}</th>
            </tr>
          </thead>
          <tbody>
            {members.map((member) => (
              <tr key={member.account} className="border-t">
                <td className="px-4 py-2">
                  <span className="font-medium">{nameOf(member)}</span>{" "}
                  <span className="comet-body-xs text-muted-slate">
                    {member.account}
                  </span>
                </td>
                <td className="px-4 py-2 text-muted-slate">
                  {member.department ?? "—"}
                </td>
                <td className="px-4 py-2">
                  <Tag variant={member.roleName === MANAGE ? "purple" : "gray"}>
                    {formatRoleLabel(member.roleName)}
                  </Tag>
                </td>
                <td className="px-4 py-2 text-muted-slate">
                  {member.joinedAt ? formatDate(member.joinedAt) : "—"}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : (
        <p className="comet-body-s px-4 pb-4 text-center text-muted-slate">
          {messages.noMembers}
        </p>
      )}
    </Section>
  );
};

/**
 * One workspace in the admin console (prototype `aWsDetail()`, US-WS-03): its counts and creation date, its managers
 * (who can be appointed or have Manage taken away), its members and its service accounts, archived ones included,
 * then its five most recent records (US-AUD-04).
 * Platform admins only: anyone else opening it is sent back by the WorkspacePreloader before it is rendered.
 */
const AdminWorkspaceDetailPage: React.FC = () => {
  const { workspaceName } = useParams({ strict: false }) as {
    workspaceName: string;
  };
  const {
    adminConsole,
    workspaceDetail: messages,
    archiveWorkspace: archiveMessages,
    usage: usageMessages,
  } = useMessages();
  const queryClient = useQueryClient();
  const [appointing, setAppointing] = useState(false);
  const [archiving, setArchiving] = useState(false);
  const refresh = () =>
    Promise.all([
      queryClient.invalidateQueries({
        queryKey: detailQueryKey(workspaceName),
      }),
      queryClient.invalidateQueries({ queryKey: WORKSPACES_QUERY_KEY }),
    ]);
  const { data: detail, isPending } = useQuery({
    queryKey: detailQueryKey(workspaceName),
    queryFn: () => fetchWorkspaceDetail(workspaceName),
  });
  const { data: allWorkspaces } = useQuery({
    queryKey: WORKSPACES_QUERY_KEY,
    queryFn: fetchWorkspaces,
  });

  const tiles = detail && [
    { label: messages.members, value: detail.memberCount },
    { label: messages.projects, value: <ProjectCount workspace={detail} /> },
    { label: messages.serviceAccounts, value: detail.serviceAccountCount },
    {
      label: usageMessages.recentSpansCard,
      value: <RecentSpans workspace={detail.name} />,
    },
    { label: messages.created, value: formatDate(detail.createdAt) },
  ];

  return (
    <AdminConsolePage>
      <nav
        aria-label="breadcrumb"
        className="comet-body-s flex gap-1.5 text-muted-slate"
      >
        <span>{adminConsole.title}</span>
        <span>/</span>
        <Link to={ADMIN_WORKSPACES_PATH} className="hover:underline">
          {adminConsole.workspaces}
        </Link>
        <span>/</span>
        <span className="text-foreground">{workspaceName}</span>
      </nav>
      <div className="flex items-center gap-2">
        <h1 className="comet-title-l">{workspaceName}</h1>
        {detail?.status === "ARCHIVED" && (
          <Tag variant="gray">{messages.archived}</Tag>
        )}
        <span className="ml-auto flex gap-2">
          {detail?.status === "ARCHIVED" && (
            <RestoreWorkspaceButton
              workspace={workspaceName}
              label={archiveMessages.restoreWorkspace}
              variant="default"
              onRestored={refresh}
            />
          )}
          {detail?.status === "ACTIVE" && (
            <Button
              variant="ghost"
              size="sm"
              disabled={!canArchiveAny(allWorkspaces)}
              onClick={() => setArchiving(true)}
            >
              {archiveMessages.archive}
            </Button>
          )}
        </span>
      </div>
      {detail?.status === "ARCHIVED" && detail.archivedAt && (
        <p className="comet-body-s rounded bg-warning-box-bg px-4 py-3 text-warning-box-text">
          {archiveMessages.archivedNotice.replace(
            "{date}",
            formatDate(detail.archivedAt),
          )}
        </p>
      )}
      {!isPending && detail === null && (
        <p role="alert" className="comet-body-s text-destructive">
          {messages.unavailable}
        </p>
      )}
      {detail && tiles && (
        <>
          <ul aria-label={messages.overview} className="flex flex-wrap gap-3">
            {tiles.map(({ label, value }) => (
              <li
                key={label}
                className="min-w-36 grow rounded-md border bg-background px-4 py-3"
              >
                <div className="comet-body-xs text-muted-slate">{label}</div>
                <div className="comet-title-m">{value}</div>
              </li>
            ))}
          </ul>
          <Managers detail={detail} onAppoint={() => setAppointing(true)} />
          <Members members={detail.members} />
          <Section
            id="workspace-service-accounts"
            title={messages.serviceAccountsTitle}
          >
            <ServiceAccountsTable
              serviceAccounts={detail.serviceAccounts}
              isPending={false}
              actionsOf={() => null}
            />
          </Section>
          <RecentActivity workspaceName={workspaceName} />
        </>
      )}
      <AppointManagerDialog
        workspace={appointing ? workspaceName : null}
        onClose={() => setAppointing(false)}
        listQueryKey={detailQueryKey(workspaceName)}
      />
      <ArchiveWorkspaceDialog
        workspace={archiving ? workspaceName : null}
        onClose={() => setArchiving(false)}
        onArchived={refresh}
      />
    </AdminConsolePage>
  );
};

export default AdminWorkspaceDetailPage;
