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
import { Button } from "@/ui/button";
import { Tag } from "@/ui/tag";
import {
  ServiceAccount,
  WorkspaceManager,
  WorkspaceMember,
  fetchServiceAccounts,
  fetchWorkspaceMembers,
  fetchWorkspaceOverview,
} from "../api";
import { Locale, formatRoleLabel, useLocale, useMessages } from "../i18n";
import { formatCount } from "../i18n/formatCount";
import { useWorkspaceAccess } from "../navigation/WorkspaceAccessGate";
import RecentSpans from "./RecentSpans";
import RecentActivity from "./RecentActivity";
import ServiceAccountsTable from "./ServiceAccountsTable";

const NOT_AVAILABLE = "—";

// The overview lists at most this many projects; the rest are on the Projects page.
const PROJECTS_SHOWN = 5;

const formatDate = (value: string | null | undefined) =>
  value ? dayjs(value).format("YYYY-MM-DD") : NOT_AVAILABLE;

const formatCountOrNone = (value: number | undefined, locale: Locale) =>
  value === undefined ? NOT_AVAILABLE : formatCount(value, locale);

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
                  {formatCountOrNone(tracesOf(project.id), locale)}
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
 * The role the person acts with here and what it lets them do (prototype `roleDesc()`: a custom role as typed), then the
 * workspace's managers to contact for more access (prototype `managersOf()`), or a platform admin when there are none.
 */
const MyRoleSection: React.FC<{ managers: WorkspaceManager[] | undefined }> = ({
  managers,
}) => {
  const { overview } = useMessages();
  const { locale } = useLocale();
  const { role, roleDescription } = useWorkspaceAccess();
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
        {(Object.hasOwn(descriptions, role) || roleDescription) && (
          <p className="comet-body-s mt-1.5 text-muted-slate">
            {Object.hasOwn(descriptions, role)
              ? descriptions[role]
              : roleDescription}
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

// Built-in roles first in this order (rules.md §1); custom roles follow as members hold them.
const BUILT_IN_ROLES = ["Manage", "Write", "Annotate", "Read"];

/** How many members hold each role, built-in roles first; roles nobody holds are left out (prototype `pOverview()`). */
const membersByRole = (members: WorkspaceMember[]): [string, number][] => {
  const counts = new Map<string, number>();
  for (const { roleName } of members) {
    counts.set(roleName, (counts.get(roleName) ?? 0) + 1);
  }
  const custom = [...counts.keys()].filter(
    (role) => !BUILT_IN_ROLES.includes(role),
  );
  return [...BUILT_IN_ROLES, ...custom]
    .filter((role) => counts.has(role))
    .map((role) => [role, counts.get(role) ?? 0]);
};

/** The tabs of access management the overview links to. */
type AccessTab = "members" | "serviceAccounts" | "audit";

/** A link to this workspace's access management, opened on the given tab. */
const AccessLink: React.FC<{
  workspaceName: string;
  tab: AccessTab;
  children: React.ReactNode;
}> = ({ workspaceName, tab, children }) => (
  <Link
    to="/$workspaceName/access"
    params={{ workspaceName }}
    search={{ tab }}
    className="comet-body-xs text-primary"
  >
    {children}
  </Link>
);

/** For managers in place of "my role": how many members hold each role, with a way to manage them (US-OVW-02). */
const MembersSection: React.FC<{
  workspaceName: string;
  members: WorkspaceMember[] | undefined;
}> = ({ workspaceName, members }) => {
  const { overview } = useMessages();
  const { locale } = useLocale();
  const roles = membersByRole(members ?? []);

  return (
    <Section
      id="overview-members"
      title={overview.members.replace("{count}", String(members?.length ?? 0))}
      link={
        <AccessLink workspaceName={workspaceName} tab="members">
          {overview.manageMembers}
        </AccessLink>
      }
    >
      {members && roles.length === 0 ? (
        <p className="comet-body-s px-4 pb-3 text-muted-slate">
          {overview.noMembers}
        </p>
      ) : (
        <ul className="px-4 pb-3">
          {roles.map(([role, count]) => (
            <li key={role} className="flex items-center py-1">
              <Tag variant={role === "Manage" ? "primary" : "gray"}>
                {formatRoleLabel(role, locale)}
              </Tag>
              <span className="comet-body-s-accented ml-auto">
                {overview.membersOfRole.replace("{count}", String(count))}
              </span>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
};

/** For managers: the workspace's service accounts, read-only, with a way to manage them (US-OVW-02). */
const ServiceAccountsSection: React.FC<{
  workspaceName: string;
  serviceAccounts: ServiceAccount[] | undefined;
  isPending: boolean;
}> = ({ workspaceName, serviceAccounts, isPending }) => {
  const { overview } = useMessages();
  return (
    <section aria-labelledby="overview-service-accounts" className="mb-3">
      <div className="flex items-center pb-2 pt-1">
        <h2 id="overview-service-accounts" className="comet-title-s">
          {overview.serviceAccounts}
        </h2>
        <span className="ml-auto">
          <AccessLink workspaceName={workspaceName} tab="serviceAccounts">
            {overview.manageServiceAccounts}
          </AccessLink>
        </span>
      </div>
      <ServiceAccountsTable
        serviceAccounts={serviceAccounts ?? []}
        isPending={isPending}
      />
    </section>
  );
};

type ToDoItem = {
  key: string;
  tag: React.ReactNode;
  text: string;
  tab: AccessTab;
};

/**
 * What waits on the manager (prototype `pOverview()` `todo`): applications a platform admin has yet to review and
 * members added who never signed in. Not rendered at all when nothing waits.
 */
const ToDoSection: React.FC<{
  workspaceName: string;
  serviceAccounts: ServiceAccount[];
  members: WorkspaceMember[];
}> = ({ workspaceName, serviceAccounts, members }) => {
  const { overview } = useMessages();
  const navigate = useNavigate();
  const names = (list: string[]) => list.join(overview.namesSeparator);
  const describe = (template: string, list: string[]) =>
    template
      .replace("{count}", String(list.length))
      .replace("{names}", names(list));

  const pending = serviceAccounts
    .filter(({ status }) => status === "PENDING_APPROVAL")
    .map(({ name }) => name);
  const neverSignedIn = members
    .filter((member) => member.neverSignedIn)
    .map((member) => member.name ?? member.account);
  const items: ToDoItem[] = [
    ...(pending.length > 0
      ? [
          {
            key: "pending",
            tag: <Tag variant="yellow">{overview.inReview}</Tag>,
            text: describe(overview.pendingApplications, pending),
            tab: "serviceAccounts" as const,
          },
        ]
      : []),
    ...(neverSignedIn.length > 0
      ? [
          {
            key: "never-signed-in",
            tag: <Tag variant="gray">{overview.note}</Tag>,
            text: describe(overview.neverSignedIn, neverSignedIn),
            tab: "members" as const,
          },
        ]
      : []),
  ];
  if (items.length === 0) return null;

  return (
    <section
      aria-labelledby="overview-to-do"
      className="mb-3 rounded-md border bg-background px-4 py-3"
    >
      <h2 id="overview-to-do" className="comet-title-s">
        {overview.toDo}
      </h2>
      <ul className="mt-1.5">
        {items.map(({ key, tag, text, tab }) => (
          <li key={key} className="flex items-center gap-2 py-1.5">
            {tag}
            <span className="comet-body-s grow">{text}</span>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() =>
                navigate({
                  to: "/$workspaceName/access",
                  params: { workspaceName },
                  search: { tab },
                })
              }
            >
              {overview.view}
            </Button>
          </li>
        ))}
      </ul>
    </section>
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
 * whom to contact for more. Managers (US-OVW-02) see instead of their role how many members hold each role, and in
 * addition the number of active service accounts, a read-only list of them and the five most recent records of the
 * workspace (US-AUD-04); nobody else asks for any of them. Members,
 * managers and service accounts come from the management service, projects from Opik.
 */
const WorkspaceOverviewPage: React.FC = () => {
  const workspaceName = useActiveWorkspaceName();
  const { overview, usage, workspaceAudit } = useMessages();
  const { permissions } = useWorkspaceAccess();
  const manager =
    permissions.includes("member_manage") &&
    permissions.includes("service_account_manage");

  const { data: summary } = useQuery({
    queryKey: ["enterprise", "workspace-overview", workspaceName],
    queryFn: () => fetchWorkspaceOverview(workspaceName),
    enabled: Boolean(workspaceName),
  });
  const { data: projects } = useProjectsList(
    { workspaceName, page: 1, size: PROJECTS_SHOWN },
    { enabled: Boolean(workspaceName) },
  );
  // The same queries as access management, so either page finds the other's answer.
  const { data: members } = useQuery({
    queryKey: ["enterprise", "members", workspaceName],
    queryFn: () => fetchWorkspaceMembers(workspaceName),
    enabled: manager && Boolean(workspaceName),
  });
  const { data: serviceAccounts, isPending: serviceAccountsPending } = useQuery(
    {
      queryKey: ["enterprise", "service-accounts", workspaceName],
      queryFn: () => fetchServiceAccounts(workspaceName),
      enabled: manager && Boolean(workspaceName),
    },
  );
  const activeServiceAccounts = serviceAccounts?.filter(
    ({ status }) => status === "ACTIVE",
  ).length;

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
        {manager && (
          <NumberCard
            label={overview.serviceAccountCount}
            value={activeServiceAccounts ?? NOT_AVAILABLE}
          />
        )}
        <NumberCard
          label={usage.recentSpansCard}
          value={<RecentSpans workspace={workspaceName} />}
        />
        <NumberCard
          label={overview.createdAt}
          value={formatDate(summary?.createdAt)}
        />
      </div>

      {manager && serviceAccounts && members && (
        <ToDoSection
          workspaceName={workspaceName}
          serviceAccounts={serviceAccounts}
          members={members}
        />
      )}

      <div className="grid grid-cols-1 gap-3 lg:grid-cols-2">
        <ProjectsSection workspaceName={workspaceName} projects={projects} />
        {manager ? (
          <MembersSection
            workspaceName={workspaceName}
            members={members ?? undefined}
          />
        ) : (
          <MyRoleSection managers={summary?.managers} />
        )}
      </div>

      {manager && (
        <ServiceAccountsSection
          workspaceName={workspaceName}
          serviceAccounts={serviceAccounts ?? undefined}
          isPending={serviceAccountsPending}
        />
      )}

      {manager && (
        <RecentActivity
          workspaceName={workspaceName}
          link={
            <AccessLink workspaceName={workspaceName} tab="audit">
              {workspaceAudit.allActivity}
            </AccessLink>
          }
        />
      )}
    </div>
  );
};

export default WorkspaceOverviewPage;
