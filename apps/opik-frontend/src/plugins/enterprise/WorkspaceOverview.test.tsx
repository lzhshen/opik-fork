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
  CHEN_JING,
  LIU_YANG,
  LI_NA,
  RD_MEMBERS,
  RD_SERVICE_ACCOUNTS,
  WANG_LEI,
  XU_LI_MEMBER,
  ZHANG_WEI,
  ZHAO_MIN,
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

type OpikProject = {
  id: string;
  name: string;
  last_updated_at: string;
  last_updated_trace_at?: string;
  traces: number;
};

// rd-agent-platform's projects in Opik (fixtures.md), most recently updated first as Opik lists them.
const RD_PROJECTS: OpikProject[] = [
  {
    id: "p-support-agent",
    name: "support-agent",
    last_updated_at: "2026-12-01T08:00:00Z",
    last_updated_trace_at: "2026-12-06T08:00:00Z",
    traces: 1284,
  },
  {
    id: "p-rag-search",
    name: "rag-search",
    last_updated_at: "2026-12-05T08:00:00Z",
    traces: 312,
  },
  {
    id: "p-code-review-bot",
    name: "code-review-bot",
    last_updated_at: "2026-11-28T08:00:00Z",
    last_updated_trace_at: "2026-12-02T08:00:00Z",
    traces: 45,
  },
];

/** rd-agent-platform as `GET /enterprise-api/workspaces/{name}/summary` answers it (fixtures.md). */
const RD_SUMMARY = {
  name: RD,
  createdAt: "2026-11-03T09:00:00Z",
  memberCount: 3,
  managers: [{ account: "li.na", name: "李娜", department: "研发 · Agent 组" }],
};

let opikRequests: OpikRequest[] = [];
let restoreOpik: () => void;

/** Opik answers with these projects: the first `size` of them for a page, a project by id, its trace counts. */
const opikHas = (projects: OpikProject[]) => {
  restoreOpik();
  restoreOpik = fakeOpikBackend(opikRequests, undefined, (url) => {
    const byId = projects.find(({ id }) => url.endsWith(`/${id}`));
    if (byId) return byId;
    if (url.endsWith("/projects/stats")) {
      return {
        content: projects.map(({ id, traces }) => ({
          project_id: id,
          trace_count: traces,
        })),
        total: projects.length,
      };
    }
    if (url.endsWith("/projects/")) {
      return { content: projects, total: projects.length, page: 1, size: 5 };
    }
    return undefined;
  });
};

beforeEach(() => {
  window.localStorage.clear();
  opikRequests = [];
  restoreOpik = fakeOpikBackend(opikRequests);
  useAppStore.getState().setActiveWorkspaceName("");
  useAppStore.getState().setActiveProjectId(null);
});

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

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

/** Signs the person in to `workspace` acting with `role`; the management service summarises it as `summary`. */
const signedIn = (
  principal: object,
  workspace: string,
  role: "Manage" | "Write" | "Annotate" | "Read",
  summary: object,
) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(workspace),
    [`/enterprise-api/workspaces/${workspace}/my-permissions`]:
      myPermissions(role),
    [`/enterprise-api/workspaces/${workspace}/summary`]: {
      status: 200,
      body: summary,
    },
  });

const cellsOf = (row: HTMLElement) =>
  within(row)
    .getAllByRole("cell")
    .map((cell) => cell.textContent);

/** The value shown on the number card labelled `label`. */
const card = (label: string) =>
  screen.getByRole("group", { name: label }).textContent?.replace(label, "");

describe("US-OVW-01 AC-1: number cards", () => {
  it("刘洋 sees 3 projects, 3 members and the creation date 2026-11-03", async () => {
    opikHas(RD_PROJECTS);
    signedIn(LIU_YANG, RD, "Read", RD_SUMMARY);
    await openInBrowser(`/${RD}/overview`);

    expect(
      await screen.findByRole("heading", { name: "概览" }),
    ).toBeInTheDocument();
    await waitFor(() => expect(card("项目数")).toBe("3"));
    await waitFor(() => expect(card("成员数")).toBe("3"));
    expect(card("创建时间")).toBe("2026-11-03");
    expect(
      screen
        .getAllByRole("group")
        .map((group) => group.getAttribute("aria-label")),
    ).toEqual(["项目数", "成员数", "近 30 日 span 数", "创建时间"]);
  });
});

describe("US-OVW-01 AC-2: project list", () => {
  it("刘洋 sees the three projects with their traces and last update, and opens one", async () => {
    opikHas(RD_PROJECTS);
    signedIn(LIU_YANG, RD, "Read", RD_SUMMARY);
    await openInBrowser(`/${RD}/overview`);

    const section = await screen.findByRole("region", { name: "项目 (3)" });
    await waitFor(() =>
      expect(within(section).getAllByRole("row").slice(1).map(cellsOf)).toEqual(
        [
          ["support-agent", "1,284", "2026-12-06"],
          ["rag-search", "312", "2026-12-05"],
          ["code-review-bot", "45", "2026-12-02"],
        ],
      ),
    );
    expect(
      within(section)
        .getAllByRole("columnheader")
        .map((cell) => cell.textContent),
    ).toEqual(["名称", "Trace 数", "最近更新"]);

    fireEvent.click(within(section).getByText("support-agent"));

    await waitFor(() =>
      expect(window.location.pathname).toBe(
        `/${RD}/projects/p-support-agent/home`,
      ),
    );
  });

  it("「全部项目 →」 opens the Projects page", async () => {
    opikHas(RD_PROJECTS);
    signedIn(LIU_YANG, RD, "Read", RD_SUMMARY);
    await openInBrowser(`/${RD}/overview`);

    fireEvent.click(await screen.findByRole("link", { name: "全部项目 →" }));

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/projects`),
    );
  });
});

describe("US-OVW-01 AC-3: only the first 5 of more projects", () => {
  it("a workspace with 7 projects is titled 项目 (7) and lists 5 rows", async () => {
    // Opik answers all 7 projects here: only 5 rows may still be shown.
    const seven = Array.from({ length: 7 }, (_, index) => ({
      id: `p-${index + 1}`,
      name: `project-${index + 1}`,
      last_updated_at: "2026-12-01T08:00:00Z",
      traces: index,
    }));
    opikHas(seven);
    signedIn(LIU_YANG, RD, "Read", RD_SUMMARY);
    await openInBrowser(`/${RD}/overview`);

    const section = await screen.findByRole("region", { name: "项目 (7)" });
    await waitFor(() =>
      expect(within(section).getAllByRole("row").slice(1)).toHaveLength(5),
    );
    expect(within(section).getByText("project-5")).toBeInTheDocument();
    expect(within(section).queryByText("project-6")).not.toBeInTheDocument();
    expect(within(section).queryByText("project-7")).not.toBeInTheDocument();
    expect(card("项目数")).toBe("7");
  });
});

/** cs-chatbot as the management service summarises it (fixtures.md). */
const CS_SUMMARY = {
  name: "cs-chatbot",
  createdAt: "2026-11-08T09:00:00Z",
  memberCount: 3,
  managers: [{ account: "zhou.ting", name: "周婷", department: "客服部" }],
};

describe("US-OVW-01 AC-4: my role and what it can do", () => {
  it.each([
    [
      "王磊",
      RD,
      "读写",
      "可创建项目、上报 trace、运行实验。",
      WANG_LEI,
      "Write",
      RD_SUMMARY,
    ],
    [
      "刘洋",
      RD,
      "只读",
      "可查看数据，不能修改。",
      LIU_YANG,
      "Read",
      RD_SUMMARY,
    ],
    [
      "陈静",
      "cs-chatbot",
      "标注",
      "可查看数据并添加标注与反馈。",
      CHEN_JING,
      "Annotate",
      CS_SUMMARY,
    ],
  ] as const)(
    "%s opens %s's overview and sees 我的角色 %s with %s",
    async (
      _person,
      workspace,
      label,
      description,
      principal,
      role,
      summary,
    ) => {
      opikHas(RD_PROJECTS);
      signedIn(principal, workspace, role, summary);
      await openInBrowser(`/${workspace}/overview`);

      const section = await screen.findByRole("region", { name: "我的角色" });
      expect(within(section).getByText(label)).toBeInTheDocument();
      expect(within(section).getByText(description)).toBeInTheDocument();
    },
  );
});

describe("US-OVW-01 AC-5: whom to contact for more access", () => {
  it("刘洋 is told to contact 李娜 (li.na · 研发 · Agent 组)", async () => {
    opikHas(RD_PROJECTS);
    signedIn(LIU_YANG, RD, "Read", RD_SUMMARY);
    await openInBrowser(`/${RD}/overview`);

    const section = await screen.findByRole("region", { name: "我的角色" });
    expect(
      within(section).getByText(
        "需要更多权限或添加同事，请联系本工作区的管理者：",
      ),
    ).toBeInTheDocument();
    expect(await within(section).findByText("李娜")).toBeInTheDocument();
    expect(
      within(section).getByText("li.na · 研发 · Agent 组"),
    ).toBeInTheDocument();
  });

  it("a manager the directory knows nothing about is shown by account", async () => {
    opikHas(RD_PROJECTS);
    signedIn(LIU_YANG, RD, "Read", {
      ...RD_SUMMARY,
      managers: [{ account: "xu.li", name: null, department: null }],
    });
    await openInBrowser(`/${RD}/overview`);

    const section = await screen.findByRole("region", { name: "我的角色" });
    expect(await within(section).findAllByText("xu.li")).toHaveLength(2);
  });
});

describe("US-OVW-01 AC-6: a workspace without managers", () => {
  it("王磊 is told there is no manager yet and to contact a platform admin", async () => {
    opikHas(RD_PROJECTS);
    signedIn(WANG_LEI, RD, "Write", { ...RD_SUMMARY, managers: [] });
    await openInBrowser(`/${RD}/overview`);

    const section = await screen.findByRole("region", { name: "我的角色" });
    expect(
      await within(section).findByText("暂无管理者，请联系平台管理员"),
    ).toBeInTheDocument();
  });
});

describe("US-OVW-01 AC-7: no projects yet", () => {
  it("赵敏 opens the new rd-search-team and is told there are no projects yet, with no empty table", async () => {
    opikHas([]);
    signedIn(ZHAO_MIN, "rd-search-team", "Write", {
      name: "rd-search-team",
      createdAt: "2026-12-02T09:00:00Z",
      memberCount: 1,
      managers: [],
    });
    await openInBrowser("/rd-search-team/overview");

    const section = await screen.findByRole("region", { name: "项目 (0)" });
    expect(await within(section).findByText("还没有项目")).toBeInTheDocument();
    expect(within(section).queryByRole("table")).not.toBeInTheDocument();
    expect(card("项目数")).toBe("0");
  });
});

describe("US-OVW-01: the overview in English (rule 8)", () => {
  it("王磊 switched to English sees every label in English and names as they are", async () => {
    switchTo("en");
    opikHas(RD_PROJECTS);
    signedIn(WANG_LEI, RD, "Write", RD_SUMMARY);
    await openInBrowser(`/${RD}/overview`);

    expect(
      await screen.findByRole("heading", { name: "Overview" }),
    ).toBeInTheDocument();
    await waitFor(() => expect(card("Projects")).toBe("3"));
    expect(card("Members")).toBe("3");
    expect(card("Created")).toBe("2026-11-03");

    const projects = screen.getByRole("region", { name: "Projects (3)" });
    expect(
      within(projects)
        .getAllByRole("columnheader")
        .map((cell) => cell.textContent),
    ).toEqual(["Name", "Traces", "Last updated"]);
    expect(
      within(projects).getByRole("link", { name: "All projects →" }),
    ).toBeInTheDocument();
    expect(
      await within(projects).findByText("support-agent"),
    ).toBeInTheDocument();

    const myRole = screen.getByRole("region", { name: "My role" });
    expect(within(myRole).getByText("Write")).toBeInTheDocument();
    expect(
      within(myRole).getByText("Create projects, log traces, run experiments."),
    ).toBeInTheDocument();
    expect(
      within(myRole).getByText(
        "Need more access or want to add a colleague? Contact a manager of this workspace:",
      ),
    ).toBeInTheDocument();
    expect(await within(myRole).findByText("李娜")).toBeInTheDocument();
  });

  it("an empty workspace without managers says so in English", async () => {
    switchTo("en");
    opikHas([]);
    signedIn(ZHAO_MIN, "rd-search-team", "Read", {
      name: "rd-search-team",
      createdAt: "2026-12-02T09:00:00Z",
      memberCount: 1,
      managers: [],
    });
    await openInBrowser("/rd-search-team/overview");

    expect(await screen.findByText("No projects yet")).toBeInTheDocument();
    expect(
      screen.getByText("No manager yet. Contact a platform admin"),
    ).toBeInTheDocument();
    expect(
      screen.getByText("View data, cannot make changes."),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("region", { name: "Projects (0)" }),
    ).toBeInTheDocument();
  });
});

type Member = (typeof RD_MEMBERS)[number];
type ServiceAccountRow = (typeof RD_SERVICE_ACCOUNTS)[number];

/**
 * Signs a manager (or a platform admin, who acts as Manage) in to rd-agent-platform, whose members and service
 * accounts the management service lists as given (fixtures.md by default).
 */
const managerSignedIn = (
  principal: object,
  {
    members = RD_MEMBERS,
    serviceAccounts = RD_SERVICE_ACCOUNTS,
  }: { members?: Member[]; serviceAccounts?: ServiceAccountRow[] } = {},
) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD),
    [`/enterprise-api/workspaces/${RD}/my-permissions`]:
      myPermissions("Manage"),
    [`/enterprise-api/workspaces/${RD}/summary`]: {
      status: 200,
      body: { ...RD_SUMMARY, memberCount: members.length },
    },
    [`/enterprise-api/workspaces/${RD}/members`]: {
      status: 200,
      body: members,
    },
    [`/enterprise-api/workspaces/${RD}/service-accounts`]: {
      status: 200,
      body: serviceAccounts,
    },
  });

/** The role tags and counts listed under 成员 (N), top to bottom. */
const roleRows = (section: HTMLElement) =>
  within(section)
    .getAllByRole("listitem")
    .map((item) => item.textContent);

describe("US-OVW-02 AC-1: what a manager sees beyond other members", () => {
  it("李娜 sees a 服务账号 card showing 2, members by role and a read-only service account table", async () => {
    opikHas(RD_PROJECTS);
    managerSignedIn(LI_NA);
    await openInBrowser(`/${RD}/overview`);

    await waitFor(() => expect(card("服务账号")).toBe("2"));
    expect(
      screen
        .getAllByRole("group")
        .map((group) => group.getAttribute("aria-label")),
    ).toEqual(["项目数", "成员数", "服务账号", "近 30 日 span 数", "创建时间"]);

    const members = await screen.findByRole("region", { name: "成员 (3)" });
    await waitFor(() =>
      expect(roleRows(members)).toEqual(["管理1 人", "读写1 人", "只读1 人"]),
    );
    expect(
      within(members).getByRole("link", { name: "管理成员 →" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("region", { name: "我的角色" }),
    ).not.toBeInTheDocument();

    const serviceAccounts = screen.getByRole("region", { name: "服务账号" });
    await waitFor(() =>
      expect(
        within(serviceAccounts)
          .getAllByRole("row")
          .slice(1)
          .map((row) => within(row).getAllByRole("cell")[0].textContent),
      ).toEqual([
        "support-agent-prod",
        "ci-regression-eval",
        "rag-search-prompts",
      ]),
    );
    expect(
      within(serviceAccounts)
        .getAllByRole("columnheader")
        .map((cell) => cell.textContent),
    ).toEqual(["名称", "角色", "用途", "Key", "最近使用", "状态", "申请人"]);
    expect(within(serviceAccounts).queryAllByRole("button")).toHaveLength(0);
    expect(
      within(serviceAccounts).getByRole("link", { name: "管理服务账号 →" }),
    ).toBeInTheDocument();
  });

  it("「管理成员 →」 opens access management on its 成员 tab", async () => {
    opikHas(RD_PROJECTS);
    managerSignedIn(LI_NA);
    await openInBrowser(`/${RD}/overview`);

    fireEvent.click(await screen.findByRole("link", { name: "管理成员 →" }));

    await waitFor(() => expect(window.location.pathname).toBe(`/${RD}/access`));
    expect(
      await screen.findByRole("tab", { name: "成员 (3)" }),
    ).toHaveAttribute("aria-selected", "true");
  });

  it("「管理服务账号 →」 opens access management on its 服务账号 tab", async () => {
    opikHas(RD_PROJECTS);
    managerSignedIn(LI_NA);
    await openInBrowser(`/${RD}/overview`);

    fireEvent.click(
      await screen.findByRole("link", { name: "管理服务账号 →" }),
    );

    await waitFor(() => expect(window.location.pathname).toBe(`/${RD}/access`));
    expect(
      await screen.findByRole("tab", { name: "服务账号 (3)" }),
    ).toHaveAttribute("aria-selected", "true");
  });

  it("张伟, a platform admin acting as Manage, sees the same manager view", async () => {
    opikHas(RD_PROJECTS);
    managerSignedIn(ZHANG_WEI);
    await openInBrowser(`/${RD}/overview`);

    await waitFor(() => expect(card("服务账号")).toBe("2"));
    expect(
      await screen.findByRole("region", { name: "成员 (3)" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("region", { name: "服务账号" }),
    ).toBeInTheDocument();
  });

  it("a workspace without service accounts shows 0 and 还没有服务账号", async () => {
    opikHas(RD_PROJECTS);
    managerSignedIn(LI_NA, { serviceAccounts: [] });
    await openInBrowser(`/${RD}/overview`);

    await waitFor(() => expect(card("服务账号")).toBe("0"));
    const serviceAccounts = screen.getByRole("region", { name: "服务账号" });
    expect(
      await within(serviceAccounts).findByText("还没有服务账号"),
    ).toBeInTheDocument();
  });
});

/** The 待办事项 section. */
const toDo = () => screen.findByRole("region", { name: "待办事项" });

/** The to-do item whose text includes `text`. */
const toDoItem = async (text: string) =>
  within(await toDo())
    .getAllByRole("listitem")
    .find((item) => item.textContent?.includes(text)) as HTMLElement;

const ACTIVE_ONLY = RD_SERVICE_ACCOUNTS.filter(
  ({ status }) => status === "ACTIVE",
);

describe("US-OVW-02 AC-2: a pending application is on the to-do list", () => {
  it("李娜 sees rag-search-prompts waiting for a platform admin, and 查看 opens the 服务账号 tab", async () => {
    opikHas(RD_PROJECTS);
    managerSignedIn(LI_NA);
    await openInBrowser(`/${RD}/overview`);

    const item = await toDoItem(
      "1 个服务账号申请正在等待平台管理员审批：rag-search-prompts",
    );
    expect(within(item).getByText("审批中")).toBeInTheDocument();

    fireEvent.click(within(item).getByRole("button", { name: "查看" }));

    await waitFor(() => expect(window.location.pathname).toBe(`/${RD}/access`));
    expect(
      await screen.findByRole("tab", { name: "服务账号 (3)" }),
    ).toHaveAttribute("aria-selected", "true");
  });

  it("several pending applications are counted and named with 、", async () => {
    opikHas(RD_PROJECTS);
    managerSignedIn(LI_NA, {
      serviceAccounts: [
        ...RD_SERVICE_ACCOUNTS,
        {
          ...RD_SERVICE_ACCOUNTS[2],
          id: "sa-agent-chat-dev",
          name: "agent-chat-dev",
        },
      ],
    });
    await openInBrowser(`/${RD}/overview`);

    expect(
      await toDoItem(
        "2 个服务账号申请正在等待平台管理员审批：rag-search-prompts、agent-chat-dev",
      ),
    ).toBeDefined();
  });
});

describe("US-OVW-02 AC-3: a member who never signed in is on the to-do list", () => {
  it("李娜 sees 徐丽 has never signed in, and 查看 opens the 成员 tab", async () => {
    opikHas(RD_PROJECTS);
    managerSignedIn(LI_NA, { members: [...RD_MEMBERS, XU_LI_MEMBER] });
    await openInBrowser(`/${RD}/overview`);

    const item = await toDoItem("1 名成员被添加后还从未登录：徐丽");
    expect(within(item).getByText("提示")).toBeInTheDocument();

    fireEvent.click(within(item).getByRole("button", { name: "查看" }));

    await waitFor(() => expect(window.location.pathname).toBe(`/${RD}/access`));
    expect(
      await screen.findByRole("tab", { name: "成员 (4)" }),
    ).toHaveAttribute("aria-selected", "true");
  });

  it("a member the directory knows nothing about is named by account", async () => {
    opikHas(RD_PROJECTS);
    managerSignedIn(LI_NA, {
      members: [
        ...RD_MEMBERS,
        XU_LI_MEMBER,
        { ...XU_LI_MEMBER, account: "he.fang", name: null, department: null },
      ] as Member[],
    });
    await openInBrowser(`/${RD}/overview`);

    expect(
      await toDoItem("2 名成员被添加后还从未登录：徐丽、he.fang"),
    ).toBeDefined();
  });
});

describe("US-OVW-02 AC-4: no to-do section when nothing waits", () => {
  it("without pending applications and with every member signed in, there is no 待办事项", async () => {
    opikHas(RD_PROJECTS);
    managerSignedIn(LI_NA, { serviceAccounts: ACTIVE_ONLY });
    await openInBrowser(`/${RD}/overview`);

    await waitFor(() => expect(card("服务账号")).toBe("2"));
    expect(
      await screen.findByRole("region", { name: "成员 (3)" }),
    ).toBeInTheDocument();
    expect(screen.queryByText("待办事项")).not.toBeInTheDocument();
  });
});

describe("US-OVW-02 AC-5: other members see none of it", () => {
  it.each([
    ["王磊", WANG_LEI, "Write"],
    ["刘洋", LIU_YANG, "Read"],
  ] as const)(
    "%s sees 我的角色 and no service accounts or to-do, and never asks for members or service accounts",
    async (_person, principal, role) => {
      opikHas(RD_PROJECTS);
      const fetchSpy = fakeEnterpriseApi({
        "/enterprise-api/auth/me": { status: 200, body: principal },
        "/enterprise-api/workspaces/mine": myWorkspaces(RD),
        [`/enterprise-api/workspaces/${RD}/my-permissions`]:
          myPermissions(role),
        [`/enterprise-api/workspaces/${RD}/summary`]: {
          status: 200,
          body: RD_SUMMARY,
        },
        // Were they asked, the lists would be there: the page must not ask.
        [`/enterprise-api/workspaces/${RD}/members`]: {
          status: 200,
          body: [...RD_MEMBERS, XU_LI_MEMBER],
        },
        [`/enterprise-api/workspaces/${RD}/service-accounts`]: {
          status: 200,
          body: RD_SERVICE_ACCOUNTS,
        },
      });
      await openInBrowser(`/${RD}/overview`);

      expect(
        await screen.findByRole("region", { name: "我的角色" }),
      ).toBeInTheDocument();
      await waitFor(() => expect(card("成员数")).toBe("3"));
      expect(
        screen
          .getAllByRole("group")
          .map((group) => group.getAttribute("aria-label")),
      ).toEqual(["项目数", "成员数", "近 30 日 span 数", "创建时间"]);
      expect(screen.queryByText("待办事项")).not.toBeInTheDocument();
      expect(
        screen.queryByRole("region", { name: "服务账号" }),
      ).not.toBeInTheDocument();
      expect(
        screen.queryByRole("region", { name: /^成员 \(/ }),
      ).not.toBeInTheDocument();
      const asked = fetchSpy.mock.calls.map(([input]) => String(input));
      expect(asked.some((url) => url.includes("/members"))).toBe(false);
      expect(asked.some((url) => url.includes("/service-accounts"))).toBe(
        false,
      );
    },
  );
});

describe("US-OVW-02: the manager's overview in English (rule 8)", () => {
  it("李娜 switched to English sees the manager view's labels in English", async () => {
    switchTo("en");
    opikHas(RD_PROJECTS);
    managerSignedIn(LI_NA, {
      members: [...RD_MEMBERS, XU_LI_MEMBER],
      serviceAccounts: [
        ...RD_SERVICE_ACCOUNTS,
        {
          ...RD_SERVICE_ACCOUNTS[2],
          id: "sa-agent-chat-dev",
          name: "agent-chat-dev",
        },
      ],
    });
    await openInBrowser(`/${RD}/overview`);

    await waitFor(() => expect(card("Service accounts")).toBe("2"));
    const toDo = await screen.findByRole("region", { name: "To do" });
    const items = within(toDo).getAllByRole("listitem");
    expect(items.map((item) => item.textContent)).toEqual([
      "In review2 service account request(s) waiting for a platform admin: rag-search-prompts, agent-chat-devView",
      "Note1 member(s) have never signed in: 徐丽View",
    ]);

    const members = screen.getByRole("region", { name: "Members (4)" });
    expect(roleRows(members)).toEqual(["Manage1", "Write1", "Read2"]);
    expect(
      within(members).getByRole("link", { name: "Manage members →" }),
    ).toBeInTheDocument();

    const serviceAccounts = screen.getByRole("region", {
      name: "Service accounts",
    });
    expect(
      within(serviceAccounts).getByRole("link", {
        name: "Manage service accounts →",
      }),
    ).toBeInTheDocument();
  });

  it("a manager of a workspace without members or service accounts is told so in English", async () => {
    switchTo("en");
    opikHas(RD_PROJECTS);
    managerSignedIn(ZHANG_WEI, { members: [], serviceAccounts: [] });
    await openInBrowser(`/${RD}/overview`);

    expect(await screen.findByText("No members yet")).toBeInTheDocument();
    expect(
      await screen.findByText("No service accounts yet"),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("region", { name: "Members (0)" }),
    ).toBeInTheDocument();
  });
});
