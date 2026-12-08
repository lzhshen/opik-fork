import { vi } from "vitest";

/** A JSON `body`, or a `text` file (such as a CSV download) sent with its own headers. */
type Reply = {
  status: number;
  body?: unknown;
  text?: string;
  headers?: Record<string, string>;
};
type Route = (init: RequestInit | undefined, url: URL) => Reply;

/**
 * Stands in for the management service at the fetch boundary: each `/enterprise-api/...` path answers with the
 * given reply (a function is also handed the full URL, query included). Unknown paths answer 404. Returns the spy so tests can inspect what was sent.
 */
export const fakeEnterpriseApi = (routes: Record<string, Reply | Route>) => {
  const fetchSpy = vi.fn(
    async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = new URL(String(input), "http://localhost");
      const route = routes[url.pathname];
      const reply: Reply =
        typeof route === "function"
          ? route(init, url)
          : (route ?? { status: 404 });
      if (reply.text !== undefined) {
        return new Response(reply.text, {
          status: reply.status,
          headers: reply.headers,
        });
      }
      return new Response(
        reply.body === undefined ? null : JSON.stringify(reply.body),
        {
          status: reply.status,
          headers: { "Content-Type": "application/json" },
        },
      );
    },
  );
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
};

export const ADMIN = {
  account: "admin",
  name: "admin",
  department: "",
  platformRole: "PLATFORM_ADMIN",
};

export const LI_NA = {
  account: "li.na",
  name: "李娜",
  department: "研发 · Agent 组",
  platformRole: "MEMBER",
};

export const GAO_PENG = {
  account: "gao.peng",
  name: "高鹏",
  department: "研发 · Agent 组",
  platformRole: "MEMBER",
};

export const WANG_LEI = {
  account: "wang.lei",
  name: "王磊",
  department: "研发 · Agent 组",
  platformRole: "MEMBER",
};

export const ZHANG_WEI = {
  account: "zhang.wei",
  name: "张伟",
  department: "AI 平台部",
  platformRole: "PLATFORM_ADMIN",
};

export const ZHOU_TING = {
  account: "zhou.ting",
  name: "周婷",
  department: "客服部",
  platformRole: "MEMBER",
};

export const ZHAO_MIN = {
  account: "zhao.min",
  name: "赵敏",
  department: "研发 · 搜索组",
  platformRole: "MEMBER",
};

export const LIU_YANG = {
  account: "liu.yang",
  name: "刘洋",
  department: "产品部",
  platformRole: "MEMBER",
};

/** The `GET /enterprise-api/workspaces/mine` reply listing these workspaces, oldest first. */
export const myWorkspaces = (...names: string[]) => ({
  status: 200,
  body: names.map((name) => ({ name })),
});

/** The `GET /enterprise-api/workspaces/mine` reply listing these workspaces with the role held in each, oldest first. */
export const myWorkspacesWithRoles = (...entries: [string, string][]) => ({
  status: 200,
  body: entries.map(([name, role]) => ({ name, role })),
});

export const CHEN_JING = {
  account: "chen.jing",
  name: "陈静",
  department: "客服 · 质检组",
  platformRole: "MEMBER",
};

const READ = [
  "alert_view",
  "annotation_queue_view",
  "dashboard_view",
  "dataset_view",
  "experiment_view",
  "generative_ui_view",
  "online_evaluation_rule_view",
  "optimization_run_view",
  "project_data_view",
  "prompt_view",
];

const WRITE = [
  ...READ,
  "alert_update",
  "annotation_queue_annotate",
  "annotation_queue_create",
  "annotation_queue_delete",
  "annotation_queue_edit",
  "dashboard_create",
  "dashboard_delete",
  "dashboard_edit",
  "dataset_create",
  "dataset_delete",
  "dataset_edit",
  "experiment_create",
  "generative_ui_create",
  "generative_ui_delete",
  "generative_ui_edit",
  "online_evaluation_rule_update",
  "optimization_run_delete",
  "optimization_studio_use",
  "playground_use",
  "project_create",
  "project_delete",
  "prompt_create",
  "prompt_delete",
  "prompt_edit",
  "trace_delete",
  "trace_span_thread_annotate",
  "trace_span_thread_log",
];

/** What each built-in role grants (rules.md §1), as `getMyPermissions` answers it. */
export const ROLE_PERMISSIONS = {
  Manage: [
    ...WRITE,
    "ai_provider_update",
    "member_manage",
    "service_account_manage",
    "workspace_settings_configure",
  ],
  Write: WRITE,
  Annotate: [
    "annotation_queue_annotate",
    "annotation_queue_view",
    "project_data_view",
    "trace_span_thread_annotate",
  ],
  Read: READ,
};

export type BuiltInRole = keyof typeof ROLE_PERMISSIONS;

/** The `GET /enterprise-api/workspaces/{workspace}/my-permissions` reply for someone acting with this role. */
export const myPermissions = (role: BuiltInRole) => ({
  status: 200,
  body: {
    roleId: role.toLowerCase(),
    role,
    permissions: [...ROLE_PERMISSIONS[role]].sort(),
  },
});

/** rd-agent-platform's members as `GET /enterprise-api/workspaces/{name}/members` lists them (fixtures.md). */
export const RD_MEMBERS = [
  {
    account: "li.na",
    name: "李娜",
    department: "研发 · Agent 组",
    roleId: "manage",
    roleName: "Manage",
    joinedAt: "2026-11-03T09:00:00Z",
    neverSignedIn: false,
  },
  {
    account: "wang.lei",
    name: "王磊",
    department: "研发 · Agent 组",
    roleId: "write",
    roleName: "Write",
    joinedAt: "2026-11-05T10:30:00Z",
    neverSignedIn: false,
  },
  {
    account: "liu.yang",
    name: "刘洋",
    department: "产品部",
    roleId: "read",
    roleName: "Read",
    joinedAt: "2026-11-12T14:00:00Z",
    neverSignedIn: false,
  },
];

/** 徐丽: added to rd-agent-platform but never signed in (fixtures.md). */
export const XU_LI_MEMBER = {
  account: "xu.li",
  name: "徐丽",
  department: "数据科学部",
  roleId: "read",
  roleName: "Read",
  joinedAt: "2026-11-20T09:00:00Z",
  neverSignedIn: true,
};

/** rd-agent-platform's service accounts as `GET /enterprise-api/workspaces/{name}/service-accounts` lists them (fixtures.md). */
export const RD_SERVICE_ACCOUNTS = [
  {
    id: "sa-support-agent-prod",
    name: "support-agent-prod",
    workspaceName: "rd-agent-platform",
    roleId: "read",
    roleName: "Read",
    purpose: "客服 Agent 线上服务运行时读取提示词",
    keyCount: 1,
    lastUsedAt: "2026-12-02T12:01:00Z",
    status: "ACTIVE",
    requestedByAccount: "li.na",
    requestedByName: "李娜",
  },
  {
    id: "sa-ci-regression-eval",
    name: "ci-regression-eval",
    workspaceName: "rd-agent-platform",
    roleId: "write",
    roleName: "Write",
    purpose: "CI 流水线跑回归评测，写入实验结果",
    keyCount: 2,
    lastUsedAt: "2026-12-01T12:40:00Z",
    status: "ACTIVE",
    requestedByAccount: "li.na",
    requestedByName: "李娜",
  },
  {
    id: "sa-rag-search-prompts",
    name: "rag-search-prompts",
    workspaceName: "rd-agent-platform",
    roleId: "read",
    roleName: "Read",
    purpose: "搜索服务运行时从提示词库读取提示词",
    keyCount: 0,
    lastUsedAt: null,
    status: "PENDING_APPROVAL",
    requestedByAccount: "li.na",
    requestedByName: "李娜",
  },
];

const employee = (
  account: string,
  name: string,
  department: string,
  platformAdmin = false,
  neverSignedIn = false,
) => ({ account, name, department, platformAdmin, neverSignedIn });

/** The employee directory as `GET /enterprise-api/directory/employees` describes it (fixtures.md, 替身样例). */
export const DIRECTORY = [
  employee("zhang.wei", "张伟", "AI 平台部", true),
  employee("li.na", "李娜", "研发 · Agent 组"),
  employee("wang.lei", "王磊", "研发 · Agent 组"),
  employee("liu.yang", "刘洋", "产品部"),
  employee("zhou.ting", "周婷", "客服部"),
  employee("xu.li", "徐丽", "数据科学部", false, true),
  employee("he.fang", "何芳", "测试部", false, true),
  employee("gao.peng", "高鹏", "研发 · Agent 组", false, true),
  employee("ma.chao", "马超", "运营部", false, true),
];

/** Answers a directory search the way the management service does: by name, account or department. */
export const searchDirectory = (_init: RequestInit | undefined, url: URL) => {
  const needle = (url.searchParams.get("q") ?? "").trim().toLowerCase();
  return {
    status: 200,
    body: needle
      ? DIRECTORY.filter(({ account, name, department }) =>
          `${account} ${name} ${department}`.toLowerCase().includes(needle),
        )
      : [],
  };
};
