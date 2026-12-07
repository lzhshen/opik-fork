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
  ADMIN,
  LI_NA,
  ZHANG_WEI,
  fakeEnterpriseApi,
  myWorkspaces,
} from "./testing/fakeEnterpriseApi";
import { fakeOpikBackend, openInBrowser } from "./testing/openInBrowser";

const RD = "rd-agent-platform";
const CS = "cs-chatbot";
const USERS = "/enterprise-api/users";
const COUNTS = "/enterprise-api/workspaces/member-counts";

type UserRow = {
  account: string;
  name: string;
  department: string;
  platformRole: "PLATFORM_ADMIN" | "MEMBER";
  status: "ACTIVE" | "DEACTIVATED";
  lastSignInAt: string | null;
};

const member = (
  account: string,
  name: string,
  department: string,
  lastSignInAt: string,
): UserRow => ({
  account,
  name,
  department,
  platformRole: "MEMBER",
  status: "ACTIVE",
  lastSignInAt,
});

/** fixtures.md: the nine people who signed in, as `GET /enterprise-api/users` lists them. */
const signedInPeople = (): UserRow[] => [
  {
    ...member("zhang.wei", "张伟", "AI 平台部", "2026-12-07T02:00:00Z"),
    platformRole: "PLATFORM_ADMIN",
  },
  member("li.na", "李娜", "研发 · Agent 组", "2026-12-07T02:03:11Z"),
  member("wang.lei", "王磊", "研发 · Agent 组", "2026-12-06T08:00:00Z"),
  member("liu.yang", "刘洋", "产品部", "2026-12-06T07:00:00Z"),
  member("zhou.ting", "周婷", "客服部", "2026-12-05T06:00:00Z"),
  member("chen.jing", "陈静", "客服部", "2026-12-05T05:00:00Z"),
  member("sun.hao", "孙浩", "风控部", "2026-12-04T04:00:00Z"),
  member("lin.yue", "林悦", "风控部", "2026-12-04T03:00:00Z"),
  member("zhao.min", "赵敏", "研发 · 搜索组", "2026-12-03T02:00:00Z"),
];

/** fixtures.md: in how many non-archived workspaces each of them is (张伟 is in none: admins are no members). */
const seededCounts = (): Record<string, number> => ({
  "zhang.wei": 0,
  "li.na": 2,
  "wang.lei": 1,
  "liu.yang": 1,
  "zhou.ting": 1,
  "chen.jing": 1,
  "sun.hao": 1,
  "lin.yue": 1,
  "zhao.min": 0,
});

const matches = (person: UserRow, keyword: string) =>
  [person.name, person.account, person.department].some((field) =>
    field.toLowerCase().includes(keyword.toLowerCase()),
  );

type Signed = { account: string; platformRole: string };

/**
 * `PUT /enterprise-api/users/{account}/platform-role` for each of `people`, answering as the service does (US-USR-02):
 * platform admins only, nobody changes themselves, the last active platform admin stays one. A change is kept in
 * `people`, so the list asked for next shows it.
 */
const platformRoleRoutes = (principal: Signed, people: UserRow[]) =>
  Object.fromEntries(
    people.map((person) => [
      `${USERS}/${person.account}/platform-role`,
      (init: RequestInit | undefined) => {
        if (principal.platformRole !== "PLATFORM_ADMIN")
          return { status: 403, body: { code: "PLATFORM_ADMIN_ONLY" } };
        if (person.account === principal.account)
          return { status: 400, body: { code: "CANNOT_MODIFY_SELF" } };
        const { platformRole } = JSON.parse(String(init?.body)) as {
          platformRole: UserRow["platformRole"];
        };
        const otherAdmins = people.filter(
          (other) =>
            other.account !== person.account &&
            other.platformRole === "PLATFORM_ADMIN" &&
            other.status === "ACTIVE",
        ).length;
        if (
          person.platformRole === "PLATFORM_ADMIN" &&
          platformRole === "MEMBER" &&
          otherAdmins < 1
        )
          return { status: 409, body: { code: "LAST_PLATFORM_ADMIN" } };
        person.platformRole = platformRole;
        return { status: 200, body: person };
      },
    ]),
  );

/**
 * The management service with `people` signed in and `counts` workspaces each, `principal` holding the session. The
 * user list, the counts and platform role changes answer platform admins only, as the service does.
 */
const managementService = (
  principal: Signed,
  people: UserRow[] = signedInPeople(),
  counts: Record<string, number> = seededCounts(),
) =>
  fakeEnterpriseApi({
    ...platformRoleRoutes(principal, people),
    "/enterprise-api/auth/me": { status: 200, body: principal },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    [USERS]: (_init, url) =>
      principal.platformRole !== "PLATFORM_ADMIN"
        ? { status: 403 }
        : {
            status: 200,
            body: people.filter((person) =>
              matches(person, url.searchParams.get("q") ?? ""),
            ),
          },
    [COUNTS]: (_init, url) =>
      principal.platformRole !== "PLATFORM_ADMIN"
        ? { status: 403 }
        : {
            status: 200,
            body: Object.fromEntries(
              url.searchParams
                .getAll("accounts")
                .map((account) => [account, counts[account] ?? 0]),
            ),
          },
  });

const requested = (spy: ReturnType<typeof fakeEnterpriseApi>, path: string) =>
  spy.mock.calls.filter(
    ([input]) => new URL(String(input), "http://localhost").pathname === path,
  );

/** Types into the search box the way 张伟 does. */
const search = (keyword: string) =>
  fireEvent.change(screen.getByPlaceholderText("搜索用户"), {
    target: { value: keyword },
  });

const shownNames = () =>
  tableRows().map(
    (row) =>
      within(row).getAllByRole("cell")[0].firstChild?.firstChild?.textContent,
  );

/** Switches the page language the way the language toggle does (rule 8). */
const switchTo = (target: "zh" | "en") => {
  const { result, unmount } = renderHook(() => useLocale());
  if (result.current.locale !== target)
    act(() => result.current.toggleLocale());
  unmount();
};

const tableRows = () => screen.getAllByRole("row").slice(1);

/** The row of the person with this account (shown under their name). */
const rowOf = async (account: string) =>
  (await screen.findByText(account, { selector: "td *" })).closest(
    "tr",
  ) as HTMLElement;

/** What each cell shows; a select shows the option chosen. */
const cellsOf = (row: HTMLElement) =>
  within(row)
    .getAllByRole("cell")
    .map((cell) => {
      const select = cell.querySelector("select");
      return select
        ? select.options[select.selectedIndex].textContent
        : cell.textContent;
    });

let restoreOpik: () => void;

beforeEach(() => {
  window.localStorage.clear();
  restoreOpik = fakeOpikBackend([]);
  useAppStore.getState().setActiveWorkspaceName("");
});

afterEach(() => {
  cleanup();
  toast({}).dismiss();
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

describe("US-USR-01 AC-1: everyone who signed in", () => {
  it("张伟 opens 用户 from the admin console's menu and sees the nine people with all their columns", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/workspaces");

    const menu = await screen.findByRole("navigation", { name: "管理后台" });
    fireEvent.click(within(menu).getByRole("link", { name: "用户" }));

    await waitFor(() => expect(window.location.pathname).toBe("/admin/users"));
    expect(
      await screen.findByRole("heading", { name: "用户" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "凡是登录过的员工都会自动出现在这里。要访问数据，仍需被添加到某个工作区。",
      ),
    ).toBeInTheDocument();
    expect(screen.getByPlaceholderText("搜索用户")).toBeInTheDocument();
    await waitFor(() => expect(tableRows()).toHaveLength(9));
    expect(
      screen.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual([
      "姓名 / 账号",
      "部门",
      "平台角色",
      "工作区数",
      "最近登录",
      "状态",
      "",
    ]);

    const [name, department, role, , lastSignIn, status] = cellsOf(
      await rowOf("li.na"),
    );
    expect(name).toContain("李娜");
    expect(department).toBe("研发 · Agent 组");
    expect(role).toBe("普通成员");
    expect(lastSignIn).toMatch(/^2026-12-0[67] \d{2}:\d{2}:11$/);
    expect(status).toBe("正常");

    const zhangWei = cellsOf(await rowOf("zhang.wei"));
    expect(zhangWei[0]).toContain("我");
    expect(zhangWei[2]).toBe("平台管理员");
  });

  it("offers both a platform role select and a status action button in every row", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/users");

    await waitFor(() => expect(tableRows()).toHaveLength(9));
    tableRows().forEach((row) => {
      expect(within(row).getByRole("combobox")).toBeInTheDocument();
      expect(within(row).getByRole("button")).toBeInTheDocument();
    });
  });
});

describe("US-USR-01 AC-2: someone who never signed in is not listed", () => {
  it("searching 吴强 leaves the list empty and says no user was found", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/users");
    await waitFor(() => expect(tableRows()).toHaveLength(9));

    search("吴强");

    expect(await screen.findByText("没有找到用户")).toBeInTheDocument();
    expect(screen.queryAllByRole("row")).toHaveLength(0);
  });
});

describe("US-USR-01 AC-3: how many workspaces each person is in", () => {
  it.each([
    ["li.na", "2"],
    ["zhao.min", "0"],
    ["zhang.wei", "全部"],
  ])("%s's row shows %s", async (account, workspaces) => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/users");

    const row = await rowOf(account);
    await waitFor(() => expect(cellsOf(row)[3]).toBe(workspaces));
  });

  it("asks the workspace module only for the people who are no platform admins", async () => {
    const fetchSpy = managementService(ZHANG_WEI);
    await openInBrowser("/admin/users");

    await waitFor(() => expect(requested(fetchSpy, COUNTS)).toHaveLength(1));
    const [input] = requested(fetchSpy, COUNTS)[0];
    const asked = new URL(String(input), "http://localhost").searchParams;
    expect(asked.getAll("accounts")).not.toContain("zhang.wei");
    expect(asked.getAll("accounts")).toContain("li.na");
  });
});

describe("US-USR-01 AC-4: search by name, account or department", () => {
  it("typing 客服部 leaves only 陈静 and 周婷", async () => {
    managementService(ZHANG_WEI);
    await openInBrowser("/admin/users");
    await waitFor(() => expect(tableRows()).toHaveLength(9));

    search("客服部");

    await waitFor(() => expect(tableRows()).toHaveLength(2));
    expect(shownNames().sort()).toEqual(["周婷", "陈静"].sort());
  });
});

describe("US-USR-01 AC-5: a new employee appears after their first sign-in", () => {
  it("高鹏 is missing, signs in for the first time, and after a refresh is listed as an active member in no workspace", async () => {
    const people = signedInPeople();
    managementService(ZHANG_WEI, people);
    await openInBrowser("/admin/users");
    await waitFor(() => expect(tableRows()).toHaveLength(9));
    expect(screen.queryByText("gao.peng")).not.toBeInTheDocument();

    people.push(
      member("gao.peng", "高鹏", "研发 · Agent 组", "2026-12-07T03:00:00Z"),
    );
    cleanup();
    await openInBrowser("/admin/users");

    await waitFor(() => expect(tableRows()).toHaveLength(10));
    const row = await rowOf("gao.peng");
    await waitFor(() =>
      expect(cellsOf(row).slice(2, 6)).toEqual([
        "普通成员",
        "0",
        expect.stringMatching(/^2026-12-0[67] \d{2}:00:00$/),
        "正常",
      ]),
    );
  });
});

describe("US-USR-01 AC-6: an archived workspace is not counted", () => {
  it("with cs-chatbot archived, 李娜's row shows 1", async () => {
    managementService(ZHANG_WEI, signedInPeople(), {
      ...seededCounts(),
      "li.na": 1,
      "chen.jing": 0,
      "zhou.ting": 0,
    });
    await openInBrowser("/admin/users");

    const row = await rowOf("li.na");
    await waitFor(() => expect(cellsOf(row)[3]).toBe("1"));
  });
});

describe("US-USR-01: only platform admins see the users", () => {
  it("李娜 opening /admin/users is sent back to her workspace, and neither the list nor the counts are asked for", async () => {
    const fetchSpy = managementService(LI_NA);
    await openInBrowser("/admin/users");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(requested(fetchSpy, USERS)).toHaveLength(0);
    expect(requested(fetchSpy, COUNTS)).toHaveLength(0);
  });
});

describe("US-USR-01: the page in English (rule 8)", () => {
  it("shows the title, intro, columns, roles, All, statuses and the empty list in English; names stay as they are", async () => {
    const people = signedInPeople();
    people[7] = { ...people[7], status: "DEACTIVATED" };
    managementService(ZHANG_WEI, people);
    switchTo("en");
    await openInBrowser("/admin/users");

    expect(
      await screen.findByRole("heading", { name: "Users" }),
    ).toBeInTheDocument();
    const menu = screen.getByRole("navigation", { name: "Admin console" });
    expect(
      within(menu).getByRole("link", { name: "Users" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        "Every employee who signs in appears here automatically. Access to data still requires being added to a workspace.",
      ),
    ).toBeInTheDocument();
    await waitFor(() => expect(tableRows()).toHaveLength(9));
    expect(
      screen.getAllByRole("columnheader").map((cell) => cell.textContent),
    ).toEqual([
      "Name / Username",
      "Department",
      "Platform role",
      "Workspaces",
      "Last sign-in",
      "Status",
      "",
    ]);
    const zhangWei = await rowOf("zhang.wei");
    await waitFor(() =>
      expect(cellsOf(zhangWei).slice(2, 4)).toEqual(["Admin", "All"]),
    );
    expect(cellsOf(zhangWei)[0]).toBe("张伟Youzhang.wei");
    expect(cellsOf(zhangWei)[5]).toBe("Active");
    const liNa = cellsOf(await rowOf("li.na"));
    expect(liNa[1]).toBe("研发 · Agent 组");
    expect(liNa[2]).toBe("Member");
    expect(cellsOf(await rowOf("lin.yue"))[5]).toBe("Deactivated");

    fireEvent.change(screen.getByPlaceholderText("Search users"), {
      target: { value: "吴强" },
    });
    expect(await screen.findByText("No users found")).toBeInTheDocument();
  });

  it("shows a deactivated person as 已停用 in Chinese", async () => {
    const people = signedInPeople();
    people[7] = { ...people[7], status: "DEACTIVATED" };
    managementService(ZHANG_WEI, people);
    await openInBrowser("/admin/users");

    expect(cellsOf(await rowOf("lin.yue"))[5]).toBe("已停用");
  });
});

/**
 * The management service of US-USR-03: `people` as listed, changed by `POST /enterprise-api/users/{account}/deactivate`
 * and `.../reactivate` the way the service does (the person's row comes back with the new status).
 */
const statusChangingService = (people: UserRow[] = signedInPeople()) => {
  const change =
    (account: string, status: UserRow["status"]) =>
    (init: RequestInit | undefined) => {
      if (init?.method !== "POST") return { status: 405 };
      const person = people.find((p) => p.account === account)!;
      person.status = status;
      return { status: 200, body: person };
    };
  return fakeEnterpriseApi({
    "/enterprise-api/auth/me": { status: 200, body: ZHANG_WEI },
    "/enterprise-api/workspaces/mine": myWorkspaces(RD, CS),
    [USERS]: () => ({ status: 200, body: people }),
    [COUNTS]: { status: 200, body: seededCounts() },
    [`${USERS}/liu.yang/deactivate`]: change("liu.yang", "DEACTIVATED"),
    [`${USERS}/liu.yang/reactivate`]: change("liu.yang", "ACTIVE"),
  });
};

const actionOf = (row: HTMLElement) =>
  within(row).getByRole("button") as HTMLButtonElement;

describe("US-USR-03 AC-1: 停用", () => {
  it("张伟 clicks 停用 on 刘洋's row: the service is asked, a toast says so, the status and the action flip", async () => {
    const fetchSpy = statusChangingService();
    await openInBrowser("/admin/users");
    const row = await rowOf("liu.yang");
    expect(cellsOf(row)[5]).toBe("正常");

    fireEvent.click(within(row).getByRole("button", { name: "停用" }));

    expect(
      await screen.findByText("已停用，该用户无法再登录"),
    ).toBeInTheDocument();
    await waitFor(() => expect(cellsOf(row)[5]).toBe("已停用"));
    expect(actionOf(row)).toHaveTextContent("恢复");
    const [, init] = requested(fetchSpy, `${USERS}/liu.yang/deactivate`)[0];
    expect(init?.method).toBe("POST");
  });
});

describe("US-USR-03 AC-4: 恢复后照旧", () => {
  it("张伟 clicks 恢复 on deactivated 刘洋's row: a toast says 已恢复, the status is 正常 and the action 停用 again", async () => {
    const people = signedInPeople();
    people[3] = { ...people[3], status: "DEACTIVATED" };
    const fetchSpy = statusChangingService(people);
    await openInBrowser("/admin/users");
    const row = await rowOf("liu.yang");

    fireEvent.click(within(row).getByRole("button", { name: "恢复" }));

    expect(await screen.findByText("已恢复")).toBeInTheDocument();
    await waitFor(() => expect(cellsOf(row)[5]).toBe("正常"));
    expect(actionOf(row)).toHaveTextContent("停用");
    expect(requested(fetchSpy, `${USERS}/liu.yang/reactivate`)).toHaveLength(1);
  });
});

describe("US-USR-03 AC-5: 不能停用自己和最后一名平台管理员", () => {
  it("张伟's own row has 停用 disabled, while others' are enabled", async () => {
    statusChangingService();
    await openInBrowser("/admin/users");

    expect(actionOf(await rowOf("zhang.wei"))).toBeDisabled();
    expect(actionOf(await rowOf("li.na"))).toBeEnabled();
  });

  it("the only active employee platform admin's row has 停用 disabled even for another admin; with two both are enabled", async () => {
    const people = signedInPeople();
    people[2] = { ...people[2], platformRole: "PLATFORM_ADMIN" };
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: ADMIN },
      "/enterprise-api/workspaces/mine": myWorkspaces(),
      [USERS]: () => ({ status: 200, body: people }),
      [COUNTS]: { status: 200, body: seededCounts() },
    });
    await openInBrowser("/admin/users");
    expect(actionOf(await rowOf("zhang.wei"))).toBeEnabled();
    expect(actionOf(await rowOf("wang.lei"))).toBeEnabled();

    cleanup();
    people[2] = { ...people[2], status: "DEACTIVATED" };
    await openInBrowser("/admin/users");

    expect(actionOf(await rowOf("zhang.wei"))).toBeDisabled();
  });

  it("with two active platform admins, searching down to one of them still leaves 停用 enabled on that row", async () => {
    const people = signedInPeople();
    people[2] = { ...people[2], platformRole: "PLATFORM_ADMIN" };
    fakeEnterpriseApi({
      "/enterprise-api/auth/me": { status: 200, body: ADMIN },
      "/enterprise-api/workspaces/mine": myWorkspaces(),
      [USERS]: (_init, url) => ({
        status: 200,
        body: people.filter((person) =>
          matches(person, url.searchParams.get("q") ?? ""),
        ),
      }),
      [COUNTS]: { status: 200, body: seededCounts() },
    });
    await openInBrowser("/admin/users");
    await waitFor(() => expect(tableRows()).toHaveLength(9));

    search("王磊");

    await waitFor(() => expect(shownNames()).toEqual(["王磊"]));
    expect(actionOf(await rowOf("wang.lei"))).toBeEnabled();
  });
});

describe("US-USR-03: 停用/恢复 in English (rule 8)", () => {
  it("shows Deactivate / Reactivate and the toasts in English", async () => {
    statusChangingService();
    switchTo("en");
    await openInBrowser("/admin/users");
    const row = await rowOf("liu.yang");

    fireEvent.click(within(row).getByRole("button", { name: "Deactivate" }));
    expect(
      await screen.findByText("Deactivated. This user can no longer sign in."),
    ).toBeInTheDocument();
    await waitFor(() => expect(actionOf(row)).toHaveTextContent("Reactivate"));

    fireEvent.click(actionOf(row));
    expect(await screen.findByText("Reactivated")).toBeInTheDocument();
  });
});

/** The platform role select in the row of the person with this account. */
const platformRoleOf = async (account: string) =>
  within(await rowOf(account)).getByRole("combobox");

/** Leaves the page the way a person closes the tab, so the next `openInBrowser` starts over. */
const closePage = () => {
  cleanup();
  toast({}).dismiss();
  usePluginsStore.setState({
    UserMenu: null,
    SidebarWorkspaceSelector: null,
    sidebarSections: [],
  });
  useAppStore.getState().setActiveWorkspaceName("");
  window.history.replaceState(null, "", "/");
};

describe("US-USR-02 AC-1: granting platform admin", () => {
  it("张伟 makes 李娜 平台管理员: the toast says so, her row shows 全部, and signed in again she lands in the admin console", async () => {
    const people = signedInPeople();
    const fetchSpy = managementService(ZHANG_WEI, people);
    await openInBrowser("/admin/users");

    const role = await platformRoleOf("li.na");
    expect(role).toHaveDisplayValue("普通成员");
    fireEvent.change(role, { target: { value: "PLATFORM_ADMIN" } });

    expect(
      await screen.findByText("李娜 的平台角色已修改"),
    ).toBeInTheDocument();
    const [input, init] = requested(
      fetchSpy,
      `${USERS}/li.na/platform-role`,
    )[0];
    expect(input).toBeDefined();
    expect(init?.method).toBe("PUT");
    expect(JSON.parse(String(init?.body))).toEqual({
      platformRole: "PLATFORM_ADMIN",
    });
    await waitFor(async () =>
      expect(cellsOf(await rowOf("li.na")).slice(2, 4)).toEqual([
        "平台管理员",
        "全部",
      ]),
    );

    closePage();
    managementService({ ...LI_NA, platformRole: "PLATFORM_ADMIN" }, people);
    await openInBrowser("/");

    await waitFor(() =>
      expect(window.location.pathname).toBe("/admin/overview"),
    );
  });
});

describe("US-USR-02 AC-2: taking platform admin back", () => {
  it("张伟 makes 李娜 普通成员 again: her row shows her 2 workspaces, and her refresh of /admin/users sends her to her workspace", async () => {
    const people = signedInPeople();
    people[1] = { ...people[1], platformRole: "PLATFORM_ADMIN" };
    const fetchSpy = managementService(ZHANG_WEI, people);
    await openInBrowser("/admin/users");

    const role = await platformRoleOf("li.na");
    await waitFor(() => expect(role).toHaveDisplayValue("平台管理员"));
    expect(cellsOf(await rowOf("li.na"))[3]).toBe("全部");
    fireEvent.change(role, { target: { value: "MEMBER" } });

    expect(
      await screen.findByText("李娜 的平台角色已修改"),
    ).toBeInTheDocument();
    const [, init] = requested(fetchSpy, `${USERS}/li.na/platform-role`)[0];
    expect(JSON.parse(String(init?.body))).toEqual({ platformRole: "MEMBER" });
    await waitFor(async () =>
      expect(cellsOf(await rowOf("li.na")).slice(2, 4)).toEqual([
        "普通成员",
        "2",
      ]),
    );

    closePage();
    const herRefresh = managementService(LI_NA, people);
    await openInBrowser("/admin/users");

    await waitFor(() =>
      expect(window.location.pathname).toBe(`/${RD}/overview`),
    );
    expect(requested(herRefresh, USERS)).toHaveLength(0);
    expect(requested(herRefresh, COUNTS)).toHaveLength(0);
  });
});

describe("US-USR-02 AC-3: nobody changes their own platform role", () => {
  it("张伟's own select is disabled and says 需由另一位管理员修改", async () => {
    // 李娜 is a platform admin too, so 张伟 is not the last one: only being himself locks his row.
    const people = signedInPeople();
    people[1] = { ...people[1], platformRole: "PLATFORM_ADMIN" };
    managementService(ZHANG_WEI, people);
    await openInBrowser("/admin/users");

    const own = await platformRoleOf("zhang.wei");
    expect(own).toBeDisabled();
    expect(own).toHaveAttribute("title", "需由另一位管理员修改");
    expect(await platformRoleOf("li.na")).toBeEnabled();
  });
});

describe("US-USR-02 AC-4: the last platform admin stays one", () => {
  it("with 张伟 the only platform admin, the built-in admin finds his select disabled and saying 需由另一位管理员修改", async () => {
    managementService(ADMIN);
    await openInBrowser("/admin/users");

    const zhangWei = await platformRoleOf("zhang.wei");
    expect(zhangWei).toBeDisabled();
    expect(zhangWei).toHaveAttribute("title", "需由另一位管理员修改");
    expect(await platformRoleOf("li.na")).toBeEnabled();
  });

  it("searching leaves only 李娜 of the two platform admins, and her select stays enabled", async () => {
    const people = signedInPeople();
    people[1] = { ...people[1], platformRole: "PLATFORM_ADMIN" };
    managementService(ADMIN, people);
    await openInBrowser("/admin/users");
    await waitFor(() => expect(tableRows()).toHaveLength(9));

    search("李娜");

    await waitFor(() => expect(tableRows()).toHaveLength(1));
    const liNa = await platformRoleOf("li.na");
    expect(liNa).toHaveDisplayValue("平台管理员");
    expect(liNa).toBeEnabled();
  });

  it("a deactivated platform admin does not count as another one", async () => {
    const people = signedInPeople();
    people[7] = {
      ...people[7],
      platformRole: "PLATFORM_ADMIN",
      status: "DEACTIVATED",
    };
    managementService(ADMIN, people);
    await openInBrowser("/admin/users");

    await waitFor(async () =>
      expect(await platformRoleOf("zhang.wei")).toBeDisabled(),
    );
  });
});

describe("US-USR-02: refusals say why", () => {
  it("when another admin was demoted meanwhile, demoting 李娜 says 至少要保留一名平台管理员 and her select still shows 平台管理员", async () => {
    const people = signedInPeople();
    people[1] = { ...people[1], platformRole: "PLATFORM_ADMIN" };
    managementService(ADMIN, people);
    await openInBrowser("/admin/users");
    const role = await platformRoleOf("li.na");
    await waitFor(() => expect(role).toBeEnabled());

    people[0].platformRole = "MEMBER";
    fireEvent.change(role, { target: { value: "MEMBER" } });

    expect(
      await screen.findByText("至少要保留一名平台管理员"),
    ).toBeInTheDocument();
    expect(await platformRoleOf("li.na")).toHaveDisplayValue("平台管理员");
  });
});

describe("US-USR-02: the platform role select in English (rule 8)", () => {
  it("offers Admin and Member, explains the locked row, and confirms the change in English", async () => {
    managementService(ZHANG_WEI);
    switchTo("en");
    await openInBrowser("/admin/users");

    const own = await platformRoleOf("zhang.wei");
    expect(own).toHaveAttribute("title", "Another admin must change this");
    const liNa = await platformRoleOf("li.na");
    expect(liNa).toHaveAccessibleName("Platform role of 李娜");
    expect(
      within(liNa)
        .getAllByRole("option")
        .map((option) => option.textContent),
    ).toEqual(["Admin", "Member"]);

    fireEvent.change(liNa, { target: { value: "PLATFORM_ADMIN" } });

    expect(
      await screen.findByText("李娜 is now platform Admin"),
    ).toBeInTheDocument();
    await waitFor(async () =>
      expect(cellsOf(await rowOf("li.na")).slice(2, 4)).toEqual([
        "Admin",
        "All",
      ]),
    );
  });
});
