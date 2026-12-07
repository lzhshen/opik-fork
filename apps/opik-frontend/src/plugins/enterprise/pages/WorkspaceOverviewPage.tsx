import React from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, useNavigate } from "@tanstack/react-router";
import dayjs from "dayjs";

import useProjectStatisticsList from "@/api/projects/useProjectStatisticList";
import useProjectsList from "@/api/projects/useProjectsList";
import { useActiveWorkspaceName } from "@/store/AppStore";
import { Project } from "@/types/projects";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/ui/table";
import { WorkspaceManager, fetchWorkspaceOverview } from "../api";
import { Locale, formatRoleLabel, useLocale, useMessages } from "../i18n";
import { useWorkspaceAccess } from "../navigation/WorkspaceAccessGate";

const NOT_AVAILABLE = "—";

// The overview lists at most this many projects; the rest are on the Projects page.
const PROJECTS_SHOWN = 5;

const formatDate = (value: string | null | undefined) =>
  value ? dayjs(value).format("YYYY-MM-DD") : NOT_AVAILABLE;

/** Counts as ui.md writes them: 万 from ten thousand on in Chinese, thousands separators otherwise. */
const formatCount = (value: number | undefined, locale: Locale) => {
  if (value === undefined) return NOT_AVAILABLE;
  if (locale === "zh" && value >= 10_000) {
    return `${(value / 10_000).toLocaleString("en-US", { maximumFractionDigits: 1 })} 万`;
  }
  return value.toLocaleString("en-US");
};

const Section: React.FC<{
  id: string;
  title: string;
  link?: React.ReactNode;
  children: React.ReactNode;
}> = ({ id, title, link, children }) => (
  <section
    aria-labelledby={id}
    className="mb-3 rounded-md border bg-background"
  >
    <div className="flex items-center px-4 pb-2 pt-3">
      <h2 id={id} className="comet-title-s">
        {title}
      </h2>
      <span className="ml-auto">{link}</span>
    </div>
    {children}
  </section>
);

/**
 * The workspace's first projects with their trace count and last update; a click opens the project. Without projects
 * it says so rather than showing an empty table (ui.md).
 */
const ProjectsSection: React.FC<{
  workspaceName: string;
  projects: { content: Project[]; total: number } | undefined;
}> = ({ workspaceName, projects }) => {
  const { overview } = useMessages();
  const { locale } = useLocale();
  const navigate = useNavigate();
  const { data: statistics } = useProjectStatisticsList(
    { workspaceName, page: 1, size: PROJECTS_SHOWN },
    { enabled: Boolean(workspaceName) },
  );
  const tracesOf = (projectId: string) =>
    statistics?.content.find(({ project_id }) => project_id === projectId)
      ?.trace_count;
  const shown = (projects?.content ?? []).slice(0, PROJECTS_SHOWN);

  return (
    <Section
      id="overview-projects"
      title={overview.projects.replace("{count}", String(projects?.total ?? 0))}
      link={
        <Link
          to="/$workspaceName/projects"
          params={{ workspaceName }}
          className="comet-body-xs text-primary"
        >
          {overview.allProjects}
        </Link>
      }
    >
      {projects && shown.length === 0 && (
        <p className="comet-body-s px-4 pb-4 text-muted-slate">
          {overview.noProjects}
        </p>
      )}
      {shown.length > 0 && (
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{overview.name}</TableHead>
              <TableHead>{overview.traces}</TableHead>
              <TableHead>{overview.lastUpdated}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {shown.map((project) => (
              <TableRow
                key={project.id}
                className="cursor-pointer"
                onClick={() =>
                  navigate({
                    to: "/$workspaceName/projects/$projectId/home",
                    params: { workspaceName, projectId: project.id },
                  })
                }
              >
                <TableCell className="font-medium text-primary">
                  {project.name}
                </TableCell>
                <TableCell>
                  {formatCount(tracesOf(project.id), locale)}
                </TableCell>
                <TableCell className="text-muted-slate">
                  {formatDate(
                    project.last_updated_trace_at ?? project.last_updated_at,
                  )}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
    </Section>
  );
};

/** A manager as ui.md shows people: name, then account · department; by account when nothing more is known. */
const ManagerEntry: React.FC<{ manager: WorkspaceManager }> = ({ manager }) => {
  const name = manager.name ?? manager.account;
  return (
    <div className="flex items-center gap-2 px-4 py-1.5">
      <span
        aria-hidden
        className="flex size-7 items-center justify-center rounded-full bg-primary-100 text-primary"
      >
        {name.charAt(0)}
      </span>
      <div>
        <div className="comet-body-s-accented">{name}</div>
        <div className="comet-body-xs text-muted-slate">
          {manager.department
            ? `${manager.account} · ${manager.department}`
            : manager.account}
        </div>
      </div>
    </div>
  );
};

/**
 * The role the person acts with here and what it lets them do (prototype `roleDesc()`; built-in roles only), then the
 * workspace's managers to contact for more access (prototype `managersOf()`), or a platform admin when there are none.
 */
const MyRoleSection: React.FC<{ managers: WorkspaceManager[] | undefined }> = ({
  managers,
}) => {
  const { overview } = useMessages();
  const { locale } = useLocale();
  const { role } = useWorkspaceAccess();
  const descriptions: Record<string, string> = {
    Manage: overview.roleManage,
    Write: overview.roleWrite,
    Annotate: overview.roleAnnotate,
    Read: overview.roleRead,
  };

  return (
    <Section id="overview-my-role" title={overview.myRole}>
      <div className="px-4 pb-3">
        <span className="comet-body-xs-accented rounded bg-primary-100 px-2 py-0.5 text-primary">
          {formatRoleLabel(role, locale)}
        </span>
        {Object.hasOwn(descriptions, role) && (
          <p className="comet-body-s mt-1.5 text-muted-slate">
            {descriptions[role]}
          </p>
        )}
      </div>
      <p className="comet-body-xs px-4 py-1 text-muted-slate">
        {overview.contactManagers}
      </p>
      {managers?.map((manager) => (
        <ManagerEntry key={manager.account} manager={manager} />
      ))}
      {managers?.length === 0 && (
        <p className="comet-body-s px-4 py-1.5 text-muted-slate">
          {overview.noManagers}
        </p>
      )}
      <div className="h-2" />
    </Section>
  );
};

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

      <div className="grid grid-cols-1 gap-3 lg:grid-cols-2">
        <ProjectsSection workspaceName={workspaceName} projects={projects} />
        <MyRoleSection managers={summary?.managers} />
      </div>
    </div>
  );
};

export default WorkspaceOverviewPage;
