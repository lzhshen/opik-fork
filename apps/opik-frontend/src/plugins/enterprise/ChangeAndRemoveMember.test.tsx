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
  LIU_YANG,
  LI_NA,
  RD_MEMBERS,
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
const SUPPORT_AGENT = { id: "p-support-agent", name: "support-agent" };
const TMP_CHECK = { id: "p-tmp-check", name: "tmp-check" };

const ROLE_NAMES: Record<string, BuiltInRole> = {
  manage: "Manage",
  write: "Write",
  annotate: "Annotate",
  read: "Read",
};

type Member = (typeof RD_MEMBERS)[number];

/**
 * rd-agent-platform as the management service keeps it: who belongs with which role. Whoever is signed in sees the
 * workspace, their permissions and (as a manager) its members exactly as the current memberships say, so a change
 * made by 李娜 shows the next time anyone opens a page. `refuseWith` makes the next change or removal fail.
 */
const rdService = () => {
  const members: Member[] = RD_MEMBERS.map((member) => ({ ...member }));
  const changes: { account: string; roleId: string }[] = [];
  const removals: string[] = [];
  const state = {
    signedIn: LI_NA as { account: string },
    refuseWith: null as null | { status: number; code: string },
  };
  const roleOf = (account: string) =>
    members.find((member) => member.account === account)?.roleId;
  const membersPath = `/enterprise-api/workspaces/${RD}/members`;
  const memberRoutes = Object.fromEntries(
    RD_MEMBERS.flatMap(({ account }) => [
      [
        `${membersPath}/${account}/role`,
        (init: RequestInit | undefined) => {
          if (state.refuseWith) {
            return {
              status: state.refuseWith.status,
              body: { code: state.refuseWith.code, message: "refused" },
            };
          }
          const { roleId } = JSON.parse(String(init?.body)) as {
            roleId: string;
          };
          changes.push({ account, roleId });
          const member = members.find((m) => m.account === account)!;
          member.roleId = roleId;
          member.roleName = ROLE_NAMES[roleId];
          return { status: 200, body: member };
        },
      ],
      [
        `${membersPath}/${account}`,
        (init: RequestInit | undefined) => {
          if (init?.method !== "DELETE") return { status: 405 };
          if (state.refuseWith) {
            return {
              status: state.refuseWith.status,
              body: { code: state.refuseWith.code, message: "refused" },
            };
          }
          removals.push(account);
          members.splice(
            members.findIndex((m) => m.account === account),
            1,
          );
          return { status: 204 };
        },
      ],
    ]),
  );
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": () => ({ status: 200, body: state.signedIn }),
    "/enterprise-api/workspaces/mine": () =>
      roleOf(state.signedIn.account) ? myWorkspaces(RD) : myWorkspaces(),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]: () => {
      const roleId = roleOf(state.signedIn.account);
      return roleId ? myPermissions(ROLE_NAMES[roleId]) : { status: 403 };
    },
    [membersPath]: () =>
      roleOf(state.signedIn.account) === "manage"
        ? { status: 200, body: members }
        : { status: 403 },
    ...memberRoutes,
  });
  return { state, changes, removals, members };
};

let opikRequests: OpikRequest[] = [];
let created: { id: string; name: string }[] = [];
let restoreOpik: () => void;

/** What Opik's backend holds: support-agent and tmp-check, plus whatever gets created. */
const opikAnswers = (url: string, request: OpikRequest): unknown => {
  if (request.method === "post" && url.endsWith("/projects/")) {
    const { name } = request.data as { name: string };
    created.push({ id: `p-${name}`, name });
    return {};
  }
  const project = [SUPPORT_AGENT, TMP_CHECK, ...created].find(({ id }) =>
    url.endsWith(`/projects/${id}`),
  );
  if (project) return project;
  if (url.endsWith("/projects/stats")) return { content: [] };
  if (url.endsWith("/projects/")) {
    const content = [SUPPORT_AGENT, TMP_CHECK, ...created];
    return { content, total: content.length, page: 1, size: 10 };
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

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  created = [];
  restoreOpik = fakeOpikBackend(opikRequests, undefined, opikAnswers);
  useAppStore.getState().setActiveWorkspaceName("");
  useAppStore.getState().setActiveProjectId(null);
});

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

const memberNames = () =>
  screen
    .getAllByRole("row")
    .slice(1)
    .map((row) => row.querySelector("td span")?.textContent);

/** 李娜 opens rd-agent-platform's access management and waits for the three members. */
const liNaOpensAccess = async () => {
  await openInBrowser(`/${RD}/access`);
  await waitFor(() => expect(memberNames()).toHaveLength(3));
};

const projectMenu = async (project: { id: string; name: string }) => {
  const nav = await screen.findByRole("navigation", { name: "项目" });
  await waitFor(() =>
    expect(within(nav).getByText(project.name)).toBeInTheDocument(),
  );
  return within(nav)
    .getAllByRole("link")
    .map((link) => link.textContent)
    .slice(1);
};

describe("US-MEM-03 AC-1: changing a role changes the person's menu at once", () => {
  it("李娜 changes 刘洋 from 只读 to 标注; 刘洋's project menu is left with 首页、日志、标注队列", async () => {
    const service = rdService();
    await liNaOpensAccess();

    const role = within(memberRow("刘洋")).getByRole("combobox");
    expect(role).toHaveDisplayValue("只读");
    fireEvent.change(role, { target: { value: "annotate" } });

    expect(
      await screen.findByText("刘洋 的角色已改为：标注"),
    ).toBeInTheDocument();
    expect(service.changes).toEqual([
      { account: "liu.yang", roleId: "annotate" },
    ]);
    await waitFor(() =>
      expect(within(memberRow("刘洋")).getByRole("combobox")).toHaveDisplayValue(
        "标注",
      ),
    );

    closePage();
    service.state.signedIn = LIU_YANG;
    await openInBrowser(`/${RD}/projects/${SUPPORT_AGENT.id}/home`);

    expect(await projectMenu(SUPPORT_AGENT)).toEqual([
      "首页",
      "日志",
      "标注队列",
    ]);
  });
});

describe("US-MEM-03 AC-2: raising a role takes effect at once too", () => {
  it("李娜 changes 刘洋 from 只读 to 读写; 刘洋 sees 「Create project」 and creates a project", async () => {
    const service = rdService();
    await liNaOpensAccess();

    fireEvent.change(within(memberRow("刘洋")).getByRole("combobox"), {
      target: { value: "write" },
    });
    expect(
      await screen.findByText("刘洋 的角色已改为：读写"),
    ).toBeInTheDocument();

    closePage();
    service.state.signedIn = LIU_YANG;
    await openInBrowser(`/${RD}/projects`);
    fireEvent.click(
      await screen.findByRole("button", { name: "Create project" }),
    );
    fireEvent.change(await screen.findByPlaceholderText("Project name"), {
      target: { value: "liu-check" },
    });
    fireEvent.click(
      within(await screen.findByRole("dialog")).getByRole("button", {
        name: "Create project",
      }),
    );

    await waitFor(() =>
      expect(
        opikRequests.filter(({ method }) => method === "post"),
      ).toEqual([
        expect.objectContaining({
          url: "/v1/private/projects/",
          workspace: RD,
          data: expect.objectContaining({ name: "liu-check" }),
        }),
      ]),
    );
  });
});

describe("US-MEM-03 AC-3: nobody changes their own role", () => {
  it("李娜's own role select is disabled and says 不能修改自己的角色", async () => {
    rdService();
    await liNaOpensAccess();

    const own = within(memberRow("李娜")).getByRole("combobox");
    expect(own).toBeDisabled();
    expect(own).toHaveAttribute("title", "不能修改自己的角色");
    expect(own).toHaveDisplayValue("管理");
    expect(within(memberRow("王磊")).getByRole("combobox")).toBeEnabled();
  });
});

describe("US-MEM-03 AC-4: removing is confirmed first and takes access away at once", () => {
  it("李娜 removes 刘洋 after confirming; 刘洋 then lands on 你还没有加入任何工作区", async () => {
    const service = rdService();
    await liNaOpensAccess();

    fireEvent.click(
      within(memberRow("刘洋")).getByRole("button", { name: "移除 刘洋" }),
    );
    let dialog = await screen.findByRole("dialog", { name: "移出工作区" });
    expect(dialog).toHaveTextContent(
      "确定把 刘洋（liu.yang）移出 rd-agent-platform 吗？对方将立即失去访问权限，其创建的数据会保留。",
    );
    fireEvent.click(within(dialog).getByRole("button", { name: "取消" }));
    await waitFor(() =>
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
    );
    expect(service.removals).toEqual([]);

    fireEvent.click(
      within(memberRow("刘洋")).getByRole("button", { name: "移除 刘洋" }),
    );
    dialog = await screen.findByRole("dialog", { name: "移出工作区" });
    fireEvent.click(within(dialog).getByRole("button", { name: "移除" }));

    expect(await screen.findByText("已移除 刘洋")).toBeInTheDocument();
    expect(service.removals).toEqual(["liu.yang"]);
    await waitFor(() => expect(memberNames()).toEqual(["李娜", "王磊"]));
    expect(screen.getByRole("tab", { name: "成员 (2)" })).toBeInTheDocument();

    closePage();
    service.state.signedIn = LIU_YANG;
    await openInBrowser("/");

    await waitFor(() =>
      expect(window.location.pathname).toBe("/no-workspace"),
    );
    expect(
      await screen.findByRole("heading", { name: "你还没有加入任何工作区" }),
    ).toBeInTheDocument();
  });
});

describe("US-MEM-03 AC-6: nobody removes themselves", () => {
  it("李娜's own 「移除」 is disabled and says 不能移除自己", async () => {
    rdService();
    await liNaOpensAccess();

    const own = within(memberRow("李娜")).getByRole("button", {
      name: "移除 李娜",
    });
    expect(own).toBeDisabled();
    expect(own).toHaveAttribute("title", "不能移除自己");
    expect(
      within(memberRow("王磊")).getByRole("button", { name: "移除 王磊" }),
    ).toBeEnabled();
  });
});

describe("US-MEM-03 AC-5: what a removed person created is kept", () => {
  it("after 王磊 is removed, his project tmp-check is still in 李娜's project list", async () => {
    const service = rdService();
    await liNaOpensAccess();

    fireEvent.click(
      within(memberRow("王磊")).getByRole("button", { name: "移除 王磊" }),
    );
    fireEvent.click(
      within(
        await screen.findByRole("dialog", { name: "移出工作区" }),
      ).getByRole("button", { name: "移除" }),
    );
    expect(await screen.findByText("已移除 王磊")).toBeInTheDocument();
    expect(service.removals).toEqual(["wang.lei"]);

    closePage();
    await openInBrowser(`/${RD}/projects`);

    expect(await screen.findByText("tmp-check")).toBeInTheDocument();
    expect(
      opikRequests.filter(({ method }) => method && method !== "get"),
    ).toEqual([]);
  });
});

describe("US-MEM-03 AC-7: a workspace keeps at least one manager", () => {
  it("when the service refuses with LAST_MANAGER, 李娜 is told so and the role shown does not change", async () => {
    const service = rdService();
    service.members[1].roleId = "manage";
    service.members[1].roleName = "Manage";
    service.state.refuseWith = { status: 409, code: "LAST_MANAGER" };
    await liNaOpensAccess();

    const wangLei = within(memberRow("王磊")).getByRole("combobox");
    fireEvent.change(wangLei, { target: { value: "read" } });

    expect(
      await screen.findByText("工作区至少要保留一名管理者"),
    ).toBeInTheDocument();
    expect(wangLei).toHaveDisplayValue("管理");
    expect(service.changes).toEqual([]);
  });

  it("removing is refused the same way and the member stays listed", async () => {
    const service = rdService();
    service.state.refuseWith = { status: 409, code: "LAST_MANAGER" };
    await liNaOpensAccess();

    fireEvent.click(
      within(memberRow("王磊")).getByRole("button", { name: "移除 王磊" }),
    );
    fireEvent.click(
      within(
        await screen.findByRole("dialog", { name: "移出工作区" }),
      ).getByRole("button", { name: "移除" }),
    );

    expect(
      await screen.findByText("工作区至少要保留一名管理者"),
    ).toBeInTheDocument();
    expect(memberNames()).toEqual(["李娜", "王磊", "刘洋"]);
    expect(service.removals).toEqual([]);
  });
});

describe("US-MEM-03: changing roles and removing in English (rule 8)", () => {
  it("shows the role names, hints, dialog and toasts in English", async () => {
    switchTo("en");
    const service = rdService();
    await liNaOpensAccess();

    const own = within(memberRow("李娜")).getByRole("combobox", {
      name: "李娜's workspace role",
    });
    expect(own).toHaveAttribute("title", "You cannot change your own role");
    expect(
      within(own)
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["Manage", "Write", "Annotate", "Read"]);
    const ownRemove = within(memberRow("李娜")).getByRole("button", {
      name: "Remove 李娜",
    });
    expect(ownRemove).toHaveAttribute("title", "You cannot remove yourself");
    expect(ownRemove).toHaveTextContent("Remove");

    fireEvent.change(within(memberRow("刘洋")).getByRole("combobox"), {
      target: { value: "annotate" },
    });
    expect(await screen.findByText("刘洋 is now Annotate")).toBeInTheDocument();

    fireEvent.click(
      within(memberRow("刘洋")).getByRole("button", { name: "Remove 刘洋" }),
    );
    const dialog = await screen.findByRole("dialog", {
      name: "Remove from workspace",
    });
    expect(dialog).toHaveTextContent(
      "Remove 刘洋 (liu.yang) from rd-agent-platform? They lose access immediately. Data they created is kept.",
    );
    expect(within(dialog).getByRole("button", { name: "Cancel" })).toBeEnabled();
    fireEvent.click(within(dialog).getByRole("button", { name: "Remove" }));
    expect(await screen.findByText("Removed 刘洋")).toBeInTheDocument();
    expect(service.removals).toEqual(["liu.yang"]);

    service.state.refuseWith = { status: 409, code: "LAST_MANAGER" };
    fireEvent.change(within(memberRow("王磊")).getByRole("combobox"), {
      target: { value: "read" },
    });
    expect(
      await screen.findByText("A workspace must keep at least one manager"),
    ).toBeInTheDocument();
  });
});
