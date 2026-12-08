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
import { toast } from "@/ui/use-toast";
import { useLocale } from "./i18n";
import {
  ROLE_PERMISSIONS,
  ZHANG_WEI,
  fakeEnterpriseApi,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RISK = "risk-llm-eval";
const ROLES = "/enterprise-api/roles";
const FRAUD_EXPLAINER = { id: "p-fraud-explainer", name: "fraud-explainer" };
const EVALUATOR_ID = "c1";
const REVIEWER_ID = "c2";
const DESCRIPTION = "在标注的基础上，可查看数据集、实验和提示词。";

const SUN_HAO = {
  account: "sun.hao",
  name: "孙浩",
  department: "风控部",
  platformRole: "MEMBER",
};

const LIN_YUE = {
  account: "lin.yue",
  name: "林悦",
  department: "风控部",
  platformRole: "MEMBER",
};

/** The permission names this story touches, group by group in rules.md §1's order, plus one locked name. */
const CATALOG: [string, string][] = [
  ["project_data_view", "OBSERVABILITY"],
  ["trace_span_thread_annotate", "OBSERVABILITY"],
  ["dashboard_view", "OBSERVABILITY"],
  ["prompt_view", "DEVELOPMENT"],
  ["dataset_view", "EVALUATION"],
  ["experiment_view", "EVALUATION"],
  ["annotation_queue_view", "EVALUATION"],
  ["annotation_queue_annotate", "EVALUATION"],
  ["member_manage", "WORKSPACE_MANAGEMENT"],
];
const NAMES = CATALOG.map(([name]) => name);

type Role = {
  id: string;
  name: string;
  kind: string;
  baseRole: string | null;
  description: string | null;
  memberCount: number;
  workspaceCount: number;
  permissions: string[];
};

type Draft = {
  name: string;
  description: string;
  baseRole: string;
  added: string[];
  removed: string[];
};

const builtIn = (name: keyof typeof ROLE_PERMISSIONS): Role => ({
  id: name.toLowerCase(),
  name,
  kind: "BUILT_IN",
  baseRole: null,
  description: null,
  memberCount: 0,
  workspaceCount: 0,
  permissions: NAMES.filter((permission) =>
    ROLE_PERMISSIONS[name].includes(permission),
  ),
});

const BUILT_IN_NAMES = ["Manage", "Write", "Annotate", "Read"];
const BUILT_IN_ALIASES = [...BUILT_IN_NAMES, "管理", "读写", "标注", "只读"];

/**
 * The management service with 「评测员」 (Annotate plus 查看数据集、查看实验、查看提示词) and 「复核员」 (Read,
 * nobody holding it). 林悦 is in risk-llm-eval as 评测员 unless `linYueRole` says otherwise; 孙浩 manages it; 张伟 is
 * the platform admin. Saving or deleting a role is answered as the service would: what 林悦 may do follows the
 * saved role, a role in use cannot be deleted, a taken name is refused.
 */
const platform = (linYueRole = EVALUATOR_ID) => {
  const roles: Role[] = [
    ...(["Manage", "Write", "Annotate", "Read"] as const).map(builtIn),
    {
      id: EVALUATOR_ID,
      name: "评测员",
      kind: "CUSTOM",
      baseRole: "annotate",
      description: DESCRIPTION,
      memberCount: 0,
      workspaceCount: 0,
      permissions: NAMES.filter(
        (permission) =>
          ROLE_PERMISSIONS.Annotate.includes(permission) ||
          ["dataset_view", "experiment_view", "prompt_view"].includes(
            permission,
          ),
      ),
    },
    {
      id: REVIEWER_ID,
      name: "复核员",
      kind: "CUSTOM",
      baseRole: "read",
      description: "",
      memberCount: 0,
      workspaceCount: 0,
      permissions: NAMES.filter((permission) =>
        ROLE_PERMISSIONS.Read.includes(permission),
      ),
    },
  ];
  const state = {
    signedIn: ZHANG_WEI as { account: string; platformRole: string },
    linYueRole,
  };
  const revisions: { roleId: string; draft: Draft }[] = [];
  const deletions: string[] = [];
  const roleById = (id: string) => roles.find((role) => role.id === id);
  const counted = () =>
    roles.map((role) => ({
      ...role,
      memberCount: role.id === state.linYueRole ? 1 : 0,
      workspaceCount: role.id === state.linYueRole ? 1 : 0,
    }));
  const isAdmin = () => state.signedIn.platformRole === "PLATFORM_ADMIN";
  const workspace = `/enterprise-api/workspaces/${RISK}`;
  const roleRoute = (id: string) => (init: RequestInit | undefined) => {
    if (!isAdmin()) return { status: 403 };
    const role = roleById(id);
    if (!role) return { status: 404, body: { code: "ROLE_NOT_FOUND" } };
    if (init?.method === "DELETE") {
      if (state.linYueRole === id) {
        return {
          status: 409,
          body: { code: "ROLE_IN_USE", memberCount: 1 },
        };
      }
      deletions.push(id);
      roles.splice(roles.indexOf(role), 1);
      return { status: 204 };
    }
    const draft = JSON.parse(String(init?.body)) as Draft;
    revisions.push({ roleId: id, draft });
    if (
      BUILT_IN_ALIASES.includes(draft.name) ||
      roles.some((other) => other.name === draft.name && other.id !== id)
    ) {
      return { status: 409, body: { code: "ROLE_NAME_TAKEN" } };
    }
    const base = roleById(draft.baseRole)!;
    Object.assign(role, {
      name: draft.name,
      description: draft.description,
      baseRole: draft.baseRole,
      permissions: NAMES.filter(
        (permission) =>
          (base.permissions.includes(permission) ||
            draft.added.includes(permission)) &&
          !draft.removed.includes(permission),
      ),
    });
    return { status: 200, body: counted().find((each) => each.id === id) };
  };
  const members = () => [
    {
      account: "sun.hao",
      name: "孙浩",
      department: "风控部",
      roleId: "manage",
      roleName: "Manage",
      joinedAt: "2026-11-20T09:00:00Z",
      neverSignedIn: false,
    },
    {
      account: "lin.yue",
      name: "林悦",
      department: "风控部",
      roleId: state.linYueRole,
      roleName: roleById(state.linYueRole)!.name,
      joinedAt: "2026-11-21T09:00:00Z",
      neverSignedIn: false,
    },
  ];
  const accessOf = (account: string) => {
    if (account === "sun.hao") return roleById("manage")!;
    if (account === "lin.yue") return roleById(state.linYueRole)!;
    return null;
  };
  const fetchSpy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": () => ({ status: 200, body: state.signedIn }),
    "/enterprise-api/workspaces/mine": myWorkspaces(RISK),
    [ROLES]: () =>
      isAdmin()
        ? {
            status: 200,
            body: {
              roles: counted(),
              permissions: CATALOG.map(([name, group]) => ({
                name,
                group,
                own: false,
                managementOnly: group === "WORKSPACE_MANAGEMENT",
              })),
            },
          }
        : { status: 403 },
    [`${ROLES}/${EVALUATOR_ID}`]: roleRoute(EVALUATOR_ID),
    [`${ROLES}/${REVIEWER_ID}`]: roleRoute(REVIEWER_ID),
    [`${workspace}/my-permissions`]: () => {
      const role = accessOf(state.signedIn.account);
      if (!role) return { status: 403 };
      return {
        status: 200,
        body: {
          roleId: role.id,
          role: role.name,
          roleDescription: role.kind === "CUSTOM" ? role.description : null,
          permissions:
            role.id === "manage"
              ? [...ROLE_PERMISSIONS.Manage].sort()
              : [...role.permissions].sort(),
        },
      };
    },
    [`${workspace}/summary`]: () => ({
      status: 200,
      body: {
        name: RISK,
        createdAt: "2026-11-20T09:00:00Z",
        memberCount: 2,
        managers: [{ account: "sun.hao", name: "孙浩", department: "风控部" }],
      },
    }),
    [`${workspace}/roles`]: () =>
      state.signedIn.account === "sun.hao"
        ? {
            status: 200,
            body: roles.map(({ id, name, kind, description }) => ({
              id,
              name,
              kind,
              description,
            })),
          }
        : { status: 403 },
    [`${workspace}/service-accounts`]: () => ({ status: 200, body: [] }),
    [`${workspace}/members`]: () => ({ status: 200, body: members() }),
  });
  return { state, roles, revisions, deletions, fetchSpy };
};

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

const opikAnswers = (url: string): unknown => {
  if (url.endsWith(`/projects/${FRAUD_EXPLAINER.id}`)) return FRAUD_EXPLAINER;
  if (url.endsWith("/projects/stats")) return { content: [] };
  if (url.endsWith("/projects/")) {
    return { content: [FRAUD_EXPLAINER], total: 1, page: 1, size: 10 };
  }
  return undefined;
};

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

/** Closes the page the way a person leaves the browser tab: Opik's toasts and stores start over. */
const closePage = () => {
  cleanup();
  toast({}).dismiss();
  usePluginsStore.setState({
    UserMenu: null,
    SidebarWorkspaceSelector: null,
    sidebarSections: [],
  });
  useAppStore.getState().setActiveWorkspaceName("");
  useAppStore.getState().setActiveProjectId(null);
  window.history.replaceState(null, "", "/");
};

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests, undefined, opikAnswers);
  useAppStore.getState().setActiveWorkspaceName("");
  useAppStore.getState().setActiveProjectId(null);
});

afterEach(() => {
  closePage();
  switchTo("zh");
  restoreOpik();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

/** The roles list row whose first cell names the role. */
const rowOf = async (label: string, table = "角色") =>
  within(await screen.findByRole("table", { name: table }))
    .getAllByRole("row")
    .find(
      (row) => within(row).queryAllByRole("cell")[0]?.textContent === label,
    ) as HTMLElement | undefined;

const click = async (role: string, button: string, table?: string) =>
  fireEvent.click(
    within((await rowOf(role, table))!).getByRole("button", { name: button }),
  );

const roleDialog = async () => within(await screen.findByRole("dialog"));

const allow = (dialog: ReturnType<typeof within>, displayName: string) =>
  dialog.getByRole("checkbox", { name: displayName }) as HTMLInputElement;

const IN_USE_WARNING =
  "有 1 名成员正在使用这个角色，保存后他们的权限立即变化。";

describe("US-ROLE-03 AC-1: editing warns when someone uses the role", () => {
  it("张伟 clicks 编辑 on 评测员: 编辑自定义角色 opens prefilled and warns that 1 member uses it", async () => {
    platform();
    await openInBrowser("/admin/roles");

    await click("评测员", "编辑");
    const dialog = await roleDialog();

    expect(
      dialog.getByRole("heading", { name: "编辑自定义角色" }),
    ).toBeInTheDocument();
    expect(dialog.getByText(IN_USE_WARNING)).toBeInTheDocument();
    expect(dialog.getByLabelText("角色名称")).toHaveValue("评测员");
    expect(dialog.getByLabelText("说明")).toHaveValue(DESCRIPTION);
    expect(dialog.getByLabelText("基础角色")).toHaveValue("annotate");
    expect(allow(dialog, "查看提示词").checked).toBe(true);
    expect(allow(dialog, "查看仪表盘").checked).toBe(false);
  });

  it("a role nobody uses opens without the warning, and switching its base role clears the changes", async () => {
    platform();
    await openInBrowser("/admin/roles");

    await click("评测员", "编辑");
    let dialog = await roleDialog();
    fireEvent.change(dialog.getByLabelText("基础角色"), {
      target: { value: "read" },
    });
    expect(allow(dialog, "查看仪表盘").checked).toBe(true);
    expect(dialog.queryByText("新增")).toBeNull();
    fireEvent.click(dialog.getByRole("button", { name: "取消" }));
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());

    await click("复核员", "编辑");
    dialog = await roleDialog();
    expect(
      dialog.getByRole("heading", { name: "编辑自定义角色" }),
    ).toBeInTheDocument();
    expect(dialog.queryByText(/名成员正在使用这个角色/)).toBeNull();
  });
});

const projectMenu = async () => {
  const nav = await screen.findByRole("navigation", {
    name: /^(项目|Project)$/,
  });
  await waitFor(() =>
    expect(within(nav).getByText(FRAUD_EXPLAINER.name)).toBeInTheDocument(),
  );
  return within(nav)
    .getAllByRole("link")
    .map((link) => link.textContent)
    .slice(1);
};

describe("US-ROLE-03 AC-2: saving changes the holders' permissions at once", () => {
  it.each([
    ["zh", "编辑", "查看提示词", "保存", "角色已保存", "提示词库"],
    ["en", "Edit", "View prompts", "Save", "Role saved", "Prompt library"],
  ])(
    "(%s) 张伟 unticks 查看提示词 and saves; after a refresh 林悦's project menu has no 提示词库",
    async (locale, edit, viewPrompts, save, saved, prompts) => {
      const service = platform();
      switchTo(locale as "zh" | "en");
      service.state.signedIn = LIN_YUE;
      await openInBrowser(`/${RISK}/projects/${FRAUD_EXPLAINER.id}/home`);
      expect(await projectMenu()).toContain(prompts);

      closePage();
      service.state.signedIn = ZHANG_WEI;
      await openInBrowser("/admin/roles");
      await click("评测员", edit, locale === "zh" ? "角色" : "Roles");
      const dialog = await roleDialog();
      fireEvent.click(allow(dialog, viewPrompts));
      fireEvent.click(dialog.getByRole("button", { name: save }));

      expect(await screen.findByText(saved)).toBeInTheDocument();
      await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
      expect(service.revisions).toEqual([
        {
          roleId: EVALUATOR_ID,
          draft: {
            name: "评测员",
            description: DESCRIPTION,
            baseRole: "annotate",
            added: ["dataset_view", "experiment_view"],
            removed: [],
          },
        },
      ]);

      closePage();
      service.state.signedIn = LIN_YUE;
      await openInBrowser(`/${RISK}/projects/${FRAUD_EXPLAINER.id}/home`);
      const menu = await projectMenu();
      expect(menu).not.toContain(prompts);
      expect(menu.length).toBeGreaterThan(0);
    },
  );
});
describe("US-ROLE-03: only custom roles can be edited or deleted", () => {
  it("default roles offer only 复制; custom roles offer 编辑, 复制 and 删除", async () => {
    platform();
    await openInBrowser("/admin/roles");

    for (const name of [
      "管理 Manage",
      "读写 Write",
      "标注 Annotate",
      "只读 Read",
    ]) {
      expect(
        within((await rowOf(name))!)
          .getAllByRole("button")
          .map((button) => button.textContent),
      ).toEqual(["复制"]);
    }
    expect(
      within((await rowOf("评测员"))!)
        .getAllByRole("button")
        .map((button) => button.textContent),
    ).toEqual(["编辑", "复制", "删除"]);
  });
});

const matrixHeaders = async () =>
  within(await screen.findByRole("table", { name: "权限对照表" }))
    .getAllByRole("columnheader")
    .map((header) => header.textContent);

describe("US-ROLE-03 AC-3: a role in use cannot be deleted", () => {
  it("张伟 clicks 删除 on 评测员: told 1 member uses it, no confirmation opens and the role stays", async () => {
    const service = platform();
    await openInBrowser("/admin/roles");

    await click("评测员", "删除");

    expect(
      await screen.findByText(
        "有 1 名成员正在使用这个角色，请先为他们更换角色",
      ),
    ).toBeInTheDocument();
    expect(screen.queryByRole("dialog")).toBeNull();
    expect(service.deletions).toEqual([]);
    expect(await rowOf("评测员")).toBeDefined();
    expect(await matrixHeaders()).toContain("评测员");
  });

  it("if someone was given the role meanwhile, the service's refusal says the same and the role stays", async () => {
    const service = platform("annotate");
    await openInBrowser("/admin/roles");
    await click("评测员", "删除");
    const dialog = await roleDialog();
    service.state.linYueRole = EVALUATOR_ID;

    fireEvent.click(dialog.getByRole("button", { name: "删除" }));

    expect(
      await screen.findByText(
        "有 1 名成员正在使用这个角色，请先为他们更换角色",
      ),
    ).toBeInTheDocument();
    expect(service.deletions).toEqual([]);
    expect(await rowOf("评测员")).toBeDefined();
  });
});

describe("US-ROLE-03 AC-4: a role nobody uses can be deleted", () => {
  it("once 林悦 is 标注, 张伟 deletes 评测员 after confirming; it leaves the list, the matrix and 孙浩's role selects", async () => {
    const service = platform("annotate");
    await openInBrowser("/admin/roles");

    await click("评测员", "删除");
    const dialog = await roleDialog();
    expect(
      dialog.getByRole("heading", { name: "删除自定义角色" }),
    ).toBeInTheDocument();
    expect(dialog.getByText("确定删除角色 评测员 吗？")).toBeInTheDocument();
    fireEvent.click(dialog.getByRole("button", { name: "删除" }));

    expect(await screen.findByText("角色已删除")).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    expect(service.deletions).toEqual([EVALUATOR_ID]);
    await waitFor(async () => expect(await rowOf("评测员")).toBeUndefined());
    expect(await matrixHeaders()).toEqual([
      "权限",
      "管理",
      "读写",
      "标注",
      "只读",
      "复核员",
    ]);

    closePage();
    service.state.signedIn = SUN_HAO;
    await openInBrowser(`/${RISK}/access`);
    const memberSelect = await waitFor(() => {
      const select = within(
        screen
          .getAllByRole("row")
          .find((row) => within(row).queryByText("林悦") !== null)!,
      ).getByRole("combobox");
      expect(select.querySelector("optgroup")).not.toBeNull();
      return select;
    });
    expect(memberSelect.textContent).not.toContain("评测员");
    fireEvent.click(screen.getByRole("button", { name: "添加成员" }));
    const addDialog = await roleDialog();
    expect(addDialog.getByLabelText("工作区角色").textContent).not.toContain(
      "评测员",
    );
  });

  it("取消 closes the confirmation and nothing is deleted", async () => {
    const service = platform("annotate");
    await openInBrowser("/admin/roles");
    await click("评测员", "删除");

    fireEvent.click((await roleDialog()).getByRole("button", { name: "取消" }));

    await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
    expect(service.deletions).toEqual([]);
    expect(await rowOf("评测员")).toBeDefined();
  });

  it("in English: the confirmation, the in-use notice and the toast", async () => {
    const service = platform();
    switchTo("en");
    await openInBrowser("/admin/roles");

    await click("评测员", "Delete", "Roles");
    expect(
      await screen.findByText("1 member(s) use this role. Reassign them first"),
    ).toBeInTheDocument();

    service.state.linYueRole = "annotate";
    closePage();
    await openInBrowser("/admin/roles");
    await click("评测员", "Delete", "Roles");
    const dialog = await roleDialog();
    expect(
      dialog.getByRole("heading", { name: "Delete custom role" }),
    ).toBeInTheDocument();
    expect(dialog.getByText("Delete the role 评测员?")).toBeInTheDocument();
    expect(dialog.getByRole("button", { name: "Cancel" })).toBeInTheDocument();
    fireEvent.click(dialog.getByRole("button", { name: "Delete" }));
    expect(await screen.findByText("Role deleted")).toBeInTheDocument();
  });
});

describe("US-ROLE-03 AC-5: renaming checks for a taken name too", () => {
  it.each(["只读", "Read", "复核员"])(
    "张伟 renames 评测员 to %s: told 已存在同名角色, the dialog stays open and the name is unchanged",
    async (taken) => {
      const service = platform();
      await openInBrowser("/admin/roles");
      await click("评测员", "编辑");
      const dialog = await roleDialog();

      fireEvent.change(dialog.getByLabelText("角色名称"), {
        target: { value: taken },
      });
      fireEvent.click(dialog.getByRole("button", { name: "保存" }));

      expect(await dialog.findByRole("alert")).toHaveTextContent(
        "已存在同名角色",
      );
      expect(screen.getByRole("dialog")).toBeInTheDocument();
      expect(service.revisions).toEqual([]);
      fireEvent.click(dialog.getByRole("button", { name: "取消" }));
      await waitFor(() => expect(screen.queryByRole("dialog")).toBeNull());
      expect(await rowOf("评测员")).toBeDefined();
    },
  );

  it("keeping its own name while changing the description is not a clash and saves", async () => {
    const service = platform();
    await openInBrowser("/admin/roles");
    await click("评测员", "编辑");
    const dialog = await roleDialog();

    fireEvent.change(dialog.getByLabelText("说明"), {
      target: { value: "可查看数据集、实验和提示词。" },
    });
    fireEvent.click(dialog.getByRole("button", { name: "保存" }));

    expect(await screen.findByText("角色已保存")).toBeInTheDocument();
    expect(service.revisions.map(({ draft }) => draft.name)).toEqual([
      "评测员",
    ]);
  });

  it("a 409 ROLE_NAME_TAKEN from the service says the same and the dialog stays open", async () => {
    const service = platform();
    await openInBrowser("/admin/roles");
    await click("评测员", "编辑");
    const dialog = await roleDialog();
    // Another admin created 质检员 after this page loaded: only the service knows.
    service.roles.push({ ...service.roles[5], id: "c3", name: "质检员" });

    fireEvent.change(dialog.getByLabelText("角色名称"), {
      target: { value: "质检员" },
    });
    fireEvent.click(dialog.getByRole("button", { name: "保存" }));

    expect(await dialog.findByRole("alert")).toHaveTextContent(
      "已存在同名角色",
    );
    expect(screen.getByRole("dialog")).toBeInTheDocument();
    expect(service.revisions.map(({ draft }) => draft.name)).toEqual([
      "质检员",
    ]);
    expect(service.roles.find(({ id }) => id === EVALUATOR_ID)?.name).toBe(
      "评测员",
    );
  });

  it("in English: Edit custom role, the in-use warning and the taken-name notice", async () => {
    platform();
    switchTo("en");
    await openInBrowser("/admin/roles");
    await click("评测员", "Edit", "Roles");
    const dialog = await roleDialog();

    expect(
      dialog.getByRole("heading", { name: "Edit custom role" }),
    ).toBeInTheDocument();
    expect(
      dialog.getByText(
        "1 member(s) use this role. Their permissions change as soon as you save.",
      ),
    ).toBeInTheDocument();
    fireEvent.change(dialog.getByLabelText("Role name"), {
      target: { value: "Read" },
    });
    fireEvent.click(dialog.getByRole("button", { name: "Save" }));
    expect(await dialog.findByRole("alert")).toHaveTextContent(
      "A role with this name already exists",
    );
  });
});
