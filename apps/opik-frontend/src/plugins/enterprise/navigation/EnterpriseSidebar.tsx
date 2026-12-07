import React from "react";
import { Link, useRouterState } from "@tanstack/react-router";
import {
  ArrowLeft,
  Bell,
  Blocks,
  Bot,
  Brain,
  ChartLine,
  Database,
  FileTerminal,
  FlaskConical,
  GitBranch,
  House,
  LayoutGrid,
  ListChecks,
  Rows3,
  Settings2,
  Sparkles,
  UserPen,
  Users,
} from "lucide-react";

import useProjectById from "@/api/projects/useProjectById";
import { cn } from "@/lib/utils";
import { Separator } from "@/ui/separator";
import { useLocale, useMessages } from "../i18n";
import { usePrincipal } from "../principal";
import { MenuItem, projectMenu, roleBadge, workspaceMenu } from "./index";
import { useWorkspaceAccess } from "./WorkspaceAccessGate";

const ICONS: Record<string, React.ComponentType<{ className?: string }>> = {
  overview: LayoutGrid,
  projects: Bot,
  dashboards: ChartLine,
  configuration: Settings2,
  access: Users,
  home: House,
  logs: Rows3,
  prompts: FileTerminal,
  agentPlayground: GitBranch,
  playground: Blocks,
  optimizations: Sparkles,
  testSuites: ListChecks,
  datasets: Database,
  experiments: FlaskConical,
  annotationQueues: UserPen,
  onlineEvaluation: Brain,
  alerts: Bell,
};

// Opik's own side bar look (`SidebarMenuItem`), so the taken-over menu reads like the rest of Opik.
const linkClasses = (expanded: boolean) =>
  cn(
    "comet-body-s group relative flex items-center gap-2 rounded-md text-foreground hover:bg-primary-foreground data-[status=active]:bg-primary-100 data-[status=active]:text-primary",
    expanded ? "h-7 w-full px-2 py-1" : "size-6 justify-center",
  );

type Params = { workspaceName: string; projectId?: string };

const MenuLink: React.FC<{
  to: string;
  params: Params;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
  expanded: boolean;
}> = ({ to, params, label, icon: Icon, expanded }) => (
  <li className="flex">
    <Link
      to={to}
      params={params}
      className={linkClasses(expanded)}
      aria-label={expanded ? undefined : label}
      title={expanded ? undefined : label}
    >
      <Icon className="size-3.5 shrink-0 text-light-slate group-data-[status=active]:text-primary" />
      {expanded && <span className="grow truncate">{label}</span>}
    </Link>
  </li>
);

const Items: React.FC<{
  items: MenuItem[];
  params: Params;
  expanded: boolean;
}> = ({ items, params, expanded }) => (
  <ul className={cn("flex flex-col", !expanded && "gap-1")}>
    {items.map((item) => (
      <MenuLink
        key={item.id}
        to={item.path}
        params={params}
        label={item.label}
        icon={ICONS[item.id]}
        expanded={expanded}
      />
    ))}
  </ul>
);

const ProjectName: React.FC<{ projectId: string }> = ({ projectId }) => {
  const { data } = useProjectById({ projectId });
  return (
    <div className="comet-body-s-accented truncate text-foreground">
      {data?.name ?? ""}
    </div>
  );
};

/**
 * The left menu inside a workspace, taken over through the plugin manifest's `sidebar` (CAP-OPIK-FE, prototype
 * `vApp()`): the person's role above the workspace name, then the workspace's pages, or inside a project "back to
 * workspace" and Opik's project groups, each holding only what the role can open (US-NAV-01).
 */
const EnterpriseSidebar: React.FC<{ expanded: boolean }> = ({ expanded }) => {
  const { locale } = useLocale();
  const { navigation: words } = useMessages();
  const principal = usePrincipal();
  const { role, permissions } = useWorkspaceAccess();
  const segments = useRouterState({
    select: (state) => (state.resolvedLocation ?? state.location).pathname,
  }).split("/");
  const workspaceName = decodeURIComponent(segments[1] ?? "");
  const projectId =
    segments[2] === "projects" && segments[3]
      ? decodeURIComponent(segments[3])
      : null;
  const badge = roleBadge(
    role,
    principal?.platformRole === "PLATFORM_ADMIN",
    locale,
  );

  return (
    <>
      <div className="flex items-center gap-1.5 px-1 py-0.5" title={badge}>
        <span className="comet-body-xs-accented flex size-8 shrink-0 items-center justify-center rounded-md bg-muted text-muted-slate">
          {workspaceName.charAt(0).toUpperCase()}
        </span>
        {expanded && (
          <div className="flex min-w-0 flex-col">
            <span className="comet-body-xs-accented text-light-slate">
              {badge}
            </span>
            <span className="comet-body-s-accented truncate text-foreground">
              {workspaceName}
            </span>
          </div>
        )}
      </div>
      <Separator className={cn("my-2", !expanded && "mx-1 w-auto")} />
      {projectId === null ? (
        <nav
          aria-label={words.workspace}
          className="flex min-h-0 flex-1 flex-col overflow-auto"
        >
          <Items
            items={workspaceMenu(permissions, locale)}
            params={{ workspaceName }}
            expanded={expanded}
          />
        </nav>
      ) : (
        <nav
          aria-label={words.project}
          className="flex min-h-0 flex-1 flex-col overflow-auto"
        >
          <ul className="flex flex-col">
            <MenuLink
              to="/$workspaceName/projects"
              params={{ workspaceName }}
              label={words.backToWorkspace}
              icon={ArrowLeft}
              expanded={expanded}
            />
          </ul>
          {expanded && (
            <div className="px-2 py-2">
              <div className="comet-body-xs-accented text-light-slate">
                {words.project}
              </div>
              <ProjectName projectId={projectId} />
            </div>
          )}
          {projectMenu(permissions, locale).map((group) => (
            <section key={group.id} className={expanded ? "pb-3" : "pb-1"}>
              {group.label && expanded && (
                <h3 className="comet-body-xs-accented truncate px-2 py-1 text-light-slate">
                  {group.label}
                </h3>
              )}
              <Items
                items={group.items}
                params={{ workspaceName, projectId }}
                expanded={expanded}
              />
            </section>
          ))}
        </nav>
      )}
    </>
  );
};

export default EnterpriseSidebar;
