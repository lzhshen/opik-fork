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
import { toast } from "@/ui/use-toast";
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

type CatalogRole = Omit<
  ReturnType<typeof role>,
  "name" | "kind" | "baseRole"
> & {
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

/** 评测员 (fixtures.md): 标注 plus 查看数据集, 查看实验 and 查看提示词, nobody holding it yet. */
const EVALUATOR_ROLE: CatalogRole = {
  id: "custom-evaluator",
  name: "评测员",
  kind: "CUSTOM",
  baseRole: "annotate",
  description: "在标注的基础上，可查看数据集、实验和提示词。",
  memberCount: 0,
  workspaceCount: 0,
  permissions: CATALOG.map(([permission]) => permission).filter(
    (permission) =>
      ROLE_PERMISSIONS.Annotate.includes(permission) ||
      ["dataset_view", "experiment_view", "prompt_view"].includes(permission),
  ),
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

/** The roles list row whose first cell names the role. */
const rowOf = async (label: string, name?: string) =>
  (await rolesTable(name))
    .getAllByRole("row")
    .find(
      (row) => within(row).queryAllByRole("cell")[0]?.textContent === label,
    ) as HTMLElement;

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
  // Opik's toasts live in a module-wide store; close the last one so the next page starts without it.
  toast({}).dismiss();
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

/** The 新增 / 移除 / 仅"管理"角色 marks of every permission row in the dialog, by permission name. */
const marksOf = (dialog: ReturnType<typeof within>, marks = ["新增", "移除"]) =>
  Object.fromEntries(
    CATALOG.map(([permission]) => [
      permission,
      marks.filter(
        (mark) =>
          within(dialogRowOf(dialog, permission)).queryByText(mark) !== null,
      ),
    ]).filter(([, found]) => found.length),
  );

/** The permission names ticked in the dialog. */
const tickedIn = (dialog: ReturnType<typeof within>) =>
  CATALOG.map(([permission]) => permission).filter(
    (permission) =>
      (
        within(dialogRowOf(dialog, permission)).getByRole(
          "checkbox",
        ) as HTMLInputElement
      ).checked,
  );

const openCreateDialog = async () => {
  fireEvent.click(
    await screen.findByRole("button", { name: "创建自定义角色" }),
  );
  return roleDialog();
};

describe("US-ROLE-02 AC-2: the dialog marks what differs from the base role", () => {
  it("based on 只读, ticking 打分和评论 shows 新增 and unticking 查看仪表盘 shows 移除; undoing them clears the marks", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/roles");
    const dialog = await openCreateDialog();
    fireEvent.change(dialog.getByLabelText("基础角色"), {
      target: { value: "read" },
    });
    expect(marksOf(dialog)).toEqual({});

    fireEvent.click(allow(dialog, "打分和评论"));
    fireEvent.click(allow(dialog, "查看仪表盘"));

    expect(marksOf(dialog)).toEqual({
      trace_span_thread_annotate: ["新增"],
      dashboard_view: ["移除"],
    });
    expect(allow(dialog, "打分和评论").checked).toBe(true);
    expect(allow(dialog, "查看仪表盘").checked).toBe(false);

    fireEvent.click(allow(dialog, "打分和评论"));
    fireEvent.click(allow(dialog, "查看仪表盘"));
    expect(marksOf(dialog)).toEqual({});
  });
});

describe("US-ROLE-02 AC-3: workspace management permissions cannot be ticked", () => {
  it.each([
    ["配置工作区", "workspace_settings_configure"],
    ["配置 AI 供应商", "ai_provider_update"],
    ["管理成员与角色", "member_manage"],
    ["管理服务账号", "service_account_manage"],
  ])(
    '%s is disabled, unticked and marked 仅"管理"角色 whatever the base role',
    async (displayName, permission) => {
      managementService(ZHANG_WEI);
      await openInBrowser("/admin/roles");
      const dialog = await openCreateDialog();

      for (const base of ["read", "annotate", "write"]) {
        fireEvent.change(dialog.getByLabelText("基础角色"), {
          target: { value: base },
        });
        const checkbox = allow(dialog, displayName);
        expect(checkbox).toBeDisabled();
        expect(checkbox.checked).toBe(false);
        expect(
          within(dialogRowOf(dialog, permission)).getByText('仅"管理"角色'),
        ).toBeInTheDocument();
      }
    },
  );

  it("only the four workspace management names are locked, and 基础角色 offers 读写, 标注 and 只读 only", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/roles");
    const dialog = await openCreateDialog();

    expect(Object.keys(marksOf(dialog, ['仅"管理"角色'])).sort()).toEqual(
      [
        "ai_provider_update",
        "member_manage",
        "service_account_manage",
        "workspace_settings_configure",
      ].sort(),
    );
    expect(
      within(dialog.getByLabelText("基础角色"))
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["读写", "标注", "只读"]);
  });
});

describe("US-ROLE-02 AC-4: a name that is empty or taken cannot be saved", () => {
  it.each([
    ["", "请输入角色名称"],
    ["   ", "请输入角色名称"],
    ["读写", "已存在同名角色"],
    ["Write", "已存在同名角色"],
  ])(
    "saving with name 「%s」 says %s, sends nothing and lists nothing new",
    async (name, notice) => {
      const fetchSpy = managementService(ZHANG_WEI);
      await openInBrowser("/admin/roles");
      const dialog = await openCreateDialog();

      fireEvent.change(dialog.getByLabelText("角色名称"), {
        target: { value: name },
      });
      fireEvent.click(dialog.getByRole("button", { name: "保存" }));

      expect(await dialog.findByRole("alert")).toHaveTextContent(notice);
      expect(screen.getByRole("dialog")).toBeInTheDocument();
      expect(screen.queryByText("角色已保存")).toBeNull();
      expect(createRequests(fetchSpy)).toEqual([]);
      fireEvent.click(dialog.getByRole("button", { name: "取消" }));
      await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
      expect((await rolesTable()).getAllByRole("row")).toHaveLength(5);
    },
  );

  it("an existing custom role's name is taken too, and a 409 from the service says the same", async () => {
    const fetchSpy = managementService(ZHANG_WEI, [EVALUATOR_ROLE]);
    await openInBrowser("/admin/roles");
    const dialog = await openCreateDialog();

    fireEvent.change(dialog.getByLabelText("角色名称"), {
      target: { value: "评测员" },
    });
    fireEvent.click(dialog.getByRole("button", { name: "保存" }));
    expect(await dialog.findByRole("alert")).toHaveTextContent(
      "已存在同名角色",
    );
    expect(createRequests(fetchSpy)).toEqual([]);

    // Another admin took the name meanwhile: the service refuses it and the page says so.
    fetchSpy.mockImplementationOnce(
      async () =>
        new Response(JSON.stringify({ code: "ROLE_NAME_TAKEN" }), {
          status: 409,
          headers: { "Content-Type": "application/json" },
        }),
    );
    fireEvent.change(dialog.getByLabelText("角色名称"), {
      target: { value: "复核员" },
    });
    fireEvent.click(dialog.getByRole("button", { name: "保存" }));
    await waitFor(() =>
      expect(dialog.getByRole("alert")).toHaveTextContent("已存在同名角色"),
    );
    expect(screen.queryByText("角色已保存")).toBeNull();
    fireEvent.click(dialog.getByRole("button", { name: "取消" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    expect((await rolesTable()).getAllByRole("row")).toHaveLength(6);
  });
});

describe("US-ROLE-02 AC-5: switching the base role clears the changes", () => {
  it("based on 只读 with 打分和评论 ticked, switching to 标注 drops every mark and ticks exactly 标注's four names", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/roles");
    const dialog = await openCreateDialog();
    fireEvent.change(dialog.getByLabelText("基础角色"), {
      target: { value: "read" },
    });
    fireEvent.click(allow(dialog, "打分和评论"));
    fireEvent.click(allow(dialog, "查看仪表盘"));
    fireEvent.click(allow(dialog, "创建项目"));
    expect(marksOf(dialog)).toEqual({
      project_create: ["新增"],
      trace_span_thread_annotate: ["新增"],
      dashboard_view: ["移除"],
    });

    fireEvent.change(dialog.getByLabelText("基础角色"), {
      target: { value: "annotate" },
    });

    expect(marksOf(dialog)).toEqual({});
    expect(tickedIn(dialog)).toEqual([
      "project_data_view",
      "trace_span_thread_annotate",
      "annotation_queue_view",
      "annotation_queue_annotate",
    ]);
  });
});

describe("US-ROLE-02 AC-6: duplicating a role", () => {
  it.each([
    ["只读 Read", "只读 副本", "只读", "Read", "read"],
    ["管理 Manage", "管理 副本", "读写", "Write", "write"],
    ["读写 Write", "读写 副本", "读写", "Write", "write"],
    ["标注 Annotate", "标注 副本", "标注", "Annotate", "annotate"],
  ] as const)(
    "复制 on the %s row opens the dialog named 「%s」 based on %s, with its default names ticked",
    async (row, name, baseLabel, baseRole, baseRoleId) => {
      const fetchSpy = managementService(ZHANG_WEI);
      await openInBrowser("/admin/roles");

      fireEvent.click(
        within(await rowOf(row)).getByRole("button", { name: "复制" }),
      );
      const dialog = await roleDialog();

      expect(dialog.getByLabelText("角色名称")).toHaveValue(name);
      const base = dialog.getByLabelText("基础角色") as HTMLSelectElement;
      expect(base.value).toBe(baseRoleId);
      expect(base.selectedOptions[0].textContent).toBe(baseLabel);
      expect(marksOf(dialog)).toEqual({});
      expect(tickedIn(dialog)).toEqual(
        CATALOG.map(([permission]) => permission).filter((permission) =>
          ROLE_PERMISSIONS[baseRole].includes(permission),
        ),
      );

      fireEvent.click(dialog.getByRole("button", { name: "保存" }));
      expect(await screen.findByText("角色已保存")).toBeInTheDocument();
      expect(createRequests(fetchSpy)).toEqual([
        expect.objectContaining({
          name,
          baseRole: baseRoleId,
          added: [],
          removed: [],
        }),
      ]);
    },
  );

  it("复制 on a custom role keeps its base role, changes and description, and saving creates the copy", async () => {
    const fetchSpy = managementService(ZHANG_WEI, [EVALUATOR_ROLE]);
    await openInBrowser("/admin/roles");

    fireEvent.click(
      within(await rowOf("评测员")).getByRole("button", { name: "复制" }),
    );
    const dialog = await roleDialog();

    expect(dialog.getByLabelText("角色名称")).toHaveValue("评测员 副本");
    expect(
      (dialog.getByLabelText("基础角色") as HTMLSelectElement)
        .selectedOptions[0].textContent,
    ).toBe("标注");
    expect(dialog.getByLabelText("说明")).toHaveValue(
      EVALUATOR_ROLE.description,
    );
    expect(marksOf(dialog)).toEqual({
      prompt_view: ["新增"],
      dataset_view: ["新增"],
      experiment_view: ["新增"],
    });

    fireEvent.click(dialog.getByRole("button", { name: "保存" }));
    expect(await screen.findByText("角色已保存")).toBeInTheDocument();
    expect(createRequests(fetchSpy)).toEqual([
      {
        name: "评测员 副本",
        description: EVALUATOR_ROLE.description,
        baseRole: "annotate",
        added: ["prompt_view", "dataset_view", "experiment_view"],
        removed: [],
      },
    ]);
  });
});

describe("US-ROLE-02: scope", () => {
  it("a custom role's row offers only 复制: editing and deleting arrive with US-ROLE-03", async () => {
    managementService(ZHANG_WEI, [EVALUATOR_ROLE]);
    await openInBrowser("/admin/roles");

    expect(
      within(await rowOf("评测员"))
        .getAllByRole("button")
        .map((button) => button.textContent),
    ).toEqual(["复制"]);
  });
});

describe("US-ROLE-02: in English (rule 8)", () => {
  it("shows the button, dialog, marks, notices, toast, legend and copy suffix in English, and the custom role's own words as typed", async () => {
    const fetchSpy = managementService(ZHANG_WEI, [EVALUATOR_ROLE]);
    switchTo("en");
    await openInBrowser("/admin/roles");

    fireEvent.click(
      await screen.findByRole("button", { name: "Create custom role" }),
    );
    let dialog = await roleDialog();
    expect(
      dialog.getByRole("heading", { name: "Create custom role" }),
    ).toBeInTheDocument();
    expect(dialog.getByLabelText("Role name")).toHaveAttribute(
      "placeholder",
      "e.g. Evaluator",
    );
    expect(dialog.getByLabelText("Description")).toBeInTheDocument();
    expect(
      within(dialog.getByLabelText("Base role"))
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["Write", "Annotate", "Read"]);
    expect(
      dialog.getAllByRole("columnheader").map((header) => header.textContent),
    ).toEqual(["Permission", "Allow"]);
    expect(Object.keys(marksOf(dialog, ["Manage role only"]))).toHaveLength(4);
    fireEvent.change(dialog.getByLabelText("Base role"), {
      target: { value: "read" },
    });
    fireEvent.click(allow(dialog, "Score and comment"));
    fireEvent.click(allow(dialog, "View dashboards"));
    expect(marksOf(dialog, ["Added", "Removed"])).toEqual({
      trace_span_thread_annotate: ["Added"],
      dashboard_view: ["Removed"],
    });

    fireEvent.click(dialog.getByRole("button", { name: "Save" }));
    expect(await dialog.findByRole("alert")).toHaveTextContent(
      "Enter a role name",
    );
    fireEvent.change(dialog.getByLabelText("Role name"), {
      target: { value: "Read" },
    });
    fireEvent.click(dialog.getByRole("button", { name: "Save" }));
    await waitFor(() =>
      expect(dialog.getByRole("alert")).toHaveTextContent(
        "A role with this name already exists",
      ),
    );
    fireEvent.change(dialog.getByLabelText("Role name"), {
      target: { value: "Reviewer" },
    });
    fireEvent.click(dialog.getByRole("button", { name: "Save" }));
    expect(await screen.findByText("Role saved")).toBeInTheDocument();
    expect(createRequests(fetchSpy)).toHaveLength(1);

    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    const evaluator = cellsOf(await rowOf("评测员", "Roles"));
    expect(evaluator.slice(0, 4)).toEqual([
      "评测员",
      "Custom",
      EVALUATOR_ROLE.description,
      "Annotate",
    ]);
    expect(
      screen.getByText(
        "Shaded cells are where a custom role differs from its base role.",
      ),
    ).toBeInTheDocument();

    for (const [row, name, base] of [
      ["Read", "Read copy", "Read"],
      ["Manage", "Manage copy", "Write"],
      ["评测员", "评测员 copy", "Annotate"],
    ]) {
      fireEvent.click(
        within(await rowOf(row, "Roles")).getByRole("button", {
          name: "Duplicate",
        }),
      );
      dialog = await roleDialog();
      expect(dialog.getByLabelText("Role name")).toHaveValue(name);
      expect(
        (dialog.getByLabelText("Base role") as HTMLSelectElement)
          .selectedOptions[0].textContent,
      ).toBe(base);
      fireEvent.click(dialog.getByRole("button", { name: "Cancel" }));
      await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    }
  });
});
