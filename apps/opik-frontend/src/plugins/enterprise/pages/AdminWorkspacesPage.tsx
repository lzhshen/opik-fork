import React, { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";

import api, { PROJECTS_REST_ENDPOINT } from "@/api/api";
import { Button } from "@/ui/button";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/ui/table";
import { WorkspaceSummary, fetchWorkspaces } from "../api";
import { useMessages } from "../i18n";
import { adminWorkspacePath } from "../landing";
import AdminConsolePage from "./AdminConsolePage";
import AppointManagerDialog from "./AppointManagerDialog";
import {
  ArchiveWorkspaceDialog,
  RestoreWorkspaceButton,
} from "./ArchiveWorkspace";
import CreateWorkspaceDialog from "./CreateWorkspaceDialog";

export const WORKSPACES_QUERY_KEY = ["enterprise", "admin-workspaces"];

const NOT_AVAILABLE = "—";

/** `YYYY-MM-DD` in the browser's time zone. */
export const formatDate = (iso: string) => {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
};

/**
 * The number of projects lives in Opik (CAP-OPIK-API): asked of Opik in that workspace. An archived workspace is closed
 * to everyone, so it is not asked and shows "—", as does a workspace Opik cannot answer for.
 */
export const ProjectCount: React.FC<{
  workspace: Pick<WorkspaceSummary, "name" | "status">;
}> = ({ workspace }) => {
  const usable = workspace.status === "ACTIVE";
  const { data } = useQuery({
    queryKey: ["enterprise", "workspace-projects", workspace.name],
    queryFn: async () => {
      const response = await api.get<{ total: number }>(
        PROJECTS_REST_ENDPOINT,
        {
          params: { page: 1, size: 1 },
          headers: { "Comet-Workspace": workspace.name },
        },
      );
      return response.data.total;
    },
    enabled: usable,
  });
  return <>{usable && data !== undefined ? data : NOT_AVAILABLE}</>;
};

/** At least one workspace must stay in use: archiving is offered only while two or more are (prototype `liveWs()`). */
export const canArchiveAny = (
  workspaces: WorkspaceSummary[] | null | undefined,
) => (workspaces ?? []).filter(({ status }) => status === "ACTIVE").length > 1;

const WorkspaceRow: React.FC<{
  workspace: WorkspaceSummary;
  onAppointManager: (workspace: string) => void;
  onArchive: (workspace: string) => void;
  onRestored: () => Promise<unknown>;
  /** Archiving is refused while this is the last workspace in use (rule 2). */
  archivable: boolean;
}> = ({ workspace, onAppointManager, onArchive, onRestored, archivable }) => {
  const { workspaces, archiveWorkspace } = useMessages();
  return (
    <TableRow>
      <TableCell>
        <Link
          to={adminWorkspacePath(workspace.name)}
          className="font-medium text-primary hover:underline"
        >
          {workspace.name}
        </Link>
        {workspace.status === "ARCHIVED" && (
          <span className="comet-body-xs ml-2 rounded bg-muted px-1.5 py-0.5 text-muted-slate">
            {workspaces.archived}
          </span>
        )}
      </TableCell>
      <TableCell>
        {workspace.managers.length > 0 ? (
          workspace.managers.map(({ name }) => name).join("、")
        ) : (
          <span className="comet-body-xs rounded bg-destructive/10 px-1.5 py-0.5 text-destructive">
            {workspaces.noManager}
          </span>
        )}
      </TableCell>
      <TableCell>{workspace.memberCount}</TableCell>
      <TableCell>
        <ProjectCount workspace={workspace} />
      </TableCell>
      <TableCell>{workspace.serviceAccountCount}</TableCell>
      <TableCell className="text-muted-slate">
        {formatDate(workspace.createdAt)}
      </TableCell>
      <TableCell className="whitespace-nowrap text-right">
        {workspace.status === "ARCHIVED" ? (
          <RestoreWorkspaceButton
            workspace={workspace.name}
            label={archiveWorkspace.restore}
            onRestored={onRestored}
          />
        ) : (
          <>
            <Button
              variant="outline"
              size="sm"
              onClick={() => onAppointManager(workspace.name)}
            >
              {workspaces.appointManager}
            </Button>{" "}
            <Button
              variant="ghost"
              size="sm"
              disabled={!archivable}
              onClick={() => onArchive(workspace.name)}
            >
              {archiveWorkspace.archive}
            </Button>
          </>
        )}
      </TableCell>
    </TableRow>
  );
};

/**
 * The admin console's workspace page (prototype `aWorkspaces()`, US-WS-01): every workspace with its managers,
 * members, projects, service accounts and creation date, archived ones last; an unarchived one can be given a manager
 * (US-WS-02). Platform admins only: anyone else
 * opening it is sent back by the WorkspacePreloader before it is rendered.
 */
const AdminWorkspacesPage: React.FC = () => {
  const { adminConsole, workspaces } = useMessages();
  const [creating, setCreating] = useState(false);
  const [appointingIn, setAppointingIn] = useState<string | null>(null);
  const [archiving, setArchiving] = useState<string | null>(null);
  const queryClient = useQueryClient();
  const refresh = () =>
    queryClient.invalidateQueries({ queryKey: WORKSPACES_QUERY_KEY });
  const { data, isPending } = useQuery({
    queryKey: WORKSPACES_QUERY_KEY,
    queryFn: fetchWorkspaces,
  });

  return (
    <AdminConsolePage>
      <div className="flex items-center justify-between">
        <h1 className="comet-title-l">{adminConsole.workspaces}</h1>
        <Button onClick={() => setCreating(true)}>{workspaces.create}</Button>
      </div>
      <p className="comet-body-s rounded border bg-muted px-4 py-3 text-muted-slate">
        {workspaces.intro}
      </p>
      {data === null && (
        <p role="alert" className="comet-body-s text-destructive">
          {workspaces.listUnavailable}
        </p>
      )}
      {!isPending && data && (
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{workspaces.name}</TableHead>
              <TableHead>{workspaces.managers}</TableHead>
              <TableHead>{workspaces.members}</TableHead>
              <TableHead>{workspaces.projects}</TableHead>
              <TableHead>{workspaces.serviceAccounts}</TableHead>
              <TableHead>{workspaces.created}</TableHead>
              <TableHead />
            </TableRow>
          </TableHeader>
          <TableBody>
            {data.map((workspace) => (
              <WorkspaceRow
                key={workspace.name}
                workspace={workspace}
                onAppointManager={setAppointingIn}
                onArchive={setArchiving}
                onRestored={refresh}
                archivable={canArchiveAny(data)}
              />
            ))}
          </TableBody>
        </Table>
      )}
      <CreateWorkspaceDialog
        open={creating}
        onOpenChange={setCreating}
        listQueryKey={WORKSPACES_QUERY_KEY}
      />
      <AppointManagerDialog
        workspace={appointingIn}
        onClose={() => setAppointingIn(null)}
        listQueryKey={WORKSPACES_QUERY_KEY}
      />
      <ArchiveWorkspaceDialog
        workspace={archiving}
        onClose={() => setArchiving(null)}
        onArchived={refresh}
      />
    </AdminConsolePage>
  );
};

export default AdminWorkspacesPage;
