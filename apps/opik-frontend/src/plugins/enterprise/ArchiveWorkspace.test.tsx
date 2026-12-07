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
  LI_NA,
  ZHANG_WEI,
  ZHOU_TING,
  fakeEnterpriseApi,
  myPermissions,
  myWorkspaces,
  myWorkspacesWithRoles,
} from "./testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const RISK = "risk-llm-eval";

const PROJECTS = { [RD]: 3, [CS]: 2, [RISK]: 1 };

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests, () => 200, PROJECTS);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  // Opik's toasts live in a module-wide store; close the last one so the next page starts without it.
  toast({}).dismiss();
  restoreOpik();
  usePluginsStore.setState({ UserMenu: null, sidebarSections: [] });
  const { result } = renderHook(() => useLocale());
  if (result.current.locale !== "zh") act(() => result.current.toggleLocale());
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

type Workspace = {
  name: string;
  createdAt: string;
  archivedAt: string | null;
  managers: { account: string; name: string }[];
};

const ONLINE_ASSISTANT_FEEDBACK = {
  id: "sa-online-assistant-feedback",
  name: "online-assistant-feedback",
  workspaceName: CS,
  roleId: "write",
  roleName: "Write",
  purpose: "在线助手把用户的点赞 / 点踩回写为反馈分数",
  keyCount: 1,
  lastUsedAt: null,
  status: "ACTIVE",
  requestedByAccount: "zhou.ting",
  requestedByName: "周婷",
};

/**
 * 张伟 signed in to a management service holding fixtures.md's three workspaces (those named in `archived` archived on
 * 2026-12-02). Archiving and restoring change what it answers afterwards, and are refused the way the real one refuses
 * them. Returns what was posted.
 */
const zhangWeiWith = ({ archived = [] as string[] } = {}) => {
  const workspaces: Workspace[] = [
    [RD, "2026-11-03T09:00:00Z", "li.na", "李娜"],
    [CS, "2026-11-08T09:00:00Z", "zhou.ting", "周婷"],
    [RISK, "2026-11-20T09:00:00Z", "sun.hao", "孙浩"],
  ].map(([name, createdAt, account, managerName]) => ({
    name,
    createdAt,
    archivedAt: archived.includes(name) ? "2026-12-02T10:00:00Z" : null,
    managers: [{ account, name: managerName }],
  }));
  const posted: string[] = [];
  const statusOf = (workspace: Workspace) =>
    workspace.archivedAt ? "ARCHIVED" : "ACTIVE";
  const serviceAccountsOf = (workspace: Workspace) =>
    workspace.name === CS
      ? [
          {
            ...ONLINE_ASSISTANT_FEEDBACK,
            workspaceArchived: !!workspace.archivedAt,
          },
        ]
      : [];
  const summaryOf = (workspace: Workspace) => ({
    name: workspace.name,
    status: statusOf(workspace),
    managers: workspace.managers,
    memberCount: 3,
    serviceAccountCount: serviceAccountsOf(workspace).length,
    createdAt: workspace.createdAt,
    archivedAt: workspace.archivedAt,
  });
  const detailOf = (workspace: Workspace) => ({
    name: workspace.name,
    status: statusOf(workspace),
    createdAt: workspace.createdAt,
    archivedAt: workspace.archivedAt,
    memberCount: 0,
    serviceAccountCount: serviceAccountsOf(workspace).length,
    managers: [],
    members: [],
    serviceAccounts: serviceAccountsOf(workspace),
  });
  const conflict = (code: string) => ({ status: 409, body: { code } });
  /** Archived ones last, as the service lists them. */
  const listReply = () => ({
    status: 200,
    body: [
      ...workspaces.filter((w) => !w.archivedAt),
      ...workspaces.filter((w) => w.archivedAt),
    ].map(summaryOf),
  });
  const routes: Parameters<typeof fakeEnterpriseApi>[0] = {
    "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
    "/enterprise-api/workspaces/mine": () =>
      myWorkspaces(
        ...workspaces.filter((w) => !w.archivedAt).map(({ name }) => name),
      ),
    "/enterprise-api/workspaces": (init) => {
      if (init?.method === "POST") {
        const { name } = JSON.parse(String(init.body)) as { name: string };
        posted.push(`create ${name}`);
        return workspaces.some((w) => w.name === name)
          ? conflict("WORKSPACE_NAME_TAKEN")
          : { status: 201 };
      }
      return listReply();
    },
    "/enterprise-api/service-accounts": () => ({
      status: 200,
      body: workspaces.flatMap(serviceAccountsOf),
    }),
  };
  workspaces.forEach((workspace) => {
    const path = `/enterprise-api/workspaces/${workspace.name}`;
    routes[path] = () => ({ status: 200, body: detailOf(workspace) });
    routes[`${path}/archive`] = (init) => {
      if (init?.method !== "POST") return { status: 404 };
      posted.push(`archive ${workspace.name}`);
      if (workspace.archivedAt) return conflict("WORKSPACE_ARCHIVED");
      if (workspaces.filter((w) => !w.archivedAt).length < 2) {
        return conflict("LAST_ACTIVE_WORKSPACE");
      }
      workspace.archivedAt = "2026-12-02T10:00:00Z";
      return { status: 200, body: detailOf(workspace) };
    };
    routes[`${path}/restore`] = (init) => {
      if (init?.method !== "POST") return { status: 404 };
      posted.push(`restore ${workspace.name}`);
      if (!workspace.archivedAt) return conflict("WORKSPACE_NOT_ARCHIVED");
      workspace.archivedAt = null;
      return { status: 200, body: detailOf(workspace) };
    };
  });
  fakeEnterpriseApi(routes);
  /** Another platform admin archives these meanwhile; the page only learns of it from its next request. */
  const archiveElsewhere = (...names: string[]) =>
    workspaces
      .filter(({ name }) => names.includes(name))
      .forEach((workspace) => {
        workspace.archivedAt = "2026-12-02T10:00:00Z";
      });
  return { posted, archiveElsewhere };
};

/** The table row of this workspace, once the list has loaded. */
const rowOf = async (name: string) =>
  (await screen.findByText(name, { selector: "td *, td" })).closest(
    "tr",
  ) as HTMLElement;

const listedNames = () =>
  screen
    .getAllByRole("row")
    .slice(1)
    .map(
      (row) =>
        within(row).getAllByRole("cell")[0].querySelector("a")!.textContent,
    );

const switchToEnglish = async () => {
  fireEvent.keyDown(screen.getByRole("button", { name: "打开用户菜单" }), {
    key: "Enter",
  });
  fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));
};

describe("US-WS-04 AC-1: archiving first says what it does", () => {
  it("张伟 clicks 归档 on cs-chatbot, reads the consequences, confirms, and sees 工作区已归档", async () => {
    const { posted } = zhangWeiWith();
    await openInBrowser("/admin/workspaces");

    fireEvent.click(
      within(await rowOf(CS)).getByRole("button", { name: "归档" }),
    );

    const dialog = await screen.findByRole("dialog");
    expect(
      within(dialog).getByRole("heading", { name: "归档工作区" }),
    ).toBeInTheDocument();
    expect(dialog).toHaveTextContent(
      "归档后，成员无法再进入 cs-chatbot，它的服务账号 Key 立即停用。",
    );
    expect(dialog).toHaveTextContent(
      "项目、trace、数据集和实验都会保留，不会被删除。平台管理员可以随时恢复这个工作区。",
    );
    expect(posted).toEqual([]);

    fireEvent.click(within(dialog).getByRole("button", { name: "归档工作区" }));

    expect(await screen.findByText("工作区已归档")).toBeInTheDocument();
    expect(posted).toEqual([`archive ${CS}`]);
    await waitFor(() => expect(listedNames()).toEqual([RD, RISK, CS]));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
  });

  it("cancelling archives nothing", async () => {
    const { posted } = zhangWeiWith();
    await openInBrowser("/admin/workspaces");

    fireEvent.click(
      within(await rowOf(CS)).getByRole("button", { name: "归档" }),
    );
    fireEvent.click(
      within(await screen.findByRole("dialog")).getByRole("button", {
        name: "取消",
      }),
    );

    await waitFor(() =>
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
    );
    expect(posted).toEqual([]);
  });

  it("says the same in English", async () => {
    zhangWeiWith();
    await openInBrowser("/admin/workspaces");
    await rowOf(CS);
    await switchToEnglish();

    fireEvent.click(
      within(await rowOf(CS)).getByRole("button", { name: "Archive" }),
    );

    const dialog = await screen.findByRole("dialog");
    expect(
      within(dialog).getByRole("heading", { name: "Archive workspace" }),
    ).toBeInTheDocument();
    expect(dialog).toHaveTextContent(
      "After archiving, members can no longer enter cs-chatbot and its service account keys stop working immediately.",
    );
    expect(dialog).toHaveTextContent(
      "Projects, traces, datasets and experiments are kept, not deleted. A platform admin can restore the workspace at any time.",
    );
    fireEvent.click(
      within(dialog).getByRole("button", { name: "Archive workspace" }),
    );
    expect(await screen.findByText("Workspace archived")).toBeInTheDocument();
  });
});

describe("US-WS-04 AC-4: an archived workspace in the list and in its detail", () => {
  it("cs-chatbot comes last, marked 已归档, with — projects and only 恢复", async () => {
    zhangWeiWith({ archived: [CS] });
    await openInBrowser("/admin/workspaces");

    const cs = await rowOf(CS);
    await waitFor(() => expect(listedNames()).toEqual([RD, RISK, CS]));
    expect(within(cs).getByText("已归档")).toBeInTheDocument();
    expect(within(cs).getAllByRole("cell")[3]).toHaveTextContent("—");
    expect(
      within(cs)
        .getAllByRole("button")
        .map((button) => button.textContent),
    ).toEqual(["恢复"]);
    expect(
      within(await rowOf(RD))
        .getAllByRole("button")
        .map((button) => button.textContent),
    ).toEqual(["指定管理者", "归档"]);
    await waitFor(() =>
      expect(
        opikRequests.filter(({ url }) => url.includes("projects")).length,
      ).toBe(2),
    );
    expect(opikRequests.map(({ workspace }) => workspace)).not.toContain(CS);
  });

  it("its detail page says when it was archived and offers only 恢复工作区", async () => {
    zhangWeiWith({ archived: [CS] });
    await openInBrowser(`/admin/workspaces/${CS}`);

    expect(
      await screen.findByText(
        "该工作区已于 2026-12-02 归档。成员无法进入，服务账号 Key 已停用，数据仍然保留。",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "恢复工作区" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "归档" }),
    ).not.toBeInTheDocument();
  });

  it("a detail page in use offers 归档 and no archived notice", async () => {
    zhangWeiWith();
    await openInBrowser(`/admin/workspaces/${CS}`);

    expect(await screen.findByRole("button", { name: "归档" })).toBeEnabled();
    expect(screen.queryByText(/该工作区已于/)).not.toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "恢复工作区" }),
    ).not.toBeInTheDocument();
  });

  it("says the same in English", async () => {
    zhangWeiWith({ archived: [CS] });
    await openInBrowser(`/admin/workspaces/${CS}`);
    await screen.findByRole("button", { name: "恢复工作区" });
    await switchToEnglish();

    expect(
      await screen.findByText(
        "Archived on 2026-12-02. Members cannot enter, service account keys are disabled, and the data is kept.",
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Restore workspace" }),
    ).toBeInTheDocument();
  });
});

describe("US-WS-04 AC-5: restoring brings it back as it was", () => {
  it("张伟 clicks 恢复 in the list and sees 工作区已恢复; cs-chatbot is back in place", async () => {
    const { posted } = zhangWeiWith({ archived: [CS] });
    await openInBrowser("/admin/workspaces");

    fireEvent.click(
      within(await rowOf(CS)).getByRole("button", { name: "恢复" }),
    );

    expect(await screen.findByText("工作区已恢复")).toBeInTheDocument();
    expect(posted).toEqual([`restore ${CS}`]);
    await waitFor(() => expect(listedNames()).toEqual([RD, CS, RISK]));
    const cs = await rowOf(CS);
    expect(within(cs).queryByText("已归档")).not.toBeInTheDocument();
    await waitFor(() =>
      expect(within(cs).getAllByRole("cell")[3]).toHaveTextContent("2"),
    );
  });

  it("恢复工作区 on the detail page restores it and the notice goes away", async () => {
    const { posted } = zhangWeiWith({ archived: [CS] });
    await openInBrowser(`/admin/workspaces/${CS}`);

    fireEvent.click(await screen.findByRole("button", { name: "恢复工作区" }));

    expect(await screen.findByText("工作区已恢复")).toBeInTheDocument();
    expect(posted).toEqual([`restore ${CS}`]);
    expect(await screen.findByRole("button", { name: "归档" })).toBeEnabled();
    expect(screen.queryByText(/该工作区已于/)).not.toBeInTheDocument();
  });
});

describe("US-WS-04 AC-6: the last workspace in use cannot be archived", () => {
  it("with only rd-agent-platform in use, its 归档 is disabled in the list and on its detail page", async () => {
    zhangWeiWith({ archived: [CS, RISK] });
    await openInBrowser("/admin/workspaces");

    expect(
      within(await rowOf(RD)).getByRole("button", { name: "归档" }),
    ).toBeDisabled();

    cleanup();
    await openInBrowser(`/admin/workspaces/${RD}`);
    await screen.findByRole("heading", { name: RD });
    await waitFor(() =>
      expect(screen.getByRole("button", { name: "归档" })).toBeDisabled(),
    );
  });

  it("with two in use, 归档 stays available", async () => {
    zhangWeiWith({ archived: [RISK] });
    await openInBrowser("/admin/workspaces");

    expect(
      within(await rowOf(RD)).getByRole("button", { name: "归档" }),
    ).toBeEnabled();
  });

  it("when the service refuses because it became the last one in use, the dialog says so and nothing is archived", async () => {
    const { posted, archiveElsewhere } = zhangWeiWith();
    await openInBrowser("/admin/workspaces");
    fireEvent.click(
      within(await rowOf(CS)).getByRole("button", { name: "归档" }),
    );
    const dialog = await screen.findByRole("dialog");
    // Meanwhile another platform admin archived the other two.
    archiveElsewhere(RD, RISK);

    fireEvent.click(within(dialog).getByRole("button", { name: "归档工作区" }));

    expect(
      await within(dialog).findByText("至少要保留一个未归档的工作区"),
    ).toBeInTheDocument();
    expect(posted).toEqual([`archive ${CS}`]);
    expect(screen.queryByText("工作区已归档")).not.toBeInTheDocument();
  });
});

describe("US-WS-04 AC-3: an archived workspace's service accounts", () => {
  const cellsOf = async (name: string) =>
    within(await rowOf(name))
      .getAllByRole("cell")
      .map((cell) => cell.textContent);

  it("online-assistant-feedback shows 工作区已归档 in the admin console's service accounts", async () => {
    zhangWeiWith({ archived: [CS] });
    await openInBrowser("/admin/service-accounts");

    const cells = await cellsOf("online-assistant-feedback");
    expect(cells).toContain("工作区已归档");
    expect(cells).not.toContain("已生效");
  });

  it("while cs-chatbot is in use it shows 已生效", async () => {
    zhangWeiWith();
    await openInBrowser("/admin/service-accounts");

    const cells = await cellsOf("online-assistant-feedback");
    expect(cells).toContain("已生效");
    expect(cells).not.toContain("工作区已归档");
  });

  it("says Workspace archived in English", async () => {
    zhangWeiWith({ archived: [CS] });
    await openInBrowser("/admin/service-accounts");
    await cellsOf("online-assistant-feedback");
    await switchToEnglish();

    await waitFor(async () =>
      expect(await cellsOf("online-assistant-feedback")).toContain(
        "Workspace archived",
      ),
    );
  });
});

describe("US-WS-04 AC-2: once archived, its members cannot get in", () => {
  /** The management service once cs-chatbot is archived: it is left out of everyone's workspaces and refused. */
  const signedInAfterArchiving = (
    principal: typeof ZHOU_TING | typeof LI_NA,
    mine: [string, string][],
  ) =>
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: principal },
      "/enterprise-api/workspaces/mine": myWorkspacesWithRoles(...mine),
      [`/enterprise-api/workspaces/${RD}/my-permissions`]:
        myPermissions("Manage"),
      [`/enterprise-api/workspaces/${CS}/my-permissions`]: { status: 403 },
    });

  it("周婷 signing in sees 你还没有加入任何工作区, and nothing is asked of Opik", async () => {
    signedInAfterArchiving(ZHOU_TING, []);
    await openInBrowser("/");

    await waitFor(() => expect(window.location.pathname).toBe("/no-workspace"));
    expect(
      await screen.findByRole("heading", { name: "你还没有加入任何工作区" }),
    ).toBeInTheDocument();
    expect(opikRequests).toEqual([]);
  });

  it("周婷 opening cs-chatbot's projects directly lands on the no-workspace page without asking Opik", async () => {
    signedInAfterArchiving(ZHOU_TING, []);
    await openInBrowser(`/${CS}/projects`);

    expect(
      await screen.findByRole("heading", { name: "你还没有加入任何工作区" }),
    ).toBeInTheDocument();
    expect(opikRequests.filter(({ workspace }) => workspace === CS)).toEqual(
      [],
    );
  });

  it("李娜's workspace switcher only has rd-agent-platform left", async () => {
    signedInAfterArchiving(LI_NA, [[RD, "Manage"]]);
    await openInBrowser(`/${RD}/overview`);

    fireEvent.keyDown(
      await within(await screen.findByRole("complementary")).findByRole(
        "button",
        { name: /切换工作区/ },
      ),
      { key: "Enter" },
    );
    const switcher = within(await screen.findByRole("menu"));

    expect(await switcher.findByText(RD)).toBeInTheDocument();
    expect(switcher.queryByText(CS)).not.toBeInTheDocument();
  });
});

describe("US-WS-04 AC-7: an archived workspace's name cannot be used again", () => {
  it("creating cs-chatbot while it is archived says 已存在同名工作区", async () => {
    const { posted } = zhangWeiWith({ archived: [CS] });
    await openInBrowser("/admin/workspaces");
    await rowOf(CS);

    fireEvent.click(screen.getByRole("button", { name: "创建工作区" }));
    const dialog = await screen.findByRole("dialog");
    fireEvent.change(
      within(dialog).getByPlaceholderText("例如 rd-search-team"),
      {
        target: { value: CS },
      },
    );
    fireEvent.click(within(dialog).getByRole("button", { name: "创建" }));

    expect(
      await within(dialog).findByText("已存在同名工作区"),
    ).toBeInTheDocument();
    expect(posted).toEqual([`create ${CS}`]);
  });
});
