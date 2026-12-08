import {
  act,
  cleanup,
  fireEvent,
  renderHook,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { useLocale } from "./i18n";
import {
  LI_NA,
  ROLE_PERMISSIONS,
  ZHANG_WEI,
  fakeEnterpriseApi,
  myPermissions,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import { fakeOpikBackend, openInBrowser } from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const ROLES = "/enterprise-api/roles";

/** The 41 permission names in use, group by group in rules.md §1's order, as `GET /enterprise-api/roles` lists them. */
const CATALOG: [string, string][] = [
  ...[
    "project_data_view",
    "project_create",
    "project_delete",
    "trace_span_thread_log",
    "trace_span_thread_annotate",
    "trace_delete",
    "dashboard_view",
    "dashboard_create",
    "dashboard_edit",
    "dashboard_delete",
    "generative_ui_view",
    "generative_ui_create",
    "generative_ui_edit",
    "generative_ui_delete",
  ].map((name): [string, string] => [name, "OBSERVABILITY"]),
  ...[
    "prompt_view",
    "prompt_create",
    "prompt_edit",
    "prompt_delete",
    "playground_use",
    "optimization_run_view",
    "optimization_studio_use",
    "optimization_run_delete",
  ].map((name): [string, string] => [name, "DEVELOPMENT"]),
  ...[
    "dataset_view",
    "dataset_create",
    "dataset_edit",
    "dataset_delete",
    "experiment_view",
    "experiment_create",
    "annotation_queue_view",
    "annotation_queue_create",
    "annotation_queue_edit",
    "annotation_queue_delete",
    "annotation_queue_annotate",
  ].map((name): [string, string] => [name, "EVALUATION"]),
  ...[
    "online_evaluation_rule_view",
    "online_evaluation_rule_update",
    "alert_view",
    "alert_update",
  ].map((name): [string, string] => [name, "PRODUCTION"]),
  ...[
    "workspace_settings_configure",
    "ai_provider_update",
    "member_manage",
    "service_account_manage",
  ].map((name): [string, string] => [name, "WORKSPACE_MANAGEMENT"]),
];

const OWN = [
  "playground_use",
  "online_evaluation_rule_view",
  "alert_view",
  "member_manage",
  "service_account_manage",
];

const role = (
  id: string,
  name: keyof typeof ROLE_PERMISSIONS,
  memberCount: number,
  workspaceCount: number,
) => ({
  id,
  name,
  kind: "BUILT_IN",
  baseRole: null,
  memberCount,
  workspaceCount,
  permissions: CATALOG.map(([permission]) => permission).filter((permission) =>
    ROLE_PERMISSIONS[name].includes(permission),
  ),
});

/** `GET /enterprise-api/roles` for fixtures.md: Manage 3 / 3, Write 2 / 2, Annotate 1 / 1, Read 1 / 1. */
const ROLE_CATALOG = {
  roles: [
    role("manage", "Manage", 3, 3),
    role("write", "Write", 2, 2),
    role("annotate", "Annotate", 1, 1),
    role("read", "Read", 1, 1),
  ],
  permissions: CATALOG.map(([name, group]) => ({
    name,
    group,
    own: OWN.includes(name),
    managementOnly: group === "WORKSPACE_MANAGEMENT",
  })),
};

type CatalogRole = Omit<ReturnType<typeof role>, "name" | "kind" | "baseRole"> & {
  name: string;
  kind: string;
  baseRole: string | null;
  description: string | null;
};

type NewCustomRole = {
  name: string;
  description?: string;
  baseRole: string;
  added?: string[];
  removed?: string[];
};

const BUILT_IN_NAMES = [
  "Manage",
  "Write",
  "Annotate",
  "Read",
  "管理",
  "读写",
  "标注",
  "只读",
];

/**
 * The management service with 张伟 (platform admin) or 李娜 (rd-agent-platform's manager) signed in. A custom role
 * created through `POST /enterprise-api/roles` is listed from then on, as the service would; a name already taken
 * is refused with 409 `ROLE_NAME_TAKEN`.
 */
const managementService = (
  principal: typeof ZHANG_WEI | typeof LI_NA,
  customRoles: CatalogRole[] = [],
) => {
  const roles: CatalogRole[] = [
    ...ROLE_CATALOG.roles.map((builtIn) => ({ ...builtIn, description: null })),
    ...customRoles,
  ];
  return fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]:
      myPermissions("Manage"),
    [ROLES]: (init) => {
      if (principal.platformRole !== "PLATFORM_ADMIN") return { status: 403 };
      if (init?.method !== "POST") {
        return {
          status: 200,
          body: { roles, permissions: ROLE_CATALOG.permissions },
        };
      }
      const draft = JSON.parse(String(init.body)) as NewCustomRole;
      const name = draft.name.trim();
      if (
        BUILT_IN_NAMES.includes(name) ||
        roles.some((existing) => existing.name === name)
      ) {
        return { status: 409, body: { code: "ROLE_NAME_TAKEN" } };
      }
      const base = roles.find(({ id }) => id === draft.baseRole)!;
      const created: CatalogRole = {
        id: `custom-${roles.length}`,
        name,
        kind: "CUSTOM",
        baseRole: draft.baseRole,
        description: draft.description ?? "",
        memberCount: 0,
        workspaceCount: 0,
        permissions: CATALOG.map(([permission]) => permission).filter(
          (permission) =>
            (base.permissions.includes(permission) ||
              (draft.added ?? []).includes(permission)) &&
            !(draft.removed ?? []).includes(permission),
        ),
      };
      roles.push(created);
      return { status: 201, body: created };
    },
  });
};

const requested = (spy: ReturnType<typeof fakeEnterpriseApi>, path: string) =>
  spy.mock.calls.filter(
    ([input]) => new URL(String(input), "http://localhost").pathname === path,
  );

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

const rolesTable = async (name = "角色") =>
  within(await screen.findByRole("table", { name }));

const rowOf = async (label: string, name?: string) =>
  (await rolesTable(name)).getByText(label).closest("tr") as HTMLElement;

const cellsOf = (row: HTMLElement) =>
  within(row)
    .getAllByRole("cell")
    .map((cell) => cell.textContent);

let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  restoreOpik = fakeOpikBackend([]);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  switchTo("zh");
  restoreOpik();
  usePluginsStore.setState({
    UserMenu: null,
    SidebarWorkspaceSelector: null,
    sidebarSections: [],
  });
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

describe("US-ROLE-01 AC-1: the roles list", () => {
  it("张伟 opens 角色与权限 from the admin console menu and sees the four default roles with description, members and workspaces", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/overview");

    const menu = within(
      await screen.findByRole("navigation", { name: "管理后台" }),
    );
    expect(menu.getAllByRole("link").map((link) => link.textContent)).toEqual([
      "概览",
      "工作区",
      "用户",
      "角色与权限",
      "服务账号",
      "设置",
    ]);
    fireEvent.click(menu.getByRole("link", { name: "角色与权限" }));

    await waitFor(() => expect(window.location.pathname).toBe("/admin/roles"));
    expect(
      await screen.findByRole("heading", { name: "角色与权限", level: 1 }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "四个默认角色由系统内置，不可修改或删除。自定义角色以某个默认角色为基础增减权限，创建后各工作区的管理者都可以把它分配给成员。权限直接沿用 Opik 的权限名，共 41 项。",
      ),
    ).toBeInTheDocument();

    const table = await rolesTable();
    expect(
      table.getAllByRole("columnheader").map((header) => header.textContent),
    ).toEqual(["角色", "类型", "说明", "基于", "使用人数", "工作区数", "操作"]);
    expect(cellsOf(await rowOf("读写 Write"))).toEqual([
      "读写 Write",
      "默认",
      "可创建项目、上报 trace、运行实验。",
      "—",
      "2",
      "2",
      "复制",
    ]);
    expect(
      table
        .getAllByRole("row")
        .slice(1)
        .map((row) => cellsOf(row).slice(0, 2)),
    ).toEqual([
      ["管理 Manage", "默认"],
      ["读写 Write", "默认"],
      ["标注 Annotate", "默认"],
      ["只读 Read", "默认"],
    ]);
  });
});

describe("US-ROLE-01 AC-2: members and workspaces are counted by membership", () => {
  it.each([
    ["管理 Manage", "3", "3"],
    ["读写 Write", "2", "2"],
    ["标注 Annotate", "1", "1"],
    ["只读 Read", "1", "1"],
  ])(
    "the %s row shows %s members in %s workspaces",
    async (label, members, workspaces) => {
      managementService(ZHANG_WEI);
      await openInBrowser("/admin/roles");

      const cells = cellsOf(await rowOf(label));
      expect(cells[4]).toBe(members);
      expect(cells[5]).toBe(workspaces);
    },
  );
});

const matrix = async (name = "权限对照表") =>
  within(await screen.findByRole("table", { name }));

/** The matrix row of one permission name: its label, then ✓ or — for each role in the header's order. */
const matrixRowOf = async (permission: string, name?: string) =>
  cellsOf(
    (await matrix(name))
      .getByText(new RegExp(`^${permission}( \\*)?$`))
      .closest("tr") as HTMLElement,
  );

describe("US-ROLE-01 AC-3: the permission matrix follows rule 1", () => {
  it("lists 41 names in five groups, each with its display name and permission name, and counts 41 / 37 / 4 / 10", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/roles");

    expect(
      await screen.findByRole("heading", { name: "权限对照表", level: 2 }),
    ).toBeInTheDocument();
    const table = await matrix();
    expect(
      table.getAllByRole("columnheader").map((header) => header.textContent),
    ).toEqual(["权限", "管理", "读写", "标注", "只读"]);
    expect(
      cellsOf(table.getByText("项数").closest("tr") as HTMLElement),
    ).toEqual(["项数", "41", "37", "4", "10"]);
    expect(
      table.getAllByRole("rowheader").map((header) => header.textContent),
    ).toEqual(["可观测", "开发", "评测", "生产", "工作区管理"]);
    const permissionRows = table
      .getAllByRole("row")
      .filter((row) => within(row).queryAllByText(/^[a-z_]+( \*)?$/).length);
    expect(permissionRows).toHaveLength(41);

    expect(await matrixRowOf("project_create")).toEqual([
      "创建项目 project_create",
      "✓",
      "✓",
      "—",
      "—",
    ]);
    expect(await matrixRowOf("member_manage")).toEqual([
      "管理成员与角色 member_manage *",
      "✓",
      "—",
      "—",
      "—",
    ]);
    expect(await matrixRowOf("trace_span_thread_annotate")).toEqual([
      "打分和评论 trace_span_thread_annotate",
      "✓",
      "✓",
      "✓",
      "—",
    ]);
    expect(await matrixRowOf("alert_view")).toEqual([
      "查看告警 alert_view *",
      "✓",
      "✓",
      "—",
      "✓",
    ]);
    expect(
      screen.getByText(
        "带 * 的权限名是管理服务自己补的，Opik 后端没有。读取 trace、span、会话没有单独的权限，是工作区成员就能读。「查看在线评测规则」「查看告警」只决定页面显不显示。",
      ),
    ).toBeInTheDocument();
  });

  it.each(Object.keys(ROLE_PERMISSIONS) as (keyof typeof ROLE_PERMISSIONS)[])(
    "every tick in the %s column matches rule 1",
    async (roleName) => {
      managementService(ZHANG_WEI);
      await openInBrowser("/admin/roles");

      const column = ["Manage", "Write", "Annotate", "Read"].indexOf(roleName);
      for (const [permission] of CATALOG) {
        expect((await matrixRowOf(permission))[column + 1]).toBe(
          ROLE_PERMISSIONS[roleName].includes(permission) ? "✓" : "—",
        );
      }
    },
  );
});

describe("US-ROLE-01 AC-4: default roles cannot be changed or deleted", () => {
  it.each(["管理 Manage", "读写 Write", "标注 Annotate", "只读 Read"])(
    "the %s row offers only 复制, no 编辑 and no 删除",
    async (label) => {
      managementService(ZHANG_WEI);
      await openInBrowser("/admin/roles");

      const row = within(await rowOf(label));
      expect(
        row.getAllByRole("button").map((button) => button.textContent),
      ).toEqual(["复制"]);
      expect(row.queryByRole("button", { name: "编辑" })).toBeNull();
      expect(row.queryByRole("button", { name: "删除" })).toBeNull();
    },
  );
});

describe("US-ROLE-01 AC-5: only platform admins can open it", () => {
  it("李娜 opening /admin/roles is sent back to her workspace, and the roles are never asked for", async () => {
    const fetchSpy = managementService(LI_NA);
    await openInBrowser("/admin/roles");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(screen.queryByRole("heading", { name: "角色与权限" })).toBeNull();
    expect(requested(fetchSpy, ROLES)).toHaveLength(0);
  });
});

describe("US-ROLE-01: the page in English (rule 8)", () => {
  it("shows the menu, title, intro, columns, roles, descriptions, groups, permission names and note in English", async () => {
    managementService(ZHANG_WEI);
    switchTo("en");
    await openInBrowser("/admin/roles");

    expect(
      await screen.findByRole("heading", {
        name: "Roles & permissions",
        level: 1,
      }),
    ).toBeInTheDocument();
    expect(
      within(
        screen.getByRole("navigation", { name: "Admin console" }),
      ).getByRole("link", { name: "Roles & permissions" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "The four default roles are built in and cannot be changed or deleted. A custom role starts from a default role with permissions added or removed, and can then be assigned by any workspace manager. Permissions use Opik's own permission names, 41 in total.",
      ),
    ).toBeInTheDocument();

    const table = await rolesTable("Roles");
    expect(
      table.getAllByRole("columnheader").map((header) => header.textContent),
    ).toEqual([
      "Role",
      "Type",
      "Description",
      "Based on",
      "Members",
      "Workspaces",
      "Actions",
    ]);
    expect(
      table
        .getAllByRole("row")
        .slice(1)
        .map((row) => cellsOf(row)),
    ).toEqual([
      [
        "Manage",
        "Default",
        "Full access. Manage members, settings and all resources.",
        "—",
        "3",
        "3",
        "Duplicate",
      ],
      [
        "Write",
        "Default",
        "Create projects, log traces, run experiments.",
        "—",
        "2",
        "2",
        "Duplicate",
      ],
      [
        "Annotate",
        "Default",
        "View data and add annotations / feedback.",
        "—",
        "1",
        "1",
        "Duplicate",
      ],
      [
        "Read",
        "Default",
        "View data, cannot make changes.",
        "—",
        "1",
        "1",
        "Duplicate",
      ],
    ]);

    expect(
      await screen.findByRole("heading", { name: "Permission matrix" }),
    ).toBeInTheDocument();
    const permissions = await matrix("Permission matrix");
    expect(
      permissions
        .getAllByRole("columnheader")
        .map((header) => header.textContent),
    ).toEqual(["Permission", "Manage", "Write", "Annotate", "Read"]);
    expect(
      permissions.getAllByRole("rowheader").map((header) => header.textContent),
    ).toEqual([
      "Observability",
      "Development",
      "Evaluation",
      "Production",
      "Workspace administration",
    ]);
    expect(
      cellsOf(permissions.getByText("Count").closest("tr") as HTMLElement),
    ).toEqual(["Count", "41", "37", "4", "10"]);
    expect((await matrixRowOf("project_create", "Permission matrix"))[0]).toBe(
      "Create projects project_create",
    );
    expect((await matrixRowOf("member_manage", "Permission matrix"))[0]).toBe(
      "Manage members and roles member_manage *",
    );
    for (const [permission] of CATALOG) {
      const label = (await matrixRowOf(permission, "Permission matrix"))[0];
      expect(label).toMatch(/^[\x20-\x7E]+$/);
      expect(label).not.toMatch(/^undefined/);
    }
    expect(
      screen.getByText(
        'Names marked * are added by the management service and do not exist in the Opik backend. Reading traces, spans and threads has no permission of its own: any workspace member can. "View online evaluation rules" and "View alerts" only control page visibility.',
      ),
    ).toBeInTheDocument();
  });
});

/** The body of every `POST /enterprise-api/roles` sent so far. */
const createRequests = (spy: ReturnType<typeof fakeEnterpriseApi>) =>
  requested(spy, ROLES)
    .filter(([, init]) => init?.method === "POST")
    .map(([, init]) => JSON.parse(String(init?.body)) as NewCustomRole);

const roleDialog = async () => within(await screen.findByRole("dialog"));

/** The 允许 checkbox of one permission in the dialog, found by its display name. */
const allow = (dialog: ReturnType<typeof within>, displayName: string) =>
  dialog.getByRole("checkbox", { name: displayName }) as HTMLInputElement;

/** The permission row of the dialog's table, found by its permission name. */
const dialogRowOf = (dialog: ReturnType<typeof within>, permission: string) =>
  dialog
    .getByText(new RegExp(`^${permission}( \\*)?$`))
    .closest("tr") as HTMLElement;

describe("US-ROLE-02 AC-1: creating a custom role", () => {
  it("张伟 creates 评测员 from 标注 with 查看数据集, 查看实验 and 查看提示词; it is saved, listed and shaded in the matrix", async () => {
    const fetchSpy = managementService(ZHANG_WEI);
    await openInBrowser("/admin/roles");

    fireEvent.click(
      await screen.findByRole("button", { name: "创建自定义角色" }),
    );
    const dialog = await roleDialog();
    expect(
      dialog.getByRole("heading", { name: "创建自定义角色" }),
    ).toBeInTheDocument();
    fireEvent.change(dialog.getByLabelText("角色名称"), {
      target: { value: "评测员" },
    });
    fireEvent.change(dialog.getByLabelText("基础角色"), {
      target: { value: "annotate" },
    });
    fireEvent.change(dialog.getByLabelText("说明"), {
      target: { value: "在标注的基础上，可查看数据集、实验和提示词。" },
    });
    fireEvent.click(allow(dialog, "查看数据集"));
    fireEvent.click(allow(dialog, "查看实验"));
    fireEvent.click(allow(dialog, "查看提示词"));
    fireEvent.click(dialog.getByRole("button", { name: "保存" }));

    expect(await screen.findByText("角色已保存")).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    expect(createRequests(fetchSpy)).toEqual([
      {
        name: "评测员",
        description: "在标注的基础上，可查看数据集、实验和提示词。",
        baseRole: "annotate",
        added: ["prompt_view", "dataset_view", "experiment_view"],
        removed: [],
      },
    ]);

    await waitFor(async () =>
      expect(cellsOf(await rowOf("评测员"))).toEqual([
        "评测员",
        "自定义",
        "在标注的基础上，可查看数据集、实验和提示词。",
        "标注",
        "0",
        "0",
        "复制",
      ]),
    );

    const table = await matrix();
    expect(
      table.getAllByRole("columnheader").map((header) => header.textContent),
    ).toEqual(["权限", "管理", "读写", "标注", "只读", "评测员"]);
    const evaluatorColumn = 5;
    const shaded = CATALOG.map(([permission]) => permission).filter(
      (permission) =>
        within(
          table
            .getByText(new RegExp(`^${permission}( \\*)?$`))
            .closest("tr") as HTMLElement,
        )
          .getAllByRole("cell")
          [evaluatorColumn].className.includes("bg-primary-100"),
    );
    expect(shaded).toEqual(["prompt_view", "dataset_view", "experiment_view"]);
    expect((await matrixRowOf("dataset_view"))[evaluatorColumn]).toBe("✓");
    expect(
      cellsOf(table.getByText("项数").closest("tr") as HTMLElement),
    ).toEqual(["项数", "41", "37", "4", "10", "7"]);
    expect(
      screen.getByText("浅紫色格子表示自定义角色与其基础角色不同的权限。"),
    ).toBeInTheDocument();
  });
});
