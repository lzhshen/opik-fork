import { Locale, formatRoleLabel, messagesOf } from "../i18n";

type Label = keyof ReturnType<typeof messagesOf>["navigation"];

/** A page in the left menu: the route it opens and the permission name it needs, none meaning "any member". */
type Page = { id: Label; segment: string; requires?: string };

type Guarded = Pick<Page, "segment" | "requires">;

type Group = { id: Label | "home"; label?: Label; pages: Page[] };

export type MenuItem = { id: string; label: string; path: string };

export type MenuGroup = { id: string; label?: string; items: MenuItem[] };

// rules.md §1 "菜单与权限的对应", in menu order. The guard below reads the same table, so a page is reachable from
// the address bar exactly when it is in the menu.
const WORKSPACE_PAGES: Page[] = [
  { id: "overview", segment: "overview" },
  { id: "projects", segment: "projects" },
  { id: "dashboards", segment: "dashboards", requires: "dashboard_view" },
  {
    id: "configuration",
    segment: "configuration",
    requires: "workspace_settings_configure",
  },
  { id: "access", segment: "access", requires: "member_manage" },
];

/** Opening Opik's annotator's view (`/$workspaceName/sme`) is annotating: it scores what the queue holds. */
export const ANNOTATOR_VIEW_PERMISSION = "trace_span_thread_annotate";

// Workspace addresses the menu never offers but a role may still be refused (US-NAV-02): the annotator's view is
// reached from the annotation queues, whose links to it are hidden from someone who cannot annotate.
const UNLISTED_WORKSPACE_PAGES: Guarded[] = [
  { segment: "sme", requires: ANNOTATOR_VIEW_PERMISSION },
];

// Opik's own project menu groups (`getMenuItems`), Home on its own above them.
const PROJECT_GROUPS: Group[] = [
  { id: "home", pages: [{ id: "home", segment: "home" }] },
  {
    id: "observability",
    label: "observability",
    pages: [
      { id: "logs", segment: "logs", requires: "project_data_view" },
      { id: "dashboards", segment: "dashboards", requires: "dashboard_view" },
    ],
  },
  {
    id: "development",
    label: "development",
    pages: [
      { id: "prompts", segment: "prompts", requires: "prompt_view" },
      {
        id: "agentPlayground",
        segment: "agent-playground",
        requires: "playground_use",
      },
      { id: "playground", segment: "playground", requires: "playground_use" },
      {
        id: "optimizations",
        segment: "optimizations",
        requires: "optimization_run_view",
      },
    ],
  },
  {
    id: "evaluation",
    label: "evaluation",
    pages: [
      { id: "testSuites", segment: "test-suites", requires: "dataset_view" },
      { id: "datasets", segment: "datasets", requires: "dataset_view" },
      {
        id: "experiments",
        segment: "experiments",
        requires: "experiment_view",
      },
      {
        id: "annotationQueues",
        segment: "annotation-queues",
        requires: "annotation_queue_view",
      },
    ],
  },
  {
    id: "production",
    label: "production",
    pages: [
      {
        id: "onlineEvaluation",
        segment: "online-evaluation",
        requires: "online_evaluation_rule_view",
      },
      { id: "alerts", segment: "alerts", requires: "alert_view" },
    ],
  },
];

const PROJECT_PAGES = PROJECT_GROUPS.flatMap((group) => group.pages);

const WORKSPACE_PREFIX = "/$workspaceName";
const PROJECT_PREFIX = "/$workspaceName/projects/$projectId";

const allowed = (page: Guarded, permissions: readonly string[]) =>
  !page.requires || permissions.includes(page.requires);

/** The workspace's own menu (prototype `wsNav()`): what this role can open, in menu order. */
export const workspaceMenu = (
  permissions: readonly string[],
  locale: Locale,
): MenuItem[] => {
  const words = messagesOf(locale).navigation;
  return WORKSPACE_PAGES.filter((page) => allowed(page, permissions)).map(
    (page) => ({
      id: page.id,
      label: words[page.id],
      path: `${WORKSPACE_PREFIX}/${page.segment}`,
    }),
  );
};

/** Inside a project (prototype `projNav()`): Opik's groups with only what this role can open; empty groups go. */
export const projectMenu = (
  permissions: readonly string[],
  locale: Locale,
): MenuGroup[] => {
  const words = messagesOf(locale).navigation;
  return PROJECT_GROUPS.map((group) => ({
    id: group.id,
    label: group.label && words[group.label],
    items: group.pages
      .filter((page) => allowed(page, permissions))
      .map((page) => ({
        id: page.id,
        label: words[page.id],
        path: `${PROJECT_PREFIX}/${page.segment}`,
      })),
  })).filter((group) => group.items.length > 0);
};

/** "工作区 · 只读" above the workspace name; a platform admin is shown as such rather than by the role they borrow. */
export const roleBadge = (
  role: string,
  platformAdmin: boolean,
  locale: Locale,
): string => {
  const words = messagesOf(locale).navigation;
  const who = platformAdmin
    ? words.platformAdmin
    : formatRoleLabel(role, locale);
  return `${words.workspace} · ${who}`;
};

/** Where a workspace address `/<workspace>/...` puts the person: inside a project, or on a workspace page. */
const pageOf = (segments: string[]): Guarded | undefined => {
  const [, , section, projectId, projectSection] = segments;
  if (section === "projects" && projectId) {
    return PROJECT_PAGES.find((page) => page.segment === projectSection);
  }
  return [...WORKSPACE_PAGES, ...UNLISTED_WORKSPACE_PAGES].find(
    (page) => page.segment === section,
  );
};

/**
 * US-NAV-01 AC-5: an address of a page the menu does not offer this role is not shown; the person is sent to the
 * workspace's overview instead; so is the annotator's view to someone who cannot annotate (US-NAV-02). Null when the
 * address may stay. Other addresses outside the menu's pages are left alone.
 */
export const deniedPageRedirect = (
  pathname: string,
  permissions: readonly string[],
): string | null => {
  const segments = pathname.split("/");
  const page = pageOf(segments);
  if (!page || allowed(page, permissions)) return null;
  return `/${segments[1]}/overview`;
};
