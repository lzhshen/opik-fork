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
  BuiltInRole,
  ROLE_PERMISSIONS,
  fakeEnterpriseApi,
  myWorkspaces,
  searchDirectory,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RISK = "risk-llm-eval";
const FRAUD_EXPLAINER = { id: "p-fraud-explainer", name: "fraud-explainer" };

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

const EVALUATOR_DESCRIPTION = "在标注的基础上，可查看数据集、实验和提示词。";

/** 「评测员」: Annotate plus 查看数据集、查看实验、查看提示词 (fixtures.md, prototype seed `c1`). */
const EVALUATOR = {
  id: "c1",
  name: "评测员",
  kind: "CUSTOM",
  description: EVALUATOR_DESCRIPTION,
  permissions: [
    ...ROLE_PERMISSIONS.Annotate,
    "dataset_view",
    "experiment_view",
    "prompt_view",
  ].sort(),
};

/** What `GET /enterprise-api/workspaces/{name}/roles` answers a manager: the four defaults, then 「评测员」. */
const ASSIGNABLE_ROLES = [
  ...(["Manage", "Write", "Annotate", "Read"] as BuiltInRole[]).map((name) => ({
    id: name.toLowerCase(),
    name,
    kind: "BUILT_IN",
    description: null,
  })),
  {
    id: EVALUATOR.id,
    name: EVALUATOR.name,
    kind: EVALUATOR.kind,
    description: EVALUATOR.description,
  },
];

const roleNamed = (roleId: string) =>
  ASSIGNABLE_ROLES.find(({ id }) => id === roleId)!.name;

/** What acting with a role means, as `getMyPermissions` answers it. */
const accessOf = (roleId: string) =>
  roleId === EVALUATOR.id
    ? {
        roleId,
        role: EVALUATOR.name,
        roleDescription: EVALUATOR.description,
        permissions: EVALUATOR.permissions,
      }
    : {
        roleId,
        role: roleNamed(roleId),
        roleDescription: null,
        permissions: [
          ...ROLE_PERMISSIONS[roleNamed(roleId) as BuiltInRole],
        ].sort(),
      };

/**
 * risk-llm-eval as the management service keeps it: 孙浩 manages it, 林悦 is a member. Whoever is signed in sees
 * their own permissions and (as the manager) the members, the roles they may give and the service accounts; a change
 * or an addition made by 孙浩 shows the next time anyone opens a page.
 */
const riskService = (linYueRole = "annotate") => {
  const members = [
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
      roleId: linYueRole,
      roleName: roleNamed(linYueRole),
      joinedAt: "2026-11-21T09:00:00Z",
      neverSignedIn: false,
    },
  ];
  const changes: { account: string; roleId: string }[] = [];
  const additions: { accounts: string[]; roleId: string }[] = [];
  const state = { signedIn: SUN_HAO as { account: string } };
  const roleOf = (account: string) =>
    members.find((member) => member.account === account)?.roleId;
  const managing = () => roleOf(state.signedIn.account) === "manage";
  const path = `/enterprise-api/workspaces/${RISK}`;
  const fetchSpy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": () => ({ status: 200, body: state.signedIn }),
    "/enterprise-api/workspaces/mine": myWorkspaces(RISK),
    "/enterprise-api/directory/employees": searchDirectory,
    [`${path}/my-permissions`]: () => {
      const roleId = roleOf(state.signedIn.account);
      return roleId ? { status: 200, body: accessOf(roleId) } : { status: 403 };
    },
    [`${path}/summary`]: () => ({
      status: 200,
      body: {
        name: RISK,
        createdAt: "2026-11-20T09:00:00Z",
        memberCount: members.length,
        managers: [{ account: "sun.hao", name: "孙浩", department: "风控部" }],
      },
    }),
    [`${path}/roles`]: () =>
      managing() ? { status: 200, body: ASSIGNABLE_ROLES } : { status: 403 },
    [`${path}/service-accounts`]: () =>
      managing() ? { status: 200, body: [] } : { status: 403 },
    [`${path}/members`]: (init) => {
      if (!managing()) return { status: 403 };
      if (init?.method === "POST") {
        const { accounts, roleId } = JSON.parse(String(init.body)) as {
          accounts: string[];
          roleId: string;
        };
        additions.push({ accounts, roleId });
        return {
          status: 201,
          body: accounts.map((account) => ({
            account,
            roleId,
            roleName: roleNamed(roleId),
          })),
        };
      }
      return { status: 200, body: members };
    },
    [`${path}/members/lin.yue/role`]: (init) => {
      const { roleId } = JSON.parse(String(init?.body)) as { roleId: string };
      changes.push({ account: "lin.yue", roleId });
      const member = members.find(({ account }) => account === "lin.yue")!;
      member.roleId = roleId;
      member.roleName = roleNamed(roleId);
      return { status: 200, body: member };
    },
  });
  return { state, changes, additions, fetchSpy };
};

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

/** What Opik's backend holds in risk-llm-eval: the project fraud-explainer. */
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

const memberRow = (name: string) =>
  screen
    .getAllByRole("row")
    .slice(1)
    .find((row) => within(row).queryByText(name) !== null)!;

/** The options of a role select: the default ones, then each group's label with its options. */
const optionsOf = (select: HTMLElement) =>
  Array.from(select.children).map((child) =>
    child instanceof HTMLOptGroupElement
      ? {
          group: child.label,
          options: Array.from(child.children).map((o) => o.textContent),
        }
      : child.textContent,
  );

const sunHaoOpensAccess = async () => {
  await openInBrowser(`/${RISK}/access`);
  await waitFor(() =>
    expect(within(memberRow("林悦")).getByRole("combobox")).toBeEnabled(),
  );
  await waitFor(() =>
    expect(
      within(memberRow("林悦")).getByRole("combobox").querySelector("optgroup"),
    ).not.toBeNull(),
  );
};

const menu = async (name: string) =>
  within(await screen.findByRole("navigation", { name }))
    .getAllByRole("link")
    .map((link) => link.textContent);

describe("US-ROLE-04 AC-1: custom roles appear in the role selects", () => {
  it("a member's role select lists the four defaults, then 自定义角色 with 评测员; picking it gives 林悦 that role", async () => {
    const service = riskService();
    await sunHaoOpensAccess();

    const select = within(memberRow("林悦")).getByRole("combobox");
    expect(optionsOf(select)).toEqual([
      "管理",
      "读写",
      "标注",
      "只读",
      { group: "自定义角色", options: ["评测员"] },
    ]);

    fireEvent.change(select, { target: { value: EVALUATOR.id } });

    expect(
      await screen.findByText("林悦 的角色已改为：评测员"),
    ).toBeInTheDocument();
    expect(service.changes).toEqual([
      { account: "lin.yue", roleId: EVALUATOR.id },
    ]);
    await waitFor(() =>
      expect(
        within(memberRow("林悦")).getByRole("combobox"),
      ).toHaveDisplayValue("评测员"),
    );
  });

  it("the add-members dialog lists 评测员 the same way and describes it as typed once picked", async () => {
    const service = riskService();
    await sunHaoOpensAccess();

    fireEvent.click(screen.getByRole("button", { name: "添加成员" }));
    const dialog = await screen.findByRole("dialog");
    const role = within(dialog).getByLabelText("工作区角色");
    expect(optionsOf(role)).toEqual([
      "管理",
      "读写",
      "标注",
      "只读",
      { group: "自定义角色", options: ["评测员"] },
    ]);

    fireEvent.change(role, { target: { value: EVALUATOR.id } });
    expect(within(dialog).getByText(EVALUATOR_DESCRIPTION)).toBeInTheDocument();

    fireEvent.change(within(dialog).getByRole("textbox"), {
      target: { value: "何芳" },
    });
    fireEvent.click(await within(dialog).findByText("何芳"));
    fireEvent.click(
      within(dialog).getByRole("button", { name: "添加 1 名成员" }),
    );

    await waitFor(() =>
      expect(service.additions).toEqual([
        { accounts: ["he.fang"], roleId: EVALUATOR.id },
      ]),
    );
    expect(
      await screen.findByText("已添加 1 名成员，角色：评测员"),
    ).toBeInTheDocument();
  });

  it("in English the group is Custom roles while 评测员 and its description stay as typed", async () => {
    riskService();
    switchTo("en");
    await sunHaoOpensAccess();

    expect(optionsOf(within(memberRow("林悦")).getByRole("combobox"))).toEqual([
      "Manage",
      "Write",
      "Annotate",
      "Read",
      { group: "Custom roles", options: ["评测员"] },
    ]);

    fireEvent.click(screen.getByRole("button", { name: "Add members" }));
    const dialog = await screen.findByRole("dialog");
    const role = within(dialog).getByLabelText("Workspace role");
    fireEvent.change(role, { target: { value: EVALUATOR.id } });
    expect(within(dialog).getByText(EVALUATOR_DESCRIPTION)).toBeInTheDocument();
  });
});

describe("US-ROLE-04 AC-2: the member's menus follow the custom role", () => {
  it("after 孙浩 makes 林悦 评测员, her workspace menu is 概览、项目 and fraud-explainer's is 首页 … 标注队列", async () => {
    const service = riskService();
    await sunHaoOpensAccess();
    fireEvent.change(within(memberRow("林悦")).getByRole("combobox"), {
      target: { value: EVALUATOR.id },
    });
    expect(
      await screen.findByText("林悦 的角色已改为：评测员"),
    ).toBeInTheDocument();

    closePage();
    service.state.signedIn = LIN_YUE;
    await openInBrowser(`/${RISK}/overview`);
    expect(await menu("工作区")).toEqual(["概览", "项目"]);

    closePage();
    await openInBrowser(`/${RISK}/projects/${FRAUD_EXPLAINER.id}/home`);
    const nav = await screen.findByRole("navigation", { name: "项目" });
    await waitFor(() =>
      expect(within(nav).getByText(FRAUD_EXPLAINER.name)).toBeInTheDocument(),
    );
    expect(
      within(nav)
        .getAllByRole("link")
        .map((link) => link.textContent)
        .slice(1),
    ).toEqual([
      "首页",
      "日志",
      "提示词库",
      "测试集",
      "数据集",
      "实验",
      "标注队列",
    ]);
  });
});

describe("US-ROLE-04 AC-4: the overview shows the custom role's name and description", () => {
  it("林悦 sees 我的角色 评测员 with 在标注的基础上，可查看数据集、实验和提示词。", async () => {
    const service = riskService(EVALUATOR.id);
    service.state.signedIn = LIN_YUE;
    await openInBrowser(`/${RISK}/overview`);

    const section = await screen.findByRole("region", { name: "我的角色" });
    expect(await within(section).findByText("评测员")).toBeInTheDocument();
    expect(
      within(section).getByText(EVALUATOR_DESCRIPTION),
    ).toBeInTheDocument();
  });

  it("林悦 never asks for the roles a manager may give", async () => {
    const service = riskService(EVALUATOR.id);
    service.state.signedIn = LIN_YUE;
    await openInBrowser(`/${RISK}/overview`);
    await screen.findByRole("region", { name: "我的角色" });

    expect(
      service.fetchSpy.mock.calls.map(([input]) => String(input)),
    ).not.toContainEqual(expect.stringContaining(`/${RISK}/roles`));
  });
});

describe("US-ROLE-04 AC-5: service accounts cannot use a custom role", () => {
  it("the request dialog offers only 读写 and 只读, never 评测员", async () => {
    riskService();
    await openInBrowser(`/${RISK}/access?tab=serviceAccounts`);

    fireEvent.click(
      await screen.findByRole("button", { name: "申请服务账号" }),
    );
    const dialog = await screen.findByRole("dialog");
    const role = within(dialog).getByLabelText("角色");

    expect(optionsOf(role)).toEqual(["读写", "只读"]);
    expect(within(dialog).queryByText("评测员")).not.toBeInTheDocument();
  });
});
