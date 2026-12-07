import {
  cleanup,
  fireEvent,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import useAppStore from "@/store/AppStore";
import usePluginsStore from "@/store/PluginsStore";
import { toast } from "@/ui/use-toast";
import {
  LI_NA,
  ZHANG_WEI,
  ZHAO_MIN,
  fakeEnterpriseApi,
  myWorkspaces,
} from "../testing/fakeEnterpriseApi";
import {
  OpikRequest,
  fakeOpikBackend,
  openInBrowser,
} from "../testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const RISK = "risk-llm-eval";

/** fixtures.md as `GET /enterprise-api/workspaces` answers it to a platform admin. */
const SEEDED = [
  {
    name: RD,
    status: "ACTIVE",
    managers: [{ account: "li.na", name: "李娜" }],
    memberCount: 3,
    serviceAccountCount: 0,
    createdAt: "2026-11-03T09:00:00Z",
  },
  {
    name: CS,
    status: "ACTIVE",
    managers: [{ account: "zhou.ting", name: "周婷" }],
    memberCount: 3,
    serviceAccountCount: 0,
    createdAt: "2026-11-08T09:00:00Z",
  },
  {
    name: RISK,
    status: "ACTIVE",
    managers: [{ account: "sun.hao", name: "孙浩" }],
    memberCount: 1,
    serviceAccountCount: 0,
    createdAt: "2026-11-20T09:00:00Z",
  },
];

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
  usePluginsStore.setState({ UserMenu: null });
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
  window.history.replaceState(null, "", "/");
});

const requested = (spy: ReturnType<typeof fakeEnterpriseApi>, path: string) =>
  spy.mock.calls.some(
    ([input]) => new URL(String(input), "http://localhost").pathname === path,
  );

/** 张伟 signed in, with the management service holding these workspaces. */
const zhangWeiWith = (workspaces: object[]) =>
  fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS, RISK),
    "/enterprise-api/workspaces": { status: 200, body: workspaces },
  });

/** The table row of this workspace, once the list has loaded. */
const rowOf = async (name: string) =>
  (await screen.findByText(name, { selector: "td *, td" })).closest(
    "tr",
  ) as HTMLElement;

const projectsCell = (row: HTMLElement) => within(row).getAllByRole("cell")[3];

describe("US-WS-01 AC-1: the admin console is only for platform admins", () => {
  it("李娜 opening the admin console is sent back to her workspace, and the workspace list is never asked for", async () => {
    const fetchSpy = fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: LI_NA },
      "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
      "/enterprise-api/workspaces": { status: 403 },
    });
    await openInBrowser("/admin/workspaces");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(
      screen.queryByRole("button", { name: "创建工作区" }),
    ).not.toBeInTheDocument();
    expect(requested(fetchSpy, "/enterprise-api/workspaces")).toBe(false);
  });
});

describe("US-WS-01 AC-2: the workspace list", () => {
  it("shows every workspace with its managers, members, projects, service accounts and creation date", async () => {
    zhangWeiWith(SEEDED);
    await openInBrowser("/admin/workspaces");

    const table = await screen.findByRole("table");
    ["名称", "管理者", "成员数", "项目数", "服务账号", "创建时间"].forEach(
      (column) =>
        expect(
          within(table).getByRole("columnheader", { name: column }),
        ).toBeInTheDocument(),
    );
    const rd = await rowOf(RD);
    expect(within(rd).getByText("李娜")).toBeInTheDocument();
    expect(
      within(rd)
        .getAllByRole("cell")
        .map((cell) => cell.textContent),
    ).toEqual([
      RD,
      "李娜",
      "3",
      expect.any(String),
      "0",
      "2026-11-03",
      "指定管理者 归档",
    ]);
    await waitFor(() => expect(projectsCell(rd)).toHaveTextContent("3"));
    expect(within(await rowOf(CS)).getByText("周婷")).toBeInTheDocument();
    expect(within(await rowOf(RISK)).getByText("孙浩")).toBeInTheDocument();
  });

  it("asks Opik for each workspace's projects in that workspace, and nothing for an archived one", async () => {
    zhangWeiWith([...SEEDED.slice(0, 2), { ...SEEDED[2], status: "ARCHIVED" }]);
    await openInBrowser("/admin/workspaces");

    const risk = await rowOf(RISK);
    const cs = await rowOf(CS);
    expect(within(risk).getByText("已归档")).toBeInTheDocument();
    await waitFor(() => expect(projectsCell(cs)).toHaveTextContent("2"));
    expect(projectsCell(risk)).toHaveTextContent("—");
    const projectRequests = opikRequests.filter(({ url }) =>
      url.includes("/v1/private/projects"),
    );
    expect(projectRequests.map(({ workspace }) => workspace).sort()).toEqual(
      [CS, RD].sort(),
    );
  });

  it("shows 无管理者 for a workspace without managers", async () => {
    zhangWeiWith([{ ...SEEDED[2], managers: [], memberCount: 0 }]);
    await openInBrowser("/admin/workspaces");

    expect(within(await rowOf(RISK)).getByText("无管理者")).toBeInTheDocument();
  });
});

type Sent = { method: string; body: Record<string, unknown> | null };

/**
 * 张伟 signed in to a management service that keeps the seeded workspaces and creates new ones the way the real one
 * answers: 201 with the new row, 409 for a name already used.
 */
const zhangWeiCreating = (
  directory: { status: number; body?: unknown } = { status: 200, body: [] },
) => {
  const workspaces = [...SEEDED];
  const sent: Sent[] = [];
  const fetchSpy = fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS, RISK),
    "/enterprise-api/directory/employees": directory,
    "/enterprise-api/workspaces": (init) => {
      const method = init?.method ?? "GET";
      const body = init?.body ? JSON.parse(String(init.body)) : null;
      sent.push({ method, body });
      if (method !== "POST") return { status: 200, body: workspaces };
      if (workspaces.some(({ name }) => name === body.name)) {
        return { status: 409, body: { code: "WORKSPACE_NAME_TAKEN" } };
      }
      const created = {
        name: body.name,
        status: "ACTIVE",
        managers: body.firstManagerAccount
          ? [{ account: ZHAO_MIN.account, name: ZHAO_MIN.name }]
          : [],
        memberCount: body.firstManagerAccount ? 1 : 0,
        serviceAccountCount: 0,
        createdAt: "2026-12-07T08:00:00Z",
      };
      workspaces.push(created);
      return { status: 201, body: created };
    },
  });
  return { fetchSpy, posts: () => sent.filter((s) => s.method === "POST") };
};

const openCreateDialog = async () => {
  fireEvent.click(await screen.findByRole("button", { name: "创建工作区" }));
  return screen.findByRole("dialog");
};

const typeName = (dialog: HTMLElement, name: string) =>
  fireEvent.change(within(dialog).getByPlaceholderText("例如 rd-search-team"), {
    target: { value: name },
  });

const searchFirstManager = (dialog: HTMLElement, keyword: string) =>
  fireEvent.change(
    within(dialog).getByPlaceholderText("按姓名、账号或部门搜索员工"),
    { target: { value: keyword } },
  );

const submit = (dialog: HTMLElement) =>
  fireEvent.click(within(dialog).getByRole("button", { name: "创建" }));

const ZHAO_MIN_FOUND = {
  status: 200,
  body: [
    {
      account: ZHAO_MIN.account,
      name: ZHAO_MIN.name,
      department: ZHAO_MIN.department,
    },
  ],
};

describe("US-WS-01 AC-3: creating a workspace with its first manager", () => {
  it("张伟 creates rd-search-team with 赵敏 as first manager and sees it in the list", async () => {
    const { posts } = zhangWeiCreating(ZHAO_MIN_FOUND);
    await openInBrowser("/admin/workspaces");
    await rowOf(RD);

    const dialog = await openCreateDialog();
    typeName(dialog, "rd-search-team");
    searchFirstManager(dialog, "赵敏");
    fireEvent.click(
      await within(dialog).findByRole("button", { name: /赵敏/ }),
    );
    expect(
      within(dialog).getByRole("button", { name: "更换" }),
    ).toBeInTheDocument();
    submit(dialog);

    expect(await screen.findByText("工作区已创建")).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
    );
    expect(posts().map(({ body }) => body)).toEqual([
      { name: "rd-search-team", firstManagerAccount: "zhao.min" },
    ]);
    const created = await rowOf("rd-search-team");
    expect(
      within(created)
        .getAllByRole("cell")
        .map((cell) => cell.textContent),
    ).toEqual([
      "rd-search-team",
      "赵敏",
      "1",
      expect.any(String),
      "0",
      "2026-12-07",
      "指定管理者 归档",
    ]);
    await waitFor(() => expect(projectsCell(created)).toHaveTextContent("0"));
    expect(
      opikRequests.some(({ workspace }) => workspace === "rd-search-team"),
    ).toBe(true);
  });

  it("赵敏 signing in again lands straight in rd-search-team", async () => {
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: ZHAO_MIN },
      "/enterprise-api/workspaces/mine": myWorkspaces("rd-search-team"),
    });
    await openInBrowser("/");

    await waitFor(() =>
      expect(window.location.pathname).toBe("/rd-search-team/overview"),
    );
    expect(useAppStore.getState().activeWorkspaceName).toBe("rd-search-team");
  });
});

describe("US-WS-01 AC-4: creating without a first manager", () => {
  it("creates rd-search-team and shows 无管理者 in its row", async () => {
    const { posts } = zhangWeiCreating();
    await openInBrowser("/admin/workspaces");

    const dialog = await openCreateDialog();
    expect(
      within(dialog).getByText("不指定也可以，稍后在工作区的成员页添加。"),
    ).toBeInTheDocument();
    typeName(dialog, "rd-search-team");
    submit(dialog);

    expect(await screen.findByText("工作区已创建")).toBeInTheDocument();
    expect(posts().map(({ body }) => body)).toEqual([
      { name: "rd-search-team" },
    ]);
    expect(
      within(await rowOf("rd-search-team")).getByText("无管理者"),
    ).toBeInTheDocument();
  });
});

describe("US-WS-01 AC-5: a name that breaks the rules cannot be used", () => {
  it.each([
    ["ab", "名称至少 3 位，只能用小写字母、数字和短横线"],
    ["Rd Search", "名称至少 3 位，只能用小写字母、数字和短横线"],
    ["-search", "名称至少 3 位，只能用小写字母、数字和短横线"],
    ["cs-chatbot", "已存在同名工作区"],
  ])(
    "「%s」 is refused with 「%s」 and the list gains nothing",
    async (name, notice) => {
      const { posts } = zhangWeiCreating();
      await openInBrowser("/admin/workspaces");
      await rowOf(RD);

      const dialog = await openCreateDialog();
      typeName(dialog, name);
      submit(dialog);

      expect(await within(dialog).findByText(notice)).toBeInTheDocument();
      expect(screen.queryByText("工作区已创建")).not.toBeInTheDocument();
      // The page behind the open dialog is hidden from assistive technology, but still on screen.
      expect(
        within(screen.getByRole("table", { hidden: true })).getAllByRole(
          "row",
          {
            hidden: true,
          },
        ),
      ).toHaveLength(1 + SEEDED.length);
      expect(posts().filter(({ body }) => body?.name !== "cs-chatbot")).toEqual(
        [],
      );
    },
  );
});

describe("US-WS-01 AC-6: the first-manager search leaves out platform admins", () => {
  it("searching 张伟 asks for employees without platform admins and shows 没有找到员工", async () => {
    const { fetchSpy } = zhangWeiCreating({ status: 200, body: [] });
    await openInBrowser("/admin/workspaces");

    const dialog = await openCreateDialog();
    searchFirstManager(dialog, "张伟");

    expect(await within(dialog).findByText("没有找到员工")).toBeInTheDocument();
    const searches = fetchSpy.mock.calls
      .map(([input]) => new URL(String(input), "http://localhost"))
      .filter(
        ({ pathname }) => pathname === "/enterprise-api/directory/employees",
      );
    expect(searches.length).toBeGreaterThan(0);
    searches.forEach((url) => {
      expect(url.searchParams.get("q")).toBe("张伟");
      expect(url.searchParams.get("excludePlatformAdmins")).toBe("true");
    });
  });

  it("says the directory is temporarily unavailable rather than nobody found", async () => {
    zhangWeiCreating({ status: 503, body: { code: "DIRECTORY_UNAVAILABLE" } });
    await openInBrowser("/admin/workspaces");

    const dialog = await openCreateDialog();
    searchFirstManager(dialog, "赵敏");

    expect(
      await within(dialog).findByText("员工目录暂时不可用"),
    ).toBeInTheDocument();
    expect(within(dialog).queryByText("没有找到员工")).not.toBeInTheDocument();
  });
});

describe("US-WS-01: the workspace page in English", () => {
  it("shows the list and the create dialog in English after switching language", async () => {
    zhangWeiCreating();
    await openInBrowser("/admin/workspaces");
    await rowOf(RD);

    fireEvent.keyDown(screen.getByRole("button", { name: "打开用户菜单" }), {
      key: "Enter",
    });
    fireEvent.click(await screen.findByRole("menuitem", { name: /语言/ }));

    const table = await screen.findByRole("table");
    [
      "Name",
      "Managers",
      "Members",
      "Projects",
      "Service accounts",
      "Created",
    ].forEach((column) =>
      expect(
        within(table).getByRole("columnheader", { name: column }),
      ).toBeInTheDocument(),
    );
    fireEvent.click(screen.getByRole("button", { name: "Create workspace" }));
    const dialog = await screen.findByRole("dialog");
    expect(
      within(dialog).getByText("First manager (optional)"),
    ).toBeInTheDocument();
    fireEvent.change(
      within(dialog).getByPlaceholderText("e.g. rd-search-team"),
      {
        target: { value: "ab" },
      },
    );
    fireEvent.click(within(dialog).getByRole("button", { name: "Create" }));
    expect(
      await within(dialog).findByText(
        "Use at least 3 lowercase letters, numbers or dashes",
      ),
    ).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "Cancel" }));
  });
});
