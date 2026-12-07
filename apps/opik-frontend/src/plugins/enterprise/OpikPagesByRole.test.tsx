import {
  act,
  cleanup,
  renderHook,
  screen,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { useLocale } from "./i18n";
import {
  BuiltInRole,
  CHEN_JING,
  LIU_YANG,
  WANG_LEI,
  fakeEnterpriseApi,
  myPermissions,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";

const SUPPORT_AGENT = { id: "p-support-agent", name: "support-agent" };
const ONLINE_ASSISTANT = { id: "p-online-assistant", name: "online-assistant" };
const CODE_REVIEW_BOT = { id: "p-code-review-bot", name: "code-review-bot" };
const PROJECTS = [SUPPORT_AGENT, ONLINE_ASSISTANT];

const PROMPT = {
  id: "pr-greeting",
  name: "greeting",
  template_structure: "text",
  version_count: 1,
  tags: [],
  created_at: "2026-11-20T09:00:00Z",
  last_updated_at: "2026-11-20T09:00:00Z",
};

const DATASET = {
  id: "d-faq",
  name: "faq-cases",
  type: "dataset",
  dataset_items_count: 3,
  tags: [],
  created_at: "2026-11-20T09:00:00Z",
  last_updated_at: "2026-11-20T09:00:00Z",
};

/** A queue with feedback definitions: the case where Opik's own "Annotate" button ignores the switches. */
const queueOf = (project: { id: string; name: string }) => ({
  id: `q-${project.name}`,
  project_id: project.id,
  project_name: project.name,
  name: "weekly-review",
  comments_enabled: true,
  feedback_definition_names: ["helpfulness"],
  scope: "trace",
  items_count: 2,
  created_at: "2026-11-20T09:00:00Z",
  created_by: "li.na",
  last_updated_at: "2026-11-20T09:00:00Z",
  last_updated_by: "li.na",
  last_scored_at: "2026-11-20T09:00:00Z",
});

const pageOf = (content: unknown[]) => ({
  content,
  total: content.length,
  page: 1,
  size: 10,
  sortable_by: [],
});

let created: { name: string; id: string }[] = [];

/** What Opik's backend holds for the pages under test; a created project joins the list it answers. */
const opikAnswers = (url: string): unknown => {
  const project = [...PROJECTS, ...created].find(({ id }) =>
    url.endsWith(`/projects/${id}`),
  );
  if (project) return project;
  if (url.includes("/annotation-queues/q-")) {
    const name = url.split("/annotation-queues/q-")[1];
    return queueOf(PROJECTS.find((p) => p.name === name) ?? SUPPORT_AGENT);
  }
  if (url.endsWith("/annotation-queues/")) {
    return pageOf([queueOf(SUPPORT_AGENT)]);
  }
  if (url.endsWith("/prompts")) return pageOf([PROMPT]);
  if (url.endsWith("/datasets")) return pageOf([DATASET]);
  if (url.endsWith("/projects/stats")) return { content: [] };
  if (url.endsWith("/projects/")) {
    return pageOf([CODE_REVIEW_BOT, ...created]);
  }
  return undefined;
};

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  created = [];
  restoreOpik = fakeOpikBackend(opikRequests, undefined, opikAnswers);
  useAppStore.getState().setActiveWorkspaceName("");
  useAppStore.getState().setActiveProjectId(null);
});

afterEach(() => {
  cleanup();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null, sidebarSections: [] });
  const { result } = renderHook(() => useLocale());
  if (result.current.locale !== "zh") act(() => result.current.toggleLocale());
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

/** Signs the person in as a member of one workspace, acting there with this role. */
const memberOf = (principal: object, workspace: string, role: BuiltInRole) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(workspace),
    [`/enterprise-api/workspaces/${workspace}/my-permissions`]:
      myPermissions(role),
  });

const projectPage = (workspace: string, project: { id: string }, page: string) =>
  `/${workspace}/projects/${project.id}/${page}`;

describe("US-NAV-02 AC-1: Opik's own pages show only the buttons the role can use", () => {
  it.each([
    ["王磊", RD, "Write", `/${RD}/projects`, "Projects", "code-review-bot", "Create project", true, WANG_LEI],
    ["刘洋", RD, "Read", `/${RD}/projects`, "Projects", "code-review-bot", "Create project", false, LIU_YANG],
    ["王磊", RD, "Write", projectPage(RD, SUPPORT_AGENT, "prompts"), "Prompt library", "greeting", "Prompt", true, WANG_LEI],
    ["刘洋", RD, "Read", projectPage(RD, SUPPORT_AGENT, "prompts"), "Prompt library", "greeting", "Prompt", false, LIU_YANG],
    ["刘洋", RD, "Read", projectPage(RD, SUPPORT_AGENT, "datasets"), "Datasets", "faq-cases", "Create dataset", false, LIU_YANG],
    ["刘洋", RD, "Read", projectPage(RD, SUPPORT_AGENT, "annotation-queues"), "Annotation queues", "weekly-review", "Create queue", false, LIU_YANG],
    ["陈静", CS, "Annotate", projectPage(CS, ONLINE_ASSISTANT, "annotation-queues"), "Annotation queues", "weekly-review", "Annotator's view", true, CHEN_JING],
    ["刘洋", RD, "Read", projectPage(RD, SUPPORT_AGENT, "annotation-queues"), "Annotation queues", "weekly-review", "Annotator's view", false, LIU_YANG],
    ["陈静", CS, "Annotate", `/${CS}/projects`, "Projects", "code-review-bot", "Create project", false, CHEN_JING],
  ] as const)(
    "%s (%s, %s) opens %s → %s listing %s, 「%s」 shown: %s",
    async (_, workspace, role, path, heading, listed, button, shown, principal) => {
      memberOf(principal, workspace, role as BuiltInRole);
      await openInBrowser(path);

      expect(
        await screen.findByRole("heading", { name: heading }),
      ).toBeInTheDocument();
      expect(await screen.findByText(listed)).toBeInTheDocument();
      if (shown) {
        expect(
          screen.getByRole("button", { name: button }),
        ).toBeInTheDocument();
      } else {
        expect(
          screen.queryByRole("button", { name: button }),
        ).not.toBeInTheDocument();
      }
    },
  );

  it.each([
    ["陈静", CS, "Annotate", true, ONLINE_ASSISTANT, CHEN_JING],
    ["刘洋", RD, "Read", false, SUPPORT_AGENT, LIU_YANG],
  ] as const)(
    "%s (%s, %s) on a queue with feedback definitions → 「Annotate」 shown: %s",
    async (_, workspace, role, shown, project, principal) => {
      memberOf(principal, workspace, role as BuiltInRole);
      await openInBrowser(
        projectPage(workspace, project, `annotation-queues/q-${project.name}`),
      );

      expect(
        await screen.findByRole("heading", { name: "weekly-review" }),
      ).toBeInTheDocument();
      if (shown) {
        expect(
          screen.getByRole("button", { name: "Annotate" }),
        ).toBeInTheDocument();
      } else {
        expect(
          screen.queryByRole("button", { name: "Annotate" }),
        ).not.toBeInTheDocument();
      }
    },
  );
});
